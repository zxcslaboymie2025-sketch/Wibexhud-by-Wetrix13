package pw.wibexhud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

// Глаз из нулей и единиц
public class Eye {
    static final int W = 168, H = 123;
    private static float gx, gy;
    private static boolean secret;
    private static final String BITS = bits("кодбабаечкалучшая");

    private static String bits(String text) {
        StringBuilder b = new StringBuilder();
        for (byte x : text.getBytes(java.nio.charset.StandardCharsets.UTF_8))
            b.append(String.format("%8s", Integer.toBinaryString(x & 255)).replace(' ', '0'));
        return b.toString();
    }

    // cx, cy: центр глаза на экране
    static void draw(DrawContext ctx, float cx, float cy) {
        MinecraftClient mc = MinecraftClient.getInstance();
        float tx = 0, ty = 0;
        var t = Widgets.target();
        if (mc.currentScreen != null) { // в меню следим за курсором
            gx = MathHelper.clamp((float) (mc.mouse.getScaledX(mc.getWindow()) - cx) / 120f, -1, 1);
            gy = MathHelper.clamp((float) (mc.mouse.getScaledY(mc.getWindow()) - cy) / 90f, -1, 1);
        } else {
            if (t != null && mc.player != null) {
                double dx = t.getX() - mc.player.getX(), dz = t.getZ() - mc.player.getZ(), dy = t.getEyeY() - mc.player.getEyeY();
                float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90;
                float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
                tx = MathHelper.clamp(MathHelper.wrapDegrees(yaw - mc.player.getYaw()) / 45f, -1, 1);
                ty = MathHelper.clamp((pitch - mc.player.getPitch()) / 35f, -1, 1);
            }
            gx += (tx - gx) * 0.12f;
            gy += (ty - gy) * 0.12f;
        }
        var c = WibexHud.config;
        long b = System.currentTimeMillis() % Math.max(1000, c.blinkPause * 1000L);
        float open = b < c.blinkMs ? Math.abs(b - c.blinkMs / 2f) / (c.blinkMs / 2f) : 1; // моргание
        LIVE.draw(ctx, gx, gy, open);
    }

    // тот же глаз крупно и неподвижно, в тех же размерах W x H
    static void big(DrawContext ctx) { BIG.draw(ctx, 0, 0, 1); }

    private static final Picture LIVE = new Picture("eye_live"), BIG = new Picture("eye_big");
    private static final int[][] DIGITS = {{7, 5, 5, 5, 7}, {2, 6, 2, 2, 7}};

    // Глаз рисуется в картинку 336x276: каждая цифра 3x5 пикселей, поэтому не расплывается
    private static class Picture {
        private final Identifier id;
        private NativeImage img;
        private NativeImageBackedTexture texture;
        private String last = "";

        Picture(String name) { id = Identifier.of("wibexhud", name); }

        void draw(DrawContext ctx, float lookX, float lookY, float open) {
            if (texture == null) {
                img = new NativeImage(336, 276, true);
                texture = new NativeImageBackedTexture(() -> "eye", img);
                MinecraftClient.getInstance().getTextureManager().registerTexture(id, texture);
            }
            var c = WibexHud.config;
            String key = Math.round(lookX * 60) + " " + Math.round(lookY * 60) + " " + Math.round(open * 20)
                    + c.eyeColor + c.irisColor + c.pupilColor;
            if (!key.equals(last)) { // перерисовываем, только когда что-то изменилось
                last = key;
                fill(0, 0, 336, 276, 0);
                render(lookX, lookY, open, WibexHud.color(c.eyeColor, 255), WibexHud.color(c.irisColor, 255),
                        WibexHud.color(c.pupilColor, 255));
                texture.upload();
            }
            ctx.drawTexture(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0f, 0f, W, H, W, H);
        }

        private void fill(int x, int y, int w, int h, int color) {
            for (int i = x; i < x + w; i++)
                for (int j = y; j < y + h; j++) img.setColorArgb(i, j, color);
        }

        private void render(float lookX, float lookY, float open, int eye, int iris, int pupil) {
            int n = 0;
            for (int row = 0; row < 46; row++)
                for (int col = 0; col < 84; col++) {
                    float x = (col + 0.5f) / 84 * 2 - 1, y = (row + 0.5f) / 46 * 2 - 1;
                    int color = pixel(x, y, col, row, lookX, lookY, open, eye, iris, pupil);
                    if (color == 0) continue;
                    float ex = x / 0.9f, arc = Math.max(0, 1 - ex * ex);
                    boolean ball = Math.abs(ex) < 1 && y > -0.56f * (float) Math.pow(arc, 0.7) * open
                            && y < 0.44f * (float) Math.pow(arc, 0.9) * open;
                    // приглушённая подложка даёт цельную форму, цифры поверх яркие
                    if (ball) fill(col * 4, row * 6, 4, 6, color & 0xFFFFFF | 0x66000000);
                    int digit = BITS.charAt(n++ % BITS.length()) - '0';
                    for (int gy2 = 0; gy2 < 5; gy2++)
                        for (int gx2 = 0; gx2 < 3; gx2++)
                            if ((DIGITS[digit][gy2] & (4 >> gx2)) != 0) img.setColorArgb(col * 4 + gx2, row * 6 + gy2, color);
                }
        }
    }

