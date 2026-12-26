package pw.wibexhud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

public class AdminScreen extends Screen {
    private static final String[] TABS = {"Муты", "Баны", "Моды", "Варны", "Курация", "КП"};
    private static String tab = "Муты";
    private int page;

    public AdminScreen() { super(Text.literal("Админ-меню")); }

    private ButtonWidget button(String label, int x, int y, int w, Runnable action) {
        return addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> action.run()).dimensions(x, y, w, 20).build());
    }

    @Override
    protected void init() {
        int tw = Math.min(70, (width - 10) / TABS.length), left = (width - tw * TABS.length) / 2;
        for (int i = 0; i < TABS.length; i++) {
            String t = TABS[i];
            button(t, left + i * tw, 20, tw - 2, () -> { tab = t; page = 0; clearAndInit(); }).active = !t.equals(tab);
        }
        List<String[]> rules = new ArrayList<>(WibexHud.RULES);
        rules.removeIf(r -> !r[0].equals(tab));
        int rows = Math.max(1, (height - 85) / 22), per = rows * 2, pages = Math.max(1, (rules.size() + per - 1) / per);
        page = Math.floorMod(page, pages);
        int bw = Math.min(200, width / 2 - 8);
        for (int i = 0; i < per && page * per + i < rules.size(); i++) {
            String[] r = rules.get(page * per + i);
            button((r[1].equals("-") ? "" : r[1] + " ") + r[2], width / 2 - bw - 2 + (i % 2) * (bw + 4), 48 + (i / 2) * 22, bw, () -> pick(r))
                    .setTooltip(Tooltip.of(Text.literal(r[2] + "\nПункт: " + r[1] + "\nСрок: " + r[4] + "\nКоманда: " + r[3])));
        }
        button("<", width / 2 - 100, height - 28, 30, () -> { page--; clearAndInit(); });
        button("Настройка HUD", width / 2 - 65, height - 28, 130, () -> client.setScreen(new EditorScreen()));
        button(">", width / 2 + 70, height - 28, 30, () -> { page++; clearAndInit(); });
    }

    static void punish(String[] rule, String nick) {
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        Popup popup = new Popup(new AdminScreen(), rule);
        popup.nick = nick;
        popup.filter = nick;
        mc.setScreen(popup);
    }

    private void pick(String[] r) {
        if (r[3].contains("{nick}")) client.setScreen(new Popup(this, r));
        else { send(r[3]); close(); }
    }

    private void send(String cmd) {
        if (client.player == null) return;
        if (cmd.startsWith("!")) client.player.networkHandler.sendChatMessage(cmd);
        else client.player.networkHandler.sendChatCommand(cmd);
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float d) { ctx.fill(0, 0, width, height, 0xA0000000); }

    @Override
    public void render(DrawContext ctx, int mx, int my, float d) {
        super.render(ctx, mx, my, d);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 7, 0xFFFFFFFF);
    }

    // Маленькое окно поверх меню
    private static class Popup extends Screen {
        private final AdminScreen parent;
        private final String[] rule, times;
        private String nick = "", filter = "";
        private int time, scroll;
        private final List<ButtonWidget> nickButtons = new ArrayList<>();
        private ButtonWidget sendButton;

        Popup(AdminScreen parent, String[] rule) {
            super(Text.literal(rule[2]));
            this.parent = parent;
            this.rule = rule;
            this.times = rule[4].split(",");
        }

        @Override
        protected void init() {
                        int x = width / 2 - 90, top = height / 2 - 100;
            TextFieldWidget field = new TextFieldWidget(textRenderer, x, top + 20, 180, 18, Text.literal("Ник"));
            field.setMaxLength(16);
            field.setText(filter);
            field.setTooltip(Tooltip.of(Text.literal("Впиши ник или выбери из списка. Колёсико листает список")));
            // можно выбрать из списка или вписать ник вручную (игрок офлайн)
            field.setChangedListener(s -> { filter = s; nick = s.trim(); scroll = 0; refresh(); });
            addDrawableChild(field);
            nickButtons.clear();
            for (int i = 0; i < 5; i++) {
                ButtonWidget b = ButtonWidget.builder(Text.empty(), w -> { nick = w.getMessage().getString(); refresh(); })
                        .dimensions(x, top + 42 + i * 21, 180, 20).build();
                nickButtons.add(addDrawableChild(b));
            }
            if (rule[3].contains("{time}"))
                addDrawableChild(ButtonWidget.builder(Text.literal("Срок: " + times[time]), b -> {
                    time = (time + 1) % times.length;
                    b.setMessage(Text.literal("Срок: " + times[time]));
                }).dimensions(x, top + 150, 180, 20).build());
            sendButton = addDrawableChild(ButtonWidget.builder(Text.literal("Отправить в чат"), b -> {
                String reason = rule[1].equals("Мод") ? "запрещенный мод " + rule[2] : rule[1];
                parent.send(rule[3].replace("{nick}", nick).replace("{time}", times[time]).replace("{reason}", reason));
                client.setScreen(null);
            }).dimensions(x, top + 172, 118, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Отмена"), b -> close())
                    .dimensions(x + 120, top + 172, 60, 20).build());
            sendButton.setTooltip(Tooltip.of(Text.literal("Сразу отправит команду. Проверь ник и срок!")));
            refresh();
        }

        private List<String> players() {
            List<String> names = new ArrayList<>();
            if (client.getNetworkHandler() != null)
                for (var e : client.getNetworkHandler().getPlayerList()) {
                    String n = e.getProfile().name();
                    if (n.toLowerCase().contains(filter.toLowerCase())) names.add(n);
                }
            names.sort(String.CASE_INSENSITIVE_ORDER);
            return names;
        }

        private void refresh() {
            List<String> names = players();
            scroll = Math.max(0, Math.min(scroll, names.size() - 5));
            for (int i = 0; i < nickButtons.size(); i++) {
                ButtonWidget b = nickButtons.get(i);
                b.visible = scroll + i < names.size();
                if (b.visible) b.setMessage(Text.literal(names.get(scroll + i)));
            }
            if (sendButton != null) sendButton.active = nick.matches("\\.?[A-Za-z0-9_]{3,16}");
        }

        @Override
        public boolean mouseScrolled(double mx, double my, double h, double v) {
            scroll -= (int) Math.signum(v);
            refresh();
            return true;
        }

        @Override
        public void renderBackground(DrawContext ctx, int mx, int my, float d) {
            if (parent.width == width && parent.height == height) parent.render(ctx, -1, -1, d);
            ctx.createNewRootLayer();
            int x = width / 2 - 98, y = height / 2 - 108;
            ctx.fill(x - 1, y - 1, x + 197, y + 217, 0xFFFFFFFF);
            ctx.fill(x, y, x + 196, y + 216, 0xFF2B2B2B);
        }

        @Override
        public void render(DrawContext ctx, int mx, int my, float d) {
            super.render(ctx, mx, my, d);
            ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, height / 2 - 102, 0xFFFFFF55);
            ctx.drawCenteredTextWithShadow(textRenderer, "Игрок: " + (nick.isEmpty() ? "не выбран" : nick), width / 2, height / 2 + 41, 0xFFAAAAAA);
        }

        @Override
        public void close() { client.setScreen(parent); }
    }
}
