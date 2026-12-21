package com.aaris.service;

import com.aaris.ui.I18n;
import com.aaris.agro.AgroCalc;
import com.aaris.core.Result;
import com.aaris.core.Session;
import com.aaris.data.AppDatabase;
import com.aaris.data.entity.AiPrediction;
import com.aaris.data.entity.AssistantMessage;
import com.aaris.data.entity.CropSpecies;
import com.aaris.data.entity.Disease;
import com.aaris.data.entity.Field;
import com.aaris.data.entity.SoilSample;
import com.aaris.gis.GeoUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Offline agricultural assistant (M19). Release 1 uses structured retrieval over the local
 * knowledge base plus simple rules, as the SRS specifies; there is no language model.
 * Every answer names the local records it came from.
 */
public final class LocalAIService extends BaseService {
    private static final String DISCLAIMER =
            "Offline guidance from the local knowledge base. Check with a local agronomist or veterinarian before acting.";

    public LocalAIService(AppDatabase db, Session session, AuditService audit) {
        super(db, session, audit);
    }

    public List<AssistantMessage> history() {
        Long uid = session.userId();
        return uid == null ? new ArrayList<>() : db.ai().messagesForUser(uid);
    }

    public void clearHistory() {
        Long uid = session.userId();
        if (uid != null) {
            db.ai().clearMessages(uid);
        }
    }

    public Result<AssistantMessage> ask(String question) {
        Long uid = session.userId();
        if (uid == null) {
            return Result.fail("Please log in again.");
        }
        if (blank(question)) {
            return Result.fail("Type a question.");
        }
        String q = question.trim();
        if (q.length() > 1000) {
            q = q.substring(0, 1000);
        }
        store(uid, "user", q);
        return Result.ok(store(uid, "assistant", answer(q)));
    }

    private AssistantMessage store(long uid, String role, String text) {
        AssistantMessage m = new AssistantMessage();
        m.userId = uid;
        m.role = role;
        m.text = text;
        m.createdAt = System.currentTimeMillis();
        m.id = db.ai().insertMessage(m);
        return m;
    }

    String answer(String question) {
        String q = question.toLowerCase(Locale.ROOT);
        List<CropSpecies> crops = db.crops().allCrops();
        List<CropSpecies> mentioned = new ArrayList<>();
        for (CropSpecies c : crops) {
            if (mentions(q, c.commonName) || (c.scientificName != null && q.contains(c.scientificName.toLowerCase(Locale.ROOT)))) {
                mentioned.add(c);
            }
        }

        boolean spacing = has(q, "spacing", "density", "how many plants", "plants per", "layout", "rows");
        boolean ph = has(q, " ph ", " ph?", "acid", "alkalin", "lime", "liming");
        boolean water = has(q, "water", "irrigat", "drip", "rain");
        boolean temp = has(q, "temperature", " temp", "heat", "cold", "frost", "climate");
        boolean nutrient = has(q, "nutrient", "fertil", "nitrogen", "phosph", "potass", "npk", "manure");
        boolean disease = has(q, "disease", "symptom", "spot", "blight", "rot", "mildew", "rust", "pest", "insect",
                "aphid", "worm", "yellow", "wilt", "lesion", "pustule", "curl");
        boolean soil = has(q, "soil", "sample");
        boolean field = has(q, "my field", "my fields", "field area", "farm size", "hectare", "how big");
        boolean prediction = has(q, "prediction", "confidence", "recogni", "explain", "ai result");

        StringBuilder sb = new StringBuilder();
        if (prediction) {
            sb.append(explainLastPrediction()).append("\n\n");
        }
        if (field) {
            sb.append(fieldSummary()).append("\n\n");
        }
        if (soil || (ph && mentioned.isEmpty())) {
            sb.append(soilAdvice(mentioned.isEmpty() ? null : mentioned.get(0))).append("\n\n");
        }

        for (CropSpecies c : mentioned) {
            boolean specific = spacing || ph || water || temp || nutrient || disease;
            sb.append(c.commonName).append(c.scientificName != null ? " (" + c.scientificName + ")" : "").append(":\n");
            if (!specific) {
                sb.append(profile(c));
            }
            if (spacing) {
                sb.append(spacingText(c));
            }
            if (ph) {
                sb.append(line("Soil pH", range(c.soilPhMin, c.soilPhMax, "")));
                sb.append(line("Soil", c.soilNotes));
            }
            if (water) {
                sb.append(line("Seasonal water need", c.waterMmSeason == null ? null
                        : String.format(Locale.US, I18n.t("about %.0f mm (climate dependent)"), c.waterMmSeason)));
            }
            if (temp) {
                sb.append(line("Optimal temperature", range(c.tempMinC, c.tempMaxC, " °C")));
            }
            if (nutrient) {
                sb.append(line("Nutrients", c.nutrientNotes));
            }
            if (disease || !specific) {
                sb.append(diseaseText(db.crops().diseasesForCrop(c.id), disease));
            }
            sb.append(I18n.label("Source:")).append("crop_species #").append(c.id).append("\n\n");
        }

        if (mentioned.isEmpty() && disease) {
            sb.append(symptomSearch(q)).append("\n\n");
        }

        if (sb.length() == 0) {
            List<String> names = new ArrayList<>();
            for (CropSpecies c : crops) {
                names.add(c.commonName);
            }
            return String.format(Locale.US, I18n.t("I could not match that question to the local knowledge base.\n"
                    + "Try naming a crop and a topic, for example:\n"
                    + "• \"tomato spacing\"\n• \"potato soil pH\"\n• \"maize water need\"\n"
                    + "• \"leaves with orange pustules\"\n• \"what is my field area\"\n"
                    + "• \"explain the last AI prediction\"\n\nCrops in the knowledge base: %s."),
                    String.join(", ", names));
        }
        return sb.toString().trim() + "\n\n" + I18n.t(DISCLAIMER);
    }

