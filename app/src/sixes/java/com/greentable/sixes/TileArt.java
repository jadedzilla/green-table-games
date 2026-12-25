package com.greentable.sixes;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Path;
import com.greentable.app.Block;
import com.greentable.app.Pen;

/** The 36 tiles: six plain shapes in six colours, on flat dark tiles. Face down they are bone. */
final class TileArt {
    static final float DEPTH = .05f;
    /** Red, yellow, green, blue, pink and white: far apart, also for most people who see colours differently. */
    static final int[] COLORS = {0xFFF2432F, 0xFFFFC928, 0xFF3FC463, 0xFF4299FF, 0xFFFF8CC6, 0xFFF8F3E6};
    private static final Block DARK = new Block(1, DEPTH, .14f, .5f, 0xFF46535A, 0xFF333E44, 0xFF46535A, 0xFF333E44, 0xFF1C2327, 0xFF2B343A), BACK = new Block(1, DEPTH, .14f, .5f, 0xFFBBA77E, 0xFF9C8860, 0xFFBBA77E, 0xFF9C8860, 0xFFDCCBA2, 0xFFF6EACB);

    /** Circle, square, five-pointed star, eight-pointed star, plus and diamond, in a 100 square. Sized to look equally big. */
    private static final Path[] SHAPES = new Path[6];
    static {
        Path circle = new Path(); circle.addCircle(50, 50, 32, Path.Direction.CW); SHAPES[0] = circle;
        SHAPES[1] = Pen.path("M23 23H77V77H23Z");
        SHAPES[2] = star(5, 37, 17, 53); SHAPES[3] = star(8, 36, 23.5, 50); // the second has short, wide points, so the two stay easy to tell apart
        SHAPES[4] = Pen.path("M39 18H61V39H82V61H61V82H39V61H18V39H39Z");
        SHAPES[5] = Pen.path("M50 13L79 50L50 87L21 50Z");
    }
    private static Path star(int points, double out, double in, double y) {
        Path p = new Path(); for (int i = 0; i < 2 * points; i++) { double a = Math.PI * i / points, r = i % 2 == 0 ? out : in; float px = (float) (50 + Math.sin(a) * r), py = (float) (y - Math.cos(a) * r); if (i == 0) p.moveTo(px, py); else p.lineTo(px, py); } p.close(); return p;
    }
    static void shape(Pen g, int shape, int color) { g.fill(SHAPES[shape], color); g.line(SHAPES[shape], color, 7); } // the line softens the corners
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
