package com.aaris.ui;

import android.content.Intent;

import androidx.appcompat.app.AlertDialog;

import com.aaris.agro.ModuleCalc;
import com.aaris.core.Result;
import com.aaris.data.entity.PoultryFlock;
import com.aaris.service.OpsService;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Poultry flocks with birds alive, laying rate and feed use from their records (M07). */
public class FlocksActivity extends RecordListActivity<PoultryFlock> {
    private static final String[] SPECIES = {"Chicken", "Duck", "Goose", "Quail", "Turkey", "Guinea fowl", "Other"};
    private static final String[] PURPOSES = {"LAYER", "BROILER", "BREEDER", "DUAL"};
    private static final String[] PURPOSE_LABELS = {"Layers (eggs)", "Broilers (meat)", "Breeders", "Dual purpose"};
    private static final String[] STATUSES = {"ACTIVE", "CLOSED"};
    private final Map<Long, OpsService.FlockStatus> status = new HashMap<>();

    @Override
    protected String moduleCode() {
        return "M07";
    }

    @Override
    protected String screenTitle() {
        return "Poultry flocks";
    }

    @Override
    protected List<PoultryFlock> load() {
        List<PoultryFlock> list = s.ops.flocks();
        Map<Long, OpsService.FlockStatus> st = new HashMap<>();
        for (PoultryFlock f : list) {
            st.put(f.id, s.ops.flockStatus(f));
        }
        synchronized (status) {
            status.clear();
            status.putAll(st);
        }
        return list;
    }

    private OpsService.FlockStatus st(PoultryFlock f) {
        synchronized (status) {
            OpsService.FlockStatus x = status.get(f.id);
            return x == null ? new OpsService.FlockStatus() : x;
        }
    }

    @Override
    protected void onLoaded(List<PoultryFlock> items) {
        long alive = 0;
        for (PoultryFlock f : items) {
            if ("ACTIVE".equals(f.status)) {
                alive += st(f).alive;
            }
        }
        header.setVisibility(android.view.View.VISIBLE);
        header.setText(items.isEmpty() ? I18n.t("Add a flock, then record eggs, mortality, feed and vaccinations as events.")
                : String.format(Locale.US, I18n.t("%,d birds in active flocks. Rates use the last 7 days of records."), alive));
    }

    @Override
    protected String title(PoultryFlock f) {
        return f.name + " · " + f.species + ("CLOSED".equals(f.status) ? " · " + I18n.t("closed") : "");
    }

    @Override
    protected String subtitle(PoultryFlock f) {
        OpsService.FlockStatus x = st(f);
        String rate = "";
        if (x.eggDays > 0) {
            double perDay = x.eggs7d / x.eggDays;
            rate = String.format(Locale.US, I18n.t(" · %.0f eggs/day (%.0f %% laying)"), perDay, ModuleCalc.layingRatePct(perDay, x.alive));
        }
        return String.format(Locale.US, I18n.t("%,d alive of %,d · mortality %.1f %%"), x.alive, f.placedCount,
                ModuleCalc.pct(x.mortality, f.placedCount)) + rate;
    }

    @Override
    protected void onItemClick(PoultryFlock f) {
        OpsService.FlockStatus x = st(f);
        StringBuilder sb = new StringBuilder();
        sb.append(I18n.t(f.purpose.toLowerCase(Locale.ROOT))).append(f.breed == null ? "" : " · " + f.breed)
                .append(f.placedDate == null ? "" : " · " + String.format(Locale.US, I18n.t("placed %s"), f.placedDate)).append("\n\n");
        sb.append(String.format(Locale.US, I18n.t("Birds alive: %,d (placed %,d, died %.0f, sold %.0f)%n"), x.alive, f.placedCount,
                x.mortality, x.sold));
        sb.append(String.format(Locale.US, I18n.t("Mortality: %.1f %%%n"), ModuleCalc.pct(x.mortality, f.placedCount)));
        if (x.eggDays > 0) {
            double perDay = x.eggs7d / x.eggDays;
            sb.append(String.format(Locale.US, I18n.t("Eggs: %.0f per day over %d recorded days (%.0f %% laying)%n"), perDay, x.eggDays,
                    ModuleCalc.layingRatePct(perDay, x.alive)));
        }
        if (x.feed7dKg > 0) {
            sb.append(String.format(Locale.US, I18n.t("Feed: %.0f kg in 7 days, about %.0f g per bird per day%n"), x.feed7dKg,
                    ModuleCalc.feedPerBirdG(x.feed7dKg, 7, x.alive)));
        }
        if (x.lastWeightKg != null) {
            sb.append(String.format(Locale.US, I18n.t("Latest average weight: %s kg%n"), Ui.num(x.lastWeightKg)));
        }
        AlertDialog.Builder b = new AppDialog(this).setTitle(f.name).setMessage(sb.toString().trim())
                .setPositiveButton("Records", (d, w) -> startActivity(new Intent(this, FlockEventsActivity.class)
                        .putExtra(FlockEventsActivity.EXTRA_ID, f.id).putExtra(FlockEventsActivity.EXTRA_TITLE, f.name)))
                .setNegativeButton("Close", null);
        if (canEdit()) {
            b.setNeutralButton("Edit", (d, w) -> openForm(f));
        }
        b.show();
    }

    @Override
    protected Form buildForm(PoultryFlock f) {
        Form form = new Form(this)
                .text("name", "Flock or batch name", true)
                .choice("species", "Species", SPECIES)
                .text("breed", "Breed / strain", false)
                .choice("purpose", "Purpose", PURPOSE_LABELS, PURPOSES)
                .date("placed", "Placement date", false)
                .integer("count", "Birds placed", true)
                .choice("status", "Status", STATUSES)
                .multiline("notes", "Notes (house, supplier)");
        if (f != null) {
            form.set("name", f.name).set("species", f.species).set("breed", f.breed).set("purpose", f.purpose)
                    .set("placed", f.placedDate).set("count", f.placedCount).set("status", f.status).set("notes", f.notes);
        } else {
            form.set("placed", Ui.today());
        }
        return form;
    }

    @Override
    protected Result<?> save(Form form, PoultryFlock existing) {
        PoultryFlock f = existing == null ? new PoultryFlock() : existing;
        f.name = form.str("name");
        f.species = form.str("species");
        f.breed = form.str("breed");
        f.purpose = form.str("purpose");
        f.placedDate = form.str("placed");
        Integer n = form.integer("count");
        f.placedCount = n == null ? 0 : n;
        f.status = form.str("status");
        f.notes = form.str("notes");
        return s.ops.save(f);
    }

    @Override
    protected Result<?> delete(PoultryFlock f) {
        return s.ops.delete(f);
    }
}
