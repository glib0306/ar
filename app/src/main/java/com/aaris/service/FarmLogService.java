package com.aaris.service;

import com.aaris.ui.I18n;
import com.aaris.core.Perm;
import com.aaris.core.Result;
import com.aaris.core.Session;
import com.aaris.data.AppDatabase;
import com.aaris.data.dao.LogDao;
import com.aaris.data.entity.CommunityNote;
import com.aaris.data.entity.EnvReading;
import com.aaris.data.entity.FarmTask;
import com.aaris.data.entity.MediaItem;
import com.aaris.data.entity.PriceRecord;
import com.aaris.data.entity.SensorDevice;
import com.aaris.data.entity.SprayRecord;
import com.aaris.data.entity.User;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.function.LongConsumer;

/**
 * Day-to-day farm logs: tasks, spray records, market prices, climate readings, community notes
 * and the media library. Every change is permission-checked, validated and audited.
 */
public final class FarmLogService extends BaseService {
    public static final List<String> TASK_STATUS = Arrays.asList("OPEN", "IN_PROGRESS", "DONE");
    public static final List<String> PRIORITY = Arrays.asList("LOW", "NORMAL", "HIGH");
    public static final List<String> SPRAY_KINDS = Arrays.asList("INSECTICIDE", "FUNGICIDE", "HERBICIDE", "BIOLOGICAL",
            "FOLIAR_FEED", "OTHER");

    public FarmLogService(AppDatabase db, Session session, AuditService audit) {
        super(db, session, audit);
    }

    private LogDao logs() {
        return db.logs();
    }

    private static boolean date(String d) {
        return d != null && LivestockService.DATE.matcher(d.trim()).matches();
    }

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

    private Result<Void> remove(String table, long id, String label, Runnable delete) {
        Result<Void> denied = deny(Perm.RECORD_DELETE);
        if (denied != null) {
            return denied;
        }
        delete.run();
        audit.log("DELETE", table, id, label);
        return Result.ok(null);
    }

    // ---------------------------------------------------------------- tasks

    public List<FarmTask> tasks() {
        return logs().allTasks();
    }

    public int openTasks() {
        return logs().countOpenTasks();
    }

    public int overdueTasks() {
        return logs().countOverdueTasks(LocalDate.now().toString());
    }

    public Result<FarmTask> save(FarmTask t) {
        if (blank(t.title)) {
            return Result.fail("Enter what has to be done.");
        }
        if (!blank(t.dueDate) && !date(t.dueDate)) {
            return Result.fail("Due date must be YYYY-MM-DD.");
        }
        if (!TASK_STATUS.contains(t.status) || !PRIORITY.contains(t.priority)) {
            return Result.fail("Choose a status and priority.");
        }
        t.title = t.title.trim();
        t.dueDate = trimOrNull(t.dueDate);
        long now = System.currentTimeMillis();
        boolean isNew = t.id == 0;
        if (isNew) {
            t.createdAt = now;
        }
        t.updatedAt = now;
        return persist(t, isNew, "farm_tasks", t.title, () -> logs().insertTask(t), () -> logs().updateTask(t), id -> t.id = id);
    }

    public Result<Void> delete(FarmTask t) {
        return remove("farm_tasks", t.id, t.title, () -> logs().deleteTask(t));
    }

    // ---------------------------------------------------------------- sprays

    public List<SprayRecord> sprays() {
        return logs().allSprays();
    }

    /** First day the crop may be harvested after this spray (spray date + PHI), or null without a PHI. */
    public static LocalDate safeHarvestDate(SprayRecord r) {
        if (r.phiDays == null || !LivestockService.DATE.matcher(r.sprayDate).matches()) {
            return null;
        }
        return LocalDate.parse(r.sprayDate).plusDays(r.phiDays);
    }

