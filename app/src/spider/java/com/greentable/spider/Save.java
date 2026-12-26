package com.greentable.spider;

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

/** Spider's progress and settings. */
final class Save extends Store {
    static final int[] SUITS = {1, 2, 4};
    int suits = 1, won;
    boolean four;

    /**
     * The deal reached with each number of suits, and the games in progress: "s1", "s2", "s4" and
     * "daily".
     */
    final Map<Integer, Integer> level = new TreeMap<>();

    final Map<String, Rules.Game> games = new TreeMap<>();

    Save(SharedPreferences p) {
        super(p);
        for (int k : SUITS) level.put(k, 1);
        load();
    }

    @Override
    protected void read(JSONObject o) {
        int n = o.optInt("suits", 1);
        suits = level.containsKey(n) ? n : 1;
        won = o.optInt("won");
        four = o.optBoolean("four");
        JSONObject l = o.optJSONObject("level"), g = o.optJSONObject("games");
        if (l != null) for (int k : SUITS) level.put(k, Math.max(1, l.optInt("" + k, 1)));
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
        for (int k : SUITS) l.put("" + k, level.get(k));
        for (Map.Entry<String, Rules.Game> e : games.entrySet())
            g.put(e.getKey(), json(e.getValue()));
        o.put("suits", suits).put("level", l).put("four", four).put("won", won).put("games", g);
    }

    private static JSONArray json(List<List<Rules.Card>> piles) {
        JSONArray a = new JSONArray();
        for (List<Rules.Card> p : piles) {
            JSONArray q = new JSONArray();
            for (Rules.Card c : p)
                q.put(new JSONArray().put(c.rank).put(c.suit).put(c.up ? 1 : 0).put(c.id));
            a.put(q);
        }
        return a;
    }

    private static List<List<Rules.Card>> piles(JSONArray a) throws JSONException {
        List<List<Rules.Card>> o = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            List<Rules.Card> p = new ArrayList<>();
            JSONArray q = a.getJSONArray(i);
            for (int j = 0; j < q.length(); j++) {
                JSONArray c = q.getJSONArray(j);
                p.add(new Rules.Card(c.getInt(0), c.getInt(1), c.getInt(2) == 1, c.getInt(3)));
            }
            o.add(p);
        }
        return o;
    }

    private static JSONObject json(Rules.Sweep s) throws JSONException {
        return new JSONObject().put("i", s.i).put("up", s.up ? 1 : 0);
    }

    private static Rules.Sweep sweep(JSONObject o) throws JSONException {
        return new Rules.Sweep(o.getInt("i"), o.getInt("up") == 1);
    }

    private static JSONObject json(Rules.Game g) throws JSONException {
        JSONArray u = new JSONArray();
        for (Rules.Step s : g.undo) {
            if (s.deal) {
                JSONArray a = new JSONArray();
                for (Rules.Sweep w : s.swept) a.put(json(w));
                u.put(new JSONObject().put("deal", 1).put("s", a));
            } else
                u.put(
                        new JSONObject()
                                .put("f", s.from)
                                .put("t", s.to)
                                .put("n", s.n)
                                .put("s", s.swept.isEmpty() ? (Object) 0 : json(s.swept.get(0)))
                                .put("up", s.up ? 1 : 0));
        }
        return new JSONObject()
                .put("cols", json(g.cols))
                .put("stock", json(g.stock))
                .put("done", json(g.done))
                .put("undo", u)
                .put("mode", g.daily() ? "daily" : "level")
                .put("slot", g.slot)
                .put("key", g.daily() ? g.key : (Object) Integer.valueOf(g.key))
                .put("suits", g.suits)
                .put("name", g.name);
    }

    private static Rules.Game game(String slot, JSONObject o) throws JSONException {
        Rules.Game g = new Rules.Game();
        g.slot = slot;
        g.key = "" + o.get("key");
        g.suits = o.getInt("suits");
        g.name = o.getString("name");
        g.cols = piles(o.getJSONArray("cols"));
        g.stock = piles(o.getJSONArray("stock"));
        g.done = piles(o.getJSONArray("done"));
        JSONArray u = o.getJSONArray("undo");
        for (int i = 0; i < u.length(); i++) {
            JSONObject q = u.getJSONObject(i);
            Rules.Step s = new Rules.Step();
            s.deal = q.optInt("deal") == 1;
            g.undo.add(s);
            if (s.deal) {
                JSONArray a = q.getJSONArray("s");
                for (int j = 0; j < a.length(); j++) s.swept.add(sweep(a.getJSONObject(j)));
            } else {
                s.from = q.getInt("f");
                s.to = q.getInt("t");
                s.n = q.getInt("n");
                s.up = q.getInt("up") == 1;
                JSONObject w = q.optJSONObject("s");
                if (w != null) s.swept.add(sweep(w));
            }
        }
        return g;
    }

    /**
     * The saved game if it is still current, or a new one. To start again, pass the game to
     * restart.
     */
    Rules.Game open(boolean daily, Rules.Game again) {
        String slot = again != null ? again.slot : daily ? "daily" : "s" + suits,
                key = again != null ? again.key : daily ? day(0) : "" + level.get(suits);
        Rules.Game g = games.get(slot);
        if (again == null && g != null && g.key.equals(key) && !Rules.won(g)) return g;
        int n = again != null ? again.suits : suits;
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
