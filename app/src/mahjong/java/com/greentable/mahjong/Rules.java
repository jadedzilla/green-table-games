package com.greentable.mahjong;

import static com.greentable.app.Chance.mix;
import static com.greentable.app.Chance.rng;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.function.IntPredicate;

/**
 * Layouts, dealing and the open-tile rule. Plain Java. A level or day always gives the same board.
 */
final class Rules {
    static final int FACES = 42;

    /** How hard a board is: how many tiles it has, and how many of them look the same. */
    static final int EASY = 0, NORMAL = 1, EXPERT = 2;

    static final String[] HARD = {"Easy", "Normal", "Expert"};

    /** How many pictures there are, for this many pairs. */
    static int kinds(int pairs, int alike) {
        return Math.min(FACES, (pairs + alike - 1) / alike);
    }

    /** The boards of the three ways differ; those of Normal are as they were before the others. */
    static long seed(long n, int hard) {
        return n + (hard == EASY ? 1000003 : hard == EXPERT ? 2000003 : 0);
    }

    /** One tile. Coordinates are half tiles; a tile covers 2x2. */
    static final class Tile {
        double x, y;
        int z, face;
        boolean alive = true;

        Tile(double x, double y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        Tile copy() {
            Tile t = new Tile(x, y, z);
            t.face = face;
            t.alive = alive;
            return t;
        }
    }

    // ---------- layouts ----------
    private interface Keep {
        boolean at(double u, double v, int i, int j);
    }

    private static final class Plan {
        final List<Tile> t = new ArrayList<>();

        Plan block(int z, int c, int r) {
            return block(z, c, r, 0, 0, null);
        }

        Plan block(int z, int c, int r, double dx, double dy, Keep keep) {
            for (int j = 0; j < r; j++)
                for (int i = 0; i < c; i++) {
                    double u = i - (c - 1) / 2.0, v = j - (r - 1) / 2.0;
                    if (keep == null || keep.at(Math.abs(u), Math.abs(v), i, j))
                        t.add(new Tile(2 * (u + dx), 2 * (v + dy), z));
                }
            return this;
        }

        Plan rows(int z, int... w) {
            for (int j = 0; j < w.length; j++) block(z, w[j], 1, 0, j - (w.length - 1) / 2.0, null);
            return this;
        }

        Plan sides(int z, int c, int r, double dx, double dy) {
            return block(z, c, r, -dx, dy, null).block(z, c, r, dx, dy, null);
        }
    }

    static final String[] NAMES = {
        "Stepping Stone",
        "Diamond",
        "Pagoda",
        "Twin Towers",
        "Courtyard",
        "Star",
        "Lantern",
        "Four Gardens",
        "Checkerboard",
        "Great Wall",
        "Bridge",
        "Pyramid",
        "Mountain",
        "Staircase"
    };

    static List<Tile> layout(int n) {
        Plan p = new Plan();
        switch (n) {
            case 0:
                p.rows(0, 4, 6, 6, 4).rows(1, 0, 4, 4, 0).block(2, 2, 1);
                break;
            case 1:
                for (int z = 0; z < 4; z++) {
                    int k = 3 - z;
                    p.block(z, 7, 7, 0, 0, (u, v, i, j) -> u + v <= k);
                }
                break;
            case 2:
                p.rows(0, 2, 4, 2, 3, 4, 5, 8)
                        .rows(1, 0, 2, 2, 1, 2, 3, 6)
                        .rows(2, 0, 0, 0, 0, 1, 1, 2);
                break;
            case 3:
                p.sides(0, 3, 5, 2, 0).sides(1, 2, 4, 2, 0).sides(2, 1, 2, 2, 0);
                break;
            case 4:
                p.block(0, 8, 6, 0, 0, (u, v, i, j) -> u > 2 || v > 1)
                        .block(1, 6, 4, 0, 0, (u, v, i, j) -> u > 2 || v > 1)
                        .block(2, 6, 4, 0, 0, (u, v, i, j) -> u > 2 && v > 1);
                break;
            case 5:
                p.rows(0, 1, 3, 9, 7, 5, 7, 0)
                        .sides(0, 2, 1, 2.5, 3)
                        .rows(1, 0, 1, 7, 5, 3, 5, 0)
                        .rows(2, 0, 0, 3, 3, 1, 0, 0);
                break;
            case 6:
                p.rows(0, 2, 6, 8, 8, 8, 6, 2)
                        .rows(1, 0, 4, 6, 6, 6, 4, 0)
                        .rows(2, 0, 0, 2, 4, 2, 0, 0);
                break;
            case 7:
                for (int y = -2; y <= 2; y += 4)
                    p.sides(0, 4, 3, 2.5, y).sides(1, 3, 2, 2.5, y).sides(2, 2, 1, 2.5, y);
                break;
            case 8:
                p.block(0, 8, 7).block(1, 8, 7, 0, 0, (u, v, i, j) -> (i + j) % 2 == 0);
                break;
            case 9:
                p.rows(0, 9, 7, 9, 9, 7, 9).rows(1, 7, 5, 7, 7, 5, 7).rows(2, 3, 0, 3, 3, 0, 3);
                break;
            case 10:
                p.rows(0, 9, 9, 3, 3, 3, 9, 9)
                        .rows(1, 7, 7, 3, 3, 3, 7, 7)
                        .rows(2, 5, 5, 1, 1, 1, 5, 5)
                        .block(3, 1, 1);
                break;
            case 11:
                p.block(0, 9, 7, 0, 0, (u, v, i, j) -> u + v < 7)
                        .block(1, 7, 5)
                        .block(2, 5, 3)
                        .block(3, 3, 1);
                break;
            case 12:
                p.rows(0, 5, 7, 8, 9, 9, 9, 9)
                        .rows(1, 3, 5, 6, 7, 7, 7, 5)
                        .rows(2, 0, 2, 3, 4, 4, 3, 0)
                        .rows(3, 0, 0, 1, 2, 1, 0, 0);
                break;
            default:
                p.block(0, 8, 7)
                        .block(1, 6, 7, -1, 0, null)
                        .block(2, 4, 7, -2, 0, null)
                        .block(3, 2, 7, -3, 0, null);
        }
        return p.t;
    }

