package com.greentable.catdoku;

import com.greentable.app.Chance;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.DoubleSupplier;

/**
 * One cat in every row, every column and every color, and no two cats touch, not even at the
 * corners. Squares are numbered row by row. Plain Java.
 */
final class Rules {
    static final int EMPTY = 0, CROSS = 1, CAT = 2;

    /** A board: its size, each square's color, and where the cats are, row by row. */
    static final class Board {
        final int n;
        final int[] color, cats;

        Board(int n, int[] color, int[] cats) {
            this.n = n;
            this.color = color;
            this.cats = cats;
        }

        boolean cat(int q) {
            return cats[q / n] == q % n;
        }
    }

    /** How big a level is: they grow for a while, then vary. */
    static int size(int level) {
        return level < 3
                ? 5
                : level < 7
                        ? 6
                        : level < 15 ? 7 : level < 30 ? 8 : new int[] {8, 9, 9, 10}[level % 4];
    }

    /** Do two squares rule each other out? */
    static boolean clash(Board b, int p, int q) {
        int r = p / b.n, c = p % b.n, s = q / b.n, d = q % b.n;
        return p != q
                && (r == s
                        || c == d
                        || b.color[p] == b.color[q]
                        || Math.abs(r - s) < 2 && Math.abs(c - d) < 2);
    }

    // ---------- making a board ----------
    /** Always the same board for a seed. It has one answer, which can be found without guessing. */
    static Board make(int n, long seed) {
        DoubleSupplier r = Chance.rng(seed);
        while (true) {
            int[] cats = new int[n];
            if (!place(cats, 0, 0, r)) continue;
            Board b = new Board(n, grow(cats, r), cats);
            if (settle(b, r) && solve(b)) return b;
        }
    }

    private static boolean place(int[] cats, int row, int used, DoubleSupplier r) {
        int n = cats.length;
        if (row == n) return true;
        List<Integer> c = new ArrayList<>();
        for (int i = 0; i < n; i++)
            if ((used >> i & 1) == 0 && (row == 0 || Math.abs(cats[row - 1] - i) > 1)) c.add(i);
        for (int i : Chance.mix(c, r)) {
            cats[row] = i;
            if (place(cats, row + 1, used | 1 << i, r)) return true;
        }
        return false;
    }

    private static int[] beside(int q, int n) {
        int[] o = new int[4];
        int k = 0;
        if (q >= n) o[k++] = q - n;
        if (q % n > 0) o[k++] = q - 1;
        if (q % n < n - 1) o[k++] = q + 1;
        if (q < n * (n - 1)) o[k++] = q + n;
        return Arrays.copyOf(o, k);
    }

    /** Every color starts at a cat and spreads; some are kept small, which gives a way in. */
    private static int[] grow(int[] cats, DoubleSupplier r) {
        int n = cats.length;
        int[] color = new int[n * n];
        double[] push = new double[n];
        Arrays.fill(color, -1);
        List<Integer> names = new ArrayList<>();
        for (int i = 0; i < n; i++) names.add(i);
        Chance.mix(names, r);
        for (int i = 0; i < n; i++) {
            color[i * n + cats[i]] = names.get(i);
            push[i] = .15 + r.getAsDouble() * r.getAsDouble();
        }
        for (int left = n * n - n; left > 0; ) {
            double sum = 0;
            List<int[]> can = new ArrayList<>();
            for (int q = 0; q < n * n; q++)
                if (color[q] < 0)
                    for (int p : beside(q, n))
                        if (color[p] >= 0) {
                            can.add(new int[] {q, color[p]});
                            sum += push[color[p]];
                        }
            double x = r.getAsDouble() * sum;
            int[] pick = can.get(can.size() - 1);
            for (int[] c : can)
                if ((x -= push[c[1]]) < 0) {
                    pick = c;
                    break;
                }
            color[pick[0]] = pick[1];
            left--;
        }
        return color;
    }

