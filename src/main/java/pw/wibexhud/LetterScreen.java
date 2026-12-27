package pw.wibexhud;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

// Письмо-свиток: тянешь за ниточку, свиток разворачивается, текст пишется сам
public class LetterScreen extends Screen {
    private static final int PAPER = 0xFFF3E6CC, INK = 0xFF4A2A22, RED = 0xFFD91E5B;
    private final List<String> lines = new ArrayList<>();
    private float cell;
    private int paperW, left, chars, scroll;
    private double pull, grab = -1;
    private long opened; // 0 пока нитка не выдернута

    public LetterScreen() { super(Text.literal("Письмо")); }

    private static List<String> source() {
        try {
            Path file = WibexHud.DIR.resolve("letter.txt");
            if (!Files.exists(file))
                try (InputStream in = LetterScreen.class.getResourceAsStream("/letter.txt")) { Files.copy(in, file); }
            return Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (Exception ex) { return List.of("Сохрани letter.txt в UTF-8"); }
    }

    @Override
    protected void init() {
        paperW = Math.min(width - 30, 420);
        left = (width - paperW) / 2;
        cell = Math.max(1.6f, Math.min(2.4f, width / 240f));
        int perLine = Math.max(10, (int) ((paperW - 20) / (6 * cell)));
        lines.clear();
        for (String paragraph : source()) { // перенос по словам
            paragraph = paragraph.trim();
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.split(" ")) {
                while (word.length() > perLine) { lines.add(word.substring(0, perLine)); word = word.substring(perLine); }
                if (line.length() > 0 && line.length() + 1 + word.length() > perLine) { lines.add(line.toString()); line.setLength(0); }
                if (line.length() > 0) line.append(' ');
                line.append(word);
            }
            lines.add(line.toString());
        }
        chars = lines.stream().mapToInt(l -> l.length() + 1).sum();
    }

