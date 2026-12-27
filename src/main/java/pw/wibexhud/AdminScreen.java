package pw.wibexhud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.*;

public class AdminScreen extends Screen {
    private static final String[] TABS = {"Муты", "Баны", "Моды", "Варны", "Курация", "КП"};
    private static String section = "Наказания", tab = "Муты";
    private int page;
    private final Map<FlatButton, String> bindable = new HashMap<>();
    private String binding; // ждём клавишу для этой команды

    public AdminScreen() { super(Text.literal("Админ-меню")); }

    private FlatButton button(String label, int x, int y, int w, Runnable action) {
        return addDrawableChild(FlatButton.builder(Text.literal(label), b -> action.run()).dimensions(x, y, w, 20).build());
    }

    private void command(String id, String label, String tip, int x, int y, int w, Runnable action) {
        Integer key = WibexHud.config.binds.get(id);
        if (key != null) label += " [" + InputUtil.Type.KEYSYM.createFromCode(key).getLocalizedText().getString() + "]";
        FlatButton b = button(label, x, y, w, action);
        b.setTooltip(Tooltip.of(Text.literal(tip + "\nПКМ: назначить клавишу")));
        bindable.put(b, id);
    }

    @Override
    protected void init() {
        bindable.clear();
        String[] sections = {"Наказания", "Удобные команды", "Оформление"};
        for (int i = 0; i < 3; i++) {
            String s = sections[i];
            button(s, width / 2 - 165 + i * 111, 18, 108, () -> {
                if (s.equals("Оформление")) client.setScreen(new ThemeScreen());
                else { section = s; page = 0; clearAndInit(); }
            }).active = !s.equals(section);
        }

        List<String[]> items = new ArrayList<>();
        int top = 64;
        if (section.equals("Наказания")) {
            int tw = Math.min(64, (width - 10) / TABS.length), left = (width - tw * TABS.length) / 2;
            for (int i = 0; i < TABS.length; i++) {
                String t = TABS[i];
                button(t, left + i * tw, 40, tw - 2, () -> { tab = t; page = 0; clearAndInit(); }).active = !t.equals(tab);
            }
            for (String[] r : WibexHud.RULES) if (r[0].equals(tab)) items.add(r);
        } else {
            TextFieldWidget home = new TextFieldWidget(textRenderer, width / 2 - 100, 41, 120, 18, Text.literal("Хом"));
            home.setMaxLength(32);
            home.setText(WibexHud.config.lastHome);
            home.setChangedListener(v -> { WibexHud.config.lastHome = v.trim(); WibexHud.save(); });
            addDrawableChild(home);
            command("home", "/home", "Телепорт в хом из поля слева", width / 2 + 24, 40, 76, () -> { Commands.run(client, "home"); });
            items.addAll(Commands.QUICK);

            // размер игрока: готовые значения или своё
            top = 86;
            String[] sizes = {"0.5", "0.75", "1"};
            for (int i = 0; i < 3; i++) {
                String v = sizes[i];
                command("size|" + v, "Рост " + v, "/" + WibexHud.config.sizeCommand.replace("{value}", v),
                        width / 2 - 158 + i * 66, 62, 64, () -> Commands.run(client, "size|" + v));
            }
            TextFieldWidget size = new TextFieldWidget(textRenderer, width / 2 + 44, 63, 46, 18, Text.literal("Свой размер"));
            size.setMaxLength(6);
            size.setText(WibexHud.config.lastSize);
            // запятую заменяем на точку
            size.setChangedListener(v -> { WibexHud.config.lastSize = v.trim().replace(',', '.'); WibexHud.save(); });
            addDrawableChild(size);
            command("size|custom", "Задать", "Отправить свой размер из поля слева",
                    width / 2 + 94, 62, 64, () -> Commands.run(client, "size|custom"));
        }

        int rows = Math.max(1, (height - top - 36) / 22), per = rows * 2, pages = Math.max(1, (items.size() + per - 1) / per);
        page = Math.floorMod(page, pages);
        int bw = Math.min(190, width / 2 - 8);
        for (int i = 0; i < per && page * per + i < items.size(); i++) {
            String[] r = items.get(page * per + i);
            int x = width / 2 - bw - 2 + (i % 2) * (bw + 4), y = top + (i / 2) * 22;
            if (r.length == 2)
                command("q|" + r[1], r[0], "/" + r[1], x, y, bw, () -> Commands.run(client, "q|" + r[1]));
            else
                command(Commands.id(r), (r[1].equals("-") ? "" : r[1] + " ") + r[2],
                        r[2] + "\nСрок: " + r[4] + "\nКоманда: " + r[3], x, y, bw, () -> Commands.run(client, Commands.id(r)));
        }
        button("<", width / 2 - 100, height - 28, 30, () -> { page--; clearAndInit(); });
        button("Настройка HUD", width / 2 - 65, height - 28, 130, () -> client.setScreen(new EditorScreen()));
        button("Виджеты", width / 2 - 170, height - 28, 66, () -> client.setScreen(new WidgetsScreen()));
        button("Блокнот", width / 2 + 104, height - 28, 66, () -> client.setScreen(new NotesScreen()));
        button(">", width / 2 + 70, height - 28, 30, () -> { page++; clearAndInit(); });
    }

