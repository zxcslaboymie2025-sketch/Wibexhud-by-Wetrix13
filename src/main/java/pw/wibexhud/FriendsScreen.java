package pw.wibexhud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.*;

public class FriendsScreen extends Screen {
    private int page;

    public FriendsScreen() { super(Text.literal("Друзья")); }

    private void button(String label, int x, int y, int w, Runnable action) {
        addDrawableChild(FlatButton.builder(Text.literal(label), b -> action.run()).dimensions(x, y, w, 20).build());
    }

    @Override
    protected void init() {
        // ник вручную, если игрока нет на сервере
        TextFieldWidget field = new TextFieldWidget(textRenderer, width / 2 - 100, 24, 130, 18, Text.literal("Ник"));
        field.setMaxLength(16);
        addDrawableChild(field);
        button("+ / -", width / 2 + 36, 23, 64, () -> {
            String nick = field.getText().trim();
            if (nick.matches("\\.?[A-Za-z0-9_]{3,16}")) { Friends.toggle(nick); clearAndInit(); }
        });
        List<String> online = new ArrayList<>();
        if (client.getNetworkHandler() != null)
            for (var e : client.getNetworkHandler().getPlayerList()) {
                String n = e.getProfile().name();
                if (client.player == null || !n.equals(client.player.getGameProfile().name())) online.add(n);
            }
        // сначала друзья, потом остальные по алфавиту
        online.sort(Comparator.comparing((String n) -> !Friends.is(n)).thenComparing(String.CASE_INSENSITIVE_ORDER));
        int rows = Math.max(1, (height - 80) / 22), per = rows * 3, pages = Math.max(1, (online.size() + per - 1) / per);
        page = Math.floorMod(page, pages);
        int w = Math.min(120, width / 3 - 6);
        for (int i = 0; i < per && page * per + i < online.size(); i++) {
            String n = online.get(page * per + i);
            button((Friends.is(n) ? "✔ " : "") + n, width / 2 - (w * 3) / 2 + (i % 3) * w, 48 + (i / 3) * 22, w - 2,
                    () -> { Friends.toggle(n); clearAndInit(); });
        }
        button("<", width / 2 - 90, height - 26, 30, () -> { page--; clearAndInit(); });
        button("Готово", width / 2 - 55, height - 26, 110, this::close);
        button(">", width / 2 + 60, height - 26, 30, () -> { page++; clearAndInit(); });
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float d) { Theme.background(ctx, width, height); }

    @Override
    public void render(DrawContext ctx, int mx, int my, float d) {
        super.render(ctx, mx, my, d);
        ctx.drawCenteredTextWithShadow(textRenderer, "Друзья: нажми на игрока", width / 2, 8, 0xFF55FF55);
    }
}
