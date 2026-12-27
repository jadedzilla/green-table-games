package com.greentable.mahjong;

import com.greentable.app.FakePrefs;

import java.util.*;

/**
 * Prints the sliding game's boards for check.sh. Clears each one by the hints, undoes it all again,
 * and tries shuffles and saves on the way.
 */
public class Slides {
    static void must(boolean ok, String what) {
        if (!ok) throw new Error(what);
    }

    static String show(List<Rules.Tile> T) {
        StringBuilder b = new StringBuilder();
        for (Rules.Tile t : T)
            b.append(' ')
                    .append((int) t.x)
                    .append(',')
                    .append((int) t.y)
                    .append(',')
                    .append(t.face)
                    .append(t.alive ? "" : "x");
        return b.toString();
    }

    static void sound(Save.Game g) {
        Set<Integer> seen = new HashSet<>();
        int[] n = new int[Rules.FACES];
        for (Rules.Tile t : g.tiles) {
            must(t.x >= 0 && t.y >= 0 && t.x < g.cols && t.y < g.rows, "off the board");
            if (!t.alive) continue;
            must(seen.add((int) (t.y * g.cols + t.x)), "two tiles in one place");
            n[t.face]++;
        }
        for (int k : n) must(k % 2 == 0, "odd tile");
    }

    static Save.Game again(Save.Game g, int hard) {
        FakePrefs p = new FakePrefs("{}");
        Save s = new Save(p.prefs);
        s.slide = true;
        s.hard = hard;
        s.level(7);
        s.now(false, g);
        s.save();
        Save q = new Save(p.prefs);
        must(q.slide && q.hard == hard && q.level() == 7 && q.now(false) != null, "save");
        must(q.now(true) == null, "two games");
        for (int h = 0; h < 6; h++) {
            q.slide = h > 2;
            q.hard = h % 3;
            boolean it = q.slide && q.hard == hard;
            must((q.level() == 7) == it && (q.now(false) != null) == it, "mixed up");
        }
        q.slide = true;
        q.hard = hard;
        Save.Game h = q.now(false);
        must(
                show(h.tiles).equals(show(g.tiles))
                        && h.undo.size() == g.undo.size()
                        && h.cols == g.cols
                        && h.slide()
                        && !h.daily(),
                "saving");
        return h;
    }

    /** A tile that is only pushed into line with its match stays, and so does its match. */
    static void onlyTheSlid() {
        List<Rules.Tile> T = new ArrayList<>();
        int[][] at = {{0, 0, 1}, {1, 0, 2}, {2, 1, 2}, {3, 1, 1}};
        for (int[] p : at) {
            Rules.Tile t = new Rules.Tile(p[0], p[1], 0);
            t.face = p[2];
            T.add(t);
        }
        String was = show(T);
        Slide.Grid g = new Slide.Grid(T, 4, 2);
        must(g.play(0, 1, 1) == null && show(T).equals(was), "a pushed tile cleared");
        int[] u = g.play(1, 1, 1);
        must(u != null && u[0] == 1 && u[1] == 2, "the tile itself didn't");
    }

    public static void main(String[] a) {
        onlyTheSlid();
        int h = Integer.parseInt(a[0]);
        long slowDeal = 0, slowHint = 0;
        int lucky = 0, most = 0;
        Random r = new Random(4);
        int won = 0, all = 0, shuffled = 0, stray = 0;
        for (int n = 1; n <= 330; n++) {
            boolean daily = n > 300;
            int[] z = daily ? Slide.sizeOn(20270100 + n - 300, h) : Slide.sizeFor(n, h);
            long seed = daily ? (20270100 + n - 300) * 3L : n * 7919L + 5, t0 = System.nanoTime();
            Save.Game g = new Save.Game();
            g.mode = "slide";
            g.key = "" + n;
            g.name = "Level " + n;
            g.cols = z[0];
            g.rows = z[1];
            g.tiles = Slide.deal(z, Rules.seed(seed, h), h, !daily && n < 4);
            if (n > 20) slowDeal = Math.max(slowDeal, System.nanoTime() - t0);
            most = Math.max(most, g.tiles.size());
            if (Slide.runs(new Slide.Grid(Slide.copy(g.tiles), z[0], z[1]), r::nextDouble)) lucky++;
            String first = show(g.tiles);
            if (!daily) {
                Save s = new Save(new FakePrefs("{}").prefs);
                s.slide = true;
                s.hard = h;
                s.level(n);
                must(show(s.open(false, false, true).tiles).equals(first), "level");
            }
            System.out.println(n + first);
            all++;
            Slide.Grid q = new Slide.Grid(g.tiles, g.cols, g.rows);
            for (int k = 0; ; k++) {
                sound(g);
                if (g.left() == 0) {
                    won++;
                    break;
                }
                if (k % 9 == 4) {
                    g = again(g, h);
                    q = new Slide.Grid(g.tiles, g.cols, g.rows);
                }
                // a slide that clears nothing must leave everything as it was
                int i = r.nextInt(g.tiles.size()), d = r.nextInt(4);
                if (g.tiles.get(i).alive) {
                    int far = q.room(i, d);
                    if (far > 0) {
                        int go = 1 + r.nextInt(far);
                        if (q.tryOut(i, d, go) == null) {
                            String was = show(g.tiles);
                            must(
                                    q.play(i, d, go) == null && show(g.tiles).equals(was),
                                    "stray slide");
                            stray++;
                        }
                    }
                }
                long t1 = System.nanoTime();
                Slide.Move m = Slide.hint(g.tiles, g.cols, g.rows, r::nextDouble);
                if (n > 20) slowHint = Math.max(slowHint, System.nanoTime() - t1);
                if (m == null || n % 10 == 0 && k == 5) {
                    g.undo.add(Slide.copy(g.tiles));
                    Slide.reshuffle(g.tiles, g.cols, g.rows, r::nextDouble);
                    shuffled++;
                    m = Slide.hint(g.tiles, g.cols, g.rows, r::nextDouble);
                    must(m != null, "a shuffle without a match");
                }
                int[] u = q.play(m.i, m.d, m.n);
                must(u != null && u[0] == m.i && u[1] == m.j, "hint");
                g.undo.add(u);
            }
            while (!g.undo.isEmpty()) {
                Object u = g.undo.remove(g.undo.size() - 1);
                if (u instanceof int[]) q.undo((int[]) u);
                else {
                    g.tiles = Save.tiles(u);
                    q = new Slide.Grid(g.tiles, g.cols, g.rows);
                }
                sound(g);
            }
            must(show(g.tiles).equals(first), "undo");
        }
        System.err.println(
                "Slide "
                        + Rules.HARD[h]
                        + ": "
                        + won
                        + " of "
                        + all
                        + " boards cleared by the hints and undone, "
                        + shuffled
                        + " shuffles, "
                        + stray
                        + " slides without a match; up to "
                        + most
                        + " tiles; "
                        + lucky
                        + " cleared by sliding at random; slowest deal "
                        + slowDeal / 1000000
                        + " ms, hint "
                        + slowHint / 1000000
                        + " ms");
        if (won < all) System.exit(1);
    }
}
