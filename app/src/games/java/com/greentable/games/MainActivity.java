package com.greentable.games;

import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

import com.greentable.app.Art;
import com.greentable.app.Key;
import com.greentable.app.R;
import com.greentable.app.Screen;
import com.greentable.app.Sound;
import com.greentable.app.Store;

import org.json.JSONObject;

/** The menu of Green Table Games: a stack of game boxes, each with its own color and pieces. */
public final class MainActivity extends Screen {
    /** The menu has no progress of its own, only the settings all the games share. */
    private static final class Shared extends Store {
        Shared(android.content.SharedPreferences p) {
            super(p);
            load();
        }

        @Override
        protected void read(JSONObject o) {}

        @Override
        protected void write(JSONObject o) {}
    }

    /**
     * Its screen, its name in the resources, its colors in the light and away from it, and how many
     * people can play, from the top of the stack down.
     */
    private static final Object[][] GAMES = {
        {com.greentable.mahjong.MainActivity.class, "mahjong", 0xFF55D0CB, 0xFF167C7E, "1 player"},
        {
            com.greentable.solitaire.MainActivity.class,
            "solitaire",
            0xFFB9DE4E,
            0xFF5C8A12,
            "1 player"
        },
        {com.greentable.spider.MainActivity.class, "spider", 0xFFE8604A, 0xFFA32717, "1 player"},
        {com.greentable.sixes.MainActivity.class, "sixes", 0xFF55A9FF, 0xFF1A58A8, "1-4 players"},
        {
            com.greentable.dominoes.MainActivity.class,
            "dominoes",
            0xFFB98CFF,
            0xFF5B32A6,
            "1-4 players"
        },
        {
            com.greentable.checkers.MainActivity.class,
            "checkers",
            0xFFFFBC5C,
            0xFFC0690C,
            "1-2 players"
        },
        {
            com.greentable.reversi.MainActivity.class,
            "reversi",
            0xFF93A2AA,
            0xFF434F56,
            "1-2 players"
        },
        {com.greentable.catdoku.MainActivity.class, "catdoku", 0xFFFF9AC9, 0xFFC23F82, "1 player"},
        {com.greentable.buttons.MainActivity.class, "buttons", 0xFFFFE45C, 0xFFB08A0A, "1 player"}
    };

    /**
     * Each box's width, and how far it lies from the middle, both for the width of the stack. From
     * the top down.
     */
    private static final double[][] LIES = {
        {.80, .03},
        {.86, -.035},
        {.84, .035},
        {.90, -.01},
        {.89, .035},
        {.94, -.02},
        {.91, .03},
        {.95, -.025},
        {1, 0}
    };

    private static final double LID = .27,
            DEEP = .5; // how much of each lid is seen, and how far back the shadow reaches, both

    // for the height of a box

    @Override
    protected Store settle() {
        return new Shared(getSharedPreferences("games", MODE_PRIVATE));
    }

    @Override
    protected void leave() {}

    @Override
    protected boolean inside() {
        return false;
    }

    /**
     * The game's own icon in Android's list of apps. Android remembers whether it is shown. Keep
     * these names: icons on the home screen rely on them.
     */
    private ComponentName icon(Object[] g) {
        return new ComponentName(this, "com.greentable.games.icon." + g[1]);
    }

    @Override
    protected void addSwitches(LinearLayout to) {
        PackageManager m = getPackageManager();
        addSwitch(
                to,
                "Game icons",
                "An icon for each game, next to this one",
                m.getComponentEnabledSetting(icon(GAMES[0]))
                        != PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                v -> {
                    for (Object[] g : GAMES)
                        m.setComponentEnabledSetting(
                                icon(g),
                                v
                                        ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                                        : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                                PackageManager.DONT_KILL_APP);
                });
    }

    private int id(String name, String kind) {
        return getResources().getIdentifier(name, kind, getPackageName());
    }

