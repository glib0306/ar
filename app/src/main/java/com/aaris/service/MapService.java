package com.aaris.service;

import com.aaris.ui.I18n;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.BitmapFactory;

import com.aaris.core.Perm;
import com.aaris.core.Result;
import com.aaris.core.Session;
import com.aaris.data.AppDatabase;
import com.aaris.data.entity.Field;
import com.aaris.data.entity.MapLayer;
import com.aaris.gis.GeoJson;
import com.aaris.gis.GeoUtils;
import com.aaris.gis.GpkgGeometry;
import com.aaris.gis.TileGrid;
import com.aaris.gis.WebMercator;

import java.io.Closeable;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Offline maps (FR-008 "Import offline maps", M20, SRS 10). Imports raster tile maps stored as
 * MBTiles or GeoPackage (both are SQLite files, read with the platform's SQLite, no internet),
 * checks them for damage, and serves their tiles to the map screen. Also imports GeoPackage
 * polygon features as fields.
 */
public final class MapService extends BaseService {
    public static final String ACTIVE_LAYER = "map.base_layer";
    private static final long MAX_MAP_BYTES = 4L * 1024 * 1024 * 1024;
    private static final long MAX_FEATURE_FILE_BYTES = 512L * 1024 * 1024;
    private static final int MAX_FEATURES = 5000;
    private static final long SPARE_BYTES = 200L * 1024 * 1024;

    private final Context context;
    private final SettingsService settings;
    private final FieldService fields;

    public MapService(Context context, AppDatabase db, Session session, AuditService audit,
                      SettingsService settings, FieldService fields) {
        super(db, session, audit);
        this.context = context;
        this.settings = settings;
        this.fields = fields;
    }

    public List<MapLayer> layers() {
        return db.maps().all();
    }

    public File file(MapLayer layer) {
        return new File(mapsDir(), layer.fileName);
    }

    /** The base map chosen on the map screen, or null for none (or when its file is gone). */
    public MapLayer activeLayer() {
        long id = settings.getLong(ACTIVE_LAYER, -1);
        MapLayer l = id > 0 ? db.maps().find(id) : null;
        return l != null && file(l).isFile() ? l : null;
    }

    public void setActiveLayer(MapLayer layer) {
        settings.put(ACTIVE_LAYER, layer == null ? "" : String.valueOf(layer.id));
    }

    private File mapsDir() {
        File d = new File(context.getFilesDir(), "maps");
        if (!d.isDirectory() && !d.mkdirs()) {
            throw new IllegalStateException("Cannot create the maps folder");
        }
        return d;
    }

    // ------------------------------------------------------------------ import

    /**
     * Copies a map file into app storage, checks it, and registers it. {@code size} is the size
     * the file picker reported, or -1 when unknown.
     */
    public synchronized Result<MapLayer> importMap(InputStream in, long size, String displayName) {
        Result<MapLayer> denied = deny(Perm.RECORD_CREATE);
        if (denied != null) {
            return denied;
        }
        File dir = mapsDir();
        if (size > 0 && dir.getUsableSpace() < size + SPARE_BYTES) {
            return Result.fail(String.format(Locale.US, I18n.t("Not enough free storage: the map needs %s and the phone must keep %s free."),
                    mb(size), mb(SPARE_BYTES)));
        }
        String base = UUID.randomUUID().toString();
        File tmp = new File(dir, base + ".part");
        SQLiteDatabase sdb = null;
        try {
            copy(in, tmp, MAX_MAP_BYTES, dir);
            prepareSqlite(tmp);
            sdb = openReadOnly(tmp);
            quickCheck(sdb);
            MapLayer layer;
            if (hasTable(sdb, "gpkg_contents")) {
                layer = inspectGeoPackage(sdb);
            } else if (hasTable(sdb, "tiles") && hasTable(sdb, "metadata")) {
                layer = inspectMbtiles(sdb);
            } else {
                throw new IOException("This is a SQLite file but not an MBTiles or GeoPackage map.");
            }
            sdb.close();
            sdb = null;
            String ext = MapLayer.GEOPACKAGE.equals(layer.format) ? ".gpkg" : ".mbtiles";
            File dest = new File(dir, base + ext);
            if (!tmp.renameTo(dest)) {
                throw new IOException("Could not store the map file.");
            }
            layer.fileName = dest.getName();
            layer.sizeBytes = dest.length();
            if (blank(layer.name)) {
                layer.name = stripExtension(displayName);
            }
            if (blank(layer.name)) {
                layer.name = "Imported map";
            }
            layer.importedAt = System.currentTimeMillis();
            layer.id = db.maps().insert(layer);
            audit.log("IMPORT_MAP", "map_layers", layer.id, String.format(Locale.US, "%s %s z%d-%d tiles=%d bytes=%d",
                    layer.format, layer.name, layer.minZoom, layer.maxZoom, layer.tileCount, layer.sizeBytes));
            return Result.ok(layer);
        } catch (Exception e) {
            if (sdb != null) {
                sdb.close();
            }
            deleteWithSidecars(tmp);
            return Result.fail(String.format(Locale.US, I18n.t("Map import failed: %s"), message(e)));
        }
    }

    public synchronized Result<Void> delete(MapLayer layer) {
        Result<Void> denied = deny(Perm.RECORD_DELETE);
        if (denied != null) {
            return denied;
        }
        if (settings.getLong(ACTIVE_LAYER, -1) == layer.id) {
            setActiveLayer(null);
        }
        db.maps().delete(layer);
        deleteWithSidecars(file(layer));
        audit.log("DELETE_MAP", "map_layers", layer.id, layer.name);
        return Result.ok(null);
    }

    private MapLayer inspectMbtiles(SQLiteDatabase sdb) throws IOException {
        Map<String, String> meta = new HashMap<>();
        try (Cursor c = sdb.rawQuery("SELECT name, value FROM metadata", null)) {
            while (c.moveToNext()) {
                if (!c.isNull(0) && !c.isNull(1)) {
                    meta.put(c.getString(0).toLowerCase(Locale.ROOT), c.getString(1));
                }
            }
        }
        String fmt = meta.get("format");
        if (fmt != null && (fmt.equalsIgnoreCase("pbf") || fmt.equalsIgnoreCase("mvt"))) {
            throw new IOException("This MBTiles file holds vector tiles (pbf), which AARIS cannot draw. Export a raster "
                    + "(PNG or JPEG) MBTiles instead, for example with QGIS \"Generate XYZ tiles (MBTiles)\".");
        }
        MapLayer l = new MapLayer();
        l.format = MapLayer.MBTILES;
        l.srs = TileGrid.EPSG_MERCATOR;
        l.name = meta.get("name");
        l.attribution = meta.get("attribution");
        try (Cursor c = sdb.rawQuery("SELECT MIN(zoom_level), MAX(zoom_level), COUNT(*) FROM tiles", null)) {
            c.moveToFirst();
            l.tileCount = c.getLong(2);
            if (l.tileCount == 0) {
                throw new IOException("The map contains no tiles.");
            }
            l.minZoom = c.getInt(0);
            l.maxZoom = c.getInt(1);
        }
        if (l.minZoom < 0 || l.maxZoom > 24) {
            throw new IOException(String.format(Locale.US, I18n.t("Zoom levels %d-%d are outside 0-24."), l.minZoom, l.maxZoom));
        }
        byte[] sample = firstBlob(sdb, "SELECT tile_data FROM tiles WHERE zoom_level = " + l.maxZoom + " LIMIT 1");
        l.imageFormat = imageFormat(sample);
        l.tilePx = tileWidth(sample);
        double[] b = parseBounds(meta.get("bounds"));
        if (b == null) {
            try (Cursor c = sdb.rawQuery("SELECT MIN(tile_column), MAX(tile_column), MIN(tile_row), MAX(tile_row) FROM tiles "
                    + "WHERE zoom_level = " + l.maxZoom, null)) {
                c.moveToFirst();
                TileGrid g = TileGrid.xyz(l.maxZoom, l.tilePx);
                int flip = (1 << l.maxZoom) - 1;
                double[] lo = new double[4];
                double[] hi = new double[4];
                g.mercatorBounds(c.getInt(0), flip - c.getInt(2), lo);
                g.mercatorBounds(c.getInt(1), flip - c.getInt(3), hi);
                b = new double[]{WebMercator.lon(lo[0]), WebMercator.lat(lo[1]), WebMercator.lon(hi[2]), WebMercator.lat(hi[3])};
            }
        }
        setBounds(l, b);
        return l;
    }

    private MapLayer inspectGeoPackage(SQLiteDatabase sdb) throws IOException {
        List<String> tables = new ArrayList<>();
        int features = 0;
        try (Cursor c = sdb.rawQuery("SELECT table_name, data_type FROM gpkg_contents", null)) {
            while (c.moveToNext()) {
                String type = c.getString(1);
                if ("tiles".equalsIgnoreCase(type)) {
                    tables.add(c.getString(0));
                } else if ("features".equalsIgnoreCase(type)) {
                    features++;
                }
            }
        }
        if (tables.isEmpty()) {
            throw new IOException(features > 0
                    ? String.format(Locale.US, I18n.t("This GeoPackage has no map tiles, only %d feature layer(s). To bring its polygons in as "
                    + "fields, use Fields and maps → Import GeoPackage."), features)
                    : "This GeoPackage has no tile layer.");
        }
        String table = tables.get(0);
        MapLayer l = new MapLayer();
        l.format = MapLayer.GEOPACKAGE;
        l.tileTable = table;
        double[] set;
        int srsId;
        try (Cursor c = sdb.rawQuery("SELECT srs_id, min_x, min_y, max_x, max_y FROM gpkg_tile_matrix_set WHERE table_name = ?",
                new String[]{table})) {
            if (!c.moveToFirst()) {
                throw new IOException(String.format(Locale.US, I18n.t("The tile layer %s has no tile matrix set."), table));
            }
            srsId = c.getInt(0);
            set = new double[]{c.getDouble(1), c.getDouble(2), c.getDouble(3), c.getDouble(4)};
        }
        l.srs = epsg(sdb, srsId);
        if (l.srs != TileGrid.EPSG_MERCATOR && l.srs != TileGrid.EPSG_WGS84) {
            throw new IOException(String.format(Locale.US, I18n.t("The tiles use coordinate system %s. AARIS draws tiles in "
                    + "EPSG:3857 (Web Mercator) or EPSG:4326. Re-export the map in EPSG:3857, for example with QGIS."), srsName(sdb, srsId)));
        }
        List<TileGrid> grids = gpkgGrids(sdb, table, l.srs, set);
        if (grids.isEmpty()) {
            throw new IOException(String.format(Locale.US, I18n.t("The tile layer %s has no zoom levels."), table));
        }
        try (Cursor c = sdb.rawQuery("SELECT MIN(zoom_level), MAX(zoom_level), COUNT(*) FROM " + quote(table), null)) {
            c.moveToFirst();
            l.tileCount = c.getLong(2);
            if (l.tileCount == 0) {
                throw new IOException("The map contains no tiles.");
            }
            l.minZoom = c.getInt(0);
            l.maxZoom = c.getInt(1);
        }
        byte[] sample = firstBlob(sdb, "SELECT tile_data FROM " + quote(table) + " WHERE zoom_level = " + l.maxZoom + " LIMIT 1");
        l.imageFormat = imageFormat(sample);
        l.tilePx = tileWidth(sample);
        try (Cursor c = sdb.rawQuery("SELECT identifier, min_x, min_y, max_x, max_y FROM gpkg_contents WHERE table_name = ?",
                new String[]{table})) {
            if (c.moveToFirst()) {
                l.name = c.isNull(0) ? table : c.getString(0);
                if (!c.isNull(1) && !c.isNull(2) && !c.isNull(3) && !c.isNull(4)) {
                    set = new double[]{c.getDouble(1), c.getDouble(2), c.getDouble(3), c.getDouble(4)};
                }
            }
        }
        if (l.srs == TileGrid.EPSG_MERCATOR) {
            set = new double[]{WebMercator.lon(set[0]), WebMercator.lat(set[1]), WebMercator.lon(set[2]), WebMercator.lat(set[3])};
        }
        setBounds(l, set);
        if (tables.size() > 1) {
            l.attribution = String.format(Locale.US, I18n.t("First of %d tile layers in the file"), tables.size());
        }
        return l;
    }

    private static List<TileGrid> gpkgGrids(SQLiteDatabase sdb, String table, int srs, double[] set) {
        List<TileGrid> out = new ArrayList<>();
        try (Cursor c = sdb.rawQuery("SELECT zoom_level, matrix_width, matrix_height, tile_width, tile_height, pixel_x_size, "
                + "pixel_y_size FROM gpkg_tile_matrix WHERE table_name = ? ORDER BY zoom_level", new String[]{table})) {
            while (c.moveToNext()) {
                int tw = c.getInt(3);
                int th = c.getInt(4);
                double px = c.getDouble(5);
                double py = c.getDouble(6);
                if (tw <= 0 || th <= 0 || px <= 0 || py <= 0 || c.getInt(1) <= 0 || c.getInt(2) <= 0) {
                    continue;
                }
                out.add(new TileGrid(c.getInt(0), srs, set[0], set[3], tw * px, th * py, c.getInt(1), c.getInt(2), tw));
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ tiles

    /** An open map file. Use from one background thread at a time; close when done. */
    public static final class TileSource implements Closeable {
        public final MapLayer layer;
        public final List<TileGrid> levels;
        private final SQLiteDatabase sdb;
        private final String sql;
        private final boolean mbtiles;

        TileSource(MapLayer layer, SQLiteDatabase sdb, List<TileGrid> levels) {
            this.layer = layer;
            this.sdb = sdb;
            this.levels = levels;
            this.mbtiles = MapLayer.MBTILES.equals(layer.format);
            this.sql = "SELECT tile_data FROM " + (mbtiles ? "tiles" : quote(layer.tileTable))
                    + " WHERE zoom_level = ? AND tile_column = ? AND tile_row = ?";
        }

        /** Image bytes of one tile (row counted from the top), or null when the file has none there. */
        public synchronized byte[] tile(TileGrid g, int col, int row) {
            if (!sdb.isOpen()) {
                return null;
            }
            int storedRow = mbtiles ? (1 << g.zoom) - 1 - row : row;
            try (Cursor c = sdb.rawQuery(sql, new String[]{String.valueOf(g.zoom), String.valueOf(col), String.valueOf(storedRow)})) {
                return c.moveToFirst() && !c.isNull(0) ? c.getBlob(0) : null;
            }
        }

        @Override
        public synchronized void close() {
            sdb.close();
        }
    }

    public Result<TileSource> open(MapLayer layer) {
        File f = file(layer);
        if (!f.isFile()) {
            return Result.fail(String.format(Locale.US, I18n.t("The map file of %s is missing (maps are not part of backups). Import it again."), layer.name));
        }
        SQLiteDatabase sdb = null;
        try {
            sdb = openReadOnly(f);
            List<TileGrid> levels = new ArrayList<>();
            if (MapLayer.MBTILES.equals(layer.format)) {
                try (Cursor c = sdb.rawQuery("SELECT DISTINCT zoom_level FROM tiles ORDER BY zoom_level", null)) {
                    while (c.moveToNext()) {
                        int z = c.getInt(0);
                        if (z >= 0 && z <= 24) {
                            levels.add(TileGrid.xyz(z, layer.tilePx > 0 ? layer.tilePx : 256));
                        }
                    }
                }
            } else {
                double[] set;
                try (Cursor c = sdb.rawQuery("SELECT min_x, min_y, max_x, max_y FROM gpkg_tile_matrix_set WHERE table_name = ?",
                        new String[]{layer.tileTable})) {
                    if (!c.moveToFirst()) {
                        throw new IOException("tile matrix set missing");
                    }
                    set = new double[]{c.getDouble(0), c.getDouble(1), c.getDouble(2), c.getDouble(3)};
                }
                levels = gpkgGrids(sdb, layer.tileTable, layer.srs, set);
            }
            if (levels.isEmpty()) {
                throw new IOException("no zoom levels");
            }
            return Result.ok(new TileSource(layer, sdb, levels));
        } catch (Exception e) {
            if (sdb != null) {
                sdb.close();
            }
            return Result.fail(String.format(Locale.US, I18n.t("Cannot open the map %s: %s"), layer.name, message(e)));
        }
    }

    // ------------------------------------------------------------------ GeoPackage features → fields

    /** Imports the polygons of every EPSG:4326 or EPSG:3857 feature layer in a GeoPackage as fields. */
    public Result<String> importGeoPackageFields(InputStream in, String displayName) {
        Result<String> denied = deny(Perm.RECORD_CREATE);
        if (denied != null) {
            return denied;
        }
        File tmp = new File(context.getCacheDir(), "import-" + UUID.randomUUID() + ".gpkg");
        SQLiteDatabase sdb = null;
        try {
            copy(in, tmp, MAX_FEATURE_FILE_BYTES, context.getCacheDir());
            prepareSqlite(tmp);
            sdb = openReadOnly(tmp);
            quickCheck(sdb);
            if (!hasTable(sdb, "gpkg_contents") || !hasTable(sdb, "gpkg_geometry_columns")) {
                throw new IOException("This is not a GeoPackage file.");
            }
            List<String[]> layers = new ArrayList<>();
            try (Cursor c = sdb.rawQuery("SELECT g.table_name, g.column_name, g.srs_id FROM gpkg_geometry_columns g "
                    + "JOIN gpkg_contents c ON c.table_name = g.table_name WHERE c.data_type = 'features'", null)) {
                while (c.moveToNext()) {
                    layers.add(new String[]{c.getString(0), c.getString(1), String.valueOf(c.getInt(2))});
                }
            }
            if (layers.isEmpty()) {
                throw new IOException("The GeoPackage has no feature layers. A tile map goes in through the map screen instead.");
            }
            int imported = 0;
            int failed = 0;
            int seen = 0;
            List<String> skipped = new ArrayList<>();
            for (String[] layer : layers) {
                int srs = epsg(sdb, Integer.parseInt(layer[2]));
                if (srs != TileGrid.EPSG_WGS84 && srs != TileGrid.EPSG_MERCATOR) {
                    skipped.add(layer[0] + " (" + srsName(sdb, Integer.parseInt(layer[2])) + ")");
                    continue;
                }
                String nameCol = nameColumn(sdb, layer[0]);
                String sql = "SELECT " + quote(layer[1]) + (nameCol == null ? "" : ", " + quote(nameCol))
                        + " FROM " + quote(layer[0]) + " LIMIT " + (MAX_FEATURES + 1);
                try (Cursor c = sdb.rawQuery(sql, null)) {
                    int row = 0;
                    while (c.moveToNext()) {
                        row++;
                        if (++seen > MAX_FEATURES) {
                            throw new IOException(String.format(Locale.US, I18n.t("More than %d features. Split the file and import the parts."), MAX_FEATURES));
                        }
                        if (c.isNull(0)) {
                            continue;
                        }
                        GpkgGeometry g;
                        try {
                            g = GpkgGeometry.parse(c.getBlob(0));
                        } catch (RuntimeException e) {
                            failed++;
                            continue;
                        }
                        String name = nameCol != null && !c.isNull(1) && !blank(c.getString(1))
                                ? c.getString(1).trim() : layer[0] + " " + row;
                        for (int i = 0; i < g.polygons.size(); i++) {
                            List<double[]> ring = toLatLon(g.polygons.get(i), srs);
                            if (ring == null) {
                                failed++;
                                continue;
                            }
                            String partName = g.polygons.size() > 1 ? name + " (" + (i + 1) + ")" : name;
                            Result<Field> r = fields.saveField(null, partName, String.format(Locale.US, I18n.t("Imported from GeoPackage layer %s"), layer[0]),
                                    "GPKG_IMPORT", ring);
                            if (r.isOk()) {
                                imported++;
                            } else {
                                failed++;
                            }
                        }
                    }
                }
            }
            if (imported == 0 && failed == 0 && skipped.isEmpty()) {
                throw new IOException("The file has no polygon features.");
            }
            StringBuilder sb = new StringBuilder();
            String source = blank(displayName) ? I18n.t("the GeoPackage") : displayName;
            sb.append(String.format(Locale.US, imported == 1 ? I18n.t("Imported %d field from %s.")
                    : I18n.t("Imported %d fields from %s."), imported, source));
            if (failed > 0) {
                sb.append(' ').append(String.format(Locale.US, failed == 1
                        ? I18n.t("%d polygon was not imported (damaged or invalid coordinates).")
                        : I18n.t("%d polygons were not imported (damaged or invalid coordinates)."), failed));
            }
            if (!skipped.isEmpty()) {
                sb.append(' ').append(String.format(Locale.US,
                        I18n.t("Skipped layers in other coordinate systems: %s. Reproject them to EPSG:4326 to import."),
                        String.join(", ", skipped)));
            }
            return Result.ok(sb.toString());
        } catch (Exception e) {
            return Result.fail(String.format(Locale.US, I18n.t("GeoPackage import failed: %s"), message(e)));
        } finally {
            if (sdb != null) {
                sdb.close();
            }
            deleteWithSidecars(tmp);
        }
    }

    private static List<double[]> toLatLon(List<double[]> ring, int srs) {
        if (ring.size() > GeoJson.MAX_POINTS_PER_RING) {
            return null;
        }
        List<double[]> out = new ArrayList<>(ring.size());
        for (double[] p : ring) {
            double lat = srs == TileGrid.EPSG_MERCATOR ? WebMercator.lat(p[1]) : p[1];
            double lon = srs == TileGrid.EPSG_MERCATOR ? WebMercator.lon(p[0]) : p[0];
            if (!GeoUtils.isValidLatLon(lat, lon)) {
                return null;
            }
            out.add(new double[]{lat, lon});
        }
        return out;
    }

    private static String nameColumn(SQLiteDatabase sdb, String table) {
        String[] wanted = {"name", "field_name", "fieldname", "label", "title", "id_name"};
        Map<String, String> cols = new HashMap<>();
        try (Cursor c = sdb.rawQuery("PRAGMA table_info(" + quote(table) + ")", null)) {
            int nameIdx = c.getColumnIndex("name");
            while (c.moveToNext()) {
                String n = c.getString(nameIdx);
                cols.put(n.toLowerCase(Locale.ROOT), n);
            }
        }
        for (String w : wanted) {
            if (cols.containsKey(w)) {
                return cols.get(w);
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ SQLite helpers

    private static void copy(InputStream in, File dest, long max, File dir) throws IOException {
        if (in == null) {
            throw new IOException("Cannot open the file.");
        }
        try (InputStream src = in; OutputStream out = new FileOutputStream(dest)) {
            byte[] buf = new byte[256 * 1024];
            long total = 0;
            int n;
            while ((n = src.read(buf)) > 0) {
                total += n;
                if (total > max) {
                    throw new IOException(String.format(Locale.US, I18n.t("The file is larger than %s."), mb(max)));
                }
                if ((total & (64L * 1024 * 1024 - 1)) < n && dir.getUsableSpace() < SPARE_BYTES) {
                    throw new IOException("The phone is running out of storage.");
                }
                out.write(buf, 0, n);
            }
        }
    }

    /**
     * Checks the SQLite header and switches a WAL-mode file to rollback mode. Only the main file
     * was copied, so there is no WAL to replay, and a read-only open of a WAL file would fail.
     */
    private static void prepareSqlite(File f) throws IOException {
        try (RandomAccessFile raf = new RandomAccessFile(f, "rw")) {
            byte[] head = new byte[100];
            if (raf.length() < 100) {
                throw new IOException("The file is too small to be a map.");
            }
            raf.readFully(head);
            if (!new String(head, 0, 15, StandardCharsets.US_ASCII).equals("SQLite format 3")) {
                throw new IOException("Not an MBTiles or GeoPackage file (those are SQLite databases).");
            }
            if (head[18] == 2 || head[19] == 2) {
                raf.seek(18);
                raf.write(new byte[]{1, 1});
            }
        }
    }

    private static SQLiteDatabase openReadOnly(File f) {
        return SQLiteDatabase.openDatabase(f.getAbsolutePath(), null,
                SQLiteDatabase.OPEN_READONLY | SQLiteDatabase.NO_LOCALIZED_COLLATORS);
    }

    /** SRS FR-008 "Detect corrupted files". */
    private static void quickCheck(SQLiteDatabase sdb) throws IOException {
        try (Cursor c = sdb.rawQuery("PRAGMA quick_check(1)", null)) {
            if (!c.moveToFirst() || !"ok".equalsIgnoreCase(c.getString(0))) {
                throw new IOException(String.format(Locale.US, I18n.t("The file is damaged (SQLite check: %s)."),
                        c.getCount() > 0 ? c.getString(0) : I18n.t("no answer")));
            }
        }
    }

    private static boolean hasTable(SQLiteDatabase sdb, String name) {
        try (Cursor c = sdb.rawQuery("SELECT 1 FROM sqlite_master WHERE type IN ('table', 'view') AND name = ?", new String[]{name})) {
            return c.moveToFirst();
        }
    }

    private static int epsg(SQLiteDatabase sdb, int srsId) {
        try (Cursor c = sdb.rawQuery("SELECT organization, organization_coordsys_id FROM gpkg_spatial_ref_sys WHERE srs_id = ?",
                new String[]{String.valueOf(srsId)})) {
            if (c.moveToFirst() && "EPSG".equalsIgnoreCase(c.getString(0))) {
                int code = c.getInt(1);
                return code == 900913 || code == 3785 ? TileGrid.EPSG_MERCATOR : code;
            }
        }
        return -1;
    }

    private static String srsName(SQLiteDatabase sdb, int srsId) {
        try (Cursor c = sdb.rawQuery("SELECT organization, organization_coordsys_id, srs_name FROM gpkg_spatial_ref_sys WHERE srs_id = ?",
                new String[]{String.valueOf(srsId)})) {
            if (c.moveToFirst()) {
                return c.getString(0) + ":" + c.getInt(1) + (c.isNull(2) ? "" : " " + c.getString(2));
            }
        }
        return String.format(Locale.US, I18n.t("id %d (undefined)"), srsId);
    }

    private static byte[] firstBlob(SQLiteDatabase sdb, String sql) throws IOException {
        try (Cursor c = sdb.rawQuery(sql, null)) {
            if (c.moveToFirst() && !c.isNull(0)) {
                return c.getBlob(0);
            }
        }
        throw new IOException("Could not read a sample tile.");
    }

    static String imageFormat(byte[] b) throws IOException {
        if (b.length > 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return "png";
        }
        if (b.length > 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8) {
            return "jpg";
        }
        if (b.length > 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F' && b[8] == 'W' && b[9] == 'E' && b[10] == 'B') {
            return "webp";
        }
        if (b.length > 2 && (b[0] & 0xFF) == 0x1F && (b[1] & 0xFF) == 0x8B) {
            throw new IOException("The tiles are compressed vector data, which AARIS cannot draw. Use raster (PNG or JPEG) tiles.");
        }
        throw new IOException("The tiles are not PNG, JPEG or WebP images.");
    }

    private static int tileWidth(byte[] tile) throws IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(tile, 0, tile.length, o);
        if (o.outWidth <= 0 || o.outWidth > 4096) {
            throw new IOException("A sample tile could not be decoded as an image.");
        }
        return o.outWidth;
    }

    private static double[] parseBounds(String s) {
        if (s == null) {
            return null;
        }
        String[] p = s.split(",");
        if (p.length != 4) {
            return null;
        }
        try {
            double[] b = {Double.parseDouble(p[0].trim()), Double.parseDouble(p[1].trim()),
                    Double.parseDouble(p[2].trim()), Double.parseDouble(p[3].trim())};
            return GeoUtils.isValidLatLon(b[1], b[0]) && GeoUtils.isValidLatLon(b[3], b[2]) && b[2] > b[0] && b[3] > b[1] ? b : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static void setBounds(MapLayer l, double[] b) {
        if (b != null && GeoUtils.isValidLatLon(b[1], b[0]) && GeoUtils.isValidLatLon(b[3], b[2])) {
            l.west = b[0];
            l.south = b[1];
            l.east = b[2];
            l.north = b[3];
        }
    }

    static String quote(String identifier) {
        return "\"" + identifier.replace("\"", "\"\"") + "\"";
    }

    private static void deleteWithSidecars(File f) {
        for (String suffix : new String[]{"", "-journal", "-wal", "-shm"}) {
            File x = new File(f.getPath() + suffix);
            if (x.exists() && !x.delete()) {
                x.deleteOnExit();
            }
        }
    }

    private static String stripExtension(String name) {
        if (name == null) {
            return null;
        }
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    public static String mb(long bytes) {
        return bytes >= 1024L * 1024 * 1024
                ? String.format(Locale.US, I18n.t("%.1f GB"), bytes / (1024.0 * 1024 * 1024))
                : String.format(Locale.US, I18n.t("%.1f MB"), bytes / (1024.0 * 1024));
    }

    private static String message(Exception e) {
        if (e instanceof android.database.sqlite.SQLiteDatabaseCorruptException) {
            return I18n.t("The file is damaged or incomplete (perhaps it did not finish copying). Copy it to the phone again and retry.");
        }
        if (e instanceof android.database.sqlite.SQLiteException) {
            return I18n.t("The file could not be read as an MBTiles or GeoPackage map.");
        }
        String m = e.getMessage();
        // Whole-literal IOException texts thrown in this class are translated here; formatted ones already are.
        return m == null || m.isEmpty() ? e.getClass().getSimpleName() : I18n.t(m);
    }
}
