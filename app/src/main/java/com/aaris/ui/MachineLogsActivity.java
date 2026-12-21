package com.aaris.ui;

import com.aaris.core.Result;
import com.aaris.data.entity.MachineLog;

import java.util.List;
import java.util.Locale;

/** Service, repair, fuel and use records of one machine. */
public class MachineLogsActivity extends RecordListActivity<MachineLog> {
    public static final String EXTRA_ID = "machine_id";
    public static final String EXTRA_TITLE = "title";
    private static final String[] TYPES = {"SERVICE", "REPAIR", "FUEL", "USE"};
    private static final String[] LABELS = {"Service", "Repair", "Fuel", "Use / work done"};

    private long machineId() {
        return getIntent().getLongExtra(EXTRA_ID, -1);
    }

    @Override
    protected String screenTitle() {
        return getIntent().getStringExtra(EXTRA_TITLE);
    }

    @Override
    protected List<MachineLog> load() {
        return s.ops.machineLogs(machineId());
    }

    @Override
    protected void onLoaded(List<MachineLog> items) {
        double litres = 0;
        double cost = 0;
        for (MachineLog l : items) {
            litres += l.litres == null ? 0 : l.litres;
            cost += l.cost == null ? 0 : l.cost;
        }
        header.setVisibility(android.view.View.VISIBLE);
        header.setText(String.format(Locale.US, I18n.t("Fuel recorded: %,.0f L · costs recorded: %,.2f. A service record with "
                + "an hour reading resets the service countdown."), litres, cost));
    }

    @Override
    protected String title(MachineLog l) {
        return l.logDate + " · " + I18n.t(l.logType.toLowerCase(Locale.ROOT));
    }

    @Override
    protected String subtitle(MachineLog l) {
        StringBuilder sb = new StringBuilder();
        if (l.meterHours != null) {
            sb.append(Ui.num(l.meterHours)).append(" h");
        }
        if (l.litres != null) {
            sb.append(sb.length() > 0 ? " · " : "").append(Ui.num(l.litres)).append(" L");
        }
        if (l.cost != null) {
            sb.append(sb.length() > 0 ? " · " : "").append(String.format(Locale.US, I18n.t("cost %s"), Ui.num(l.cost)));
        }
        if (l.notes != null) {
            sb.append(sb.length() > 0 ? " · " : "").append(l.notes);
        }
        return sb.toString();
    }

    @Override
    protected Form buildForm(MachineLog l) {
        Form f = new Form(this)
                .choice("type", "Record", LABELS, TYPES)
                .date("date", "Date", true)
                .decimal("hours", "Hour meter (h)", false)
                .decimal("litres", "Fuel (L)", false)
                .decimal("cost", "Cost", false)
                .multiline("notes", "Work done, parts, field");
        if (l != null) {
            f.set("type", l.logType).set("date", l.logDate).set("hours", l.meterHours).set("litres", l.litres)
                    .set("cost", l.cost).set("notes", l.notes);
        } else {
            f.set("date", Ui.today());
        }
        return f;
    }

    @Override
    protected Result<?> save(Form f, MachineLog existing) {
        MachineLog l = existing == null ? new MachineLog() : existing;
        l.machineId = machineId();
        l.logType = f.str("type");
        l.logDate = f.str("date");
        l.meterHours = f.dbl("hours");
        l.litres = f.dbl("litres");
        l.cost = f.dbl("cost");
        l.notes = f.str("notes");
        return s.ops.save(l);
    }

    @Override
    protected Result<?> delete(MachineLog l) {
        return s.ops.delete(l);
    }
}
