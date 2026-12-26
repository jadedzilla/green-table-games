package com.greentable.versus;

import com.greentable.app.Chance;
import com.greentable.app.FakePrefs;

import java.util.*;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.*;
import java.util.stream.IntStream;

/**
 * What the checks of all the games between players share: whole games between computers, with
 * saving and undo tried along the way.
 */
public class Duels {
    public static void need(boolean ok, String what) {
        if (!ok) throw new IllegalStateException(what);
    }

    public static <G extends Match> G deal(
            Supplier<G> blank, String mode, long seed, int players, int option) {
        G g = blank.get();
        g.mode = mode;
        g.seed = seed;
        g.option = option;
        g.person = new boolean[players];
        g.start();
        return g;
    }

    /**
     * Plays to the end. look is called before every move; state must describe everything that
     * matters.
     */
    public static <G extends Match> G play(
            G g,
            Supplier<G> blank,
            Function<G, String> state,
            Consumer<G> look,
            IntUnaryOperator chore,
            long seed,
            int... levels) {
        DoubleSupplier r = Chance.rng(seed + 5);
        List<String> was = new ArrayList<>();
        while (!g.over) {
            need(was.size() < 3000, "game never ends");
            look.accept(g);
            was.add(state.apply(g));
            int m = chore == null ? -1 : chore.applyAsInt(g.turn);
            if (m < 0) m = g.choose(levels[g.turn % levels.length], r);
            need(state.apply(g).equals(was.get(was.size() - 1)), "choosing changed the game");
            need(g.legal(m), "computer broke a rule");
            g.play(m);
        }
        String end = state.apply(g);
        int n = g.moves.size(), k = (int) (r.getAsDouble() * n);
        List<Integer> all = new ArrayList<>(g.moves);
        g.rewind(k);
        need(state.apply(g).equals(was.get(k)), "undo");
        for (int i = k; i < n; i++) g.play(all.get(i));
        need(state.apply(g).equals(end) && g.over, "replay");
        FakePrefs a = new FakePrefs("{}");
        int seats = Math.max(2, g.person.length);
        MatchSave<G> s = new MatchSave<>(a.prefs, seats, false, 0, 0, blank);
        g.rewind(k);
        s.game = g;
        s.won = 3;
        s.save();
        MatchSave<G> t = new MatchSave<>(new FakePrefs(a.text).prefs, seats, false, 0, 0, blank);
        need(t.game != null && t.won == 3 && state.apply(t.game).equals(was.get(k)), "save");
        for (int i = k; i < n; i++) g.play(all.get(i));
        return g;
    }

    public static void duel(
            String game, String[] names, int games, BiFunction<Integer, int[], Match> play) {
        for (int[] q : new int[][] {{2, 1}, {1, 0}, {2, 0}}) {
            LongAdder won = new LongAdder(), tied = new LongAdder();
            IntStream.range(0, games)
                    .parallel()
                    .forEach(
                            i -> {
                                int me = i % 2;
                                List<Integer> w =
                                        play.apply(
                                                        i,
                                                        me == 0
                                                                ? new int[] {q[0], q[1]}
                                                                : new int[] {q[1], q[0]})
                                                .winners();
                                if (w.size() > 1) tied.increment();
                                else if (w.get(0) == me) won.increment();
                            });
            System.out.printf(
                    "%s: %s beats %s in %d of %d%s%n",
                    game,
                    names[q[0]],
                    names[q[1]],
                    won.sum(),
                    games,
                    tied.sum() > 0 ? ", " + tied.sum() + " drawn" : "");
        }
    }
}
