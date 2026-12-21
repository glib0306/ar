package com.aaris.ui;

import androidx.appcompat.app.AlertDialog;

import com.aaris.core.Result;
import com.aaris.data.entity.CropSpecies;
import com.aaris.data.entity.Disease;

import java.util.ArrayList;
import java.util.List;

/** Disease, pest and disorder reference records (M02, M15). */
public class DiseasesActivity extends RecordListActivity<Disease> {
    private static final String[] CATEGORIES = {"DISEASE", "PEST", "DISORDER", "WEED"};
    private List<CropSpecies> crops = new ArrayList<>();

    @Override
    protected String moduleCode() {
        return "M02";
    }

    @Override
    protected String screenTitle() {
        return "Diseases and pests";
    }

    @Override
    protected void prepare() {
        crops = s.crops.crops();
    }

    @Override
    protected List<Disease> load() {
        return s.crops.diseases();
    }

    private String cropName(Long id) {
        for (CropSpecies c : crops) {
            if (id != null && c.id == id) {
                return c.commonName;
            }
        }
        return "Several crops";
    }

    @Override
    protected String title(Disease d) {
        return d.name;
    }

    @Override
    protected String subtitle(Disease d) {
        return d.category.toLowerCase(java.util.Locale.ROOT) + " · " + cropName(d.cropSpeciesId)
                + (d.causalAgent != null ? " · " + d.causalAgent : "");
    }

    @Override
    protected void onItemClick(Disease d) {
        String msg = subtitle(d) + "\n\n" + I18n.label("Symptoms:") + nz(d.symptoms) + "\n\n" + I18n.label("Favoured by:") + nz(d.conditions)
                + "\n\n" + I18n.label("Management reference:") + nz(d.treatmentReference)
                + "\n\n" + I18n.t("Reference information only. Follow local regulations and product labels.");
        AlertDialog.Builder b = new AppDialog(this).setTitle(d.name).setMessage(msg).setPositiveButton("Close", null);
        if (canEdit()) {
            b.setNeutralButton("Edit", (x, w) -> openForm(d));
        }
        b.show();
    }

    private static String nz(String s) {
        return s == null ? "–" : s;
    }

    @Override
    protected Form buildForm(Disease d) {
        Choices cc = Choices.of(crops, c -> c.commonName, c -> c.id, "Several crops / not specific");
        Form f = new Form(this)
                .text("name", "Name", true)
                .choice("category", "Category", CATEGORIES)
                .choice("crop", "Crop", cc.labels, cc.values)
                .text("agent", "Cause / organism", false)
                .multiline("symptoms", "Symptoms")
                .multiline("conditions", "Favourable conditions")
                .multiline("treatment", "Management reference");
        if (d != null) {
            f.set("name", d.name).set("category", d.category)
                    .set("crop", d.cropSpeciesId == null ? "" : String.valueOf(d.cropSpeciesId))
                    .set("agent", d.causalAgent).set("symptoms", d.symptoms)
                    .set("conditions", d.conditions).set("treatment", d.treatmentReference);
        }
        return f;
    }

    @Override
    protected Result<?> save(Form f, Disease existing) {
        Disease d = existing == null ? new Disease() : existing;
        d.name = f.str("name");
        d.category = f.str("category");
        d.cropSpeciesId = Choices.id(f.str("crop"));
        d.causalAgent = f.str("agent");
        d.symptoms = f.str("symptoms");
        d.conditions = f.str("conditions");
        d.treatmentReference = f.str("treatment");
        return s.crops.saveDisease(d);
    }

    @Override
    protected Result<?> delete(Disease d) {
        return s.crops.deleteDisease(d);
    }
}
