package pw.wibexhud;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.nio.file.*;
import java.util.*;

import static pw.wibexhud.Cosmetic.*;

public class Cosmetics {
    static final Path DIR = WibexHud.DIR.resolve("cosmetics");
    static final Gson GSON = new GsonBuilder().create();
    static final Map<String, Cosmetic> ALL = new LinkedHashMap<>();

    // куда и насколько сдвинуто украшение на теле
    static class Place { float x, y, z, scale = 1; }

    static void load() {
        ALL.clear();
        builtins();
        try {
            Files.createDirectories(DIR);
            try (var files = Files.list(DIR)) {
                files.filter(f -> f.toString().endsWith(".json")).forEach(Cosmetics::read);
            }
        } catch (Exception ex) { ex.printStackTrace(); }
    }

    static Cosmetic read(Path file) {
        try {
            Cosmetic c = GSON.fromJson(Files.readString(file), Cosmetic.class);
            // чужой файл: проверяем, чтобы битая модель не уронила игру
            int points = 0;
            for (var p : c.parts) {
                points += p.v.size();
                for (float[] v : p.v) if (v.length != 3) return null;
                for (int[] face : p.f) for (int i : face) if (i < 0 || i >= p.v.size()) return null;
            }
            if (points > 30000 || c.name == null || c.colors == null) return null;
            ALL.put(c.name, c);
            return c;
        } catch (Exception ex) { return null; }
    }

    static void save(Cosmetic c) {
        try {
            Files.createDirectories(DIR);
            String file = c.name.replaceAll("[^\\p{L}\\p{N}_ -]", "_");
            Files.writeString(DIR.resolve(file + ".json"), GSON.toJson(c));
            ALL.put(c.name, c);
        } catch (Exception ex) { ex.printStackTrace(); }
    }

    static Place place(String name) { return WibexHud.config.placed.computeIfAbsent(name, k -> new Place()); }

    static int color(Cosmetic c, int slot) {
        String hex = WibexHud.config.cosmeticColors.get(c.name + ":" + slot);
        if (hex == null) hex = slot >= 0 && slot < c.colors.size() ? c.colors.get(slot) : "FFFFFF";
        return WibexHud.color(hex, 255);
    }

    private static Cosmetic make(String name, String slot, String... colors) {
        Cosmetic c = new Cosmetic();
        c.name = name;
        c.slot = slot;
        c.colors = new ArrayList<>(List.of(colors));
        ALL.put(name, c);
        return c;
    }

    private static Part anim(Part p, String anim) { p.anim = anim; return p; }

    // перо: сужающийся лепесток и стержень посередине
    private static void feather(Cosmetic c, String anim, int color, int shaft, float x, float y, float z,
                                float len, float wide, float angle) {
        Part p = poly(color, z, x, y, x + wide * 0.55f, y - len * 0.2f, x + wide * 0.6f, y - len * 0.6f,
                x + wide * 0.3f, y - len * 0.88f, x, y - len, x - wide * 0.35f, y - len * 0.85f,
                x - wide * 0.5f, y - len * 0.55f, x - wide * 0.45f, y - len * 0.18f);
        Part line = poly(shaft, z + 0.08f, x - 0.1f, y, x + 0.1f, y, x + 0.03f, y - len * 0.85f, x - 0.03f, y - len * 0.85f);
        for (Part part : new Part[]{p, line}) {
            double a = Math.toRadians(angle), cos = Math.cos(a), sin = Math.sin(a);
            for (float[] q : part.v) {
                double dx = q[0] - x, dy = q[1] - y;
                q[0] = (float) (x + dx * cos - dy * sin);
                q[1] = (float) (y + dx * sin + dy * cos);
            }
            c.parts.add(anim(part, anim));
        }
    }

