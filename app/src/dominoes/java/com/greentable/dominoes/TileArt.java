package com.greentable.dominoes;

import android.graphics.Bitmap;
import android.graphics.Canvas;

import com.greentable.app.Block;
import com.greentable.app.Pen;

/** Bone dominoes, upright or lying down. */
final class TileArt {
    static final float DEPTH = .1f; // as a share of the short side
    private static final Block
            UP =
                    new Block(
                            2,
                            DEPTH,
                            .16f,
                            .5f,
                            0xFF39444A,
                            0xFF283136,
                            0xFFBBA77E,
                            0xFF9C8860,
                            0xFFDCCBA2,
                            0xFFF8EED4),
            FLAT =
                    new Block(
                            .5f,
                            DEPTH / 2,
                            .08f,
                            .5f,
                            0xFF39444A,
                            0xFF283136,
                            0xFFBBA77E,
                            0xFF9C8860,
                            0xFFDCCBA2,
                            0xFFF8EED4),
            BACK =
                    new Block(
                            2,
                            DEPTH,
                            .16f,
                            .5f,
                            0xFFBBA77E,
                            0xFF9C8860,
                            0xFF39444A,
                            0xFF283136,
                            0xFF1C2327,
                            0xFF2B343A);
    private static final int[] COLORS = {
        0, 0xFFD3221F, 0xFF14803C, 0xFF1F5FC4, 0xFF7A35B8, 0xFFCF6408, 0xFF16202B
    };
    private static final int[][] SPOTS = {
        {},
        {0, 0},
        {-1, -1, 1, 1},
        {-1, -1, 0, 0, 1, 1},
        {-1, -1, 1, 1, 1, -1, -1, 1},
        {-1, -1, 1, 1, 1, -1, -1, 1, 0, 0},
        {-1, -1, 1, 1, 1, -1, -1, 1, -1, 0, 1, 0}
    };

    /** unit is the short side. first is on top, or on the left when lying down. */
    static Bitmap tile(int first, int second, boolean up, float unit, boolean color) {
        Bitmap b = up ? UP.copy(unit) : FLAT.copy(unit * 2);
        Canvas c = new Canvas(b);
        Pen g = new Pen(c);
        int pad = Block.pad(up ? unit : unit * 2);
        float o = Math.max(1.2f, unit * .02f), k = (unit - o) / 100;
        c.translate(pad + o / 2, pad + o / 2);
        c.scale(k, k);
        float d = -2.5f;
        for (int h = 0; h < 2; h++) {
            int n = h == 0 ? first : second;
            float x = 50 + d + (up ? 0 : h * 101), y = 50 + d + (up ? h * 101 : 0);
            int[] s = SPOTS[n];
            for (int i = 0; i < s.length; i += 2)
                g.dot(
                        x + (up ? s[i] : -s[i + 1]) * 25,
                        y + (up ? s[i + 1] : s[i]) * 25,
                        9.8,
                        color ? COLORS[n] : COLORS[6]);
        }
        g.line(up ? "M14 98.5H81" : "M98.5 14V81", 0xFFB39E72, 4);
        return b;
    }

    static Bitmap back(float unit) {
        return BACK.copy(unit);
    }

    static Bitmap upright(int tile, float unit, boolean color) {
        return tile(Rules.HIGH[tile], Rules.LOW[tile], true, unit, color);
    }
}
