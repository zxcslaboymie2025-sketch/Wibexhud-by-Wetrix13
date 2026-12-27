package pw.wibexhud;

import net.minecraft.client.MinecraftClient;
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
import java.nio.file.Path;
import java.util.*;

public class Gif {
    record Frame(Identifier id, int delay, int w, int h) {}
    private static int loads;

    // какой кадр показывать сейчас
    static Frame current(List<Frame> frames) {
        long total = frames.stream().mapToLong(Frame::delay).sum();
        long t = System.currentTimeMillis() % Math.max(1, total);
        for (Frame f : frames) {
            if (t < f.delay()) return f;
            t -= f.delay();
        }
        return frames.get(0);
    }

    static List<Frame> load(Path file) throws IOException {
        List<Frame> frames = new ArrayList<>();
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
                double k = Math.min(1, 300.0 / Math.max(canvas.getWidth(), canvas.getHeight()));
                BufferedImage small = new BufferedImage((int) Math.max(1, canvas.getWidth() * k),
                        (int) Math.max(1, canvas.getHeight() * k), BufferedImage.TYPE_INT_ARGB);
                g = small.createGraphics();
                g.drawImage(canvas, 0, 0, small.getWidth(), small.getHeight(), null);
                g.dispose();
                var out = new ByteArrayOutputStream();
                ImageIO.write(small, "png", out);
                Identifier id = Identifier.of("wibexhud", "gif/" + loads++);
                MinecraftClient.getInstance().getTextureManager().registerTexture(id,
                        new NativeImageBackedTexture(() -> "gif", NativeImage.read(new ByteArrayInputStream(out.toByteArray()))));
                frames.add(new Frame(id, delay, small.getWidth(), small.getHeight()));
                if (clear) {
                    g = canvas.createGraphics();
                    g.setComposite(AlphaComposite.Clear);
                    g.fillRect(x, y, part.getWidth(), part.getHeight());
                    g.dispose();
                }
            }
            reader.dispose();
        }
        return frames;
    }
}
