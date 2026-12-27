package pw.wibexhud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.*;

// Стрелка под прицелом и предупреждение о низком здоровье
public class Overlay {
    // o оперение, s древко, h наконечник, t кровь (цвет настраивается), l блик
    private static final String[] ARROW = {
            "....t....", "...tlt...", "..tltth..", ".thtthth.", "....s....", "....s....",
            "....s....", "....s....", "...oso...", "..ooso o.", "..o.s.o..", "..o...o.."};

    static void render(DrawContext ctx) {
        var mc = MinecraftClient.getInstance();
        var c = WibexHud.config;
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        if (c.arrow && mc.options.getPerspective().isFirstPerson()) arrow(ctx, w / 2 - 4, h / 2 + 8);
        if (c.lowHp && mc.player.isAlive() && !mc.player.isCreative() && !mc.player.isSpectator()
                && mc.player.getHealth() <= c.lowHpAt) warning(ctx, w, h);
    }

    private static void arrow(DrawContext ctx, int x, int y) {
        int tip = WibexHud.color(WibexHud.config.arrowColor, 255);
        for (int row = 0; row < ARROW.length; row++)
            for (int col = 0; col < ARROW[row].length(); col++) {
                int color = switch (ARROW[row].charAt(col)) {
                    case 't' -> tip;
                    case 'h' -> 0xFF8A8F98;
                    case 'l' -> 0xFFFFD0D0;
                    case 's' -> 0xFF8B6134;
                    case 'o' -> 0xFFE8E8E8;
                    default -> 0;
                };
                if (color != 0) ctx.fill(x + col, y + row, x + col + 1, y + row + 1, color);
            }
        long t = System.currentTimeMillis() % 1400; // капля стекает с наконечника
        int drop = y + 4 + (int) (t / 200);
        ctx.fill(x + 1, drop, x + 2, drop + 2, tip);
    }

    private static void warning(DrawContext ctx, int w, int h) {
        long now = System.currentTimeMillis();
        int alpha = 130 + (int) (100 * Math.abs(Math.sin(now / 300.0)));
        Random r = new Random(11);
        for (int i = 0; i < 28; i++) { // нервы растут от краёв внутрь
            int side = i % 4;
            float x = side < 2 ? r.nextInt(w) : side == 2 ? 0 : w, y = side >= 2 ? r.nextInt(h) : side == 0 ? 0 : h;
            double a = side == 0 ? Math.PI / 2 : side == 1 ? -Math.PI / 2 : side == 2 ? 0 : Math.PI;
            vein(ctx, r, x, y, a, 14 + r.nextInt(14), alpha, 2);
        }
        var font = MinecraftClient.getInstance().textRenderer;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(w / 2f, h / 2f - 74);
        ctx.getMatrices().scale(2, 2);
        ctx.drawCenteredTextWithShadow(font, "похилься", 0, 0, 0xFFFF3030);
        ctx.getMatrices().popMatrix();

        // маленький заплаканный глаз с дрожащим зрачком
        float ex = w / 2f - 30, ey = h / 2f - 52;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(ex, ey);
        ctx.getMatrices().scale(0.25f, 0.25f);
        float jx = (float) Math.sin(now / 37.0) * 0.12f, jy = (float) Math.cos(now / 29.0) * 0.18f;
        Eye.paint(ctx, 40, 22, jx, jy, 0.9f, 0xFFFFD6D6, 0xFF6FA8FF, 0xFF101018);
        ctx.getMatrices().popMatrix();
        for (int i = 0; i < 6; i++) {
            int t = (int) ((now / 30 + i * 17) % 34);
            int tx = (int) ex + (i % 2 == 0 ? 12 : 46) + (i % 3) * 2, ty = (int) ey + 28 + t;
            ctx.fill(tx, ty, tx + 2, ty + 4, (255 - t * 6) << 24 | 0x7FC8FF);
        }
    }

    private static void vein(DrawContext ctx, Random r, float x, float y, double a, int len, int alpha, int size) {
        for (int i = 0; i < len; i++) {
            a += (r.nextDouble() - 0.5) * 0.7;
            for (int s = 0; s < 4; s++) {
                x += (float) Math.cos(a);
                y += (float) Math.sin(a);
                ctx.fill((int) x, (int) y, (int) x + size, (int) y + size, alpha * (len - i / 2) / len << 24 | 0xB00010);
            }
            if (size > 1 && r.nextInt(5) == 0) vein(ctx, r, x, y, a + (r.nextBoolean() ? 0.9 : -0.9), len / 2, alpha, 1);
        }
    }
}
