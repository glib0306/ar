package com.aaris.agro;

import com.aaris.ui.I18n;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Calculations behind modules M04, M05, M07, M10, M11, M12, M13 and M14. Pure functions so
 * they can be tested on the JVM. Lengths in metres unless the name says otherwise.
 */
public final class ModuleCalc {
    private ModuleCalc() {
    }

    // ---------------------------------------------------------------- M04 greenhouse geometry

    /** Geometry of a greenhouse with straight side walls and a gable (pitched) or tunnel (arched) roof. */
    public static final class Greenhouse {
        public final double floorM2;
        public final double volumeM3;
        public final double coverM2;
        public final double roofSlopeDeg;

        Greenhouse(double floorM2, double volumeM3, double coverM2, double roofSlopeDeg) {
            this.floorM2 = floorM2;
            this.volumeM3 = volumeM3;
            this.coverM2 = coverM2;
            this.roofSlopeDeg = roofSlopeDeg;
        }
    }

    /**
     * @param tunnel true for an arched roof (half ellipse from wall top to ridge), false for a gable
     *               or even-span roof (two equal straight slopes)
     * @param wallH  side wall height; 0 for a ground-to-ground tunnel
     * @param ridgeH height at the ridge, at least wallH
     */
    public static Greenhouse greenhouse(boolean tunnel, double width, double length, double wallH, double ridgeH) {
        if (width <= 0 || length <= 0 || wallH < 0 || ridgeH < wallH || ridgeH <= 0) {
            throw new IllegalArgumentException(I18n.t("invalid dimensions"));
        }
        double rise = ridgeH - wallH;
        double half = width / 2;
        double floor = width * length;
        double roofSection;
        double roofLength;
        if (tunnel) {
            roofSection = Math.PI * half * rise / 2;
            roofLength = halfEllipsePerimeter(half, rise);
        } else {
            roofSection = half * rise;
            roofLength = 2 * Math.hypot(half, rise);
        }
        double section = width * wallH + roofSection;
        double cover = 2 * length * wallH + length * roofLength + 2 * section;
        double slope = tunnel ? Double.NaN : Math.toDegrees(Math.atan2(rise, half));
        return new Greenhouse(floor, section * length, cover, slope);
    }

    /** Half the perimeter of an ellipse with semi-axes a and b (Ramanujan's approximation). */
    static double halfEllipsePerimeter(double a, double b) {
        if (b == 0) {
            return 2 * a;
        }
        return Math.PI * (3 * (a + b) - Math.sqrt((3 * a + b) * (a + 3 * b))) / 2;
    }

    /** Plants that fit on the growing share of a floor at the given row and plant spacing. */
    public static long plantCapacity(double floorM2, double growingPct, double rowSpacingCm, double plantSpacingCm) {
        if (growingPct <= 0 || growingPct > 100) {
            throw new IllegalArgumentException(I18n.t("growing share must be 1-100 %"));
        }
        return AgroCalc.plantCount(floorM2 * growingPct / 100.0, rowSpacingCm, plantSpacingCm);
    }

    // ---------------------------------------------------------------- M05 vertical farming

    /** Growing area of a multi-tier unit: footprint times number of tiers. */
    public static double verticalGrowArea(double length, double width, int tiers) {
        if (length <= 0 || width <= 0 || tiers < 1) {
            throw new IllegalArgumentException(I18n.t("invalid unit"));
        }
        return length * width * tiers;
    }

    /** Plant sites on a square grid at the given spacing. */
    public static long sitesOnGrid(double areaM2, double spacingCm) {
        if (spacingCm <= 0) {
            throw new IllegalArgumentException(I18n.t("spacing must be positive"));
        }
        return (long) Math.floor(areaM2 * 10_000.0 / (spacingCm * spacingCm) + 1e-9);
    }

    public static double cyclesPerYear(int cycleDays) {
        if (cycleDays <= 0) {
            throw new IllegalArgumentException(I18n.t("cycle must be positive"));
        }
        return 365.0 / cycleDays;
    }

    // ---------------------------------------------------------------- M07 poultry

    public static long birdsAlive(long placed, double mortality, double sold) {
        return Math.max(0, placed - Math.round(mortality) - Math.round(sold));
    }

    /** Percentage of birds alive that laid, from the average eggs per day. */
    public static double layingRatePct(double eggsPerDay, long birdsAlive) {
        return birdsAlive <= 0 ? Double.NaN : 100.0 * eggsPerDay / birdsAlive;
    }

