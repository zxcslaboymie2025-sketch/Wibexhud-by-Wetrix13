package pw.wibexhud;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.awt.Color;
import java.nio.file.*;
import java.util.*;

// 3D редактор: фигуры, точки, кисть и размещение на теле
public class ModelerScreen extends Screen {
    private static final String[] MODES = {"Фигуры", "Точки", "Кисть", "Всё на теле"};
    private Cosmetic model;
    private final Deque<String> undo = new ArrayDeque<>();
    private Cosmetic.Part selected;
    private int mode, slot, point = -1;
    private float yaw = 0.5f, pitch = 0.25f, zoom = 7;
    private boolean rotating, dragging;
    private TextFieldWidget nameField, wField, hField, dField, nField;

    public ModelerScreen(String name) {
        super(Text.literal("3D редактор"));
        Cosmetic source = name == null ? null : Cosmetics.ALL.get(name);
        if (source == null) {
            model = new Cosmetic();
            model.name = "моя модель";
            model.colors = new ArrayList<>(List.of("8B5CF6", "FFFFFF", "111111"));
        } else model = Cosmetics.GSON.fromJson(Cosmetics.GSON.toJson(source), Cosmetic.class);
    }

    private void button(String label, int x, int y, int w, Runnable action) {
        addDrawableChild(FlatButton.builder(Text.literal(label), b -> action.run()).dimensions(x, y, w, 18).build());
    }

    private TextFieldWidget field(int x, int y, int w, String value) {
        TextFieldWidget f = new TextFieldWidget(textRenderer, x, y, w, 16, Text.literal(""));
        f.setMaxLength(32);
        f.setText(value);
        return addDrawableChild(f);
    }

    private static float number(TextFieldWidget f, float fallback) {
        try { return Math.max(0.1f, Math.min(40, Float.parseFloat(f.getText().replace(',', '.')))); }
        catch (NumberFormatException ex) { return fallback; }
    }

    private void remember() {
        undo.push(Cosmetics.GSON.toJson(model));
        if (undo.size() > 30) undo.removeLast();
    }

    private void addShape(int kind) {
        remember();
        float w = number(wField, 4), h = number(hField, 4), d = number(dField, 4);
        int sides = (int) Math.max(3, Math.min(32, number(nField, 8)));
        float y = model.slot.equals("head") ? 12 : -6, z = model.slot.equals("head") ? 0 : 6, r = w / 2;
        Cosmetic.Part p = switch (kind) {
            case 0 -> Cosmetic.box(slot, 0, y, z, w, h, d);
            case 1 -> Cosmetic.sphere(slot, 0, y, z, r);
            case 2 -> Cosmetic.lathe(slot, 0, y, z, sides, new float[]{-h / 2, r}, new float[]{h / 2, r});
            case 3 -> Cosmetic.lathe(slot, 0, y, z, sides, new float[]{-h / 2, r}, new float[]{h / 2, 0.05f});
            case 4 -> Cosmetic.lathe(slot, 0, y, z, 4, new float[]{-h / 2, r}, new float[]{h / 2, 0.05f});
            case 5 -> { // круг: плоский многоугольник
                float[] xy = new float[sides * 2];
                for (int i = 0; i < sides; i++) {
                    xy[i * 2] = (float) Math.cos(Math.PI * 2 * i / sides) * r;
                    xy[i * 2 + 1] = y + (float) Math.sin(Math.PI * 2 * i / sides) * r;
                }
                yield Cosmetic.poly(slot, z, xy);
            }
            default -> Cosmetic.torus(slot, 0, y, z, r, Math.max(0.2f, d / 8));
        };
        model.parts.add(p);
        selected = p;
    }

    private void withSelected(java.util.function.Consumer<Cosmetic.Part> change) {
        if (selected == null) return;
        remember();
        change.accept(selected);
    }

