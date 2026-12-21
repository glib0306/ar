package com.aaris.ui;

import com.aaris.agro.ModuleCalc;
import com.aaris.core.Services;
import com.aaris.data.entity.DroneMission;
import com.aaris.data.entity.GreenhouseDesign;
import com.aaris.data.entity.HarvestRecord;
import com.aaris.data.entity.Machine;
import com.aaris.data.entity.Pond;
import com.aaris.data.entity.PoultryFlock;
import com.aaris.data.entity.TrainingResult;
import com.aaris.data.entity.TreeRecord;
import com.aaris.data.entity.VerticalUnit;
import com.aaris.service.OpsService;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Info-panel rows of the farm-operations modules, built from the records on this phone. Runs off the main thread. */
final class OpsPanel {
    private OpsPanel() {
    }

    private static boolean matches(String value, String sel) {
        if (sel == null || value == null) {
            return false;
        }
        String v = value.toLowerCase(Locale.ROOT).replace('_', '-');
        String s = sel.toLowerCase(Locale.ROOT).replace(" type", "").replace('_', '-');
        return v.contains(s) || s.contains(v);
    }

    static List<ModuleActivity.Row> rows(Services s, String code, String sel) {
        List<ModuleActivity.Row> out = new ArrayList<>();
        switch (code) {
            case "M04": {
                List<GreenhouseDesign> list = s.ops.greenhouses();
                out.add(ModuleActivity.row("Designs", list.size()));
                double floor = 0;
                long plants = 0;
                int match = 0;
                for (GreenhouseDesign g : list) {
                    ModuleCalc.Greenhouse geo = GreenhouseActivity.geometry(g);
                    floor += geo.floorM2;
                    if (g.rowSpacingCm != null) {
                        plants += ModuleCalc.plantCapacity(geo.floorM2, g.growingPct, g.rowSpacingCm, g.plantSpacingCm);
                    }
                    if (matches(g.roofType, sel)) {
                        match++;
                    }
                }
                out.add(ModuleActivity.row("Covered floor", ModuleActivity.area(floor)));
                out.add(ModuleActivity.row("Plant capacity", String.format(Locale.US, "%,d", plants)));
                if (sel != null) {
                    out.add(ModuleActivity.row(sel, match));
                }
                break;
            }
            case "M05": {
                List<VerticalUnit> list = s.ops.verticalUnits();
                double area = 0;
                long sites = 0;
                int match = 0;
                for (VerticalUnit v : list) {
                    double a = ModuleCalc.verticalGrowArea(v.lengthM, v.widthM, v.tiers);
                    area += a;
                    sites += ModuleCalc.sitesOnGrid(a, v.spacingCm);
                    if (matches(v.systemType, sel)) {
                        match++;
                    }
                }
                out.add(ModuleActivity.row("Units", list.size()));
                out.add(ModuleActivity.row("Grow area", String.format(Locale.US, "%.1f m²", area)));
                out.add(ModuleActivity.row("Plant sites", String.format(Locale.US, "%,d", sites)));
                if (sel != null) {
                    out.add(ModuleActivity.row(sel, match));
                }
                break;
            }
            case "M07": {
                long alive = 0;
                double eggsPerDay = 0;
                int active = 0;
                long selected = 0;
                for (PoultryFlock f : s.ops.flocks()) {
                    if (!"ACTIVE".equals(f.status)) {
                        continue;
                    }
                    active++;
                    OpsService.FlockStatus st = s.ops.flockStatus(f);
                    alive += st.alive;
                    if (st.eggDays > 0) {
                        eggsPerDay += st.eggs7d / st.eggDays;
                    }
                    if (matches(f.species, sel)) {
                        selected += st.alive;
                    }
                }
                out.add(ModuleActivity.row("Active flocks", active));
                out.add(ModuleActivity.row("Birds alive", String.format(Locale.US, "%,d", alive)));
                out.add(ModuleActivity.row("Eggs per day", eggsPerDay > 0 ? String.format(Locale.US, "%.0f", eggsPerDay) : null));
                if (eggsPerDay > 0 && alive > 0) {
                    out.add(ModuleActivity.row("Laying rate", String.format(Locale.US, "%.0f %%", ModuleCalc.layingRatePct(eggsPerDay, alive))));
                }
                if (sel != null) {
                    out.add(ModuleActivity.badgeRow(sel, String.format(Locale.US, "%,d", selected),
                            selected > 0 ? "Birds" : "None", selected > 0 ? "ok" : "warn"));
                }
                break;
            }
            case "M10": {
                List<HarvestRecord> list = s.ops.harvests();
                out.add(ModuleActivity.row("Harvests", list.size()));
                out.add(ModuleActivity.row("Total", String.format(Locale.US, "%,.0f kg", s.db.ops().totalHarvestKg())));
                if (!list.isEmpty()) {
                    HarvestRecord h = list.get(0);
                    out.add(ModuleActivity.row("Latest", h.harvestDate));
                    out.add(ModuleActivity.row("Quantity", String.format(Locale.US, "%,.0f kg", h.quantityKg)));
                    if (h.areaM2 != null) {
                        out.add(ModuleActivity.row("Yield", String.format(Locale.US, "%.2f t/ha", ModuleCalc.yieldTPerHa(h.quantityKg, h.areaM2))));
                    }
                    if (h.grade != null) {
                        out.add(ModuleActivity.badgeRow("Grade", null, h.grade, "A".equals(h.grade) ? "ok" : "info"));
                    }
                }
                break;
            }
            case "M11": {
                long fish = 0;
                double biomass = 0;
                int warnings = 0;
                List<Pond> ponds = s.ops.ponds();
                for (Pond p : ponds) {
                    OpsService.PondStatus st = s.ops.pondStatus(p);
                    fish += st.alive;
                    biomass += st.biomassKg == null ? 0 : st.biomassKg;
                    warnings += st.waterFlags.isEmpty() ? 0 : 1;
                }
                out.add(ModuleActivity.row("Ponds / tanks", ponds.size()));
                out.add(ModuleActivity.row("Fish", String.format(Locale.US, "%,d", fish)));
                out.add(ModuleActivity.row("Biomass", biomass > 0 ? String.format(Locale.US, "%,.0f kg", biomass) : null));
                if (!ponds.isEmpty()) {
                    out.add(ModuleActivity.badgeRow("Water", null, warnings == 0 ? "OK" : String.format(Locale.US, I18n.t("%d to check"), warnings),
                            warnings == 0 ? "ok" : "warn"));
                }
                break;
            }
            case "M12": {
                int live = 0;
                double basal = 0;
                Set<String> species = new HashSet<>();
                int match = 0;
                for (TreeRecord t : s.ops.trees()) {
                    if ("DEAD".equals(t.health)) {
                        continue;
                    }
                    live++;
                    if (t.dbhCm != null) {
                        basal += ModuleCalc.basalAreaM2(t.dbhCm);
                    }
                    if (t.species != null) {
                        species.add(t.species.toLowerCase(Locale.ROOT));
                    }
                    if (matches(t.species, sel)) {
                        match++;
                    }
                }
                out.add(ModuleActivity.row("Living trees", live));
                out.add(ModuleActivity.row("Species", species.size()));
                out.add(ModuleActivity.row("Basal area", String.format(Locale.US, "%.2f m²", basal)));
                if (sel != null) {
                    out.add(ModuleActivity.row(sel, match));
                }
                break;
            }
            case "M13": {
                List<Machine> list = s.ops.machines();
                int overdue = 0;
                int match = 0;
                Machine next = null;
                Double nextDue = null;
                for (Machine m : list) {
                    Double d = MachinesActivity.due(m);
                    if (d != null && "ACTIVE".equals(m.status)) {
                        if (d < 0) {
                            overdue++;
                        }
                        if (nextDue == null || d < nextDue) {
                            nextDue = d;
                            next = m;
                        }
                    }
                    if (matches(m.machineType, sel)) {
                        match++;
                    }
                }
                out.add(ModuleActivity.row("Machines", list.size()));
                out.add(ModuleActivity.badgeRow("Service", null, overdue == 0 ? "Up to date" : String.format(Locale.US, I18n.t("%d overdue"), overdue),
                        overdue == 0 ? "ok" : "bad"));
                if (next != null) {
                    out.add(ModuleActivity.row("Next due", next.name));
                    out.add(ModuleActivity.row("Hours to service", String.format(Locale.US, "%.0f h", nextDue)));
                }
                if (sel != null) {
                    out.add(ModuleActivity.row(sel, match));
                }
                break;
            }
            case "M14": {
                int planned = 0;
                int flown = 0;
                for (DroneMission d : s.ops.missions()) {
                    if ("FLOWN".equals(d.status)) {
                        flown++;
                    } else {
                        planned++;
                    }
                }
                out.add(ModuleActivity.row("Missions planned", planned));
                out.add(ModuleActivity.row("Missions flown", flown));
                out.add(ModuleActivity.row("Fields mapped", s.db.farms().countFields()));
                out.add(ModuleActivity.row("Mapped area", ModuleActivity.area(s.db.farms().totalFieldAreaM2())));
                break;
            }
            case "M18": {
                List<TrainingResult> results = s.ops.trainingResults();
                int passed = 0;
                int mine = 0;
                int best = -1;
                long me = s.session.isLoggedIn() ? s.session.user().id : -1;
                for (TrainingResult r : results) {
                    int pct = Math.round(100f * r.score / r.total);
                    if (pct >= 80) {
                        passed++;
                    }
                    if (r.userId != null && r.userId == me) {
                        mine++;
                        best = Math.max(best, pct);
                    }
                }
                out.add(ModuleActivity.row("Quizzes taken", results.size()));
                out.add(ModuleActivity.row("Passed (≥ 80 %)", passed));
                out.add(ModuleActivity.row("Your quizzes", mine));
                out.add(ModuleActivity.row("Your best", best < 0 ? null : best + " %"));
                out.add(ModuleActivity.row("Questions from", String.format(Locale.US, I18n.t("%d library records"),
                        s.db.crops().countCrops() + s.db.crops().allDiseases().size())));
                break;
            }
            default:
        }
        return out;
    }
}
