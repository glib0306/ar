package com.aaris.ui;

import com.aaris.agro.ModuleCalc;
import com.aaris.core.Result;
import com.aaris.data.entity.CropSpecies;
import com.aaris.data.entity.Field;
import com.aaris.data.entity.HarvestRecord;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Harvest records with quantity, grade and yield per hectare (M10). */
public class HarvestActivity extends RecordListActivity<HarvestRecord> {
    private static final String[] GRADES = {"", "A", "B", "C", "Reject"};
    private List<Field> fields = new ArrayList<>();
    private List<CropSpecies> crops = new ArrayList<>();
    private final Map<Long, String> cropNames = new HashMap<>();
    private final Map<Long, String> fieldNames = new HashMap<>();

    @Override
    protected String moduleCode() {
        return "M10";
    }

    @Override
    protected String screenTitle() {
        return "Harvest records";
    }

    @Override
    protected void prepare() {
        fields = s.fields.fields();
        crops = s.crops.crops();
        for (CropSpecies c : crops) {
            cropNames.put(c.id, c.commonName);
        }
        for (Field f : fields) {
            fieldNames.put(f.id, f.name);
        }
    }

    @Override
    protected List<HarvestRecord> load() {
        return s.ops.harvests();
    }

    @Override
    protected void onLoaded(List<HarvestRecord> items) {
        Map<String, Double> perCrop = new LinkedHashMap<>();
        for (HarvestRecord h : items) {
            String c = h.cropSpeciesId == null ? I18n.t("Other") : cropNames.getOrDefault(h.cropSpeciesId, I18n.t("Other"));
            perCrop.put(c, perCrop.getOrDefault(c, 0.0) + h.quantityKg);
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Double> e : perCrop.entrySet()) {
            sb.append(sb.length() == 0 ? I18n.label("Totals:") : " · ").append(e.getKey()).append(' ')
                    .append(String.format(Locale.US, "%,.0f kg", e.getValue()));
        }
        header.setVisibility(android.view.View.VISIBLE);
        header.setText(items.isEmpty() ? I18n.t("Record each harvest. Enter the harvested area to get yield per hectare.") : sb);
    }

    @Override
    protected String title(HarvestRecord h) {
        String crop = h.cropSpeciesId == null ? I18n.t("Harvest") : cropNames.getOrDefault(h.cropSpeciesId, I18n.t("Harvest"));
        return h.harvestDate + " · " + crop + (h.grade == null ? "" : " · " + String.format(Locale.US, I18n.t("grade %s"), h.grade));
    }

    @Override
    protected String subtitle(HarvestRecord h) {
        String field = h.fieldId == null ? "" : " · " + fieldNames.getOrDefault(h.fieldId, I18n.t("field"));
        String yield = h.areaM2 == null ? "" : String.format(Locale.US, " · %.2f t/ha", ModuleCalc.yieldTPerHa(h.quantityKg, h.areaM2));
        return String.format(Locale.US, "%,.1f kg", h.quantityKg) + yield + field + (h.notes == null ? "" : " · " + h.notes);
    }

    @Override
    protected Form buildForm(HarvestRecord h) {
        Choices fc = Choices.of(fields, f -> f.name, f -> f.id, "No field");
        Choices cc = Choices.of(crops, c -> c.commonName, c -> c.id, "Other crop");
        Form f = new Form(this)
                .date("date", "Harvest date", true)
                .choice("crop", "Crop", cc.labels, cc.values)
                .choice("field", "Field", fc.labels, fc.values)
                .decimal("kg", "Quantity (kg)", true)
                .decimal("area", "Harvested area (m²)", false)
                .choice("grade", "Grade", GRADES)
                .multiline("notes", "Notes (buyer, price, storage)");
        f.onChoice("field", v -> {
            Long id = Choices.id(v);
            for (Field fl : fields) {
                if (id != null && fl.id == id && f.str("area") == null && fl.areaM2 > 0) {
                    f.set("area", Math.round(fl.areaM2));
                }
            }
        });
        if (h != null) {
            f.set("date", h.harvestDate).set("crop", h.cropSpeciesId == null ? "" : String.valueOf(h.cropSpeciesId))
                    .set("field", h.fieldId == null ? "" : String.valueOf(h.fieldId)).set("kg", h.quantityKg)
                    .set("area", h.areaM2).set("grade", h.grade == null ? "" : h.grade).set("notes", h.notes);
        } else {
            f.set("date", Ui.today());
        }
        return f;
    }

    @Override
    protected Result<?> save(Form f, HarvestRecord existing) {
        HarvestRecord h = existing == null ? new HarvestRecord() : existing;
        h.harvestDate = f.str("date");
        h.cropSpeciesId = Choices.id(f.str("crop"));
        h.fieldId = Choices.id(f.str("field"));
        h.quantityKg = f.dbl("kg", 0);
        h.areaM2 = f.dbl("area");
        String g = f.str("grade");
        h.grade = g == null || g.isEmpty() ? null : g;
        h.notes = f.str("notes");
        return s.ops.save(h);
    }

    @Override
    protected Result<?> delete(HarvestRecord h) {
        return s.ops.delete(h);
    }
}