    public Result<SprayRecord> save(SprayRecord r) {
        if (!date(r.sprayDate)) {
            return Result.fail("Spray date must be YYYY-MM-DD.");
        }
        if (blank(r.product)) {
            return Result.fail("Enter the product.");
        }
        if (!SPRAY_KINDS.contains(r.kind)) {
            return Result.fail("Choose the product type.");
        }
        if ((r.rate != null && r.rate <= 0) || (r.waterLPerHa != null && r.waterLPerHa <= 0)) {
            return Result.fail("Rates must be above zero.");
        }
        if ((r.phiDays != null && (r.phiDays < 0 || r.phiDays > 365)) || (r.reiHours != null && (r.reiHours < 0 || r.reiHours > 720))) {
            return Result.fail("PHI must be 0-365 days and REI 0-720 hours.");
        }
        r.product = r.product.trim();
        boolean isNew = r.id == 0;
        if (isNew) {
            r.createdAt = System.currentTimeMillis();
        }
        return persist(r, isNew, "spray_records", r.product + " " + r.sprayDate, () -> logs().insertSpray(r),
                () -> logs().updateSpray(r), id -> r.id = id);
    }

    public Result<Void> delete(SprayRecord r) {
        return remove("spray_records", r.id, r.product, () -> logs().deleteSpray(r));
    }

    // ---------------------------------------------------------------- prices

    public List<PriceRecord> prices() {
        return logs().allPrices();
    }

    public Result<PriceRecord> save(PriceRecord p) {
        if (!date(p.priceDate)) {
            return Result.fail("Date must be YYYY-MM-DD.");
        }
        if (blank(p.product) || blank(p.unit)) {
            return Result.fail("Enter the product and unit.");
        }
        if (p.price <= 0) {
            return Result.fail("Price must be above zero.");
        }
        p.product = p.product.trim();
        p.unit = p.unit.trim();
        boolean isNew = p.id == 0;
        if (isNew) {
            p.createdAt = System.currentTimeMillis();
        }
        return persist(p, isNew, "price_records", p.product, () -> logs().insertPrice(p), () -> logs().updatePrice(p),
                id -> p.id = id);
    }

    public Result<Void> delete(PriceRecord p) {
        return remove("price_records", p.id, p.product, () -> logs().deletePrice(p));
    }

    // ---------------------------------------------------------------- climate readings

    public List<EnvReading> readings(String site) {
        return logs().readings(site);
    }

    public Result<EnvReading> save(EnvReading r) {
        String invalid = invalid(r);
        if (invalid != null) {
            return Result.fail(invalid);
        }
        boolean isNew = r.id == 0;
        if (r.takenAt == 0) {
            r.takenAt = System.currentTimeMillis();
        }
        return persist(r, isNew, "env_readings", r.site, () -> logs().insertReading(r), () -> logs().updateReading(r),
                id -> r.id = id);
    }

    /** Why a climate reading cannot be saved, or null when it is valid. */
    private static String invalid(EnvReading r) {
        if (blank(r.site)) {
            return "Missing site.";
        }
        if (r.tempC == null && r.humidityPct == null && r.co2Ppm == null && r.lightLux == null && r.soilMoisturePct == null
                && r.ec == null && r.ph == null && blank(r.action)) {
            return "Enter at least one reading or an action.";
        }
        if ((r.humidityPct != null && (r.humidityPct < 0 || r.humidityPct > 100))
                || (r.soilMoisturePct != null && (r.soilMoisturePct < 0 || r.soilMoisturePct > 100))) {
            return "Humidity and soil moisture are 0-100 %.";
        }
        if (r.ph != null && (r.ph < 0 || r.ph > 14)) {
            return "pH must be 0-14.";
        }
        if (r.tempC != null && (r.tempC < -40 || r.tempC > 70)) {
            return "Temperature must be -40 to 70 °C.";
        }
        return null;
    }

    public Result<Void> delete(EnvReading r) {
        return remove("env_readings", r.id, r.site, () -> logs().deleteReading(r));
    }

