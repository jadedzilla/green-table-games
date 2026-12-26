package com.greentable.sixes;

import com.greentable.app.Chance;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.DoubleSupplier;

/**
 * The rules, scoring and computer players. Plain Java.
 * A tile is color * 6 + shape, and there are three of each. Every line on the table is one color
 * in different shapes, or one shape in different colors.
 */
final class Rules {
    static final int KINDS = 36, COPIES = 3, HAND = 6, EASY = 0, MEDIUM = 1, HARD = 2;
    private static final int WIDE = 1000, MID = 500;
    private static final int[][] WAYS = {{1, 0}, {0, 1}};

    /** A place on the table as one number. The first tile goes at 0, 0. */
    static int at(int x, int y) {
        return (y + MID) * WIDE + x + MID;
    }

    static int x(int at) {
        return at % WIDE - MID;
    }

    static int y(int at) {
        return at / WIDE - MID;
    }

    static final class Player {
        boolean person;
        int score;
        final List<Integer> hand = new ArrayList<>();
    }

    /** Tiles put down this turn are on the table already; placed says where, in order. */
    static final class Game {
        String mode, key;
        long seed;
        int level, turn, passes;
        boolean over;
        List<Player> players = new ArrayList<>();
        List<Integer> bag = new ArrayList<>(), placed = new ArrayList<>(), last = new ArrayList<>();
        final Map<Integer, Integer> table = new HashMap<>();

        boolean daily() {
            return mode.equals("daily");
        }

        Player now() {
            return players.get(turn);
        }

        int people() {
            int n = 0;
            for (Player p : players) if (p.person) n++;
            return n;
        }
    }

    // ---------- lines ----------
    /** The places in the unbroken line through a tile, from one end to the other. */
    static List<Integer> line(Map<Integer, Integer> t, int at, int[] way) {
        int step = way[1] * WIDE + way[0], a = at;
        while (t.containsKey(a - step)) a -= step;
        List<Integer> o = new ArrayList<>();
        for (; t.containsKey(a); a += step) o.add(a);
        return o;
    }

    private static boolean good(Map<Integer, Integer> t, List<Integer> line) {
        if (line.size() > 6) return false;
        int colors = 0, shapes = 0;
        for (int a : line) {
            colors |= 1 << t.get(a) / 6;
            shapes |= 1 << t.get(a) % 6;
        }
        int n = line.size(), c = Integer.bitCount(colors), s = Integer.bitCount(shapes);
        return n == 1 || c == 1 && s == n || s == 1 && c == n;
    }

    /** Empty places touching a tile, or the middle of an empty table. */
    static Collection<Integer> edge(Map<Integer, Integer> t) {
        if (t.isEmpty()) return Collections.singleton(at(0, 0));
        HashSet<Integer> o = new HashSet<>();
        for (int a : t.keySet())
            for (int d : new int[] {1, -1, WIDE, -WIDE}) if (!t.containsKey(a + d)) o.add(a + d);
        return o;
    }

    /**
     * May this tile go here, after the ones already put down this turn? The place must be on the
     * edge.
     */
    static boolean fits(Map<Integer, Integer> t, List<Integer> placed, int tile, int at) {
        if (t.containsKey(at)) return false;
        t.put(at, tile);
        try {
            for (int[] w : WAYS) if (!good(t, line(t, at, w))) return false;
            if (placed.isEmpty()) return true;
            for (int[] w : WAYS)
                if (line(t, at, w).containsAll(placed))
                    return true; // all of a turn's tiles share one line
            return false;
        } finally {
            t.remove(at);
        }
    }

    static List<Integer> spots(Game g, int tile) {
        List<Integer> o = new ArrayList<>();
        for (int a : edge(g.table)) if (fits(g.table, g.placed, tile, a)) o.add(a);
        Collections.sort(o);
        return o;
    }

