package pw.wibexhud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

import java.util.function.Consumer;

public class WidgetsScreen extends Screen {
    public WidgetsScreen() { super(Text.literal("Части интерфейса")); }

    private void button(String label, int x, int y, int w, Runnable action) {
        addDrawableChild(FlatButton.builder(Text.literal(label), b -> action.run()).dimensions(x, y, w, 20).build());
    }

    private void field(int x, String value, Consumer<String> set) {
        TextFieldWidget f = new TextFieldWidget(textRenderer, x, 174, 60, 18, Text.literal("цвет"));
        f.setMaxLength(6);
        f.setText(value);
        f.setChangedListener(v -> { if (v.matches("[0-9a-fA-F]{6}")) { set.accept(v); WibexHud.save(); } });
        addDrawableChild(f);
    }

    @Override
    protected void init() {
        var c = WibexHud.config;
        int i = 0;
        for (var e : Widgets.NAMES.entrySet()) {
            String id = e.getKey();
            button((Widgets.on(id) ? "✔ " : "✖ ") + e.getValue(), width / 2 - 158 + (i % 3) * 106, 22 + (i / 3) * 21, 104, () -> {
                if (!c.enabled.remove(id)) c.enabled.add(id);
                WibexHud.save();
                clearAndInit();
            });
            i++;
        }
        field(width / 2 - 100, c.pupilColor, v -> c.pupilColor = v);
        field(width / 2 - 30, c.irisColor, v -> c.irisColor = v);
        field(width / 2 + 40, c.eyeColor, v -> c.eyeColor = v);
        button("Мой текст (art.txt)", width / 2 - 152, 196, 100, () -> Util.getOperatingSystem().open(Art.textFile().toFile()));
        button("Папка для art.gif", width / 2 - 50, 196, 100, () -> Util.getOperatingSystem().open(WibexHud.DIR.toFile()));
        button("Обновить", width / 2 + 52, 196, 100, Art::reload);
        button("Выбрать 3D цветок", width / 2 - 152, 218, 100, () -> client.setScreen(new FlowerScreen()));
        button(c.tabMarks ? "✔ Метка в табе" : "✖ Метка в табе", width / 2 + 52, 218, 100, () -> {
            c.tabMarks = !c.tabMarks;
            WibexHud.save();
            clearAndInit();
        });
        button(c.menuEye ? "✔ Глаз в меню" : "✖ Глаз в меню", width / 2 - 50, 218, 100, () -> {
            c.menuEye = !c.menuEye;
            WibexHud.save();
            clearAndInit();
        });
        button("Расставить на экране", width / 2 - 152, height - 28, 150, () -> client.setScreen(new EditorScreen()));
        button("Назад", width / 2 + 2, height - 28, 150, () -> client.setScreen(new AdminScreen()));
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float d) { Theme.background(ctx, width, height); }

    @Override
    public void render(DrawContext ctx, int mx, int my, float d) {
        super.render(ctx, mx, my, d);
        ctx.drawCenteredTextWithShadow(textRenderer, "✔ показано, ✖ убрано", width / 2, 8, 0xFFFFFFFF);
        ctx.drawTextWithShadow(textRenderer, "Зрачок", width / 2 - 100, 162, 0xFFFFFFFF);
        ctx.drawTextWithShadow(textRenderer, "Радужка", width / 2 - 30, 162, 0xFFFFFFFF);
        ctx.drawTextWithShadow(textRenderer, "Глаз", width / 2 + 40, 162, 0xFFFFFFFF);
    }
}