    private static void angelWing(Cosmetic c, int side, int main, int tips) {
        String anim = side < 0 ? "flapL" : "flapR";
        // кость крыла идёт вверх и в стороны, перья свисают с неё в четыре слоя
        float[][] bone = {{1.5f, -2}, {6, 4}, {11, 7.5f}, {17, 6}, {21, 2}};
        float[] lengths = {13, 9, 6, 3.6f};
        for (int layer = 0; layer < 4; layer++)
            for (int i = 0; i <= 16 - layer; i++) {
                float t = i / 16f * (bone.length - 1);
                int k = Math.min(bone.length - 2, (int) t);
                float x = side * (bone[k][0] + (bone[k + 1][0] - bone[k][0]) * (t - k));
                float y = bone[k][1] + (bone[k + 1][1] - bone[k][1]) * (t - k) - layer * 0.5f;
                float len = lengths[layer] * (0.45f + 0.55f * (float) Math.sin(0.4f + i / 16f * 2.3f));
                feather(c, anim, layer == 0 && i % 2 == 0 ? tips : main, layer == 0 ? main : tips, x, y,
                        2.5f + layer * 0.3f + i * 0.012f, len, 2.3f - layer * 0.2f, side * (2 + i * 3.2f));
            }
        for (int i = 0; i + 1 < bone.length; i++) { // округлая передняя кромка
            for (int k = 0; k < 4; k++) {
                float t = k / 4f;
                c.parts.add(anim(sphere(main, side * (bone[i][0] + (bone[i + 1][0] - bone[i][0]) * t),
                        bone[i][1] + (bone[i + 1][1] - bone[i][1]) * t, 3.6f, 1.15f - i * 0.18f), anim));
            }
        }
    }

    // сужающаяся объёмная кость между двумя точками
    private static void bone(Cosmetic c, String anim, int color, float x1, float y1, float x2, float y2, float r1, float r2) {
        Part p = lathe(color, 0, 0, 0, 6, new float[]{0, r1}, new float[]{1, r2});
        float dx = x2 - x1, dy = y2 - y1, n = (float) Math.hypot(dx, dy);
        for (float[] q : p.v) {
            float along = q[1], across = q[0];
            q[0] = x1 + dx * along - dy / n * across;
            q[1] = y1 + dy * along + dx / n * across;
            q[2] += 3.1f;
        }
        c.parts.add(anim(p, anim));
    }

    private static void demonWing(Cosmetic c, int side, int skin, int boneColor) {
        String anim = side < 0 ? "flapL" : "flapR";
        float[][] tips = {{22, 9}, {21, -5}, {15, -12}, {8, -13}, {2, -8}};
        for (int i = 0; i + 1 < tips.length; i++) { // перепонки с вырезами между пальцами
            float[] a = tips[i], b = tips[i + 1];
            float mx = (a[0] + b[0]) / 2 * 0.86f + 10 * 0.14f, my = (a[1] + b[1]) / 2 * 0.8f + 8 * 0.2f;
            c.parts.add(anim(poly(skin, 2.7f + i * 0.06f, side * 10, 8, side * a[0], a[1], side * (a[0] + mx) / 2, (a[1] + my) / 2 + 0.6f,
                    side * mx, my, side * (b[0] + mx) / 2, (b[1] + my) / 2 + 0.6f, side * b[0], b[1]), anim));
            // прожилка на перепонке
            bone(c, anim, boneColor, side * 10, 8, side * mx, my, 0.18f, 0.05f);
        }
        c.parts.add(anim(poly(skin, 2.6f, side * 2, -2, side * 10, 8, side * 2, -8), anim));
        bone(c, anim, boneColor, side * 1.5f, -2, side * 10, 8, 1.1f, 0.8f);
        for (int i = 0; i < 4; i++) {
            bone(c, anim, boneColor, side * 10, 8, side * tips[i][0], tips[i][1], 0.65f, 0.15f);
            c.parts.add(anim(sphere(boneColor, side * tips[i][0], tips[i][1], 3.1f, 0.35f), anim));
        }
        c.parts.add(anim(sphere(boneColor, side * 10, 8, 3.1f, 1), anim));
        bone(c, anim, boneColor, side * 10, 8, side * 9, 13, 0.6f, 0.04f); // коготь
    }

    private static void horn(Cosmetic c, int side, int color, int tip) {
        float x = side * 2.4f, y = 7.6f, z = -1.5f;
        for (int i = 0; i < 11; i++) {
            float t = i / 11f, r = 1.45f * (1 - t) + 0.1f;
            float nx = x + side * (0.62f - t * 0.55f), ny = y + 0.35f + t * 0.75f, nz = z + t * 0.25f;
            Part seg = lathe(i > 7 ? tip : color, x, y, z, 10, new float[]{0, r}, new float[]{ny - y, r * 0.86f});
            for (int k = 10; k < 20; k++) { seg.v.get(k)[0] += nx - x; seg.v.get(k)[2] += nz - z; }
            c.parts.add(seg);
            if (i % 2 == 0 && i < 8) c.parts.add(lathe(tip, x, y - 0.1f, z, 10, new float[]{0, r * 1.08f}, new float[]{0.22f, r * 1.08f}));
            x = nx;
            y = ny;
            z = nz;
        }
    }

