package pw.wibexhud;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

import java.io.IOException;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;

public class EditorScreen extends Screen {
    private WibexHud.Element dragged;
    private double dx, dy;

    public EditorScreen() { super(Text.literal("Настройка HUD")); }

    @Override
    protected void init() {
        addDrawableChild(ButtonWidget.builder(Text.literal("Папка картинок"), b -> Util.getOperatingSystem().open(WibexHud.IMAGES.toFile()))
                .tooltip(Tooltip.of(Text.literal("Положи сюда PNG, затем нажми «Добавить из папки»"))).dimensions(width / 2 - 154, height - 28, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Добавить из папки"), b -> addFromFolder())
                .dimensions(width / 2 - 50, height - 28, 120, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Готово"), b -> close())
                .dimensions(width / 2 + 74, height - 28, 80, 20).build());
    }

    private void addFromFolder() {
        try (var files = Files.list(WibexHud.IMAGES)) {
            files.map(p -> p.getFileName().toString())
                    .filter(n -> n.toLowerCase().endsWith(".png"))
                    .filter(n -> WibexHud.config.images.stream().noneMatch(e -> e.file.equals(n)))
                    .forEach(WibexHud::addImage);
        } catch (IOException ex) { ex.printStackTrace(); }
    }

    // перетаскивание PNG прямо в окно игры
    @Override
    public void onFilesDropped(List<Path> paths) {
        for (Path p : paths) {
            String name = p.getFileName().toString();
            if (!name.toLowerCase().endsWith(".png")) continue;
            try { Files.copy(p, WibexHud.IMAGES.resolve(name), StandardCopyOption.REPLACE_EXISTING); }
            catch (IOException ex) { ex.printStackTrace(); continue; }
            WibexHud.config.images.removeIf(e -> e.file.equals(name));
            WibexHud.addImage(name);
        }
    }

    private WibexHud.Element at(double mx, double my) {
        List<WibexHud.Element> all = new ArrayList<>(WibexHud.config.images);
        all.add(WibexHud.config.fps);
        all.add(WibexHud.config.ping);
        all.add(WibexHud.config.armor);
        all.add(WibexHud.config.alerts);
        for (int i = all.size() - 1; i >= 0; i--) {
            var e = all.get(i);
            double x = e.x * width, y = e.y * height;
            if (mx >= x && mx <= x + e.w && my >= y && my <= y + e.h) return e;
        }
        return null;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) return true;
        var e = at(click.x(), click.y());
        if (e == null) return false;
        if (click.button() == 1 && e.file != null) WibexHud.config.images.remove(e);
        else { dragged = e; dx = click.x() - e.x * width; dy = click.y() - e.y * height; }
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double ox, double oy) {
        if (dragged == null) return super.mouseDragged(click, ox, oy);
        dragged.x = (float) Math.max(0, Math.min(1 - (double) dragged.w / width, (click.x() - dx) / width));
        dragged.y = (float) Math.max(0, Math.min(1 - (double) dragged.h / height, (click.y() - dy) / height));
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        dragged = null;
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        var e = at(mx, my);
        if (e != null) e.scale = (float) Math.max(0.05, Math.min(8, e.scale * (v > 0 ? 1.1 : 0.9)));
        return true;
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float d) {
        ctx.fill(0, 0, width, height, 0x60000000);
        WibexHud.render(ctx, true);
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float d) {
        super.render(ctx, mx, my, d);
        ctx.drawCenteredTextWithShadow(textRenderer, "Тащи мышью • колёсико: размер • ПКМ: убрать картинку", width / 2, height - 42, 0xFFFFFFFF);
    }

    @Override
    public void close() {
        WibexHud.save();
        super.close();
    }
}