    /** Parses "YYYY-MM-DD HH:MM" in the phone's time zone. */
    public static Long parseDateTime(String s) {
        try {
            return LocalDateTime.parse(s.trim().replace(' ', 'T')).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        } catch (Exception e) {
            return null;
        }
    }

    // ---------------------------------------------------------------- Bluetooth sensors (FR-007)

    /** Climate-log sites a sensor can be placed at (the same sites as the climate log screens). */
    public static final List<String> SITES = Arrays.asList("Greenhouse", "Vertical farm", "Poultry house", "Irrigation");

    public List<SensorDevice> sensors() {
        return logs().allSensors();
    }

    public Result<SensorDevice> save(SensorDevice d) {
        if (blank(d.address)) {
            return Result.fail("Missing sensor address.");
        }
        if (d.site == null || !SITES.contains(d.site)) {
            return Result.fail("Choose where the sensor is placed.");
        }
        if (d.logEveryMin < 0 || d.logEveryMin > 1440) {
            return Result.fail("Log interval must be 0-1440 minutes.");
        }
        d.address = d.address.trim().toUpperCase(java.util.Locale.ROOT);
        d.name = blank(d.name) ? d.address : d.name.trim();
        boolean isNew = d.id == 0;
        if (isNew) {
            if (logs().sensorByAddress(d.address) != null) {
                return Result.fail("This sensor is already added.");
            }
            d.createdAt = System.currentTimeMillis();
        }
        return persist(d, isNew, "sensor_devices", d.name, () -> logs().insertSensor(d), () -> logs().updateSensor(d),
                id -> d.id = id);
    }

    public Result<Void> delete(SensorDevice d) {
        return remove("sensor_devices", d.id, d.name, () -> logs().deleteSensor(d));
    }

    /** Writes a sensor's broadcast values into its site's climate log. */
    public Result<EnvReading> logFromSensor(SensorDevice d, com.aaris.core.BleSensorFormats.Reading v) {
        if (v == null || !v.hasClimate()) {
            return Result.fail("The sensor sent no climate values.");
        }
        EnvReading r = reading(d, v);
        Result<EnvReading> saved = save(r);
        if (saved.isOk()) {
            d.lastLoggedAt = r.takenAt;
            logs().updateSensor(d);
        }
        return saved;
    }

    /** Audit name for entries the app writes on its own, with nobody logged in. */
    public static final String SYSTEM_ACTOR = "system (background sensor logging)";

    /**
     * Background sensor logging (SensorLogWorker): nobody is logged in, so there is no session to
     * check. A user with permission to create records switched it on (audited in setBackgroundLogging);
     * entries are audited under {@link #SYSTEM_ACTOR}.
     */
    public Result<EnvReading> logFromSensorInBackground(SensorDevice d, com.aaris.core.BleSensorFormats.Reading v) {
        if (v == null || !v.hasClimate()) {
            return Result.fail("The sensor sent no climate values.");
        }
        EnvReading r = reading(d, v);
        r.notes = r.notes + I18n.t(", logged in the background");
        String invalid = invalid(r);
        if (invalid != null) {
            d.lastLoggedAt = r.takenAt;   // wait a full interval before trying again
            logs().updateSensor(d);
            return Result.fail(invalid);
        }
        try {
            r.id = logs().insertReading(r);
            d.lastLoggedAt = r.takenAt;
            logs().updateSensor(d);
            audit.logAs(null, SYSTEM_ACTOR, "CREATE", "env_readings", r.id, r.site);
            return Result.ok(r);
        } catch (Exception e) {
            return Result.fail(String.format(Locale.US, I18n.t("Could not save: %s"), e.getMessage()));
        }
    }

    /** Settings key: whether SensorLogWorker logs added sensors while the app is closed. */
    public static final String BACKGROUND_KEY = "sensors.background_logging";

    public boolean backgroundLogging(SettingsService settings) {
        return "1".equals(settings.get(BACKGROUND_KEY, "0"));
    }

