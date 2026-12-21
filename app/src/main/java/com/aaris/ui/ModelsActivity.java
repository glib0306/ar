package com.aaris.ui;

import android.net.Uri;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;

import com.aaris.core.Perm;
import com.aaris.core.Result;
import com.aaris.data.entity.AiModel;

import java.io.InputStream;
import java.util.List;
import java.util.Locale;

/** AI model registry: import, checksum verification, activation and CPU benchmarking (SRS 8.4, 8.5). */
public class ModelsActivity extends RecordListActivity<AiModel> {
    private static final String[] TASKS = {"PLANT", "DISEASE", "PEST", "FRUIT", "LIVESTOCK", "INSECT", "SOIL", "OTHER"};
    private Uri modelUri;
    private long activeId = -1;

    private final ActivityResultLauncher<String[]> pickLabels =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null && modelUri != null) {
                    describe(modelUri, uri);
                }
            });

    private final ActivityResultLauncher<String[]> pickModel =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    modelUri = uri;
                    toast("Now choose the labels .txt file (one class name per line).");
                    pickLabels.launch(new String[]{"text/plain", "*/*"});
                }
            });
    @Override
    protected String screenTitle() {
        return "AI models";
    }

    @Override
    protected List<AiModel> load() {
        AiModel active = s.recognition.activeModel();
        activeId = active == null ? -1 : active.id;
        return s.recognition.models();
    }

    @Override
    protected void onLoaded(List<AiModel> items) {
        header.setVisibility(android.view.View.VISIBLE);
        header.setText("Import a TensorFlow Lite image classifier (input [1,H,W,3], output [1,classes]) with its labels file. "
                + "Models run on the CPU only and are verified with SHA-256 before every load. "
                + "Evaluate a model on your own crops before relying on it.");
    }

    @Override
    protected boolean canAdd() {
        return s.session.has(Perm.MODEL_MANAGE);
    }

    @Override
    protected boolean canDelete() {
        return s.session.has(Perm.MODEL_MANAGE);
    }

    @Override
    protected String title(AiModel m) {
        return m.name + " v" + m.version + (m.id == activeId ? "  ✓ " + I18n.t("active") : "");
    }

    @Override
    protected String subtitle(AiModel m) {
        return String.format(Locale.US, I18n.t("%s · %d classes · %dx%d %s · sha256 %s…"),
                m.task, m.outputClasses, m.inputWidth, m.inputHeight, m.inputDataType, m.sha256.substring(0, 12));
    }

    @Override
    protected void onAdd() {
        pickModel.launch(new String[]{"application/octet-stream", "*/*"});
    }

    private void describe(Uri model, Uri labels) {
        Form f = new Form(this)
                .text("name", "Model name", true)
                .text("version", "Version", true)
                .choice("task", "Task", TASKS)
                .text("license", "License", false)
                .text("dataset", "Training dataset", false)
                .signedDecimal("mean", "Input mean (float models)", true)
                .decimal("std", "Input std (float models)", true)
                .note("Mean/std normalise pixels as (value - mean) / std. 127.5/127.5 gives [-1,1] (MobileNet); "
                        + "0/255 gives [0,1]. Ignored for uint8 models.");
        f.set("version", "1").set("mean", 127.5).set("std", 127.5);
        AlertDialog d = new AppDialog(this).setTitle("Import model").setView(f.view())
                .setPositiveButton("Import", null).setNegativeButton("Cancel", null).create();
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String err = f.validate();
            if (err != null) {
                toast(err);
                return;
            }
            String name = f.str("name");
            String version = f.str("version");
            String task = f.str("task");
            String license = f.str("license");
            String dataset = f.str("dataset");
            float mean = f.dbl("mean").floatValue();
            float std = f.dbl("std").floatValue();
            d.dismiss();
            toast("Importing and validating the model…");
            call(() -> {
                try (InputStream mi = getContentResolver().openInputStream(model);
                     InputStream li = getContentResolver().openInputStream(labels)) {
                    if (mi == null || li == null) {
                        return Result.fail("Cannot open the selected files.");
                    }
                    return s.recognition.importModel(mi, li, name, version, task, license, dataset, mean, std);
                }
            }, m -> {
                toast(String.format(Locale.US, I18n.t("Imported %s (%d classes)."), m.name, m.outputClasses));
                reload();
            });
        }));
        d.show();
    }

    @Override
    protected void onItemClick(AiModel m) {
        String[] options = {"Set as active model", "Verify checksum", "Benchmark on this CPU", "Details"};
        new AppDialog(this).setTitle(m.name).setItems(options, (d, which) -> {
            switch (which) {
                case 0:
                    call(() -> s.recognition.setActive(m), v -> reload());
                    break;
                case 1:
                    call(() -> s.recognition.verify(m), v -> toast("Checksum OK: the model file is unchanged."));
                    break;
                case 2:
                    toast("Running benchmark…");
                    call(() -> s.recognition.benchmark(m, 10), r -> info("Benchmark", r));
                    break;
                default:
                    info(m.name, I18n.label("Version:") + m.version + "\n" + I18n.label("Task:") + m.task + "\n" + I18n.label("Type:") + m.modelType
                            + "\n" + I18n.label("Input:") + m.inputWidth + "x" + m.inputHeight + " " + m.inputDataType
                            + "\n" + I18n.label("Classes:") + m.outputClasses + "\n" + I18n.label("License:") + nz(m.license)
                            + "\n" + I18n.label("Dataset:") + nz(m.datasetReference) + "\nSHA-256: " + m.sha256
                            + "\n" + I18n.label("Imported:") + Ui.dateTime(m.importedAt)
                            + (m.evaluationNotes == null ? "" : "\n\n" + m.evaluationNotes));
            }
        }).show();
    }

    private static String nz(String v) {
        return v == null ? I18n.t("not recorded") : v;
    }

    @Override
    protected Result<?> delete(AiModel m) {
        return s.recognition.deleteModel(m);
    }
}
