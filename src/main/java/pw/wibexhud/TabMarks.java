package pw.wibexhud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

// Значок в табе у тех, кто в списке hud-users.txt (и у тебя)
public class TabMarks {
    private static final Set<String> users = new HashSet<>();

    static void load() {
        try {
            Path file = WibexHud.DIR.resolve("hud-users.txt");
            if (!Files.exists(file))
                Files.writeString(file, "# Кто пользуется этим худом, по одному нику в строке\nWetrix13\nbabae4ka8\n");
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8))
                if (!line.isBlank() && !line.startsWith("#")) users.add(line.trim().toLowerCase());
        } catch (Exception ex) { ex.printStackTrace(); }
    }

    public static Text mark(String nick, Text name) {
        var player = MinecraftClient.getInstance().player;
        if (!WibexHud.config.tabMarks) return name;
        boolean self = player != null && player.getGameProfile().name().equals(nick);
        if (!self && !users.contains(nick.toLowerCase())) return name;
        return Text.empty().append(Text.literal("◉ ").withColor(WibexHud.accent() & 0xFFFFFF)).append(name);
    }
}
