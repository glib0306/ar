package com.aaris.ui;

import android.Manifest;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.location.Location;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import com.aaris.R;
import com.aaris.core.Async;
import com.aaris.core.Result;
import com.aaris.data.entity.Field;
import com.aaris.data.entity.PlantObservation;
import com.aaris.service.PlantRecognitionService;
import com.google.android.material.button.MaterialButton;
import com.google.common.util.concurrent.ListenableFuture;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Live camera (CameraX) with capture/import, on-device classification and saving a
 * geotagged observation (FR-002, FR-004). This is also the non-AR fallback (FR-003).
 */
public class CameraActivity extends BaseActivity {
    /** Boolean extra: open the photo picker straight away (the Gallery button of the module screens). */
    public static final String EXTRA_GALLERY = "gallery";
    private boolean openGallery;
    private PreviewView preview;
    private ImageView still;
    private TextView status;
    private TextView result;
    private View resultPanel;
    /** Whether the result text is shrunk to two lines so the photo shows. */
    private boolean resultCollapsed;
    private MaterialButton capture;
    private MaterialButton save;
    private ImageCapture imageCapture;
    private LocationTracker tracker;
    private File currentImage;
    private PlantRecognitionService.Outcome outcome;
    private com.aaris.vision.LeafAnalyzer.Result leaf;
    private Bitmap stillBitmap;
    private boolean showingSpots;
    private List<Field> fields = new ArrayList<>();

