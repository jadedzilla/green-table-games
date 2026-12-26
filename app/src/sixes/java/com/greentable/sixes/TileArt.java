package com.greentable.sixes;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Path;

import com.greentable.app.Block;
import com.greentable.app.Pen;

/**
 * The 36 tiles: six plain shapes in six colors, carved into flat dark tiles. Face down they are
 * bone.
 */
final class TileArt {
    static final float DEPTH = .05f;

    /**
     * A rainbow: red, yellow, green, turquoise, blue and violet. No orange, which is hard to tell
     * from red and yellow on a small tile.
     */
    static final int[] COLORS = {
        0xFFF2382C, 0xFFFFD21F, 0xFF4CC23A, 0xFF35E0D8, 0xFF3478FF, 0xFFC47DFF
    };

    private static final Block
            DARK =
                    new Block(
                            1,
                            DEPTH,
                            .14f,
                            .5f,
                            0xFF46535A,
                            0xFF333E44,
                            0xFF46535A,
                            0xFF333E44,
                            0xFF1C2327,
                            0xFF2B343A),
            BACK =
                    new Block(
                            1,
                            DEPTH,
                            .14f,
                            .5f,
                            0xFFBBA77E,
                            0xFF9C8860,
                            0xFFBBA77E,
                            0xFF9C8860,
                            0xFFDCCBA2,
                            0xFFF6EACB);

    /**
     * Circle, square, five-pointed star, eight-pointed star, plus and diamond, in a 100 square.
     * Sized to look equally big.
     */
    private static final Path[] SHAPES = new Path[6];

    static {
        Path circle = new Path();
        circle.addCircle(50, 50, 38, Path.Direction.CW);
        SHAPES[0] = circle;
        SHAPES[1] = Pen.path("M15 15H85V85H15Z");
        SHAPES[2] = star(5, 44, 18.5, 54);
        SHAPES[3] =
                star(
                        8, 43, 28,
                        50); // the second has short, wide points, so the two stay easy to tell
                             // apart
        SHAPES[4] = Pen.path("M36 11H64V36H89V64H64V89H36V64H11V36H36Z");
        SHAPES[5] = Pen.path("M50 7L85 50L50 93L15 50Z");
    }

    private static Path star(int points, double out, double in, double y) {
        Path p = new Path();
        for (int i = 0; i < 2 * points; i++) {
            double a = Math.PI * i / points, r = i % 2 == 0 ? out : in;
            float px = (float) (50 + Math.sin(a) * r), py = (float) (y - Math.cos(a) * r);
            if (i == 0) p.moveTo(px, py);
            else p.lineTo(px, py);
        }
        p.close();
        return p;
    }

    static void shape(Pen g, int shape, int color) {
        g.fill(SHAPES[shape], color);
    }

    /**
     * A finished tile, or the back of one below 0. Slow enough that it belongs off the main thread.
     */
    static Bitmap tile(int tile, float w, boolean letters) {
        if (tile < 0) return BACK.copy(w);
        float o = Math.max(1.2f, w * .02f), s = (w - o) / 100;
        Bitmap out = DARK.copy(w),
                sym = Bitmap.createBitmap(out.getWidth(), out.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(sym);
        Pen g = new Pen(c);
        c.translate(Block.pad(w) + o / 2, Block.pad(w) + o / 2);
        c.scale(s, s);
        c.translate(-1.5f, -1.5f);
        c.save();
        float k = letters ? .76f : .87f, at = letters ? 60 : 50;
        c.translate(at, at);
        c.scale(k, k);
        c.translate(-50, -50);
        shape(g, tile % 6, COLORS[tile / 6]);
        c.restore();
        if (letters)
            g.text("RYGTBV".substring(tile / 6, tile / 6 + 1), 14, 25, 26, COLORS[tile / 6]);
        Block.carve(new Canvas(out), sym, w * .022f);
        sym.recycle();
        return out;
    }
}
