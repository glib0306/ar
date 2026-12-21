package com.aaris.ui;

import android.Manifest;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.database.Cursor;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;

import com.aaris.core.Async;
import com.aaris.core.Result;
import com.aaris.data.entity.Field;
import com.aaris.data.entity.MapLayer;
import com.aaris.data.entity.PlantObservation;
import com.aaris.gis.GeoUtils;
import com.aaris.service.MapService;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Farm map (M20, SRS 10): the fields and geotagged observations of this farm drawn over an
 * imported offline map (MBTiles or GeoPackage raster tiles), with the phone's GPS position.
 * Without an imported map, the same layers are drawn on a plain grid.
 */
public class MapActivity extends BaseActivity {
    private static final int OBSERVATION_LIMIT = 2000;
    /** Long extra: show only this drone mission's route (otherwise every planned mission's route). */
    public static final String EXTRA_MISSION = "mission";

    private FarmMapView map;
    private TextView status;
    private LocationTracker tracker;
    private MapLayer active;
    private final List<double[]> extent = new ArrayList<>();
    private boolean importing;

    private final ActivityResultLauncher<String> locationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    startGps();
                }
            });

    private final ActivityResultLauncher<String[]> importer =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::importFrom);
    private final ActivityResultLauncher<String[]> pickPhotos =
            registerForActivityResult(new ActivityResultContracts.OpenMultipleDocuments(), this::importPhotos);
    private static final int AERIAL_COLOR = 0xFF4FC3F7;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (redirected) {
            return;
        }
        LinearLayout root = Ui.column(this, 0);
        root.setBackgroundColor(FarmMapView.BACKGROUND);
        root.addView(Chrome.header(this, true, null));

        FrameLayout frame = new FrameLayout(this);
        map = new FarmMapView(this);
        map.setContentDescription("Farm map");
        frame.addView(map);
        status = Chrome.text(this, "", 13, Chrome.TEXT_DIM, false);
        status.setBackgroundColor(0xCC0B1F14);
        int p = Ui.dp(this, 10);
        status.setPadding(p, Ui.dp(this, 6), p, Ui.dp(this, 6));
        frame.addView(status, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));
        root.addView(frame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout bar = Ui.row(this);
        bar.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 8));
        bar.addView(button("Maps", Glyph.Kind.LAYERS, v -> showMaps()));
        bar.addView(button("Fields", Glyph.Kind.CLIPBOARD, v -> startActivity(new Intent(this, FieldsActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))));
        bar.addView(button("Locate", Glyph.Kind.PIN, v -> goToMe()));
        bar.addView(button("Fit farm", Glyph.Kind.GRID, v -> fitFarm(true)));
        bar.addView(button("AR view", Glyph.Kind.CUBE, v -> startActivity(new Intent(this, GeoArActivity.class))));
        bar.addView(button("Drone photos", Glyph.Kind.IMAGE, v -> new AppDialog(this).setTitle("Drone photos")
                .setMessage("Choose photos taken by a drone (or any camera) with GPS positions in them. Each one becomes an "
                        + "aerial observation at the spot it was taken, shown as a blue marker. Photos without a position "
                        + "are skipped. For a stitched orthomosaic, make an MBTiles file in QGIS or your drone software "
                        + "and add it under Maps.")
                .setPositiveButton("Choose photos", (d, w) -> pickPhotos.launch(new String[]{"image/jpeg", "image/*"}))
                .setNegativeButton("Cancel", null).show()));
        root.addView(bar);
        setContentView(root);

        map.setListener(new FarmMapView.Listener() {
            @Override
            public void onTap(Object tag, double lat, double lon) {
                if (tag instanceof Field) {
                    showField((Field) tag);
                } else if (tag instanceof PlantObservation) {
                    showObservation((PlantObservation) tag);
                } else if (tag instanceof com.aaris.data.entity.SoilSample) {
                    showSoil((com.aaris.data.entity.SoilSample) tag);
                } else if (tag instanceof com.aaris.data.entity.TreeRecord) {
                    showTree((com.aaris.data.entity.TreeRecord) tag);
                }
            }

            @Override
            public void onLongPress(double lat, double lon) {
                showPoint(lat, lon);
            }
        });
        tracker = new LocationTracker(this);
        loadLayers(true);
        openBaseMap();
    }

    private LinearLayout button(String label, Glyph.Kind icon, android.view.View.OnClickListener l) {
        return Chrome.barButton(this, label, icon, l);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (redirected) {
            return;
        }
        if (tracker.hasPermission()) {
            startGps();
        } else {
            locationPermission.launch(Manifest.permission.ACCESS_FINE_LOCATION);
        }
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        if (!redirected) {
            loadLayers(false);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (tracker != null) {
            tracker.stop();
        }
    }

    @Override
    protected void onDestroy() {
        if (map != null) {
            map.release();
        }
        super.onDestroy();
    }

    private void startGps() {
        tracker.start(this::onFix);
        Location l = tracker.last();
        if (l != null) {
            onFix(l);
        }
    }

    private void onFix(Location l) {
        boolean first = !map.hasMyLocation();
        map.setMyLocation(l.getLatitude(), l.getLongitude(), l.getAccuracy());
        if (first && extent.isEmpty() && active == null) {
            map.centerOn(l.getLatitude(), l.getLongitude(), 2);
        }
    }

    // ------------------------------------------------------------------ layers

    private static final class Loaded {
        final List<FarmMapView.Shape> shapes = new ArrayList<>();
        final List<FarmMapView.Marker> markers = new ArrayList<>();
        final List<double[]> points = new ArrayList<>();
        final List<List<double[]>> routes = new ArrayList<>();
        int fields;
        int observations;
        int unplaced;
        int others;
    }

    private static final int SOIL_COLOR = 0xFF8D6E63;
    private static final int TREE_COLOR = 0xFF26A69A;

    /** Fields and geotagged observations from the database. */
    private void loadLayers(boolean fitWhenDone) {
        call(() -> {
            Loaded d = new Loaded();
            for (Field f : s.fields.fields()) {
                List<double[]> ring = s.fields.boundary(f.id);
                if (ring.size() < 3) {
                    continue;
                }
                d.shapes.add(new FarmMapView.Shape(f, FarmMapView.areaLabel(f.name, f.areaM2), ring));
                d.points.addAll(ring);
                d.fields++;
            }
            for (PlantObservation o : s.observations.recent(OBSERVATION_LIMIT)) {
                if (o.latitude == null || o.longitude == null || !GeoUtils.isValidLatLon(o.latitude, o.longitude)) {
                    d.unplaced++;
                    continue;
                }
                d.markers.add(new FarmMapView.Marker(o, o.latitude, o.longitude,
                        com.aaris.service.ObservationService.AERIAL.equals(o.category) ? AERIAL_COLOR : severityColor(o.severity)));
                d.points.add(new double[]{o.latitude, o.longitude});
                d.observations++;
            }
            for (com.aaris.data.entity.SoilSample x : s.soil.samples()) {
                if (x.latitude != null && x.longitude != null && GeoUtils.isValidLatLon(x.latitude, x.longitude)) {
                    d.markers.add(new FarmMapView.Marker(x, x.latitude, x.longitude, SOIL_COLOR));
                    d.points.add(new double[]{x.latitude, x.longitude});
                    d.others++;
                }
            }
            for (com.aaris.data.entity.TreeRecord t : s.ops.trees()) {
                if (t.latitude != null && t.longitude != null && GeoUtils.isValidLatLon(t.latitude, t.longitude)) {
                    d.markers.add(new FarmMapView.Marker(t, t.latitude, t.longitude, TREE_COLOR));
                    d.points.add(new double[]{t.latitude, t.longitude});
                    d.others++;
                }
            }
            long only = getIntent().getLongExtra(EXTRA_MISSION, 0);
            for (com.aaris.data.entity.DroneMission m : s.ops.missions()) {
                if (m.fieldId == null || (only != 0 ? m.id != only : !"PLANNED".equals(m.status))) {
                    continue;
                }
                try {
                    d.routes.add(com.aaris.gis.FlightRoute.plan(s.fields.boundary(m.fieldId), m.swathM).waypoints);
                } catch (IllegalArgumentException ignored) {
                    // no boundary or no swath yet: nothing to draw
                }
            }
            return Result.ok(d);
        }, d -> {
            map.setRoutes(d.routes);
            map.setShapes(d.shapes);
            map.setMarkers(d.markers);
            extent.clear();
            extent.addAll(d.points);
            layerSummary = String.format(Locale.US, d.fields == 1 ? I18n.t("%d field") : I18n.t("%d fields"), d.fields) + ", "
                    + String.format(Locale.US, d.observations == 1 ? I18n.t("%d geotagged observation")
                    : I18n.t("%d geotagged observations"), d.observations)
                    + (d.unplaced > 0 ? String.format(Locale.US, I18n.t(" (%d without a position)"), d.unplaced) : "")
                    + (d.others > 0 ? String.format(Locale.US, I18n.t(", %d soil samples and trees"), d.others) : "");
            showStatus();
            if (fitWhenDone) {
                map.post(() -> fitFarm(false));
            }
        });
    }

    private String layerSummary = "";
    private String baseNote = "";

    private void showStatus() {
        status.setText(baseNote.isEmpty() ? layerSummary : I18n.t(baseNote) + "\n" + layerSummary);
    }

    private static int severityColor(int severity) {
        switch (severity) {
            case 3:
                return 0xFFE53935;
            case 2:
                return 0xFFFB8C00;
            case 1:
                return 0xFFFDD835;
            default:
                return 0xFF66BB6A;
        }
    }

    private void openBaseMap() {
        call(() -> {
            MapLayer l = s.maps.activeLayer();
            if (l == null) {
                return Result.ok(new Object[]{null, null});
            }
            Result<MapService.TileSource> src = s.maps.open(l);
            return Result.ok(new Object[]{l, src});
        }, pair -> {
            MapLayer l = (MapLayer) pair[0];
            @SuppressWarnings("unchecked")
            Result<MapService.TileSource> src = (Result<MapService.TileSource>) pair[1];
            if (l == null) {
                active = null;
                map.setSource(null);
                baseNote = "No base map. Fields are drawn on a grid. Tap Maps to import an offline map (MBTiles or GeoPackage).";
            } else if (!src.isOk()) {
                active = null;
                map.setSource(null);
                baseNote = src.error;
            } else {
                active = l;
                map.setSource(src.data);
                baseNote = I18n.label("Map:") + l.name + String.format(Locale.US, I18n.t(" (zoom %d–%d)"), l.minZoom, l.maxZoom);
            }
            showStatus();
        });
    }

    private void fitFarm(boolean byUser) {
        if (!extent.isEmpty()) {
            double s0 = 90;
            double w0 = 180;
            double n0 = -90;
            double e0 = -180;
            for (double[] p : extent) {
                s0 = Math.min(s0, p[0]);
                n0 = Math.max(n0, p[0]);
                w0 = Math.min(w0, p[1]);
                e0 = Math.max(e0, p[1]);
            }
            // Keep a single point or a tiny field from zooming in past street level.
            double pad = 0.0005;
            map.fit(s0 - pad, w0 - pad, n0 + pad, e0 + pad);
        } else if (active != null && active.south != null) {
            map.fit(active.south, active.west, active.north, active.east);
        } else if (map.hasMyLocation()) {
            goToMe();
        } else if (byUser) {
            toast("No fields or geotagged observations yet. Add a field, or tap Locate.");
        }
    }

    private void goToMe() {
        Location l = tracker.last();
        if (l == null) {
            toast(tracker.hasPermission()
                    ? (tracker.enabled() ? I18n.t("Waiting for a GPS fix (needs open sky).") : I18n.t("Location is switched off."))
                    : I18n.t("Location permission is needed to show your position."));
            return;
        }
        map.centerOn(l.getLatitude(), l.getLongitude(), 1);
    }

    // ------------------------------------------------------------------ taps

    private void showField(Field f) {
        String text = String.format(Locale.US, I18n.t("Area %s\nPerimeter %.0f m\nMeasured by %s%s%s"),
                GeoUtils.formatArea(f.areaM2), f.perimeterM,
                f.measurementMethod == null ? "unknown" : f.measurementMethod.replace('_', ' ').toLowerCase(Locale.ROOT),
                f.accuracyM == null ? "" : String.format(Locale.US, " (±%.0f m)", f.accuracyM),
                f.notes == null ? "" : "\n\n" + f.notes);
        new AppDialog(this).setTitle(f.name).setMessage(text)
                .setPositiveButton("Edit boundary", (d, w) -> startActivity(
                        new Intent(this, FieldEditorActivity.class).putExtra(FieldEditorActivity.EXTRA_FIELD_ID, f.id)))
                .setNegativeButton("Close", null).show();
    }

    private void importPhotos(List<android.net.Uri> uris) {
        if (uris == null || uris.isEmpty()) {
            return;
        }
        toast(String.format(Locale.US, I18n.t("Importing %d photos…"), uris.size()));
        java.io.File dir = new java.io.File(getFilesDir(), "images");
        call(() -> {
            int ok = 0;
            List<String> skipped = new ArrayList<>();
            for (android.net.Uri u : uris) {
                String name = displayName(u);
                try (java.io.InputStream in = getContentResolver().openInputStream(u)) {
                    if (in == null) {
                        skipped.add(name + ": " + I18n.t("could not be opened."));
                        continue;
                    }
                    Result<PlantObservation> r = s.observations.importDronePhoto(in, name, dir);
                    if (r.isOk()) {
                        ok++;
                    } else {
                        String why = r.error.startsWith(name + ": ") ? r.error.substring(name.length() + 2) : r.error;
                        skipped.add(name + ": " + I18n.t(why));
                    }
                } catch (Exception e) {
                    skipped.add(name + ": " + I18n.t("could not be opened."));
                }
            }
            return Result.ok(new Object[]{ok, skipped});
        }, r -> {
            int ok = (Integer) r[0];
            @SuppressWarnings("unchecked") List<String> skipped = (List<String>) r[1];
            StringBuilder sb = new StringBuilder(String.format(Locale.US, I18n.t("%d of %d photos placed on the map."), ok, uris.size()));
            for (int i = 0; i < Math.min(8, skipped.size()); i++) {
                sb.append("\n").append(skipped.get(i));
            }
            if (skipped.size() > 8) {
                sb.append("\n" + String.format(Locale.US, I18n.t("…and %d more."), skipped.size() - 8));
            }
            new AppDialog(this).setTitle("Drone photos").setMessage(sb).setPositiveButton("OK", null).show();
            loadLayers(ok > 0);
        });
    }

    /** The file name the picker shows, or the last part of the address if the provider has none. */
    private String displayName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst() && !c.isNull(0)) {
                return c.getString(0);
            }
        } catch (RuntimeException ignored) {
            // Fall back to the address below.
        }
        String last = uri.getLastPathSegment();
        return last == null ? "photo" : last.substring(last.lastIndexOf('/') + 1);
    }

    private void showObservation(PlantObservation o) {
        StringBuilder sb = new StringBuilder();
        sb.append(I18n.t(o.category.toLowerCase(Locale.ROOT)));
        if (o.severity > 0) {
            sb.append(" · ").append(String.format(Locale.US, I18n.t("severity %d"), o.severity));
        }
        sb.append('\n').append(Ui.dateTime(o.createdAt));
        sb.append(String.format(Locale.US, "\n%.6f, %.6f", o.latitude, o.longitude));
        if (o.locationAccuracyM != null) {
            sb.append(String.format(Locale.US, " ±%.0f m", o.locationAccuracyM));
        }
        if (o.notes != null && !o.notes.isEmpty()) {
            sb.append("\n\n").append(o.notes);
        }
        AlertDialog.Builder b = new AppDialog(this).setTitle(o.title != null && !o.title.isEmpty() ? o.title : "Observation")
                .setMessage(sb);
        android.graphics.Bitmap photo = o.imagePath == null ? null : Ui.decodeSampled(o.imagePath, 900);
        if (photo != null) {
            android.widget.ImageView iv = new android.widget.ImageView(this);
            iv.setImageBitmap(photo);
            iv.setAdjustViewBounds(true);
            iv.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
            b.setView(iv);
        }
        b.setPositiveButton("All observations",
                        (d, w) -> startActivity(new Intent(this, ObservationsActivity.class)))
                .setNegativeButton("Close", null).show();
    }

    private void showSoil(com.aaris.data.entity.SoilSample x) {
        StringBuilder sb = new StringBuilder();
        sb.append(I18n.t(x.source.replace('_', ' ').toLowerCase(Locale.ROOT)));
        if (x.sampledDate != null) {
            sb.append(" · ").append(x.sampledDate);
        }
        if (x.ph != null) {
            sb.append(String.format(Locale.US, "\npH %.1f", x.ph));
        }
        if (x.ecDsM != null) {
            sb.append(String.format(Locale.US, "\nEC %.2f dS/m", x.ecDsM));
        }
        if (x.organicMatterPct != null) {
            sb.append(String.format(Locale.US, I18n.t("\nOrganic matter %.1f %%"), x.organicMatterPct));
        }
        if (x.texture != null) {
            String texture = I18n.t(x.texture);
            sb.append("\n").append(String.format(Locale.US, I18n.t("Texture %s"),
                    texture.equals(x.texture) ? x.texture.toLowerCase(Locale.ROOT) : texture));
        }
        new AppDialog(this).setTitle(String.format(Locale.US, I18n.t("Soil sample %s"), x.sampleCode)).setMessage(sb)
                .setPositiveButton("All samples", (d, w) -> startActivity(new Intent(this, SoilActivity.class)))
                .setNegativeButton("Close", null).show();
    }

    private void showTree(com.aaris.data.entity.TreeRecord t) {
        StringBuilder sb = new StringBuilder(t.species == null ? "Species not recorded" : t.species);
        sb.append(" · ").append(I18n.t(t.health.toLowerCase(Locale.ROOT)));
        if (t.dbhCm != null) {
            sb.append(String.format(Locale.US, "\nDBH %.1f cm", t.dbhCm));
        }
        if (t.heightM != null) {
            sb.append(String.format(Locale.US, I18n.t("\nHeight %.1f m"), t.heightM));
        }
        if (t.plantedDate != null) {
            sb.append("\n").append(String.format(Locale.US, I18n.t("Planted %s"), t.plantedDate));
        }
        new AppDialog(this).setTitle(String.format(Locale.US, I18n.t("Tree %s"), t.tagCode)).setMessage(sb)
                .setPositiveButton("All trees", (d, w) -> startActivity(new Intent(this, TreesActivity.class)))
                .setNegativeButton("Close", null).show();
    }

    private void showPoint(double lat, double lon) {
        String text = String.format(Locale.US, "%.6f, %.6f", lat, lon);
        Location me = tracker.last();
        double dist = me == null ? 0 : GeoUtils.distanceM(me.getLatitude(), me.getLongitude(), lat, lon);
        String extra = me == null ? "" : dist >= 1000
                ? String.format(Locale.US, I18n.t("\n%.1f km from your position"), dist / 1000)
                : String.format(Locale.US, I18n.t("\n%.0f m from your position"), dist);
        new AppDialog(this).setTitle("This point").setMessage(text + extra)
                .setPositiveButton("Copy coordinates", (d, w) -> {
                    ClipboardManager cm = getSystemService(ClipboardManager.class);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("Coordinates", text));
                        toast(String.format(Locale.US, I18n.t("Copied %s"), text));
                    }
                })
                .setNeutralButton("Add observation here", (d, w) -> startActivity(new Intent(this, ObservationsActivity.class)
                        .putExtra(ObservationsActivity.EXTRA_LAT, lat).putExtra(ObservationsActivity.EXTRA_LON, lon)))
                .setNegativeButton("Close", null).show();
    }

    // ------------------------------------------------------------------ maps

    private void showMaps() {
        call(() -> Result.ok(s.maps.layers()), layers -> {
            String[] items = new String[layers.size() + 1];
            items[0] = "No base map (grid only)";
            int checked = 0;
            for (int i = 0; i < layers.size(); i++) {
                MapLayer l = layers.get(i);
                items[i + 1] = describe(l);
                if (active != null && active.id == l.id) {
                    checked = i + 1;
                }
            }
            AlertDialog.Builder b = new AppDialog(this).setTitle("Offline maps")
                    .setSingleChoiceItems(items, checked, (d, which) -> {
                        d.dismiss();
                        MapLayer chosen = which == 0 ? null : layers.get(which - 1);
                        call(() -> {
                            s.maps.setActiveLayer(chosen);
                            return Result.ok(true);
                        }, ok -> {
                            openBaseMap();
                            if (chosen != null && chosen.south != null && extent.isEmpty()) {
                                map.post(() -> map.fit(chosen.south, chosen.west, chosen.north, chosen.east));
                            }
                        });
                    })
                    .setNeutralButton("Import map file", (d, w) -> pickFile())
                    .setNegativeButton("Close", null);
            if (!layers.isEmpty()) {
                b.setPositiveButton("Delete…", (d, w) -> chooseDelete(layers));
            }
            b.show();
        });
    }

    private String describe(MapLayer l) {
        StringBuilder sb = new StringBuilder(l.name);
        sb.append("\n").append(MapLayer.GEOPACKAGE.equals(l.format) ? "GeoPackage" : "MBTiles")
                .append(String.format(Locale.US, I18n.t(" · zoom %d–%d · %s"), l.minZoom, l.maxZoom, MapService.mb(l.sizeBytes)));
        if (!s.maps.file(l).isFile()) {
            sb.append(" · ").append(I18n.t("file missing, import again"));
        }
        return sb.toString();
    }

    private void pickFile() {
        if (importing) {
            toast("An import is already running.");
            return;
        }
        new AppDialog(this).setTitle("Import an offline map")
                .setMessage("Choose a raster map file: MBTiles (.mbtiles) or GeoPackage (.gpkg) with PNG, JPEG or WebP tiles "
                        + "in EPSG:3857 or EPSG:4326. You can make one for your farm in QGIS (Processing → \"Generate XYZ "
                        + "tiles (MBTiles)\") from drone imagery or any map you are licensed to use, and copy it to this phone.\n\n"
                        + "The file is copied into AARIS and checked for damage. Maps are not included in backups.")
                .setPositiveButton("Choose file", (d, w) -> importer.launch(new String[]{"*/*"}))
                .setNegativeButton("Cancel", null).show();
    }

    private void importFrom(Uri uri) {
        if (uri == null) {
            return;
        }
        String name = null;
        long size = -1;
        try (Cursor c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE},
                null, null, null)) {
            if (c != null && c.moveToFirst()) {
                name = c.isNull(0) ? null : c.getString(0);
                size = c.isNull(1) ? -1 : c.getLong(1);
            }
        } catch (RuntimeException ignored) {
            // Name and size are only used for messages and the space check.
        }
        String shown = name == null ? I18n.t("the map") : name;
        long declared = size;
        String fileName = name;
        importing = true;
        baseNote = String.format(I18n.t("Importing %s and checking it for damage…"),
                shown + (declared > 0 ? " (" + MapService.mb(declared) + ")" : ""));
        showStatus();
        Async.call(() -> {
            InputStream in = getContentResolver().openInputStream(uri);
            return s.maps.importMap(in, declared, fileName);
        }, r -> {
            importing = false;
            if (!alive()) {
                return;
            }
            if (!r.isOk()) {
                info("Map not imported", r.error);
                openBaseMap();
                return;
            }
            MapLayer l = r.data;
            toast(String.format(Locale.US, I18n.t("Imported %s: %,d tiles, zoom %d–%d."), l.name, l.tileCount, l.minZoom, l.maxZoom));
            call(() -> {
                s.maps.setActiveLayer(l);
                return Result.ok(true);
            }, ok -> {
                openBaseMap();
                if (l.south != null) {
                    map.post(() -> map.fit(l.south, l.west, l.north, l.east));
                }
            });
        });
    }

    private void chooseDelete(List<MapLayer> layers) {
        String[] names = new String[layers.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = layers.get(i).name + " (" + MapService.mb(layers.get(i).sizeBytes) + ")";
        }
        new AppDialog(this).setTitle("Delete which map?")
                .setItems(names, (d, which) -> {
                    MapLayer l = layers.get(which);
                    confirm(String.format(Locale.US, I18n.t("Delete %s?"), l.name), "The map file is removed from this phone. Fields and observations are not affected.",
                            () -> call(() -> s.maps.delete(l), v -> {
                                toast(String.format(Locale.US, I18n.t("Deleted %s."), l.name));
                                openBaseMap();
                            }));
                })
                .setNegativeButton("Cancel", null).show();
    }
}
