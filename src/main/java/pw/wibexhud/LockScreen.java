package pw.wibexhud;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.*;

// Шуточный "винлокер": только внутри игры, по истечении минуты закрывает Minecraft
public class LockScreen extends Screen {
    private static final String PASSWORD = "бабаечкалучшая";
    private static final int COLS = 31, ROWS = 17, EW = 66, EH = 48;
    private static long deadline;
    private static String typed = "";

    private LockScreen() { super(Text.literal("Не нажимать")); }

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (deadline == 0) return;
            if (mc.player == null) deadline = 0; // вышел из мира или с сервера
            else if (System.currentTimeMillis() > deadline) {
                deadline = 0;
                mc.scheduleStop(); // обычный выход из игры, мир сохраняется
            } else if (!(mc.currentScreen instanceof LockScreen)) mc.setScreen(new LockScreen());
        });
    }

    static void start() {
        deadline = System.currentTimeMillis() + 60_000;
        typed = "";
        net.minecraft.client.MinecraftClient.getInstance().setScreen(new LockScreen());
    }

    @Override
    protected void init() {
        TextFieldWidget field = new TextFieldWidget(textRenderer, width / 2 - 80, height / 2 + 8, 160, 20, Text.literal("Пароль"));
        field.setMaxLength(32);
        field.setText(typed);
        field.setChangedListener(v -> {
            typed = v;
            if (v.trim().equalsIgnoreCase(PASSWORD)) {
                deadline = 0;
                client.setScreen(new LetterScreen());
            }
        });
        addDrawableChild(field);
        setInitialFocus(field);
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float d) {
        ctx.fill(0, 0, width, height, 0xFF000000);
        long left = Math.max(0, deadline - System.currentTimeMillis());
        // места по сетке, чтобы глаза не налезали друг на друга
        List<int[]> spots = new ArrayList<>();
        Random r = new Random(7);
        for (int y = 2; y + EH < height; y += EH + 8)
            for (int x = 4; x + EW < width; x += EW + 12) {
                int px = x + r.nextInt(9) - 4, py = y + r.nextInt(7) - 2;
                if (px + EW > width / 2 - 110 && px < width / 2 + 110 && py + EH > height / 2 - 50 && py < height / 2 + 40) continue;
                spots.add(new int[]{px, py});
            }
        Collections.shuffle(spots, r);
        int count = (int) Math.min(Math.min(36, spots.size()), 4 + (60_000 - left) / 1200);
        for (int i = 0; i < count; i++) eye(ctx, spots.get(i)[0], spots.get(i)[1], mx, my, i);
    }

    private void eye(DrawContext ctx, int x, int y, int mx, int my, int n) {
        double dx = mx - (x + EW / 2.0), dy = my - (y + EH / 2.0), len = Math.max(60, Math.hypot(dx, dy));
        float cx = (float) (dx / len) * 0.36f, cy = (float) (dy / len) * 0.18f;
        long blink = (System.currentTimeMillis() + n * 700L) % 4300;
        float open = blink < 220 ? Math.abs(blink - 110) / 110f : 1;

        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x, y);
        ctx.getMatrices().scale(0.35f, 0.35f); // клетка 6x8 единиц шрифта
        StringBuilder run = new StringBuilder();
        for (int row = 0; row < ROWS; row++) {
            int color = 0, start = 0;
            for (int col = 0; col <= COLS; col++) {
                int next = col == COLS ? 0 : pixel(col, row, cx, cy, open);
                if (next != color) {
                    if (color != 0) ctx.drawText(textRenderer, run.toString(), start * 6, row * 8, color, false);
                    run.setLength(0);
                    color = next;
                    start = col;
                }
                if (next != 0) run.append((col * 7 + row * 5 + n) % 3 == 0 ? '1' : '0');
            }
        }
        ctx.getMatrices().popMatrix();
    }

    // цвет клетки глаза, 0 = пусто
    private static int pixel(int col, int row, float cx, float cy, float open) {
        float x = (col + 0.5f) / COLS * 2 - 1, y = (row + 0.5f) / ROWS * 2 - 1;
        float arc = Math.max(0, 1 - x * x);
        float top = -0.6f * (float) Math.pow(arc, 0.75) * open, bottom = 0.52f * arc * open;
        if (y > top && y < bottom) {
            float dx = x - cx, dy = (y - cy) * 0.73f, r = (float) Math.sqrt(dx * dx + dy * dy);
            if (Math.hypot(dx - 0.11, dy + 0.11) < 0.08) return 0xFFFFFFFF; // блик
            if (r < 0.15f) return 0; // зрачок: чёрная пустота
            if (r < 0.22f) return 0xFFFFC040;
            if (r < 0.37f) return Math.sin(Math.atan2(dy, dx) * 12) > 0 ? 0xFFFF4020 : 0xFFE01000;
            if (r < 0.43f) return 0; // тёмный зазор вокруг радужки
            return y - top < 0.14f || Math.abs(x) > 0.7f ? 0xFF2E0606 : 0xFF581010;
        }
        if (Math.abs(y - top) < 0.09f || Math.abs(y - bottom) < 0.07f) return 0xFFFF3030; // веки
        if (y < top && y > top - 0.28f && Math.abs(x) < 0.85f && Math.floorMod(col * 2 + row * (x < 0 ? 1 : -1), 6) == 0)
            return 0xFFA01010; // ресницы
        return 0;
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float d) {
        super.render(ctx, mx, my, d);
        long sec = Math.max(0, (deadline - System.currentTimeMillis() + 999) / 1000);
        ctx.drawCenteredTextWithShadow(textRenderer, "Я же просил не нажимать", width / 2, height / 2 - 40, 0xFFFF3030);
        ctx.drawCenteredTextWithShadow(textRenderer, "Введи секретный код", width / 2, height / 2 - 24, 0xFFFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, "Minecraft закроется через " + sec + " с", width / 2, height / 2 - 8, 0xFFFF3030);
    }
}
