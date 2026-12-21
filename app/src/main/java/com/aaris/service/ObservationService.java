package com.aaris.service;

import com.aaris.core.Perm;
import com.aaris.ui.I18n;
import com.aaris.core.Result;
import com.aaris.core.Session;
import com.aaris.data.AppDatabase;
import com.aaris.data.entity.PlantObservation;

import java.io.File;
import java.util.List;

/** Geotagged field observations, with or without an AI prediction (M01, M02, FR-002). */
public final class ObservationService extends BaseService {

    public ObservationService(AppDatabase db, Session session, AuditService audit) {
        super(db, session, audit);
    }

    public List<PlantObservation> recent(int limit) {
        return db.crops().recentObservations(limit);
    }

    public Result<PlantObservation> save(PlantObservation o) {
        Result<PlantObservation> denied = deny(o.id == 0 ? Perm.RECORD_CREATE : Perm.RECORD_EDIT);
        if (denied != null) {
            return denied;
        }
        if (o.severity < 0 || o.severity > 3) {
            return Result.fail("Severity must be 0-3.");
        }
        if (o.id == 0) {
            o.userId = session.userId();
            o.createdAt = System.currentTimeMillis();
            o.id = db.crops().insertObservation(o);
            audit.log("CREATE", "plant_observations", o.id, o.category);
        } else {
            db.crops().updateObservation(o);
            audit.log("UPDATE", "plant_observations", o.id, o.category);
        }
        return Result.ok(o);
    }

    /** Category of observations made from imported drone (aerial) photos. */
    public static final String AERIAL = "AERIAL";
    /** Why a photo without a position is skipped; the screen translates it. */
    public static final String NO_GPS = "No GPS position in the photo.";
    private static final long MAX_PHOTO_BYTES = 60L * 1024 * 1024;

    /**
     * Imports one drone photograph (M14) as an aerial observation at the position in its EXIF GPS
     * tags. The photo is copied into the app's image folder (so it is in backups). Photos without
     * a GPS position are refused, since they cannot be placed on the map.
     */
    public Result<PlantObservation> importDronePhoto(java.io.InputStream in, String name, java.io.File imagesDir) {
        Result<PlantObservation> denied = deny(Perm.RECORD_CREATE);
        if (denied != null) {
            return denied;
        }
        //noinspection ResultOfMethodCallIgnored
        imagesDir.mkdirs();
        java.io.File f = new java.io.File(imagesDir, "aerial_" + java.util.UUID.randomUUID() + ".jpg");
        try {
            long total = 0;
            try (java.io.OutputStream out = new java.io.FileOutputStream(f)) {
                byte[] buf = new byte[64 * 1024];
                for (int n; (n = in.read(buf)) > 0; ) {
                    total += n;
                    if (total > MAX_PHOTO_BYTES) {
                        throw new java.io.IOException(I18n.t("larger than 60 MB"));
                    }
                    out.write(buf, 0, n);
                }
            }
            android.media.ExifInterface exif = new android.media.ExifInterface(f.getAbsolutePath());
            float[] ll = new float[2];
            if (!exif.getLatLong(ll) || !com.aaris.gis.GeoUtils.isValidLatLon(ll[0], ll[1]) || (ll[0] == 0 && ll[1] == 0)) {
                //noinspection ResultOfMethodCallIgnored
                f.delete();
                return Result.fail(name + ": " + NO_GPS);
            }
            PlantObservation o = new PlantObservation();
            o.category = AERIAL;
            o.title = String.format(java.util.Locale.US, I18n.t("Drone photo · %s"), name);
            o.imagePath = f.getAbsolutePath();
            o.latitude = (double) ll[0];
            o.longitude = (double) ll[1];
            StringBuilder notes = new StringBuilder(I18n.t("Imported drone photograph."));
            double alt = exif.getAltitude(Double.NaN);
            if (!Double.isNaN(alt)) {
                notes.append(' ').append(String.format(java.util.Locale.US, I18n.t("GPS altitude %.0f m."), alt));
            }
            String taken = exif.getAttribute(android.media.ExifInterface.TAG_DATETIME_ORIGINAL);
            if (taken != null) {
                notes.append(' ').append(String.format(java.util.Locale.US, I18n.t("Taken %s."),
                        taken.replaceFirst("^(\\d{4}):(\\d{2}):(\\d{2})", "$1-$2-$3")));
            }
            String model = exif.getAttribute(android.media.ExifInterface.TAG_MODEL);
            if (model != null && !model.trim().isEmpty()) {
                notes.append(' ').append(String.format(java.util.Locale.US, I18n.t("Camera %s."), model.trim()));
            }
            o.notes = notes.toString();
            return save(o);
        } catch (java.io.IOException e) {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
            return Result.fail(name + ": " + String.format(java.util.Locale.US, I18n.t("could not be read (%s)."), e.getMessage()));
        }
    }

    public Result<Void> delete(PlantObservation o) {
        Result<Void> denied = deny(Perm.RECORD_DELETE);
        if (denied != null) {
            return denied;
        }
        db.crops().deleteObservation(o);
        if (o.imagePath != null) {
            //noinspection ResultOfMethodCallIgnored
            new File(o.imagePath).delete();
        }
        audit.log("DELETE", "plant_observations", o.id, o.category);
        return Result.ok(null);
    }
}
