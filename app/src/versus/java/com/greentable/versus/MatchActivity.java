package com.greentable.versus;

import android.view.View;

import com.greentable.app.Art;
import com.greentable.app.Key;
import com.greentable.app.Sound;
import com.greentable.app.Store;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * What the board games and dominoes have in common: whose turn it is, the computer's moves and how
 * a game ends.
 */
public abstract class MatchActivity<G extends Match> extends PlayersActivity<G> {
    protected MatchSave<G> save;
    private int seen = -1; // whose turn is on show

    // ---------- what each game provides ----------
    protected abstract MatchSave<G> load();

    /** Makes the move, shows it, and says how many milliseconds that takes. */
    protected abstract int make(int move);

    /** The table should show the game as it now is. */
    protected abstract void refresh();

    protected abstract void showHint(int move);

    /**
     * Is anything hidden from the other players? Then people hand the device over between turns.
     */
    protected boolean hides() {
        return false;
    }

    /** Shows something of its own before play goes on, and calls next() afterwards. */
    protected boolean pause(G g) {
        return false;
    }

    protected abstract View prize();

    protected abstract String result(G g);

    @Override
    protected Store store() {
        return save = load();
    }

    // ---------- who plays ----------
    private final Choices choices =
            new Choices() {
                @Override
                public int[] seats() {
                    return save.seats;
                }

                @Override
                public int level() {
                    return save.level;
                }

                @Override
                public void level(int level) {
                    save.level = level;
                }

                @Override
                public int won() {
                    return save.won;
                }

                @Override
                public void save() {
                    save.save();
                }
            };

    @Override
    protected final Choices choices() {
        return choices;
    }

    @Override
    protected final G saved(boolean daily) {
        return daily ? save.dailyGame : save.game;
    }

    @Override
    protected final boolean begun(G g) {
        return !g.moves.isEmpty();
    }

    @Override
    protected final boolean today(G g) {
        return g.key.equals(Store.day(0));
    }

    @Override
    protected final boolean[] persons(G g) {
        return g.person;
    }

    @Override
    protected final int level(G g) {
        return g.level;
    }

    // ---------- playing ----------
    @Override
    protected final void again() {
        save.fresh();
        begin(save.game);
    }

    @Override
    protected final void start(boolean daily, boolean again) {
        begin(save.open(daily, again));
    }

    private void begin(G g) {
        run++;
        seen = -1;
        save.save();
        open(g);
        next();
    }

    public final boolean mine() {
        G g = game();
        return !busy && g != null && !g.over && g.person[g.turn] && seen == g.turn;
    }

    /** Whose hidden things may be seen, or -1 while the device changes hands. */
    public final int seer() {
        G g = game();
        if (!hides()) return g.turn;
        if (g.people() == 1) {
            for (int i = 0; i < g.person.length; i++) if (g.person[i]) return i;
        }
        return seen;
    }

    /** Carries on with whoever's turn it is. */
    protected final void next() {
        G g = game();
        if (g.over) {
            over();
            return;
        }
        if (pause(g)) {
            busy = true;
            status();
            return;
        }
        if (g.person[g.turn]) {
            busy = false;
            if (seen != g.turn) {
                seen = hides() && g.people() > 1 ? -1 : g.turn;
                if (seen < 0) handOver();
            }
            status();
            refresh();
            return;
        }
        busy = true;
        if (g.people() > 1) seen = -1;
        status();
        refresh();
        int n = run, wait = g.moves.isEmpty() ? 900 : 600;
        then(
                wait,
                () ->
                        Art.WORK.execute(
                                () -> {
                                    int m = g.choose(g.level, Math::random);
                                    runOnUiThread(
                                            () -> {
                                                if (n == run && game() == g) act(m);
                                            });
                                }));
    }

    /** Makes a move for whoever's turn it is, then goes on. */
    public final void act(int move) {
        busy = true;
        int wait = make(move);
        moved();
        then(wait, this::next);
    }

    private void handOver() {
        G g = game();
        int t = g.turn;
        String who = name(t);
        pass(
                who,
                () -> {
                    if (game() == g && g.turn == t) {
                        seen = t;
                        status();
                        refresh();
                    }
                });
    }

    /** A tap on hidden tiles asks again. */
    public final void hidden() {
        G g = game();
        if (!busy && !g.over && g.person[g.turn] && seen != g.turn) handOver();
    }

    private void over() {
        G g = game();
        busy = true;
        status();
        refresh();
        List<Integer> w = g.winners();
        boolean alone = g.people() == 1,
                tie = w.size() > 1,
                won = alone && !tie && g.person[w.get(0)];
        if (won) save.won++;
        if (g.daily()) {
            save.dailyWon(g.key);
            save.dailyGame = null;
        } else save.game = null;
        save.save();
        List<String> text = new ArrayList<>();
        text.add(result(g));
        if (g.daily()) text.add(save.comeBack("game"));
        String title =
                tie
                        ? "A tie!"
                        : won
                                ? "You win!"
                                : name(w.get(0)) + (alone ? " wins this time" : " wins!");
        then(
                700,
                () -> {
                    if (!alone || won) play(Sound.WIN);
                    ending(prize(), title, text, g.daily());
                });
    }

    /** Everyone's points, the best first. */
    protected final String scores(G g) {
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < g.person.length; i++) order.add(i);
        order.sort((a, b) -> g.points(b) - g.points(a));
        return order.stream()
                .map(i -> name(i) + ": " + g.points(i))
                .collect(Collectors.joining("\n"));
    }

    // ---------- the frame around the table ----------
    @Override
    protected final boolean isDaily(G g) {
        return g.daily();
    }

    @Override
    protected String left(G g) {
        if (g.over) return "Game over";
        String who = name(g.turn);
        return !g.person[g.turn]
                ? who + " is thinking"
                : who.equals("You") ? "Your turn" : who + "'s turn";
    }

    @Override
    protected boolean canUndo(G g) {
        return mine() && g.back() >= 0;
    }

    @Override
    protected void undo() {
        G g = game();
        if (!mine() || g.back() < 0) return;
        g.rewind(g.back());
        seen = g.turn;
        play(Sound.PICK);
        refresh();
        moved();
    }

    @Override
    protected void hint() {
        if (!mine()) return;
        G g = game();
        int n = run;
        busy = true;
        Art.WORK.execute(
                () -> {
                    int m = g.choose(Match.HARD, Math::random);
                    runOnUiThread(
                            () -> {
                                if (n != run || game() != g) return;
                                busy = false;
                                play(Sound.PICK);
                                showHint(m);
                            });
                });
    }

    @Override
    protected Key tool() {
        return tool(Art.Icon.NEW, "New", this::setUp);
    }
}