    // сетка cols x rows, клетка 6x8 единиц; одинаковые цвета в строке рисуются одним куском
    static void paint(DrawContext ctx, int cols, int rows, float lookX, float lookY, float open, int eye, int iris, int pupil) {
        var font = MinecraftClient.getInstance().textRenderer;
        StringBuilder run = new StringBuilder();
        int n = 0;
        for (int row = 0; row < rows; row++) {
            int color = 0, start = 0;
            for (int col = 0; col <= cols; col++) {
                int next = col == cols ? 0 : pixel((col + 0.5f) / cols * 2 - 1, (row + 0.5f) / rows * 2 - 1,
                        col, row, lookX, lookY, open, eye, iris, pupil);
                if (next != color) {
                    if (color != 0) ctx.drawText(font, run.toString(), start * 6, row * 8, color, false);
                    run.setLength(0);
                    color = next;
                    start = col;
                }
                if (next != 0) run.append(secret ? BITS.charAt(n++ % BITS.length()) : (col * 7 + row * 5 + col * row) % 3 == 0 ? '1' : '0');
            }
        }
    }

    private static int pixel(float x, float y, int col, int row, float lx, float ly, float open, int eye, int iris, int pupil) {
        float ex = x / 0.9f, arc = Math.max(0, 1 - ex * ex), side = x > 0 ? 1 : -1;
        float top = -0.56f * (float) Math.pow(arc, 0.7) * open, bottom = 0.44f * (float) Math.pow(arc, 0.9) * open;
        if (Math.abs(ex) < 1 && y > top && y < bottom) {
            float dx = x - lx * 0.34f, dy = (y - (ly * 0.14f - 0.03f)) * 0.72f;
            float r = (float) Math.sqrt(dx * dx + dy * dy), shadow = y - top < 0.13f ? 0.55f : 1;
            if (Math.hypot(dx - 0.1, dy + 0.1) < 0.058) return 0xFFF0F0F0; // блик
            if (Math.hypot(dx + 0.09, dy - 0.09) < 0.028) return shade(eye, 0.9f);
            if (r < 0.11f) return pupil;
            if (r < 0.135f) return shade(iris, 0.4f * shadow);
            if (r < 0.31f) { // волокна радужки
                double a = Math.atan2(dy, dx);
                float f = (float) (0.68 + 0.32 * Math.sin(a * 26 + Math.sin(a * 7) * 2 + r * 20));
                if (r > 0.16f && r < 0.2f) f *= 1.3f;
                return shade(iris, f * shadow);
            }
            if (r < 0.35f) return shade(iris, 0.3f * shadow);
            if (ex > 0.83f) return shade(0xFF788C, 0.75f * shadow);
            if (Math.abs(ex) > 0.42f && Math.sin(y * 38 + x * 11 + Math.sin(x * 23)) > 0.93) return shade(0xC8323C, shadow);
            return shade(eye, (0.82f - Math.abs(ex) * 0.42f) * shadow);
        }
        if (Math.abs(ex) < 1.04f) {
            if (Math.abs(y - top) < 0.07f) return shade(eye, 1);
            if (Math.abs(y - bottom) < 0.045f) return shade(eye, 0.75f);
            float d = top - y;
            if (d > 0 && d < 0.08f + 0.2f * arc && frac((x - side * d * 0.55f) * 11) < 0.24f) return shade(eye, 0.85f - d * 1.8f);
            d = y - bottom;
            if (d > 0 && d < 0.09f && frac((x - side * d * 0.5f) * 13) < 0.2f) return shade(eye, 0.45f);
        }
        if (Math.abs(ex) < 0.92f && Math.abs(y - (top - 0.33f)) < 0.03f) return shade(eye, 0.32f);
        if (Math.abs(x) < 0.9f && Math.abs(y - (-0.9f + 0.14f * x * x)) < 0.075f && (col + row * 2) % 3 != 0) return shade(eye, 0.42f); // бровь
        return 0;
    }

    private static float frac(float v) { return v - (float) Math.floor(v); }

    private static int shade(int c, float f) {
        int r = Math.max(0, Math.min(255, (int) ((c >> 16 & 255) * f))) & 0xF0;
        int g = Math.max(0, Math.min(255, (int) ((c >> 8 & 255) * f))) & 0xF0;
        int b = Math.max(0, Math.min(255, (int) ((c & 255) * f))) & 0xF0;
        return 0xFF000000 | r << 16 | g << 8 | b | 0x080808;
    }
}
