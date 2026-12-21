package com.aaris.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.aaris.agro.ModuleCalc;
import com.aaris.core.Result;
import com.aaris.data.entity.GreenhouseDesign;
import com.aaris.data.entity.Pond;
import com.aaris.data.entity.VerticalUnit;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 3D models (M04, M05, M11, M13, M14, M19, M20): greenhouses, vertical systems and ponds built
 * from your saved designs, plus reference models of a tractor and a spray drone.
 */
public class Model3DActivity extends BaseActivity {
    public static final String EXTRA_KIND = "kind";
    public static final String EXTRA_TEMPLATE = "template";

    static final int FRAME = 0xFF3DDC5A;
    static final int COVER = 0xFF8FE3A0;
    static final int DIM = 0xFF2E5E3A;
    static final int WATER = 0xFF4FC3F7;
    static final int METAL = 0xFFFFD54F;
    static final int WHITE = 0xFFE0F2E9;

    static final class Option {
        final String label;
        final String caption;
        final String kind;
        final String template;
        final Model3DView.Model model;
        /** Scene key for placing it in a 3D/AR layout, or null. */
        String key;

        Option(String label, String caption, String kind, String template, Model3DView.Model model) {
            this.label = label;
            this.caption = caption;
            this.kind = kind;
            this.template = template;
            this.model = model;
        }
    }

    public static Intent intent(Context c, String kind, String template) {
        return new Intent(c, Model3DActivity.class).putExtra(EXTRA_KIND, kind).putExtra(EXTRA_TEMPLATE, template);
    }

    private Model3DView view;
    private TextView title;
    private TextView caption;
    private List<Option> options = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (redirected) {
            return;
        }
        String kind = getIntent().getStringExtra(EXTRA_KIND);
        String template = getIntent().getStringExtra(EXTRA_TEMPLATE);
        LinearLayout root = Ui.column(this, 0);
        root.addView(Chrome.header(this, true, null));
        LinearLayout top = Ui.column(this, 14);
        title = Chrome.text(this, "3D model", 20, Chrome.WHITE, true);
        top.addView(title);
        caption = Chrome.text(this, "", 13, Chrome.TEXT_DIM, false);
        top.addView(caption);
        root.addView(top);
        view = new Model3DView(this);
        root.addView(view, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout bottom = Ui.column(this, 10);
        LinearLayout buttons = Ui.row(this);
        buttons.addView(Chrome.barButton(this, "Models", Glyph.Kind.CUBE, v -> choose()));
        buttons.addView(Chrome.barButton(this, "Place in layout", Glyph.Kind.GRID, v -> place()));
        buttons.addView(Chrome.barButton(this, "3D library", Glyph.Kind.LAYERS,
                v -> startActivity(SceneActivity.viewer(this, "asset:plant_anatomy.glb"))));
        bottom.addView(buttons);
        bottom.addView(Chrome.text(this, "Drag to turn · pinch to zoom · dimensions from your records", 12, Chrome.TEXT_DIM, false));
        root.addView(bottom);
        setContentView(root);

        call(() -> Result.ok(buildOptions(kind)), list -> {
            options = list;
            int pick = 0;
            for (int i = 0; i < list.size(); i++) {
                if (template != null && template.equals(list.get(i).template)) {
                    pick = i;
                    break;
                }
            }
            if (!list.isEmpty()) {
                show(list.get(pick));
            }
        });
    }

    private Option current;

    /** Opens a new 3D layout with this design in it (it can then be viewed in AR). */
    private void place() {
        if (current == null || current.key == null) {
            toast("This model cannot be placed in a layout.");
            return;
        }
        startActivity(SceneActivity.layout(this, 0).putExtra("add", current.key));
    }

    private void show(Option o) {
        current = o;
        title.setText(o.label);
        caption.setText(o.caption);
        view.setModel(o.model);
    }

    private void choose() {
        String[] labels = new String[options.size()];
        for (int i = 0; i < labels.length; i++) {
            labels[i] = options.get(i).label;
        }
        new AppDialog(this).setTitle("3D models").setItems(labels, (d, w) -> show(options.get(w))).show();
    }

