package com.greentable.cards;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;

import com.greentable.app.Screen;

/**
 * Fireworks over the table once a deal is won. Night falls for them; a tap skips to the end.
 * All of it is light added to what lies below: stars thrown out in a ball, slowed by the air and
 * pulled down, each leaving a glowing trail.
 */
public final class Fireworks extends View {
    /**
     * From the start until the message that the deal is won. A few last rockets go up behind it.
     */
    public static final int SHOW = 6400;

    private static final int NIGHT = 0xDC03080E, STARS = 120, STEPS = 8;
    private static final float RISE = .95f,
            AIR = 2.3f; // seconds to climb; how much the air slows things
    private static final int BALL = 0, TWO = 1, WILLOW = 2, CRACKLE = 3;
    private static final int RED = 0xFFFF2A1A,
            GREEN = 0xFF22FF55,
            BLUE = 0xFF2E6BFF,
            PURPLE = 0xFFB030FF,
            GOLD = 0xFFFFA028,
            SILVER = 0xFFDCE6FF,
            CYAN = 0xFF20D8FF,
            PINK = 0xFFFF3C96;

    /**
     * Each rocket: when it sets off, where it bursts as a share of the width and height, how big,
     * and its kind and two colors.
     */
    private static final float[][] PLAN = {
        {0, .32f, .3f, 1},
        {.7f, .7f, .24f, .95f},
        {1.35f, .45f, .42f, .85f},
        {2.05f, .22f, .22f, 1},
        {2.4f, .78f, .36f, 1},
        {3.3f, .26f, .34f, 1},
        {3.45f, .74f, .3f, 1},
        {3.75f, .5f, .22f, 1.4f},
        {6.7f, .22f, .15f, .9f},
        {7.4f, .78f, .13f, .9f},
        {8.1f, .5f, .11f, 1.1f}
    };

    private static final int[][] LOOK = {
        {BALL, RED, RED},
        {TWO, BLUE, SILVER},
        {CRACKLE, GOLD, SILVER},
        {TWO, GREEN, PURPLE},
        {BALL, PINK, GOLD},
        {TWO, CYAN, RED},
        {TWO, PURPLE, GREEN},
        {WILLOW, GOLD, GOLD},
        {BALL, BLUE, CYAN},
        {TWO, RED, GOLD},
        {WILLOW, GOLD, GOLD}
    };
    private static final double[][][] BANG = {
        bang(62, 520, false), bang(54, 430, false), bang(70, 620, false), bang(50, 480, true)
    };
    private static final double[][] LAUNCH = {{260, 0, .22, .12, 2}, {90, 0, .16, .12, 0}};

    private static final class Shell {
        float x, y, r, lean, life, fall, trail;
        int kind, a, b;
        final float[] dx = new float[STARS], dy = new float[STARS], last = new float[STARS];
        boolean up, open;
    }

    private final Screen on;
    private final long t0 = SystemClock.uptimeMillis();
    private long endAt;
    private final Shell[] shells = new Shell[PLAN.length];
    private final float dp;
    private final Paint light = new Paint(), smoke = new Paint();
    private float[] at = new float[24000], tex = new float[24000];
    private int[] tint = new int[24000];
    private int n; // the soft dots and streaks waiting to be drawn, as triangles

