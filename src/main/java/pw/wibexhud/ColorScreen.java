package pw.wibexhud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.awt.Color;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Supplier;

// Круг цветов для каждого элемента, плюс настройки стрелки и предупреждения о HP
public class ColorScreen extends Screen {
    private record Part(String name, Supplier<String> get, Consumer<String> set) {}
    private record Target(String name, List<Part> parts) {}
    static final Identifier WHEEL = Identifier.of("wibexhud", "wheel");
    private static boolean made;
    private static int target, part;
    private float bright = 1;
    private int cx, cy;
    private static final int R = 50;

    public ColorScreen() { super(Text.literal("Цвета")); }

    private static List<Target> targets() {
        var c = WibexHud.config;
        List<Target> list = new ArrayList<>();
        list.add(new Target("Общий стиль", List.of(new Part("Акцент", () -> c.accent, v -> c.accent = v),
                new Part("Фон меню", () -> c.menuColor, v -> c.menuColor = v),
                new Part("Панели", () -> c.panelColor, v -> c.panelColor = v))));
        list.add(new Target("Цвета глаза", List.of(new Part("Зрачок", () -> c.pupilColor, v -> c.pupilColor = v),
                new Part("Радужка", () -> c.irisColor, v -> c.irisColor = v),
                new Part("Белок и веки", () -> c.eyeColor, v -> c.eyeColor = v))));
        list.add(new Target("Стрелка", List.of(new Part("Наконечник", () -> c.arrowColor, v -> c.arrowColor = v))));
        for (var entry : Widgets.NAMES.entrySet()) {
            String id = entry.getKey();
            if (id.equals("eye") || id.equals("flower3d") || id.equals("art")) continue;
            var e = Widgets.element(id);
            list.add(new Target(entry.getValue(), List.of(new Part("Полоска", () -> e.colAccent, v -> e.colAccent = v),
                    new Part("Фон", () -> e.colPanel, v -> e.colPanel = v),
                    new Part("Текст", () -> e.colText, v -> e.colText = v))));
        }
        for (String name : c.worn) { // цвета надетых украшений
            Cosmetic model = Cosmetics.ALL.get(name);
            if (model == null) continue;
            List<Part> colors = new ArrayList<>();
            for (int i = 0; i < Math.min(5, model.colors.size()); i++) {
                String key = name + ":" + i, standard = model.colors.get(i);
                colors.add(new Part("Цвет " + (i + 1), () -> c.cosmeticColors.getOrDefault(key, standard), v -> {
                    if (v == null) c.cosmeticColors.remove(key);
                    else c.cosmeticColors.put(key, v);
                }));
            }
            list.add(new Target(name, colors));
        }
        return list;
    }

    static void makeWheel() {
        if (made) return;
        made = true;
        NativeImage img = new NativeImage(128, 128, true);
        for (int x = 0; x < 128; x++)
            for (int y = 0; y < 128; y++) {
                double dx = (x - 63.5) / 64, dy = (y - 63.5) / 64, d = Math.hypot(dx, dy);
                int argb = d > 1 ? 0 : Color.HSBtoRGB((float) (Math.atan2(dy, dx) / (2 * Math.PI)), (float) d, 1);
                img.setColorArgb(x, y, argb);
            }
        MinecraftClient.getInstance().getTextureManager().registerTexture(WHEEL, new NativeImageBackedTexture(() -> "wheel", img));
    }

    private FlatButton button(String label, int x, int y, int w, Runnable action) {
        return addDrawableChild(FlatButton.builder(Text.literal(label), b -> action.run()).dimensions(x, y, w, 20).build());
    }

