package com.aaris;

import android.app.Application;

import com.aaris.core.Services;
import com.aaris.ui.ThemePrefs;

public class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        ThemePrefs.apply(this);
        com.aaris.ui.I18n.install(this);
        Services.init(this);
    }
}