    @Override
    protected void draw() {
        ready(Sound.SLIDE);
        clear(.3f);
        FrameLayout p = new FrameLayout(this);
        p.setPadding(leftEdge, top, right, bottom);
        p.setClipToPadding(false);
        p.setClipChildren(false);
        screen.addView(p);
        double w = vw(100) - (leftEdge + right) / dp,
                h = vh(100) - (top + bottom) / dp,
                n = GAMES.length + LID;
        boolean fresh = arriving("menu");
        // the logo and the settings are above the stack, or beside it on a wide screen
        double gear = narrow() ? 48 : 56,
                foot = low() ? 14 : wide() ? 40 : narrow() ? 26 : 44,
                logo,
                logoX,
                logoY,
                gearX,
                gearY,
                room,
                wide,
                x;
        if (wide()) {
            room = h - foot - (low() ? 6 : 36);
            wide = Math.min(w * .53, 760);
            logo = Math.min(w * .37, 520);
            double lh = logo * LOGO, gap = low() ? 14 : 28;
            logoX = (w - wide - Math.max(w * .05, 30) - logo) / 2;
            logoY = (h - lh - gap - gear) / 2;
            gearX = logoX + (logo - gear) / 2;
            gearY = logoY + lh + gap;
        } else {
            logo = Math.min(w * (narrow() ? .74 : .63), 560);
            logoX = (w - logo) / 2;
            logoY = narrow() ? 40 : 28;
            gearX = w - gear - (narrow() ? 14 : 22);
            gearY = narrow() ? 6 : 14;
            room = h - foot - logoY - logo * LOGO - (narrow() ? 14 : 28);
            wide = Math.min(w * (narrow() ? .87 : .83), 760);
        }
        double tall = Math.min(room / n, wide * (wide() ? .16 : narrow() ? .235 : .18)),
                lid = tall * LID,
                deep = tall * DEEP;
        x = wide() ? w - wide - Math.max(w * .05, 30) : (w - wide) / 2;
        double base = h - foot - (room - tall * n) / 2;
        Art.Logo name =
                new Art.Logo(
                        this,
                        "games",
                        566.4f,
                        new int[] {0xFF43CF72, 0xFF23954A, 0xFF0A3D1D},
                        g -> {});
        put(p, name, logoX, logoY, logo, logo * LOGO);
        if (fresh) enter(name, 0, 240, 1, 12);
        Box.Shade shade =
                new Box.Shade(
                        this,
                        px(tall * .3),
                        px(tall * .3 + wide),
                        px(deep * 1.6),
                        px(tall),
                        px(deep));
        put(p, shade, x - tall * .3, base - deep * 1.6, wide + tall * 1.9, deep * 1.6 + tall * .35);
        if (fresh) enter(shade, 150, 260, 1, 0); // it comes as the lowest box lands
        for (int i = GAMES.length - 1;
                i >= 0;
                i--) { // from the bottom up, as each one covers part of the lid below
            Object[] g = GAMES[i];
            String id = (String) g[1];
            double b = wide * LIES[i][0], e = Box.EDGE;
            Box box =
                    new Box(
                                    this,
                                    getDrawable(id("pic_" + id, "drawable")),
                                    getString(id(id, "string")),
                                    id,
                                    wide >= 450 ? (String) g[4] : null,
                                    (int) g[2],
                                    (int) g[3],
                                    px(tall),
                                    px(lid))
                            .tap(() -> startActivity(new Intent(this, (Class<?>) g[0])));
            put(
                    p,
                    box,
                    x + (wide - b) / 2 + wide * LIES[i][1] - e,
                    base - (GAMES.length - i) * tall - lid - e,
                    b + 2 * e,
                    tall + lid + 2 * e);
            if (fresh) enter(box, 40 + 45 * (GAMES.length - 1 - i), 260, 1, -36);
        }
        Key set = new Key(this, Key.Style.PAPER, (float) gear, 0, 0).tap(this::settings);
        ImageView cog = new ImageView(this);
        cog.setImageDrawable(getDrawable(R.drawable.settings));
        set.addView(cog, new LinearLayout.LayoutParams(px(gear * .62), px(gear * .62)));
        set.setContentDescription("Settings");
        put(p, set, gearX, gearY, gear, gear + 6);
        if (fresh) enter(set, 60, 240, 1, 12);
        carve();
    }

    private static final double LOGO = 261.6 / 566.4;

    /**
     * Puts a view at a place in the part of the screen that is clear of the camera and bars, in dp.
     */
    private void put(FrameLayout to, View v, double x, double y, double w, double h) {
        FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(px(w), px(h));
        l.leftMargin = px(x);
        l.topMargin = px(y);
        l.gravity = Gravity.TOP | Gravity.LEFT;
        to.addView(v, l);
    }
}
