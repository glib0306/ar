package com.aaris.ui;

import android.content.Context;

import com.aaris.agro.ModuleCalc;
import com.aaris.core.Services;
import com.aaris.data.entity.Field;
import com.aaris.data.entity.GreenhouseDesign;
import com.aaris.data.entity.Model3DAsset;
import com.aaris.data.entity.Pond;
import com.aaris.data.entity.VerticalUnit;
import com.aaris.gltf.GltfModel;
import com.aaris.scene.LineModel;
import com.aaris.service.MapService;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Everything that can be placed in a 3D or AR layout, by key:
 * asset:&lt;file&gt; (bundled GLB), model:&lt;id&gt; (imported GLB/glTF), design:&lt;kind&gt;:&lt;id or template&gt;
 * (greenhouse, vertical farm, pond from your records, or a template) and field:&lt;id&gt; (a field outline).
 * Loading reads files and the database: call it off the main thread.
 */
final class SceneModels {
    /** A model ready to upload: exactly one of gltf and lines is set. */
    static final class Loaded {
        String key;
        String title;
        String notes;
        GltfModel gltf;
        LineModel lines;
        float[] min;
        float[] max;

        float largestSize() {
            return Math.max(max[0] - min[0], Math.max(max[1] - min[1], max[2] - min[2]));
        }

        /** Full size for anything up to 12 m; larger things start as a tabletop model about 1.5 m across. */
        float defaultScale() {
            float size = largestSize();
            return size > 12f ? 1.5f / size : 1f;
        }
    }

    /** One entry in the "Add model" list. */
    static final class Choice {
        final String key;
        final String title;
        final String detail;

        Choice(String key, String title, String detail) {
            this.key = key;
            this.title = title;
            this.detail = detail;
        }
    }

    static final String[][] BUNDLED = {
            {"plant_anatomy.glb", "Plant anatomy", "Roots, stem, leaves, flowers and fruit · 0.6 m"},
            {"cow_anatomy.glb", "Dairy cow anatomy", "External parts for health checks · 1.45 m"},
            {"fruit_tree.glb", "Fruit tree", "Trunk, scaffold branches, canopy and drip line · 3.3 m"},
            {"raised_bed.glb", "Raised bed crop layout", "Three rows with drip lines · 2.4 × 1.2 m"},
            {"beehive.glb", "Beehive (Langstroth)", "Stand, brood box, honey super, covers · 0.95 m"},
            {"tractor.glb", "Tractor", "Cab, wheels, three-point linkage · 2.3 m"},
    };

    private static final Map<String, Loaded> CACHE = new HashMap<>();

    private SceneModels() {
    }

    static List<Choice> choices(Services s) {
        List<Choice> out = new ArrayList<>();
        for (String[] b : BUNDLED) {
            out.add(new Choice("asset:" + b[0], b[1], b[2]));
        }
        for (Model3DAsset a : s.scenes.assets()) {
            out.add(new Choice("model:" + a.id, a.name, String.format(Locale.US, I18n.t("Imported · %d triangles · %s"),
                    a.triangleCount, MapService.mb(a.sizeBytes))));
        }
        for (GreenhouseDesign g : s.ops.greenhouses()) {
            out.add(new Choice("design:greenhouse:" + g.id, g.name, String.format(Locale.US, I18n.t("Your greenhouse · %s × %s m"),
                    Ui.num(g.widthM), Ui.num(g.lengthM))));
        }
        for (VerticalUnit v : s.ops.verticalUnits()) {
            out.add(new Choice("design:vertical:" + v.id, v.name, String.format(Locale.US, I18n.t("Your vertical unit · %d tiers"), v.tiers)));
        }
        for (Pond p : s.ops.ponds()) {
            out.add(new Choice("design:pond:" + p.id, p.name, String.format(Locale.US, I18n.t("Your pond · %s × %s m"),
                    Ui.num(p.lengthM), Ui.num(p.widthM))));
        }
        for (Field f : s.fields.fields()) {
            out.add(new Choice("field:" + f.id, f.name, I18n.t("Field outline") + " · " + String.format(Locale.US, "%.2f ha", f.areaM2 / 10000)));
        }
        for (com.aaris.data.dao.CropPlanRow r : s.planning.plans()) {
            out.add(new Choice("plan:" + r.plan.id, String.format(I18n.t("%s in %s"), r.cropName, r.fieldName), String.format(Locale.US,
                    I18n.t("Planting layout · rows %.0f cm · plants %.0f cm"), r.plan.rowSpacingCm, r.plan.plantSpacingCm)));
        }
        out.add(new Choice("design:greenhouse:GABLE", "Gable greenhouse", "Template · 8 × 30 m"));
        out.add(new Choice("design:greenhouse:TUNNEL", "Tunnel greenhouse", "Template · 8 × 30 m"));
        out.add(new Choice("design:vertical:RACK", "Vertical rack", "Template · 4 tiers"));
        out.add(new Choice("design:pond:POND", "Earthen pond", "Template · 20 × 10 m"));
        out.add(new Choice("design:drone:DRONE", "Spray drone", "Reference wireframe"));
        return out;
    }