    private static boolean mentions(String q, String name) {
        String n = name.toLowerCase(Locale.ROOT);
        return q.contains(n) || q.contains(n + "s") || q.contains(n + "es");
    }

    private static boolean has(String q, String... words) {
        String padded = " " + q + " ";
        for (String w : words) {
            if (padded.contains(w)) {
                return true;
            }
        }
        return false;
    }

    private static String line(String label, String value) {
        return value == null || value.isEmpty() ? "" : "• " + I18n.label(label + ":") + value + "\n";
    }

    private static String range(Double a, Double b, String unit) {
        if (a == null || b == null) {
            return null;
        }
        return String.format(Locale.US, "%.1f–%.1f%s", a, b, unit);
    }

    private static String profile(CropSpecies c) {
        return line("Family", c.family)
                + line("Optimal temperature", range(c.tempMinC, c.tempMaxC, " °C"))
                + line("Soil pH", range(c.soilPhMin, c.soilPhMax, ""))
                + line("Seasonal water need", c.waterMmSeason == null ? null : String.format(Locale.US, I18n.t("about %.0f mm"), c.waterMmSeason))
                + line("Days to maturity", c.daysToMaturity == null ? null : String.valueOf(c.daysToMaturity))
                + line("Growth stages", c.growthStages)
                + line("Nutrients", c.nutrientNotes)
                + spacingText(c);
    }

    private static String spacingText(CropSpecies c) {
        if (c.rowSpacingCm == null || c.plantSpacingCm == null) {
            return "";
        }
        double perHa = AgroCalc.plantsPerHectare(c.rowSpacingCm, c.plantSpacingCm);
        return line("Typical spacing", String.format(Locale.US,
                I18n.t("%.0f cm between rows, %.0f cm in the row (about %,.0f plants/ha)"), c.rowSpacingCm, c.plantSpacingCm, perHa));
    }

