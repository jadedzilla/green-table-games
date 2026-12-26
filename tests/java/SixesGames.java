package com.greentable.sixes;

import com.greentable.app.Chance;
import com.greentable.app.FakePrefs;

import java.util.*;
import java.util.concurrent.atomic.*;
import java.util.function.DoubleSupplier;
import java.util.stream.*;

/**
 * Plays Sixes against itself: every move is checked against rules written a second way, and the
 * computer levels are compared.
 */
public class SixesGames {
    static void need(boolean ok, String what) {
        if (!ok) throw new IllegalStateException(what);
    }

    /**
     * The whole table, read row by row and column by column, must hold only proper lines, all
     * joined together.
     */
    static void check(Rules.Game g) {
        int[] all = new int[36];
        for (int t : g.table.values()) all[t]++;
        for (int t : g.bag) all[t]++;
        for (Rules.Player p : g.players) for (int t : p.hand) all[t]++;
        for (int n : all) need(n == 3, "tiles lost or doubled");
        for (int turn = 0; turn < 2; turn++) {
            Map<Integer, TreeMap<Integer, Integer>> rows = new HashMap<>();
            for (Map.Entry<Integer, Integer> e : g.table.entrySet()) {
                int x = Rules.x(e.getKey()), y = Rules.y(e.getKey());
                rows.computeIfAbsent(turn == 0 ? y : x, k -> new TreeMap<>())
                        .put(turn == 0 ? x : y, e.getValue());
            }
            for (TreeMap<Integer, Integer> r : rows.values()) {
                List<Integer> run = new ArrayList<>();
                int prev = -9999;
                for (Map.Entry<Integer, Integer> e : r.entrySet()) {
                    if (e.getKey() != prev + 1) {
                        line(run);
                        run.clear();
                    }
                    run.add(e.getValue());
                    prev = e.getKey();
                }
                line(run);
            }
        }
        if (g.table.isEmpty()) return;
        Deque<Integer> q = new ArrayDeque<>();
        Set<Integer> seen = new HashSet<>();
        q.add(g.table.keySet().iterator().next());
        seen.add(q.peek());
        while (!q.isEmpty()) {
            int a = q.poll();
            for (int b : new int[] {a + 1, a - 1, a + 1000, a - 1000})
                if (g.table.containsKey(b) && seen.add(b)) q.add(b);
        }
        need(seen.size() == g.table.size(), "table in pieces");
    }

    static void line(List<Integer> r) {
        if (r.size() < 2) return;
        long c = r.stream().map(t -> t / 6).distinct().count(),
                s = r.stream().map(t -> t % 6).distinct().count();
        need(
                r.size() <= 6 && (c == 1 && s == r.size() || s == 1 && c == r.size()),
                "bad line " + r);
    }

    static final AtomicInteger turns = new AtomicInteger(),
            swaps = new AtomicInteger(),
            passes = new AtomicInteger();

    static Rules.Game play(long seed, int... levels) {
        Rules.Game g = Rules.deal("free", "x", seed, new boolean[levels.length], 0);
        DoubleSupplier r = Chance.rng(seed + 5);
        int n = 0;
        while (!g.over) {
            need(++n < 400, "game never ends");
            g.level = levels[g.turn];
            Rules.Move m = Rules.choose(g, r);
            turns.incrementAndGet();
            if (m == null) {
                need(
                        Rules.edge(g.table).stream()
                                .noneMatch(
                                        a ->
                                                g.now().hand.stream()
                                                        .anyMatch(
                                                                t ->
                                                                        Rules.fits(
                                                                                g.table, g.placed,
                                                                                t, a))),
                        "missed a move");
                if (g.bag.isEmpty()) {
                    Rules.pass(g);
                    passes.incrementAndGet();
                } else {
                    Rules.swap(g, Rules.unwanted(g));
                    swaps.incrementAndGet();
                }
            } else {
                for (int i = 0; i < m.at.length; i++) {
                    need(Rules.spots(g, m.tiles[i]).contains(m.at[i]), "computer broke a rule");
                    Rules.put(g, m.tiles[i], m.at[i]);
                }
                if (n % 3 == 0) {
                    Rules.take(g, g.placed.get((int) (r.getAsDouble() * g.placed.size())));
                    check(g);
                    while (!g.placed.isEmpty()) Rules.take(g, g.placed.get(0));
                    for (int i = 0; i < m.at.length; i++) Rules.put(g, m.tiles[i], m.at[i]);
                }
                int before = g.now().score, who = g.turn, got = Rules.done(g);
                need(
                        got == m.score + (g.over ? 6 : 0)
                                && g.players.get(who).score == before + got,
                        "score");
            }
            check(g);
            if (n % 5 == 0) saved(g);
        }
        return g;
    }

