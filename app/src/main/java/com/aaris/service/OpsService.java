package com.aaris.service;

import com.aaris.agro.ModuleCalc;
import com.aaris.ui.I18n;
import com.aaris.core.Perm;
import com.aaris.core.Result;
import com.aaris.core.Session;
import com.aaris.data.AppDatabase;
import com.aaris.data.dao.OpsDao;
import com.aaris.data.entity.DroneMission;
import com.aaris.data.entity.FlockEvent;
import com.aaris.data.entity.GreenhouseDesign;
import com.aaris.data.entity.HarvestRecord;
import com.aaris.data.entity.Machine;
import com.aaris.data.entity.MachineLog;
import com.aaris.data.entity.Pond;
import com.aaris.data.entity.PondLog;
import com.aaris.data.entity.PoultryFlock;
import com.aaris.data.entity.TrainingResult;
import com.aaris.data.entity.TreeRecord;
import com.aaris.data.entity.VerticalUnit;
import com.aaris.gis.GeoUtils;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.function.LongConsumer;

/**
 * Records of the farm-operations modules: greenhouses (M04), vertical units (M05), poultry (M07),
 * harvests (M10), ponds (M11), trees (M12), machinery (M13), drone missions (M14) and training (M18).
 * Every change is permission-checked, validated and written to the audit log.
 */
public final class OpsService extends BaseService {
    public static final List<String> ROOF_TYPES = Arrays.asList("GABLE", "EVEN_SPAN", "TUNNEL");
    public static final List<String> FLOCK_EVENTS = Arrays.asList("EGGS", "MORTALITY", "SOLD", "FEED", "WEIGHT",
            "VACCINATION", "HEALTH");
    public static final List<String> POND_LOGS = Arrays.asList("WATER", "FEED", "SAMPLE", "MORTALITY", "HARVEST");
    public static final List<String> MACHINE_LOGS = Arrays.asList("SERVICE", "REPAIR", "FUEL", "USE");

    public OpsService(AppDatabase db, Session session, AuditService audit) {
        super(db, session, audit);
    }

    private OpsDao ops() {
        return db.ops();
    }

    private static boolean date(String d) {
        return d != null && LivestockService.DATE.matcher(d.trim()).matches();
    }

    private static boolean optionalDate(String d) {
        return blank(d) || date(d);
    }

    /** Insert or update with permission check and audit entry. */
    private <T> Result<T> persist(T x, boolean isNew, String table, String label, Callable<Long> insert,
                                  Runnable update, LongConsumer setId) {
        Result<T> denied = deny(isNew ? Perm.RECORD_CREATE : Perm.RECORD_EDIT);
        if (denied != null) {
            return denied;
        }
        try {
            if (isNew) {
                long id = insert.call();
                setId.accept(id);
                audit.log("CREATE", table, id, label);
            } else {
                update.run();
                audit.log("UPDATE", table, null, label);
            }
            return Result.ok(x);
        } catch (Exception e) {
            return Result.fail(String.format(Locale.US, I18n.t("Could not save: %s"), e.getMessage()));
        }
    }

    private <T> Result<Void> remove(T x, String table, long id, String label, Runnable delete) {
        Result<Void> denied = deny(Perm.RECORD_DELETE);
        if (denied != null) {
            return denied;
        }
        delete.run();
        audit.log("DELETE", table, id, label);
        return Result.ok(null);
    }

    // ---------------------------------------------------------------- M04 greenhouses

    public List<GreenhouseDesign> greenhouses() {
        return ops().allGreenhouses();
    }