    private List<Option> buildOptions(String kind) {
        boolean all = kind == null || "all".equals(kind);
        List<Option> out = new ArrayList<>();
        if (all || "greenhouse".equals(kind)) {
            for (GreenhouseDesign g : s.ops.greenhouses()) {
                ModuleCalc.Greenhouse gh = ModuleCalc.greenhouse("TUNNEL".equals(g.roofType), g.widthM, g.lengthM, g.wallHeightM, g.ridgeHeightM);
                out.add(new Option(g.name, String.format(Locale.US, I18n.t("%s · %s × %s m · ridge %s m · %.0f m² floor · %.0f m³ air"),
                        g.roofType.replace('_', '-').toLowerCase(Locale.ROOT), Ui.num(g.widthM), Ui.num(g.lengthM),
                        Ui.num(g.ridgeHeightM), gh.floorM2, gh.volumeM3), "greenhouse", null,
                        greenhouse(g.roofType, g.widthM, g.lengthM, g.wallHeightM, g.ridgeHeightM)));
                last(out).key = "design:greenhouse:" + g.id;
            }
            out.add(new Option("Gable greenhouse (template)", "Pitched roof · 8 × 30 m · walls 2.5 m · ridge 4.5 m", "greenhouse", "GABLE",
                    greenhouse("GABLE", 8, 30, 2.5, 4.5)));
            out.add(new Option("Tunnel greenhouse (template)", "Hoop house · 8 × 30 m · ridge 3.5 m", "greenhouse", "TUNNEL",
                    greenhouse("TUNNEL", 8, 30, 0, 3.5)));
            out.add(new Option("Even-span multi-bay (template)", "Three 8 m bays · 24 × 30 m · gutter 3 m · ridge 5 m", "greenhouse",
                    "EVEN_SPAN", multiSpan(3, 8, 30, 3, 5)));
        }
        if (all || "vertical".equals(kind)) {
            for (VerticalUnit v : s.ops.verticalUnits()) {
                out.add(new Option(v.name, String.format(Locale.US, I18n.t("%s · %s × %s m · %d tiers"),
                        I18n.t(v.systemType.replace('_', '-').toLowerCase(Locale.ROOT)), Ui.num(v.lengthM), Ui.num(v.widthM), v.tiers),
                        "vertical", null, vertical(v.systemType, v.lengthM, v.widthM, v.tiers)));
                last(out).key = "design:vertical:" + v.id;
            }
            out.add(new Option("Rack system (template)", "4 tiers · 3 × 1.2 m shelves with LED bars", "vertical", "RACK", vertical("RACK", 3, 1.2, 4)));
            out.add(new Option("Tower system (template)", "2 m towers with planting pockets", "vertical", "TOWER", vertical("TOWER", 2, 2, 8)));
            out.add(new Option("A-frame (template)", "NFT channels on both faces · 3 m long", "vertical", "A_FRAME", vertical("A_FRAME", 3, 1.6, 5)));
            out.add(new Option("Container farm (template)", "12 m shipping container with racks", "vertical", "CONTAINER",
                    vertical("CONTAINER", 12.2, 2.44, 4)));
        }
        if (all || "pond".equals(kind)) {
            for (Pond p : s.ops.ponds()) {
                out.add(new Option(p.name, String.format(Locale.US, I18n.t("%s · %s × %s × %s m · %s m³"),
                        I18n.t(p.pondType.toLowerCase(Locale.ROOT)), Ui.num(p.lengthM), Ui.num(p.widthM), Ui.num(p.depthM),
                        Ui.num(ModuleCalc.pondVolumeM3(p.lengthM, p.widthM, p.depthM))),
                        "pond", null, pond(p.lengthM, p.widthM, p.depthM)));
                last(out).key = "design:pond:" + p.id;
            }
            out.add(new Option("Earthen pond (template)", "20 × 10 m · 1.2 m deep · sloped banks", "pond", "POND", pond(20, 10, 1.2)));
        }
        if (all || "tractor".equals(kind)) {
            out.add(new Option("Tractor (reference)", "Two-wheel-drive tractor with cab and three-point linkage", "tractor", "TRACTOR", tractor()));
        }
        if (all || "drone".equals(kind)) {
            out.add(new Option("Spray drone (reference)", "Quadcopter with spray tank and boom", "drone", "DRONE", drone()));
        }
        for (Option o : out) {
            if (o.key == null && o.template != null) {
                switch (o.template) {
                    case "GABLE":
                    case "TUNNEL":
                        o.key = "design:greenhouse:" + o.template;
                        break;
                    case "RACK":
                        o.key = "design:vertical:RACK";
                        break;
                    case "POND":
                        o.key = "design:pond:POND";
                        break;
                    case "DRONE":
                        o.key = "design:drone:DRONE";
                        break;
                    case "TRACTOR":
                        o.key = "asset:tractor.glb";
                        break;
                    default:
                        break;
                }
            }
        }
        return out;
    }