    private final ActivityResultLauncher<String[]> permissions =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), granted -> {
                if (Boolean.TRUE.equals(granted.get(Manifest.permission.CAMERA))) {
                    startCamera();
                } else {
                    status.setText("Camera permission denied. You can still import photos.");
                }
                if (Boolean.TRUE.equals(granted.get(Manifest.permission.ACCESS_FINE_LOCATION))) {
                    tracker.start(null);
                }
                if (openGallery) {
                    openGallery = false;
                    this.gallery.launch("image/*");
                }
            });
    private final ActivityResultLauncher<String> gallery =
            registerForActivityResult(new ActivityResultContracts.GetContent(), this::importImage);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (redirected) {
            return;
        }
        setContentView(R.layout.activity_camera);
        preview = findViewById(R.id.preview);
        still = findViewById(R.id.still);
        status = findViewById(R.id.status);
        result = findViewById(R.id.result);
        result.setMovementMethod(new android.text.method.ScrollingMovementMethod());
        resultPanel = findViewById(R.id.result_panel);
        resultPanel.setOnClickListener(v -> setResultCollapsed(!resultCollapsed));
        // The text scrolls, so it takes the touches: a tap (not a drag) shrinks or opens the panel.
        android.view.GestureDetector taps = new android.view.GestureDetector(this, new android.view.GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onSingleTapUp(android.view.MotionEvent e) {
                setResultCollapsed(!resultCollapsed);
                return true;
            }
        });
        result.setOnTouchListener((v, e) -> {
            if (taps.onTouchEvent(e) && e.getActionMasked() == android.view.MotionEvent.ACTION_UP) {
                v.performClick();   // reports the tap to accessibility services
            }
            return false;
        });
        result.setEllipsize(android.text.TextUtils.TruncateAt.END);
        capture = findViewById(R.id.capture);
        save = findViewById(R.id.save);
        tracker = new LocationTracker(this);
        capture.setOnClickListener(v -> {
            if (still.getVisibility() == View.VISIBLE) {
                backToLive();
            } else {
                takePhoto();
            }
        });
        findViewById(R.id.gallery).setOnClickListener(v -> gallery.launch("image/*"));
        save.setOnClickListener(v -> saveObservation());
        still.setOnClickListener(v -> toggleSpots());
        status.setText("Point at a plant, leaf, fruit or insect and tap Capture.");
        openGallery = savedInstanceState == null && getIntent().getBooleanExtra(EXTRA_GALLERY, false);
        permissions.launch(new String[]{Manifest.permission.CAMERA, Manifest.permission.ACCESS_FINE_LOCATION});
        call(() -> Result.ok(s.fields.fields()), f -> fields = f);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (tracker != null) {
            tracker.stop();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (tracker != null && tracker.hasPermission()) {
            tracker.start(null);
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(this);
        future.addListener(() -> {
            try {
                ProcessCameraProvider provider = future.get();
                Preview p = new Preview.Builder().build();
                p.setSurfaceProvider(preview.getSurfaceProvider());
                imageCapture = new ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build();
                provider.unbindAll();
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, p, imageCapture);
            } catch (Exception e) {
                status.setText(String.format(Locale.US, I18n.t("Camera unavailable (%s). Import a photo instead."), e.getClass().getSimpleName()));
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private File newImageFile() {
        File dir = new File(getFilesDir(), "images");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        return new File(dir, "IMG_" + new SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(new Date()) + ".jpg");
    }

    private void takePhoto() {
        if (imageCapture == null) {
            toast("The camera is not ready.");
            return;
        }
        File file = newImageFile();
        capture.setEnabled(false);
        status.setText("Capturing…");
        imageCapture.takePicture(new ImageCapture.OutputFileOptions.Builder(file).build(),
                ContextCompat.getMainExecutor(this), new ImageCapture.OnImageSavedCallback() {
                    @Override
                    public void onImageSaved(@NonNull ImageCapture.OutputFileResults r) {
                        capture.setEnabled(true);
                        analyse(file);
                    }

                    @Override
                    public void onError(@NonNull ImageCaptureException e) {
                        capture.setEnabled(true);
                        //noinspection ResultOfMethodCallIgnored
                        file.delete();
                        status.setText("Capture failed (camera interrupted). Try again.");
                    }
                });
    }

    private void importImage(Uri uri) {
        if (uri == null) {
            return;
        }
        File file = newImageFile();
        call(() -> {
            try (InputStream in = getContentResolver().openInputStream(uri); OutputStream out = new FileOutputStream(file)) {
                byte[] buf = new byte[64 * 1024];
                int n;
                long total = 0;
                while ((n = in.read(buf)) > 0) {
                    total += n;
                    if (total > 40L * 1024 * 1024) {
                        //noinspection ResultOfMethodCallIgnored
                        file.delete();
                        return Result.fail("Image is larger than 40 MB.");
                    }
                    out.write(buf, 0, n);
                }
            }
            return Result.ok(file);
        }, this::analyse);
    }

    private void analyse(File file) {
        discardUnsaved();
        currentImage = file;
        outcome = null;
        save.setEnabled(false);
        status.setText("Analysing on the device…");
        Async.call(() -> {
            Bitmap bmp = decode(file);
            if (bmp == null) {
                return Result.fail("The image could not be read.");
            }
            Async.main(() -> showStill(bmp));
            com.aaris.vision.LeafAnalyzer.Result la = null;
            if (com.aaris.vision.LeafAnalyzer.available()) {
                try {
                    la = com.aaris.vision.LeafAnalyzer.analyse(bmp);
                } catch (RuntimeException e) {
                    la = null; // the classification below still runs
                }
            }
            com.aaris.vision.LeafAnalyzer.Result leafResult = la;
            Async.main(() -> leaf = leafResult);
            return s.recognition.classify(bmp, file.getAbsolutePath());
        }, r -> {
            if (!alive()) {
                return;
            }
            save.setEnabled(true);
            resultPanel.setVisibility(View.VISIBLE);
            setResultCollapsed(false);
            if (!r.isOk()) {
                outcome = null;
                status.setText("Photo captured.");
                result.setText(I18n.t(r.error) + "\n" + I18n.t("You can still save the photo as an observation.") + leafText());
                return;
            }
            outcome = r.data;
            StringBuilder sb = new StringBuilder();
            sb.append(I18n.t(outcome.confident() ? "Possible: " : "Uncertain. Closest: "))
                    .append(I18n.t(outcome.top.get(0).label))
                    .append(String.format(Locale.US, "  %.0f%%", outcome.top.get(0).confidence * 100));
            for (int i = 1; i < outcome.top.size(); i++) {
                sb.append(String.format(Locale.US, "\n   %s  %.0f%%", I18n.t(outcome.top.get(i).label), outcome.top.get(i).confidence * 100));
            }
            sb.append("\n").append(String.format(Locale.US, I18n.t("%s v%s · %d ms on CPU"), I18n.t(outcome.model.name),
                    outcome.model.version, outcome.inferenceMs));
            sb.append(leafText());
            result.setText(sb);
            status.setText("Tap Save to record this as an observation, or Retake.");
        });
    }

    /** OpenCV photo check and leaf measurement, as extra result lines. */
    private String leafText() {
        if (leaf == null) {
            return "";
        }
        return "\n\n" + leaf.quality(I18n::t) + "\n" + leaf.summary(I18n::t)
                + (leaf.leafFound() ? "\n" + I18n.t("Tap the photo to show or hide the marked spots.") : "")
                + "\n" + I18n.t("Tap this panel to shrink it.");
    }

    private void setResultCollapsed(boolean collapsed) {
        resultCollapsed = collapsed;
        result.setMaxLines(collapsed ? 2 : Integer.MAX_VALUE);
        result.scrollTo(0, 0);
    }

    private void toggleSpots() {
        if (leaf == null || !leaf.leafFound() || stillBitmap == null) {
            return;
        }
        showingSpots = !showingSpots;
        still.setImageBitmap(showingSpots ? leaf.annotated : stillBitmap);
    }

    private void showStill(Bitmap bmp) {
        stillBitmap = bmp;
        showingSpots = false;
        leaf = null;
        still.setImageBitmap(bmp);
        still.setVisibility(View.VISIBLE);
        preview.setVisibility(View.INVISIBLE);
        findViewById(R.id.frame).setVisibility(View.GONE);
        capture.setText("Retake");
    }

    private void backToLive() {
        discardUnsaved();
        still.setVisibility(View.GONE);
        preview.setVisibility(View.VISIBLE);
        findViewById(R.id.frame).setVisibility(View.VISIBLE);
        resultPanel.setVisibility(View.GONE);
        capture.setText("Capture");
        save.setEnabled(false);
        status.setText("Point at a plant, leaf, fruit or insect and tap Capture.");
    }

    /** Deletes a captured photo that was never saved, so private storage does not fill up. */
    private void discardUnsaved() {
        if (currentImage != null) {
            //noinspection ResultOfMethodCallIgnored
            currentImage.delete();
            currentImage = null;
        }
    }

    @Override
    protected void onDestroy() {
        if (isFinishing()) {
            discardUnsaved();
        }
        super.onDestroy();
    }

    private static Bitmap decode(File f) throws java.io.IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getAbsolutePath(), bounds);
        int sample = 1;
        while (Math.max(bounds.outWidth, bounds.outHeight) / sample > 1600) {
            sample *= 2;
        }
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        Bitmap bmp = BitmapFactory.decodeFile(f.getAbsolutePath(), opts);
        if (bmp == null) {
            return null;
        }
        int orientation = new ExifInterface(f.getAbsolutePath()).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        int degrees = orientation == ExifInterface.ORIENTATION_ROTATE_90 ? 90
                : orientation == ExifInterface.ORIENTATION_ROTATE_180 ? 180
                : orientation == ExifInterface.ORIENTATION_ROTATE_270 ? 270 : 0;
        if (degrees == 0) {
            return bmp;
        }
        Matrix m = new Matrix();
        m.postRotate(degrees);
        return Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), m, true);
    }

    private void saveObservation() {
        if (currentImage == null) {
            return;
        }
        Choices fc = Choices.of(fields, f -> f.name, f -> f.id, "No field");
        Form f = new Form(this)
                .choice("category", "Category", ObservationsActivity.CATEGORIES)
                .text("title", "Title", true)
                .choice("severity", "Severity", ObservationsActivity.SEVERITY_LABELS, ObservationsActivity.SEVERITY_VALUES)
                .choice("field", "Field", fc.labels, fc.values)
                .multiline("notes", "Notes");
        if (leaf != null && leaf.leafFound()) {
            f.set("notes", String.format(Locale.US, I18n.t("Leaf analysis (OpenCV): %.1f %% of the leaf discoloured, %d spot(s)."),
                    leaf.spotPct, leaf.spotCount));
            f.set("severity", leaf.spotPct >= 25 ? "3" : leaf.spotPct >= 5 ? "2" : leaf.spotPct >= com.aaris.vision.LeafAnalyzer.LIGHT_PCT ? "1" : "0");
        }
        if (outcome != null) {
            f.set("title", outcome.top.get(0).label);
            String task = outcome.model.task;
            f.set("category", "DISEASE".equals(task) ? "DISEASE" : "PEST".equals(task) || "INSECT".equals(task) ? "PEST" : "CROP");
        }
        Location loc = tracker.last();
        f.note(loc == null ? I18n.t("No GPS fix: the observation will be saved without a location.")
                : String.format(Locale.US, I18n.t("Location %.5f, %.5f (±%.0f m)"), loc.getLatitude(), loc.getLongitude(), loc.getAccuracy()));
        AlertDialog d = new AppDialog(this).setTitle("Save observation").setView(f.view())
                .setPositiveButton("Save", null).setNegativeButton("Cancel", null).create();
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String err = f.validate();
            if (err != null) {
                toast(err);
                return;
            }
            PlantObservation o = new PlantObservation();
            o.category = f.str("category");
            o.title = f.str("title");
            o.severity = Integer.parseInt(f.str("severity"));
            o.fieldId = Choices.id(f.str("field"));
            o.notes = f.str("notes");
            o.imagePath = currentImage.getAbsolutePath();
            o.aiPredictionId = outcome == null ? null : outcome.predictionId;
            if (loc != null) {
                o.latitude = loc.getLatitude();
                o.longitude = loc.getLongitude();
                o.locationAccuracyM = (double) loc.getAccuracy();
            }
            call(() -> s.observations.save(o), saved -> {
                d.dismiss();
                currentImage = null; // now owned by the observation
                toast("Observation saved.");
                backToLive();
            });
        }));
        d.show();
    }
}