    @Override
    protected void init() {
        ColorScreen.makeWheel();
        nameField = field(4, 4, 92, model.name);
        nameField.setChangedListener(v -> model.name = v.trim().isEmpty() ? "модель" : v.trim());
        wField = field(4, 24, 28, "4");
        hField = field(36, 24, 28, "4");
        dField = field(68, 24, 28, "4");
        nField = field(68, 43, 28, "8");
        button("Цвет " + (slot + 1) + "/" + model.colors.size(), 4, 62, 62, () -> { slot = (slot + 1) % model.colors.size(); clearAndInit(); });
        button("+", 68, 62, 28, () -> {
            if (model.colors.size() >= 8) return;
            remember();
            model.colors.add("FFFFFF");
            slot = model.colors.size() - 1;
            clearAndInit();
        });
        button("Часть: цвет", 4, 82, 92, () -> withSelected(p -> { p.color = slot; p.paint = null; }));
        button("Свечение", 4, 102, 92, () -> withSelected(p -> p.glow = !p.glow));
        button("Анимация", 4, 122, 92, () -> withSelected(p -> p.anim = switch (p.anim) {
            case "" -> "flapL"; case "flapL" -> "flapR"; case "flapR" -> "tail"; default -> "";
        }));

        int x = width - 100;
        button("Режим: " + MODES[mode], x, 4, 96, () -> { mode = (mode + 1) % MODES.length; point = -1; clearAndInit(); });
        String[] shapes = {"Куб", "Шар", "Цилиндр", "Конус", "Пирамида", "Круг", "Кольцо"};
        for (int i = 0; i < shapes.length; i++) {
            int kind = i;
            button(shapes[i], x + (i % 2) * 49, 24 + (i / 2) * 20, 47, () -> addShape(kind));
        }
        button("Копия", x + 49, 84, 47, () -> withSelected(p -> {
            var copy = p.mirror().mirror();
            copy.move(1.5f, 1.5f, 0);
            model.parts.add(copy);
            selected = copy;
        }));
        button("Зеркало", x, 104, 47, () -> withSelected(p -> model.parts.add(p.mirror())));
        button("Удалить", x + 49, 104, 47, () -> withSelected(p -> { model.parts.remove(p); selected = null; }));
        button("Наклон ↺", x, 124, 47, () -> withSelected(p -> p.tilt(15)));
        button("Отмена", x + 49, 124, 47, () -> {
            if (undo.isEmpty()) return;
            model = Cosmetics.GSON.fromJson(undo.pop(), Cosmetic.class);
            selected = null;
            slot = Math.min(slot, model.colors.size() - 1);
            clearAndInit();
        });
        button("Крепить: " + (model.slot.equals("head") ? "голова" : "тело"), x, 144, 96, () -> {
            model.slot = model.slot.equals("head") ? "body" : "head";
            clearAndInit();
        });
        button("Крупнее", x, 164, 47, () -> resize(1.1f));
        button("Мельче", x + 49, 164, 47, () -> resize(1 / 1.1f));

        int y = height - 22;
        button("Сохранить", width / 2 - 130, y, 70, () -> {
            Cosmetics.save(model);
            WibexHud.config.worn.add(model.name);
            WibexHud.save();
        });
        button("Новая", width / 2 - 56, y, 50, () -> client.setScreen(new ModelerScreen(null)));
        button("Файлы", width / 2 - 2, y, 50, () -> net.minecraft.util.Util.getOperatingSystem().open(Cosmetics.DIR.toFile()));
        button("Назад", width / 2 + 52, y, 60, () -> client.setScreen(new WardrobeScreen()));
    }

    // в режиме "Всё на теле" меняет размер всего украшения, иначе выбранной части
    private void resize(float k) {
        if (mode == 3) {
            var place = Cosmetics.place(model.name);
            place.scale = Math.max(0.3f, Math.min(3, place.scale * k));
            WibexHud.save();
        } else withSelected(p -> {
            float[] c = p.center();
            for (float[] v : p.v) for (int i = 0; i < 3; i++) v[i] = c[i] + (v[i] - c[i]) * k;
        });
    }

