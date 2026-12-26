package com.greentable.reversi;

import static com.greentable.versus.Duels.*;

import com.greentable.versus.*;

import java.util.*;

/** Every position is checked against rules written a second, plainer way. */
public class ReversiGames {
    static String state(Rules.Game g) {
        return g.discs[0] + " " + g.discs[1] + " " + g.turn + g.over;
    }

    static List<Integer> turned(Rules.Game g, int side, int at) {
        List<Integer> o = new ArrayList<>();
        if (who(g, at) >= 0) return o;
        for (int dy = -1; dy < 2; dy++)
            for (int dx = -1; dx < 2; dx++) {
                if (dx == 0 && dy == 0) continue;
                List<Integer> run = new ArrayList<>();
                int x = at % 8 + dx, y = at / 8 + dy;
                while (x >= 0 && y >= 0 && x < 8 && y < 8 && who(g, y * 8 + x) == 1 - side) {
                    run.add(y * 8 + x);
                    x += dx;
                    y += dy;
                }
                if (x >= 0 && y >= 0 && x < 8 && y < 8 && who(g, y * 8 + x) == side) o.addAll(run);
            }
        return o;
    }

    static int who(Rules.Game g, int at) {
        return (g.discs[0] >>> at & 1) != 0 ? 0 : (g.discs[1] >>> at & 1) != 0 ? 1 : -1;
    }

    static void look(Rules.Game g) {
        need((g.discs[0] & g.discs[1]) == 0, "two discs on a square");
        int n = 0;
        for (int i = 0; i < 64; i++) {
            List<Integer> t = turned(g, g.turn, i);
            need(g.legal(i) == !t.isEmpty(), "legal");
            if (!t.isEmpty()) {
                n++;
                long f = 0;
                for (int q : t) f |= 1L << q;
                need(f == Rules.flips(g.discs[g.turn], g.discs[1 - g.turn], i), "flips");
            }
        }
        need(n > 0, "nothing to play");
    }

    static Rules.Game play(String mode, long seed, int... levels) {
        Rules.Game g =
                Duels.play(
                        deal(Rules.Game::new, mode, seed, 2, 0),
                        Rules.Game::new,
                        ReversiGames::state,
                        ReversiGames::look,
                        null,
                        seed,
                        levels);
        for (int s = 0; s < 2; s++)
            for (int i = 0; i < 64; i++) need(turned(g, s, i).isEmpty(), "ended early");
        return g;
    }

    public static void main(String[] a) {
        duel("Reversi", new String[] {"Easy", "Medium", "Hard"}, 100, (i, l) -> play("free", i, l));
        Set<String> days = new HashSet<>();
        for (int d = 0; d < 60; d++) {
            Rules.Game g = play("daily", 20270100 + d, 1, 0);
            g.rewind(0);
            days.add(state(g));
            need(g.turn == 0, "daily start");
        }
        long t = System.nanoTime(), most = 0;
        Rules.Game g = deal(Rules.Game::new, "free", 1, 2, 0);
        while (!g.over) {
            long q = System.nanoTime();
            int m = g.choose(2, Math::random);
            most = Math.max(most, System.nanoTime() - q);
            g.play(m);
        }
        System.out.printf(
                "ok Reversi: 360 games kept to the rules, %d different days, slowest hard move %d"
                    + " ms%n",
                days.size(), most / 1000000);
    }
}
