package com.aaris.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import android.os.Bundle;
import android.view.MotionEvent;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;

import com.aaris.R;
import com.aaris.ar.BackgroundRenderer;
import com.aaris.ar.MarkerRenderer;
import com.aaris.data.entity.PlantObservation;
import com.aaris.gis.GeoUtils;
import com.google.ar.core.Anchor;
import com.google.ar.core.ArCoreApk;
import com.google.ar.core.Camera;
import com.google.ar.core.Config;
import com.google.ar.core.Frame;
import com.google.ar.core.HitResult;
import com.google.ar.core.Plane;
import com.google.ar.core.Pose;
import com.google.ar.core.Session;
import com.google.ar.core.TrackingState;
import com.google.ar.core.exceptions.CameraNotAvailableException;
import com.google.ar.core.exceptions.UnavailableUserDeclinedInstallationException;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * ARCore surface detection, anchors, distance and area measurement (FR-003, FR-006).
 * Tap detected surfaces to drop markers; three or more markers give an area.
 */
public class ArMeasureActivity extends BaseActivity implements GLSurfaceView.Renderer {
    private static final int MAX_ANCHORS = 40;

    private GLSurfaceView surface;
    private TextView tracking;
    private TextView measure;
    private Session session;
    private boolean installRequested;
    private boolean supportChecked;
    private boolean textureSet;
    private int width;
    private int height;
    private boolean geometryChanged = true;
    private final BackgroundRenderer background = new BackgroundRenderer();
    private final MarkerRenderer markers = new MarkerRenderer();
    private final ArrayBlockingQueue<MotionEvent> taps = new ArrayBlockingQueue<>(8);
    private final List<Anchor> anchors = new ArrayList<>();
    private final float[] proj = new float[16];
    private final float[] view = new float[16];
    private final float[] viewProj = new float[16];
    private long lastUiUpdate;
    private volatile String lastSummary = "";

