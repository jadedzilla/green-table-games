package com.greentable.mahjong;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import com.greentable.app.Pen;
import java.util.LinkedHashMap;
import java.util.Map;

/** The 42 tile pictures and the cel-shaded tile around them. The same drawings as the web version. */
final class TileArt {
    static final float DEPTH = .15f;
    private static final int NAVY = 0xFF1F3F94, RED = 0xFFD3221F, GRN = 0xFF14803C, GOLD = 0xFFDC941B, WHITE = 0xFFFFFFFF, BONE = 0xFFF6EACB, BARK = 0xFF7A4A2A;

    // Traditional arrangements on a 60x80 face: x, y, colour, then for some rods a tilt
    private static final float[][][] DOTS = {null, null,
        {{30, 30, 2}, {30, 60, 0}},
        {{15, 28, 0}, {30, 46, 1}, {45, 64, 2}},
        {{18, 32, 0}, {42, 32, 2}, {18, 61, 2}, {42, 61, 0}},
        {{16, 30, 0}, {44, 30, 2}, {30, 46, 1}, {16, 63, 2}, {44, 63, 0}},
        {{19, 27, 2}, {41, 27, 2}, {19, 48, 1}, {41, 48, 1}, {19, 67, 1}, {41, 67, 1}},
        {{21, 19, 2}, {34, 26, 2}, {47, 33, 2}, {20, 51, 1}, {40, 51, 1}, {20, 68, 1}, {40, 68, 1}},
        {{21, 23, 0}, {41, 23, 0}, {21, 39, 0}, {41, 39, 0}, {21, 55, 0}, {41, 55, 0}, {21, 71, 0}, {41, 71, 0}},
        {{13, 29, 2}, {30, 29, 2}, {47, 29, 2}, {13, 48, 1}, {30, 48, 1}, {47, 48, 1}, {13, 67, 0}, {30, 67, 0}, {47, 67, 0}}};
    private static final float[][][] RODS = {null, null,
        {{30, 30, 2}, {30, 62, 2}},
        {{30, 30, 2}, {17, 62, 2}, {43, 62, 2}},
        {{17, 30, 2}, {43, 30, 2}, {17, 62, 2}, {43, 62, 2}},
        {{14, 30, 2}, {46, 30, 2}, {30, 46, 1}, {14, 62, 2}, {46, 62, 2}},
        {{13, 30, 2}, {30, 30, 2}, {47, 30, 2}, {13, 62, 2}, {30, 62, 2}, {47, 62, 2}},
        {{30, 21, 1}, {13, 45, 2}, {30, 45, 2}, {47, 45, 2}, {13, 69, 2}, {30, 69, 2}, {47, 69, 2}},
        {{10, 31, 2}, {22.5f, 30, 2, -.42f}, {37.5f, 30, 2, .42f}, {50, 31, 2}, {10, 61, 2}, {22.5f, 62, 2, .42f}, {37.5f, 62, 2, -.42f}, {50, 61, 2}},
        {{13, 23, 2}, {30, 23, 1}, {47, 23, 2}, {13, 46, 2}, {30, 46, 1}, {47, 46, 2}, {13, 69, 2}, {30, 69, 1}, {47, 69, 2}}};
    private static final float[] COIN = {0, 0, 13.5f, 11, 11.5f, 10, 9.4f, 8.2f, 7.6f, 8.3f}, ROD = {0, 0, 28, 28, 28, 28, 28, 21, 27, 20};
    private static int color(float k) { return k == 0 ? NAVY : k == 1 ? RED : GRN; }

    private final Pen g; private final Canvas c; private final boolean corner;
    private TileArt(Canvas c, boolean corner) { this.c = c; this.corner = corner; g = new Pen(c); }