    /** Switches background logging on or off. Needs permission to create records; audited. */
    public Result<Void> setBackgroundLogging(SettingsService settings, boolean on) {
        Result<Void> denied = deny(Perm.RECORD_CREATE);
        if (denied != null) {
            return denied;
        }
        settings.put(BACKGROUND_KEY, on ? "1" : "0");
        audit.log(on ? "ENABLE_BACKGROUND_SENSOR_LOGGING" : "DISABLE_BACKGROUND_SENSOR_LOGGING", "settings", null, null);
        return Result.ok(null);
    }

    private static EnvReading reading(SensorDevice d, com.aaris.core.BleSensorFormats.Reading v) {
        EnvReading r = new EnvReading();
        r.site = d.site;
        r.takenAt = System.currentTimeMillis();
        r.tempC = v.tempC;
        r.humidityPct = v.humidityPct;
        r.co2Ppm = v.co2Ppm;
        r.lightLux = v.lightLux;
        r.soilMoisturePct = v.moisturePct;
        r.ec = v.conductivityUs == null ? null : v.conductivityUs / 1000.0;   // µS/cm to mS/cm, as in the log
        r.notes = String.format(Locale.US, I18n.t("Bluetooth sensor %s"), d.name)
                + (v.batteryPct == null ? "" : String.format(Locale.US, I18n.t(" (battery %d %%)"), v.batteryPct));
        return r;
    }

    // ---------------------------------------------------------------- community notes

    public List<CommunityNote> topics() {
        return logs().topics();
    }

    public List<CommunityNote> replies(long parentId) {
        return logs().replies(parentId);
    }

    public int replyCount(long parentId) {
        return logs().countReplies(parentId);
    }

    public Result<CommunityNote> post(String topic, String text, Long parentId) {
        Result<CommunityNote> denied = deny(Perm.RECORD_CREATE);
        if (denied != null) {
            return denied;
        }
        if (blank(text)) {
            return Result.fail("Write something first.");
        }
        if (text.trim().length() > 4000) {
            return Result.fail("Keep a note under 4000 characters.");
        }
        User u = session.user();
        CommunityNote n = new CommunityNote();
        n.parentId = parentId;
        n.topic = blank(topic) ? "General" : topic.trim();
        n.text = text.trim();
        n.author = u == null ? "unknown" : u.username;
        n.createdAt = System.currentTimeMillis();
        n.id = logs().insertNote(n);
        audit.log("CREATE", "community_notes", n.id, n.topic);
        return Result.ok(n);
    }

    /** Authors may delete their own notes; users with delete permission may delete any. */
    public Result<Void> delete(CommunityNote n) {
        User u = session.user();
        boolean own = u != null && u.username.equals(n.author);
        if (!own && !session.has(Perm.RECORD_DELETE)) {
            return Result.fail("You can only delete your own notes.");
        }
        db.runInTransaction(() -> {
            logs().deleteReplies(n.id);
            logs().deleteNote(n);
        });
        audit.log("DELETE", "community_notes", n.id, n.topic);
        return Result.ok(null);
    }

    // ---------------------------------------------------------------- media library

    public List<MediaItem> media() {
        return logs().allMedia();
    }

    public Result<MediaItem> save(MediaItem m) {
        if (blank(m.title) || blank(m.uri)) {
            return Result.fail("Enter a title and choose a file.");
        }
        m.title = m.title.trim();
        m.category = blank(m.category) ? "General" : m.category.trim();
        boolean isNew = m.id == 0;
        if (isNew) {
            m.createdAt = System.currentTimeMillis();
        }
        return persist(m, isNew, "media_items", m.title, () -> logs().insertMedia(m), () -> logs().updateMedia(m),
                id -> m.id = id);
    }

    public Result<Void> delete(MediaItem m) {
        return remove("media_items", m.id, m.title, () -> logs().deleteMedia(m));
    }
}
