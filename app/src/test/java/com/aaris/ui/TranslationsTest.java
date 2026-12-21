package com.aaris.ui;

import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Checks the bundled Chinese dictionary against the English string list that tools/extract_ui_strings.py
 * writes: every string has a translation, and format strings keep the same placeholders in the same
 * order (a missing or swapped %d would crash String.format or show the wrong number).
 */
public class TranslationsTest {
    private static final Pattern SPEC = Pattern.compile("%[-,.\\d]*[a-zA-Z%]");

    private static String read(String path) throws Exception {
        File f = new File(path);
        if (!f.exists()) {
            f = new File("app", path);   // run from the project root instead of the module
        }
        return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
    }

    private static List<String> specs(String s) {
        List<String> out = new ArrayList<>();
        Matcher m = SPEC.matcher(s);
        while (m.find()) {
            out.add(m.group());
        }
        return out;
    }

    @Test
    public void everyStringHasAChineseTranslation() throws Exception {
        JSONArray en = new JSONArray(read("src/main/assets/i18n/en.json"));
        JSONObject zh = new JSONObject(read("src/main/assets/i18n/zh.json"));
        assertTrue("English list not loaded", en.length() > 1000);
        assertTrue("Chinese dictionary not loaded", zh.length() >= en.length());
        List<String> missing = new ArrayList<>();
        for (int i = 0; i < en.length(); i++) {
            String s = en.getString(i);
            if (!zh.has(s) || zh.getString(s).trim().isEmpty()) {
                missing.add(s);
            }
        }
        assertTrue("Untranslated: " + missing, missing.isEmpty());
    }

    @Test
    public void formatPlaceholdersMatch() throws Exception {
        JSONObject zh = new JSONObject(read("src/main/assets/i18n/zh.json"));
        List<String> bad = new ArrayList<>();
        for (java.util.Iterator<String> it = zh.keys(); it.hasNext(); ) {
            String k = it.next();
            if (!specs(k).equals(specs(zh.getString(k)))) {
                bad.add(k + " -> " + zh.getString(k));
            }
        }
        assertTrue("Placeholders differ: " + bad, bad.isEmpty());
    }
}
