package com.aaris.ui;

import com.aaris.agro.FarmCalc;
import com.aaris.agro.ModuleCalc;
import com.aaris.core.Services;
import com.aaris.data.entity.GreenhouseDesign;
import com.aaris.data.entity.PoultryFlock;
import com.aaris.data.entity.TreeRecord;
import com.aaris.data.entity.VerticalUnit;
import com.aaris.service.OpsService;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The module calculators shown by {@link CalcActivity}. Each calculator has its inputs, an
 * optional loader that reads farm records (for pre-filled values), and a compute step that
 * returns result rows. All formulas are in {@link FarmCalc} and {@link ModuleCalc}.
 */
public final class Calcs {
    private Calcs() {
    }

    /** A result row: label and value, optionally a status ("ok", "warn", "bad", "info") shown as a badge. */
    public static final class Row {
        public final String label;
        public final String value;
        public final String kind;

        Row(String label, String value, String kind) {
            this.label = label;
            this.value = value;
            this.kind = kind;
        }
    }

    public interface Inputs {
        void build(Form f, Map<String, Object> data);
    }

    public interface Compute {
        List<Row> run(Form f, Map<String, Object> data);
    }

    public interface Loader {
        void load(Services s, Map<String, Object> data) throws Exception;
    }

    public static final class Calc {
        public final String id;
        public final String module;
        public final String title;
        public final String intro;
        final Inputs inputs;
        final Compute compute;
        final Loader loader;

        Calc(String id, String module, String title, String intro, Loader loader, Inputs inputs, Compute compute) {
            this.id = id;
            this.module = module;
            this.title = title;
            this.intro = intro;
            this.loader = loader;
            this.inputs = inputs;
            this.compute = compute;
        }
    }

    static String n(double v, int decimals) {
        return String.format(Locale.US, "%,." + decimals + "f", v);
    }

    private static Row r(String label, String value) {
        return new Row(label, value, null);
    }

    private static Row r(String label, String value, String kind) {
        return new Row(label, value, kind);
    }

    private static Row head(String text) {
        return new Row(text, null, "head");
    }

    private static final double[] MOTOR_KW = {0.37, 0.55, 0.75, 1.1, 1.5, 2.2, 3, 4, 5.5, 7.5, 11, 15, 18.5, 22, 30, 37, 45, 55, 75, 90};

    static double motorSize(double kw) {
        for (double m : MOTOR_KW) {
            if (m >= kw) {
                return m;
            }
        }
        return Math.ceil(kw);
    }

    /** Greenhouse floor and cover totals from the saved designs (used by the M04 calculators). */
    private static final Loader GREENHOUSES = (s, d) -> {
        double floor = 0;
        double cover = 0;
        List<GreenhouseDesign> list = s.ops.greenhouses();
        for (GreenhouseDesign g : list) {
            ModuleCalc.Greenhouse gh = ModuleCalc.greenhouse("TUNNEL".equals(g.roofType), g.widthM, g.lengthM, g.wallHeightM, g.ridgeHeightM);
            floor += gh.floorM2;
            cover += gh.coverM2;
        }
        if (!list.isEmpty()) {
            d.put("floor", Math.round(floor * 10) / 10.0);
            d.put("cover", Math.round(cover * 10) / 10.0);
            d.put("context", String.format(Locale.US, I18n.t("Pre-filled from your %d greenhouse design(s)."), list.size()));
        }
    };

    private static final List<Calc> ALL = new ArrayList<>();
    private static final Map<String, Calc> BY_ID = new LinkedHashMap<>();

    private static void add(Calc c) {
        ALL.add(c);
        BY_ID.put(c.id, c);
    }

    public static Calc byId(String id) {
        return BY_ID.get(id);
    }

    public static List<Calc> all() {
        return ALL;
    }

