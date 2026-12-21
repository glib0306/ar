package com.aaris.data;

import com.aaris.core.Perm;
import com.aaris.data.entity.CropSpecies;
import com.aaris.data.entity.Disease;
import com.aaris.data.entity.Permission;
import com.aaris.data.entity.Role;
import com.aaris.data.entity.RolePermission;
import com.aaris.service.SettingsService;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Seeds roles, permissions and a starter agricultural knowledge base on first launch.
 * Crop values are general reference ranges from common extension literature; they vary by
 * variety and climate and can be edited in the app.
 */
public final class KnowledgeSeeder {
    private static final int SEED_VERSION = 2;

    private KnowledgeSeeder() {
    }

    public static void seed(AppDatabase db, SettingsService settings) {
        db.runInTransaction(() -> {
            seedSecurity(db);
            int version = settings.getInt(SettingsService.SEED_VERSION, 0);
            if (version < SEED_VERSION) {
                if (version < 1 && db.crops().countCrops() == 0) {
                    seedKnowledge(db);
                }
                if (version < 2) {
                    seedWeeds(db);
                }
                settings.put(SettingsService.SEED_VERSION, String.valueOf(SEED_VERSION));
            }
        });
    }

    private static void seedSecurity(AppDatabase db) {
        Map<String, Long> permIds = new HashMap<>();
        for (String code : Perm.ALL) {
            Permission p = db.users().findPermission(code);
            if (p == null) {
                p = new Permission();
                p.code = code;
                p.id = db.users().insertPermission(p);
            }
            permIds.put(code, p.id);
        }
        Map<String, List<String>> grants = new HashMap<>();
        grants.put(Perm.ROLE_ADMIN, Arrays.asList(Perm.ALL));
        grants.put(Perm.ROLE_MANAGER, Arrays.asList(Perm.RECORD_CREATE, Perm.RECORD_EDIT, Perm.RECORD_DELETE,
                Perm.BACKUP_MANAGE, Perm.MODEL_MANAGE, Perm.SETTINGS_MANAGE));
        grants.put(Perm.ROLE_WORKER, Arrays.asList(Perm.RECORD_CREATE, Perm.RECORD_EDIT));
        grants.put(Perm.ROLE_VIEWER, Arrays.<String>asList());
        String[] descriptions = {
                "Full access including user management",
                "Manages records, backups and AI models",
                "Creates and edits field records",
                "Read-only access"};
        for (int i = 0; i < Perm.ROLES.length; i++) {
            String name = Perm.ROLES[i];
            Role role = db.users().findRole(name);
            if (role == null) {
                role = new Role();
                role.name = name;
                role.description = descriptions[i];
                role.id = db.users().insertRole(role);
            }
            for (String code : grants.get(name)) {
                RolePermission rp = new RolePermission();
                rp.roleId = role.id;
                rp.permissionId = permIds.get(code);
                db.users().insertRolePermission(rp);
            }
        }
    }

    private static long crop(AppDatabase db, String name, String sci, String family, double tMin, double tMax,
                             double water, double phMin, double phMax, double rowCm, double plantCm, int days,
                             String stages, String soil, String nutrients) {
        CropSpecies c = new CropSpecies();
        c.commonName = name;
        c.scientificName = sci;
        c.family = family;
        c.tempMinC = tMin;
        c.tempMaxC = tMax;
        c.waterMmSeason = water;
        c.soilPhMin = phMin;
        c.soilPhMax = phMax;
        c.rowSpacingCm = rowCm;
        c.plantSpacingCm = plantCm;
        c.daysToMaturity = days;
        c.growthStages = stages;
        c.soilNotes = soil;
        c.nutrientNotes = nutrients;
        c.notes = "Reference values; adjust for local variety and climate.";
        return db.crops().insertCrop(c);
    }

    private static void disease(AppDatabase db, Long cropId, String category, String name, String agent,
                                String symptoms, String conditions, String treatment) {
        Disease d = new Disease();
        d.cropSpeciesId = cropId;
        d.category = category;
        d.name = name;
        d.causalAgent = agent;
        d.symptoms = symptoms;
        d.conditions = conditions;
        d.treatmentReference = treatment;
        db.crops().insertDisease(d);
    }

