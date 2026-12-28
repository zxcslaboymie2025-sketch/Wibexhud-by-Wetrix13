package pw.wibexhud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;

public class ThemeScreen extends Screen {
    private static final String[] PRESETS = {"8B5CF6", "3B82F6", "22C55E", "EF4444", "EC4899", "F59E0B"};
    private static final String[] LABELS = {"Акцент", "Фон меню", "Панели HUD"};
    private String status = "Цвет вводится как RRGGBB, например FF66AA";

    public ThemeScreen() { super(Text.literal("Оформление")); }

    private FlatButton button(String label, int x, int y, int w, Runnable action) {
        return addDrawableChild(FlatButton.builder(Text.literal(label), b -> action.run()).dimensions(x, y, w, 20).build());
    }

    private void field(int y, String value, Consumer<String> set) {
        TextFieldWidget f = new TextFieldWidget(textRenderer, width / 2 - 20, y, 80, 18, Text.literal("цвет"));
        f.setMaxLength(6);
        f.setText(value);
        f.setChangedListener(v -> { if (v.matches("[0-9a-fA-F]{6}")) { set.accept(v); WibexHud.save(); } });
        addDrawableChild(f);
    }

    @Override
    protected void init() {
        var c = WibexHud.config;
        field(30, c.accent, v -> c.accent = v);
        field(52, c.menuColor, v -> c.menuColor = v);
        field(74, c.panelColor, v -> c.panelColor = v);
        for (int i = 0; i < PRESETS.length; i++) {
            String p = PRESETS[i];
            button("■", width / 2 - 75 + i * 26, 98, 22, () -> { c.accent = p; WibexHud.save(); clearAndInit(); })
                    .setMessage(Text.literal("■").withColor(Integer.parseInt(p, 16)));
        }
        button("Фон-картинка: сменить", width / 2 - 100, 124, 130, this::nextImage);
        button("Без картинки", width / 2 + 34, 124, 66, () -> { c.background = ""; WibexHud.save(); });
        button("Папка картинок", width / 2 - 100, 146, 200, () -> Util.getOperatingSystem().open(WibexHud.IMAGES.toFile()));
        float[] sizes = {1f, 0.75f, 0.5f};
        for (int i = 0; i < 3; i++) {
            float s = sizes[i];
            button("HUD x" + s, width / 2 - 100 + i * 68, 170, 64, () -> { c.hudScale = s; WibexHud.save(); clearAndInit(); })
                    .active = c.hudScale != s;
        }
        TextFieldWidget cmd = new TextFieldWidget(textRenderer, width / 2 - 100, 222, 200, 18, Text.literal("Команда роста"));
        cmd.setMaxLength(100);
        cmd.setText(c.sizeCommand);
        cmd.setChangedListener(v -> { if (v.contains("{value}")) { c.sizeCommand = v.startsWith("/") ? v.substring(1) : v; WibexHud.save(); } });
        addDrawableChild(cmd);
        if (client.player != null) // в главном меню шутка не запускается
            button("не нажимать", width - 100, 6, 94, LockScreen::start)
                    .setMessage(Text.literal("не нажимать").withColor(0xFF5555));
        button("Глаз крупно", 6, 54, 94, () -> client.setScreen(new CodeScreen(this)));
        button("Чат друзей", 6, 78, 94, () -> client.setScreen(new MessengerScreen()));
        button("Гардероб", 6, 102, 94, () -> client.setScreen(new WardrobeScreen()));
        button("Круг цветов и HP", 6, 30, 94, () -> client.setScreen(new ColorScreen()));
        button(c.customMenu ? "✔ Своё меню" : "✖ Своё меню", 6, 6, 94, () -> {
            c.customMenu = !c.customMenu;
            MainMenuScreen.vanilla = false;
            WibexHud.save();
            clearAndInit();
        });
        button("Назад", width / 2 - 50, height - 28, 100, () -> client.setScreen(client.player == null ? new MainMenuScreen() : new AdminScreen()));
    }

    private void nextImage() {
        try (var files = Files.list(WibexHud.IMAGES)) {
            List<String> names = files.map(p -> p.getFileName().toString()).filter(WibexHud::isImage).sorted().toList();
            if (names.isEmpty()) { status = "Положи картинку в папку картинок"; return; }
            WibexHud.config.background = names.get((names.indexOf(WibexHud.config.background) + 1) % names.size());
            status = "Фон: " + WibexHud.config.background;
            WibexHud.save();
        } catch (Exception ex) { status = "Не удалось открыть папку"; }
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float d) { Theme.background(ctx, width, height); }

    @Override
    public void render(DrawContext ctx, int mx, int my, float d) {
        super.render(ctx, mx, my, d);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 10, WibexHud.accent());
        for (int i = 0; i < 3; i++)
            ctx.drawTextWithShadow(textRenderer, LABELS[i], width / 2 - 100, 35 + i * 22, WibexHud.WHITE);
        ctx.drawCenteredTextWithShadow(textRenderer, status, width / 2, 196, WibexHud.YELLOW);
        ctx.drawCenteredTextWithShadow(textRenderer, "Команда роста ({value} = число)", width / 2, 210, WibexHud.WHITE);
    }
}
