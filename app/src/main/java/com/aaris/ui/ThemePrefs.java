package com.aaris.ui;

import android.content.Context;

import androidx.appcompat.app.AppCompatDelegate;

/** Theme choice lives in SharedPreferences so it can be applied before the database opens. */
public final class ThemePrefs {
    public static final String SYSTEM = "system";
    public static final String LIGHT = "light";
    public static final String DARK = "dark";
    private static final String PREFS = "aaris_ui";

    private ThemePrefs() {
    }

    public static String get(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("theme", DARK);
    }

    public static void set(Context c, String mode) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("theme", mode).apply();
        apply(c);
    }

    public static void apply(Context c) {
        String mode = get(c);
        AppCompatDelegate.setDefaultNightMode(LIGHT.equals(mode) ? AppCompatDelegate.MODE_NIGHT_NO
                : DARK.equals(mode) ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }
}
