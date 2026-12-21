package com.aaris.ui;

import androidx.appcompat.app.AlertDialog;

import com.aaris.agro.ModuleCalc;
import com.aaris.core.Result;
import com.aaris.data.entity.CropSpecies;
import com.aaris.data.entity.GreenhouseDesign;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Greenhouse designs: floor area, air volume, covering area and plant capacity (M04). */
public class GreenhouseActivity extends RecordListActivity<GreenhouseDesign> {
    private static final String[] TYPES = {"GABLE", "EVEN_SPAN", "TUNNEL"};
    private static final String[] TYPE_LABELS = {"Gable (pitched roof)", "Even-span (equal slopes)", "Tunnel (arched roof)"};
    private List<CropSpecies> crops = new ArrayList<>();

    @Override
    protected String moduleCode() {
        return "M04";
    }

    @Override
    protected String screenTitle() {
        return "Greenhouse designs";
    }

    @Override
    protected void prepare() {
        crops = s.crops.crops();
    }

    @Override
    protected List<GreenhouseDesign> load() {
        return s.ops.greenhouses();
    }

    @Override
    protected void onLoaded(List<GreenhouseDesign> items) {
        header.setVisibility(android.view.View.VISIBLE);
        header.setText("Measure the footprint with AR measure or a tape, then enter it here. Volume and covering "
                + "area are geometric; buy covering with an allowance for overlaps and fixing.");
    }

    static ModuleCalc.Greenhouse geometry(GreenhouseDesign g) {
        return ModuleCalc.greenhouse("TUNNEL".equals(g.roofType), g.widthM, g.lengthM, g.wallHeightM, g.ridgeHeightM);
    }

    @Override
    protected String title(GreenhouseDesign g) {
        return g.name + " · " + g.roofType.toLowerCase(Locale.ROOT).replace('_', '-');
    }

    @Override
    protected String subtitle(GreenhouseDesign g) {
        ModuleCalc.Greenhouse geo = geometry(g);
        String plants = g.rowSpacingCm == null ? "" : String.format(Locale.US, I18n.t(" · %,d plants"),
                ModuleCalc.plantCapacity(geo.floorM2, g.growingPct, g.rowSpacingCm, g.plantSpacingCm));
        return String.format(Locale.US, I18n.t("%s × %s m · %.0f m² floor · %.0f m³ air"), Ui.num(g.widthM), Ui.num(g.lengthM),
                geo.floorM2, geo.volumeM3) + plants;
    }

    @Override
    protected void onItemClick(GreenhouseDesign g) {
        ModuleCalc.Greenhouse geo = geometry(g);
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.US, I18n.t("Size: %s × %s m, walls %s m, ridge %s m%n"), Ui.num(g.widthM), Ui.num(g.lengthM),
                Ui.num(g.wallHeightM), Ui.num(g.ridgeHeightM)));
        sb.append(String.format(Locale.US, I18n.t("Floor area: %.1f m²%n"), geo.floorM2));
        sb.append(String.format(Locale.US, I18n.t("Air volume: %.1f m³%n"), geo.volumeM3));
        sb.append(String.format(Locale.US, I18n.t("Covering area (walls, roof, ends): %.1f m²%n"), geo.coverM2));
        if (!Double.isNaN(geo.roofSlopeDeg)) {
            sb.append(String.format(Locale.US, I18n.t("Roof slope: %.1f°%n"), geo.roofSlopeDeg));
        }
        sb.append(String.format(Locale.US, I18n.t("Growing area: %.0f %% = %.1f m²%n"), g.growingPct, geo.floorM2 * g.growingPct / 100));
        if (g.rowSpacingCm != null) {
            sb.append(String.format(Locale.US, I18n.t("Capacity at %s × %s cm: %,d plants%n"), Ui.num(g.rowSpacingCm),
                    Ui.num(g.plantSpacingCm), ModuleCalc.plantCapacity(geo.floorM2, g.growingPct, g.rowSpacingCm, g.plantSpacingCm)));
        }
        if (g.notes != null) {
            sb.append('\n').append(g.notes);
        }
        AlertDialog.Builder b = new AppDialog(this).setTitle(g.name).setMessage(sb.toString().trim())
                .setPositiveButton("Close", null);
        if (canEdit()) {
            b.setNeutralButton("Edit", (d, w) -> openForm(g));
        }
        b.show();
    }

    @Override
    protected Form buildForm(GreenhouseDesign g) {
        Choices cc = Choices.of(crops, c -> c.commonName, c -> c.id, "No crop");
        Form f = new Form(this)
                .text("name", "Name", true)
                .choice("type", "Roof type", TYPE_LABELS, TYPES)
                .decimal("width", "Width (m)", true)
                .decimal("length", "Length (m)", true)
                .decimal("wall", "Side wall height (m, 0 for a ground-to-ground tunnel)", true)
                .decimal("ridge", "Ridge height (m)", true)
                .decimal("growing", "Growing area (% of floor, rest is paths)", true)
                .choice("crop", "Crop (fills spacing)", cc.labels, cc.values)
                .decimal("row", "Row spacing (cm)", false)
                .decimal("plant", "Plant spacing (cm)", false)
                .multiline("notes", "Notes (covering, vents, location)");
        f.onChoice("crop", v -> {
            Long id = Choices.id(v);
            for (CropSpecies c : crops) {
                if (id != null && c.id == id && f.str("row") == null) {
                    f.set("row", c.rowSpacingCm).set("plant", c.plantSpacingCm);
                }
            }
        });
        if (g != null) {
            f.set("name", g.name).set("type", g.roofType).set("width", g.widthM).set("length", g.lengthM)
                    .set("wall", g.wallHeightM).set("ridge", g.ridgeHeightM).set("growing", g.growingPct)
                    .set("crop", g.cropSpeciesId == null ? "" : String.valueOf(g.cropSpeciesId))
                    .set("row", g.rowSpacingCm).set("plant", g.plantSpacingCm).set("notes", g.notes);
        } else {
            f.set("growing", 75);
        }
        return f;
    }

    @Override
    protected Result<?> save(Form f, GreenhouseDesign existing) {
        GreenhouseDesign g = existing == null ? new GreenhouseDesign() : existing;
        g.name = f.str("name");
        g.roofType = f.str("type");
        g.widthM = f.dbl("width", 0);
        g.lengthM = f.dbl("length", 0);
        g.wallHeightM = f.dbl("wall", 0);
        g.ridgeHeightM = f.dbl("ridge", 0);
        g.growingPct = f.dbl("growing", 0);
        g.cropSpeciesId = Choices.id(f.str("crop"));
        g.rowSpacingCm = f.dbl("row");
        g.plantSpacingCm = f.dbl("plant");
        g.notes = f.str("notes");
        return s.ops.save(g);
    }

    @Override
    protected Result<?> delete(GreenhouseDesign g) {
        return s.ops.delete(g);
    }
}