    /** Changes squares' colors until no other answer is left. */
    private static boolean settle(Board b, DoubleSupplier r) {
        int n = b.n;
        for (int t = 0; t < 60; t++) {
            int[] o = new int[n];
            if (!other(b, o, 0, 0, 0)) return true;
            List<int[]> can = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                int q = i * n + o[i];
                if (b.cat(q)) continue;
                for (int p : beside(q, n))
                    if (b.color[p] != b.color[q] && whole(b, q)) can.add(new int[] {q, b.color[p]});
            }
            if (can.isEmpty()) return false;
            int[] c = can.get((int) (r.getAsDouble() * can.size()));
            b.color[c[0]] = c[1];
        }
        return false;
    }

    /** Does the square's color stay in one piece without it? */
    private static boolean whole(Board b, int q) {
        int n = b.n, c = b.color[q], all = 0, start = -1;
        for (int i = 0; i < n * n; i++)
            if (i != q && b.color[i] == c) {
                all++;
                start = i;
            }
        if (all == 0) return false;
        boolean[] seen = new boolean[n * n];
        int[] todo = new int[n * n];
        int k = 0, got = 0;
        todo[k++] = start;
        seen[start] = seen[q] = true;
        while (k > 0) {
            int p = todo[--k];
            got++;
            for (int s : beside(p, n))
                if (!seen[s] && b.color[s] == c) {
                    seen[s] = true;
                    todo[k++] = s;
                }
        }
        return got == all;
    }

    /** Finds an answer other than the board's own. */
    private static boolean other(Board b, int[] o, int row, int cols, int colors) {
        int n = b.n;
        if (row == n) return !Arrays.equals(o, b.cats);
        for (int c = 0; c < n; c++) {
            int k = b.color[row * n + c];
            if ((cols >> c & 1) == 0
                    && (colors >> k & 1) == 0
                    && (row == 0 || Math.abs(o[row - 1] - c) > 1)) {
                o[row] = c;
                if (other(b, o, row + 1, cols | 1 << c, colors | 1 << k)) return true;
            }
        }
        return false;
    }

    // ---------- working it out ----------
    /**
     * One step of reasoning: a cat, or squares to cross out; the squares that show why; and the
     * reason in words.
     */
    static final class Step {
        final boolean cat;
        final List<Integer> squares, why;
        final String text;

        Step(boolean cat, List<Integer> squares, List<Integer> why, String text) {
            this.cat = cat;
            this.squares = squares;
            this.why = why;
            this.text = text;
        }
    }

    /** All rows, columns and colors, each as its squares, in that order. */
    static List<List<Integer>> groups(Board b) {
        int n = b.n;
        List<List<Integer>> g = new ArrayList<>();
        for (int i = 0; i < 3 * n; i++) g.add(new ArrayList<>());
        for (int q = 0; q < n * n; q++) {
            g.get(q / n).add(q);
            g.get(n + q % n).add(q);
            g.get(2 * n + b.color[q]).add(q);
        }
        return g;
    }

    private static String kind(int group, int n) {
        return group < n ? "row" : group < 2 * n ? "column" : "color";
    }

    /** The easiest next step from what is on the board, or null. */
    static Step step(Board b, int[] marks) {
        int n = b.n;
        boolean[] free = new boolean[n * n];
        for (int q = 0; q < n * n; q++) {
            free[q] = marks[q] == EMPTY;
            for (int p = 0; free[q] && p < n * n; p++)
                if (marks[p] == CAT && clash(b, p, q)) free[q] = false;
        }
        List<List<Integer>> all = groups(b), open = new ArrayList<>();
        boolean[] done = new boolean[3 * n];
        for (int g = 0; g < 3 * n; g++) {
            List<Integer> o = new ArrayList<>();
            for (int q : all.get(g)) {
                if (marks[q] == CAT) done[g] = true;
                if (free[q]) o.add(q);
            }
            open.add(o);
        }
        for (int g = 0; g < 3 * n; g++) {
            int k = (g + 2 * n) % (3 * n);
            if (!done[k] && open.get(k).size() == 1)
                return new Step(
                        true,
                        open.get(k),
                        all.get(k),
                        "There is only one place left for a cat in this " + kind(k, n));
        }
        // some colors that fit in as many rows or columns, or the other way about
        for (int size = 1; size <= (n + 1) / 2; size++)
            for (int way = 0; way < 4; way++) {
                boolean byColor = way < 2;
                int side = way % 2 * n, from = byColor ? 2 * n : side, to = byColor ? side : 2 * n;
                int[] mask = new int[n];
                for (int i = 0; i < n; i++)
                    if (!done[from + i])
                        for (int q : open.get(from + i))
                            mask[i] |= 1 << (byColor ? side == 0 ? q / n : q % n : b.color[q]);
                for (int set = 1; set < 1 << n; set++) {
                    if (Integer.bitCount(set) != size) continue;
                    int hit = 0;
                    boolean ok = true;
                    for (int i = 0; i < n; i++)
                        if ((set >> i & 1) != 0) {
                            if (done[from + i]) ok = false;
                            hit |= mask[i];
                        }
                    if (!ok || Integer.bitCount(hit) != size) continue;
                    List<Integer> out = new ArrayList<>(), why = new ArrayList<>();
                    for (int i = 0; i < n; i++)
                        if ((hit >> i & 1) != 0)
                            for (int q : open.get(to + i))
                                if ((set >> (byColor ? b.color[q] : side == 0 ? q / n : q % n) & 1)
                                        == 0) out.add(q);
                    if (out.isEmpty()) continue;
                    for (int i = 0; i < n; i++)
                        if ((set >> i & 1) != 0) why.addAll(open.get(from + i));
                    String line = side == 0 ? "row" : "column";
                    return new Step(
                            false,
                            out,
                            why,
                            byColor
                                    ? size == 1
                                            ? "This color's cat has to be in this " + line
                                            : "These "
                                                    + size
                                                    + " colors need these "
                                                    + size
                                                    + " "
                                                    + line
                                                    + "s to themselves"
                                    : size == 1
                                            ? "This " + line + "'s cat has to be this color"
                                            : "These "
                                                    + size
                                                    + " "
                                                    + line
                                                    + "s need these "
                                                    + size
                                                    + " colors to themselves");
                }
            }
        // a cat here would leave some row, column or color without a place
        for (int i = 0; i < 3 * n; i++) {
            int g = (i + 2 * n) % (3 * n);
            if (done[g] || open.get(g).isEmpty()) continue;
            List<Integer> out = new ArrayList<>();
            for (int q = 0; q < n * n; q++)
                if (free[q] && !open.get(g).contains(q)) {
                    boolean every = true;
                    for (int p : open.get(g))
                        if (!clash(b, p, q)) {
                            every = false;
                            break;
                        }
                    if (every) out.add(q);
                }
            if (!out.isEmpty())
                return new Step(
                        false,
                        out,
                        open.get(g),
                        "A cat here would leave no place in this " + kind(g, n));
        }
        return null;
    }

    /** Can the board be finished by reasoning alone? */
    static boolean solve(Board b) {
        int[] m = new int[b.n * b.n];
        int cats = 0;
        for (Step s; (s = step(b, m)) != null; )
            for (int q : s.squares) {
                m[q] = s.cat ? CAT : CROSS;
                if (s.cat && ++cats == b.n) return true;
            }
        return false;
    }
}
