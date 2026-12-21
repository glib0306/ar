package com.aaris.service;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;

import com.aaris.core.Perm;
import com.aaris.core.Result;
import com.aaris.core.Session;
import com.aaris.data.AppDatabase;
import com.aaris.data.entity.AiModel;
import com.aaris.data.entity.AiPrediction;
import com.aaris.security.Hashing;
import com.aaris.ui.I18n;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.tensorflow.lite.DataType;
import org.tensorflow.lite.Interpreter;
import org.tensorflow.lite.Tensor;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Local CPU image classification with TensorFlow Lite (FR-004, SRS 8).
 * Models are imported by the user, checksummed with SHA-256 and verified again on each load.
 * Results are potential identifications, not confirmed diagnoses.
 */
public final class PlantRecognitionService extends BaseService {
    private static final long MAX_MODEL_BYTES = 300L * 1024 * 1024;
    private static final long MAX_LABEL_BYTES = 5L * 1024 * 1024;

    public static final class Prediction {
        public final String label;
        public final float confidence;

        Prediction(String label, float confidence) {
            this.label = label;
            this.confidence = confidence;
        }
    }

    public static final class Outcome {
        public AiModel model;
        public List<Prediction> top;
        public long inferenceMs;
        public long predictionId;
        public float threshold;

        public boolean confident() {
            return !top.isEmpty() && top.get(0).confidence >= threshold;
        }
    }

    private final Context context;
    private final SettingsService settings;
    private Interpreter interpreter;
    private AiModel loaded;
    private List<String> labels;

    public PlantRecognitionService(Context context, AppDatabase db, Session session, AuditService audit, SettingsService settings) {
        super(db, session, audit);
        this.context = context.getApplicationContext();
        this.settings = settings;
    }

    public File modelsDir() {
        File dir = new File(context.getFilesDir(), "models");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        return dir;
    }

    public List<AiModel> models() {
        return db.ai().allModels();
    }

    public AiModel activeModel() {
        long id = settings.getLong(SettingsService.AI_ACTIVE_MODEL, -1);
        AiModel m = id > 0 ? db.ai().findModel(id) : null;
        if (m == null) {
            List<AiModel> all = db.ai().allModels();
            m = all.isEmpty() ? null : all.get(0);
        }
        return m;
    }

    public Result<Void> setActive(AiModel model) {
        Result<Void> denied = deny(Perm.MODEL_MANAGE);
        if (denied != null) {
            return denied;
        }
        settings.put(SettingsService.AI_ACTIVE_MODEL, String.valueOf(model.id));
        audit.log("ACTIVATE_MODEL", "ai_models", model.id, model.name + " v" + model.version);
        return Result.ok(null);
    }

    public synchronized Result<AiModel> importModel(InputStream modelIn, InputStream labelsIn, String name, String version,
                                                    String task, String license, String dataset, float mean, float std) {
        Result<AiModel> denied = deny(Perm.MODEL_MANAGE);
        if (denied != null) {
            return denied;
        }
        return register(modelIn, labelsIn, name, version, task, license, dataset, mean, std, null);
    }

    /** Name and version of the model that ships inside the APK (assets/models). */
    public static final String BUNDLED_NAME = "AARIS leaf disease (PlantVillage)";
    public static final String BUNDLED_VERSION = "1";
    private static final String BUNDLED_ASSET = "models/leaf_disease_v1";
    /** Set once the bundled model was installed, so a model the user deleted does not come back. */
    private static final String BUNDLED_KEY = "ai.bundled_leaf_v1";

    /**
     * First run: copies the bundled leaf-disease model out of the APK and registers it, so
     * recognition works without importing anything. Runs at startup with nobody logged in, so it is
     * audited as the system. Does nothing once done, also after the user deleted the model.
     */
    public synchronized void installBundled() {
        if ("1".equals(settings.get(BUNDLED_KEY, "0"))) {
            return;
        }
        String notes;
        try (InputStream in = context.getAssets().open(BUNDLED_ASSET + ".notes.txt")) {
            notes = new String(readAll(in), java.nio.charset.StandardCharsets.UTF_8).trim();
        } catch (IOException e) {
            return;   // no bundled model in this build
        }
        if (db.ai().findModel(BUNDLED_NAME, BUNDLED_VERSION) == null) {
            try (InputStream model = context.getAssets().open(BUNDLED_ASSET + ".tflite");
                 InputStream labels = context.getAssets().open(BUNDLED_ASSET + ".labels.txt")) {
                Result<AiModel> r = register(model, labels, BUNDLED_NAME, BUNDLED_VERSION, "DISEASE",
                        "Model: Apache-2.0 (MobileNetV2 weights, Keras Applications). Training data: CC0 1.0.",
                        "PlantVillage, 39 classes: Arun Pandian J. and Geetharamani G., Mendeley Data, doi:10.17632/tywbtsjrjv.1",
                        127.5f, 127.5f, notes);
                if (!r.isOk()) {
                    android.util.Log.w("AARIS", "Bundled model not installed: " + r.error);
                    return;
                }
            } catch (IOException e) {
                android.util.Log.w("AARIS", "Bundled model not installed", e);
                return;
            }
        }
        settings.put(BUNDLED_KEY, "1");
    }

