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

    @Override
    protected void init() {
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
    public void render(DrawContext ctx, int mx, int my, float d) {
        super.render(ctx, mx, my, d);
        float scale = Math.min(width / 504f, (height - 30) / 368f);
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate((width - 504 * scale) / 2, (height - 28 - 368 * scale) / 2);
        ctx.getMatrices().scale(scale, scale);
        Eye.big(ctx);
        ctx.getMatrices().popMatrix();
    }

    @Override
    public void close() { client.setScreen(parent); }
}