    public Result<GreenhouseDesign> save(GreenhouseDesign g) {
        if (blank(g.name)) {
            return Result.fail("Enter a name.");
        }
        if (!ROOF_TYPES.contains(g.roofType)) {
            return Result.fail("Choose a roof type.");
        }
        if (g.widthM <= 0 || g.widthM > 200 || g.lengthM <= 0 || g.lengthM > 1000) {
            return Result.fail("Width must be 0-200 m and length 0-1000 m.");
        }
        if (g.ridgeHeightM <= 0 || g.ridgeHeightM > 20 || g.wallHeightM > g.ridgeHeightM) {
            return Result.fail("Ridge height must be 0-20 m and at least the wall height.");
        }
        if (g.growingPct <= 0 || g.growingPct > 100) {
            return Result.fail("Growing area must be 1-100 % of the floor.");
        }
        if ((g.rowSpacingCm == null) != (g.plantSpacingCm == null)
                || (g.rowSpacingCm != null && (g.rowSpacingCm <= 0 || g.plantSpacingCm <= 0))) {
            return Result.fail("Enter both row and plant spacing, or neither.");
        }
        g.name = g.name.trim();
        long now = System.currentTimeMillis();
        boolean isNew = g.id == 0;
        if (isNew) {
            g.createdAt = now;
        }
        g.updatedAt = now;
        return persist(g, isNew, "greenhouse_designs", g.name, () -> ops().insertGreenhouse(g),
                () -> ops().updateGreenhouse(g), id -> g.id = id);
    }

    public Result<Void> delete(GreenhouseDesign g) {
        return remove(g, "greenhouse_designs", g.id, g.name, () -> ops().deleteGreenhouse(g));
    }

    // ---------------------------------------------------------------- M05 vertical units

    public List<VerticalUnit> verticalUnits() {
        return ops().allVerticalUnits();
    }

    public Result<VerticalUnit> save(VerticalUnit v) {
        if (blank(v.name)) {
            return Result.fail("Enter a name.");
        }
        if (v.lengthM <= 0 || v.lengthM > 50 || v.widthM <= 0 || v.widthM > 50) {
            return Result.fail("Length and width must be 0-50 m.");
        }
        if (v.tiers < 1 || v.tiers > 50) {
            return Result.fail("Tiers must be 1-50.");
        }
        if (v.spacingCm <= 0 || v.spacingCm > 200) {
            return Result.fail("Plant spacing must be 0-200 cm.");
        }
        if (v.cycleDays != null && (v.cycleDays < 1 || v.cycleDays > 730)) {
            return Result.fail("Crop cycle must be 1-730 days.");
        }
        v.name = v.name.trim();
        long now = System.currentTimeMillis();
        boolean isNew = v.id == 0;
        if (isNew) {
            v.createdAt = now;
        }
        v.updatedAt = now;
        return persist(v, isNew, "vertical_units", v.name, () -> ops().insertVerticalUnit(v),
                () -> ops().updateVerticalUnit(v), id -> v.id = id);
    }

    public Result<Void> delete(VerticalUnit v) {
        return remove(v, "vertical_units", v.id, v.name, () -> ops().deleteVerticalUnit(v));
    }

    // ---------------------------------------------------------------- M07 poultry

    public List<PoultryFlock> flocks() {
        return ops().allFlocks();
    }

    public List<FlockEvent> flockEvents(long flockId) {
        return ops().flockEvents(flockId);
    }

    public Result<PoultryFlock> save(PoultryFlock f) {
        if (blank(f.name)) {
            return Result.fail("Enter a flock or batch name.");
        }
        if (f.placedCount < 1 || f.placedCount > 1_000_000) {
            return Result.fail("Birds placed must be 1-1,000,000.");
        }
        if (!optionalDate(f.placedDate)) {
            return Result.fail("Placement date must be YYYY-MM-DD.");
        }
        f.name = f.name.trim();
        long now = System.currentTimeMillis();
        boolean isNew = f.id == 0;
        if (isNew) {
            f.createdAt = now;
        }
        f.updatedAt = now;
        return persist(f, isNew, "poultry_flocks", f.name, () -> ops().insertFlock(f), () -> ops().updateFlock(f),
                id -> f.id = id);
    }

    public Result<Void> delete(PoultryFlock f) {
        return remove(f, "poultry_flocks", f.id, f.name, () -> ops().deleteFlock(f));
    }

