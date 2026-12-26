package com.greentable.app;

import android.content.SharedPreferences;

import java.lang.reflect.Proxy;

/** Stands in for Android's storage, holding only the "save" text. */
public class FakePrefs {
    public String text;
    public final SharedPreferences prefs;

    public FakePrefs(String s) {
        text = s;
        ClassLoader l = FakePrefs.class.getClassLoader();
        Object[] ed = {null};
        ed[0] =
                Proxy.newProxyInstance(
                        l,
                        new Class[] {SharedPreferences.Editor.class},
                        (o, m, a) -> {
                            if (m.getName().equals("putString") && a[0].equals("save"))
                                text = (String) a[1];
                            return m.getName().equals("apply") ? null : ed[0];
                        });
        prefs =
                (SharedPreferences)
                        Proxy.newProxyInstance(
                                l,
                                new Class[] {SharedPreferences.class},
                                (o, m, a) ->
                                        m.getName().equals("getString")
                                                ? text
                                                : m.getName().equals("contains")
                                                        ? (Object) false
                                                        : ed[0]);
    }
}
