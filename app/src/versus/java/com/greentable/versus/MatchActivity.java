package com.greentable.versus;

import android.view.View;
import android.widget.LinearLayout;
import com.greentable.app.Art;
import com.greentable.app.GameActivity;
import com.greentable.app.Key;
import com.greentable.app.Sound;
import com.greentable.app.Store;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** What the games between players have in common: choosing players, whose turn it is, the computer's moves and how a game ends. */
public abstract class MatchActivity<G extends Match> extends GameActivity<G> {
    protected static final String[] LEVELS = {"Easy", "Medium", "Hard"};
    public static final double[][] DROP = {{330, 0, .08, .14, 1}, {494, .04, .1, .1, 1}}, SCORE = {{659, 0, .3, .16, 0}, {988, .09, .42, .16, 0}};
    protected MatchSave<G> save; private int seen = -1, run; // whose turn is on show, and which visit to the table this is

    // ---------- what each game provides ----------
    protected abstract MatchSave<G> load();
    protected abstract String name();
    /** Makes the move, shows it, and says how many milliseconds that takes. */
    protected abstract int make(int move);
    /** The table should show the game as it now is. */
    protected abstract void refresh();
    protected abstract void showHint(int move);
    /** Is anything hidden from the other players? Then people hand the device over between turns. */
    protected boolean hides() { return false; }
    /** Shows something of its own before play goes on, and calls next() afterwards. */
    protected boolean pause(G g) { return false; }
    /** More rows for the new game screen. */
    protected void rows(LinearLayout to, boolean computer) { }
    protected abstract View prize();
    protected abstract String result(G g);

    @Override protected Store store() { return save = load(); }

    // ---------- home ----------
    private static boolean begun(Match g) { return g != null && !g.moves.isEmpty(); }
    /** For example "You, 2 computers, Easy". */
    private static String who(int people, int computers, int level) { return (people == 1 ? "You" : people + " people") + (computers == 0 ? "" : computers == 1 ? " and the computer, " : " and " + computers + " computers, ") + (computers == 0 ? "" : LEVELS[level]); }
    @Override protected String[] mainButton() {
        G g = save.game; if (begun(g)) return new String[]{"Continue game", who(g.people(), g.person.length - g.people(), g.level)};
        int p = 0, c = 0; for (int s : save.seats) if (s == MatchSave.PERSON) p++; else if (s == MatchSave.COMPUTER) c++; return new String[]{"Play", who(p, c, save.level)};
    }
    @Override protected View homeRow() { return new Key(this, Key.Style.PAPER, low() ? 46 : 56, 22, low() ? 5 : 12).label(begun(save.game) ? "New game" : "Choose players", 19).tap(this::setUp); }
    @Override protected String dailyName() { return "game"; }
    @Override protected String thing() { return "game"; }
    @Override protected boolean dailyStarted() { return begun(save.dailyGame) && save.dailyGame.key.equals(Store.day(0)); }
    @Override protected String wins() { return save.won > 0 ? save.won + (save.won == 1 ? " game" : " games") + " won so far" : ""; }

    /** Who plays, and how well the computer does. */
    protected final void setUp() {
        show(false, null, "New game", new String[0], () -> {
            LinearLayout b = stack(false); String[] seat = {"", save.seats.length == 2 ? "Play against" : "Second player", "Third player", "Fourth player"}; boolean computer = false;
            for (int i = 1; i < save.seats.length; i++) {
                int n = i; List<View> k = new ArrayList<>(); for (int s : i == 1 ? new int[]{MatchSave.COMPUTER, MatchSave.PERSON} : new int[]{MatchSave.NONE, MatchSave.COMPUTER, MatchSave.PERSON}) k.add(pick(s == MatchSave.NONE ? "None" : s == MatchSave.COMPUTER ? "Computer" : "Person", save.seats[i] == s, () -> save.seats[n] = s));
                row(b, seat[i], k); computer |= save.seats[i] == MatchSave.COMPUTER;
            }
            if (computer) { List<View> k = new ArrayList<>(); for (int i = 0; i < 3; i++) { int n = i; k.add(pick(LEVELS[i], save.level == i, () -> save.level = n)); } row(b, low() ? "Computer level" : "How well the computer plays", k); }
            rows(b, computer); return b;
        }, true, new Object[]{"Start", (Runnable) this::again}, new Object[]{"Cancel", null});
    }
    protected final Key pick(String text, boolean on, Runnable r) { return choice(text, null, on, Key.Style.TAN, () -> { r.run(); save.save(); redo(); }); }
    /** Choices under their name, or beside it on short screens. */
    protected final void row(LinearLayout to, String name, List<View> choices) {
        List<View> k = new ArrayList<>(choices);
        View t = Key.text(this, name, low() ? 16 : 18, true, Key.DARK); if (low()) k.add(0, t); else add(to, t, FILL, WRAP, 10); add(to, across(8, k.toArray(new View[0])), FILL, WRAP, 4);
    }

