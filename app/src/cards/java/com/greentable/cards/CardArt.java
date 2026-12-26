package com.greentable.cards;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

import com.greentable.app.Pen;

/** Draws the cards: flat tones, an ink line round the outside only, and a soft shadow. */
public final class CardArt {
    private CardArt() {}

    public static final float RATIO = 1.42f;
    private static final int INK = Pen.INK,
            RED = 0xFFD3221F,
            GREEN = 0xFF14803C,
            GOLD = 0xFFF0B93A,
            ORANGE = 0xFFD9730A,
            BLACK = 0xFF16202B,
            PALE = 0xFFD6E6FA;
    private static final String[] RANK = {
        "", "A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K"
    };

    /** Spade, heart, club, diamond, each in a box from -50 to 50. */
    public static final Path[] PIP = {
        Pen.path(
                "M0-48C10-28 44-12 44 14C44 34 18 40 6 24Q8 40 20 48H-20Q-8 40-6 24C-18 40-44 34-44"
                    + " 14C-44-12-10-28 0-48Z"),
        Pen.path("M0 46C-12 26-46 6-46-18C-46-46-10-50 0-24C10-50 46-46 46-18C46 6 12 26 0 46Z"),
        Pen.path(
                "M-7 20C-16 38-46 34-46 10C-46-10-26-14-18-10C-32-30-18-48 0-48C18-48 32-30"
                    + " 18-10C26-14 46-10 46 10C46 34 16 38 7 20Q8 38 20 48H-20Q-8 38-7 20Z"),
        Pen.path("M0-50Q16-22 38 0Q16 22 0 50Q-16 22-38 0Q-16-22 0-50Z")
    };

    /** Room round the card for its shadow. */
    public static int pad(float w) {
        return (int) Math.ceil(w * .12f);
    }

    public static int color(int suit, boolean four) {
        return four ? new int[] {BLACK, RED, GREEN, ORANGE}[suit] : suit % 2 == 1 ? RED : BLACK;
    }

