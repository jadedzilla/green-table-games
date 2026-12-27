package com.greentable.mahjong;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;

import com.greentable.app.Pen;
import com.greentable.app.Sound;

import java.util.ArrayList;
import java.util.List;

/**
 * The table for the sliding game. On a screen that is wider than it is high the grid is laid on its
 * side: rows become columns, and the rules stay the same.
 */
final class SlideView extends Table {
    private static final int STAY =
            120; // how long a tile must be lined up to match, in milliseconds
    private static final float HIGH =
            .5f; // a held tile rises half as far as in the other game, so that it is plain where it
    // lines up
    private Slide.Grid grid;
    private float ox, oy;
    private boolean turned;
    private int held = -1, way = -1, pointer;
    private float downX, downY;
    private double far;
    private int lined = -1;
    private long
            linedAt; // the tile under the finger, the direction it goes in how many places, and the
    // place it is lined up with and since when
    private Slide.Move hint;
    private long hintAt, slideAt;
    private final float[] slideX, slideY, lifts; // where tiles are still sliding from, as an offset
    private final Path arrow = new Path();

    SlideView(MainActivity on, Save save, Save.Game g) {
        super(on, save, g);
        grid = new Slide.Grid(g.tiles, g.cols, g.rows);
        slideX = new float[g.tiles.size()];
        slideY = new float[g.tiles.size()];
        lifts = new float[g.tiles.size()];
    }

    // ---------- size ----------
    private float fitting(int cols, int rows, float m) {
        return Math.min(
                (getWidth() - 2 * m) / (cols + TileArt.DEPTH),
                (getHeight() - 2 * m) / (rows * 4 / 3f + TileArt.DEPTH));
    }

    @Override
    void fit() {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        float m = (Math.min(w, h) < 600 * dp ? 9 : 18) * dp,
                up = fitting(g.cols, g.rows, m),
                side = fitting(g.rows, g.cols, m);
        turned = side > up;
        W = Math.max(8, (float) Math.floor(Math.min(Math.max(up, side), 125 * dp)));
        H = W * 4 / 3;
        D = W * TileArt.DEPTH;
        ox = (w - across() * W - D) / 2;
        oy = (h - down() * H - D) / 2;
        let();
        restyle();
    }

    private int across() {
        return turned ? g.rows : g.cols;
    }

    private int down() {
        return turned ? g.cols : g.rows;
    }

    /** Where a place in the grid is on the screen. */
    private float[] spot(double x, double y) {
        return new float[] {
            (float) (ox + (turned ? y : x) * W), (float) (oy + (turned ? x : y) * H)
        };
    }

    /** Where a tile is now, with the finger or on its way. */
    private float[] at(int i, long now) {
        double x = g.tiles.get(i).x, y = g.tiles.get(i).y;
        if (held >= 0 && way >= 0 && far > 0 && grid.pushed(held, way, far).contains(i)) {
            double q = grid.goes(held, i, way, far);
            x += Slide.DX[way] * q;
            y += Slide.DY[way] * q;
        }
        float[] p = spot(x, y);
        float q = 1 - clamp((now - slideAt) / 200f);
        q *= q * q;
        p[0] += slideX[i] * q;
        p[1] += slideY[i] * q;
        return p;
    }