    private static Option last(List<Option> list) {
        return list.get(list.size() - 1);
    }

    private static void ground(Model3DView.Model m, double x0, double z0, double x1, double z1) {
        double step = Math.max(1, Math.round(Math.max(x1 - x0, z1 - z0) / 10));
        for (double x = x0; x <= x1 + 1e-6; x += step) {
            m.line(x, 0, z0, x, 0, z1, DIM);
        }
        for (double z = z0; z <= z1 + 1e-6; z += step) {
            m.line(x0, 0, z, x1, 0, z, DIM);
        }
    }

    /** Cross-section of a single bay, from x = 0 to w. */
    private static double[][] profile(String roof, double w, double wallH, double ridgeH) {
        if ("TUNNEL".equals(roof)) {
            int n = 16;
            double[][] p = new double[n + 1][];
            for (int i = 0; i <= n; i++) {
                double a = Math.PI * i / n;
                double x = w / 2 - w / 2 * Math.cos(a);
                double y = wallH + (ridgeH - wallH) * Math.sin(a);
                p[i] = new double[]{x, y};
            }
            if (wallH > 0) {
                double[][] q = new double[n + 3][];
                q[0] = new double[]{0, 0};
                System.arraycopy(p, 0, q, 1, n + 1);
                q[n + 2] = new double[]{w, 0};
                return q;
            }
            return p;
        }
        return new double[][]{{0, 0}, {0, wallH}, {w / 2, ridgeH}, {w, wallH}, {w, 0}};
    }

    static Model3DView.Model greenhouse(String roof, double w, double l, double wallH, double ridgeH) {
        Model3DView.Model m = new Model3DView.Model();
        ground(m, -2, -2, w + 2, l + 2);
        double[][] p = profile(roof, w, wallH, ridgeH);
        int arches = Math.max(2, (int) Math.round(l / 3) + 1);
        for (int a = 0; a < arches; a++) {
            double z = l * a / (arches - 1);
            for (int i = 0; i + 1 < p.length; i++) {
                m.line(p[i][0], p[i][1], z, p[i + 1][0], p[i + 1][1], z, FRAME);
            }
        }
        for (double[] pt : p) {
            m.line(pt[0], pt[1], 0, pt[0], pt[1], l, COVER);
        }
        // Doors at both ends.
        double dw = Math.min(2, w / 3);
        double dh = Math.min(2.2, Math.max(1.8, wallH > 0 ? wallH : ridgeH * 0.7));
        for (double z : new double[]{0, l}) {
            m.line(w / 2 - dw / 2, 0, z, w / 2 - dw / 2, dh, z, METAL)
                    .line(w / 2 - dw / 2, dh, z, w / 2 + dw / 2, dh, z, METAL)
                    .line(w / 2 + dw / 2, dh, z, w / 2 + dw / 2, 0, z, METAL);
        }
        return m;
    }