    static synchronized void forget(String key) {
        CACHE.remove(key);
    }

    /** Loads (or returns the cached) model for a key. Throws with a readable message. */
    static Loaded load(Context c, Services s, String key) throws IOException {
        synchronized (SceneModels.class) {
            Loaded hit = CACHE.get(key);
            if (hit != null) {
                return hit;
            }
        }
        Loaded l = new Loaded();
        l.key = key;
        if (key.startsWith("asset:")) {
            String file = key.substring(6);
            if (file.contains("/") || file.contains("..")) {
                throw new IOException("Unknown model.");
            }
            try (InputStream in = c.getAssets().open("models3d/" + file)) {
                l.gltf = GltfModel.parse(readAll(in));
            }
            l.title = l.gltf.title;
            for (String[] b : BUNDLED) {
                if (b[0].equals(file)) {
                    l.title = b[1];
                }
            }
            l.notes = l.gltf.notes;
        } else if (key.startsWith("model:")) {
            Model3DAsset a = s.scenes.asset(Long.parseLong(key.substring(6)));
            if (a == null) {
                throw new IOException("This imported model was deleted.");
            }
            try {
                l.gltf = GltfModel.parse(s.scenes.read(a));
            } catch (java.io.FileNotFoundException e) {
                throw new IOException("The model file is missing. Import it again.");
            }
            l.title = a.name;
            l.notes = a.copyright == null ? null : "© " + a.copyright;
        } else if (key.startsWith("design:")) {
            design(s, key, l);
        } else if (key.startsWith("field:")) {
            field(s, Long.parseLong(key.substring(6)), l);
        } else if (key.startsWith("plan:")) {
            plan(s, Long.parseLong(key.substring(5)), l);
        } else if (key.startsWith("route:")) {
            route(s, Long.parseLong(key.substring(6)), l);
        } else {
            throw new IOException("Unknown model.");
        }
        if (l.gltf != null) {
            l.min = l.gltf.min;
            l.max = l.gltf.max;
        } else {
            l.min = l.lines.min;
            l.max = l.lines.max;
        }
        synchronized (SceneModels.class) {
            if (CACHE.size() > 24) {
                CACHE.clear();
            }
            CACHE.put(key, l);
        }
        return l;
    }

    private static void design(Services s, String key, Loaded l) throws IOException {
        String[] p = key.split(":", 3);
        if (p.length < 3) {
            throw new IOException("Unknown model.");
        }
        String kind = p[1];
        String ref = p[2];
        Long id = ref.matches("\\d+") ? Long.parseLong(ref) : null;
        Model3DView.Model m;
        switch (kind) {
            case "greenhouse":
                if (id != null) {
                    GreenhouseDesign g = find(s.ops.greenhouses(), id);
                    m = Model3DActivity.greenhouse(g.roofType, g.widthM, g.lengthM, g.wallHeightM, g.ridgeHeightM);
                    l.title = g.name;
                    ModuleCalc.Greenhouse gh = ModuleCalc.greenhouse("TUNNEL".equals(g.roofType), g.widthM, g.lengthM,
                            g.wallHeightM, g.ridgeHeightM);
                    l.notes = String.format(Locale.US, I18n.t("%.0f m² floor · %.0f m³ air"), gh.floorM2, gh.volumeM3);
                } else if ("TUNNEL".equals(ref)) {
                    m = Model3DActivity.greenhouse("TUNNEL", 8, 30, 0, 3.5);
                    l.title = "Tunnel greenhouse";
                } else {
                    m = Model3DActivity.greenhouse("GABLE", 8, 30, 2.5, 4.5);
                    l.title = "Gable greenhouse";
                }
                break;
            case "vertical":
                if (id != null) {
                    VerticalUnit v = find(s.ops.verticalUnits(), id);
                    m = Model3DActivity.vertical(v.systemType, v.lengthM, v.widthM, v.tiers);
                    l.title = v.name;
                } else {
                    m = Model3DActivity.vertical("RACK", 3, 1.2, 4);
                    l.title = "Vertical rack";
                }
                break;
            case "pond":
                if (id != null) {
                    Pond pd = find(s.ops.ponds(), id);
                    m = Model3DActivity.pond(pd.lengthM, pd.widthM, pd.depthM);
                    l.title = pd.name;
                } else {
                    m = Model3DActivity.pond(20, 10, 1.2);
                    l.title = "Earthen pond";
                }
                break;
            case "drone":
                m = Model3DActivity.drone();
                l.title = "Spray drone";
                break;
            default:
                throw new IOException("Unknown model.");
        }
        l.lines = LineModel.of(m.segments, m.colors).centred();
    }

