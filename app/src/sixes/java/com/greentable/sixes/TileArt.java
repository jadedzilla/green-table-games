package com.greentable.sixes;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Path;
import com.greentable.app.Block;
import com.greentable.app.Pen;

/** The 36 tiles: six shapes in six colours, on dark tiles with a bone back. */
final class TileArt {
    static final float DEPTH = .1f;
    /** Red, yellow, green, blue, pink and white: far apart, also for most people who see colours differently. */
    static final int[] COLORS = {0xFFF2432F, 0xFFFFC928, 0xFF3FC463, 0xFF4299FF, 0xFFFF8CC6, 0xFFF8F3E6};
    private static final Block DARK = new Block(1, DEPTH, .14f, .5f, 0xFFE9DAB4, 0xFFBBA77E, 0xFF46535A, 0xFF333E44, 0xFF1C2327, 0xFF2B343A), BACK = new Block(1, DEPTH, .14f, .5f, 0xFF46535A, 0xFF333E44, 0xFFBBA77E, 0xFF9C8860, 0xFFDCCBA2, 0xFFF6EACB);

    /** Heart, moon, star, drop, bolt and ring, each about 72 across in a 100 square. */
    private static final Path[] SHAPES = new Path[5];
    static {
        SHAPES[0] = Pen.path("M50 86C22 65 13 51 13 37C13 24 22 16 33 16C41 16 47 20 50 27C53 20 59 16 67 16C78 16 87 24 87 37C87 51 78 65 50 86Z");
        Path moon = new Path(), bite = new Path(); moon.addCircle(48, 50, 37, Path.Direction.CW); bite.addCircle(65, 41, 29, Path.Direction.CW); moon.op(bite, Path.Op.DIFFERENCE); SHAPES[1] = moon;
        Path star = new Path(); for (int i = 0; i < 10; i++) { double a = Math.PI * i / 5, r = i % 2 == 0 ? 37 : 17; float x = (float) (50 + Math.sin(a) * r), y = (float) (53 - Math.cos(a) * r); if (i == 0) star.moveTo(x, y); else star.lineTo(x, y); } star.close(); SHAPES[2] = star;
        SHAPES[3] = Pen.path("M50 11C57 29 77 43 77 63C77 78 65 89 50 89C35 89 23 78 23 63C23 43 43 29 50 11Z");
        SHAPES[4] = Pen.path("M60 13L25 55H46L39 87L75 43H54Z");
    }
    static void shape(Pen g, int shape, int color) {
        if (shape == 5) { Path p = new Path(); p.addCircle(50, 50, 27.5f, Path.Direction.CW); g.line(p, color, 18); }
        else { g.fill(SHAPES[shape], color); if (shape == 2 || shape == 4) g.line(SHAPES[shape], color, 7); } // softer corners
    }
    /** A finished tile, or the back of one below 0. Slow enough that it belongs off the main thread. */
    static Bitmap tile(int tile, float w, boolean letters) {
        if (tile < 0) return BACK.copy(w);
        float W = w - Math.max(1.2f, w * .02f); int p = Block.pad(w); Bitmap out = DARK.copy(w), sym = Bitmap.createBitmap(out.getWidth(), out.getHeight(), Bitmap.Config.ARGB_8888); Canvas l = new Canvas(sym); Pen g = new Pen(l);
        // pure white is Pen's cut-out colour, so the white tiles use a warm white
        float s = W / 100; l.translate(p + W * (letters ? .06f : -.01f), p + W * (letters ? .06f : -.01f)); l.scale(s, s); l.save(); float k = letters ? .86f : .94f; l.translate(50, 50); l.scale(k, k); l.translate(-50, -50); shape(g, tile % 6, COLORS[tile / 6]); l.restore();
        if (letters) g.text("RYGBPW".substring(tile / 6, tile / 6 + 1), 9, 20, 25, COLORS[tile / 6]);
        Block.carve(new Canvas(out), sym, W * .026f); sym.recycle(); return out;
    }
}
