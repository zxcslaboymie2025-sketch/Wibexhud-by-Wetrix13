package pw.wibexhud;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.realms.gui.screen.RealmsMainScreen;
import net.minecraft.text.Text;

// Главное меню в стиле худа
public class MainMenuScreen extends Screen {
    static boolean vanilla; // нажали "Обычное меню": до перезапуска не подменяем

    public MainMenuScreen() { super(Text.literal("WibeX HUD")); }

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (WibexHud.config.customMenu && !vanilla && mc.currentScreen != null
                    && mc.currentScreen.getClass() == TitleScreen.class)
                mc.setScreen(new MainMenuScreen());
        });
    }

    private void button(String label, int x, int y, int w, Runnable action) {
        addDrawableChild(FlatButton.builder(Text.literal(label), b -> action.run()).dimensions(x, y, w, 20).build());
    }

    @Override
    protected void init() {
        int x = width / 2 - 100, y = Math.max(92, height / 2 - 40);
        button("Одиночная игра", x, y, 200, () -> client.setScreen(new SelectWorldScreen(this)));
        button("Сетевая игра", x, y += 23, 200, () -> client.setScreen(new MultiplayerScreen(this)));
        button("Minecraft Realms", x, y += 23, 200, () -> client.setScreen(new RealmsMainScreen(this)));
        if (FabricLoader.getInstance().isModLoaded("modmenu")) button("Моды", x, y += 23, 200, this::openMods);
        button("Настройки", x, y += 23, 98, () -> client.setScreen(new OptionsScreen(this, client.options)));
        button("Настройки худа", x + 102, y, 98, () -> client.setScreen(new ThemeScreen()));
        button("Обычное меню", x, y += 23, 98, () -> { vanilla = true; client.setScreen(new TitleScreen()); });
        button("Выйти из игры", x + 102, y, 98, client::scheduleStop);
        button("Гардероб", width - 86, 30, 80, () -> client.setScreen(new WardrobeScreen()));
        button("Чат друзей", width - 86, 6, 80, () -> client.setScreen(new MessengerScreen()));
    }

    private void openMods() {
        try { // Mod Menu не обязателен, поэтому вызываем его без прямой зависимости
            Object screen = Class.forName("com.terraformersmc.modmenu.api.ModMenuApi")
                    .getMethod("createModsScreen", Screen.class).invoke(null, this);
            client.setScreen((Screen) screen);
        } catch (Exception ex) { ex.printStackTrace(); }
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.gui.Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) return true;
        int top = Math.max(92, height / 2 - 40);
        if (click.y() < top - 26 && Math.abs(click.x() - width / 2.0) < 70) { // нажатие на глаз
            client.setScreen(new CodeScreen(this));
            return true;
        }
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float d) {
        ctx.fill(0, 0, width, height, 0xFF000000);
        Theme.background(ctx, width, height);
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float d) {
        super.render(ctx, mx, my, d);
        int top = Math.max(92, height / 2 - 40);
        float scale = Math.min(0.75f, (top - 30) / (float) Eye.H); // глаз над кнопками
        float ex = width / 2f - Eye.W * scale / 2, ey = top - 26 - Eye.H * scale;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(ex, ey);
        ctx.getMatrices().scale(scale, scale);
        Eye.draw(ctx, width / 2f, ey + Eye.H * scale / 2);
        ctx.getMatrices().popMatrix();

        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(width / 2f, top - 22);
        ctx.getMatrices().scale(2, 2);
        ctx.drawCenteredTextWithShadow(textRenderer, "WibeX HUD", 0, 0, WibexHud.accent());
        ctx.getMatrices().popMatrix();
        ctx.drawTextWithShadow(textRenderer, client.getSession().getUsername(), 6, height - 12, 0xFFAAAAAA);
    }
}