    private static <T> T find(List<T> list, long id) throws IOException {
        for (T t : list) {
            long tid;
            if (t instanceof GreenhouseDesign) {
                tid = ((GreenhouseDesign) t).id;
            } else if (t instanceof VerticalUnit) {
                tid = ((VerticalUnit) t).id;
            } else {
                tid = ((Pond) t).id;
            }
            if (tid == id) {
                return t;
            }
        }
        throw new IOException("This record was deleted.");
    }

    /** Field boundary as a fence of posts and rails, in metres around its centre (north is -z). */
    private static void field(Services s, long id, Loaded l) throws IOException {
        Field f = s.fields.field(id);
        if (f == null) {
            throw new IOException("This field was deleted.");
        }
        List<double[]> ring = s.fields.boundary(id);
        if (ring.size() < 3) {
            throw new IOException("This field has no boundary yet.");
        }
        double lat0 = 0;
        double lon0 = 0;
        for (double[] p : ring) {
            lat0 += p[0];
            lon0 += p[1];
        }
        lat0 /= ring.size();
        lon0 /= ring.size();
        double kx = 111320 * Math.cos(Math.toRadians(lat0));
        double kz = 110540;
        List<float[]> segs = new ArrayList<>();
        List<Integer> cols = new ArrayList<>();
        int n = ring.size();
        double perimeter = 0;
        for (int i = 0; i < n; i++) {
            double[] a = ring.get(i);
            double[] b = ring.get((i + 1) % n);
            float ax = (float) ((a[1] - lon0) * kx);
            float az = (float) (-(a[0] - lat0) * kz);
            float bx = (float) ((b[1] - lon0) * kx);
            float bz = (float) (-(b[0] - lat0) * kz);
            perimeter += Math.hypot(bx - ax, bz - az);
            segs.add(new float[]{ax, 0, az, bx, 0, bz});
            cols.add(Model3DActivity.FRAME);
            segs.add(new float[]{ax, 1.2f, az, bx, 1.2f, bz});
            cols.add(Model3DActivity.COVER);
            segs.add(new float[]{ax, 0, az, ax, 1.2f, az});
            cols.add(Model3DActivity.WHITE);
        }
        // North arrow at the centre.
        segs.add(new float[]{0, 0.05f, 6, 0, 0.05f, -6});
        cols.add(Model3DActivity.METAL);
        segs.add(new float[]{0, 0.05f, -6, -1.5f, 0.05f, -4});
        cols.add(Model3DActivity.METAL);
        segs.add(new float[]{0, 0.05f, -6, 1.5f, 0.05f, -4});
        cols.add(Model3DActivity.METAL);
        l.lines = LineModel.of(segs, cols);
        l.title = f.name;
        l.notes = String.format(Locale.US, I18n.t("%.2f ha · perimeter %.0f m · arrow points north"), f.areaM2 / 10000, perimeter);
    }

    /** Most line segments a planting layout draws; above it only every n-th plant is shown. */
    static final int MAX_PLANT_MARKS = 25_000;
    private static final int ROW = 0xFF8D6E63;
    private static final int PLANT = 0xFF66BB6A;

