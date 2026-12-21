package com.aaris.ui;

import androidx.appcompat.app.AlertDialog;

import com.aaris.core.Result;
import com.aaris.data.entity.CropSpecies;
import com.aaris.data.entity.Field;
import com.aaris.data.entity.SoilSample;
import com.aaris.service.SoilService;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Soil samples, keeping lab results apart from meter readings and image estimates (M08). */
public class SoilActivity extends RecordListActivity<SoilSample> {
    private static final String[] SOURCES = {"LAB", "FIELD_METER", "IMAGE_ESTIMATE"};
    private static final String[] SOURCE_LABELS = {"Laboratory result", "Field meter / sensor", "Image-based estimate"};
    private static final String[] TEXTURES = {"", "Sand", "Loamy sand", "Sandy loam", "Loam", "Silt loam", "Silt",
            "Sandy clay loam", "Clay loam", "Silty clay loam", "Sandy clay", "Silty clay", "Clay"};
    private List<Field> fields = new ArrayList<>();
    private List<CropSpecies> crops = new ArrayList<>();

    @Override
    protected String moduleCode() {
        return "M08";
    }

    @Override
    protected String screenTitle() {
        return "Soil samples";
    }

    @Override
    protected void prepare() {
        fields = s.fields.fields();
        crops = s.crops.crops();
    }

    @Override
    protected List<SoilSample> load() {
        return s.soil.samples();
    }

    @Override
    protected String title(SoilSample x) {
        return x.sampleCode + " · " + I18n.t(x.source.equals("LAB") ? "lab" : x.source.equals("FIELD_METER") ? "field meter" : "estimate");
    }

    @Override
    protected String subtitle(SoilSample x) {
        return String.format(Locale.US, I18n.t("pH %s · EC %s dS/m · OM %s%% · N-P-K %s/%s/%s ppm"), Ui.num(x.ph), Ui.num(x.ecDsM),
                Ui.num(x.organicMatterPct), Ui.num(x.nitrogenPpm), Ui.num(x.phosphorusPpm), Ui.num(x.potassiumPpm))
                + (x.sampledDate != null ? " · " + x.sampledDate : "");
    }

    @Override
    protected void onItemClick(SoilSample x) {
        String[] cropNames = new String[crops.size() + 1];
        cropNames[0] = "General rules only";
        for (int i = 0; i < crops.size(); i++) {
            cropNames[i + 1] = String.format(Locale.US, I18n.t("Compare with %s"), crops.get(i).commonName);
        }
        new AppDialog(this).setTitle(x.sampleCode).setItems(cropNames, (d, which) -> {
            CropSpecies crop = which == 0 ? null : crops.get(which - 1);
            StringBuilder sb = new StringBuilder(subtitle(x)).append("\n" + I18n.label("Texture:")).append(x.texture == null ? "–" : x.texture)
                    .append(" · ").append(String.format(Locale.US, I18n.t("moisture %s%%"), Ui.num(x.moisturePct))).append("\n\n");
            for (String n : SoilService.interpret(x, crop)) {
                sb.append("• ").append(n).append('\n');
            }
            sb.append("\n" + I18n.t("Rule-of-thumb interpretation; confirm fertiliser and lime rates with a lab recommendation."));
            AlertDialog.Builder b = new AppDialog(this).setTitle(x.sampleCode).setMessage(sb).setPositiveButton("Close", null);
            if (canEdit()) {
                b.setNeutralButton("Edit", (dd, w) -> openForm(x));
            }
            b.show();
        }).show();
    }

    @Override
    protected Form buildForm(SoilSample x) {
        Choices fc = Choices.of(fields, f -> f.name, f -> f.id, "No field");
        Form f = new Form(this)
                .text("code", "Sample code", true)
                .choice("source", "Source", SOURCE_LABELS, SOURCES)
                .choice("field", "Field", fc.labels, fc.values)
                .date("date", "Sample date", false)
                .decimal("depth", "Depth (cm)", false)
                .decimal("ph", "pH", false)
                .decimal("ec", "Electrical conductivity (dS/m)", false)
                .decimal("om", "Organic matter (%)", false)
                .decimal("n", "Nitrogen (ppm)", false)
                .decimal("p", "Phosphorus (ppm)", false)
                .decimal("k", "Potassium (ppm)", false)
                .choice("texture", "Texture", TEXTURES)
                .decimal("moisture", "Moisture (%)", false)
                .signedDecimal("lat", "Latitude", false)
                .signedDecimal("lon", "Longitude", false)
                .multiline("notes", "Notes / lab name");
        if (x != null) {
            f.set("code", x.sampleCode).set("source", x.source).set("field", x.fieldId == null ? "" : String.valueOf(x.fieldId))
                    .set("date", x.sampledDate).set("depth", x.depthCm).set("ph", x.ph).set("ec", x.ecDsM)
                    .set("om", x.organicMatterPct).set("n", x.nitrogenPpm).set("p", x.phosphorusPpm).set("k", x.potassiumPpm)
                    .set("texture", x.texture == null ? "" : x.texture).set("moisture", x.moisturePct)
                    .set("lat", x.latitude).set("lon", x.longitude).set("notes", x.notes);
        } else {
            f.set("date", Ui.today());
        }
        return f;
    }

    @Override
    protected Result<?> save(Form f, SoilSample existing) {
        SoilSample x = existing == null ? new SoilSample() : existing;
        x.sampleCode = f.str("code");
        x.source = f.str("source");
        x.fieldId = Choices.id(f.str("field"));
        x.sampledDate = f.str("date");
        x.depthCm = f.dbl("depth");
        x.ph = f.dbl("ph");
        x.ecDsM = f.dbl("ec");
        x.organicMatterPct = f.dbl("om");
        x.nitrogenPpm = f.dbl("n");
        x.phosphorusPpm = f.dbl("p");
        x.potassiumPpm = f.dbl("k");
        String t = f.str("texture");
        x.texture = t == null || t.isEmpty() ? null : t;
        x.moisturePct = f.dbl("moisture");
        x.latitude = f.dbl("lat");
        x.longitude = f.dbl("lon");
        if ((x.latitude == null) != (x.longitude == null)
                || (x.latitude != null && !com.aaris.gis.GeoUtils.isValidLatLon(x.latitude, x.longitude))) {
            return Result.fail("Enter both latitude and longitude, within valid ranges.");
        }
        x.notes = f.str("notes");
        return s.soil.save(x);
    }

    @Override
    protected Result<?> delete(SoilSample x) {
        return s.soil.delete(x);
    }
}
