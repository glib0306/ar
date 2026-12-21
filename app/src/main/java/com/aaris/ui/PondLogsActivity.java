package com.aaris.ui;

import com.aaris.agro.ModuleCalc;
import com.aaris.core.Result;
import com.aaris.data.entity.PondLog;

import java.util.List;
import java.util.Locale;

/** Water readings, feeding, weight samples, mortality and harvests of one pond. */
public class PondLogsActivity extends RecordListActivity<PondLog> {
    public static final String EXTRA_ID = "pond_id";
    public static final String EXTRA_TITLE = "title";
    private static final String[] TYPES = {"WATER", "FEED", "SAMPLE", "MORTALITY", "HARVEST"};
    private static final String[] LABELS = {"Water reading", "Feeding (kg)", "Weight sample (average g)",
            "Mortality (fish)", "Harvest (fish)"};

    private long pondId() {
        return getIntent().getLongExtra(EXTRA_ID, -1);
    }

    @Override
    protected String screenTitle() {
        return String.format(Locale.US, I18n.t("Pond %s"), getIntent().getStringExtra(EXTRA_TITLE));
    }

    @Override
    protected List<PondLog> load() {
        return s.ops.pondLogs(pondId());
    }

    @Override
    protected String title(PondLog l) {
        boolean warn = "WATER".equals(l.logType) && !ModuleCalc.waterFlags(l.tempC, l.ph, l.doMgL, l.ammoniaMgL).isEmpty();
        return (warn ? "⚠ " : "") + l.logDate + " · " + I18n.t(l.logType.toLowerCase(Locale.ROOT));
    }

    @Override
    protected String subtitle(PondLog l) {
        String text;
        switch (l.logType) {
            case "WATER":
                text = String.format(Locale.US, I18n.t("temp %s °C · pH %s · DO %s mg/L · NH₃ %s mg/L"), Ui.num(l.tempC), Ui.num(l.ph),
                        Ui.num(l.doMgL), Ui.num(l.ammoniaMgL));
                break;
            case "FEED":
                text = String.format(Locale.US, I18n.t("%s kg feed"), Ui.num(l.quantity));
                break;
            case "SAMPLE":
                text = String.format(Locale.US, I18n.t("average %s g"), Ui.num(l.avgWeightG));
                break;
            default:
                text = String.format(Locale.US, I18n.t("%s fish"), Ui.num(l.quantity)) + (l.avgWeightG == null ? ""
                        : " · " + String.format(Locale.US, I18n.t("average %s g"), Ui.num(l.avgWeightG)));
        }
        return text + (l.notes == null ? "" : " · " + l.notes);
    }

    @Override
    protected Form buildForm(PondLog l) {
        Form f = new Form(this)
                .choice("type", "Record", LABELS, TYPES)
                .date("date", "Date", true)
                .note("Water reading")
                .decimal("temp", "Temperature (°C)", false)
                .decimal("ph", "pH", false)
                .decimal("do", "Dissolved oxygen (mg/L)", false)
                .decimal("nh3", "Total ammonia (mg/L)", false)
                .note("Feeding, mortality, harvest or sample")
                .decimal("qty", "Quantity (kg feed or number of fish)", false)
                .decimal("weight", "Average weight (g)", false)
                .multiline("notes", "Notes");
        if (l != null) {
            f.set("type", l.logType).set("date", l.logDate).set("temp", l.tempC).set("ph", l.ph).set("do", l.doMgL)
                    .set("nh3", l.ammoniaMgL).set("qty", l.quantity).set("weight", l.avgWeightG).set("notes", l.notes);
        } else {
            f.set("date", Ui.today());
        }
        return f;
    }

    @Override
    protected Result<?> save(Form f, PondLog existing) {
        PondLog l = existing == null ? new PondLog() : existing;
        l.pondId = pondId();
        l.logType = f.str("type");
        l.logDate = f.str("date");
        l.tempC = f.dbl("temp");
        l.ph = f.dbl("ph");
        l.doMgL = f.dbl("do");
        l.ammoniaMgL = f.dbl("nh3");
        l.quantity = f.dbl("qty");
        l.avgWeightG = f.dbl("weight");
        l.notes = f.str("notes");
        return s.ops.save(l);
    }

    @Override
    protected Result<?> delete(PondLog l) {
        return s.ops.delete(l);
    }
}
