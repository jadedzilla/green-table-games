package com.greentable.spider;

import com.greentable.app.Chance;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Spider's deals, moves and hints. Plain Java. */
final class Rules {
    private Rules() {}

    static final class Card {
        final int rank, suit, id;
        boolean up;

        Card(int rank, int suit, boolean up, int id) {
            this.rank = rank;
            this.suit = suit;
            this.up = up;
            this.id = id;
        }
    } // rank 1-13, suit 0-3

    /** A finished run that left column i, and whether that turned a card over. */
    static final class Sweep {
        final int i;
        final boolean up;

        Sweep(int i, boolean up) {
            this.i = i;
            this.up = up;
        }
    }

    /** One step that can be undone: n cards from one column to another, or a new row. */
    static final class Step {
        boolean deal, up;
        int from, to, n;
        final List<Sweep> swept = new ArrayList<>();
    }

    static final class Game {
        List<List<Card>> cols = new ArrayList<>(),
                stock = new ArrayList<>(),
                done = new ArrayList<>();
        final List<Step> undo = new ArrayList<>();
        String slot, key, name;
        int suits;

        boolean daily() {
            return slot.equals("daily");
        }
    }

    // ---------- deals. Every number on the list is a deal that tools/spider/solve.cpp has won
    // ----------
    private static final Map<Integer, long[]> SEEDS = new HashMap<>();

    /** Each line: number of suits, then the deals for it. */
    static void loadDeals(List<String> lines) {
        for (String s : lines) {
            long[] n = Arrays.stream(s.split(" ")).mapToLong(Long::parseLong).toArray();
            SEEDS.put((int) n[0], Arrays.copyOfRange(n, 1, n.length));
        }
    }

    static long levelSeed(int suits, int n) {
        long[] l = SEEDS.get(suits);
        return l[(n - 1) % l.length];
    }

    static long dailySeed(int suits, String day) {
        long[] l = SEEDS.get(suits);
        return l[(int) ((LocalDate.parse(day).toEpochDay() * 7 + 101) % l.length)];
    }

    static Game deal(long seed, int suits) {
        List<int[]> b = new ArrayList<>();
        for (int d = 0; d < 8; d++) for (int k = 1; k <= 13; k++) b.add(new int[] {k, d % suits});
        Chance.mix(b, Chance.rng(seed));
        List<Card> c = new ArrayList<>();
        for (int[] x : b) c.add(new Card(x[0], x[1], false, c.size()));
        Game g = new Game();
        g.suits = suits;
        for (int i = 0; i < 10; i++) g.cols.add(new ArrayList<>());
        for (int i = 0; i < 54; i++) g.cols.get(i % 10).add(c.get(i));
        for (List<Card> q : g.cols) last(q).up = true;
        for (int p = 0; p < 5; p++)
            g.stock.add(new ArrayList<>(c.subList(54 + p * 10, 64 + p * 10)));
        return g;
    }

    // ---------- rules ----------
    static <T> T last(List<T> a) {
        return a.get(a.size() - 1);
    }

    private static <T> T pop(List<T> a) {
        return a.remove(a.size() - 1);
    }

    /** Takes the last n off a list. */
    private static <T> List<T> cut(List<T> a, int n) {
        List<T> end = a.subList(a.size() - n, a.size()), out = new ArrayList<>(end);
        end.clear();
        return out;
    }

    /** How many cards at the end of a column move as one: same suit, counting down. */
    static int runOf(List<Card> c) {
        if (c.isEmpty()) return 0;
        int n = 1;
        while (n < c.size()) {
            Card a = c.get(c.size() - n - 1), b = c.get(c.size() - n);
            if (!a.up || a.suit != b.suit || a.rank != b.rank + 1) break;
            n++;
        }
        return n;
    }

    static boolean fits(Game g, int f, int t, int n) {
        List<Card> c = g.cols.get(f), d = g.cols.get(t);
        return f != t
                && n > 0
                && n <= runOf(c)
                && (d.isEmpty() || last(d).rank == c.get(c.size() - n).rank + 1);
    }

    private static boolean turnUp(Game g, int i) {
        List<Card> c = g.cols.get(i);
        return !c.isEmpty() && !last(c).up && (last(c).up = true);
    }

    private static void sweep(Game g, int i, Step s) {
        List<Card> c = g.cols.get(i);
        if (runOf(c) < 13 || last(c).rank != 1) return;
        g.done.add(cut(c, 13));
        s.swept.add(new Sweep(i, turnUp(g, i)));
    }

    private static void unsweep(Game g, Sweep s) {
        if (s.up) last(g.cols.get(s.i)).up = false;
        g.cols.get(s.i).addAll(pop(g.done));
    }

