package com.greentable.games;

import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import com.greentable.app.Art;
import com.greentable.app.R;
import com.greentable.app.Screen;
import com.greentable.app.Store;
import org.json.JSONObject;

/** The menu of Green Table Games: one big button for each game, with its own colour and pieces. */
public final class MainActivity extends Screen {
    /** The menu has no progress of its own, only the settings all the games share. */
    private static final class Shared extends Store { Shared(android.content.SharedPreferences p) { super(p); load(); } @Override protected void read(JSONObject o) { } @Override protected void write(JSONObject o) { } }
    private static final Object[][] GAMES = {
        {com.greentable.mahjong.MainActivity.class, "mahjong", 0xFF55D0CB, 0xFF167C7E}, {com.greentable.spider.MainActivity.class, "spider", 0xFFE8604A, 0xFFA32717}, {com.greentable.sixes.MainActivity.class, "sixes", 0xFF55A9FF, 0xFF1A58A8}, {com.greentable.dominoes.MainActivity.class, "dominoes", 0xFFB98CFF, 0xFF5B32A6},
        {com.greentable.checkers.MainActivity.class, "checkers", 0xFFFFBC5C, 0xFFC0690C}, {com.greentable.reversi.MainActivity.class, "reversi", 0xFF93A2AA, 0xFF434F56}, {com.greentable.catdoku.MainActivity.class, "catdoku", 0xFFFF9AC9, 0xFFC23F82}};

    @Override protected Store settle() { return new Shared(getSharedPreferences("games", MODE_PRIVATE)); }
    @Override protected void leave() { }
    @Override protected boolean inside() { return false; }
    /** The table's colour may have been changed inside a game. */
    @Override protected void onRestart() { super.onRestart(); reload(); }
    private int id(String name, String kind) { return getResources().getIdentifier(name, kind, getPackageName()); }

    @Override protected void draw() {
        clear(.3f); LinearLayout p = stack(false); double side = narrow() ? 14 : 24, gap = narrow() ? 12 : low() ? 10 : 18, w = Math.min(vw(100) - (leftEdge + right) / dp - 2 * side, wide() ? 1180 : 720), logo = low() ? Math.min(vh(20), 84) : wide() ? Math.min(vh(23), 190) : Math.min(vh(17), vw(38)), above = low() ? 4 : vh(wide() ? 2.5 : 2);
        p.setPadding(leftEdge, top + px(above), right, bottom); screen.addView(p); add(p, new Art.Logo(this, "games", 566.4f, new int[]{0xFF43CF72, 0xFF23954A, 0xFF0A3D1D}, g -> { }), px(Math.min(vw(90), 640)), px(logo), 0);
        boolean fresh = arriving("menu"); if (fresh) enter(p.getChildAt(0), 0, 240, 1, 12);
        int cols = wide() ? 4 : 2, rows = 8 / cols; double room = vh(100) - (top + bottom) / dp - above - logo - (low() ? 6 : gap) - gap - (rows - 1) * gap, h = Math.min(room / rows, wide() ? w / 4 * .95 : w / 2 * .82);
        LinearLayout all = stack(false); all.setGravity(Gravity.CENTER); p.addView(all, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        for (int r = 0; r < rows; r++) {
            View[] v = new View[cols]; for (int i = 0; i < cols; i++) { int k = r * cols + i; if (k == GAMES.length) { v[i] = new Card(this, getDrawable(R.drawable.settings), "Settings", 0xFFFFFDF6, 0xFFE6D9BD, true).tap(this::settings); continue; }
                Object[] g = GAMES[k]; String name = (String) g[1]; v[i] = new Card(this, getDrawable(id("pic_" + name, "drawable")), getString(id(name, "string")), (int) g[2], (int) g[3], false).tap(() -> startActivity(new Intent(this, (Class<?>) g[0]))); }
            add(all, across(gap, v), px(w), px(h), r == 0 ? 0 : gap); if (fresh) for (int i = 0; i < cols; i++) enter(v[i], 40 + 35 * (r + i), 240, .93f, 8);
        }
    }
}
