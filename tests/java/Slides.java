package com.greentable.mahjong;
import com.greentable.app.FakePrefs;
import java.util.*;
/** Prints the sliding game's boards for check.sh. Clears each one by the hints, undoes it all again, and tries shuffles and saves on the way. */
public class Slides {
    static void must(boolean ok, String what) { if (!ok) throw new Error(what); }
    static String show(List<Rules.Tile> T) { StringBuilder b = new StringBuilder(); for (Rules.Tile t : T) b.append(' ').append((int) t.x).append(',').append((int) t.y).append(',').append(t.face).append(t.alive ? "" : "x"); return b.toString(); }
    static void sound(Save.Game g) { Set<Integer> seen = new HashSet<>(); int[] n = new int[Rules.FACES]; for (Rules.Tile t : g.tiles) { must(t.x >= 0 && t.y >= 0 && t.x < g.cols && t.y < g.rows, "off the board"); if (!t.alive) continue; must(seen.add((int) (t.y * g.cols + t.x)), "two tiles in one place"); n[t.face]++; } for (int k : n) must(k % 2 == 0, "odd tile"); }
    static Save.Game again(Save.Game g) { FakePrefs p = new FakePrefs("{}"); Save s = new Save(p.prefs); s.slide = true; s.slideLevel = 7; s.slideGame = g; s.save(); Save q = new Save(p.prefs); must(q.slide && q.slideLevel == 7 && q.slideGame != null, "save"); Save.Game h = q.slideGame; must(show(h.tiles).equals(show(g.tiles)) && h.undo.size() == g.undo.size() && h.cols == g.cols && h.slide() && !h.daily(), "saving"); return h; }
    public static void main(String[] a) {
        Random r = new Random(4); int won = 0, all = 0, shuffled = 0, stray = 0;
        for (int n = 1; n <= 330; n++) {
            boolean daily = n > 300; int[] z = Slide.sizeFor(daily ? 8 + (20270100 + n - 300) % 3 : n); long seed = daily ? (20270100 + n - 300) * 3L : n * 7919L + 5; Save.Game g = new Save.Game(); g.mode = "slide"; g.key = "" + n; g.name = "Level " + n; g.cols = z[0]; g.rows = z[1]; g.tiles = Slide.deal(z, seed, !daily && n < 4); String first = show(g.tiles);
            if (!daily) { Save s = new Save(new FakePrefs("{}").prefs); s.slide = true; s.slideLevel = n; must(show(s.open(false, false, true).tiles).equals(first), "level"); }
            System.out.println(n + first); all++; Slide.Grid q = new Slide.Grid(g.tiles, g.cols, g.rows);
            for (int k = 0; ; k++) {
                sound(g); if (g.left() == 0) { won++; break; } if (k % 9 == 4) { g = again(g); q = new Slide.Grid(g.tiles, g.cols, g.rows); }
                // a slide that clears nothing must leave everything as it was
                int i = r.nextInt(g.tiles.size()), d = r.nextInt(4); if (g.tiles.get(i).alive) { int far = q.room(i, d); if (far > 0) { int go = 1 + r.nextInt(far); if (q.tryOut(i, d, go) == null) { String was = show(g.tiles); must(q.play(i, d, go) == null && show(g.tiles).equals(was), "stray slide"); stray++; } } }
                // the ways lit up for a held tile are the ones that work, and all of them
                int ways = 0; for (int t = 0; t < g.tiles.size(); t++) if (g.tiles.get(t).alive) for (Slide.Move w : q.from(t)) { int[] pair = q.tryOut(t, w.d, w.n); must(pair != null && pair[0] == t, "a way that doesn't work"); ways += w.n == 0 ? 1 : 2; } int real = 0; for (Slide.Move w : q.moves(false)) real += 2; must(ways == real, "ways missing");
                Slide.Move m = Slide.hint(g.tiles, g.cols, g.rows, r::nextDouble); if (m == null || n % 10 == 0 && k == 5) { g.undo.add(Slide.copy(g.tiles)); Slide.reshuffle(g.tiles, g.cols, g.rows, r::nextDouble); shuffled++; m = Slide.hint(g.tiles, g.cols, g.rows, r::nextDouble); must(m != null, "a shuffle without a match"); }
                int[] u = q.play(m.i, m.d, m.n); must(u != null, "hint"); g.undo.add(u);
            }
            while (!g.undo.isEmpty()) { Object u = g.undo.remove(g.undo.size() - 1); if (u instanceof int[]) q.undo((int[]) u); else { g.tiles = Save.tiles(u); q = new Slide.Grid(g.tiles, g.cols, g.rows); } sound(g); } must(show(g.tiles).equals(first), "undo");
        }
        System.err.println("Slide: " + won + " of " + all + " boards cleared by the hints and undone, " + shuffled + " shuffles, " + stray + " slides without a match"); if (won < all) System.exit(1);
    }
}
