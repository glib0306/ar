package com.aaris.ui;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import com.aaris.R;
import com.aaris.agro.AgroCalc;
import com.aaris.core.Result;
import com.aaris.data.AppDatabase;
import com.aaris.data.entity.AiModel;
import com.aaris.data.entity.CropSpecies;
import com.aaris.data.entity.Disease;
import com.aaris.data.entity.IrrigationProject;
import com.aaris.data.entity.LivestockAnimal;
import com.aaris.data.entity.SoilSample;
import com.aaris.service.IrrigationService;
import com.google.common.util.concurrent.ListenableFuture;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * One module screen in the layout of the design: title, tab strip, live camera with scan frame and
 * an information panel with action buttons, a chip row and the module's bottom bar.
 *
 * <p>The panel only shows records that exist on this phone. Modules that are not built yet say so
 * in the panel and in every action that has no working screen behind it.
 */
public class ModuleActivity extends BaseActivity {
    public static final String EXTRA_CODE = "module";

    private Modules.Module m;
    private PreviewView preview;
    private TextView heroLabel;
    private LinearLayout rows;
    private LinearLayout chipRow;
    private String selected;
    private final Map<String, CropSpecies> crops = new LinkedHashMap<>();
    private final Map<String, Disease> diseases = new LinkedHashMap<>();

