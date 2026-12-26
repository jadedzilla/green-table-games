package com.greentable.versus;

import android.content.SharedPreferences;

import com.greentable.app.Store;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.function.Supplier;

/** Progress and settings of a game between players. */
public final class MatchSave<G extends Match> extends Store {
    public static final int NONE = 0, PERSON = 1, COMPUTER = 2;

    /**
     * Who sits where in the next game. The first seat is always a person. option is the game's own
     * choice, extra its own switch.
     */
    public final int[] seats;

    public int level = Match.EASY, option, won;
    public boolean extra = true;
    public G game, dailyGame;
    private final Supplier<G> blank;
    private final boolean board;
    private final int dailyOption;

    /** board: two players, where option 1 lets the computer start. */
    public MatchSave(
            SharedPreferences p,
            int seats,
            boolean board,
            int option,
            int dailyOption,
            Supplier<G> blank) {
        super(p);
        this.seats = new int[seats];
        this.seats[0] = PERSON;
        this.seats[1] = COMPUTER;
        this.board = board;
        this.option = option;
        this.dailyOption = dailyOption;
        this.blank = blank;
        load();
    }

    @Override
    protected void read(JSONObject o) {
        level = Math.max(0, Math.min(2, o.optInt("level")));
        option = Math.max(0, Math.min(2, o.optInt("option", option)));
        won = o.optInt("won");
        extra = o.optBoolean("extra", true);
        JSONArray s = o.optJSONArray("seats");
        if (s != null)
            for (int i = 1; i < seats.length; i++)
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
                .put("option", option)
                .put("won", won)
                .put("extra", extra)
                .put("seats", s)
                .put("games", g);
    }

    private static JSONObject json(Match g) throws JSONException {
        JSONArray p = new JSONArray(), m = new JSONArray();
        for (boolean b : g.person) p.put(b);
        for (int i : g.moves) m.put(i);
        return new JSONObject()
                .put("mode", g.mode)
                .put("key", g.key)
                .put("seed", g.seed)
                .put("level", g.level)
                .put("option", g.option)
                .put("person", p)
                .put("moves", m);
    }

    private G game(JSONObject o) {
        if (o == null) return null;
        try {
            JSONArray p = o.getJSONArray("person"), m = o.getJSONArray("moves");
            boolean[] person = new boolean[p.length()];
            for (int i = 0; i < person.length; i++) person[i] = p.getBoolean(i);
            if (person.length < 2 || person.length > seats.length) return null;
            G g =
                    make(
                            o.getString("mode"),
                            o.getString("key"),
                            o.getLong("seed"),
                            person,
                            o.getInt("level"),
                            o.getInt("option"));
            for (int i = 0; i < m.length(); i++) g.play(m.getInt(i));
            return g;
        } catch (JSONException | IllegalArgumentException e) {
            return null;
        } // unreadable: that game starts afresh
    }

    private G make(String mode, String key, long seed, boolean[] person, int level, int option) {
        G g = blank.get();
        g.mode = mode;
        g.key = key;
        g.seed = seed;
        g.person = person;
        g.level = level;
        g.option = option;
        g.start();
        return g;
    }

    /** The saved game if it is still current, or a new one. again: the same game from the start. */
    public G open(boolean daily, boolean again) {
        G g = daily ? dailyGame : game;
        if (daily) {
            String key = day(0);
            if (again || g == null || !g.key.equals(key))
                g =
                        dailyGame =
                                make(
                                        "daily",
                                        key,
                                        Long.parseLong(key.replace("-", "")),
                                        new boolean[] {true, false},
                                        Match.MEDIUM,
                                        dailyOption);
            return g;
        }
        if (g == null) return fresh();
        return again ? game = make("free", "free", g.seed, g.person, g.level, g.option) : g;
    }

    public G fresh() {
        int n = 0;
        for (int s : seats) if (s != NONE) n++;
        boolean[] p = new boolean[n];
        n = 0;
        for (int s : seats) if (s != NONE) p[n++] = s == PERSON;
        if (board && option == 1 && !p[1]) p = new boolean[] {false, true};
        return game = make("free", "free", (long) (Math.random() * 2e9), p, level, option);
    }
}
