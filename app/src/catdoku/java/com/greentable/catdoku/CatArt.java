package com.greentable.catdoku;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Path;

import com.greentable.app.Block;
import com.greentable.app.Pen;

/** The cats, and tiles in the board's colors with a cat on each. */
final class CatArt {
    /** Each color of a board: its face, its shade, and a side and lower side for a tile. */
    static final int[][] COLORS = {
        {0xFFF28B7E, 0xFFD96A5E, 0xFFB04A40, 0xFF8A342C},
        {0xFFF8BE5C, 0xFFDC9C35, 0xFFB07818, 0xFF8A5B0C},
        {0xFFF9EC86, 0xFFDDCB55, 0xFFAF9D2C, 0xFF877817},
        {0xFFA9D66B, 0xFF88B848, 0xFF64902A, 0xFF4B7019},
        {0xFF52B58A, 0xFF37966D, 0xFF22724F, 0xFF155639},
        {0xFF86DCE0, 0xFF58BFC6, 0xFF2F9AA3, 0xFF1F7780},
        {0xFF6FA2EE, 0xFF4E82D2, 0xFF3360A6, 0xFF214680},
        {0xFFAB93EA, 0xFF8A70CF, 0xFF654CA6, 0xFF4B3582},
        {0xFFF3A0CB, 0xFFD977AC, 0xFFB8447C, 0xFF8F2D5E},
        {0xFFD9C3A0, 0xFFBBA27A, 0xFF917950, 0xFF6F5A37}
    };

    /** Fur, shade and stripes. */
    private static final int[][] FUR = {
        {0xFFF9A548, 0xFFD97A22, 0xFFC4641A},
        {0xFFA9B5BD, 0xFF85929B, 0xFF6E7B84},
        {0xFFFFF6E4, 0xFFE0CFAE, 0xFFE6D3AE},
        {0xFF434D53, 0xFF2A3237, 0xFF333C41},
        {0xFFA9764C, 0xFF845634, 0xFF6C4326}
    };

    static final int KINDS = 10;
    private static final Block[] TILES = new Block[KINDS];

    static {
        for (int i = 0; i < KINDS; i++) {
            int[] c = COLORS[i];
            TILES[i] = new Block(1, .1f, .14f, .5f, c[2], c[3], c[2], c[3], c[1], c[0]);
        }
    }

    /** The cat that goes with a color: never one that is hard to see on it. */
    private static int[] fur(int color) {
        return FUR[new int[] {2, 1, 3, 0, 2, 0, 0, 4, 1, 3}[color]];
    }

    /** A cat for this color in the middle of a square picture. */
    static Bitmap cat(int color, float w) {
        Bitmap b =
                Bitmap.createBitmap(
                        (int) Math.ceil(w), (int) Math.ceil(w), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.translate(w / 2, w / 2 + w * .03f);
        c.scale(w / 100, w / 100);
        draw(c, color);
        return b;
    }

    static Bitmap tile(int color, float w) {
        Bitmap b = TILES[color].copy(w);
        Canvas c = new Canvas(b);
        int pad = Block.pad(w);
        c.translate(pad + w * .48f, pad + w * .5f);
        c.scale(w / 108, w / 108);
        draw(c, color);
        return b;
    }

    private static void draw(Canvas c, int color) {
        int[] f = fur(color);
        boolean dark = f == FUR[3];
        Pen g = new Pen(c);
        Path head = Pen.outline("cat-head");
        c.save();
        c.translate(3.5f, 3.5f);
        for (int i = 0; i < 8; i++) g.line(head, 0x0E10231D, 1 + i * 2);
        g.fill(head, 0x5010231D);
        c.restore();
        g.line(Pen.outline("cat-whiskers"), Pen.INK, 2.6f);
        g.line(head, Pen.INK, 6);
        g.fill(head, f[1]);
        c.save();
        c.clipPath(head);
        c.translate(-3, -3);
        g.fill(head, f[0]);
        c.restore();
        c.save();
        c.clipPath(head);
        g.line(Pen.outline("cat-stripes"), f[2], 4);
        c.restore();
        g.fill(Pen.outline("cat-ears"), 0xFFF7A9B0);
        for (int s = -1; s < 2; s += 2) {
            if (dark) g.dot(s * 15, 0, 7.4, 0xFFFFD84D);
            g.oval(s * 15, 0, dark ? 3.2 : 5.6, dark ? 6 : 6.6, Pen.INK);
            g.dot(s * 15 - 1.8, -2.4, dark ? 1.4 : 2, 0xFFFFFFFE);
        }
        g.fill(Pen.outline("cat-nose"), dark ? 0xFFF08BA6 : 0xFFD03F68);
        g.line(Pen.outline("cat-mouth"), dark ? 0xFFC9D2D6 : Pen.INK, 2.8f);
    }
}
