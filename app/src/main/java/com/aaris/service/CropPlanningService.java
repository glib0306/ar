package com.aaris.service;

import com.aaris.agro.AgroCalc;
import com.aaris.core.Perm;
import com.aaris.core.Result;
import com.aaris.core.Session;
import com.aaris.data.AppDatabase;
import com.aaris.data.dao.CropPlanRow;
import com.aaris.data.entity.CropPlan;
import com.aaris.data.entity.Field;
import com.aaris.data.entity.FieldBoundaryPoint;
import com.aaris.gis.LocalFrame;
import com.aaris.gis.Strips;

import java.util.ArrayList;
import java.util.List;

/** Crop layout planning: spacing, density and plant counts per field (M03). */
public final class CropPlanningService extends BaseService {

    public CropPlanningService(AppDatabase db, Session session, AuditService audit) {
        super(db, session, audit);
    }

    public List<CropPlanRow> plans() {
        return db.farms().cropPlanRows();
    }

    /** Builds an unsaved plan so the UI can show and compare configurations before saving. */
    public Result<CropPlan> calculate(long fieldId, long cropId, double rowSpacingCm, double plantSpacingCm, Double plantedAreaM2) {
        if (rowSpacingCm < 1 || rowSpacingCm > 2000 || plantSpacingCm < 1 || plantSpacingCm > 2000) {
            return Result.fail("Spacing must be between 1 and 2000 cm.");
        }
        Field field = db.farms().findField(fieldId);
        if (field == null) {
            return Result.fail("Choose a field.");
        }
        double area = plantedAreaM2 == null ? field.areaM2 : plantedAreaM2;
        if (area <= 0 || area > field.areaM2 * 1.0001) {
            return Result.fail("Planted area must be above 0 and not larger than the field.");
        }
        CropPlan plan = new CropPlan();
        plan.fieldId = fieldId;
        plan.cropSpeciesId = cropId;
        plan.rowSpacingCm = rowSpacingCm;
        plan.plantSpacingCm = plantSpacingCm;
        plan.plantedAreaM2 = area;
        plan.plantCount = AgroCalc.plantCount(area, rowSpacingCm, plantSpacingCm);
        plan.rowCount = AgroCalc.rowCount(area, rowSpacingCm);
        if (plantedAreaM2 == null || plantedAreaM2 >= field.areaM2 * 0.999) {
            plan.rowCount = rowsInField(fieldId, rowSpacingCm, plan.rowCount);
        }
        return Result.ok(plan);
    }

    /** Rows laid along the field's longest side and clipped to its boundary, as the 3D planting layout draws them. */
    private int rowsInField(long fieldId, double rowSpacingCm, int fallback) {
        List<FieldBoundaryPoint> pts = db.farms().pointsForField(fieldId);
        if (pts.size() < 3) {
            return fallback;
        }
        List<double[]> ring = new ArrayList<>();
        for (FieldBoundaryPoint p : pts) {
            ring.add(new double[]{p.latitude, p.longitude});
        }
        try {
            List<double[]> local = LocalFrame.around(ring).toLocal(ring);
            java.util.Set<Integer> rows = new java.util.HashSet<>();   // a concave field can cut one row into pieces
            for (Strips.Segment piece : Strips.lines(local, rowSpacingCm / 100.0, Strips.longestEdgeAngle(local))) {
                rows.add(piece.line);
            }
            return rows.size();
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    public Result<CropPlan> save(CropPlan plan) {
        Result<CropPlan> denied = deny(Perm.RECORD_CREATE);
        if (denied != null) {
            return denied;
        }
        plan.createdAt = System.currentTimeMillis();
        plan.id = db.farms().insertCropPlan(plan);
        audit.log("CREATE", "crop_plans", plan.id, "plants=" + plan.plantCount);
        return Result.ok(plan);
    }

    public Result<Void> delete(long planId) {
        Result<Void> denied = deny(Perm.RECORD_DELETE);
        if (denied != null) {
            return denied;
        }
        db.farms().deleteCropPlan(planId);
        audit.log("DELETE", "crop_plans", planId, null);
        return Result.ok(null);
    }
}
