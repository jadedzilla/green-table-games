package com.greentable.mahjong;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Path;

import com.greentable.app.Block;
import com.greentable.app.Pen;

/** The 42 tile pictures and the cel-shaded tile around them. */
final class TileArt {
    static final float DEPTH = .15f;
    private static final int NAVY = 0xFF122C8C,
            RED = 0xFFBE1313,
            GRN = 0xFF086B2E,
            GOLD = 0xFFD08310,
            WHITE = 0xFFFFFFFF,
            BONE = 0xFFF6EACB,
            BARK = 0xFF54301A,
            BLUE = 0xFF1450C4,
            VIOLET = 0xFF6A2BA3,
            ORANGE = 0xFFCC5A08,
            TEAL = 0xFF00808A,
            ROSE = 0xFFC41C78,
            BROWN = 0xFF74401A,
            BLACK = 0xFF20242C;

    /**
     * Every number and every wind has a color of its own, so that they can be told apart without
     * reading them.
     */
    private static final int[] NUMBER = {RED, GRN, BLUE, VIOLET, ORANGE, TEAL, ROSE, BROWN, BLACK},
            WIND = {BLUE, RED, 0xFFC87C06, BLACK};

    // Traditional arrangements on a 60x80 face, colored so that no two are alike: x, y, color, then
    // for some rods a tilt
    private static final float[][][] DOTS = {
        null,
        null,
        {{30, 30, 2}, {30, 60, 0}},
        {{15, 28, 0}, {30, 46, 1}, {45, 64, 2}},
        {{16, 31, 1}, {44, 31, 1}, {16, 62, 1}, {44, 62, 1}},
        {{14, 29, 0}, {46, 29, 2}, {30, 46, 1}, {14, 63, 2}, {46, 63, 0}},
        {{18, 24, 2}, {42, 24, 2}, {18, 46, 2}, {42, 46, 2}, {18, 68, 2}, {42, 68, 2}},
        {{13, 18, 0}, {30, 25, 0}, {47, 32, 0}, {18, 51, 1}, {42, 51, 1}, {18, 69, 1}, {42, 69, 1}},
        {
            {19, 21, 0},
            {41, 21, 0},
            {19, 38, 0},
            {41, 38, 0},
            {19, 55, 0},
            {41, 55, 0},
            {19, 72, 0},
            {41, 72, 0}
        },
        {
            {11, 27, 2},
            {30, 27, 2},
            {49, 27, 2},
            {11, 47, 1},
            {30, 47, 1},
            {49, 47, 1},
            {11, 67, 0},
            {30, 67, 0},
            {49, 67, 0}
        }
    };
    private static final float[][][] RODS = {
        null,
        null,
        {{30, 30, 2}, {30, 62, 2}},
        {{30, 30, 1}, {17, 62, 2}, {43, 62, 2}},
        {{17, 30, 0}, {43, 30, 0}, {17, 62, 1}, {43, 62, 1}},
        {{12, 30, 2}, {48, 30, 2}, {30, 46, 1}, {12, 62, 2}, {48, 62, 2}},
        {{13, 30, 2}, {30, 30, 2}, {47, 30, 2}, {13, 62, 0}, {30, 62, 0}, {47, 62, 0}},
        {{30, 21, 1}, {13, 45, 2}, {30, 45, 2}, {47, 45, 2}, {13, 69, 2}, {30, 69, 2}, {47, 69, 2}},
        {
            {10, 31, 2},
            {22.5f, 30, 2, -.42f},
            {37.5f, 30, 2, .42f},
            {50, 31, 2},
            {10, 61, 2},
            {22.5f, 62, 2, .42f},
            {37.5f, 62, 2, -.42f},
            {50, 61, 2}
        },
        {
            {13, 23, 0},
            {30, 23, 1},
            {47, 23, 2},
            {13, 46, 0},
            {30, 46, 1},
            {47, 46, 2},
            {13, 69, 0},
            {30, 69, 1},
            {47, 69, 2}
        }
    };
    private static final float[] COIN = {0, 0, 14.2f, 11.3f, 13, 11, 9.5f, 8.4f, 7.8f, 8.7f},
            ROD = {0, 0, 27.5f, 27.5f, 27.5f, 27.5f, 27.5f, 20.5f, 26.5f, 20.2f};

