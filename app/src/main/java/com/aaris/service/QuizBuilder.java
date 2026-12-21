package com.aaris.service;

import com.aaris.data.entity.CropSpecies;
import com.aaris.data.entity.Disease;
import com.aaris.ui.I18n;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * Builds multiple-choice quizzes from the knowledge base on the phone (M18). Every question and
 * answer comes from a library record, which is named as the source.
 */
public final class QuizBuilder {
    public static final String CROPS = "Crops";
    public static final String DISEASES = "Diseases and pests";
    public static final String WEEDS = "Weeds";
    public static final String MIXED = "Mixed";
    public static final String[] TOPICS = {CROPS, DISEASES, WEEDS, MIXED};

    public static final class Question {
        public final String text;
        public final List<String> options;
        public final int correct;
        public final String source;

        Question(String text, List<String> options, int correct, String source) {
            this.text = text;
            this.options = options;
            this.correct = correct;
            this.source = source;
        }
    }

    /** One question template: subject label to its answer, and how to phrase the question. */
    private static final class Template {
        final Map<String, String> answers = new LinkedHashMap<>();
        final String format;
        final String sourceTable;

        Template(String format, String sourceTable) {
            this.format = format;
            this.sourceTable = sourceTable;
        }

        void put(String subject, String answer) {
            if (subject != null && answer != null && !answer.trim().isEmpty()) {
                answers.put(subject, answer.trim());
            }
        }

        /** Usable when there are at least four different answers to choose from. */
        boolean usable() {
            return new java.util.HashSet<>(answers.values()).size() >= 4;
        }
    }

    private QuizBuilder() {
    }

    private static String range(Double a, Double b, String unit) {
        return a == null || b == null ? null : String.format(Locale.US, "%s–%s%s", num(a), num(b), unit);
    }

    private static String num(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.US, "%.1f", v);
    }

    /** Words too general to give an answer away, kept visible in descriptions. */
    private static final java.util.Set<String> GENERAL = new java.util.HashSet<>(java.util.Arrays.asList(
            "weed", "weeds", "blight", "spot", "spots", "mildew", "virus", "wilt", "leaf", "leaves", "mosaic",
            "rust", "rot", "plant", "plants", "disease", "pest", "pests", "early", "late", "common", "black",
            "brown", "white", "yellow", "downy", "powdery", "bacterial", "fungal", "root", "stem", "fruit"));

    /**
     * Blanks the answer's own name out of a description, so the question does not give it away:
     * e.g. "wilts before Striga emerges" for the answer "Striga (witchweed)".
     */
    public static String mask(String description, String answer) {
        String out = description;
        for (String word : answer.split("[^\\p{L}]+")) {
            if (word.length() >= 4 && !GENERAL.contains(word.toLowerCase(Locale.ROOT))) {
                out = out.replaceAll("(?iu)\\b" + java.util.regex.Pattern.quote(word) + "\\w*", "___");
            }
        }
        return out;
    }

    public static List<Question> build(List<CropSpecies> crops, List<Disease> diseases, String topic, int count, Random rnd) {
        List<Template> templates = new ArrayList<>();
        boolean all = MIXED.equals(topic);
        if (all || CROPS.equals(topic)) {
            Template ph = new Template("Which soil pH range is listed for %s?", "crop_species");
            Template days = new Template("About how long does %s take to reach maturity?", "crop_species");
            Template family = new Template("Which plant family does %s belong to?", "crop_species");
            Template sci = new Template("What is the scientific name of %s?", "crop_species");
            Template temp = new Template("Which temperature range is listed for %s?", "crop_species");
            for (CropSpecies c : crops) {
                ph.put(c.commonName, range(c.soilPhMin, c.soilPhMax, ""));
                days.put(c.commonName, c.daysToMaturity == null ? null : String.format(Locale.US, I18n.t("%d days"), c.daysToMaturity));
                family.put(c.commonName, c.family);
                sci.put(c.commonName, c.scientificName);
                temp.put(c.commonName, range(c.tempMinC, c.tempMaxC, " °C"));
            }
            Collections.addAll(templates, ph, days, family, sci, temp);
        }
        boolean wantDiseases = all || DISEASES.equals(topic);
        boolean wantWeeds = all || WEEDS.equals(topic);
        Template agent = new Template("What causes, or what is the scientific name of, %s?", "diseases");
        Template symptom = new Template("Which problem matches this description: \"%s\"", "diseases");
        Template kind = new Template("Is %s a disease, pest, disorder or weed?", "diseases");
        for (Disease d : diseases) {
            boolean weed = "WEED".equals(d.category);
            if ((weed && !wantWeeds) || (!weed && !wantDiseases)) {
                continue;
            }
            agent.put(d.name, d.causalAgent);
            if (d.symptoms != null) {
                symptom.put(d.symptoms, d.name);
            }
            kind.put(d.name, I18n.t(d.category.charAt(0) + d.category.substring(1).toLowerCase(Locale.ROOT)));
        }
        Collections.addAll(templates, agent, symptom);
        if (all) {
            templates.add(kind);
        }

        List<Template> usable = new ArrayList<>();
        for (Template t : templates) {
            if (t.usable()) {
                usable.add(t);
            }
        }
        List<Question> out = new ArrayList<>();
        java.util.Set<String> asked = new java.util.HashSet<>();
        int guard = 0;
        while (out.size() < count && !usable.isEmpty() && guard++ < count * 20) {
            Template t = usable.get(rnd.nextInt(usable.size()));
            List<String> subjects = new ArrayList<>(t.answers.keySet());
            String subject = subjects.get(rnd.nextInt(subjects.size()));
            String key = t.format + "|" + subject;
            if (!asked.add(key)) {
                continue;
            }
            String answer = t.answers.get(subject);
            List<String> pool = new ArrayList<>(new java.util.LinkedHashSet<>(t.answers.values()));
            pool.remove(answer);
            Collections.shuffle(pool, rnd);
            List<String> options = new ArrayList<>(pool.subList(0, 3));
            options.add(answer);
            Collections.shuffle(options, rnd);
            String shown = t.format.startsWith("Which problem") ? mask(subject, answer) : subject;
            shown = shown.length() > 160 ? shown.substring(0, 157) + "…" : shown;
            out.add(new Question(String.format(Locale.US, I18n.t(t.format), shown), options, options.indexOf(answer),
                    I18n.label("Source:") + t.sourceTable + " – " + (t.format.startsWith("Which problem") ? answer : subject)));
        }
        return out;
    }
}
