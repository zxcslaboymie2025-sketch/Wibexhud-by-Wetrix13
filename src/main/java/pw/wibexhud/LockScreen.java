package pw.wibexhud;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.Random;

// Шуточный "винлокер": только внутри игры, по истечении минуты закрывает Minecraft
public class LockScreen extends Screen {
    private static final String PASSWORD = "бабаечкалучшая";
    private static final String[] EYE = {
            "   0110100   ", " 01       10 ", "0           1", " 10       01 ", "   1001011   "};
    private static long deadline;
    private static String typed = "";

    private LockScreen() { super(Text.literal("Не нажимать")); }

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (deadline == 0) return;
            if (mc.player == null) deadline = 0; // вышел из мира или с сервера
            else if (System.currentTimeMillis() > deadline) {
                deadline = 0;
                mc.scheduleStop(); // обычный выход из игры, мир сохраняется
            } else if (!(mc.currentScreen instanceof LockScreen)) mc.setScreen(new LockScreen());
        });
    }

    static void start() {
        deadline = System.currentTimeMillis() + 60_000;
        typed = "";
        net.minecraft.client.MinecraftClient.getInstance().setScreen(new LockScreen());
    }

    @Override
    protected void init() {
        TextFieldWidget field = new TextFieldWidget(textRenderer, width / 2 - 80, height / 2 + 8, 160, 20, Text.literal("Пароль"));
        field.setMaxLength(32);
        field.setText(typed);
        field.setChangedListener(v -> {
            typed = v;
            if (v.trim().equalsIgnoreCase(PASSWORD)) {
                deadline = 0;
                client.setScreen(new LetterScreen());
            }
        });
        addDrawableChild(field);
        setInitialFocus(field);
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float d) {
        ctx.fill(0, 0, width, height, 0xFF000000);
        long left = Math.max(0, deadline - System.currentTimeMillis());
        int count = (int) Math.min(80, 3 + (60_000 - left) / 500); // глаз становится всё больше
        Random r = new Random(7);
        for (int i = 0, drawn = 0; drawn < count && i < 1000; i++) {
            int x = r.nextInt(Math.max(1, width - 40)), y = r.nextInt(Math.max(1, height - 20));
            // середину оставляем для ввода
            if (x + 40 > width / 2 - 110 && x < width / 2 + 110 && y + 20 > height / 2 - 50 && y < height / 2 + 40) continue;
            eye(ctx, x, y, mx, my);
            drawn++;
        }
    }

    private void eye(DrawContext ctx, int x, int y, int mx, int my) {
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x, y);
        ctx.getMatrices().scale(0.5f, 0.5f);
        for (int row = 0; row < EYE.length; row++)
            ctx.drawText(textRenderer, EYE[row], 0, row * 8, 0xFFD01010, false);
        // зрачок тянется к курсору
        double dx = mx - (x + 20), dy = my - (y + 10), len = Math.max(1, Math.hypot(dx, dy));
        int px = 30 + (int) (dx / len * 16), py = 12 + (int) (dy / len * 6);
        ctx.drawText(textRenderer, "11", px, py, 0xFFFF3030, false);
        ctx.drawText(textRenderer, "11", px, py + 7, 0xFFFF3030, false);
        ctx.getMatrices().popMatrix();
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float d) {
        super.render(ctx, mx, my, d);
        long sec = Math.max(0, (deadline - System.currentTimeMillis() + 999) / 1000);
        ctx.drawCenteredTextWithShadow(textRenderer, "Я же просил не нажимать", width / 2, height / 2 - 40, 0xFFFF3030);
        ctx.drawCenteredTextWithShadow(textRenderer, "Напиши: " + PASSWORD, width / 2, height / 2 - 24, 0xFFFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, "Minecraft закроется через " + sec + " с", width / 2, height / 2 - 8, 0xFFFF3030);
    }
}
