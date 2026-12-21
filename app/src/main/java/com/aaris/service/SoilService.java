package com.aaris.service;

import com.aaris.ui.I18n;
import com.aaris.core.Perm;
import com.aaris.core.Result;
import com.aaris.core.Session;
import com.aaris.data.AppDatabase;
import com.aaris.data.entity.CropSpecies;
import com.aaris.data.entity.SoilSample;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Soil sample records and rule-based interpretation (M08). */
public final class SoilService extends BaseService {

    public SoilService(AppDatabase db, Session session, AuditService audit) {
        super(db, session, audit);
    }

    public List<SoilSample> samples() {
        return db.soil().allSamples();
    }

    public SoilSample latest() {
        return db.soil().latestSample();
    }

    public Result<SoilSample> save(SoilSample s) {
        Result<SoilSample> denied = deny(s.id == 0 ? Perm.RECORD_CREATE : Perm.RECORD_EDIT);
        if (denied != null) {
            return denied;
        }
        if (blank(s.sampleCode)) {
            return Result.fail("Enter a sample code.");
        }
        if (s.ph != null && (s.ph < 0 || s.ph > 14)) {
            return Result.fail("pH must be between 0 and 14.");
        }
        if (s.organicMatterPct != null && (s.organicMatterPct < 0 || s.organicMatterPct > 100)) {
            return Result.fail("Organic matter must be 0-100 %.");
        }
        if (s.moisturePct != null && (s.moisturePct < 0 || s.moisturePct > 100)) {
            return Result.fail("Moisture must be 0-100 %.");
        }
        if (s.ecDsM != null && s.ecDsM < 0) {
            return Result.fail("EC cannot be negative.");
        }
        if (!blank(s.sampledDate) && !LivestockService.DATE.matcher(s.sampledDate.trim()).matches()) {
            return Result.fail("Sample date must be YYYY-MM-DD.");
        }
        s.sampleCode = s.sampleCode.trim();
        if (s.id == 0) {
            s.createdAt = System.currentTimeMillis();
            s.id = db.soil().insertSample(s);
            audit.log("CREATE", "soil_samples", s.id, s.sampleCode + " source=" + s.source);
        } else {
            db.soil().updateSample(s);
            audit.log("UPDATE", "soil_samples", s.id, s.sampleCode);
        }
        return Result.ok(s);
    }

    public Result<Void> delete(SoilSample s) {
        Result<Void> denied = deny(Perm.RECORD_DELETE);
        if (denied != null) {
            return denied;
        }
        db.soil().deleteSample(s);
        audit.log("DELETE", "soil_samples", s.id, s.sampleCode);
        return Result.ok(null);
    }

    /**
     * General agronomic rules of thumb. They flag values worth checking; they are not a
     * substitute for a laboratory recommendation.
     */
    public static List<String> interpret(SoilSample s, CropSpecies crop) {
        List<String> notes = new ArrayList<>();
        if (!"LAB".equals(s.source)) {
            notes.add("IMAGE_ESTIMATE".equals(s.source)
                    ? I18n.t("Values are image-based estimates, not laboratory results. Confirm with a lab test before acting.")
                    : I18n.t("Values are field-meter readings, not laboratory results. Confirm with a lab test before acting."));
        }
        if (s.ph != null) {
            if (s.ph < 5.5) {
                notes.add(String.format(Locale.US, I18n.t("pH %.1f is strongly acidic. Liming is often needed; base the rate on a lab buffer-pH test."), s.ph));
            } else if (s.ph > 8.0) {
                notes.add(String.format(Locale.US, I18n.t("pH %.1f is alkaline. Iron, zinc and phosphorus availability may be limited."), s.ph));
            }
            if (crop != null && crop.soilPhMin != null && crop.soilPhMax != null) {
                if (s.ph < crop.soilPhMin || s.ph > crop.soilPhMax) {
                    notes.add(String.format(Locale.US, I18n.t("pH %.1f is outside the %.1f-%.1f range listed for %s."),
                            s.ph, crop.soilPhMin, crop.soilPhMax, crop.commonName));
                } else {
                    notes.add(String.format(Locale.US, I18n.t("pH %.1f is within the range listed for %s."), s.ph, crop.commonName));
                }
            }
        }
        if (s.ecDsM != null) {
            if (s.ecDsM > 4) {
                notes.add(String.format(Locale.US, I18n.t("EC %.1f dS/m indicates a saline soil; sensitive crops will lose yield."), s.ecDsM));
            } else if (s.ecDsM > 2) {
                notes.add(String.format(Locale.US, I18n.t("EC %.1f dS/m is elevated; watch salt-sensitive crops."), s.ecDsM));
            }
        }
        if (s.organicMatterPct != null && s.organicMatterPct < 2) {
            notes.add(String.format(Locale.US, I18n.t("Organic matter %.1f %% is low; residues, manure or cover crops can raise it."), s.organicMatterPct));
        }
        if (s.moisturePct != null && s.moisturePct < 10) {
            notes.add(String.format(Locale.US, I18n.t("Moisture %.0f %% is low for most crops; check irrigation."), s.moisturePct));
        }
        if (notes.isEmpty()) {
            notes.add("No values outside the general rule ranges.");
        }
        return notes;
    }
}
