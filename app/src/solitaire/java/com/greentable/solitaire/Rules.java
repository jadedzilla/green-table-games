package com.greentable.solitaire;

import com.greentable.app.Chance;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Solitaire's deals, moves and hints. Plain Java. */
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

        boolean red() {
            return suit % 2 == 1;
        }
    } // rank 1-13; spades, hearts, clubs, diamonds

    /**
     * The piles of a game: seven columns, a home for each suit, the open cards and the pack. The
     * end of a list is the top of its pile.
     */
    static final int HOME = 7, OPEN = 11, PACK = 12, PILES = 13;

    /**
     * One step that can be undone: n cards from one pile to another, and whether that turned a card
     * over. Cards between the pack and the open pile turn over one at a time, so their order is
     * reversed.
     */
    static final class Step {
        final int from, to, n;
        final boolean up;

        Step(int from, int to, int n, boolean up) {
            this.from = from;
            this.to = to;
            this.n = n;
            this.up = up;
        }
    }

    static final class Game {
        List<List<Card>> piles = new ArrayList<>();
        final List<Step> undo = new ArrayList<>();
        String slot, key, name;
        int draw;

        boolean daily() {
            return slot.equals("daily");
        }

        List<Card> pack() {
            return piles.get(PACK);
        }

        List<Card> open() {
            return piles.get(OPEN);
        }

        int home() {
            int n = 0;
            for (int i = HOME; i < OPEN; i++) n += piles.get(i).size();
            return n;
        }
    }

    // ---------- deals. Every number on the list is a deal that tools/solitaire/Find.java has won
    // ----------
    private static final Map<Integer, long[]> SEEDS = new HashMap<>();

    /** Each line: how many cards are drawn at a time, then the deals for it. */
    static void loadDeals(List<String> lines) {
        for (String s : lines) {
            long[] n = Arrays.stream(s.split(" ")).mapToLong(Long::parseLong).toArray();
            SEEDS.put((int) n[0], Arrays.copyOfRange(n, 1, n.length));
        }
    }

    static long levelSeed(int draw, int n) {
        long[] l = SEEDS.get(draw);
        return l[(n - 1) % l.length];
    }

    static long dailySeed(int draw, String day) {
        long[] l = SEEDS.get(draw);
        return l[(int) ((LocalDate.parse(day).toEpochDay() * 7 + 101) % l.length)];
    }

    static Game deal(long seed, int draw) {
        List<Card> b = new ArrayList<>();
        for (int i = 0; i < 52; i++) b.add(new Card(i % 13 + 1, i / 13, false, i));
        Chance.mix(b, Chance.rng(seed));
        Game g = new Game();
        g.draw = draw;
        for (int i = 0; i < PILES; i++) g.piles.add(new ArrayList<>());
        for (int j = 0; j < 7; j++) for (int i = j; i < 7; i++) g.piles.get(i).add(pop(b));
        for (int i = 0; i < 7; i++) last(g.piles.get(i)).up = true;
        g.pack().addAll(b);
        return g;
    }

    // ---------- rules ----------
    static <T> T last(List<T> a) {
        return a.get(a.size() - 1);
    }

    private static <T> T pop(List<T> a) {
        return a.remove(a.size() - 1);
    }

    static boolean column(int i) {
        return i < HOME;
    }

    static boolean isHome(int i) {
        return i >= HOME && i < OPEN;
    }

    /**
     * How many cards at the end of a pile can be moved: the open cards of a column always lie in
     * order.
     */
    static int runOf(Game g, int i) {
        List<Card> c = g.piles.get(i);
        if (i == PACK || c.isEmpty()) return 0;
        if (!column(i)) return 1;
        int n = 0;
        while (n < c.size() && c.get(c.size() - 1 - n).up) n++;
        return n;
    }

    static boolean fits(Game g, int f, int t, int n) {
        if (f == t || t >= OPEN || n < 1 || n > runOf(g, f)) return false;
        List<Card> c = g.piles.get(f), d = g.piles.get(t);
        Card k = c.get(c.size() - n);
        if (isHome(t)) return n == 1 && !isHome(f) && k.suit == t - HOME && k.rank == d.size() + 1;
        return d.isEmpty() ? k.rank == 13 : last(d).red() != k.red() && last(d).rank == k.rank + 1;
    }

    private static void shift(Game g, int f, int t, int n) {
        List<Card> c = g.piles.get(f), d = g.piles.get(t);
        if (f >= OPEN && t >= OPEN)
            for (int i = 0; i < n; i++) {
                Card k = pop(c);
                k.up = t == OPEN;
                d.add(k);
            }
        else {
            List<Card> end = c.subList(c.size() - n, c.size());
            d.addAll(end);
            end.clear();
        }
    }

    static Step move(Game g, int f, int t, int n) {
        shift(g, f, t, n);
        List<Card> c = g.piles.get(f);
        boolean turn = column(f) && !c.isEmpty() && !last(c).up;
        if (turn) last(c).up = true;
        Step s = new Step(f, t, n, turn);
        g.undo.add(s);
        return s;
    }

    static boolean canDraw(Game g) {
        return !g.pack().isEmpty() || !g.open().isEmpty();
    }

    /**
     * Opens the next cards, or turns the open ones back into the pack when it is empty. As often as
     * you like.
     */
    static Step draw(Game g) {
        return g.pack().isEmpty()
                ? move(g, OPEN, PACK, g.open().size())
                : move(g, PACK, OPEN, Math.min(g.draw, g.pack().size()));
    }

    static void undo(Game g) {
        Step s = pop(g.undo);
        if (s.up) last(g.piles.get(s.from)).up = false;
        shift(g, s.to, s.from, s.n);
    }

    static boolean won(Game g) {
        return g.home() == 52;
    }

    // ---------- finishing ----------
    /**
     * With every card turned over, the rest can't go wrong, as long as each card in the pack can be
     * reached.
     */
    static boolean finishing(Game g) {
        if (won(g) || g.draw > 1 && canDraw(g)) return false;
        for (int i = 0; i < 7; i++) for (Card k : g.piles.get(i)) if (!k.up) return false;
        return true;
    }

    /** The next step towards the end: a card home, or else the next one from the pack. */
    static Step finish(Game g) {
        for (int f = 0; f <= OPEN; f++)
            if (!isHome(f))
                for (int t = HOME; t < OPEN; t++) if (fits(g, f, t, 1)) return move(g, f, t, 1);
        return draw(g);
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

    /**
     * Whether a card can go home without being missed: nothing that could lie on it is still out.
     */
    private static boolean safe(Game g, Card k) {
        if (k.rank < 3) return true;
        int a = k.red() ? HOME : HOME + 1;
        return g.piles.get(a).size() >= k.rank - 1 && g.piles.get(a + 2).size() >= k.rank - 1;
    }

    /**
     * The cards of the pack that will lie on top at some time while going through it, the current
     * one first.
     */
    static List<Card> coming(Game g) {
        List<Card> out = new ArrayList<>(), all = new ArrayList<>(g.open()), pack = g.pack();
        int from = all.size();
        if (from > 0) out.add(last(all));
        for (int i = pack.size() - 1; i >= 0; i--) all.add(pack.get(i));
        for (int i = from; i < all.size(); ) {
            i = Math.min(i + g.draw, all.size());
            out.add(all.get(i - 1));
        }
        for (int i = 0; i < all.size(); ) {
            i = Math.min(i + g.draw, all.size());
            if (!out.contains(all.get(i - 1))) out.add(all.get(i - 1));
        }
        return out;
    }

    private static boolean lands(Game g, Card k, int t) {
        List<Card> d = g.piles.get(t);
        if (isHome(t)) return k.suit == t - HOME && k.rank == d.size() + 1;
        return d.isEmpty() ? k.rank == 13 : last(d).red() != k.red() && last(d).rank == k.rank + 1;
    }

    /** Whether an empty column would be of use: a King is waiting for one. */
    private static boolean kingWaits(Game g) {
        for (int i = 0; i < 7; i++) {
            List<Card> c = g.piles.get(i);
            if (c.isEmpty()) return false;
            int r = runOf(g, i);
            if (r < c.size() && c.get(c.size() - r).rank == 13) return true;
        }
        for (Card k : coming(g)) if (k.rank == 13) return true;
        return false;
    }

    /**
     * Every move worth suggesting, best first. Each one gains something, so following them never
     * goes round in circles.
     */
    static List<Idea> ideas(Game g) {
        List<Idea> out = new ArrayList<>();
        for (int f = 0; f <= OPEN; f++) {
            if (isHome(f)) continue;
            List<Card> c = g.piles.get(f);
            int run = runOf(g, f), size = c.size();
            if (run == 0) continue;
            int under = size - run;
            for (int t = 0; t < OPEN; t++) {
                if (isHome(t)) {
                    if (fits(g, f, t, 1))
                        out.add(
                                new Idea(
                                        f,
                                        t,
                                        1,
                                        (safe(g, last(c)) ? 100 : 40)
                                                + (column(f) && run == 1 && under > 0
                                                        ? 25 + under
                                                        : 0)
                                                - last(c).rank * .1));
                    continue;
                }
                if (f == OPEN) {
                    if (fits(g, f, t, 1)) out.add(new Idea(f, t, 1, 45 + last(c).rank * .1));
                    continue;
                }
                for (int n = 1; n <= run; n++) {
                    if (!fits(g, f, t, n)) continue;
                    if (n == run) {
                        if (under > 0) out.add(new Idea(f, t, n, 60 + under * 2));
                        else if (!g.piles.get(t).isEmpty() && kingWaits(g))
                            out.add(new Idea(f, t, n, 50));
                    } else {
                        Card k = c.get(size - n - 1);
                        if (lands(g, k, HOME + k.suit))
                            out.add(new Idea(f, t, n, 35 + (n + 1 == run ? under * 2 : 0)));
                    } // frees a card that can go home
                }
            }
        }
        out.sort((a, b) -> Double.compare(b.v, a.v));
        return out;
    }

    /** Whether going through the pack brings a card that can be played. */
    static boolean drawHelps(Game g) {
        if (!canDraw(g)) return false;
        List<Card> k = coming(g);
        for (int i = g.open().isEmpty() ? 0 : 1; i < k.size(); i++)
            for (int t = 0; t < OPEN; t++) if (lands(g, k.get(i), t)) return true;
        return false;
    }

    /** Whether any move is left that changes something, taking cards back from home apart. */
    static boolean anyMove(Game g) {
        if (drawHelps(g)) return true;
        for (int f = 0; f <= OPEN; f++)
            if (!isHome(f))
                for (int n = 1, r = runOf(g, f); n <= r; n++)
                    for (int t = 0; t < OPEN; t++)
                        if (fits(g, f, t, n)
                                && (isHome(t)
                                        || !g.piles.get(t).isEmpty()
                                        || f == OPEN
                                        || n < g.piles.get(f).size())) return true;
        return false;
    }

    /** Where a tapped card goes: home, then a card it fits, then an empty column. -1 if nowhere. */
    static int bestSpot(Game g, int f, int n) {
        if (isHome(f)) return -1;
        for (int t = HOME; t < OPEN; t++) if (fits(g, f, t, n)) return t;
        for (int empty = 0; empty < 2; empty++)
            for (int k = 1; k <= 7; k++) {
                int t = (f + k) % 7;
                if (fits(g, f, t, n)
                        && g.piles.get(t).isEmpty() == (empty == 1)
                        && !(empty == 1 && column(f) && n == g.piles.get(f).size())) return t;
            }
        return -1;
    }
}
