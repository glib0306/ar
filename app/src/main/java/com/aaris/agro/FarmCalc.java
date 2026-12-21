package com.aaris.agro;

import com.aaris.ui.I18n;

import java.util.ArrayList;
import java.util.List;

/**
 * Engineering and agronomy formulas behind the module calculators. All functions are pure and
 * use SI units unless the name says otherwise. Each one names its source formula, so results can
 * be checked by hand.
 */
public final class FarmCalc {
    private FarmCalc() {
    }

    // ---------------------------------------------------------------- water and pumps (M09)

    /** Flow (m³/h) needed to apply depthMm of water over areaM2 within hours of pumping. */
    public static double flowM3h(double areaM2, double depthMm, double hours) {
        return areaM2 * depthMm / 1000.0 / hours;
    }

    /** Pipe friction loss (m of head) by Hazen-Williams; c is about 140-150 for PE and PVC pipe. */
    public static double frictionHeadM(double flowM3h, double lengthM, double innerDiameterMm, double c) {
        double q = flowM3h / 3600.0;
        double d = innerDiameterMm / 1000.0;
        return 10.67 * lengthM * Math.pow(q, 1.852) / (Math.pow(c, 1.852) * Math.pow(d, 4.8704));
    }

    /** Water velocity in a pipe (m/s); keep it below about 1.5 m/s. */
    public static double velocityMs(double flowM3h, double innerDiameterMm) {
        double d = innerDiameterMm / 1000.0;
        return flowM3h / 3600.0 / (Math.PI * d * d / 4);
    }

    /** Pump shaft power (kW) = ρ·g·Q·H / η. */
    public static double pumpPowerKw(double flowM3h, double headM, double efficiencyPct) {
        return 1000 * 9.81 * (flowM3h / 3600.0) * headM / (efficiencyPct / 100.0) / 1000.0;
    }

    /** Storage volume (m³) for a daily need over a number of days. */
    public static double tankVolumeM3(double litresPerDay, double days) {
        return litresPerDay * days / 1000.0;
    }

    /** Diameter (m) of a round tank of the given volume and water height. */
    public static double roundTankDiameterM(double volumeM3, double heightM) {
        return Math.sqrt(4 * volumeM3 / (Math.PI * heightM));
    }

    /** Rain caught from a roof (litres): 1 mm on 1 m² is 1 litre, times the runoff coefficient. */
    public static double rainHarvestLitres(double roofM2, double rainMm, double runoffCoefficient) {
        return roofM2 * rainMm * runoffCoefficient;
    }

    /** Readily available water (mm) in the root zone: available water per metre × depth × allowed depletion. */
    public static double readilyAvailableWaterMm(double availableMmPerM, double rootDepthM, double depletionFraction) {
        return availableMmPerM * rootDepthM * depletionFraction;
    }

    /** Pump run time (h) to apply a net depth over an area, allowing for application efficiency. */
    public static double runTimeHours(double netDepthMm, double areaM2, double efficiencyPct, double flowM3h) {
        return netDepthMm / (efficiencyPct / 100.0) * areaM2 / 1000.0 / flowM3h;
    }

    // ---------------------------------------------------------------- nutrients and light (M05)

    /** Grams of fertilizer in a tank to reach targetPpm of a nutrient the fertilizer holds at nutrientPct. */
    public static double gramsForPpm(double targetPpm, double litres, double nutrientPct) {
        return targetPpm * litres / (nutrientPct * 10.0);
    }

    /** Concentration (ppm = mg/L) a dose gives. */
    public static double ppmFromGrams(double grams, double litres, double nutrientPct) {
        return grams * nutrientPct * 10.0 / litres;
    }

    /** Fertilizer labels give P as P₂O₅ and K as K₂O; these convert to elemental P and K. */
    public static final double P_FROM_P2O5 = 0.4364;
    public static final double K_FROM_K2O = 0.8301;

    /** Daily light integral (mol/m²/day) from photon flux (µmol/m²/s) and hours. */
    public static double dli(double ppfd, double hours) {
        return ppfd * hours * 0.0036;
    }

    /** Hours of light needed to reach a target daily light integral. */
    public static double hoursForDli(double targetDli, double ppfd) {
        return targetDli / (ppfd * 0.0036);
    }

    // ---------------------------------------------------------------- climate (M04, M19)

    /** Saturation vapour pressure (kPa), Tetens formula. */
    public static double saturationVpKpa(double tempC) {
        return 0.6108 * Math.exp(17.27 * tempC / (tempC + 237.3));
    }

    /** Vapour pressure deficit (kPa); 0.8-1.2 kPa suits most crops under cover. */
    public static double vpdKpa(double tempC, double rhPct) {
        return saturationVpKpa(tempC) * (1 - rhPct / 100.0);
    }

    /** Dew point (°C), Magnus formula. */
    public static double dewPointC(double tempC, double rhPct) {
        double g = Math.log(rhPct / 100.0) + 17.27 * tempC / (237.3 + tempC);
        return 237.3 * g / (17.27 - g);
    }

    /** Heat loss through the cover (W) = U × area × (inside - outside). */
    public static double heatLossW(double uValue, double coverM2, double insideC, double outsideC) {
        return uValue * coverM2 * Math.max(0, insideC - outsideC);
    }

    /** Summer ventilation (m³/h): about 0.04 m³/s for each m² of floor (ASABE EP406 guidance). */
    public static double ventilationM3h(double floorM2, double m3sPerM2) {
        return floorM2 * m3sPerM2 * 3600.0;
    }