    /**
     * Rank 0 is the back: Spider's red one with a web for suit 0, and Solitaire's blue one for suit
     * 1.
     */
    public static Bitmap card(int rank, int suit, float cw, boolean four) {
        float ch = cw * RATIO;
        int pad = pad(cw);
        Bitmap b =
                Bitmap.createBitmap(
                        (int) Math.ceil(cw + 2 * pad),
                        (int) Math.ceil(ch + 2 * pad),
                        Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        float o = Math.max(1.2f, cw * .022f), w = cw - o, h = ch - o, r = w * .1f, edge = w * .045f;
        boolean up = rank > 0, blue = suit == 1;
        c.translate(pad + o / 2, pad + o / 2);
        Pen.shadow(c, w * .03f, w * .035f, w * 1.03f, h + w * .035f, r, w * .065f, .45f);
        Pen.shadow(c, 0, 0, w, h, r, w * .1f, .28f);
        p.setColor(up ? 0xFFD3DEDB : blue ? 0xFF153E78 : 0xFF8F1F12);
        c.drawRoundRect(0, 0, w, h, r, r, p);
        Path body = new Path(), light = new Path();
        body.addRoundRect(0, 0, w, h, r, r, Path.Direction.CW);
        light.addRoundRect(-2 * edge, -2 * edge, w - edge, h - edge, r, r, Path.Direction.CW);
        light.op(body, Path.Op.INTERSECT);
        p.setColor(up ? 0xFFFFFFFF : blue ? 0xFF2A66B8 : 0xFFC8321F);
        c.drawPath(light, p);
        Pen g = new Pen(c);
        if (up) {
            p.setColor(color(suit, four));
            p.setTypeface(Pen.bold);
            p.setTextSize(w * .52f);
            String t = RANK[rank];
            float k = Math.min(1, w * .5f / p.measureText(t));
            c.save();
            c.translate(w * .075f, w * .45f);
            c.scale(k, 1);
            c.drawText(t, 0, 0, p);
            c.restore();
            pip(g, suit, four, w * .755f, w * .265f, w * .35f);
            if (rank > 10) court(g, rank, color(suit, four), w * .485f, h - w * .45f, w * .8f);
            else pip(g, suit, four, w * .49f, h - w * .45f, w * (rank == 1 ? .78f : .66f));
        } else {
            float m = w * .09f;
            g.box(
                    m,
                    m,
                    w - 2 * m - edge / 2,
                    h - 2 * m - edge / 2,
                    r * .6f,
                    blue ? PALE : 0xFFF7D9B8,
                    Math.max(1, w * .025f));
            if (blue) diamonds(g, w / 2 - edge / 4, h / 2 - edge / 4, w * .125f);
            else web(g, w / 2 - edge / 4, h / 2 - edge / 4, w * .36f);
        }
        g.box(0, 0, w, h, r, INK, o);
        return b;
    }

    private static void pip(Pen g, int suit, boolean four, float x, float y, float size) {
        g.c.save();
        g.c.translate(x, y);
        g.c.scale(size / 100, size / 100);
        g.fill(PIP[suit], color(suit, four));
        g.c.restore();
    }

    private static void both(Pen g, String d, int color) {
        Path p = Pen.path(d);
        g.fill(p, color);
        g.line(p, INK, 3);
    }

    /** Jack, Queen and King: head and shoulders, drawn from -50 to 50. */
    private static void court(Pen g, int rank, int col, float x, float y, float size) {
        boolean jack = rank == 11, queen = rank == 12, king = rank == 13;
        int hair = king ? 0xFFF4EFE2 : queen ? 0xFF8A3D17 : 0xFFC9812B;
        g.c.save();
        g.c.translate(x, y);
        g.c.scale(size / 100, size / 100);
        if (queen) both(g, "M-24-14Q-34 12-28 34H28Q34 12 24-14Z", hair);
        if (jack) both(g, "M-22-14Q-28 8-20 16H20Q28 8 22-14Z", hair);
        both(g, "M-48 50Q-46 24-14 18H14Q46 24 48 50Z", col);
        both(g, "M-16 18L0 38L16 18L10 12H-10Z", jack ? 0xFFFDF8EC : GOLD);
        both(g, "M-19-16H19V-2Q18 20 0 21Q-18 20-19-2Z", 0xFFF6CFA4);
        if (king) both(g, "M-20-6Q-22 34 0 38Q22 34 20-6Q16 4 8 4Q0-1-8 4Q-16 4-20-6Z", hair);
        g.line("M-8-5V-3M8-5V-3", INK, 4.5f);
        g.line(king ? "M-4 13H4" : "M-6 9Q0 13 6 9", king ? INK : 0xFFA52A1C, 3);
        if (jack) {
            both(g, "M-26-14Q-30-38 0-40Q30-38 26-14Q0-22-26-14Z", col);
            both(g, "M16-26Q30-52 44-44Q42-26 20-20Z", GOLD);
        } else if (queen) {
            both(g, "M-22-14L-26-38L-12-28L0-46L12-28L26-38L22-14Q0-20-22-14Z", GOLD);
            g.dot(0, -26, 4, RED);
        } else {
            both(g, "M-24-14L-30-46L-14-32L0-50L14-32L30-46L24-14Q0-21-24-14Z", GOLD);
            for (int k = -13; k <= 13; k += 13) g.dot(k, -23 + Math.abs(k) * .15, 3.6, RED);
        }
        g.c.restore();
    }

    /** Rows of diamonds, the middle one the largest. */
    private static void diamonds(Pen g, float x, float y, float s) {
        for (int i = -2; i <= 2; i++)
            for (int j = -4; j <= 4; j++) {
                if ((i + j) % 2 != 0) continue;
                float k = i == 0 && j == 0 ? 1.5f : .72f;
                Path d = new Path();
                float cx = x + i * s * 1.28f, cy = y + j * s * 1.02f;
                d.moveTo(cx, cy - s * k);
                d.lineTo(cx + s * .72f * k, cy);
                d.lineTo(cx, cy + s * k);
                d.lineTo(cx - s * .72f * k, cy);
                d.close();
                g.fill(d, PALE);
            }
    }

    private static float[] spoke(double k, double r) {
        double a = k * Math.PI / 4 + Math.PI / 8;
        return new float[] {(float) (Math.cos(a) * r), (float) (Math.sin(a) * r * 1.18)};
    }

    private static void web(Pen g, float x, float y, float r) {
        Path d = new Path();
        for (int k = 0; k < 8; k++) {
            float[] p = spoke(k, r);
            d.moveTo(0, 0);
            d.lineTo(p[0], p[1]);
        }
        for (double f : new double[] {.34, .64, .94}) {
            float[] s = spoke(0, r * f);
            d.moveTo(s[0], s[1]);
            for (int k = 1; k <= 8; k++) {
                float[] q = spoke(k - .5, r * f * .74), e = spoke(k, r * f);
                d.quadTo(q[0], q[1], e[0], e[1]);
            }
        }
        g.c.save();
        g.c.translate(x, y);
        g.line(d, 0xFFF7D9B8, Math.max(1, r * .05f));
        g.c.restore();
    }
}
