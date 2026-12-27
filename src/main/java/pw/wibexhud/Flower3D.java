package pw.wibexhud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;

import java.io.InputStream;
import java.util.*;

// Цветы из текстур самой игры (и твоего ресурспака), объёмные, из 0 и 1
public class Flower3D {
    static final int W = 134, H = 134, COLS = 64, ROWS = 48;

    // название;вид;текстуры  (0 крест как в игре, 1 высокий: низ,верх[,лицо], 2 плоский спрайт, 3 куб на стебле)
    static final String[] FLOWERS = {
            "Одуванчик;0;block/dandelion", "Мак;0;block/poppy", "Синяя орхидея;0;block/blue_orchid",
            "Лук (аллиум);0;block/allium", "Хаустония;0;block/azure_bluet", "Красный тюльпан;0;block/red_tulip",
            "Оранжевый тюльпан;0;block/orange_tulip", "Белый тюльпан;0;block/white_tulip",
            "Розовый тюльпан;0;block/pink_tulip", "Нивяник;0;block/oxeye_daisy", "Василёк;0;block/cornflower",
            "Ландыш;0;block/lily_of_the_valley", "Роза визера;0;block/wither_rose", "Факелоцвет;0;block/torchflower",
            "Подсолнух;1;block/sunflower_bottom;block/sunflower_top;block/sunflower_front",
            "Сирень;1;block/lilac_bottom;block/lilac_top", "Розовый куст;1;block/rose_bush_bottom;block/rose_bush_top",
            "Пион;1;block/peony_bottom;block/peony_top",
            "Кувшинник;1;block/pitcher_crop_bottom_stage_4;block/pitcher_crop_top_stage_4",
            "Розовые лепестки;2;item/pink_petals", "Открытый глазоцвет;0;block/open_eyeblossom",
            "Закрытый глазоцвет;0;block/closed_eyeblossom", "Полевые цветы;2;item/wildflowers",
            "Споровый цветок;0;block/spore_blossom", "Цветок хоруса;3;block/chorus_flower;block/chorus_plant",
            "Цветок кактуса;0;block/cactus_flower"};

    private record Point(float x, float y, float z, int rgb, float light) {}
    private static final Map<Integer, List<Point>> CACHE = new HashMap<>();
    private static final char[] chars = new char[COLS * ROWS];
    private static final int[] colors = new int[COLS * ROWS];
    private static final float[] depth = new float[COLS * ROWS];
    private static final long START = System.currentTimeMillis();

    static String name(int i) { return FLOWERS[i].substring(0, FLOWERS[i].indexOf(';')); }

    private static NativeImage texture(String path) {
        var res = MinecraftClient.getInstance().getResourceManager()
                .getResource(Identifier.ofVanilla("textures/" + path + ".png"));
        if (res.isEmpty()) return null;
        try (InputStream in = res.get().getInputStream()) { return NativeImage.read(in); }
        catch (Exception ex) { return null; }
    }

    // кладёт текстуру на плоскость: начало (ox,oy,oz), ширина вдоль (ux,uz) или вглубь для крышки куба
    private static void plane(List<Point> out, NativeImage img, float ox, float oy, float oz,
                              float ux, float uz, float size, float light, boolean flat) {
        if (img == null) return;
        int w = img.getWidth();
        int steps = w * Math.max(1, 64 / w);
        for (int i = 0; i < steps; i++)
            for (int j = 0; j < steps; j++) {
                float u = (i + 0.5f) / steps, v = (j + 0.5f) / steps;
                int argb = img.getColorArgb((int) (u * w), (int) (v * w)); // первый кадр анимации
                if ((argb >>> 24) < 128) continue;
                float a = (u - 0.5f) * size;
                if (flat) out.add(new Point(ox + a, oy, oz + (v - 0.5f) * size, argb & 0xFFFFFF, light));
                else out.add(new Point(ox + ux * a, oy + (0.5f - v) * size, oz + uz * a, argb & 0xFFFFFF, light));
            }
    }