    static Model3DView.Model multiSpan(int bays, double bayW, double l, double gutterH, double ridgeH) {
        Model3DView.Model m = new Model3DView.Model();
        ground(m, -2, -2, bays * bayW + 2, l + 2);
        int arches = Math.max(2, (int) Math.round(l / 4) + 1);
        for (int b = 0; b < bays; b++) {
            double x0 = b * bayW;
            double[][] p = {{x0, gutterH}, {x0 + bayW / 2, ridgeH}, {x0 + bayW, gutterH}};
            for (int a = 0; a < arches; a++) {
                double z = l * a / (arches - 1);
                m.line(p[0][0], p[0][1], z, p[1][0], p[1][1], z, FRAME).line(p[1][0], p[1][1], z, p[2][0], p[2][1], z, FRAME);
            }
            for (double[] pt : p) {
                m.line(pt[0], pt[1], 0, pt[0], pt[1], l, COVER);
            }
        }
        for (int b = 0; b <= bays; b++) {
            double x = b * bayW;
            for (int a = 0; a < arches; a++) {
                double z = l * a / (arches - 1);
                m.line(x, 0, z, x, gutterH, z, FRAME);
            }
        }
        return m;
    }

    static Model3DView.Model vertical(String type, double l, double w, int tiers) {
        Model3DView.Model m = new Model3DView.Model();
        switch (type) {
            case "TOWER": {
                ground(m, -1.5, -1.5, 3.5, 3.5);
                for (int t = 0; t < 4; t++) {
                    double x = (t % 2) * 2;
                    double z = (t / 2) * 2;
                    for (int ring = 0; ring <= tiers; ring++) {
                        m.circle(x, ring * 2.0 / tiers, z, 0.15, 'y', FRAME);
                    }
                    for (int k = 0; k < 4; k++) {
                        double a = Math.PI / 2 * k;
                        m.line(x + 0.15 * Math.cos(a), 0, z + 0.15 * Math.sin(a), x + 0.15 * Math.cos(a), 2, z + 0.15 * Math.sin(a), COVER);
                    }
                }
                return m;
            }
            case "A_FRAME": {
                ground(m, -1, -1, w + 1, l + 1);
                double h = 1.8;
                for (double z : new double[]{0, l}) {
                    m.line(0, 0, z, w / 2, h, z, FRAME).line(w / 2, h, z, w, 0, z, FRAME).line(0, 0.1, z, w, 0.1, z, FRAME);
                }
                m.line(w / 2, h, 0, w / 2, h, l, FRAME);
                for (int i = 1; i <= tiers; i++) {
                    double t = i / (double) (tiers + 1);
                    m.line(w / 2 * t, h * t, 0, w / 2 * t, h * t, l, WATER);
                    m.line(w - w / 2 * t, h * t, 0, w - w / 2 * t, h * t, l, WATER);
                }
                return m;
            }
            case "CONTAINER": {
                ground(m, -1, -1, w + 1, l + 1);
                m.box(0, 0, 0, w, 2.9, l, METAL);
                for (double x : new double[]{0.2, w - 0.8}) {
                    for (int t = 1; t <= tiers; t++) {
                        m.box(x, t * 2.4 / (tiers + 1), 0.5, 0.6, 0.02, l - 1, FRAME);
                    }
                }
                return m;
            }
            default: {
                ground(m, -1, -1, l + 1, w + 1);
                double tierH = 0.5;
                for (int t = 0; t < tiers; t++) {
                    m.box(0, 0.3 + t * tierH, 0, l, 0.02, w, FRAME);
                    m.line(0.1, 0.3 + (t + 1) * tierH - 0.05, w / 2, l - 0.1, 0.3 + (t + 1) * tierH - 0.05, w / 2, METAL);
                }
                double top = 0.3 + tiers * tierH;
                for (double x : new double[]{0, l}) {
                    for (double z : new double[]{0, w}) {
                        m.line(x, 0, z, x, top, z, COVER);
                    }
                }
                return m;
            }
        }
    }

