package pw.wibexhud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public class Friends {
    private static final Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

    static void load() {
        try {
            Path file = WibexHud.DIR.resolve("friends.txt");
            if (Files.exists(file))
                for (String line : Files.readAllLines(file, StandardCharsets.UTF_8))
                    if (!line.isBlank()) names.add(line.trim());
        } catch (Exception ex) { ex.printStackTrace(); }
    }

    public static boolean is(String nick) { return names.contains(nick); }

    static void toggle(String nick) {
        if (!names.remove(nick)) names.add(nick);
        try { Files.write(WibexHud.DIR.resolve("friends.txt"), names, StandardCharsets.UTF_8); }
        catch (Exception ex) { ex.printStackTrace(); }
    }

    // клавиша: смотришь на игрока - добавить или убрать, иначе открыть список
    static void key(MinecraftClient mc) {
        if (mc.targetedEntity instanceof PlayerEntity p) {
            String nick = p.getGameProfile().name();
            toggle(nick);
            mc.player.sendMessage(Text.literal(is(nick) ? "§a" + nick + " теперь в друзьях" : "§c" + nick + " убран из друзей"), true);
        } else mc.setScreen(new FriendsScreen());
    }
}