    // молния: лента и зубчики
    private static void zipper(Cosmetic c, int color, float y, float z, float width) {
        for (float x = -width / 2; x <= width / 2; x += 0.45f) c.parts.add(box(color, x, y, z, 0.24f, 0.34f, 0.18f));
    }

    private static void straps(Cosmetic c, int color) {
        for (int s = -1; s <= 1; s += 2) {
            c.parts.add(soft(color, s * 2.9f, -5, -2.35f, 1.5f, 10, 0.6f));
            c.parts.add(soft(color, s * 2.9f, 0.15f, 0, 1.5f, 0.6f, 5));
            c.parts.add(soft(color, s * 2.9f, -10.3f, 0.2f, 1.2f, 0.5f, 5));
        }
    }

    private static void builtins() {
        Cosmetic b = make("Рюкзак с клапаном", "body", "E8E8E8", "161616", "3A3A3A", "F5F5F5");
        b.parts.add(soft(0, 0, -6.4f, 4.6f, 8.2f, 10.6f, 4.8f));
        b.parts.add(soft(1, 0, -11.2f, 4.65f, 8.5f, 2, 5.1f));
        b.parts.add(soft(1, 0, -2.6f, 4.85f, 8.6f, 4.8f, 5.5f));
        b.parts.add(soft(0, 0, -8.5f, 7.4f, 6.2f, 4.2f, 1.6f));
        b.parts.add(box(1, 0, -6.4f, 8.2f, 6.2f, 0.9f, 0.3f));
        zipper(b, 2, -7.1f, 8.3f, 5);
        for (int s = -1; s <= 1; s += 2) {
            b.parts.add(box(1, s * 2.1f, -6.6f, 8.35f, 0.9f, 6.4f, 0.3f));
            b.parts.add(soft(2, s * 2.1f, -4.7f, 8.6f, 1.8f, 1.5f, 0.7f));
            b.parts.add(box(1, s * 2.1f, -4.7f, 9, 0.5f, 0.8f, 0.15f));
            b.parts.add(soft(0, s * 4.7f, -8, 4.6f, 1.9f, 6, 3.8f));
            b.parts.add(box(2, s * 5.66f, -5.8f, 4.6f, 0.15f, 0.3f, 2.8f));
            b.parts.add(box(1, s * 5.66f, -8.4f, 3.9f, 0.1f, 3.6f, 0.35f));
            b.parts.add(box(1, s * 5.66f, -8.4f, 5.1f, 0.1f, 3, 0.35f));
        }
        for (float x = -3.6f; x <= 3.6f; x += 0.8f) b.parts.add(box(2, x, -4.7f, 7.65f, 0.4f, 0.12f, 0.1f));
        b.parts.add(box(1, 0, -9.4f, 8.35f, 2.2f, 1.5f, 0.25f));
        for (int i = 0; i < 3; i++) b.parts.add(box(3, -0.1f, -9 - i * 0.4f, 8.52f, 1.5f - i * 0.2f, 0.18f, 0.08f));
        b.parts.add(torus(2, 0, 0.3f, 4, 1.4f, 0.3f));
        straps(b, 1);

        Cosmetic u = make("Рюкзак городской", "body", "151515", "222222", "555555");
        u.parts.add(soft(0, 0, -7, 4.5f, 8.6f, 9.6f, 4.6f));
        u.parts.add(soft(0, 0, -2.4f, 4.3f, 7.4f, 3.6f, 3.9f));
        u.parts.add(soft(1, 0, -8.8f, 7.3f, 7.2f, 4.8f, 1.8f));
        u.parts.add(soft(1, 0, -6.3f, 7.7f, 7.3f, 1.4f, 1.5f));
        zipper(u, 2, -7.2f, 8.3f, 6);
        zipper(u, 2, -2.6f, 6.3f, 5);
        for (int s = -1; s <= 1; s += 2) {
            u.parts.add(soft(1, s * 4.4f, -8.6f, 4.5f, 0.8f, 5, 3.4f));
            u.parts.add(box(2, s * 0.7f, -3.6f, 6.45f, 0.35f, 1.8f, 0.25f));
        }
        u.parts.add(box(2, -2.6f, -8.3f, 8.45f, 0.35f, 1.8f, 0.2f));
        u.parts.add(torus(1, 0, -0.3f, 4, 1.3f, 0.35f));
        straps(u, 1);

        Cosmetic h = make("Рюкзак походный", "body", "3F6B45", "2B4730", "C58B3A", "1E1E1E");
        h.parts.add(soft(0, 0, -7, 5, 8.4f, 11.6f, 5.2f));
        h.parts.add(soft(1, 0, -1.6f, 5.1f, 8.8f, 3, 5.8f));
        h.parts.add(soft(1, 0, -9.6f, 8.1f, 6.4f, 4.8f, 1.8f));
        h.parts.add(soft(1, 0, -4.8f, 7.8f, 5.6f, 2.6f, 1.2f));
        zipper(h, 2, -8, 9.1f, 5);
        Part roll = lathe(2, 0, 0, 0, 16, new float[]{-5.4f, 1.3f}, new float[]{-5, 1.9f}, new float[]{5, 1.9f}, new float[]{5.4f, 1.3f});
        for (float[] p : roll.v) { float x = p[0]; p[0] = p[1]; p[1] = x + 1.6f; p[2] += 4.8f; }
        h.parts.add(roll);
        for (int s = -1; s <= 1; s += 2) {
            h.parts.add(box(3, s * 2.6f, 1.6f, 4.8f, 0.8f, 4.1f, 4.1f));
            h.parts.add(box(3, s * 2.2f, -6, 9.1f, 0.6f, 8, 0.25f));
            h.parts.add(box(2, s * 2.2f, -5.8f, 9.3f, 1.1f, 0.8f, 0.3f));
            h.parts.add(soft(1, s * 4.9f, -9, 5, 2, 5.4f, 3.4f));
            h.parts.add(lathe(2, s * 5.1f, -7.5f, 5, 10, new float[]{0, 0.9f}, new float[]{3.4f, 0.9f}, new float[]{4, 0.45f}));
        }
        straps(h, 3);

        Cosmetic aw = make("Крылья ангела", "body", "FFFFFF", "DCE8FF");
        aw.feathers = true;
        angelWing(aw, -1, 0, 1);
        angelWing(aw, 1, 0, 1);
        Cosmetic dw = make("Крылья демона", "body", "7A0E12", "1C1014");
        demonWing(dw, -1, 0, 1);
        demonWing(dw, 1, 0, 1);
        Cosmetic half = make("Полукрылья: ангел и демон", "body", "FFFFFF", "DCE8FF", "7A0E12", "1C1014");
        half.feathers = true;
        angelWing(half, -1, 0, 1);
        demonWing(half, 1, 2, 3);

        Cosmetic halo = make("Нимб", "head", "FFE45C", "FFF7C2");
        halo.parts.add(torus(0, 0, 11.5f, 0, 3.7f, 0.5f));
        halo.parts.add(torus(1, 0, 11.85f, 0, 3.7f, 0.22f));
        halo.parts.add(torus(1, 0, 11.3f, 0, 4.7f, 0.08f));
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * 2 * i / 12;
            halo.parts.add(sphere(1, (float) Math.cos(a) * 4.7f, 11.3f, (float) Math.sin(a) * 4.7f, i % 2 == 0 ? 0.35f : 0.2f));
        }
        for (var p : halo.parts) p.glow = true;

