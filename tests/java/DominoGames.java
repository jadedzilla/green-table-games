package com.greentable.dominoes;

import static com.greentable.versus.Duels.*;

import com.greentable.versus.*;

import java.util.*;
import java.util.stream.IntStream;

/** Checks the tiles, the line, the scores and that the line never lies across itself. */
public class DominoGames {
    static String state(Rules.Game g) {
        StringBuilder s = new StringBuilder();
        for (int[] t : g.line) s.append(t[0]).append(t[1]).append(' ');
        return s
                + ""
                + g.hands
                + g.stock
                + Arrays.toString(g.score)
                + g.turn
                + g.round
                + g.ended
                + g.over
                + g.first;
    }

    static int longest;

    static void look(Rules.Game g) {
        BitSet all = new BitSet();
        int n = 0;
        for (List<Integer> h : g.hands)
            for (int t : h) {
                all.set(t);
                n++;
            }
        for (int t : g.stock) {
            all.set(t);
            n++;
        }
        for (int i = 0; i < g.line.size(); i++) {
            int[] t = g.line.get(i);
            int lo = Math.min(t[0], t[1]), hi = Math.max(t[0], t[1]);
            all.set(hi * (hi + 1) / 2 + lo);
            n++;
            need(i == 0 || g.line.get(i - 1)[1] == t[0], "ends don't match");
        }
        need(n == 28 && all.cardinality() == 28, "tiles lost or doubled");
        longest = Math.max(longest, g.line.size());
        for (float half : new float[] {4, 5, 7.5f, 9}) {
            List<Chain.Spot> o = Chain.lay(g.line, g.first, half);
            need(o.size() == g.line.size(), "spots");
            for (int i = 0; i < o.size(); i++) {
                Chain.Spot a = o.get(i);
                need(Math.abs(a.x) + (a.upright() ? .5 : 1) <= half + 1.01, "too wide");
                for (int j = 0; j < i; j++) {
                    Chain.Spot b = o.get(j);
                    float w = (a.upright() ? .5f : 1) + (b.upright() ? .5f : 1),
                            h = (a.upright() ? 1 : .5f) + (b.upright() ? 1 : .5f);
                    need(
                            Math.abs(a.x - b.x) > w - .01 || Math.abs(a.y - b.y) > h - .01,
                            "tiles overlap at " + half + ": " + state(g));
                }
                if (i > 0) {
                    float[] p = half(o.get(i - 1), false, g.line.get(i - 1)),
                            q = half(a, true, g.line.get(i));
                    need(
                            Math.abs(p[0] - q[0]) + Math.abs(p[1] - q[1]) < 1.51,
                            "matching halves apart at " + half);
                }
            }
        }
    }

    /** The middle of a tile's first or second half; doubles count as a whole. */
    static float[] half(Chain.Spot s, boolean first, int[] t) {
        if (t[0] == t[1]) return new float[] {s.x, s.y};
        double a = Math.toRadians(s.turn);
        float d = first ? -.5f : .5f;
        return new float[] {s.x + d * (float) Math.cos(a), s.y + d * (float) Math.sin(a)};
    }

    static Rules.Game play(long seed, int option, int... levels) {
        Rules.Game[] h = {null};
        Rules.Game g = deal(Rules.Game::new, "free", seed, levels.length, option);
        int[] sum = {0};
        g =
                Duels.play(
                        h[0] = g,
                        Rules.Game::new,
                        DominoGames::state,
                        DominoGames::look,
                        who -> {
                            if (!h[0].ended) return -1;
                            int s = 0;
                            for (int p : h[0].score) s += p;
                            need(
                                    s == sum[0] + h[0].gain && (h[0].winner >= 0 || h[0].gain == 0),
                                    "score");
                            sum[0] = s;
                            return Rules.NEXT;
                        },
                        seed,
                        levels);
        look(g);
        need(option == 0 || g.score[g.winner] >= Rules.GOAL[option], "goal");
        return g;
    }

    public static void main(String[] a) {
        duel(
                "Dominoes to 100",
                new String[] {"Easy", "Medium", "Hard"},
                120,
                (i, l) -> play(i, 2, l));
        IntStream.range(0, 100)
                .parallel()
                .forEach(
                        i -> {
                            play(500 + i, 0, 2, 1);
                            play(600 + i, 1, 2, 1, 0);
                            play(700 + i, 2, 2, 1, 0, 1);
                        });
        System.out.printf(
                "ok Dominoes: 660 games kept to the rules, up to %d tiles in a line%n", longest);
    }
}
