package com.aaris.ui;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.os.Bundle;
import android.text.Spanned;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Multilingual labels (SRS NFR-007). The interface is written in English; this class swaps whole
 * labels on screen for their translation from assets/i18n/&lt;language&gt;.json, as views are laid
 * out. Typed text is never changed (only hints of input fields), and text that the code builds from
 * pieces stays in English. tools/extract_ui_strings.py lists the strings that are translated.
 */
public final class I18n {
    /** Language choices: code and name in that language. "system" follows the phone. */
    public static final String[] CODES = {"system", "en", "zh"};
    public static final String[] NAMES = {"Phone language", "English", "中文（简体）"};
    private static final String PREFS = "aaris_ui";
    private static final String KEY = "language";
    private static final int TAG = 0x7f0a1180;   // marks decor views that already have a listener

    private static volatile Map<String, String> map = Collections.emptyMap();
    private static volatile Set<String> translations = Collections.emptySet();
    private static volatile String active = "en";

    private I18n() {
    }

    /** The saved choice: one of {@link #CODES}. */
    public static String choice(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "system");
    }

    /** The language in use, after resolving "system". */
    public static String active() {
        return active;
    }

    public static void set(Context c, String code) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, code).apply();
        load(c);
    }

    /** Loads the chosen language and translates every activity from now on. Call once from Application. */
    public static void install(Application app) {
        load(app);
        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override
            public void onActivityCreated(Activity a, Bundle b) {
                attach(a.getWindow().getDecorView());
            }

            @Override
            public void onActivityStarted(Activity a) {
            }

            @Override
            public void onActivityResumed(Activity a) {
            }

            @Override
            public void onActivityPaused(Activity a) {
            }

            @Override
            public void onActivityStopped(Activity a) {
            }

            @Override
            public void onActivitySaveInstanceState(Activity a, Bundle b) {
            }

            @Override
            public void onActivityDestroyed(Activity a) {
            }
        });
    }

    static void load(Context c) {
        String code = choice(c);
        if ("system".equals(code)) {
            code = Locale.getDefault().getLanguage();
        }
        Map<String, String> m = new HashMap<>();
        if (!"en".equals(code)) {
            try (InputStream in = c.getAssets().open("i18n/" + code + ".json")) {
                JSONObject o = new JSONObject(read(in));
                for (Iterator<String> it = o.keys(); it.hasNext(); ) {
                    String k = it.next();
                    String v = o.optString(k, "");
                    if (!v.isEmpty()) {
                        m.put(k, v);
                    }
                }
            } catch (IOException | org.json.JSONException e) {
                code = "en";   // no translation for this language
                m.clear();
            }
        }
        map = m;
        translations = new HashSet<>(m.values());
        active = m.isEmpty() ? "en" : code;
    }

    private static String read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        for (int n; (n = in.read(buf)) > 0; ) {
            out.write(buf, 0, n);
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    /** The translation of a whole label, or the label itself. A trailing " *" (required field) is kept. */
    public static String t(String s) {
        if (s == null || map.isEmpty()) {
            return s;
        }
        String r = map.get(s);
        if (r != null) {
            return r;
        }
        if (s.endsWith(" *")) {
            r = map.get(s.substring(0, s.length() - 2));
            if (r != null) {
                return r + " *";
            }
        }
        return s;
    }

    /** A translated "Label:" ready to be followed by a value: a space after an English colon, none after a full-width one. */
    public static String label(String s) {
        String r = t(s);
        return r.endsWith("：") ? r : r + " ";
    }

    public static String[] all(String[] labels) {
        if (map.isEmpty() || labels == null) {
            return labels;
        }
        String[] out = new String[labels.length];
        for (int i = 0; i < labels.length; i++) {
            out[i] = t(labels[i]);
        }
        return out;
    }

    /** Translates a window now and again whenever it is laid out (new rows, dialogs' lists, status changes). */
    public static void attach(View decor) {
        if (decor == null || decor.getTag(TAG) != null) {
            return;
        }
        decor.setTag(TAG, Boolean.TRUE);
        decor.getViewTreeObserver().addOnGlobalLayoutListener(() -> apply(decor));
        apply(decor);
    }

    static void apply(View v) {
        if (map.isEmpty() || v == null) {
            return;
        }
        CharSequence cd = v.getContentDescription();
        if (cd instanceof String) {
            String t = t((String) cd);
            if (!t.equals(cd)) {
                v.setContentDescription(t);
            }
        }
        if (v instanceof EditText) {
            CharSequence h = ((EditText) v).getHint();
            if (h != null && !(h instanceof Spanned)) {
                String t = t(h.toString());
                if (!t.contentEquals(h)) {
                    ((EditText) v).setHint(t);
                }
            }
            return;   // never change what the user typed
        }
        if (v instanceof com.google.android.material.textfield.TextInputLayout) {
            CharSequence h = ((com.google.android.material.textfield.TextInputLayout) v).getHint();
            if (h != null) {
                String t = t(h.toString());
                if (!t.contentEquals(h)) {
                    ((com.google.android.material.textfield.TextInputLayout) v).setHint(t);
                }
            }
        }
        if (v instanceof TextView) {
            TextView tv = (TextView) v;
            CharSequence text = tv.getText();
            if (text != null && text.length() > 0 && !(text instanceof Spanned && ((Spanned) text).getSpans(0,
                    text.length(), Object.class).length > 0)) {
                String s = text.toString();
                if (!translations.contains(s)) {
                    String t = t(s);
                    if (!t.equals(s)) {
                        tv.setText(t);
                    }
                }
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                apply(g.getChildAt(i));
            }
        }
    }
}