    private static byte[] readAll(InputStream in) throws IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        for (int n; (n = in.read(buf)) > 0; ) {
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    /**
     * Validates and stores a model. {@code evaluationNotes} non-null marks the bundled model, which
     * is installed by the system rather than by a logged-in user.
     */
    private Result<AiModel> register(InputStream modelIn, InputStream labelsIn, String name, String version,
                                     String task, String license, String dataset, float mean, float std,
                                     String evaluationNotes) {
        if (blank(name) || blank(version)) {
            return Result.fail("Enter a model name and version.");
        }
        if (std == 0) {
            return Result.fail("Input standard deviation cannot be 0.");
        }
        String base = UUID.randomUUID().toString();
        File modelFile = new File(modelsDir(), base + ".tflite");
        File labelFile = new File(modelsDir(), base + ".labels.txt");
        try {
            String sha = copyHashed(modelIn, modelFile, MAX_MODEL_BYTES);
            copyHashed(labelsIn, labelFile, MAX_LABEL_BYTES);
            if (!isTfliteFile(modelFile)) {
                throw new IOException("The file is not a TensorFlow Lite model (.tflite).");
            }
            List<String> labelList = readLabels(labelFile);
            AiModel m = new AiModel();
            Interpreter probe = new Interpreter(modelFile, new Interpreter.Options().setNumThreads(1));
            try {
                Tensor in = probe.getInputTensor(0);
                int[] shape = in.shape();
                if (shape.length != 4 || shape[0] != 1 || shape[3] != 3) {
                    throw new IOException("Expected an image classifier with input [1, height, width, 3].");
                }
                DataType type = in.dataType();
                if (type != DataType.FLOAT32 && type != DataType.UINT8 && type != DataType.INT8) {
                    throw new IOException(String.format(Locale.US, I18n.t("Unsupported input type %s"), type));
                }
                int[] outShape = probe.getOutputTensor(0).shape();
                if (outShape.length != 2 || outShape[0] != 1) {
                    throw new IOException("Expected a classifier output of shape [1, classes].");
                }
                if (outShape[1] != labelList.size()) {
                    throw new IOException(String.format(Locale.US, I18n.t("The model has %d classes but the labels file has %d lines."),
                            outShape[1], labelList.size()));
                }
                m.inputHeight = shape[1];
                m.inputWidth = shape[2];
                m.inputDataType = type.name();
                m.outputClasses = outShape[1];
            } finally {
                probe.close();
            }
            m.name = name.trim();
            m.version = version.trim();
            m.task = task;
            m.modelType = "TFLITE_IMAGE_CLASSIFIER";
            m.filePath = modelFile.getAbsolutePath();
            m.labelsPath = labelFile.getAbsolutePath();
            m.sha256 = sha;
            m.inputMean = mean;
            m.inputStd = std;
            m.license = trimOrNull(license);
            m.datasetReference = trimOrNull(dataset);
            m.supportedAppVersion = ">=0.1.0";
            m.evaluationNotes = evaluationNotes;
            m.importedAt = System.currentTimeMillis();
            m.id = db.ai().insertModel(m);
            if (evaluationNotes == null) {
                audit.log("IMPORT_MODEL", "ai_models", m.id, m.name + " v" + m.version + " sha256=" + sha);
            } else {
                audit.logAs(null, "system (first run)", "INSTALL_BUNDLED_MODEL", "ai_models", m.id,
                        m.name + " v" + m.version + " sha256=" + sha);
            }
            return Result.ok(m);
        } catch (android.database.sqlite.SQLiteConstraintException e) {
            deleteQuietly(modelFile, labelFile);
            return Result.fail("A model with this name and version already exists.");
        } catch (Exception e) {
            deleteQuietly(modelFile, labelFile);
            return Result.fail(String.format(Locale.US, I18n.t("Model import failed: %s"), I18n.t(e.getMessage())));
        }
    }

    public synchronized Result<Void> deleteModel(AiModel model) {
        Result<Void> denied = deny(Perm.MODEL_MANAGE);
        if (denied != null) {
            return denied;
        }
        if (loaded != null && loaded.id == model.id) {
            unload();
        }
        db.ai().deleteModel(model);
        deleteQuietly(new File(model.filePath), new File(model.labelsPath));
        audit.log("DELETE_MODEL", "ai_models", model.id, model.name);
        return Result.ok(null);
    }

    /** Recomputes the file checksum and compares it with the registered value. */
    public Result<Void> verify(AiModel model) {
        try {
            String actual = Hashing.sha256(new File(model.filePath));
            if (!actual.equalsIgnoreCase(model.sha256)) {
                audit.log("MODEL_CHECKSUM_MISMATCH", "ai_models", model.id, null);
                return Result.fail("Checksum mismatch: the model file was modified or is corrupted. Re-import it.");
            }
            return Result.ok(null);
        } catch (IOException e) {
            return Result.fail("Model file is missing. Re-import it or restore a backup.");
        }
    }

    private Result<Void> ensureLoaded(AiModel model) {
        if (loaded != null && loaded.id == model.id && interpreter != null) {
            return Result.ok(null);
        }
        unload();
        Result<Void> ok = verify(model);
        if (!ok.isOk()) {
            return ok;
        }
        try {
            int threads = Math.max(1, Math.min(8, settings.getInt(SettingsService.AI_THREADS, 2)));
            interpreter = new Interpreter(new File(model.filePath), new Interpreter.Options().setNumThreads(threads));
            labels = readLabels(new File(model.labelsPath));
            loaded = model;
            return Result.ok(null);
        } catch (Exception e) {
            unload();
            return Result.fail(String.format(Locale.US, I18n.t("Could not load the model: %s"), I18n.t(e.getMessage())));
        }
    }

    /** Releases the interpreter and its native memory (SRS 8.5 model unloading). */
    public synchronized void unload() {
        if (interpreter != null) {
            interpreter.close();
        }
        interpreter = null;
        loaded = null;
        labels = null;
    }

    public synchronized Result<Outcome> classify(Bitmap bitmap, String imagePath) {
        AiModel model = activeModel();
        if (model == null) {
            return Result.fail("No AI model is installed. Import a .tflite classifier under More > AI models.");
        }
        Result<Void> load = ensureLoaded(model);
        if (!load.isOk()) {
            return Result.fail(load.error);
        }
        long start = System.nanoTime();
        float[] probs = run(bitmap);
        long ms = (System.nanoTime() - start) / 1_000_000;

        List<Prediction> all = new ArrayList<>();
        for (int i = 0; i < probs.length; i++) {
            all.add(new Prediction(labels.get(i), probs[i]));
        }
        Collections.sort(all, (a, b) -> Float.compare(b.confidence, a.confidence));
        List<Prediction> top = new ArrayList<>(all.subList(0, Math.min(3, all.size())));

        Outcome outcome = new Outcome();
        outcome.model = model;
        outcome.top = top;
        outcome.inferenceMs = ms;
        outcome.threshold = settings.getFloat(SettingsService.AI_CONFIDENCE, 0.6f);

        AiPrediction p = new AiPrediction();
        p.modelId = model.id;
        p.imagePath = imagePath;
        p.topLabel = top.isEmpty() ? null : top.get(0).label;
        p.confidence = top.isEmpty() ? 0 : top.get(0).confidence;
        p.resultsJson = toJson(top);
        p.inferenceMs = ms;
        p.createdAt = System.currentTimeMillis();
        outcome.predictionId = db.ai().insertPrediction(p);
        return Result.ok(outcome);
    }

    /** Average latency over several runs on a synthetic image (NFR-002 benchmarking). */
    public synchronized Result<String> benchmark(AiModel model, int runs) {
        Result<Void> load = ensureLoaded(model);
        if (!load.isOk()) {
            return Result.fail(load.error);
        }
        Bitmap img = Bitmap.createBitmap(model.inputWidth, model.inputHeight, Bitmap.Config.ARGB_8888);
        img.eraseColor(Color.rgb(90, 140, 60));
        run(img); // warm-up
        long total = 0;
        long worst = 0;
        for (int i = 0; i < runs; i++) {
            long t = System.nanoTime();
            run(img);
            long ms = (System.nanoTime() - t) / 1_000_000;
            total += ms;
            worst = Math.max(worst, ms);
        }
        int threads = settings.getInt(SettingsService.AI_THREADS, 2);
        return Result.ok(String.format(Locale.US, I18n.t(
                "%d runs on %d CPU thread(s): average %d ms, worst %d ms. SRS target: under 3000 ms."),
                runs, threads, total / runs, worst));
    }

    private float[] run(Bitmap source) {
        Tensor inT = interpreter.getInputTensor(0);
        int w = loaded.inputWidth;
        int h = loaded.inputHeight;
        Bitmap img = w == h && com.aaris.vision.LeafAnalyzer.available()
                ? com.aaris.vision.LeafAnalyzer.squareResize(source, w)   // OpenCV area resize (phase 3 preprocessing)
                : Bitmap.createScaledBitmap(centerCrop(source), w, h, true);
        int[] px = new int[w * h];
        img.getPixels(px, 0, w, 0, 0, w, h);

        DataType type = inT.dataType();
        ByteBuffer input = ByteBuffer.allocateDirect(w * h * 3 * (type == DataType.FLOAT32 ? 4 : 1)).order(ByteOrder.nativeOrder());
        Tensor.QuantizationParams qin = inT.quantizationParams();
        for (int c : px) {
            int[] rgb = {(c >> 16) & 0xFF, (c >> 8) & 0xFF, c & 0xFF};
            for (int v : rgb) {
                if (type == DataType.FLOAT32) {
                    input.putFloat((v - loaded.inputMean) / loaded.inputStd);
                } else if (type == DataType.UINT8) {
                    input.put((byte) v);
                } else {
                    float scale = qin.getScale();
                    int q = scale > 0
                            ? Math.round(((v - loaded.inputMean) / loaded.inputStd) / scale + qin.getZeroPoint())
                            : v - 128;
                    input.put((byte) Math.max(-128, Math.min(127, q)));
                }
            }
        }
        input.rewind();

        Tensor outT = interpreter.getOutputTensor(0);
        int n = outT.shape()[1];
        float[] probs = new float[n];
        if (outT.dataType() == DataType.FLOAT32) {
            float[][] out = new float[1][n];
            interpreter.run(input, out);
            probs = out[0];
        } else {
            byte[][] out = new byte[1][n];
            interpreter.run(input, out);
            Tensor.QuantizationParams q = outT.quantizationParams();
            float scale = q.getScale() == 0 ? 1f / 255f : q.getScale();
            for (int i = 0; i < n; i++) {
                int raw = outT.dataType() == DataType.UINT8 ? (out[0][i] & 0xFF) : out[0][i];
                probs[i] = (raw - q.getZeroPoint()) * scale;
            }
        }
        return normalize(probs);
    }

    /** Applies softmax when the model outputs logits rather than probabilities. */
    public static float[] normalize(float[] v) {
        float sum = 0;
        boolean outside = false;
        for (float x : v) {
            sum += x;
            outside |= x < 0 || x > 1;
        }
        if (!outside && Math.abs(sum - 1f) < 0.1f) {
            return v;
        }
        float max = Float.NEGATIVE_INFINITY;
        for (float x : v) {
            max = Math.max(max, x);
        }
        double total = 0;
        double[] e = new double[v.length];
        for (int i = 0; i < v.length; i++) {
            e[i] = Math.exp(v[i] - max);
            total += e[i];
        }
        float[] out = new float[v.length];
        for (int i = 0; i < v.length; i++) {
            out[i] = (float) (e[i] / total);
        }
        return out;
    }

    private static Bitmap centerCrop(Bitmap b) {
        if (b.getWidth() == b.getHeight()) {
            return b;
        }
        int size = Math.min(b.getWidth(), b.getHeight());
        return Bitmap.createBitmap(b, (b.getWidth() - size) / 2, (b.getHeight() - size) / 2, size, size);
    }

    private static String toJson(List<Prediction> top) {
        JSONArray arr = new JSONArray();
        try {
            for (Prediction p : top) {
                arr.put(new JSONObject().put("label", p.label).put("confidence", (double) p.confidence));
            }
        } catch (JSONException ignored) {
            // Values are always valid.
        }
        return arr.toString();
    }

    private static String copyHashed(InputStream in, File dest, long maxBytes) throws IOException {
        MessageDigest md = Hashing.newDigest();
        long total = 0;
        try (InputStream din = new DigestInputStream(in, md); OutputStream out = new FileOutputStream(dest)) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = din.read(buf)) > 0) {
                total += n;
                if (total > maxBytes) {
                    throw new IOException("File is too large.");
                }
                out.write(buf, 0, n);
            }
        }
        if (total == 0) {
            throw new IOException("File is empty.");
        }
        return Hashing.hex(md.digest());
    }

    /** TFLite flatbuffers carry the identifier "TFL3" at byte offset 4. */
    private static boolean isTfliteFile(File f) throws IOException {
        byte[] head = new byte[8];
        try (InputStream in = new FileInputStream(f)) {
            if (in.read(head) != 8) {
                return false;
            }
        }
        return head[4] == 'T' && head[5] == 'F' && head[6] == 'L' && head[7] == '3';
    }

    private static List<String> readLabels(File f) throws IOException {
        List<String> out = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                line = line.trim();
                if (!line.isEmpty()) {
                    out.add(line);
                }
            }
        }
        if (out.isEmpty()) {
            throw new IOException("The labels file is empty.");
        }
        return out;
    }

    private static void deleteQuietly(File... files) {
        for (File f : files) {
            if (f != null) {
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            }
        }
    }
}