    // перетащи чужой .json в окно, чтобы добавить модель
    @Override
    public void onFilesDropped(List<Path> paths) {
        for (Path path : paths) {
            if (!path.toString().endsWith(".json")) continue;
            Cosmetic c = Cosmetics.read(path);
            if (c != null) {
                Cosmetics.save(c);
                client.setScreen(new ModelerScreen(c.name));
                return;
            }
        }
    }

    // ---------- проекция ----------
    private float[] project(float[] p) {
        double cy = Math.cos(yaw), sy = Math.sin(yaw), cp = Math.cos(pitch), sp = Math.sin(pitch);
        double y = p[1] + 2, x = p[0] * cy - p[2] * sy, z = p[0] * sy + p[2] * cy;
        return new float[]{(float) (width / 2.0 + x * zoom), (float) (height / 2.0 - (y * cp - z * sp) * zoom),
                (float) (y * sp + z * cp)};
    }

    // сдвиг мыши -> сдвиг в мире, в плоскости экрана
    private float[] unproject(double dx, double dy) {
        double cy = Math.cos(yaw), sy = Math.sin(yaw), cp = Math.cos(pitch), sp = Math.sin(pitch);
        double vx = dx / zoom, vy = -dy / zoom, z = -vy * sp;
        return new float[]{(float) (vx * cy + z * sy), (float) (vy * cp), (float) (-vx * sy + z * cy)};
    }

    private record Screened(float[][] p, int color, float depth, Cosmetic.Part part, int face) {}

    private List<Screened> scene() {
        List<Screened> out = new ArrayList<>();
        steve(out);
        var place = Cosmetics.place(model.name);
        for (var part : model.parts)
            for (int i = 0; i < part.f.size(); i++) {
                int idx = part.faceColor(i);
                String hex = idx >= 0 && idx < model.colors.size() ? model.colors.get(idx) : "FFFFFF";
                add(out, part, part.f.get(i), WibexHud.color(hex, 255), part, i, place);
            }
        out.sort(Comparator.comparingDouble(Screened::depth));
        return out;
    }

    private static List<float[]> skin; // квадратики Стива: 4 точки, цвет, нормаль

    // Стив из настоящей текстуры игры
    private static void loadSkin() {
        if (skin != null) return;
        skin = new ArrayList<>();
        var res = net.minecraft.client.MinecraftClient.getInstance().getResourceManager()
                .getResource(net.minecraft.util.Identifier.ofVanilla("textures/entity/player/wide/steve.png"));
        if (res.isEmpty()) return;
        try (var in = res.get().getInputStream(); var img = net.minecraft.client.texture.NativeImage.read(in)) {
            //   u,  v,  w, h,  d, центр x, y, z
            int[][] boxes = {{0, 0, 8, 8, 8, 0, 4, 0}, {16, 16, 8, 12, 4, 0, -6, 0}, {40, 16, 4, 12, 4, 6, -6, 0},
                    {32, 48, 4, 12, 4, -6, -6, 0}, {0, 16, 4, 12, 4, 2, -18, 0}, {16, 48, 4, 12, 4, -2, -18, 0}};
            for (int[] q : boxes) {
                int u = q[0], v = q[1], w = q[2], h = q[3], d = q[4];
                float x = q[5], y = q[6], z = q[7], hw = w / 2f, hh = h / 2f, hd = d / 2f;
                face(img, u + d, v + d, w, h, x + hw, y + hh, z - hd, -1, 0, 0, 0, -1, 0);       // перед
                face(img, u + 2 * d + w, v + d, w, h, x - hw, y + hh, z + hd, 1, 0, 0, 0, -1, 0); // спина
                face(img, u, v + d, d, h, x + hw, y + hh, z + hd, 0, 0, -1, 0, -1, 0);            // правый бок
                face(img, u + d + w, v + d, d, h, x - hw, y + hh, z - hd, 0, 0, 1, 0, -1, 0);     // левый бок
                face(img, u + d, v, w, d, x + hw, y + hh, z + hd, -1, 0, 0, 0, 0, -1);            // верх
                face(img, u + d + w, v, w, d, x + hw, y - hh, z + hd, -1, 0, 0, 0, 0, -1);        // низ
            }
        } catch (Exception ex) { ex.printStackTrace(); }
    }