    public Result<FlockEvent> save(FlockEvent e) {
        if (!date(e.eventDate)) {
            return Result.fail("Date must be YYYY-MM-DD.");
        }
        if (!FLOCK_EVENTS.contains(e.eventType)) {
            return Result.fail("Choose an event type.");
        }
        boolean counted = Arrays.asList("EGGS", "MORTALITY", "SOLD", "FEED", "WEIGHT").contains(e.eventType);
        if (counted && (e.quantity == null || e.quantity < 0)) {
            return Result.fail("Enter the quantity for this event.");
        }
        if ("MORTALITY".equals(e.eventType) || "SOLD".equals(e.eventType)) {
            PoultryFlock f = ops().findFlock(e.flockId);
            FlockStatus st = flockStatus(f);
            double previous = 0;
            if (e.id != 0) {
                for (FlockEvent old : ops().flockEvents(e.flockId)) {
                    if (old.id == e.id && old.quantity != null
                            && ("MORTALITY".equals(old.eventType) || "SOLD".equals(old.eventType))) {
                        previous = old.quantity;
                    }
                }
            }
            if (e.quantity > st.alive + previous) {
                return Result.fail(String.format(Locale.US, I18n.t("Only %d birds are in this flock."), st.alive + Math.round(previous)));
            }
        }
        boolean isNew = e.id == 0;
        if (isNew) {
            e.createdAt = System.currentTimeMillis();
        }
        e.eventDate = e.eventDate.trim();
        return persist(e, isNew, "flock_events", e.eventType + " " + e.eventDate, () -> ops().insertFlockEvent(e),
                () -> ops().updateFlockEvent(e), id -> e.id = id);
    }

    public Result<Void> delete(FlockEvent e) {
        return remove(e, "flock_events", e.id, e.eventType, () -> ops().deleteFlockEvent(e));
    }

    /** Current figures of a flock, from its events. Rates use the last 7 days up to today. */
    public static final class FlockStatus {
        public long alive;
        public double mortality;
        public double sold;
        public double eggs7d;
        public double feed7dKg;
        public int eggDays;
        public Double lastWeightKg;
    }

    public FlockStatus flockStatus(PoultryFlock f) {
        FlockStatus st = new FlockStatus();
        if (f == null) {
            return st;
        }
        String since = LocalDate.now().minusDays(6).toString();
        java.util.Set<String> eggDates = new java.util.HashSet<>();
        String weightDate = null;
        for (FlockEvent e : ops().flockEvents(f.id)) {
            double q = e.quantity == null ? 0 : e.quantity;
            boolean recent = e.eventDate.compareTo(since) >= 0;
            switch (e.eventType) {
                case "MORTALITY":
                    st.mortality += q;
                    break;
                case "SOLD":
                    st.sold += q;
                    break;
                case "EGGS":
                    if (recent) {
                        st.eggs7d += q;
                        eggDates.add(e.eventDate);
                    }
                    break;
                case "FEED":
                    if (recent) {
                        st.feed7dKg += q;
                    }
                    break;
                case "WEIGHT":
                    if (weightDate == null || e.eventDate.compareTo(weightDate) > 0) {
                        weightDate = e.eventDate;
                        st.lastWeightKg = e.quantity;
                    }
                    break;
                default:
            }
        }
        st.eggDays = eggDates.size();
        st.alive = ModuleCalc.birdsAlive(f.placedCount, st.mortality, st.sold);
        return st;
    }

    // ---------------------------------------------------------------- M10 harvests

    public List<HarvestRecord> harvests() {
        return ops().allHarvests();
    }

    public Result<HarvestRecord> save(HarvestRecord h) {
        if (!date(h.harvestDate)) {
            return Result.fail("Harvest date must be YYYY-MM-DD.");
        }
        if (h.quantityKg <= 0) {
            return Result.fail("Enter the harvested quantity in kg.");
        }
        if (h.areaM2 != null && h.areaM2 <= 0) {
            return Result.fail("Harvested area must be positive.");
        }
        boolean isNew = h.id == 0;
        if (isNew) {
            h.createdAt = System.currentTimeMillis();
        }
        return persist(h, isNew, "harvest_records", h.harvestDate + " " + h.quantityKg + " kg",
                () -> ops().insertHarvest(h), () -> ops().updateHarvest(h), id -> h.id = id);
    }

