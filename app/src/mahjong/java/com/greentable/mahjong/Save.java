package com.greentable.mahjong;

import android.content.SharedPreferences;

import com.greentable.app.Store;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Mahjong's progress and settings. */
final class Save extends Store {
    static final class Game {
        String mode, key, name;
        List<Rules.Tile> tiles;
        final List<Object> undo =
                new ArrayList<>(); // numbers = a match and, in the sliding game, the tiles that
        // slid; List = the board before a shuffle
        int cols, rows; // of the sliding game's grid

        boolean daily() {
            return mode.equals("daily") || mode.equals("slideDaily");
        }

        boolean slide() {
            return mode.startsWith("slide");
        }

        int left() {
            int n = 0;
            for (Rules.Tile t : tiles) if (t.alive) n++;
            return n;
        }
    }

    /** The names games and levels are saved under; Easy and Expert add their own to them. */
    private static final String[] MODES = {"level", "daily", "slide", "slideDaily"},
            LEVELS = {"level", "slideLevel"};

    boolean corner, slide;
    int hard = Rules.NORMAL, pairs;

    /** Each way of playing has its own levels and its own games in progress. */
    private final int[][] levels = {{1, 1, 1}, {1, 1, 1}};

    private final Game[][] games = new Game[MODES.length][3];

    private static String name(String s, int hard) {
        return hard == Rules.NORMAL ? s : s + Rules.HARD[hard];
    }

    private int mode(boolean daily) {
        return (slide ? 2 : 0) + (daily ? 1 : 0);
    }

    int level() {
        return levels[slide ? 1 : 0][hard];
    }

    void level(int n) {
        levels[slide ? 1 : 0][hard] = n;
    }

    /** The game in progress in the chosen way of playing. */
    Game now(boolean daily) {
        return games[mode(daily)][hard];
    }

    void now(boolean daily, Game g) {
        games[mode(daily)][hard] = g;
    }

    Save(SharedPreferences p) {
        super(p);
        load();
    }

    @Override
    protected void read(JSONObject o) {
        corner = o.optBoolean("corner");
        pairs = o.optInt("pairs");
        slide = o.optBoolean("slide");
        hard = Math.max(0, Math.min(2, o.optInt("hard", Rules.NORMAL)));
        JSONObject g = o.optJSONObject("games");
        for (int h = 0; h < 3; h++) {
            for (int i = 0; i < 2; i++) levels[i][h] = Math.max(1, o.optInt(name(LEVELS[i], h), 1));
            for (int i = 0; i < MODES.length && g != null; i++)
                games[i][h] = game(g.optJSONObject(name(MODES[i], h)));
        }
    }

    @Override
    protected void write(JSONObject o) throws JSONException {
        JSONObject g = new JSONObject();
        o.put("corner", corner).put("level", levels[0][Rules.NORMAL]).put("pairs", pairs);
        for (int h = 0; h < 3; h++) {
            for (int i = 0; i < 2; i++)
                if (levels[i][h] > 1) o.put(name(LEVELS[i], h), levels[i][h]);
            for (int i = 0; i < MODES.length; i++)
                if (games[i][h] != null) g.put(name(MODES[i], h), json(games[i][h]));
        }
        o.put("games", g);
        if (slide) o.put("slide", true);
        if (hard != Rules.NORMAL) o.put("hard", hard);
    }

    private static JSONArray json(List<Rules.Tile> T) throws JSONException {
        JSONArray a = new JSONArray();
        for (Rules.Tile t : T)
            a.put(new JSONArray().put(t.x).put(t.y).put(t.z).put(t.face).put(t.alive ? 1 : 0));
        return a;
    }

    private static JSONObject json(Game g) throws JSONException {
        JSONArray u = new JSONArray();
        for (Object o : g.undo) {
            JSONArray q = new JSONArray();
            if (o instanceof int[]) for (int n : (int[]) o) q.put(n);
            else q.put(json(tiles(o)));
            u.put(q);
        }
        JSONObject out =
                new JSONObject()
                        .put("mode", g.mode)
                        .put("key", g.daily() ? g.key : (Object) Integer.valueOf(g.key))
                        .put("name", g.name)
                        .put("tiles", json(g.tiles))
                        .put("undo", u);
        return g.slide() ? out.put("cols", g.cols).put("rows", g.rows) : out;
    }

    @SuppressWarnings("unchecked")
    static List<Rules.Tile> tiles(Object o) {
        return (List<Rules.Tile>) o;
    }

    private static List<Rules.Tile> tiles(JSONArray a) throws JSONException {
        List<Rules.Tile> T = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONArray q = a.getJSONArray(i);
            Rules.Tile t = new Rules.Tile(q.getDouble(0), q.getDouble(1), q.getInt(2));
            t.face = q.getInt(3);
            t.alive = q.getInt(4) == 1;
            T.add(t);
        }
        return T;
    }

    private static Game game(JSONObject o) {
        if (o == null) return null;
        try {
            Game g = new Game();
            g.mode = o.getString("mode");
            g.key = "" + o.get("key");
            g.name = o.getString("name");
            g.tiles = tiles(o.getJSONArray("tiles"));
            JSONArray u = o.getJSONArray("undo");
            for (int i = 0; i < u.length(); i++) {
                JSONArray q = u.getJSONArray(i);
                if (q.length() == 1) {
                    g.undo.add(tiles(q.getJSONArray(0)));
                    continue;
                }
                int[] n = new int[q.length()];
                for (int k = 0; k < n.length; k++) n[k] = q.getInt(k);
                g.undo.add(n);
            }
            if (g.slide()) {
                g.cols = o.getInt("cols");
                g.rows = o.getInt("rows");
                for (Rules.Tile t : g.tiles)
                    if (t.x < 0 || t.y < 0 || t.x >= g.cols || t.y >= g.rows) return null;
            }
            return g;
        } catch (JSONException e) {
            return null;
        } // unreadable: that game starts afresh
    }

    /** The saved game for this mode if it is still current, or a new one. */
    Game open(boolean daily, boolean again, boolean tall) {
        Game g = now(daily);
        int level = level();
        String key = daily ? day(0) : "" + level;
        if (!again && g != null && g.key.equals(key) && g.left() > 0) return g;
        g = new Game();
        g.mode = MODES[mode(daily)];
        g.key = key;
        g.name = daily ? "Daily Puzzle" : "Level " + level;
        if (hard != Rules.NORMAL) g.name = Rules.HARD[hard] + " " + g.name;
        long n = daily ? Long.parseLong(key.replace("-", "")) : level;
        if (slide) {
            int[] size = daily ? Slide.sizeOn(n, hard) : Slide.sizeFor(level, hard);
            g.cols = size[0];
            g.rows = size[1];
            g.tiles =
                    Slide.deal(
                            size,
                            Rules.seed(daily ? n * 3 : n * 7919L + 5, hard),
                            hard,
                            !daily && level < 4);
        } else
            g.tiles =
                    Rules.deal(
                            daily ? Rules.layoutOn(n, hard) : Rules.layoutFor(level, hard),
                            Rules.seed(daily ? n : n * 7919L, hard),
                            hard,
                            !daily && level < 6,
                            tall);
        now(daily, g);
        return g;
    }
}
