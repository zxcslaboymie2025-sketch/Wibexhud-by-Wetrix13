package pw.wibexhud;

import java.util.*;

// Модель украшения. Хранится в JSON, файл можно кинуть другу. Единицы - пиксели скина:
// x вправо, y вверх от шеи, z назад
public class Cosmetic {
    static class Part {
        int color;
        String anim = "";                  // flapL, flapR, tail
        boolean glow;
        List<float[]> v = new ArrayList<>();
        List<int[]> f = new ArrayList<>(); // грань: любое число точек
        int[] paint;                       // цвет каждой грани (кисть), -1 = цвет части

        int faceColor(int i) { return paint != null && i < paint.length && paint[i] >= 0 ? paint[i] : color; }
        void add(int[] face) { f.add(face); }
        int point(float x, float y, float z) { v.add(new float[]{x, y, z}); return v.size() - 1; }
        float[] center() {
            float[] c = new float[3];
            for (float[] p : v) for (int i = 0; i < 3; i++) c[i] += p[i] / v.size();
            return c;
        }
        void move(float x, float y, float z) { for (float[] p : v) { p[0] += x; p[1] += y; p[2] += z; } }
        void tilt(float degrees) { // поворот вокруг оси взгляда
            float[] c = center();
            double a = Math.toRadians(degrees), cos = Math.cos(a), sin = Math.sin(a);
            for (float[] p : v) {
                double x = p[0] - c[0], y = p[1] - c[1];
                p[0] = (float) (c[0] + x * cos - y * sin);
                p[1] = (float) (c[1] + x * sin + y * cos);
            }
        }
        Part mirror() {
            Part m = new Part();
            m.color = color;
            m.glow = glow;
            m.anim = anim.equals("flapL") ? "flapR" : anim.equals("flapR") ? "flapL" : anim;
            for (float[] p : v) m.v.add(new float[]{-p[0], p[1], p[2]});
            for (int[] face : f) m.f.add(face.clone());
            m.paint = paint == null ? null : paint.clone();
            return m;
        }
    }

    String name = "модель", slot = "body";  // head или body
    boolean feathers;
    List<String> colors = new ArrayList<>();
    List<Part> parts = new ArrayList<>();

    // ---------- фигуры ----------
    // куб: на каждой грани 8 точек (углы и середины рёбер), любую можно тянуть
    static Part box(int color, float cx, float cy, float cz, float w, float h, float d) {
        Part p = new Part();
        p.color = color;
        Map<String, Integer> ids = new HashMap<>();
        for (int axis = 0; axis < 3; axis++)
            for (int side = -1; side <= 1; side += 2) {
                int[] loop = {-1, -1, 0, -1, 1, -1, 1, 0, 1, 1, 0, 1, -1, 1, -1, 0};
                int[] face = new int[8];
                for (int i = 0; i < 8; i++) {
                    float[] q = new float[3];
                    q[axis] = side;
                    q[(axis + 1) % 3] = loop[i * 2];
                    q[(axis + 2) % 3] = loop[i * 2 + 1];
                    face[i] = ids.computeIfAbsent(q[0] + " " + q[1] + " " + q[2],
                            k -> p.point(cx + q[0] * w / 2, cy + q[1] * h / 2, cz + q[2] * d / 2));
                }
                p.add(face);
            }
        return p;
    }

    // скруглённый объёмный блок (для рюкзаков и карманов)
    static Part soft(int color, float cx, float cy, float cz, float w, float h, float d) {
        float[][] rings = {{-h / 2, 0.8f}, {-h / 2 + h * 0.06f, 0.95f}, {-h * 0.3f, 1}, {h * 0.3f, 1},
                {h / 2 - h * 0.08f, 0.94f}, {h / 2, 0.74f}};
        Part p = lathe(color, 0, 0, 0, 20, rings.clone());
        int i = 0;
        for (float[] q : p.v) {
            float inset = rings[i / 20][1];
            double a = Math.PI * 2 * (i % 20) / 20 + Math.PI / 20, c = Math.cos(a), s = Math.sin(a);
            q[0] = cx + (float) (Math.signum(c) * Math.pow(Math.abs(c), 0.35)) * inset * w / 2;
            q[1] = cy + rings[i / 20][0];
            q[2] = cz + (float) (Math.signum(s) * Math.pow(Math.abs(s), 0.35)) * inset * d / 2;
            i++;
        }
        return p;
    }

    // тело вращения: кольца (высота, радиус). Из него получаются шар, цилиндр, конус, пирамида
    static Part lathe(int color, float cx, float cy, float cz, int sides, float[]... rings) {
        Part p = new Part();
        p.color = color;
        for (float[] ring : rings)
            for (int i = 0; i < sides; i++) {
                double a = Math.PI * 2 * i / sides + Math.PI / sides;
                p.point(cx + (float) Math.cos(a) * ring[1], cy + ring[0], cz + (float) Math.sin(a) * ring[1]);
            }
        for (int r = 0; r + 1 < rings.length; r++)
            for (int i = 0; i < sides; i++) {
                int j = (i + 1) % sides, b = r * sides, t = b + sides;
                p.add(new int[]{b + i, b + j, t + j, t + i});
            }
        int[] bottom = new int[sides], top = new int[sides];
        for (int i = 0; i < sides; i++) { bottom[i] = i; top[i] = (rings.length - 1) * sides + i; }
        p.add(bottom);
        p.add(top);
        return p;
    }

    static Part sphere(int color, float x, float y, float z, float r) {
        float[][] rings = new float[7][];
        for (int i = 0; i < 7; i++) {
            double a = -Math.PI / 2 + Math.PI * i / 6;
            rings[i] = new float[]{(float) Math.sin(a) * r, Math.max(0.05f, (float) Math.cos(a) * r)};
        }
        return lathe(color, x, y, z, 10, rings);
    }

    static Part torus(int color, float x, float y, float z, float radius, float tube) {
        Part p = new Part();
        p.color = color;
        int n = 20, m = 6;
        for (int i = 0; i < n; i++)
            for (int j = 0; j < m; j++) {
                double a = Math.PI * 2 * i / n, b = Math.PI * 2 * j / m;
                double r = radius + Math.cos(b) * tube;
                p.point(x + (float) (Math.cos(a) * r), y + (float) Math.sin(b) * tube, z + (float) (Math.sin(a) * r));
            }
        for (int i = 0; i < n; i++)
            for (int j = 0; j < m; j++)
                p.add(new int[]{i * m + j, (i + 1) % n * m + j, (i + 1) % n * m + (j + 1) % m, i * m + (j + 1) % m});
        return p;
    }

    // плоская фигура по точкам x,y (толщина нужна только на вид: видно с двух сторон)
    static Part poly(int color, float z, float... xy) {
        Part p = new Part();
        p.color = color;
        int[] face = new int[xy.length / 2];
        for (int i = 0; i < face.length; i++) face[i] = p.point(xy[i * 2], xy[i * 2 + 1], z);
        p.add(face);
        return p;
    }
}
