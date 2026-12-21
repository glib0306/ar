package com.aaris.service;

import com.aaris.data.entity.CropSpecies;
import com.aaris.data.entity.Disease;
import com.aaris.ui.I18n;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Offline learning packages (M18, M20 Update): a JSON file of crops and diseases, pests and weeds
 * that extension offices or other farms can share on a memory card. Format:
 * <pre>
 * {"format": "aaris-knowledge", "version": 1, "title": "...",
 *  "crops": [{"commonName": "...", "scientificName": "...", "family": "...", "daysToMaturity": 90, ...}],
 *  "diseases": [{"name": "...", "category": "DISEASE|PEST|DISORDER|WEED", "crop": "Tomato", "symptoms": "...", ...}]}
 * </pre>
 */
public final class KnowledgePackage {
    public static final String FORMAT = "aaris-knowledge";
    public static final List<String> CATEGORIES = Arrays.asList("DISEASE", "PEST", "DISORDER", "WEED");

    public String title;
    public final List<CropSpecies> crops = new ArrayList<>();
    public final List<Disease> diseases = new ArrayList<>();
    /** Crop common name for each disease (same order), or null. */
    public final List<String> diseaseCrops = new ArrayList<>();

    private KnowledgePackage() {
    }

    private static String str(JSONObject o, String key) {
        if (!o.has(key) || o.isNull(key)) {
            return null;
        }
        String s = o.optString(key, "").trim();
        return s.isEmpty() ? null : s;
    }

    private static Double dbl(JSONObject o, String key) {
        if (!o.has(key) || o.isNull(key)) {
            return null;
        }
        double d = o.optDouble(key, Double.NaN);
        return Double.isNaN(d) ? null : d;
    }

    /** Parses and checks a package; throws IllegalArgumentException with a readable message. */
    public static KnowledgePackage parse(String json) {
        try {
            JSONObject root = new JSONObject(json);
            if (!FORMAT.equals(root.optString("format"))) {
                throw new IllegalArgumentException("This is not an AARIS knowledge package.");
            }
            if (root.optInt("version", 0) > 1) {
                throw new IllegalArgumentException("This package needs a newer version of AARIS.");
            }
            KnowledgePackage p = new KnowledgePackage();
            p.title = str(root, "title");
            JSONArray crops = root.optJSONArray("crops");
            for (int i = 0; crops != null && i < crops.length(); i++) {
                JSONObject o = crops.getJSONObject(i);
                CropSpecies c = new CropSpecies();
                c.commonName = str(o, "commonName");
                if (c.commonName == null) {
                    throw new IllegalArgumentException(String.format(java.util.Locale.US, I18n.t("Crop %d has no commonName."), i + 1));
                }
                c.scientificName = str(o, "scientificName");
                c.family = str(o, "family");
                c.tempMinC = dbl(o, "tempMinC");
                c.tempMaxC = dbl(o, "tempMaxC");
                c.waterMmSeason = dbl(o, "waterMmSeason");
                c.soilPhMin = dbl(o, "soilPhMin");
                c.soilPhMax = dbl(o, "soilPhMax");
                c.soilNotes = str(o, "soilNotes");
                c.nutrientNotes = str(o, "nutrientNotes");
                c.rowSpacingCm = dbl(o, "rowSpacingCm");
                c.plantSpacingCm = dbl(o, "plantSpacingCm");
                Double dtm = dbl(o, "daysToMaturity");
                c.daysToMaturity = dtm == null ? null : (int) Math.round(dtm);
                c.growthStages = str(o, "growthStages");
                c.notes = str(o, "notes");
                p.crops.add(c);
            }
            JSONArray dis = root.optJSONArray("diseases");
            for (int i = 0; dis != null && i < dis.length(); i++) {
                JSONObject o = dis.getJSONObject(i);
                Disease d = new Disease();
                d.name = str(o, "name");
                if (d.name == null) {
                    throw new IllegalArgumentException(String.format(java.util.Locale.US, I18n.t("Entry %d in diseases has no name."), i + 1));
                }
                String cat = str(o, "category");
                d.category = cat == null ? "DISEASE" : cat.toUpperCase(java.util.Locale.ROOT);
                if (!CATEGORIES.contains(d.category)) {
                    throw new IllegalArgumentException(String.format(java.util.Locale.US,
                            I18n.t("%s: category must be DISEASE, PEST, DISORDER or WEED."), d.name));
                }
                d.causalAgent = str(o, "causalAgent");
                d.symptoms = str(o, "symptoms");
                d.conditions = str(o, "conditions");
                d.treatmentReference = str(o, "treatmentReference");
                p.diseases.add(d);
                p.diseaseCrops.add(str(o, "crop"));
            }
            if (p.crops.isEmpty() && p.diseases.isEmpty()) {
                throw new IllegalArgumentException("The package is empty.");
            }
            return p;
        } catch (JSONException e) {
            throw new IllegalArgumentException(String.format(java.util.Locale.US, I18n.t("The file is not valid JSON: %s"), e.getMessage()));
        }
    }

    private static void put(JSONObject o, String key, Object v) throws JSONException {
        if (v != null) {
            o.put(key, v);
        }
    }

    /** Writes the library as a package; cropNames maps crop ids to names for disease links. */
    public static String write(String title, List<CropSpecies> crops, List<Disease> diseases, Map<Long, String> cropNames) {
        try {
            JSONObject root = new JSONObject();
            root.put("format", FORMAT);
            root.put("version", 1);
            root.put("title", title);
            JSONArray ca = new JSONArray();
            for (CropSpecies c : crops) {
                JSONObject o = new JSONObject();
                put(o, "commonName", c.commonName);
                put(o, "scientificName", c.scientificName);
                put(o, "family", c.family);
                put(o, "tempMinC", c.tempMinC);
                put(o, "tempMaxC", c.tempMaxC);
                put(o, "waterMmSeason", c.waterMmSeason);
                put(o, "soilPhMin", c.soilPhMin);
                put(o, "soilPhMax", c.soilPhMax);
                put(o, "soilNotes", c.soilNotes);
                put(o, "nutrientNotes", c.nutrientNotes);
                put(o, "rowSpacingCm", c.rowSpacingCm);
                put(o, "plantSpacingCm", c.plantSpacingCm);
                put(o, "daysToMaturity", c.daysToMaturity);
                put(o, "growthStages", c.growthStages);
                put(o, "notes", c.notes);
                ca.put(o);
            }
            root.put("crops", ca);
            JSONArray da = new JSONArray();
            for (Disease d : diseases) {
                JSONObject o = new JSONObject();
                put(o, "name", d.name);
                put(o, "category", d.category);
                put(o, "crop", d.cropSpeciesId == null ? null : cropNames.get(d.cropSpeciesId));
                put(o, "causalAgent", d.causalAgent);
                put(o, "symptoms", d.symptoms);
                put(o, "conditions", d.conditions);
                put(o, "treatmentReference", d.treatmentReference);
                da.put(o);
            }
            root.put("diseases", da);
            return root.toString(2);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }
}
