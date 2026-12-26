package pw.wibexhud;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;

public class Theme {
    private static WibexHud.Element image;

    static void background(DrawContext ctx, int width, int height) {
        String file = WibexHud.config.background;
        if (!file.isEmpty()) {
            if (image == null || !image.file.equals(file)) {
                image = new WibexHud.Element();
                image.file = file;
                WibexHud.loadImage(image);
            }
            if (image.tex != null) {
                ctx.drawTexture(RenderPipelines.GUI_TEXTURED, image.tex, 0, 0, 0f, 0f, width, height, width, height);
                ctx.fill(0, 0, width, height, 0x60000000);
                return;
            }
        }
        ctx.fill(0, 0, width, height, WibexHud.color(WibexHud.config.menuColor, 0xC0));
    }
}
