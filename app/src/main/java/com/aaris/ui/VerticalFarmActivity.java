package com.aaris.ui;

import androidx.appcompat.app.AlertDialog;

import com.aaris.agro.ModuleCalc;
import com.aaris.core.Result;
import com.aaris.data.entity.CropSpecies;
import com.aaris.data.entity.VerticalUnit;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Vertical farming units: grow area, plant sites and cycles per year (M05). */
public class VerticalFarmActivity extends RecordListActivity<VerticalUnit> {
    private static final String[] TYPES = {"RACK", "TOWER", "A_FRAME", "CONTAINER"};
    private static final String[] TYPE_LABELS = {"Rack (stacked shelves)", "Tower", "A-frame", "Container farm"};
    private List<CropSpecies> crops = new ArrayList<>();

    @Override
    protected String moduleCode() {
        return "M05";
    }

    @Override
    protected String screenTitle() {
        return "Vertical farming units";
    }

    @Override
    protected void prepare() {
        crops = s.crops.crops();
    }

    @Override
    protected List<VerticalUnit> load() {
        return s.ops.verticalUnits();
    }

    @Override
    protected void onLoaded(List<VerticalUnit> items) {
        double area = 0;
        long sites = 0;
        double footprint = 0;
        for (VerticalUnit v : items) {
            double a = ModuleCalc.verticalGrowArea(v.lengthM, v.widthM, v.tiers);
            area += a;
            footprint += v.lengthM * v.widthM;
            sites += ModuleCalc.sitesOnGrid(a, v.spacingCm);
        }
        header.setVisibility(android.view.View.VISIBLE);
        header.setText(items.isEmpty() ? I18n.t("For towers, enter the growing surface per level as length × width.")
                : String.format(Locale.US, I18n.t("%d units · %.1f m² growing on %.1f m² floor · %,d plant sites"),
                items.size(), area, footprint, sites));
    }

    @Override
    protected String title(VerticalUnit v) {
        return v.name + " · " + v.systemType.toLowerCase(Locale.ROOT).replace('_', '-');
    }

    @Override
    protected String subtitle(VerticalUnit v) {
        double a = ModuleCalc.verticalGrowArea(v.lengthM, v.widthM, v.tiers);
        return String.format(Locale.US, I18n.t("%d tiers · %s × %s m · %.1f m² · %,d sites at %s cm"), v.tiers, Ui.num(v.lengthM),
                Ui.num(v.widthM), a, ModuleCalc.sitesOnGrid(a, v.spacingCm), Ui.num(v.spacingCm));
    }

    @Override
    protected void onItemClick(VerticalUnit v) {
        double a = ModuleCalc.verticalGrowArea(v.lengthM, v.widthM, v.tiers);
        long sites = ModuleCalc.sitesOnGrid(a, v.spacingCm);
        StringBuilder sb = new StringBuilder(subtitle(v)).append("\n\n");
        sb.append(String.format(Locale.US, I18n.t("Floor footprint: %.2f m²%nArea gain over one level: %d×%n"), v.lengthM * v.widthM, v.tiers));
        if (v.cycleDays != null) {
            double cycles = ModuleCalc.cyclesPerYear(v.cycleDays);
            sb.append(String.format(Locale.US, I18n.t("Cycles per year at %d days: %.1f%nPlant sites used per year: %,.0f%n"),
                    v.cycleDays, cycles, sites * cycles));
        }
        if (v.notes != null) {
            sb.append('\n').append(v.notes);
        }
        AlertDialog.Builder b = new AppDialog(this).setTitle(v.name).setMessage(sb.toString().trim())
                .setPositiveButton("Close", null);
        if (canEdit()) {
            b.setNeutralButton("Edit", (d, w) -> openForm(v));
        }
        b.show();
    }

    @Override
    protected Form buildForm(VerticalUnit v) {
        Choices cc = Choices.of(crops, c -> c.commonName, c -> c.id, "No crop");
        Form f = new Form(this)
                .text("name", "Name", true)
                .choice("type", "System", TYPE_LABELS, TYPES)
                .decimal("length", "Shelf length (m)", true)
                .decimal("width", "Shelf width (m)", true)
                .integer("tiers", "Tiers", true)
                .decimal("spacing", "Plant spacing (cm, square grid)", true)
                .choice("crop", "Crop", cc.labels, cc.values)
                .integer("cycle", "Days per crop cycle", false)
                .multiline("notes", "Notes (lighting, nutrient solution)");
        f.onChoice("crop", val -> {
            Long id = Choices.id(val);
            for (CropSpecies c : crops) {
                if (id != null && c.id == id && f.str("cycle") == null && c.daysToMaturity != null) {
                    f.set("cycle", c.daysToMaturity);
                }
            }
        });
        if (v != null) {
            f.set("name", v.name).set("type", v.systemType).set("length", v.lengthM).set("width", v.widthM)
                    .set("tiers", v.tiers).set("spacing", v.spacingCm)
                    .set("crop", v.cropSpeciesId == null ? "" : String.valueOf(v.cropSpeciesId))
                    .set("cycle", v.cycleDays).set("notes", v.notes);
        }
        return f;
    }

    @Override
    protected Result<?> save(Form f, VerticalUnit existing) {
        VerticalUnit v = existing == null ? new VerticalUnit() : existing;
        v.name = f.str("name");
        v.systemType = f.str("type");
        v.lengthM = f.dbl("length", 0);
        v.widthM = f.dbl("width", 0);
        Integer tiers = f.integer("tiers");
        v.tiers = tiers == null ? 0 : tiers;
        v.spacingCm = f.dbl("spacing", 0);
        v.cropSpeciesId = Choices.id(f.str("crop"));
        v.cycleDays = f.integer("cycle");
        v.notes = f.str("notes");
        return s.ops.save(v);
    }

    @Override
    protected Result<?> delete(VerticalUnit v) {
        return s.ops.delete(v);
    }
}