    static Model3DView.Model pond(double l, double w, double depth) {
        Model3DView.Model m = new Model3DView.Model();
        double bank = Math.min(2, Math.min(l, w) / 5);
        ground(m, -bank - 2, -bank - 2, w + bank + 2, l + bank + 2);
        // Top edge at ground level, sloped banks down to a smaller floor.
        double[][] top = {{-bank, -bank}, {w + bank, -bank}, {w + bank, l + bank}, {-bank, l + bank}};
        double[][] bottom = {{bank, bank}, {w - bank, bank}, {w - bank, l - bank}, {bank, l - bank}};
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            m.line(top[i][0], 0, top[i][1], top[j][0], 0, top[j][1], FRAME);
            m.line(bottom[i][0], -depth, bottom[i][1], bottom[j][0], -depth, bottom[j][1], FRAME);
            m.line(top[i][0], 0, top[i][1], bottom[i][0], -depth, bottom[i][1], COVER);
        }
        double water = -0.2;
        double[][] wl = {{-bank * 0.8, -bank * 0.8}, {w + bank * 0.8, -bank * 0.8}, {w + bank * 0.8, l + bank * 0.8}, {-bank * 0.8, l + bank * 0.8}};
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            m.line(wl[i][0], water, wl[i][1], wl[j][0], water, wl[j][1], WATER);
        }
        for (double z = 0; z <= l; z += Math.max(1, l / 8)) {
            m.line(-bank * 0.8, water, z, w + bank * 0.8, water, z, WATER);
        }
        return m;
    }

    static Model3DView.Model tractor() {
        Model3DView.Model m = new Model3DView.Model();
        ground(m, -1.5, -1.5, 3.5, 5.5);
        m.box(0.4, 0.6, 0.2, 1.2, 0.8, 2.2, FRAME);
        m.box(0.3, 0.6, 2.4, 1.4, 1.0, 1.2, FRAME);
        m.box(0.3, 1.6, 2.4, 1.4, 1.2, 1.2, COVER);
        m.line(1.0, 1.4, 0.5, 1.0, 2.1, 0.5, METAL);
        for (double x : new double[]{0.15, 1.85}) {
            m.circle(x, 0.45, 0.6, 0.45, 'x', WHITE);
            m.circle(x, 0.45, 0.6, 0.2, 'x', DIM);
            m.circle(x, 0.8, 3.0, 0.8, 'x', WHITE);
            m.circle(x, 0.8, 3.0, 0.35, 'x', DIM);
        }
        m.line(0.6, 0.6, 3.7, 0.6, 0.4, 4.3, METAL).line(1.4, 0.6, 3.7, 1.4, 0.4, 4.3, METAL).line(1.0, 1.4, 3.7, 1.0, 0.9, 4.3, METAL);
        return m;
    }

    static Model3DView.Model drone() {
        Model3DView.Model m = new Model3DView.Model();
        ground(m, -2, -2, 2, 2);
        double h = 1.2;
        m.box(-0.35, h, -0.35, 0.7, 0.25, 0.7, FRAME);
        m.box(-0.25, h - 0.45, -0.25, 0.5, 0.45, 0.5, WATER);
        for (int k = 0; k < 4; k++) {
            double a = Math.PI / 4 + Math.PI / 2 * k;
            double x = Math.cos(a) * 1.1;
            double z = Math.sin(a) * 1.1;
            m.line(0, h + 0.15, 0, x, h + 0.15, z, FRAME);
            m.circle(x, h + 0.25, z, 0.5, 'y', COVER);
            m.line(x, h + 0.15, z, x, h + 0.25, z, FRAME);
        }
        m.line(-1.2, h - 0.5, 0, 1.2, h - 0.5, 0, METAL);
        for (double x = -1.2; x <= 1.21; x += 0.6) {
            m.line(x, h - 0.5, 0, x, h - 0.6, 0, METAL);
        }
        for (double x : new double[]{-0.4, 0.4}) {
            m.line(x, h - 0.45, -0.3, x, 0, -0.3, WHITE).line(x, h - 0.45, 0.3, x, 0, 0.3, WHITE).line(x, 0, -0.4, x, 0, 0.4, WHITE);
        }
        return m;
    }
}