    // ---------- drawing ----------
    @Override
    protected void onDraw(Canvas c) {
        if (W == 0) return;
        float e = Math.min(ox, oy) > 0 ? Math.min(W * .13f, Math.min(ox, oy) - 2 * dp) : 0,
                r = W * .16f,
                x0 = ox + D,
                y0 = oy + D,
                x1 = x0 + across() * W,
                y1 = y0 + down() * H; // the board is where the tiles stand, below and to the
        // right of their faces
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(0x52041E14);
        c.drawRoundRect(x0 - e, y0 - e, x1 + e, y1 + e, r, r, pen);
        pen.setStyle(Paint.Style.STROKE);
        pen.setColor(0x80FDF8EC);
        pen.setStrokeWidth(1.5f * dp);
        c.drawRoundRect(x0 - e, y0 - e, x1 + e, y1 + e, r, r, pen);
        pen.setColor(0x70FDF8EC);
        pen.setStrokeWidth(1.25f * dp);
        for (int i = 0; i <= across(); i++) c.drawLine(x0 + i * W, y0, x0 + i * W, y1, pen);
        for (int i = 0; i <= down(); i++) c.drawLine(x0, y0 + i * H, x1, y0 + i * H, pen);
        if (set == null || dealing) return;
        if (held >= 0) reach(c, held);
        pen.setStyle(Paint.Style.STROKE);
        long now = now();
        int pad = TileArt.pad(W);
        Anim deal = null, shake = null;
        anims.removeIf(a -> now >= a.t0 + a.ms);
        for (Anim a : anims)
            if (a.kind == 'd') deal = a;
            else if (a.kind == 's') shake = a;
        List<Integer> order = new ArrayList<>();
        float[][] p = new float[g.tiles.size()][];
        for (int i = 0; i < p.length; i++)
            if (alive(i)) {
                p[i] = at(i, now);
                order.add(i);
            }
        // Each row lies over the one above it, and each column over the one to its left. Tiles that
        // are on their way up or down are between two rows, so then the columns go first
        boolean upright = false;
        for (int i : order) upright |= Math.abs((p[i][1] - oy + H / 2) % H - H / 2) > .5f;
        int first = upright ? 0 : 1;
        order.sort(
                (a, b) -> {
                    int q = Math.round(p[a][first]) - Math.round(p[b][first]);
                    return q != 0 ? q : Float.compare(p[a][1 - first], p[b][1 - first]);
                });
        tile.setColorFilter(null);
        for (int i : order) {
            float x = p[i][0], y = p[i][1];
            int alpha = 255;
            if (shake != null && shake.i == i) {
                float q = (now - shake.t0) / (float) shake.ms;
                x += Math.sin(q * 20) * W * .05 * (1 - q);
            }
            if (deal != null) {
                float q = clamp((now - deal.t0 - (x - ox + y - oy) / W * 30) / 220f);
                if (q <= 0) continue;
                y -= (1 - q) * (1 - q) * H * .7f;
                alpha = (int) (q * 255);
            }
            float l = lifts[i] = lift(i, i == held, now), z = D * HIGH * l;
            x -= z * LEFT;
            y -= z * UP;
            tile.setAlpha((int) (alpha * under(l)));
            c.drawBitmap(
                    set.face[g.tiles.get(i).face], Math.round(x - pad), Math.round(y - pad), tile);
        }
        for (int i : order) if (lifts[i] > 0 && i != held) over(c, i, p, 0);
        if (held >= 0) { // the held tile is ringed, and so is the pair that would clear if it were
            // let go here
            int n = place();
            int[] pair = n >= 0 ? grid.tryOut(held, Math.max(0, way), n) : null;
            if (pair != null)
                for (int i : pair) if (i != held) ring(c, p[i][0], p[i][1], YELLOW, 1);
            over(c, held, p, pair != null ? YELLOW : GOLD);
        } else if (hint != null) {
            float a = flash(hintAt);
            float[] f = p[hint.i], t = p[hint.j];
            ring(c, f[0], f[1], ORANGE, a);
            ring(c, t[0], t[1], hint.n > 0 ? YELLOW : ORANGE, a);
            if (hint.n > 0) {
                Rules.Tile q = g.tiles.get(hint.i);
                point(c, f, spot(q.x + Slide.DX[hint.d] * hint.n, q.y + Slide.DY[hint.d] * hint.n));
            }
        }
        meeting(c, now);
        if (!anims.isEmpty() || hint != null && now - hintAt < 2700 || now - slideAt < 220)
            postInvalidateOnAnimation();
    }

    /** Whether a tile dx, dy further along lies over this one: in a lower row, or to its right. */
    private boolean covers(float dx, float dy) {
        return dy > H * .9f || dx > W * .5f && dy > -H * .9f;
    }