    public Result<Void> delete(HarvestRecord h) {
        return remove(h, "harvest_records", h.id, h.harvestDate, () -> ops().deleteHarvest(h));
    }

    // ---------------------------------------------------------------- M11 ponds

    public List<Pond> ponds() {
        return ops().allPonds();
    }

    public List<PondLog> pondLogs(long pondId) {
        return ops().pondLogs(pondId);
    }

    public Result<Pond> save(Pond p) {
        if (blank(p.name)) {
            return Result.fail("Enter a name.");
        }
        if (p.lengthM <= 0 || p.widthM <= 0 || p.depthM <= 0 || p.depthM > 20 || p.lengthM > 2000 || p.widthM > 2000) {
            return Result.fail("Enter length and width up to 2000 m and depth up to 20 m.");
        }
        if (p.stockedCount < 0) {
            return Result.fail("Stocked fish cannot be negative.");
        }
        if (!optionalDate(p.stockedDate)) {
            return Result.fail("Stocking date must be YYYY-MM-DD.");
        }
        p.name = p.name.trim();
        long now = System.currentTimeMillis();
        boolean isNew = p.id == 0;
        if (isNew) {
            p.createdAt = now;
        }
        p.updatedAt = now;
        return persist(p, isNew, "ponds", p.name, () -> ops().insertPond(p), () -> ops().updatePond(p), id -> p.id = id);
    }

    public Result<Void> delete(Pond p) {
        return remove(p, "ponds", p.id, p.name, () -> ops().deletePond(p));
    }

    public Result<PondLog> save(PondLog l) {
        if (!date(l.logDate)) {
            return Result.fail("Date must be YYYY-MM-DD.");
        }
        if (!POND_LOGS.contains(l.logType)) {
            return Result.fail("Choose a record type.");
        }
        if ("WATER".equals(l.logType) && l.tempC == null && l.ph == null && l.doMgL == null && l.ammoniaMgL == null) {
            return Result.fail("Enter at least one water reading.");
        }
        if (l.ph != null && (l.ph < 0 || l.ph > 14)) {
            return Result.fail("pH must be between 0 and 14.");
        }
        if ("SAMPLE".equals(l.logType) && (l.avgWeightG == null || l.avgWeightG <= 0)) {
            return Result.fail("Enter the average fish weight of the sample.");
        }
        if (Arrays.asList("FEED", "MORTALITY", "HARVEST").contains(l.logType) && l.quantity == null) {
            return Result.fail("Enter the quantity.");
        }
        boolean isNew = l.id == 0;
        if (isNew) {
            l.createdAt = System.currentTimeMillis();
        }
        return persist(l, isNew, "pond_logs", l.logType + " " + l.logDate, () -> ops().insertPondLog(l),
                () -> ops().updatePondLog(l), id -> l.id = id);
    }

    public Result<Void> delete(PondLog l) {
        return remove(l, "pond_logs", l.id, l.logType, () -> ops().deletePondLog(l));
    }

    /** Current stock of a pond from its records. */
    public static final class PondStatus {
        public double volumeM3;
        public long alive;
        public Double avgWeightG;
        public Double biomassKg;
        public Double densityKgM3;
        public double feedKg;
        public PondLog lastWater;
        public List<String> waterFlags = java.util.Collections.emptyList();
    }

