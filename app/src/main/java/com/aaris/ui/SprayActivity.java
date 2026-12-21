package com.aaris.ui;

import com.aaris.core.Result;
import com.aaris.data.entity.Field;
import com.aaris.data.entity.SprayRecord;
import com.aaris.service.FarmLogService;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Spray records (M02 Spray Schedule, M16 herbicides, M17 chemical control). Shows when each crop
 * may be harvested again (PHI) and when people may re-enter (REI).
 */
public class SprayActivity extends RecordListActivity<SprayRecord> {
    private List<Field> fields = new ArrayList<>();
    private final Map<Long, String> fieldNames = new HashMap<>();

    @Override
    protected String moduleCode() {
        return "M02";
    }

    @Override
    protected String screenTitle() {
        return "Spray records";
    }

    @Override
    protected void prepare() {
        fields = s.fields.fields();
        for (Field f : fields) {
            fieldNames.put(f.id, f.name);
        }
    }

    @Override
    protected List<SprayRecord> load() {
        return s.logs.sprays();
    }

    @Override
    protected void onLoaded(List<SprayRecord> items) {
        LocalDate today = LocalDate.now();
        List<String> blocked = new ArrayList<>();
        for (SprayRecord r : items) {
            LocalDate safe = FarmLogService.safeHarvestDate(r);
            if (safe != null && safe.isAfter(today)) {
                String where = r.fieldId != null ? fieldNames.getOrDefault(r.fieldId, I18n.t("field"))
                        : r.crop != null ? r.crop : r.product;
                blocked.add(String.format(Locale.US, I18n.t("%s until %s"), where, safe));
            }
        }
        header.setVisibility(android.view.View.VISIBLE);
        header.setText(items.isEmpty() ? "Record every spray with the label's PHI and REI. The list then shows when "
                + "each crop may be harvested again."
                : blocked.isEmpty() ? I18n.t("No harvest restrictions today.") : I18n.label("Do not harvest:") + String.join("; ", blocked));
    }

    @Override
    protected String title(SprayRecord r) {
        LocalDate safe = FarmLogService.safeHarvestDate(r);
        boolean waiting = safe != null && safe.isAfter(LocalDate.now());
        return (waiting ? "⚠ " : "") + r.sprayDate + " · " + r.product + " · " + I18n.t(r.kind.replace('_', ' ').toLowerCase(Locale.ROOT));
    }

    @Override
    protected String subtitle(SprayRecord r) {
        List<String> p = new ArrayList<>();
        if (r.fieldId != null) {
            p.add(fieldNames.getOrDefault(r.fieldId, I18n.t("field")));
        }
        if (r.crop != null) {
            p.add(r.crop);
        }
        if (r.target != null) {
            p.add(String.format(Locale.US, I18n.t("against %s"), r.target));
        }
        if (r.rate != null) {
            p.add(Ui.num(r.rate) + " " + (r.rateUnit == null ? "" : r.rateUnit) + "/ha");
        }
        LocalDate safe = FarmLogService.safeHarvestDate(r);
        if (safe != null) {
            p.add(String.format(Locale.US, I18n.t("harvest from %s"), safe));
        }
        if (r.reiHours != null) {
            p.add(String.format(Locale.US, I18n.t("re-entry after %d h"), r.reiHours));
        }
        if (r.notes != null) {
            p.add(r.notes);
        }
        return String.join(" · ", p);
    }

    @Override
    protected Form buildForm(SprayRecord r) {
        Choices fc = Choices.of(fields, f -> f.name, f -> f.id, "No field");
        Form f = new Form(this)
                .date("date", "Spray date", true)
                .text("product", "Product (trade name and active ingredient)", true)
                .choice("kind", "Type", FarmLogService.SPRAY_KINDS.toArray(new String[0]))
                .choice("field", "Field", fc.labels, fc.values)
                .text("crop", "Crop", false)
                .text("target", "Target pest, disease or weed", false)
                .decimal("rate", "Rate per hectare", false)
                .choice("unit", "Rate unit", new String[]{"L", "mL", "kg", "g"})
                .decimal("water", "Water (L/ha)", false)
                .integer("phi", "Pre-harvest interval from the label (days)", false)
                .integer("rei", "Re-entry interval from the label (hours)", false)
                .text("operator", "Applied by", false)
                .multiline("notes", "Notes (weather, nozzle, result)");
        if (r != null) {
            f.set("date", r.sprayDate).set("product", r.product).set("kind", r.kind)
                    .set("field", r.fieldId == null ? "" : String.valueOf(r.fieldId)).set("crop", r.crop).set("target", r.target)
                    .set("rate", r.rate).set("unit", r.rateUnit).set("water", r.waterLPerHa).set("phi", r.phiDays)
                    .set("rei", r.reiHours).set("operator", r.operator).set("notes", r.notes);
        } else {
            f.set("date", Ui.today());
        }
        return f;
    }

    @Override
    protected Result<?> save(Form f, SprayRecord existing) {
        SprayRecord r = existing == null ? new SprayRecord() : existing;
        r.sprayDate = f.str("date");
        r.product = f.str("product");
        r.kind = f.str("kind");
        r.fieldId = Choices.id(f.str("field"));
        r.crop = f.str("crop");
        r.target = f.str("target");
        r.rate = f.dbl("rate");
        r.rateUnit = r.rate == null ? null : f.str("unit");
        r.waterLPerHa = f.dbl("water");
        r.phiDays = f.integer("phi");
        r.reiHours = f.integer("rei");
        r.operator = f.str("operator");
        r.notes = f.str("notes");
        return s.logs.save(r);
    }

    @Override
    protected Result<?> delete(SprayRecord r) {
        return s.logs.delete(r);
    }
}