    @Override
    protected void init() {
        makeWheel();
        var c = WibexHud.config;
        var all = targets();
        target = Math.floorMod(target, all.size());
        var t = all.get(target);
        part = Math.min(part, t.parts().size() - 1);
        cx = width / 2 - 70;
        cy = 110;
        button("<", width / 2 - 100, 18, 20, () -> { target--; part = 0; clearAndInit(); });
        button(">", width / 2 + 80, 18, 20, () -> { target++; part = 0; clearAndInit(); });
        for (int i = 0; i < t.parts().size(); i++) {
            int index = i;
            button(t.parts().get(i).name(), width / 2 + 10, 50 + i * 22, 110, () -> { part = index; clearAndInit(); })
                    .active = i != part;
        }
        button("Сбросить", width / 2 + 10, 120, 110, () -> {
            var d = new WibexHud.Config();
            if (target == 0) { c.accent = d.accent; c.menuColor = d.menuColor; c.panelColor = d.panelColor; }
            else if (target == 1) { c.pupilColor = d.pupilColor; c.irisColor = d.irisColor; c.eyeColor = d.eyeColor; }
            else if (target == 2) c.arrowColor = d.arrowColor;
            else t.parts().get(part).set().accept(null);
            WibexHud.save();
        });
        if (target == 1) { // моргание
            button("-", width / 2 + 10, 168, 20, () -> { c.blinkPause = Math.max(1, c.blinkPause - 1); WibexHud.save(); });
            button("+", width / 2 + 130, 168, 20, () -> { c.blinkPause = Math.min(30, c.blinkPause + 1); WibexHud.save(); });
            button("-", width / 2 + 10, 190, 20, () -> { c.blinkMs = Math.min(900, c.blinkMs + 50); WibexHud.save(); });
            button("+", width / 2 + 130, 190, 20, () -> { c.blinkMs = Math.max(100, c.blinkMs - 50); WibexHud.save(); });
        }
        int y = height - 52;
        button(c.arrow ? "✔ Стрелка" : "✖ Стрелка", width / 2 - 154, y, 90, () -> { c.arrow = !c.arrow; WibexHud.save(); clearAndInit(); });
        button(c.lowHp ? "✔ Тревога HP" : "✖ Тревога HP", width / 2 - 60, y, 100, () -> { c.lowHp = !c.lowHp; WibexHud.save(); clearAndInit(); });
        button("-", width / 2 + 44, y, 20, () -> { c.lowHpAt = Math.max(1, c.lowHpAt - 1); WibexHud.save(); });
        button("+", width / 2 + 134, y, 20, () -> { c.lowHpAt = Math.min(40, c.lowHpAt + 1); WibexHud.save(); });
        button("Назад", width / 2 - 50, height - 28, 100, () -> client.setScreen(new ThemeScreen()));
    }

    private boolean pick(double mx, double my) {
        var p = targets().get(target).parts().get(part);
        if (Math.abs(mx - cx) <= R && my >= cy + R + 6 && my <= cy + R + 18) { // яркость
            bright = (float) Math.max(0.05, Math.min(1, (mx - cx + R) / (2.0 * R)));
            String old = p.get().get();
            if (old != null && old.matches("[0-9a-fA-F]{6}")) {
                int rgb = Integer.parseInt(old, 16);
                float[] hsb = Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
                p.set().accept(String.format("%06X", Color.HSBtoRGB(hsb[0], hsb[1], bright) & 0xFFFFFF));
            }
            return true;
        }
        double d = Math.hypot(mx - cx, my - cy) / R;
        if (d > 1.05) return false;
        float hue = (float) (Math.atan2(my - cy, mx - cx) / (2 * Math.PI));
        p.set().accept(String.format("%06X", Color.HSBtoRGB(hue, (float) Math.min(1, d), bright) & 0xFFFFFF));
        return true;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) return true;
        return pick(click.x(), click.y());
    }

    @Override
    public boolean mouseDragged(Click click, double ox, double oy) {
        return pick(click.x(), click.y()) || super.mouseDragged(click, ox, oy);
    }

    @Override
    public boolean mouseReleased(Click click) {
        WibexHud.save();
        return super.mouseReleased(click);
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float d) {
        ctx.fill(0, 0, width, height, 0xF0101014);
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float d) {
        super.render(ctx, mx, my, d);
        var t = targets().get(target);
        ctx.drawCenteredTextWithShadow(textRenderer, t.name(), width / 2, 24, 0xFFFFFFFF);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, WHEEL, cx - R, cy - R, 0f, 0f, R * 2, R * 2, R * 2, R * 2);
        for (int i = 0; i < R * 2; i++) {
            int v = 255 * i / (R * 2);
            ctx.fill(cx - R + i, cy + R + 8, cx - R + i + 1, cy + R + 16, 0xFF000000 | v << 16 | v << 8 | v);
        }
        ctx.fill(cx - R + (int) (bright * (R * 2 - 1)), cy + R + 6, cx - R + (int) (bright * (R * 2 - 1)) + 2, cy + R + 18, 0xFFFF4040);
        String hex = t.parts().get(part).get().get();
        if (target == 1) {
            var cfg = WibexHud.config;
            ctx.drawCenteredTextWithShadow(textRenderer, "раз в " + cfg.blinkPause + " с", width / 2 + 80, 174, 0xFFFFFFFF);
            // чем меньше длительность, тем выше скорость: от 1 до 17
            ctx.drawCenteredTextWithShadow(textRenderer, "скорость " + ((900 - cfg.blinkMs) / 50 + 1), width / 2 + 80, 196, 0xFFFFFFFF);
        }
        ctx.fill(width / 2 + 10, 146, width / 2 + 120, 164, hex == null ? 0x40FFFFFF : WibexHud.color(hex, 255));
        ctx.drawCenteredTextWithShadow(textRenderer, hex == null ? "стандартный" : "выбран", width / 2 + 65, 151, 0xFFFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, "HP ≤ " + WibexHud.config.lowHpAt, width / 2 + 99, height - 46, 0xFFFF8080);
    }
}
