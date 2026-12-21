package com.aaris.ui;

import androidx.appcompat.app.AlertDialog;

import com.aaris.agro.ModuleCalc;
import com.aaris.core.Result;
import com.aaris.data.entity.DroneMission;
import com.aaris.data.entity.Field;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Drone mission planning over mapped fields: path length, flight time, spray volume, tank loads
 * and batteries (M14). The app does not control a drone; it plans and records missions.
 */
public class DroneMissionsActivity extends RecordListActivity<DroneMission> {
    private static final String[] PURPOSES = {"SURVEY", "SPRAY", "SPREAD"};
    private static final String[] PURPOSE_LABELS = {"Survey / mapping", "Spraying", "Granular spreading"};
    private static final String[] STATUSES = {"PLANNED", "FLOWN"};
    private List<Field> fields = new ArrayList<>();
    private final Map<Long, Field> byId = new HashMap<>();

    @Override
    protected String moduleCode() {
        return "M14";
    }

    @Override
    protected String screenTitle() {
        return "Drone missions";
    }

    @Override
    protected void prepare() {
        fields = s.fields.fields();
        for (Field f : fields) {
            byId.put(f.id, f);
        }
    }

    @Override
    protected List<DroneMission> load() {
        return s.ops.missions();
    }

    @Override
    protected void onLoaded(List<DroneMission> items) {
        header.setVisibility(android.view.View.VISIBLE);
        header.setText("Plans use the mapped field area and straight parallel passes; turns, ferry flights and refill "
                + "stops add time. Follow your local drone and pesticide rules.");
    }

    private ModuleCalc.Mission plan(DroneMission d) {
        Field f = d.fieldId == null ? null : byId.get(d.fieldId);
        if (f == null || f.areaM2 <= 0) {
            return null;
        }
        return ModuleCalc.mission(f.areaM2, d.swathM, d.speedMs, "SURVEY".equals(d.purpose) ? 0 : d.sprayLPerHa,
                d.tankL, d.batteryMin);
    }

    @Override
    protected String title(DroneMission d) {
        int pi = java.util.Arrays.asList(PURPOSES).indexOf(d.purpose);
        String purpose = pi >= 0 ? I18n.t(PURPOSE_LABELS[pi]) : d.purpose.toLowerCase(Locale.ROOT);
        return d.name + " · " + purpose
                + ("FLOWN".equals(d.status) ? " · " + I18n.t("flown") + (d.flownDate == null ? "" : " " + d.flownDate) : "");
    }

    @Override
    protected String subtitle(DroneMission d) {
        ModuleCalc.Mission m = plan(d);
        if (m == null) {
            return "Choose a mapped field to plan this mission.";
        }
        Field f = byId.get(d.fieldId);
        String spray = m.sprayL > 0 ? String.format(Locale.US, I18n.t(" · %.0f L in %d tank loads"), m.sprayL, m.tankLoads) : "";
        return String.format(Locale.US, I18n.t("%s · %.2f ha · %.0f min flying"), f.name, f.areaM2 / 10_000, m.flightMin) + spray;
    }

    /** Seconds a typical agricultural drone needs to turn into the next lane. */
    static final double TURN_S = 6;

    @Override
    protected void onItemClick(DroneMission d) {
        if (d.fieldId == null || !(d.swathM > 0)) {
            showDetails(d, null, null);
            return;
        }
        long fieldId = d.fieldId;
        call(() -> {
            try {
                return Result.ok(com.aaris.gis.FlightRoute.plan(s.fields.boundary(fieldId), d.swathM));
            } catch (IllegalArgumentException e) {
                return Result.ok(null);   // no usable boundary: details without a route
            }
        }, r -> showDetails(d, r, null));
    }

