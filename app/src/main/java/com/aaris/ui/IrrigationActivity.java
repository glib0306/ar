package com.aaris.ui;

import com.aaris.core.Result;
import com.aaris.data.entity.Field;
import com.aaris.data.entity.IrrigationProject;
import com.aaris.service.IrrigationService;

import java.util.ArrayList;
import java.util.List;

/** Irrigation projects with water requirement and run-time estimates (M09). */
public class IrrigationActivity extends RecordListActivity<IrrigationProject> {
    private static final String[] METHODS = {"DRIP", "SPRINKLER", "MICRO_SPRAY", "FURROW", "CENTER_PIVOT"};
    private static final String[] SOURCES = {"Well / borehole", "River / stream", "Pond / reservoir", "Municipal", "Rainwater tank", "Other"};
    private List<Field> fields = new ArrayList<>();

    @Override
    protected String moduleCode() {
        return "M09";
    }

    @Override
    protected String screenTitle() {
        return "Irrigation projects";
    }

    @Override
    protected void prepare() {
        fields = s.fields.fields();
    }

    @Override
    protected List<IrrigationProject> load() {
        return s.irrigation.projects();
    }

    @Override
    protected void onLoaded(List<IrrigationProject> items) {
        header.setVisibility(android.view.View.VISIBLE);
        header.setText("Daily volume = area × crop water need ÷ efficiency. Run time = volume ÷ system flow. "
                + "Estimates only; use local crop coefficients (ETc) for the water need.");
    }

    @Override
    protected String title(IrrigationProject p) {
        return p.name + " · " + (p.method == null ? "" : p.method.replace('_', ' ').toLowerCase(java.util.Locale.ROOT));
    }

    @Override
    protected String subtitle(IrrigationProject p) {
        return IrrigationService.summary(p) + (p.schedule != null ? "\n" + I18n.label("Schedule:") + p.schedule : "");
    }

    @Override
    protected Form buildForm(IrrigationProject p) {
        Choices fc = Choices.of(fields, f -> f.name, f -> f.id, "No field (enter area)");
        Form f = new Form(this)
                .text("name", "Project / zone name", true)
                .choice("field", "Field (fills the area)", fc.labels, fc.values)
                .decimal("area", "Irrigated area (m²)", false)
                .choice("method", "Method", METHODS)
                .choice("source", "Water source", SOURCES)
                .decimal("need", "Crop water need (mm/day)", true)
                .decimal("eff", "Application efficiency (0.5–1.0)", true)
                .integer("emitters", "Number of emitters / sprinklers", false)
                .decimal("flow", "Flow per emitter (L/h)", false)
                .text("schedule", "Schedule (e.g. daily 06:00)", false)
                .multiline("notes", "Pipes, pumps, valves, notes");
        f.onChoice("field", id -> {
            for (Field fl : fields) {
                if (String.valueOf(fl.id).equals(id)) {
                    f.set("area", Math.round(fl.areaM2 * 10) / 10.0);
                }
            }
        });
        if (p != null) {
            f.set("name", p.name).set("field", p.fieldId == null ? "" : String.valueOf(p.fieldId)).set("area", p.areaM2)
                    .set("method", p.method).set("source", p.waterSource).set("need", p.dailyNeedMm).set("eff", p.efficiency)
                    .set("emitters", p.emitterCount).set("flow", p.emitterFlowLph).set("schedule", p.schedule).set("notes", p.notes);
        } else {
            f.set("eff", 0.9).set("need", 5.0);
        }
        return f;
    }

    @Override
    protected Result<?> save(Form f, IrrigationProject existing) {
        IrrigationProject p = existing == null ? new IrrigationProject() : existing;
        p.name = f.str("name");
        p.fieldId = Choices.id(f.str("field"));
        Double area = f.dbl("area");
        if (area == null && p.fieldId != null) {
            for (Field fl : fields) {
                if (fl.id == p.fieldId) {
                    area = fl.areaM2;
                }
            }
        }
        p.areaM2 = area == null ? 0 : area;
        p.method = f.str("method");
        p.waterSource = f.str("source");
        p.dailyNeedMm = f.dbl("need", 0);
        p.efficiency = f.dbl("eff", 0.9);
        Integer em = f.integer("emitters");
        p.emitterCount = em == null ? 0 : em;
        p.emitterFlowLph = f.dbl("flow", 0);
        p.schedule = f.str("schedule");
        p.notes = f.str("notes");
        return s.irrigation.save(p);
    }

    @Override
    protected Result<?> delete(IrrigationProject p) {
        return s.irrigation.delete(p);
    }
}