    /** A point for each tile in every line made or added to, and six more for a line of six. */
    static int score(Map<Integer, Integer> t, List<Integer> placed) {
        if (placed.isEmpty()) return 0;
        HashSet<List<Integer>> lines = new HashSet<>();
        for (int a : placed)
            for (int[] w : WAYS) {
                List<Integer> l = line(t, a, w);
                if (l.size() > 1) lines.add(l);
            }
        int n = 0;
        for (List<Integer> l : lines) n += l.size() == 6 ? 12 : l.size();
        return Math.max(1, n);
    }

    /** The lines of six these tiles have finished. */
    static List<List<Integer>> sixes(Map<Integer, Integer> t, List<Integer> placed) {
        Set<List<Integer>> lines = new LinkedHashSet<>();
        for (int a : placed)
            for (int[] w : WAYS) {
                List<Integer> l = line(t, a, w);
                if (l.size() == 6) lines.add(l);
            }
        return new ArrayList<>(lines);
    }

    // ---------- moves ----------
    static final class Move {
        final int[] tiles, at;
        final int score;

        Move(List<Integer> tiles, List<Integer> at, int score) {
            this.tiles = ints(tiles);
            this.at = ints(at);
            this.score = score;
        }
    }

    static int[] ints(List<Integer> l) {
        int[] a = new int[l.size()];
        for (int i = 0; i < a.length; i++) a[i] = l.get(i);
        return a;
    }

    /** Everything a hand can do on this table, best score first. */
    static List<Move> moves(Map<Integer, Integer> table, List<Integer> hand) {
        List<Move> o = new ArrayList<>();
        look(
                new HashMap<>(table),
                new ArrayList<>(hand),
                new ArrayList<>(),
                new ArrayList<>(),
                new HashSet<>(),
                o);
        o.sort(
                (a, b) ->
                        b.score != a.score
                                ? b.score - a.score
                                : a.tiles.length != b.tiles.length
                                        ? a.tiles.length - b.tiles.length
                                        : a.at[0] != b.at[0]
                                                ? a.at[0] - b.at[0]
                                                : a.tiles[0] - b.tiles[0]);
        return o;
    }

    private static void look(
            Map<Integer, Integer> t,
            List<Integer> hand,
            List<Integer> tiles,
            List<Integer> placed,
            HashSet<List<Long>> seen,
            List<Move> out) {
        Collection<Integer> where;
        if (placed.isEmpty()) where = edge(t);
        else { // only the ends of the lines through the first tile
            where = new HashSet<>();
            for (int[] w : WAYS) {
                List<Integer> l = line(t, placed.get(0), w);
                if (!l.containsAll(placed)) continue;
                int step = w[1] * WIDE + w[0];
                where.add(l.get(0) - step);
                where.add(l.get(l.size() - 1) + step);
            }
        }
        for (int tile : new HashSet<>(hand))
            for (int a : where) {
                if (!fits(t, placed, tile, a)) continue;
                t.put(a, tile);
                placed.add(a);
                tiles.add(tile);
                List<Long> name = new ArrayList<>();
                for (int i = 0; i < tiles.size(); i++)
                    name.add(placed.get(i) * 100L + tiles.get(i));
                Collections.sort(name);
                if (seen.add(name)) {
                    out.add(new Move(tiles, placed, score(t, placed)));
                    hand.remove((Integer) tile);
                    look(t, hand, tiles, placed, seen, out);
                    hand.add(tile);
                }
                t.remove(a);
                placed.remove(placed.size() - 1);
                tiles.remove(tiles.size() - 1);
            }
    }

