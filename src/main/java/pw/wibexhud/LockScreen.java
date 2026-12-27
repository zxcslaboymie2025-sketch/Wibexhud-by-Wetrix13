package pw.wibexhud;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.*;

// Шуточный "винлокер": только внутри игры, по истечении минуты закрывает Minecraft
public class LockScreen extends Screen {
    private static final String PASSWORD = "бабаечкалучшая";
    private static final int EW = 66, EH = 50;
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
        // места по сетке, чтобы глаза не налезали друг на друга
        List<int[]> spots = new ArrayList<>();
        Random r = new Random(7);
        for (int y = 2; y + EH < height; y += EH + 8)
            for (int x = 4; x + EW < width; x += EW + 12) {
                int px = x + r.nextInt(9) - 4, py = y + r.nextInt(7) - 2;
                if (px + EW > width / 2 - 110 && px < width / 2 + 110 && py + EH > height / 2 - 50 && py < height / 2 + 40) continue;
                spots.add(new int[]{px, py});
            }
        Collections.shuffle(spots, r);
        int count = (int) Math.min(Math.min(36, spots.size()), 4 + (60_000 - left) / 1200);
        for (int i = 0; i < count; i++) eye(ctx, spots.get(i)[0], spots.get(i)[1], mx, my, i);
    }

    private void eye(DrawContext ctx, int x, int y, int mx, int my, int n) {
        double dx = mx - (x + EW / 2.0), dy = my - (y + EH / 2.0), len = Math.max(60, Math.hypot(dx, dy));
        float cx = (float) (dx / len) * 0.36f, cy = (float) (dy / len) * 0.18f;
        long blink = (System.currentTimeMillis() + n * 700L) % 4300;
        float open = blink < 220 ? Math.abs(blink - 110) / 110f : 1;

        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x, y);
        ctx.getMatrices().scale(0.27f, 0.27f);
        Eye.paint(ctx, 41, 23, cx * 2.2f, cy * 4, open, 0xFFFF4646, 0xFFFF6E14, 0xFF200000);
        ctx.getMatrices().popMatrix();
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float d) {
        super.render(ctx, mx, my, d);
        long sec = Math.max(0, (deadline - System.currentTimeMillis() + 999) / 1000);
        ctx.drawCenteredTextWithShadow(textRenderer, "Я же просил не нажимать", width / 2, height / 2 - 40, 0xFFFF3030);
        ctx.drawCenteredTextWithShadow(textRenderer, "Введи секретный код", width / 2, height / 2 - 24, 0xFFFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, "Minecraft закроется через " + sec + " с", width / 2, height / 2 - 8, 0xFFFF3030);
    }
}
