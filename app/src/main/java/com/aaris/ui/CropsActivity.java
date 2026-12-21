package com.aaris.ui;

import androidx.appcompat.app.AlertDialog;

import com.aaris.core.Result;
import com.aaris.data.entity.CropSpecies;
import com.aaris.data.entity.Disease;

import java.util.List;
import java.util.Locale;

/** Crop knowledge base (M01). */
public class CropsActivity extends RecordListActivity<CropSpecies> {
    @Override
    protected String moduleCode() {
        return "M01";
    }

    @Override
    protected String screenTitle() {
        return "Crop knowledge base";
    }

    @Override
    protected List<CropSpecies> load() {
        return s.crops.crops();
    }

    @Override
    protected String title(CropSpecies c) {
        return c.commonName;
    }

    @Override
    protected String subtitle(CropSpecies c) {
        return (c.scientificName == null ? "" : c.scientificName) + (c.family == null ? "" : " · " + c.family);
    }

    @Override
    protected void onItemClick(CropSpecies c) {
        call(() -> Result.ok(s.crops.diseasesForCrop(c.id)), diseases -> {
            StringBuilder sb = new StringBuilder();
            sb.append(subtitle(c)).append("\n\n");
            line(sb, "Optimal temperature", range(c.tempMinC, c.tempMaxC, " °C"));
            line(sb, "Soil pH", range(c.soilPhMin, c.soilPhMax, ""));
            line(sb, "Seasonal water", c.waterMmSeason == null ? null : String.format(Locale.US, I18n.t("about %.0f mm"), c.waterMmSeason));
            line(sb, "Spacing", c.rowSpacingCm == null ? null : String.format(Locale.US, I18n.t("%.0f cm rows × %.0f cm"), c.rowSpacingCm, c.plantSpacingCm));
            line(sb, "Days to maturity", c.daysToMaturity == null ? null : String.valueOf(c.daysToMaturity));
            line(sb, "Growth stages", c.growthStages);
            line(sb, "Soil", c.soilNotes);
            line(sb, "Nutrients", c.nutrientNotes);
            line(sb, "Notes", c.notes);
            if (!diseases.isEmpty()) {
                sb.append("\nDiseases and pests:\n");
                for (Disease d : diseases) {
                    sb.append("• ").append(d.name).append('\n');
                }
            }
            AlertDialog.Builder b = new AppDialog(this).setTitle(c.commonName).setMessage(sb)
                    .setPositiveButton("Close", null);
            if (canEdit()) {
                b.setNeutralButton("Edit", (d, w) -> openForm(c));
            }
            b.show();
        });
    }

    private static void line(StringBuilder sb, String label, String value) {
        if (value != null && !value.isEmpty()) {
            sb.append(label).append(": ").append(value).append('\n');
        }
    }

    private static String range(Double a, Double b, String unit) {
        return a == null || b == null ? null : String.format(Locale.US, "%.1f–%.1f%s", a, b, unit);
    }

    @Override
    protected Form buildForm(CropSpecies c) {
        Form f = new Form(this)
                .text("common", "Common name", true)
                .text("sci", "Scientific name", false)
                .text("family", "Plant family", false)
                .signedDecimal("tmin", "Optimal temperature min (°C)", false)
                .signedDecimal("tmax", "Optimal temperature max (°C)", false)
                .decimal("water", "Seasonal water need (mm)", false)
                .decimal("phmin", "Soil pH min", false)
                .decimal("phmax", "Soil pH max", false)
                .decimal("row", "Row spacing (cm)", false)
                .decimal("plant", "Plant spacing (cm)", false)
                .integer("days", "Days to maturity", false)
                .multiline("stages", "Growth stages")
                .multiline("soil", "Soil requirements")
                .multiline("nutrients", "Nutrient requirements")
                .multiline("notes", "Notes");
        if (c != null) {
            f.set("common", c.commonName).set("sci", c.scientificName).set("family", c.family)
                    .set("tmin", c.tempMinC).set("tmax", c.tempMaxC).set("water", c.waterMmSeason)
                    .set("phmin", c.soilPhMin).set("phmax", c.soilPhMax).set("row", c.rowSpacingCm)
                    .set("plant", c.plantSpacingCm).set("days", c.daysToMaturity).set("stages", c.growthStages)
                    .set("soil", c.soilNotes).set("nutrients", c.nutrientNotes).set("notes", c.notes);
        }
        return f;
    }

    @Override
    protected Result<?> save(Form f, CropSpecies existing) {
        CropSpecies c = existing == null ? new CropSpecies() : existing;
        c.commonName = f.str("common");
        c.scientificName = f.str("sci");
        c.family = f.str("family");
        c.tempMinC = f.dbl("tmin");
        c.tempMaxC = f.dbl("tmax");
        c.waterMmSeason = f.dbl("water");
        c.soilPhMin = f.dbl("phmin");
        c.soilPhMax = f.dbl("phmax");
        c.rowSpacingCm = f.dbl("row");
        c.plantSpacingCm = f.dbl("plant");
        c.daysToMaturity = f.integer("days");
        c.growthStages = f.str("stages");
        c.soilNotes = f.str("soil");
        c.nutrientNotes = f.str("nutrients");
        c.notes = f.str("notes");
        return s.crops.saveCrop(c);
    }

    @Override
    protected Result<?> delete(CropSpecies c) {
        return s.crops.deleteCrop(c);
    }
}
