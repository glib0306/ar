package com.aaris.ui;

import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.aaris.agro.AgroCalc;
import com.aaris.core.Result;
import com.aaris.data.entity.CropPlan;
import com.aaris.data.entity.CropSpecies;
import com.aaris.data.entity.Field;
import com.aaris.gis.GeoUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Calculates planting layouts, compares alternatives and saves the chosen plan (M03). */
public class CropPlannerActivity extends BaseActivity {
    private Form form;
    private TextView result;
    private TextView comparison;
    private List<CropSpecies> crops = new ArrayList<>();
    private final List<String> compared = new ArrayList<>();
    private CropPlan last;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (redirected) {
            return;
        }
        setTitle("New crop plan");
        call(() -> {
            List<Field> fields = s.fields.fields();
            if (fields.isEmpty()) {
                return Result.fail("Map a field first (Farm > Fields and maps).");
            }
            crops = s.crops.crops();
            return Result.ok(fields);
        }, this::build);
    }

    private void build(List<Field> fields) {
        Choices fc = Choices.of(fields, f -> f.name + " (" + GeoUtils.formatArea(f.areaM2) + ")", f -> f.id, null);
        Choices cc = Choices.of(crops, c -> c.commonName, c -> c.id, null);
        form = new Form(this)
                .choice("field", "Field", fc.labels, fc.values)
                .choice("crop", "Crop", cc.labels, cc.values)
                .decimal("row", "Row spacing (cm)", true)
                .decimal("plant", "Plant spacing in the row (cm)", true)
                .decimal("area", "Planted area m² (blank = whole field)", false)
                .text("season", "Season", false)
                .date("date", "Planned planting date", false)
                .multiline("notes", "Notes");
        form.onChoice("crop", id -> {
            for (CropSpecies c : crops) {
                if (String.valueOf(c.id).equals(id)) {
                    form.set("row", c.rowSpacingCm).set("plant", c.plantSpacingCm);
                }
            }
        });
        ScrollView sv = new ScrollView(this);
        LinearLayout root = Ui.column(this, 8);
        sv.addView(root);
        root.addView(form.container());
        result = Ui.text(this, "", com.google.android.material.R.attr.textAppearanceBodyLarge);
        result.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), 0);
        root.addView(result);
        LinearLayout pad = Ui.column(this, 16);
        pad.addView(Ui.button(this, "Calculate", v -> calculate(false)));
        pad.addView(Ui.tonalButton(this, "Add to comparison", v -> calculate(true)));
        comparison = Ui.body(this, "");
        pad.addView(comparison);
        pad.addView(Ui.button(this, "Save plan", v -> save()));
        root.addView(pad);
        setContentView(sv);
    }

    private void calculate(boolean addToComparison) {
        String err = form.validate();
        if (err != null) {
            toast(err);
            return;
        }
        long fieldId = Long.parseLong(form.str("field"));
        long cropId = Long.parseLong(form.str("crop"));
        double row = form.dbl("row");
        double plant = form.dbl("plant");
        Double area = form.dbl("area");
        call(() -> s.planning.calculate(fieldId, cropId, row, plant, area), plan -> {
            last = plan;
            String crop = "";
            for (CropSpecies c : crops) {
                if (c.id == cropId) {
                    crop = c.commonName;
                }
            }
            String text = String.format(Locale.US, I18n.t("%s: %,.0f plants/ha → %,d plants on %s, about %d rows."),
                    crop, AgroCalc.plantsPerHectare(row, plant), plan.plantCount, GeoUtils.formatArea(plan.plantedAreaM2), plan.rowCount);
            result.setText(text);
            if (addToComparison) {
                compared.add(String.format(Locale.US, I18n.t("• %.0f × %.0f cm: %,d plants"), row, plant, plan.plantCount));
                comparison.setText(I18n.t("Compared configurations:") + "\n" + String.join("\n", compared));
            }
        });
    }

    private void save() {
        String err = form.validate();
        if (err != null) {
            toast(err);
            return;
        }
        long fieldId = Long.parseLong(form.str("field"));
        long cropId = Long.parseLong(form.str("crop"));
        double row = form.dbl("row");
        double plant = form.dbl("plant");
        Double area = form.dbl("area");
        String season = form.str("season");
        String date = form.str("date");
        String notes = form.str("notes");
        call(() -> {
            Result<CropPlan> calc = s.planning.calculate(fieldId, cropId, row, plant, area);
            if (!calc.isOk()) {
                return calc;
            }
            calc.data.season = season;
            calc.data.plannedDate = date;
            calc.data.notes = notes;
            return s.planning.save(calc.data);
        }, p -> {
            toast("Plan saved.");
            finish();
        });
    }
}
