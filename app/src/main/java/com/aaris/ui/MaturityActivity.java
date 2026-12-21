package com.aaris.ui;

import com.aaris.data.dao.CropPlanRow;
import com.aaris.data.entity.CropSpecies;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Maturity analysis (M10): how far each planted crop is towards harvest, from its planting date
 * and the crop's days to maturity, and when it should be ready.
 */
public class MaturityActivity extends RecordListActivity<MaturityActivity.Item> {
    static final class Item {
        String title;
        String detail;
        long daysLeft;
    }

    @Override
    protected String moduleCode() {
        return "M10";
    }

    @Override
    protected String screenTitle() {
        return "Maturity analysis";
    }

    @Override
    protected boolean canAdd() {
        return false;
    }

    @Override
    protected boolean canDelete() {
        return false;
    }

    @Override
    protected List<Item> load() {
        Map<Long, Integer> days = new HashMap<>();
        for (CropSpecies c : s.crops.crops()) {
            if (c.daysToMaturity != null) {
                days.put(c.id, c.daysToMaturity);
            }
        }
        LocalDate today = LocalDate.now();
        List<Item> out = new ArrayList<>();
        for (CropPlanRow r : s.planning.plans()) {
            Item it = new Item();
            it.title = r.cropName + " · " + r.fieldName;
            Integer dtm = days.get(r.plan.cropSpeciesId);
            LocalDate planted = null;
            try {
                planted = r.plan.plannedDate == null ? null : LocalDate.parse(r.plan.plannedDate);
            } catch (RuntimeException ignored) {
                // Not a date: shown as unknown below.
            }
            if (planted == null) {
                it.detail = "No planting date in the crop plan: edit the plan to add one.";
                it.daysLeft = Long.MAX_VALUE;
            } else if (dtm == null) {
                it.detail = String.format(Locale.US, I18n.t("Planted %s. The crop library has no days to maturity for this crop."), planted);
                it.daysLeft = Long.MAX_VALUE - 1;
            } else {
                long age = ChronoUnit.DAYS.between(planted, today);
                LocalDate ready = planted.plusDays(dtm);
                it.daysLeft = ChronoUnit.DAYS.between(today, ready);
                if (age < 0) {
                    it.detail = String.format(Locale.US, I18n.t("Planting due %s · ready about %s"), planted, ready);
                } else {
                    long pct = Math.min(100, Math.round(age * 100.0 / dtm));
                    String state = it.daysLeft > 14 ? "growing" : it.daysLeft >= 0 ? "harvest soon" : "past maturity: harvest now";
                    it.detail = String.format(Locale.US, I18n.t("%d %% · day %d of %d · ready about %s"), pct, age, dtm, ready)
                            + " · " + I18n.t(state);
                }
            }
            out.add(it);
        }
        out.sort((a, b) -> Long.compare(a.daysLeft, b.daysLeft));
        return out;
    }

    @Override
    protected void onLoaded(List<Item> items) {
        header.setVisibility(android.view.View.VISIBLE);
        header.setText(items.isEmpty() ? I18n.t("Add crop plans with a planting date to follow them to harvest.")
                : "Soonest first. Days to maturity come from the crop library; weather and variety shift the real date, so check "
                + "the crop in the field.");
    }

    @Override
    protected String title(Item i) {
        return (i.daysLeft < 0 ? "⚠ " : "") + i.title;
    }

    @Override
    protected String subtitle(Item i) {
        return i.detail;
    }

    @Override
    protected void onItemClick(Item i) {
    }
}
