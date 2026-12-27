package pw.wibexhud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;

// Глаз из нулей и единиц, следит за тем, кого ты бьёшь
public class Eye {
    static final int COLS = 56, ROWS = 30, W = COLS * 3, H = ROWS * 4;
    private static float gx, gy;

    // cx, cy: центр глаза на экране
    static void draw(DrawContext ctx, float cx, float cy) {
        MinecraftClient mc = MinecraftClient.getInstance();
        float tx = 0, ty = 0;
        var t = Widgets.target();
        if (t != null && mc.player != null) {
            double dx = t.getX() - mc.player.getX(), dz = t.getZ() - mc.player.getZ(), dy = t.getEyeY() - mc.player.getEyeY();
            float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90;
            float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
            tx = MathHelper.clamp(MathHelper.wrapDegrees(yaw - mc.player.getYaw()) / 45f, -1, 1);
            ty = MathHelper.clamp((pitch - mc.player.getPitch()) / 35f, -1, 1);
        }
        if (mc.currentScreen != null) { // в меню следим за курсором
            gx = MathHelper.clamp((float) (mc.mouse.getScaledX(mc.getWindow()) - cx) / 120f, -1, 1);
            gy = MathHelper.clamp((float) (mc.mouse.getScaledY(mc.getWindow()) - cy) / 90f, -1, 1);
        } else {
            gx += (tx - gx) * 0.12f;
            gy += (ty - gy) * 0.12f;
        }

        long now = System.currentTimeMillis();
        long b = now % 5000;
        float open = b < 200 ? Math.abs(b - 100) / 100f : 1; // моргание
        var c = WibexHud.config;
        int eye = WibexHud.color(c.eyeColor, 255), iris = WibexHud.color(c.irisColor, 255), pupil = WibexHud.color(c.pupilColor, 255);
        var font = mc.textRenderer;

        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().scale(0.5f, 0.5f);
        StringBuilder run = new StringBuilder();
        for (int row = 0; row < ROWS; row++) {
            int color = 0, start = 0;
            for (int col = 0; col <= COLS; col++) {
                int next = col == COLS ? 0 : pixel(col, row, open, eye, iris, pupil);
                if (next != color) {
                    if (color != 0) ctx.drawText(font, run.toString(), start * 6, row * 8, color, false);
                    run.setLength(0);
                    color = next;
                    start = col;
                }
                if (next != 0) run.append(((col * 31 + row * 17 + (now / 600) * ((col + row) % 5 == 0 ? 1 : 0)) % 3 == 0) ? '1' : '0');
            }
        }
        ctx.getMatrices().popMatrix();
    }

    // цвет клетки, 0 = пусто
    private static int pixel(int col, int row, float open, int eye, int iris, int pupil) {
        float x = (col + 0.5f) / COLS * 2 - 1, y = (row + 0.5f) / ROWS * 2 - 1;
        float ex = x / 0.85f, arc = Math.max(0, 1 - ex * ex);
        float top = -0.58f * (float) Math.pow(arc, 0.8) * open, bottom = 0.46f * arc * open;
        if (Math.abs(ex) < 1 && y > top && y < bottom) {
            float cx = gx * 0.34f, cy = gy * 0.16f - 0.04f;
            float dx = x - cx, dy = (y - cy) * 0.71f, r = (float) Math.sqrt(dx * dx + dy * dy);
            if (Math.hypot(dx - 0.09, dy + 0.1) < 0.06) return 0xFFFFFFFF; // блик
            if (r < 0.14f) return pupil;
            if (r < 0.33f) {
                boolean ray = Math.sin(Math.atan2(dy, dx) * 14) > 0;
                return shade(iris, r > 0.28f ? 0.45f : ray ? 1f : 0.7f);
            }
            if (y - top < 0.12f) return shade(eye, 0.4f);
            return shade(eye, Math.abs(ex) > 0.7f ? 0.45f : 0.75f);
        }
        if (Math.abs(ex) < 1.05f && (Math.abs(y - top) < 0.07f || Math.abs(y - bottom) < 0.05f)) return eye;
        if (Math.abs(ex) < 1 && y < top && y > top - 0.22f && Math.floorMod(col * 2 + row * (x < 0 ? -1 : 1), 5) == 0)
            return shade(eye, 0.55f); // ресницы
        if (Math.abs(ex) < 1 && y < top - 0.24f && y > top - 0.32f) return shade(eye, 0.3f); // складка века
        if (x * x + y * y < 1 && (col + row * 3) % 7 == 0) return shade(eye, 0.2f);
        return 0;
    }

    private static int shade(int c, float f) {
        return 0xFF000000 | (int) ((c >> 16 & 255) * f) << 16 | (int) ((c >> 8 & 255) * f) << 8 | (int) ((c & 255) * f);
    }
}
