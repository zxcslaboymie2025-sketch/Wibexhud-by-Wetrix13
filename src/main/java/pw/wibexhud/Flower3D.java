package pw.wibexhud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.Random;

// Раскрытый объёмный цветок из 0 и 1 крутится на чёрном фоне
public class Flower3D {
    static final int COLS = 56, ROWS = 42, W = COLS * 3, H = ROWS * 4;

    // layout: 0 один бутон, 1 шар, 2 соцветие столбиком, 3 россыпь
    // название;layout;лепестков;слоёв;длина;ширина;угол;изгиб;цвет;край;середина;размер середины
    static final String[] FLOWERS = {
            "Одуванчик;0;22;4;0.9;0.07;30;0.1;E0A800;FFEB3B;FFC107;0.18",
            "Мак;0;5;2;0.9;0.55;25;0.35;8E1010;F44336;212121;0.2",
            "Синяя орхидея;3;5;1;0.45;0.22;15;0.1;0277BD;4FC3F7;FFF59D;0.07",
            "Лук (аллиум);1;5;1;0.2;0.1;30;0.05;7B1FA2;E1A3F0;CE93D8;0.04",
            "Хаустония;3;4;1;0.35;0.22;15;0.05;CFD8DC;FFFFFF;FFEB3B;0.08",
            "Красный тюльпан;0;6;1;1.0;0.42;68;-0.15;8E1010;EF4444;FFEB3B;0.08",
            "Оранжевый тюльпан;0;6;1;1.0;0.42;68;-0.15;BF4B00;FB923C;FFEB3B;0.08",
            "Белый тюльпан;0;6;1;1.0;0.42;68;-0.15;A7B89A;FFFFFF;FFEB3B;0.08",
            "Розовый тюльпан;0;6;1;1.0;0.42;68;-0.15;AD4A7A;F9A8D4;FFEB3B;0.08",
            "Нивяник;0;16;2;0.95;0.14;12;0.1;B0BEC5;FFFFFF;FFC107;0.25",
            "Василёк;0;12;3;0.85;0.14;35;0.2;1A237E;5C8DF6;7E57C2;0.15",
            "Ландыш;2;6;1;0.22;0.14;70;-0.2;C8E6C9;FFFFFF;FFF9C4;0.03",
            "Роза визера;0;7;4;0.85;0.45;40;0.3;0B0B0B;455A64;263238;0.14",
            "Факелоцвет;0;7;3;1.0;0.2;70;0.15;6A1B9A;FF9800;FFEB3B;0.12",
            "Подсолнух;0;24;2;1.0;0.11;8;0.05;F9A825;FFEB3B;5D4037;0.42",
            "Сирень;2;4;1;0.2;0.13;20;0.05;8E5AA8;E1BEE7;FFF59D;0.03",
            "Розовый куст;3;5;4;0.45;0.28;40;0.3;7F0000;E53935;B71C1C;0.05",
            "Пион;0;8;5;0.95;0.48;35;0.3;C2185B;F8BBD0;FFE082;0.1",
            "Кувшинник;0;5;2;1.1;0.34;72;0.25;1E5AA8;7DD3FC;A855F7;0.14",
            "Розовые лепестки;3;5;1;0.38;0.24;12;0.05;EC6FA8;FFD1E6;FFEB3B;0.07",
            "Открытый глазоцвет;0;8;2;0.9;0.2;20;0.1;9E9E9E;F5F5F5;FF8F00;0.28",
            "Закрытый глазоцвет;0;8;2;0.8;0.3;82;-0.3;37474F;B0BEC5;78909C;0.06",
            "Полевые цветы;3;6;1;0.36;0.18;20;0.1;FBC02D;FFF59D;FF8F00;0.08",
            "Споровый цветок;0;5;2;1.1;0.5;-12;-0.1;AD1457;F48FB1;81C784;0.22",
            "Цветок хоруса;1;4;1;0.24;0.16;45;0.1;4A235A;D7BDE2;F4ECF7;0.05",
            "Цветок кактуса;0;10;3;0.85;0.26;45;0.2;AD1457;FF80AB;FFEB3B;0.14"};

    private static final char[] chars = new char[COLS * ROWS];
    private static final int[] colors = new int[COLS * ROWS];
    private static final float[] depth = new float[COLS * ROWS];
    private static float spinCos, spinSin;
    private static int frameSeed;
    private static final long START = System.currentTimeMillis();

    static String name(int i) { return FLOWERS[i].substring(0, FLOWERS[i].indexOf(';')); }

