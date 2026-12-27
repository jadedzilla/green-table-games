package com.greentable.app;

import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.Locale;

/**
 * Settings and progress, in the app's private storage. The format is the one the earlier,
 * web-based versions used,
 * so their saved games carry on.
 */
public abstract class Store {
    public String look = "green", lastDaily = "";
    public boolean sound = true, dim = true, seen;
    public int streak;
    private final SharedPreferences prefs;
    private static SharedPreferences common;

    /**
     * In the app with all the games, the table's color and the sound are the same everywhere and
     * kept here.
     */
    static void common(SharedPreferences p) {
        common = p;
    }

    /** Takes over what another game has changed since. Returns whether the look is another one. */
    final boolean refresh() {
        if (common == null) return false;
        String was = look;
        look = common.getString("look", look);
        sound = common.getBoolean("sound", sound);
        return !look.equals(was);
    }

    protected Store(SharedPreferences p) {
        prefs = p;
    }

    /**
     * The game's own part of the save. One unreadable game must not stop the rest from being read.
     */
    protected abstract void read(JSONObject o);

    protected abstract void write(JSONObject o) throws JSONException;

    /** Called by each game's constructor, once its own fields are ready to be filled in. */
    protected final void load() {
        String text = prefs.getString("save", "{}");
        // the save as the last web-based version left it, kept once in case the move ever needs
        // undoing
        if (!prefs.contains("save-v2")) prefs.edit().putString("save-v2", text).apply();
        JSONObject o;
        try {
            o = new JSONObject(text);
        } catch (JSONException e) {
            o = new JSONObject();
        }
        look = o.optString("look", look);
        if (look.equals("leather")) look = "brown"; // its name in Mahjong 1.18 and Spider 1.6
        lastDaily = o.optString("lastDaily");
        sound = o.optBoolean("sound", true);
        dim = o.optBoolean("dim", true);
        seen = o.optBoolean("seen");
        streak = o.optInt("streak");
        if (common != null) {
            look = common.getString("look", "green");
            sound = common.getBoolean("sound", true);
        }
        read(o);
    }

    public final void save() {
        try {
            JSONObject o =
                    new JSONObject()
                            .put("look", look)
                            .put("sound", sound)
                            .put("dim", dim)
                            .put("seen", seen)
                            .put("lastDaily", lastDaily)
                            .put("streak", streak);
            write(o);
            prefs.edit().putString("save", o.toString()).apply();
            if (common != null)
                common.edit().putString("look", look).putBoolean("sound", sound).apply();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String day(int back) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DATE, -back);
        return String.format(
                Locale.US,
                "%d-%02d-%02d",
                c.get(Calendar.YEAR),
                c.get(Calendar.MONTH) + 1,
                c.get(Calendar.DATE));
    }

    final int streakNow() {
        return lastDaily.equals(day(0)) || lastDaily.equals(day(1)) ? streak : 0;
    }

    public final void dailyWon(String key) {
        if (!lastDaily.equals(key)) {
            streak = lastDaily.equals(day(1)) ? streak + 1 : 1;
            lastDaily = key;
        }
    }

    public final String comeBack(String thing) {
        return (streak > 1 ? streak + " days in a row. " : "")
                + "A new "
                + thing
                + " arrives tomorrow.";
    }
}