    public Fireworks(Screen on, Runnable skip) {
        super(on);
        this.on = on;
        dp = getResources().getDisplayMetrics().density;
        setContentDescription("Fireworks. Tap to go on");
        setOnClickListener(v -> skip.run());
        if (Build.VERSION.SDK_INT < 29) setLayerType(LAYER_TYPE_SOFTWARE, null);
        int[] p = new int[64 * 64];
        for (int i = 0; i < p.length; i++) {
            double d = Math.hypot(i % 64 - 31.5, i / 64 - 31.5) / 31,
                    v = d >= 1 ? 0 : Math.exp(-5 * d * d) * (1 - d * d);
            p[i] = (int) (255 * v) << 24 | 0xFFFFFF;
        }
        Shader s =
                new BitmapShader(
                        Bitmap.createBitmap(p, 64, 64, Bitmap.Config.ARGB_8888),
                        Shader.TileMode.CLAMP,
                        Shader.TileMode.CLAMP);
        light.setShader(s);
        light.setFilterBitmap(true);
        light.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));
        smoke.setShader(s);
        smoke.setFilterBitmap(true);
        for (int i = 0; i < PLAN.length; i++) {
            Shell q = shells[i] = new Shell();
            q.x = PLAN[i][1] + rnd(.04f);
            q.y = PLAN[i][2] + rnd(.03f);
            q.r = PLAN[i][3];
            q.lean = rnd(.09f);
            q.kind = LOOK[i][0];
            q.a = LOOK[i][1];
            q.b = LOOK[i][2];
            boolean w = q.kind == WILLOW;
            q.life = w ? 3.4f : q.kind == CRACKLE ? 2.3f : 2;
            q.fall = w ? .85f : .5f;
            q.trail = w ? 1.1f : q.kind == CRACKLE ? .55f : .3f;
            for (int k = 0;
                    k < STARS;
                    k++) { // even over a ball, seen from the side; the last third of a two-colored
                           // one is a smaller ball inside
                double z = 1 - 2 * (k + Math.random()) / STARS,
                        turn = k * 2.39996 + Math.random() * .5,
                        flat = Math.sqrt(1 - z * z),
                        far = (inner(q, k) ? .48 : 1) * (.93 + Math.random() * .12);
                if (w) far *= .75 + Math.random() * .25;
                q.dx[k] = (float) (Math.cos(turn) * flat * far);
                q.dy[k] = (float) (z * far);
                q.last[k] = .72f + .28f * (float) Math.random();
            }
        }
    }

    private static boolean inner(Shell s, int k) {
        return s.kind == TWO && k % 3 == 0;
    }

    private static float rnd(float by) {
        return (float) (Math.random() * 2 - 1) * by;
    }

    /** A deep thump with a rumble behind it, and for some a crackle afterwards. */
    private static double[][] bang(double low, double rumble, boolean crackle) {
        double[][] b = new double[crackle ? 44 : 4][];
        b[0] = new double[] {low, 0, .7, .34, 0};
        b[1] = new double[] {rumble, 0, .85, .3, 2};
        b[2] = new double[] {2600, 0, .1, .16, 2};
        b[3] = new double[] {rumble / 2.5, .05, 1.1, .16, 2};
        for (int i = 4; i < b.length; i++)
            b[i] =
                    new double[] {
                        7000, .45 + Math.random() * 1.2, .025, .05 + Math.random() * .09, 2
                    };
        return b;
    }

    /** The message is up: it brings its own shade, and the last rockets are silent. */
    public void behind() {
        endAt = SystemClock.uptimeMillis();
        setClickable(false);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        float t = (now - t0) / 1000f,
                w = getWidth(),
                h = getHeight(),
                dark =
                        Math.min(1, t / .7f)
                                * (endAt == 0 ? 1 : Math.max(0, 1 - (now - endAt) / 700f));
        boolean more = dark > 0 && endAt > 0, over = endAt > 0;
        c.drawColor(Math.round((NIGHT >>> 24) * dark) << 24 | NIGHT & 0xFFFFFF);
        float size = Math.min(Math.min(w, h) * .42f, 270 * dp);
        for (int i = 0; i < PLAN.length; i++) {
            Shell s = shells[i];
            float q = t - PLAN[i][0] - RISE;
            if (q > 0 && q < s.life + 1) puff(s, s.x * w, s.y * h, size * s.r, q);
        }
        flush(c, smoke);
        for (int i = 0; i < PLAN.length; i++) {
            Shell s = shells[i];
            float q = t - PLAN[i][0];
            if (q < RISE + s.life + 1) more = true;
            if (q < 0 || q >= RISE + s.life) continue;
            if (!s.up) {
                s.up = true;
                if (!over && q < .2f) on.play(LAUNCH);
            }
            if (!s.open && q >= RISE) {
                s.open = true;
                if (!over && q < RISE + .2f) on.play(BANG[s.kind >= WILLOW ? 3 : i % 3]);
            }
            if (q < RISE + .35f) climb(s, i, w, h, q);
            if (q >= RISE) burst(s, i, s.x * w, s.y * h, size * s.r, q - RISE);
            flush(c, light);
        }
        if (more) postInvalidateOnAnimation();
    }

    // ---------- what is seen ----------
    /** A rocket on its way up, dropping sparks that drift down and die. */
    private void climb(Shell s, int seed, float w, float h, float q) {
        for (int k = 0; k < 70; k++) {
            float born = k / 70f * RISE, age = q - born;
            if (age < 0 || age > .42f) continue;
            float fade = 1 - age / .42f,
                    u = born / RISE,
                    e = 1 - (1 - u) * (1 - u),
                    side = noise(seed * 97 + k) - .5f;
            dot(
                    (s.x + s.lean * (1 - e)) * w + side * 26 * dp * age,
                    h
                            + (s.y * h - h) * e
                            + (30 * age + 90 * age * age) * dp * (.5f + noise(k * 13 + seed)),
                    (1.6f + 2.6f * fade) * dp,
                    tint(GOLD, .75f * fade * fade, fade * .6f));
        }
        if (q >= RISE) return;
        float u = q / RISE,
                e = 1 - (1 - u) * (1 - u),
                x = (s.x + s.lean * (1 - e)) * w,
                y = h + (s.y * h - h) * e;
        dot(x, y, 13 * dp, tint(GOLD, .5f, 0));
        dot(x, y, 4.5f * dp, tint(GOLD, 1, .8f));
    }

    /** How far out something thrown has come after this long, and how far it has sunk. */
    private static float out(float q) {
        return 1 - (float) Math.exp(-AIR * q);
    }

    private static float sunk(float q) {
        return q - out(q) / AIR;
    }

    private void burst(Shell s, int seed, float x, float y, float r, float q) {
        float flash = Math.max(0, 1 - q / .3f), glow = Math.max(0, 1 - q / (s.life * .7f));
        dot(x, y, r * 1.1f * (.5f + q), tint(s.a, .9f * flash * flash, .85f));
        dot(
                x,
                y + r * .15f,
                r * 2.6f,
                tint(s.a, .3f * glow * glow, .1f)); // the flash, and its light on everything around
        float[] far = new float[STEPS + 1], low = new float[STEPS + 1];
        int steps = 0;
        for (int j = 0; j <= STEPS; j++) {
            float u = Math.max(0, q - s.trail * j / STEPS);
            far[j] = out(u) * r * 1.02f;
            low[j] = sunk(u) * s.fall * r;
            if (j > 0 && u + s.trail / STEPS > 0) steps = j;
            if (u == 0) break;
        }
        float hot = Math.max(0, 1 - q / .28f);
        int beat = (int) (q * 28);
        for (int k = 0; k < STARS; k++) {
            float end = s.life * s.last[k], left = 1 - q / end;
            if (left <= 0) {
                if (s.kind == CRACKLE) crackle(s, k, x, y, far[0], low[0], q - end);
                continue;
            }
            float shine = Math.min(1, left * 1.9f);
            if (left < .45f) shine *= .35f + .9f * noise(seed * 31 + k * 57 + beat * 131);
            if (s.kind == WILLOW) shine *= .8f;
            shine = Math.min(1, shine);
            int color =
                    inner(s, k)
                            ? s.b
                            : s.kind == BALL && s.a != s.b
                                    ? mix(s.a, s.b, Math.max(0, Math.min(1, (q - .55f) * 2.5f)))
                                    : s.a;
            float dx = s.dx[k], dy = s.dy[k], thin = .55f + .45f * Math.min(1, left * 2);
            for (int j = 0; j < steps; j++) {
                float a = 1 - j / (float) STEPS,
                        b = 1 - (j + 1f) / STEPS,
                        x0 = x + dx * far[j],
                        y0 = y + dy * far[j] + low[j],
                        x1 = x + dx * far[j + 1],
                        y1 = y + dy * far[j + 1] + low[j + 1];
                streak(
                        x0,
                        y0,
                        x1,
                        y1,
                        4.6f * dp * thin,
                        tint(color, .5f * shine * a * a, hot * .5f),
                        tint(color, .5f * shine * b * b, hot * .5f));
                streak(
                        x0,
                        y0,
                        x1,
                        y1,
                        1.7f * dp * thin,
                        tint(color, .9f * shine * a, .35f + hot * .6f),
                        tint(color, .9f * shine * b, .2f + hot * .6f));
            }
            float hx = x + dx * far[0], hy = y + dy * far[0] + low[0];
            dot(hx, hy, 9 * dp * thin, tint(color, .45f * shine, hot));
            dot(hx, hy, 3.4f * dp * thin, tint(color, shine, .7f));
        }
    }

    /** Some stars end in a few white snaps. */
    private void crackle(Shell s, int k, float x, float y, float far, float low, float q) {
        for (int j = 0; j < 3; j++) {
            float a = q - j * .07f;
            if (a < 0 || a > .06f) continue;
            float m = 16 * dp;
            dot(
                    x + s.dx[k] * far + (noise(k * 7 + j) - .5f) * m,
                    y + s.dy[k] * far + low + (noise(k * 11 + j) - .5f) * m,
                    (5 + 6 * noise(k + j)) * dp,
                    tint(SILVER, 1, .8f));
        }
    }

    /** Smoke left behind, thinning as it drifts. */
    private void puff(Shell s, float x, float y, float r, float q) {
        float v = Math.min(1, q * 2.5f) * Math.max(0, 1 - q / (s.life + 1));
        for (int j = 0; j < 7; j++) {
            double a = j * .9;
            float d = r * .42f * out(q);
            dot(
                    x + (float) Math.cos(a) * d + q * 14 * dp,
                    y + (float) Math.sin(a) * d + q * 6 * dp,
                    r * (.5f + .22f * q),
                    Math.round(26 * v) << 24 | mix(0xFF8C96A0, s.a, .25f) & 0xFFFFFF);
        }
    }

    // ---------- soft dots and streaks ----------
    private static float noise(int i) {
        i = i * 0x27D4EB2D ^ i >>> 15;
        i *= 0x85EBCA6B;
        i ^= i >>> 13;
        return (i & 0xFFFF) / 65535f;
    }

    private static int mix(int a, int b, float q) {
        int o = 0xFF;
        for (int k = 16; k >= 0; k -= 8)
            o = o << 8 | Math.round((a >> k & 255) + ((b >> k & 255) - (a >> k & 255)) * q);
        return o;
    }

    /** A color at this brightness, whiter the hotter it is. */
    private static int tint(int color, float bright, float hot) {
        return Math.round(255 * Math.max(0, Math.min(1, bright))) << 24
                | mix(color, Color.WHITE, Math.min(1, hot)) & 0xFFFFFF;
    }

    private void corner(float x, float y, float u, float v, int color) {
        at[n] = x;
        at[n + 1] = y;
        tex[n] = u;
        tex[n + 1] = v;
        tint[n / 2] = color;
        n += 2;
    }

    private void room() {
        if (n + 12 <= at.length) return;
        int m = at.length * 2;
        at = java.util.Arrays.copyOf(at, m);
        tex = java.util.Arrays.copyOf(tex, m);
        tint = java.util.Arrays.copyOf(tint, m);
    }

    private void dot(float x, float y, float r, int color) {
        if (color >>> 24 == 0) return;
        room();
        corner(x - r, y - r, 0, 0, color);
        corner(x + r, y - r, 64, 0, color);
        corner(x - r, y + r, 0, 64, color);
        corner(x + r, y - r, 64, 0, color);
        corner(x + r, y + r, 64, 64, color);
        corner(x - r, y + r, 0, 64, color);
    }

    /** A soft line from one place and color to another. r: half its width, faint edges included. */
    private void streak(float x0, float y0, float x1, float y1, float r, int from, int to) {
        float ex = x1 - x0, ey = y1 - y0, l = (float) Math.hypot(ex, ey);
        if (l < .01f || (from | to) >>> 24 == 0) return;
        room();
        float px = -ey / l * r, py = ex / l * r;
        corner(x0 + px, y0 + py, 29, 0, from);
        corner(x0 - px, y0 - py, 29, 64, from);
        corner(x1 + px, y1 + py, 34, 0, to);
        corner(x0 - px, y0 - py, 29, 64, from);
        corner(x1 - px, y1 - py, 34, 64, to);
        corner(
                x1 + px, y1 + py, 34, 0,
                to); // the picture is as good as even between 29 and 34, and a stretch of no width
                     // would not be drawn
    }

    private void flush(Canvas c, Paint p) {
        if (n > 0)
            c.drawVertices(Canvas.VertexMode.TRIANGLES, n, at, 0, tex, 0, tint, 0, null, 0, 0, p);
        n = 0;
    }
}
