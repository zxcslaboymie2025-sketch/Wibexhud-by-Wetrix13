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
            if (points > 4000 || c.name == null || c.colors == null) return null;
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

    // перьевое крыло, side: -1 левое, 1 правое
    private static void angelWing(Cosmetic c, int side, int main, int tips) {
        String anim = side < 0 ? "flapL" : "flapR";
        for (int row = 0; row < 3; row++)
            for (int i = 0; i < 9 - row; i++) {
                float x = side * (3 + i * 1.8f), top = -1 + (float) Math.sin(i / 8f * 2.6f) * 7 - row * 1.6f;
                float len = (row == 0 ? 8 + i * 0.7f : row == 1 ? 5.5f : 3.5f);
                Part feather = poly(row == 0 ? tips : main, 2.6f + row * 0.35f, x - 1.2f, top, x + 1.2f, top,
                        x + 1.3f, top - len * 0.75f, x + side * 0.6f, top - len, x - 1.1f, top - len * 0.8f);
                feather.tilt(side * i * 2.5f);
                c.parts.add(anim(feather, anim));
            }
        c.parts.add(anim(poly(main, 3.8f, side * 2, -2, side * 10, 6.5f, side * 17, 3, side * 16, 1.5f, side * 9, 4, side * 2, -4), anim));
    }

    // кожистое крыло с косточками
    private static void demonWing(Cosmetic c, int side, int skin, int bone) {
        String anim = side < 0 ? "flapL" : "flapR";
        c.parts.add(anim(poly(skin, 2.8f, side * 2, -2, side * 9, 7, side * 20, 8, side * 17, 0, side * 19, -8,
                side * 13, -4, side * 12, -12, side * 8, -6, side * 5, -11, side * 2, -7), anim));
        float[][] bones = {{2, -2, 9, 7}, {9, 7, 20, 8}, {9, 7, 19, -8}, {9, 7, 12, -12}, {9, 7, 5, -11}};
        for (float[] b : bones) {
            float dx = b[2] - b[0], dy = b[3] - b[1], n = (float) Math.hypot(dx, dy);
            float ox = -dy / n * 0.6f, oy = dx / n * 0.6f;
            c.parts.add(anim(poly(bone, 3.1f, side * (b[0] + ox), b[1] + oy, side * b[2], b[3],
                    side * (b[0] - ox), b[1] - oy), anim));
        }
        c.parts.add(anim(lathe(bone, side * 9, 7, 3, 4, new float[]{0, 0.8f}, new float[]{3, 0.05f}), anim));
    }

    private static void horn(Cosmetic c, int side, int color, int tip) {
        float x = side * 2.6f, y = 8;
        for (int i = 0; i < 5; i++) {
            float r = 1.3f - i * 0.22f, nx = x + side * (0.2f + i * 0.28f), ny = y + 1.1f;
            Part seg = lathe(i == 4 ? tip : color, x, y, -1, 6, new float[]{0, r}, new float[]{ny - y, r - 0.22f});
            for (int k = 6; k < 12; k++) seg.v.get(k)[0] += nx - x; // изгиб наружу
            c.parts.add(seg);
            x = nx;
            y = ny;
        }
    }

    private static void builtins() {
        // рюкзак с клапаном (как на первом фото): корпус, клапан, ремешки, пряжки, карманы
        Cosmetic b = make("Рюкзак с клапаном", "body", "E8E8E8", "161616", "3A3A3A", "F5F5F5");
        b.parts.add(box(0, 0, -6.5f, 4.6f, 8, 10, 4.6f));
        b.parts.add(box(1, 0, -11.3f, 4.6f, 8.4f, 1.6f, 4.9f));
        b.parts.add(box(1, 0, -2.6f, 4.8f, 8.4f, 4.4f, 5.2f));
        b.parts.add(box(0, 0, -8.3f, 7.3f, 6, 4, 1.2f));
        b.parts.add(box(1, 0, -6.2f, 7.4f, 6.2f, 1, 1.4f));
        for (int s = -1; s <= 1; s += 2) {
            b.parts.add(box(1, s * 2, -6.4f, 8, 0.9f, 6.4f, 0.4f));
            b.parts.add(box(2, s * 2, -4.6f, 8.3f, 1.6f, 1.3f, 0.6f));
            b.parts.add(box(0, s * 4.8f, -8, 4.6f, 1.7f, 5.6f, 3.4f));
            b.parts.add(box(2, s * 5.7f, -6, 4.6f, 0.2f, 0.4f, 2.6f));
            b.parts.add(box(1, s * 3, -5, 2.1f, 1.2f, 10, 0.4f));
        }
        b.parts.add(box(1, 0, -9.3f, 8.1f, 2.2f, 1.4f, 0.3f));
        b.parts.add(box(3, 0, -9.3f, 8.3f, 1.6f, 0.3f, 0.1f));
        b.parts.add(torus(2, 0, 0.3f, 4, 1.4f, 0.3f));

        // городской (как на втором фото): округлый верх, карман, молнии
        Cosmetic u = make("Рюкзак городской", "body", "151515", "222222", "555555");
        u.parts.add(box(0, 0, -7.5f, 4.6f, 8.4f, 8, 4.6f));
        u.parts.add(lathe(0, 0, -3.5f, 4.6f, 12, new float[]{0, 4.3f}, new float[]{1.6f, 3.9f}, new float[]{2.8f, 2.8f}, new float[]{3.4f, 1.2f}));
        for (float[] p : u.parts.get(1).v) p[2] = 4.6f + (p[2] - 4.6f) * 0.55f;
        u.parts.add(box(1, 0, -8.7f, 7.4f, 7, 4.4f, 1.4f));
        u.parts.add(box(2, 0, -6.6f, 8.2f, 6.4f, 0.25f, 0.2f));
        u.parts.add(box(2, -2.2f, -7.8f, 8.3f, 0.4f, 1.8f, 0.2f));
        for (int s = -1; s <= 1; s += 2) {
            u.parts.add(box(2, s * 0.7f, -2.2f, 7.1f, 0.4f, 2, 0.3f));
            u.parts.add(box(1, s * 3, -5, 2.1f, 1.2f, 10, 0.4f));
        }
        u.parts.add(torus(1, 0, 0.3f, 4, 1.3f, 0.35f));

        // походный со свёрнутым ковриком
        Cosmetic h = make("Рюкзак походный", "body", "3F6B45", "2B4730", "C58B3A", "1E1E1E");
        h.parts.add(box(0, 0, -7, 5, 8, 11, 5));
        h.parts.add(box(1, 0, -2, 5.1f, 8.4f, 2.4f, 5.4f));
        h.parts.add(box(1, 0, -9.5f, 8, 6, 4.5f, 1.4f));
        Part roll = lathe(2, 0, 0, 0, 10, new float[]{-5, 1.8f}, new float[]{5, 1.8f});
        for (float[] p : roll.v) { float x = p[0]; p[0] = p[1]; p[1] = x + 1; p[2] += 4.8f; }
        h.parts.add(roll);
        for (int s = -1; s <= 1; s += 2) {
            h.parts.add(box(3, s * 2.6f, 1, 4.8f, 0.8f, 3.9f, 3.9f));
            h.parts.add(box(3, s * 2.2f, -7, 8.8f, 0.6f, 7, 0.3f));
            h.parts.add(box(1, s * 4.9f, -9, 5, 1.8f, 5, 3));
            h.parts.add(box(3, s * 3, -5, 2.1f, 1.2f, 10, 0.4f));
        }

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
        Part ring = torus(0, 0, 11.5f, 0, 3.6f, 0.55f);
        ring.glow = true;
        Part inner = torus(1, 0, 11.5f, 0, 3.6f, 0.2f);
        inner.move(0, 0.55f, 0);
        inner.glow = true;
        halo.parts.add(ring);
        halo.parts.add(inner);

        Cosmetic horns = make("Рога демона", "head", "3B0A0C", "C1121F");
        horn(horns, -1, 0, 1);
        horn(horns, 1, 0, 1);
        Cosmetic mix = make("Рог и полунимб", "head", "3B0A0C", "C1121F", "FFE45C");
        horn(mix, 1, 0, 1);
        for (int i = 0; i < 9; i++) {
            double a = Math.PI / 2 + Math.PI * i / 8;
            Part piece = box(2, (float) Math.cos(a) * 3.6f, 11.5f, (float) Math.sin(a) * 3.6f, 1.4f, 0.8f, 1.4f);
            piece.glow = true;
            mix.parts.add(piece);
        }

        Cosmetic cap = make("Кепка", "head", "B91C1C", "111111", "FFFFFF");
        cap.parts.add(lathe(0, 0, 7.4f, 0, 14, new float[]{0, 5.3f}, new float[]{1.4f, 5}, new float[]{2.5f, 3.8f}, new float[]{3.1f, 1.8f}));
        cap.parts.add(box(1, 0, 7.7f, -6.3f, 6.6f, 0.6f, 3.4f));
        cap.parts.add(sphere(2, 0, 10.6f, 0, 0.6f));
        cap.parts.add(box(2, 0, 8.8f, -5.1f, 2.4f, 1.2f, 0.3f));
        Cosmetic hat = make("Шапка с помпоном", "head", "2563EB", "F8FAFC");
        hat.parts.add(lathe(1, 0, 6.6f, 0, 14, new float[]{0, 5.5f}, new float[]{1.6f, 5.5f}));
        hat.parts.add(lathe(0, 0, 8.2f, 0, 14, new float[]{0, 5.2f}, new float[]{1.8f, 4.4f}, new float[]{3.2f, 2.6f}, new float[]{3.8f, 0.8f}));
        hat.parts.add(sphere(1, 0, 13.2f, 0, 1.7f));

        Cosmetic fox = make("Лисий хвост", "body", "E8741E", "FFF4E0");
        float[] size = {1.6f, 2.6f, 3.3f, 3.5f, 3, 2.2f, 1.2f};
        for (int i = 0; i < size.length; i++)
            fox.parts.add(anim(sphere(i > 4 ? 1 : 0, 0, -11.5f + i * i * 0.18f, 3 + i * 1.9f, size[i] * 0.75f), "tail"));
        Cosmetic dt = make("Хвост демона", "body", "5B0A0F", "C1121F");
        for (int i = 0; i < 12; i++)
            dt.parts.add(anim(sphere(0, 0, -11 - (float) Math.sin(i / 11f * 3.6f) * 5, 2.4f + i * 1.2f, 0.75f - i * 0.025f), "tail"));
        dt.parts.add(anim(lathe(1, 0, -9.2f, 16.8f, 4, new float[]{0, 1.8f}, new float[]{3, 0.05f}), "tail"));
    }
}
