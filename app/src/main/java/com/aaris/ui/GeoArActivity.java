package com.aaris.ui;

import android.Manifest;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.hardware.GeomagneticField;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.location.Location;
import android.os.Bundle;
import android.util.SizeF;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import com.aaris.core.Result;
import com.aaris.data.entity.DroneMission;
import com.aaris.data.entity.Field;
import com.aaris.data.entity.PlantObservation;
import com.aaris.gis.FlightRoute;
import com.aaris.gis.GeoProjector;
import com.aaris.gis.GeoUtils;
import com.aaris.gis.LocalFrame;
import com.aaris.gis.Strips;
import com.aaris.service.ObservationService;
import com.google.common.util.concurrent.ListenableFuture;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Farm in AR (SRS GIS: visualise spatial information in AR). Field boundaries, crop rows, planned
 * drone routes and geotagged observations are drawn over the live camera at their real positions,
 * from the phone's GPS position and its compass and tilt sensors. Works offline and without
 * ARCore. GPS (a few metres) and the compass (a few degrees) limit how well the lines sit on the
 * ground: drag sideways to correct the heading, or stand at a known field corner.
 */
public class GeoArActivity extends BaseActivity implements SensorEventListener {
    /** Height of the phone above the ground while held in front of you (metres). */
    static final double EYE_M = 1.5;
    private static final double FIELD_RANGE_M = 3000;
    private static final double OBS_RANGE_M = 500;
    private static final double ROW_RANGE_M = 60;
    private static final int MAX_ROWS_PER_PLAN = 1500;

    private static final int FIELD_COLOR = 0xFF66FF66;
    private static final int ROW_COLOR = 0xCCBCAAA4;
    private static final int ROUTE_COLOR = 0xFFFFC107;
    private static final int AERIAL_COLOR = 0xFF4FC3F7;

    /** A field with its boundary and, if it has a crop plan, its rows as {lat1, lon1, lat2, lon2}. */
    static final class FieldLayer {
        String name;
        List<double[]> ring;
        double[] centre;
        List<double[]> rows = new ArrayList<>();
    }

    static final class Pin {
        String label;
        double lat;
        double lon;
        int color;
    }

    static final class RouteLayer {
        String name;
        List<double[]> waypoints;
        double altitudeM;
    }

    static final class Layers {
        final List<FieldLayer> fields = new ArrayList<>();
        final List<Pin> pins = new ArrayList<>();
        final List<RouteLayer> routes = new ArrayList<>();
    }

    private PreviewView preview;
    private Overlay overlay;
    private TextView status;
    private SensorManager sensors;
    private Sensor rotationSensor;
    private Sensor accelerometer;
    private Sensor magnetometer;
    private final float[] gravity = new float[3];
    private final float[] geomagnetic = new float[3];
    private boolean haveGravity;
    private boolean haveGeomagnetic;
    private volatile boolean vectorOk;
    private int sensorAccuracy = SensorManager.SENSOR_STATUS_ACCURACY_HIGH;
    private final float[] rotation = new float[9];
    private final float[] raw = new float[9];
    private final float[] remapped = new float[9];
    private boolean haveRotation;
    private LocationTracker tracker;
    private Location fix;
    private double[] manualPosition;
    private String manualName;
    private double declination;
    private double correction;
    private Layers layers = new Layers();
    private final boolean[] shown = {true, true, true, true};   // fields, crop rows, routes, observations
    private long lastStatus;

