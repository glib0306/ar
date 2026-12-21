package com.aaris.ui;

import android.Manifest;
import android.location.Location;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;

import com.aaris.core.Result;
import com.aaris.data.entity.Field;
import com.aaris.gis.GeoUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Creates or edits a field boundary by walking it with GPS or typing coordinates, and shows
 * the computed area and perimeter with the measurement's accuracy limits (M20, FR-006).
 */
public class FieldEditorActivity extends BaseActivity {
    public static final String EXTRA_FIELD_ID = "field_id";

    private final List<double[]> ring = new ArrayList<>();
    private Long fieldId;
    private String method = "MANUAL";
    private boolean usedGps;
    private Form form;
    private BoundaryView map;
    private TextView gpsStatus;
    private TextView stats;
    private LocationTracker tracker;

    private final ActivityResultLauncher<String> locationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    startGps();
                } else {
                    gpsStatus.setText("Location permission denied. You can still enter coordinates manually.");
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (redirected) {
            return;
        }
        setTitle("Field boundary");
        tracker = new LocationTracker(this);
        ScrollView sv = new ScrollView(this);
        LinearLayout root = Ui.column(this, 12);
        sv.addView(root);
        form = new Form(this).text("name", "Field name", true).multiline("notes", "Notes");
        root.addView(form.container());
        map = new BoundaryView(this);
        root.addView(map, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 280)));
        stats = Ui.text(this, "", com.google.android.material.R.attr.textAppearanceTitleMedium);
        root.addView(stats);
        gpsStatus = Ui.body(this, "");
        root.addView(gpsStatus);
        root.addView(Ui.button(this, "Add point at my GPS position", v -> addGpsPoint()));
        root.addView(Ui.tonalButton(this, "Add point by coordinates", v -> addManualPoint()));
        root.addView(Ui.tonalButton(this, "Remove last point", v -> {
            if (!ring.isEmpty()) {
                ring.remove(ring.size() - 1);
                refresh();
            }
        }));
        root.addView(Ui.button(this, "Save field", v -> save()));
        setContentView(sv);

        long id = getIntent().getLongExtra(EXTRA_FIELD_ID, -1);
        if (id > 0) {
            fieldId = id;
            call(() -> {
                Field f = s.fields.field(id);
                if (f == null) {
                    return Result.fail("Field not found.");
                }
                ring.addAll(s.fields.boundary(id));
                return Result.ok(f);
            }, f -> {
                form.set("name", f.name).set("notes", f.notes);
                method = f.measurementMethod == null ? "MANUAL" : f.measurementMethod;
                refresh();
            });
        }
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (tracker == null) {
            return;
        }
        if (tracker.hasPermission()) {
            startGps();
        } else {
            locationPermission.launch(Manifest.permission.ACCESS_FINE_LOCATION);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (tracker != null) {
            tracker.stop();
        }
    }

    private void startGps() {
        if (!tracker.enabled()) {
            gpsStatus.setText("GPS is switched off. Turn on Location to walk the boundary.");
        } else {
            gpsStatus.setText("Waiting for GPS fix… (works offline; needs open sky)");
        }
        tracker.start(this::showFix);
        if (tracker.last() != null) {
            showFix(tracker.last());
        }
    }

    private void showFix(Location l) {
        gpsStatus.setText(String.format(Locale.US, I18n.t("GPS: %.6f, %.6f  ±%.0f m (%s)"),
                l.getLatitude(), l.getLongitude(), l.getAccuracy(), l.getProvider()));
    }

    private void addGpsPoint() {
        Location l = tracker.last();
        if (l == null) {
            toast("No GPS fix yet. Wait for a position, or add the point by coordinates.");
            return;
        }
        if (l.getAccuracy() > 20) {
            toast(String.format(Locale.US, I18n.t("Low accuracy (±%.0f m). Point added; consider waiting for a better fix."), l.getAccuracy()));
        }
        ring.add(new double[]{l.getLatitude(), l.getLongitude(), l.getAccuracy()});
        usedGps = true;
        refresh();
    }

    private void addManualPoint() {
        Form f = new Form(this).signedDecimal("lat", "Latitude (decimal degrees)", true)
                .signedDecimal("lon", "Longitude (decimal degrees)", true);
        AlertDialog d = new AppDialog(this).setTitle("Add point").setView(f.view())
                .setPositiveButton("Add", null).setNegativeButton("Cancel", null).create();
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String err = f.validate();
            if (err != null) {
                toast(err);
                return;
            }
            double lat = f.dbl("lat");
            double lon = f.dbl("lon");
            if (!GeoUtils.isValidLatLon(lat, lon)) {
                toast("Latitude must be -90..90 and longitude -180..180.");
                return;
            }
            ring.add(new double[]{lat, lon, Double.NaN});
            refresh();
            d.dismiss();
        }));
        d.show();
    }

    private void refresh() {
        map.setPoints(ring);
        if (ring.size() < 3) {
            stats.setText(String.format(Locale.US, I18n.t("%d point(s). Add at least 3 to compute an area."), ring.size()));
            return;
        }
        double worst = 0;
        for (double[] p : ring) {
            if (p.length > 2 && !Double.isNaN(p[2])) {
                worst = Math.max(worst, p[2]);
            }
        }
        String acc = worst > 0
                ? String.format(Locale.US, I18n.t("\nGPS points accurate to ±%.0f m. Phone GPS limits area accuracy; "
                + "use an external GNSS/RTK receiver for survey-grade results."), worst) : "";
        stats.setText(String.format(Locale.US, I18n.t("%d points · Area %s · Perimeter %.1f m%s"),
                ring.size(), GeoUtils.formatArea(GeoUtils.areaM2(ring)), GeoUtils.perimeterM(ring), acc));
    }

    private void save() {
        String err = form.validate();
        if (err != null) {
            toast(err);
            return;
        }
        String m = usedGps ? "GPS_WALK" : method;
        List<double[]> copy = new ArrayList<>(ring);
        call(() -> s.fields.saveField(fieldId, form.str("name"), form.str("notes"), m, copy), f -> {
            toast(String.format(Locale.US, I18n.t("Saved %s: %s"), f.name, GeoUtils.formatArea(f.areaM2)));
            finish();
        });
    }
}
