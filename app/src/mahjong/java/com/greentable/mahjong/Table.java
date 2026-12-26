package com.greentable.mahjong;

import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;

import com.greentable.app.Art;
import com.greentable.app.Pen;
import com.greentable.app.Sound;
import com.greentable.app.Surface;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * What the two ways of playing share: the tile pictures, the rings round tiles and the short
 * animations.
 */
abstract class Table extends Surface {
    static final double[][] MATCH = {{659, 0, .3, .18, 0}, {988, .09, .42, .18, 0}};

    /** How far a chosen tile rises, for the thickness of a tile. */
    static final float LEFT = .5f, UP = .8f;

    private static final int LIFT = 200; // milliseconds to pick a tile up

    static final class Anim {
        char kind;
        long t0;
        int ms, i, face;
        float[] a, b;
    }

    /** Tile pictures of one size. Kept between games, so coming back to a board is instant. */
    static final class Set {
        final float w;
        final boolean corner;
        final Bitmap[] face = new Bitmap[Rules.FACES];

        Set(float w, boolean corner) {
            this.w = w;
            this.corner = corner;
        }
    }

    final Save save;
    final Save.Game g;
    final MainActivity on;
    final List<Anim> anims = new ArrayList<>();
    float W, H, D;
    private static Set kept;
    Set set;
    boolean dealing;
    final Paint tile = new Paint(Paint.FILTER_BITMAP_FLAG);

    Table(MainActivity on, Save save, Save.Game g) {
        super(on, "Mahjong board");
        this.save = save;
        this.g = g;
        int n = g.tiles.size();
        was = new float[n];
        since = new long[n];
        up = new boolean[n];
        this.on = on;
        pen.setStyle(Paint.Style.STROKE);
    }

    /** Says so when nothing can be matched. */
    abstract void check();

    abstract void undo();

    abstract void hint();

    abstract boolean shuffle();

    /** Works out how large the tiles are and where they lie, then calls restyle(). */
    abstract void fit();

    @Override
    protected final void onSizeChanged(int w, int h, int ow, int oh) {
        fit();
    }

    final boolean alive(int i) {
        return g.tiles.get(i).alive;
    }

    /**
     * Gets the tile pictures this board needs, in the background unless they are ready. Until then
     * the old ones, or none, are shown.
     */
    final void restyle() {
        Set s =
                kept != null && kept.w == W && kept.corner == save.corner
                        ? kept
                        : new Set(W, save.corner);
        kept = s;
        if (set != null && set.w != W) set = null;
        List<Integer> need =
                g.tiles.stream()
                        .map(t -> t.face)
                        .distinct()
                        .filter(f -> s.face[f] == null)
                        .collect(Collectors.toList());
        if (need.isEmpty()) {
            ready(s);
            return;
        }
        Art.WORK.execute(
                () -> {
                    need.parallelStream().forEach(f -> s.face[f] = TileArt.tile(f, s.w, s.corner));
                    post(
                            () -> {
                                if (s.w == W && s.corner == save.corner) ready(s);
                            });
                });
    }

    private void ready(Set s) {
        set = s;
        invalidate();
        if (dealing) {
            dealing = false;
            anim('d', 1000);
            on.play(Sound.MIX);
        }
    }

    /** Lets the tiles drop in, as soon as their pictures are ready. */
    final void dealt() {
        dealing = true;
        if (set != null) ready(set);
    }

    static float clamp(float v) {
        return Math.max(0, Math.min(1, v));
    }

    /**
     * A ring just inside the edge of a tile's face, so that it never lies over the ring of the tile
     * beside it.
     */
    final void ring(Canvas c, float x, float y, int col, float alpha) {
        float w = W * .054f, line = W * .012f, i = w / 2 + line, r = Math.max(1, W * .125f - i);
        ring(c, x + i, y + i, x + W - i, y + H - i, r, w, w + 2 * line, col, alpha);
    }

    private final float[] was;
    private final long[] since;
    private final boolean[] up;

    private float lifted(int i, long now) {
        float q = ValueAnimator.areAnimatorsEnabled() ? clamp((now - since[i]) / (float) LIFT) : 1;
        q = 1 - (1 - q) * (1 - q);
        return was[i] + ((up[i] ? 1 : 0) - was[i]) * q;
    }

    /**
     * How far a tile is picked up, from 0 to 1. It rises quickly and settles gently, and goes back
     * down the same way.
     */
    final float lift(int i, boolean chosen, long now) {
        if (chosen != up[i]) {
            was[i] = lifted(i, now);
            up[i] = chosen;
            since[i] = now;
        }
        if (now - since[i] < LIFT) postInvalidateOnAnimation();
        return lifted(i, now);
    }

    /**
     * Whether a tile dx, dy further along the table, and no lower than another, stays before that
     * one when it is raised: in front of it or to its right.
     */
    final boolean before(float dx, float dy) {
        return dy > H * .75f || dx > W * .75f && dy > -H * .75f;
    }

    private Bitmap solid;
    private float solidW;
    private final Paint gone = new Paint(Paint.FILTER_BITMAP_FLAG);

    {
        gone.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
    }

