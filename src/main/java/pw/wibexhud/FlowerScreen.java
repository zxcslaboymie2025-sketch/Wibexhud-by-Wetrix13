package pw.wibexhud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public class FlowerScreen extends Screen {
    public FlowerScreen() { super(Text.literal("Выбор цветка")); }

    private FlatButton button(String label, int x, int y, int w, Runnable action) {
        return addDrawableChild(FlatButton.builder(Text.literal(label), b -> action.run()).dimensions(x, y, w, 20).build());
    }

    @Override
    protected void init() {
        var c = WibexHud.config;
        int w = Math.min(106, (width - 16) / 4);
        for (int i = 0; i < Flower3D.FLOWERS.length; i++) {
            int index = i;
            button(Flower3D.name(i), width / 2 - w * 2 + (i % 4) * w, 22 + (i / 4) * 21, w - 2, () -> {
                c.flower = index;
                c.flowerCycle = false;
                c.enabled.add("flower3d");
                WibexHud.save();
                clearAndInit();
            }).active = c.flowerCycle || c.flower != i;
        }
        button(c.flowerCycle ? "✔ Все по очереди" : "✖ Все по очереди", width / 2 - 152, height - 28, 150, () -> {
            c.flowerCycle = !c.flowerCycle;
            c.enabled.add("flower3d");
            WibexHud.save();
            clearAndInit();
        });
        button("Назад", width / 2 + 2, height - 28, 150, () -> client.setScreen(new WidgetsScreen()));
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float d) { Theme.background(ctx, width, height); }

    @Override
    public void render(DrawContext ctx, int mx, int my, float d) {
        super.render(ctx, mx, my, d);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 8, 0xFFFFFFFF);
    }
}
