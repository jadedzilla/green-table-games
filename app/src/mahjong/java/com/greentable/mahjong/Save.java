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

    boolean corner, slide;
    int level = 1, slideLevel = 1, pairs;
    Game levelGame, dailyGame, slideGame, slideDaily;

    int levelNow() {
        return slide ? slideLevel : level;
    }

    /** The game in progress in the chosen way of playing. */
    Game now(boolean daily) {
        return slide ? daily ? slideDaily : slideGame : daily ? dailyGame : levelGame;
    }

    void set(boolean slide, boolean daily, Game g) {
        if (slide) {
            if (daily) slideDaily = g;
            else slideGame = g;
        } else if (daily) dailyGame = g;
        else levelGame = g;
    }

    Save(SharedPreferences p) {
        super(p);
        load();
    }

    @Override
    protected void read(JSONObject o) {
        corner = o.optBoolean("corner");
        level = Math.max(1, o.optInt("level", 1));
        pairs = o.optInt("pairs");
        slide = o.optBoolean("slide");
        slideLevel = Math.max(1, o.optInt("slideLevel", 1));
        JSONObject g = o.optJSONObject("games");
        if (g != null) {
            levelGame = game(g.optJSONObject("level"));
            dailyGame = game(g.optJSONObject("daily"));
            slideGame = game(g.optJSONObject("slide"));
            slideDaily = game(g.optJSONObject("slideDaily"));
        }
    }

    @Override
    protected void write(JSONObject o) throws JSONException {
        JSONObject g = new JSONObject();
        if (levelGame != null) g.put("level", json(levelGame));
        if (dailyGame != null) g.put("daily", json(dailyGame));
        if (slideGame != null) g.put("slide", json(slideGame));
        if (slideDaily != null) g.put("slideDaily", json(slideDaily));
        o.put("corner", corner).put("level", level).put("pairs", pairs).put("games", g);
        if (slide) o.put("slide", true);
        if (slideLevel > 1) o.put("slideLevel", slideLevel);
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
        int level = levelNow();
        String key = daily ? day(0) : "" + level;
        if (!again && g != null && g.key.equals(key) && g.left() > 0) return g;
        g = new Game();
        g.mode = slide ? daily ? "slideDaily" : "slide" : daily ? "daily" : "level";
        g.key = key;
        g.name = daily ? "Daily Puzzle" : "Level " + level;
        long n = daily ? Long.parseLong(key.replace("-", "")) : level;
        if (slide) {
            int[] size = Slide.sizeFor(daily ? 8 + (int) (n % 3) : level);
            g.cols = size[0];
            g.rows = size[1];
            g.tiles = Slide.deal(size, daily ? n * 3 : n * 7919L + 5, !daily && level < 4);
        } else
            g.tiles =
                    daily
                            ? Rules.deal(4 + (int) (n % (Rules.NAMES.length - 4)), n, false, tall)
                            : Rules.deal(Rules.layoutFor(level), level * 7919L, level < 6, tall);
        set(slide, daily, g);
        return g;
    }
}
