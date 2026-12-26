package com.greentable.mahjong;

import android.graphics.Canvas;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.view.MotionEvent;

import com.greentable.app.Sound;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The table for stacked tiles: draws the tiles, plays the animations and turns taps into moves. */
final class BoardView extends Table {
    private Rules.Links links;
    private final List<Integer> order = new ArrayList<>();
    private int sel = -1;
    private int[] hint;
    private long hintAt;
    private float ox, oy;
    private final float[] lifts;
    private final PorterDuffColorFilter shade =
            new PorterDuffColorFilter(0x850A1E22, PorterDuff.Mode.SRC_ATOP);

    BoardView(MainActivity on, Save save, Save.Game g) {
        super(on, save, g);
        lifts = new float[g.tiles.size()];
        relink();
    }

    private boolean open(int i) {
        return links.open(i, this::alive);
    }

    private void relink() {
        links = new Rules.Links(g.tiles, true);
        order.clear();
        for (int i = 0; i < g.tiles.size(); i++) order.add(i);
        Collections.sort(
                order,
                (a, b) -> {
                    Rules.Tile p = g.tiles.get(a), q = g.tiles.get(b);
                    return p.z != q.z ? p.z - q.z : Double.compare(p.x + p.y, q.x + q.y);
                });
    }

    // ---------- size ----------
    @Override
    void fit() {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        // board bounds in tile widths, including the lean of the upper layers
        double m = (w < 600 * dp ? 5 : 12) * dp,
                k = TileArt.DEPTH,
                q = 4 / 3.0,
                x0 = 1e9,
                x1 = -1e9,
                y0 = 1e9,
                y1 = -1e9;
        for (Rules.Tile t : g.tiles) {
            double x = t.x / 2 - t.z * k, y = t.y / 2 * q - t.z * k;
            x0 = Math.min(x0, x);
            x1 = Math.max(x1, x);
            y0 = Math.min(y0, y);
            y1 = Math.max(y1, y);
        }
        double bw = x1 - x0 + 1 + k, bh = y1 - y0 + q + k;
        W =
                Math.max(
                        8,
                        (float)
                                Math.floor(
                                        Math.min(
                                                Math.min((w - 2 * m) / bw, (h - 2 * m) / bh),
                                                125 * dp)));
        H = W * 4 / 3;
        D = W * TileArt.DEPTH;
        ox = (float) ((w - bw * W) / 2 - x0 * W);
        oy = (float) ((h - bh * W) / 2 - y0 * W);
        restyle();
    }

    float[] at(int i) {
        Rules.Tile t = g.tiles.get(i);
        return new float[] {
            (float) (ox + t.x / 2 * W - t.z * D), (float) (oy + t.y / 2 * H - t.z * D)
        };
    }

    // ---------- drawing ----------
    @Override
    protected void onDraw(Canvas c) {
        if (set == null || dealing) return;
        long now = now();
        int pad = TileArt.pad(W);
        Anim deal = null, shake = null;
        anims.removeIf(a -> now >= a.t0 + a.ms);
        for (Anim a : anims)
            if (a.kind == 'd') deal = a;
            else if (a.kind == 's') shake = a;
        for (int i : order) {
            lifts[i] = 0;
            if (!alive(i)) continue;
            Rules.Tile t = g.tiles.get(i);
            float[] p = at(i);
            float x = p[0], y = p[1];
            int alpha = 255;
            if (shake != null && shake.i == i) {
                float q = (now - shake.t0) / (float) shake.ms;
                x += Math.sin(q * 20) * W * .05 * (1 - q);
            }
            if (deal != null) {
                float q = clamp((float) ((now - deal.t0 - t.z * 110 - (t.x + t.y + 16) * 6) / 220));
                if (q <= 0) continue;
                y -= (1 - q) * (1 - q) * H * .7f;
                alpha = (int) (q * 255);
            }
            boolean s = i == sel, h = hint != null && (hint[0] == i || hint[1] == i);
            float l = lifts[i] = lift(i, s, now);
            boolean still = l == 0 || l == 1;
            x -= D * LEFT * l;
            y -= D * UP * l;
            tile.setAlpha((int) (alpha * under(l)));
            tile.setColorFilter(save.dim && !s && !open(i) ? shade : null);
            c.drawBitmap(
                    set.face[t.face],
                    still ? Math.round(x - pad) : x - pad,
                    still ? Math.round(y - pad) : y - pad,
                    tile);
            if (h) ring(c, x, y, ORANGE, flash(hintAt));
        }
        for (int i : order) if (lifts[i] > 0 && i != sel) over(c, i);
        if (sel >= 0 && lifts[sel] > 0) over(c, sel);
        meeting(c, now);
        if (!anims.isEmpty() || hint != null && now - hintAt < 2700) postInvalidateOnAnimation();
    }

