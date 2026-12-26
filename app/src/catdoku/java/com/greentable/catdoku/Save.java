package com.greentable.catdoku;

import android.content.SharedPreferences;

import com.greentable.app.Store;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Catdoku's progress and settings. A board is made again from its size and seed; only the marks are
 * kept.
 */
final class Save extends Store {
    static final class Game {
        final boolean daily;
        final String key;
        final int size;
        final long seed;
        final Rules.Board board;
        int[] marks;
        final List<String> undo = new ArrayList<>(); // the marks before each change

        Game(boolean daily, String key, int size, long seed) {
            this.daily = daily;
            this.key = key;
            this.size = size;
            this.seed = seed;
            board = Rules.make(size, seed);
            marks = new int[size * size];
        }

        int found() {
            int n = 0;
            for (int m : marks) if (m == Rules.CAT) n++;
            return n;
        }

        boolean done() {
            for (int q = 0; q < marks.length; q++)
                if (board.cat(q) != (marks[q] == Rules.CAT)) return false;
            return true;
        }

        boolean blank() {
            for (int m : marks) if (m != 0) return false;
            return true;
        }

        String text() {
            StringBuilder s = new StringBuilder();
            for (int m : marks) s.append(m);
            return s.toString();
        }

        void read(String s) {
            if (s.length() != marks.length) throw new IllegalArgumentException();
            for (int i = 0; i < marks.length; i++) {
                int m = s.charAt(i) - '0';
                if (m < 0 || m > 2) throw new IllegalArgumentException();
                marks[i] = m;
            }
        }

        void keep(String was) {
            undo.add(was);
            if (undo.size() > 300) undo.remove(0);
        }
    }

    boolean auto;
    int level = 1, cats;
    Game levelGame, dailyGame;

    Save(SharedPreferences p) {
        super(p);
        load();
    }

    @Override
    protected void read(JSONObject o) {
        auto = o.optBoolean("auto");
        level = Math.max(1, o.optInt("level", 1));
        cats = o.optInt("cats");
        levelGame = game(o.optJSONObject("levelGame"));
        dailyGame = game(o.optJSONObject("dailyGame"));
    }

    @Override
    protected void write(JSONObject o) throws JSONException {
        o.put("auto", auto).put("level", level).put("cats", cats);
        if (levelGame != null) o.put("levelGame", json(levelGame));
        if (dailyGame != null) o.put("dailyGame", json(dailyGame));
    }

    private static JSONObject json(Game g) throws JSONException {
        return new JSONObject()
                .put("daily", g.daily)
                .put("key", g.key)
                .put("size", g.size)
                .put("seed", g.seed)
                .put("marks", g.text())
                .put("undo", new JSONArray(g.undo));
    }

    private static Game game(JSONObject o) {
        if (o == null) return null;
        try {
            int n = o.getInt("size");
            if (n < 5 || n > 10) return null;
            Game g = new Game(o.getBoolean("daily"), o.getString("key"), n, o.getLong("seed"));
            JSONArray u = o.getJSONArray("undo");
            for (int i = 0; i < u.length(); i++) {
                g.read(u.getString(i));
                g.undo.add(u.getString(i));
            }
            g.read(o.getString("marks"));
            return g;
        } catch (JSONException | IllegalArgumentException e) {
            return null;
        } // unreadable: that game starts afresh
    }

    /** The saved game for this mode if it is still current, or a new one. */
    Game open(boolean daily, boolean again) {
        Game g = daily ? dailyGame : levelGame;
        String key = daily ? day(0) : "" + level;
        if (!again && g != null && g.key.equals(key) && !g.done()) return g;
        if (daily) {
            long n = Long.parseLong(key.replace("-", ""));
            dailyGame = g = new Game(true, key, 8 + (int) (n % 2), n);
        } else levelGame = g = new Game(false, key, Rules.size(level), level * 7919L);
        return g;
    }
}
