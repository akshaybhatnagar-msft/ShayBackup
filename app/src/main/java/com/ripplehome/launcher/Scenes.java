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
        DARK, DAY, "peaks", "sea", "pines", "dunes", "aurora", "leaves", "city", "orbit",
        "coast", "cloud", "ember", "koi", "launch", "ink", "blue", "violet", "wine", WALLPAPER};
    private static final String[] NAMES = {
        "Charcoal", "Through the day", "Dusk peaks", "Moonlit sea", "Misty pines", "Desert dunes",
        "Northern lights", "Botanical", "City lights", "Orbit",
        "Summer coast", "Cloud day", "Ember sky", "Koi pond", "Night launch", "Ink hills",
        "Ocean blue", "Deep violet", "Red wine", "My phone wallpaper"};

    static final int CLASSIC = 0, SPLIT = 1, DIGITS = 2, BOLD = 3, SCRIPT = 4;
    static final String[] CLOCKS = {"Classic", "Split day", "Tall digits", "Bold day", "Handwritten"};

    static final int PLAIN = 0, TINTED = 1, TILES = 2;

    /** Light backgrounds need dark text and dark status bar icons. */
    static boolean light(String id) { return id.equals("cloud") || id.equals("ink"); }

    static int ink(String id) {
        if (id.equals("cloud")) return 0xFF17304A;
        if (id.equals("ink")) return 0xFF2A2622;
        return 0xFFFFFFFF;
    }

    /** Text or icon colour on top of the accent. */
    static int onAccent(String id) { return light(id) ? 0xFFFFFFFF : 0xFF1B1B1F; }

    /** The clock a theme comes with. */
    static int clock(String id) {
        if (id.equals("koi") || id.equals("coast") || id.equals("blue")) return DIGITS;
        if (id.equals("cloud") || id.equals("ember")) return SCRIPT;
        if (id.equals("launch") || id.equals("violet")) return SPLIT;
        if (id.equals("wine") || id.equals("ink")) return BOLD;
        return CLASSIC;
    }

    /** How a theme draws app icons. */
    static int icons(String id) {
        if (id.equals("coast") || id.equals("koi") || id.equals("blue") || id.equals("wine")) return TILES;
        if (id.equals("launch") || id.equals("ember") || id.equals("cloud") || id.equals("ink")
                || id.equals("violet")) return TINTED;
        return PLAIN;
    }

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
        if (id.equals("coast")) return 0xFFFFE08A;
        if (id.equals("cloud")) return 0xFF2F6F9F;
        if (id.equals("ember")) return 0xFFFFD08A;
        if (id.equals("koi")) return 0xFFFFC2B0;
        if (id.equals("launch")) return 0xFFFFC98F;
        if (id.equals("ink")) return 0xFFB0432F;
        if (id.equals("blue")) return 0xFFA9D2FF;
        if (id.equals("violet")) return 0xFFD9CCFF;
        if (id.equals("wine")) return 0xFFFFB9C6;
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
        else if (id.equals("coast")) s.coast();
        else if (id.equals("cloud")) s.cloudDay();
        else if (id.equals("ember")) s.ember();
        else if (id.equals("koi")) s.koi();
        else if (id.equals("launch")) s.launch();
        else if (id.equals("ink")) s.inkHills();
        else if (id.equals("blue")) s.wash(0xFF123A6B, 0xFF08182F, 0xFF3E86D6);
        else if (id.equals("violet")) s.wash(0xFF332C5E, 0xFF13102A, 0xFF7E6BD8);
        else if (id.equals("wine")) s.wash(0xFF571B34, 0xFF210812, 0xFFC2486F);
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

    private void wash(int top, int bottom, int light) {
        sky(top, bottom, 0, 1);
        glow(0.92f, 0.03f, 330, light, 110);
        glow(0.05f, 1.0f, 300, light, 45);
    }

    private void coast() {
        float horizon = 0.78f;
        sky(0xFF15508F, 0xFF2F72A8, 0, horizon);
        sky(0xFF1C5C86, 0xFF0C3350, horizon, 1);
        glow(0.12f, 0.02f, 210, 0xFFFFF2C4, 90);
        puff(0.80f, 0.125f, 34, 0xFF9CC4E4, 0xFFF3F8FC);
        puff(0.28f, 0.085f, 20, 0xFF7FAFD6, 0xFFD6E7F5);
        // Sailboat.
        float bx = w * 0.27f, by = h * 0.806f;
        poly(0xFFF5F1E6, bx - 1 * u, by - 34 * u, bx - 1 * u, by - 5 * u, bx - 17 * u, by - 5 * u);
        poly(0xFFE98A6B, bx + 1.5f * u, by - 29 * u, bx + 1.5f * u, by - 5 * u, bx + 13 * u, by - 5 * u);
        poly(0xFF7A3B2E, bx - 19 * u, by - 3 * u, bx + 16 * u, by - 3 * u, bx + 10 * u, by + 4 * u, bx - 13 * u, by + 4 * u);
        for (int i = 0; i < 26; i++) {
            float t = rnd.nextFloat(), y = h * (horizon + 0.012f + 0.2f * t), half = (5 + 20 * t) * u;
            float x = rnd.nextFloat() * w;
            p.setColor(0xFFCBE6F5);
            p.setAlpha(28 + rnd.nextInt(45));
            r.set(x - half, y, x + half, y + 1.4f * u);
            c.drawRoundRect(r, u, u, p);
        }
        // Headland with a lighthouse.
        float lx = w * 0.79f, ly = h * 0.795f;
        Path land = new Path();
        land.moveTo(w, h * 0.765f);
        land.cubicTo(w * 0.9f, h * 0.775f, w * 0.8f, h * 0.785f, w * 0.70f, h * 0.805f);
        land.cubicTo(w * 0.62f, h * 0.83f, w * 0.64f, h * 0.86f, w * 0.55f, h * 0.89f);
        land.cubicTo(w * 0.42f, h * 0.93f, w * 0.38f, h * 0.96f, w * 0.30f, h);
        land.lineTo(w, h);
        land.close();
        p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(w, h * 0.77f, w * 0.6f, h, 0xFF4F7F4E, 0xFF1E3F36, Shader.TileMode.CLAMP));
        c.drawPath(land, p);
        p.setShader(null);
        poly(0xFFF4EFE4, lx - 5.5f * u, ly - 58 * u, lx + 5.5f * u, ly - 58 * u, lx + 9 * u, ly + 4 * u, lx - 9 * u, ly + 4 * u);
        poly(0xFFD0604A, lx - 6.7f * u, ly - 38 * u, lx + 6.7f * u, ly - 38 * u, lx + 7.6f * u, ly - 22 * u, lx - 7.6f * u, ly - 22 * u);
        p.setColor(0xFF2B3440);
        c.drawRect(lx - 7.5f * u, ly - 60 * u, lx + 7.5f * u, ly - 57 * u, p);
        p.setColor(0xFFFFE08A);
        c.drawRect(lx - 4 * u, ly - 68 * u, lx + 4 * u, ly - 60 * u, p);
        poly(0xFFD0604A, lx - 6 * u, ly - 68 * u, lx + 6 * u, ly - 68 * u, lx, ly - 76 * u);
        for (int i = 0; i < 26; i++) {
            float t = rnd.nextFloat();
            p.setColor(i % 3 == 0 ? 0xFFF2B8C6 : 0xFF6FA065);
            p.setAlpha(150);
            c.drawCircle(w * (0.62f + 0.38f * rnd.nextFloat()), h * (0.885f + 0.1f * t), (2 + 3 * t) * u, p);
        }
    }

    private void cloudDay() {
        sky(0xFFA9D3EC, 0xFFDDEFF8, 0, 0.75f);
        sky(0xFFDDEFF8, 0xFFF6FBFD, 0.75f, 1);
        glow(0.85f, 0.06f, 200, 0xFFFFFFFF, 170);
        puff(0.80f, 0.13f, 26, 0xFFC5DFEE, 0xFFFFFFFF);
        puff(0.24f, 0.09f, 15, 0xFFC5DFEE, 0xFFFBFDFE);
        // Cloud bank along the bottom.
        int[] tones = {0xFFC3DDEC, 0xFFDCECF5, 0xFFFFFFFF};
        for (int k = 0; k < 3; k++) {
            for (int i = 0; i < 9; i++) {
                float x = w * (i / 8f + 0.05f * (rnd.nextFloat() - 0.5f));
                float lift = 0.035f * (float) Math.sin(i * 0.9 + k * 2.1);
                p.setColor(tones[k]);
                c.drawCircle(x, h * (0.885f + 0.055f * k - lift), (36 + 20 * rnd.nextFloat()) * u, p);
            }
            p.setColor(tones[k]);
            c.drawRect(0, h * (0.875f + 0.055f * k), w, h, p);
        }
        // Hot air balloon.
        float x = w * 0.74f, y = h * 0.735f, s = 1.05f * u;
        p.setColor(0xFFE4785C);
        c.drawCircle(x, y, 24 * s, p);
        poly(0xFFE4785C, x - 21 * s, y + 11.5f * s, x + 21 * s, y + 11.5f * s, x + 6 * s, y + 34 * s, x - 6 * s, y + 34 * s);
        p.setColor(0xFFF7D9A8);
        r.set(x - 9 * s, y - 24 * s, x + 9 * s, y + 24 * s);
        c.drawOval(r, p);
        poly(0xFFF7D9A8, x - 7.6f * s, y + 13 * s, x + 7.6f * s, y + 13 * s, x + 2.4f * s, y + 34 * s, x - 2.4f * s, y + 34 * s);
        p.setColor(0xFF8A5A3C);
        c.drawRect(x - 5 * s, y + 41 * s, x + 5 * s, y + 49 * s, p);
        c.drawRect(x - 5 * s, y + 34 * s, x - 4 * s, y + 41 * s, p);
        c.drawRect(x + 4 * s, y + 34 * s, x + 5 * s, y + 41 * s, p);
    }

    private void ember() {
        sky(0xFF3A1024, 0xFF6E2024, 0, 0.6f);
        sky(0xFF6E2024, 0xFFBE5A2C, 0.6f, 0.86f);
        glow(0.60f, 0.85f, 150, 0xFFFFC26A, 120);
        disc(0.60f, 0.85f, 44, 0xFFFFE2A0);
        for (int i = 0; i < 15; i++) {
            float y = 0.03f + 0.17f * rnd.nextFloat();
            if (i > 8) y = 0.77f + 0.06f * rnd.nextFloat();
            float x = rnd.nextFloat() * w, half = (50 + 90 * rnd.nextFloat()) * u, thick = (3 + 7 * rnd.nextFloat()) * u;
            p.setColor(i % 2 == 0 ? 0xFFE8743F : 0xFFB03A35);
            p.setAlpha(i > 8 ? 45 : 105);
            for (int k = 0; k < 4; k++) {
                float inset = half * 0.22f * k;
                r.set(x - half + inset * 1.3f, y * h - thick * k * 0.7f, x + half - inset, y * h - thick * k * 0.7f + thick);
                c.drawRoundRect(r, thick / 2, thick / 2, p);
            }
        }
        ridge(0.865f, 0.018f, 17, 0xFF5A1C22);
        ridge(0.915f, 0.012f, 29, 0xFF1E0A10);
        // Flat-topped tree.
        float x = w * 0.25f, y = h * 0.92f;
        p.setColor(0xFF1E0A10);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(4 * u);
        Path trunk = new Path();
        trunk.moveTo(x, y);
        trunk.quadTo(x + 5 * u, y - 34 * u, x - 20 * u, y - 70 * u);
        trunk.moveTo(x + 2 * u, y - 30 * u);
        trunk.quadTo(x + 10 * u, y - 52 * u, x + 28 * u, y - 72 * u);
        c.drawPath(trunk, p);
        p.setStyle(Paint.Style.FILL);
        float[][] crown = {{-28, -76, 34, 8}, {-6, -83, 40, 9}, {24, -78, 36, 8}, {6, -72, 30, 5}};
        for (float[] k : crown) {
            r.set(x + (k[0] - k[2]) * u, y + (k[1] - k[3]) * u, x + (k[0] + k[2]) * u, y + (k[1] + k[3]) * u);
            c.drawOval(r, p);
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.6f * u);
        for (int i = 0; i < 5; i++) {
            float bx = w * (0.60f + 0.07f * i), by = h * (0.115f + 0.02f * ((i * 2) % 3)), s = (6 + i % 3 * 2) * u;
            Path bird = new Path();
            bird.moveTo(bx - s, by - s * 0.45f);
            bird.quadTo(bx - s * 0.4f, by - s * 0.55f, bx, by);
            bird.quadTo(bx + s * 0.4f, by - s * 0.55f, bx + s, by - s * 0.45f);
            c.drawPath(bird, p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    private void koi() {
        sky(0xFF14525A, 0xFF0B333D, 0, 1);
        glow(0.2f, 0.05f, 260, 0xFF7ED0C4, 60);
        p.setStyle(Paint.Style.STROKE);
        float[][] rings = {{0.80f, 0.70f}, {0.20f, 0.15f}};
        for (float[] k : rings) {
            for (int i = 1; i <= 4; i++) {
                p.setStrokeWidth(1.2f * u);
                p.setColor(0xFFBFEDE4);
                p.setAlpha(70 - 14 * i);
                c.drawCircle(w * k[0], h * k[1], 17 * i * u, p);
            }
        }
        p.setStyle(Paint.Style.FILL);
        float[][] pads = {
            {0.97f, 0.03f, 46, 200}, {0.74f, 0.06f, 30, 120}, {0.90f, 0.13f, 34, 160}, {0.66f, 0.135f, 17, 40},
            {0.04f, 0.88f, 44, 330}, {0.20f, 0.95f, 38, 290}, {0.02f, 0.99f, 50, 20}, {0.96f, 0.86f, 40, 190},
            {0.82f, 0.965f, 48, 240}, {0.99f, 0.99f, 34, 200}, {0.36f, 0.985f, 21, 260}, {0.17f, 0.845f, 16, 100}};
        for (float[] k : pads) pad(w * k[0], h * k[1], k[2] * u, k[3]);
        flower(w * 0.80f, h * 0.105f, 15 * u);
        flower(w * 0.12f, h * 0.915f, 17 * u);
        flower(w * 0.80f, h * 0.925f, 15 * u);
        fish(w * 0.68f, h * 0.80f, -62, 1.15f, 0xFFF7F0E6, 0xFFEB6A42);
        fish(w * 0.47f, h * 0.89f, -28, 0.95f, 0xFFF0A04A, 0xFFF7E6CF);
        fish(w * 0.42f, h * 0.10f, 148, 0.85f, 0xFFF7F0E6, 0xFFD9503A);
    }

    private void launch() {
        sky(0xFF050507, 0xFF111116, 0, 1);
        glow(0.80f, 0.98f, 230, 0xFF9A8FB8, 50);
        glow(0.25f, 0.08f, 190, 0xFF6F7FA8, 38);
        stars(150, 1f);
        for (float[] k : new float[][] {{0.72f, 0.09f, 9}, {0.36f, 0.155f, 6}, {0.14f, 0.87f, 7}, {0.45f, 0.95f, 5}}) {
            float x = w * k[0], y = h * k[1], s = k[2] * u, t = s * 0.12f;
            poly(0xFFF2F0FF, x, y - s, x + t, y - t, x + s, y, x + t, y + t, x, y + s, x - t, y + t, x - s, y, x - t, y - t);
        }
        float x = w * 0.78f, y = h * 0.745f;
        // Exhaust, widening toward the bottom of the screen.
        for (int i = 0; i < 90; i++) {
            float t = i / 90f, spread = (4 + 46 * t * t) * u;
            int g = 150 - (int) (70 * t) + rnd.nextInt(30);
            p.setColor(0xFF000000 | g << 16 | g << 8 | (g + 8));
            p.setAlpha((int) (120 * (1 - 0.65f * t)));
            c.drawCircle(x + (rnd.nextFloat() - 0.5f) * 1.7f * spread, y + 52 * u + t * (h * 1.02f - y - 52 * u),
                    (4 + 17 * t) * u, p);
        }
        glow(0.78f, 0.745f + 48 * u / h, 58, 0xFFFFB45E, 170);
        poly(0xFFFFB45E, x - 8 * u, y + 30 * u, x + 8 * u, y + 30 * u, x, y + 74 * u);
        poly(0xFFFFF3D0, x - 4.5f * u, y + 30 * u, x + 4.5f * u, y + 30 * u, x, y + 54 * u);
        poly(0xFF8A8D99, x - 12 * u, y + 6 * u, x - 23 * u, y + 32 * u, x - 9 * u, y + 25 * u);
        poly(0xFF6C6F7A, x + 12 * u, y + 6 * u, x + 23 * u, y + 32 * u, x + 9 * u, y + 25 * u);
        Path body = new Path();
        body.moveTo(x, y - 50 * u);
        body.cubicTo(x + 16 * u, y - 30 * u, x + 15 * u, y + 8 * u, x + 9 * u, y + 30 * u);
        body.lineTo(x - 9 * u, y + 30 * u);
        body.cubicTo(x - 15 * u, y + 8 * u, x - 16 * u, y - 30 * u, x, y - 50 * u);
        body.close();
        p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(x - 13 * u, 0, x + 13 * u, 0, 0xFFE9EAF0, 0xFF8E919E, Shader.TileMode.CLAMP));
        c.drawPath(body, p);
        p.setShader(null);
        p.setColor(0xFF4A4D58);
        c.drawCircle(x, y - 14 * u, 6.2f * u, p);
        p.setColor(0xFFA9D2F0);
        c.drawCircle(x, y - 14 * u, 4.2f * u, p);
    }

    private void inkHills() {
        sky(0xFFF3ECDD, 0xFFE9DFCB, 0, 1);
        disc(0.77f, 0.13f, 34, 0xFFC4513B);
        int[] tones = {0xFFCFC6B4, 0xFFB5AD9F, 0xFF948D81, 0xFF37342F};
        float[] bases = {0.80f, 0.85f, 0.905f, 0.975f};
        for (int i = 0; i < 4; i++) {
            ridge(bases[i], 0.055f - 0.01f * i, 41 + 7 * i, tones[i]);
            if (i < 3) mist(bases[i] + 0.012f, bases[i] + 0.09f, 0xFFE9DFCB, 150);
        }
        // A plum branch reaching in from the top.
        p.setStyle(Paint.Style.STROKE);
        p.setColor(0xFF37342F);
        Path branch = new Path();
        branch.moveTo(-6 * u, h * 0.035f);
        branch.cubicTo(w * 0.12f, h * 0.05f, w * 0.2f, h * 0.10f, w * 0.38f, h * 0.095f);
        p.setStrokeWidth(3.4f * u);
        c.drawPath(branch, p);
        Path twig = new Path();
        twig.moveTo(w * 0.17f, h * 0.077f);
        twig.quadTo(w * 0.24f, h * 0.06f, w * 0.30f, h * 0.045f);
        twig.moveTo(w * 0.24f, h * 0.094f);
        twig.quadTo(w * 0.27f, h * 0.12f, w * 0.34f, h * 0.135f);
        p.setStrokeWidth(2 * u);
        c.drawPath(twig, p);
        p.setStyle(Paint.Style.FILL);
        float[][] buds = {{0.38f, 0.095f, 6}, {0.30f, 0.045f, 7}, {0.34f, 0.135f, 6}, {0.26f, 0.058f, 4}, {0.13f, 0.064f, 5},
            {0.31f, 0.10f, 5}, {0.28f, 0.12f, 4}, {0.07f, 0.045f, 4}};
        for (float[] k : buds) {
            for (int i = 0; i < 5; i++) {
                double a = i * 1.2566;
                p.setColor(0xFFC4513B);
                p.setAlpha(205);
                c.drawCircle(w * k[0] + (float) Math.cos(a) * k[2] * 0.62f * u, h * k[1] + (float) Math.sin(a) * k[2] * 0.62f * u,
                        k[2] * 0.55f * u, p);
            }
        }
    }

    // ---- Pieces ----

    private void poly(int color, float... xy) {
        Path path = new Path();
        path.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) path.lineTo(xy[i], xy[i + 1]);
        path.close();
        p.setColor(color);
        c.drawPath(path, p);
    }

    /** Fluffy cloud with a shaded underside. */
    private void puff(float x, float y, float size, int shade, int lit) {
        float[][] k = {{-1.7f, 0.1f, 0.55f}, {-0.9f, -0.35f, 0.8f}, {0.1f, -0.75f, 1f}, {1.05f, -0.3f, 0.75f}, {1.8f, 0.12f, 0.5f}};
        float s = size * u, cx = w * x, cy = h * y;
        for (int pass = 0; pass < 2; pass++) {
            p.setColor(pass == 0 ? shade : lit);
            float up = pass == 0 ? 0 : 0.16f * s, in = pass == 0 ? 1f : 0.93f;
            for (float[] q : k) c.drawCircle(cx + q[0] * s, cy + q[1] * s - up, q[2] * s * in, p);
            r.set(cx - 2.2f * s * in, cy - 0.3f * s - up, cx + 2.25f * s * in, cy + 0.62f * s - up);
            c.drawRoundRect(r, 0.45f * s, 0.45f * s, p);
        }
    }

    private void pad(float x, float y, float radius, float notch) {
        for (int pass = 0; pass < 2; pass++) {
            Path path = new Path();
            path.moveTo(x, y);
            for (int i = 0; i <= 40; i++) {
                double a = Math.toRadians(notch + 16 + 328 * i / 40.0);
                float q = radius * (pass == 0 ? 1f : 0.86f);
                path.lineTo(x + (float) Math.cos(a) * q, y + (float) Math.sin(a) * q);
            }
            path.close();
            p.setColor(pass == 0 ? 0xFF1F5B45 : 0xFF2F7352);
            c.drawPath(path, p);
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(u);
        p.setColor(0xFF5B9A72);
        p.setAlpha(120);
        for (int i = 0; i < 7; i++) {
            double a = Math.toRadians(notch + 45 + 45 * i);
            Path vein = new Path();
            vein.moveTo(x, y);
            vein.lineTo(x + (float) Math.cos(a) * radius * 0.7f, y + (float) Math.sin(a) * radius * 0.7f);
            c.drawPath(vein, p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    private void flower(float x, float y, float size) {
        for (int ring = 0; ring < 2; ring++) {
            for (int i = 0; i < 8; i++) {
                p.setColor(ring == 0 ? 0xFFF2A9B8 : 0xFFFBDCE0);
                leaf(x, y, (float) Math.toRadians(45 * i + 22.5f * ring), size * (ring == 0 ? 1.15f : 0.8f));
            }
        }
        p.setColor(0xFFF6CF6A);
        c.drawCircle(x, y, size * 0.2f, p);
    }

    /** Seen from above, swimming along the angle. */
    private void fish(float x, float y, float angle, float scale, int body, int patch) {
        float s = scale * u, a = (float) Math.toRadians(angle), cos = (float) Math.cos(a), sin = (float) Math.sin(a);
        p.setColor(0xFF062028);
        p.setAlpha(70);
        blob(x + 5 * s, y + 8 * s, cos, sin, s, 0, 0, 34, 10);
        p.setColor(body);
        p.setAlpha(170);
        leaf(x + 8 * s * cos - 6 * s * -sin, y + 8 * s * sin - 6 * s * cos, a - 2.2f, 20 * s);
        leaf(x + 8 * s * cos + 6 * s * -sin, y + 8 * s * sin + 6 * s * cos, a + 2.2f, 20 * s);
        leaf(x - 27 * s * cos, y - 27 * s * sin, a + 2.8f, 24 * s);
        leaf(x - 27 * s * cos, y - 27 * s * sin, a - 2.8f, 24 * s);
        p.setAlpha(255);
        blob(x, y, cos, sin, s, 0, 0, 34, 10);
        p.setColor(patch);
        blob(x, y, cos, sin, s, 19, 0, 9, 6.5f);
        blob(x, y, cos, sin, s, -3, 1.5f, 10, 6);
        p.setColor(0xFF1B1B1F);
        for (int side = -1; side <= 1; side += 2) {
            float ex = 25 * s, ey = side * 4.6f * s;
            c.drawCircle(x + ex * cos - ey * sin, y + ex * sin + ey * cos, 1.3f * s, p);
        }
    }

    /** Rotated ellipse, tapered toward the tail. */
    private void blob(float x, float y, float cos, float sin, float s, float ox, float oy, float rx, float ry) {
        Path path = new Path();
        for (int i = 0; i <= 36; i++) {
            double t = i / 36.0 * 2 * Math.PI;
            float ex = (float) Math.cos(t), ey = (float) Math.sin(t) * (rx > 20 ? 0.72f + 0.28f * ex : 1f);
            float px = (ox + ex * rx) * s, py = (oy + ey * ry) * s;
            float dx = x + px * cos - py * sin, dy = y + px * sin + py * cos;
            if (i == 0) path.moveTo(dx, dy); else path.lineTo(dx, dy);
        }
        path.close();
        c.drawPath(path, p);
    }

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