    private static void seedKnowledge(AppDatabase db) {
        String veg = "Germination, seedling, vegetative, flowering, fruiting, maturity";
        long tomato = crop(db, "Tomato", "Solanum lycopersicum", "Solanaceae", 18, 29, 500, 6.0, 6.8, 120, 45, 80, veg,
                "Deep, well-drained loam rich in organic matter.",
                "Moderate N; high K during fruiting; steady Ca and water supply help prevent blossom-end rot.");
        long potato = crop(db, "Potato", "Solanum tuberosum", "Solanaceae", 15, 20, 600, 5.0, 6.5, 75, 30, 100,
                "Sprout development, vegetative growth, tuber initiation, tuber bulking, maturation",
                "Loose, well-drained sandy loam; slightly acidic soil reduces common scab.",
                "High K demand; split N applications; P supports tuber set.");
        long maize = crop(db, "Maize", "Zea mays", "Poaceae", 18, 32, 600, 5.8, 7.0, 75, 20, 110,
                "Emergence (VE), vegetative stages (V1-VT), silking (R1), grain fill (R2-R5), maturity (R6)",
                "Deep, fertile, well-drained soils.",
                "High N demand, most of it between V6 and silking; Zn deficiency common on alkaline soils.");
        long wheat = crop(db, "Wheat", "Triticum aestivum", "Poaceae", 12, 25, 500, 6.0, 7.5, 18, 3, 120,
                "Germination, tillering, stem elongation, booting, heading, flowering, grain fill, ripening",
                "Well-drained loams and clay loams.",
                "N at tillering and stem elongation; S needed for grain protein.");
        long rice = crop(db, "Rice", "Oryza sativa", "Poaceae", 20, 35, 1200, 5.5, 6.5, 20, 20, 120,
                "Seedling, tillering, panicle initiation, booting, heading, flowering, grain fill, maturity",
                "Clay or clay loam that holds standing water.",
                "Split N applications; Zn deficiency common in flooded soils.");
        long soybean = crop(db, "Soybean", "Glycine max", "Fabaceae", 20, 30, 500, 6.0, 7.0, 76, 5, 100,
                "Emergence, vegetative nodes (V1-Vn), flowering (R1-R2), pod set (R3-R4), seed fill (R5-R6), maturity",
                "Well-drained loam; avoid waterlogging.",
                "Fixes its own N with rhizobia inoculant; responds to P and K.");
        long lettuce = crop(db, "Lettuce", "Lactuca sativa", "Asteraceae", 15, 20, 300, 6.0, 7.0, 40, 30, 55,
                "Germination, seedling, rosette, head formation, maturity (bolting in heat)",
                "Fertile, moisture-retentive soil; shallow roots.",
                "Moderate N; even moisture prevents tipburn.");
        long cucumber = crop(db, "Cucumber", "Cucumis sativus", "Cucurbitaceae", 18, 30, 450, 5.5, 7.0, 150, 40, 60,
                "Germination, vining, flowering, fruit set, harvest",
                "Warm, well-drained soil high in organic matter.",
                "Balanced NPK; high K during fruiting.");
        long onion = crop(db, "Onion", "Allium cepa", "Amaryllidaceae", 13, 24, 450, 6.0, 7.0, 30, 10, 120,
                "Germination, leaf growth, bulb initiation, bulbing, maturity",
                "Friable, well-drained soil; poor competitor with weeds.",
                "N early in growth; S affects pungency.");
        long pepper = crop(db, "Pepper", "Capsicum annuum", "Solanaceae", 18, 30, 600, 6.0, 6.8, 75, 45, 80, veg,
                "Warm, well-drained loam.",
                "Moderate N; K and Ca during fruiting.");
        long strawberry = crop(db, "Strawberry", "Fragaria × ananassa", "Rosaceae", 15, 26, 500, 5.5, 6.5, 90, 30, 90,
                "Establishment, runner growth, flowering, fruiting, dormancy",
                "Raised beds of well-drained sandy loam.",
                "Moderate N; excess N gives soft fruit; K improves fruit quality.");
        long cabbage = crop(db, "Cabbage", "Brassica oleracea var. capitata", "Brassicaceae", 15, 20, 450, 6.0, 7.5, 60, 45, 85,
                "Germination, seedling, leaf expansion, head formation, maturity",
                "Fertile, moisture-retentive soil; liming helps control clubroot.",
                "High N and K; B and Mo deficiencies occur on poor soils.");

        disease(db, tomato, "DISEASE", "Early blight", "Alternaria solani (fungus)",
                "Brown spots with concentric rings on older leaves, yellowing around lesions, leaf drop from the base upward.",
                "Warm, humid weather; leaf wetness; stressed plants.",
                "Remove infected lower leaves, mulch, rotate crops for 2-3 years, use fungicides registered locally.");
        disease(db, tomato, "DISEASE", "Late blight", "Phytophthora infestans (oomycete)",
                "Large water-soaked grey-green lesions on leaves and stems, white growth on leaf undersides in humid weather, rapid collapse.",
                "Cool, wet weather (10-25 °C) with long leaf wetness.",
                "Destroy infected plants, avoid overhead irrigation, apply protectant fungicides per local guidance.");
        disease(db, tomato, "DISORDER", "Blossom-end rot", "Calcium deficiency in fruit, usually from irregular watering",
                "Dark, sunken, leathery patch at the blossom end of fruit.",
                "Fluctuating soil moisture, high salinity, excess N.",
                "Keep soil moisture even; test soil Ca and pH before adding calcium.");
        disease(db, potato, "DISEASE", "Potato late blight", "Phytophthora infestans (oomycete)",
                "Dark water-soaked lesions on leaves with pale halo, white sporulation underneath, brown rot in tubers.",
                "Cool, wet weather.",
                "Certified seed, destroy volunteer plants, protectant fungicides per local guidance, hill tubers well.");
        disease(db, maize, "DISEASE", "Northern corn leaf blight", "Exserohilum turcicum (fungus)",
                "Long, cigar-shaped grey-green to tan lesions on leaves, starting on lower leaves.",
                "Moderate temperatures with heavy dew.",
                "Resistant hybrids, residue management, rotation.");
        disease(db, maize, "PEST", "Fall armyworm", "Spodoptera frugiperda (moth larva)",
                "Ragged holes in leaves, sawdust-like frass in the whorl, larvae with inverted Y mark on head.",
                "Warm climates; migrates seasonally.",
                "Scout the whorl, conserve natural enemies, use locally approved biological or chemical controls at threshold.");
        disease(db, wheat, "DISEASE", "Leaf rust", "Puccinia triticina (fungus)",
                "Small round orange-brown pustules scattered on leaves that rub off as powder.",
                "Mild temperatures with dew.",
                "Resistant varieties, timely fungicide where economic thresholds are reached.");
        disease(db, rice, "DISEASE", "Rice blast", "Magnaporthe oryzae (fungus)",
                "Diamond-shaped lesions with grey centres and brown margins on leaves; neck rot of panicles.",
                "High humidity, excess N, cool nights.",
                "Resistant varieties, balanced N, locally registered fungicides.");
        disease(db, cucumber, "DISEASE", "Powdery mildew", "Podosphaera xanthii (fungus)",
                "White powdery spots on upper leaf surfaces that spread to cover leaves, yellowing.",
                "Dry days with humid nights; dense canopy.",
                "Resistant varieties, good air flow, sulfur or registered fungicides.");
        disease(db, lettuce, "DISEASE", "Downy mildew", "Bremia lactucae (oomycete)",
                "Yellow angular patches limited by veins, white fluffy growth on leaf undersides.",
                "Cool, moist conditions.",
                "Resistant varieties, avoid leaf wetness, spacing for air flow.");
        disease(db, null, "PEST", "Aphids", "Aphididae (e.g. Myzus persicae)",
                "Clusters of small soft-bodied insects on shoots and leaf undersides, curled leaves, sticky honeydew, sooty mould.",
                "Mild weather, excess N.",
                "Encourage ladybirds and parasitoids, monitor with yellow traps, use selective products only at threshold.");
        disease(db, null, "PEST", "Whitefly", "Bemisia tabaci / Trialeurodes vaporariorum",
                "Tiny white flying insects under leaves, honeydew, yellowing; vector of plant viruses.",
                "Warm greenhouses and summers.",
                "Yellow sticky traps, insect netting, biological control (Encarsia, Eretmocerus).");
    }

