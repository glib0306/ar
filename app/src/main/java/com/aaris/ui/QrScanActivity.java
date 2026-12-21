package com.aaris.ui;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import com.aaris.core.QrCodes;
import com.aaris.core.Result;
import com.google.common.util.concurrent.ListenableFuture;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Reads a QR code with the camera (frames are decoded on the phone, nothing is sent anywhere),
 * from a photo, or lets the user type the ID. Returns the text in {@link #EXTRA_TEXT}.
 */
public class QrScanActivity extends BaseActivity {
    public static final String EXTRA_TEXT = "text";
    public static final String EXTRA_PROMPT = "prompt";

    private PreviewView preview;
    private TextView status;
    private ExecutorService analyzer;
    private final AtomicBoolean done = new AtomicBoolean();

    private final ActivityResultLauncher<String> camera =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    startCamera();
                } else {
                    status.setText("Camera permission not granted. Read the code from a photo or type the ID.");
                }
            });

    private final ActivityResultLauncher<String> photo =
            registerForActivityResult(new ActivityResultContracts.GetContent(), this::readPhoto);

    public static Intent intent(Context c, String prompt) {
        return new Intent(c, QrScanActivity.class).putExtra(EXTRA_PROMPT, prompt);
    }

    /** The scanned text from a result, or null. */
    public static String text(int resultCode, Intent data) {
        return resultCode == Activity.RESULT_OK && data != null ? data.getStringExtra(EXTRA_TEXT) : null;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (redirected) {
            return;
        }
        LinearLayout root = Ui.column(this, 0);
        root.addView(Chrome.header(this, true, null));
        LinearLayout top = Ui.column(this, 14);
        TextView title = Chrome.text(this, "Scan QR code", 22, Chrome.WHITE, true);
        Chrome.glow(title);
        top.addView(title);
        String prompt = getIntent().getStringExtra(EXTRA_PROMPT);
        top.addView(Chrome.text(this, prompt == null ? I18n.t("Hold the QR label inside the frame.") : prompt, 14, Chrome.TEXT_DIM, false));
        root.addView(top);

        FrameLayout stage = new FrameLayout(this);
        preview = new PreviewView(this);
        preview.setScaleType(PreviewView.ScaleType.FILL_CENTER);
        stage.addView(preview, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        stage.addView(new Frame(this), new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(stage, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout bottom = Ui.column(this, 14);
        status = Chrome.text(this, "Starting the camera…", 14, Chrome.TEXT_DIM, false);
        status.setGravity(Gravity.CENTER_HORIZONTAL);
        bottom.addView(status);
        bottom.addView(Chrome.action(this, "Read from a photo", Glyph.Kind.IMAGE, true, v -> photo.launch("image/*")));
        bottom.addView(Chrome.action(this, "Type the ID", Glyph.Kind.CLIPBOARD, true, v -> typeId()));
        root.addView(bottom);
        setContentView(root);

        analyzer = Executors.newSingleThreadExecutor();
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            camera.launch(Manifest.permission.CAMERA);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (analyzer != null) {
            analyzer.shutdown();
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(this);
        future.addListener(() -> {
            try {
                ProcessCameraProvider provider = future.get();
                Preview p = new Preview.Builder().build();
                p.setSurfaceProvider(preview.getSurfaceProvider());
                ImageAnalysis analysis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build();
                analysis.setAnalyzer(analyzer, this::analyze);
                provider.unbindAll();
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, p, analysis);
                status.setText("Looking for a QR code…");
            } catch (Exception e) {
                status.setText("Camera unavailable. Read the code from a photo or type the ID.");
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void analyze(@NonNull ImageProxy image) {
        try {
            if (done.get()) {
                return;
            }
            ImageProxy.PlaneProxy y = image.getPlanes()[0];
            ByteBuffer buf = y.getBuffer();
            int stride = y.getRowStride();
            // The last row may be shorter than the stride; pad so every row is complete.
            byte[] bytes = new byte[Math.max(buf.remaining(), stride * image.getHeight())];
            buf.get(bytes, 0, buf.remaining());
            String text = QrCodes.decodeLuma(bytes, stride, image.getWidth(), image.getHeight());
            if (text != null && done.compareAndSet(false, true)) {
                runOnUiThread(() -> finishWith(text));
            }
        } catch (RuntimeException ignored) {
            // A frame that cannot be read is skipped; the next one is tried.
        } finally {
            image.close();
        }
    }

    private void readPhoto(Uri uri) {
        if (uri == null) {
            return;
        }
        status.setText("Reading the photo…");
        call(() -> {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(in, null, o);
            }
            o.inSampleSize = 1;
            while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 2000) {
                o.inSampleSize *= 2;
            }
            o.inJustDecodeBounds = false;
            Bitmap b;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                b = BitmapFactory.decodeStream(in, null, o);
            }
            if (b == null) {
                return Result.ok(new String[]{null, "That file is not a picture. Choose a photo of the QR code."});
            }
            int[] px = new int[b.getWidth() * b.getHeight()];
            b.getPixels(px, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight());
            String text = QrCodes.decodeArgb(px, b.getWidth(), b.getHeight());
            b.recycle();
            return Result.ok(new String[]{text, text == null
                    ? I18n.t("No QR code found in that photo. Use a sharp, well-lit photo with the whole code in view.") : null});
        }, r -> {
            if (r[0] == null) {
                status.setText(r[1]);
            } else if (done.compareAndSet(false, true)) {
                finishWith(r[0]);
            }
        });
    }

    private void typeId() {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        input.setHint("Tag or ID number");
        FrameLayout box = new FrameLayout(this);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, 0, pad, 0);
        box.addView(input);
        new AppDialog(this).setTitle("Type the ID").setView(box)
                .setPositiveButton("Look up", (d, w) -> {
                    String t = input.getText().toString().trim();
                    if (!t.isEmpty() && done.compareAndSet(false, true)) {
                        finishWith(t);
                    }
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void finishWith(String text) {
        if (!alive()) {
            return;
        }
        setResult(RESULT_OK, new Intent().putExtra(EXTRA_TEXT, text));
        finish();
    }

    /** Scan frame: four glowing corners around a centred square. */
    private static final class Frame extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();

        Frame(Context c) {
            super(c);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(Chrome.GLOW);
            paint.setStrokeWidth(Ui.dp(c, 5));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float side = Math.min(getWidth(), getHeight()) * 0.62f;
            r.set((getWidth() - side) / 2, (getHeight() - side) / 2, (getWidth() + side) / 2, (getHeight() + side) / 2);
            float l = side * 0.18f;
            canvas.drawLine(r.left, r.top, r.left + l, r.top, paint);
            canvas.drawLine(r.left, r.top, r.left, r.top + l, paint);
            canvas.drawLine(r.right, r.top, r.right - l, r.top, paint);
            canvas.drawLine(r.right, r.top, r.right, r.top + l, paint);
            canvas.drawLine(r.left, r.bottom, r.left + l, r.bottom, paint);
            canvas.drawLine(r.left, r.bottom, r.left, r.bottom - l, paint);
            canvas.drawLine(r.right, r.bottom, r.right - l, r.bottom, paint);
            canvas.drawLine(r.right, r.bottom, r.right, r.bottom - l, paint);
        }
    }
}
