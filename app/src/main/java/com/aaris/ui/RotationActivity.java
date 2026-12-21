package com.aaris.ui;

import com.aaris.agro.Rotation;
import com.aaris.data.dao.CropPlanRow;
import com.aaris.data.entity.CropSpecies;
import com.aaris.data.entity.Field;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Crop rotation (M03): each field's planting history by plant family, and what to plant next. */
public class RotationActivity extends RecordListActivity<RotationActivity.FieldRotation> {
    static final class FieldRotation {
        String field;
        String history;
        List<String> advice;
    }

    @Override
    protected String moduleCode() {
        return "M03";
    }

    @Override
    protected String screenTitle() {
        return "Crop rotation";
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
    protected List<FieldRotation> load() {
        Map<Long, String> family = new HashMap<>();
        for (CropSpecies c : s.crops.crops()) {
            family.put(c.id, c.family);
        }
        Map<Long, List<CropPlanRow>> byField = new HashMap<>();
        for (CropPlanRow r : s.planning.plans()) {
            byField.computeIfAbsent(r.plan.fieldId, k -> new ArrayList<>()).add(r);
        }
        List<FieldRotation> out = new ArrayList<>();
        for (Field f : s.fields.fields()) {
            List<CropPlanRow> plans = byField.getOrDefault(f.id, new ArrayList<>());
            plans.sort(Comparator.comparing((CropPlanRow r) -> r.plan.plannedDate == null ? "" : r.plan.plannedDate)
                    .thenComparingLong(r -> r.plan.createdAt));
            List<String> families = new ArrayList<>();
            StringBuilder history = new StringBuilder();
            for (CropPlanRow r : plans) {
                String fam = family.get(r.plan.cropSpeciesId);
                families.add(fam);
                history.append(history.length() == 0 ? "" : " → ").append(r.cropName)
                        .append(r.plan.plannedDate == null ? "" : " (" + r.plan.plannedDate + ")");
            }
            FieldRotation fr = new FieldRotation();
            fr.field = f.name;
            fr.history = history.length() == 0 ? "No plantings recorded" : history.toString();
            fr.advice = Rotation.advice(families);
            out.add(fr);
        }
        return out;
    }

    @Override
    protected void onLoaded(List<FieldRotation> items) {
        header.setVisibility(android.view.View.VISIBLE);
        header.setText(items.isEmpty() ? I18n.t("Map a field and add crop plans to it; the rotation advice uses each crop's plant family.")
                : "Rotating plant families breaks pest and disease cycles in the soil, and legumes leave nitrogen for the next crop. "
                + "History comes from your crop plans.");
    }

    @Override
    protected String title(FieldRotation r) {
        return r.field;
    }

    @Override
    protected String subtitle(FieldRotation r) {
        return r.history + "\n" + String.join("\n", r.advice);
    }

    @Override
    protected void onItemClick(FieldRotation r) {
        info(r.field, r.history + "\n\n" + String.join("\n\n", r.advice));
    }
}
