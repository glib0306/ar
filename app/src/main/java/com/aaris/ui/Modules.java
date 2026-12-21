package com.aaris.ui;

import java.util.Arrays;
import java.util.List;

/**
 * The 20 AARIS modules, numbered and named as in the design screens (M01 Crop AR ... M20
 * Knowledge Center). Each module screen is built from this description by {@link ModuleActivity}.
 *
 * <p>Tabs, actions, chips and bottom-bar items are written "Label>TARGET". TARGET names a working
 * screen (see {@link ModuleActivity#open}): a list such as CROPS, or a parameterised screen such
 * as CALC:pump, GUIDE:hydro, ENV:Greenhouse, MODEL3D:greenhouse:GABLE or TASKS:M13. A chip
 * without a target is a category that filters the module's information panel.
 */
public final class Modules {
    public enum Status { BUILT, PARTIAL, PLANNED }

    public static final class Module {
        public final String code;
        public final String emoji;
        public final String name;
        public final String tagline;
        public final Status status;
        public final String phase;
        public final String[] tabs;
        public final String panelTitle;
        public final String[] actions;
        public final String chipTitle;
        /** Static chip labels, or "@CROPS", "@DISEASES", "@PESTS", "@WEEDS" to list records from the knowledge base. */
        public final String[] chips;
        public final String[] bottom;
        /** Optional workflow steps shown as a row of icons with arrows. */
        public final String flowTitle;
        public final String[] flow;
        /** M01/M02 use the camera shutter row (Gallery, Capture, AR View) instead of a bottom bar. */
        public final boolean shutter;

        Module(String code, String emoji, String name, String tagline, Status status, String phase,
               String[] tabs, String panelTitle, String[] actions, String chipTitle, String[] chips,
               String[] bottom, String flowTitle, String[] flow, boolean shutter) {
            this.code = code;
            this.emoji = emoji;
            this.name = name;
            this.tagline = tagline;
            this.status = status;
            this.phase = phase;
            this.tabs = tabs;
            this.panelTitle = panelTitle;
            this.actions = actions;
            this.chipTitle = chipTitle;
            this.chips = chips;
            this.bottom = bottom;
            this.flowTitle = flowTitle;
            this.flow = flow;
            this.shutter = shutter;
        }

        public String title() {
            return code + ". " + I18n.t(name);
        }

        public boolean planned() {
            return status == Status.PLANNED;
        }
    }

    private static String[] a(String... s) {
        return s;
    }