    // ---------- computer players ----------
    /**
     * What this player does, or null to swap. It knows only its own tiles and what lies on the
     * table.
     */
    static Move choose(Game g, DoubleSupplier r) {
        List<Integer> hand = g.now().hand;
        List<Move> all = moves(g.table, hand);
        if (all.isEmpty()) return null;
        int best = all.get(0).score;
        if (g.level == EASY) { // small, friendly moves
            List<Move> some = new ArrayList<>();
            for (Move m : all)
                if (m.tiles.length <= 2 && m.score <= Math.max(3, best * .6)) some.add(m);
            if (some.isEmpty()) some = all;
            return some.get((int) (r.getAsDouble() * some.size()));
        }
        if (g.level == MEDIUM) { // often the best move, otherwise a fair one
            if (r.getAsDouble() < .3) return all.get(0);
            List<Move> some = new ArrayList<>();
            for (Move m : all) if (m.score >= best * .4) some.add(m);
            return some.get((int) (r.getAsDouble() * some.size()));
        }
        Move pick = null;
        double most = -1e9;
        int[] unseen = new int[KINDS];
        Arrays.fill(unseen, COPIES);
        for (int t : g.table.values()) unseen[t]--;
        for (int t : hand) unseen[t]--;
        int hidden = g.bag.size(), others = 0;
        for (Player p : g.players) if (p != g.now()) others += p.hand.size();
        hidden += others;
        Map<Integer, Integer> t = new HashMap<>(g.table);
        for (Move m : all) {
            if (m.score < best - 8) break; // sorted: nothing further down can catch up
            for (int i = 0; i < m.at.length; i++) t.put(m.at[i], m.tiles[i]);
            double v = m.score;
            HashSet<List<Integer>> lines = new HashSet<>();
            for (int a : m.at)
                for (int[] w : WAYS) {
                    List<Integer> l = line(t, a, w);
                    if (l.size() == 5) lines.add(l);
                }
            for (List<Integer> l : lines)
                v -=
                        9
                                * chance(
                                        t, l, unseen, hidden,
                                        others); // a line of five is a gift to whoever holds the
                                                 // sixth tile
            List<Integer> left = new ArrayList<>(hand);
            for (int x : m.tiles) left.remove((Integer) x);
            if (g.bag.isEmpty()) v += left.isEmpty() ? 6 : -.3 * left.size();
            else v += keep(left);
            for (int a : m.at) t.remove(a);
            if (v > most) {
                most = v;
                pick = m;
            }
        }
        return pick;
    }

    /** How likely it is that someone else can finish this line of five. */
    private static double chance(
            Map<Integer, Integer> t, List<Integer> l, int[] unseen, int hidden, int others) {
        int colors = 0, shapes = 0;
        for (int a : l) {
            colors |= 1 << t.get(a) / 6;
            shapes |= 1 << t.get(a) % 6;
        }
        boolean one = Integer.bitCount(colors) == 1;
        int need =
                one
                        ? Integer.numberOfTrailingZeros(colors) * 6
                                + Integer.numberOfTrailingZeros(~shapes)
                        : Integer.numberOfTrailingZeros(~colors) * 6
                                + Integer.numberOfTrailingZeros(shapes);
        int step = l.get(1) - l.get(0);
        if (unseen[need] <= 0
                || hidden <= 0
                || !fits(t, Collections.emptyList(), need, l.get(0) - step)
                        && !fits(t, Collections.emptyList(), need, l.get(4) + step)) return 0;
        return 1 - Math.pow(1 - Math.min(1, unseen[need] / (double) hidden), others);
    }

    /** Tiles that go together are worth holding on to; doubles are not. */
    private static double keep(List<Integer> hand) {
        double v = 0;
        for (int i = 0; i < hand.size(); i++)
            for (int j = 0; j < i; j++) {
                int a = hand.get(i), b = hand.get(j);
                if (a == b) v -= .5;
                else if (a / 6 == b / 6 || a % 6 == b % 6) v += .25;
            }
        return v;
    }

    /** Which tiles to swap when nothing fits: all but the largest set that goes together. */
    static List<Integer> unwanted(Game g) {
        List<Integer> hand = g.now().hand, keep = matching(hand), o = new ArrayList<>(hand);
        for (int t : keep) o.remove((Integer) t);
        if (o.isEmpty()) o.addAll(hand);
        return new ArrayList<>(o.subList(0, Math.min(o.size(), g.bag.size())));
    }