    private final ActivityResultLauncher<String> cameraPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), ok -> {
                if (ok) {
                    startPreview();
                } else {
                    heroLabel.setText("Camera permission not granted");
                }
            });

    private boolean previewStarted;

    static final class Row {
        final String label;
        final String value;
        final String badge;
        final String kind;

        Row(String label, String value, String badge, String kind) {
            this.label = label;
            this.value = value;
            this.badge = badge;
            this.kind = kind;
        }
    }

    public static Intent intent(Context c, String code) {
        return new Intent(c, ModuleActivity.class).putExtra(EXTRA_CODE, code);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (redirected) {
            return;
        }
        m = Modules.byCode(getIntent().getStringExtra(EXTRA_CODE));
        if (m == null) {
            finish();
            return;
        }
        setTitle(m.title());
        LinearLayout root = Ui.column(this, 0);
        root.addView(Chrome.header(this, true, null));

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        LinearLayout body = Ui.column(this, 0);
        body.setPadding(0, 0, 0, Ui.dp(this, 12));
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        body.addView(titleRow());
        body.addView(Chrome.tabStrip(this, m.tabs, 0, (i, item) -> {
            if (i == 0 && Modules.target(item) == null) {
                sv.smoothScrollTo(0, 0);
            } else {
                run(item);
            }
        }));
        if (m.status != Modules.Status.BUILT) {
            body.addView(statusNote());
        }
        body.addView(hero());
        if (m.flow != null) {
            body.addView(flow());
        }
        body.addView(chips());

        if (m.shutter) {
            root.addView(shutterRow());
        } else {
            root.addView(Chrome.bottomBar(this, m.bottom, null, 0, (i, item) -> {
                if (i == 0 && Modules.target(item) == null) {
                    sv.smoothScrollTo(0, 0);
                } else {
                    run(item);
                }
            }));
        }
        setContentView(root);

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startPreview();
        } else if (savedInstanceState == null) {
            cameraPermission.launch(Manifest.permission.CAMERA);
        }
        loadChips();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (m != null) {
            loadPanel();
            // The camera may have been allowed in system settings after a first refusal.
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                startPreview();
            }
        }
    }

    // ---------------------------------------------------------------- layout

    private View titleRow() {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        TextView icon = Chrome.text(this, m.emoji, 30, Chrome.WHITE, false);
        icon.setGravity(Gravity.CENTER);
        icon.setBackgroundResource(R.drawable.bg_icon_frame);
        int s = Ui.dp(this, 62);
        row.addView(icon, new LinearLayout.LayoutParams(s, s));
        LinearLayout text = Ui.column(this, 0);
        text.setPadding(Ui.dp(this, 14), 0, 0, 0);
        TextView title = Chrome.text(this, m.title(), 21, Chrome.WHITE, true);
        Chrome.glow(title);
        text.addView(title);
        text.addView(Chrome.text(this, m.tagline, 13, Chrome.TEXT_DIM, false));
        row.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private View statusNote() {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 14), Ui.dp(this, 2), Ui.dp(this, 14), Ui.dp(this, 6));
        boolean planned = m.planned();
        row.addView(Chrome.badge(this, planned ? "Preview" : "Partly built", planned ? "warn" : "info"));
        TextView t = Chrome.text(this, planned
                ? "  " + String.format(Locale.US, I18n.t("Full module in roadmap phase %s. Buttons with a dim icon are not built yet."), m.phase)
                : "  " + String.format(Locale.US, I18n.t("Some tools work now; dimmed buttons arrive in phase %s."), m.phase), 12, Chrome.TEXT_DIM, false);
        row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private View hero() {
        FrameLayout frame = new FrameLayout(this);
        frame.setMinimumHeight(Ui.dp(this, 420));
        frame.setBackgroundResource(R.drawable.bg_hero);

        TextView big = Chrome.text(this, m.emoji, 96, Chrome.WHITE, false);
        big.setAlpha(0.18f);
        FrameLayout.LayoutParams bigLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_VERTICAL | Gravity.START);
        bigLp.leftMargin = Ui.dp(this, 40);
        frame.addView(big, bigLp);

        preview = new PreviewView(this);
        preview.setScaleType(PreviewView.ScaleType.FILL_CENTER);
        preview.setImplementationMode(PreviewView.ImplementationMode.COMPATIBLE);
        frame.addView(preview, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout split = Ui.row(this);
        frame.addView(split, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        // Left: scan frame, the target label and the sensor note.
        FrameLayout left = new FrameLayout(this);
        left.addView(new ScanFrameView(this, null), new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        heroLabel = Chrome.text(this, "Live view", 13, Chrome.WHITE, true);
        heroLabel.setGravity(Gravity.CENTER);
        heroLabel.setBackgroundResource(R.drawable.bg_overlay);
        heroLabel.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        FrameLayout.LayoutParams labelLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        labelLp.topMargin = Ui.dp(this, 14);
        left.addView(heroLabel, labelLp);

        String hint = heroHint();
        if (hint != null) {
            TextView h = Chrome.text(this, hint, 11, Chrome.WHITE, false);
            h.setBackgroundResource(R.drawable.bg_overlay);
            h.setPadding(Ui.dp(this, 8), Ui.dp(this, 5), Ui.dp(this, 8), Ui.dp(this, 5));
            FrameLayout.LayoutParams hLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.START);
            hLp.setMargins(Ui.dp(this, 10), 0, Ui.dp(this, 6), Ui.dp(this, 12));
            left.addView(h, hLp);
        }
        String primary = m.tabs[0];
        left.setOnClickListener(v -> run(Modules.target(primary) != null ? primary : "Identify>CAMERA"));
        split.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        // Right: the information panel.
        LinearLayout panel = Ui.column(this, 0);
        panel.setBackgroundResource(R.drawable.bg_panel);
        panel.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Chrome.glyph(this, Glyph.forLabel(m.panelTitle + " " + m.name), Chrome.GLOW, 22, true));
        TextView pt = Chrome.text(this, m.panelTitle, 15, Chrome.WHITE, true);
        pt.setPadding(Ui.dp(this, 8), 0, 0, 0);
        head.addView(pt);
        panel.addView(head);
        rows = Ui.column(this, 0);
        rows.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 4));
        panel.addView(rows);
        for (String a : m.actions) {
            panel.addView(Chrome.action(this, Modules.label(a), Modules.target(a) != null, v -> run(a)));
        }
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.15f);
        int mg = Ui.dp(this, 8);
        pLp.setMargins(0, mg, mg, mg);
        split.addView(panel, pLp);
        return frame;
    }

    private String heroHint() {
        switch (m.code) {
            case "M05":
            case "M06":
            case "M07":
            case "M09":
            case "M11":
                return "🌡️ No sensor connected";
            default:
                return null;
        }
    }

    private View flow() {
        LinearLayout box = Chrome.section(this, m.flowTitle);
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < m.flow.length; i++) {
            String item = m.flow[i];
            if (i > 0) {
                row.addView(Chrome.glyph(this, Glyph.Kind.ARROW, Chrome.GLOW, 18, true));
            }
            LinearLayout step = Ui.column(this, 0);
            step.setGravity(Gravity.CENTER);
            step.setBackgroundResource(R.drawable.bg_chip_off);
            step.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
            step.setMinimumWidth(Ui.dp(this, 74));
            step.addView(Chrome.glyph(this, Glyph.forLabel(Modules.label(item)), Chrome.WHITE, 26, false));
            TextView t = Chrome.text(this, Modules.label(item).replace(" (", "\n("), 11, Chrome.WHITE, false);
            t.setGravity(Gravity.CENTER);
            step.addView(t);
            step.setOnClickListener(v -> run(item));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
            row.addView(step, lp);
        }
        hs.addView(row);
        box.addView(hs);
        return box;
    }

    private View chips() {
        LinearLayout box = Chrome.section(this, m.chipTitle);
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        chipRow = Ui.row(this);
        hs.addView(chipRow);
        box.addView(hs);
        return box;
    }

    private View shutterRow() {
        LinearLayout bar = Ui.row(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundResource(R.drawable.bg_bottom_bar);
        bar.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        bar.addView(roundButton("Gallery", Glyph.Kind.IMAGE, 52, R.drawable.bg_round, v -> run("Gallery>GALLERY")),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bar.addView(roundButton(null, Glyph.Kind.CAMERA, 72, R.drawable.bg_shutter, v -> run("Capture>CAMERA")),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bar.addView(roundButton("AR View", Glyph.Kind.CUBE, 52, R.drawable.bg_round, v -> run("AR View>AR")),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return bar;
    }

    private View roundButton(String label, Glyph.Kind kind, int sizeDp, int bg, View.OnClickListener l) {
        LinearLayout col = Ui.column(this, 0);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout circle = new FrameLayout(this);
        circle.setBackgroundResource(bg);
        circle.setOnClickListener(l);
        circle.setContentDescription(label == null ? "Capture" : label);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(Ui.dp(this, sizeDp * 0.45f), Ui.dp(this, sizeDp * 0.45f),
                Gravity.CENTER);
        circle.addView(Chrome.glyph(this, kind, Chrome.WHITE, (int) (sizeDp * 0.45f), false), ilp);
        int s = Ui.dp(this, sizeDp);
        col.addView(circle, new LinearLayout.LayoutParams(s, s));
        if (label != null) {
            col.addView(Chrome.text(this, label, 12, Chrome.WHITE, false));
        }
        return col;
    }

    // ---------------------------------------------------------------- chips

    private void loadChips() {
        String source = m.chips.length == 1 && m.chips[0].startsWith("@") ? m.chips[0] : null;
        if (source == null) {
            renderChips(m.chips);
            return;
        }
        call(() -> {
            AppDatabase db = s.db;
            List<String> names = new ArrayList<>();
            if ("@CROPS".equals(source)) {
                for (CropSpecies c : db.crops().allCrops()) {
                    crops.put(c.commonName, c);
                    names.add(c.commonName);
                }
            } else {
                for (Disease d : db.crops().allDiseases()) {
                    boolean match = "@PESTS".equals(source) ? "PEST".equals(d.category)
                            : "@WEEDS".equals(source) ? "WEED".equals(d.category)
                            : !"PEST".equals(d.category) && !"WEED".equals(d.category);
                    if (match) {
                        diseases.put(d.name, d);
                        names.add(d.name);
                    }
                }
            }
            return Result.ok(names);
        }, names -> renderChips(names.toArray(new String[0])));
    }

    private void renderChips(String[] labels) {
        chipRow.removeAllViews();
        if (labels.length == 0) {
            chipRow.addView(Chrome.text(this, "Nothing in the library yet.", 13, Chrome.TEXT_DIM, false));
            return;
        }
        for (String item : labels) {
            String label = Modules.label(item);
            String target = Modules.target(item);
            LinearLayout chip = Ui.column(this, 0);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
            chip.setMinimumWidth(Ui.dp(this, 84));
            chip.setBackgroundResource(R.drawable.bg_chip_off);
            chip.addView(Chrome.text(this, emojiFor(label), 28, Chrome.WHITE, false));
            TextView t = Chrome.text(this, label, 12, Chrome.WHITE, false);
            t.setGravity(Gravity.CENTER);
            t.setMaxLines(2);
            t.setMaxWidth(Ui.dp(this, 110));
            t.setEllipsize(TextUtils.TruncateAt.END);
            chip.addView(t);
            chip.setTag(label);
            chip.setOnClickListener(v -> {
                selectChip(label);
                if (target != null) {
                    open(this, target);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.MATCH_PARENT);
            lp.setMargins(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
            chipRow.addView(chip, lp);
        }
    }

    private void selectChip(String label) {
        selected = label.equals(selected) ? null : label;
        for (int i = 0; i < chipRow.getChildCount(); i++) {
            View v = chipRow.getChildAt(i);
            boolean on = selected != null && selected.equals(v.getTag());
            v.setBackgroundResource(on ? R.drawable.bg_chip_on : R.drawable.bg_chip_off);
            if (v instanceof LinearLayout && ((LinearLayout) v).getChildCount() > 1) {
                ((TextView) ((LinearLayout) v).getChildAt(1)).setTextColor(on ? Chrome.AMBER : Chrome.WHITE);
            }
        }
        heroLabel.setText(selected == null ? "Live view" : selected);
        loadPanel();
    }

    static String emojiFor(String label) {
        String l = label.toLowerCase(Locale.ROOT);
        String[][] map = {
                {"tomato", "🍅"}, {"maize", "🌽"}, {"corn", "🌽"}, {"rice", "🌾"}, {"wheat", "🌾"}, {"sorghum", "🌾"},
                {"millet", "🌾"}, {"potato", "🥔"}, {"cassava", "🍠"}, {"sweet potato", "🍠"}, {"pepper", "🌶️"},
                {"onion", "🧅"}, {"cabbage", "🥬"}, {"lettuce", "🥬"}, {"cucumber", "🥒"}, {"banana", "🍌"},
                {"coffee", "☕"}, {"carrot", "🥕"}, {"eggplant", "🍆"}, {"mango", "🥭"}, {"coconut", "🌴"},
                {"bean", "🌱"}, {"soy", "🌱"}, {"groundnut", "🥜"}, {"peanut", "🥜"}, {"cotton", "☁️"},
                {"cattle", "🐄"}, {"goat", "🐐"}, {"sheep", "🐑"}, {"pig", "🐖"}, {"poultry", "🐓"}, {"chicken", "🐔"},
                {"duck", "🦆"}, {"goose", "🦢"}, {"quail", "🐦"}, {"turkey", "🦃"},
                {"loam", "🟫"}, {"clay", "🧱"}, {"silt", "🟤"}, {"sand", "🏜️"}, {"peat", "🌑"},
                {"drip", "💧"}, {"sprinkler", "🚿"}, {"micro", "💦"}, {"fertigation", "🧪"},
                {"flowering", "🌼"}, {"fruiting", "🍏"}, {"ripening", "🍅"}, {"harvest", "🧺"},
                {"tilapia", "🐟"}, {"catfish", "🐟"}, {"carp", "🐠"}, {"shrimp", "🦐"}, {"prawn", "🦐"}, {"trout", "🐟"},
                {"teak", "🌳"}, {"mahogany", "🌳"}, {"acacia", "🌳"}, {"eucalyptus", "🌲"}, {"bamboo", "🎋"},
                {"tractor", "🚜"}, {"tiller", "⚙️"}, {"planter", "🌱"}, {"sprayer", "💦"}, {"harvester", "🌾"}, {"drone", "🚁"},
                {"gable", "🏡"}, {"tunnel", "⛺"}, {"even-span", "🏠"}, {"rack", "🗄️"}, {"tower", "🗼"}, {"a-frame", "🔺"},
                {"container", "📦"}, {"mechanical", "✋"}, {"physical", "🍂"}, {"cultural", "🌱"}, {"chemical", "🧪"},
                {"biological", "🐞"}, {"protected", "🏡"}, {"irrigation", "💧"}, {"soil", "🟫"}, {"pest", "🐞"},
                {"machinery", "🚜"}, {"livestock", "🐄"}, {"aquaculture", "🐟"}, {"forestry", "🌳"}, {"crop", "🌱"},
                {"greenhouse", "🏡"}, {"vertical", "🗄️"}, {"hydroponic", "💧"}, {"farm", "🌾"}, {"counting", "🔢"},
                {"spraying", "💦"}, {"mapping", "🗺️"}, {"fertilizer", "🧪"},
                {"blight", "🍂"}, {"mildew", "🍃"}, {"rust", "🍂"}, {"wilt", "🥀"}, {"virus", "🦠"}, {"mosaic", "🦠"},
                {"rot", "🍂"}, {"spot", "🍂"}, {"aphid", "🐛"}, {"worm", "🐛"}, {"fly", "🪰"}, {"beetle", "🪲"},
                {"borer", "🐛"}, {"locust", "🦗"}, {"mite", "🕷️"}, {"thrip", "🐛"}, {"weevil", "🪲"},
        };
        for (String[] e : map) {
            if (l.contains(e[0])) {
                return e[1];
            }
        }
        return "🌿";
    }

    // ---------------------------------------------------------------- panel data

    private void loadPanel() {
        String sel = selected;
        call(() -> Result.ok(panelRows(sel)), this::renderRows);
    }

    private void renderRows(List<Row> list) {
        rows.removeAllViews();
        for (Row r : list) {
            LinearLayout line = Ui.row(this);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 3));
            TextView l = Chrome.text(this, r.label, 12, Chrome.TEXT_DIM, false);
            line.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (r.value != null) {
                TextView v = Chrome.text(this, r.value, 12, Chrome.WHITE, true);
                v.setGravity(Gravity.END);
                line.addView(v, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f));
            }
            if (r.badge != null) {
                TextView b = Chrome.badge(this, r.badge, r.kind);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.leftMargin = Ui.dp(this, 6);
                line.addView(b, lp);
            }
            rows.addView(line);
        }
    }

    static Row row(String label, Object value) {
        return new Row(label, value == null ? "–" : String.valueOf(value), null, null);
    }

    static Row badgeRow(String label, String value, String badge, String kind) {
        return new Row(label, value, badge, kind);
    }

    private static String range(Double a, Double b, String unit) {
        if (a == null && b == null) {
            return "–";
        }
        return Ui.num(a) + "–" + Ui.num(b) + unit;
    }

    static String area(double m2) {
        return m2 >= 10_000 ? String.format(Locale.US, "%.2f ha", m2 / 10_000) : String.format(Locale.US, "%.0f m²", m2);
    }

    /** Builds the panel rows from the database. Runs off the main thread. */
    private List<Row> panelRows(String sel) {
        AppDatabase db = s.db;
        List<Row> out = new ArrayList<>();
        switch (m.code) {
            case "M01": {
                CropSpecies c = sel == null ? null : crops.get(sel);
                if (c != null) {
                    cropRows(out, c);
                } else {
                    out.add(row("Crops in library", db.crops().countCrops()));
                    out.add(row("Crop records", db.crops().countObservationsByCategory("CROP")));
                    AiModel model = s.recognition.activeModel();
                    out.add(model == null ? badgeRow("AI model", null, "None", "warn")
                            : row("AI model", model.name));
                    out.add(row("Tip", "pick a crop below"));
                }
                break;
            }
            case "M02":
            case "M15":
            case "M16":
            case "M17": {
                Disease d = sel == null ? null : diseases.get(sel);
                if (d != null) {
                    out.add(row(d.category.equals("PEST") ? "Pest" : d.category.equals("WEED") ? "Weed" : "Disease", d.name));
                    out.add(row("Causal agent", d.causalAgent));
                    if (d.cropSpeciesId != null) {
                        CropSpecies c = db.crops().findCrop(d.cropSpeciesId);
                        out.add(row("Crop", c == null ? null : c.commonName));
                    }
                    out.add(badgeRow("Type", null, d.category, "DISEASE".equals(d.category) ? "bad" : "warn"));
                    out.add(row("Conditions", d.conditions));
                    if ("M17".equals(m.code) || "M16".equals(m.code)) {
                        out.add(row("Management", d.treatmentReference));
                    }
                } else if ("M16".equals(m.code)) {
                    int weeds = 0;
                    for (Disease x : db.crops().allDiseases()) {
                        if ("WEED".equals(x.category)) {
                            weeds++;
                        }
                    }
                    out.add(row("Weeds in library", weeds));
                    out.add(row("Weed records", db.crops().countObservationsByCategory("WEED")));
                    out.add(row("Tip", "pick a weed below"));
                } else {
                    int dis = 0;
                    int pests = 0;
                    for (Disease x : db.crops().allDiseases()) {
                        if ("PEST".equals(x.category)) {
                            pests++;
                        } else if (!"WEED".equals(x.category)) {
                            dis++;
                        }
                    }
                    out.add(row("Diseases in library", dis));
                    out.add(row("Pests in library", pests));
                    out.add(row("Disease records", db.crops().countObservationsByCategory("DISEASE")));
                    out.add(row("Pest records", db.crops().countObservationsByCategory("PEST")));
                }
                break;
            }
            case "M03": {
                double a = db.farms().totalFieldAreaM2();
                out.add(row("Total area", area(a)));
                out.add(row("Fields", db.farms().countFields()));
                out.add(row("Crop plans", db.farms().countCropPlans()));
                CropSpecies c = sel == null ? null : crops.get(sel);
                if (c != null) {
                    out.add(row("Crop", c.commonName));
                    out.add(row("Spacing", c.rowSpacingCm == null ? null
                            : Ui.num(c.rowSpacingCm) + " × " + Ui.num(c.plantSpacingCm) + " cm"));
                    if (c.rowSpacingCm != null && c.plantSpacingCm != null && c.rowSpacingCm > 0 && c.plantSpacingCm > 0) {
                        out.add(row("Plants / ha", String.format(Locale.US, "%,.0f",
                                AgroCalc.plantsPerHectare(c.rowSpacingCm, c.plantSpacingCm))));
                        if (a > 0) {
                            out.add(row("Plants, all fields", String.format(Locale.US, "%,d",
                                    AgroCalc.plantCount(a, c.rowSpacingCm, c.plantSpacingCm))));
                        }
                    }
                }
                break;
            }
            case "M06": {
                boolean birds = false;
                Map<String, Integer> counts = new LinkedHashMap<>();
                int total = 0;
                long farmId = s.fields.currentFarm() == null ? -1 : s.fields.currentFarm().id;
                for (LivestockAnimal an : db.livestock().animalsForFarm(farmId)) {
                    if (!"ACTIVE".equals(an.status)) {
                        continue;
                    }
                    String sp = an.species == null ? "Other" : an.species.trim();
                    if (birds && !isBird(sp)) {
                        continue;
                    }
                    counts.put(sp, counts.containsKey(sp) ? counts.get(sp) + 1 : 1);
                    total++;
                }
                out.add(row(birds ? "Active birds" : "Active animals", total));
                for (Map.Entry<String, Integer> e : counts.entrySet()) {
                    if (out.size() >= 6) {
                        break;
                    }
                    out.add(row("  " + e.getKey(), e.getValue()));
                }
                if (sel != null) {
                    int n = 0;
                    for (Map.Entry<String, Integer> e : counts.entrySet()) {
                        if (e.getKey().toLowerCase(Locale.ROOT).contains(sel.toLowerCase(Locale.ROOT))) {
                            n += e.getValue();
                        }
                    }
                    out.add(badgeRow(sel, String.valueOf(n), n > 0 ? "Registered" : "None", n > 0 ? "ok" : "warn"));
                }
                if (birds && total == 0) {
                    out.add(row("Tip", "register birds under Flock"));
                }
                break;
            }
            case "M08": {
                SoilSample ss = db.soil().latestSample();
                if (ss == null) {
                    out.add(badgeRow("Soil samples", "0", "None", "warn"));
                    out.add(row("Tip", "add one under Analyze"));
                } else {
                    String phKind = ss.ph == null ? null : ss.ph < 5.5 ? "warn" : ss.ph > 7.8 ? "warn" : "ok";
                    String phText = ss.ph == null ? null : ss.ph < 5.5 ? "Acidic" : ss.ph > 7.8 ? "Alkaline" : "Normal";
                    out.add(badgeRow("pH", Ui.num(ss.ph), phText, phKind));
                    out.add(row("EC", ss.ecDsM == null ? null : Ui.num(ss.ecDsM) + " dS/m"));
                    out.add(row("Moisture", ss.moisturePct == null ? null : Ui.num(ss.moisturePct) + " %"));
                    out.add(row("Organic matter", ss.organicMatterPct == null ? null : Ui.num(ss.organicMatterPct) + " %"));
                    out.add(row("N", ss.nitrogenPpm == null ? null : Ui.num(ss.nitrogenPpm) + " mg/kg"));
                    out.add(row("P", ss.phosphorusPpm == null ? null : Ui.num(ss.phosphorusPpm) + " mg/kg"));
                    out.add(row("K", ss.potassiumPpm == null ? null : Ui.num(ss.potassiumPpm) + " mg/kg"));
                    out.add(badgeRow("Source", ss.sampledDate, ss.source, "LAB".equals(ss.source) ? "ok" : "info"));
                }
                if (sel != null) {
                    int n = 0;
                    for (SoilSample x : db.soil().allSamples()) {
                        if (x.texture != null && x.texture.toLowerCase(Locale.ROOT).contains(sel.toLowerCase(Locale.ROOT))) {
                            n++;
                        }
                    }
                    out.add(row(String.format(Locale.US, I18n.t("%s samples"), sel), n));
                }
                break;
            }
            case "M09": {
                List<IrrigationProject> ps = db.soil().allIrrigation();
                out.add(row("Projects", ps.size()));
                IrrigationProject latest = null;
                for (IrrigationProject p : ps) {
                    if (latest == null || p.updatedAt > latest.updatedAt) {
                        latest = p;
                    }
                }
                if (latest != null) {
                    out.add(row("Latest", latest.name));
                    out.add(row("Method", latest.method));
                    out.add(row("Area", area(latest.areaM2)));
                    double vol = AgroCalc.dailyVolumeL(latest.areaM2, latest.dailyNeedMm, latest.efficiency);
                    out.add(row("Water / day", String.format(Locale.US, "%,.0f L", vol)));
                    out.add(row("Emitters", latest.emitterCount));
                } else {
                    out.add(row("Tip", "create one under Design"));
                }
                if (sel != null) {
                    int n = 0;
                    for (IrrigationProject p : ps) {
                        if (p.method != null && p.method.toLowerCase(Locale.ROOT).contains(sel.toLowerCase(Locale.ROOT).split("-")[0])) {
                            n++;
                        }
                    }
                    out.add(row(String.format(Locale.US, I18n.t("%s projects"), sel), n));
                }
                break;
            }
            case "M04":
            case "M05":
            case "M07":
            case "M10":
            case "M11":
            case "M12":
            case "M13":
            case "M14":
            case "M18":
                out.addAll(OpsPanel.rows(s, m.code, sel));
                plannedRows(out, null);
                break;
            case "M19":
                out.add(row("Fields", db.farms().countFields()));
                out.add(row("Mapped area", area(db.farms().totalFieldAreaM2())));
                out.add(row("Crop plans", db.farms().countCropPlans()));
                out.add(row("Irrigation projects", db.soil().countIrrigation()));
                plannedRows(out, sel);
                break;
            case "M20":
                out.addAll(databaseRows());
                break;
            default:
                plannedRows(out, sel);
        }
        return out;
    }

    private void plannedRows(List<Row> out, String sel) {
        if (sel != null) {
            out.add(row("Selected", sel));
        }
        if (m.status != Modules.Status.BUILT) {
            out.add(badgeRow("Status", null, m.planned() ? String.format(Locale.US, I18n.t("Phase %s"), m.phase) : "Partial", m.planned() ? "warn" : "info"));
        }
        if (m.planned() && out.size() == 1 + (sel != null ? 1 : 0)) {
            out.add(row("Records", "none yet"));
        }
    }

    private void cropRows(List<Row> out, CropSpecies c) {
        out.add(row("Crop", c.commonName));
        out.add(row("Scientific", c.scientificName));
        out.add(row("Family", c.family));
        out.add(row("Maturity", c.daysToMaturity == null ? null : String.format(Locale.US, I18n.t("%d days"), c.daysToMaturity)));
        out.add(row("Temperature", range(c.tempMinC, c.tempMaxC, " °C")));
        out.add(row("Soil pH", range(c.soilPhMin, c.soilPhMax, "")));
        out.add(row("Water", c.waterMmSeason == null ? null : String.format(Locale.US, I18n.t("%s mm/season"), Ui.num(c.waterMmSeason))));
    }

    private List<Row> databaseRows() {
        AppDatabase db = s.db;
        List<Row> out = new ArrayList<>();
        int dis = 0;
        int pests = 0;
        for (Disease x : db.crops().allDiseases()) {
            if ("PEST".equals(x.category)) {
                pests++;
            } else {
                dis++;
            }
        }
        out.add(row("Crop species", db.crops().countCrops()));
        out.add(row("Diseases", dis));
        out.add(row("Pests", pests));
        out.add(row("Fields", db.farms().countFields()));
        out.add(row("Animals", db.livestock().countActiveAnimals()));
        out.add(row("Soil samples", db.soil().countSamples()));
        out.add(row("Observations", db.crops().countObservations()));
        out.add(row("Users", db.users().countUsers()));
        return out;
    }

    private static boolean isBird(String species) {
        String l = species.toLowerCase(Locale.ROOT);
        return l.contains("chicken") || l.contains("poultry") || l.contains("duck") || l.contains("goose")
                || l.contains("quail") || l.contains("turkey") || l.contains("hen") || l.contains("broiler")
                || l.contains("layer");
    }

    // ---------------------------------------------------------------- navigation

    private void run(String item) {
        String target = Modules.target(item);
        String label = Modules.label(item);
        if (target == null) {
            info(label, String.format(Locale.US, I18n.t("%s is a category: pick it to filter the information panel."), label));
            return;
        }
        open(this, target);
    }

    /** Opens the screen behind a target name used in {@link Modules}. */
    static void open(BaseActivity a, String target) {
        Class<?> cls = null;
        switch (target) {
            case "CAMERA":
                cls = CameraActivity.class;
                break;
            case "GALLERY":
                a.startActivity(new Intent(a, CameraActivity.class).putExtra(CameraActivity.EXTRA_GALLERY, true));
                return;
            case "AR":
                cls = ArMeasureActivity.class;
                break;
            case "AR3D":
                a.startActivity(ArSceneActivity.intent(a, 0));
                return;
            case "SCENE":
                a.startActivity(SceneActivity.layout(a, 0));
                return;
            case "CROPS":
                cls = CropsActivity.class;
                break;
            case "DISEASES":
                cls = DiseasesActivity.class;
                break;
            case "OBS":
                cls = ObservationsActivity.class;
                break;
            case "PLANS":
                cls = CropPlansActivity.class;
                break;
            case "PLANNER":
                cls = CropPlannerActivity.class;
                break;
            case "FIELDS":
                cls = FieldsActivity.class;
                break;
            case "MAP":
                cls = MapActivity.class;
                break;
            case "GEOAR":
                cls = GeoArActivity.class;
                break;
            case "LIVESTOCK":
                cls = LivestockActivity.class;
                break;
            case "SENSORS":
                cls = SensorsActivity.class;
                break;
            case "LIVESTOCK_SCAN":
                a.startActivity(new Intent(a, LivestockActivity.class).putExtra(LivestockActivity.EXTRA_SCAN, true));
                return;
            case "SOIL":
                cls = SoilActivity.class;
                break;
            case "IRRIGATION":
                cls = IrrigationActivity.class;
                break;
            case "ASSISTANT":
                cls = AssistantActivity.class;
                break;
            case "MODELS":
                cls = ModelsActivity.class;
                break;
            case "BACKUP":
                cls = BackupActivity.class;
                break;
            case "AUDIT":
                cls = AuditActivity.class;
                break;
            case "SETTINGS":
                cls = SettingsActivity.class;
                break;
            case "GREENHOUSE":
                cls = GreenhouseActivity.class;
                break;
            case "VERTICAL":
                cls = VerticalFarmActivity.class;
                break;
            case "FLOCKS":
                cls = FlocksActivity.class;
                break;
            case "HARVEST":
                cls = HarvestActivity.class;
                break;
            case "PONDS":
                cls = PondsActivity.class;
                break;
            case "TREES":
                cls = TreesActivity.class;
                break;
            case "MACHINES":
                cls = MachinesActivity.class;
                break;
            case "DRONE":
                cls = DroneMissionsActivity.class;
                break;
            case "TRAINING":
                cls = TrainingActivity.class;
                break;
            case "QUIZ":
                new androidx.appcompat.app.AlertDialog.Builder(a).setTitle("Choose a topic")
                        .setItems(com.aaris.service.QuizBuilder.TOPICS, (d, w) -> a.startActivity(new Intent(a, QuizActivity.class)
                                .putExtra(QuizActivity.EXTRA_TOPIC, com.aaris.service.QuizBuilder.TOPICS[w]))).show();
                return;
            case "DBSTATS":
                showDatabase(a);
                return;
            case "TASKS":
                cls = TasksActivity.class;
                break;
            case "SPRAY":
                cls = SprayActivity.class;
                break;
            case "PRICES":
                cls = PricesActivity.class;
                break;
            case "NOTES":
                cls = NotesActivity.class;
                break;
            case "ROTATION":
                cls = RotationActivity.class;
                break;
            case "MATURITY":
                cls = MaturityActivity.class;
                break;
            case "REPORT":
                cls = ReportActivity.class;
                break;
            case "PACKAGES":
                cls = PackagesActivity.class;
                break;
            default:
                String[] p = target.split(":", 3);
                switch (p[0]) {
                    case "CALC":
                        a.startActivity(CalcActivity.intent(a, p[1]));
                        return;
                    case "GUIDE":
                        a.startActivity(GuideActivity.intent(a, p[1]));
                        return;
                    case "ENV":
                        a.startActivity(EnvLogActivity.intent(a, p[1]));
                        return;
                    case "MODEL3D":
                        a.startActivity(Model3DActivity.intent(a, p.length > 1 ? p[1] : "all", p.length > 2 ? p[2] : null));
                        return;
                    case "GLB":
                        a.startActivity(SceneActivity.viewer(a, "asset:" + p[1]));
                        return;
                    case "MEDIA":
                        a.startActivity(MediaActivity.intent(a, p.length > 1 ? p[1] : null));
                        return;
                    case "TASKS":
                        a.startActivity(new Intent(a, TasksActivity.class).putExtra(TasksActivity.EXTRA_MODULE, p[1]));
                        return;
                    default:
                        break;
                }
                if (target.startsWith("M")) {
                    a.startActivity(intent(a, target));
                    return;
                }
        }
        if (cls != null) {
            a.startActivity(new Intent(a, cls));
        }
    }

    private static void showDatabase(BaseActivity a) {
        a.call(() -> {
            AppDatabase db = a.s.db;
            StringBuilder sb = new StringBuilder(I18n.t("Everything is stored in an on-device SQLite database (no cloud copy).")).append("\n\n");
            sb.append(I18n.label("Crop species:")).append(db.crops().countCrops()).append('\n');
            sb.append(I18n.label("Diseases and pests:")).append(db.crops().allDiseases().size()).append('\n');
            sb.append(I18n.label("Fields:")).append(db.farms().countFields()).append('\n');
            sb.append(I18n.label("Crop plans:")).append(db.farms().countCropPlans()).append('\n');
            sb.append(I18n.label("Active animals:")).append(db.livestock().countActiveAnimals()).append('\n');
            sb.append(I18n.label("Soil samples:")).append(db.soil().countSamples()).append('\n');
            sb.append(I18n.label("Irrigation projects:")).append(db.soil().countIrrigation()).append('\n');
            sb.append(I18n.label("Observations:")).append(db.crops().countObservations()).append('\n');
            sb.append(I18n.label("Greenhouse designs:")).append(db.ops().countGreenhouses()).append('\n');
            sb.append(I18n.label("Vertical units:")).append(db.ops().countVerticalUnits()).append('\n');
            sb.append(I18n.label("Poultry flocks:")).append(db.ops().countFlocks()).append('\n');
            sb.append(I18n.label("Harvest records:")).append(db.ops().countHarvests()).append('\n');
            sb.append(I18n.label("Ponds and tanks:")).append(db.ops().countPonds()).append('\n');
            sb.append(I18n.label("Trees:")).append(db.ops().countTrees()).append('\n');
            sb.append(I18n.label("Machines:")).append(db.ops().countMachines()).append('\n');
            sb.append(I18n.label("Drone missions:")).append(db.ops().countMissions()).append('\n');
            sb.append(I18n.label("Quiz results:")).append(db.ops().countTrainingResults()).append('\n');
            sb.append(I18n.label("Users:")).append(db.users().countUsers());
            return Result.ok(sb.toString());
        }, text -> new androidx.appcompat.app.AlertDialog.Builder(a).setTitle("Local database")
                .setMessage(text).setPositiveButton("OK", null).show());
    }

    // ---------------------------------------------------------------- camera

    private void startPreview() {
        if (previewStarted || preview == null) {
            return;
        }
        previewStarted = true;
        if (heroLabel != null && I18n.t("Camera permission not granted").contentEquals(heroLabel.getText())) {
            heroLabel.setText("Live view");
        }
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(this);
        future.addListener(() -> {
            try {
                ProcessCameraProvider provider = future.get();
                Preview p = new Preview.Builder().build();
                p.setSurfaceProvider(preview.getSurfaceProvider());
                provider.unbindAll();
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, p);
            } catch (Exception e) {
                heroLabel.setText("Camera unavailable");
            }
        }, ContextCompat.getMainExecutor(this));
    }
}