    private final ActivityResultLauncher<String> cameraPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (!granted) {
                    toast("AR needs the camera.");
                    finish();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (redirected) {
            return;
        }
        setContentView(R.layout.activity_ar_measure);
        surface = findViewById(R.id.surface);
        tracking = findViewById(R.id.tracking);
        measure = findViewById(R.id.measure);
        surface.setPreserveEGLContextOnPause(true);
        surface.setEGLContextClientVersion(2);
        surface.setEGLConfigChooser(8, 8, 8, 8, 16, 0);
        surface.setRenderer(this);
        surface.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        surface.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_UP) {
                taps.offer(MotionEvent.obtain(e));
                v.performClick();
            }
            return true;
        });
        findViewById(R.id.undo).setOnClickListener(v -> surface.queueEvent(() -> {
            if (!anchors.isEmpty()) {
                anchors.remove(anchors.size() - 1).detach();
            }
        }));
        findViewById(R.id.clear).setOnClickListener(v -> surface.queueEvent(() -> {
            for (Anchor a : anchors) {
                a.detach();
            }
            anchors.clear();
        }));
        findViewById(R.id.save).setOnClickListener(v -> saveMeasurement());
        tracking.setText("Starting AR…");
        measure.setText("Move the phone slowly over the ground until surfaces are found, then tap to place markers.");
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (redirected) {
            return;
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            cameraPermission.launch(Manifest.permission.CAMERA);
            return;
        }
        startAr();
    }

    private void startAr() {
        if (session == null && !supportChecked) {
            ArSupport.check(this, installRequested, new ArSupport.Outcome() {
                @Override
                public void proceed() {
                    supportChecked = true;
                    if (alive() && !isChangingConfigurations()) {
                        startAr();
                    }
                }

                @Override
                public void fallback(String reason) {
                    ArMeasureActivity.this.fallback(reason);
                }
            });
            return;
        }
        if (session == null) {
            try {
                if (ArCoreApk.getInstance().requestInstall(this, !installRequested) == ArCoreApk.InstallStatus.INSTALL_REQUESTED) {
                    supportChecked = false;
                    installRequested = true;
                    return;
                }
                session = new Session(this);
                Config config = new Config(session);
                config.setPlaneFindingMode(Config.PlaneFindingMode.HORIZONTAL_AND_VERTICAL);
                config.setFocusMode(Config.FocusMode.AUTO);
                config.setUpdateMode(Config.UpdateMode.LATEST_CAMERA_IMAGE);
                session.configure(config);
            } catch (UnavailableUserDeclinedInstallationException e) {
                fallback("Google Play Services for AR was not installed.");
                return;
            } catch (Exception e) {
                fallback(String.format(Locale.US, I18n.t("AR is not available on this device (%s)."), e.getClass().getSimpleName()));
                return;
            }
        }
        try {
            session.resume();
        } catch (CameraNotAvailableException e) {
            session = null;
            fallback("The camera is in use by another app.");
            return;
        }
        surface.onResume();
        geometryChanged = true;
    }

    /** Non-AR fallback (FR-003): open the plain camera screen instead. */
    private void fallback(String reason) {
        toast(String.format(Locale.US, I18n.t("%s Opening the standard camera."), I18n.t(reason)));
        startActivity(new Intent(this, CameraActivity.class));
        finish();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (session != null) {
            surface.onPause();
            session.pause();
        }
    }

    @Override
    protected void onDestroy() {
        if (session != null) {
            session.close();
            session = null;
        }
        super.onDestroy();
    }

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        GLES20.glClearColor(0f, 0f, 0f, 1f);
        background.create();
        markers.create();
        textureSet = false;
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int w, int h) {
        GLES20.glViewport(0, 0, w, h);
        width = w;
        height = h;
        geometryChanged = true;
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        Session sess = session;
        if (sess == null) {
            return;
        }
        if (!textureSet) {
            sess.setCameraTextureName(background.textureId());
            textureSet = true;
        }
        if (geometryChanged) {
            @SuppressWarnings("deprecation")
            int rotation = getWindowManager().getDefaultDisplay().getRotation();
            sess.setDisplayGeometry(rotation, width, height);
            geometryChanged = false;
        }
        Frame frame;
        try {
            frame = sess.update();
        } catch (CameraNotAvailableException e) {
            ui("Camera interrupted. Returning…", null);
            return;
        }
        Camera camera = frame.getCamera();
        handleTap(frame, camera);
        background.draw(frame);

        if (camera.getTrackingState() != TrackingState.TRACKING) {
            ui(I18n.label("Tracking paused:") + String.format(Locale.US, I18n.t("%s. Move slowly and point at textured ground with good light."),
                    I18n.t(camera.getTrackingFailureReason().name().toLowerCase(Locale.ROOT).replace('_', ' '))), null);
            return;
        }
        int planes = 0;
        for (Plane p : sess.getAllTrackables(Plane.class)) {
            if (p.getTrackingState() == TrackingState.TRACKING && p.getSubsumedBy() == null) {
                planes++;
            }
        }
        camera.getProjectionMatrix(proj, 0, 0.05f, 200f);
        camera.getViewMatrix(view, 0);
        Matrix.multiplyMM(viewProj, 0, proj, 0, view, 0);

        List<float[]> pts = new ArrayList<>();
        for (Anchor a : anchors) {
            if (a.getTrackingState() == TrackingState.TRACKING) {
                Pose p = a.getPose();
                pts.add(new float[]{p.tx(), p.ty(), p.tz()});
            }
        }
        markers.draw(pts, viewProj, pts.size() >= 3);
        ui(planes == 0 ? "Tracking. Looking for surfaces…"
                        : String.format(Locale.US, I18n.t("Tracking · %d surface(s) detected. Tap to place a marker."), planes),
                summarize(pts));
    }

    private void handleTap(Frame frame, Camera camera) {
        MotionEvent tap = taps.poll();
        if (tap == null || camera.getTrackingState() != TrackingState.TRACKING) {
            if (tap != null) {
                tap.recycle();
            }
            return;
        }
        for (HitResult hit : frame.hitTest(tap)) {
            if (hit.getTrackable() instanceof Plane && ((Plane) hit.getTrackable()).isPoseInPolygon(hit.getHitPose())) {
                if (anchors.size() >= MAX_ANCHORS) {
                    anchors.remove(0).detach();
                }
                anchors.add(hit.createAnchor());
                break;
            }
        }
        tap.recycle();
    }

    static String summarize(List<float[]> pts) {
        if (pts.isEmpty()) {
            return "No markers yet.";
        }
        double total = 0;
        double last = 0;
        for (int i = 1; i < pts.size(); i++) {
            float[] a = pts.get(i - 1);
            float[] b = pts.get(i);
            last = Math.sqrt(sq(a[0] - b[0]) + sq(a[1] - b[1]) + sq(a[2] - b[2]));
            total += last;
        }
        StringBuilder sb = new StringBuilder(String.format(Locale.US, I18n.t("%d marker(s)"), pts.size()));
        if (pts.size() >= 2) {
            sb.append(String.format(Locale.US, I18n.t(" · last segment %.2f m · path %.2f m"), last, total));
        }
        if (pts.size() >= 3) {
            List<float[]> xz = new ArrayList<>();
            for (float[] p : pts) {
                xz.add(new float[]{p[0], p[2]});
            }
            sb.append(String.format(Locale.US, I18n.t("\nEnclosed area (horizontal projection): %.2f m²"), GeoUtils.planarAreaM2(xz)));
        }
        sb.append("\n" + I18n.t("AR accuracy is typically a few cm per metre; verify critical measurements with a tape."));
        return sb.toString();
    }

    private static double sq(double v) {
        return v * v;
    }

    private void ui(String trackingText, String measureText) {
        long now = System.currentTimeMillis();
        if (now - lastUiUpdate < 200) {
            return;
        }
        lastUiUpdate = now;
        if (measureText != null) {
            lastSummary = measureText;
        }
        runOnUiThread(() -> {
            tracking.setText(trackingText);
            if (measureText != null) {
                measure.setText(measureText);
            }
        });
    }

    private void saveMeasurement() {
        String summary = lastSummary;
        if (summary.isEmpty() || summary.startsWith("No markers")) {
            toast("Place at least two markers first.");
            return;
        }
        PlantObservation o = new PlantObservation();
        o.category = "MEASUREMENT";
        o.title = "AR measurement";
        o.notes = summary + "\n" + I18n.t("Method: ARCore plane anchors.");
        call(() -> s.observations.save(o), saved -> toast("Measurement saved to observations."));
    }
}