    /**
     * Draws a tile that is held, and leaves its place where it is seen. The tiles that lie over it
     * at rest still do, so its shadow doesn't fall on them either.
     */
    private void over(Canvas c, int i, float[][] all, int ring) {
        float[] p = all[i];
        List<float[]> front = new ArrayList<>();
        for (float[] q : all)
            if (q != null
                    && q != p
                    && Math.abs(q[0] - p[0]) < 1.6f * W
                    && Math.abs(q[1] - p[1]) < 1.6f * H
                    && covers(q[0] - p[0], q[1] - p[1])) front.add(q);
        raised(c, g.tiles.get(i).face, p[0], p[1], lifts[i], HIGH, ring, front, front);
        p[0] -= D * HIGH * LEFT * lifts[i];
        p[1] -= D * HIGH * UP * lifts[i];
    }

    /** Colors a square of the board. */
    private void cell(Canvas c, int x, int y, int col) {
        float[] p = spot(x, y);
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(col);
        c.drawRect(p[0] + D, p[1] + D, p[0] + D + W, p[1] + D + H, pen);
    }

    /** Lights up a tile's row and column, as far as it can slide each way. */
    private void reach(Canvas c, int i) {
        int x = (int) g.tiles.get(i).x, y = (int) g.tiles.get(i).y;
        cell(c, x, y, 0x59FFFFFF);
        for (int d = 0; d < 4; d++)
            for (int n = 1, r = grid.room(i, d); n <= r; n++)
                cell(c, x + Slide.DX[d] * n, y + Slide.DY[d] * n, 0x59FFFFFF);
    }

    /** An arrow from the middle of one tile's place to another's. */
    private void point(Canvas c, float[] a, float[] b) {
        float x = b[0] + W / 2,
                y = b[1] + H / 2,
                dx = Math.signum(b[0] - a[0]),
                dy = Math.signum(b[1] - a[1]),
                s = W * .24f;
        arrow.rewind();
        arrow.moveTo(a[0] + W / 2, a[1] + H / 2);
        arrow.lineTo(x, y);
        arrow.moveTo(x - (dx + dy) * s, y - (dy + dx) * s);
        arrow.lineTo(x, y);
        arrow.lineTo(x - (dx - dy) * s, y - (dy - dx) * s);
        pen.setStrokeCap(Paint.Cap.ROUND);
        pen.setStrokeJoin(Paint.Join.ROUND);
        pen.setColor(Pen.INK);
        pen.setStrokeWidth(W * .2f);
        c.drawPath(arrow, pen);
        pen.setColor(ORANGE);
        pen.setStrokeWidth(W * .11f);
        c.drawPath(arrow, pen);
        pen.setStrokeCap(Paint.Cap.BUTT);
        pen.setStrokeJoin(Paint.Join.MITER);
    }

    // ---------- touch ----------
    /** Lets go of the tile without playing it. */
    private void let() {
        held = way = lined = -1;
        far = 0;
    }

    /**
     * Remembers where the tiles are, so that they slide from there to wherever they belong next.
     */
    private float[][] before() {
        long now = now();
        float[][] p = new float[g.tiles.size()][];
        for (int i = 0; i < p.length; i++) p[i] = at(i, now);
        return p;
    }

    private void slideFrom(float[][] p) {
        for (int i = 0; i < p.length; i++) {
            Rules.Tile t = g.tiles.get(i);
            float[] q = spot(t.x, t.y);
            slideX[i] = p[i][0] - q[0];
            slideY[i] = p[i][1] - q[1];
        }
        slideAt = now();
        invalidate();
    }

    /** The place the held tile is lined up with, give or take a third of one, or -1 between two. */
    private int near() {
        int n = (int) Math.round(far);
        return way >= 0 && n > 0 && Math.abs(n - far) <= .35 ? n : -1;
    }

    /**
     * How many places the held tile goes when it is let go, or -1 if it clears nothing. A tile that
     * has been slid must have been lined up for a moment: one that is only flicked past doesn't
     * count.
     */
    private int place() {
        if (way < 0) return grid.tryOut(held, 0, 0) != null ? 0 : -1;
        int n = near();
        return n > 0 && now() - linedAt >= STAY && grid.tryOut(held, way, n) != null ? n : -1;
    }

