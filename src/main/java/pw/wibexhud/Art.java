package pw.wibexhud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

// Сверху анимация (цветы или art.gif), снизу печатается текст из art.txt
public class Art {
    static final int W = 150, TOP = 140, H = 232;
    private static final List<Gif.Frame> gif = new ArrayList<>();
    private static List<String> text = List.of(" ");
    private static int total, textTotal;
    private static long start = System.currentTimeMillis();
    private static boolean loaded;

    static Path textFile() {
        Path file = WibexHud.DIR.resolve("art.txt");
        if (!Files.exists(file))
            try (InputStream in = Art.class.getResourceAsStream("/art.txt")) { Files.copy(in, file); }
            catch (IOException ex) { ex.printStackTrace(); }
        return file;
    }

    static void reload() {
        loaded = true;
        start = System.currentTimeMillis();
        var textures = MinecraftClient.getInstance().getTextureManager();
        gif.forEach(f -> textures.destroyTexture(f.id()));
        gif.clear();
        total = 0;
        try {
            text = Files.readAllLines(textFile(), StandardCharsets.UTF_8);
            if (text.isEmpty()) text = List.of(" ");
        } catch (IOException ex) { text = List.of("art.txt: нужна кодировка UTF-8"); }
        textTotal = text.stream().mapToInt(l -> l.length() + 8).sum();
        Path file = WibexHud.DIR.resolve("art.gif");
        if (Files.exists(file))
            try {
                gif.addAll(Gif.load(file));
                total = gif.stream().mapToInt(Gif.Frame::delay).sum();
            }
            catch (Exception ex) { ex.printStackTrace(); }
    }

    static void draw(DrawContext ctx) {
        if (!loaded) reload();
        WibexHud.round(ctx, 0, 0, W, H, 0xE0000000);
        long time = System.currentTimeMillis() - start;
        if (gif.isEmpty()) flowers(ctx, time);
        else {
            long t = time % total;
            for (Gif.Frame f : gif) {
                if (t < f.delay()) {
                    // кадр растягивается на верхнюю часть
                    ctx.drawTexture(RenderPipelines.GUI_TEXTURED, f.id(), 3, 3, 0f, 0f, W - 6, TOP - 6, W - 6, TOP - 6);
                    break;
                }
                t -= f.delay();
            }
        }
        code(ctx, time);
    }

    private static void flowers(DrawContext ctx, long time) {
        float grow = Math.min(1, (time % 18000) / 7000f), sway = (float) Math.sin(time / 1100.0) * 2.5f;
        int[][] heads = {{96, 36, 30}, {46, 60, 27}, {100, 94, 31}};
        for (int[] h : heads) { // изогнутые стебли с листьями
            float g = Math.min(1, grow * 2.2f);
            for (int i = 0; i <= 90 * g; i++) {
                float t = i / 90f;
                float x = 74 + (h[0] + sway - 74) * t * t, y = 137 + (h[1] - 137) * t;
                ctx.fill((int) x, (int) y, (int) x + 2, (int) y + 2, 0xFF2F6B45);
                ctx.fill((int) x, (int) y, (int) x + 1, (int) y + 2, 0xFF5FA66A);
                if (i == 34 || i == 52) petal(ctx, x, y, i == 34 ? 3.6 : -0.5, 17 * g, 6 * g, 0x1F5C36, 0x7BC47F);
            }
        }
        float bloom = Math.max(0, grow - 0.3f) / 0.7f;
        bloom = bloom * bloom * (3 - 2 * bloom);
        for (int f = 0; f < heads.length; f++) {
            float x = heads[f][0] + sway, y = heads[f][1], r = heads[f][2] * (0.3f + 0.7f * bloom);
            for (int layer = 0; layer < 4; layer++) {
                int n = 8 - layer;
                float len = r * (1 - layer * 0.21f);
                for (int j = 0; j < n; j++) {
                    // пока бутон закрыт, лепестки смотрят вверх, потом расходятся по кругу
                    double open = j * Math.PI * 2 / n + layer * 0.45 + f;
                    double a = -Math.PI / 2 + Math.atan2(Math.sin(open + Math.PI / 2), Math.cos(open + Math.PI / 2)) * (0.12 + 0.88 * bloom);
                    int dark = layer % 2 == 0 ? 0x9D174D : 0xBE185D, light = layer < 2 ? 0xF9A8D4 : 0xFFE4F0;
                    petal(ctx, x, y, a, len, len * 0.42f, dark, light);
                }
            }
            for (int i = 0; i < 14; i++) {
                double a = i * 2.4, d = Math.sqrt(i) * 1.1 * bloom;
                ctx.fill((int) (x + Math.cos(a) * d), (int) (y + Math.sin(a) * d), (int) (x + Math.cos(a) * d) + 1,
                        (int) (y + Math.sin(a) * d) + 1, i % 2 == 0 ? 0xFFFFE066 : 0xFFF59E0B);
            }
        }
        for (int i = 0; i < 16; i++) { // пыльца
            int t = (int) ((time / 45 + i * 31) % 120);
            if (bloom > 0.6f) ctx.fill(10 + (i * 47) % 130, 125 - t, 11 + (i * 47) % 130, 126 - t, 0xA0FFD6E8);
        }
    }

