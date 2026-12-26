package com.greentable.versus;

import android.view.View;
import android.widget.LinearLayout;

import com.greentable.app.GameActivity;
import com.greentable.app.Key;

import java.util.ArrayList;
import java.util.List;

/** What the games for several players have in common: who plays, and what they are called. */
public abstract class PlayersActivity<G> extends GameActivity<G> {
    protected static final int NONE = MatchSave.NONE,
            PERSON = MatchSave.PERSON,
            COMPUTER = MatchSave.COMPUTER;
    private static final String[] LEVELS = {"Easy", "Medium", "Hard"};
    protected int run; // which visit to the table this is

    /** The choices for the next game, as they are saved. */
    protected interface Choices {
        /** NONE, PERSON or COMPUTER for each seat. The first is always a person. */
        int[] seats();

        int level();

        void level(int level);

        int won();

        void save();
    }

    // ---------- what each game provides ----------
    protected abstract String name();

    protected abstract Choices choices();

    /** The saved game, or null. */
    protected abstract G saved(boolean daily);

    /** Has anyone made a move in it? */
    protected abstract boolean begun(G g);

    protected abstract boolean today(G g);

    /** Whether each player is a person. */
    protected abstract boolean[] persons(G g);

    protected abstract int level(G g);

    /** Starts a new game with these choices. */
    protected abstract void again();

    /** More rows for the new game screen. */
    protected void rows(LinearLayout to, boolean computer) {}

    protected final int people(G g) {
        int n = 0;
        for (boolean b : persons(g)) if (b) n++;
        return n;
    }

    // ---------- home ----------
    /** For example "You and 2 computers, Easy". */
    private static String who(int people, int computers, int level) {
        String s = people == 1 ? "You" : people + " people";
        if (computers == 0) return s;
        return s
                + (computers == 1 ? " and the computer, " : " and " + computers + " computers, ")
                + LEVELS[level];
    }

    @Override
    protected String[] mainButton() {
        G g = saved(false);
        if (g != null && begun(g))
            return new String[] {
                "Continue game", who(people(g), persons(g).length - people(g), level(g))
            };
        int p = 0, c = 0;
        for (int s : choices().seats())
            if (s == PERSON) p++;
            else if (s == COMPUTER) c++;
        return new String[] {"Play", who(p, c, choices().level())};
    }

    @Override
    protected View homeRow() {
        G g = saved(false);
        return new Key(this, Key.Style.PAPER, low() ? 46 : 56, 22, low() ? 5 : 12)
                .label(g != null && begun(g) ? "New game" : "Choose players", 19)
                .tap(this::setUp);
    }

    @Override
    protected String dailyName() {
        return "game";
    }

    @Override
    protected String thing() {
        return "game";
    }

    @Override
    protected boolean dailyStarted() {
        G g = saved(true);
        return g != null && begun(g) && today(g);
    }

    @Override
    protected String wins() {
        int n = choices().won();
        return n > 0 ? n + (n == 1 ? " game" : " games") + " won so far" : "";
    }

    /** Who plays, and how well the computer does. */
    protected final void setUp() {
        show(
                false,
                null,
                "New game",
                new String[0],
                () -> {
                    Choices t = choices();
                    int[] seats = t.seats();
                    LinearLayout b = stack(false);
                    String[]
                            seat =
                                    {
                                        "",
                                        seats.length == 2 ? "Play against" : "Second player",
                                        "Third player",
                                        "Fourth player"
                                    },
                            kind = {"None", "Person", "Computer"};
                    boolean computer = false;
                    for (int i = 1; i < seats.length; i++) {
                        int n = i;
                        List<View> k = new ArrayList<>();
                        for (int s :
                                i == 1
                                        ? new int[] {COMPUTER, PERSON}
                                        : new int[] {NONE, COMPUTER, PERSON})
                            k.add(pick(kind[s], seats[i] == s, () -> seats[n] = s));
                        row(b, seat[i], k);
                        computer |= seats[i] == COMPUTER;
                    }
                    if (computer) {
                        List<View> k = new ArrayList<>();
                        for (int i = 0; i < LEVELS.length; i++) {
                            int n = i;
                            k.add(pick(LEVELS[i], t.level() == i, () -> t.level(n)));
                        }
                        row(b, low() ? "Computer level" : "How well the computer plays", k);
                    }
                    rows(b, computer);
                    return b;
                },
                true,
                new Object[] {"Start", (Runnable) this::again},
                new Object[] {"Cancel", null});
    }

    protected final Key pick(String text, boolean on, Runnable r) {
        return choice(
                        text,
                        null,
                        on,
                        Key.Style.TAN,
                        () -> {
                            r.run();
                            choices().save();
                            redo();
                        })
                .size(narrow() ? 17 : 19);
    }

    /** Choices under their name, or beside it on short screens. */
    protected final void row(LinearLayout to, String name, List<View> choices) {
        List<View> k = new ArrayList<>(choices);
        View t = Key.text(this, name, low() ? 16 : 18, true, Key.DARK);
        if (low()) k.add(0, t);
        else add(to, t, FILL, WRAP, 10);
        add(to, across(8, k.toArray(new View[0])), FILL, WRAP, 4);
    }

    // ---------- playing ----------
    /** Like soon, but also forgotten once the player has left the table and come back. */
    protected final void then(int ms, Runnable r) {
        int n = run;
        soon(
                ms,
                () -> {
                    if (n == run) r.run();
                });
    }

    /** What player i is called. */
    public final String name(int i) {
        boolean[] p = persons(game());
        int same = 0, all = 0;
        for (int j = 0; j < p.length; j++)
            if (p[j] == p[i]) {
                all++;
                if (j <= i) same++;
            }
        return p[i]
                ? all == 1 ? "You" : "Player " + same
                : all == 1 ? "Computer" : "Computer " + same;
    }

    protected static String says(String who, String you, String other) {
        return who + " " + (who.equals("You") ? you : other);
    }

    /** Hides the tiles until the next player has the device. */
    protected final void pass(String who, Runnable show) {
        show(
                true,
                null,
                who + "'s turn",
                new String[] {
                    "Pass the device to "
                            + who
                            + ". The tiles stay hidden until the button is pressed."
                },
                null,
                true,
                new Object[] {"Show my tiles", show});
    }

    /** What to do when a game is over, under its result. */
    protected final void ending(View art, String title, List<String> text, boolean daily) {
        show(
                true,
                art,
                title,
                text.toArray(new String[0]),
                null,
                true,
                new Object[] {
                    daily ? "Play another game" : "Play again",
                    (Runnable)
                            () -> {
                                if (daily) start(false, false);
                                else again();
                            }
                },
                new Object[] {"Home", (Runnable) this::home});
    }

    // ---------- the frame around the table ----------
    @Override
    protected String title(G g) {
        return isDaily(g)
                ? "Daily Game"
                : people(g) < persons(g).length ? LEVELS[level(g)] + " Game" : name();
    }

    @Override
    protected Object[][] menuExtras() {
        return isDaily(game())
                ? super.menuExtras()
                : new Object[][] {{"New game", (Runnable) this::setUp}};
    }

    /** Not when people play each other: that would be help from outside. */
    @Override
    protected boolean hasHint(G g) {
        return people(g) == 1;
    }
}