    private static String diseaseText(List<Disease> list, boolean detailed) {
        if (list.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder("• ").append(I18n.t("Recorded diseases and pests:")).append("\n");
        for (Disease d : list) {
            sb.append("   – ").append(d.name).append(" [").append(I18n.t(d.category.toLowerCase(Locale.ROOT))).append("]");
            if (detailed) {
                sb.append(": ").append(d.symptoms == null ? "" : d.symptoms);
                if (d.treatmentReference != null) {
                    sb.append(" ").append(I18n.label("Management reference:")).append(d.treatmentReference);
                }
            }
            sb.append(" (diseases #").append(d.id).append(")\n");
        }
        return sb.toString();
    }

    /** Ranks diseases and pests by how many question words appear in their symptoms. */
    private String symptomSearch(String q) {
        Set<String> words = new HashSet<>();
        for (String w : q.split("[^a-z]+")) {
            if (w.length() > 3) {
                words.add(w);
            }
        }
        Disease best = null;
        int bestScore = 0;
        List<String> ties = new ArrayList<>();
        for (Disease d : db.crops().allDiseases()) {
            String text = ((d.symptoms == null ? "" : d.symptoms) + " " + d.name).toLowerCase(Locale.ROOT);
            int score = 0;
            for (String w : words) {
                if (text.contains(w)) {
                    score++;
                }
            }
            if (score > bestScore) {
                best = d;
                bestScore = score;
                ties.clear();
            } else if (score > 0 && score == bestScore) {
                ties.add(d.name);
            }
        }
        if (best == null) {
            return I18n.t("No disease or pest in the knowledge base matches those symptoms. "
                    + "Record an observation with a photo so it can be reviewed.");
        }
        CropSpecies crop = best.cropSpeciesId == null ? null : db.crops().findCrop(best.cropSpeciesId);
        String closest = crop != null
                ? String.format(Locale.US, I18n.t("Closest match by symptom text (a possibility, not a diagnosis): %s on %s."),
                        best.name, crop.commonName)
                : String.format(Locale.US, I18n.t("Closest match by symptom text (a possibility, not a diagnosis): %s."),
                        best.name);
        StringBuilder sb = new StringBuilder(closest).append("\n")
                .append(line("Cause", best.causalAgent))
                .append(line("Symptoms", best.symptoms))
                .append(line("Favoured by", best.conditions))
                .append(line("Management reference", best.treatmentReference));
        if (!ties.isEmpty()) {
            sb.append(String.format(Locale.US, I18n.t("Equally close: %s."), String.join(", ", ties))).append("\n");
        }
        sb.append(I18n.label("Source:")).append("diseases #").append(best.id);
        return sb.toString();
    }

    private String fieldSummary() {
        List<Field> fields = db.farms().allFields();
        if (fields.isEmpty()) {
            return I18n.t("No fields are recorded yet. Map one under Farm > Fields.");
        }
        StringBuilder sb = new StringBuilder(I18n.t("Your fields:")).append("\n");
        double total = 0;
        for (Field f : fields) {
            total += f.areaM2;
            sb.append("• ").append(f.name).append(": ").append(GeoUtils.formatArea(f.areaM2));
            if (f.accuracyM != null) {
                sb.append(String.format(Locale.US, I18n.t(" (GPS points accurate to about ±%.0f m)"), f.accuracyM));
            }
            sb.append('\n');
        }
        sb.append(I18n.label("Total:")).append(GeoUtils.formatArea(total)).append("\n").append(I18n.t("Source: fields table"));
        return sb.toString();
    }

    private String soilAdvice(CropSpecies crop) {
        SoilSample s = db.soil().latestSample();
        if (s == null) {
            return I18n.t("No soil samples are recorded. Add lab results under Farm > Soil samples.");
        }
        StringBuilder sb = new StringBuilder(s.sampledDate != null
                ? String.format(Locale.US, I18n.t("Latest soil sample %s (%s, %s):"), s.sampleCode, s.source, s.sampledDate)
                : String.format(Locale.US, I18n.t("Latest soil sample %s (%s):"), s.sampleCode, s.source)).append("\n");
        for (String n : SoilService.interpret(s, crop)) {
            sb.append("• ").append(n).append('\n');
        }
        sb.append(I18n.label("Source:")).append("soil_samples #").append(s.id);
        return sb.toString();
    }

    private String explainLastPrediction() {
        List<AiPrediction> recent = db.ai().recentPredictions(1);
        if (recent.isEmpty()) {
            return I18n.t("No AI predictions have been made yet. Use the AR Camera tab to capture an image.");
        }
        AiPrediction p = recent.get(0);
        return String.format(Locale.US, I18n.t(
                "The last prediction was \"%s\" with %.0f%% confidence (prediction #%d, %d ms on the CPU).\n"
                        + "Confidence is the model's own score for that class among the classes it was trained on. "
                        + "It is not the probability that the identification is correct: a model can be confidently wrong, "
                        + "especially on crops, lighting or symptoms that were not in its training data. "
                        + "Treat it as a potential identification and confirm it in the field. Top candidates: %s"),
                p.topLabel, p.confidence * 100, p.id, p.inferenceMs, p.resultsJson);
    }
}
