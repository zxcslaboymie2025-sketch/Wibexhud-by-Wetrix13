package pw.wibexhud;

import com.google.gson.Gson;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.entity.EquipmentSlot;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public class WibexHud implements ClientModInitializer {
    public static class Element {
        public String file; // null для fps/ping/armor
        public float x, y, scale = 1;
        public transient int w, h, texW, texH;
        public transient Identifier tex;
        Element() {}
        Element(float x, float y) { this.x = x; this.y = y; }
    }
    public static class Config {
        public Element fps = new Element(0.01f, 0.02f), ping = new Element(0.01f, 0.08f), armor = new Element(0.4f, 0.65f);
        public List<Element> images = new ArrayList<>();
        public int warnPercent = 10;
        public Element alerts = new Element(0.66f, 0.25f);
    }

    public static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("wibexhud");
    public static final Path IMAGES = DIR.resolve("images");
    public static final List<String[]> RULES = new ArrayList<>();
    public static Config config = new Config();
    private static final Set<String> warned = new HashSet<>();
    private static int texCounter;

    @Override
    public void onInitializeClient() {
        load();
        KeyBinding.Category cat = KeyBinding.Category.create(Identifier.of("wibexhud", "main"));
        KeyBinding punish = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.wibexhud.punish", GLFW.GLFW_KEY_J, cat));
        ChatWatch.register();
        KeyBinding menu = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.wibexhud.menu", GLFW.GLFW_KEY_RIGHT_SHIFT, cat));
        KeyBinding edit = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.wibexhud.edit", GLFW.GLFW_KEY_H, cat));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (menu.wasPressed()) mc.setScreen(new AdminScreen());
            while (edit.wasPressed()) mc.setScreen(new EditorScreen());
            while (punish.wasPressed()) ChatWatch.openLatest(mc);
            checkArmor(mc);
        });
        HudElementRegistry.addLast(Identifier.of("wibexhud", "hud"), (ctx, tick) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.player != null && !mc.options.hudHidden && !(mc.currentScreen instanceof EditorScreen)) render(ctx, false);
        });
    }

    private static List<ItemStack> lowArmor(MinecraftClient mc) {
        List<ItemStack> list = new ArrayList<>();
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack s = mc.player.getEquippedStack(slot);
            if (s.isDamageable() && (s.getMaxDamage() - s.getDamage()) * 100 <= s.getMaxDamage() * config.warnPercent) list.add(s);
        }
        return list;
    }

    // Звук один раз, когда предмет впервые стал почти сломан
    private static void checkArmor(MinecraftClient mc) {
        if (mc.player == null) { warned.clear(); return; }
        Set<String> now = new HashSet<>();
        for (ItemStack s : lowArmor(mc)) now.add(s.getItem().getTranslationKey());
        if (!warned.containsAll(now))
            mc.player.playSound(SoundEvents.ENTITY_ITEM_BREAK.value(), 1f, 1f);
        warned.clear();
        warned.addAll(now);
    }

    public static void render(DrawContext ctx, boolean preview) {
        MinecraftClient mc = MinecraftClient.getInstance();
        for (Element e : config.images) draw(ctx, e, () -> {
            ctx.drawTexture(RenderPipelines.GUI_TEXTURED, e.tex, 0, 0, 0f, 0f, e.texW, e.texH, e.texW, e.texH);
        }, e.texW, e.texH);
        text(ctx, config.fps, "FPS: " + mc.getCurrentFps());
        var entry = mc.getNetworkHandler() == null || mc.player == null ? null
                : mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        text(ctx, config.ping, "Пинг: " + (entry == null ? "—" : entry.getLatency() + " мс"));

        ChatWatch.render(ctx, preview);

        List<ItemStack> low = mc.player == null ? List.of() : lowArmor(mc);
        if (low.isEmpty() && !preview) return;
        draw(ctx, config.armor, () -> {
            if (low.isEmpty()) ctx.drawTextWithShadow(mc.textRenderer, "⚠ Броня скоро сломается", 0, 5, 0xFFFF5555);
            int y = 0;
            for (ItemStack s : low) {
                ctx.drawItem(s, 0, y);
                ctx.drawTextWithShadow(mc.textRenderer, "⚠ " + s.getName().getString() + ": " + (s.getMaxDamage() - s.getDamage()), 20, y + 4, 0xFFFF5555);
                y += 18;
            }
        }, 160, Math.max(1, low.size()) * 18);
    }

    private static void text(DrawContext ctx, Element e, String s) {
        var font = MinecraftClient.getInstance().textRenderer;
        draw(ctx, e, () -> {
            ctx.fill(0, 0, font.getWidth(s) + 6, 13, 0x90000000);
            ctx.drawTextWithShadow(font, s, 3, 3, 0xFFFFFFFF);
        }, font.getWidth(s) + 6, 13);
    }

    static void draw(DrawContext ctx, Element e, Runnable body, int w, int h) {
        e.w = Math.round(w * e.scale);
        e.h = Math.round(h * e.scale);
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate((int) (e.x * ctx.getScaledWindowWidth()), (int) (e.y * ctx.getScaledWindowHeight()));
        ctx.getMatrices().scale(e.scale, e.scale);
        body.run();
        ctx.getMatrices().popMatrix();
    }

    public static boolean loadImage(Element e) {
        try (InputStream in = Files.newInputStream(IMAGES.resolve(e.file))) {
            NativeImage img = NativeImage.read(in);
            e.texW = img.getWidth();
            e.texH = img.getHeight();
            e.tex = Identifier.of("wibexhud", "img/" + texCounter++);
            MinecraftClient.getInstance().getTextureManager().registerTexture(e.tex, new NativeImageBackedTexture(() -> e.file, img));
            return true;
        } catch (IOException ex) {
            System.err.println("WibeX HUD: не удалось открыть " + e.file + ": " + ex.getMessage());
            return false;
        }
    }

    public static void addImage(String file) {
        Element e = new Element(0.4f, 0.3f);
        e.file = file;
        if (!loadImage(e)) return;
        e.scale = Math.min(1f, 64f / Math.max(e.texW, e.texH));
        config.images.add(e);
    }

    public static void save() {
        try { Files.writeString(DIR.resolve("hud.json"), new Gson().toJson(config)); }
        catch (IOException ex) { ex.printStackTrace(); }
    }

    private static void load() {
        try {
            Files.createDirectories(IMAGES);
            Path hud = DIR.resolve("hud.json"), rules = DIR.resolve("rules.txt");
            if (Files.exists(hud)) config = new Gson().fromJson(Files.readString(hud), Config.class);
            if (!Files.exists(rules))
                try (InputStream in = WibexHud.class.getResourceAsStream("/rules.txt")) { Files.copy(in, rules); }
            for (String line : Files.readAllLines(rules, StandardCharsets.UTF_8)) {
                String[] p = line.split("\\|");
                if (!line.startsWith("#") && p.length == 5) RULES.add(p);
            }
        } catch (Exception ex) { ex.printStackTrace(); }
        // текстуры грузим после старта клиента
        ClientTickEvents.END_CLIENT_TICK.register(new ClientTickEvents.EndTick() {
            boolean done;
            public void onEndTick(MinecraftClient mc) {
                if (done) return;
                done = true;
                config.images.removeIf(e -> !loadImage(e));
            }
        });
    }
}
