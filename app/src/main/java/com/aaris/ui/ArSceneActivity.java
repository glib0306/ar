package com.aaris.ui;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import com.aaris.ar.BackgroundRenderer;
import com.aaris.core.Async;
import com.aaris.core.Result;
import com.aaris.data.entity.ArProject;
import com.aaris.scene.Ray;
import com.aaris.scene.SceneObject;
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
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentLinkedQueue;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * AR layouts (FR-003, SRS 9): detects surfaces, anchors a layout to the surface you tap, places
 * 3D models on it, and lets you select, move, turn, resize and label them. Layouts are saved
 * relative to that anchor point and restored by tapping a surface again. Without ARCore the same
 * layout opens in the non-AR 3D view.
 */
public class ArSceneActivity extends BaseActivity implements GLSurfaceView.Renderer {
    private static final String EXTRA_PROJECT = "project";

    public static Intent intent(Context c, long projectId) {
        return new Intent(c, ArSceneActivity.class).putExtra(EXTRA_PROJECT, projectId);
    }

    /** A touch to handle on the GL thread with the current camera frame. */
    private static final class Touch {
        final int kind; // 0 tap, 1 drag
        final float x;
        final float y;

        Touch(int kind, float x, float y) {
            this.kind = kind;
            this.x = x;
            this.y = y;
        }
    }

    private GLSurfaceView surface;
    private SceneView.LabelOverlay overlay;
    private TextView status;
    private Session session;
    private boolean installRequested;
    private boolean supportChecked;
    private boolean textureSet;
    private int width = 1;
    private int height = 1;
    private boolean geometryChanged = true;
    private final BackgroundRenderer background = new BackgroundRenderer();
    private final SceneRenderer renderer = new SceneRenderer(false);
    private final ConcurrentLinkedQueue<Touch> touches = new ConcurrentLinkedQueue<>();
    private final List<SceneObject> objects = Collections.synchronizedList(new ArrayList<>());
    private volatile Anchor origin;
    private volatile long selectedId;
    private volatile String pendingAdd;
    private volatile boolean resetOrigin;
    private long nextTempId = -1;
    private ArProject project;
    private boolean dirty;
    private long lastUi;

    // Gesture state (UI thread).
    private float downX;
    private float downY;
    private long downAt;
    private boolean moved;
    private boolean twoFinger;
    private boolean draggingSelected;
    private float lastSpan;
    private float lastAngle;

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
        FrameLayout root = new FrameLayout(this);
        surface = new GLSurfaceView(this);
        surface.setPreserveEGLContextOnPause(true);
        surface.setEGLContextClientVersion(2);
        surface.setEGLConfigChooser(8, 8, 8, 8, 16, 0);
        surface.setRenderer(this);
        surface.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        root.addView(surface);
        overlay = new SceneView.LabelOverlay(this);
        root.addView(overlay);

