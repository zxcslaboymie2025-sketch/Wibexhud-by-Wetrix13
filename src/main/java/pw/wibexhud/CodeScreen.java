package pw.wibexhud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.nio.charset.StandardCharsets;

// Код из глаза крупно и ровно: по 8 бит, чтобы его можно было расшифровать с фото
public class CodeScreen extends Screen {
    private final Screen parent;

    public CodeScreen(Screen parent) {
        super(Text.literal("01"));
        this.parent = parent;
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float d) { ctx.fill(0, 0, width, height, 0xFF000000); }

    private static boolean unlocked; // секрет: 5 быстрых нажатий по зрачку
    private int taps;
    private long lastTap;

    private float scale() { return Math.min((width - 8f) / Eye.W, (height - 34f) / Eye.H); }

    @Override
    protected void init() {
        if (unlocked)
            addDrawableChild(FlatButton.builder(Text.literal("Копировать код"), b -> {
                StringBuilder code = new StringBuilder();
                for (byte v : "кодбабаечкалучшая".getBytes(StandardCharsets.UTF_8))
                    code.append(String.format("%8s", Integer.toBinaryString(v & 255)).replace(' ', '0')).append(' ');
                client.keyboard.setClipboard(code.toString().trim());
                b.setMessage(Text.literal("Скопировано"));
            }).dimensions(width / 2 - 102, height - 24, 100, 20).build());
        addDrawableChild(FlatButton.builder(Text.literal("Назад"), b -> close())
                .dimensions(width / 2 + 2, height - 24, 100, 20).build());
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.gui.Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) return true;
        double dx = click.x() - width / 2.0, dy = click.y() - (height - 28) / 2.0;
        if (unlocked || Math.hypot(dx, dy) > 14 * scale()) return false;
        long now = System.currentTimeMillis();
        taps = now - lastTap < 1200 ? taps + 1 : 1;
        lastTap = now;
        if (client.player != null)
            client.player.playSound(net.minecraft.sound.SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), 1f, 0.6f + taps * 0.2f);
        if (taps >= 5) { unlocked = true; clearAndInit(); }
        return true;
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float d) {
        super.render(ctx, mx, my, d);
        float scale = scale();
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate((width - Eye.W * scale) / 2, (height - 28 - Eye.H * scale) / 2);
        ctx.getMatrices().scale(scale, scale);
        Eye.big(ctx);
        ctx.getMatrices().popMatrix();
    }

    @Override
    public void close() { client.setScreen(parent); }
}
