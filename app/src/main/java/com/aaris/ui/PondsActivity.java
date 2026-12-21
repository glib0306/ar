package com.aaris.ui;

import android.content.Intent;

import androidx.appcompat.app.AlertDialog;

import com.aaris.core.Result;
import com.aaris.data.entity.Pond;
import com.aaris.service.OpsService;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Ponds and tanks with stock, biomass, density and the latest water check (M11). */
public class PondsActivity extends RecordListActivity<Pond> {
    private static final String[] TYPES = {"EARTHEN", "TANK", "CAGE", "RAS"};
    private static final String[] TYPE_LABELS = {"Earthen pond", "Tank", "Cage / net pen", "Recirculating system (RAS)"};
    private final Map<Long, OpsService.PondStatus> status = new HashMap<>();

    @Override
    protected String moduleCode() {
        return "M11";
    }

    @Override
    protected String screenTitle() {
        return "Ponds and tanks";
    }

    @Override
    protected List<Pond> load() {
        List<Pond> list = s.ops.ponds();
        Map<Long, OpsService.PondStatus> st = new HashMap<>();
        for (Pond p : list) {
            st.put(p.id, s.ops.pondStatus(p));
        }
        synchronized (status) {
            status.clear();
            status.putAll(st);
        }
        return list;
    }

    private OpsService.PondStatus st(Pond p) {
        synchronized (status) {
            return status.get(p.id);
        }
    }

    @Override
    protected void onLoaded(List<Pond> items) {
        header.setVisibility(android.view.View.VISIBLE);
        header.setText("Record water readings, feed, weight samples, mortality and harvests per pond. Water checks use "
                + "general warm-water fish ranges; your species may differ.");
    }

    @Override
    protected String title(Pond p) {
        OpsService.PondStatus x = st(p);
        boolean warn = x != null && !x.waterFlags.isEmpty();
        return (warn ? "⚠ " : "") + p.name + (p.species == null ? "" : " · " + p.species);
    }

    @Override
    protected String subtitle(Pond p) {
        OpsService.PondStatus x = st(p);
        if (x == null) {
            return "";
        }
        String bio = x.biomassKg == null ? I18n.t("no weight sample yet")
                : String.format(Locale.US, "%.0f kg · %.1f kg/m³", x.biomassKg, x.densityKgM3);
        return String.format(Locale.US, I18n.t("%.0f m³ · %,d fish · "), x.volumeM3, x.alive) + bio;
    }

    @Override
    protected void onItemClick(Pond p) {
        OpsService.PondStatus x = st(p);
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.US, "%s × %s × %s m = %.0f m³%n", Ui.num(p.lengthM), Ui.num(p.widthM), Ui.num(p.depthM), x.volumeM3));
        sb.append(String.format(Locale.US, I18n.t("Fish now: %,d (stocked %,d%s)%n"), x.alive, p.stockedCount,
                p.stockedDate == null ? "" : String.format(Locale.US, I18n.t(" on %s"), p.stockedDate)));
        if (x.avgWeightG != null) {
            sb.append(String.format(Locale.US, I18n.t("Average weight: %s g · biomass %.0f kg · density %.1f kg/m³%n"),
                    Ui.num(x.avgWeightG), x.biomassKg, x.densityKgM3));
        }
        if (x.feedKg > 0) {
            sb.append(String.format(Locale.US, I18n.t("Feed given (all records): %,.0f kg%n"), x.feedKg));
        }
        if (x.lastWater != null) {
            sb.append('\n').append(String.format(Locale.US,
                    I18n.t("Last water reading %s: temp %s °C, pH %s, DO %s mg/L, ammonia %s mg/L"), x.lastWater.logDate,
                    Ui.num(x.lastWater.tempC), Ui.num(x.lastWater.ph), Ui.num(x.lastWater.doMgL),
                    Ui.num(x.lastWater.ammoniaMgL))).append('\n');
            for (String flag : x.waterFlags) {
                sb.append("⚠ ").append(flag).append('\n');
            }
            if (x.waterFlags.isEmpty()) {
                sb.append(I18n.t("Within the general ranges.")).append('\n');
            }
        }
        AlertDialog.Builder b = new AppDialog(this).setTitle(p.name).setMessage(sb.toString().trim())
                .setPositiveButton("Records", (d, w) -> startActivity(new Intent(this, PondLogsActivity.class)
                        .putExtra(PondLogsActivity.EXTRA_ID, p.id).putExtra(PondLogsActivity.EXTRA_TITLE, p.name)))
                .setNegativeButton("Close", null);
        if (canEdit()) {
            b.setNeutralButton("Edit", (d, w) -> openForm(p));
        }
        b.show();
    }

    @Override
    protected Form buildForm(Pond p) {
        Form f = new Form(this)
                .text("name", "Name", true)
                .choice("type", "Type", TYPE_LABELS, TYPES)
                .decimal("length", "Length (m)", true)
                .decimal("width", "Width (m; round tank: length = diameter, width = diameter × 0.785)", true)
                .decimal("depth", "Average water depth (m)", true)
                .text("species", "Species", false)
                .date("stocked", "Stocking date", false)
                .integer("count", "Fish stocked", false)
                .multiline("notes", "Notes");
        if (p != null) {
            f.set("name", p.name).set("type", p.pondType).set("length", p.lengthM).set("width", p.widthM)
                    .set("depth", p.depthM).set("species", p.species).set("stocked", p.stockedDate)
                    .set("count", p.stockedCount).set("notes", p.notes);
        }
        return f;
    }

    @Override
    protected Result<?> save(Form f, Pond existing) {
        Pond p = existing == null ? new Pond() : existing;
        p.name = f.str("name");
        p.pondType = f.str("type");
        p.lengthM = f.dbl("length", 0);
        p.widthM = f.dbl("width", 0);
        p.depthM = f.dbl("depth", 0);
        p.species = f.str("species");
        p.stockedDate = f.str("stocked");
        Integer n = f.integer("count");
        p.stockedCount = n == null ? 0 : n;
        p.notes = f.str("notes");
        return s.ops.save(p);
    }

    @Override
    protected Result<?> delete(Pond p) {
        return s.ops.delete(p);
    }
}