    /** Grams of feed per bird per day. */
    public static double feedPerBirdG(double feedKg, int days, long birdsAlive) {
        return birdsAlive <= 0 || days <= 0 ? Double.NaN : feedKg * 1000.0 / days / birdsAlive;
    }

    public static double pct(double part, double whole) {
        return whole <= 0 ? Double.NaN : 100.0 * part / whole;
    }

    // ---------------------------------------------------------------- M10 harvest

    /** Yield in tonnes per hectare. */
    public static double yieldTPerHa(double kg, double areaM2) {
        return areaM2 <= 0 ? Double.NaN : (kg / 1000.0) / (areaM2 / 10_000.0);
    }

    // ---------------------------------------------------------------- M11 aquaculture

    public static double pondVolumeM3(double length, double width, double depth) {
        if (length <= 0 || width <= 0 || depth <= 0) {
            throw new IllegalArgumentException(I18n.t("invalid pond"));
        }
        return length * width * depth;
    }

    public static double biomassKg(long fish, double avgWeightG) {
        return fish * avgWeightG / 1000.0;
    }

    /**
     * General warm-water fish guidance for a water reading. Species differ: treat these as
     * prompts to check, not as limits for a particular species.
     */
    public static List<String> waterFlags(Double tempC, Double ph, Double doMgL, Double ammoniaMgL) {
        List<String> out = new ArrayList<>();
        if (doMgL != null && doMgL < 4) {
            out.add(String.format(Locale.US, I18n.t("Dissolved oxygen %.1f mg/L is low (below 4); aerate or reduce feeding."), doMgL));
        }
        if (ph != null && (ph < 6.5 || ph > 9)) {
            out.add(String.format(Locale.US, I18n.t("pH %.1f is outside the 6.5-9 range most fish tolerate."), ph));
        }
        if (ammoniaMgL != null && ammoniaMgL > 1) {
            out.add(String.format(Locale.US, I18n.t("Total ammonia %.2f mg/L is high (above 1); toxicity rises with pH and temperature."), ammoniaMgL));
        }
        if (tempC != null && (tempC < 15 || tempC > 34)) {
            out.add(String.format(Locale.US, I18n.t("Water temperature %.1f °C is outside the usual warm-water range; check the species' needs."), tempC));
        }
        return out;
    }

    // ---------------------------------------------------------------- M12 forestry

    /** Basal area of one stem in m² from its diameter at breast height (1.3 m) in cm. */
    public static double basalAreaM2(double dbhCm) {
        double r = dbhCm / 200.0;
        return Math.PI * r * r;
    }

    // ---------------------------------------------------------------- M13 machinery

    /** Hours left until the next service; negative when overdue. */
    public static double hoursToService(double meterHours, double lastServiceHours, double intervalHours) {
        return lastServiceHours + intervalHours - meterHours;
    }

    // ---------------------------------------------------------------- M14 drone missions

    /** A straight-line plan for covering an area in parallel passes. Turns and ferry flights are not included. */
    public static final class Mission {
        public final double pathM;
        public final double flightMin;
        public final double coverageHaPerH;
        public final double sprayL;
        public final int tankLoads;
        public final int batteries;

        Mission(double pathM, double flightMin, double coverageHaPerH, double sprayL, int tankLoads, int batteries) {
            this.pathM = pathM;
            this.flightMin = flightMin;
            this.coverageHaPerH = coverageHaPerH;
            this.sprayL = sprayL;
            this.tankLoads = tankLoads;
            this.batteries = batteries;
        }
    }

    /**
     * @param sprayLPerHa 0 for survey flights
     * @param tankL       0 when no tank
     */
    public static Mission mission(double areaM2, double swathM, double speedMs, double sprayLPerHa, double tankL,
                                  double batteryMin) {
        if (areaM2 <= 0 || swathM <= 0 || speedMs <= 0) {
            throw new IllegalArgumentException(I18n.t("area, swath and speed must be positive"));
        }
        double path = areaM2 / swathM;
        double minutes = path / speedMs / 60.0;
        double coverage = swathM * speedMs * 3600 / 10_000.0;
        double spray = areaM2 / 10_000.0 * sprayLPerHa;
        int loads = tankL > 0 && spray > 0 ? (int) Math.ceil(spray / tankL - 1e-9) : 0;
        int batteries = batteryMin > 0 ? (int) Math.ceil(minutes / batteryMin - 1e-9) : 0;
        return new Mission(path, minutes, coverage, spray, loads, batteries);
    }
}