    /** Draws a chosen tile where it has risen to, over the tiles it covers. */
    private void over(Canvas c, int i) {
        float[] p = at(i);
        boolean h = hint != null && (hint[0] == i || hint[1] == i);
        int z = g.tiles.get(i).z;
        List<float[]> front = new ArrayList<>(), higher = new ArrayList<>();
        for (int j : order)
            if (j != i && alive(j) && g.tiles.get(j).z >= z) {
                float[] q = at(j);
                float lean = (g.tiles.get(j).z - z) * D;
                if (Math.abs(q[0] - p[0]) < 1.6f * W && Math.abs(q[1] - p[1]) < 1.6f * H) {
                    boolean f = before(q[0] + lean - p[0], q[1] + lean - p[1]);
                    q[0] -= D * LEFT * lifts[j];
                    q[1] -= D * UP * lifts[j];
                    if (f) front.add(q);
                    if (lean > 0) higher.add(q);
                }
            }
        raised(c, g.tiles.get(i).face, p[0], p[1], lifts[i], 1, h ? 0 : GOLD, front, higher);
    }

    // ---------- playing ----------
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) tap(e.getX(), e.getY());
        return true;
    }

    private void tap(float x, float y) {
        if (on.busy || set == null) return;
        int hit = -1;
        for (int i : order)
            if (alive(i)) {
                float[] p = at(i);
                if (x >= p[0] && x <= p[0] + W + D * .6f && y >= p[1] && y <= p[1] + H + D * .6f)
                    hit = i;
            }
        if (sel >= 0) {
            float[] p = at(sel);
            float u = D * LEFT, v = D * UP;
            if (x >= p[0] - u && x <= p[0] - u + W && y >= p[1] - v && y <= p[1] - v + H) hit = sel;
        } // the chosen tile lies over the others
        hint = null;
        invalidate();
        if (hit < 0) sel = -1;
        else if (!open(hit)) {
            on.play(Sound.NO);
            anims.removeIf(a -> a.kind == 's');
            anim('s', 320).i = hit;
        } else if (hit == sel) sel = -1;
        else if (sel >= 0 && g.tiles.get(sel).face == g.tiles.get(hit).face) match(sel, hit);
        else {
            sel = hit;
            on.play(Sound.PICK);
        }
    }

    private void match(int a, int b) {
        float[] p = at(a);
        float l = lift(a, true, now());
        p[0] -= D * LEFT * l;
        p[1] -= D * UP * l;
        meet(p, at(b), g.tiles.get(a).face);
        g.tiles.get(a).alive = g.tiles.get(b).alive = false;
        g.undo.add(new int[] {a, b});
        sel = -1;
        save.pairs++;
        on.play(MATCH);
        if (g.left() == 0) {
            on.busy = true;
            on.won();
        } else {
            on.moved();
            check();
        }
    }

    private List<int[]> pairs() {
        List<int[]> o = new ArrayList<>();
        for (int n = 0; n < order.size(); n++) {
            int i = order.get(n);
            if (alive(i) && open(i))
                for (int m = 0; m < n; m++) {
                    int j = order.get(m);
                    if (alive(j) && g.tiles.get(i).face == g.tiles.get(j).face && open(j))
                        o.add(new int[] {j, i});
                }
        }
        return o;
    }

    @Override
    void check() {
        if (g.left() > 0 && pairs().isEmpty()) {
            on.busy = true;
            on.stuck();
        }
    }

    @Override
    void undo() {
        if (on.busy || g.undo.isEmpty()) return;
        Object u = g.undo.remove(g.undo.size() - 1);
        if (u instanceof int[]) {
            for (int i : (int[]) u) g.tiles.get(i).alive = true;
            save.pairs--;
        } else g.tiles = Save.tiles(u);
        sel = -1;
        hint = null;
        anims.clear();
        relink();
        on.moved();
        on.play(Sound.PICK);
        invalidate();
    }

    @Override
    void hint() {
        if (on.busy) return;
        List<int[]> o = pairs();
        if (o.isEmpty()) {
            check();
            return;
        }
        o.sort((p, q) -> height(q) - height(p));
        sel = -1;
        hint = o.get(0);
        hintAt = now();
        on.play(Sound.PICK);
        invalidate();
    }

    private int height(int[] p) {
        return g.tiles.get(p[0]).z + g.tiles.get(p[1]).z;
    }

    @Override
    boolean shuffle() {
        if (on.busy) return false;
        List<Rules.Tile> old = new ArrayList<>();
        for (Rules.Tile t : g.tiles) old.add(t.copy());
        g.undo.add(old);
        Rules.reshuffle(g.tiles, Math::random);
        sel = -1;
        hint = null;
        anims.clear();
        relink();
        on.moved();
        dealt();
        return true;
    }
}
