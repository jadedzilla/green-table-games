package com.greentable.buttons;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import com.greentable.app.Block;
import com.greentable.app.Pen;

/** Pictures of the sewing buttons, the tools, the yarn and the quilt's patches. */
final class ButtonArt {
    private ButtonArt() {}

    /** Face, shade, side and lower side. Every kind has a color and a shape of its own. */
    private static final int[][] COLORS = {
        {0xFFE4503C, 0xFFBF3325, 0xFF8E2015, 0xFF6B150D},
        {0xFF3F82DE, 0xFF2A63B6, 0xFF1B4685, 0xFF123263},
        {0xFF43B35C, 0xFF2C9045, 0xFF1C6A30, 0xFF124C21},
        {0xFFFFCE35, 0xFFE0A416, 0xFFAB7808, 0xFF805804},
        {0xFFA772E0, 0xFF8450BE, 0xFF5E3592, 0xFF44246D},
        {0xFFFFF9EC, 0xFFDCCFB4, 0xFFA8987A, 0xFF7E7058},
        {0xFFF3DFA8, 0xFFD3B56A, 0xFF9A7B37, 0xFF705722}, // the tin lid the tools lie on
        {0xFF8DA3AF, 0xFF6C828F, 0xFF4B5E6A, 0xFF35444E} // yarn
    };

    private static final Path[] SHAPES = new Path[Rules.KINDS + 1];

    static {
        SHAPES[0] = circle(0, 0, 45);
        SHAPES[1] = polygon(4, 57, 57, 45, 18);
        SHAPES[2] = polygon(3, 60, 60, 0, 22);
        SHAPES[2].offset(0, 9);
        SHAPES[3] = polygon(10, 54, 35, 0, 9);
        SHAPES[3].offset(0, 2);
        SHAPES[4] = circle(0, 0, 26);
        for (int i = 0; i < 6; i++)
            SHAPES[4].op(
                    circle(
                            (float) Math.sin(i * Math.PI / 3) * 28,
                            (float) -Math.cos(i * Math.PI / 3) * 28,
                            19),
                    Path.Op.UNION);
        SHAPES[5] = polygon(6, 50, 50, 30, 10);
        SHAPES[6] = circle(0, 0, 47);
    }

    private static Path circle(float x, float y, float r) {
        Path p = new Path();
        p.addCircle(x, y, r, Path.Direction.CW);
        return p;
    }

    /** Corners take turns at two distances from the middle; r is how round they are. */
    private static Path polygon(int n, float far, float near, float turn, float r) {
        float[][] q = new float[n][];
        for (int i = 0; i < n; i++) {
            double a = 2 * Math.PI * i / n + Math.toRadians(turn);
            float d = i % 2 == 0 ? far : near;
            q[i] = new float[] {(float) Math.sin(a) * d, (float) -Math.cos(a) * d};
        }
        Path p = new Path();
        for (int i = 0; i < n; i++) {
            float[] a = toward(q[i], q[(i + n - 1) % n], r), b = toward(q[i], q[(i + 1) % n], r);
            if (i == 0) p.moveTo(a[0], a[1]);
            else p.lineTo(a[0], a[1]);
            p.quadTo(q[i][0], q[i][1], b[0], b[1]);
        }
        p.close();
        return p;
    }

    private static float[] toward(float[] a, float[] b, float r) {
        float k = r / (float) Math.hypot(b[0] - a[0], b[1] - a[1]);
        return new float[] {a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k};
    }

    /** A piece as Block draws a tile: its face is w wide, with Block.pad(w) around it. */
    static Bitmap piece(int kind, float w) {
        int pad = Block.pad(w), size = (int) Math.ceil(w + 2 * pad);
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.translate(pad + w * .48f, pad + w * .48f);
        c.scale(w / 100, w / 100);
        Pen g = new Pen(c);
        boolean tool = Rules.Board.tool(kind);
        Path shape = kind == Rules.YARN ? SHAPES[0] : SHAPES[Math.min(kind, Rules.KINDS)];
        int[] col = COLORS[kind == Rules.YARN ? 7 : Math.min(kind, Rules.KINDS)];
        solid(c, g, shape, col);
        if (kind == Rules.YARN) yarn(c, g, shape);
        else if (tool) {
            g.line(circle(0, 0, 38), 0x59FFFFFF, 2.5f);
            g.line(circle(0, 0, 40), col[1], 2.5f);
            if (kind == Rules.SCISSORS) scissors(g);
            else if (kind == Rules.PINS) pincushion(g);
            else magnet(g);
        } else holes(c, g, shape, kind, col);
        return b;
    }