    public PondStatus pondStatus(Pond p) {
        PondStatus st = new PondStatus();
        st.volumeM3 = ModuleCalc.pondVolumeM3(p.lengthM, p.widthM, p.depthM);
        double lost = 0;
        String sampleDate = null;
        for (PondLog l : ops().pondLogs(p.id)) {
            double q = l.quantity == null ? 0 : l.quantity;
            switch (l.logType) {
                case "MORTALITY":
                case "HARVEST":
                    lost += q;
                    break;
                case "FEED":
                    st.feedKg += q;
                    break;
                case "SAMPLE":
                    if (sampleDate == null || l.logDate.compareTo(sampleDate) > 0) {
                        sampleDate = l.logDate;
                        st.avgWeightG = l.avgWeightG;
                    }
                    break;
                case "WATER":
                    if (st.lastWater == null || l.logDate.compareTo(st.lastWater.logDate) > 0) {
                        st.lastWater = l;
                    }
                    break;
                default:
            }
        }
        st.alive = Math.max(0, p.stockedCount - Math.round(lost));
        if (st.avgWeightG != null) {
            st.biomassKg = ModuleCalc.biomassKg(st.alive, st.avgWeightG);
            st.densityKgM3 = st.biomassKg / st.volumeM3;
        }
        if (st.lastWater != null) {
            st.waterFlags = ModuleCalc.waterFlags(st.lastWater.tempC, st.lastWater.ph, st.lastWater.doMgL,
                    st.lastWater.ammoniaMgL);
        }
        return st;
    }

    // ---------------------------------------------------------------- M12 trees

    public List<TreeRecord> trees() {
        return ops().allTrees();
    }

    public Result<TreeRecord> save(TreeRecord t) {
        if (blank(t.tagCode)) {
            return Result.fail("Enter the tree tag.");
        }
        if (t.dbhCm != null && (t.dbhCm <= 0 || t.dbhCm > 1500)) {
            return Result.fail("Diameter must be 0-1500 cm.");
        }
        if (t.heightM != null && (t.heightM <= 0 || t.heightM > 150)) {
            return Result.fail("Height must be 0-150 m.");
        }
        if (!optionalDate(t.plantedDate)) {
            return Result.fail("Planting date must be YYYY-MM-DD.");
        }
        if ((t.latitude == null) != (t.longitude == null)
                || (t.latitude != null && !GeoUtils.isValidLatLon(t.latitude, t.longitude))) {
            return Result.fail("Enter both latitude and longitude, within valid ranges.");
        }
        t.tagCode = t.tagCode.trim();
        long now = System.currentTimeMillis();
        boolean isNew = t.id == 0;
        if (isNew) {
            t.createdAt = now;
        }
        t.updatedAt = now;
        return persist(t, isNew, "trees", t.tagCode, () -> ops().insertTree(t), () -> ops().updateTree(t), id -> t.id = id);
    }

    public Result<Void> delete(TreeRecord t) {
        return remove(t, "trees", t.id, t.tagCode, () -> ops().deleteTree(t));
    }

    // ---------------------------------------------------------------- M13 machinery

    public List<Machine> machines() {
        return ops().allMachines();
    }

    public List<MachineLog> machineLogs(long machineId) {
        return ops().machineLogs(machineId);
    }

    public Result<Machine> save(Machine m) {
        if (blank(m.name)) {
            return Result.fail("Enter a name.");
        }
        if (m.meterHours < 0) {
            return Result.fail("Hour meter cannot be negative.");
        }
        if (m.serviceIntervalHours != null && m.serviceIntervalHours <= 0) {
            return Result.fail("Service interval must be positive.");
        }
        if (m.year != null && (m.year < 1900 || m.year > LocalDate.now().getYear() + 1)) {
            return Result.fail("Check the year of manufacture.");
        }
        m.name = m.name.trim();
        long now = System.currentTimeMillis();
        boolean isNew = m.id == 0;
        if (isNew) {
            m.createdAt = now;
        }
        m.updatedAt = now;
        return persist(m, isNew, "machines", m.name, () -> ops().insertMachine(m), () -> ops().updateMachine(m),
                id -> m.id = id);
    }

    public Result<Void> delete(Machine m) {
        return remove(m, "machines", m.id, m.name, () -> ops().deleteMachine(m));
    }

