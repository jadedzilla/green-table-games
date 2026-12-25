package com.greentable.spider;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;
import com.greentable.app.Pen;
import com.greentable.app.Sound;

/** Fireworks over the table once a deal is won. The table darkens for them; a tap skips to the end. */
final class Fireworks extends View {
    /** From the start until the message that the deal is won. A few last rockets go up behind it. */
    static final int SHOW = 5000;
    private static final int RISE = 750, GLOW = 1700, DARK = 0x9E061C12; // how long a rocket climbs and a burst lasts, and the shade that also lies behind messages
    private static final int[] COLORS = {0xFFFF5A46, 0xFFFFD03B, 0xFF5FE06A, 0xFF4FD8F5, 0xFFFF8AD0, 0xFFC79BFF};
    /** When each rocket sets off, where it bursts as a share of the width and height, and how big. */
    private static final float[][] PLAN = {{0, .3f, .3f, 1}, {550, .72f, .24f, .9f}, {1050, .48f, .45f, .8f}, {1650, .2f, .2f, .85f}, {1950, .8f, .4f, 1}, {2500, .5f, .2f, 1.1f}, {3150, .24f, .36f, .9f}, {3300, .76f, .32f, .9f}, {3450, .5f, .26f, 1.25f}, {5300, .2f, .16f, .9f}, {5900, .8f, .14f, .9f}, {6500, .5f, .12f, 1}};
    private static final double[][][] BANG = {bang(98, 1568), bang(82, 1319), bang(110, 1760)};
    private static final double[][] WHOOSH = {{420, 0, .12, .035, 0}, {520, .09, .12, .035, 0}, {640, .18, .12, .035, 0}, {780, .27, .14, .035, 0}, {940, .36, .16, .03, 0}};

    /** A burst: the way each spark goes, how far, and its colour. */
    private static final class Shell { float x, y, size, lean; final float[] dx = new float[44], dy = new float[44]; final int[] color = new int[44]; boolean up, open; }
    private final MainActivity on; private final long t0 = SystemClock.uptimeMillis(); private final Shell[] shells = new Shell[PLAN.length]; private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG); private boolean over;

    Fireworks(MainActivity on, Runnable skip) {
        super(on); this.on = on; setContentDescription("Fireworks. Tap to go on"); setOnClickListener(v -> skip.run()); pen.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < PLAN.length; i++) {
            Shell s = shells[i] = new Shell(); s.x = PLAN[i][1] + (float) (Math.random() - .5) * .08f; s.y = PLAN[i][2] + (float) (Math.random() - .5) * .06f; s.size = PLAN[i][3]; s.lean = (float) (Math.random() - .5) * .16f; int a = COLORS[i % 6], b = COLORS[(i + 1 + i / 6) % 6]; double turn = Math.random() * 6;
            for (int k = 0; k < 44; k++) { boolean out = k < 26; double way = turn + 2 * Math.PI * (out ? k / 26.0 : (k - 26) / 18.0) + (Math.random() - .5) * .12, far = (out ? 1 : .56) * (.9 + Math.random() * .2); s.dx[k] = (float) (Math.cos(way) * far); s.dy[k] = (float) (Math.sin(way) * far); s.color[k] = out ? a : b; }
        }
    }
    private static double[][] bang(double low, double high) {
        double[][] n = new double[10][]; n[0] = new double[]{low, 0, .5, .3, 1}; n[1] = new double[]{low * 1.41, 0, .3, .2, 1}; n[2] = new double[]{low * 2.3, 0, .14, .14, 1}; for (int i = 3; i < 10; i++) n[i] = new double[]{high * (1 + i * 5 % 7 * .13), .16 + i * .055, .07, .035, 1}; return n;
    }
    /** The message is up: it brings its own shade, and the last rockets are silent. */
    void behind() { over = true; setClickable(false); invalidate(); }

    @Override protected void onDraw(Canvas c) {
        long t = SystemClock.uptimeMillis() - t0; float w = getWidth(), h = getHeight(), dp = getResources().getDisplayMetrics().density;
        if (!over) c.drawColor(Math.round((DARK >>> 24) * Math.min(1, t / 500f)) << 24 | DARK & 0xFFFFFF);
        boolean more = false; for (int i = 0; i < PLAN.length; i++) {
            Shell s = shells[i]; long at = t - (long) PLAN[i][0]; if (at < RISE + GLOW) more = true; if (at < 0 || at >= RISE + GLOW) continue;
            if (!s.up) { s.up = true; if (!over && at < 200) on.play(WHOOSH); } if (!s.open && at >= RISE) { s.open = true; if (!over && at < RISE + 200) on.play(BANG[i % 3]); }
            float x = s.x * w, y = s.y * h; if (at < RISE) rocket(c, s, x, y, w, h, at / (float) RISE, dp); else burst(c, s, x, y, Math.min(Math.min(w, h) * .36f, 230 * dp) * s.size, (at - RISE) / (float) GLOW, dp);
        }
        if (more) postInvalidateOnAnimation();
    }
    private void rocket(Canvas c, Shell s, float x, float y, float w, float h, float q, float dp) {
        for (int i = 7; i >= 0; i--) { float u = Math.max(0, q - i * .035f), e = 1 - (1 - u) * (1 - u), px = x + s.lean * w * (1 - e), py = h + (y - h) * e, r = (i == 0 ? 4 : 3.2f - i * .35f) * dp; dot(c, px, py, r, i == 0 ? 0xFFFFF6DC : COLORS[1], dp); }
    }
    private void dot(Canvas c, float x, float y, float r, int color, float dp) { pen.setStyle(Paint.Style.FILL); pen.setColor(Pen.INK); c.drawCircle(x, y, r + 1.4f * dp, pen); pen.setColor(color); c.drawCircle(x, y, r, pen); }
    private static float far(float q) { return (1 - (float) Math.exp(-4.2 * q)) / .985f; }
    /** Sparks fly out fast, slow down and sink. Then their trails shorten and they twinkle out. */
    private void burst(Canvas c, Shell s, float x, float y, float r, float q, float dp) {
        if (q < .09f) { float f = r * (.12f + q * 2.6f); dot(c, x, y, f, 0xFFFFF6DC, dp); }
        float tail = Math.max(0, q - .13f * (1 - q * .6f)), a = far(q), b = far(tail), sink = r * .42f, thick = 4.6f * dp * Math.min(1, (1 - q) / .55f) * (.7f + .3f * s.size); if (thick < .3f * dp) return;
        for (int pass = 0; pass < 2; pass++) for (int i = 0; i < 44; i++) {
            if (q > .6f && ((int) (q * 34) + i * 7) % 3 == 0) continue; pen.setColor(pass == 0 ? Pen.INK : s.color[i]); pen.setStyle(Paint.Style.STROKE); pen.setStrokeWidth(thick + (pass == 0 ? 2.6f * dp : 0));
            c.drawLine(x + s.dx[i] * r * b, y + s.dy[i] * r * b + sink * tail * tail, x + s.dx[i] * r * a, y + s.dy[i] * r * a + sink * q * q, pen);
        }
    }
}
