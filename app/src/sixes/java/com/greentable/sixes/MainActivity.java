package com.greentable.sixes;

import android.graphics.Bitmap;
import android.graphics.Paint;
import android.view.View;
import android.widget.LinearLayout;
import com.greentable.app.Art;
import com.greentable.app.Block;
import com.greentable.app.Chance;
import com.greentable.app.GameActivity;
import com.greentable.app.Key;
import com.greentable.app.Pen;
import com.greentable.app.Sound;
import com.greentable.app.Store;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.stream.Collectors;

/** Green Table Sixes. Keep this name and the save file's name: updates rely on them to find shortcuts and saved games. */
public final class MainActivity extends GameActivity<Rules.Game> {
    private static final String[] LEVELS = {"Easy", "Medium", "Hard"};
    private Save save; private TableView table; private Key third;
    private int seen = -1, run; // whose tiles are on show, and which visit to the table this is

    @Override protected Store store() { return save = new Save(getSharedPreferences("sixes", MODE_PRIVATE)); }

    // ---------- home ----------
    @Override protected View logo() {
        return new Art.Logo(this, "sixes", 490f, new int[]{0xFF55A9FF, 0xFF1D66C4, 0xFF08264F}, g -> { g.fill(Pen.outline("sixes-star"), 0xFFFFC928); g.line(Pen.outline("sixes-star"), Pen.INK, 3.6f); }); // a star for the dot
    }
    private static List<Bitmap> tiles(List<Integer> t, float w, boolean letters) { return t.parallelStream().map(i -> TileArt.tile(i, w, letters)).collect(Collectors.toList()); }
    private static Paint smooth() { return new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG); }
    @Override protected View samples() { return fan(Arrays.asList(0, 14, 8, 22, 29)); }
    /** A few tiles side by side, tilted like a hand of cards. */
    private View fan(List<Integer> t) {
        boolean letters = save.letters;
        return new Art.Picture(this, "fan" + t + letters, (c, w, h) -> {
            int n = t.size(); float tw = Math.min(h / (1.3f + (n - 1) / 2f * .11f), w / (n * 1.14f + .5f)); int pad = Block.pad(tw); List<Bitmap> pics = tiles(t, tw, letters); Paint p = smooth();
            for (int i = 0; i < n; i++) { float u = i - (n - 1) / 2f; c.save(); c.translate(w / 2f - tw * .05f + u * tw * 1.14f, h / 2f - tw * .05f + (Math.abs(u) - (n - 1) / 4f) * tw * .08f); c.rotate((float) Math.toDegrees(u * .07)); c.drawBitmap(pics.get(i), -tw / 2 - pad, -tw / 2 - pad, p); c.restore(); }
        });
    }
    /** Loose tiles. The lowest row runs off the screen on purpose. */
    @Override protected View heap() {
        boolean letters = save.letters; float dp = getResources().getDisplayMetrics().density;
        return new Art.Picture(this, "heap" + letters, (c, w, h) -> {
            float tw = w / (w > h ? 12 : 6.4f), s = tw * .95f; int cols = (int) Math.ceil(w / tw) + 1, pad = Block.pad(s); float[] cuts = {.92f, .74f, .62f, .7f};
            DoubleSupplier r = Chance.rng(6); List<Integer> bag = new ArrayList<>(), use = new ArrayList<>(); for (int i = 0; i < Rules.KINDS; i++) bag.add(i); Chance.mix(bag, r); List<float[]> spots = new ArrayList<>();
            for (int j = 0; j < 4; j++) for (int i = 0; i < cols; i++) if (Art.heapHigh(i, tw, w, h, dp, cuts) > j) {
                use.add(bag.get(spots.size() % Rules.KINDS)); spots.add(new float[]{(i + .5f) * tw - tw * .1f * (j % 2), h - .42f * tw - tw * 1.01f * j, (float) Math.toDegrees((r.getAsDouble() - .5) * .12)});
            }
            List<Bitmap> pics = tiles(use, s, letters); Paint p = smooth(); for (int i = 0; i < spots.size(); i++) { float[] q = spots.get(i); c.save(); c.translate(q[0], q[1]); c.rotate(q[2]); c.drawBitmap(pics.get(i), -tw / 2 - pad, -tw / 2 - pad, p); c.restore(); }
        });
    }
    private static boolean begun(Rules.Game g) { return g != null && !g.table.isEmpty(); }
    /** For example "You, 2 computers, Easy". */
    private static String who(int people, int computers, int level) { return (people == 1 ? "You" : people + " people") + (computers == 0 ? "" : computers == 1 ? " and the computer, " : " and " + computers + " computers, ") + (computers == 0 ? "" : LEVELS[level]); }
    @Override protected String[] mainButton() {
        Rules.Game g = save.game; if (begun(g)) return new String[]{"Continue game", who(g.people(), g.players.size() - g.people(), g.level)};
        int p = 0, c = 0; for (int s : save.seats) if (s == Save.PERSON) p++; else if (s == Save.COMPUTER) c++; return new String[]{"Play", who(p, c, save.level)};
    }
    @Override protected View homeRow() { return new Key(this, Key.Style.PAPER, low() ? 46 : 56, 22, low() ? 5 : 12).label(begun(save.game) ? "New game" : "Choose players", 19).tap(this::setUp); }
    @Override protected String dailyName() { return "game"; }
    @Override protected String thing() { return "game"; }
    @Override protected boolean dailyStarted() { return begun(save.dailyGame) && save.dailyGame.key.equals(Store.day(0)); }
    @Override protected String wins() { return save.won > 0 ? save.won + (save.won == 1 ? " game" : " games") + " won so far" : ""; }

    /** Who plays, and how well the computer does. */
    private void setUp() {
        show(false, null, "New game", new String[0], () -> {
            LinearLayout b = stack(false); String[] seat = {"", "Second player", "Third player", "Fourth player"}; boolean computer = false;
            for (int i = 1; i < 4; i++) {
                int n = i; List<View> k = new ArrayList<>(); for (int s : i == 1 ? new int[]{Save.COMPUTER, Save.PERSON} : new int[]{Save.NONE, Save.COMPUTER, Save.PERSON}) k.add(choice(s == Save.NONE ? "None" : s == Save.COMPUTER ? "Computer" : "Person", null, save.seats[i] == s, Key.Style.TAN, () -> { save.seats[n] = s; save.save(); redo(); }));
                row(b, seat[i], k); computer |= save.seats[i] == Save.COMPUTER;
            }
            if (computer) { List<View> k = new ArrayList<>(); for (int i = 0; i < 3; i++) { int n = i; k.add(choice(LEVELS[i], null, save.level == i, Key.Style.TAN, () -> { save.level = n; save.save(); redo(); })); } row(b, low() ? "Computer level" : "How well the computer plays", k); }
            return b;
        }, true, new Object[]{"Start", (Runnable) () -> { save.fresh(); begin(save.game, true); }}, new Object[]{"Cancel", null});
    }

    /** Choices under their name, or beside it on short screens. */
    private void row(LinearLayout to, String name, List<View> k) {
        View t = Key.text(this, name, low() ? 16 : 18, true, Key.DARK); if (low()) k.add(0, t); else add(to, t, FILL, WRAP, 10); add(to, across(8, k.toArray(new View[0])), FILL, WRAP, 4);
    }

    // ---------- playing ----------
    @Override protected void start(boolean daily, boolean again) { Rules.Game old = daily ? save.dailyGame : save.game, g = save.open(daily, again); begin(g, g != old); }
    private void begin(Rules.Game g, boolean fresh) {
        run++; seen = -1; if (g.people() == 1) for (int i = 0; i < g.players.size(); i++) if (g.players.get(i).person) seen = i;
        save.save(); open(g); if (fresh) table.dealt(); next();
    }
    /** Like soon, but also forgotten once the player has left the table and come back. */
    private void then(int ms, Runnable r) { int n = run; soon(ms, () -> { if (n == run) r.run(); }); }
    String name(int i) {
        Rules.Game g = game(); boolean person = g.players.get(i).person; int same = 0, all = 0; for (int j = 0; j < g.players.size(); j++) if (g.players.get(j).person == person) { all++; if (j <= i) same++; }
        return person ? all == 1 ? "You" : "Player " + same : all == 1 ? "Computer" : "Computer " + same;
    }
    /** Whose tiles lie in the rack, or null while the device changes hands. */
    Rules.Player shown() { return seen < 0 ? null : game().players.get(seen); }
    boolean mine() { return !busy && !game().over && seen == game().turn; }

    /** Carries on with whoever's turn it is. */
    private void next() {
        Rules.Game g = game(); if (g.over) { over(); return; }
        if (g.now().person) { busy = false; if (seen != g.turn) { seen = -1; handOver(); } status(); table.turn(); return; }
        busy = true; status(); table.turn(); int n = run;
        then(700, () -> Art.WORK.execute(() -> { Rules.Move m = Rules.choose(g, Math::random); runOnUiThread(() -> { if (n == run && game() == g) computer(g, m); }); }));
    }
    private void computer(Rules.Game g, Rules.Move m) {
        String who = name(g.turn); int wait = 1500;
        if (m != null) { table.lay(m); int landed = m.at.length * 220 + 250; List<List<Integer>> six = Rules.sixes(g.table, g.placed); String said = scored(who); wait = Math.max(1300 + m.at.length * 220, celebrate(six, landed)); moved(); then(landed, () -> toast(said)); }
        else if (g.bag.isEmpty()) { Rules.pass(g); toast(who + " can't play"); moved(); }
        else { List<Integer> t = Rules.unwanted(g); Rules.swap(g, t); toast(who + " swapped " + t.size() + (t.size() == 1 ? " tile" : " tiles")); moved(); }
        table.invalidate(); then(wait, this::next);
    }
    /** Ends the turn and says what it was worth. */
    private String scored(String who) {
        Rules.Game g = game(); boolean six = !Rules.sixes(g.table, g.placed).isEmpty(); int n = Rules.done(g); if (!six) play(TableView.SCORE); return (six ? "A line of six! " : "") + who + (who.equals("You") ? " score " : " scores ") + n;
    }
    /** Each line of six gets its moment, one after another, starting after this wait. Returns how long to hold the next turn. */
    private int celebrate(List<List<Integer>> six, int wait) {
        for (List<Integer> l : six) { then(wait, () -> { play(TableView.SIX); table.six(l); }); wait += TableView.PARTY; } return six.isEmpty() ? 0 : wait + 600;
    }
    private void handOver() {
        int t = game().turn; String who = name(t);
        show(true, null, who + "'s turn", new String[]{"Pass the device to " + who + ". The tiles stay hidden until the button is pressed."}, null, true, new Object[]{"Show my tiles", (Runnable) () -> { if (game() != null && game().turn == t) { seen = t; status(); table.turn(); } }});
    }
    /** A tap on hidden tiles asks again. */
    void hidden() { if (!busy && !game().over && game().now().person) handOver(); }
    private void over() {
        Rules.Game g = game(); busy = true; status(); table.turn(); List<Integer> w = Rules.winners(g); boolean alone = g.people() == 1, won = alone && w.contains(seen); if (won) save.won++; if (g.daily()) { save.dailyWon(g.key); save.dailyGame = null; } else save.game = null; save.save();
        String title = w.size() > 1 ? "A tie!" : won ? "You win!" : name(w.get(0)) + (alone ? " wins this time" : " wins!"); List<Integer> order = new ArrayList<>(); for (int i = 0; i < g.players.size(); i++) order.add(i); order.sort((a, b) -> g.players.get(b).score - g.players.get(a).score);
        List<String> text = new ArrayList<>(); text.add(order.stream().map(i -> name(i) + ": " + g.players.get(i).score).collect(Collectors.joining("\n"))); if (g.daily()) text.add(save.comeBack("game"));
        then(900, () -> { if (!alone || won) play(Sound.WIN); show(true, fan(Arrays.asList(8, 14, 20)), title, text.toArray(new String[0]), null, true, new Object[]{g.daily() ? "Play another game" : "Play again", (Runnable) () -> { if (g.daily()) start(false, false); else { save.fresh(); begin(save.game, true); } }}, new Object[]{"Home", (Runnable) this::home}); });
    }

    // ---------- the frame around the table ----------
    @Override protected boolean isDaily(Rules.Game g) { return g.daily(); }
    @Override protected String title(Rules.Game g) { return g.daily() ? "Daily Game" : g.people() < g.players.size() ? LEVELS[g.level] + " Game" : "Sixes"; }
    @Override protected String left(Rules.Game g) {
        if (g.over) return "Game over"; String bag = g.bag.isEmpty() ? "no tiles left" : g.bag.size() + " tiles left";
        if (!g.now().person) return name(g.turn) + " is thinking"; if (seen != g.turn) return name(g.turn) + "'s turn";
        if (table != null && table.swapping()) return "Tap the tiles to swap"; if (!g.placed.isEmpty()) return "This move: " + Rules.score(g.table, g.placed) + (Rules.score(g.table, g.placed) == 1 ? " point" : " points");
        return stuck() ? g.bag.isEmpty() ? "Nothing fits. Press Pass" : "Nothing fits. Swap some tiles" : (g.people() == 1 ? "Your turn, " : name(g.turn) + "'s turn, ") + bag;
    }
    /** True when none of the tiles can go anywhere. */
    private boolean stuck() { Rules.Game g = game(); if (!g.placed.isEmpty()) return false; for (int t : g.now().hand) if (!Rules.spots(g, t).isEmpty()) return false; return true; }
    @Override protected boolean canUndo(Rules.Game g) { return mine() && (!g.placed.isEmpty() || table.swapping()); }
    @Override protected boolean hasRack() { return true; }
    @Override protected View table(Rules.Game g, View stage, View rack) { return table = new TableView(this, save, g, stage, rack); }
    @Override protected Object[][] menuExtras() { return game().daily() ? super.menuExtras() : new Object[][]{{"New game", (Runnable) this::setUp}}; }
    @Override protected void undo() { if (mine()) table.undo(); }
    /** Not when people play each other: that would be help from outside. */
    @Override protected boolean hasHint(Rules.Game g) { return g.people() == 1; }
    @Override protected void hint() {
        if (!mine()) { hidden(); return; } table.clear(); List<Rules.Move> m = Rules.moves(game().table, game().now().hand); if (m.isEmpty()) toast(game().bag.isEmpty() ? "Nothing fits. Press Pass" : "Nothing fits. Swap some tiles"); else { table.hint(m.get(0)); toast("Worth " + m.get(0).score + (m.get(0).score == 1 ? " point" : " points")); }
    }
    @Override protected Key tool() { return third = tool(Art.Icon.SWAP, "Swap", this::act); }
    /** The third button is Swap, Done, Cancel or Pass, whichever is of use now. */
    private void act() {
        Rules.Game g = game(); if (!mine()) return;
        if (!g.placed.isEmpty()) { List<List<Integer>> six = Rules.sixes(g.table, g.placed); table.keep(() -> toast(scored(name(g.turn)))); ended(Math.max(900, celebrate(six, 150))); }
        else if (table.swapping()) { List<Integer> t = table.picked(); if (t.isEmpty()) table.swapping(false); else { table.keep(() -> Rules.swap(g, t)); table.swapping(false); play(Sound.PICK); ended(900); } }
        else if (g.bag.isEmpty()) { if (stuck()) { Rules.pass(g); ended(900); } }
        else table.swapping(true);
        status();
    }
    private void ended(int wait) { busy = true; moved(); then(wait, this::next); }
    @Override protected void status() {
        super.status(); Rules.Game g = game(); boolean mine = mine(); int n = table.picked().size();
        if (mine && !g.placed.isEmpty()) third.turn(Key.Style.GREEN, Art.Icon.DONE, "Done"); else if (mine && table.swapping()) { if (n > 0) third.turn(Key.Style.GREEN, Art.Icon.SWAP, "Swap " + n); else third.turn(Key.Style.PAPER, Art.Icon.CANCEL, "Cancel"); }
        else if (g.bag.isEmpty()) third.turn(Key.Style.PAPER, Art.Icon.DONE, "Pass"); else third.turn(Key.Style.PAPER, Art.Icon.SWAP, "Swap");
        third.able(mine && (!g.placed.isEmpty() || !g.bag.isEmpty() || stuck()));
    }

    // ---------- help and settings ----------
    @Override protected void howTo() {
        show(false, fan(Arrays.asList(6, 8, 11)), "How to play", new String[]{"Take turns adding tiles to the table. Each line must be one colour with different shapes, or one shape with different colours. No tile appears twice in a line.",
            "Tap a tile, then tap a light square, or drag it there. You can put down several tiles in one line. Press Done when you're ready.",
            "You get a point for every tile in each line you make or add to. A line of six is complete and earns six more.", "If nothing fits, swap some tiles instead. The game ends when the tiles run out and someone plays their last one, for six more points. The highest score wins."}, null, true, new Object[]{"Got it", null});
    }
    @Override protected void addSwitches(LinearLayout to) { addSwitch(to, "Letters on tiles", "Adds a letter for the colour, like R for red", save.letters, v -> save.letters = v); }
}