    private static int color(float k) {
        return k == 0 ? NAVY : k == 1 ? RED : GRN;
    }

    private final Pen g;
    private final Canvas c;
    private final boolean corner;

    private TileArt(Canvas c, boolean corner) {
        this.c = c;
        this.corner = corner;
        g = new Pen(c);
    }

    private static float deg(double rad) {
        return (float) Math.toDegrees(rad);
    }

    /**
     * A character, wider than written and with its strokes thickened by bold, so that it reads from
     * further away.
     */
    private void han(char ch, float x, float y, float size, float bold, int col) {
        c.save();
        c.translate(x, y);
        c.scale(size * 1.14f / 1000, size / 1000);
        Path p = Pen.outline(String.valueOf(ch));
        g.fill(p, col);
        g.line(p, col, bold);
        c.restore();
    }

    private void petals(float x, float y, int n, float r, float w, float l, int col, double turn) {
        for (int i = 0; i < n; i++) {
            c.save();
            c.translate(x, y);
            c.rotate(deg(turn + i * 2 * Math.PI / n));
            g.oval(0, -r, w, l, col);
            c.restore();
        }
    }

    private void leaf(float x, float y, double a, float l, int col) {
        c.save();
        c.translate(x, y);
        c.rotate(deg(a));
        float w = l * .28f;
        Path p = new Path();
        p.quadTo(w, -l * .5f, 0, -l);
        p.quadTo(-w, -l * .5f, 0, 0);
        p.close();
        g.fill(p, col);
        c.restore();
    }

    private void coin(float x, float y, float r, int col) {
        g.dot(x, y, r, col);
        g.dot(x, y, r * .66, WHITE);
        g.dot(x, y, r * .44, col);
    }

    /** Solid bamboo: two joints with a knot between and a cap at each end. */
    private void rod(float x, float y, float l, int col, float tilt, float w) {
        float h = l / 2;
        c.save();
        c.translate(x, y);
        c.rotate(deg(tilt));
        g.box(-w, -h + 1, 2 * w, l - 2, 1.5f, col, 0);
        for (int k = -1; k < 2; k += 2)
            g.line("M" + (-w - 1) + " " + k * 2.5f + "H" + (w + 1), WHITE, 1.3f);
        for (float q : new float[] {-h + 1.6f, 0, h - 1.6f})
            g.line("M" + (-w + .2f) + " " + q + "H" + (w - .2f), col, 3.2f);
        c.restore();
    }

    private void peacock() {
        for (int i = 0; i < 9; i++) {
            c.save();
            c.translate(31, 58);
            c.rotate(deg(-1.25 + i * .3125));
            g.line("M0 0V-30", GRN, 2.4f);
            g.oval(0, -34, 4.8, 8, GRN);
            g.oval(0, -35.5, 3, 4.4, 0xFFF3D27A);
            g.dot(0, -36, 1.9, i % 2 == 1 ? RED : NAVY);
            c.restore();
        }
        g.line("M27 66V74M34 66V74M23 75H29M31 75H37", GOLD, 2);
        g.fill("M24 34Q31 30 34 38Q35 46 41 52Q45 64 32 68Q19 68 20 55Q25 46 24 41Z", NAVY);
        g.fill("M29 52Q41 50 40 61Q31 65 29 52Z", 0xFF5D8FC4);
        g.fill("M24 35L16 39L25 40Z", GOLD);
        g.dot(27.5, 37, 1.7, WHITE);
        g.line("M29 33L26 26M30 33V25M31 33L34 26", RED, 1.6f);
        g.dot(26, 25.5, 1.5, RED);
        g.dot(30, 24.5, 1.5, RED);
        g.dot(34, 25.5, 1.5, RED);
    }

