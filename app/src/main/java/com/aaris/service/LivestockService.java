package com.aaris.service;

import android.database.sqlite.SQLiteConstraintException;

import com.aaris.ui.I18n;
import com.aaris.core.Perm;
import com.aaris.core.Result;
import com.aaris.core.Session;
import com.aaris.data.AppDatabase;
import com.aaris.data.entity.AnimalEvent;
import com.aaris.data.entity.Farm;
import com.aaris.data.entity.LivestockAnimal;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Livestock register with pedigree, health, vaccination, breeding and production events (M06).
 * Identity comes from tag, QR or RFID records only, never from image classification.
 */
public final class LivestockService extends BaseService {
    static final Pattern DATE = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");

    public LivestockService(AppDatabase db, Session session, AuditService audit) {
        super(db, session, audit);
    }

    private Farm farm() {
        return db.farms().firstFarm();
    }

    public List<LivestockAnimal> animals() {
        Farm f = farm();
        return f == null ? new ArrayList<>() : db.livestock().animalsForFarm(f.id);
    }

    public LivestockAnimal animal(long id) {
        return db.livestock().findAnimal(id);
    }

    public LivestockAnimal findByRfid(String rfid) {
        return blank(rfid) ? null : db.livestock().findByRfid(rfid.trim().toUpperCase(java.util.Locale.ROOT));
    }

    /**
     * The animal a scanned QR code names: an AARIS label ("AARIS:ANIMAL:tag") or a plain code
     * holding the tag number or RFID number. Null when no animal matches.
     */
    public LivestockAnimal findByCode(com.aaris.core.QrCodes.Parsed code) {
        Farm f = farm();
        if (code == null || f == null || (code.kind != null && !com.aaris.core.QrCodes.ANIMAL.equals(code.kind))) {
            return null;
        }
        LivestockAnimal a = db.livestock().findByTag(f.id, code.id);
        return a != null ? a : findByRfid(code.id);
    }

    public Result<LivestockAnimal> saveAnimal(LivestockAnimal a) {
        Result<LivestockAnimal> denied = deny(a.id == 0 ? Perm.RECORD_CREATE : Perm.RECORD_EDIT);
        if (denied != null) {
            return denied;
        }
        Farm f = farm();
        if (f == null) {
            return Result.fail("No farm exists yet.");
        }
        if (blank(a.tagNumber)) {
            return Result.fail("Enter the animal's tag / ID number.");
        }
        if (!blank(a.birthDate) && !DATE.matcher(a.birthDate.trim()).matches()) {
            return Result.fail("Birth date must be YYYY-MM-DD.");
        }
        a.tagNumber = a.tagNumber.trim();
        if (a.tagNumber.equalsIgnoreCase(trimOrNull(a.sireTag) == null ? "" : a.sireTag.trim())
                || a.tagNumber.equalsIgnoreCase(trimOrNull(a.damTag) == null ? "" : a.damTag.trim())) {
            return Result.fail("An animal cannot be its own parent.");
        }
        a.rfidTag = blank(a.rfidTag) ? null : a.rfidTag.trim().toUpperCase(java.util.Locale.ROOT);
        a.farmId = f.id;
        long now = System.currentTimeMillis();
        a.updatedAt = now;
        try {
            if (a.id == 0) {
                a.createdAt = now;
                a.id = db.livestock().insertAnimal(a);
                audit.log("CREATE", "livestock_animals", a.id, a.tagNumber);
            } else {
                db.livestock().updateAnimal(a);
                audit.log("UPDATE", "livestock_animals", a.id, a.tagNumber);
            }
        } catch (SQLiteConstraintException e) {
            return Result.fail(String.format(Locale.US, I18n.t("Another animal already uses tag %s."), a.tagNumber));
        }
        return Result.ok(a);
    }

    public Result<Void> deleteAnimal(LivestockAnimal a) {
        Result<Void> denied = deny(Perm.RECORD_DELETE);
        if (denied != null) {
            return denied;
        }
        db.livestock().deleteAnimal(a);
        audit.log("DELETE", "livestock_animals", a.id, a.tagNumber);
        return Result.ok(null);
    }

    public List<AnimalEvent> events(long animalId) {
        return db.livestock().eventsForAnimal(animalId);
    }

    public Result<AnimalEvent> saveEvent(AnimalEvent e) {
        Result<AnimalEvent> denied = deny(e.id == 0 ? Perm.RECORD_CREATE : Perm.RECORD_EDIT);
        if (denied != null) {
            return denied;
        }
        if (blank(e.eventDate) || !DATE.matcher(e.eventDate.trim()).matches()) {
            return Result.fail("Event date must be YYYY-MM-DD.");
        }
        e.eventDate = e.eventDate.trim();
        if (e.id == 0) {
            e.createdAt = System.currentTimeMillis();
            e.id = db.livestock().insertEvent(e);
            audit.log("CREATE", "animal_health_events", e.id, e.eventType);
        } else {
            db.livestock().updateEvent(e);
            audit.log("UPDATE", "animal_health_events", e.id, e.eventType);
        }
        return Result.ok(e);
    }

    public Result<Void> deleteEvent(AnimalEvent e) {
        Result<Void> denied = deny(Perm.RECORD_DELETE);
        if (denied != null) {
            return denied;
        }
        db.livestock().deleteEvent(e);
        audit.log("DELETE", "animal_health_events", e.id, e.eventType);
        return Result.ok(null);
    }
}
