package com.greentable.buttons;

import android.content.SharedPreferences;

import com.greentable.app.Store;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Buttons' progress and settings. A board is made again from its level or day, and what lies on it
 * is kept as text.
 */
final class Save extends Store {
    static final class Game {
        final boolean daily;
        final String key;

        /** Which level's quilt it has. */
        final int quilt;

        final Rules.Board board;
        final List<String> undo = new ArrayList<>(); // the board before each move
        boolean played;

        Game(boolean daily, String key) {
            this.daily = daily;
            this.key = key;
            if (daily) {
                long day = Long.parseLong(key.replace("-", ""));
                quilt = Rules.planFor(day);
                board = Rules.daily(day);
            } else {
                quilt = Integer.parseInt(key);
                board = Rules.level(quilt);
            }
        }

        boolean lost(boolean count) {
            return count && board.moves == 0 && !board.won();
        }

        void keep(String was) {
            undo.add(was);
            if (undo.size() > 60) undo.remove(0);
        }
    }

    /** Whether the moves are counted at all. */
    boolean count = true;

    int level = 1, quilts;
    Game levelGame, dailyGame;

    Save(SharedPreferences p) {
        super(p);
        load();
    }

    @Override
    protected void read(JSONObject o) {
        count = o.optBoolean("count", true);
        level = Math.max(1, o.optInt("level", 1));
        quilts = o.optInt("quilts");
        levelGame = game(o.optJSONObject("levelGame"));
        dailyGame = game(o.optJSONObject("dailyGame"));
    }

    @Override
    protected void write(JSONObject o) throws JSONException {
        o.put("count", count).put("level", level).put("quilts", quilts);
        if (levelGame != null) o.put("levelGame", json(levelGame));
        if (dailyGame != null) o.put("dailyGame", json(dailyGame));
    }

    private static JSONObject json(Game g) throws JSONException {
        return new JSONObject()
                .put("daily", g.daily)
                .put("key", g.key)
                .put("board", g.board.text())
                .put("played", g.played)
                .put("undo", new JSONArray(g.undo));
    }

    private static Game game(JSONObject o) {
        if (o == null) return null;
        try {
            Game g = new Game(o.getBoolean("daily"), o.getString("key"));
            JSONArray u = o.getJSONArray("undo");
            for (int i = 0; i < u.length(); i++) {
                g.board.read(u.getString(i));
                g.undo.add(u.getString(i));
            }
            g.board.read(o.getString("board"));
            g.played = o.getBoolean("played");
            return g;
        } catch (JSONException | IllegalArgumentException e) {
            return null;
        } // unreadable: that game starts afresh
    }

    /** The saved game for this mode if it is still current, or a new one. */
    Game open(boolean daily, boolean again) {
        Game g = daily ? dailyGame : levelGame;
        String key = daily ? day(0) : "" + level;
        if (!again && g != null && g.key.equals(key) && !g.board.won()) return g;
        g = new Game(daily, key);
        if (daily) dailyGame = g;
        else levelGame = g;
        return g;
    }
}
