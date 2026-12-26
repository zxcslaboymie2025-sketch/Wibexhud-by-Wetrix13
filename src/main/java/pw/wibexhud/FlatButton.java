package pw.wibexhud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;

import java.util.function.Consumer;

public class FlatButton extends ClickableWidget {
    private final Consumer<FlatButton> action;

    private FlatButton(int x, int y, int w, int h, Text text, Consumer<FlatButton> action) {
        super(x, y, w, h, text);
        this.action = action;
    }

    @Override
    public void onClick(Click click, boolean doubled) { action.accept(this); }

    @Override
    protected void renderWidget(DrawContext ctx, int mx, int my, float delta) {
        var font = MinecraftClient.getInstance().textRenderer;
        boolean hover = active && isHovered();
        // неактивная кнопка вкладки = выбранная вкладка
        WibexHud.round(ctx, getX(), getY(), getWidth(), getHeight(), !active ? WibexHud.accent() : hover ? 0xE0374151 : 0xD0181824);
        if (hover) ctx.fill(getX() + 3, getY() + getHeight() - 1, getX() + getWidth() - 3, getY() + getHeight(), WibexHud.accent());
        String label = font.trimToWidth(getMessage().getString(), getWidth() - 8);
        ctx.drawCenteredTextWithShadow(font, label.equals(getMessage().getString()) ? getMessage() : Text.literal(label), getX() + getWidth() / 2, getY() + (getHeight() - 8) / 2, 0xFFE5E7EB);
    }

    @Override
    protected void appendClickableNarrations(NarrationMessageBuilder builder) { appendDefaultNarrations(builder); }

    public static Builder builder(Text text, Consumer<FlatButton> action) { return new Builder(text, action); }

    public static class Builder {
        private final Text text;
        private final Consumer<FlatButton> action;
        private int x, y, w, h;
        private Tooltip tip;

        private Builder(Text text, Consumer<FlatButton> action) { this.text = text; this.action = action; }
        public Builder dimensions(int x, int y, int w, int h) { this.x = x; this.y = y; this.w = w; this.h = h; return this; }
        public Builder tooltip(Tooltip tip) { this.tip = tip; return this; }
        public FlatButton build() {
            FlatButton b = new FlatButton(x, y, w, h, text, action);
            if (tip != null) b.setTooltip(tip);
            return b;
        }
    }
}