    static void draw(DrawContext ctx) {
        long time = System.currentTimeMillis() - START;
        var c = WibexHud.config;
        int index = Math.floorMod(c.flower + (c.flowerCycle ? (int) (time / 12000) : 0), FLOWERS.length);
        String[] p = FLOWERS[index].split(";");
        float open = 1, size = 1;
        spinCos = (float) Math.cos(time / 2200.0);
        spinSin = (float) Math.sin(time / 2200.0);
        frameSeed = 0;
        java.util.Arrays.fill(colors, 0);
        java.util.Arrays.fill(depth, -100);

        int layout = Integer.parseInt(p[1]);
        Random r = new Random(index * 31L);
        if (layout == 0) head(p, 0, 0, 0, size, open);
        else if (layout == 1)
            for (int i = 0; i < 45; i++) { // точки по сфере
                float y = 1 - 2 * (i + 0.5f) / 45, rad = (float) Math.sqrt(1 - y * y), a = i * 2.39996f;
                head(p, (float) Math.cos(a) * rad * 0.7f * size, y * 0.7f * size, (float) Math.sin(a) * rad * 0.7f * size, size, open);
            }
        else if (layout == 2)
            for (int i = 0; i < 22; i++) {
                float s = i / 21f, a = i * 2.4f, rad = (0.15f + 0.3f * (float) Math.sin(s * 3)) * size;
                head(p, (float) Math.cos(a) * rad, (s * 1.7f - 0.85f) * size, (float) Math.sin(a) * rad, size, open);
            }
        else
            for (int i = 0; i < 5; i++) {
                float a = i * 1.2566f, rad = i == 0 ? 0 : 0.7f * size;
                head(p, (float) Math.cos(a) * rad, i == 0 ? 0.3f : r.nextFloat() * 0.3f - 0.15f, (float) Math.sin(a) * rad, size, open);
            }

        ctx.fill(0, 0, W, H, 0xFF000000);
        var font = MinecraftClient.getInstance().textRenderer;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().scale(0.5f, 0.5f);
        StringBuilder run = new StringBuilder();
        for (int row = 0; row < ROWS; row++) {
            int color = 0, start = 0;
            for (int col = 0; col <= COLS; col++) {
                int next = col == COLS ? 0 : colors[row * COLS + col];
                if (next != color) {
                    if (color != 0) ctx.drawText(font, run.toString(), start * 6, row * 8, color, false);
                    run.setLength(0);
                    color = next;
                    start = col;
                }
                if (next != 0) run.append(chars[row * COLS + col]);
            }
        }
        ctx.getMatrices().popMatrix();
    }

    private static void head(String[] p, float ox, float oy, float oz, float size, float open) {
        int petals = Integer.parseInt(p[2]), layers = Integer.parseInt(p[3]);
        float length = Float.parseFloat(p[4]) * size, width = Float.parseFloat(p[5]) * size;
        float angle = Float.parseFloat(p[6]), curl = Float.parseFloat(p[7]);
        int base = Integer.parseInt(p[8], 16), tip = Integer.parseInt(p[9], 16), middle = Integer.parseInt(p[10], 16);
        float core = Float.parseFloat(p[11]) * size;
        boolean small = !p[1].equals("0");
        int su = small ? 6 : 16, sv = small ? 4 : 9;

        for (int l = 0; l < layers; l++) {
            float shrink = 1 - 0.6f * l / layers;
            double elev = Math.toRadians(86 - (86 - angle) * open + l * open * (78 - angle) / layers);
            float ce = (float) Math.cos(elev), se = (float) Math.sin(elev);
            for (int j = 0; j < petals; j++) {
                double a = 2 * Math.PI * j / petals + l * 0.62;
                float ca = (float) Math.cos(a), sa = (float) Math.sin(a);
                for (int i = 0; i <= su; i++) {
                    float u = (float) i / su;
                    for (int k = 0; k <= sv; k++) {
                        float v = 2f * k / sv - 1;
                        float side = v * width * shrink * (float) Math.sin(Math.PI * (0.08 + u * 0.88));
                        float out = u * length * shrink * ce - curl * u * u * length * se + core * 0.5f;
                        float up = u * length * shrink * se + curl * u * u * length * ce + v * v * width * 0.25f;
                        float light = 0.75f + 0.25f * u - 0.2f * (1 - Math.abs(v)) * (1 - u) - 0.04f * l;
                        if (Math.abs(v) > 0.85f) light += 0.2f;
                        point(ox + ca * out - sa * side, oy + up - length * 0.3f, oz + sa * out + ca * side, mix(base, tip, u), light);
                    }
                }
            }
        }
        int dots = small ? 8 : 160;
        for (int i = 0; i < dots; i++) { // серединка
            float rad = core * (float) Math.sqrt((i + 0.5f) / dots), a = i * 2.39996f;
            float y = (core - rad) * 0.7f - length * 0.25f + core * 0.3f;
            point(ox + (float) Math.cos(a) * rad, oy + y, oz + (float) Math.sin(a) * rad, middle, i % 3 == 0 ? 1.15f : 0.85f);
        }
    }

    private static void point(float x, float y, float z, int rgb, float light) {
        int seed = frameSeed++;
        float rx = x * spinCos - z * spinSin, rz = x * spinSin + z * spinCos;
        float ry = y * 0.82f + rz * 0.57f, d = rz * 0.82f - y * 0.57f; // наклон к зрителю
        float persp = 3.2f / (3.2f - d);
        int col = Math.round(COLS / 2f + rx * persp * COLS * 0.4f);
        int row = Math.round(ROWS / 2f - ry * persp * ROWS * 0.4f);
        if (col < 0 || col >= COLS || row < 0 || row >= ROWS) return;
        int cell = row * COLS + col;
        if (d <= depth[cell]) return;
        depth[cell] = d;
        float f = Math.max(0.25f, Math.min(1.25f, light * (0.85f + d * 0.25f)));
        // цвета округляются, чтобы соседние клетки рисовались одной строкой
        int red = Math.min(255, (int) ((rgb >> 16 & 255) * f)) & 0xE0;
        int green = Math.min(255, (int) ((rgb >> 8 & 255) * f)) & 0xE0;
        int blue = Math.min(255, (int) ((rgb & 255) * f)) & 0xE0;
        colors[cell] = 0xFF000000 | (red | 16) << 16 | (green | 16) << 8 | (blue | 16);
        chars[cell] = (col * 7 + row * 13) % 3 == 0 ? '1' : '0';
    }

    private static int mix(int a, int b, float t) {
        int r = (int) ((a >> 16 & 255) * (1 - t) + (b >> 16 & 255) * t);
        int g = (int) ((a >> 8 & 255) * (1 - t) + (b >> 8 & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return r << 16 | g << 8 | bl;
    }
}
