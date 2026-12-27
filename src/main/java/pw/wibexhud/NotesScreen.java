package pw.wibexhud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.nio.file.*;
import java.util.*;

public class NotesScreen extends Screen {
    private static final int PER = 8, PAGES = 5;
    private static final String[] lines = new String[PER * PAGES];
    private static int page;

    public NotesScreen() { super(Text.literal("Блокнот")); }

    static void load() {
        Arrays.fill(lines, "");
        try {
            var saved = Files.readAllLines(WibexHud.DIR.resolve("notes.txt"));
            for (int i = 0; i < Math.min(saved.size(), lines.length); i++) lines[i] = saved.get(i);
        } catch (Exception ignored) { } // файла ещё нет
    }

    private static void save() {
        try { Files.write(WibexHud.DIR.resolve("notes.txt"), Arrays.asList(lines)); }
        catch (Exception ex) { ex.printStackTrace(); }
    }

    // первые непустые строки для HUD
    static List<String> filled() { return Arrays.stream(lines).filter(l -> !l.isBlank()).limit(6).toList(); }

    private void button(String label, int x, int w, Runnable action) {
        addDrawableChild(FlatButton.builder(Text.literal(label), b -> action.run()).dimensions(x, height - 28, w, 20).build());
    }

    @Override
    protected void init() {
        for (int i = 0; i < PER; i++) {
            int index = page * PER + i;
            TextFieldWidget f = new TextFieldWidget(textRenderer, width / 2 - 150, 24 + i * 22, 300, 18, Text.literal("Строка"));
            f.setMaxLength(200);
            f.setText(lines[index]);
            f.setChangedListener(v -> { lines[index] = v; save(); });
            addDrawableChild(f);
        }
        button("<", width / 2 - 100, 30, () -> { page = Math.floorMod(page - 1, PAGES); clearAndInit(); });
        button("Готово", width / 2 - 65, 130, this::close);
        button(">", width / 2 + 70, 30, () -> { page = (page + 1) % PAGES; clearAndInit(); });
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float d) { Theme.background(ctx, width, height); }

    @Override
    public void render(DrawContext ctx, int mx, int my, float d) {
        super.render(ctx, mx, my, d);
        ctx.drawCenteredTextWithShadow(textRenderer, "Блокнот, страница " + (page + 1) + "/" + PAGES, width / 2, 9, 0xFFFFFFFF);
    }
}