    private static float deg(double rad) { return (float) Math.toDegrees(rad); }
    private void han(char ch, float x, float y, float size, int col) { c.save(); c.translate(x, y); c.scale(size / 1000, size / 1000); g.fill(Pen.outline(String.valueOf(ch)), col); c.restore(); }
    private void petals(float x, float y, int n, float r, float w, float l, int col, double turn) {
        for (int i = 0; i < n; i++) { c.save(); c.translate(x, y); c.rotate(deg(turn + i * 2 * Math.PI / n)); g.oval(0, -r, w, l, col); c.restore(); }
    }
    private void leaf(float x, float y, double a, float l, int col) {
        c.save(); c.translate(x, y); c.rotate(deg(a)); float w = l * .28f; Path p = new Path();
        p.quadTo(w, -l * .5f, 0, -l); p.quadTo(-w, -l * .5f, 0, 0); p.close(); g.fill(p, col); c.restore();
    }
    private void coin(float x, float y, float r, int col) { g.dot(x, y, r, col); g.dot(x, y, r * .74, WHITE); g.dot(x, y, r * .52, col); g.dot(x, y, r * .3, WHITE); g.dot(x, y, r * .15, col); }
    /** Bamboo in outline: two hollow joints with a knot between and a cap at each end. */
    private void rod(float x, float y, float l, int col, float tilt) {
        float h = l / 2, w = Math.min(3.4f, l * .13f); c.save(); c.translate(x, y); c.rotate(deg(tilt));
        for (int k = -1; k < 2; k += 2) { float top = k < 0 ? -h + 1.5f : 1; g.box(-w, top, 2 * w, h - 2.5f, 1.6f, WHITE, 0); g.box(-w, top, 2 * w, h - 2.5f, 1.6f, col, 1.9f); }
        for (float q : new float[]{-h + .8f, 0, h - .8f}) g.line("M" + (-w - 1.1f) + " " + q + "H" + (w + 1.1f), col, 2.7f);
        g.line("M0 " + (-h + 6) + "V-5M0 5V" + (h - 6), col, .8f); c.restore();
    }
    private void peacock() {
        for (int i = 0; i < 9; i++) {
            c.save(); c.translate(31, 58); c.rotate(deg(-1.25 + i * .3125)); g.line("M0 0V-30", GRN, 2.4f); g.oval(0, -34, 4.8, 8, GRN); g.oval(0, -35.5, 3, 4.4, 0xFFF3D27A);
            g.dot(0, -36, 1.9, i % 2 == 1 ? RED : NAVY); c.restore();
        }
        g.line("M27 66V74M34 66V74M23 75H29M31 75H37", GOLD, 2);
        g.fill("M24 34Q31 30 34 38Q35 46 41 52Q45 64 32 68Q19 68 20 55Q25 46 24 41Z", NAVY);
        g.fill("M29 52Q41 50 40 61Q31 65 29 52Z", 0xFF5D8FC4); g.fill("M24 35L16 39L25 40Z", GOLD); g.dot(27.5, 37, 1.7, WHITE);
        g.line("M29 33L26 26M30 33V25M31 33L34 26", RED, 1.6f); g.dot(26, 25.5, 1.5, RED); g.dot(30, 24.5, 1.5, RED); g.dot(34, 25.5, 1.5, RED);
    }
    /** The four flowers, then the four seasons. */
    private void plant(int i) {
        int purple = 0xFF7B4AA3, pink = 0xFFD9607A;
        switch (i) {
            case 0: g.line("M8 74Q26 60 30 40M27 56Q42 58 52 44", BARK, 4); petals(30, 28, 5, 11, 8, 9, RED, 0); g.dot(30, 28, 4.5, GOLD); petals(52, 40, 5, 6, 4.5f, 5, RED, 0); g.dot(52, 40, 2.6, GOLD); g.dot(14, 58, 4, RED); break;
            case 1: g.line("M30 74Q28 56 30 40", GRN, 3.5f); g.line("M30 74Q10 64 4 40M30 74Q50 64 56 40M30 74Q20 60 16 44", GRN, 4.5f); petals(30, 28, 3, 12, 6, 12, purple, 0); petals(30, 28, 3, 9, 7, 10, 0xFFA77CC9, Math.PI / 3); g.dot(30, 29, 4.5, GOLD); break;
            case 2: g.line("M30 74V50", GRN, 4); leaf(30, 72, -1.1, 22, GRN); leaf(30, 72, 1.1, 22, GRN); petals(30, 31, 14, 17, 3.9f, 9, GOLD, 0); petals(30, 31, 10, 8, 3.2f, 7, 0xFFF3BF4A, .2); g.dot(30, 31, 4.5, 0xFFB5650F); break;
            case 3: g.line("M20 74V54M20 49V30M20 25V8M40 74V60M40 55V38", GRN, 7); leaf(23, 51, .9, 24, GRN); leaf(23, 28, .6, 24, GRN); leaf(23, 28, 1.4, 26, GRN); leaf(43, 57, .9, 18, GRN); break;
            case 4: g.line("M4 66Q28 62 54 30M30 55Q30 42 22 34", BARK, 3.5f); for (float[] b : new float[][]{{21, 30}, {40, 40}, {53, 27}}) { petals(b[0], b[1], 5, 6.5f, 4.6f, 5.5f, pink, 0); g.dot(b[0], b[1], 2.6, GOLD); } leaf(14, 64, .3, 15, GRN); leaf(34, 54, 2.2, 16, GRN); break;
            case 5: g.line("M30 74V48", GRN, 3.5f); for (double a : new double[]{-1.15, 1.15, -.75, .75, -.35, .35, 0}) { double u = Math.abs(a); c.save(); c.translate(30, 52); c.rotate(deg(a)); g.fill("M0 0Q10-16 0-34Q-10-16 0 0Z", u > 1 || u < .1 ? pink : u > .5 ? 0xFFC33F5E : 0xFFE58AA0); c.restore(); } g.fill("M2 66Q30 56 58 66Q30 80 2 66Z", GRN); break;
            case 6: g.fill("M30 6L36 21L47 15L45 30L57 32L46 43L49 52L34 52L30 60L26 52L11 52L14 43L3 32L15 30L13 15L24 21Z", 0xFFCF5A1C); g.line("M30 74V20M30 48L45 35M30 48L15 35", 0xFF8C3009, 2.4f); break;
            default: g.line("M30 74V60", BARK, 6); g.fill("M30 4L44 24H37L50 42H42L56 62H4L18 42H10L23 24H16Z", GRN); g.line("M18 23Q30 29 42 23M13 41Q30 48 47 41M8 61Q30 68 52 61", 0xFF8FB9D8, 4);
        }
    }
    private void index(String t, int col) { if (corner) g.text(t, 8.5f, 14.5f, 15.5f, col); }
    private void paint(int f) {
        boolean m = corner;
        if (f < 18) {
            if (!m) c.translate(0, -5.5f);
            int n = f % 9 + 1; index("" + n, f < 9 ? NAVY : GRN);
            if (f == 0) { g.dot(31, 46, 24, GRN); g.dot(31, 46, 21, WHITE); petals(31, 46, 12, 16, 2.6f, 4.2f, NAVY, 0); g.dot(31, 46, 10.5, GRN); g.dot(31, 46, 8.5, WHITE); petals(31, 46, 6, 5, 2.2f, 3, RED, 0); g.dot(31, 46, 2, RED); }
            else if (f == 9) { c.translate(7.5f, 17); c.scale(.76f, .76f); peacock(); }
            else if (f < 9) for (float[] d : DOTS[n]) coin(d[0], d[1], COIN[n], color(d[2]));
            else for (float[] d : RODS[n]) rod(d[0], d[1], d.length > 3 ? 19 : ROD[n], color(d[2]), d.length > 3 ? d[3] : 0);
        } else if (f < 27) { index("" + (f - 17), NAVY); han("一二三四五六七八九".charAt(f - 18), m ? 35 : 30, m ? 21 : 19, m ? 29 : 33, NAVY); han('萬', 30, m ? 56 : 55, m ? 37 : 40, RED); }
        else if (f < 31) { index("ESWN".substring(f - 27, f - 26), RED); han("東南西北".charAt(f - 27), m ? 32 : 30, m ? 45 : 40, m ? 47 : 56, NAVY); }
        else if (f == 31) han('中', 30, 40, 60, RED);
        else if (f == 32) han('發', 30, 40, 56, GRN);
        else if (f == 33) { g.box(9, 11, 42, 58, 4, NAVY, 4); g.box(16, 18, 28, 44, 4, NAVY, 1.8f); }
        else { int i = f - 34; han("梅蘭菊竹春夏秋冬".charAt(i), i < 4 ? 46 : 14, 16, 22, i < 4 ? NAVY : RED); c.translate(9, 24); c.scale(.7f, .7f); plant(i); }
    }

