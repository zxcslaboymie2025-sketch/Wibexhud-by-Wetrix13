package pw.wibexhud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

// Сверху анимация (цветы или art.gif), снизу печатается текст из art.txt
public class Art {
    static final int W = 150, TOP = 140, H = 232;
    private record Frame(Identifier id, int delay) {}
    private static final List<Frame> gif = new ArrayList<>();
    private static List<String> text = List.of(" ");
    private static int total, textTotal, loads;
    private static long start = System.currentTimeMillis();
    private static boolean loaded;

    static Path textFile() {
        Path file = WibexHud.DIR.resolve("art.txt");
        if (!Files.exists(file))
            try (InputStream in = Art.class.getResourceAsStream("/art.txt")) { Files.copy(in, file); }
            catch (IOException ex) { ex.printStackTrace(); }
        return file;
    }

    static void reload() {
        loaded = true;
        start = System.currentTimeMillis();
        var textures = MinecraftClient.getInstance().getTextureManager();
        gif.forEach(f -> textures.destroyTexture(f.id()));
        gif.clear();
        total = 0;
        try {
            text = Files.readAllLines(textFile(), StandardCharsets.UTF_8);
            if (text.isEmpty()) text = List.of(" ");
        } catch (IOException ex) { text = List.of("art.txt: нужна кодировка UTF-8"); }
        textTotal = text.stream().mapToInt(l -> l.length() + 8).sum();
        Path file = WibexHud.DIR.resolve("art.gif");
        if (Files.exists(file))
            try { loadGif(file); }
            catch (Exception ex) { ex.printStackTrace(); }
    }

    private static void loadGif(Path file) throws IOException {
        try (ImageInputStream in = ImageIO.createImageInputStream(file.toFile())) {
            ImageReader reader = ImageIO.getImageReadersByFormatName("gif").next();
            reader.setInput(in);
            int count = Math.min(200, reader.getNumImages(true));
            BufferedImage canvas = null;
            for (int i = 0; i < count; i++) {
                BufferedImage part = reader.read(i);
                if (canvas == null) canvas = new BufferedImage(part.getWidth(), part.getHeight(), BufferedImage.TYPE_INT_ARGB);
                int x = 0, y = 0, delay = 100;
                boolean clear = false;
                Node root = reader.getImageMetadata(i).getAsTree("javax_imageio_gif_image_1.0");
                for (Node n = root.getFirstChild(); n != null; n = n.getNextSibling()) {
                    NamedNodeMap a = n.getAttributes();
                    if (n.getNodeName().equals("ImageDescriptor")) {
                        x = Integer.parseInt(a.getNamedItem("imageLeftPosition").getNodeValue());
                        y = Integer.parseInt(a.getNamedItem("imageTopPosition").getNodeValue());
                    } else if (n.getNodeName().equals("GraphicControlExtension")) {
                        delay = Math.max(20, 10 * Integer.parseInt(a.getNamedItem("delayTime").getNodeValue()));
                        clear = a.getNamedItem("disposalMethod").getNodeValue().equals("restoreToBackgroundColor");
                    }
                }
                Graphics2D g = canvas.createGraphics();
                g.drawImage(part, x, y, null);
                g.dispose();

                // уменьшаем, чтобы не забить видеопамять
                double k = Math.min(1, 300.0 / Math.max(canvas.getWidth(), canvas.getHeight()));
                BufferedImage small = new BufferedImage((int) Math.max(1, canvas.getWidth() * k),
                        (int) Math.max(1, canvas.getHeight() * k), BufferedImage.TYPE_INT_ARGB);
                g = small.createGraphics();
                g.drawImage(canvas, 0, 0, small.getWidth(), small.getHeight(), null);
                g.dispose();
                var out = new ByteArrayOutputStream();
                ImageIO.write(small, "png", out);
                Identifier id = Identifier.of("wibexhud", "art/" + loads++);
                MinecraftClient.getInstance().getTextureManager().registerTexture(id,
                        new NativeImageBackedTexture(() -> "art", NativeImage.read(new ByteArrayInputStream(out.toByteArray()))));
                gif.add(new Frame(id, delay));
                total += delay;

                if (clear) {
                    g = canvas.createGraphics();
                    g.setComposite(AlphaComposite.Clear);
                    g.fillRect(x, y, part.getWidth(), part.getHeight());
                    g.dispose();
                }
            }
            reader.dispose();
        }
    }