    /** The four flowers, then the four seasons. */
    private void plant(int i) {
        int purple = 0xFF56267F, pink = 0xFFBE2F58;
        switch (i) {
            case 0:
                petals(30, 41, 5, 17, 14, 15, RED, 0);
                for (int k = 0; k < 5; k++) {
                    c.save();
                    c.translate(30, 41);
                    c.rotate(k * 72);
                    g.line("M0 -8V-17", GOLD, 2.4f);
                    g.dot(0, -18, 2.4, GOLD);
                    c.restore();
                }
                g.dot(30, 41, 6.5, GOLD);
                break;
            case 1:
                g.line("M30 74Q28 56 30 40", GRN, 3.5f);
                g.line("M30 74Q10 64 4 40M30 74Q50 64 56 40M30 74Q20 60 16 44", GRN, 4.5f);
                petals(30, 28, 3, 12, 6, 12, purple, 0);
                petals(30, 28, 3, 9, 7, 10, 0xFF8450B0, Math.PI / 3);
                g.dot(30, 29, 4.5, GOLD);
                break;
            case 2:
                g.line("M30 74V50", GRN, 4);
                leaf(30, 72, -1.1, 22, GRN);
                leaf(30, 72, 1.1, 22, GRN);
                petals(30, 31, 14, 17, 3.9f, 9, GOLD, 0);
                petals(30, 31, 10, 8, 3.2f, 7, 0xFFF3BF4A, .2);
                g.dot(30, 31, 4.5, 0xFF7E3F05);
                break;
            case 3:
                g.line("M20 74V54M20 49V30M20 25V8M40 74V60M40 55V38", GRN, 7);
                leaf(23, 51, .9, 24, GRN);
                leaf(23, 28, .6, 24, GRN);
                leaf(23, 28, 1.4, 26, GRN);
                leaf(43, 57, .9, 18, GRN);
                break;
            case 4:
                g.line("M4 66Q28 62 54 30M30 55Q30 42 22 34", BARK, 3.5f);
                for (float[] b : new float[][] {{21, 30}, {40, 40}, {53, 27}}) {
                    petals(b[0], b[1], 5, 6.5f, 5, 5.8f, 0xFFEC86AC, 0);
                    g.dot(b[0], b[1], 2.8, 0xFFA01E50);
                }
                leaf(14, 64, .3, 15, GRN);
                leaf(34, 54, 2.2, 16, GRN);
                break;
            case 5:
                g.line("M30 74V48", GRN, 3.5f);
                for (double a : new double[] {-1.15, 1.15, -.75, .75, -.35, .35, 0}) {
                    double u = Math.abs(a);
                    c.save();
                    c.translate(30, 52);
                    c.rotate(deg(a));
                    g.fill(
                            "M0 0Q10-16 0-34Q-10-16 0 0Z",
                            u > 1 || u < .1 ? pink : u > .5 ? 0xFF961C42 : 0xFFD9577B);
                    c.restore();
                }
                g.fill("M2 66Q30 56 58 66Q30 80 2 66Z", GRN);
                break;
            case 6:
                g.fill(
                        "M30 6L36 21L47 15L45 30L57 32L46 43L49 52L34 52L30 60L26 52L11 52L14 43L3"
                            + " 32L15 30L13 15L24 21Z",
                        0xFFB84410);
                g.line("M30 74V20M30 48L45 35M30 48L15 35", 0xFF611C02, 2.8f);
                break;
            default:
                g.line("M30 74V60", BARK, 6);
                g.fill("M30 4L44 24H37L50 42H42L56 62H4L18 42H10L23 24H16Z", GRN);
                g.line("M18 23Q30 29 42 23M13 41Q30 48 47 41M8 61Q30 68 52 61", 0xFF8FB9D8, 4);
        }
    }

    private void index(String t, int col) {
        if (corner) g.text(t, 8.5f, 15, 17.5f, col);
    }

