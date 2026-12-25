package com.greentable.mahjong;

import android.content.SharedPreferences;
import com.greentable.app.Store;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Mahjong's progress and settings. */
final class Save extends Store {
    static final class Game {
        String mode, key, name; List<Rules.Tile> tiles; final List<Object> undo = new ArrayList<>(); // int[2] = a match, List = the board before a shuffle
        boolean daily() { return mode.equals("daily"); }
        int left() { int n = 0; for (Rules.Tile t : tiles) if (t.alive) n++; return n; }
    }
    boolean corner; int level = 1, pairs; Game levelGame, dailyGame;

    Save(SharedPreferences p) { super(p); load(); }
    @Override protected void read(JSONObject o) {
        corner = o.optBoolean("corner"); level = Math.max(1, o.optInt("level", 1)); pairs = o.optInt("pairs"); JSONObject g = o.optJSONObject("games"); if (g != null) { levelGame = game(g.optJSONObject("level")); dailyGame = game(g.optJSONObject("daily")); }
    }
    @Override protected void write(JSONObject o) throws JSONException {
        JSONObject g = new JSONObject(); if (levelGame != null) g.put("level", json(levelGame)); if (dailyGame != null) g.put("daily", json(dailyGame));
        o.put("corner", corner).put("level", level).put("pairs", pairs).put("games", g);
    }
    private static JSONArray json(List<Rules.Tile> T) throws JSONException {
        JSONArray a = new JSONArray(); for (Rules.Tile t : T) a.put(new JSONArray().put(t.x).put(t.y).put(t.z).put(t.face).put(t.alive ? 1 : 0)); return a;
    }
    private static JSONObject json(Game g) throws JSONException {
        JSONArray u = new JSONArray();
        for (Object o : g.undo) u.put(o instanceof int[] ? new JSONArray().put(((int[]) o)[0]).put(((int[]) o)[1]) : new JSONArray().put(json(tiles(o))));
        return new JSONObject().put("mode", g.mode).put("key", g.daily() ? g.key : (Object) Integer.valueOf(g.key)).put("name", g.name).put("tiles", json(g.tiles)).put("undo", u);
    }
    @SuppressWarnings("unchecked") static List<Rules.Tile> tiles(Object o) { return (List<Rules.Tile>) o; }
    private static List<Rules.Tile> tiles(JSONArray a) throws JSONException {
        List<Rules.Tile> T = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) { JSONArray q = a.getJSONArray(i); Rules.Tile t = new Rules.Tile(q.getDouble(0), q.getDouble(1), q.getInt(2)); t.face = q.getInt(3); t.alive = q.getInt(4) == 1; T.add(t); }
        return T;
    }
    private static Game game(JSONObject o) {
        if (o == null) return null;
        try {
        Game g = new Game(); g.mode = o.getString("mode"); g.key = "" + o.get("key"); g.name = o.getString("name"); g.tiles = tiles(o.getJSONArray("tiles")); JSONArray u = o.getJSONArray("undo");
        for (int i = 0; i < u.length(); i++) { JSONArray q = u.getJSONArray(i); g.undo.add(q.length() == 2 ? new int[]{q.getInt(0), q.getInt(1)} : tiles(q.getJSONArray(0))); }
        return g;
        } catch (JSONException e) { return null; } // unreadable: that game starts afresh
    }

    /** The saved game for this mode if it is still current, or a new one. */
    Game open(boolean daily, boolean again, boolean tall) {
        Game g = daily ? dailyGame : levelGame; String key = daily ? day(0) : "" + level;
        if (!again && g != null && g.key.equals(key) && g.left() > 0) return g;
        g = new Game(); g.mode = daily ? "daily" : "level"; g.key = key;
        if (daily) { long n = Long.parseLong(key.replace("-", "")); g.name = "Daily Puzzle"; g.tiles = Rules.deal(4 + (int) (n % (Rules.NAMES.length - 4)), n, false, tall); dailyGame = g; }
        else { g.name = "Level " + level; g.tiles = Rules.deal(Rules.layoutFor(level), level * 7919L, level < 6, tall); levelGame = g; }
        return g;
    }
}