        Cosmetic horns = make("Рога демона", "head", "3B0A0C", "C1121F");
        horn(horns, -1, 0, 1);
        horn(horns, 1, 0, 1);
        Cosmetic mix = make("Рог и полунимб", "head", "3B0A0C", "C1121F", "FFE45C");
        horn(mix, 1, 0, 1);
        for (int i = 0; i <= 16; i++) {
            double a = Math.PI / 2 + Math.PI * i / 16;
            Part piece = sphere(2, (float) Math.cos(a) * 3.7f, 11.5f, (float) Math.sin(a) * 3.7f, 0.55f);
            piece.glow = true;
            mix.parts.add(piece);
        }

        Cosmetic cap = make("Кепка", "head", "B91C1C", "111111", "FFFFFF");
        cap.parts.add(lathe(0, 0, 7.2f, 0, 24, new float[]{0, 5.35f}, new float[]{0.9f, 5.25f}, new float[]{1.9f, 4.7f},
                new float[]{2.7f, 3.6f}, new float[]{3.3f, 2.1f}, new float[]{3.6f, 0.4f}));
        cap.parts.add(lathe(1, 0, 7.15f, 0, 24, new float[]{0, 5.42f}, new float[]{0.5f, 5.42f}));
        cap.parts.add(poly(1, 0, -3.8f, -3.2f, 3.8f, -3.2f, 3.6f, -5.6f, 2, -7, -2, -7, -3.6f, -5.6f));
        for (float[] q : cap.parts.get(2).v) { q[2] = q[1] - 1.2f; q[1] = 7.5f + q[2] * 0.04f; }
        cap.parts.add(sphere(1, 0, 10.9f, 0, 0.55f));
        cap.parts.add(soft(2, 0, 8.8f, -5.15f, 2.6f, 1.4f, 0.3f));
        Cosmetic hat = make("Шапка с помпоном", "head", "2563EB", "F8FAFC");
        hat.parts.add(lathe(0, 0, 8, 0, 24, new float[]{0, 5.3f}, new float[]{1.4f, 4.9f}, new float[]{2.6f, 3.9f},
                new float[]{3.5f, 2.6f}, new float[]{4.1f, 0.9f}));
        for (int i = 0; i < 28; i++) { // вязаный отворот рёбрышками
            double a = Math.PI * 2 * i / 28;
            hat.parts.add(lathe(1, (float) Math.cos(a) * 5.1f, 6.6f, (float) Math.sin(a) * 5.1f, 6,
                    new float[]{0, 0.45f}, new float[]{1.7f, 0.45f}));
        }
        hat.parts.add(sphere(1, 0, 13.4f, 0, 1.5f));
        for (int i = 0; i < 26; i++) {
            double y = 1 - 2 * (i + 0.5) / 26, r = Math.sqrt(1 - y * y), a = i * 2.39996;
            hat.parts.add(sphere(1, (float) (Math.cos(a) * r * 1.5), 13.4f + (float) y * 1.5f, (float) (Math.sin(a) * r * 1.5), 0.5f));
        }