    /** Saves a log entry and moves the machine's hour meter (and last service) forward when it is newer. */
    public Result<MachineLog> save(MachineLog l) {
        if (!date(l.logDate)) {
            return Result.fail("Date must be YYYY-MM-DD.");
        }
        if (!MACHINE_LOGS.contains(l.logType)) {
            return Result.fail("Choose a record type.");
        }
        if ((l.meterHours != null && l.meterHours < 0) || (l.litres != null && l.litres < 0) || (l.cost != null && l.cost < 0)) {
            return Result.fail("Values cannot be negative.");
        }
        if ("FUEL".equals(l.logType) && l.litres == null) {
            return Result.fail("Enter the litres of fuel.");
        }
        Result<MachineLog> denied = deny(l.id == 0 ? Perm.RECORD_CREATE : Perm.RECORD_EDIT);
        if (denied != null) {
            return denied;
        }
        final Result<MachineLog>[] out = new Result[1];
        db.runInTransaction(() -> {
            boolean isNew = l.id == 0;
            if (isNew) {
                l.createdAt = System.currentTimeMillis();
            }
            out[0] = persist(l, isNew, "machine_logs", l.logType + " " + l.logDate, () -> ops().insertMachineLog(l),
                    () -> ops().updateMachineLog(l), id -> l.id = id);
            Machine m = ops().findMachine(l.machineId);
            if (m != null && l.meterHours != null) {
                boolean changed = false;
                if (l.meterHours > m.meterHours) {
                    m.meterHours = l.meterHours;
                    changed = true;
                }
                if ("SERVICE".equals(l.logType) && (m.lastServiceHours == null || l.meterHours >= m.lastServiceHours)) {
                    m.lastServiceHours = l.meterHours;
                    changed = true;
                }
                if (changed) {
                    m.updatedAt = System.currentTimeMillis();
                    ops().updateMachine(m);
                }
            }
        });
        return out[0];
    }

    public Result<Void> delete(MachineLog l) {
        return remove(l, "machine_logs", l.id, l.logType, () -> ops().deleteMachineLog(l));
    }

    // ---------------------------------------------------------------- M14 drone missions

    public List<DroneMission> missions() {
        return ops().allMissions();
    }

    public Result<DroneMission> save(DroneMission d) {
        if (blank(d.name)) {
            return Result.fail("Enter a mission name.");
        }
        if (d.swathM <= 0 || d.swathM > 50) {
            return Result.fail("Swath width must be 0-50 m.");
        }
        if (d.speedMs <= 0 || d.speedMs > 30) {
            return Result.fail("Speed must be 0-30 m/s.");
        }
        if (d.altitudeM < 0 || d.altitudeM > 500) {
            return Result.fail("Altitude must be 0-500 m; check your local flight rules.");
        }
        if (d.sprayLPerHa < 0 || d.tankL < 0 || d.batteryMin < 0) {
            return Result.fail("Values cannot be negative.");
        }
        if (!optionalDate(d.flownDate)) {
            return Result.fail("Flight date must be YYYY-MM-DD.");
        }
        d.name = d.name.trim();
        long now = System.currentTimeMillis();
        boolean isNew = d.id == 0;
        if (isNew) {
            d.createdAt = now;
        }
        d.updatedAt = now;
        return persist(d, isNew, "drone_missions", d.name, () -> ops().insertMission(d), () -> ops().updateMission(d),
                id -> d.id = id);
    }

    public Result<Void> delete(DroneMission d) {
        return remove(d, "drone_missions", d.id, d.name, () -> ops().deleteMission(d));
    }

    // ---------------------------------------------------------------- M18 training

    public List<TrainingResult> trainingResults() {
        return ops().allTrainingResults();
    }

    /** Any logged-in user may record their own quiz score. */
    public Result<TrainingResult> recordQuiz(String topic, int score, int total) {
        if (!session.isLoggedIn()) {
            return Result.fail("Please log in again.");
        }
        if (total <= 0 || score < 0 || score > total) {
            return Result.fail("Invalid score.");
        }
        TrainingResult r = new TrainingResult();
        r.userId = session.user().id;
        r.username = session.user().username;
        r.topic = topic;
        r.score = score;
        r.total = total;
        r.takenAt = System.currentTimeMillis();
        r.id = ops().insertTrainingResult(r);
        audit.log("CREATE", "training_results", r.id, topic + " " + score + "/" + total);
        return Result.ok(r);
    }
}
