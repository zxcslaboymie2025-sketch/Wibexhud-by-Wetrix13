package pw.wibexhud;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.sound.SoundEvents;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;

// Подсказывает о возможных нарушениях. Сам никого не наказывает.
public class ChatWatch {
    private record Alert(String nick, String code, String text, long time) {}
    private record Sent(String text, long time) {}
    private static final List<Alert> alerts = new ArrayList<>();
    private static final Map<String, List<Sent>> history = new HashMap<>();
    private static final List<String[]> filters = new ArrayList<>();
    private static final Map<String, Pattern> patterns = new HashMap<>();

    static void register() {
        load();
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, time) -> {
            if (sender == null) parse(message.getString());
            else check(sender.name(), signed == null ? message.getString() : signed.getSignedContent());
        });
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) parse(message.getString());
        });
    }

    private static void load() {
        try {
            Path file = WibexHud.DIR.resolve("chatfilter.txt");
            Files.createDirectories(WibexHud.DIR);
            if (!Files.exists(file))
                try (InputStream in = ChatWatch.class.getResourceAsStream("/chatfilter.txt")) { Files.copy(in, file); }
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                String[] p = line.split(";", 2);
                if (line.startsWith("#") || p.length != 2) continue;
                patterns.put(p[1], Pattern.compile(p[1], Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS));
                filters.add(p);
            }
        } catch (Exception ex) { ex.printStackTrace(); }
    }

    // Чат серверных плагинов: "[Ранг] Ник: текст" или "Ник » текст"
    private static void parse(String line) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getNetworkHandler() == null) return;
        var m = Pattern.compile("[:»➜>]").matcher(line);
        if (!m.find()) return;
        String[] words = line.substring(0, m.start()).split("[^A-Za-z0-9_]+");
        for (int i = words.length - 1; i >= 0; i--)
            for (var e : mc.getNetworkHandler().getPlayerList())
                if (e.getProfile().name().equals(words[i])) {
                    check(words[i], line.substring(m.end()).trim());
                    return;
                }
    }

    private static void check(String nick, String text) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || nick.equals(mc.player.getGameProfile().name()) || text.isBlank()) return;
        long now = System.currentTimeMillis();

        // 4.1: пять одинаковых сообщений за минуту
        List<Sent> list = history.computeIfAbsent(nick, k -> new ArrayList<>());
        list.removeIf(s -> now - s.time() > 60_000);
        String norm = text.toLowerCase().replaceAll("\\s+", "");
        list.add(new Sent(norm, now));
        if (list.stream().filter(s -> s.text().equals(norm)).count() == 5) add(nick, "4.1", text, now);

        // 4.2.1: капс, от трёх слов и больше половины букв
        long letters = text.chars().filter(Character::isLetter).count();
        long upper = text.chars().filter(Character::isUpperCase).count();
        if (text.trim().split("\\s+").length >= 3 && upper * 2 > letters) add(nick, "4.2.1", text, now);

        // 4.2: больше 10 одинаковых знаков подряд
        if (text.matches(".*([^\\p{L}\\s])\\1{10,}.*")) add(nick, "4.2", text, now);

        for (String[] f : filters)
            if (patterns.get(f[1]).matcher(text).find()) add(nick, f[0], text, now);
    }

    private static void add(String nick, String code, String text, long now) {
        if (alerts.stream().anyMatch(a -> a.nick().equals(nick) && a.code().equals(code) && now - a.time() < 10_000)) return;
        alerts.add(0, new Alert(nick, code, text, now));
        if (alerts.size() > 4) alerts.remove(4);
        var player = MinecraftClient.getInstance().player;
        if (player != null) player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1f, 1f);
    }

    private static String[] rule(String code) {
        for (String[] r : WibexHud.RULES) if (r[1].equals(code)) return r;
        return null;
    }

    static void openLatest(MinecraftClient mc) {
        if (alerts.isEmpty()) return;
        Alert a = alerts.get(0);
        String[] r = rule(a.code());
        if (r != null) { alerts.remove(0); AdminScreen.punish(r, a.nick()); }
    }

    static void render(DrawContext ctx, boolean preview) {
        long now = System.currentTimeMillis();
        alerts.removeIf(a -> now - a.time() > 20_000);
        if (alerts.isEmpty() && !preview) return;
        List<Alert> shown = alerts.isEmpty() ? List.of(new Alert("Игрок", "4.2.1", "ПРИМЕР НАРУШЕНИЯ В ЧАТЕ", now)) : alerts;
        var font = MinecraftClient.getInstance().textRenderer;
        WibexHud.draw(ctx, WibexHud.config.alerts, () -> {
            int y = 0;
            for (Alert a : shown) {
                String[] r = rule(a.code());
                WibexHud.panel(ctx, 0, y, 170, 34);
                long left = Math.max(0, 20_000 - (now - a.time()));
                ctx.fill(6, y + 32, 6 + (int) (158 * left / 20_000), y + 33, WibexHud.RED);
                ctx.drawTextWithShadow(font, font.trimToWidth("⚠ " + a.nick() + " • " + a.code(), 162), 6, y + 3, 0xFFFF5555);
                ctx.drawTextWithShadow(font, font.trimToWidth(r == null ? "" : r[2] + ": " + r[4], 162), 6, y + 13, 0xFFFFFF55);
                ctx.drawTextWithShadow(font, font.trimToWidth(a.text(), 162), 6, y + 23, 0xFFAAAAAA);
                y += 36;
            }
            ctx.drawTextWithShadow(font, "[J] наказать за последнее", 4, y, 0xFFFFFFFF);
        }, 170, shown.size() * 36 + 10);
    }
}
