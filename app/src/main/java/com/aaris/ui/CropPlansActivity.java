package com.aaris.ui;

import android.content.Intent;

import com.aaris.core.Result;
import com.aaris.data.dao.CropPlanRow;
import com.aaris.gis.GeoUtils;

import java.util.List;
import java.util.Locale;

public class CropPlansActivity extends RecordListActivity<CropPlanRow> {
    @Override
    protected String moduleCode() {
        return "M03";
    }

    @Override
    protected String screenTitle() {
        return "Crop planning";
    }

    @Override
    protected List<CropPlanRow> load() {
        return s.planning.plans();
    }

    @Override
    protected String title(CropPlanRow r) {
        return String.format(I18n.t("%s in %s"), r.cropName, r.fieldName) + (r.plan.season != null ? " · " + r.plan.season : "");
    }

    @Override
    protected String subtitle(CropPlanRow r) {
        return String.format(Locale.US, I18n.t("%,d plants on %s · rows %.0f cm × plants %.0f cm · ~%d rows%s"),
                r.plan.plantCount, GeoUtils.formatArea(r.plan.plantedAreaM2), r.plan.rowSpacingCm, r.plan.plantSpacingCm,
                r.plan.rowCount, r.plan.plannedDate != null ? I18n.t(" · planned ") + r.plan.plannedDate : "");
    }

    @Override
    protected void onAdd() {
        startActivity(new Intent(this, CropPlannerActivity.class));
    }

    @Override
    protected void onItemClick(CropPlanRow r) {
        String key = "plan:" + r.plan.id;
        new AppDialog(this).setTitle(title(r))
                .setMessage(subtitle(r) + (r.plan.notes != null ? "\n\n" + r.plan.notes : ""))
                .setPositiveButton("Planting layout (3D)", (d, w) -> startActivity(SceneActivity.viewer(this, key)))
                .setNeutralButton("Place in AR",
                        (d, w) -> startActivity(SceneActivity.layout(this, 0).putExtra("add", key)))
                .setNegativeButton("Close", null)
                .show();
    }

    @Override
    protected Result<?> delete(CropPlanRow r) {
        return s.planning.delete(r.plan.id);
    }
}