    // две скрещенные плоскости, как растение в мире
    private static void cross(List<Point> out, NativeImage img, float y, float size) {
        float k = 0.7071f;
        plane(out, img, 0, y, 0, k, k, size, 1.05f, false);
        plane(out, img, 0, y, 0, k, -k, size, 0.85f, false);
    }

    private static void cube(List<Point> out, NativeImage img, float y, float s) {
        float h = s / 2;
        plane(out, img, 0, y, h, 1, 0, s, 0.9f, false);
        plane(out, img, 0, y, -h, 1, 0, s, 0.9f, false);
        plane(out, img, h, y, 0, 0, 1, s, 0.7f, false);
        plane(out, img, -h, y, 0, 0, 1, s, 0.7f, false);
        plane(out, img, 0, y + h, 0, 0, 0, s, 1.1f, true);
    }

    private static List<Point> build(int index) {
        String[] p = FLOWERS[index].split(";");
        List<Point> out = new ArrayList<>();
        NativeImage first = texture(p[2]);
        switch (p[1]) {
            case "0" -> cross(out, first, 0, 1.7f);
            case "1" -> {
                NativeImage top = texture(p[3]);
                cross(out, first, -0.55f, 1.1f);
                cross(out, top, 0.55f, 1.1f);
                if (p.length > 4) { // большая голова подсолнуха
                    NativeImage face = texture(p[4]);
                    plane(out, face, 0, 0.62f, 0.14f, 1, 0, 1.15f, 1.1f, false);
                    if (face != null) face.close();
                }
                if (top != null) top.close();
            }
            case "2" -> {
                plane(out, first, 0, 0, 0.02f, 1, 0, 1.6f, 1.05f, false);
                plane(out, first, 0, 0, -0.02f, 1, 0, 1.6f, 0.8f, false);
            }
            default -> {
                NativeImage stem = texture(p[3]);
                cube(out, stem, -0.55f, 0.35f);
                cube(out, stem, -0.2f, 0.35f);
                cube(out, first, 0.4f, 0.85f);
                if (stem != null) stem.close();
            }
        }
        if (first != null) first.close();
        return out;
    }

    static void draw(DrawContext ctx) {
        long time = System.currentTimeMillis() - START;
        var c = WibexHud.config;
        int index = Math.floorMod(c.flower + (c.flowerCycle ? (int) (time / 12000) : 0), FLOWERS.length);
        float cos = (float) Math.cos(time / 1800.0), sin = (float) Math.sin(time / 1800.0);
        Arrays.fill(colors, 0);
        Arrays.fill(depth, -100);

        for (Point p : CACHE.computeIfAbsent(index, Flower3D::build)) {
            float rx = p.x() * cos - p.z() * sin, rz = p.x() * sin + p.z() * cos;
            float ry = p.y() * 0.94f + rz * 0.34f, d = rz * 0.94f - p.y() * 0.34f; // чуть смотрим сверху
            float persp = 4f / (4f - d);
            int col = (int) ((W / 2f + rx * persp * W * 0.48f) * COLS / W);
            int row = (int) ((H / 2f - ry * persp * H * 0.48f) * ROWS / H);
            if (col < 0 || col >= COLS || row < 0 || row >= ROWS) continue;
            int cell = row * COLS + col;
            if (d <= depth[cell]) continue;
            depth[cell] = d;
            float f = p.light() * (0.95f + d * 0.15f);
            int r = Math.min(255, (int) ((p.rgb() >> 16 & 255) * f)) & 0xF0;
            int g = Math.min(255, (int) ((p.rgb() >> 8 & 255) * f)) & 0xF0;
            int b = Math.min(255, (int) ((p.rgb() & 255) * f)) & 0xF0;
            colors[cell] = 0xFF000000 | r << 16 | g << 8 | b | 0x080808;
            chars[cell] = (col * 7 + row * 13) % 3 == 0 ? '1' : '0';
        }

        ctx.fill(0, 0, W, H, 0xFF000000);
        var font = MinecraftClient.getInstance().textRenderer;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().scale(0.35f, 0.35f);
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
}