    // ---------- playing ----------
    private void again() { save.fresh(); begin(save.game); }
    @Override protected final void start(boolean daily, boolean again) { begin(save.open(daily, again)); }
    private void begin(G g) { run++; seen = -1; save.save(); open(g); next(); }
    /** Like soon, but also forgotten once the player has left the table and come back. */
    protected final void then(int ms, Runnable r) { int n = run; soon(ms, () -> { if (n == run) r.run(); }); }
    public final String name(int i) {
        boolean[] p = game().person; int same = 0, all = 0; for (int j = 0; j < p.length; j++) if (p[j] == p[i]) { all++; if (j <= i) same++; } return p[i] ? all == 1 ? "You" : "Player " + same : all == 1 ? "Computer" : "Computer " + same;
    }
    protected static String says(String who, String you, String other) { return who + " " + (who.equals("You") ? you : other); }
    public final boolean mine() { G g = game(); return !busy && g != null && !g.over && g.person[g.turn] && seen == g.turn; }
    /** Whose hidden things may be seen, or -1 while the device changes hands. */
    public final int seer() { G g = game(); if (!hides()) return g.turn; if (g.people() == 1) { for (int i = 0; i < g.person.length; i++) if (g.person[i]) return i; } return seen; }

    /** Carries on with whoever's turn it is. */
    protected final void next() {
        G g = game(); if (g.over) { over(); return; } if (pause(g)) { busy = true; status(); return; }
        if (g.person[g.turn]) { busy = false; if (seen != g.turn) { seen = hides() && g.people() > 1 ? -1 : g.turn; if (seen < 0) handOver(); } status(); refresh(); return; }
        busy = true; if (g.people() > 1) seen = -1; status(); refresh(); int n = run, wait = g.moves.isEmpty() ? 900 : 600;
        then(wait, () -> Art.WORK.execute(() -> { int m = g.choose(g.level, Math::random); runOnUiThread(() -> { if (n == run && game() == g) act(m); }); }));
    }
    /** Makes a move for whoever's turn it is, then goes on. */
    public final void act(int move) { busy = true; int wait = make(move); moved(); then(wait, this::next); }
    private void handOver() {
        G g = game(); int t = g.turn; String who = name(t);
        show(true, null, who + "'s turn", new String[]{"Pass the device to " + who + ". The tiles stay hidden until the button is pressed."}, null, true, new Object[]{"Show my tiles", (Runnable) () -> { if (game() == g && g.turn == t) { seen = t; status(); refresh(); } }});
    }
    /** A tap on hidden tiles asks again. */
    public final void hidden() { G g = game(); if (!busy && !g.over && g.person[g.turn] && seen != g.turn) handOver(); }
    private void over() {
        G g = game(); busy = true; status(); refresh(); List<Integer> w = g.winners(); boolean alone = g.people() == 1, tie = w.size() > 1, won = alone && !tie && g.person[w.get(0)]; if (won) save.won++; if (g.daily()) { save.dailyWon(g.key); save.dailyGame = null; } else save.game = null; save.save();
        List<String> text = new ArrayList<>(); text.add(result(g)); if (g.daily()) text.add(save.comeBack("game")); String title = tie ? "A tie!" : won ? "You win!" : name(w.get(0)) + (alone ? " wins this time" : " wins!");
        then(700, () -> { if (!alone || won) play(Sound.WIN); show(true, prize(), title, text.toArray(new String[0]), null, true, new Object[]{g.daily() ? "Play another game" : "Play again", (Runnable) () -> { if (g.daily()) start(false, false); else again(); }}, new Object[]{"Home", (Runnable) this::home}); });
    }
    /** Everyone's points, the best first. */
    protected final String scores(G g) { List<Integer> order = new ArrayList<>(); for (int i = 0; i < g.person.length; i++) order.add(i); order.sort((a, b) -> g.points(b) - g.points(a)); return order.stream().map(i -> name(i) + ": " + g.points(i)).collect(Collectors.joining("\n")); }

    // ---------- the frame around the table ----------
    @Override protected final boolean isDaily(G g) { return g.daily(); }
    @Override protected String title(G g) { return g.daily() ? "Daily Game" : g.people() < g.person.length ? LEVELS[g.level] + " Game" : name(); }
    @Override protected String left(G g) { if (g.over) return "Game over"; String who = name(g.turn); return !g.person[g.turn] ? who + " is thinking" : who.equals("You") ? "Your turn" : who + "'s turn"; }
    @Override protected boolean canUndo(G g) { return mine() && g.back() >= 0; }
    @Override protected Object[][] menuExtras() { return game().daily() ? super.menuExtras() : new Object[][]{{"New game", (Runnable) this::setUp}}; }
    @Override protected void undo() { G g = game(); if (!mine() || g.back() < 0) return; g.rewind(g.back()); seen = g.turn; play(Sound.PICK); refresh(); moved(); }
    /** Not when people play each other: that would be help from outside. */
    @Override protected boolean hasHint(G g) { return g.people() == 1; }
    @Override protected void hint() {
        if (!mine()) return; G g = game(); int n = run; busy = true; Art.WORK.execute(() -> { int m = g.choose(Match.HARD, Math::random); runOnUiThread(() -> { if (n != run || game() != g) return; busy = false; play(Sound.PICK); showHint(m); }); });
    }
    @Override protected Key tool() { return tool(Art.Icon.NEW, "New", this::setUp); }
}