    private static void face(net.minecraft.client.texture.NativeImage img, int u, int v, int w, int h, float x, float y, float z,
                             float ax, float ay, float az, float bx, float by, float bz) {
        float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        boolean flip = false;
        for (int i = 0; i < w; i++)
            for (int j = 0; j < h; j++) {
                float px = x + ax * i + bx * j, py = y + ay * i + by * j, pz = z + az * i + bz * j;
                // наружу смотрит та нормаль, что направлена от центра куска
                float cx = x + ax * w / 2 + bx * h / 2, cy = y + ay * w / 2 + by * h / 2, cz = z + az * w / 2 + bz * h / 2;
                skin.add(new float[]{px, py, pz, px + ax, py + ay, pz + az, px + ax + bx, py + ay + by, pz + az + bz,
                        px + bx, py + by, pz + bz, Float.intBitsToFloat(img.getColorArgb(u + i, v + j) | 0xFF000000),
                        nx, ny, nz, cx, cy, cz});
            }
    }

    private void steve(List<Screened> out) {
        loadSkin();
        for (float[] q : skin) {
            // нормаль должна смотреть на камеру, иначе грань не видна
            float nx = q[13], ny = q[14], nz = q[15];
            float cy = q[17] > 0 ? 4 : q[17] > -12 ? -6 : -18;
            float cx = q[17] > -12 && q[17] < 0 && Math.abs(q[16]) > 4 ? Math.signum(q[16]) * 6
                    : q[17] < -12 ? Math.signum(q[16]) * 2 : 0;
            float outward = nx * (q[16] - cx) + ny * (q[17] - cy) + nz * q[18];
            if (outward < 0) { nx = -nx; ny = -ny; nz = -nz; }
            float[] a = project(new float[]{0, -2, 0}), b = project(new float[]{nx, ny - 2, nz});
            if (b[2] - a[2] <= 0) continue;
            float[][] p = new float[4][];
            float depth = 0;
            for (int i = 0; i < 4; i++) {
                p[i] = project(new float[]{q[i * 3], q[i * 3 + 1], q[i * 3 + 2]});
                depth += p[i][2] / 4;
            }
            int c = Float.floatToRawIntBits(q[12]);
            float light = ny > 0.5f ? 1 : ny < -0.5f ? 0.55f : Math.abs(nx) > 0.5f ? 0.72f : 0.9f;
            int shaded = 0xFF000000 | (int) ((c >> 16 & 255) * light) << 16 | (int) ((c >> 8 & 255) * light) << 8 | (int) ((c & 255) * light);
            out.add(new Screened(p, shaded, depth, null, -1));
        }
    }

    private void add(List<Screened> out, Cosmetic.Part source, int[] face, int color, Cosmetic.Part owner, int index, Cosmetics.Place place) {
        float[][] p = new float[face.length][];
        float depth = 0;
        for (int i = 0; i < face.length; i++) {
            float[] v = source.v.get(face[i]);
            if (place != null) v = new float[]{v[0] * place.scale + place.x, v[1] * place.scale + place.y, v[2] * place.scale + place.z};
            p[i] = project(v);
            depth += p[i][2] / face.length;
        }
        // простое освещение по площади проекции: боковые грани темнее
        float shade = p.length > 2 ? (p[1][0] - p[0][0]) * (p[2][1] - p[0][1]) - (p[1][1] - p[0][1]) * (p[2][0] - p[0][0]) : 0;
        float f = shade > 0 ? 1 : 0.78f;
        int c = 0xFF000000 | (int) ((color >> 16 & 255) * f) << 16 | (int) ((color >> 8 & 255) * f) << 8 | (int) ((color & 255) * f);
        out.add(new Screened(p, c, depth, owner, index));
    }

