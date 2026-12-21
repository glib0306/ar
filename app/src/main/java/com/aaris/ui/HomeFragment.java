package com.aaris.ui;

import android.content.Context;
import android.content.Intent;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.aaris.R;
import com.aaris.core.Async;
import com.aaris.core.Result;
import com.aaris.core.Services;
import com.aaris.data.entity.AiModel;
import com.aaris.data.entity.BackupRecord;
import com.aaris.data.entity.Farm;
import com.aaris.data.entity.PlantObservation;

import java.util.List;
import java.util.Locale;

/**
 * Dashboard in the layout of the design: banner, the 20-module grid, a sensor strip and the
 * farm overview. Every number shown comes from this phone: the database or its own sensors.
 */
public class HomeFragment extends Fragment implements SensorEventListener {
    private LinearLayout root;
    private SensorManager sensors;
    /** Ambient temperature, relative humidity, light, pressure. */
    private static final int[] SENSOR_TYPES = {Sensor.TYPE_AMBIENT_TEMPERATURE, Sensor.TYPE_RELATIVE_HUMIDITY,
            Sensor.TYPE_LIGHT, Sensor.TYPE_PRESSURE};
    private static final String[] SENSOR_NAMES = {"Temperature", "Humidity", "Light", "Pressure"};
    private static final String[] SENSOR_ICONS = {"🌡️", "💧", "☀️", "🧭"};
    private final String[] sensorValues = new String[4];
    private final TextView[] sensorViews = new TextView[4];

    private static final class Dashboard {
        Farm farm;
        int fields;
        double areaM2;
        int plans;
        int animals;
        int soil;
        int irrigation;
        int observations;
        AiModel model;
        BackupRecord backup;
        List<PlantObservation> recent;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        ScrollView sv = new ScrollView(requireContext());
        root = Ui.column(requireContext(), 0);
        root.setPadding(0, 0, 0, Ui.dp(requireContext(), 16));
        sv.addView(root);
        sensors = (SensorManager) requireContext().getSystemService(Context.SENSOR_SERVICE);
        return sv;
    }

