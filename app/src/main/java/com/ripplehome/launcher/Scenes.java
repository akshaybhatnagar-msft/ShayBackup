package com.ripplehome.launcher;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import java.util.Random;

/**
 * Background themes, drawn in code so they are sharp on any screen and add no image files.
 * Artwork stays in the top corner and the bottom quarter; the middle is kept dark for text.
 */
final class Scenes {
    static final String DARK = "dark", DAY = "day", WALLPAPER = "wallpaper";

    static final String[] IDS = {
        DARK, DAY, "peaks", "sea", "pines", "dunes", "aurora", "leaves", "city", "orbit", WALLPAPER};
    private static final String[] NAMES = {
        "Charcoal", "Through the day", "Dusk peaks", "Moonlit sea", "Misty pines", "Desert dunes",
        "Northern lights", "Botanical", "City lights", "Orbit", "My phone wallpaper"};

    static int index(String id) {
        for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(id)) return i;
        return 0;
    }

    static String name(String id) { return NAMES[index(id)]; }

    static String step(String id, int by) {
        return IDS[(index(id) + by + IDS.length) % IDS.length];
    }

    /** "Through the day" becomes a different scene as the hours pass. */
    static String resolve(String id, int hour) {
        if (!id.equals(DAY)) return IDS[index(id)];
        if (hour >= 5 && hour < 11) return "pines";
        if (hour >= 11 && hour < 17) return "dunes";
        if (hour >= 17 && hour < 21) return "peaks";
        return "aurora";
    }

    /** Colour of the letter bubble. */
    static int accent(String id) {
        if (id.equals("peaks")) return 0xFFFFD3C2;
        if (id.equals("sea")) return 0xFFCFE3FF;
        if (id.equals("pines")) return 0xFFCDEBE2;
        if (id.equals("dunes")) return 0xFFFFDDB0;
        if (id.equals("aurora")) return 0xFFC4F5DC;
        if (id.equals("leaves")) return 0xFFDDEBC4;
        if (id.equals("city")) return 0xFFFFE3A6;
        if (id.equals("orbit")) return 0xFFE0D6FF;
        return 0xFFF4F4F6;
    }

    private final Canvas c;
    private final float w, h, u;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final RectF r = new RectF();
    private Random rnd = new Random(7);

    private Scenes(Canvas c, int w, int h) {
        this.c = c;
        this.w = w;
        this.h = h;
        this.u = w / 411f;
    }

    static void paint(Canvas c, String id, int w, int h) {
        Scenes s = new Scenes(c, w, h);
        if (id.equals("peaks")) s.peaks();
        else if (id.equals("sea")) s.sea();
        else if (id.equals("pines")) s.pines();
        else if (id.equals("dunes")) s.dunes();
        else if (id.equals("aurora")) s.aurora();
        else if (id.equals("leaves")) s.leaves();
        else if (id.equals("city")) s.city();
        else if (id.equals("orbit")) s.orbit();
        else s.sky(0xFF34343A, 0xFF121215, 0, 1);
    }

    // ---- Scenes ----

    private void peaks() {
        sky(0xFF1D1B38, 0xFF43294B, 0, 0.62f);
        sky(0xFF43294B, 0xFF9A5350, 0.62f, 0.86f);
        stars(45, 0.3f);
        glow(0.78f, 0.135f, 120, 0xFFFFC9B0, 60);
        disc(0.78f, 0.135f, 27, 0xFFFFE2D2);
        ridge(0.79f, 0.035f, 3, 0xFF5B3450);
        ridge(0.845f, 0.04f, 11, 0xFF3A2340);
        ridge(0.91f, 0.035f, 23, 0xFF1C1428);
    }

    private void sea() {
        float horizon = 0.77f;
        sky(0xFF0A1428, 0xFF1D3557, 0, horizon);
        sky(0xFF16304F, 0xFF060D1A, horizon, 1);
        stars(60, 0.45f);
        glow(0.76f, 0.14f, 150, 0xFFBFD8FF, 70);
        disc(0.76f, 0.14f, 32, 0xFFEAF2FF);
        // Broken moonlight on the water, wider and sparser toward the viewer.
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 34; i++) {
            float t = i / 34f, y = h * (horizon + 0.008f + 0.2f * t);
            float half = (8 + 60 * t) * u * (0.35f + 0.65f * rnd.nextFloat());
            float x = w * 0.76f + (rnd.nextFloat() - 0.5f) * 40 * t * u;
            p.setColor(0xFFDCEAFF);
            p.setAlpha((int) (120 * (1 - 0.75f * t)));
            r.set(x - half, y, x + half, y + (1.2f + 1.6f * t) * u);
            c.drawRoundRect(r, u, u, p);
        }
    }

    private void pines() {
        sky(0xFF14292D, 0xFF2D4F50, 0, 0.8f);
        sky(0xFF2D4F50, 0xFF3C6462, 0.8f, 1);
        glow(0.8f, 0.12f, 170, 0xFFD6F2E8, 45);
        ridge(0.77f, 0.025f, 5, 0xFF335A59);
        treeLine(0.83f, 34, 0xFF26474A);
        mist(0.79f, 0.9f, 0xFF9FC9C0, 34);
        treeLine(0.90f, 52, 0xFF173135);
        mist(0.86f, 0.96f, 0xFF9FC9C0, 22);
        treeLine(0.985f, 84, 0xFF0A181B);
    }

    private void dunes() {
        sky(0xFF2B1B2A, 0xFF5A3230, 0, 0.6f);
        sky(0xFF5A3230, 0xFFAB6A43, 0.6f, 0.84f);
        glow(0.77f, 0.14f, 170, 0xFFFFC27A, 75);
        disc(0.77f, 0.14f, 44, 0xFFF3B574);
        dune(0.78f, 0.74f, 0.80f, 0xFF87503A, 0xFF5C332B);
        dune(0.80f, 0.88f, 0.81f, 0xFF6B3C30, 0xFF3C2121);
        dune(0.93f, 0.87f, 0.95f, 0xFF452624, 0xFF1D1114);
    }

    private void aurora() {
        sky(0xFF070B1C, 0xFF10203A, 0, 1);
        stars(90, 0.7f);
        curtain(0.10f, 0.17f, 0xFF4BE3A0, 95, 1.3f);
        curtain(0.055f, 0.13f, 0xFF7C6BF0, 80, 3.1f);
        curtain(0.16f, 0.10f, 0xFF38C6C0, 55, 5.2f);
        glow(0.5f, 0.9f, 260, 0xFF3FBF95, 45);
        ridge(0.86f, 0.03f, 31, 0xFF0C1828);
        treeLine(0.955f, 40, 0xFF050A14);
    }

    private void leaves() {
        sky(0xFF1B2B22, 0xFF0D1611, 0, 1);
        glow(0.95f, 0.02f, 260, 0xFF7FA878, 40);
        frond(1.04f, -0.01f, 158, 300, 0xFF5E8A62, 120);
        frond(0.72f, -0.03f, 118, 170, 0xFF7FA878, 85);
        frond(-0.04f, 1.02f, -38, 300, 0xFF3F6B4A, 175);
        frond(0.30f, 1.04f, -62, 210, 0xFF5E8A62, 135);
        frond(1.05f, 1.02f, -142, 260, 0xFF34593E, 190);
        frond(0.78f, 1.05f, -108, 150, 0xFF8DB37F, 110);
    }

    private void city() {
        sky(0xFF101326, 0xFF2A2744, 0, 0.7f);
        sky(0xFF2A2744, 0xFF5C4358, 0.7f, 0.92f);
        stars(35, 0.35f);
        glow(0.8f, 0.12f, 110, 0xFFFFE9C4, 50);
        disc(0.8f, 0.12f, 20, 0xFFFFF1D8);
        blocks(0.80f, 0.075f, 0xFF332F4C, 0);
        blocks(0.86f, 0.085f, 0xFF211F36, 0.18f);
        blocks(0.93f, 0.07f, 0xFF111020, 0.32f);
    }

    private void orbit() {
        sky(0xFF0C0A1A, 0xFF1B1533, 0, 1);
        stars(110, 1f);
        float cx = w * 0.62f, cy = h * 1.10f, rad = w * 0.72f;
        glow(0.62f, 1.10f, 411 * 0.98f, 0xFF8F7BFF, 90);
        p.setShader(new LinearGradient(cx - rad, cy - rad, cx + rad * 0.4f, cy, 0xFF8672D8, 0xFF1A1336,
                Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, rad, p);
        p.setShader(null);
        disc(0.77f, 0.13f, 24, 0xFFC9BDF2);
        glow(0.77f, 0.13f, 70, 0xFFC9BDF2, 40);
        p.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 3; i++) {
            p.setStrokeWidth((1.6f - 0.4f * i) * u);
            p.setColor(0xFFCFC4FF);
            p.setAlpha(110 - 30 * i);
            float rx = (46 + 9 * i) * u, ry = (11 + 2.5f * i) * u;
            // Ring drawn as an open curve so it appears to pass behind the planet.
            Path ring = new Path();
            for (int k = 0; k <= 60; k++) {
                double a = Math.toRadians(-52 + 284 * k / 60.0);
                float ex = (float) Math.cos(a) * rx, ey = (float) Math.sin(a) * ry;
                float x = w * 0.77f + ex * 0.94f + ey * 0.34f, y = h * 0.13f - ex * 0.34f + ey * 0.94f;
                if (k == 0) ring.moveTo(x, y); else ring.lineTo(x, y);
            }
            c.drawPath(ring, p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    // ---- Pieces ----

    private void sky(int top, int bottom, float from, float to) {
        p.setShader(new LinearGradient(0, h * from, 0, h * to, top, bottom, Shader.TileMode.CLAMP));
        c.drawRect(0, h * from, w, h, p);
        p.setShader(null);
    }

    private void disc(float x, float y, float radius, int color) {
        p.setColor(color);
        c.drawCircle(w * x, h * y, radius * u, p);
    }

    private void glow(float x, float y, float radius, int color, int alpha) {
        int rgb = color & 0xFFFFFF;
        p.setColor(0xFFFFFFFF);
        p.setShader(new RadialGradient(w * x, h * y, radius * u, alpha << 24 | rgb, rgb, Shader.TileMode.CLAMP));
        c.drawCircle(w * x, h * y, radius * u, p);
        p.setShader(null);
    }

    private void mist(float from, float to, int color, int alpha) {
        int rgb = color & 0xFFFFFF;
        float mid = (from + to) / 2;
        p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(0, h * from, 0, h * mid, rgb, alpha << 24 | rgb, Shader.TileMode.CLAMP));
        c.drawRect(0, h * from, w, h * mid, p);
        p.setShader(new LinearGradient(0, h * mid, 0, h * to, alpha << 24 | rgb, rgb, Shader.TileMode.CLAMP));
        c.drawRect(0, h * mid, w, h * to, p);
        p.setShader(null);
    }

    private void stars(int n, float reach) {
        for (int i = 0; i < n; i++) {
            float y = rnd.nextFloat() * reach;
            // Fainter where the text sits.
            float calm = y < 0.22f ? 1f : 0.4f;
            p.setColor(0xFFFFFFFF);
            p.setAlpha((int) ((50 + rnd.nextInt(130)) * calm));
            c.drawCircle(rnd.nextFloat() * w, y * h, (0.5f + rnd.nextFloat() * 0.8f) * u, p);
        }
    }

    /** Jagged mountain line. */
    private void ridge(float base, float height, int seed, int color) {
        rnd = new Random(seed);
        int n = 64;
        float[] y = new float[n + 1];
        y[0] = rnd.nextFloat();
        y[n] = rnd.nextFloat();
        float rough = 0.62f;
        for (int step = n; step > 1; step /= 2, rough *= 0.52f) {
            for (int i = 0; i < n; i += step) {
                y[i + step / 2] = (y[i] + y[i + step]) / 2 + (rnd.nextFloat() - 0.5f) * 2 * rough;
            }
        }
        Path path = new Path();
        path.moveTo(0, h);
        for (int i = 0; i <= n; i++) path.lineTo(w * i / n, h * (base - height * (y[i] - 0.5f)));
        path.lineTo(w, h);
        path.close();
        p.setColor(color);
        c.drawPath(path, p);
    }

    /** One sweeping dune, lit at the crest. */
    private void dune(float left, float mid, float right, int crest, int foot) {
        Path path = new Path();
        path.moveTo(0, h * left);
        path.cubicTo(w * 0.3f, h * (left - 0.02f), w * 0.35f, h * mid, w * 0.55f, h * mid);
        path.cubicTo(w * 0.75f, h * mid, w * 0.8f, h * (right + 0.02f), w, h * right);
        path.lineTo(w, h);
        path.lineTo(0, h);
        path.close();
        float top = Math.min(mid, Math.min(left, right));
        p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(0, h * top, w * 0.25f, h * (top + 0.17f), crest, foot, Shader.TileMode.CLAMP));
        c.drawPath(path, p);
        p.setShader(null);
    }

    private void treeLine(float base, float size, int color) {
        p.setColor(color);
        for (float x = -size * 0.2f * u; x < w + size * 0.2f * u; ) {
            float tall = size * (0.6f + 0.6f * rnd.nextFloat()) * u, half = tall * 0.21f;
            float foot = h * base + rnd.nextFloat() * size * 0.12f * u;
            Path tree = new Path();
            tree.moveTo(x, foot - tall);
            int tiers = 5;
            for (int i = 1; i <= tiers; i++) {
                float ty = foot - tall + tall * i / tiers;
                tree.lineTo(x + half * i / tiers, ty);
                if (i < tiers) tree.lineTo(x + half * i / tiers * 0.5f, ty - tall * 0.02f);
            }
            for (int i = tiers; i >= 1; i--) {
                float ty = foot - tall + tall * i / tiers;
                if (i < tiers) tree.lineTo(x - half * i / tiers * 0.5f, ty - tall * 0.02f);
                tree.lineTo(x - half * i / tiers, ty);
            }
            tree.close();
            c.drawPath(tree, p);
            x += half * (0.9f + 0.8f * rnd.nextFloat());
        }
        c.drawRect(0, h * base - size * 0.08f * u, w, h, p);
    }

    /** Hanging aurora curtain made of many thin fading strips. */
    private void curtain(float y, float tall, int color, int alpha, float phase) {
        int rgb = color & 0xFFFFFF;
        float strip = Math.max(1, 1.5f * u);
        for (float x = 0; x < w; x += strip) {
            double t = x / w * 6.283;
            float wave = (float) (Math.sin(t * 0.8 + phase) * 0.6 + Math.sin(t * 1.9 + phase * 2) * 0.4);
            float ray = 0.7f + 0.3f * (float) Math.sin(t * 9 + phase + 2 * Math.sin(t * 3));
            float edge = (float) Math.sin(Math.PI * Math.min(1, Math.max(0, x / w)));
            int a = (int) (alpha * ray * (0.35f + 0.65f * edge));
            float foot = h * (y + tall * 0.6f + 0.035f * wave), top = foot - h * tall * ray;
            p.setColor(0xFFFFFFFF);
            p.setShader(new LinearGradient(0, top, 0, foot, rgb, a << 24 | rgb, Shader.TileMode.CLAMP));
            c.drawRect(x, top, x + strip, foot, p);
            p.setShader(new LinearGradient(0, foot, 0, foot + 22 * u, a << 24 | rgb, rgb, Shader.TileMode.CLAMP));
            c.drawRect(x, foot, x + strip, foot + 22 * u, p);
        }
        p.setShader(null);
    }

    /** A curved stem with paired leaves. Angle is in degrees, 0 pointing right and 90 down. */
    private void frond(float x0, float y0, float angle, float length, int color, int alpha) {
        float x = w * x0, y = h * y0, bend = angle < 0 ? 1.6f : -1.6f;
        if (Math.abs(angle) > 90) bend = -bend;
        int n = 15;
        float seg = length * u / n;
        p.setColor(color);
        p.setAlpha(alpha);
        for (int i = 0; i < n; i++) {
            float a = (float) Math.toRadians(angle + bend * i);
            float nx = x + (float) Math.cos(a) * seg, ny = y + (float) Math.sin(a) * seg;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.5f * u);
            Path stem = new Path();
            stem.moveTo(x, y);
            stem.lineTo(nx, ny);
            c.drawPath(stem, p);
            p.setStyle(Paint.Style.FILL);
            float size = length * u * 0.24f * (float) Math.sin(Math.PI * (0.18f + 0.80f * (i + 1) / n));
            leaf(nx, ny, a + 0.85f, size);
            leaf(nx, ny, a - 0.85f, size);
            x = nx;
            y = ny;
        }
        leaf(x, y, (float) Math.toRadians(angle + bend * n), length * u * 0.1f);
    }

    private void leaf(float x, float y, float a, float size) {
        float dx = (float) Math.cos(a), dy = (float) Math.sin(a), fat = 0.2f;
        Path path = new Path();
        path.moveTo(x, y);
        path.quadTo(x + (dx * 0.45f - dy * fat) * size, y + (dy * 0.45f + dx * fat) * size, x + dx * size, y + dy * size);
        path.quadTo(x + (dx * 0.45f + dy * fat) * size, y + (dy * 0.45f - dx * fat) * size, x, y);
        path.close();
        c.drawPath(path, p);
    }

    private void blocks(float base, float vary, int color, float lit) {
        for (float x = -6 * u; x < w; ) {
            float wide = (22 + rnd.nextInt(26)) * u, top = h * (base - vary * rnd.nextFloat());
            p.setColor(color);
            c.drawRect(x, top, x + wide, h, p);
            if (rnd.nextInt(5) == 0) c.drawRect(x + wide * 0.48f, top - 16 * u, x + wide * 0.48f + 1.4f * u, top, p);
            for (float wy = top + 7 * u; lit > 0 && wy < h - 6 * u; wy += 9 * u) {
                for (float wx = x + 5 * u; wx < x + wide - 6 * u; wx += 7.5f * u) {
                    if (rnd.nextFloat() > lit) continue;
                    p.setColor(rnd.nextInt(4) == 0 ? 0xFFFFF0CF : 0xFFFFC765);
                    p.setAlpha(70 + rnd.nextInt(130));
                    c.drawRect(wx, wy, wx + 2.8f * u, wy + 4 * u, p);
                }
            }
            x += wide + rnd.nextInt(4) * u;
        }
    }
}
