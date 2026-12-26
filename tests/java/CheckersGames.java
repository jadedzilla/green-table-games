package com.greentable.checkers;

import static com.greentable.versus.Duels.*;

import com.greentable.versus.*;

import java.util.*;

/** Every position's moves are checked against rules written a second, plainer way. */
public class CheckersGames {
    static String state(Rules.Game g) {
        return Arrays.toString(g.board) + g.turn + g.over + g.quiet;
    }

    /** Moves as text: the squares passed, as the board looks afterwards. */
    static Set<String> plain(int[] b, int side) {
        Set<String> steps = new TreeSet<>(), jumps = new TreeSet<>();
        for (int r = 0; r < 8; r++)
            for (int c = 0; c < 8; c++) {
                int p = b[r * 8 + c];
                if (p == 0 || p > 0 != (side == 0)) continue;
                hop(b, r, c, p, "" + (r * 8 + c), jumps);
                for (int dr = -1; dr < 2; dr += 2)
                    for (int dc = -1; dc < 2; dc += 2)
                        if ((Math.abs(p) == 2 || dr == -p)
                                && in(r + dr, c + dc)
                                && b[(r + dr) * 8 + c + dc] == 0)
                            steps.add(r * 8 + c + " " + ((r + dr) * 8 + c + dc));
            }
        return jumps.isEmpty() ? steps : jumps;
    }

    static boolean in(int r, int c) {
        return r >= 0 && c >= 0 && r < 8 && c < 8;
    }

    static boolean hop(int[] was, int r, int c, int p, String path, Set<String> out) {
        boolean any = false;
        for (int dr = -1; dr < 2; dr += 2)
            for (int dc = -1; dc < 2; dc += 2) {
                if (Math.abs(p) == 1 && dr != -p || !in(r + 2 * dr, c + 2 * dc)) continue;
                int over = (r + dr) * 8 + c + dc, to = (r + 2 * dr) * 8 + c + 2 * dc;
                if (was[over] * p >= 0 || was[to] != 0) continue;
                int[] b = was.clone();
                b[r * 8 + c] = 0;
                b[over] = 0;
                b[to] = p;
                any = true;
                String on = path + " " + to;
                if (Math.abs(p) == 1 && (to < 8 || to >= 56)) out.add(on);
                else if (!hop(b, r + 2 * dr, c + 2 * dc, p, on, out)) out.add(on);
            }
        return any;
    }

    static String text(int[] b, int m) {
        StringBuilder s = new StringBuilder();
        for (int q : Rules.path(b, m)) s.append(s.length() > 0 ? " " : "").append(q);
        return s.toString();
    }

    static int longest;

    static void look(Rules.Game g) {
        Set<String> o = new TreeSet<>();
        for (int m : g.open) {
            o.add(text(g.board, m));
            longest = Math.max(longest, Rules.hops(m));
            int[] b = g.board.clone(), p = Rules.path(b, m);
            int before = g.points(1 - g.turn);
            Rules.make(b, m);
            int after = 0;
            for (int q : b) if (q != 0 && q > 0 == (g.turn == 1)) after++;
            need(before - after == (g.jumping() ? Rules.hops(m) : 0), "taken");
            need(b[p[p.length - 1]] != 0, "piece lost");
        }
        need(o.equals(plain(g.board, g.turn)), "moves " + o + " " + plain(g.board, g.turn));
        for (int i = 0; i < 64; i++) {
            need(g.board[i] == 0 || (i / 8 + i) % 2 == 1, "light square");
            need(!(g.board[i] == 1 && i < 8 || g.board[i] == -1 && i >= 56), "not crowned");
        }
    }

    static Rules.Game play(String mode, long seed, int... levels) {
        return Duels.play(
                deal(Rules.Game::new, mode, seed, 2, 0),
                Rules.Game::new,
                CheckersGames::state,
                CheckersGames::look,
                null,
                seed,
                levels);
    }

    public static void main(String[] a) {
        duel("Checkers", new String[] {"Easy", "Medium", "Hard"}, 40, (i, l) -> play("free", i, l));
        Set<String> days = new HashSet<>();
        for (int d = 0; d < 60; d++) {
            Rules.Game g = play("daily", 20270100 + d, 1, 0);
            g.rewind(0);
            days.add(state(g));
            need(g.points(0) == 12 && g.points(1) == 12 && !g.jumping(), "daily start");
        }
        long most = 0;
        Rules.Game g = deal(Rules.Game::new, "free", 1, 2, 0);
        while (!g.over) {
            long q = System.nanoTime();
            int m = g.choose(2, Math::random);
            most = Math.max(most, System.nanoTime() - q);
            g.play(m);
        }
        System.out.printf(
                "ok Checkers: 180 games kept to the rules, up to %d jumps in a move, %d different"
                    + " days, slowest hard move %d ms%n",
                longest, days.size(), most / 1000000);
    }
}