    // ---------------------------------------------------------------- crops (M10, M19)

    /** Growing degree days for one day, with a base and an upper cut-off temperature. */
    public static double gddPerDay(double tMaxC, double tMinC, double baseC, double capC) {
        double hi = Math.min(Math.max(tMaxC, baseC), capC);
        double lo = Math.min(Math.max(tMinC, baseC), capC);
        return Math.max(0, (hi + lo) / 2 - baseC);
    }

    /** Yield (kg) from a fruit count on sample plants. */
    public static double fruitYieldKg(double fruitsPerPlant, double plants, double fruitWeightG, double lossPct) {
        return fruitsPerPlant * plants * fruitWeightG / 1000.0 * (1 - lossPct / 100.0);
    }

    /** Yield (t/ha) at which income equals cost. */
    public static double breakEvenYieldT(double costPerHa, double pricePerKg) {
        return costPerHa / (pricePerKg * 1000.0);
    }

    /** Profit for an area: yield (t/ha) × price per kg - cost per ha, times hectares. */
    public static double profit(double areaHa, double yieldTPerHa, double pricePerKg, double costPerHa) {
        return areaHa * (yieldTPerHa * 1000.0 * pricePerKg - costPerHa);
    }

    // ---------------------------------------------------------------- animals (M06, M07)

    /** Dry-matter intake (kg/day) as a share of body weight. */
    public static double dryMatterKg(double bodyWeightKg, double intakePctOfWeight) {
        return bodyWeightKg * intakePctOfWeight / 100.0;
    }

    /** Fresh (as-fed) feed (kg) holding the given dry matter. */
    public static double asFedKg(double dryMatterKg, double feedDryMatterPct) {
        return dryMatterKg / (feedDryMatterPct / 100.0);
    }

    // ---------------------------------------------------------------- trees (M12)

    /** Above-ground biomass (kg), Chave et al. 2014: 0.0673 × (ρ·D²·H)^0.976; ρ in g/cm³, D in cm, H in m. */
    public static double treeBiomassKg(double woodDensity, double dbhCm, double heightM) {
        return 0.0673 * Math.pow(woodDensity * dbhCm * dbhCm * heightM, 0.976);
    }

    /** Carbon (kg) in a tree: above- plus below-ground biomass, 47 % carbon (IPCC default). */
    public static double treeCarbonKg(double aboveGroundKg, double rootShootRatio) {
        return aboveGroundKg * (1 + rootShootRatio) * 0.47;
    }

    /** CO₂ equivalent of carbon (×44/12). */
    public static double co2FromCarbon(double carbonKg) {
        return carbonKg * 44.0 / 12.0;
    }

    /** Stem volume (m³) = basal area × height × form factor (about 0.5 for most trees). */
    public static double stemVolumeM3(double dbhCm, double heightM, double formFactor) {
        double d = dbhCm / 100.0;
        return Math.PI / 4 * d * d * heightM * formFactor;
    }

    // ---------------------------------------------------------------- disease risk (M17)

    /**
     * Rule-of-thumb infection risk from today's weather. Each row is {disease group, LOW/MODERATE/HIGH,
     * reason}. These are general field rules, not a validated forecast model for one crop.
     */
    public static List<String[]> diseaseRisk(double tempC, double rhPct, double leafWetHours) {
        List<String[]> out = new ArrayList<>();
        boolean cool = tempC >= 10 && tempC <= 25;
        out.add(row("Late blight (potato, tomato)",
                cool && rhPct >= 90 && leafWetHours >= 10 ? "HIGH" : cool && rhPct >= 80 && leafWetHours >= 6 ? "MODERATE" : "LOW",
                I18n.t("favoured by 10-25 °C with humidity above 90 % for 10 hours or more")));
        boolean mild = tempC >= 10 && tempC <= 23;
        out.add(row("Downy mildews",
                mild && leafWetHours >= 4 ? "HIGH" : mild && rhPct >= 85 ? "MODERATE" : "LOW",
                I18n.t("favoured by 10-23 °C and leaves wet for 4 hours or more")));
        out.add(row("Powdery mildews",
                tempC >= 20 && tempC <= 30 && rhPct >= 40 && rhPct <= 80 && leafWetHours < 2 ? "HIGH"
                        : tempC >= 15 && tempC <= 32 && leafWetHours < 4 ? "MODERATE" : "LOW",
                I18n.t("favoured by warm days, moderate humidity and dry leaves")));
        boolean rustT = tempC >= 15 && tempC <= 25;
        out.add(row("Rusts",
                rustT && leafWetHours >= 6 ? "HIGH" : rustT && leafWetHours >= 3 ? "MODERATE" : "LOW",
                I18n.t("favoured by 15-25 °C with dew or rain on leaves for 6 hours or more")));
        out.add(row("Bacterial spots and blights",
                tempC >= 24 && leafWetHours >= 8 ? "HIGH" : tempC >= 20 && leafWetHours >= 4 ? "MODERATE" : "LOW",
                I18n.t("favoured by warm, wet weather and rain splash")));
        boolean warm = tempC >= 20 && tempC <= 30;
        out.add(row("Anthracnose and leaf spots",
                warm && leafWetHours >= 12 ? "HIGH" : warm && leafWetHours >= 6 ? "MODERATE" : "LOW",
                I18n.t("favoured by 20-30 °C and long wet periods")));
        return out;
    }

    private static String[] row(String a, String b, String c) {
        return new String[]{a, b, c};
    }
}