    private static void petal(DrawContext ctx, float x, float y, double a, float len, float wide, int dark, int light) {
        float ca = (float) Math.cos(a), sa = (float) Math.sin(a);
        for (float u = 0; u < 1; u += 1.2f / Math.max(4, len)) {
            float w = wide * (float) Math.sin(Math.PI * Math.pow(u, 0.75));
            for (float v = -w; v <= w; v += 1) {
                float k = Math.min(1, u * 0.9f + (Math.abs(v) > w - 1.2f ? 0.35f : 0) - (Math.abs(v) < 0.6f ? 0.2f : 0));
                k = Math.max(0, k);
                int color = 0xFF000000;
                for (int shift = 16; shift >= 0; shift -= 8)
                    color |= (int) ((dark >> shift & 255) * (1 - k) + (light >> shift & 255) * k) << shift;
                int px = (int) (x + ca * u * len - sa * v), py = (int) (y + sa * u * len + ca * v);
                ctx.fill(px, py, px + 1, py + 1, color);
            }
        }
    }

    // текст печатается по буквам и плавно едет вверх, потом по кругу
    private static void code(DrawContext ctx, long time) {
        var font = MinecraftClient.getInstance().textRenderer;
        long typed = time * 35 / 1000 % Math.max(1, textTotal);
        int line = 0;
        while (line < text.size() - 1 && typed >= text.get(line).length() + 8) typed -= text.get(line++).length() + 8;
        float shift = Math.max(0, 1 - typed / 8f) * 10;
        ctx.fill(4, TOP, W - 4, TOP + 1, 0x50FFFFFF);

        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(6, TOP + 5 + shift / 2);
        ctx.getMatrices().scale(0.5f, 0.5f);
        for (int row = 0; row < 16; row++) {
            int i = line - 15 + row;
            if (i < 0) continue;
            String s = text.get(i).replace("\t", "    ");
            if (i == line) s = s.substring(0, (int) Math.min(typed, s.length())) + "▌";
            String t = s.trim();
            int color = t.startsWith("//") || t.startsWith("#") ? 0x6B7280
                    : t.matches("(public|private|static|class|def|if|for|return|import|void|while)\\b.*") ? WibexHud.accent() & 0xFFFFFF : 0xD1D5DB;
            int alpha = row < 3 ? 60 + row * 60 : 255;
            ctx.drawTextWithShadow(font, font.trimToWidth(s, (W - 12) * 2), 0, row * 10, alpha << 24 | color);
        }
        ctx.getMatrices().popMatrix();
    }
}