    private void showDetails(DroneMission d, com.aaris.gis.FlightRoute route, String routeError) {
        ModuleCalc.Mission m = plan(d);
        StringBuilder sb = new StringBuilder();
        if (route != null) {
            double min = route.minutes(d.speedMs, TURN_S);
            sb.append(String.format(Locale.US, I18n.t("Route: %d lanes along the field's longest side, %,.0f m in all%n"),
                    route.lanes, route.lengthM));
            sb.append(String.format(Locale.US, I18n.t("Flying time on this route: %.0f min (with %.0f s per turn)%n"), min, TURN_S));
            if (d.batteryMin > 0) {
                sb.append(String.format(Locale.US, I18n.t("Battery packs for this route: %d%n"),
                        (int) Math.ceil(min / d.batteryMin - 1e-9)));
            }
            sb.append('\n');
        } else if (routeError != null) {
            sb.append(I18n.t("Route:")).append(' ').append(routeError).append("\n\n");
        }
        sb.append(String.format(Locale.US, I18n.t("Altitude %s m · speed %s m/s · swath %s m%n%n"), Ui.num(d.altitudeM),
                Ui.num(d.speedMs), Ui.num(d.swathM)));
        if (m == null) {
            sb.append(I18n.t("No mapped field selected."));
        } else {
            sb.append(String.format(Locale.US, I18n.t("Flight path: %,.0f m%n"), m.pathM));
            sb.append(String.format(Locale.US, I18n.t("Flying time: %.0f min (without turns)%n"), m.flightMin));
            sb.append(String.format(Locale.US, I18n.t("Work rate: %.1f ha/h%n"), m.coverageHaPerH));
            if (m.sprayL > 0) {
                sb.append(String.format(Locale.US, I18n.t("Liquid / product: %.0f L at %s L/ha%n"), m.sprayL, Ui.num(d.sprayLPerHa)));
                if (m.tankLoads > 0) {
                    sb.append(String.format(Locale.US, I18n.t("Tank loads: %d of %s L%n"), m.tankLoads, Ui.num(d.tankL)));
                }
            }
            if (m.batteries > 0) {
                sb.append(String.format(Locale.US, I18n.t("Battery packs: at least %d of %s min%n"), m.batteries, Ui.num(d.batteryMin)));
            }
        }
        if (d.notes != null) {
            sb.append('\n').append(d.notes);
        }
        AlertDialog.Builder b = new AppDialog(this).setTitle(d.name).setMessage(sb.toString().trim())
                .setPositiveButton(route != null && canEdit() ? "Edit" : "Close",
                        route != null && canEdit() ? (x, w) -> openForm(d) : null);
        if (route != null) {
            b.setNegativeButton("3D route", (x, w) -> startActivity(SceneActivity.viewer(this, "route:" + d.id)));
            b.setNeutralButton("On map", (x, w) -> startActivity(new android.content.Intent(this, MapActivity.class)
                    .putExtra(MapActivity.EXTRA_MISSION, d.id)));
        } else if (canEdit()) {
            b.setNeutralButton("Edit", (x, w) -> openForm(d));
        }
        b.show();
    }

    @Override
    protected Form buildForm(DroneMission d) {
        Choices fc = Choices.of(fields, f -> f.name + String.format(Locale.US, I18n.t(" (%.2f ha)"), f.areaM2 / 10_000), f -> f.id, "No field");
        Form f = new Form(this)
                .text("name", "Mission name", true)
                .choice("field", "Field", fc.labels, fc.values)
                .choice("purpose", "Purpose", PURPOSE_LABELS, PURPOSES)
                .decimal("alt", "Altitude above crop (m)", true)
                .decimal("speed", "Speed (m/s)", true)
                .decimal("swath", "Swath / pass width (m)", true)
                .decimal("rate", "Application rate (L or kg per ha)", false)
                .decimal("tank", "Tank capacity (L or kg)", false)
                .decimal("battery", "Flight time per battery (min)", false)
                .choice("status", "Status", STATUSES)
                .date("flown", "Date flown", false)
                .multiline("notes", "Product, weather, pilot");
        if (d != null) {
            f.set("name", d.name).set("field", d.fieldId == null ? "" : String.valueOf(d.fieldId)).set("purpose", d.purpose)
                    .set("alt", d.altitudeM).set("speed", d.speedMs).set("swath", d.swathM).set("rate", d.sprayLPerHa)
                    .set("tank", d.tankL).set("battery", d.batteryMin).set("status", d.status).set("flown", d.flownDate)
                    .set("notes", d.notes);
        }
        return f;
    }

    @Override
    protected Result<?> save(Form f, DroneMission existing) {
        DroneMission d = existing == null ? new DroneMission() : existing;
        d.name = f.str("name");
        d.fieldId = Choices.id(f.str("field"));
        d.purpose = f.str("purpose");
        d.altitudeM = f.dbl("alt", 0);
        d.speedMs = f.dbl("speed", 0);
        d.swathM = f.dbl("swath", 0);
        d.sprayLPerHa = f.dbl("rate", 0);
        d.tankL = f.dbl("tank", 0);
        d.batteryMin = f.dbl("battery", 0);
        d.status = f.str("status");
        d.flownDate = f.str("flown");
        d.notes = f.str("notes");
        return s.ops.save(d);
    }

    @Override
    protected Result<?> delete(DroneMission d) {
        return s.ops.delete(d);
    }
}
