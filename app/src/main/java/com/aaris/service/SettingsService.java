package com.aaris.service;

import com.aaris.data.AppDatabase;
import com.aaris.data.entity.AppSetting;

/** Typed access to the app_settings table. */
public final class SettingsService {
    public static final String THEME = "ui.theme";                     // system | light | dark
    public static final String AI_THREADS = "ai.threads";
    public static final String AI_CONFIDENCE = "ai.confidence_threshold";
    public static final String AI_ACTIVE_MODEL = "ai.active_model_id";
    public static final String SEED_VERSION = "seed.knowledge_version";

    private final AppDatabase db;

    public SettingsService(AppDatabase db) {
        this.db = db;
    }

    public String get(String key, String fallback) {
        String v = db.settings().get(key);
        return v == null ? fallback : v;
    }

    public int getInt(String key, int fallback) {
        try {
            return Integer.parseInt(get(key, String.valueOf(fallback)));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public float getFloat(String key, float fallback) {
        try {
            return Float.parseFloat(get(key, String.valueOf(fallback)));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public long getLong(String key, long fallback) {
        try {
            return Long.parseLong(get(key, String.valueOf(fallback)));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public void put(String key, String value) {
        AppSetting s = new AppSetting();
        s.key = key;
        s.value = value;
        db.settings().put(s);
    }
}