    // заливка любого многоугольника горизонтальными полосками
    private static void fill(DrawContext ctx, float[][] p, int color) {
        float min = Float.MAX_VALUE, max = -Float.MAX_VALUE;
        for (float[] v : p) { min = Math.min(min, v[1]); max = Math.max(max, v[1]); }
        float[] hits = new float[p.length];
        for (int y = Math.max(0, (int) min); y <= Math.min(2000, (int) max); y++) {
            int n = 0;
            float scan = y + 0.5f;
            for (int i = 0; i < p.length; i++) {
                float[] a = p[i], b = p[(i + 1) % p.length];
                if ((a[1] <= scan) != (b[1] <= scan)) hits[n++] = a[0] + (scan - a[1]) / (b[1] - a[1]) * (b[0] - a[0]);
            }
            Arrays.sort(hits, 0, n);
            for (int i = 0; i + 1 < n; i += 2) ctx.fill(Math.round(hits[i]), y, Math.round(hits[i + 1]) + 1, y + 1, color);
        }
    }

    private static boolean inside(float[][] p, double x, double y) {
        boolean in = false;
        for (int i = 0, j = p.length - 1; i < p.length; j = i++)
            if ((p[i][1] > y) != (p[j][1] > y) && x < (p[j][0] - p[i][0]) * (y - p[i][1]) / (p[j][1] - p[i][1]) + p[i][0]) in = !in;
        return in;
    }

