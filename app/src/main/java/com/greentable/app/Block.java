package com.greentable.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A solid playing tile without its picture. Flat tones with hard edges and an ink line, on a soft
 * shadow. Safe on any thread.
 */
public final class Block {
    private final float tall, deep, round, split;
    private final int back, backLow, body, bodyLow, rim, face;
    private final LinkedHashMap<Float, Bitmap> made =
            new LinkedHashMap<Float, Bitmap>() {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Float, Bitmap> e) {
                    return size() > 3;
                }
            };

    /**
     * Height, thickness and corners as shares of the width; where the back layer starts; then a
     * side and a lower side color for back and body, and the face's shade and color.
     */
    public Block(
            float tall,
            float deep,
            float round,
            float split,
            int back,
            int backLow,
            int body,
            int bodyLow,
            int rim,
            int face) {
        this.tall = tall;
        this.deep = deep;
        this.round = round;
        this.split = split;
        this.back = back;
        this.backLow = backLow;
        this.body = body;
        this.bodyLow = bodyLow;
        this.rim = rim;
        this.face = face;
    }

    /** Clear space around the face in a tile's bitmap. */
    public static int pad(float w) {
        return (int) Math.ceil(w * .2f);
    }

    /**
     * A blank to draw a picture on. w is the width of the face. All tiles share one, so it is drawn
     * once per size.
     */
    public Bitmap copy(float w) {
        synchronized (made) {
            Bitmap b = made.get(w);
            if (b == null) made.put(w, b = draw(w));
            return b.copy(Bitmap.Config.ARGB_8888, true);
        }
    }

    private static Paint over(PorterDuff.Mode m) {
        Paint p = new Paint();
        p.setXfermode(new PorterDuffXfermode(m));
        return p;
    }

    /** A side grows darker towards the foot of the tile, d below its face. */
    private static int foot(int col, float q) {
        q = .5f * q * q;
        int o = 0xFF;
        for (int s = 16; s >= 0; s -= 8)
            o = o << 8 | Math.round((col >> s & 255) * (1 - q) + (Pen.INK >> s & 255) * q);
        return o;
    }

    private static void slab(
            Canvas c,
            Paint p,
            float from,
            float to,
            float step,
            float grow,
            float d,
            float W,
            float H,
            float r,
            int col) {
        for (float k = from; k >= to; k -= step) {
            float a = k - grow;
            p.setColor(grow > 0 ? col : foot(col, k / d));
            c.drawRoundRect(a, a, a + W + 2 * grow, a + H + 2 * grow, r + grow, r + grow, p);
        }
    }

    private Bitmap draw(float w) {
        float h = w * tall,
                d = w * deep,
                m = Math.min(w, h),
                o = Math.max(1.2f, m * .02f),
                W = w - o,
                H = h - o,
                r = W * round,
                step = Math.min(.5f, d / 20);
        int p = pad(w);
        int bw = (int) Math.ceil(w + d + 2 * p), bh = (int) Math.ceil(h + d + 2 * p);
        Bitmap out = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        c.save();
        c.translate(p + o / 2, p + o / 2);
        float s = d + m * .05f;
        Pen.shadow(c, s, s, s + W, s + H, r, m * .11f, .5f); // on the table, where the tile stands
        Pen.shadow(c, d, d, d + W, d + H, r, m * .18f, .32f);
        Pen.shadow(
                c, d, d, d + W, d + H, r, m * .05f,
                .5f); // and all round its foot, where little light gets in
        slab(c, q, d, 0, step, o, d, W, H, r, Pen.INK); // ink silhouette
        slab(c, q, d, d * split, step, 0, d, W, H, r, back);
        slab(c, q, d * split - step, 0, step, 0, d, W, H, r, body);
        // the wall facing down is one step darker, split from the right wall by a hard corner
        float x = W - r * .29f, y = H - r * .29f, e = 2 * d;
        Path under = new Path();
        under.moveTo(-p, H - r);
        under.lineTo(r * .29f, y);
        under.lineTo(x, y);
        under.lineTo(x + e, y + e);
        under.lineTo(-p, y + e);
        under.close();
        c.save();
        c.clipPath(under);
        slab(c, q, d, d * split, step, 0, d, W, H, r, backLow);
        slab(c, q, d * split - step, 0, step, 0, d, W, H, r, bodyLow);
        c.restore();
        // face: one flat shade along the lower right, one flat light
        q.setColor(rim);
        c.drawRoundRect(0, 0, W, H, r, r, q);
        Path f = new Path(), light = new Path();
        float b = Math.min(W, H) * .05f;
        f.addRoundRect(0, 0, W, H, r, r, Path.Direction.CW);
        light.addRoundRect(-b * 2, -b * 2, W - b, H - b, r, r, Path.Direction.CW);
        light.op(f, Path.Op.INTERSECT);
        q.setColor(face);
        c.drawPath(light, q);
        c.restore();
        return out;
    }

    /**
     * Draws a picture as if gently carved in: soft light on the lower right wall, a soft shadow
     * under the upper left rim, each fading out in three steps. Nothing falls outside the cut,
     * which would read as raised.
     */
    public static void carve(Canvas c, Bitmap sym, float cut) {
        c.drawBitmap(sym, 0, 0, null);
        Bitmap m = Bitmap.createBitmap(sym.getWidth(), sym.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(m);
        for (int i = 0; i < 6; i++) {
            boolean lit = i < 3;
            float off = (lit ? -cut * .6f : cut) * (3 - i % 3) / 3;
            Paint gone = over(PorterDuff.Mode.DST_OUT);
            gone.setFilterBitmap(true);
            m.eraseColor(0);
            k.drawBitmap(sym, 0, 0, null);
            k.drawBitmap(sym, off, off, gone);
            k.drawColor(lit ? 0x1AFFFFFF : 0x24060A1C, PorterDuff.Mode.SRC_IN);
            c.drawBitmap(m, 0, 0, null);
        }
        m.recycle();
    }
}
