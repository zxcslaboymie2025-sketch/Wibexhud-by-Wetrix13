package pw.wibexhud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.*;

public class MessengerScreen extends Screen {
    private static String draft = "";
    private TextFieldWidget input, idField, serverField;
    private int seen, page;

    public MessengerScreen() { super(Text.literal("Чат WibeX")); }

    private FlatButton button(String label, int x, int y, int w, Runnable action) {
        return addDrawableChild(FlatButton.builder(Text.literal(label), b -> action.run()).dimensions(x, y, w, 20).build());
    }

    private TextFieldWidget field(int x, int y, int w, int max, String value) {
        TextFieldWidget f = new TextFieldWidget(textRenderer, x, y, w, 18, Text.literal(""));
        f.setMaxLength(max);
        f.setText(value);
        return addDrawableChild(f);
    }

    @Override
    protected void init() {
        seen = Messenger.version;
        input = null;
        if (Messenger.account.id == null) { // первый вход
            serverField = field(width / 2 - 120, height / 2 - 20, 240, 100, Messenger.account.server);
            button("Получить мой ID", width / 2 - 100, height / 2 + 6, 200, () -> {
                String url = serverField.getText().trim().replaceAll("/+$", "");
                if (!url.startsWith("http")) url = "http://" + url;
                Messenger.account.server = url;
                Messenger.save();
                Messenger.status = "Подключаюсь...";
                Messenger.register();
            });
            button("Назад", width / 2 - 50, height - 28, 100, this::close);
            return;
        }
        button("Мой ID: " + Messenger.account.id, 6, 6, 110, () -> {
            client.keyboard.setClipboard(Messenger.account.id);
            Messenger.status = "ID скопирован";
        });
        idField = field(122, 7, 70, 8, "");
        button("Написать", 196, 6, 60, () -> Messenger.call("/open", a -> open(a.get("chat").getAsString()),
                "target", idField.getText().trim()));
        button("+ в группу", 260, 6, 66, () -> Messenger.call("/invite", a -> open(a.get("chat").getAsString()),
                "chat", Messenger.current, "target", idField.getText().trim()));

        int per = Math.max(1, (height - 100) / 22), i = 0;
        page = Math.floorMod(page, Math.max(1, (Messenger.chats.size() + per - 1) / per));
        for (var chat : Messenger.chats.entrySet()) {
            int row = i++ - page * per;
            if (row < 0 || row >= per) continue;
            button(chat.getValue().isEmpty() ? "(пусто)" : chat.getValue(), 6, 32 + row * 22, 110, () -> open(chat.getKey()))
                    .active = !chat.getKey().equals(Messenger.current);
        }
        button("Ещё чаты", 6, height - 50, 110, () -> { page++; clearAndInit(); });
        button("Выйти из чата", 6, height - 26, 110, () -> Messenger.call("/leave", a -> open(null), "chat", Messenger.current));

        input = field(122, height - 25, width - 200, 200, draft);
        input.setChangedListener(v -> draft = v);
        button("Отправить", width - 74, height - 26, 68, this::send);
    }

    private void open(String chat) {
        Messenger.current = chat;
        Messenger.status = "";
        if (client.currentScreen == this) clearAndInit();
    }

    private void send() {
        String text = draft.trim();
        if (text.isEmpty() || Messenger.current == null) return;
        Messenger.call("/send", a -> {
            draft = "";
            if (input != null) input.setText("");
        }, "chat", Messenger.current, "text", text);
    }

    @Override
    public boolean keyPressed(KeyInput key) {
        if (input != null && input.isFocused() && (key.key() == GLFW.GLFW_KEY_ENTER || key.key() == GLFW.GLFW_KEY_KP_ENTER)) {
            send();
            return true;
        }
        return super.keyPressed(key);
    }

    @Override
    public void tick() {
        if (seen != Messenger.version) clearAndInit();
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float d) {
        ctx.fill(0, 0, width, height, 0xFF0C0B12);
        Theme.background(ctx, width, height);
        if (Messenger.account.id != null) {
            WibexHud.panel(ctx, 2, 30, 118, height - 84);
            WibexHud.panel(ctx, 122, 30, width - 128, height - 60);
        }
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float d) {
        super.render(ctx, mx, my, d);
        if (Messenger.account.id == null) {
            ctx.drawCenteredTextWithShadow(textRenderer, "Адрес чат-сервера, например 12.34.56.78:8765", width / 2, height / 2 - 34, 0xFFFFFFFF);
            ctx.drawCenteredTextWithShadow(textRenderer, Messenger.status, width / 2, height / 2 + 32, 0xFFFFDD55);
            return;
        }
        ctx.drawTextWithShadow(textRenderer, Messenger.status, 332, 12, 0xFFFFDD55);
        int y = height - 34;
        for (int i = Messenger.messages.size() - 1; i >= 0 && y > 40; i--) { // новые снизу
            var m = Messenger.messages.get(i);
            if (!m.chat().equals(Messenger.current)) continue;
            List<OrderedText> lines = textRenderer.wrapLines(Text.literal(m.from() + ": " + m.text()), width - 142);
            boolean own = m.from().equals(client.getSession().getUsername());
            for (int k = lines.size() - 1; k >= 0 && y > 40; k--) {
                y -= 10;
                ctx.drawTextWithShadow(textRenderer, lines.get(k), 128, y, own ? WibexHud.accent() : 0xFFE5E7EB);
            }
            y -= 3;
        }
        if (Messenger.current == null)
            ctx.drawTextWithShadow(textRenderer, "Введи ID друга и нажми «Написать»", 128, 40, 0xFFAAAAAA);
    }
}
