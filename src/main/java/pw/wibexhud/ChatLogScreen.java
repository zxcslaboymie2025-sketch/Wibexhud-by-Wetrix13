package pw.wibexhud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.text.Text;

// Последние 15 сообщений: нажми на строку, чтобы открыть окно наказания
public class ChatLogScreen extends Screen {
    public ChatLogScreen() { super(Text.literal("Последние сообщения")); }

    @Override
    protected void init() {
        int i = 0, w = Math.min(420, width - 16);
        for (ChatWatch.Line m : ChatWatch.log) {
            boolean bad = !m.code().isEmpty();
            var button = FlatButton.builder(Text.literal((bad ? "⚠ " + m.code() + " " : "") + m.nick() + ": " + m.text())
                            .withColor(bad ? 0xFF6B6B : 0xE5E7EB), b -> {
                        String[] rule = ChatWatch.rule(bad ? m.code() : "4.11");
                        if (rule != null) AdminScreen.punish(rule, m.nick());
                    }).dimensions((width - w) / 2, 22 + i++ * 15, w, 14).build();
            button.setTooltip(Tooltip.of(Text.literal(m.nick() + ": " + m.text())));
            addDrawableChild(button);
        }
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float d) { Theme.background(ctx, width, height); }

    @Override
    public void render(DrawContext ctx, int mx, int my, float d) {
        super.render(ctx, mx, my, d);
        ctx.drawCenteredTextWithShadow(textRenderer, ChatWatch.log.isEmpty() ? "Сообщений пока нет" : "Последние сообщения",
                width / 2, 8, 0xFFFFFFFF);
    }
}
