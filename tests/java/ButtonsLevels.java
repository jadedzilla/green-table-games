package com.greentable.buttons;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

/**
 * Plays every level of Buttons many times, the way an unhurried person might, and checks each round
 * on the way. With "make" it prints how many moves to allow; without, it checks that the levels can
 * be done in the moves they have.
 */
public final class ButtonsLevels {
    private static void must(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    /** Now and then the best move, mostly the best of a few that catch the eye. */
    private static int[] pick(Rules.Board b, Random r) {
        List<int[]> all = b.all();
        if (r.nextInt(3) == 0) return b.hint();
        int[] best = null;
        double top = -1e9;
        for (int i = 0; i < 4; i++) {
            int[] m = all.get(r.nextInt(all.size()));
            double v = b.worth(m);
            if (v > top) {
                top = v;
                best = m;
            }
        }
        return best;
    }

    private static void check(Rules.Board b, int[] was, List<Rules.Step> steps) {
        for (Rules.Step s : steps) {
            boolean[] used = new boolean[b.at.length];
            for (int q = 0; q < b.at.length; q++) {
                must((s.after[q] == Rules.HOLE) == (b.at[q] == Rules.HOLE), "holes stay");
                int f = s.from[q];
                if (f < 0) must(Rules.Board.button(s.after[q]), "only buttons fall in");
                else {
                    must(!used[f], "nothing doubles");
                    used[f] = true;
                    must(s.mixed || f % b.w == q % b.w && f <= q, "pieces only drop");
                    if (!s.mixed && s.made[f] == Rules.HOLE)
                        must(s.after[q] == s.before[f] && !s.gone[f], "pieces stay the same");
                }
            }
            if (s.mixed) continue;
            must(contains(s.gone), "something comes off");
        }
        for (int i = 1; i < steps.size(); i++)
            must(Arrays.equals(steps.get(i).before, steps.get(i - 1).after), "rounds join up");
        must(Arrays.equals(steps.get(steps.size() - 1).after, b.at), "the last round is the board");
        must(b.won() || !b.all().isEmpty(), "there is always a move");
        for (int q = 0; q < b.at.length; q++) must(b.patch[q] <= was[q], "squares stay sewn");
    }

    private static boolean contains(boolean[] a) {
        for (boolean v : a) if (v) return true;
        return false;
    }

    /** How many moves it took. */
    private static int play(int p, long seed) {
        Rules.Board b = Rules.deal(p, seed, 0);
        Random r = new Random(seed);
        for (int n = 1; n < 1000; n++) {
            int[] was = b.patch.clone(), m = pick(b, r);
            check(b, was, b.play(m[0], m[1], false));
            if (n % 7 == 0) {
                Rules.Board c = Rules.deal(p, 1, 0);
                c.read(b.text());
                must(c.text().equals(b.text()), "a saved board comes back the same");
            }
            if (b.won()) return n;
        }
        throw new AssertionError("level " + p + " never ends");
    }

    public static void main(String[] a) {
        boolean make = a.length > 0;
        int games = make ? 60 : 30;
        int[][] took =
                IntStream.rangeClosed(1, Moves.LIST.length)
                        .parallel()
                        .mapToObj(
                                p ->
                                        IntStream.range(0, games)
                                                .map(
                                                        i ->
                                                                play(
                                                                        p,
                                                                        i == 0
                                                                                ? p * 7919L + 5
                                                                                : i * 104729L + p))
                                                .sorted()
                                                .toArray())
                        .toArray(int[][]::new);
        if (make) {
            List<String> out = new ArrayList<>();
            for (int[] t : took) out.add("" + Math.max(12, t[games * 85 / 100] + 2));
            System.out.println(String.join(" ", out));
            return;
        }
        int won = 0, least = games, hardest = 0;
        for (int p = 0; p < took.length; p++) {
            int n = 0;
            for (int t : took[p]) if (t <= Moves.LIST[p]) n++;
            won += n;
            if (n < least) {
                least = n;
                hardest = p + 1;
            }
        }
        must(least >= games * 6 / 10, "level " + hardest + " is too hard");
        System.out.printf(
                "ok Buttons: %d levels, won %d%% of the time, the hardest (%d) %d%%%n",
                took.length, 100 * won / games / took.length, hardest, 100 * least / games);
    }
}
