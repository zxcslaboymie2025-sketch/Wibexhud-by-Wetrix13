package pw.wibexhud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public class Commands {
    static final List<String[]> QUICK = new ArrayList<>();
    private static final Set<String> held = new HashSet<>();

    static void load() {
        try {
            Path file = WibexHud.DIR.resolve("commands.txt");
            if (!Files.exists(file))
                try (InputStream in = Commands.class.getResourceAsStream("/commands.txt")) { Files.copy(in, file); }
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                String[] p = line.split("\\|", 2);
                if (!line.startsWith("#") && p.length == 2) QUICK.add(p);
            }
        } catch (Exception ex) { ex.printStackTrace(); }
    }

    static String id(String[] rule) { return rule[0] + "|" + rule[1] + "|" + rule[2]; }

    static void run(MinecraftClient mc, String id) {
        if (mc.player == null) return;
        var net = mc.player.networkHandler;
        if (id.equals("home")) net.sendChatCommand(("home " + WibexHud.config.lastHome).trim());
        else if (id.startsWith("size|")) {
            String v = id.substring(5);
            if (v.equals("custom")) v = WibexHud.config.lastSize;
            if (!v.matches("\\d+(\\.\\d+)?")) return;
            net.sendChatCommand(WibexHud.config.sizeCommand.replace("{value}", v));
        }
        else if (id.startsWith("q|")) net.sendChatCommand(id.substring(2));
        else
            for (String[] r : WibexHud.RULES) {
                if (!id(r).equals(id)) continue;
                if (r[3].contains("{nick}")) { AdminScreen.open(r); return; }
                if (r[3].startsWith("!")) net.sendChatMessage(r[3]);
                else net.sendChatCommand(r[3]);
                break;
            }
        mc.setScreen(null);
    }

    // бинды работают только в самой игре, не в чате и не в меню
    static void tickBinds(MinecraftClient mc) {
        for (var e : WibexHud.config.binds.entrySet()) {
            boolean down = InputUtil.isKeyPressed(mc.getWindow(), e.getValue());
            if (!down) held.remove(e.getKey());
            else if (held.add(e.getKey()) && mc.currentScreen == null) {
                run(mc, e.getKey());
                return;
            }
        }
    }
}