    private void paint(int f) {
        boolean m = corner;
        if (f < 18) {
            if (!m) c.translate(0, -5.5f);
            int n = f % 9 + 1;
            index("" + n, f < 9 ? NAVY : GRN);
            if (m && f != 0 && f != 9) {
                c.translate(4.5f, 9);
                c.scale(.89f, .89f);
            } // room for the number
            if (f == 0) {
                g.dot(31, 46, 25.5, GRN);
                g.dot(31, 46, 20, WHITE);
                petals(31, 46, 10, 15.8f, 3.4f, 4.4f, NAVY, 0);
                g.dot(31, 46, 10.5, RED);
                g.dot(31, 46, 6.4, WHITE);
                g.dot(31, 46, 4, RED);
            } else if (f == 9) {
                c.translate(7.5f, 17);
                c.scale(.76f, .76f);
                peacock();
            } else if (f < 9) for (float[] d : DOTS[n]) coin(d[0], d[1], COIN[n], color(d[2]));
            else
                for (float[] d : RODS[n])
                    rod(
                            d[0],
                            d[1],
                            d.length > 3 ? 21 : ROD[n],
                            color(d[2]),
                            d.length > 3 ? d[3] : 0,
                            n == 8 ? 3.7f : n < 6 ? 5.8f : 5.2f);
        } else if (f < 27) {
            int col = NUMBER[f - 18];
            index("" + (f - 17), col);
            han("一二三四五六七八九".charAt(f - 18), m ? 34 : 30, m ? 32 : 26, m ? 42 : 50, 52, col);
            han('萬', m ? 34 : 30, 66, 24, 20, col);
        } else if (f < 31) { // a wind is cut out of a solid plaque
            int col = WIND[f - 27];
            index("ESWN".substring(f - 27, f - 26), col);
            if (m) {
                c.translate(9, 17);
                c.scale(.79f, .79f);
            }
            g.box(5, 7, 50, 66, 7, col, 0);
            han("東南西北".charAt(f - 27), 30, 40, 42, 34, WHITE);
        } else if (f == 31) han('中', 30, 40, 54, 50, RED);
        else if (f == 32) han('發', 30, 40, 53, 26, GRN);
        else if (f == 33) {
            g.box(8.5f, 10.5f, 43, 59, 4, NAVY, 7);
            g.box(19, 21, 22, 38, 2, NAVY, 3.4f);
        } else {
            int i = f - 34;
            han("梅蘭菊竹春夏秋冬".charAt(i), i < 4 ? 45.5f : 14.5f, 14.5f, 24, 32, i < 4 ? NAVY : RED);
            c.translate(7.5f, 22.5f);
            c.scale(.75f, .75f);
            plant(i);
        }
    }

    /** Clear space around the face in a tile's bitmap. */
    static int pad(float w) {
        return Block.pad(w);
    }

    /** The tile without a picture: bone, with a green back. */
    private static final Block BLANK =
            new Block(
                    4 / 3f,
                    DEPTH,
                    .12f,
                    .62f,
                    0xFF2FAE57,
                    0xFF1A7D3C,
                    0xFFBBA77E,
                    0xFF9C8860,
                    0xFFDCCBA2,
                    BONE);

    /** A finished tile. Safe on any thread; slow enough that it belongs off the main one. */
    static Bitmap tile(int face, float w, boolean corner) {
        float h = w * 4 / 3, o = Math.max(1.2f, w * .02f), W = w - o, H = h - o;
        int p = pad(w);
        Bitmap out = BLANK.copy(w);
        Canvas c = new Canvas(out);
        int bw = out.getWidth(), bh = out.getHeight();
        // symbol, on a layer of its own
        Bitmap sym = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Canvas l = new Canvas(sym);
        float s = W / 60 * .85f;
        l.translate(p + o / 2 + W * .49f - 30 * s, p + o / 2 + (H - 80 * s) / 2);
        l.scale(s, s);
        new TileArt(l, corner).paint(face);
        Block.carve(c, sym, W * .016f);
        sym.recycle();
        return out;
    }
}