    private final ActivityResultLauncher<String[]> permissions =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), granted -> {
                if (Boolean.TRUE.equals(granted.get(Manifest.permission.CAMERA))) {
                    startCamera();
                }
                if (Boolean.TRUE.equals(granted.get(Manifest.permission.ACCESS_FINE_LOCATION))) {
                    startGps();
                }
                updateStatus(true);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (redirected) {
            return;
        }
        FrameLayout root = new FrameLayout(this);
        preview = new PreviewView(this);
        preview.setScaleType(PreviewView.ScaleType.FILL_CENTER);
        root.addView(preview);
        overlay = new Overlay(this);
        root.addView(overlay);

        status = Chrome.text(this, I18n.t("Starting the camera…"), 14, Chrome.WHITE, false);
        status.setBackgroundColor(0xCC0B1F14);
        int p = Ui.dp(this, 12);
        status.setPadding(p, Ui.dp(this, 36), p, Ui.dp(this, 10));
        root.addView(status, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));

        LinearLayout bar = Ui.row(this);
        bar.setBackgroundColor(0xCC0B1F14);
        bar.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 10));
        bar.addView(Chrome.barButton(this, "Layers", Glyph.Kind.LAYERS, v -> chooseLayers()));
        bar.addView(Chrome.barButton(this, "Stand at", Glyph.Kind.PIN, v -> chooseStandingPoint()));
        bar.addView(Chrome.barButton(this, "Reset heading", Glyph.Kind.ARROW, v -> {
            correction = 0;
            toast("Heading correction cleared.");
        }));
        bar.addView(Chrome.barButton(this, "Help", Glyph.Kind.BOOK, v -> help()));
        bar.addView(Chrome.barButton(this, "Close", Glyph.Kind.BACK, v -> finish()));
        root.addView(bar, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
        setContentView(root);

        sensors = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        if (sensors != null) {
            rotationSensor = sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
            if (rotationSensor == null) {
                rotationSensor = sensors.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR);
            }
            accelerometer = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            magnetometer = sensors.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
        }
        tracker = new LocationTracker(this);
        permissions.launch(new String[]{Manifest.permission.CAMERA, Manifest.permission.ACCESS_FINE_LOCATION});
        call(this::loadLayers, l -> {
            layers = l;
            updateStatus(true);
            overlay.invalidate();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (redirected) {
            return;
        }
        vectorOk = false;
        for (Sensor x : new Sensor[]{rotationSensor, accelerometer, magnetometer}) {
            if (x != null) {
                sensors.registerListener(this, x, SensorManager.SENSOR_DELAY_GAME);
            }
        }
        if (tracker.hasPermission()) {
            startGps();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (sensors != null) {
            sensors.unregisterListener(this);
        }
        if (tracker != null) {
            tracker.stop();
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(this);
        future.addListener(() -> {
            try {
                ProcessCameraProvider provider = future.get();
                Preview pv = new Preview.Builder().build();
                pv.setSurfaceProvider(preview.getSurfaceProvider());
                provider.unbindAll();
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, pv);
            } catch (Exception e) {
                toast(I18n.t("Camera unavailable. Lines are drawn without the camera picture."));
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void startGps() {
        tracker.start(this::onFix);
        Location l = tracker.last();
        if (l != null) {
            onFix(l);
        }
    }

    private void onFix(Location l) {
        fix = l;
        declination = new GeomagneticField((float) l.getLatitude(), (float) l.getLongitude(),
                (float) l.getAltitude(), System.currentTimeMillis()).getDeclination();
        updateStatus(false);
        overlay.invalidate();
    }

    /** {lat, lon} the view is drawn from: a chosen standing point, else the GPS fix, else null. */
    private double[] position() {
        if (manualPosition != null) {
            return manualPosition;
        }
        return fix == null ? null : new double[]{fix.getLatitude(), fix.getLongitude()};
    }

    // ------------------------------------------------------------------ sensors

    @Override
    public void onSensorChanged(SensorEvent e) {
        int type = e.sensor.getType();
        if (type == Sensor.TYPE_ACCELEROMETER || type == Sensor.TYPE_MAGNETIC_FIELD) {
            float[] dst = type == Sensor.TYPE_ACCELEROMETER ? gravity : geomagnetic;
            for (int i = 0; i < 3; i++) {
                dst[i] = Float.isFinite(e.values[i]) ? e.values[i] : 0f;   // some sensor drivers report NaN axes
            }
            if (type == Sensor.TYPE_ACCELEROMETER) {
                haveGravity = true;
            } else {
                haveGeomagnetic = true;
            }
            // Fallback for phones whose fused rotation sensor is missing or gives no numbers.
            if (!vectorOk && haveGravity && haveGeomagnetic && SensorManager.getRotationMatrix(raw, null, gravity, geomagnetic)) {
                apply();
            }
            return;
        }
        for (int i = 0; i < Math.min(4, e.values.length); i++) {
            if (!Float.isFinite(e.values[i])) {
                vectorOk = false;
                return;
            }
        }
        vectorOk = true;
        SensorManager.getRotationMatrixFromVector(raw, e.values);
        apply();
    }

    /** Takes the device-to-world matrix in {@link #raw}, fits it to the screen and smooths it. */
    private void apply() {
        // The screen is locked to portrait; on devices whose natural orientation is landscape that
        // portrait is a rotated display, so remap the device axes to the screen's.
        @SuppressWarnings("deprecation")
        int rot = getWindowManager().getDefaultDisplay().getRotation();
        float[] m = raw;
        if (rot == Surface.ROTATION_90) {
            SensorManager.remapCoordinateSystem(raw, SensorManager.AXIS_Y, SensorManager.AXIS_MINUS_X, remapped);
            m = remapped;
        } else if (rot == Surface.ROTATION_270) {
            SensorManager.remapCoordinateSystem(raw, SensorManager.AXIS_MINUS_Y, SensorManager.AXIS_X, remapped);
            m = remapped;
        } else if (rot == Surface.ROTATION_180) {
            SensorManager.remapCoordinateSystem(raw, SensorManager.AXIS_MINUS_X, SensorManager.AXIS_MINUS_Y, remapped);
            m = remapped;
        }
        for (int i = 0; i < 9; i++) {
            rotation[i] = haveRotation ? rotation[i] + 0.3f * (m[i] - rotation[i]) : m[i];   // light smoothing
        }
        haveRotation = true;
        overlay.postInvalidateOnAnimation();
        updateStatus(false);
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        if (sensor.getType() != Sensor.TYPE_ACCELEROMETER) {
            sensorAccuracy = accuracy;   // compass quality: the rotation sensor or the magnetometer
        }
    }

    // ------------------------------------------------------------------ data

    private Result<Layers> loadLayers() {
        Layers l = new Layers();
        java.util.Map<Long, FieldLayer> byId = new java.util.HashMap<>();
        for (Field f : s.fields.fields()) {
            List<double[]> ring = s.fields.boundary(f.id);
            if (ring.size() < 3) {
                continue;
            }
            FieldLayer fl = new FieldLayer();
            fl.name = f.name;
            fl.ring = ring;
            fl.centre = GeoUtils.insidePoint(ring);
            l.fields.add(fl);
            byId.put(f.id, fl);
        }
        for (com.aaris.data.dao.CropPlanRow r : s.planning.plans()) {
            FieldLayer fl = byId.get(r.plan.fieldId);
            if (fl == null || !(r.plan.rowSpacingCm > 0) || !fl.rows.isEmpty()) {
                continue;   // first plan of a field only
            }
            LocalFrame fr = LocalFrame.around(fl.ring);
            List<double[]> local = fr.toLocal(fl.ring);
            try {
                List<Strips.Segment> rows = Strips.lines(local, r.plan.rowSpacingCm / 100, Strips.longestEdgeAngle(local));
                int every = Math.max(1, (rows.size() + MAX_ROWS_PER_PLAN - 1) / MAX_ROWS_PER_PLAN);
                for (int i = 0; i < rows.size(); i += every) {
                    Strips.Segment g = rows.get(i);
                    double[] a = fr.toLatLon(g.x1, g.z1);
                    double[] b = fr.toLatLon(g.x2, g.z2);
                    fl.rows.add(new double[]{a[0], a[1], b[0], b[1]});
                }
            } catch (IllegalArgumentException ignored) {
                // spacing too small for the field: no rows drawn
            }
        }
        for (PlantObservation o : s.observations.recent(500)) {
            if (o.latitude == null || o.longitude == null || !GeoUtils.isValidLatLon(o.latitude, o.longitude)) {
                continue;
            }
            Pin p = new Pin();
            p.lat = o.latitude;
            p.lon = o.longitude;
            p.label = o.title != null && !o.title.isEmpty() ? o.title : I18n.t(cap(o.category));
            p.color = ObservationService.AERIAL.equals(o.category) ? AERIAL_COLOR
                    : o.severity >= 3 ? 0xFFE53935 : o.severity == 2 ? 0xFFFB8C00 : o.severity == 1 ? 0xFFFDD835 : 0xFF66BB6A;
            l.pins.add(p);
        }
        for (DroneMission m : s.ops.missions()) {
            if (m.fieldId == null || !"PLANNED".equals(m.status)) {
                continue;
            }
            try {
                RouteLayer r = new RouteLayer();
                r.name = m.name;
                r.altitudeM = m.altitudeM;
                r.waypoints = FlightRoute.plan(s.fields.boundary(m.fieldId), m.swathM).waypoints;
                l.routes.add(r);
            } catch (IllegalArgumentException ignored) {
                // no boundary or swath: nothing to draw
            }
        }
        return Result.ok(l);
    }

    private static String cap(String s) {
        return s == null || s.isEmpty() ? "Observation" : s.charAt(0) + s.substring(1).toLowerCase(Locale.ROOT);
    }

    // ------------------------------------------------------------------ status and actions

    private void updateStatus(boolean now) {
        long t = System.currentTimeMillis();
        if (!now && t - lastStatus < 300) {
            return;
        }
        lastStatus = t;
        StringBuilder sb = new StringBuilder();
        double[] pos = position();
        if (pos == null) {
            sb.append(tracker != null && tracker.hasPermission()
                    ? (tracker.enabled() ? I18n.t("Waiting for a GPS fix (needs open sky).") : I18n.t("Location is switched off."))
                    : I18n.t("Location permission is needed to show your position."));
            sb.append(' ').append(I18n.t("Or tap Stand at and choose a field corner you are standing on."));
        } else if (manualPosition != null) {
            sb.append(String.format(I18n.t("Standing at %s (chosen)"), manualName));
        } else {
            sb.append(String.format(Locale.US, I18n.t("GPS ±%.0f m"), fix.getAccuracy()));
        }
        if (rotationSensor == null && (accelerometer == null || magnetometer == null)) {
            sb.append('\n').append(I18n.t("This phone has no compass and tilt sensor, so the view cannot follow it."));
        } else if (haveRotation) {
            GeoProjector g = new GeoProjector();
            g.set(rotation, 1000, 1000, 1000, declination + correction);
            double h = g.headingDeg();
            sb.append(" · ").append(String.format(Locale.US, I18n.t("facing %s %.0f°"), direction(h), h));
            if (Math.abs(correction) >= 0.5) {
                sb.append(String.format(Locale.US, I18n.t(" (adjusted %+.0f°)"), correction));
            }
            if (sensorAccuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW) {
                sb.append('\n').append(I18n.t("Compass unreliable: move the phone in a figure 8 away from metal."));
            }
        }
        if (pos != null) {
            sb.append('\n').append(where(pos));
        }
        String text = sb.toString();
        runOnUiThread(() -> status.setText(text));
    }

    /** "You are in L Field", "at the edge of" it, or "Nearest field: L Field, 12 m SE" (to its edge). */
    private String where(double[] pos) {
        LocalFrame fr = new LocalFrame(pos[0], pos[1]);
        FieldLayer nearest = null;
        double best = Double.MAX_VALUE;
        double[] bestPoint = null;
        for (FieldLayer f : layers.fields) {
            double[] edge = nearestEdgePoint(fr, f.ring);
            double d = Math.hypot(edge[0], edge[1]);
            if (d <= EDGE_M) {
                return String.format(I18n.t("You are at the edge of %s."), f.name);
            }
            if (GeoUtils.contains(f.ring, pos[0], pos[1])) {
                return String.format(I18n.t("You are in %s."), f.name)
                        + (f.rows.isEmpty() || !shown[1] ? "" : " " + I18n.t("Crop rows are shown within 60 m."));
            }
            if (d < best) {
                best = d;
                nearest = f;
                bestPoint = edge;
            }
        }
        if (nearest == null) {
            return I18n.t("No mapped fields yet: map one under Fields and maps.");
        }
        return String.format(Locale.US, I18n.t("Nearest field: %s, %s %s"), nearest.name, distance(best),
                direction(GeoProjector.bearingDeg(bestPoint[0], bestPoint[1])));
    }

    private static final String[] DIRECTIONS = {"north", "north-east", "east", "south-east", "south", "south-west",
            "west", "north-west"};

    /** Translated compass direction of a bearing, for example "north-east". */
    private static String direction(double bearingDeg) {
        return I18n.t(DIRECTIONS[(int) Math.round(((bearingDeg % 360) + 360) % 360 / 45) % 8]);
    }

    /** Within this distance of a boundary (metres) the user counts as standing on it: GPS is no better. */
    private static final double EDGE_M = 5;

    /** {east, north} of the point of a field boundary nearest to the user (the frame's origin). */
    static double[] nearestEdgePoint(LocalFrame fr, List<double[]> ring) {
        double[] best = null;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < ring.size(); i++) {
            double[] a = GeoProjector.enu(fr, ring.get(i)[0], ring.get(i)[1], 0);
            double[] b = GeoProjector.enu(fr, ring.get((i + 1) % ring.size())[0], ring.get((i + 1) % ring.size())[1], 0);
            double dx = b[0] - a[0];
            double dy = b[1] - a[1];
            double len2 = dx * dx + dy * dy;
            double t = len2 == 0 ? 0 : Math.max(0, Math.min(1, -(a[0] * dx + a[1] * dy) / len2));
            double[] q = {a[0] + dx * t, a[1] + dy * t};
            double d = Math.hypot(q[0], q[1]);
            if (d < bestD) {
                bestD = d;
                best = q;
            }
        }
        return best;
    }

    static String distance(double m) {
        return m >= 1000 ? String.format(Locale.US, "%.1f km", m / 1000) : String.format(Locale.US, "%.0f m", m);
    }

    private void chooseLayers() {
        String[] names = {"Field boundaries", "Crop rows", "Drone routes", "Observations"};
        boolean[] copy = shown.clone();
        new AppDialog(this).setTitle("Show in AR")
                .setMultiChoiceItems(I18n.all(names), copy, (d, w, on) -> copy[w] = on)
                .setPositiveButton("OK", (d, w) -> {
                    System.arraycopy(copy, 0, shown, 0, shown.length);
                    overlay.invalidate();
                    updateStatus(true);
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void chooseStandingPoint() {
        if (layers.fields.isEmpty()) {
            toast("Map a field first (Fields and maps).");
            return;
        }
        List<String> labels = new ArrayList<>();
        List<double[]> points = new ArrayList<>();
        List<String> names = new ArrayList<>();
        if (manualPosition != null) {
            labels.add(I18n.t("Use GPS again"));
            points.add(null);
            names.add(null);
        }
        for (FieldLayer f : layers.fields) {
            labels.add(String.format(I18n.t("%s: centre"), f.name));
            points.add(f.centre);
            names.add(String.format(I18n.t("%s: centre"), f.name));
            for (int i = 0; i < f.ring.size(); i++) {
                double[] c = f.ring.get(i);
                String n = String.format(Locale.US, I18n.t("%s: corner %d"), f.name, i + 1);
                labels.add(n + String.format(Locale.US, "\n%.6f, %.6f", c[0], c[1]));
                points.add(c);
                names.add(n);
            }
        }
        new AppDialog(this).setTitle("Where are you standing?")
                .setItems(labels.toArray(new String[0]), (d, w) -> {
                    manualPosition = points.get(w);
                    manualName = names.get(w);
                    if (manualPosition != null) {
                        declination = new GeomagneticField((float) manualPosition[0], (float) manualPosition[1], 0,
                                System.currentTimeMillis()).getDeclination();
                    }
                    updateStatus(true);
                    overlay.invalidate();
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void help() {
        info("Farm in AR",
                "Hold the phone upright and look around: field boundaries are drawn on the ground in green, crop rows in "
                        + "brown, planned drone routes in amber at flight height, and observations as pins with their distance. "
                        + "Positions come from GPS (usually 3-10 m off) and the compass (a few degrees), so lines can sit "
                        + "beside the real edge. To line them up, drag sideways until a corner post or field edge matches, or "
                        + "stand on a field corner and choose it under Stand at. Keep away from vehicles and metal fences, "
                        + "which upset the compass.");
    }

    // ------------------------------------------------------------------ drawing

    /** Draws the layers over the camera picture and turns sideways drags into heading corrections. */
    private final class Overlay extends View {
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final GeoProjector projector = new GeoProjector();
        private double focal = -1;
        private float lastX;
        private boolean dragging;

        Overlay(Context c) {
            super(c);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeCap(Paint.Cap.ROUND);
            text.setColor(Color.WHITE);
            text.setTextSize(Ui.dp(c, 14));
            text.setTextAlign(Paint.Align.CENTER);
            halo.set(text);
            halo.setStyle(Paint.Style.STROKE);
            halo.setStrokeWidth(Ui.dp(c, 4));
            halo.setColor(0xCC000000);
        }

        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            focal = cameraFocalPx(w, h);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    lastX = e.getX();
                    dragging = true;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (dragging && focal > 0) {
                        // Dragging right moves the drawing right: as if the phone faced a little further left.
                        correction -= Math.toDegrees(Math.atan((e.getX() - lastX) / focal));
                        correction = Math.max(-45, Math.min(45, correction));
                        lastX = e.getX();
                        invalidate();
                        updateStatus(false);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    dragging = false;
                    performClick();
                    return true;
                default:
                    return true;
            }
        }

        @Override
        public boolean performClick() {
            return super.performClick();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            double[] pos = position();
            if (pos == null || !haveRotation || focal <= 0) {
                return;
            }
            projector.set(rotation, focal, getWidth(), getHeight(), declination + correction);
            LocalFrame fr = new LocalFrame(pos[0], pos[1]);
            float dp = getResources().getDisplayMetrics().density;
            if (shown[1]) {
                line.setColor(ROW_COLOR);
                line.setStrokeWidth(1.5f * dp);
                for (FieldLayer f : layers.fields) {
                    for (double[] r : f.rows) {
                        drawGroundLine(canvas, fr, r[0], r[1], r[2], r[3], ROW_RANGE_M);
                    }
                }
            }
            if (shown[0]) {
                line.setColor(FIELD_COLOR);
                line.setStrokeWidth(3.5f * dp);
                for (FieldLayer f : layers.fields) {
                    if (GeoUtils.distanceM(pos[0], pos[1], f.centre[0], f.centre[1]) > FIELD_RANGE_M) {
                        continue;
                    }
                    for (int i = 0; i < f.ring.size(); i++) {
                        double[] a = f.ring.get(i);
                        double[] b = f.ring.get((i + 1) % f.ring.size());
                        drawGroundLine(canvas, fr, a[0], a[1], b[0], b[1], Double.MAX_VALUE);
                        post(canvas, fr, a[0], a[1], FIELD_COLOR, dp);
                    }
                    double[] c = GeoProjector.enu(fr, f.centre[0], f.centre[1], -EYE_M);
                    double[] s = projector.project(c[0], c[1], c[2]);
                    if (s != null) {
                        label(canvas, f.name + " · " + distance(Math.hypot(c[0], c[1])), s[0], s[1] - 8 * dp);
                    }
                }
            }
            if (shown[2]) {
                line.setColor(ROUTE_COLOR);
                line.setStrokeWidth(2.5f * dp);
                for (RouteLayer r : layers.routes) {
                    double up = r.altitudeM - EYE_M;
                    double[] prev = null;
                    for (double[] w : r.waypoints) {
                        double[] p = GeoProjector.enu(fr, w[0], w[1], up);
                        if (prev != null) {
                            double[] seg = projector.segment(prev, p);
                            if (seg != null) {
                                canvas.drawLine((float) seg[0], (float) seg[1], (float) seg[2], (float) seg[3], line);
                            }
                        }
                        prev = p;
                    }
                    if (!r.waypoints.isEmpty()) {
                        double[] w = r.waypoints.get(0);
                        double[] p = GeoProjector.enu(fr, w[0], w[1], up);
                        double[] s = projector.project(p[0], p[1], p[2]);
                        if (s != null) {
                            label(canvas, String.format(Locale.US, I18n.t("%s: start, %.0f m up"), r.name, r.altitudeM),
                                    s[0], s[1] - 8 * dp);
                        }
                    }
                }
            }
            if (shown[3]) {
                for (Pin p : layers.pins) {
                    double[] g = GeoProjector.enu(fr, p.lat, p.lon, -EYE_M);
                    double d = Math.hypot(g[0], g[1]);
                    if (d > OBS_RANGE_M) {
                        continue;
                    }
                    double[] foot = projector.project(g[0], g[1], g[2]);
                    double[] head = projector.project(g[0], g[1], g[2] + 2.0);
                    if (foot == null || head == null) {
                        continue;
                    }
                    line.setColor(p.color);
                    line.setStrokeWidth(2 * dp);
                    canvas.drawLine((float) foot[0], (float) foot[1], (float) head[0], (float) head[1], line);
                    dot.setColor(p.color);
                    float rad = (float) Math.max(5 * dp, Math.min(16 * dp, 160 * dp / Math.max(d, 1)));
                    canvas.drawCircle((float) head[0], (float) head[1], rad, dot);
                    if (d <= 150) {
                        label(canvas, p.label + " · " + distance(d), head[0], head[1] - rad - 4 * dp);
                    }
                }
            }
        }

        private void drawGroundLine(Canvas canvas, LocalFrame fr, double lat1, double lon1, double lat2, double lon2,
                                    double range) {
            double[] a = GeoProjector.enu(fr, lat1, lon1, -EYE_M);
            double[] b = GeoProjector.enu(fr, lat2, lon2, -EYE_M);
            if (range < Double.MAX_VALUE && Math.min(Math.hypot(a[0], a[1]), Math.hypot(b[0], b[1])) > range
                    && distanceToSegment(a, b) > range) {
                return;
            }
            double[] seg = projector.segment(a, b);
            if (seg != null) {
                canvas.drawLine((float) seg[0], (float) seg[1], (float) seg[2], (float) seg[3], line);
            }
        }

        /** A short post at a field corner, so corners can be matched with what you see. */
        private void post(Canvas canvas, LocalFrame fr, double lat, double lon, int color, float dp) {
            double[] g = GeoProjector.enu(fr, lat, lon, -EYE_M);
            double[] foot = projector.project(g[0], g[1], g[2]);
            double[] head = projector.project(g[0], g[1], g[2] + 1.0);
            if (foot == null || head == null) {
                return;
            }
            float w = line.getStrokeWidth();
            line.setStrokeWidth(2 * dp);
            line.setColor(color);
            canvas.drawLine((float) foot[0], (float) foot[1], (float) head[0], (float) head[1], line);
            line.setStrokeWidth(w);
        }

        private void label(Canvas canvas, String s, double x, double y) {
            if (x < -200 || x > getWidth() + 200 || y < 0 || y > getHeight()) {
                return;
            }
            canvas.drawText(s, (float) x, (float) y, halo);
            canvas.drawText(s, (float) x, (float) y, text);
        }
    }

    /** Horizontal distance from the user (origin) to a segment on the ground. */
    static double distanceToSegment(double[] a, double[] b) {
        double dx = b[0] - a[0];
        double dy = b[1] - a[1];
        double len2 = dx * dx + dy * dy;
        double t = len2 == 0 ? 0 : Math.max(0, Math.min(1, -(a[0] * dx + a[1] * dy) / len2));
        return Math.hypot(a[0] + dx * t, a[1] + dy * t);
    }

    /** Focal length of the back camera as shown in this view, or a 60° field of view if unknown. */
    private double cameraFocalPx(int w, int h) {
        try {
            CameraManager cm = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
            for (String id : cm.getCameraIdList()) {
                CameraCharacteristics c = cm.getCameraCharacteristics(id);
                Integer facing = c.get(CameraCharacteristics.LENS_FACING);
                if (facing == null || facing != CameraCharacteristics.LENS_FACING_BACK) {
                    continue;
                }
                SizeF size = c.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE);
                float[] focals = c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS);
                if (size != null && focals != null && focals.length > 0 && focals[0] > 0) {
                    double shortMm = Math.min(size.getWidth(), size.getHeight());
                    double longMm = Math.max(size.getWidth(), size.getHeight());
                    return GeoProjector.focalPx(focals[0], shortMm, longMm, w, h);
                }
            }
        } catch (Exception ignored) {
            // fall back below
        }
        return w / (2 * Math.tan(Math.toRadians(30)));
    }
}
