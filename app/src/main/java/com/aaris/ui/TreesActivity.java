package com.aaris.ui;

import com.aaris.agro.ModuleCalc;
import com.aaris.core.Result;
import com.aaris.data.entity.Field;
import com.aaris.data.entity.TreeRecord;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Tree inventory: tagged trees with diameter, height, health and basal area (M12). */
public class TreesActivity extends RecordListActivity<TreeRecord> {
    private static final String[] HEALTH = {"HEALTHY", "STRESSED", "DISEASED", "DEAD"};
    private List<Field> fields = new ArrayList<>();
    private final Map<Long, String> fieldNames = new HashMap<>();
    private LocationTracker tracker;

    @Override
    protected String moduleCode() {
        return "M12";
    }

    @Override
    protected String screenTitle() {
        return "Tree inventory";
    }

    @Override
    protected void prepare() {
        fields = s.fields.fields();
        for (Field f : fields) {
            fieldNames.put(f.id, f.name);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (tracker == null) {
            tracker = new LocationTracker(this);
        }
        if (tracker.hasPermission()) {
            tracker.start(null);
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
    protected List<TreeRecord> load() {
        return s.ops.trees();
    }

    @Override
    protected void onLoaded(List<TreeRecord> items) {
        int live = 0;
        double basal = 0;
        Map<String, Integer> species = new HashMap<>();
        for (TreeRecord t : items) {
            if ("DEAD".equals(t.health)) {
                continue;
            }
            live++;
            if (t.dbhCm != null) {
                basal += ModuleCalc.basalAreaM2(t.dbhCm);
            }
            String sp = t.species == null ? "unknown" : t.species;
            species.put(sp, species.getOrDefault(sp, 0) + 1);
        }
        header.setVisibility(android.view.View.VISIBLE);
        header.setText(items.isEmpty() ? I18n.t("Measure diameter at breast height (1.3 m above ground). New trees get the phone's GPS position.")
                : String.format(Locale.US, I18n.t("%d living trees · %d species · basal area %.2f m²"), live, species.size(), basal));
    }

    @Override
    protected String title(TreeRecord t) {
        return t.tagCode + (t.species == null ? "" : " · " + t.species) + ("HEALTHY".equals(t.health) ? "" : " · " + I18n.t(t.health.toLowerCase(Locale.ROOT)));
    }

    @Override
    protected String subtitle(TreeRecord t) {
        StringBuilder sb = new StringBuilder();
        if (t.dbhCm != null) {
            sb.append(String.format(Locale.US, I18n.t("DBH %s cm · basal %.3f m²"), Ui.num(t.dbhCm), ModuleCalc.basalAreaM2(t.dbhCm)));
        }
        if (t.heightM != null) {
            sb.append(sb.length() > 0 ? " · " : "").append(String.format(Locale.US, I18n.t("height %s m"), Ui.num(t.heightM)));
        }
        if (t.plantedDate != null) {
            sb.append(" · ").append(String.format(Locale.US, I18n.t("planted %s"), t.plantedDate));
        }
        if (t.fieldId != null) {
            sb.append(" · ").append(fieldNames.getOrDefault(t.fieldId, I18n.t("field")));
        }
        return sb.toString();
    }

    @Override
    protected Form buildForm(TreeRecord t) {
        Choices fc = Choices.of(fields, f -> f.name, f -> f.id, "No field");
        Form f = new Form(this)
                .text("tag", "Tag / number", true)
                .text("species", "Species (e.g. Tectona grandis)", false)
                .choice("field", "Field / stand", fc.labels, fc.values)
                .date("planted", "Planting date", false)
                .decimal("dbh", "Diameter at breast height (cm)", false)
                .decimal("height", "Height (m)", false)
                .choice("health", "Health", HEALTH)
                .signedDecimal("lat", "Latitude", false)
                .signedDecimal("lon", "Longitude", false)
                .multiline("notes", "Notes");
        if (t != null) {
            f.set("tag", t.tagCode).set("species", t.species).set("field", t.fieldId == null ? "" : String.valueOf(t.fieldId))
                    .set("planted", t.plantedDate).set("dbh", t.dbhCm).set("height", t.heightM).set("health", t.health)
                    .set("lat", t.latitude).set("lon", t.longitude).set("notes", t.notes);
        } else if (tracker != null && tracker.last() != null) {
            f.set("lat", tracker.last().getLatitude()).set("lon", tracker.last().getLongitude());
        }
        return f;
    }

    @Override
    protected Result<?> save(Form f, TreeRecord existing) {
        TreeRecord t = existing == null ? new TreeRecord() : existing;
        t.tagCode = f.str("tag");
        t.species = f.str("species");
        t.fieldId = Choices.id(f.str("field"));
        t.plantedDate = f.str("planted");
        t.dbhCm = f.dbl("dbh");
        t.heightM = f.dbl("height");
        t.health = f.str("health");
        t.latitude = f.dbl("lat");
        t.longitude = f.dbl("lon");
        t.notes = f.str("notes");
        return s.ops.save(t);
    }

    @Override
    protected Result<?> delete(TreeRecord t) {
        return s.ops.delete(t);
    }
}
