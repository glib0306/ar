package com.aaris.ui;

import android.net.Uri;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.aaris.agro.ModuleCalc;
import com.aaris.core.Result;
import com.aaris.core.Services;
import com.aaris.data.dao.CropPlanRow;
import com.aaris.data.entity.DroneMission;
import com.aaris.data.entity.Farm;
import com.aaris.data.entity.Field;
import com.aaris.data.entity.GreenhouseDesign;
import com.aaris.data.entity.HarvestRecord;
import com.aaris.data.entity.Machine;
import com.aaris.data.entity.Pond;
import com.aaris.data.entity.PoultryFlock;
import com.aaris.data.entity.SprayRecord;
import com.aaris.data.entity.TrainingResult;
import com.aaris.data.entity.TreeRecord;
import com.aaris.service.FarmLogService;
import com.aaris.service.OpsService;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Farm report and analytics (M14 Reports and Analytics, and every module's Reports button):
 * alerts first, then a summary of every module from the records on the phone. Can be saved as
 * a text file to share or print.
 */
public class ReportActivity extends BaseActivity {
    private LinearLayout body;
    private String reportText = "";

    private final ActivityResultLauncher<String> saver = registerForActivityResult(
            new ActivityResultContracts.CreateDocument() {
                @Override
                public android.content.Intent createIntent(@androidx.annotation.NonNull android.content.Context c,
                                                           @androidx.annotation.NonNull String name) {
                    return super.createIntent(c, name).setType("text/plain");
                }
            }, this::save);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (redirected) {
            return;
        }
        LinearLayout root = Ui.column(this, 0);
        root.addView(Chrome.header(this, true, null));
        ScrollView sv = new ScrollView(this);
        body = Ui.column(this, 14);
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        TextView title = Chrome.text(this, "Farm report", 22, Chrome.WHITE, true);
        Chrome.glow(title);
        body.addView(title);
        body.addView(Chrome.text(this, I18n.t("Built now from the records on this phone") + " · " + Ui.isoDateTime(System.currentTimeMillis()),
                12, Chrome.TEXT_DIM, false));
        body.addView(Chrome.text(this, "Preparing…", 14, Chrome.TEXT_DIM, false));
        call(() -> Result.ok(build(s)), sections -> {
            body.removeViewAt(2);
            StringBuilder text = new StringBuilder(I18n.t("AARIS farm report")).append(", ").append(Ui.isoDateTime(System.currentTimeMillis())).append("\n");
            for (String[] sec : sections) {
                LinearLayout box = Chrome.section(this, sec[0]);
                TextView t = Chrome.text(this, sec[1], 14, Chrome.WHITE, false);
                t.setLineSpacing(0, 1.15f);
                box.addView(t);
                body.addView(box);
                text.append("\n== ").append(sec[0]).append(" ==\n").append(sec[1]).append("\n");
            }
            reportText = text.toString();
            body.addView(Chrome.action(this, "Save report as a text file", Glyph.Kind.SAVE, true,
                    v -> saver.launch("aaris-report-" + Ui.today() + ".txt")));
        });
    }

    private void save(Uri uri) {
        if (uri == null) {
            return;
        }
        call(() -> {
            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                if (out == null) {
                    return Result.fail("Could not open the file.");
                }
                out.write(reportText.getBytes(StandardCharsets.UTF_8));
            }
            return Result.ok(Boolean.TRUE);
        }, ok -> toast("Report saved."));
    }

    private static String f(double v, int d) {
        return String.format(Locale.US, "%,." + d + "f", v);
    }

    /** Sections of {title, text}. Runs on a background thread. */
    static List<String[]> build(Services s) {
        List<String[]> out = new ArrayList<>();
        List<String> alerts = new ArrayList<>();
        String today = LocalDate.now().toString();

        Farm farm = s.fields.currentFarm();
        List<Field> fields = s.fields.fields();
        double area = 0;
        for (Field fl : fields) {
            area += fl.areaM2;
        }
        List<CropPlanRow> plans = s.planning.plans();
        StringBuilder farmText = new StringBuilder();
        farmText.append(I18n.label("Farm:")).append(farm == null ? I18n.t("not set") : farm.name)
                .append("\n" + I18n.label("Fields:")).append(tr("%d, %s ha mapped", fields.size(), f(area / 10000, 2)))
                .append("\n" + I18n.label("Crop plans:")).append(plans.size())
                .append("\n" + I18n.label("Observations (latest 500):")).append(s.observations.recent(500).size())
                .append("\n" + I18n.label("Soil samples:")).append(s.soil.samples().size())
                .append("\n" + I18n.label("Irrigation projects:")).append(s.irrigation.projects().size());
        out.add(new String[]{I18n.t("Farm and crops"), farmText.toString()});

        // Sprays still inside their pre-harvest interval.
        for (SprayRecord r : s.logs.sprays()) {
            LocalDate safe = FarmLogService.safeHarvestDate(r);
            if (safe != null && safe.isAfter(LocalDate.now())) {
                alerts.add(tr("Do not harvest %s before %s (%s)", r.crop != null ? r.crop : I18n.t("the sprayed crop"),
                        safe.toString(), r.product));
            }
        }
        int overdue = s.logs.overdueTasks();
        if (overdue > 0) {
            alerts.add(tr("%d farm task(s) overdue", overdue));
        }

        // Livestock and poultry.
        StringBuilder animals = new StringBuilder(I18n.label("Livestock registered:")).append(s.livestock.animals().size());
        long birds = 0;
        for (PoultryFlock fl : s.ops.flocks()) {
            if (!"ACTIVE".equals(fl.status)) {
                continue;
            }
            OpsService.FlockStatus st = s.ops.flockStatus(fl);
            birds += st.alive;
            double mort = ModuleCalc.pct(st.mortality, fl.placedCount);
            animals.append("\n").append(tr("Flock %s: %d birds, mortality %s %%", fl.name, st.alive, f(mort, 1)));
            if (st.eggDays > 0 && st.alive > 0) {
                animals.append(tr(", laying %s %%", f(ModuleCalc.layingRatePct(st.eggs7d / st.eggDays, st.alive), 0)));
            }
            if (mort > 5) {
                alerts.add(tr("Flock %s: mortality %s %%", fl.name, f(mort, 1)));
            }
        }
        animals.append("\n" + I18n.label("Birds in active flocks:")).append(birds);
        out.add(new String[]{I18n.t("Animals"), animals.toString()});

        // Protected and vertical cultivation.
        double ghFloor = 0;
        List<GreenhouseDesign> gh = s.ops.greenhouses();
        for (GreenhouseDesign g : gh) {
            ghFloor += g.widthM * g.lengthM;
        }
        out.add(new String[]{I18n.t("Greenhouses and vertical farming"), I18n.label("Greenhouse designs:")
                + tr("%d, %s m² of floor", gh.size(), f(ghFloor, 0))
                + "\n" + I18n.label("Vertical units:") + s.ops.verticalUnits().size()});

        // Harvests.
        double kg = 0;
        List<HarvestRecord> harvests = s.ops.harvests();
        String year = today.substring(0, 4);
        double kgYear = 0;
        for (HarvestRecord h : harvests) {
            kg += h.quantityKg;
            if (h.harvestDate.startsWith(year)) {
                kgYear += h.quantityKg;
            }
        }
        out.add(new String[]{I18n.t("Harvests"), I18n.label("Records:") + harvests.size() + "\n" + I18n.label("Total:") + f(kg, 0)
                + " kg\n" + I18n.label("This year:") + f(kgYear, 0) + " kg"
                + "\n" + I18n.label("Prices noted:") + s.logs.prices().size()});

        // Aquaculture.
        StringBuilder fish = new StringBuilder();
        List<Pond> ponds = s.ops.ponds();
        for (Pond p : ponds) {
            OpsService.PondStatus st = s.ops.pondStatus(p);
            fish.append(fish.length() == 0 ? "" : "\n").append(tr("%s: %d fish", p.name, st.alive));
            if (st.biomassKg != null) {
                fish.append(", ").append(f(st.biomassKg, 0)).append(" kg");
            }
            if (!st.waterFlags.isEmpty()) {
                fish.append(" · ").append(I18n.label("water:")).append(String.join(" ", st.waterFlags));
                alerts.add(tr("Pond %s: %s", p.name, String.join(" ", st.waterFlags)));
            }
        }
        out.add(new String[]{I18n.t("Aquaculture"), ponds.isEmpty() ? I18n.t("No ponds or tanks.") : fish.toString()});

        // Trees.
        List<TreeRecord> trees = s.ops.trees();
        double basal = 0;
        int sick = 0;
        for (TreeRecord t : trees) {
            if (t.dbhCm != null) {
                basal += ModuleCalc.basalAreaM2(t.dbhCm);
            }
            if (!"HEALTHY".equals(t.health)) {
                sick++;
            }
        }
        out.add(new String[]{I18n.t("Forestry"), I18n.label("Trees tagged:") + trees.size() + "\n" + I18n.label("Basal area:")
                + f(basal, 2) + " m²\n" + I18n.label("Not healthy:") + sick});

        // Machinery and drones.
        StringBuilder mach = new StringBuilder();
        List<Machine> machines = s.ops.machines();
        for (Machine m : machines) {
            mach.append(mach.length() == 0 ? "" : "\n").append(tr("%s (%s): %s h", m.name, I18n.t(m.machineType), f(m.meterHours, 0)));
            if (m.serviceIntervalHours != null) {
                double left = ModuleCalc.hoursToService(m.meterHours, m.lastServiceHours == null ? 0 : m.lastServiceHours,
                        m.serviceIntervalHours);
                mach.append(left <= 0 ? I18n.t(", service overdue") : tr(", service in %s h", f(left, 0)));
                if (left <= 0) {
                    alerts.add(tr("%s: service overdue", m.name));
                }
            }
        }
        int flown = 0;
        List<DroneMission> missions = s.ops.missions();
        for (DroneMission d : missions) {
            if ("FLOWN".equals(d.status)) {
                flown++;
            }
        }
        out.add(new String[]{I18n.t("Machinery and drones"), (machines.isEmpty() ? I18n.t("No machines registered.") : mach.toString())
                + "\n" + I18n.label("Drone missions:") + tr("%d (%d flown)", missions.size(), flown)});

        // Work and learning.
        StringBuilder work = new StringBuilder(I18n.label("Open tasks:")).append(tr("%d (%d overdue)", s.logs.openTasks(), overdue))
                .append("\n" + I18n.label("Spray records:")).append(s.logs.sprays().size());
        List<TrainingResult> training = s.ops.trainingResults();
        int passed = 0;
        for (TrainingResult t : training) {
            if (t.total > 0 && t.score * 100 >= t.total * 80) {
                passed++;
            }
        }
        work.append("\n" + I18n.label("Quizzes taken:")).append(tr("%d (%d passed)", training.size(), passed));
        out.add(new String[]{I18n.t("Work and training"), work.toString()});

        out.add(0, new String[]{I18n.t("Alerts"), alerts.isEmpty() ? I18n.t("Nothing needs attention.") : "• " + String.join("\n• ", alerts)});
        return out;
    }

    /** Formats a translated format string. */
    private static String tr(String format, Object... args) {
        return String.format(Locale.US, I18n.t(format), args);
    }
}