    /** The layouts go from few tiles to many: Easy has the first seven, Expert the last eight. */
    static int layoutFor(int level, int hard) {
        int n = NAMES.length;
        if (hard == EASY) return level <= 7 ? level - 1 : 1 + (int) (level * 5L % 6);
        if (hard == EXPERT) return level <= 8 ? n - 9 + level : n - 6 + (int) (level * 5L % 6);
        return level <= n ? level - 1 : 3 + (int) (level * 5L % (n - 3));
    }

    static int layoutOn(long day, int hard) {
        int n = NAMES.length;
        return hard == EASY
                ? 1 + (int) (day % 6)
                : hard == EXPERT ? n - 6 + (int) (day % 6) : 4 + (int) (day % (n - 4));
    }

    // ---------- which tiles are open ----------
    /** For each tile, the tiles above it and touching its left and right sides. */
    static final class Links {
        final int[][] up, left, right;

        Links(List<Tile> T, boolean everything) {
            int n = T.size();
            up = new int[n][];
            left = new int[n][];
            right = new int[n][];
            int[] b = new int[n];
            for (int side = 0; side < 3; side++)
                for (int i = 0; i < n; i++) {
                    Tile a = T.get(i);
                    int k = 0;
                    for (int j = 0; j < n; j++) {
                        Tile o = T.get(j);
                        if (i == j || !(everything || o.alive) || Math.abs(a.y - o.y) >= 2)
                            continue;
                        double dx = o.x - a.x;
                        int at =
                                o.z > a.z && Math.abs(dx) < 2
                                        ? 0
                                        : o.z != a.z
                                                ? -1
                                                : dx <= -2 && dx > -3
                                                        ? 1
                                                        : dx >= 2 && dx < 3 ? 2 : -1;
                        if (at == side) b[k++] = j;
                    }
                    (side == 0 ? up : side == 1 ? left : right)[i] = Arrays.copyOf(b, k);
                }
        }

        private static boolean any(int[] a, IntPredicate alive) {
            for (int j : a) if (alive.test(j)) return true;
            return false;
        }

        boolean open(int i, IntPredicate alive) {
            return !any(up[i], alive) && !(any(left[i], alive) && any(right[i], alive));
        }
    }

    // ---------- dealing ----------
    /**
     * Takes the board apart two open tiles at a time. The order found is a full solution, or null.
     */
    static List<int[]> peel(List<Tile> T, DoubleSupplier r) {
        Links n = new Links(T, false);
        for (int tries = 0; tries < 150; tries++) {
            LinkedHashSet<Integer> left = new LinkedHashSet<>();
            List<int[]> out = new ArrayList<>();
            for (int i = 0; i < T.size(); i++) if (T.get(i).alive) left.add(i);
            while (!left.isEmpty()) {
                List<Integer> f = new ArrayList<>();
                for (int i : left) if (n.open(i, left::contains)) f.add(i);
                mix(f, r);
                if (f.size() < 2) break;
                highFirst(f, T, r);
                out.add(new int[] {f.get(0), f.get(1)});
                left.remove(f.get(0));
                left.remove(f.get(1));
            }
            if (left.isEmpty()) return out;
        }
        return null;
    }

    private static double compare(List<Tile> T, int a, int b, DoubleSupplier r) {
        return T.get(b).z - T.get(a).z + (r.getAsDouble() - .5) * 3;
    }

