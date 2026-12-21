package com.aaris.ui;

import android.content.Context;
import android.content.Intent;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

import com.aaris.agro.FarmCalc;
import com.aaris.core.Result;
import com.aaris.data.entity.EnvReading;
import com.aaris.service.FarmLogService;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Climate and water readings for one site, with the action taken: the monitoring and manual
 * control log of greenhouses (M04), vertical farms (M05), poultry houses (M07) and irrigation (M09).
 * The phone's own sensors pre-fill a new reading where it has them; field sensors arrive with
 * hardware integration.
 */
public class EnvLogActivity extends RecordListActivity<EnvReading> implements SensorEventListener {
    public static final String EXTRA_SITE = "site";

    /** Comfortable ranges per site: temperature, humidity, CO₂ maximum, soil moisture minimum. */
    static final class Limits {
        final String module;
        final double tMin;
        final double tMax;
        final double rhMin;
        final double rhMax;
        final double co2Max;
        final double soilMin;

        Limits(String module, double tMin, double tMax, double rhMin, double rhMax, double co2Max, double soilMin) {
            this.module = module;
            this.tMin = tMin;
            this.tMax = tMax;
            this.rhMin = rhMin;
            this.rhMax = rhMax;
            this.co2Max = co2Max;
            this.soilMin = soilMin;
        }
    }

    static Limits limits(String site) {
        switch (site) {
            case "Vertical farm":
                return new Limits("M05", 18, 26, 50, 75, 1500, 0);
            case "Poultry house":
                return new Limits("M07", 18, 30, 50, 70, 3000, 0);
            case "Irrigation":
                return new Limits("M09", -40, 70, 0, 100, 100000, 30);
            default:
                return new Limits("M04", 15, 30, 50, 85, 1500, 0);
        }
    }