    /** Version 2: common weeds for M16. Adds only names that are not in the library yet. */
    private static void seedWeeds(AppDatabase db) {
        java.util.Set<String> have = new java.util.HashSet<>();
        for (Disease d : db.crops().allDiseases()) {
            have.add(d.name.toLowerCase(java.util.Locale.ROOT));
        }
        String[][] weeds = {
                {"Goat weed", "Ageratum conyzoides (annual broadleaf, Asteraceae)",
                        "Hairy upright stems, opposite egg-shaped toothed leaves, small blue to white flower heads in clusters; strong smell when crushed.",
                        "Moist, fertile cultivated land in the tropics and subtropics; sets seed within a few weeks.",
                        "Hoe or hand-pull before flowering, mulch, keep a closed crop canopy; herbicides only as registered locally."},
                {"Purple nutsedge", "Cyperus rotundus (perennial sedge)",
                        "Triangular stems, glossy leaves in threes from the base, reddish-purple spikelets; chains of underground tubers.",
                        "Warm, moist soils; tubers survive tillage and resprout; pierces thin plastic mulch.",
                        "Repeated shallow tillage in dry weather to exhaust tubers, shading cover crops, thick organic mulch; registered herbicides."},
                {"Redroot pigweed", "Amaranthus retroflexus (annual broadleaf)",
                        "Rough hairy stem, reddish taproot, oval leaves, dense bristly green flower spikes; one plant can shed very many seeds.",
                        "Warm, fertile, disturbed soils; emerges through the season.",
                        "Remove before seed set; herbicide resistance is common in Amaranthus, so rotate modes of action and combine with tillage."},
                {"Barnyard grass", "Echinochloa crus-galli (annual grass)",
                        "Flattened stems, no ligule where leaf meets stem (key feature), purplish seed heads with bristly spikelets.",
                        "Wet soils and rice fields; competes strongly with rice and maize.",
                        "Clean seed, good water management in rice, timely hand or mechanical weeding; registered herbicides."},
                {"Parthenium weed", "Parthenium hysterophorus (annual broadleaf)",
                        "Deeply lobed pale-green leaves, many small white flower heads; causes skin and breathing allergies in people and animals.",
                        "Roadsides, pastures and cropland in warm regions; spreads with vehicles, seed and water.",
                        "Remove before flowering wearing gloves, keep pastures competitive; biological control agents are used in some countries."},
                {"Striga (witchweed)", "Striga hermonthica (parasitic annual)",
                        "Pink-purple flowers on short stems at the base of cereals; the crop is stunted and wilts before Striga emerges.",
                        "Low-fertility soils under continuous maize, sorghum or millet; seed stays viable in soil for many years.",
                        "Rotate with legumes, use resistant or tolerant varieties, push-pull with Desmodium, add manure or nitrogen, pull before seeding."},
                {"Cogongrass", "Imperata cylindrica (perennial grass)",
                        "Upright leaves with an off-centre white midrib and sharp tips, white fluffy seed heads, dense mats of sharp rhizomes.",
                        "Disturbed, burned or low-fertility land; burning favours it.",
                        "Repeated deep tillage of rhizomes, shading cover crops; herbicides as registered locally."},
                {"Benghal dayflower", "Commelina benghalensis (creeping annual or perennial)",
                        "Fleshy creeping stems that root at the nodes, small blue flowers inside folded leaf-like bracts; also forms underground seeds.",
                        "Moist cropland; cut stems re-root, so hoeing alone can spread it.",
                        "Remove uprooted plants from the field, hoe early, mulch; registered herbicides."},
        };
        for (String[] w : weeds) {
            if (!have.contains(w[0].toLowerCase(java.util.Locale.ROOT))) {
                disease(db, null, "WEED", w[0], w[1], w[2], w[3], w[4]);
            }
        }
    }
}