        status = Chrome.text(this, "Starting AR…", 14, Chrome.WHITE, false);
        status.setBackgroundColor(0xCC0B1F14);
        int p = Ui.dp(this, 12);
        status.setPadding(p, Ui.dp(this, 36), p, Ui.dp(this, 10));
        root.addView(status, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));

        LinearLayout bar = Ui.row(this);
        bar.setBackgroundColor(0xCC0B1F14);
        bar.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 10));
        bar.addView(Chrome.barButton(this, "Add", Glyph.Kind.PLUS, v -> chooseModel()));
        bar.addView(Chrome.barButton(this, "Label", Glyph.Kind.CLIPBOARD, v -> editSelected()));
        bar.addView(Chrome.barButton(this, "Move all", Glyph.Kind.PIN, v -> {
            resetOrigin = true;
            say("Tap a surface to put the layout there.");
        }));
        bar.addView(Chrome.barButton(this, "Save", Glyph.Kind.SAVE, v -> save(null)));
        bar.addView(Chrome.barButton(this, "Close", Glyph.Kind.BACK, v -> onBackPressed()));
        root.addView(bar, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
        setContentView(root);
        surface.setOnTouchListener((v, e) -> {
            onTouch(e);
            return true;
        });

        long id = getIntent().getLongExtra(EXTRA_PROJECT, 0);
        project = new ArProject();
        if (id > 0) {
            call(() -> {
                ArProject pr = s.scenes.project(id);
                if (pr == null) {
                    return Result.fail("This layout was deleted.");
                }
                List<SceneObject> list = s.scenes.objects(id);
                for (SceneObject o : list) {
                    try {
                        renderer.provide(SceneModels.load(this, s, o.modelKey));
                    } catch (Exception ignored) {
                        // Shown as missing in the 3D view; nothing to draw here.
                    }
                }
                return Result.ok(new Object[]{pr, list});
            }, r -> {
                project = (ArProject) r[0];
                @SuppressWarnings("unchecked") List<SceneObject> list = (List<SceneObject>) r[1];
                for (SceneObject o : list) {
                    o.id = nextTempId--;
                    objects.add(o);
                }
            });
        }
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
                    ArSceneActivity.this.fallback(reason);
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
                config.setLightEstimationMode(Config.LightEstimationMode.DISABLED);
                session.configure(config);
            } catch (UnavailableUserDeclinedInstallationException e) {
                fallback("Google Play Services for AR was not installed.");
                return;
            } catch (Exception e) {
                fallback("AR is not available on this device.");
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

    /** Non-AR fallback (FR-003): the same layout in the 3D view. */
    private void fallback(String reason) {
        long id = getIntent().getLongExtra(EXTRA_PROJECT, 0);
        toast(String.format(Locale.US, I18n.t("%s Showing the layout in 3D instead."), I18n.t(reason)));
        startActivity(SceneActivity.layout(this, id));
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
    public void onBackPressed() {
        if (dirty) {
            new AppDialog(this).setTitle("Save the layout?")
                    .setMessage("You placed or moved objects since the last save.")
                    .setPositiveButton("Save", (d, w) -> save(this::finish))
                    .setNegativeButton("Discard", (d, w) -> finish())
                    .setNeutralButton("Cancel", null).show();
            return;
        }
        super.onBackPressed();
    }

    // ------------------------------------------------------------------ touches (UI thread)

    private void onTouch(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                downAt = e.getEventTime();
                moved = false;
                twoFinger = false;
                draggingSelected = selectedId != 0;
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                if (e.getPointerCount() == 2) {
                    twoFinger = true;
                    lastSpan = (float) Math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1));
                    lastAngle = (float) Math.atan2(e.getY(1) - e.getY(0), e.getX(1) - e.getX(0));
                }
                break;
            case MotionEvent.ACTION_MOVE:
                if (twoFinger && e.getPointerCount() >= 2) {
                    SceneObject sel = selected();
                    float sp = (float) Math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1));
                    float an = (float) Math.atan2(e.getY(1) - e.getY(0), e.getX(1) - e.getX(0));
                    float turn = an - lastAngle;
                    if (turn > Math.PI) {
                        turn -= 2 * Math.PI;
                    } else if (turn < -Math.PI) {
                        turn += 2 * Math.PI;
                    }
                    if (sel != null && lastSpan > 10) {
                        sel.scale *= sp / lastSpan;
                        sel.yawDeg -= (float) Math.toDegrees(turn);
                        sel.clamp();
                        dirty = true;
                    }
                    lastSpan = sp;
                    lastAngle = an;
                    moved = true;
                } else if (!twoFinger) {
                    if (Math.abs(e.getX() - downX) + Math.abs(e.getY() - downY) > 16) {
                        moved = true;
                    }
                    if (moved && draggingSelected) {
                        touches.offer(new Touch(1, e.getX(), e.getY()));
                    }
                }
                break;
            case MotionEvent.ACTION_UP:
                if (!moved && !twoFinger && e.getEventTime() - downAt < 500) {
                    touches.offer(new Touch(0, e.getX(), e.getY()));
                    surface.performClick();
                }
                break;
            default:
                break;
        }
    }

    private SceneObject selected() {
        synchronized (objects) {
            for (SceneObject o : objects) {
                if (o.id == selectedId) {
                    return o;
                }
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ GL thread

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        GLES20.glClearColor(0f, 0f, 0f, 1f);
        background.create();
        renderer.onSurfaceCreated();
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
            say("Camera interrupted. Close and reopen AR.");
            return;
        }
        Camera camera = frame.getCamera();
        background.draw(frame);
        if (camera.getTrackingState() != TrackingState.TRACKING) {
            touches.clear();
            say(I18n.label("Tracking paused:") + String.format(Locale.US, I18n.t("%s. Move slowly and point at textured ground with good light."),
                    I18n.t(camera.getTrackingFailureReason().name().toLowerCase(Locale.ROOT).replace('_', ' '))));
            return;
        }
        float[] proj = new float[16];
        float[] view = new float[16];
        camera.getProjectionMatrix(proj, 0, 0.05f, 300f);
        camera.getViewMatrix(view, 0);
        Touch t;
        while ((t = touches.poll()) != null) {
            handle(t, frame, camera, proj, view);
        }
        int planes = 0;
        for (Plane p : sess.getAllTrackables(Plane.class)) {
            if (p.getTrackingState() == TrackingState.TRACKING && p.getSubsumedBy() == null) {
                planes++;
            }
        }
        Anchor o = origin;
        if (o == null || o.getTrackingState() == TrackingState.STOPPED) {
            say(planes == 0 ? I18n.t("Move the phone slowly over the ground until a surface is found.")
                    : objects.isEmpty() ? I18n.t("Tap a surface to place the layout.")
                    : String.format(Locale.US, I18n.t("Tap a surface to place the layout (%d object(s))."), objects.size()));
            overlay.setSpots(new ArrayList<>());
            return;
        }
        float[] originMatrix = new float[16];
        o.getPose().toMatrix(originMatrix, 0);
        List<SceneRenderer.LabelSpot> spots;
        synchronized (objects) {
            spots = renderer.draw(new ArrayList<>(objects), view, proj, originMatrix, selectedId, null, width, height);
        }
        overlay.setSpots(spots);
        SceneObject sel = selected();
        if (pendingAdd != null) {
            say("Tap a surface to place the model.");
        } else if (resetOrigin) {
            say("Tap a surface to put the layout there.");
        } else if (sel != null) {
            SceneModels.Loaded l = renderer.model(sel.modelKey);
            say(String.format(Locale.US, I18n.t("%s selected · drag to move · pinch to resize (%s) · twist to turn (%.0f°)"),
                    l == null ? I18n.t("Object") : I18n.t(l.title), sizeText(sel.scale), sel.yawDeg));
        } else {
            say(String.format(Locale.US, I18n.t("%d object(s) · tap one to select it · Add to place another"), objects.size()));
        }
    }

    private static String sizeText(float scale) {
        if (scale > 0.999f && scale < 1.001f) {
            return I18n.t("full size");
        }
        return scale < 1 ? String.format(Locale.US, "1:%.0f", 1 / scale) : String.format(Locale.US, "%.1f×", scale);
    }

    private void handle(Touch t, Frame frame, Camera camera, float[] proj, float[] view) {
        HitResult hit = null;
        for (HitResult h : frame.hitTest(t.x, t.y)) {
            if (h.getTrackable() instanceof Plane && ((Plane) h.getTrackable()).isPoseInPolygon(h.getHitPose())) {
                hit = h;
                break;
            }
        }
        if (t.kind == 0 && (origin == null || resetOrigin)) {
            if (hit == null) {
                return;
            }
            Pose hp = hit.getHitPose();
            // Face the layout away from the phone: scene -z points where the camera looks, levelled.
            float[] fwd = camera.getPose().getZAxis();
            float yaw = (float) Math.atan2(fwd[0], fwd[2]);
            float half = yaw / 2;
            Pose pose = new Pose(hp.getTranslation(), new float[]{0, (float) Math.sin(half), 0, (float) Math.cos(half)});
            Anchor old = origin;
            origin = hit.getTrackable().createAnchor(pose);
            if (old != null) {
                old.detach();
            }
            resetOrigin = false;
            return;
        }
        if (origin == null) {
            return;
        }
        float[] originMatrix = new float[16];
        origin.getPose().toMatrix(originMatrix, 0);
        float[] local = hit == null ? null : toLocal(origin.getPose(), hit.getHitPose().getTranslation());
        if (t.kind == 1) {
            SceneObject sel = selected();
            if (sel != null && local != null) {
                sel.x = local[0];
                sel.y = local[1];
                sel.z = local[2];
                dirty = true;
            }
            return;
        }
        String add = pendingAdd;
        if (add != null) {
            if (local == null) {
                return;
            }
            SceneModels.Loaded l = renderer.model(add);
            if (l == null) {
                return;
            }
            SceneObject o = new SceneObject(add, local[0], local[1], local[2], 0, l.defaultScale(), null);
            o.id = nextTempId--;
            objects.add(o);
            selectedId = o.id;
            pendingAdd = null;
            dirty = true;
            return;
        }
        // Select the object under the finger.
        Ray ray = screenRay(t.x, t.y, proj, view).toLocal(originMatrix);
        float best = Float.MAX_VALUE;
        long pick = 0;
        synchronized (objects) {
            for (SceneObject o : objects) {
                SceneModels.Loaded l = renderer.model(o.modelKey);
                if (l == null) {
                    continue;
                }
                Ray r = ray.toLocal(o.matrix());
                float d = r.box(l.min, l.max);
                if (d < 0) {
                    continue;
                }
                if (l.gltf != null) {
                    float[] p = r.pick(l.gltf);
                    if (p == null) {
                        continue;
                    }
                    d = p[0];
                }
                d *= o.scale;
                if (d < best) {
                    best = d;
                    pick = o.id;
                }
            }
        }
        selectedId = pick;
    }

    private Ray screenRay(float sx, float sy, float[] proj, float[] view) {
        float[] vp = new float[16];
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0);
        float[] inv = new float[16];
        Matrix.invertM(inv, 0, vp, 0);
        float nx = sx / width * 2f - 1f;
        float ny = 1f - sy / height * 2f;
        float[] near = new float[4];
        float[] far = new float[4];
        Matrix.multiplyMV(near, 0, inv, 0, new float[]{nx, ny, -1, 1}, 0);
        Matrix.multiplyMV(far, 0, inv, 0, new float[]{nx, ny, 1, 1}, 0);
        for (int i = 0; i < 3; i++) {
            near[i] /= near[3];
            far[i] /= far[3];
        }
        return new Ray(new float[]{near[0], near[1], near[2]}, new float[]{far[0] - near[0], far[1] - near[1], far[2] - near[2]});
    }

    private static float[] toLocal(Pose origin, float[] world) {
        return origin.inverse().transformPoint(world);
    }

    private void say(String text) {
        long now = System.currentTimeMillis();
        if (now - lastUi < 250) {
            return;
        }
        lastUi = now;
        runOnUiThread(() -> status.setText(text));
    }

    // ------------------------------------------------------------------ actions

    private void chooseModel() {
        if (origin == null) {
            toast("First tap a surface to set where the layout goes.");
            return;
        }
        call(() -> Result.ok(SceneModels.choices(s)), list -> {
            String[] labels = new String[list.size()];
            for (int i = 0; i < labels.length; i++) {
                labels[i] = I18n.t(list.get(i).title) + "\n" + I18n.t(list.get(i).detail);
            }
            new AppDialog(this).setTitle("Place which model?").setItems(labels, (d, w) -> {
                String key = list.get(w).key;
                Async.call(() -> Result.ok(SceneModels.load(this, s, key)), r -> {
                    if (!alive()) {
                        return;
                    }
                    if (!r.isOk()) {
                        info("Model not shown", r.error);
                        return;
                    }
                    renderer.provide(r.data);
                    pendingAdd = key;
                });
            }).show();
        });
    }

    private void editSelected() {
        SceneObject o = selected();
        if (o == null) {
            toast("Tap an object first.");
            return;
        }
        EditText e = new EditText(this);
        e.setText(o.label);
        e.setHint("For example: Water tank 1000 L");
        FrameLayout box = new FrameLayout(this);
        int p = Ui.dp(this, 20);
        box.setPadding(p, Ui.dp(this, 8), p, 0);
        box.addView(e);
        new AppDialog(this).setTitle("Label (shown above it)").setView(box)
                .setPositiveButton("OK", (d, w) -> {
                    String v = e.getText().toString().trim();
                    o.label = v.isEmpty() ? null : v;
                    dirty = true;
                })
                .setNeutralButton("Remove object", (d, w) -> {
                    objects.remove(o);
                    selectedId = 0;
                    dirty = true;
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void save(Runnable then) {
        if (project.name == null || project.name.trim().isEmpty()) {
            EditText e = new EditText(this);
            e.setHint("Layout name");
            FrameLayout box = new FrameLayout(this);
            int p = Ui.dp(this, 20);
            box.setPadding(p, Ui.dp(this, 8), p, 0);
            box.addView(e);
            new AppDialog(this).setTitle("Save layout").setView(box)
                    .setPositiveButton("OK", (d, w) -> {
                        String n = e.getText().toString().trim();
                        if (n.isEmpty()) {
                            toast("Enter a name.");
                            return;
                        }
                        project.name = n;
                        save(then);
                    })
                    .setNegativeButton("Cancel", null).show();
            return;
        }
        List<SceneObject> copy = new ArrayList<>();
        synchronized (objects) {
            for (SceneObject o : objects) {
                copy.add(o.copy());
            }
        }
        call(() -> s.scenes.save(project, copy), saved -> {
            project = saved;
            dirty = false;
            toast(String.format(Locale.US, I18n.t("Saved %s (%d object(s)). Open it again later and tap a surface to restore it."),
                    saved.name, copy.size()));
            setResult(RESULT_OK);
            if (then != null) {
                then.run();
            }
        });
    }
}
