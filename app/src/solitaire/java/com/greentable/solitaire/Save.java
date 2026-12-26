package com.greentable.solitaire;

import android.content.SharedPreferences;

import com.greentable.app.Store;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Solitaire's progress and settings. */
final class Save extends Store {
    static final int[] DRAWS = {1, 3};
    int draw = 1, won;
    boolean four;

    /**
     * The deal reached with each way of drawing, and the games in progress: "d1", "d3" and "daily".
     */
    final Map<Integer, Integer> level = new TreeMap<>();

    final Map<String, Rules.Game> games = new TreeMap<>();

    Save(SharedPreferences p) {
        super(p);
        for (int k : DRAWS) level.put(k, 1);
        load();
    }

    @Override
    protected void read(JSONObject o) {
        int n = o.optInt("draw", 1);
        draw = level.containsKey(n) ? n : 1;
        won = o.optInt("won");
        four = o.optBoolean("four");
        JSONObject l = o.optJSONObject("level"), g = o.optJSONObject("games");
        if (l != null) for (int k : DRAWS) level.put(k, Math.max(1, l.optInt("" + k, 1)));
        if (g != null)
            for (Iterator<String> i = g.keys(); i.hasNext(); ) {
                String k = i.next();
                try {
                    games.put(k, game(k, g.getJSONObject(k)));
                } catch (JSONException e) {
                    /* unreadable: that game starts afresh */
                }
            }
    }

    @Override
    protected void write(JSONObject o) throws JSONException {
        JSONObject l = new JSONObject(), g = new JSONObject();
        for (int k : DRAWS) l.put("" + k, level.get(k));
        for (Map.Entry<String, Rules.Game> e : games.entrySet())
            g.put(e.getKey(), json(e.getValue()));
        o.put("draw", draw).put("level", l).put("four", four).put("won", won).put("games", g);
    }

    /** A card is its number, 0 to 51, plus 100 when it lies open. */
    private static JSONObject json(Rules.Game g) throws JSONException {
        JSONArray p = new JSONArray(), u = new JSONArray();
        for (List<Rules.Card> c : g.piles) {
            JSONArray q = new JSONArray();
            for (Rules.Card k : c) q.put(k.id + (k.up ? 100 : 0));
            p.put(q);
        }
        for (Rules.Step s : g.undo)
            u.put(new JSONArray().put(s.from).put(s.to).put(s.n).put(s.up ? 1 : 0));
        return new JSONObject()
                .put("piles", p)
                .put("undo", u)
                .put("key", g.key)
                .put("name", g.name)
                .put("draw", g.draw);
    }

    private static Rules.Game game(String slot, JSONObject o) throws JSONException {
        Rules.Game g = new Rules.Game();
        g.slot = slot;
        g.key = o.getString("key");
        g.name = o.getString("name");
        g.draw = o.getInt("draw");
        JSONArray p = o.getJSONArray("piles"), u = o.getJSONArray("undo");
        boolean[] seen = new boolean[52];
        int n = 0;
        for (int i = 0; i < Rules.PILES; i++) {
            List<Rules.Card> c = new ArrayList<>();
            JSONArray q = p.getJSONArray(i);
            for (int j = 0; j < q.length(); j++) {
                int v = q.getInt(j), id = v % 100;
                if (v < 0 || id > 51 || seen[id]) throw new JSONException("card " + v);
                seen[id] = true;
                n++;
                c.add(new Rules.Card(id % 13 + 1, id / 13, v >= 100, id));
            }
            g.piles.add(c);
        }
        if (n != 52) throw new JSONException(n + " cards");
        for (int i = 0; i < u.length(); i++) {
            JSONArray q = u.getJSONArray(i);
            g.undo.add(new Rules.Step(q.getInt(0), q.getInt(1), q.getInt(2), q.getInt(3) == 1));
        }
        return g;
    }

    /**
     * The saved game if it is still current, or a new one. To start again, pass the game to
     * restart.
     */
    Rules.Game open(boolean daily, Rules.Game again) {
        String slot = again != null ? again.slot : daily ? "daily" : "d" + draw,
                key = again != null ? again.key : daily ? day(0) : "" + level.get(draw);
        Rules.Game g = games.get(slot);
        if (again == null && g != null && g.key.equals(key) && !Rules.won(g)) return g;
        int n = again != null ? again.draw : draw;
        g =
                Rules.deal(
                        daily ? Rules.dailySeed(n, key) : Rules.levelSeed(n, Integer.parseInt(key)),
                        n);
        g.slot = slot;
        g.key = key;
        g.name = daily ? "Daily deal" : "Deal " + key;
        games.put(slot, g);
        return g;
    }
}