    /** A game written to storage and read back must be written the same again. */
    static void saved(Rules.Game g) {
        FakePrefs a = new FakePrefs("{}");
        Save s = new Save(a.prefs);
        s.game = g;
        s.save();
        FakePrefs b = new FakePrefs(a.text);
        Save t = new Save(b.prefs);
        need(
                t.game != null
                        && t.game.table.equals(g.table)
                        && t.game.bag.equals(g.bag)
                        && t.game.last.equals(g.last)
                        && t.game.turn == g.turn,
                "save");
        for (int i = 0; i < g.players.size(); i++)
            need(
                    t.game.players.get(i).hand.equals(g.players.get(i).hand)
                            && t.game.players.get(i).score == g.players.get(i).score,
                    "saved player");
    }

    static void duel(String name, int a, int b) {
        int N = 200;
        LongAdder won = new LongAdder(), pa = new LongAdder(), pb = new LongAdder();
        IntStream.range(0, N)
                .parallel()
                .forEach(
                        i -> {
                            boolean flip = i % 2 == 1;
                            Rules.Game g = flip ? play(i + 1, b, a) : play(i + 1, a, b);
                            int x = g.players.get(flip ? 1 : 0).score,
                                    y = g.players.get(flip ? 0 : 1).score;
                            pa.add(x);
                            pb.add(y);
                            if (x > y) won.increment();
                        });
        System.out.printf(
                "%s won %d of %d, %d to %d points on average%n",
                name, won.sum(), N, pa.sum() / N, pb.sum() / N);
    }

    static int points(int[][] tiles, int... placed) {
        Map<Integer, Integer> t = new HashMap<>();
        List<Integer> all = new ArrayList<>();
        for (int[] q : tiles) {
            t.put(Rules.at(q[0], q[1]), q[2]);
            all.add(Rules.at(q[0], q[1]));
        }
        return Rules.score(
                t, Arrays.stream(placed).mapToObj(all::get).collect(Collectors.toList()));
    }

    public static void main(String[] a) {
        need(points(new int[][] {{0, 0, 0}}, 0) == 1, "one tile");
        need(points(new int[][] {{0, 0, 0}, {1, 0, 1}, {2, 0, 2}}, 0, 1, 2) == 3, "three");
        need(
                points(
                                new int[][] {
                                    {0, 0, 0}, {1, 0, 1}, {2, 0, 2}, {3, 0, 3}, {4, 0, 4}, {5, 0, 5}
                                },
                                5)
                        == 12,
                "six");
        need(
                points(new int[][] {{0, 0, 0}, {1, 0, 1}, {1, 1, 7}, {0, 1, 6}}, 3) == 4,
                "square"); // completes a row and a column of two
        duel("Hard against Medium:", 2, 1);
        duel("Medium against Easy:", 1, 0);
        duel("Hard against Easy:", 2, 0);
        IntStream.range(0, 60)
                .parallel()
                .forEach(
                        i -> {
                            play(900 + i, 2, 1, 0);
                            play(990 + i, 2, 2, 1, 0);
                        });
        System.out.printf(
                "ok 720 games kept to the rules: %s turns, %s swaps, %s passes%n",
                turns, swaps, passes);
    }
}