    /** The outline of a whole tile, filled in, as Block draws it. */
    private Bitmap solid() {
        if (solid == null || solidW != W) {
            int pad = TileArt.pad(W);
            float o = Math.max(1.2f, W * .02f), r = (W - o) * .12f + o;
            solidW = W;
            solid =
                    Bitmap.createBitmap(
                            (int) Math.ceil(W + D + 2 * pad),
                            (int) Math.ceil(H + D + 2 * pad),
                            Bitmap.Config.ARGB_8888);
            Canvas k = new Canvas(solid);
            Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
            for (float a = 0; a <= D; a += .5f)
                k.drawRoundRect(
                        pad + a - o / 2,
                        pad + a - o / 2,
                        pad + a + W + o / 2,
                        pad + a + H + o / 2,
                        r,
                        r,
                        q);
        }
        return solid;
    }

    private Bitmap cast;
    private float castW;
    private final Paint soft =
            new Paint(
                    Paint
                            .FILTER_BITMAP_FLAG); // a raised tile's shadow, laid down in one go:
                                                  // many faint layers would tint what is under them

    static float under(float l) {
        return 1 - clamp(l * 3 - 1);
    }

    /**
     * Draws a picked up tile over those behind it and to its left; front has the places of tiles
     * that stay before it, and higher those its shadow can't reach: it rises from x, y by LEFT and
     * UP, and its shadow falls on what it leaves behind. l is how far up it is, high how much of
     * the whole way it goes.
     *  It is also drawn in its place among the others, so that it can fade in on top instead of jumping there; under() is how much of it is left there, or its own shadow would be drawn twice. */
    final void raised(
            Canvas c,
            int face,
            float x,
            float y,
            float l,
            float high,
            int ring,
            List<float[]> front,
            List<float[]> higher) {
        float left = D * LEFT * high * l, up = D * UP * high * l, s = D * (1 + .35f * high * l);
        int pad = TileArt.pad(W);
        float e = W * .24f;
        if (cast == null || castW != W) {
            cast =
                    Bitmap.createBitmap(
                            (int) Math.ceil(W + 2 * e),
                            (int) Math.ceil(H + 2 * e),
                            Bitmap.Config.ALPHA_8);
            castW = W;
            Pen.shadow(new Canvas(cast), e, e, e + W, e + H, W * .12f, e, .9f);
        }
        soft.setColor(0xFF081812);
        soft.setAlpha((int) (80 * l * l));
        if (!higher.isEmpty())
            c.saveLayer(x + s - e, y + s - e, x + s + W + e, y + s + H + e, null);
        c.drawBitmap(cast, x + s - e, y + s - e, soft);
        if (!higher.isEmpty()) {
            for (float[] f : higher) c.drawBitmap(solid(), f[0] - pad, f[1] - pad, gone);
            c.restore();
        }
        x -= left;
        y -= up;
        if (!front.isEmpty()) c.saveLayer(x - pad, y - pad, x + W + D + pad, y + H + D + pad, null);
        tile.setColorFilter(null);
        tile.setAlpha((int) (255 * clamp(l * 3)));
        c.drawBitmap(set.face[face], x - pad, y - pad, tile);
        if (ring != 0) ring(c, x, y, ring, l);
        if (!front.isEmpty()) {
            for (float[] f : front) c.drawBitmap(solid(), f[0] - pad, f[1] - pad, gone);
            c.restore();
        }
    }

    final Anim anim(char kind, int ms) {
        Anim a = new Anim();
        a.kind = kind;
        a.ms = ms;
        a.t0 = now();
        anims.add(a);
        invalidate();
        return a;
    }

    /** Two equal tiles at these places come together and fade. */
    final void meet(float[] a, float[] b, int face) {
        Anim m = anim('m', 620);
        boolean turn = a[0] > b[0];
        m.a = turn ? b : a;
        m.b = turn ? a : b;
        m.face = face;
    }

    final void meeting(Canvas c, long now) {
        int pad = TileArt.pad(W);
        tile.setColorFilter(null);
        for (Anim a : anims)
            if (a.kind == 'm') {
                float p = (now - a.t0) / (float) a.ms,
                        mx = (a.a[0] + a.b[0]) / 2,
                        my = (a.a[1] + a.b[1]) / 2,
                        q = Math.min(1, p / .55f),
                        e = q * q * (3 - 2 * q),
                        o = p < .62f ? 1 : Math.max(0, 1 - (p - .62f) / .38f);
                for (float k = 0; k < .3f; k += .18f) {
                    float u = (p - .5f - k) / .5f;
                    if (u > 0) {
                        pen.setColor(CREAM);
                        pen.setAlpha((int) ((1 - u) * 204));
                        pen.setStrokeWidth(W * .05f);
                        c.drawCircle(mx + W / 2, my + H / 2, W * (.5f + u * .9f), pen);
                    }
                }
                tile.setAlpha((int) (o * 255));
                for (int z = -1; z < 2; z += 2) {
                    float[] s = z < 0 ? a.a : a.b;
                    c.drawBitmap(
                            set.face[a.face],
                            s[0] + (mx + z * W * .5f - s[0]) * e - pad,
                            s[1] + (my - s[1]) * e - (float) Math.sin(q * Math.PI) * H * .12f - pad,
                            tile);
                }
            }
    }
}