    private void send(String cmd) {
        if (client.player == null) return;
        if (cmd.startsWith("!")) client.player.networkHandler.sendChatMessage(cmd);
        else client.player.networkHandler.sendChatCommand(cmd);
    }

    static void punish(String[] rule, String nick) {
        Popup popup = new Popup(new AdminScreen(), rule);
        popup.nick = nick;
        popup.filter = nick;
        MinecraftClient.getInstance().setScreen(popup);
    }

    // открыть окно наказания по горячей клавише
    static void open(String[] rule) { MinecraftClient.getInstance().setScreen(new Popup(new AdminScreen(), rule)); }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == 1)
            for (var e : bindable.entrySet())
                if (e.getKey().isMouseOver(click.x(), click.y())) { binding = e.getValue(); return true; }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (binding == null) return super.keyPressed(input);
        if (input.key() == GLFW.GLFW_KEY_DELETE) WibexHud.config.binds.remove(binding);
        else if (input.key() != GLFW.GLFW_KEY_ESCAPE) {
            WibexHud.config.binds.values().removeIf(k -> k == input.key());
            WibexHud.config.binds.put(binding, input.key());
        }
        binding = null;
        WibexHud.save();
        clearAndInit();
        return true;
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float d) { Theme.background(ctx, width, height); }

    @Override
    public void render(DrawContext ctx, int mx, int my, float d) {
        super.render(ctx, mx, my, d);
        if (binding == null) // логотип рядом с названием
            ctx.drawTexture(net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED,
                    net.minecraft.util.Identifier.of("wibexhud", "icon.png"), width / 2 - 56, 1, 0f, 0f, 16, 16, 16, 16);
        ctx.drawCenteredTextWithShadow(textRenderer, binding == null ? "Админ-меню"
                : "Нажми клавишу (Esc: отмена, Delete: убрать)", width / 2, 5, binding == null ? WibexHud.WHITE : WibexHud.YELLOW);
    }

    // Маленькое окно поверх меню
    private static class Popup extends Screen {
        private final AdminScreen parent;
        private final String[] rule, times;
        private String nick = "", filter = "";
        private int time, scroll;
        private final List<FlatButton> nickButtons = new ArrayList<>();
        private FlatButton sendButton;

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
                FlatButton b = FlatButton.builder(Text.empty(), w -> { nick = w.getMessage().getString(); refresh(); })
                        .dimensions(x, top + 42 + i * 21, 180, 20).build();
                nickButtons.add(addDrawableChild(b));
            }
            if (rule[3].contains("{time}"))
                addDrawableChild(FlatButton.builder(Text.literal("Срок: " + times[time]), b -> {
                    time = (time + 1) % times.length;
                    b.setMessage(Text.literal("Срок: " + times[time]));
                }).dimensions(x, top + 150, 180, 20).build());
            sendButton = addDrawableChild(FlatButton.builder(Text.literal("Отправить в чат"), b -> {
                String reason = rule[1].equals("Мод") ? "запрещенный мод " + rule[2] : rule[1];
                parent.send(rule[3].replace("{nick}", nick).replace("{time}", times[time]).replace("{reason}", reason));
                client.setScreen(null);
            }).dimensions(x, top + 172, 118, 20).build());
            addDrawableChild(FlatButton.builder(Text.literal("Отмена"), b -> close())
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
                FlatButton b = nickButtons.get(i);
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
            if (parent.width == width && parent.height == height) {
                parent.renderBackground(ctx, -1, -1, d);
                parent.render(ctx, -1, -1, d);
            }
            ctx.createNewRootLayer();
            int x = width / 2 - 98, y = height / 2 - 108;
            WibexHud.round(ctx, x - 1, y - 1, 198, 218, WibexHud.accent());
            WibexHud.round(ctx, x, y, 196, 216, 0xFF15151F);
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