    static Step move(Game g, int f, int t, int n) {
        g.cols.get(t).addAll(cut(g.cols.get(f), n));
        Step s = new Step();
        s.from = f;
        s.to = t;
        s.n = n;
        sweep(g, t, s);
        s.up = turnUp(g, f);
        g.undo.add(s);
        return s;
    }

    static boolean canDeal(Game g) {
        int n = 0;
        boolean gap = false;
        for (List<Card> c : g.cols) {
            n += c.size();
            gap |= c.isEmpty();
        }
        return !g.stock.isEmpty() && (!gap || n < 10);
    }

    static Step dealRow(Game g) {
        List<Card> p = pop(g.stock);
        Step s = new Step();
        s.deal = true;
        for (int i = 0; i < 10; i++) {
            p.get(i).up = true;
            g.cols.get(i).add(p.get(i));
        }
        for (int i = 0; i < 10; i++) sweep(g, i, s);
        g.undo.add(s);
        return s;
    }

    static void undo(Game g) {
        Step s = pop(g.undo);
        if (s.deal) {
            for (int i = s.swept.size() - 1; i >= 0; i--) unsweep(g, s.swept.get(i));
            List<Card> p = new ArrayList<>();
            for (List<Card> c : g.cols) {
                Card k = pop(c);
                k.up = false;
                p.add(k);
            }
            g.stock.add(p);
        } else {
            if (s.up) last(g.cols.get(s.from)).up = false;
            if (!s.swept.isEmpty()) unsweep(g, s.swept.get(0));
            g.cols.get(s.from).addAll(cut(g.cols.get(s.to), s.n));
        }
    }

    static boolean won(Game g) {
        return g.done.size() == 8;
    }

    // ---------- hints ----------
    static final class Idea {
        final int f, t, n;
        final double v;

        Idea(int f, int t, int n, double v) {
            this.f = f;
            this.t = t;
            this.n = n;
            this.v = v;
        }
    }

    /** Every legal move worth suggesting, best first. */
    static List<Idea> ideas(Game g) {
        List<Idea> out = new ArrayList<>();
        for (int f = 0; f < 10; f++) {
            List<Card> c = g.cols.get(f);
            int run = runOf(c), size = c.size();
            for (int n = 1; n <= run; n++) {
                Card head = c.get(size - n), under = n < size ? c.get(size - n - 1) : null;
                boolean whole = n == size,
                        shows = under != null && !under.up,
                        joined = under != null && under.up && under.rank == head.rank + 1;
                for (int t = 0; t < 10; t++) {
                    if (!fits(g, f, t, n)) continue;
                    List<Card> d = g.cols.get(t);
                    Card top = d.isEmpty() ? null : last(d);
                    boolean same = top != null && top.suit == head.suit;
                    double v;
                    if (n < run) {
                        int len = same ? runOf(d) + n : 0;
                        if (len <= run) continue;
                        v = 20 + len;
                    } // splitting a run only helps when it makes a longer one
                    else if (top == null) {
                        if (whole) continue;
                        v = (shows ? 26 : 6) - (joined ? 12 : 0) + n * .2 - (size - n) * .4;
                    } else {
                        if (!same && joined) continue; // sideways, gains nothing
                        v =
                                (same ? 50 + (runOf(d) + n) * 2 : 14)
                                        + (shows ? 22 - (size - n) * 1.5 : 0)
                                        + (whole ? 24 : 0)
                                        + (under != null && under.up && !joined ? 5 : 0)
                                        - (same ? 0 : n * .5)
                                        + head.rank * .1;
                    }
                    if (v > 0) out.add(new Idea(f, t, n, v));
                }
            }
        }
        out.sort((a, b) -> Double.compare(b.v, a.v));
        return out;
    }

    static boolean anyMove(Game g) {
        for (int f = 0; f < 10; f++)
            for (int n = 1, r = runOf(g.cols.get(f)); n <= r; n++)
                for (int t = 0; t < 10; t++)
                    if (fits(g, f, t, n) && (!g.cols.get(t).isEmpty() || n < g.cols.get(f).size()))
                        return true;
        return false;
    }

    /**
     * Where a tapped card goes: longest matching suit, then any card it fits, then an empty column.
     * -1 if nowhere.
     */
    static int bestSpot(Game g, int f, int n) {
        int best = -1, bv = -1;
        List<Card> c = g.cols.get(f);
        for (int k = 1; k < 10; k++) {
            int t = (f + k) % 10;
            List<Card> d = g.cols.get(t);
            if (!fits(g, f, t, n) || d.isEmpty() && n == c.size()) continue;
            int v =
                    d.isEmpty()
                            ? 0
                            : last(d).suit == c.get(c.size() - n).suit ? 100 + runOf(d) : 10;
            if (v > bv) {
                bv = v;
                best = t;
            }
        }
        return best;
    }
}