    public static final List<Module> ALL = Arrays.asList(
            new Module("M01", "🌱", "Crop AR Intelligence", "Identify • Analyze • Visualize • Manage", Status.BUILT, "4",
                    a("Identify>CAMERA", "Details>CROPS", "Growth>CROPS", "Cultivation>PLANS", "Records>OBS"),
                    "Crop Information",
                    a("Plant Info>CROPS", "Growing Guide>CROPS", "Requirements>CROPS", "3D Model (AR)>GLB:plant_anatomy.glb", "Save Record>OBS"),
                    "Crop library", a("@CROPS"),
                    null, null, null, true),
            new Module("M02", "🐞", "Plant Disease & Pest", "Detect • Diagnose • Treat • Prevent", Status.BUILT, "4",
                    a("Detection>CAMERA", "Disease>DISEASES", "Pest>DISEASES", "Treatment>DISEASES", "Prevent>DISEASES"),
                    "Disease Information",
                    a("Disease Info>DISEASES", "Treatment Guide>DISEASES", "Prevention Plan>DISEASES", "Spray Schedule>SPRAY", "Record & Monitor>OBS"),
                    "Diseases in library", a("@DISEASES"),
                    null, null, null, true),
            new Module("M03", "📐", "Crop Layout & Planning AR", "Design • Plan • Measure • Optimize", Status.BUILT, "4",
                    a("Layout>PLANS", "Planning>PLANNER", "Measurement>AR", "Rotation>ROTATION", "Schedule>PLANS"),
                    "Field Plan",
                    a("3D Layout (AR)>AR3D", "Greenhouse Plan>M04", "Vertical Farming>M05", "Irrigation Design>IRRIGATION",
                            "Fertilizer Plan>SOIL", "Yield Forecast>PLANNER", "Rows in the field (AR)>GEOAR"),
                    "Crops", a("@CROPS"),
                    a("AR On>AR3D", "Edit>PLANS", "Add Bed>PLANNER", "Measure>AR", "Fields>FIELDS"), null, null, false),
            new Module("M04", "🏡", "Greenhouse Design & AR", "Design • Visualize • Build • Manage", Status.BUILT, "5",
                    a("Design>GREENHOUSE", "3D AR>AR3D", "Structure>GREENHOUSE", "Environment>ENV:Greenhouse", "Materials>GREENHOUSE"),
                    "Greenhouse Plan",
                    a("Greenhouse Designs>GREENHOUSE", "Measure Footprint (AR)>AR", "3D Model (AR)>MODEL3D:greenhouse", "Climate Control>CALC:climate",
                            "Irrigation System>IRRIGATION", "Hydroponic Setup>GUIDE:hydro", "Cost Estimate>CALC:ghcost"),
                    "Design templates", a("Gable>MODEL3D:greenhouse:GABLE", "Tunnel>MODEL3D:greenhouse:TUNNEL", "Even-Span>MODEL3D:greenhouse:EVEN_SPAN"),
                    a("Design>GREENHOUSE", "Crops>CROPS", "Environment>ENV:Greenhouse", "Monitor>ENV:Greenhouse", "Records>GREENHOUSE"), null, null, false),
            new Module("M05", "🪴", "Vertical Farming & AR", "Design • Simulate • Grow • Manage", Status.BUILT, "5",
                    a("Design>VERTICAL", "Crops>CROPS", "Environment>ENV:Vertical farm", "Lighting>CALC:light", "Nutrients>SOIL"),
                    "Vertical Farm Plan",
                    a("Vertical Units>VERTICAL", "3D Model (AR)>MODEL3D:vertical", "System Layout>VERTICAL", "Hydroponic Setup>GUIDE:hydro", "Nutrient Recipe>CALC:nutrient",
                            "Growth Schedule>VERTICAL", "Yield & Cost>CALC:vyield"),
                    "System templates", a("Rack Type>MODEL3D:vertical:RACK", "Tower Type>MODEL3D:vertical:TOWER", "A-Frame>MODEL3D:vertical:A_FRAME", "Container>MODEL3D:vertical:CONTAINER"),
                    a("Design>VERTICAL", "Operate>TASKS:M05", "Monitor>ENV:Vertical farm", "Records>VERTICAL", "Settings>SETTINGS"), null, null, false),
            new Module("M06", "🐄", "Livestock AR Intelligence", "Identify • Monitor • Health • Manage", Status.BUILT, "6",
                    a("Identify>CAMERA", "Health>LIVESTOCK", "Breeding>LIVESTOCK", "Feeding>CALC:feed", "Records>LIVESTOCK"),
                    "Herd",
                    a("Scan Animal Tag (QR)>LIVESTOCK_SCAN", "Anatomy (3D)>GLB:cow_anatomy.glb", "Health Check>LIVESTOCK", "Vaccination>LIVESTOCK", "Feeding Plan>CALC:feed", "Breeding Record>LIVESTOCK", "Growth Tracking>LIVESTOCK"),
                    "Species", a("Cattle", "Goat", "Sheep", "Pig", "Poultry"),
                    a("Identify>CAMERA", "Herd>LIVESTOCK", "Health>LIVESTOCK", "Breeding>LIVESTOCK", "Records>LIVESTOCK"), null, null, false),
            new Module("M07", "🐔", "Poultry AR Management", "Identify • Monitor • Health • Production", Status.BUILT, "6",
                    a("Flock>FLOCKS", "Health>FLOCKS", "Feeding>FLOCKS", "Housing>CALC:poultryhouse", "Production>FLOCKS"),
                    "Flock",
                    a("Health Check>FLOCKS", "Vaccination>FLOCKS", "Feeding Plan>FLOCKS", "Housing & Climate>CALC:poultryhouse", "Egg Production>FLOCKS",
                            "Growth & Record>FLOCKS"),
                    "Birds", a("Chicken", "Duck", "Goose", "Quail", "Turkey"),
                    a("Flock>FLOCKS", "Monitor>FLOCKS", "Environment>ENV:Poultry house", "Production>FLOCKS", "Records>FLOCKS"), null, null, false),
            new Module("M08", "🧪", "Soil AR Intelligence", "Analyze • Diagnose • Improve • Manage", Status.BUILT, "5",
                    a("Analyze>SOIL", "Fertility>SOIL", "Amendment>SOIL", "Test Record>SOIL", "Soil Map>MAP"),
                    "Soil Analysis Result",
                    a("Detailed Report>SOIL", "Fertilizer Recommendation>SOIL", "Soil Improvement Plan>SOIL", "Soil Test History>SOIL"),
                    "Soil texture", a("Loam", "Clay", "Silt", "Sandy", "Peaty"),
                    a("Analyze>SOIL", "Nutrients>SOIL", "Amendment>SOIL", "Soil Map>MAP", "Records>SOIL"), null, null, false),
            new Module("M09", "💧", "Irrigation AR Designer", "Design • Simulate • Install • Control", Status.BUILT, "5",
                    a("Design>IRRIGATION", "Planner>IRRIGATION", "Water>IRRIGATION", "Pump>CALC:pump", "Control>CALC:irrtime", "Schedule>IRRIGATION"),
                    "Irrigation Plan",
                    a("3D Design (AR)>AR3D", "Pipe Layout>IRRIGATION", "Pump Selection>CALC:pump", "Water Tank>CALC:tank", "Automation (Sensor)>SENSORS", "Watering Schedule>IRRIGATION"),
                    "Irrigation methods", a("Drip", "Sprinkler", "Micro-Spray", "Fertigation"),
                    a("Design>IRRIGATION", "Monitor>ENV:Irrigation", "Control>CALC:irrtime", "Schedule>IRRIGATION", "Records>IRRIGATION"), null, null, false),
            new Module("M10", "🍅", "Fruit & Harvest AR", "Count • Estimate • Schedule • Grade", Status.BUILT, "6",
                    a("Detect>CAMERA", "Count>CALC:fruitcount", "Yield>HARVEST", "Harvest>HARVEST", "Grade>HARVEST", "Market>PRICES"),
                    "Harvest",
                    a("Harvest Records>HARVEST", "Yield Estimation>PLANNER", "Harvest Schedule>PLANS", "Quality Grading (AI)>CAMERA",
                            "Maturity Analysis>MATURITY", "Market & Price>PRICES"),
                    "Stage", a("Flowering", "Fruiting", "Ripening", "Harvest"),
                    a("Detect>CAMERA", "Plan>PLANS", "Field>FIELDS", "Records>HARVEST", "Analytics>HARVEST"), null, null, false),
            new Module("M11", "🐟", "Aquaculture AR Intelligence", "Design • Monitor • Feed • Health • Yield", Status.BUILT, "6",
                    a("Fish Farm>PONDS", "Water>PONDS", "Feeding>PONDS", "Health>PONDS", "Growth>PONDS", "Harvest>PONDS"),
                    "Ponds & Tanks",
                    a("Ponds & Tanks>PONDS", "Measure Pond (AR)>AR", "Water Quality Log>PONDS", "Feeding Management>PONDS",
                            "Health & Disease (AI)>CAMERA", "Growth & Biomass>PONDS"),
                    "Species", a("Tilapia", "Catfish", "Carp", "Shrimp", "Prawn", "Trout"),
                    a("Fish Farm>PONDS", "Design>MODEL3D:pond", "Monitor>PONDS", "Records>PONDS", "Analytics>PONDS"), null, null, false),
            new Module("M12", "🌳", "Forestry & Agroforestry AR", "Identify • Plan • Manage • Monitor • Harvest", Status.BUILT, "6",
                    a("Forest>TREES", "Agroforestry>PLANNER", "Tree ID>CAMERA", "Growth>TREES", "Carbon>CALC:carbon", "Harvest>CALC:timber"),
                    "Forest Inventory",
                    a("Tree Inventory>TREES", "Tree Identification (AI)>CAMERA", "Planting Design (AR)>AR3D", "Agroforestry Planning>PLANNER",
                            "Growth Monitoring>TREES", "Health & Pest Check>DISEASES", "Biomass & Yield>CALC:carbon", "Carbon Sequestration>CALC:carbon", "Harvest Planning>CALC:timber"),
                    "Species", a("Tree (3D)>GLB:fruit_tree.glb", "Teak", "Mahogany", "Acacia", "Eucalyptus", "Bamboo", "Mango", "Coconut"),
                    a("Forest>TREES", "Map (GIS)>MAP", "Plan>PLANNER", "Monitor>TREES", "Records>TREES"), null, null, false),
            new Module("M13", "🚜", "Agricultural Machinery AR", "Identify • Operate • Maintain • Plan • Manage", Status.BUILT, "6",
                    a("Machine>MACHINES", "Identify>CAMERA", "Operate>GUIDE:operation", "Maintain>MACHINES", "Schedule>MACHINES", "Fleet>MACHINES"),
                    "Machine Information",
                    a("Machinery Register>MACHINES", "3D Machinery Viewer>GLB:tractor.glb", "Operation Guide>GUIDE:operation", "Maintenance & Service>MACHINES",
                            "Work Scheduling>TASKS:M13", "Fuel & Cost Tracking>MACHINES"),
                    "Machinery library", a("Tractor>MODEL3D:tractor", "Tiller", "Planter", "Sprayer", "Harvester", "Drone>MODEL3D:drone"),
                    a("Machine>MACHINES", "Tasks>TASKS:M13", "Fleet>MACHINES", "Reports>MACHINES", "Settings>SETTINGS"), null, null, false),
            new Module("M14", "🚁", "Agricultural Drone AR", "Survey • Map • Monitor • Spray • Analyze", Status.BUILT, "7",
                    a("Drone>DRONE", "Mission>DRONE", "Mapping>MAP", "Spray>DRONE", "Monitor>DRONE", "Analytics>REPORT"),
                    "Mission Area",
                    a("Flight Planning>DRONE", "3D Drone Viewer>MODEL3D:drone", "Auto Mission (GIS)>DRONE", "Spray Calibration>DRONE",
                            "Maintenance & Service>MACHINES", "Flight Records>DRONE", "Routes over the field (AR)>GEOAR"),
                    "Use cases", a("Crop Monitoring", "Pest & Disease", "Plant Counting", "Spraying", "Fertilizer Spreading", "Field Mapping"),
                    a("Drone>DRONE", "Map>MAP", "Tasks>DRONE", "Records>DRONE", "Reports>REPORT"), null, null, false),
            new Module("M15", "🐝", "Insect & Pollinator AR", "Identify • Monitor • Benefit • Control • Manage", Status.BUILT, "4",
                    a("Insect>CAMERA", "Pollinator>DISEASES", "Pest>DISEASES", "Beneficial>DISEASES", "Disease Vector>DISEASES", "Control>DISEASES"),
                    "Insect Information",
                    a("Insect Library>DISEASES", "Life Cycle & Behavior>DISEASES", "Crop–Pollinator Match>GUIDE:pollinator", "Pest Control (IPM)>DISEASES", "Beekeeping Guide>GUIDE:beekeeping", "Beehive (3D)>GLB:beehive.glb", "Population Monitoring>OBS"),
                    "Pests in library", a("@PESTS"),
                    a("Insect>CAMERA", "Identify>CAMERA", "Monitor>OBS", "IPM Plan>DISEASES", "Records>OBS"), null, null, false),
            new Module("M16", "🌿", "Weed Identification & Management AR", "Identify • Classify • Monitor • Control • Prevent", Status.BUILT, "4",
                    a("Weed>CAMERA", "Identify>CAMERA", "Database>DISEASES", "Control>DISEASES", "Herbicide>CALC:tankmix", "Prevent>DISEASES"),
                    "Weed Information",
                    a("Weed Profiles>DISEASES", "Life Cycle & Biology>DISEASES", "Control Methods (IPM)>DISEASES", "Herbicide Recommendation>GUIDE:herbicide",
                            "Timing & Application>GUIDE:timing", "Monitoring & Records>OBS"),
                    "Weeds in library", a("@WEEDS"),
                    a("Weed>CAMERA", "Identify>CAMERA", "Control>DISEASES", "Monitor>OBS", "Records>OBS"), null, null, false),
            new Module("M17", "🩺", "Plant Disease Treatment & IPM", "Detect • Diagnose • Treat • Prevent • Integrate", Status.BUILT, "4",
                    a("Disease>DISEASES", "Diagnose>CAMERA", "Treatment>DISEASES", "IPM>DISEASES", "Predict>CALC:risk", "Records>OBS"),
                    "Disease Information",
                    a("Disease Viewer>DISEASES", "Treatment Recommendation>DISEASES", "IPM Management Plan>DISEASES", "Chemical & Biological Control>SPRAY",
                            "Prevention & Sanitation>DISEASES", "Monitoring & Follow-up>OBS"),
                    "Diseases in library", a("@DISEASES"),
                    a("Disease>DISEASES", "IPM>DISEASES", "Treatment>DISEASES", "Forecast>CALC:risk", "Reports>OBS"),
                    "IPM workflow", a("Detect>CAMERA", "Diagnose>CAMERA", "Plan (IPM)>DISEASES", "Treat>DISEASES", "Prevent>DISEASES", "Monitor>OBS"), false),
            new Module("M18", "🎓", "Agricultural Education & Training AR", "Learn • Train • Practice • Certify • Share", Status.BUILT, "7",
                    a("Education>TRAINING", "Course>CROPS", "Training>TRAINING", "AR Practice>AR3D", "Assessment>QUIZ", "Certificate>TRAINING"),
                    "Learning Center",
                    a("Quizzes & Exams>QUIZ", "Training Records>TRAINING", "Step-by-Step Guides>CROPS", "AR Field Training>AR",
                            "3D Models & Simulation>M19", "Plant & Animal Anatomy (3D)>GLB:plant_anatomy.glb", "Video Lessons>MEDIA:Video lessons", "Offline Learning Packages>PACKAGES", "Knowledge Community>NOTES"),
                    "Training categories", a("Crop Production", "Protected Cultivation", "Irrigation & Water", "Soil & Fertilizer", "Pests & Diseases", "Machinery"),
                    a("Education>TRAINING", "Courses>CROPS", "AR Practice>AR3D", "Assessments>QUIZ", "Reports>TRAINING"),
                    "Learning path", a("Learn (Theory)>CROPS", "Watch (Video)>MEDIA:Video lessons", "Practice (AR/3D)>AR3D", "Apply (Field)>FIELDS", "Assess (Quiz)>QUIZ", "Certify>TRAINING"), false),
            new Module("M19", "🧊", "3D Agricultural Modeling & Simulation", "Design • Simulate • Analyze • Optimize • Plan", Status.BUILT, "7",
                    a("3D Model>MODEL3D:all", "Design>PLANNER", "Simulate>CALC:gdd", "Analyze>PLANNER", "Optimize>CALC:profit", "Export>FIELDS"),
                    "Model & Simulation",
                    a("Farm / Greenhouse Design>GREENHOUSE", "Crop Growth Simulation>CALC:gdd", "Irrigation System Modeling>IRRIGATION", "Climate & Microclimate>CALC:vpd",
                            "Yield Prediction>PLANNER", "Cost & Profit Analysis>CALC:profit", "Scenario Comparison>PLANNER", "3D / AR Field Visualization>AR3D", "3D Farm Layout>SCENE"),
                    "Systems", a("Farm>FIELDS", "Greenhouse>MODEL3D:greenhouse", "Vertical Farm>MODEL3D:vertical", "Hydroponics>GUIDE:hydro", "Aquaculture>MODEL3D:pond"),
                    a("3D Model>MODEL3D:all", "Simulation>CALC:gdd", "Analysis>PLANNER", "Optimization>CALC:profit", "Reports>PLANS"), null, null, false),
            new Module("M20", "📚", "Agricultural Knowledge & Database Center", "Knowledge • Database • Reference • Standards • Offline", Status.BUILT, "4",
                    a("Knowledge>CROPS", "Database>DBSTATS", "Library>DISEASES", "Variety>CROPS", "Standard>GUIDE:standards", "Archive>BACKUP"),
                    "Database Highlights",
                    a("Smart Search (Offline)>ASSISTANT", "Knowledge Articles>CROPS", "Manuals & Guides>DISEASES", "Video Library>MEDIA", "3D Models (GLB)>GLB:plant_anatomy.glb", "3D Designs>MODEL3D:all",
                            "Reference Materials>CROPS", "Local Database (SQLite)>DBSTATS", "Update (Local Package)>PACKAGES"),
                    "Knowledge categories", a("Crop Production", "Livestock & Animal", "Aquaculture", "Forestry", "Pests & Diseases", "Soil & Fertilizer",
                            "Irrigation & Water", "Machinery"),
                    a("Knowledge>CROPS", "Database>DBSTATS", "Library>DISEASES", "Assistant>ASSISTANT", "Archive>BACKUP"), null, null, false));

    private Modules() {
    }

    public static Module byCode(String code) {
        for (Module m : ALL) {
            if (m.code.equals(code)) {
                return m;
            }
        }
        return null;
    }

    /** Label part of a "Label>TARGET" item. */
    public static String label(String item) {
        int i = item.indexOf('>');
        return i < 0 ? item : item.substring(0, i);
    }

    /** Target part of a "Label>TARGET" item, or null if the item is planned. */
    public static String target(String item) {
        int i = item.indexOf('>');
        return i < 0 ? null : item.substring(i + 1);
    }
}