    // строка из нулей и единиц шириной n
    private String bits(int n, int seed) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < n; i++) b.append((i * 7 + seed * 13 + i * i) % 3 == 0 ? '1' : '0');
        return b.toString();
    }

    private void roller(DrawContext ctx, int y) {
        ctx.fill(left - 8, y, left + paperW + 8, y + 16, 0xFFC9A46A);
        ctx.fill(left - 8, y + 2, left + paperW + 8, y + 6, 0xFFE8CF9C);
        int n = (paperW + 16) / 6;
        for (int row = 0; row < 2; row++)
            ctx.drawText(textRenderer, bits(n, row + 3), left - 7, y + row * 8, row == 0 ? 0xFFFFF4D6 : 0xFF8A6432, false);
    }

    private void one(DrawContext ctx, int x, int y, int color, int seed) {
        ctx.drawText(textRenderer, seed % 2 == 0 ? "0" : "1", x, y, color, false);
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float d) {
        ctx.fill(0, 0, width, height, 0xFF1A050B);
        for (int y = 0; y < height; y += 16)
            ctx.drawText(textRenderer, bits(width / 6 + 1, y), 0, y, 0xFF2E0C16, false);
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float d) {
        super.render(ctx, mx, my, d);
        if (opened == 0) { closed(ctx); return; }

        long time = System.currentTimeMillis() - opened;
        float unroll = Math.min(1, time / 1800f);
        unroll = unroll * unroll * (3 - 2 * unroll);
        int top = 22, full = height - 64, h = (int) (full * unroll);
        ctx.fill(left, top + 8, left + paperW, top + 16 + h, PAPER);
        for (int y = top + 16; y < top + 8 + h; y += 12)
            ctx.drawText(textRenderer, bits(paperW / 6, y), left + 1, y, 0xFFE6D3AF, false);
        roller(ctx, top);
        roller(ctx, top + 12 + h);

        int lineH = (int) (10 * cell), visible = Math.max(1, (full - 24) / lineH);
        long since = time - 1800;
        if (since > 0) {
            int newest = (int) Math.min(lines.size() - 1, since / 700);
            int first = Math.max(0, Math.min(newest - visible + 1 - scroll, lines.size() - visible));
            for (int i = first; i <= newest && i < first + visible; i++) {
                String line = lines.get(i);
                long age = since - i * 700L;
                // сначала фраза видна как двоичный код, потом расшифровывается слева направо
                int open = (int) (line.length() * Math.max(0, Math.min(1, (age - 700) / 900f)));
                int indent = i == lines.size() - 1 ? (int) (paperW - 24 - line.length() * 6 * cell) : 0;
                int x = left + 12 + indent, y = top + 22 + (i - first) * lineH;
                write(ctx, line.substring(0, open), x, y, i == 0 || i == lines.size() - 1 ? RED : INK, i);
                if (open < line.length()) {
                    StringBuilder code = new StringBuilder();
                    for (byte v : line.substring(open).getBytes(StandardCharsets.UTF_8))
                        code.append(String.format("%8s", Integer.toBinaryString(v & 255)).replace(' ', '0'));
                    int from = x + (int) (open * 6 * cell);
                    ctx.drawText(textRenderer, textRenderer.trimToWidth(code.toString(), (int) ((line.length() - open) * 6 * cell)),
                            from, y + 3, 0xFFA0405A, false);
                }
            }
        }
        if (since > lines.size() * 700L + 1600) heart(ctx, width / 2, height - 14);
    }

    // буква: плотные чернильные точки, в каждой светлый 0 или 1 — читается и остаётся "кодом"
    private void write(DrawContext ctx, String s, int x, int y, int color, int seed) {
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x, y);
        ctx.getMatrices().scale(cell / 6f, cell / 7f);
        for (int c = 0; c < s.length(); c++) {
            int[] rows = Glyphs.get(s.charAt(c));
            if (rows == null) continue;
            for (int r = 0; r < 7; r++)
                for (int k = 0; k < 5; k++)
                    if ((rows[r] & (16 >> k)) != 0) {
                        int px = (c * 6 + k) * 6, py = r * 7;
                        ctx.fill(px, py, px + 6, py + 7, color);
                        one(ctx, px, py, 0x70FFF0E0, seed + c + r * k);
                    }
        }
        ctx.getMatrices().popMatrix();
    }

    private void heart(DrawContext ctx, int cx, int cy) {
        float beat = 1 + 0.12f * (float) Math.max(0, Math.sin(System.currentTimeMillis() / 160.0));
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(cx, cy);
        ctx.getMatrices().scale(beat * 0.5f, beat * 0.5f);
        String[] shape = {" 01   10 ", "0110 1001", "101101101", " 0100110 ", "  11001  ", "   010   ", "    1    "};
        for (int i = 0; i < shape.length; i++)
            for (int k = 0; k < shape[i].length(); k++)
                if (shape[i].charAt(k) != ' ')
                    ctx.drawText(textRenderer, String.valueOf(shape[i].charAt(k)), -27 + k * 6, -24 + i * 7, RED, false);
        ctx.getMatrices().popMatrix();
    }

    // свёрнутый свиток с красной ниточкой
    private void closed(DrawContext ctx) {
        int y = height / 2 - 8;
        roller(ctx, y);
        for (int i = -5; i <= 5; i++) { // узелок
            one(ctx, width / 2 + i * 3, y + i, RED, i);
            one(ctx, width / 2 + i * 3, y + 9 - i, RED, i + 1);
        }
        int endX = width / 2 + 70, endY = (int) (y + 40 + pull);
        for (int i = 0; i <= 30; i++) {
            float t = i / 30f;
            int x = (int) (width / 2 + (endX - width / 2) * t + Math.sin(t * 6) * 8);
            one(ctx, x, (int) (y + 8 + (endY - y - 8) * t), RED, i);
        }
        ctx.fill(endX - 4, endY + 4, endX + 9, endY + 16, 0x40D91E5B);
        one(ctx, endX, endY + 6, 0xFFFF6FA0, 1);
        ctx.drawCenteredTextWithShadow(textRenderer, "Бабаечка, потяни за ниточку", width / 2, y - 40, 0xFFF9D7E0);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double y = height / 2 - 8 + 40;
        if (opened == 0 && Math.abs(click.x() - width / 2 - 70) < 24 && Math.abs(click.y() - y - 8) < 24) {
            grab = click.y();
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double ox, double oy) {
        if (grab < 0 || opened != 0) return super.mouseDragged(click, ox, oy);
        pull = Math.max(0, Math.min(60, click.y() - grab));
        if (pull >= 40) {
            opened = System.currentTimeMillis();
            if (client.player != null) client.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), 1f, 1f);
        }
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        grab = -1;
        if (opened == 0) pull = 0;
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        scroll = Math.max(0, Math.min(lines.size(), scroll + (int) Math.signum(v)));
        return true;
    }
}
