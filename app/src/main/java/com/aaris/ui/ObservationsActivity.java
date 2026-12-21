package com.aaris.ui;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.widget.ImageView;
import android.widget.LinearLayout;

import androidx.appcompat.app.AlertDialog;

import com.aaris.core.Result;
import com.aaris.data.entity.CropSpecies;
import com.aaris.data.entity.Field;
import com.aaris.data.entity.PlantObservation;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Field observations, including those saved from the camera with AI predictions. */
public class ObservationsActivity extends RecordListActivity<PlantObservation> {
    /** Opens the add form at this position (from a long-press on the farm map). */
    public static final String EXTRA_LAT = "lat";
    public static final String EXTRA_LON = "lon";
    static final String[] CATEGORIES = {"CROP", "DISEASE", "PEST", "WEED", "MEASUREMENT", "AERIAL", "GENERAL"};
    static final String[] SEVERITY_LABELS = {"0 – none", "1 – low", "2 – moderate", "3 – high"};
    static final String[] SEVERITY_VALUES = {"0", "1", "2", "3"};

    private List<Field> fields = new ArrayList<>();
    private List<CropSpecies> crops = new ArrayList<>();
    private boolean addAtPositionPending;
    /** The field that contains the map position the form was opened at, if any. */
    private Long fieldAtPosition;

    @Override
    protected void onCreate(android.os.Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        addAtPositionPending = savedInstanceState == null && getIntent().hasExtra(EXTRA_LAT);
    }

    @Override
    protected void onLoaded(List<PlantObservation> items) {
        if (addAtPositionPending) {
            addAtPositionPending = false;
            if (canAdd()) {
                openForm(null);
            }
        }
    }

    @Override
    protected String screenTitle() {
        return "Observations";
    }

    @Override
    protected void prepare() {
        fields = s.fields.fields();
        crops = s.crops.crops();
        if (getIntent().hasExtra(EXTRA_LAT) && fieldAtPosition == null) {
            double lat = getIntent().getDoubleExtra(EXTRA_LAT, 0);
            double lon = getIntent().getDoubleExtra(EXTRA_LON, 0);
            for (Field fl : fields) {
                if (com.aaris.gis.GeoUtils.contains(s.fields.boundary(fl.id), lat, lon)) {
                    fieldAtPosition = fl.id;
                    break;
                }
            }
        }
    }

    @Override
    protected List<PlantObservation> load() {
        return s.observations.recent(1000);
    }

    @Override
    protected String title(PlantObservation o) {
        return (o.title != null ? o.title : I18n.t(o.category.toLowerCase(Locale.ROOT)))
                + (o.severity > 0 ? " · " + String.format(Locale.US, I18n.t("severity %d"), o.severity) : "");
    }

    @Override
    protected String subtitle(PlantObservation o) {
        StringBuilder sb = new StringBuilder(Ui.dateTime(o.createdAt)).append(" · ").append(o.category);
        if (o.latitude != null) {
            sb.append(String.format(Locale.US, " · %.5f, %.5f", o.latitude, o.longitude));
        }
        if (o.imagePath != null) {
            sb.append(" · ").append(I18n.t("photo"));
        }
        if (o.aiPredictionId != null) {
            sb.append(" · AI");
        }
        return sb.toString();
    }

    @Override
    protected void onItemClick(PlantObservation o) {
        LinearLayout box = Ui.column(this, 16);
        if (o.imagePath != null && new File(o.imagePath).isFile()) {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = 4;
            Bitmap bmp = BitmapFactory.decodeFile(o.imagePath, opts);
            if (bmp != null) {
                ImageView iv = new ImageView(this);
                iv.setAdjustViewBounds(true);
                iv.setImageBitmap(bmp);
                box.addView(iv);
            }
        }
        box.addView(Ui.body(this, subtitle(o) + (o.locationAccuracyM != null
                ? String.format(Locale.US, " (±%.0f m)", o.locationAccuracyM) : "")
                + "\n\n" + (o.notes == null ? "" : o.notes)));
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.addView(box);
        AlertDialog.Builder b = new AppDialog(this).setTitle(title(o)).setView(sv).setPositiveButton("Close", null);
        if (canEdit()) {
            b.setNeutralButton("Edit", (d, w) -> openForm(o));
        }
        b.show();
    }

    @Override
    protected Form buildForm(PlantObservation o) {
        Choices fc = Choices.of(fields, f -> f.name, f -> f.id, "No field");
        Choices cc = Choices.of(crops, c -> c.commonName, c -> c.id, "No crop");
        Form f = new Form(this)
                .choice("category", "Category", CATEGORIES)
                .text("title", "Title", true)
                .choice("severity", "Severity", SEVERITY_LABELS, SEVERITY_VALUES)
                .choice("field", "Field", fc.labels, fc.values)
                .choice("crop", "Crop", cc.labels, cc.values)
                .signedDecimal("lat", "Latitude (optional)", false)
                .signedDecimal("lon", "Longitude (optional)", false)
                .multiline("notes", "Notes");
        if (o == null && getIntent().hasExtra(EXTRA_LAT)) {
            f.set("lat", String.format(Locale.US, "%.6f", getIntent().getDoubleExtra(EXTRA_LAT, 0)))
                    .set("lon", String.format(Locale.US, "%.6f", getIntent().getDoubleExtra(EXTRA_LON, 0)));
            if (fieldAtPosition != null) {
                f.set("field", String.valueOf(fieldAtPosition));
            }
        }
        if (o != null && o.latitude != null && o.longitude != null) {
            f.set("lat", String.format(Locale.US, "%.6f", o.latitude)).set("lon", String.format(Locale.US, "%.6f", o.longitude));
        }
        if (o != null) {
            f.set("category", o.category).set("title", o.title).set("severity", String.valueOf(o.severity))
                    .set("field", o.fieldId == null ? "" : String.valueOf(o.fieldId))
                    .set("crop", o.cropSpeciesId == null ? "" : String.valueOf(o.cropSpeciesId))
                    .set("notes", o.notes);
        }
        return f;
    }

    @Override
    protected Result<?> save(Form f, PlantObservation existing) {
        PlantObservation o = existing == null ? new PlantObservation() : existing;
        o.category = f.str("category");
        o.title = f.str("title");
        o.severity = Integer.parseInt(f.str("severity"));
        o.fieldId = Choices.id(f.str("field"));
        o.cropSpeciesId = Choices.id(f.str("crop"));
        o.notes = f.str("notes");
        Double lat = f.dbl("lat");
        Double lon = f.dbl("lon");
        if ((lat == null) != (lon == null) || (lat != null && !com.aaris.gis.GeoUtils.isValidLatLon(lat, lon))) {
            return Result.fail("Enter both latitude and longitude, within valid ranges, or leave both empty.");
        }
        // A GPS accuracy only belongs to the position it was measured with.
        boolean moved = lat == null || o.latitude == null
                || Math.abs(lat - o.latitude) > 5e-7 || Math.abs(lon - o.longitude) > 5e-7;
        if (moved) {
            o.locationAccuracyM = null;
        }
        o.latitude = lat;
        o.longitude = lon;
        return s.observations.save(o);
    }

    @Override
    protected Result<?> delete(PlantObservation o) {
        return s.observations.delete(o);
    }
}
