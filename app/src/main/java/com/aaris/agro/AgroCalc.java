package com.aaris.agro;

/** Planting and irrigation arithmetic used by M03 and M09. Inputs are validated by callers. */
public final class AgroCalc {
    private AgroCalc() {
    }

    /** Plants per hectare for a rectangular row layout. */
    public static double plantsPerHectare(double rowSpacingCm, double plantSpacingCm) {
        if (rowSpacingCm <= 0 || plantSpacingCm <= 0) {
            return 0;
        }
        return 10_000.0 / ((rowSpacingCm / 100.0) * (plantSpacingCm / 100.0));
    }

    public static long plantCount(double areaM2, double rowSpacingCm, double plantSpacingCm) {
        return (long) Math.floor(plantsPerHectare(rowSpacingCm, plantSpacingCm) * areaM2 / 10_000.0);
    }

    /** Approximate number of rows across a square of the given area. */
    public static int rowCount(double areaM2, double rowSpacingCm) {
        if (areaM2 <= 0 || rowSpacingCm <= 0) {
            return 0;
        }
        return (int) Math.floor(Math.sqrt(areaM2) / (rowSpacingCm / 100.0));
    }

    /** Gross daily water volume in litres: 1 mm over 1 m^2 is 1 L, divided by efficiency. */
    public static double dailyVolumeL(double areaM2, double dailyNeedMm, double efficiency) {
        double eff = efficiency <= 0 || efficiency > 1 ? 1 : efficiency;
        return areaM2 * dailyNeedMm / eff;
    }

    public static double systemFlowLph(int emitterCount, double emitterFlowLph) {
        return Math.max(0, emitterCount) * Math.max(0, emitterFlowLph);
    }

    /** Hours of run time per day, or NaN when the system has no flow. */
    public static double runTimeHours(double dailyVolumeL, double systemFlowLph) {
        return systemFlowLph <= 0 ? Double.NaN : dailyVolumeL / systemFlowLph;
    }
}