    /**
     * A crop plan's planting layout (M03): the field fence, each crop row clipped to the boundary
     * along the field's longest side, and a short stem at every plant position.
     */
    private static void plan(Services s, long id, Loaded l) throws IOException {
        com.aaris.data.dao.CropPlanRow row = null;
        for (com.aaris.data.dao.CropPlanRow r : s.planning.plans()) {
            if (r.plan.id == id) {
                row = r;
            }
        }
        if (row == null) {
            throw new IOException("This crop plan was deleted.");
        }
        com.aaris.data.entity.CropPlan p = row.plan;
        if (!(p.rowSpacingCm > 0) || !(p.plantSpacingCm > 0)) {
            throw new IOException("This plan has no row or plant spacing.");
        }
        field(s, p.fieldId, l);   // fence and north arrow; also checks the boundary
        List<double[]> ring = s.fields.boundary(p.fieldId);
        List<double[]> local = com.aaris.gis.LocalFrame.around(ring).toLocal(ring);
        double rowM = p.rowSpacingCm / 100;
        double plantM = p.plantSpacingCm / 100;
        List<com.aaris.gis.Strips.Segment> rows;
        try {
            rows = com.aaris.gis.Strips.lines(local, rowM, com.aaris.gis.Strips.longestEdgeAngle(local));
        } catch (IllegalArgumentException e) {
            throw new IOException(e.getMessage());
        }
        long plants = com.aaris.gis.Strips.plantCount(rows, plantM);
        long every = Math.max(1, (plants + MAX_PLANT_MARKS - 1) / MAX_PLANT_MARKS);
        List<float[]> segs = new ArrayList<>();
        List<Integer> cols = new ArrayList<>();
        float stem = (float) Math.min(0.4, Math.max(0.1, plantM * 0.8));
        long k = 0;
        for (com.aaris.gis.Strips.Segment r : rows) {
            segs.add(new float[]{(float) r.x1, 0.01f, (float) r.z1, (float) r.x2, 0.01f, (float) r.z2});
            cols.add(ROW);
            int n = (int) Math.floor(r.length() / plantM);
            double dx = (r.x2 - r.x1) / r.length();
            double dz = (r.z2 - r.z1) / r.length();
            for (int i = 0; i < n; i++, k++) {
                if (k % every != 0) {
                    continue;
                }
                double t = plantM / 2 + i * plantM;
                float x = (float) (r.x1 + dx * t);
                float z = (float) (r.z1 + dz * t);
                segs.add(new float[]{x, 0, z, x, stem, z});
                cols.add(PLANT);
            }
        }
        LineModel fence = l.lines;
        l.lines = LineModel.merge(fence, LineModel.of(segs, cols));
        l.title = String.format(I18n.t("%s in %s"), row.cropName, row.fieldName);
        l.notes = String.format(Locale.US, I18n.t("%d rows · %,d plants fit the boundary · rows %.0f cm, plants %.0f cm apart"),
                rows.stream().mapToInt(r -> r.line).distinct().count(), plants, p.rowSpacingCm, p.plantSpacingCm)
                + (every > 1 ? String.format(Locale.US, I18n.t(" · showing 1 in %d plants"), every) : "")
                + I18n.t(" · arrow points north");
    }

    private static final int ROUTE = 0xFFFFD54F;
    private static final int START = 0xFF3DDC5A;
    private static final int END = 0xFFEF5350;

    /** A drone mission's flight route (M14) over its field, drawn at the planned altitude. */
    private static void route(Services s, long id, Loaded l) throws IOException {
        com.aaris.data.entity.DroneMission d = null;
        for (com.aaris.data.entity.DroneMission m : s.ops.missions()) {
            if (m.id == id) {
                d = m;
            }
        }
        if (d == null) {
            throw new IOException("This mission was deleted.");
        }
        if (d.fieldId == null) {
            throw new IOException("Choose a mapped field for this mission first.");
        }
        field(s, d.fieldId, l);
        com.aaris.gis.FlightRoute r;
        try {
            r = com.aaris.gis.FlightRoute.plan(s.fields.boundary(d.fieldId), d.swathM);
        } catch (IllegalArgumentException e) {
            throw new IOException(e.getMessage());
        }
        float h = (float) Math.max(1, d.altitudeM);
        List<float[]> segs = new ArrayList<>();
        List<Integer> cols = new ArrayList<>();
        for (int i = 1; i < r.local.size(); i++) {
            double[] a = r.local.get(i - 1);
            double[] b = r.local.get(i);
            segs.add(new float[]{(float) a[0], h, (float) a[1], (float) b[0], h, (float) b[1]});
            cols.add(ROUTE);
        }
        double[] first = r.local.get(0);
        double[] last = r.local.get(r.local.size() - 1);
        segs.add(new float[]{(float) first[0], 0, (float) first[1], (float) first[0], h, (float) first[1]});
        cols.add(START);
        segs.add(new float[]{(float) last[0], 0, (float) last[1], (float) last[0], h, (float) last[1]});
        cols.add(END);
        l.lines = LineModel.merge(l.lines, LineModel.of(segs, cols));
        l.title = d.name;
        l.notes = String.format(Locale.US, I18n.t("%d lanes · %,.0f m route at %.0f m · about %.0f min · green post = start, red = end"),
                r.lanes, r.lengthM, d.altitudeM, r.minutes(d.speedMs, DroneMissionsActivity.TURN_S));
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[32 * 1024];
        int r;
        while ((r = in.read(buf)) > 0) {
            out.write(buf, 0, r);
        }
        return out.toByteArray();
    }
}
