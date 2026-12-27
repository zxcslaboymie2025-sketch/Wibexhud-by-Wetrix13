package pw.wibexhud;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.screen.Screen;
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
        addDrawableChild(FlatButton.builder(Text.literal("Поменять местами"), b -> {
            swapping = true;
            first = null;
            status = "Нажми на первую картинку";
        }).dimensions(width / 2 - 60, height - 80, 120, 20).build());
        addDrawableChild(FlatButton.builder(Text.literal("Папка картинок"), b -> Util.getOperatingSystem().open(WibexHud.IMAGES.toFile()))
                .tooltip(Tooltip.of(Text.literal("Положи сюда картинку, затем нажми «Добавить из папки»"))).dimensions(width / 2 - 154, height - 28, 100, 20).build());
        addDrawableChild(FlatButton.builder(Text.literal("Добавить из папки"), b -> addFromFolder())
                .dimensions(width / 2 - 50, height - 28, 120, 20).build());
        addDrawableChild(FlatButton.builder(Text.literal("Готово"), b -> close())
                .dimensions(width / 2 + 74, height - 28, 80, 20).build());
    }

    private String status = "";
    private boolean swapping;
    private WibexHud.Element first;

    // меняем файлы местами, видимый размер каждого места сохраняется
    private void swap(WibexHud.Element a, WibexHud.Element b) {
        float sizeA = a.scale * Math.max(a.texW, a.texH), sizeB = b.scale * Math.max(b.texW, b.texH);
        String file = a.file; a.file = b.file; b.file = file;
        var fr = a.frames; a.frames = b.frames; b.frames = fr;
        var tex = a.tex; a.tex = b.tex; b.tex = tex;
        int w = a.texW; a.texW = b.texW; b.texW = w;
        int h = a.texH; a.texH = b.texH; b.texH = h;
        a.scale = sizeA / Math.max(1, Math.max(a.texW, a.texH));
        b.scale = sizeB / Math.max(1, Math.max(b.texW, b.texH));
    }

    private void addFromFolder() {
        try (var files = Files.list(WibexHud.IMAGES)) {
            long added = files.map(p -> p.getFileName().toString())
                    .filter(WibexHud::isImage)
                    .filter(n -> WibexHud.config.images.stream().noneMatch(e -> e.file.equals(n)))
                    .filter(WibexHud::addImage)
                    .count();
            status = added > 0 ? "Добавлено картинок: " + added
                    : "Новых картинок нет. Подходят PNG, JPG, JFIF, GIF, BMP";
        } catch (IOException ex) { status = "Не удалось открыть папку"; }
    }

    // перетаскивание картинки прямо в окно игры
    @Override
    public void onFilesDropped(List<Path> paths) {
        for (Path p : paths) {
            String name = p.getFileName().toString();
            if (!WibexHud.isImage(name)) { status = "Этот формат не подходит: " + name; continue; }
            try { Files.copy(p, WibexHud.IMAGES.resolve(name), StandardCopyOption.REPLACE_EXISTING); }
            catch (IOException ex) { status = "Не удалось скопировать " + name; continue; }
            WibexHud.config.images.removeIf(e -> e.file.equals(name));
            status = WibexHud.addImage(name) ? "Добавлено: " + name : "Файл не читается: " + name;
        }
    }

    private WibexHud.Element at(double mx, double my) {
        List<WibexHud.Element> all = new ArrayList<>(WibexHud.config.images);
        for (String id : Widgets.NAMES.keySet())
            if (Widgets.on(id)) all.add(Widgets.element(id));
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
        if (swapping) {
            if (e.file == null) status = "Это не картинка";
            else if (first == null) { first = e; status = "Теперь нажми на вторую картинку"; }
            else {
                if (first != e) swap(first, e);
                swapping = false;
                first = null;
                status = "Картинки поменялись местами";
            }
        } else if (click.button() == 1 && e.file != null) WibexHud.config.images.remove(e);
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
        ctx.drawCenteredTextWithShadow(textRenderer, status, width / 2, height - 56, WibexHud.YELLOW);
        ctx.drawCenteredTextWithShadow(textRenderer, "Тащи мышью • колёсико: размер • ПКМ: убрать картинку", width / 2, height - 42, 0xFFFFFFFF);
    }

    @Override
    public void close() {
        WibexHud.save();
        super.close();
    }
}