    private void down(float x, float y) {
        if (on.busy || set == null || dealing) return;
        hint = null;
        invalidate();
        if (x < ox || y < oy) return;
        int a = (int) ((x - ox) / W),
                b = (int) ((y - oy) / H),
                q = turned ? b : a,
                r = turned ? a : b;
        if (!grid.in(q, r)) return;
        held = grid.at[r * g.cols + q];
        way = -1;
        far = 0;
        downX = x;
        downY = y;
    }

    private void drag(float x, float y) {
        float mx = x - downX, my = y - downY;
        boolean side =
                way < 0 || far < .3
                        ? Math.abs(mx) > Math.abs(my)
                        : (way < 2) != turned; // it may still turn off near its own place
        if (way < 0 && Math.hypot(mx, my) < 7 * dp) return;
        float m = side ? mx : my;
        way = (side != turned ? 0 : 2) + (m > 0 ? 1 : 0);
        far = Math.min(Math.abs(m) / (side ? W : H), grid.room(held, way));
        invalidate();
        int n = near(), k = n < 0 ? -1 : way * 100 + n;
        if (k != lined) {
            lined = k;
            linedAt = now();
            if (k >= 0) postInvalidateDelayed(STAY + 5);
        }
    }

    private void drop() {
        int i = held, d = Math.max(0, way), n = place(), k = near();
        boolean slid = way >= 0, quick = n < 0 && k > 0 && grid.tryOut(i, d, k) != null;
        float[][] p = before();
        if (n >= 0) {
            play(i, d, n, p);
            return;
        }
        let();
        on.play(Sound.NO);
        if (slid) {
            slideFrom(p);
            if (quick) on.toast("Line the tile up, then let go");
            else if (g.undo.isEmpty()) on.toast("No match there, so the tiles slide back");
        } else {
            anims.removeIf(a -> a.kind == 's');
            anim('s', 320).i = i;
        }
    }

    private void play(int i, int d, int n, float[][] p) {
        let();
        int[] u = grid.play(i, d, n);
        g.undo.add(u);
        save.pairs++;
        Rules.Tile a = g.tiles.get(u[0]);
        meet(p[u[0]], p[u[1]], a.face);
        slideFrom(p);
        on.play(MATCH);
        if (g.left() == 0) {
            on.busy = true;
            on.won();
        } else {
            on.moved();
            check();
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int at = e.getActionIndex();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                let();
                pointer = e.getPointerId(0);
                down(e.getX(), e.getY());
                break;
            case MotionEvent.ACTION_MOVE:
                {
                    int i = e.findPointerIndex(pointer);
                    if (held >= 0 && i >= 0) drag(e.getX(i), e.getY(i));
                    break;
                }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                if (held >= 0 && e.getPointerId(at) == pointer) drop();
                break;
            case MotionEvent.ACTION_CANCEL:
                if (held >= 0) {
                    float[][] p = before();
                    let();
                    slideFrom(p);
                }
                break;
        }
        return true;
    }

    // ---------- buttons ----------
    @Override
    void check() {
        if (g.left() > 0 && grid.moves(false).isEmpty()) {
            on.busy = true;
            on.stuck();
        }
    }

    @Override
    void undo() {
        if (on.busy || held >= 0 || g.undo.isEmpty()) return;
        float[][] p = before();
        Object u = g.undo.remove(g.undo.size() - 1);
        if (u instanceof int[]) {
            grid.undo((int[]) u);
            save.pairs--;
        } else {
            g.tiles = Save.tiles(u);
            grid = new Slide.Grid(g.tiles, g.cols, g.rows);
        }
        hint = null;
        anims.clear();
        slideFrom(p);
        on.moved();
        on.play(Sound.PICK);
    }

    @Override
    void hint() {
        if (on.busy || held >= 0) return;
        hint = Slide.hint(g.tiles, g.cols, g.rows, Math::random);
        if (hint == null) {
            check();
            return;
        }
        hintAt = now();
        on.play(Sound.PICK);
        invalidate();
    }

    @Override
    boolean shuffle() {
        if (on.busy || held >= 0) return false;
        g.undo.add(Slide.copy(g.tiles));
        Slide.reshuffle(g.tiles, g.cols, g.rows, Math::random);
        hint = null;
        anims.clear();
        on.moved();
        dealt();
        return true;
    }
}
