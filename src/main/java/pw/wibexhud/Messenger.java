package pw.wibexhud;

import com.google.gson.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

// Клиент чата. Сеть работает в отдельном потоке, состояние меняется только в потоке игры
public class Messenger {
    static class Account { String server = "", id, token; }
    record Msg(String chat, String from, String text) {}

    static Account account = new Account();
    static final Map<String, String> chats = new LinkedHashMap<>(); // id чата -> участники
    static final List<Msg> messages = new ArrayList<>();
    static String current, status = "";
    static int version; // растёт, когда меняется список чатов
    private static long since;
    private static boolean first = true;
    private static final ScheduledExecutorService NET = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "wibex-chat");
        t.setDaemon(true);
        return t;
    });

    private static Path file() { return WibexHud.DIR.resolve("chat.json"); }

    static void start() {
        try {
            if (Files.exists(file())) account = new Gson().fromJson(Files.readString(file()), Account.class);
        } catch (Exception ex) { ex.printStackTrace(); }
        NET.scheduleWithFixedDelay(Messenger::sync, 3, 2, TimeUnit.SECONDS);
    }

    static void save() {
        try { Files.writeString(file(), new Gson().toJson(account)); }
        catch (Exception ex) { ex.printStackTrace(); }
    }

    private static JsonObject post(String server, String path, JsonObject body) throws IOException {
        var http = (HttpURLConnection) URI.create(server + path).toURL().openConnection();
        http.setConnectTimeout(5000);
        http.setReadTimeout(5000);
        http.setRequestMethod("POST");
        http.setDoOutput(true);
        try (OutputStream out = http.getOutputStream()) { out.write(body.toString().getBytes(StandardCharsets.UTF_8)); }
        try (var in = new InputStreamReader(http.getInputStream(), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }

    // пары "ключ, значение"; ответ приходит в поток игры
    static void call(String path, Consumer<JsonObject> done, String... pairs) {
        Account a = account;
        if (a.server.isEmpty()) { status = "Сначала укажи адрес сервера"; return; }
        JsonObject body = new JsonObject();
        body.addProperty("id", a.id);
        body.addProperty("token", a.token);
        for (int i = 0; i + 1 < pairs.length; i += 2) body.addProperty(pairs[i], pairs[i + 1]);
        String server = a.server;
        NET.execute(() -> {
            try {
                JsonObject answer = post(server, path, body);
                MinecraftClient.getInstance().execute(() -> {
                    if (answer.has("error")) status = answer.get("error").getAsString();
                    else done.accept(answer);
                });
            } catch (Exception ex) {
                MinecraftClient.getInstance().execute(() -> status = "Нет связи с сервером");
            }
        });
    }

    static void register() {
        String nick = MinecraftClient.getInstance().getSession().getUsername();
        call("/register", answer -> {
            account.id = answer.get("id").getAsString();
            account.token = answer.get("token").getAsString();
            status = "Твой ID готов";
            version++;
            save();
        }, "nick", nick);
    }

    private static void sync() {
        MinecraftClient.getInstance().execute(() -> {
            if (account.id != null && !account.server.isEmpty())
                call("/sync", Messenger::apply, "since", String.valueOf(since));
        });
    }

    private static void apply(JsonObject answer) {
        var mc = MinecraftClient.getInstance();
        Map<String, String> fresh = new LinkedHashMap<>();
        for (JsonElement e : answer.getAsJsonArray("chats")) {
            var o = e.getAsJsonObject();
            List<String> names = new ArrayList<>();
            o.getAsJsonArray("members").forEach(m -> names.add(m.getAsString()));
            names.remove(mc.getSession().getUsername());
            fresh.put(o.get("chat").getAsString(), String.join(", ", names));
        }
        if (!fresh.equals(chats)) { chats.clear(); chats.putAll(fresh); version++; }
        for (JsonElement e : answer.getAsJsonArray("messages")) {
            var o = e.getAsJsonObject();
            long n = o.get("n").getAsLong();
            if (n <= since) continue;
            since = n;
            Msg m = new Msg(o.get("chat").getAsString(), o.get("from").getAsString(), o.get("text").getAsString());
            messages.add(m);
            if (!first && mc.player != null && !m.from().equals(mc.getSession().getUsername()) && !(mc.currentScreen instanceof MessengerScreen))
                mc.player.sendMessage(Text.literal("[Чат] " + m.from() + ": " + m.text()), true);
        }
        first = false;
    }
}