    static void draw(DrawContext ctx) {
        if (!loaded) reload();
        WibexHud.round(ctx, 0, 0, W, H, 0xE0000000);
        long time = System.currentTimeMillis() - start;
        if (gif.isEmpty()) flowers(ctx, time);
        else {
            long t = time % total;
            for (Frame f : gif) {
                if (t < f.delay()) {
                    // кадр растягивается на верхнюю часть
                    ctx.drawTexture(RenderPipelines.GUI_TEXTURED, f.id(), 3, 3, 0f, 0f, W - 6, TOP - 6, W - 6, TOP - 6);
                    break;
                }
                t -= f.delay();
            }
        }
        code(ctx, time);
    }

    private static void flowers(DrawContext ctx, long time) {
        float grow = Math.min(1, (time % 16000) / 5000f), sway = (float) Math.sin(time / 900.0) * 2;
        int[][] heads = {{92, 34, 27}, {48, 62, 25}, {98, 86, 29}};
        for (int[] h : heads) { // стебли
            float g = Math.min(1, grow * 2);
            for (int i = 0; i <= 60 * g; i++) {
                float s = i / 60f;
                int x = (int) (72 + (h[0] + sway - 72) * s * s), y = (int) (137 + (h[1] - 137) * s);
                ctx.fill(x, y, x + 2, y + 2, 0xFF3F6B46);
            }
        }
        float bloom = Math.max(0, grow - 0.4f) / 0.6f;
        for (int f = 0; f < heads.length; f++) {
            int[] h = heads[f];
            float r = h[2] * (0.25f + 0.75f * bloom);
            for (int layer = 7; layer >= 1; layer--) { // лепестки снаружи внутрь
                int color = 0xFF000000 | (255 - layer * 6) << 16 | (200 - layer * 17) << 8 | (215 - layer * 12);
                for (int i = 0; i < 90; i++) {
                    double a = i * Math.PI / 45 + layer * 0.9 + time / 6000.0 * (layer % 2 == 0 ? 1 : -1);
                    double d = r * layer / 7 * (0.85 + 0.15 * Math.abs(Math.sin(a * 2.5 + f)));
                    int x = (int) (h[0] + sway + Math.cos(a) * d), y = (int) (h[1] + Math.sin(a) * d * 0.85);
                    ctx.fill(x, y, x + 1 + layer % 2, y + 1, color);
                }
            }
        }
    }

    // текст печатается по буквам и плавно едет вверх, потом по кругу
    private static void code(DrawContext ctx, long time) {
        var font = MinecraftClient.getInstance().textRenderer;
        long typed = time * 35 / 1000 % Math.max(1, textTotal);
        int line = 0;
        while (line < text.size() - 1 && typed >= text.get(line).length() + 8) typed -= text.get(line++).length() + 8;
        float shift = Math.max(0, 1 - typed / 8f) * 10;
        ctx.fill(4, TOP, W - 4, TOP + 1, 0x50FFFFFF);

        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(6, TOP + 5 + shift / 2);
        ctx.getMatrices().scale(0.5f, 0.5f);
        for (int row = 0; row < 16; row++) {
            int i = line - 15 + row;
            if (i < 0) continue;
            String s = text.get(i).replace("\t", "    ");
            if (i == line) s = s.substring(0, (int) Math.min(typed, s.length())) + "▌";
            String t = s.trim();
            int color = t.startsWith("//") || t.startsWith("#") ? 0x6B7280
                    : t.matches("(public|private|static|class|def|if|for|return|import|void|while)\\b.*") ? WibexHud.accent() & 0xFFFFFF : 0xD1D5DB;
            int alpha = row < 3 ? 60 + row * 60 : 255;
            ctx.drawTextWithShadow(font, font.trimToWidth(s, (W - 12) * 2), 0, row * 10, alpha << 24 | color);
        }
        ctx.getMatrices().popMatrix();
    }
}
