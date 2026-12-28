package pw.wibexhud;

import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class Widgets {
    // id -> название
    static final Map<String, String> NAMES = new LinkedHashMap<>();
    static {
        String[] all = {"fps:FPS", "ping:Пинг", "armor:Поломка брони", "alerts:Нарушения", "eye:Глаз", "target:Цель",
                "coords:Координаты", "speed:Скорость", "cps:CPS", "keys:Клавиши", "effects:Эффекты", "clock:Часы",
                "session:Время в игре", "totems:Тотемы", "server:Сервер", "notes:Заметки", "art:Цветы и код", "flower3d:3D цветок"};
        for (String s : all) NAMES.put(s.split(":")[0], s.split(":")[1]);
    }

    private static LivingEntity target;
    private static long hitTime;
    private static double speed, lastX, lastZ;
    private static final long START = System.currentTimeMillis();
    private static final List<Long> clicks = new ArrayList<>();
    private static boolean attacking;

    static void register() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            // друга ударить нельзя: удар не отправляется на сервер
            if (world.isClient() && entity instanceof PlayerEntity friend && Friends.is(friend.getGameProfile().name()))
                return ActionResult.FAIL;
            if (world.isClient() && entity instanceof PlayerEntity p) {
                target = p;
                hitTime = System.currentTimeMillis();
                hitId = p.getUuid();
                hitName = p.getName().getString();
                hitPos = new net.minecraft.util.math.Vec3d(p.getX(), p.getY(), p.getZ());
            }
            return ActionResult.PASS;
        });
    }

    private static java.util.UUID hitId;
    private static String hitName = "";
    private static net.minecraft.util.math.Vec3d hitPos;

    // где сейчас (или где был последний раз) ударенный игрок; null через 30 секунд
    static net.minecraft.util.math.Vec3d hitPosition() {
        if (hitId == null || System.currentTimeMillis() - hitTime > 30_000) return null;
        var world = MinecraftClient.getInstance().world;
        var p = world == null ? null : world.getPlayerByUuid(hitId);
        if (p != null) hitPos = new net.minecraft.util.math.Vec3d(p.getX(), p.getY(), p.getZ());
        return hitPos;
    }

    static String hitName() { return hitName; }

    static LivingEntity target() {
        return target != null && target.isAlive() && System.currentTimeMillis() - hitTime < 8000 ? target : null;
    }

    static void tick(MinecraftClient mc) {
        if (mc.player == null) {
            hitId = null; // вышел с сервера
            return;
        }
        speed = Math.hypot(mc.player.getX() - lastX, mc.player.getZ() - lastZ) * 20;
        lastX = mc.player.getX();
        lastZ = mc.player.getZ();
    }

    static boolean on(String id) { return WibexHud.config.enabled.contains(id); }

    static WibexHud.Element element(String id) {
        var c = WibexHud.config;
        return switch (id) {
            case "fps" -> c.fps;
            case "ping" -> c.ping;
            case "armor" -> c.armor;
            case "alerts" -> c.alerts;
            default -> c.widgets.computeIfAbsent(id, k -> {
                int i = new ArrayList<>(NAMES.keySet()).indexOf(k) - 4;
                if (k.equals("art")) return new WibexHud.Element(0.75f, 0.12f);
                if (k.equals("flower3d")) return new WibexHud.Element(0.02f, 0.4f);
                return k.equals("eye") ? new WibexHud.Element(0.02f, 0.2f)
                        : new WibexHud.Element(i < 6 ? 0.3f : 0.5f, 0.05f + (i % 6) * 0.09f);
            });
        };
    }

    static void render(DrawContext ctx, boolean preview) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        boolean down = mc.options.attackKey.isPressed();
        long now = System.currentTimeMillis();
        if (down && !attacking) clicks.add(now);
        attacking = down;
        clicks.removeIf(t -> now - t > 1000);

        if (on("art")) WibexHud.draw(ctx, element("art"), () -> Art.draw(ctx), Art.W, Art.H);

        if (on("flower3d")) WibexHud.draw(ctx, element("flower3d"), () -> Flower3D.draw(ctx), Flower3D.W, Flower3D.H);

        if (on("eye")) WibexHud.draw(ctx, element("eye"), () -> {
            WibexHud.round(ctx, 0, 0, Eye.W, Eye.H, 0x90000000);
            var eyePos = element("eye");
            Eye.draw(ctx, eyePos.x * ctx.getScaledWindowWidth() + eyePos.w / 2f, eyePos.y * ctx.getScaledWindowHeight() + eyePos.h / 2f);
        }, Eye.W, Eye.H);

        LivingEntity t = target();
        if (on("target") && (t != null || preview)) {
            String name = t == null ? "Цель" : t.getName().getString();
            float hp = t == null ? 14 : t.getHealth(), max = t == null ? 20 : t.getMaxHealth();
            WibexHud.draw(ctx, element("target"), () -> {
                WibexHud.panel(ctx, 0, 0, 130, 30);
                ctx.drawTextWithShadow(mc.textRenderer, name, 8, 5, WibexHud.text());
                ctx.drawTextWithShadow(mc.textRenderer, String.format("%.1f HP", hp), 8, 16, WibexHud.GREEN);
                ctx.fill(8, 26, 122, 28, 0x40FFFFFF);
                ctx.fill(8, 26, 8 + (int) (114 * Math.min(1, hp / Math.max(1, max))), 28, WibexHud.accent());
            }, 130, 30);
        }

        var p = mc.player;
        line(ctx, "coords", "XYZ " + p.getBlockX() + " " + p.getBlockY() + " " + p.getBlockZ() + " " + p.getHorizontalFacing().asString());
        line(ctx, "speed", String.format("%.1f блок/с", speed));
        line(ctx, "cps", clicks.size() + " CPS");
        line(ctx, "clock", LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")));
        long s = (now - START) / 1000;
        line(ctx, "session", String.format("В игре %d:%02d:%02d", s / 3600, s / 60 % 60, s % 60));
        int totems = 0;
        for (int i = 0; i < p.getInventory().size(); i++)
            if (p.getInventory().getStack(i).isOf(Items.TOTEM_OF_UNDYING)) totems += p.getInventory().getStack(i).getCount();
        line(ctx, "totems", "Тотемы: " + totems);
        var server = mc.getCurrentServerEntry();
        line(ctx, "server", server == null ? "Одиночная игра" : server.address);

        List<String> effects = new ArrayList<>();
        for (var e : p.getStatusEffects())
            effects.add(e.getEffectType().value().getName().getString() + " " + (e.getAmplifier() + 1) + "  "
                    + (e.isInfinite() ? "∞" : String.format("%d:%02d", e.getDuration() / 1200, e.getDuration() / 20 % 60)));
        if (effects.isEmpty() && preview) effects.add("Эффекты");
        list(ctx, "effects", effects);
        list(ctx, "notes", NotesScreen.filled());

        if (on("keys")) WibexHud.draw(ctx, element("keys"), () -> {
            var o = mc.options;
            key(ctx, "W", 22, 0, 20, o.forwardKey.isPressed());
            key(ctx, "A", 0, 22, 20, o.leftKey.isPressed());
            key(ctx, "S", 22, 22, 20, o.backKey.isPressed());
            key(ctx, "D", 44, 22, 20, o.rightKey.isPressed());
            key(ctx, "ЛКМ", 0, 44, 31, o.attackKey.isPressed());
            key(ctx, "ПКМ", 33, 44, 31, o.useKey.isPressed());
            key(ctx, "___", 0, 66, 64, o.jumpKey.isPressed());
        }, 64, 86);
    }

    private static void key(DrawContext ctx, String label, int x, int y, int w, boolean pressed) {
        var font = MinecraftClient.getInstance().textRenderer;
        WibexHud.round(ctx, x, y, w, 20, pressed ? WibexHud.accent() : WibexHud.panelFill());
        ctx.drawCenteredTextWithShadow(font, label, x + w / 2, y + 6, WibexHud.text());
    }

    private static void line(DrawContext ctx, String id, String text) { list(ctx, id, List.of(text)); }

    private static void list(DrawContext ctx, String id, List<String> lines) {
        if (!on(id) || lines.isEmpty()) return;
        var font = MinecraftClient.getInstance().textRenderer;
        int w = 0;
        for (String l : lines) w = Math.max(w, font.getWidth(l));
        int width = w + 16, height = lines.size() * 11 + 5;
        WibexHud.draw(ctx, element(id), () -> {
            WibexHud.panel(ctx, 0, 0, width, height);
            for (int i = 0; i < lines.size(); i++) ctx.drawTextWithShadow(font, lines.get(i), 8, 4 + i * 11, WibexHud.text());
        }, width, height);
    }
}