    // ---------- мышь ----------
    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) return true;
        double mx = click.x(), my = click.y();
        float[][] wheel = {{34, 176}};
        if (Math.hypot(mx - wheel[0][0], my - wheel[0][1]) <= 30) { // круг цветов
            remember();
            float hue = (float) (Math.atan2(my - 176, mx - 34) / (2 * Math.PI));
            float sat = (float) (Math.hypot(mx - 34, my - 176) / 30);
            model.colors.set(slot, String.format("%06X", Color.HSBtoRGB(hue, Math.min(1, sat), 1) & 0xFFFFFF));
            return true;
        }
        if (mx >= 68 && mx <= 92 && my >= 146 && my <= 206) { // яркость: сверху белый, снизу чёрный
            int rgb = Integer.parseInt(model.colors.get(slot), 16);
            float[] hsb = Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
            float bright = (float) Math.max(0, Math.min(1, (206 - my) / 60));
            model.colors.set(slot, String.format("%06X", Color.HSBtoRGB(hsb[0], hsb[1], bright) & 0xFFFFFF));
            return true;
        }
        if (click.button() == 1) { rotating = true; return true; }
        if (mode == 1 && selected != null) { // ближайшая точка выбранной фигуры
            var place = Cosmetics.place(model.name);
            float best = 7;
            point = -1;
            for (int i = 0; i < selected.v.size(); i++) {
                float[] v = selected.v.get(i);
                float[] s = project(new float[]{v[0] * place.scale + place.x, v[1] * place.scale + place.y, v[2] * place.scale + place.z});
                float dist = (float) Math.hypot(s[0] - mx, s[1] - my);
                if (dist < best) { best = dist; point = i; }
            }
            if (point >= 0) { remember(); dragging = true; return true; }
        }
        Screened hit = null;
        for (Screened s : scene()) if (s.part() != null && inside(s.p(), mx, my)) hit = s; // последняя = ближняя
        if (mode == 3) { dragging = true; return true; }
        if (hit == null) { rotating = true; return true; }
        selected = hit.part();
        if (mode == 2) {
            remember();
            if (selected.paint == null || selected.paint.length != selected.f.size()) {
                selected.paint = new int[selected.f.size()];
                Arrays.fill(selected.paint, -1);
            }
            selected.paint[hit.face()] = slot;
        } else if (mode == 0) { remember(); dragging = true; }
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double ox, double oy) {
        if (rotating) {
            yaw += (float) ox * 0.02f;
            pitch = (float) Math.max(-1.4, Math.min(1.4, pitch + oy * 0.02));
            return true;
        }
        if (!dragging) return super.mouseDragged(click, ox, oy);
        float[] d = unproject(ox, oy);
        var place = Cosmetics.place(model.name);
        if (mode == 3) { place.x += d[0]; place.y += d[1]; place.z += d[2]; }
        else if (mode == 1 && point >= 0 && selected != null) {
            float[] v = selected.v.get(point);
            for (int i = 0; i < 3; i++) v[i] += d[i] / place.scale;
        } else if (selected != null) selected.move(d[0] / place.scale, d[1] / place.scale, d[2] / place.scale);
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        rotating = dragging = false;
        if (mode == 3) WibexHud.save();
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        zoom = (float) Math.max(2, Math.min(30, zoom * (v > 0 ? 1.12 : 0.89)));
        return true;
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float d) {
        ctx.fillGradient(0, 0, width, height, 0xFF2B2A3A, 0xFF121118);
        WibexHud.round(ctx, 0, 0, 100, 224, 0xC0101018);
        WibexHud.round(ctx, width - 104, 0, 104, 186, 0xC0101018);
        for (int i = -16; i <= 16; i += 4) { // пол-сетка точками
            for (int k = -16; k <= 16; k++) {
                float[] a = project(new float[]{i, -24, k}), b = project(new float[]{k, -24, i});
                ctx.fill((int) a[0], (int) a[1], (int) a[0] + 1, (int) a[1] + 1, 0xFF4B4A5A);
                ctx.fill((int) b[0], (int) b[1], (int) b[0] + 1, (int) b[1] + 1, 0xFF4B4A5A);
            }
        }
        for (Screened s : scene()) {
            fill(ctx, s.p(), s.color());
            if (s.part() != null && s.part() == selected) // контур выбранной фигуры
                for (float[] p : s.p()) ctx.fill((int) p[0], (int) p[1], (int) p[0] + 1, (int) p[1] + 1, 0xFFFFD54A);
        }
        if (mode == 1 && selected != null) {
            var place = Cosmetics.place(model.name);
            for (int i = 0; i < selected.v.size(); i++) {
                float[] v = selected.v.get(i);
                float[] s = project(new float[]{v[0] * place.scale + place.x, v[1] * place.scale + place.y, v[2] * place.scale + place.z});
                ctx.fill((int) s[0] - 1, (int) s[1] - 1, (int) s[0] + 2, (int) s[1] + 2, i == point ? 0xFFFF4040 : 0xFFFFFFFF);
            }
        }
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float d) {
        super.render(ctx, mx, my, d);
        ctx.drawTextWithShadow(textRenderer, "Ш / В / Г", 4, 47, 0xFFAAAAAA);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, ColorScreen.WHEEL, 4, 146, 0f, 0f, 60, 60, 60, 60);
        for (int i = 0; i < 60; i++) {
            int v = 255 - i * 255 / 59;
            ctx.fill(68, 146 + i, 92, 147 + i, 0xFF000000 | v << 16 | v << 8 | v);
        }
        ctx.fill(4, 210, 92, 220, WibexHud.color(model.colors.get(Math.min(slot, model.colors.size() - 1)), 255));
        ctx.drawCenteredTextWithShadow(textRenderer, "ПКМ - крутить, колесо - зум", width / 2, 8, 0xFFAAAAAA);
    }
}
