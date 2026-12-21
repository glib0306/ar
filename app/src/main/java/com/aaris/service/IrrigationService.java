package com.aaris.service;

import com.aaris.ui.I18n;
import com.aaris.agro.AgroCalc;
import com.aaris.core.Perm;
import com.aaris.core.Result;
import com.aaris.core.Session;
import com.aaris.data.AppDatabase;
import com.aaris.data.entity.IrrigationProject;

import java.util.List;
import java.util.Locale;

/** Irrigation projects and water-requirement estimates (M09). */
public final class IrrigationService extends BaseService {

    public IrrigationService(AppDatabase db, Session session, AuditService audit) {
        super(db, session, audit);
    }

    public List<IrrigationProject> projects() {
        return db.soil().allIrrigation();
    }

    public Result<IrrigationProject> save(IrrigationProject p) {
        Result<IrrigationProject> denied = deny(p.id == 0 ? Perm.RECORD_CREATE : Perm.RECORD_EDIT);
        if (denied != null) {
            return denied;
        }
        if (blank(p.name)) {
            return Result.fail("Enter a project name.");
        }
        if (p.areaM2 <= 0) {
            return Result.fail("Irrigated area must be above 0 (choose a field or enter the area).");
        }
        if (p.dailyNeedMm < 0 || p.dailyNeedMm > 30) {
            return Result.fail("Daily water need should be between 0 and 30 mm/day.");
        }
        if (p.efficiency <= 0 || p.efficiency > 1) {
            return Result.fail("Efficiency must be between 0.01 and 1.");
        }
        p.name = p.name.trim();
        long now = System.currentTimeMillis();
        p.updatedAt = now;
        if (p.id == 0) {
            p.createdAt = now;
            p.id = db.soil().insertIrrigation(p);
            audit.log("CREATE", "irrigation_projects", p.id, p.name);
        } else {
            db.soil().updateIrrigation(p);
            audit.log("UPDATE", "irrigation_projects", p.id, p.name);
        }
        return Result.ok(p);
    }

    public Result<Void> delete(IrrigationProject p) {
        Result<Void> denied = deny(Perm.RECORD_DELETE);
        if (denied != null) {
            return denied;
        }
        db.soil().deleteIrrigation(p);
        audit.log("DELETE", "irrigation_projects", p.id, p.name);
        return Result.ok(null);
    }

    public static String summary(IrrigationProject p) {
        double volume = AgroCalc.dailyVolumeL(p.areaM2, p.dailyNeedMm, p.efficiency);
        double flow = AgroCalc.systemFlowLph(p.emitterCount, p.emitterFlowLph);
        double hours = AgroCalc.runTimeHours(volume, flow);
        String run = Double.isNaN(hours) ? I18n.t("set emitters to get run time")
                : String.format(Locale.US, I18n.t("run %.1f h/day at %.0f L/h"), hours, flow);
        return String.format(Locale.US, I18n.t("%.0f m² · %.0f L/day · %s"), p.areaM2, volume, run);
    }
}
