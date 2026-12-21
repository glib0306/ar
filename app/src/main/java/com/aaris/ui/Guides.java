package com.aaris.ui;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Offline reference guides shown by {@link GuideActivity}. The text is general good practice;
 * every guide tells the reader to follow local rules and product labels where they apply.
 */
public final class Guides {
    private Guides() {
    }

    public static final class Guide {
        public final String id;
        public final String module;
        public final String title;
        public final String intro;
        /** Alternating heading and body text. */
        public final String[] sections;
        /** "Label>TARGET" links to related tools, opened like module buttons. */
        public final String[] links;

        Guide(String id, String module, String title, String intro, String[] sections, String[] links) {
            this.id = id;
            this.module = module;
            this.title = title;
            this.intro = intro;
            this.sections = sections;
            this.links = links;
        }
    }

    private static final Map<String, Guide> BY_ID = new LinkedHashMap<>();

    public static Guide byId(String id) {
        return BY_ID.get(id);
    }

    public static java.util.Collection<Guide> all() {
        return BY_ID.values();
    }

    private static void add(Guide g) {
        BY_ID.put(g.id, g);
    }

    private static String[] s(String... x) {
        return x;
    }

    static {
        add(new Guide("operation", "M13", "Machinery operation guide",
                "Safe daily use of tractors and implements. Read the operator's manual of each machine first.",
                s("Before starting",
                        "• Walk around the machine: leaks, damaged hoses, loose wheel nuts, tyre pressure and cuts.\n"
                                + "• Check engine oil, coolant, hydraulic oil and fuel on level ground with the engine cold.\n"
                                + "• Clean the air filter pre-cleaner in dusty work; empty the fuel water trap.\n"
                                + "• Grease the daily grease points listed in the manual.\n"
                                + "• Check that every PTO shaft guard and shield is in place and turns freely.",
                        "Starting and driving",
                        "• Start only from the driver's seat, in neutral, with the PTO off and nobody near the machine.\n"
                                + "• Wear the seat belt whenever the tractor has a roll-over protective structure (ROPS); keep the ROPS up.\n"
                                + "• No riders unless there is a proper seat for them.\n"
                                + "• Drive slowly on slopes, across ditches and on rough ground; keep heavy implements low.\n"
                                + "• On steep slopes travel up and down, not across; add front weights when a heavy implement is on the rear.",
                        "Hitching and the PTO",
                        "• Hitch only to the drawbar or the three-point linkage: never to the axle or the top link (rear overturn risk).\n"
                                + "• Back up slowly to the implement; nobody between the tractor and the implement while it moves.\n"
                                + "• Disengage the PTO, stop the engine and take the key before you clear a blockage, adjust or grease.\n"
                                + "• Never step over a turning PTO shaft; keep loose clothing and long hair away.",
                        "Implements",
                        "• Ploughs and harrows: set working depth and levelling on the linkage before entering the field.\n"
                                + "• Planters: check seed rate and spacing on 20-50 m and adjust before planting the field.\n"
                                + "• Sprayers: calibrate with water first; wear the protective equipment the label requires.\n"
                                + "• Harvesters: stop the machine fully before clearing blockages; use the tool, never your hand.",
                        "After work",
                        "• Park on level ground, lower implements, set the parking brake, stop the engine, take the key.\n"
                                + "• Clean off mud and crop residue; check for damage and log hours and fuel under Fuel & Cost.\n"
                                + "• Before storing for the season: wash, grease, touch up paint, store under cover, take weight off tyres."),
                s("Maintenance & Service>MACHINES", "Machinery Register>MACHINES", "Farm tasks>TASKS")));

        add(new Guide("beekeeping", "M15", "Beekeeping guide",
                "Keeping honey bees for honey and pollination, and protecting them on the farm.",
                s("Siting the hives",
                        "• Morning sun and afternoon shade, shelter from strong wind, entrance away from paths and animals.\n"
                                + "• Clean water within a few hundred metres; a shallow dish with stones so bees do not drown.\n"
                                + "• Flowering crops, trees and hedges within 1-2 km provide forage through the season.",
                        "Hives and equipment",
                        "• Top-bar hives are cheap and simple; frame hives (Langstroth type) give more honey and easier inspection.\n"
                                + "• Protective veil, gloves, smoker, hive tool and a bee brush.",
                        "Inspections",
                        "• Every 7-14 days in the active season, on warm calm days, with gentle smoke at the entrance.\n"
                                + "• Look for: eggs and young larvae (a laying queen), capped brood in a compact pattern, stores of "
                                + "honey and pollen, space to expand, signs of disease or pests.\n"
                                + "• Queen cells on the lower edge of combs mean the colony is preparing to swarm: give space or split it.",
                        "Pests and diseases",
                        "• Varroa mites: check monthly (sugar roll or alcohol wash of about 300 bees). Treat when counts exceed "
                                + "about 3 mites per 100 bees, using a product registered for bees.\n"
                                + "• Small hive beetle, wax moth and ants: keep colonies strong and the apiary clean.\n"
                                + "• Foul brood (sunken, perforated cappings with a bad smell): report to the bee officer.",
                        "Harvest",
                        "• Take only frames that are at least 80 % capped; leave enough honey for the colony to survive the dearth.\n"
                                + "• Extract in a clean, bee-tight room; strain and store in clean, dry, sealed containers.",
                        "Protecting bees from sprays",
                        "• Do not spray insecticides on flowering crops or weeds in flower.\n"
                                + "• Spray in the evening when bees are not foraging, and tell beekeepers nearby in advance.\n"
                                + "• Choose products and formulations labelled low risk to bees."),
                s("Crop–pollinator match>GUIDE:pollinator", "Spray records>SPRAY", "Insect observations>OBS")));

        add(new Guide("pollinator", "M15", "Crop–pollinator match",
                "How much each crop depends on animal pollinators, after the global review by Klein et al. (2007). "
                        + "Yield loss without pollinators: essential > 90 %, high 40-90 %, modest 10-40 %, little < 10 %.",
                s("Essential",
                        "Melon, watermelon, pumpkin and squash (honey bees, bumblebees, squash bees), cocoa (midges), kiwifruit.",
                        "High",
                        "Apple, pear, almond, cherry, avocado, blueberry, mango, cucumber (honey bees, bumblebees, solitary bees, flies).",
                        "Modest",
                        "Coffee, coconut, cotton, sunflower, soybean, strawberry, eggplant, faba bean.",
                        "Little",
                        "Tomato and pepper (self-pollinating; bumblebees or vibration improve fruit set under cover), citrus, common bean.",
                        "Wind-pollinated or not needed",
                        "Maize, rice, wheat, sorghum, millet (wind); cassava, potato, sweet potato and banana are grown from "
                                + "cuttings, tubers or suckers, so pollination does not affect the crop.",
                        "Encouraging pollinators",
                        "• Keep flowering strips, hedges and trees around fields.\n"
                                + "• Leave some bare ground and dead wood for wild bees to nest.\n"
                                + "• Place 2-5 honey bee hives per hectare in high-dependence crops at flowering.\n"
                                + "• Avoid insecticides on flowering crops (see the beekeeping guide)."),
                s("Beekeeping guide>GUIDE:beekeeping", "Crop library>CROPS")));

        add(new Guide("hydro", "M05", "Hydroponic setup",
                "Choosing and running a soilless system.",
                s("Systems",
                        "• NFT (nutrient film): a thin stream in sloped channels (1-3 % slope, 1-2 L/min per channel). Best for "
                                + "lettuce and herbs.\n"
                                + "• Deep water culture (rafts): plants float on aerated solution. Simple and forgiving for leafy greens.\n"
                                + "• Ebb and flow: trays flood and drain several times a day. Herbs, seedlings, potted plants.\n"
                                + "• Drip on substrate (coco coir, perlite, rockwool): fruiting crops such as tomato, pepper, cucumber; "
                                + "aim for 10-20 % drainage.\n"
                                + "• Vertical towers and A-frames: NFT or drip in vertical form; many plants per m² of floor.",
                        "Solution targets",
                        "• pH 5.5-6.5 (check daily; adjust slowly with acid or base made for hydroponics).\n"
                                + "• EC (mS/cm): leafy greens 1.2-1.8, herbs 1.0-1.6, strawberry 1.8-2.2, tomato and pepper 2.0-3.5.\n"
                                + "• Water temperature 18-22 °C; warmer water holds less oxygen and favours root rot.\n"
                                + "• Keep oxygen high: air stones or falling water in every reservoir.",
                        "Routine",
                        "• Top up with water daily and correct EC and pH.\n"
                                + "• Replace the whole solution every 2-3 weeks, or when EC drifts and will not hold.\n"
                                + "• Check roots: white and firm is healthy; brown, slimy roots mean too warm or too little oxygen.\n"
                                + "• Clean and disinfect channels, trays and reservoirs between crops.",
                        "Water source",
                        "• Test the raw water: high sodium, chloride or bicarbonate (above about 100 ppm) needs treating or a "
                                + "different source; rainwater is often best."),
                s("Nutrient recipe>CALC:nutrient", "Lighting (DLI)>CALC:light", "Vertical units>VERTICAL")));

        add(new Guide("timing", "M16", "Herbicide timing and application",
                "When and how to apply herbicides so they work and stay on target. The product label is the legal "
                        + "instruction: follow its crop, rate, timing and safety intervals.",
                s("Timing by type",
                        "• Pre-plant burn-down: kills emerged weeds before sowing or planting.\n"
                                + "• Pre-emergence: on a fine, moist seedbed before weeds emerge; most need 10-15 mm of rain or "
                                + "irrigation within a few days to activate.\n"
                                + "• Post-emergence: annual broadleaf weeds at the 2-4 leaf stage, grasses before tillering. Large "
                                + "weeds need higher rates and often survive.\n"
                                + "• Perennial weeds (nutsedge, couch grass, cogongrass): systemic products when the weed is actively "
                                + "growing and moving sugars to its roots, often at bud or flowering stage.",
                        "Weather",
                        "• Wind 3-15 km/h, blowing away from sensitive crops; never in calm, hot conditions with a temperature "
                                + "inversion (drift travels far).\n"
                                + "• Temperature roughly 10-25 °C; weeds under drought or heat stress absorb less.\n"
                                + "• Rain-free period after spraying as the label says (rainfast time).",
                        "Application",
                        "• Use flat-fan or air-induction (low-drift) nozzles at the pressure the nozzle chart gives.\n"
                                + "• Calibrate the sprayer and use the tank mix calculator for product per tank.\n"
                                + "• Wear the protective equipment the label requires; mix in a ventilated place away from water.\n"
                                + "• Triple-rinse empty containers into the tank; never reuse them for food or water.\n"
                                + "• Clean the sprayer thoroughly after hormone herbicides (2,4-D, dicamba) before spraying broadleaf crops.",
                        "Resistance",
                        "• Rotate herbicides with different modes of action (HRAC groups) and combine with cultivation, "
                                + "mulch and crop competition. Weeds that survive a correct application may be resistant."),
                s("Tank mix calculator>CALC:tankmix", "Spray records>SPRAY", "Herbicide recommendation>GUIDE:herbicide")));

        add(new Guide("herbicide", "M16", "Herbicide recommendation",
                "Integrated control for the weeds in your library. Chemical control is one tool among several; use "
                        + "only products registered locally for the crop, at the label rate.",
                s("Principles",
                        "1. Prevent: clean seed and machinery, do not let weeds set seed, compost manure fully.\n"
                                + "2. Cultural: competitive varieties, narrow rows, timely planting, cover crops and mulch.\n"
                                + "3. Mechanical: hoeing, inter-row cultivation and hand pulling while weeds are small.\n"
                                + "4. Chemical: choose by weed type (grass, broadleaf or sedge), crop safety (selectivity), timing and "
                                + "mode of action; rotate modes of action."),
                s("Timing & application>GUIDE:timing", "Tank mix calculator>CALC:tankmix", "Spray records>SPRAY", "Weed profiles>DISEASES")));

        add(new Guide("standards", "M20", "Standards and reference",
                "Good agricultural practice (GAP) essentials, safety intervals and unit conversions. Certification schemes "
                        + "(national GAP, GLOBALG.A.P., organic) have their own detailed checklists.",
                s("Record keeping",
                        "• Keep records of fields, plantings, fertilizer, sprays, irrigation water, harvests and sales. AARIS "
                                + "stores all of these on the phone; back them up regularly.\n"
                                + "• Give every harvest lot a code (field, crop, date) so produce can be traced.",
                        "Pesticides",
                        "• Use only products registered for the crop, at the label rate, by trained people with protective equipment.\n"
                                + "• PHI (pre-harvest interval): days between the last spray and harvest. Harvesting earlier can leave "
                                + "residues above the legal limit (MRL).\n"
                                + "• REI (re-entry interval): hours before people may enter the treated area without protection.\n"
                                + "• Store products locked, dry, in original containers, away from food, feed and water.",
                        "Water and hygiene",
                        "• Irrigation water for crops eaten raw should be tested for faecal contamination.\n"
                                + "• Workers need toilets and hand-washing facilities; clean harvest containers and tools.",
                        "Animal welfare",
                        "• The five freedoms: from hunger and thirst; discomfort; pain, injury and disease; fear and distress; and "
                                + "freedom to express normal behaviour.\n"
                                + "• Respect withdrawal periods after veterinary medicines before selling milk, eggs or meat.",
                        "Units and conversions",
                        "• 1 ha = 10,000 m² = 2.471 acres; 1 acre = 4,047 m².\n"
                                + "• 1 mm of rain or irrigation on 1 m² = 1 litre; on 1 ha = 10 m³.\n"
                                + "• 1 bar = 100 kPa ≈ 10.2 m of water head ≈ 14.5 psi.\n"
                                + "• ppm = mg/L; EC 1 mS/cm ≈ 640-700 ppm of dissolved salts.\n"
                                + "• P = P₂O₅ × 0.436; K = K₂O × 0.830; 1 kW = 1.34 hp.\n"
                                + "• 1 t/ha = 100 kg per 1,000 m² = 0.1 kg/m²."),
                s("Spray records>SPRAY", "Local database>DBSTATS", "Backup>BACKUP")));
    }
}
