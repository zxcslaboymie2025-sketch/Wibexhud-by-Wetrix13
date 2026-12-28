package pw.wibexhud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.*;

public class WardrobeScreen extends Screen {
    private int page;

    public WardrobeScreen() { super(Text.literal("Гардероб")); }

    private void button(String label, int x, int y, int w, Runnable action) {
        addDrawableChild(FlatButton.builder(Text.literal(label), b -> action.run()).dimensions(x, y, w, 20).build());
    }

    @Override
    protected void init() {
        List<String> names = new ArrayList<>(Cosmetics.ALL.keySet());
        var worn = WibexHud.config.worn;
        int per = Math.max(1, (height - 70) / 22), pages = Math.max(1, (names.size() + per - 1) / per);
        page = Math.floorMod(page, pages);
        for (int i = 0; i < per && page * per + i < names.size(); i++) {
            String n = names.get(page * per + i);
            int y = 24 + i * 22;
            button((worn.contains(n) ? "✔ " : "✖ ") + n, width / 2 - 140, y, 210, () -> {
                if (!worn.remove(n)) worn.add(n);
                WibexHud.save();
                clearAndInit();
            });
            button("Изменить", width / 2 + 74, y, 66, () -> client.setScreen(new ModelerScreen(n)));
        }
        button("<", width / 2 - 190, height - 28, 24, () -> { page--; clearAndInit(); });
        button(">", width / 2 - 162, height - 28, 24, () -> { page++; clearAndInit(); });
        button("3D редактор", width / 2 - 132, height - 28, 90, () -> client.setScreen(new ModelerScreen(null)));
        button("Цвета (круг)", width / 2 - 38, height - 28, 90, () -> client.setScreen(new ColorScreen()));
        button("Обновить файлы", width / 2 + 56, height - 28, 90, () -> { Cosmetics.load(); clearAndInit(); });
        button("Готово", width / 2 + 150, height - 28, 50, this::close);
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float d) { Theme.background(ctx, width, height); }

    @Override
    public void render(DrawContext ctx, int mx, int my, float d) {
        super.render(ctx, mx, my, d);
        ctx.drawCenteredTextWithShadow(textRenderer, "Гардероб: вид от третьего лица - F5", width / 2, 8, 0xFFFFFFFF);
    }
}