        Cosmetic fox = make("Лисий хвост", "body", "E8741E", "FFF4E0");
        for (int i = 0; i < 16; i++) {
            float t = i / 15f, r = 0.9f + 2 * (float) Math.sin(0.25f + t * 2.5f);
            float y = -11.5f + t * t * 8, z = 2.6f + t * 13;
            fox.parts.add(anim(sphere(t > 0.72f ? 1 : 0, 0, y, z, r), "tail"));
            for (int k = 0; k < 6 && i > 1; k++) { // пушистые пряди
                double a = k * Math.PI / 3 + i * 0.5;
                Part tuft = lathe(t > 0.68f ? 1 : 0, 0, 0, 0, 5, new float[]{0, 0.6f}, new float[]{1.8f, 0.04f});
                for (float[] q : tuft.v) {
                    float up = q[1], x = q[0], side = q[2];
                    q[0] = (float) (Math.cos(a) * (r * 0.75f + up * 0.55f)) + x;
                    q[1] = y + (float) (Math.sin(a) * (r * 0.75f + up * 0.55f)) + side * 0.5f;
                    q[2] = z + up * 0.8f;
                }
                fox.parts.add(anim(tuft, "tail"));
            }
        }
        Cosmetic dt = make("Хвост демона", "body", "5B0A0F", "C1121F");
        for (int i = 0; i < 34; i++) {
            float t = i / 33f;
            dt.parts.add(anim(sphere(0, 0, -11 - (float) Math.sin(t * 3.6f) * 5 + t * t * 1.5f, 2.4f + t * 13.5f, 0.85f - t * 0.45f), "tail"));
        }
        Part spade = poly(1, 0, 0, 0, 2.2f, 0.6f, 1.6f, 2.2f, 0, 4, -1.6f, 2.2f, -2.2f, 0.6f);
        for (float[] q : spade.v) { float up = q[1]; q[1] = -8.3f + up * 0.35f; q[2] = 15.6f + up; }
        dt.parts.add(anim(spade, "tail"));
    }
}