    /**
     * Higher tiles first, with some chance mixed in. Written out rather than using sort(): the
     * comparison is random,
     * which sort() may reject, and these steps keep the boards the same as they have always been.
     */
    private static void highFirst(List<Integer> f, List<Tile> T, DoubleSupplier r) {
        int n = f.size(), run = 1;
        if (n > 15) { // longer lists first keep whatever run is already in order
            boolean down = compare(T, f.get(1), f.get(0), r) < 0;
            run = 2;
            while (run < n && compare(T, f.get(run), f.get(run - 1), r) < 0 == down) run++;
            if (down) java.util.Collections.reverse(f.subList(0, run));
        }
        for (int s = run; s < n; s++) {
            int p = f.get(s), lo = 0, hi = s;
            while (lo < hi) {
                int m = (lo + hi) >> 1;
                if (compare(T, p, f.get(m), r) < 0) hi = m;
                else lo = m + 1;
            }
            f.remove(s);
            f.add(lo, p);
        }
    }

    private static double span(List<Tile> T, boolean x) {
        double a = 1e9, b = -1e9;
        for (Tile t : T) {
            double v = x ? t.x : t.y;
            a = Math.min(a, v);
            b = Math.max(b, v);
        }
        return b - a;
    }

    /**
     * A board for this way of playing; the first few in Normal are a bit easier. In Easy it is the
     * most forgiving one of several, and in Expert the one where a wrong pair does the most harm.
     */
    static List<Tile> deal(int layout, long seed, int hard, boolean first, boolean tall) {
        if (hard == NORMAL) return deal(layout, seed, first ? 3 : 2, tall);
        List<Tile> best = null;
        int most = -1;
        DoubleSupplier r = rng(seed);
        for (int k = 0; k < 8; k++) {
            List<Tile> T = deal(layout, seed + k * 10007, hard == EASY ? 4 : 2, tall);
            int fits = 0;
            for (int i = 0; i < 12; i++) if (luck(Slide.copy(T), r) == (hard == EASY)) fits++;
            if (fits > most) {
                most = fits;
                best = T;
            }
        }
        return best;
    }

    /** Clears open pairs by chance; whether that emptied the board. */
    static boolean luck(List<Tile> T, DoubleSupplier r) {
        Links n = new Links(T, true);
        IntPredicate alive = i -> T.get(i).alive;
        for (int left = T.size(); ; left -= 2) {
            List<Integer> open = new ArrayList<>();
            List<int[]> can = new ArrayList<>();
            for (int i = 0; i < T.size(); i++)
                if (alive.test(i) && n.open(i, alive)) {
                    for (int j : open)
                        if (T.get(j).face == T.get(i).face) can.add(new int[] {i, j});
                    open.add(i);
                }
            if (can.isEmpty()) return left == 0;
            for (int i : can.get((int) (r.getAsDouble() * can.size()))) T.get(i).alive = false;
        }
    }

    private static List<Tile> deal(int layout, long seed, int alike, boolean tall) {
        List<Tile> T = layout(layout);
        if (tall && span(T, true) > span(T, false))
            for (Tile t : T) {
                double x = t.x;
                t.x = t.y;
                t.y = x;
            }
        DoubleSupplier r = rng(seed);
        List<int[]> order = peel(T, r);
        int kinds = kinds(order.size(), alike);
        List<Integer> use = new ArrayList<>(), bag = new ArrayList<>();
        for (int i = 0; i < FACES; i++) use.add(i);
        mix(use, r);
        for (int i = 0; i < order.size(); i++) bag.add(use.get(i % kinds));
        place(T, order, mix(bag, r));
        return T;
    }

    private static void place(List<Tile> T, List<int[]> order, List<Integer> bag) {
        for (int i = 0; i < order.size(); i++) {
            int[] p = order.get(i);
            T.get(p[0]).face = T.get(p[1]).face = bag.get(i);
        }
    }

    static void reshuffle(List<Tile> T, DoubleSupplier r) {
        List<Tile> live = new ArrayList<>();
        List<Integer> bag = new ArrayList<>();
        boolean[] odd = new boolean[FACES];
        for (Tile t : T)
            if (t.alive) {
                live.add(t);
                if (odd[t.face]) bag.add(t.face);
                odd[t.face] = !odd[t.face];
            }
        mix(bag, r);
        List<int[]> o = peel(T, r);
        if (o == null) { // the remaining stack can't be solved in any order: lay the tiles out flat
            double x0 = 1e9, x1 = -1e9, y0 = 1e9, y1 = -1e9;
            for (Tile t : T) {
                x0 = Math.min(x0, t.x);
                x1 = Math.max(x1, t.x);
                y0 = Math.min(y0, t.y);
                y1 = Math.max(y1, t.y);
            }
            int s = live.size(), per = s > 24 ? 8 : s > 8 ? 6 : 4, rows = (s + per - 1) / per;
            for (int i = 0; i < s; i++) {
                int j = i / per, n = Math.min(per, s - j * per);
                Tile t = live.get(i);
                t.x = (x0 + x1) / 2 + 2 * (i % per) - (n - 1);
                t.y = (y0 + y1) / 2 + 2 * j - (rows - 1);
                t.z = 0;
            }
            o = peel(T, r);
        }
        place(T, o, bag);
    }
}
