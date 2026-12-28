package pw.wibexhud;

import com.google.gson.Gson;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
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
        public String colAccent, colPanel, colText;
        transient java.util.List<Gif.Frame> frames;
        public transient int w, h, texW, texH;
        public transient Identifier tex;
        Element() {}
        Element(float x, float y) { this.x = x; this.y = y; }
    }
    public static class Config {
        public Element fps = new Element(0.01f, 0.02f), ping = new Element(0.01f, 0.08f), armor = new Element(0.4f, 0.65f);
        public List<Element> images = new ArrayList<>();
        public int warnPercent = 10;
        public String accent = "8B5CF6", menuColor = "101018", panelColor = "101018", background = "", lastHome = "home";
        public float hudScale = 1;
        public Set<String> worn = new LinkedHashSet<>();
        public Map<String, Cosmetics.Place> placed = new HashMap<>();
        public Map<String, String> cosmeticColors = new HashMap<>();
        public int flower = 17;
        public boolean flowerCycle, menuEye = true, tabMarks = true, customMenu = true, arrow = true, lowHp = true;
        public int lowHpAt = 8, blinkPause = 5, blinkMs = 200;
        public String arrowColor = "B00000";
        public Set<String> enabled = new LinkedHashSet<>(List.of("fps", "ping", "armor", "alerts", "eye"));
        public Map<String, Element> widgets = new HashMap<>();
        public String pupilColor = "222222", irisColor = "8B5CF6", eyeColor = "E5E7EB";
        public String sizeCommand = "attribute @s minecraft:scale base set {value}", lastSize = "0.5";
        public Map<String, Integer> binds = new HashMap<>();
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
        TabMarks.load();
        Friends.load();
        Cosmetics.load();
        net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof net.minecraft.client.render.entity.PlayerEntityRenderer) registerCosmetics(renderer, helper);
        });
        KeyBinding wardrobe = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.wibexhud.wardrobe", GLFW.GLFW_KEY_O, cat));
        Messenger.start();
        KeyBinding chat = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.wibexhud.chat", GLFW.GLFW_KEY_U, cat));
        KeyBinding friends = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.wibexhud.friends", GLFW.GLFW_KEY_Y, cat));
        MainMenuScreen.register();
        KeyBinding log = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.wibexhud.log", GLFW.GLFW_KEY_K, cat));
        // маленький глаз в углу любого меню
        ScreenEvents.AFTER_INIT.register((client, screen, sw, sh) -> {
            if (screen instanceof CodeScreen || screen instanceof LockScreen || screen instanceof LetterScreen || screen instanceof EditorScreen) return;
            ScreenEvents.afterRender(screen).register((s, ctx, mx, my, delta) -> {
                if (!config.menuEye || client.player == null) return;
                ctx.getMatrices().pushMatrix();
                ctx.getMatrices().translate(4, 4);
                ctx.getMatrices().scale(0.5f, 0.5f);
                Eye.draw(ctx, 4 + Eye.W * 0.25f, 4 + Eye.H * 0.25f);
                ctx.getMatrices().popMatrix();
            });
        });
        LockScreen.register();
        Commands.load();
        Widgets.register();
        NotesScreen.load();
        KeyBinding notes = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.wibexhud.notes", GLFW.GLFW_KEY_N, cat));
        KeyBinding menu = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.wibexhud.menu", GLFW.GLFW_KEY_RIGHT_SHIFT, cat));
        KeyBinding edit = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.wibexhud.edit", GLFW.GLFW_KEY_H, cat));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (menu.wasPressed()) mc.setScreen(new AdminScreen());
            while (edit.wasPressed()) mc.setScreen(new EditorScreen());
            while (punish.wasPressed()) ChatWatch.openLatest(mc);
            while (log.wasPressed()) mc.setScreen(new ChatLogScreen());
            while (chat.wasPressed()) mc.setScreen(new MessengerScreen());
            while (wardrobe.wasPressed()) mc.setScreen(new WardrobeScreen());
            while (friends.wasPressed()) if (mc.player != null) Friends.key(mc);
            checkArmor(mc);
            Commands.tickBinds(mc);
            Widgets.tick(mc);
            while (notes.wasPressed()) mc.setScreen(new NotesScreen());
        });
        HudElementRegistry.addLast(Identifier.of("wibexhud", "hud"), (ctx, tick) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.player != null && !mc.options.hudHidden && !(mc.currentScreen instanceof EditorScreen)) {
                render(ctx, false);
                Overlay.render(ctx);
            }
        });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void registerCosmetics(Object renderer, net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback.RegistrationHelper helper) {
        helper.register(new CosmeticFeature((net.minecraft.client.render.entity.feature.FeatureRendererContext) renderer));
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
            ctx.drawTexture(RenderPipelines.GUI_TEXTURED, e.frames == null ? e.tex : Gif.current(e.frames).id(),
                    0, 0, 0f, 0f, e.texW, e.texH, e.texW, e.texH);
        }, e.texW, e.texH);
        int fps = mc.getCurrentFps();
        if (Widgets.on("fps")) stat(ctx, config.fps, "FPS", String.valueOf(fps), fps >= 60 ? GREEN : fps >= 30 ? YELLOW : RED);
        var entry = mc.getNetworkHandler() == null || mc.player == null ? null
                : mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        int ms = entry == null ? -1 : entry.getLatency();
        if (Widgets.on("ping")) stat(ctx, config.ping, "PING", ms < 0 ? "—" : ms + " ms", ms < 80 ? GREEN : ms < 150 ? YELLOW : RED);

        if (Widgets.on("alerts")) ChatWatch.render(ctx, preview);
        Widgets.render(ctx, preview);

        List<ItemStack> low = mc.player == null ? List.of() : lowArmor(mc);
        if (!Widgets.on("armor") || low.isEmpty() && !preview) return;
        draw(ctx, config.armor, () -> {
            var font = mc.textRenderer;
            if (low.isEmpty()) {
                panel(ctx, 0, 0, 160, 24);
                ctx.drawTextWithShadow(font, "Броня скоро сломается", 10, 8, RED);
            }
            int y = 0;
            for (ItemStack s : low) {
                int left = s.getMaxDamage() - s.getDamage();
                panel(ctx, 0, y, 160, 24);
                ctx.drawItem(s, 6, y + 4);
                ctx.drawTextWithShadow(font, font.trimToWidth(s.getName().getString(), 100), 28, y + 5, text());
                ctx.drawTextWithShadow(font, String.valueOf(left), 154 - font.getWidth(String.valueOf(left)), y + 5, RED);
                ctx.fill(28, y + 17, 154, y + 19, 0x40FFFFFF);
                ctx.fill(28, y + 17, 28 + Math.max(2, 126 * left / s.getMaxDamage()), y + 19, RED);
                y += 27;
            }
        }, 160, Math.max(1, low.size()) * 27 - 3);
    }

    static final int GREEN = 0xFF4ADE80, YELLOW = 0xFFFACC15, RED = 0xFFF87171, WHITE = 0xFFFFFFFF;

    // "RRGGBB" -> цвет с прозрачностью; неверный ввод даёт фиолетовый
    static int color(String hex, int alpha) {
        int rgb = hex != null && hex.matches("[0-9a-fA-F]{6}") ? Integer.parseInt(hex, 16) : 0x8B5CF6;
        return alpha << 24 | rgb;
    }
    static Element current; // элемент, который сейчас рисуется
    static int accent() { return color(current != null && current.colAccent != null ? current.colAccent : config.accent, 255); }
    static int text() { return current != null && current.colText != null ? color(current.colText, 255) : WHITE; }
    static int panelFill() { return color(current != null && current.colPanel != null ? current.colPanel : config.panelColor, 0xB0); }

    // скруглённый полупрозрачный прямоугольник
    static void round(DrawContext ctx, int x, int y, int w, int h, int color) {
        ctx.fill(x + 3, y, x + w - 3, y + 1, color);
        ctx.fill(x + 1, y + 1, x + w - 1, y + 3, color);
        ctx.fill(x, y + 3, x + w, y + h - 3, color);
        ctx.fill(x + 1, y + h - 3, x + w - 1, y + h - 1, color);
        ctx.fill(x + 3, y + h - 1, x + w - 3, y + h, color);
    }

    static void panel(DrawContext ctx, int x, int y, int w, int h) {
        round(ctx, x, y, w, h, panelFill());
        ctx.fill(x, y + 4, x + 2, y + h - 4, accent());
    }

    private static void stat(DrawContext ctx, Element e, String label, String value, int color) {
        var font = MinecraftClient.getInstance().textRenderer;
        int lw = font.getWidth(label), w = lw + font.getWidth(value) + 22;
        draw(ctx, e, () -> {
            panel(ctx, 0, 0, w, 16);
            ctx.drawTextWithShadow(font, label, 8, 4, current.colText != null ? text() : 0xFF9CA3AF);
            ctx.drawTextWithShadow(font, value, 14 + lw, 4, color);
        }, w, 16);
    }

    static void draw(DrawContext ctx, Element e, Runnable body, int w, int h) {
        float scale = e.scale * config.hudScale;
        e.w = Math.round(w * scale);
        e.h = Math.round(h * scale);
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate((int) (e.x * ctx.getScaledWindowWidth()), (int) (e.y * ctx.getScaledWindowHeight()));
        ctx.getMatrices().scale(scale, scale);
        current = e;
        body.run();
        current = null;
        ctx.getMatrices().popMatrix();
    }

    public static boolean loadImage(Element e) {
        try {
            if (e.file.toLowerCase().endsWith(".gif")) {
                e.frames = Gif.load(IMAGES.resolve(e.file));
                if (e.frames.isEmpty()) return false;
                e.tex = e.frames.get(0).id();
                e.texW = e.frames.get(0).w();
                e.texH = e.frames.get(0).h();
                return true;
            }
            // PNG, JPG, JFIF, GIF (первый кадр) и BMP переводим в PNG в памяти
            var src = javax.imageio.ImageIO.read(IMAGES.resolve(e.file).toFile());
            if (src == null) return false;
            var out = new ByteArrayOutputStream();
            javax.imageio.ImageIO.write(src, "png", out);
            NativeImage img = NativeImage.read(new ByteArrayInputStream(out.toByteArray()));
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

    public static boolean isImage(String name) {
        return name.toLowerCase().matches(".*\\.(png|jpe?g|jfif|gif|bmp)");
    }

    public static boolean addImage(String file) {
        Element e = new Element(0.4f, 0.3f);
        e.file = file;
        if (!loadImage(e)) return false;
        e.scale = Math.min(1f, 64f / Math.max(e.texW, e.texH));
        config.images.add(e);
        return true;
    }

    public static void save() {
        try { Files.writeString(DIR.resolve("hud.json"), new Gson().toJson(config)); }
        catch (IOException ex) { ex.printStackTrace(); }
    }

    private static void load() {
        try {
            Files.createDirectories(IMAGES);
            Path hud = DIR.resolve("hud.json"), rules = DIR.resolve("rules-v3.txt");
            if (Files.exists(hud)) config = new Gson().fromJson(Files.readString(hud), Config.class);
            // старая команда /size принадлежала FAWE
            if (config.sizeCommand.equals("size {value}")) config.sizeCommand = new Config().sizeCommand;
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
