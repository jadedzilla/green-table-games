package com.greentable.mahjong;

import com.greentable.app.FakePrefs;

import org.json.JSONObject;

import java.nio.file.*;

/**
 * Reads saved games, one a line, as versions before 1.0 wrote them. Each must be written back with
 * nothing lost.
 */
public class MahjongSaves {
    public static void main(String[] a) throws Exception {
        int n = 0, ok = 0;
        for (String s : Files.readAllLines(Paths.get(a[0]))) {
            FakePrefs p = new FakePrefs(s);
            new Save(p.prefs).save();
            n++;
            if (new JSONObject(s).similar(new JSONObject(p.text))) ok++;
            else System.out.println("save " + n + " changed");
        }
        System.out.println("Mahjong: " + ok + " of " + n + " old saves carried over whole");
        if (ok < n) System.exit(1);
    }
}
