package com.greentable.spider;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.widget.LinearLayout;
import com.greentable.app.Art;
import com.greentable.app.Chance;
import com.greentable.app.GameActivity;
import com.greentable.app.Key;
import com.greentable.app.Pen;
import com.greentable.app.Sound;
import com.greentable.app.Store;
import com.greentable.cards.CardArt;
import com.greentable.cards.Fireworks;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.stream.Collectors;

/** Green Table Spider. Keep this name and the save file's name: updates rely on them to find shortcuts and saved games. */
public final class MainActivity extends GameActivity<Rules.Game> {
    private static final String[] COUNT = {"", "One suit", "Two suits", "", "Four suits"}, HARD = {"", "Easy", "Medium", "", "Hard"};
    private Save save; private TableView table; private Key deal;

    @Override protected Store store() {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(getAssets().open("deals.txt")))) { Rules.loadDeals(r.lines().collect(Collectors.toList())); } catch (IOException e) { throw new IllegalStateException(e); }
        return save = new Save(getSharedPreferences("spider", MODE_PRIVATE));
    }

    // ---------- home ----------
    @Override protected View logo() {
        return new Art.Logo(this, "spider", 554.9f, new int[]{0xFFF0604A, 0xFFC5321F, 0xFF4F0D06}, g -> { // a spider sits on the lettering
            g.c.translate(-47.9f, -95); g.c.scale(1.15f, 1.15f); int black = 0xFF16202B; g.line(Pen.outline("spider-legs"), black, 2.7f); g.fill(Pen.outline("spider-body"), black); g.fill(Pen.outline("spider-head"), black);
            g.fill(Pen.outline("spider-mark"), 0xFFD3221F);
        });
    }
    private static Paint smooth() { return new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG); }
    /** Cards as {rank, suit}; rank 0 is the back. */
    private static List<Bitmap> cards(List<int[]> list, float w, boolean four) { return list.parallelStream().map(k -> CardArt.card(k[0], k[1], w, four)).collect(Collectors.toList()); }
    private static void put(Canvas c, Bitmap b, float x, float y, double turn, float w, Paint p) { int pad = CardArt.pad(w); c.save(); c.translate(x, y); c.rotate((float) Math.toDegrees(turn)); c.drawBitmap(b, -w / 2 - pad, -w * CardArt.RATIO / 2 - pad, p); c.restore(); }
    @Override protected View samples() { return fan(new int[][]{{1, 0}, {13, 1}, {12, save.suits > 2 ? 2 : 0}, {11, save.suits > 2 ? 3 : 1}, {10, 0}}); }
    private View fan(int[][] list) {
        boolean four = save.four; List<int[]> all = new ArrayList<>(); StringBuilder name = new StringBuilder("fan" + four); for (int[] k : list) { all.add(k); name.append(' ').append(k[0]).append('.').append(k[1]); }
        return new Art.Picture(this, name.toString(), (c, w, h) -> {
            int n = list.length; float tw = Math.min(h * .56f, w / (n * .72f + .6f)); List<Bitmap> pics = cards(all, tw, four); Paint p = smooth();
            for (int i = 0; i < n; i++) { float u = i - (n - 1) / 2f; put(c, pics.get(i), w / 2f + u * tw * .72f, h * .47f + u * u * tw * .03f, u * .09, tw, p); }
        });
    }
    /** Loose cards along the bottom. The lowest row runs off the screen on purpose. */
    @Override protected View heap() {
        boolean four = save.four; float dp = getResources().getDisplayMetrics().density;
        return new Art.Picture(this, "heap" + four, (c, w, h) -> {
            float tw = w / (w > h ? 11.5f : 6.4f), th = tw * CardArt.RATIO, floor = h - .284f * tw; int cols = (int) Math.ceil(w / tw) + 1; float[] cuts = {.86f, .7f, .58f, .66f};
            DoubleSupplier r = Chance.rng(11); List<int[]> use = new ArrayList<>(); List<double[]> spots = new ArrayList<>();
            for (int j = 3; j >= 0; j--) for (int i = 0; i < cols; i++) if (Art.heapHigh(i, tw, w, h, dp, cuts) > j) {
                boolean up = r.getAsDouble() < .72; int rank = 1 + (int) (r.getAsDouble() * 13), suit = (int) (r.getAsDouble() * 4); use.add(new int[]{up ? rank : 0, up ? suit : 0});
                spots.add(new double[]{(i + .4 + r.getAsDouble() * .2) * tw - tw * .1 * (j % 2), floor - th * j * .56, (r.getAsDouble() - .5) * .55});
            }
            List<Bitmap> pics = cards(use, tw, four); Paint p = smooth(); for (int i = 0; i < pics.size(); i++) { double[] q = spots.get(i); put(c, pics.get(i), (float) q[0], (float) q[1], q[2], tw, p); }
        });
    }
    @Override protected String[] mainButton() {
        int n = save.level.get(save.suits); Rules.Game g = save.games.get("s" + save.suits); boolean on = g != null && g.key.equals("" + n) && !g.undo.isEmpty(); return new String[]{(on ? "Continue deal " : "Play deal ") + n, COUNT[save.suits] + ", " + HARD[save.suits].toLowerCase()};
    }
    @Override protected View homeRow() {
        Key[] k = new Key[3]; for (int i = 0; i < 3; i++) { int n = Save.SUITS[i]; k[i] = choice(COUNT[n], HARD[n], save.suits == n, Key.Style.PAPER, () -> { save.suits = n; save.save(); home(); }); } return across(10, k);
    }
    @Override protected String dailyName() { return "deal"; }
    @Override protected String thing() { return "deal"; }
    @Override protected boolean dailyStarted() { Rules.Game g = save.games.get("daily"); return g != null && g.key.equals(Store.day(0)) && !g.undo.isEmpty(); }
    @Override protected String dailyNote() { return COUNT[save.games.get("daily").suits]; }
    @Override protected String wins() { return save.won > 0 ? save.won + (save.won > 1 ? " games won so far" : " game won so far") : ""; }

    // ---------- playing ----------
    @Override protected void start(boolean daily, boolean again) {
        Rules.Game old = save.games.get(daily ? "daily" : "s" + save.suits), g = save.open(daily, again ? game() : null); save.save(); open(g); if (g != old) table.dealt();
    }
    @Override protected boolean isDaily(Rules.Game g) { return g.daily(); }
    @Override protected String title(Rules.Game g) { return g.name; }
    @Override protected String left(Rules.Game g) { return g.done.size() + " of 8 runs done"; }
    @Override protected boolean canUndo(Rules.Game g) { return !g.undo.isEmpty(); }
    @Override protected boolean hasRack() { return true; }
    @Override protected View table(Rules.Game g, View stage, View rack) { return table = new TableView(this, save, g, stage, rack); }
    @Override protected void undo() { table.undo(); }
    @Override protected void hint() { table.hint(); }
    @Override protected Key tool() { return deal = tool(Art.Icon.DEAL, "Deal", () -> table.dealRow()); }
    @Override protected void status() { super.status(); int n = game().stock.size(); deal.title.setText(n > 0 ? "Deal (" + n + ")" : "Deal"); deal.able(n > 0); }

    void stuckSoon() { soon(700, () -> { busy = false; stuck(); }); }
    void stuck() {
        List<Object[]> b = new ArrayList<>(); if (canUndo(game())) b.add(new Object[]{"Undo last move", (Runnable) this::undo}); b.add(new Object[]{"Restart this deal", (Runnable) () -> start(game().daily(), true)}); b.add(new Object[]{"Keep looking", null});
        show(false, null, "No helpful moves left", new String[]{"Step back a few moves and try another way, or start this deal again. It can be won."}, null, true, b.toArray(new Object[0][]));
    }
    void won() {
        Rules.Game g = game(); save.games.remove(g.slot); save.won++; if (g.daily()) save.dailyWon(g.key); else save.level.put(g.suits, Integer.parseInt(g.key) + 1); moved();
        int[][] art = new int[4][]; for (int i = 0; i < 4; i++) art[i] = new int[]{13 - i, g.done.get(i).get(0).suit};
        boolean[] told = {false}; Fireworks[] f = {null};
        Runnable tell = () -> {
            if (told[0] || game() != g) return; told[0] = true; f[0].behind();
            show(true, fan(art), g.daily() ? "Daily deal done" : g.name + " won", new String[]{g.daily() ? save.comeBack("deal") : "All eight runs, King to Ace. " + (save.won > 1 ? save.won + " games won so far." : "Your first win!")}, null, true,
                new Object[]{"Play deal " + save.level.get(save.suits), (Runnable) () -> start(false, false)}, new Object[]{"Home", (Runnable) this::home});
        };
        soon((int) (1150 * TableView.PACE), () -> { close(); play(Sound.WIN); screen.addView(f[0] = new Fireworks(this, tell)); soon(Fireworks.SHOW, tell); });
    }

    // ---------- help and settings ----------
    @Override protected void howTo() {
        show(false, fan(new int[][]{{13, 0}, {12, 0}, {11, 0}, {10, 0}, {9, 0}}), "How to play", new String[]{"Stack cards in order going down, like a 7 on an 8. Tap a card to move it to the best spot, or drag it where you like. Cards of the same suit in order move together.", "A full run from King to Ace in one suit leaves the table. Finish eight runs to win. When you run out of moves, tap Deal for a new row.", "Hints and undos are free and never run out."}, null, true, new Object[]{"Got it", null});
    }
    @Override protected void addSwitches(LinearLayout to) {
        addSwitch(to, "Shade blocked cards", "Cards you can move stay bright", save.dim, v -> save.dim = v); addSwitch(to, "Four-colour suits", "Green clubs and orange diamonds", save.four, v -> save.four = v);
    }
    @Override protected Object[][] menuExtras() {
        Rules.Game g = game(); return g.daily() ? super.menuExtras() : new Object[][]{{"Skip to the next deal", (Runnable) () -> { save.games.remove(g.slot); save.suits = g.suits; save.level.put(g.suits, Integer.parseInt(g.key) + 1); start(false, false); }}};
    }
}
