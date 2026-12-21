package com.aaris.service;

import com.aaris.core.Perm;
import com.aaris.ui.I18n;
import com.aaris.core.Result;
import com.aaris.core.Session;
import com.aaris.data.AppDatabase;
import com.aaris.data.entity.Farm;
import com.aaris.data.entity.Field;
import com.aaris.data.entity.FieldBoundaryPoint;
import com.aaris.gis.GeoJson;
import com.aaris.gis.GeoUtils;

import org.json.JSONException;

import java.util.ArrayList;
import java.util.List;

/** Farm, fields and field boundaries, with GIS area calculation and GeoJSON I/O (M20, FR-006). */
public final class FieldService extends BaseService {

    public FieldService(AppDatabase db, Session session, AuditService audit) {
        super(db, session, audit);
    }

    /** The current release manages one farm per installation; the schema supports several. */
    public Farm currentFarm() {
        return db.farms().firstFarm();
    }

    public List<Field> fields() {
        Farm farm = currentFarm();
        return farm == null ? new ArrayList<>() : db.farms().fieldsForFarm(farm.id);
    }

    public Field field(long id) {
        return db.farms().findField(id);
    }

    public List<double[]> boundary(long fieldId) {
        List<double[]> ring = new ArrayList<>();
        for (FieldBoundaryPoint p : db.farms().pointsForField(fieldId)) {
            ring.add(new double[]{p.latitude, p.longitude, p.accuracyM == null ? Double.NaN : p.accuracyM});
        }
        return ring;
    }

    /**
     * Creates or updates a field and replaces its boundary. Area and perimeter are always
     * recomputed from the points. Points are {lat, lon, accuracyM or NaN}.
     */
    public Result<Field> saveField(Long fieldId, String name, String notes, String method, List<double[]> ring) {
        Result<Field> denied = deny(fieldId == null ? Perm.RECORD_CREATE : Perm.RECORD_EDIT);
        if (denied != null) {
            return denied;
        }
        if (blank(name)) {
            return Result.fail("Enter a field name.");
        }
        if (ring == null || ring.size() < 3) {
            return Result.fail("A field boundary needs at least 3 points.");
        }
        for (double[] p : ring) {
            if (!GeoUtils.isValidLatLon(p[0], p[1])) {
                return Result.fail("The boundary contains an invalid coordinate.");
            }
        }
        Farm farm = currentFarm();
        if (farm == null) {
            return Result.fail("No farm exists yet.");
        }
        Field field = fieldId == null ? new Field() : db.farms().findField(fieldId);
        if (field == null) {
            return Result.fail("Field not found.");
        }
        long now = System.currentTimeMillis();
        field.farmId = farm.id;
        field.name = name.trim();
        field.notes = trimOrNull(notes);
        field.measurementMethod = method;
        field.areaM2 = GeoUtils.areaM2(ring);
        field.perimeterM = GeoUtils.perimeterM(ring);
        Double worst = null;
        for (double[] p : ring) {
            if (p.length > 2 && !Double.isNaN(p[2])) {
                worst = worst == null ? p[2] : Math.max(worst, p[2]);
            }
        }
        field.accuracyM = worst;
        field.updatedAt = now;
        if (fieldId == null) {
            field.createdAt = now;
        }
        db.runInTransaction(() -> {
            if (fieldId == null) {
                field.id = db.farms().insertField(field);
            } else {
                db.farms().updateField(field);
                db.farms().deletePoints(field.id);
            }
            List<FieldBoundaryPoint> points = new ArrayList<>();
            for (int i = 0; i < ring.size(); i++) {
                double[] p = ring.get(i);
                FieldBoundaryPoint bp = new FieldBoundaryPoint();
                bp.fieldId = field.id;
                bp.seq = i;
                bp.latitude = p[0];
                bp.longitude = p[1];
                bp.accuracyM = p.length > 2 && !Double.isNaN(p[2]) ? p[2] : null;
                points.add(bp);
            }
            db.farms().insertPoints(points);
        });
        audit.log(fieldId == null ? "CREATE" : "UPDATE", "fields", field.id,
                String.format(java.util.Locale.US, "area_m2=%.1f, method=%s", field.areaM2, method));
        return Result.ok(field);
    }

    public Result<Void> deleteField(Field field) {
        Result<Void> denied = deny(Perm.RECORD_DELETE);
        if (denied != null) {
            return denied;
        }
        db.farms().deleteField(field);
        audit.log("DELETE", "fields", field.id, field.name);
        return Result.ok(null);
    }

    /** Imports every polygon in a GeoJSON document as a new field. */
    public Result<Integer> importGeoJson(String text) {
        Result<Integer> denied = deny(Perm.RECORD_CREATE);
        if (denied != null) {
            return denied;
        }
        List<GeoJson.NamedPolygon> polygons;
        try {
            polygons = GeoJson.parse(text);
        } catch (JSONException e) {
            return Result.fail(String.format(java.util.Locale.US, I18n.t("Not a valid GeoJSON file: %s"), e.getMessage()));
        }
        if (polygons.isEmpty()) {
            return Result.fail("The file contains no Polygon or MultiPolygon features.");
        }
        int count = 0;
        for (GeoJson.NamedPolygon p : polygons) {
            Result<Field> r = saveField(null, p.name, I18n.t("Imported from GeoJSON"), "GEOJSON_IMPORT", p.ring);
            if (r.isOk()) {
                count++;
            }
        }
        return Result.ok(count);
    }

    public Result<String> exportGeoJson() {
        List<GeoJson.NamedPolygon> polygons = new ArrayList<>();
        for (Field f : fields()) {
            List<double[]> ring = boundary(f.id);
            if (ring.size() >= 3) {
                polygons.add(new GeoJson.NamedPolygon(f.name, ring));
            }
        }
        if (polygons.isEmpty()) {
            return Result.fail("There are no fields with boundaries to export.");
        }
        try {
            String text = GeoJson.write(polygons);
            audit.log("EXPORT", "fields", null, "geojson features=" + polygons.size());
            return Result.ok(text);
        } catch (JSONException e) {
            return Result.fail(e.getMessage());
        }
    }
}
