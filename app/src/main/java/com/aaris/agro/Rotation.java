package com.aaris.agro;

import com.aaris.ui.I18n;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Crop rotation advice for one field from the plant families grown there, oldest first. Rotating
 * families breaks the cycle of soil-borne pests and diseases that attack one family, and legumes
 * leave nitrogen for the next crop.
 */
public final class Rotation {
    private Rotation() {
    }

    /** Years a family should stay off the field before it returns. */
    public static int breakYears(String family) {
        switch (norm(family)) {
            case "solanaceae":
            case "brassicaceae":
                return 3;
            case "cucurbitaceae":
            case "amaryllidaceae":
                return 2;
            default:
                return 1;
        }
    }

    private static String norm(String family) {
        return family == null ? "" : family.trim().toLowerCase(Locale.ROOT);
    }

    private static String display(String family) {
        return family == null || family.trim().isEmpty() ? I18n.t("unknown family") : family.trim();
    }

    /** Families that should not be planted next: those grown in the last plantings within their break period. */
    public static Set<String> avoid(List<String> familiesOldestFirst) {
        Set<String> out = new LinkedHashSet<>();
        int n = familiesOldestFirst.size();
        for (int i = n - 1; i >= Math.max(0, n - 3); i--) {
            String f = familiesOldestFirst.get(i);
            int stepsBack = n - 1 - i;
            if (f != null && !norm(f).isEmpty() && stepsBack < breakYears(f)) {
                out.add(f.trim());
            }
        }
        return out;
    }

    /** Advice lines: a warning if a family repeats, what to plant next, and what to avoid. */
    public static List<String> advice(List<String> familiesOldestFirst) {
        List<String> out = new ArrayList<>();
        if (familiesOldestFirst.isEmpty()) {
            out.add(I18n.t("No crops planned on this field yet: any crop can go here."));
            return out;
        }
        int n = familiesOldestFirst.size();
        String last = familiesOldestFirst.get(n - 1);
        if (n >= 2 && !norm(last).isEmpty() && norm(last).equals(norm(familiesOldestFirst.get(n - 2)))) {
            out.add(String.format(Locale.US, I18n.t("Warning: %s grown twice in a row. Pests and diseases of this family build up in the soil."),
                    display(last)));
        }
        switch (norm(last)) {
            case "fabaceae":
                out.add(I18n.t("Next: a heavy feeder such as maize, sorghum or a brassica, to use the nitrogen the legume left."));
                break;
            case "poaceae":
                out.add(I18n.t("Next: a legume (beans, groundnut, soybean) to restore nitrogen and break cereal pests."));
                break;
            case "solanaceae":
                out.add(I18n.t("Next: a legume or a cereal. Keep tomato, potato, pepper and eggplant off this field for 3 years "
                        + "(bacterial wilt, nematodes, late blight)."));
                break;
            case "brassicaceae":
                out.add(I18n.t("Next: a legume or a cereal. Keep cabbages and other brassicas off for 3 years (clubroot, diamondback moth)."));
                break;
            case "cucurbitaceae":
                out.add(I18n.t("Next: a legume or a cereal; wait 2 years before melons, squash or cucumber return (wilts, nematodes)."));
                break;
            case "amaryllidaceae":
                out.add(I18n.t("Next: a legume or a leafy crop; wait 2 years before onions or garlic return (white rot, thrips)."));
                break;
            default:
                out.add(I18n.t("Next: a crop from a different family, ideally a legume."));
        }
        Set<String> avoid = avoid(familiesOldestFirst);
        if (!avoid.isEmpty()) {
            out.add(String.format(Locale.US, I18n.t("Avoid next: %s."), String.join(", ", avoid)));
        }
        return out;
    }
}