    /** The shape with its thickness, on a soft shadow. */
    private static void solid(Canvas c, Pen g, Path shape, int[] col) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0x80081812);
        p.setMaskFilter(new BlurMaskFilter(7, BlurMaskFilter.Blur.NORMAL));
        c.save();
        c.translate(10, 10);
        c.drawPath(shape, p);
        c.restore();
        for (int layer = 0; layer < 2; layer++)
            for (float d = 8; d >= 0; d -= .5f) {
                c.save();
                c.translate(d, d);
                if (layer == 0) g.line(shape, Pen.INK, 5);
                g.fill(shape, layer == 0 ? Pen.INK : d > 4 ? col[3] : col[2]);
                c.restore();
            }
        g.fill(shape, col[1]);
        c.save();
        c.clipPath(shape);
        c.translate(-3, -3);
        g.fill(shape, col[0]);
        c.restore();
    }

    /** The dent in the middle of a button and the holes for the thread. */
    private static void holes(Canvas c, Pen g, Path shape, int kind, int[] col) {
        c.save();
        float k = kind == 3 || kind == 2 ? .62f : .7f, y = kind == 2 ? 3 : 0;
        c.translate(0, y);
        c.scale(k, k);
        c.translate(2.5f, 2.5f);
        g.line(shape, 0x8CFFFFFF, 4);
        c.translate(-2.5f, -2.5f);
        g.line(shape, col[1], 4.5f);
        c.restore();
        float[][] at =
                kind == 2
                        ? new float[][] {{0, -7}, {-10, 11}, {10, 11}}
                        : kind == 3 || kind == 5
                                ? new float[][] {{-10, 2}, {10, 2}}
                                : new float[][] {{-10, -10}, {10, -10}, {-10, 10}, {10, 10}};
        for (float[] q : at) {
            g.dot(q[0] + 1.3, q[1] + 1.3, 6.4, 0x99FFFFFF);
            g.dot(q[0], q[1], 6.2, Pen.INK);
        }
    }

    private static void yarn(Canvas c, Pen g, Path shape) {
        c.save();
        c.clipPath(shape);
        for (int i = -3; i < 4; i++) {
            Path a = new Path();
            a.addArc(new RectF(-70 + i * 13, -60, 20 + i * 13, 60), -75, 150);
            g.line(a, 0xFF566A76, 3);
        }
        c.clipPath(circle(12, 24, 36));
        g.fill(circle(12, 24, 36), COLORS[7][0]);
        for (int i = -3; i < 4; i++) {
            Path a = new Path();
            a.moveTo(-40, 26 + i * 11);
            a.quadTo(12, -4 + i * 11, 60, 22 + i * 11);
            g.line(a, 0xFF566A76, 3);
        }
        c.restore();
    }

    private static void inked(Pen g, Path p, int color) {
        g.line(p, Pen.INK, 5);
        g.fill(p, color);
    }

    private static void scissors(Pen g) {
        for (int s = -1; s < 2; s += 2) {
            Path loop = circle(s * 14, 20, 9);
            g.line(loop, Pen.INK, 11);
            g.line(loop, 0xFFE4503C, 6.5f);
            Path blade = new Path();
            blade.moveTo(s * 9, 14);
            blade.lineTo(s * -15, -31);
            blade.lineTo(s * -4, -26);
            blade.lineTo(s * 14, 10);
            blade.close();
            inked(g, blade, 0xFFD9E3E8);
        }
        g.dot(0, -2, 3.4, Pen.INK);
    }

    private static void pincushion(Pen g) {
        int[] heads = {0xFF3F82DE, 0xFFFFCE35, 0xFFA772E0};
        for (int i = -1; i < 2; i++) {
            Path pin = new Path();
            pin.moveTo(i * 9, 0);
            pin.lineTo(i * 19, -23 - (i == 0 ? 5 : 0));
            g.line(pin, Pen.INK, 4);
            g.dot(i * 19, -24 - (i == 0 ? 5 : 0), 7.5, Pen.INK);
            g.dot(i * 19, -24 - (i == 0 ? 5 : 0), 5, heads[i + 1]);
        }
        Path pad = new Path();
        pad.addOval(new RectF(-30, -11, 30, 31), Path.Direction.CW);
        inked(g, pad, 0xFFE4503C);
        for (int i = -1; i < 2; i++) {
            Path seam = new Path();
            seam.moveTo(0, -9);
            seam.quadTo(i * 30, 8, i * 11, 28);
            g.line(seam, 0xFF9C2417, 2.5f);
        }
    }

    private static void magnet(Pen g) {
        Path bow = new Path();
        bow.moveTo(-17, -24);
        bow.lineTo(-17, 6);
        bow.arcTo(new RectF(-17, -11, 17, 23), 180, -180, false);
        bow.lineTo(17, -24);
        g.line(bow, Pen.INK, 19);
        g.line(bow, 0xFFE4503C, 13);
        for (int s = -1; s < 2; s += 2) {
            Path end = new Path();
            end.addRect(s * 17 - 6.5f, -31, s * 17 + 6.5f, -17, Path.Direction.CW);
            inked(g, end, 0xFFD9E3E8);
        }
    }

    // ---------- the quilt ----------
    private static final int[][] CLOTH = {
        {0xFFF6C9BE, 0xFFBFDDEB, 0xFFF7E3A6, 0xFFCBE3BD},
        {0xFFBFDDEB, 0xFFF3E9D2, 0xFFA9C6E6, 0xFFF6C9BE},
        {0xFFDCCBEC, 0xFFF7E3A6, 0xFFF3C6DA, 0xFFBFE0D6},
        {0xFFCBE3BD, 0xFFF3E9D2, 0xFFA9D2B4, 0xFFF7E3A6},
        {0xFFF7D2A4, 0xFFF3E9D2, 0xFFF6C9BE, 0xFFBFE0D6}
    };

    /** One sewn patch: plain, dotted, striped or checked, with its seams. */
    static void patch(Canvas c, int level, int cloth, float x, float y, float s) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(CLOTH[level % CLOTH.length][cloth]);
        c.save();
        c.clipRect(x, y, x + s, y + s);
        c.drawRect(x, y, x + s, y + s, p);
        p.setColor(0x73FFFFFF);
        if (cloth == 1)
            for (int i = 0; i < 9; i++)
                c.drawCircle(x + s * (i % 3 + .5f) / 3, y + s * (i / 3 + .5f) / 3, s * .045f, p);
        if (cloth == 2)
            for (int i = 0; i < 4; i++)
                c.drawRect(x + s * (i + .3f) / 4, y, x + s * (i + .7f) / 4, y + s, p);
        if (cloth == 3)
            for (int i = 0; i < 2; i++) {
                c.drawRect(x, y + s * (i + .25f) / 2, x + s, y + s * (i + .75f) / 2, p);
                c.drawRect(x + s * (i + .25f) / 2, y, x + s * (i + .75f) / 2, y + s, p);
            }
        c.restore();
        stitches(c, x, y, s, .06f, 0x99FFFFFF, s * .03f);
    }

    /** A dashed line all round a square, this far from its edge. */
    static void stitches(Canvas c, float x, float y, float s, float in, int color, float w) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(color);
        p.setStrokeWidth(w);
        float side = s * (1 - 2 * in);
        p.setPathEffect(new DashPathEffect(new float[] {side / 11, side / 11}, 0));
        for (int i = 0; i < 4; i++) {
            float a = x + s * in, b = y + s * in, e = a + side, f = b + side;
            if (i == 0) c.drawLine(a, b, e, b, p);
            if (i == 1) c.drawLine(e, b, e, f, p);
            if (i == 2) c.drawLine(a, f, e, f, p);
            if (i == 3) c.drawLine(a, b, a, f, p);
        }
    }

    /** A square that is still to be sewn, this many times. */
    static void bare(Canvas c, int times, float x, float y, float s) {
        Paint p = new Paint();
        p.setColor(times > 1 ? 0xFF85806F : 0xFFB9B29C);
        c.drawRect(x, y, x + s, y + s, p);
        stitches(c, x, y, s, .07f, 0xFF4C493E, s * .035f);
        if (times > 1) stitches(c, x, y, s, .16f, 0xFFE9E1C9, s * .035f);
    }

    /** The sign for squares still to be sewn, in the same place as a piece's face. */
    static Bitmap sign(float w) {
        int pad = Block.pad(w), size = (int) Math.ceil(w + 2 * pad);
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Pen.INK);
        float o = w * .05f;
        c.drawRect(pad - o, pad - o, pad + w + o, pad + w + o, p);
        bare(c, 1, pad, pad, w);
        return b;
    }

    /** The whole quilt, finished. */
    static void quilt(Canvas c, int level, Rules.Board b, float w, float h) {
        float s = Math.min(w / (b.w + .5f), h / (b.h + .5f));
        float x = (w - s * b.w) / 2, y = (h - s * b.h) / 2;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < 2; i++) {
            float o = i == 0 ? s * .22f : s * .1f;
            p.setColor(i == 0 ? Pen.INK : 0xFFB8402F);
            for (int q = 0; q < b.at.length; q++)
                if (b.at[q] != Rules.HOLE)
                    c.drawRoundRect(
                            x + q % b.w * s - o,
                            y + q / b.w * s - o,
                            x + (q % b.w + 1) * s + o,
                            y + (q / b.w + 1) * s + o,
                            o,
                            o,
                            p);
        }
        for (int q = 0; q < b.at.length; q++)
            if (b.at[q] != Rules.HOLE)
                patch(
                        c,
                        level,
                        Rules.cloth(level, b.w, b.h, q),
                        x + q % b.w * s,
                        y + q / b.w * s,
                        s);
    }
}