    /** The largest set in a hand that could lie in one line. */
    static List<Integer> matching(List<Integer> hand) {
        List<Integer> best = new ArrayList<>();
        for (int k = 0; k < 12; k++) {
            List<Integer> o = new ArrayList<>();
            for (int t : hand)
                if ((k < 6 ? t / 6 == k : t % 6 == k - 6) && !o.contains(t)) o.add(t);
            if (o.size() > best.size()) best = o;
        }
        return best;
    }

    // ---------- playing ----------
    static Game deal(String mode, String key, long seed, boolean[] people, int level) {
        Game g = new Game();
        g.mode = mode;
        g.key = key;
        g.seed = seed;
        g.level = level;
        for (int i = 0; i < KINDS * COPIES; i++) g.bag.add(i % KINDS);
        Chance.mix(g.bag, Chance.rng(seed));
        for (boolean person : people) {
            Player p = new Player();
            p.person = person;
            g.players.add(p);
            draw(g, p);
        }
        int most = 0;
        for (int i = 0; i < people.length; i++) {
            int n = matching(g.players.get(i).hand).size();
            if (n > most) {
                most = n;
                g.turn = i;
            }
        }
        return g; // the longest set starts
    }

    private static void draw(Game g, Player p) {
        while (p.hand.size() < HAND && !g.bag.isEmpty()) p.hand.add(g.bag.remove(g.bag.size() - 1));
    }

    static void put(Game g, int tile, int at) {
        g.now().hand.remove((Integer) tile);
        g.table.put(at, tile);
        g.placed.add(at);
    }

    /**
     * Takes back one tile. Those left behind may no longer be joined up; then they come back too.
     */
    static void take(Game g, int at) {
        List<Integer> keep = new ArrayList<>(g.placed), tiles = new ArrayList<>();
        keep.remove((Integer) at);
        g.now().hand.add(g.table.remove(at));
        for (int a : keep) tiles.add(g.table.remove(a));
        g.placed.clear();
        g.now().hand.addAll(tiles);
        for (boolean more = true; more; ) {
            more = false;
            for (int i = 0; i < keep.size(); i++)
                if (edge(g.table).contains(keep.get(i))
                        && fits(g.table, g.placed, tiles.get(i), keep.get(i))) {
                    put(g, tiles.remove(i), keep.remove(i));
                    more = true;
                    break;
                }
        }
    }

    /**
     * Ends the turn after putting tiles down. Returns the points, with the six for going out first.
     */
    static int done(Game g) {
        Player p = g.now();
        int n = score(g.table, g.placed);
        g.last = g.placed;
        g.placed = new ArrayList<>();
        g.passes = 0;
        draw(g, p);
        if (p.hand.isEmpty()) {
            n += 6;
            g.over = true;
        }
        p.score += n;
        next(g);
        return n;
    }

    /** New tiles are drawn before the old ones go back in the bag. */
    static void swap(Game g, List<Integer> tiles) {
        Player p = g.now();
        for (int t : tiles) p.hand.remove((Integer) t);
        draw(g, p);
        g.bag.addAll(tiles);
        Chance.mix(
                g.bag,
                Chance.rng(g.seed + g.bag.size() * 977L + g.table.size() * 31L + ++g.passes));
        next(g);
    }

    /** With nothing left to draw. Once everyone has passed in a row, the game ends. */
    static void pass(Game g) {
        if (++g.passes >= g.players.size()) g.over = true;
        next(g);
    }

    private static void next(Game g) {
        if (!g.over) g.turn = (g.turn + 1) % g.players.size();
    }

    /** Everyone with the highest score. */
    static List<Integer> winners(Game g) {
        int most = 0;
        for (Player p : g.players) most = Math.max(most, p.score);
        List<Integer> o = new ArrayList<>();
        for (int i = 0; i < g.players.size(); i++) if (g.players.get(i).score == most) o.add(i);
        return o;
    }
}
