package com.aaris.ui;

import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;

import com.aaris.core.Async;
import com.aaris.core.Result;
import com.aaris.data.entity.ArProject;
import com.aaris.data.entity.Model3DAsset;
import com.aaris.gltf.GltfModel;
import com.aaris.scene.SceneObject;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 3D models and layouts (FR-003, SRS 9). As a viewer it shows one model and names the part you
 * tap. As a layout editor it places models on a ground grid in metres; layouts are saved and can be
 * opened in AR on ARCore phones. This screen is also the non-AR fallback for AR layouts.
 */
public class SceneActivity extends BaseActivity {
    static final String EXTRA_PROJECT = "project";
    static final String EXTRA_MODEL = "model";

    private SceneView view;
    private TextView title;
    private TextView status;
    private LinearLayout bar;
    private boolean viewer;
    private String viewerKey;
    private ArProject project;
    private boolean dirty;
    private String pendingAdd;

    public static Intent viewer(Context c, String modelKey) {
        return new Intent(c, SceneActivity.class).putExtra(EXTRA_MODEL, modelKey);
    }

    public static Intent layout(Context c, long projectId) {
        return new Intent(c, SceneActivity.class).putExtra(EXTRA_PROJECT, projectId);
    }

    private final ActivityResultLauncher<String[]> importer =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::importFrom);

    private final ActivityResultLauncher<Intent> arLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> {
                if (project != null && project.id != 0) {
                    openProject(project.id);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (redirected) {
            return;
        }
        viewerKey = getIntent().getStringExtra(EXTRA_MODEL);
        viewer = viewerKey != null;
        LinearLayout root = Ui.column(this, 0);
        root.setBackgroundColor(0xFF0B1F14);
        root.addView(Chrome.header(this, true, null));
        LinearLayout top = Ui.column(this, 12);
        title = Chrome.text(this, viewer ? "3D model" : "3D layout", 19, Chrome.WHITE, true);
        top.addView(title);
        root.addView(top);

        FrameLayout frame = new FrameLayout(this);
        view = new SceneView(this);
        view.setEditable(!viewer);
        frame.addView(view);
        status = Chrome.text(this, "", 13, Chrome.TEXT_DIM, false);
        status.setBackgroundColor(0xCC0B1F14);
        int p = Ui.dp(this, 10);
        status.setPadding(p, Ui.dp(this, 6), p, Ui.dp(this, 6));
        frame.addView(status, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
        root.addView(frame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        bar = Ui.row(this);
        bar.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 8));
        root.addView(bar);
        setContentView(root);
        view.setListener(listener);

        if (viewer) {
            buildViewerBar();
            showModel(viewerKey);
        } else {
            buildLayoutBar();
            long id = getIntent().getLongExtra(EXTRA_PROJECT, 0);
            if (id > 0) {
                openProject(id);
            } else {
                project = new ArProject();
                project.name = "";
                title.setText("New 3D layout");
                status.setText("Tap Add to choose a model, then tap the grid to place it. Each square is 1 m.");
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!redirected) {
            view.onResume();
        }
    }

    @Override
    protected void onPause() {
        if (!redirected) {
            view.onPause();
        }
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        if (!viewer && dirty) {
            new AppDialog(this).setTitle("Save the layout?")
                    .setMessage("You placed or moved objects since the last save.")
                    .setPositiveButton("Save", (d, w) -> save(this::finish))
                    .setNegativeButton("Discard", (d, w) -> finish())
                    .setNeutralButton("Cancel", null).show();
            return;
        }
        super.onBackPressed();
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }

    // ------------------------------------------------------------------ viewer

    private void buildViewerBar() {
        bar.removeAllViews();
        bar.addView(Chrome.barButton(this, "Parts", Glyph.Kind.CLIPBOARD, v -> showParts()));
        bar.addView(Chrome.barButton(this, "Models", Glyph.Kind.CUBE, v -> chooseModel(key -> {
            viewerKey = key;
            showModel(key);
        })));
        bar.addView(Chrome.barButton(this, "Layout", Glyph.Kind.GRID, v -> {
            startActivity(layout(this, 0).putExtra("add", viewerKey));
        }));
        bar.addView(Chrome.barButton(this, "Import", Glyph.Kind.DOWNLOAD, v -> importModel()));
    }

    private void showModel(String key) {
        status.setText("Loading…");
        load(key, l -> {
            title.setText(l.title);
            List<SceneObject> one = new ArrayList<>();
            one.add(new SceneObject(key, 0, 0, 0, 0, 1f, null));
            view.setObjects(one);
            view.provide(l);
            view.frameAll();
            status.setText(describe(l) + "\n" + I18n.t("Tap a part to name it · drag to turn · pinch to zoom"));
        });
    }

    private static String describe(SceneModels.Loaded l) {
        StringBuilder sb = new StringBuilder();
        float w = l.max[0] - l.min[0];
        float h = l.max[1] - l.min[1];
        float d = l.max[2] - l.min[2];
        sb.append(String.format(Locale.US, "%.2f × %.2f × %.2f m", w, d, h));
        if (l.gltf != null) {
            sb.append(String.format(Locale.US, I18n.t(" · %d parts · %,d triangles"), l.gltf.parts.size(), l.gltf.triangleCount));
        }
        if (l.notes != null) {
            sb.append("\n").append(l.notes);
        }
        return sb.toString();
    }

    private void showParts() {
        SceneModels.Loaded l = view.renderer.model(viewerKey);
        if (l == null || l.gltf == null) {
            info("Parts", "This model is a wireframe drawing without named parts.");
            return;
        }
        StringBuilder sb = new StringBuilder();
        List<String> seen = new ArrayList<>();
        for (GltfModel.Part p : l.gltf.parts) {
            if (p.name == null || seen.contains(p.name)) {
                continue;
            }
            seen.add(p.name);
            sb.append("• ").append(p.name);
            if (p.description != null) {
                sb.append("zh".equals(I18n.active()) ? "：" : ": ").append(p.description);
            }
            sb.append("\n");
        }
        info(l.title, sb.length() == 0 ? I18n.t("The model's parts have no names.") : sb.toString().trim());
    }

    // ------------------------------------------------------------------ layout

    private void buildLayoutBar() {
        bar.removeAllViews();
        bar.addView(Chrome.barButton(this, "Add", Glyph.Kind.PLUS, v -> chooseModel(key -> {
            pendingAdd = key;
            load(key, l -> status.setText(String.format(Locale.US, I18n.t("Tap the grid where the %s should go."),
                    I18n.t(l.title).toLowerCase(Locale.ROOT))));
        })));
        bar.addView(Chrome.barButton(this, "Edit", Glyph.Kind.SLIDERS, v -> editSelected()));
        bar.addView(Chrome.barButton(this, "Save", Glyph.Kind.SAVE, v -> save(null)));
        bar.addView(Chrome.barButton(this, "AR", Glyph.Kind.SCAN, v -> openAr()));
        bar.addView(Chrome.barButton(this, "More", Glyph.Kind.GEAR, v -> more()));
        String add = getIntent().getStringExtra("add");
        if (add != null) {
            load(add, l -> {
                SceneObject o = new SceneObject(add, 0, 0, 0, 0, l.defaultScale(), null);
                view.provide(l);
                view.add(o);
                view.frameAll();
                dirty = true;
                status.setText(selectionText(o));
            });
        }
    }

    private void openProject(long id) {
        call(() -> {
            ArProject p = s.scenes.project(id);
            if (p == null) {
                return Result.fail("This layout was deleted.");
            }
            List<SceneObject> objs = s.scenes.objects(id);
            List<String> problems = new ArrayList<>();
            for (SceneObject o : objs) {
                try {
                    SceneModels.load(this, s, o.modelKey);
                } catch (Exception e) {
                    problems.add(I18n.t(e.getMessage()));
                }
            }
            return Result.ok(new Object[]{p, objs, problems});
        }, r -> {
            project = (ArProject) r[0];
            @SuppressWarnings("unchecked") List<SceneObject> objs = (List<SceneObject>) r[1];
            @SuppressWarnings("unchecked") List<String> problems = (List<String>) r[2];
            title.setText(project.name);
            for (SceneObject o : objs) {
                try {
                    view.provide(SceneModels.load(this, s, o.modelKey));
                } catch (Exception ignored) {
                    // Reported below.
                }
            }
            view.setObjects(objs);
            view.frameAll();
            dirty = false;
            String base = String.format(Locale.US, I18n.t("%d object(s). Tap one to select it; drag it to move; pinch or twist with two fingers to resize or turn it."), objs.size());
            status.setText(problems.isEmpty() ? base : base + "\n" + I18n.label("Not shown:") + String.join("; ", problems));
        });
    }

    private final SceneView.Listener listener = new SceneView.Listener() {
        @Override
        public void onGroundTap(float x, float z) {
            if (pendingAdd == null) {
                return;
            }
            String key = pendingAdd;
            pendingAdd = null;
            SceneModels.Loaded l = view.renderer.model(key);
            if (l == null) {
                return;
            }
            SceneObject o = new SceneObject(key, round(x), 0, round(z), 0, l.defaultScale(), null);
            view.add(o);
            dirty = true;
        }

        @Override
        public void onSelect(SceneObject o) {
            if (viewer) {
                return;
            }
            status.setText(o == null ? (pendingAdd != null ? status.getText().toString()
                    : I18n.t("Tap an object to select it, or Add to place another.")) : selectionText(o));
        }

        @Override
        public void onEdited(SceneObject o) {
            dirty = true;
            status.setText(selectionText(o));
        }

        @Override
        public void onPart(String name, String description) {
            SceneModels.Loaded l = view.renderer.model(viewerKey);
            if (name == null) {
                status.setText(l == null ? "" : describe(l) + "\n" + I18n.t("Tap a part to name it · drag to turn · pinch to zoom"));
            } else {
                status.setText(name + (description == null ? "" : "\n" + description));
            }
        }
    };

    private static float round(float v) {
        return Math.round(v * 10f) / 10f;
    }

    private String selectionText(SceneObject o) {
        SceneModels.Loaded l = view.renderer.model(o.modelKey);
        String name = l == null ? I18n.t("Object") : I18n.t(l.title);
        String size = o.scale >= 0.999f && o.scale <= 1.001f ? I18n.t("full size")
                : o.scale < 1 ? String.format(Locale.US, I18n.t("scale 1:%.0f"), 1 / o.scale) : String.format(Locale.US, I18n.t("%.1f× size"), o.scale);
        return String.format(Locale.US, I18n.t("%s%s · at %.1f m, %.1f m · turned %.0f° · %s"), name,
                o.label == null ? "" : " (\"" + o.label + "\")", o.x, o.z, o.yawDeg, size);
    }

    private void editSelected() {
        SceneObject o = view.selected();
        if (o == null) {
            toast("Tap an object first.");
            return;
        }
        Form f = new Form(this)
                .text("label", "Label shown above it (annotation)", false)
                .signedDecimal("x", "Across (m)", true)
                .signedDecimal("z", "Along (m)", true)
                .signedDecimal("yaw", "Turn (degrees)", true)
                .decimal("scale", "Size (1 = full size)", true);
        f.set("label", o.label).set("x", (double) o.x).set("z", (double) o.z).set("yaw", (double) o.yawDeg).set("scale", (double) o.scale);
        new AppDialog(this).setTitle("Edit object").setView(f.view())
                .setPositiveButton("Apply", (d, w) -> {
                    String err = f.validate();
                    if (err != null) {
                        toast(err);
                        return;
                    }
                    double sc = f.dbl("scale", 1);
                    if (sc <= 0) {
                        toast("Size must be more than 0.");
                        return;
                    }
                    o.label = f.str("label");
                    o.x = (float) f.dbl("x", 0);
                    o.z = (float) f.dbl("z", 0);
                    o.yawDeg = (float) f.dbl("yaw", 0);
                    o.scale = (float) sc;
                    o.clamp();
                    dirty = true;
                    view.refresh();
                    status.setText(selectionText(o));
                })
                .setNeutralButton("Remove", (d, w) -> {
                    view.remove(o);
                    dirty = true;
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void save(Runnable then) {
        if (project.name == null || project.name.trim().isEmpty()) {
            askName("Save layout", "", name -> {
                project.name = name;
                save(then);
            });
            return;
        }
        List<SceneObject> objs = view.objects();
        call(() -> s.scenes.save(project, objs), p -> {
            project = p;
            dirty = false;
            title.setText(p.name);
            toast(String.format(Locale.US, I18n.t("Saved %s (%d object(s))."), p.name, objs.size()));
            if (then != null) {
                then.run();
            }
        });
    }

    private interface OnName {
        void accept(String name);
    }

    private void askName(String dialogTitle, String current, OnName then) {
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setText(current);
        e.setHint("For example: Tunnel layout, north plot");
        FrameLayout box = new FrameLayout(this);
        int p = Ui.dp(this, 20);
        box.setPadding(p, Ui.dp(this, 8), p, 0);
        box.addView(e);
        new AppDialog(this).setTitle(dialogTitle).setView(box)
                .setPositiveButton("OK", (d, w) -> {
                    String n = e.getText().toString().trim();
                    if (n.isEmpty()) {
                        toast("Enter a name.");
                    } else {
                        then.accept(n);
                    }
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void openAr() {
        if (project.id == 0 || dirty) {
            save(() -> arLauncher.launch(ArSceneActivity.intent(this, project.id)));
        } else {
            arLauncher.launch(ArSceneActivity.intent(this, project.id));
        }
    }

    private void more() {
        String[] items = {"Open a saved layout", "New layout", "Rename this layout", "Delete this layout",
                "Show everything", "Import a GLB/glTF model", "Delete an imported model"};
        new AppDialog(this).setTitle("3D layouts").setItems(items, (d, w) -> {
            switch (w) {
                case 0:
                    chooseProject();
                    break;
                case 1:
                    startActivity(layout(this, 0));
                    break;
                case 2:
                    askName("Rename layout", project.name, n -> {
                        project.name = n;
                        title.setText(n);
                        if (project.id != 0) {
                            save(null);
                        }
                    });
                    break;
                case 3:
                    if (project.id == 0) {
                        toast("This layout has not been saved.");
                    } else {
                        confirm(String.format(Locale.US, I18n.t("Delete %s?"), project.name), "The layout and its placed objects are removed. Models stay in the library.",
                                () -> call(() -> s.scenes.delete(project), v -> {
                                    dirty = false;
                                    finish();
                                }));
                    }
                    break;
                case 4:
                    view.frameAll();
                    break;
                case 5:
                    importModel();
                    break;
                default:
                    chooseDeleteModel();
                    break;
            }
        }).show();
    }

    private void chooseProject() {
        call(() -> Result.ok(s.scenes.projects()), list -> {
            if (list.isEmpty()) {
                toast("No saved layouts yet.");
                return;
            }
            String[] names = new String[list.size()];
            for (int i = 0; i < names.length; i++) {
                names[i] = list.get(i).name;
            }
            new AppDialog(this).setTitle("Open layout").setItems(names, (d, w) -> {
                startActivity(layout(this, list.get(w).id));
                if (!dirty) {
                    finish();
                }
            }).show();
        });
    }

    // ------------------------------------------------------------------ models

    interface OnKey {
        void accept(String key);
    }

    private void chooseModel(OnKey then) {
        call(() -> Result.ok(SceneModels.choices(s)), list -> {
            String[] labels = new String[list.size()];
            for (int i = 0; i < labels.length; i++) {
                labels[i] = I18n.t(list.get(i).title) + "\n" + I18n.t(list.get(i).detail);
            }
            new AppDialog(this).setTitle("Choose a model").setItems(labels, (d, w) -> then.accept(list.get(w).key)).show();
        });
    }

    private interface OnLoaded {
        void accept(SceneModels.Loaded l);
    }

    private void load(String key, OnLoaded then) {
        Async.call(() -> Result.ok(SceneModels.load(this, s, key)), r -> {
            if (!alive()) {
                return;
            }
            if (!r.isOk()) {
                info("Model not shown", r.error);
                return;
            }
            view.provide(r.data);
            then.accept(r.data);
        });
    }

    private void importModel() {
        new AppDialog(this).setTitle("Import a 3D model")
                .setMessage("Choose a .glb file, or a .gltf file with its data embedded. Models made in Blender or "
                        + "other 3D tools can be exported as GLB. Use metres so models appear at their real size in AR. "
                        + "Animations are not played; compressed (Draco) models are not supported.")
                .setPositiveButton("Choose file", (d, w) -> importer.launch(new String[]{"*/*"}))
                .setNegativeButton("Cancel", null).show();
    }

    private void importFrom(Uri uri) {
        if (uri == null) {
            return;
        }
        String name = null;
        try (Cursor c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                name = c.getString(0);
            }
        } catch (RuntimeException ignored) {
            // The name is only used as a default title.
        }
        String display = name;
        status.setText("Importing and checking the model…");
        Async.call(() -> {
            InputStream in = getContentResolver().openInputStream(uri);
            if (in == null) {
                return Result.<Model3DAsset>fail("The file could not be opened.");
            }
            return s.scenes.importModel(in, display);
        }, r -> {
            if (!alive()) {
                return;
            }
            if (!r.isOk()) {
                status.setText("");
                info("Model not imported", r.error);
                return;
            }
            Model3DAsset a = r.data;
            toast(String.format(Locale.US, I18n.t("Imported %s: %,d triangles, %d part(s), %.2f m tall."), a.name, a.triangleCount,
                    a.partCount, a.heightM));
            if (viewer) {
                viewerKey = "model:" + a.id;
                showModel(viewerKey);
            } else {
                pendingAdd = "model:" + a.id;
                load(pendingAdd, l -> status.setText(String.format(Locale.US, I18n.t("Tap the grid where %s should go."), l.title)));
            }
        });
    }

    private void chooseDeleteModel() {
        call(() -> Result.ok(s.scenes.assets()), list -> {
            if (list.isEmpty()) {
                toast("No imported models. The built-in models cannot be deleted.");
                return;
            }
            String[] names = new String[list.size()];
            for (int i = 0; i < names.length; i++) {
                names[i] = list.get(i).name;
            }
            new AppDialog(this).setTitle("Delete which model?").setItems(names, (d, w) -> {
                Model3DAsset a = list.get(w);
                confirm(String.format(Locale.US, I18n.t("Delete %s?"), a.name), "Layouts that use it will show the other objects only.",
                        () -> call(() -> s.scenes.deleteAsset(a), v -> {
                            SceneModels.forget("model:" + a.id);
                            toast(String.format(Locale.US, I18n.t("Deleted %s."), a.name));
                        }));
            }).show();
        });
    }
}