    @Override
    public void onResume() {
        super.onResume();
        for (int type : SENSOR_TYPES) {
            Sensor sensor = sensors == null ? null : sensors.getDefaultSensor(type);
            if (sensor != null) {
                sensors.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL);
            }
        }
        Services s = Services.get();
        Async.call(() -> {
            Dashboard d = new Dashboard();
            d.farm = s.fields.currentFarm();
            d.fields = s.db.farms().countFields();
            d.areaM2 = s.db.farms().totalFieldAreaM2();
            d.plans = s.db.farms().countCropPlans();
            d.animals = s.db.livestock().countActiveAnimals();
            d.soil = s.db.soil().countSamples();
            d.irrigation = s.db.soil().countIrrigation();
            d.observations = s.db.crops().countObservations();
            d.model = s.recognition.activeModel();
            d.backup = s.backup.lastBackup();
            d.recent = s.observations.recent(5);
            return Result.ok(d);
        }, r -> {
            if (r.isOk() && isAdded()) {
                render(r.data);
            }
        });
    }

    @Override
    public void onPause() {
        super.onPause();
        if (sensors != null) {
            sensors.unregisterListener(this);
        }
    }

    @Override
    public void onSensorChanged(SensorEvent e) {
        int i = -1;
        for (int k = 0; k < SENSOR_TYPES.length; k++) {
            if (SENSOR_TYPES[k] == e.sensor.getType()) {
                i = k;
            }
        }
        if (i < 0) {
            return;
        }
        float v = e.values[0];
        switch (i) {
            case 0:
                sensorValues[i] = String.format(Locale.US, "%.1f°C", v);
                break;
            case 1:
                sensorValues[i] = String.format(Locale.US, "%.0f%%", v);
                break;
            case 2:
                sensorValues[i] = String.format(Locale.US, "%.0f lx", v);
                break;
            default:
                sensorValues[i] = String.format(Locale.US, "%.0f hPa", v);
        }
        if (sensorViews[i] != null) {
            sensorViews[i].setText(sensorValues[i]);
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    private static String area(double m2) {
        return m2 >= 10_000 ? String.format(Locale.US, "%.2f ha", m2 / 10_000) : String.format(Locale.US, "%.0f m²", m2);
    }

    private void render(Dashboard d) {
        Context c = requireContext();
        root.removeAllViews();

        root.addView(banner(c, d));

        // Module grid, 4 per row, as on the design dashboard.
        LinearLayout grid = Ui.column(c, 0);
        grid.setPadding(Ui.dp(c, 6), Ui.dp(c, 6), Ui.dp(c, 6), 0);
        LinearLayout row = null;
        for (int i = 0; i < Modules.ALL.size(); i++) {
            if (i % 4 == 0) {
                row = Ui.row(c);
                grid.addView(row);
            }
            row.addView(tile(c, Modules.ALL.get(i)));
        }
        root.addView(grid);

        root.addView(sensorStrip(c));

        LinearLayout overview = Chrome.section(c, "Farm overview");
        LinearLayout row1 = Ui.row(c);
        row1.addView(stat(c, String.valueOf(d.fields), "Fields", FieldsActivity.class));
        row1.addView(stat(c, area(d.areaM2), "Mapped area", FieldsActivity.class));
        row1.addView(stat(c, String.valueOf(d.plans), "Crop plans", CropPlansActivity.class));
        overview.addView(row1);
        LinearLayout row2 = Ui.row(c);
        row2.addView(stat(c, String.valueOf(d.animals), "Animals", LivestockActivity.class));
        row2.addView(stat(c, String.valueOf(d.soil), "Soil samples", SoilActivity.class));
        row2.addView(stat(c, String.valueOf(d.irrigation), "Irrigation", IrrigationActivity.class));
        overview.addView(row2);
        root.addView(overview);

        LinearLayout ai = Chrome.section(c, "AI recognition");
        ai.addView(Chrome.text(c, d.model == null ? "🧠  " + I18n.t("No model installed") : "🧠  " + I18n.t(d.model.name) + " v" + d.model.version,
                14, Chrome.WHITE, true));
        ai.addView(Chrome.text(c, d.model == null ? I18n.t("Import a TensorFlow Lite classifier under My Data > AI models.")
                : String.format(Locale.US, I18n.t("%d classes · runs on the phone's CPU · checksum verified on load"), d.model.outputClasses), 12, Chrome.TEXT_DIM, false));
        root.addView(ai);

        LinearLayout recent = Chrome.section(c, String.format(Locale.US, I18n.t("Recent observations (%d)"), d.observations));
        if (d.recent.isEmpty()) {
            recent.addView(Chrome.text(c, "None yet. Capture one with AI Identify.", 13, Chrome.TEXT_DIM, false));
        }
        for (PlantObservation o : d.recent) {
            recent.addView(Chrome.text(c, "• " + Ui.dateTime(o.createdAt) + " – " + I18n.t(o.category)
                    + (o.title != null ? ": " + o.title : ""), 13, Chrome.WHITE, false));
        }
        recent.addView(Chrome.action(c, "All observations", true, v -> open(ObservationsActivity.class)));
        root.addView(recent);

        LinearLayout backup = Chrome.section(c, "Backup");
        backup.addView(Chrome.text(c, d.backup == null ? "🔒  " + I18n.t("No backup yet") : "🔒  " + I18n.label("Last backup:") + Ui.dateTime(d.backup.createdAt),
                14, Chrome.WHITE, true));
        backup.addView(Chrome.text(c, d.backup == null ? I18n.t("Create an encrypted backup under My Data > Backup and restore.")
                : (d.backup.sizeBytes / 1024) + " KB · AES-256-GCM", 12, Chrome.TEXT_DIM, false));
        root.addView(backup);
    }

    /** Field illustration with live facts from this farm on top. */
    private View banner(Context c, Dashboard d) {
        FrameLayout frame = new FrameLayout(c);
        ImageView art = new ImageView(c);
        art.setImageResource(R.drawable.banner_field);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        frame.addView(art, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 170)));

        LinearLayout facts = Ui.column(c, 0);
        String farmName = d.farm == null ? "My farm" : d.farm.name;
        facts.addView(fact(c, "🌾  " + farmName));
        facts.addView(fact(c, "📍  " + String.format(java.util.Locale.US, I18n.t("%d fields · %s"), d.fields, area(d.areaM2))));
        PlantObservation last = d.recent.isEmpty() ? null : d.recent.get(0);
        facts.addView(fact(c, last == null ? "🧠  " + I18n.t(d.model == null ? "No AI model yet" : d.model.name)
                : "🌿  " + String.format(I18n.t("Last: %s"), last.title != null ? last.title : last.category)));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.END);
        lp.setMargins(0, 0, Ui.dp(c, 10), Ui.dp(c, 10));
        frame.addView(facts, lp);
        return frame;
    }

    private TextView fact(Context c, String s) {
        TextView t = Chrome.text(c, s, 12, Chrome.WHITE, true);
        t.setBackgroundResource(R.drawable.bg_overlay);
        t.setPadding(Ui.dp(c, 10), Ui.dp(c, 4), Ui.dp(c, 10), Ui.dp(c, 4));
        t.setMaxWidth(Ui.dp(c, 230));
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(c, 4);
        lp.gravity = Gravity.END;
        t.setLayoutParams(lp);
        return t;
    }

    private View tile(Context c, Modules.Module m) {
        LinearLayout inner = Ui.column(c, 0);
        inner.setGravity(Gravity.CENTER_HORIZONTAL);
        inner.setBackgroundResource(R.drawable.bg_tab_off);
        inner.setPadding(Ui.dp(c, 4), Ui.dp(c, 10), Ui.dp(c, 4), Ui.dp(c, 10));
        TextView icon = Chrome.text(c, m.emoji, 30, Chrome.WHITE, false);
        icon.setGravity(Gravity.CENTER);
        inner.addView(icon);
        TextView code = Chrome.text(c, m.code, 11, m.planned() ? Chrome.AMBER : Chrome.GLOW, true);
        code.setGravity(Gravity.CENTER);
        inner.addView(code);
        TextView name = Chrome.text(c, I18n.t(shortName(m.name)), 11.5f, Chrome.WHITE, false);
        name.setGravity(Gravity.CENTER);
        name.setMaxLines(2);
        name.setMinLines(2);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        inner.addView(name);
        inner.setOnClickListener(v -> startActivity(ModuleActivity.intent(c, m.code)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        int mg = Ui.dp(c, 1);
        lp.setMargins(mg, mg, mg, mg);
        inner.setLayoutParams(lp);
        return inner;
    }

    /** Dashboard tiles use the shorter names of the design dashboard. */
    private static String shortName(String name) {
        switch (name) {
            case "Weed Identification & Management AR":
                return "Weed Management";
            case "Plant Disease Treatment & IPM":
                return "Disease Treatment";
            case "3D Agricultural Modeling & Simulation":
                return "3D Modeling & Simulation";
            case "Agricultural Knowledge & Database Center":
                return "Knowledge & Database";
            default:
                break;
        }
        return name.replace(" & AR", "").replace(" AR Intelligence", " Intelligence").replace(" AR Management", " Management")
                .replace(" AR Designer", " Designer").replace(" AR", "").replace("Agricultural ", "Agri ");
    }

    private View sensorStrip(Context c) {
        LinearLayout box = Chrome.section(c, null);
        LinearLayout row = Ui.row(c);
        for (int i = 0; i < SENSOR_TYPES.length; i++) {
            boolean present = sensors != null && sensors.getDefaultSensor(SENSOR_TYPES[i]) != null;
            LinearLayout cell = Ui.row(c);
            cell.setGravity(Gravity.CENTER_VERTICAL);
            cell.addView(Chrome.text(c, SENSOR_ICONS[i], 20, Chrome.WHITE, false));
            LinearLayout col = Ui.column(c, 0);
            col.setPadding(Ui.dp(c, 4), 0, 0, 0);
            col.addView(Chrome.text(c, SENSOR_NAMES[i], 10, Chrome.TEXT_DIM, false));
            TextView v = Chrome.text(c, present ? (sensorValues[i] == null ? "…" : sensorValues[i]) : "—", 15, Chrome.WHITE, true);
            sensorViews[i] = v;
            col.addView(v);
            cell.addView(col);
            row.addView(cell, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        box.addView(row);
        box.addView(Chrome.text(c, "Phone sensors. A dash means this phone has no such sensor. Bluetooth climate "
                + "sensors: Farm Management, then Bluetooth sensors.", 10.5f, Chrome.TEXT_DIM, false));
        return box;
    }

    private View stat(Context c, String value, String caption, Class<?> target) {
        LinearLayout cell = Ui.column(c, 0);
        cell.setBackgroundResource(R.drawable.bg_tab_off);
        cell.setPadding(Ui.dp(c, 10), Ui.dp(c, 10), Ui.dp(c, 10), Ui.dp(c, 10));
        TextView v = Chrome.text(c, value, 19, Chrome.GLOW, true);
        Chrome.glow(v);
        cell.addView(v);
        cell.addView(Chrome.text(c, caption, 11, Chrome.TEXT_DIM, false));
        cell.setOnClickListener(x -> open(target));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        int m = Ui.dp(c, 2);
        lp.setMargins(m, m, m, m);
        cell.setLayoutParams(lp);
        return cell;
    }

    private void open(Class<?> cls) {
        startActivity(new Intent(requireContext(), cls));
    }
}