    static {
        // ------------------------------------------------------------ M09 irrigation
        add(new Calc("pump", "M09", "Pump selection",
                "Sizes a pump for one irrigation block: flow from the area and depth, head from lift, pipe friction "
                        + "(Hazen-Williams, C 140 for PE/PVC) and the pressure your emitters need.", null,
                (f, d) -> f.decimal("area", "Area to irrigate (m²)", true).set("area", 10000)
                        .decimal("depth", "Water per irrigation (mm)", true).set("depth", 25)
                        .decimal("hours", "Pumping hours per irrigation", true).set("hours", 8)
                        .decimal("lift", "Static lift: water level to highest outlet (m)", true).set("lift", 10)
                        .decimal("len", "Main pipe length (m)", true).set("len", 300)
                        .decimal("dia", "Pipe inner diameter (mm)", true).set("dia", 75)
                        .decimal("bar", "Pressure needed at the outlets (bar: drip 1, sprinkler 2.5-3.5)", true).set("bar", 1.5)
                        .decimal("eff", "Pump efficiency (%)", true).set("eff", 60),
                (f, d) -> {
                    List<Row> out = new ArrayList<>();
                    double q = FarmCalc.flowM3h(f.dbl("area", 0), f.dbl("depth", 0), f.dbl("hours", 1));
                    double v = FarmCalc.velocityMs(q, f.dbl("dia", 1));
                    double fr = FarmCalc.frictionHeadM(q, f.dbl("len", 0), f.dbl("dia", 1), 140) * 1.1;
                    double press = f.dbl("bar", 0) * 10.2;
                    double head = f.dbl("lift", 0) + fr + press;
                    double kw = FarmCalc.pumpPowerKw(q, head, f.dbl("eff", 60));
                    double motor = motorSize(kw * 1.2);
                    out.add(r("Flow", n(q, 2) + " m³/h (" + n(q / 3.6, 2) + " L/s)"));
                    out.add(r("Pipe velocity", n(v, 2) + " m/s", v > 1.5 ? "warn" : "ok"));
                    if (v > 1.5) {
                        out.add(r("Advice", "Velocity above 1.5 m/s: use a larger pipe to cut friction and water hammer."));
                    }
                    out.add(r("Friction loss (+10 % fittings)", n(fr, 1) + " m"));
                    out.add(r("Pressure head", n(press, 1) + " m"));
                    out.add(r("Total head", n(head, 1) + " m"));
                    out.add(r("Pump shaft power", n(kw, 2) + " kW"));
                    out.add(r("Suggested motor (+20 %)", n(motor, 2) + " kW (" + n(motor / 0.746, 1) + " hp)", "info"));
                    out.add(r("Choose a pump", String.format(Locale.US,
                            I18n.t("whose curve gives %s m³/h at %s m head near its best efficiency point."), n(q, 1), n(head, 0))));
                    return out;
                }));
        add(new Calc("tank", "M09", "Water tank",
                "Storage size for a daily water need, the tank's dimensions, and how much a roof can refill it.", null,
                (f, d) -> f.decimal("need", "Water needed per day (litres)", true).set("need", 5000)
                        .decimal("days", "Days of storage", true).set("days", 3)
                        .decimal("h", "Tank water height (m)", true).set("h", 2)
                        .decimal("roof", "Roof area for rain harvesting (m², optional)", false)
                        .decimal("rain", "Rain in a typical month (mm)", false).set("rain", 100)
                        .decimal("coef", "Runoff coefficient (metal roof 0.8-0.9)", false).set("coef", 0.8),
                (f, d) -> {
                    List<Row> out = new ArrayList<>();
                    double vol = FarmCalc.tankVolumeM3(f.dbl("need", 0), f.dbl("days", 0));
                    double h = f.dbl("h", 1);
                    out.add(r("Tank volume", String.format(Locale.US, I18n.t("%s m³ (%s litres)"), n(vol, 1), n(vol * 1000, 0))));
                    out.add(r("Round tank diameter", String.format(Locale.US, I18n.t("%s m at %s m high"),
                            n(FarmCalc.roundTankDiameterM(vol, h), 2), n(h, 1))));
                    out.add(r("Square tank side", String.format(Locale.US, I18n.t("%s m at %s m high"), n(Math.sqrt(vol / h), 2), n(h, 1))));
                    out.add(r("Add freeboard", I18n.t("keep 10-15 cm above the top water level")));
                    Double roof = f.dbl("roof");
                    if (roof != null && roof > 0) {
                        double month = FarmCalc.rainHarvestLitres(roof, f.dbl("rain", 0), f.dbl("coef", 0.8));
                        double need = f.dbl("need", 0);
                        out.add(r("Rain harvest per month", String.format(Locale.US, I18n.t("%s litres"), n(month, 0))));
                        out.add(r("Days of need covered", need > 0
                                ? String.format(Locale.US, I18n.t("%s days per month"), n(month / need, 1)) : "-", "info"));
                    }
                    return out;
                }));
        add(new Calc("irrtime", "M09", "Irrigation timing and run time",
                "When to irrigate and how long to run the pump: irrigate when the crop has used the readily available "
                        + "water in the root zone (FAO-56 approach).", null,
                (f, d) -> f.choice("soil", "Soil", new String[]{"Sandy (70 mm water per m)", "Loam (150 mm per m)", "Clay (180 mm per m)",
                                "Silt (200 mm per m)", "Peaty (240 mm per m)"}, new String[]{"70", "150", "180", "200", "240"}).set("soil", "150")
                        .decimal("root", "Root depth (m)", true).set("root", 0.5)
                        .decimal("mad", "Allowed depletion (%; 30-40 for vegetables, 50 for most crops)", true).set("mad", 50)
                        .decimal("et", "Crop water use, ETc (mm/day)", true).set("et", 5)
                        .decimal("area", "Block area (m²)", true).set("area", 1000)
                        .decimal("eff", "Application efficiency (%; drip 90, sprinkler 75, furrow 60)", true).set("eff", 85)
                        .decimal("flow", "Pump or block flow (m³/h)", true).set("flow", 5),
                (f, d) -> {
                    List<Row> out = new ArrayList<>();
                    double raw = FarmCalc.readilyAvailableWaterMm(Double.parseDouble(f.str("soil")), f.dbl("root", 0), f.dbl("mad", 50) / 100);
                    double et = f.dbl("et", 1);
                    double eff = f.dbl("eff", 85);
                    double hours = FarmCalc.runTimeHours(raw, f.dbl("area", 0), eff, f.dbl("flow", 1));
                    out.add(r("Readily available water", n(raw, 1) + " mm"));
                    out.add(r("Irrigate every", String.format(Locale.US, I18n.t("%s days"), n(raw / et, 1)), "info"));
                    out.add(r("Gross depth per irrigation", n(raw / (eff / 100), 1) + " mm"));
                    out.add(r("Water per irrigation", n(raw / (eff / 100) * f.dbl("area", 0) / 1000, 1) + " m³"));
                    out.add(r("Pump run time", String.format(Locale.US, I18n.t("%s h (%s min)"), n(hours, 1), n(hours * 60, 0))));
                    out.add(r("Sensor trigger", String.format(Locale.US,
                            I18n.t("with a soil moisture probe, irrigate when it shows %s %% of available water used"), n(f.dbl("mad", 50), 0))));
                    return out;
                }));

        // ------------------------------------------------------------ M05 vertical farming
        add(new Calc("nutrient", "M05", "Nutrient recipe",
                "How much of one compound fertilizer to dissolve in a tank for target N, P and K. Labels give P as P₂O₅ "
                        + "and K as K₂O; the calculator converts them. Check EC and pH after mixing.", null,
                (f, d) -> f.decimal("l", "Tank volume (litres)", true).set("l", 1000)
                        .decimal("tn", "Target N (ppm; leafy greens 100-150, fruiting 150-200)", true).set("tn", 150)
                        .decimal("tp", "Target P (ppm, 30-50)", true).set("tp", 50)
                        .decimal("tk", "Target K (ppm, 150-300)", true).set("tk", 200)
                        .decimal("fn", "Fertilizer N (%)", true).set("fn", 20)
                        .decimal("fp", "Fertilizer P₂O₅ (%)", true).set("fp", 20)
                        .decimal("fk", "Fertilizer K₂O (%)", true).set("fk", 20),
                (f, d) -> {
                    List<Row> out = new ArrayList<>();
                    double l = f.dbl("l", 1);
                    double[] pct = {f.dbl("fn", 0), f.dbl("fp", 0) * FarmCalc.P_FROM_P2O5, f.dbl("fk", 0) * FarmCalc.K_FROM_K2O};
                    double[] target = {f.dbl("tn", 0), f.dbl("tp", 0), f.dbl("tk", 0)};
                    String[] name = {"N", "P", "K"};
                    double dose = Double.MAX_VALUE;
                    for (int i = 0; i < 3; i++) {
                        if (pct[i] > 0 && target[i] > 0) {
                            double g = FarmCalc.gramsForPpm(target[i], l, pct[i]);
                            out.add(r(String.format(Locale.US, I18n.t("For %s alone"), name[i]), n(g, 0) + " g"));
                            dose = Math.min(dose, g);
                        }
                    }
                    if (dose == Double.MAX_VALUE) {
                        out.add(r("Result", "Enter a fertilizer with at least one nutrient.", "warn"));
                        return out;
                    }
                    out.add(head("Recommended dose"));
                    out.add(r("Dissolve", String.format(Locale.US, I18n.t("%s g in %s L (%s g/L)"), n(dose, 0), n(l, 0), n(dose / l, 2)), "info"));
                    for (int i = 0; i < 3; i++) {
                        double ppm = pct[i] > 0 ? FarmCalc.ppmFromGrams(dose, l, pct[i]) : 0;
                        double gap = target[i] - ppm;
                        out.add(r(String.format(Locale.US, I18n.t("%s supplied"), name[i]),
                                gap > 1 ? String.format(Locale.US, I18n.t("%s ppm (short by %s ppm)"), n(ppm, 0), n(gap, 0)) : n(ppm, 0) + " ppm",
                                gap > 1 ? "warn" : "ok"));
                    }
                    out.add(r("Top up", I18n.t("make up any shortfall with a single-nutrient fertilizer (for example potassium nitrate "
                            + "for K, MKP for P), never more than the target.")));
                    return out;
                }));
        add(new Calc("light", "M05", "Lighting (daily light integral)",
                "Checks whether grow lights give the crop enough light per day and what it costs.", null,
                (f, d) -> f.decimal("ppfd", "Light at the canopy, PPFD (µmol/m²/s)", true).set("ppfd", 200)
                        .decimal("hours", "Hours of light per day", true).set("hours", 16)
                        .choice("crop", "Crop", new String[]{"Leafy greens (12-17 mol/m²/day)", "Herbs (12-16)", "Fruiting crops (20-30)",
                                "Microgreens (6-12)", "Seedlings (8-12)"}, new String[]{"12-17", "12-16", "20-30", "6-12", "8-12"})
                        .decimal("w", "Watts per fixture", true).set("w", 100)
                        .integer("count", "Number of fixtures", true).set("count", 10)
                        .decimal("price", "Electricity price per kWh", true).set("price", 0.15),
                (f, d) -> {
                    List<Row> out = new ArrayList<>();
                    String[] range = f.str("crop").split("-");
                    double lo = Double.parseDouble(range[0]);
                    double hi = Double.parseDouble(range[1]);
                    double ppfd = f.dbl("ppfd", 1);
                    double dli = FarmCalc.dli(ppfd, f.dbl("hours", 0));
                    out.add(r("Daily light integral", String.format(Locale.US, I18n.t("%s mol/m²/day"), n(dli, 1)),
                            dli < lo ? "warn" : dli > hi ? "warn" : "ok"));
                    out.add(r("Target", String.format(Locale.US, I18n.t("%s-%s mol/m²/day"), n(lo, 0), n(hi, 0))));
                    out.add(r("Hours for the middle of the target", n(FarmCalc.hoursForDli((lo + hi) / 2, ppfd), 1) + " h"));
                    double kwh = f.dbl("w", 0) * f.dbl("count", 0) * f.dbl("hours", 0) / 1000;
                    out.add(r("Energy", String.format(Locale.US, I18n.t("%s kWh/day"), n(kwh, 1))));
                    out.add(r("Cost", String.format(Locale.US, I18n.t("%s per day, %s per month"),
                            n(kwh * f.dbl("price", 0), 2), n(kwh * f.dbl("price", 0) * 30, 2))));
                    return out;
                }));
        add(new Calc("vyield", "M05", "Yield and cost",
                "Annual output, income and cost of a vertical farm.",
                (s, d) -> {
                    long sites = 0;
                    int cycle = 0;
                    List<VerticalUnit> units = s.ops.verticalUnits();
                    for (VerticalUnit v : units) {
                        sites += ModuleCalc.sitesOnGrid(ModuleCalc.verticalGrowArea(v.lengthM, v.widthM, v.tiers), v.spacingCm);
                        if (v.cycleDays != null) {
                            cycle = v.cycleDays;
                        }
                    }
                    if (!units.isEmpty()) {
                        d.put("sites", sites);
                        if (cycle > 0) {
                            d.put("cycles", Math.round(ModuleCalc.cyclesPerYear(cycle) * 10) / 10.0);
                        }
                        d.put("context", String.format(Locale.US, I18n.t("Pre-filled from your %d vertical unit(s)."), units.size()));
                    }
                },
                (f, d) -> f.decimal("sites", "Plant sites", true).set("sites", d.getOrDefault("sites", 1000))
                        .decimal("cycles", "Crop cycles per year", true).set("cycles", d.getOrDefault("cycles", 8))
                        .decimal("g", "Harvest per site (g)", true).set("g", 150)
                        .decimal("price", "Selling price per kg", true).set("price", 3)
                        .decimal("kwh", "Energy use (kWh/day)", true).set("kwh", 20)
                        .decimal("kwhp", "Electricity price per kWh", true).set("kwhp", 0.15)
                        .decimal("other", "Other costs per year (seed, nutrients, labour)", true).set("other", 2000),
                (f, d) -> {
                    List<Row> out = new ArrayList<>();
                    double kg = f.dbl("sites", 0) * f.dbl("cycles", 0) * f.dbl("g", 0) / 1000;
                    double revenue = kg * f.dbl("price", 0);
                    double energy = f.dbl("kwh", 0) * 365 * f.dbl("kwhp", 0);
                    double cost = energy + f.dbl("other", 0);
                    out.add(r("Harvest", String.format(Locale.US, I18n.t("%s kg/year"), n(kg, 0))));
                    out.add(r("Income", String.format(Locale.US, I18n.t("%s per year"), n(revenue, 0))));
                    out.add(r("Energy cost", String.format(Locale.US, I18n.t("%s per year"), n(energy, 0))));
                    out.add(r("Total cost", String.format(Locale.US, I18n.t("%s per year"), n(cost, 0))));
                    out.add(r("Margin", String.format(Locale.US, I18n.t("%s per year"), n(revenue - cost, 0)), revenue >= cost ? "ok" : "bad"));
                    out.add(r("Cost per kg", kg > 0 ? n(cost / kg, 2) : "-"));
                    return out;
                }));

        // ------------------------------------------------------------ M04 greenhouse
        add(new Calc("climate", "M04", "Climate control",
                "Heater size for cold nights, fan capacity for hot days, and the air's drying power (VPD) now.", GREENHOUSES,
                (f, d) -> f.decimal("floor", "Floor area (m²)", true).set("floor", d.getOrDefault("floor", 240))
                        .decimal("cover", "Cover area (m²)", true).set("cover", d.getOrDefault("cover", 520))
                        .choice("u", "Cover", new String[]{"Single polyethylene (U 6.8)", "Double inflated polyethylene (U 4.0)",
                                "Single glass (U 6.2)", "Twin-wall polycarbonate (U 3.5)", "Shade net only (no heating)"},
                                new String[]{"6.8", "4.0", "6.2", "3.5", "0"})
                        .decimal("tin", "Lowest inside temperature wanted (°C)", true).set("tin", 15)
                        .signedDecimal("tout", "Coldest outside night (°C)", true).set("tout", 5)
                        .decimal("tnow", "Inside temperature now (°C)", true).set("tnow", 28)
                        .decimal("rh", "Inside humidity now (%)", true).set("rh", 70),
                (f, d) -> {
                    List<Row> out = new ArrayList<>();
                    double u = Double.parseDouble(f.str("u"));
                    double floor = f.dbl("floor", 0);
                    out.add(head("Heating"));
                    if (u == 0) {
                        out.add(r("Heating", I18n.t("not practical under shade net")));
                    } else {
                        double w = FarmCalc.heatLossW(u, f.dbl("cover", 0), f.dbl("tin", 0), f.dbl("tout", 0));
                        out.add(r("Heat loss", n(w / 1000, 1) + " kW"));
                        out.add(r("Heater size (+20 %)", n(w * 1.2 / 1000, 1) + " kW", "info"));
                    }
                    out.add(head("Cooling"));
                    double vent = FarmCalc.ventilationM3h(floor, 0.04);
                    out.add(r("Fan capacity", n(vent, 0) + " m³/h"));
                    out.add(r("Fans of 1.2 m (about 30,000 m³/h)", n(Math.ceil(vent / 30000), 0)));
                    out.add(r("Natural vents", String.format(Locale.US,
                            I18n.t("roof plus side vents of at least 20-25 %% of the floor: %s m²"), n(floor * 0.2, 0))));
                    double t = f.dbl("tnow", 0);
                    double rh = f.dbl("rh", 0);
                    double vpd = FarmCalc.vpdKpa(t, rh);
                    out.add(head("Air now"));
                    out.add(r("VPD", n(vpd, 2) + " kPa", vpd < 0.4 || vpd > 1.6 ? "warn" : "ok"));
                    out.add(r("Dew point", n(FarmCalc.dewPointC(t, rh), 1) + " °C"));
                    out.add(r("Advice", vpd < 0.4 ? I18n.t("Air is too humid: ventilate or heat slightly to prevent fungal disease.")
                            : vpd > 1.6 ? I18n.t("Air is too dry: shade, mist or wet the floor; plants close their stomata.")
                            : t > 30 ? I18n.t("Humidity is fine but it is hot: ventilate and shade.") : I18n.t("Within the comfortable range.")));
                    return out;
                }));
        add(new Calc("ghcost", "M04", "Cost estimate",
                "A budget for building a greenhouse. Enter your local prices.", GREENHOUSES,
                (f, d) -> f.decimal("floor", "Floor area (m²)", true).set("floor", d.getOrDefault("floor", 240))
                        .decimal("cover", "Cover area (m²)", true).set("cover", d.getOrDefault("cover", 520))
                        .decimal("frame", "Frame and foundation cost per m² of floor", true).set("frame", 15)
                        .decimal("film", "Cover material price per m²", true).set("film", 1.2)
                        .decimal("overlap", "Allowance for overlaps and fixing (%)", true).set("overlap", 15)
                        .decimal("fit", "Irrigation, doors and fittings (total)", true).set("fit", 500)
                        .decimal("labour", "Labour (% of materials)", true).set("labour", 20),
                (f, d) -> {
                    List<Row> out = new ArrayList<>();
                    double floor = f.dbl("floor", 0);
                    double frame = floor * f.dbl("frame", 0);
                    double coverM2 = f.dbl("cover", 0) * (1 + f.dbl("overlap", 0) / 100);
                    double cover = coverM2 * f.dbl("film", 0);
                    double materials = frame + cover + f.dbl("fit", 0);
                    double labour = materials * f.dbl("labour", 0) / 100;
                    out.add(r("Frame and foundation", n(frame, 0)));
                    out.add(r("Cover to buy", n(coverM2, 0) + " m², " + n(cover, 0)));
                    out.add(r("Fittings", n(f.dbl("fit", 0), 0)));
                    out.add(r("Labour", n(labour, 0)));
                    out.add(r("Total", n(materials + labour, 0), "info"));
                    out.add(r("Per m² of floor", floor > 0 ? n((materials + labour) / floor, 2) : "-"));
                    return out;
                }));

        // ------------------------------------------------------------ M06 / M07 animals
        add(new Calc("feed", "M06", "Feeding plan",
                "Daily ration from body weight and dry-matter intake, split between forage and concentrate.",
                (s, d) -> {
                    int n = s.db.livestock().countActiveAnimals();
                    if (n > 0) {
                        d.put("count", n);
                        d.put("context", String.format(Locale.US, I18n.t("Pre-filled with your %d registered animals."), n));
                    }
                },
                (f, d) -> f.integer("count", "Number of animals", true).set("count", d.getOrDefault("count", 10))
                        .decimal("w", "Average body weight (kg)", true).set("w", 400)
                        .decimal("dmi", "Dry-matter intake (% of weight; cattle 2-3, goats and sheep 3-4)", true).set("dmi", 2.5)
                        .decimal("forage", "Forage share of the ration (%)", true).set("forage", 60)
                        .decimal("fdm", "Forage dry matter (%; fresh grass 20-25, hay 85-90, silage 30-35)", true).set("fdm", 25)
                        .decimal("cdm", "Concentrate dry matter (%)", true).set("cdm", 88)
                        .integer("days", "Days to plan for", true).set("days", 30),
                (f, d) -> {
                    List<Row> out = new ArrayList<>();
                    double dm = FarmCalc.dryMatterKg(f.dbl("w", 0), f.dbl("dmi", 0));
                    double fShare = f.dbl("forage", 0) / 100;
                    double forage = FarmCalc.asFedKg(dm * fShare, f.dbl("fdm", 25));
                    double conc = FarmCalc.asFedKg(dm * (1 - fShare), f.dbl("cdm", 88));
                    double count = f.dbl("count", 0);
                    double days = f.dbl("days", 0);
                    out.add(r("Dry matter per head", String.format(Locale.US, I18n.t("%s kg/day"), n(dm, 1))));
                    out.add(r("Forage per head", String.format(Locale.US, I18n.t("%s kg/day as fed"), n(forage, 1))));
                    out.add(r("Concentrate per head", String.format(Locale.US, I18n.t("%s kg/day as fed"), n(conc, 2))));
                    out.add(r("Herd per day", String.format(Locale.US, I18n.t("%s kg forage + %s kg concentrate"),
                            n(forage * count, 0), n(conc * count, 0))));
                    out.add(r(String.format(Locale.US, I18n.t("For %s days"), n(days, 0)), String.format(Locale.US,
                            I18n.t("%s t forage + %s t concentrate"), n(forage * count * days / 1000, 1), n(conc * count * days / 1000, 2)), "info"));
                    out.add(r("Water", String.format(Locale.US,
                            I18n.t("about %s L per head per day (4-5 L per kg dry matter, more in heat)"), n(dm * 4.5, 0))));
                    return out;
                }));
        add(new Calc("poultryhouse", "M07", "Housing and climate",
                "Floor space, feeders, drinkers and ventilation for a poultry house.",
                (s, d) -> {
                    long birds = 0;
                    for (PoultryFlock fl : s.ops.flocks()) {
                        if ("ACTIVE".equals(fl.status)) {
                            OpsService.FlockStatus st = s.ops.flockStatus(fl);
                            birds += st.alive;
                        }
                    }
                    if (birds > 0) {
                        d.put("birds", birds);
                        d.put("context", String.format(Locale.US, I18n.t("Pre-filled with the %d birds in your active flocks."), birds));
                    }
                },
                (f, d) -> f.integer("birds", "Number of birds", true).set("birds", d.getOrDefault("birds", 500))
                        .choice("type", "Birds", new String[]{"Broilers (12 birds/m²)", "Layers on litter (6 birds/m²)", "Pullets (10 birds/m²)",
                                "Ducks (4 birds/m²)", "Turkeys (3 birds/m²)"}, new String[]{"12", "6", "10", "4", "3"})
                        .decimal("kg", "Average live weight (kg)", true).set("kg", 2),
                (f, d) -> {
                    List<Row> out = new ArrayList<>();
                    double birds = f.dbl("birds", 0);
                    double density = Double.parseDouble(f.str("type"));
                    double liveKg = birds * f.dbl("kg", 0);
                    out.add(r("Floor area", n(birds / density, 0) + " m²", "info"));
                    out.add(r("Tube feeders", String.format(Locale.US, I18n.t("%s (1 per 25-30 birds)"), n(Math.ceil(birds / 30), 0))));
                    out.add(r("Bell drinkers", String.format(Locale.US, I18n.t("%s (1 per 80-100 birds), or %s nipples"),
                            n(Math.ceil(birds / 80), 0), n(Math.ceil(birds / 12), 0))));
                    out.add(r("Minimum ventilation (cold)", n(liveKg * 0.8, 0) + " m³/h"));
                    out.add(r("Maximum ventilation (hot)", n(liveKg * 5, 0) + " m³/h"));
                    out.add(r("Comfort", density >= 10
                            ? I18n.t("brooding 32-35 °C in week 1, lowering 2-3 °C a week to 21-24 °C")
                            : I18n.t("adult birds are comfortable at 18-24 °C; above 30 °C cut stocking and add fans")));
                    out.add(r("Laying nests", density == 6
                            ? String.format(Locale.US, I18n.t("%s (1 per 4-5 hens)"), n(Math.ceil(birds / 5), 0)) : "-"));
                    return out;
                }));

        // ------------------------------------------------------------ M12 forestry
        add(new Calc("carbon", "M12", "Biomass and carbon",
                "Biomass of a tree by the pan-tropical equation of Chave et al. (2014), carbon at 47 % of dry biomass (IPCC), "
                        + "and the same for every tree in your inventory with diameter and height.",
                (s, d) -> d.put("trees", s.ops.trees()),
                (f, d) -> f.decimal("dbh", "Diameter at breast height (cm)", true).set("dbh", 30)
                        .decimal("h", "Height (m)", true).set("h", 20)
                        .decimal("rho", "Wood density (g/cm³; teak 0.55, mahogany 0.5, acacia 0.6, eucalyptus 0.6)", true).set("rho", 0.6)
                        .decimal("root", "Root-to-shoot ratio (tropical 0.24)", true).set("root", 0.24),
                (f, d) -> {
                    List<Row> out = new ArrayList<>();
                    double rho = f.dbl("rho", 0.6);
                    double root = f.dbl("root", 0.24);
                    double agb = FarmCalc.treeBiomassKg(rho, f.dbl("dbh", 0), f.dbl("h", 0));
                    double c = FarmCalc.treeCarbonKg(agb, root);
                    out.add(head("This tree"));
                    out.add(r("Above-ground biomass", n(agb, 0) + " kg"));
                    out.add(r("Carbon (with roots)", n(c, 0) + " kg"));
                    out.add(r("CO₂ stored", n(FarmCalc.co2FromCarbon(c) / 1000, 2) + " t", "info"));
                    @SuppressWarnings("unchecked") List<TreeRecord> trees = (List<TreeRecord>) d.get("trees");
                    out.add(head("Your inventory"));
                    int measured = 0;
                    double totalAgb = 0;
                    if (trees != null) {
                        for (TreeRecord t : trees) {
                            if (t.dbhCm != null && t.heightM != null && t.dbhCm > 0 && t.heightM > 0) {
                                measured++;
                                totalAgb += FarmCalc.treeBiomassKg(rho, t.dbhCm, t.heightM);
                            }
                        }
                    }
                    if (measured == 0) {
                        out.add(r("Trees", I18n.t("none with diameter and height yet; add them under Tree inventory")));
                    } else {
                        double tc = FarmCalc.treeCarbonKg(totalAgb, root);
                        out.add(r("Trees measured", trees.size() > measured
                                ? String.format(Locale.US, I18n.t("%d of %d"), measured, trees.size()) : String.valueOf(measured)));
                        out.add(r("Above-ground biomass", n(totalAgb / 1000, 2) + " t"));
                        out.add(r("Carbon (with roots)", n(tc / 1000, 2) + " t"));
                        out.add(r("CO₂ stored", n(FarmCalc.co2FromCarbon(tc) / 1000, 2) + " t", "info"));
                    }
                    return out;
                }));
        add(new Calc("timber", "M12", "Harvest planning",
                "Standing volume and value of a plantation at harvest, with the mean annual growth.", null,
                (f, d) -> f.decimal("tph", "Trees per hectare at harvest", true).set("tph", 400)
                        .decimal("ha", "Area (ha)", true).set("ha", 1)
                        .decimal("dbh", "Diameter at harvest (cm)", true).set("dbh", 35)
                        .decimal("h", "Height at harvest (m)", true).set("h", 22)
                        .decimal("ff", "Form factor (0.4-0.6)", true).set("ff", 0.5)
                        .decimal("merch", "Merchantable share (%)", true).set("merch", 70)
                        .decimal("price", "Price per m³", true).set("price", 80)
                        .integer("age", "Age now (years)", true).set("age", 8)
                        .integer("rot", "Harvest age (years)", true).set("rot", 20),
                (f, d) -> {
                    List<Row> out = new ArrayList<>();
                    double vTree = FarmCalc.stemVolumeM3(f.dbl("dbh", 0), f.dbl("h", 0), f.dbl("ff", 0.5));
                    double vHa = vTree * f.dbl("tph", 0);
                    double total = vHa * f.dbl("ha", 0);
                    double merch = total * f.dbl("merch", 0) / 100;
                    double rot = f.dbl("rot", 1);
                    out.add(r("Volume per tree", n(vTree, 3) + " m³"));
                    out.add(r("Volume per hectare", n(vHa, 0) + " m³"));
                    out.add(r("Merchantable volume", n(merch, 0) + " m³"));
                    out.add(r("Value at harvest", n(merch * f.dbl("price", 0), 0), "info"));
                    out.add(r("Mean annual growth", String.format(Locale.US, I18n.t("%s m³/ha/year"), n(vHa / rot, 1))));
                    double left = rot - f.dbl("age", 0);
                    out.add(r("Harvest in", left > 0 ? String.format(Locale.US, I18n.t("%s years"), n(left, 0)) : I18n.t("due now"),
                            left > 0 ? "ok" : "warn"));
                    return out;
                }));

        // ------------------------------------------------------------ M10 fruit
        add(new Calc("fruitcount", "M10", "Fruit count and yield",
                "Count fruit on a few plants picked at random, then scale up to the block.", null,
                (f, d) -> f.integer("fruits", "Fruits counted (all sample plants)", true).set("fruits", 120)
                        .integer("sample", "Plants sampled", true).set("sample", 5)
                        .integer("plants", "Plants in the block", true).set("plants", 1000)
                        .decimal("g", "Average fruit weight (g)", true).set("g", 150)
                        .decimal("loss", "Expected losses (%)", true).set("loss", 10)
                        .decimal("price", "Price per kg (optional)", false),
                (f, d) -> {
                    List<Row> out = new ArrayList<>();
                    double perPlant = f.dbl("fruits", 0) / Math.max(1, f.dbl("sample", 1));
                    double kg = FarmCalc.fruitYieldKg(perPlant, f.dbl("plants", 0), f.dbl("g", 0), f.dbl("loss", 0));
                    out.add(r("Fruits per plant", n(perPlant, 1)));
                    out.add(r("Fruits in the block", n(perPlant * f.dbl("plants", 0), 0)));
                    out.add(r("Expected harvest", n(kg, 0) + " kg", "info"));
                    Double price = f.dbl("price");
                    if (price != null) {
                        out.add(r("Value", n(kg * price, 0)));
                    }
                    if (f.dbl("sample", 0) < 10) {
                        out.add(r("Accuracy", I18n.t("sample at least 10 plants across the block for a reliable estimate"), "warn"));
                    }
                    return out;
                }));

        // ------------------------------------------------------------ M16 spraying
        add(new Calc("tankmix", "M16", "Tank mix",
                "How much product goes in each tank, from the label rate and your sprayer's output. Always follow the label.", null,
                (f, d) -> f.decimal("rate", "Label rate per hectare (L or kg of product)", true).set("rate", 2)
                        .decimal("vol", "Spray volume (L/ha; knapsack 200-400)", true).set("vol", 200)
                        .decimal("tank", "Tank size (L)", true).set("tank", 16)
                        .decimal("area", "Area to spray (m²)", true).set("area", 5000),
                (f, d) -> {
                    List<Row> out = new ArrayList<>();
                    double vol = f.dbl("vol", 1);
                    double tank = f.dbl("tank", 0);
                    double areaHa = f.dbl("area", 0) / 10000;
                    double perTank = f.dbl("rate", 0) * tank / vol;
                    double water = vol * areaHa;
                    out.add(r("Product per tank", String.format(Locale.US, I18n.t("%s mL or g"), n(perTank * 1000, 0)), "info"));
                    out.add(r("Area per tank", n(tank / vol * 10000, 0) + " m²"));
                    out.add(r("Tanks needed", n(Math.ceil(water / tank), 0)));
                    out.add(r("Total product", String.format(Locale.US, I18n.t("%s L or kg"), n(f.dbl("rate", 0) * areaHa, 2))));
                    out.add(r("Total water", n(water, 0) + " L"));
                    out.add(r("Calibrate", I18n.t("spray a measured 100 m² with water first and check the volume used")));
                    return out;
                }));

        // ------------------------------------------------------------ M17 forecast
        add(new Calc("risk", "M17", "Disease risk forecast",
                "Infection risk for common disease groups from today's weather. These are general field rules, not a "
                        + "validated model for one crop: use them to decide when to scout and protect.", null,
                (f, d) -> f.signedDecimal("t", "Average temperature (°C)", true).set("t", 20)
                        .decimal("rh", "Relative humidity (%)", true).set("rh", 85)
                        .decimal("wet", "Hours the leaves stay wet (dew, rain, fog)", true).set("wet", 8),
                (f, d) -> {
                    List<Row> out = new ArrayList<>();
                    int high = 0;
                    for (String[] row : FarmCalc.diseaseRisk(f.dbl("t", 0), f.dbl("rh", 0), f.dbl("wet", 0))) {
                        String kind = "HIGH".equals(row[1]) ? "bad" : "MODERATE".equals(row[1]) ? "warn" : "ok";
                        if ("HIGH".equals(row[1])) {
                            high++;
                        }
                        out.add(r(I18n.t(row[0]), I18n.t(row[1].charAt(0) + row[1].substring(1).toLowerCase(Locale.ROOT)), kind));
                        out.add(r("", row[2]));
                    }
                    out.add(r("Advice", high > 0 ? I18n.t("Scout susceptible crops within 2-3 days and apply protectant "
                            + "measures before infection, not after symptoms.") : I18n.t("Low pressure: keep routine weekly scouting.")));
                    return out;
                }));

        // ------------------------------------------------------------ M19 simulation
        add(new Calc("gdd", "M19", "Crop growth simulation",
                "Simulates development with growing degree days: crops develop by accumulated heat above a base "
                        + "temperature. The degree-day totals are typical values; set your variety's own if you know it.", null,
                (f, d) -> {
                    f.choice("crop", "Crop", new String[]{"Maize (base 10 °C, 1400 °C·days)", "Sorghum (10, 1300)", "Rice (10, 1800)",
                                    "Wheat (0, 1600)", "Tomato (10, 1250)", "Potato (7, 1100)", "Soybean (10, 1300)", "Common bean (10, 1000)"},
                            new String[]{"10/1400", "10/1300", "10/1800", "0/1600", "10/1250", "7/1100", "10/1300", "10/1000"})
                            .decimal("base", "Base temperature (°C)", true).set("base", 10)
                            .decimal("need", "Degree days to maturity (°C·days)", true).set("need", 1400)
                            .signedDecimal("tmax", "Average daily maximum (°C)", true).set("tmax", 30)
                            .signedDecimal("tmin", "Average daily minimum (°C)", true).set("tmin", 18)
                            .integer("days", "Days since planting", true).set("days", 40);
                    f.onChoice("crop", v -> {
                        String[] p = v.split("/");
                        f.set("base", Double.valueOf(p[0])).set("need", Double.valueOf(p[1]));
                    });
                },
                (f, d) -> {
                    List<Row> out = new ArrayList<>();
                    double gdd = FarmCalc.gddPerDay(f.dbl("tmax", 0), f.dbl("tmin", 0), f.dbl("base", 10), 30);
                    double need = f.dbl("need", 1);
                    double days = f.dbl("days", 0);
                    double acc = gdd * days;
                    double pct = Math.min(100, acc / need * 100);
                    out.add(r("Degree days per day", String.format(Locale.US, I18n.t("%s °C·days"), n(gdd, 1))));
                    out.add(r("Accumulated", String.format(Locale.US, I18n.t("%s of %s °C·days"), n(acc, 0), n(need, 0))));
                    out.add(r("Development", n(pct, 0) + " %", "info"));
                    String stage = pct < 10 ? "Germination and emergence" : pct < 45 ? "Vegetative growth"
                            : pct < 60 ? "Flowering" : pct < 95 ? "Grain or fruit filling" : "Maturity";
                    out.add(r("Stage", I18n.t(stage)));
                    if (gdd <= 0) {
                        out.add(r("Maturity", I18n.t("no development: temperatures are below the base"), "warn"));
                    } else {
                        double total = need / gdd;
                        out.add(r("Days to maturity", String.format(Locale.US, I18n.t("%s days from planting"), n(total, 0))));
                        out.add(r("Days left", n(Math.max(0, total - days), 0)));
                    }
                    return out;
                }));
        add(new Calc("profit", "M19", "Cost and profit: compare two scenarios",
                "Compares two ways of growing a crop (for example, low and high input) and finds the better one.", null,
                (f, d) -> f.decimal("ha", "Area (ha)", true).set("ha", 1)
                        .decimal("ya", "A: yield (t/ha)", true).set("ya", 4)
                        .decimal("pa", "A: price per kg", true).set("pa", 0.3)
                        .decimal("ca", "A: cost per ha", true).set("ca", 600)
                        .decimal("yb", "B: yield (t/ha)", true).set("yb", 5)
                        .decimal("pb", "B: price per kg", true).set("pb", 0.3)
                        .decimal("cb", "B: cost per ha", true).set("cb", 800),
                (f, d) -> {
                    List<Row> out = new ArrayList<>();
                    double ha = f.dbl("ha", 0);
                    double pa = FarmCalc.profit(ha, f.dbl("ya", 0), f.dbl("pa", 0), f.dbl("ca", 0));
                    double pb = FarmCalc.profit(ha, f.dbl("yb", 0), f.dbl("pb", 0), f.dbl("cb", 0));
                    out.add(r("Profit A", n(pa, 0), pa >= 0 ? "ok" : "bad"));
                    out.add(r("Profit B", n(pb, 0), pb >= 0 ? "ok" : "bad"));
                    out.add(r("Break-even yield A", n(FarmCalc.breakEvenYieldT(f.dbl("ca", 0), f.dbl("pa", 1)), 2) + " t/ha"));
                    out.add(r("Break-even yield B", n(FarmCalc.breakEvenYieldT(f.dbl("cb", 0), f.dbl("pb", 1)), 2) + " t/ha"));
                    double extraCost = (f.dbl("cb", 0) - f.dbl("ca", 0)) * ha;
                    double extraProfit = pb - pa;
                    out.add(r("Better option", pa == pb ? I18n.t("equal") : pa > pb ? String.format(Locale.US, I18n.t("A, by %s"), n(pa - pb, 0))
                            : String.format(Locale.US, I18n.t("B, by %s"), n(pb - pa, 0)), "info"));
                    if (extraCost != 0) {
                        out.add(r("Return on B's extra cost", String.format(Locale.US, I18n.t("%s per 1 spent"),
                                n((extraProfit + extraCost) / extraCost, 2))));
                    }
                    return out;
                }));
        add(new Calc("vpd", "M19", "Climate and microclimate",
                "Vapour pressure deficit and dew point from temperature and humidity: the main measures of how "
                        + "the air affects transpiration and disease.", null,
                (f, d) -> f.signedDecimal("t", "Air temperature (°C)", true).set("t", 25)
                        .decimal("rh", "Relative humidity (%)", true).set("rh", 70),
                (f, d) -> {
                    List<Row> out = new ArrayList<>();
                    double t = f.dbl("t", 0);
                    double rh = Math.max(1, Math.min(100, f.dbl("rh", 0)));
                    double vpd = FarmCalc.vpdKpa(t, rh);
                    out.add(r("VPD", n(vpd, 2) + " kPa", vpd < 0.4 || vpd > 1.6 ? "warn" : "ok"));
                    out.add(r("Saturation vapour pressure", n(FarmCalc.saturationVpKpa(t), 2) + " kPa"));
                    out.add(r("Dew point", n(FarmCalc.dewPointC(t, rh), 1) + " °C"));
                    out.add(r("Reading", vpd < 0.4 ? I18n.t("Very humid: high risk of fungal disease and weak transpiration.")
                            : vpd < 0.8 ? I18n.t("Humid: good for propagation and seedlings.")
                            : vpd <= 1.2 ? I18n.t("Ideal for most growing crops.")
                            : vpd <= 1.6 ? I18n.t("Dry: fine for flowering and fruiting crops, watch irrigation.")
                            : I18n.t("Very dry: plants close their stomata; shade, mist or irrigate.")));
                    return out;
                }));
    }
}