    @Override
    public boolean onCreateOptionsMenu(android.view.Menu menu) {
        menu.add(0, 1, 0, "Bluetooth sensors").setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_IF_ROOM);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(android.view.MenuItem item) {
        if (item.getItemId() == 1) {
            startActivity(new Intent(this, SensorsActivity.class));
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    public static Intent intent(Context c, String site) {
        return new Intent(c, EnvLogActivity.class).putExtra(EXTRA_SITE, site);
    }

    private String site = "Greenhouse";
    private Limits lim = limits(site);
    private SensorManager sensors;
    private Float phoneTemp;
    private Float phoneRh;
    private Float phoneLux;

    @Override
    protected String moduleCode() {
        String extra = getIntent().getStringExtra(EXTRA_SITE);
        return limits(extra == null ? "Greenhouse" : extra).module;
    }

    @Override
    protected String screenTitle() {
        String extra = getIntent().getStringExtra(EXTRA_SITE);
        return String.format(Locale.US, I18n.t("%s climate log"), I18n.t(extra == null ? "Greenhouse" : extra));
    }

    @Override
    protected void prepare() {
        String extra = getIntent().getStringExtra(EXTRA_SITE);
        if (extra != null) {
            site = extra;
        }
        lim = limits(site);
    }

    @Override
    protected void onResume() {
        super.onResume();
        sensors = (SensorManager) getSystemService(SENSOR_SERVICE);
        if (sensors != null) {
            for (int type : new int[]{Sensor.TYPE_AMBIENT_TEMPERATURE, Sensor.TYPE_RELATIVE_HUMIDITY, Sensor.TYPE_LIGHT}) {
                Sensor sensor = sensors.getDefaultSensor(type);
                if (sensor != null) {
                    sensors.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL);
                }
            }
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (sensors != null) {
            sensors.unregisterListener(this);
        }
    }

    @Override
    public void onSensorChanged(SensorEvent e) {
        switch (e.sensor.getType()) {
            case Sensor.TYPE_AMBIENT_TEMPERATURE:
                phoneTemp = e.values[0];
                break;
            case Sensor.TYPE_RELATIVE_HUMIDITY:
                phoneRh = e.values[0];
                break;
            case Sensor.TYPE_LIGHT:
                phoneLux = e.values[0];
                break;
            default:
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    @Override
    protected List<EnvReading> load() {
        return s.logs.readings(site);
    }

    /** Problems in one reading, compared with the site's comfortable ranges. */
    List<String> flags(EnvReading r) {
        List<String> out = new ArrayList<>();
        if (r.tempC != null && r.tempC < lim.tMin) {
            out.add(I18n.t("too cold"));
        }
        if (r.tempC != null && r.tempC > lim.tMax) {
            out.add(I18n.t("too hot"));
        }
        if (r.humidityPct != null && r.humidityPct < lim.rhMin) {
            out.add(I18n.t("too dry"));
        }
        if (r.humidityPct != null && r.humidityPct > lim.rhMax) {
            out.add(I18n.t("too humid"));
        }
        if (r.co2Ppm != null && r.co2Ppm > lim.co2Max) {
            out.add(I18n.t("CO₂ high, ventilate"));
        }
        if (r.soilMoisturePct != null && r.soilMoisturePct < lim.soilMin) {
            out.add(I18n.t("soil dry, irrigate"));
        }
        if (r.ph != null && ("Vertical farm".equals(site) ? (r.ph < 5.5 || r.ph > 6.5) : (r.ph < 5.5 || r.ph > 8))) {
            out.add(I18n.t("pH out of range"));
        }
        return out;
    }

    @Override
    protected void onLoaded(List<EnvReading> items) {
        header.setVisibility(android.view.View.VISIBLE);
        String ranges = "Irrigation".equals(site)
                ? String.format(Locale.US, I18n.t("Target: soil moisture above %s %%"), Ui.num(lim.soilMin))
                : String.format(Locale.US, I18n.t("Target: %s-%s °C, %s-%s %% humidity"),
                        Ui.num(lim.tMin), Ui.num(lim.tMax), Ui.num(lim.rhMin), Ui.num(lim.rhMax));
        if (items.isEmpty()) {
            header.setText(I18n.t("Record readings and what you did about them (vents, heater, pump).") + " " + ranges + ".");
            return;
        }
        EnvReading last = items.get(0);
        List<String> f = flags(last);
        header.setText(String.format(Locale.US, I18n.t("Latest %s: %s."), Ui.dateTime(last.takenAt),
                f.isEmpty() ? I18n.t("within range") : String.join(", ", f)) + " " + ranges + ".");
    }

    @Override
    protected String title(EnvReading r) {
        List<String> f = flags(r);
        return (f.isEmpty() ? "" : "⚠ ") + Ui.dateTime(r.takenAt) + (f.isEmpty() ? "" : " · " + String.join(", ", f));
    }

    @Override
    protected String subtitle(EnvReading r) {
        List<String> p = new ArrayList<>();
        if (r.tempC != null) {
            p.add(Ui.num(r.tempC) + " °C");
        }
        if (r.humidityPct != null) {
            p.add(Ui.num(r.humidityPct) + " % RH");
        }
        if (r.tempC != null && r.humidityPct != null) {
            p.add(String.format(Locale.US, "VPD %.2f kPa", FarmCalc.vpdKpa(r.tempC, r.humidityPct)));
        }
        if (r.co2Ppm != null) {
            p.add(Ui.num(r.co2Ppm) + " ppm CO₂");
        }
        if (r.lightLux != null) {
            p.add(Ui.num(r.lightLux) + " lx");
        }
        if (r.soilMoisturePct != null) {
            p.add(String.format(Locale.US, I18n.t("soil %s %%"), Ui.num(r.soilMoisturePct)));
        }
        if (r.ec != null) {
            p.add("EC " + Ui.num(r.ec));
        }
        if (r.ph != null) {
            p.add("pH " + Ui.num(r.ph));
        }
        if (r.action != null) {
            p.add(I18n.label("action:") + r.action);
        }
        if (r.notes != null) {
            p.add(r.notes);
        }
        return String.join(" · ", p);
    }

    @Override
    protected Form buildForm(EnvReading r) {
        Form f = new Form(this)
                .text("when", "Taken at (YYYY-MM-DD HH:MM)", true)
                .signedDecimal("t", "Temperature (°C)", false)
                .decimal("rh", "Humidity (%)", false);
        if (!"Irrigation".equals(site)) {
            f.decimal("co2", "CO₂ (ppm)", false).decimal("lux", "Light (lux)", false);
        }
        if ("Irrigation".equals(site) || "Greenhouse".equals(site)) {
            f.decimal("soil", "Soil moisture (% of available water)", false);
        }
        if (!"Poultry house".equals(site)) {
            f.decimal("ec", "EC (mS/cm)", false).decimal("ph", "pH", false);
        }
        f.text("action", "Action taken (vents opened, pump on 30 min ...)", false).multiline("notes", "Notes");
        if (r != null) {
            f.set("when", Ui.isoDateTime(r.takenAt)).set("t", r.tempC).set("rh", r.humidityPct).set("co2", r.co2Ppm)
                    .set("lux", r.lightLux).set("soil", r.soilMoisturePct).set("ec", r.ec).set("ph", r.ph)
                    .set("action", r.action).set("notes", r.notes);
        } else {
            f.set("when", Ui.isoDateTime(System.currentTimeMillis()));
            if (phoneTemp != null) {
                f.set("t", Math.round(phoneTemp * 10) / 10.0);
            }
            if (phoneRh != null) {
                f.set("rh", (double) Math.round(phoneRh));
            }
            if (phoneLux != null) {
                f.set("lux", (double) Math.round(phoneLux));
            }
            if (phoneTemp != null || phoneRh != null || phoneLux != null) {
                f.note("Values from this phone's sensors are filled in. Replace them with your meter's readings if you have one.");
            }
        }
        return f;
    }

    private static Double opt(Form f, String key) {
        try {
            return f.dbl(key);
        } catch (RuntimeException e) {
            return null;
        }
    }

    @Override
    protected Result<?> save(Form f, EnvReading existing) {
        Long when = FarmLogService.parseDateTime(f.str("when"));
        if (when == null) {
            return Result.fail("Time must be YYYY-MM-DD HH:MM.");
        }
        EnvReading r = existing == null ? new EnvReading() : existing;
        r.site = site;
        r.takenAt = when;
        r.tempC = opt(f, "t");
        r.humidityPct = opt(f, "rh");
        r.co2Ppm = opt(f, "co2");
        r.lightLux = opt(f, "lux");
        r.soilMoisturePct = opt(f, "soil");
        r.ec = opt(f, "ec");
        r.ph = opt(f, "ph");
        r.action = f.str("action");
        r.notes = f.str("notes");
        return s.logs.save(r);
    }

    @Override
    protected Result<?> delete(EnvReading r) {
        return s.logs.delete(r);
    }
}
