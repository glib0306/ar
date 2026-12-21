package com.aaris.ui;

import android.content.Intent;

import androidx.appcompat.app.AlertDialog;

import com.aaris.agro.ModuleCalc;
import com.aaris.core.Result;
import com.aaris.data.entity.Machine;

import java.util.List;
import java.util.Locale;

/** Machinery register with hour meter and service-due tracking (M13). */
public class MachinesActivity extends RecordListActivity<Machine> {
    private static final String[] TYPES = {"Tractor", "Tiller", "Planter", "Sprayer", "Harvester", "Pump", "Generator",
            "Drone", "Trailer", "Other"};
    private static final String[] FUELS = {"", "Diesel", "Petrol", "Electric", "LPG", "Other"};
    private static final String[] STATUSES = {"ACTIVE", "IN_REPAIR", "RETIRED"};

    @Override
    protected String moduleCode() {
        return "M13";
    }

    @Override
    protected String screenTitle() {
        return "Machinery";
    }

    @Override
    protected List<Machine> load() {
        return s.ops.machines();
    }

    /** Hours to next service, or null when no interval or last service is known. */
    static Double due(Machine m) {
        if (m.serviceIntervalHours == null) {
            return null;
        }
        double last = m.lastServiceHours == null ? 0 : m.lastServiceHours;
        return ModuleCalc.hoursToService(m.meterHours, last, m.serviceIntervalHours);
    }

    @Override
    protected void onLoaded(List<Machine> items) {
        int overdue = 0;
        int soon = 0;
        for (Machine m : items) {
            Double d = due(m);
            if (d != null && "ACTIVE".equals(m.status)) {
                if (d < 0) {
                    overdue++;
                } else if (d <= 25) {
                    soon++;
                }
            }
        }
        header.setVisibility(android.view.View.VISIBLE);
        header.setText(items.isEmpty() ? I18n.t("Add machines with their service interval; service and use records move the hour meter.")
                : String.format(Locale.US, I18n.t("%d machines · %d service overdue · %d due within 25 h"), items.size(), overdue, soon));
    }

    @Override
    protected String title(Machine m) {
        Double d = due(m);
        String flag = d != null && d < 0 && "ACTIVE".equals(m.status) ? "⚠ " : "";
        return flag + m.name + " · " + I18n.t(m.machineType) + ("ACTIVE".equals(m.status) ? "" : " · " + I18n.t(m.status.toLowerCase(Locale.ROOT).replace('_', ' ')));
    }

    @Override
    protected String subtitle(Machine m) {
        Double d = due(m);
        String service = d == null ? I18n.t("no service interval") : d < 0
                ? String.format(Locale.US, I18n.t("service overdue by %.0f h"), -d)
                : String.format(Locale.US, I18n.t("next service in %.0f h"), d);
        return String.format(Locale.US, "%s h · ", Ui.num(m.meterHours)) + service
                + (m.makeModel == null ? "" : " · " + m.makeModel);
    }

    @Override
    protected void onItemClick(Machine m) {
        String text = subtitle(m) + "\n\n"
                + I18n.label("Year:") + (m.year == null ? "–" : m.year) + "\n" + I18n.label("Fuel:") + (m.fuelType == null ? "–" : I18n.t(m.fuelType))
                + "\n" + I18n.label("Service interval:") + (m.serviceIntervalHours == null ? "–" : Ui.num(m.serviceIntervalHours) + " h")
                + "\n" + I18n.label("Last service at:") + (m.lastServiceHours == null ? "–" : Ui.num(m.lastServiceHours) + " h")
                + (m.notes == null ? "" : "\n\n" + m.notes);
        AlertDialog.Builder b = new AppDialog(this).setTitle(m.name).setMessage(text)
                .setPositiveButton("Service and fuel log", (d, w) -> startActivity(new Intent(this, MachineLogsActivity.class)
                        .putExtra(MachineLogsActivity.EXTRA_ID, m.id).putExtra(MachineLogsActivity.EXTRA_TITLE, m.name)))
                .setNegativeButton("Close", null);
        if (canEdit()) {
            b.setNeutralButton("Edit", (d, w) -> openForm(m));
        }
        b.show();
    }

    @Override
    protected Form buildForm(Machine m) {
        Form f = new Form(this)
                .text("name", "Name", true)
                .choice("type", "Type", TYPES)
                .text("model", "Make and model", false)
                .integer("year", "Year", false)
                .choice("fuel", "Fuel", FUELS)
                .decimal("hours", "Hour meter (h)", true)
                .decimal("interval", "Service interval (h)", false)
                .decimal("last", "Last service at (h)", false)
                .choice("status", "Status", STATUSES)
                .multiline("notes", "Notes (implements, serial number)");
        if (m != null) {
            f.set("name", m.name).set("type", m.machineType).set("model", m.makeModel).set("year", m.year)
                    .set("fuel", m.fuelType == null ? "" : m.fuelType).set("hours", m.meterHours)
                    .set("interval", m.serviceIntervalHours).set("last", m.lastServiceHours).set("status", m.status)
                    .set("notes", m.notes);
        } else {
            f.set("hours", 0);
        }
        return f;
    }

    @Override
    protected Result<?> save(Form f, Machine existing) {
        Machine m = existing == null ? new Machine() : existing;
        m.name = f.str("name");
        m.machineType = f.str("type");
        m.makeModel = f.str("model");
        m.year = f.integer("year");
        String fuel = f.str("fuel");
        m.fuelType = fuel == null || fuel.isEmpty() ? null : fuel;
        m.meterHours = f.dbl("hours", 0);
        m.serviceIntervalHours = f.dbl("interval");
        m.lastServiceHours = f.dbl("last");
        m.status = f.str("status");
        m.notes = f.str("notes");
        return s.ops.save(m);
    }

    @Override
    protected Result<?> delete(Machine m) {
        return s.ops.delete(m);
    }
}
