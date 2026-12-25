package com.greentable.mahjong;
/** Reads web saves, one a line, and prints what the native app would write back. */
public class MahjongSaves { public static void main(String[] a) throws Exception { for (String s : java.nio.file.Files.readAllLines(java.nio.file.Paths.get(a[0]))) { com.greentable.app.FakePrefs p = new com.greentable.app.FakePrefs(s); new Save(p.prefs).save(); System.out.println(p.text); } } }