    /** Clear space around the face in a tile's bitmap. */
    static int pad(float w) { return (int) Math.ceil(w * .2f); }

    private static Paint over(PorterDuff.Mode m) { Paint p = new Paint(); p.setXfermode(new PorterDuffXfermode(m)); return p; }
    private static void slab(Canvas c, Paint p, float from, float to, float step, float grow, float off, float W, float H, float r, int col) {
        p.setColor(col); for (float k = from; k >= to; k -= step) { float a = k - grow + off; c.drawRoundRect(a, a, a + W + 2 * grow, a + H + 2 * grow, r + grow, r + grow, p); }
    }
    private static final LinkedHashMap<Float, Bitmap> BLANKS = new LinkedHashMap<Float, Bitmap>() { @Override protected boolean removeEldestEntry(Map.Entry<Float, Bitmap> e) { return size() > 3; } };
    /** The tile without a picture. All 42 share it, so it is drawn once per size. */
    private static Bitmap blank(float w) { synchronized (BLANKS) { Bitmap b = BLANKS.get(w); if (b == null) BLANKS.put(w, b = drawBlank(w)); return b; } }
    /** Flat tones with hard edges and an ink line, no gradients or blur. w is the width of the face, whose height is 4/3 of it. */
    private static Bitmap drawBlank(float w) {
        float h = w * 4 / 3, d = w * DEPTH, o = Math.max(1.2f, w * .02f), W = w - o, H = h - o, r = W * .12f, step = Math.min(.5f, d / 20); int p = pad(w);
        int bw = (int) Math.ceil(w + d + 2 * p), bh = (int) Math.ceil(h + d + 2 * p);
        Bitmap out = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(out); Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        c.save(); c.translate(p + o / 2, p + o / 2);
        // hard cast shadow. Drawn solid, then thinned, so overlapping slices don't build up
        slab(c, q, d, 0, step, o, w * .05f, W, H, r, Pen.INK); c.drawColor(0x6B000000, PorterDuff.Mode.DST_IN);
        slab(c, q, d, 0, step, o, 0, W, H, r, Pen.INK);                      // ink silhouette
        slab(c, q, d, d * .62f, step, 0, 0, W, H, r, 0xFF2FAE57);            // green back
        slab(c, q, d * .62f - step, 0, step, 0, 0, W, H, r, 0xFFBBA77E);     // bone body, side tone
        // the wall facing down is one step darker, split from the right wall by a hard corner
        float x = W - r * .29f, y = H - r * .29f, e = 2 * d; Path under = new Path();
        under.moveTo(-p, H - r); under.lineTo(r * .29f, y); under.lineTo(x, y); under.lineTo(x + e, y + e); under.lineTo(-p, y + e); under.close();
        c.save(); c.clipPath(under); slab(c, q, d, d * .62f, step, 0, 0, W, H, r, 0xFF1A7D3C); slab(c, q, d * .62f - step, 0, step, 0, 0, W, H, r, 0xFF9C8860); c.restore();
        // face: one flat shade along the lower right, one flat light
        q.setColor(0xFFDCCBA2); c.drawRoundRect(0, 0, W, H, r, r, q);
        Path f = new Path(), light = new Path(); float b = W * .05f; f.addRoundRect(0, 0, W, H, r, r, Path.Direction.CW); light.addRoundRect(-b * 2, -b * 2, W - b, H - b, r, r, Path.Direction.CW);
        light.op(f, Path.Op.INTERSECT); q.setColor(BONE); c.drawPath(light, q); c.restore(); return out;
    }
    /** A finished tile. Safe on any thread; slow enough that it belongs off the main one. */
    static Bitmap tile(int face, float w, boolean corner) {
        float h = w * 4 / 3, o = Math.max(1.2f, w * .02f), W = w - o, H = h - o; int p = pad(w);
        Bitmap out = blank(w).copy(Bitmap.Config.ARGB_8888, true); Canvas c = new Canvas(out); int bw = out.getWidth(), bh = out.getHeight();
        // symbol, on a layer of its own
        Bitmap sym = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888); Canvas l = new Canvas(sym); float s = W / 60 * .92f;
        l.translate(p + o / 2 + W * .03f, p + o / 2 + (H - 80 * s) / 2); l.scale(s, s); new TileArt(l, corner).paint(face);
        c.drawBitmap(sym, 0, 0, null);
        // gently carved in: soft light on the lower right wall, a soft shadow under the upper left rim, each fading out in three steps. Nothing falls outside the cut, which would read as raised
        float cut = W * .026f; Bitmap m = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888); Canvas k = new Canvas(m);
        for (int i = 0; i < 6; i++) {
            boolean lit = i < 3; float off = (lit ? -cut * .6f : cut) * (3 - i % 3) / 3; Paint gone = over(PorterDuff.Mode.DST_OUT); gone.setFilterBitmap(true);
            m.eraseColor(0); k.drawBitmap(sym, 0, 0, null); k.drawBitmap(sym, off, off, gone); k.drawColor(lit ? 0x1AFFFFFF : 0x24060A1C, PorterDuff.Mode.SRC_IN); c.drawBitmap(m, 0, 0, null);
        }
        sym.recycle(); m.recycle(); return out;
    }
}
