package pw.wibexhud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

import java.util.*;

// Рисует включённые украшения на твоём персонаже
public class CosmeticFeature extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
    private static final Identifier WHITE = Identifier.of("wibexhud", "textures/white.png");

    public CosmeticFeature(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) { super(context); }

    record Face(float[][] p, int color, boolean glow) {}

    // точки с учётом анимации и размещения; используется и в игре, и в редакторе
    static List<Face> faces(Cosmetic c, Cosmetics.Place place) {
        List<Face> out = new ArrayList<>();
        double time = System.currentTimeMillis() / 1000.0;
        for (var part : c.parts) {
            float[][] pts = new float[part.v.size()][];
            for (int i = 0; i < pts.length; i++) {
                float[] v = part.v.get(i);
                float x = v[0], y = v[1], z = v[2];
                if (part.anim.startsWith("flap")) { // взмах вокруг оси у спины
                    double a = (Math.sin(time * 2.2) * 0.28 + 0.3) * (part.anim.equals("flapL") ? -1 : 1);
                    float dz = z - 2;
                    x = (float) (v[0] * Math.cos(a) - dz * Math.sin(a));
                    z = (float) (2 + v[0] * Math.sin(a) + dz * Math.cos(a));
                } else if (part.anim.equals("tail")) {
                    float far = Math.max(0, z - 2);
                    x += (float) Math.sin(time * 2.4 - far * 0.18) * far * 0.22f;
                }
                pts[i] = new float[]{x * place.scale + place.x, y * place.scale + place.y, z * place.scale + place.z};
            }
            for (int i = 0; i < part.f.size(); i++) {
                int[] face = part.f.get(i);
                float[][] p = new float[face.length][];
                for (int k = 0; k < face.length; k++) p[k] = pts[face[k]];
                out.add(new Face(p, Cosmetics.color(c, part.faceColor(i)), part.glow));
            }
        }
        if (c.feathers) { // опадающие перья
            for (int i = 0; i < 10; i++) {
                double life = (time / 3.5 + i * 0.137) % 1;
                float x = (float) (((i % 2 == 0 ? -1 : 1) * (6 + i)) + Math.sin(time * 3 + i) * 2) + place.x;
                float y = (float) (-6 - life * 17) + place.y, z = (float) (4 + life * 3) + place.z;
                float s = (float) Math.sin(time * 4 + i) * 0.8f;
                out.add(new Face(new float[][]{{x, y + 1.4f, z}, {x + 0.6f + s, y, z}, {x, y - 1.2f, z}, {x - 0.6f, y, z + s}},
                        Cosmetics.color(c, i % 3 == 0 ? 1 : 0), false));
            }
        }
        return out;
    }

    @Override
    public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state,
                       float limbAngle, float limbDistance) {
        var player = MinecraftClient.getInstance().player;
        if (player == null || state.id != player.getId() || state.invisible) return;
        for (String name : WibexHud.config.worn) {
            Cosmetic c = Cosmetics.ALL.get(name);
            if (c == null) continue;
            List<Face> faces = faces(c, Cosmetics.place(name));
            matrices.push();
            (c.slot.equals("head") ? getContextModel().head : getContextModel().body).applyTransform(matrices);
            queue.submitCustom(matrices, RenderLayers.entityCutoutNoCull(WHITE), (entry, buffer) -> {
                for (Face f : faces) {
                    float[][] p = f.p();
                    if (p.length < 3) continue;
                    float ax = p[1][0] - p[0][0], ay = p[1][1] - p[0][1], az = p[1][2] - p[0][2];
                    float bx = p[2][0] - p[0][0], by = p[2][1] - p[0][1], bz = p[2][2] - p[0][2];
                    float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
                    float len = (float) Math.max(0.001, Math.sqrt(nx * nx + ny * ny + nz * nz));
                    // веер из четырёхугольников подходит для грани с любым числом точек
                    for (int i = 1; i + 1 < p.length; i++)
                        for (float[] v : new float[][]{p[0], p[i], p[i + 1], p[i + 1]})
                            buffer.vertex(entry, v[0] / 16f, -v[1] / 16f, v[2] / 16f).color(f.color()).texture(0, 0)
                                    .overlay(OverlayTexture.DEFAULT_UV).light(f.glow() ? 0xF000F0 : light)
                                    .normal(entry, nx / len, -ny / len, nz / len);
                }
            });
            matrices.pop();
        }
    }
}
