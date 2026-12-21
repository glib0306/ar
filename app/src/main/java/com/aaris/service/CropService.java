package com.aaris.service;

import android.database.sqlite.SQLiteConstraintException;

import com.aaris.core.Perm;
import com.aaris.core.Result;
import com.aaris.core.Session;
import com.aaris.data.AppDatabase;
import com.aaris.data.entity.CropSpecies;
import com.aaris.data.entity.Disease;

import java.util.List;

/** Crop knowledge base and disease/pest reference records (M01, M02, M15). */
public final class CropService extends BaseService {

    public CropService(AppDatabase db, Session session, AuditService audit) {
        super(db, session, audit);
    }

    public List<CropSpecies> crops() {
        return db.crops().allCrops();
    }

    public CropSpecies crop(long id) {
        return db.crops().findCrop(id);
    }

    public Result<CropSpecies> saveCrop(CropSpecies crop) {
        Result<CropSpecies> denied = deny(crop.id == 0 ? Perm.RECORD_CREATE : Perm.RECORD_EDIT);
        if (denied != null) {
            return denied;
        }
        if (blank(crop.commonName)) {
            return Result.fail("Enter the common name.");
        }
        if (crop.soilPhMin != null && crop.soilPhMax != null && crop.soilPhMin > crop.soilPhMax) {
            return Result.fail("Minimum pH is above maximum pH.");
        }
        if (crop.tempMinC != null && crop.tempMaxC != null && crop.tempMinC > crop.tempMaxC) {
            return Result.fail("Minimum temperature is above maximum temperature.");
        }
        crop.commonName = crop.commonName.trim();
        try {
            if (crop.id == 0) {
                crop.id = db.crops().insertCrop(crop);
                audit.log("CREATE", "crop_species", crop.id, crop.commonName);
            } else {
                db.crops().updateCrop(crop);
                audit.log("UPDATE", "crop_species", crop.id, crop.commonName);
            }
        } catch (SQLiteConstraintException e) {
            return Result.fail("A crop with that name already exists.");
        }
        return Result.ok(crop);
    }

    public Result<Void> deleteCrop(CropSpecies crop) {
        Result<Void> denied = deny(Perm.RECORD_DELETE);
        if (denied != null) {
            return denied;
        }
        try {
            db.crops().deleteCrop(crop);
        } catch (SQLiteConstraintException e) {
            return Result.fail("This crop is used by crop plans. Delete those plans first.");
        }
        audit.log("DELETE", "crop_species", crop.id, crop.commonName);
        return Result.ok(null);
    }

    public List<Disease> diseases() {
        return db.crops().allDiseases();
    }

    public List<Disease> diseasesForCrop(long cropId) {
        return db.crops().diseasesForCrop(cropId);
    }

    public Result<Disease> saveDisease(Disease d) {
        Result<Disease> denied = deny(d.id == 0 ? Perm.RECORD_CREATE : Perm.RECORD_EDIT);
        if (denied != null) {
            return denied;
        }
        if (blank(d.name)) {
            return Result.fail("Enter a name.");
        }
        d.name = d.name.trim();
        if (d.id == 0) {
            d.id = db.crops().insertDisease(d);
            audit.log("CREATE", "diseases", d.id, d.name);
        } else {
            db.crops().updateDisease(d);
            audit.log("UPDATE", "diseases", d.id, d.name);
        }
        return Result.ok(d);
    }

    public Result<Void> deleteDisease(Disease d) {
        Result<Void> denied = deny(Perm.RECORD_DELETE);
        if (denied != null) {
            return denied;
        }
        db.crops().deleteDisease(d);
        audit.log("DELETE", "diseases", d.id, d.name);
        return Result.ok(null);
    }

    /**
     * Adds the crops and library entries of a knowledge package that are not already here (matched by
     * name, ignoring case). Existing records are never overwritten. Returns {crops added, entries added, skipped}.
     */
    public Result<int[]> importPackage(KnowledgePackage p) {
        Result<int[]> denied = deny(Perm.RECORD_CREATE);
        if (denied != null) {
            return denied;
        }
        int[] counts = new int[3];
        db.runInTransaction(() -> {
            java.util.Map<String, Long> cropIds = new java.util.HashMap<>();
            for (CropSpecies c : db.crops().allCrops()) {
                cropIds.put(c.commonName.toLowerCase(java.util.Locale.ROOT), c.id);
            }
            for (CropSpecies c : p.crops) {
                String key = c.commonName.trim().toLowerCase(java.util.Locale.ROOT);
                if (cropIds.containsKey(key)) {
                    counts[2]++;
                    continue;
                }
                c.commonName = c.commonName.trim();
                c.id = db.crops().insertCrop(c);
                cropIds.put(key, c.id);
                counts[0]++;
            }
            java.util.Set<String> have = new java.util.HashSet<>();
            for (Disease d : db.crops().allDiseases()) {
                have.add(d.name.toLowerCase(java.util.Locale.ROOT));
            }
            for (int i = 0; i < p.diseases.size(); i++) {
                Disease d = p.diseases.get(i);
                String key = d.name.trim().toLowerCase(java.util.Locale.ROOT);
                if (!have.add(key)) {
                    counts[2]++;
                    continue;
                }
                String crop = p.diseaseCrops.get(i);
                d.cropSpeciesId = crop == null ? null : cropIds.get(crop.toLowerCase(java.util.Locale.ROOT));
                d.name = d.name.trim();
                d.id = db.crops().insertDisease(d);
                counts[1]++;
            }
        });
        audit.log("IMPORT", "knowledge_package", null, (p.title == null ? "package" : p.title) + ": " + counts[0] + " crops, "
                + counts[1] + " entries");
        return Result.ok(counts);
    }

    /** The whole crop and disease library as a knowledge package (JSON text). */
    public String exportPackage(String title) {
        java.util.List<CropSpecies> crops = db.crops().allCrops();
        java.util.Map<Long, String> names = new java.util.HashMap<>();
        for (CropSpecies c : crops) {
            names.put(c.id, c.commonName);
        }
        return KnowledgePackage.write(title, crops, db.crops().allDiseases(), names);
    }
}
