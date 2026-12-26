package com.greentable.sixes;

import android.content.SharedPreferences;

import com.greentable.app.Store;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Sixes' progress and settings. */
final class Save extends Store {
    static final int NONE = 0, PERSON = 1, COMPUTER = 2;

    /** Who sits where in the next game. The first seat is always a person. */
    final int[] seats = {PERSON, COMPUTER, NONE, NONE};

    int level = Rules.EASY, won;
    boolean letters;
    Rules.Game game, dailyGame;

    Save(SharedPreferences p) {
        super(p);
        load();
    }

    @Override
    protected void read(JSONObject o) {
        level = Math.max(0, Math.min(2, o.optInt("level")));
        won = o.optInt("won");
        letters = o.optBoolean("letters");
        JSONArray s = o.optJSONArray("seats");
        if (s != null)
            for (int i = 1; i < 4; i++)
                seats[i] = Math.max(i == 1 ? 1 : 0, Math.min(2, s.optInt(i)));
        JSONObject g = o.optJSONObject("games");
        if (g != null) {
            game = game(g.optJSONObject("free"));
            dailyGame = game(g.optJSONObject("daily"));
        }
    }

    @Override
    protected void write(JSONObject o) throws JSONException {
        JSONObject g = new JSONObject();
        if (game != null) g.put("free", json(game));
        if (dailyGame != null) g.put("daily", json(dailyGame));
        JSONArray s = new JSONArray();
        for (int i : seats) s.put(i);
        o.put("level", level)
                .put("won", won)
                .put("letters", letters)
                .put("seats", s)
                .put("games", g);
    }

    private static JSONArray json(List<Integer> l) {
        JSONArray a = new JSONArray();
        for (int i : l) a.put(i);
        return a;
    }

    private static void fill(List<Integer> l, JSONArray a) throws JSONException {
        for (int i = 0; i < a.length(); i++) l.add(a.getInt(i));
    }

    private static JSONObject json(Rules.Game g) throws JSONException {
        JSONArray p = new JSONArray(), t = new JSONArray();
        for (Rules.Player q : g.players)
            p.put(
                    new JSONObject()
                            .put("person", q.person)
                            .put("score", q.score)
                            .put("hand", json(q.hand)));
        for (Map.Entry<Integer, Integer> e : g.table.entrySet())
            t.put(
                    new JSONArray()
                            .put(Rules.x(e.getKey()))
                            .put(Rules.y(e.getKey()))
                            .put(e.getValue()));
        return new JSONObject()
                .put("mode", g.mode)
                .put("key", g.key)
                .put("seed", g.seed)
                .put("level", g.level)
                .put("turn", g.turn)
                .put("passes", g.passes)
                .put("players", p)
                .put("table", t)
                .put("bag", json(g.bag))
                .put("placed", json(g.placed))
                .put("last", json(g.last));
    }

    private static Rules.Game game(JSONObject o) {
        if (o == null) return null;
        try {
            Rules.Game g = new Rules.Game();
            g.mode = o.getString("mode");
            g.key = o.getString("key");
            g.seed = o.getLong("seed");
            g.level = o.getInt("level");
            g.turn = o.getInt("turn");
            g.passes = o.getInt("passes");
            JSONArray p = o.getJSONArray("players"), t = o.getJSONArray("table");
            for (int i = 0; i < p.length(); i++) {
                JSONObject q = p.getJSONObject(i);
                Rules.Player r = new Rules.Player();
                r.person = q.getBoolean("person");
                r.score = q.getInt("score");
                fill(r.hand, q.getJSONArray("hand"));
                g.players.add(r);
            }
            for (int i = 0; i < t.length(); i++) {
                JSONArray q = t.getJSONArray(i);
                g.table.put(Rules.at(q.getInt(0), q.getInt(1)), q.getInt(2));
            }
            fill(g.bag, o.getJSONArray("bag"));
            fill(g.placed, o.getJSONArray("placed"));
            fill(g.last, o.getJSONArray("last"));
            return g.turn < g.players.size() ? g : null;
        } catch (JSONException e) {
            return null;
        } // unreadable: that game starts afresh
    }

    /**
     * The saved game if it is still current, or a new one. again: the same tiles from the start.
     */
    Rules.Game open(boolean daily, boolean again) {
        Rules.Game g = daily ? dailyGame : game;
        if (daily) {
            String key = day(0);
            if (again || g == null || !g.key.equals(key))
                g =
                        dailyGame =
                                Rules.deal(
                                        "daily",
                                        key,
                                        Long.parseLong(key.replace("-", "")),
                                        new boolean[] {true, false},
                                        Rules.MEDIUM);
            return g;
        }
        if (g == null) return fresh();
        if (!again) return g;
        boolean[] p = new boolean[g.players.size()];
        for (int i = 0; i < p.length; i++) p[i] = g.players.get(i).person;
        return game = Rules.deal("free", "free", g.seed, p, g.level);
    }

    Rules.Game fresh() {
        int[] in = Arrays.stream(seats).filter(s -> s != NONE).toArray();
        boolean[] p = new boolean[in.length];
        for (int i = 0; i < p.length; i++) p[i] = in[i] == PERSON;
        return game = Rules.deal("free", "free", (long) (Math.random() * 2e9), p, level);
    }
}
