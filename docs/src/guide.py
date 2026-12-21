"""AARIS User Guide (PDF). Run: python guide.py"""
from common import Doc, build, BASE_CSS

CSS = BASE_CSS + """
@page{size:A4;margin:20mm 18mm 20mm 18mm;
  @bottom-right{content:counter(page);font-family:Calibri,Arial;font-size:9pt;color:#555;}
  @bottom-left{content:"AARIS User Guide";font-family:Calibri,Arial;font-size:9pt;color:#555;}}
@page:first{@bottom-right{content:none;}@bottom-left{content:none;}}
body{font-family:Calibri,'Segoe UI',Arial,'Microsoft YaHei',sans-serif;font-size:10.5pt;line-height:1.45;color:#1b1b1b;}
h1{font-size:20pt;color:#1b5e20;border-bottom:2px solid #2e7d32;padding-bottom:4px;margin:0 0 10px;break-before:page;}
h1.nonum{break-before:auto;}
h2{font-size:13.5pt;color:#1b5e20;margin:16px 0 6px;break-after:avoid;}
h3{font-size:11.5pt;color:#2e7d32;margin:12px 0 4px;break-after:avoid;}
h1 .num,h2 .num{color:#66a86a;margin-right:6px;}
p{margin:0 0 7px;text-align:left;}
ol,ul{margin:4px 0 8px 18px;padding-left:10px;}
li{margin-bottom:3px;}
.cover{height:248mm;display:flex;flex-direction:column;justify-content:space-between;}
.cover .band{background:#0b2410;color:#fff;padding:26mm 14mm 16mm;border-radius:4px;}
.cover .band h1{color:#7ee787;border:none;font-size:34pt;margin:0;break-before:auto;}
.cover .band .sub{font-size:15pt;margin-top:6px;}
.cover .band .ver{font-size:11pt;color:#b9d8b9;margin-top:18px;}
.cover .shots img{border:1px solid #446;}
.cover .foot{font-size:9pt;color:#555;}
.steps li{margin-bottom:5px;}
.kv td:first-child{font-weight:bold;width:32%;}
.toc{font-size:9.8pt;line-height:1.32;}
.toc .toc1{margin-top:4px;}
"""


def body(pages):
    d = Doc()
    d.add("""<div class="cover"><div class="band"><h1>AARIS</h1>
<div class="sub">Agricultural Augmented Reality Intelligence System<br>User Guide</div>
<div class="ver">For app version 0.9.0 (Android 10 or later) &middot; Guide edition 1.0, December 2026</div></div>
<div class="shots"><img src="img/home.jpg" style="width:150px"><img src="img/identify.jpg" style="width:150px"><img src="img/layout3d.jpg" style="width:150px"><img src="img/tractor.jpg" style="width:150px"></div>
<div class="foot">AARIS runs entirely on the phone. It needs no internet connection and has no permission to use one.
Screens in this guide were captured from the app on a PC Android emulator with an example account ("Demo User", "Example Farm").
Field names, plans and readings shown are example entries, not real farm data.</div></div>""")
    d.add('<div class="newpage"></div>')
    d.add("%%TOC%%")

    # 1
    d.h(1, "About AARIS")
    d.p("AARIS is a farm management and decision-support app for Android phones. It joins the phone camera, an on-device "
        "AI model, maps of your fields, 3D models and augmented reality (AR) in one app, and it keeps every record in a "
        "database on the phone. Nothing is sent anywhere. The app does not ask for the internet permission, so Android itself "
        "blocks any network traffic from it.",
        "The app is organised in 20 modules numbered M01 to M20, one for each area of farm work: crops, plant disease, layout "
        "planning, greenhouses, vertical farming, livestock, poultry, soil, irrigation, fruit and harvest, aquaculture, "
        "forestry, machinery, drones, insects and pollinators, weeds, disease treatment, education, 3D simulation and the "
        "knowledge centre. They share the same fields, records, camera, AI model and maps, so a field you draw once is "
        "available everywhere.")
    d.h(2, "What you need")
    d.table(["Item", "Requirement"], [
        ["Android version", "Android 10 (API 29) or later"],
        ["Processor", "64-bit ARM (the release APK contains 64-bit ARM code only)"],
        ["Storage", "About 35 MB for the release APK, plus space for photos, maps and backups"],
        ["Camera", "Needed for recognition, QR labels and AR; photos can also be imported from the gallery"],
        ["GPS", "Needed to walk field boundaries and for Farm in AR; points can also be typed in"],
        ["ARCore", "Optional. Needed only for AR measuring and AR placement of 3D models. Without it, those screens open a 3D view instead"],
        ["Bluetooth LE", "Optional. For climate and soil sensors that broadcast BTHome v2, pvvx or ATC data"],
    ], "Device requirements.", widths=["28%", "72%"])
    d.h(2, "What AARIS does not do")
    d.p("AI results are suggestions, not diagnoses. The bundled model was trained on photos of single leaves on plain "
        "backgrounds, so it is less reliable on field photos with several leaves, soil or shade. Calculator results "
        "(pumps, nutrients, feed, spray mixes) follow published formulas but do not replace advice from an agronomist, "
        "a veterinarian or the product label. Positions from phone GPS are typically 3 to 10 m off, and AR drawings "
        "placed by GPS and compass are off by the same amount.")

    # 2
    d.h(1, "Installing and first start")
    d.h(2, "Install the app")
    d.add("""<ol class="steps"><li>Copy <span class="mono">app-release.apk</span> to the phone (USB cable, SD card or a file share).</li>
<li>Open it with the phone's file manager. Android asks once to allow installs from that app; allow it.</li>
<li>Tap <b>Install</b>. When it finishes, open AARIS from the app list.</li></ol>""")
    d.p("Updates must be signed with the same key as the installed copy. A test (debug) build cannot be updated by a "
        "release build: take a backup first (Chapter 13), uninstall, install the new APK and restore.")
    d.h(2, "Create the administrator account")
    d.p("The first start shows <b>Set up AARIS</b>. Enter a farm name, your name, a username and a password of at least 8 "
        "characters with letters and digits. A 4 to 8 digit quick-login PIN is optional. Tap <b>Create account</b>; the "
        "password is hashed on the phone, which takes a few seconds.")
    d.shots([("setup", "First-run setup"), ("login", "Log in"), ("home", "Dashboard")],
            "The first-run setup, the login screen and the dashboard after logging in.")
    d.h(2, "Logging in")
    d.p("Log in with username and password, or tap <b>Use PIN instead</b> if you set a PIN. On phones with a fingerprint "
        "or face sensor, biometric unlock can be turned on in Settings. After 5 wrong attempts the account is locked for "
        "one minute. Every login, change and deletion is written to the audit log (My Data &gt; Audit log).")
    d.h(2, "Language")
    d.p("AARIS follows the phone language when it is English or Chinese. To choose, open Settings (gear icon) and tap "
        "<b>Change language</b>: Phone language, English or Simplified Chinese. Buttons, messages and guides are translated. "
        "Records you type and the crop and disease library stay as written.")
    d.shots([("home_zh", "Dashboard in Chinese"), ("tractor_zh", "3D viewer in Chinese")],
            "The interface in Simplified Chinese.")

    # 3
    d.h(1, "Finding your way")
    d.h(2, "Dashboard")
    d.p("The dashboard shows the farm name, the number of fields and their total area, and the active AI model. Below "
        "them is the grid of 20 modules, then a strip with the phone's own temperature, humidity, light and pressure "
        "sensors (a dash means the phone has no such sensor), a farm overview with counts of fields, mapped area, crop plans, animals, soil samples and irrigation projects, and the most recent observations.")
    d.p("The three icons at the top right open the <b>assistant</b>, <b>recent activity</b> and <b>settings</b>. "
        "The bottom bar has six tabs:")
    d.table(["Tab", "What it holds"], [
        ["Dashboard", "Module grid, phone sensors, farm overview"],
        ["AR Camera", "AR measuring (ARCore phones) and camera recognition"],
        ["AI Identify", "Opens the camera straight away to identify a plant problem"],
        ["Farm Manage", "Farm map, Farm in AR, fields, crop planning, observations, logs and records"],
        ["Maps &amp; GIS", "The farm map with fields, observations and drone routes"],
        ["My Data", "Account, assistant, AI models, knowledge base, backup and restore, audit log"],
    ], "Bottom bar tabs.", widths=["22%", "78%"])
    d.h(2, "Module screens")
    d.p("Tapping a module opens its own screen. Every module screen has the same parts: a title, a strip of tabs, a live "
        "camera panel with a scan frame, an information panel with counts from your records, action buttons and a bottom "
        "bar with the module's main tools. The counts only show records stored on this phone; a new installation shows "
        "zeros until you add data.")
    d.shots([("module_m01", "M01 Crop AR Intelligence"), ("tab_farm", "Farm Manage tab"), ("tab_data", "My Data tab")],
            "A module screen and two of the bottom-bar tabs.")

    # 4
    d.h(1, "Fields and maps")
    d.h(2, "Draw a field")
    d.p("Open <b>Farm Manage &gt; Fields and maps</b> and tap <b>+</b>. Give the field a name, then add boundary points "
        "in order around the field. There are two ways:")
    d.add("""<ul><li><b>Walk the boundary.</b> Stand at each corner and tap <b>Add point at my GPS position</b>. The screen shows
the GPS accuracy; wait until it is under about 5 m before adding a point.</li>
<li><b>Type coordinates.</b> Tap <b>Add point by coordinates</b> and enter latitude and longitude in decimal degrees,
for example from a survey or a map.</li></ul>""")
    d.p("After three points the app shows the area and perimeter, computed on the Earth's surface. <b>Remove last point</b> "
        "undoes a mistake. Tap <b>Save field</b> when done. In the example below, four typed corners give 6,943.0 m&sup2; "
        "and a perimeter of 341.5 m.")
    d.shots([("field_editor", "Field boundary editor"), ("fields", "Field list"), ("map", "Farm map")],
            "Drawing a field from four typed corners, the field list and the field on the farm map (grid, no base map imported).")
    d.h(2, "Import and export fields")
    d.p("The menu in Fields and maps imports fields from GeoJSON or from a GeoPackage (polygons in EPSG:4326 or "
        "EPSG:3857) and exports all fields as GeoJSON for QGIS or another GIS.")
    d.h(2, "The farm map")
    d.p("<b>Maps &amp; GIS</b> draws fields, geotagged observations, soil samples, trees, planned drone routes and your "
        "GPS position. Without a base map the layers are drawn on a metre grid. To add a background, tap <b>Maps</b> and "
        "import an offline map file:")
    d.add("""<ul><li><b>MBTiles</b> or <b>GeoPackage tiles</b> with PNG, JPEG or WebP raster images in EPSG:3857 or EPSG:4326.
QGIS can make these from a drone image or any map you are allowed to use.</li>
<li>Vector tiles (pbf) and other projections are refused with a reason. Files are checked before use; a damaged file is refused.</li></ul>""")
    d.p("Pan with one finger, pinch or double-tap to zoom, tap a field or marker for its details, and long-press a spot "
        "to see its coordinates or to add an observation there. <b>Fit farm</b> zooms to all fields; <b>Locate</b> "
        "centres on you.")
    d.h(2, "Drone photos")
    d.p("<b>Drone photos</b> (on the map's bottom bar) imports photos that have a GPS position in their EXIF data. Each "
        "becomes a blue aerial observation at the place it was taken, with altitude, time and camera in its notes. "
        "Photos without a position are skipped and listed. Photos are placed as points; to see a stitched aerial image, "
        "make an orthomosaic in QGIS or the drone software, save it as MBTiles and import it under Maps.")

    # 5
    d.h(1, "Crop planning")
    d.p("Open <b>Farm Manage &gt; Crop planning</b> (also in module M03) and tap <b>+</b>. Choose the field and the crop. "
        "The row and plant spacing fill in from the crop library; change them if you plant differently. Leave the planted "
        "area blank to use the whole field. Add a season and a planned planting date if you like, then tap "
        "<b>Calculate</b>.")
    d.p("The result gives plants per hectare, the plant count for the area and the number of rows. For a whole field the "
        "rows are laid along the field's longest side and clipped to its boundary. <b>Add to comparison</b> keeps the "
        "result so you can try other spacings and compare them. <b>Save plan</b> stores it.")
    d.shots([("cropplan", "Plan calculation"), ("layout3d", "Planting layout in 3D")],
            "A tomato plan for the example field: 120 cm rows and 45 cm in the row give 18,519 plants/ha and 55 rows. "
            "The 3D layout draws the rows inside the boundary and counts the plants that fit (12,705).")
    d.p("Tap a saved plan for <b>Planting layout (3D)</b>, which draws every row and plant position inside the field "
        "(plants are thinned on screen above 25,000), or <b>Place in AR</b> on an ARCore phone. The density count "
        "(plants per hectare times area) and the layout count differ slightly, because the layout only counts plants that "
        "fit between the field edges.")
    d.h(2, "Crop rotation")
    d.p("Module M03 also gives rotation advice by plant family: it looks at the plant families planned on a field before and "
        "warns when a family comes back before its break period, for example 3 years for the tomato and cabbage families.")

    # 6
    d.h(1, "Identifying plant problems")
    d.h(2, "Take or choose a photo")
    d.p("Tap <b>AI Identify</b> on the bottom bar. Point the camera at one leaf, fruit or insect so it fills most of the "
        "frame, in even light without strong shadow, and tap <b>Capture</b>. <b>Gallery</b> imports a photo you already "
        "have. The phone's CPU classifies the photo; on a mid-range phone this takes about one to two seconds.")
    d.h(2, "Read the result")
    d.p("The result panel lists the three most likely classes with their confidence. When the top confidence is below the "
        "threshold (60 % by default, set in Settings), the result is marked <b>Uncertain</b>: treat it as a hint and look "
        "again. Under the classes, a photo check reports sharpness and brightness, and a leaf analysis reports how much of "
        "the leaf is yellow or brown. Tap the photo to show the marked spots and the leaf outline. Tap the panel to shrink "
        "it; drag inside it to scroll.")
    d.shots([("identify", "Result panel"), ("identify_spots", "Spots marked, panel shrunk")],
            "Recognition of an imported tomato leaf photo. The model was unsure (48 %), so the app labels the answer "
            "Uncertain and shows the next two classes.")
    d.p("The example above shows why the confidence matters: the photo was labelled early blight in its source, but the "
        "model's top answer was spider mites at 48 %. The app reports this as uncertain instead of hiding the doubt.")
    d.h(2, "Save an observation")
    d.p("Tap <b>Save</b> to store the photo and result as an observation with the GPS position, date, crop and severity "
        "(pre-filled from the leaf analysis). Observations appear on the farm map, in M01 and M02, and in the farm report.")
    d.h(2, "AI models")
    d.p("The app ships with <b>AARIS leaf disease (PlantVillage)</b>, a MobileNetV2 classifier for 38 leaf conditions of "
        "14 crops plus a \"no leaf\" class. In <b>My Data &gt; AI models</b> you can import your own TensorFlow Lite "
        "classifier with its labels file, set the active model, verify its checksum and run a speed benchmark. A model is "
        "checked with SHA-256 when imported and again before every load; a changed file is refused.")
    d.shots([("models", "AI models"), ("bench", "Benchmark"), ("settings", "AI settings in Settings")],
            "Model management, the on-device benchmark and the AI settings (CPU threads and confidence threshold).")

    # 7
    d.h(1, "AR tools")
    d.p("AARIS has two kinds of AR. They solve different problems and need different hardware.")
    d.table(["", "AR measure and AR placement", "Farm in AR (GPS)"], [
        ["Needs", "A phone that supports Google ARCore", "GPS and compass; any phone"],
        ["Placed by", "Surfaces the camera detects", "GPS position and compass heading"],
        ["Accuracy", "Centimetres within a few metres", "About 3 to 10 m and a few degrees"],
        ["Use for", "Measuring distances and areas on the spot; placing 3D models and planting layouts", "Seeing field edges, crop rows, drone routes and observations across the farm"],
    ], "The two AR modes.", widths=["16%", "42%", "42%"])
    d.h(2, "AR measure and AR placement")
    d.p("On an ARCore phone, <b>AR Camera &gt; Open AR measure</b> detects the ground and other flat surfaces. Tap to set "
        "points; the app shows distances between them and the area they enclose. In the 3D layout screens, AR placement "
        "lets you tap a surface to set the layout's origin, add models, drag to move, pinch to scale and twist to turn. "
        "Layouts are saved and can be reopened. On phones without ARCore, these buttons open the 3D view.")
    d.h(2, "Farm in AR (GPS)")
    d.p("Open it from <b>Farm Manage &gt; Farm in AR</b> or the map's <b>AR view</b>. The camera view shows field "
        "boundaries with corner posts, the crop rows of the field you are in (within 60 m), planned drone routes at "
        "flight height and observation pins with their distance. The status line shows GPS accuracy and the direction "
        "you face.")
    d.shots([("geoar", "Farm in AR")],
            "Farm in AR inside the example field: the field edge and the crop rows of the tomato plan. On the emulator the camera "
            "image is replaced by a plain background.", )
    d.add("""<ul><li><b>Layers</b> turns each kind of drawing on or off.</li>
<li><b>Stand at</b> fixes your position to a field corner or the field centre when GPS is poor.</li>
<li>Drag sideways to correct the heading if the drawings are turned; <b>Reset heading</b> removes the correction.</li></ul>""")
    d.p("Hold the phone upright and move slowly; compasses are disturbed by metal, vehicles and power lines.")

    # 8
    d.h(1, "3D models and layouts")
    d.p("Six 3D models come with the app: a fruiting plant, a dairy cow, a fruit tree, a raised bed, a beehive and a tractor. "
        "Each part has a name and a short note. Drag to turn the model, pinch to zoom and tap a part to see its name and "
        "note. <b>Parts</b> lists every part.")
    d.shots([("tractor", "Tractor, wheel rims selected"), ("layout3d", "Crop layout")],
            "The 3D viewer with a part selected, and a crop plan drawn as a 3D layout.")
    d.p("<b>Models</b> switches between the bundled models, your saved designs (greenhouses, vertical farms, ponds) and "
        "imported files. <b>Import</b> loads your own glTF binary file (.glb, up to 64 MB). Files compressed with Draco or "
        "meshopt cannot be read and are refused with a reason. <b>Layout</b> places several models together and saves the "
        "arrangement.")

    # 9
    d.h(1, "The 20 modules")
    d.p("Each module opens tools that write to the shared database. The table lists the main tools.")
    d.table(["Module", "Main tools"], [
        ["M01 Crop Intelligence", "Camera recognition, crop library (12 crops) with requirements, observations"],
        ["M02 Plant Disease &amp; Pest", "Recognition, disease and pest library, observations, spray records with pre-harvest and re-entry intervals"],
        ["M03 Crop Layout &amp; Planning", "Crop plans, spacing and plant counts, AR measuring, 3D and AR planting layouts, rotation advice"],
        ["M04 Greenhouse Design", "Gable, even-span and tunnel designs with 3D models, climate control, cost estimate, climate log"],
        ["M05 Vertical Farming", "Racks, towers, A-frames and containers; lighting (DLI), nutrient recipe, yield and cost"],
        ["M06 Livestock", "Animal register, pedigree, health, vaccination, breeding and production events, QR labels, NFC tags, feed plan"],
        ["M07 Poultry", "Flocks with eggs, mortality, sales, feed, weight and vaccination; housing and ventilation"],
        ["M08 Soil", "Soil samples (lab results kept apart from meter readings and estimates) and interpretation"],
        ["M09 Irrigation", "Projects, pump selection, water tank and rainwater, irrigation timing, irrigation log, Bluetooth sensors"],
        ["M10 Fruit &amp; Harvest", "Harvest records and grades, fruit-count yield estimate, maturity by plan, market prices"],
        ["M11 Aquaculture", "Ponds and tanks with stock, biomass, density and water readings; 3D pond"],
        ["M12 Forestry", "Tree inventory with GPS, diameter, height and health; biomass and carbon; timber harvest planning"],
        ["M13 Machinery", "Machine register, service due dates, logs with costs, operation and safety guide, 3D tractor"],
        ["M14 Drone", "Mission planning with flight route, battery packs and time; drone photo import; farm report"],
        ["M15 Insect &amp; Pollinator", "Pest library and records, crop and pollinator guide, beekeeping guide, 3D beehive"],
        ["M16 Weed", "Weed library and records, herbicide and timing guide, tank-mix calculator"],
        ["M17 Disease Treatment &amp; IPM", "Treatment references, IPM workflow, weather disease-risk check, spray records"],
        ["M18 Education", "Quizzes from the library, training records, offline video and PDF library, community notes, learning packages"],
        ["M19 3D Modeling &amp; Simulation", "3D designs, crop growth by degree days, cost and profit scenarios, climate (VPD, dew point)"],
        ["M20 Knowledge &amp; Database", "Knowledge base, assistant, database counts, standards guide, package import and export"],
    ], "Modules and their main tools.", widths=["30%", "70%"], cls="long")

    # 10
    d.h(1, "Records and logs")
    d.p("Most work in AARIS is recording what happens on the farm. All record screens work the same way: a list with the "
        "newest first, <b>+</b> to add, a tap to open, edit or delete. Workers can add and edit records; deleting needs "
        "the Manager or Administrator role.")
    d.table(["Record", "Where", "Notes"], [
        ["Observations", "Farm Manage, M01, M02, map", "Photo, GPS, crop, problem and severity; shown on the map"],
        ["Tasks", "Farm Manage, module bottom bars", "Due date, priority and module; the list counts open and overdue tasks"],
        ["Spray records", "M02, M17", "Product, rate, pre-harvest interval (PHI) and re-entry interval (REI); the app warns before the PHI ends"],
        ["Animals and events", "M06", "Register, pedigree, health and production events; QR labels to print and scan"],
        ["Flocks", "M07", "Eggs, mortality, feed, weight, vaccination and sales"],
        ["Soil samples", "M08", "Lab, meter or estimate; values are interpreted against crop needs"],
        ["Climate log", "M04, M05, M07, sensors", "Temperature, humidity, CO&#8322;, light, soil moisture, by hand or from sensors"],
        ["Harvest and prices", "M10", "Quantity, grade and market prices with averages and ranges"],
        ["Machines and service", "M13", "Hours, service intervals, costs"],
        ["Trees", "M12", "Species, position, diameter, height, health"],
    ], "Main record types.", widths=["20%", "28%", "52%"])
    d.h(2, "Bluetooth sensors")
    d.p("Open <b>Farm Manage &gt; Bluetooth sensors</b>. The app lists nearby sensors that broadcast BTHome v2 "
        "(unencrypted), pvvx or ATC data. Add a sensor and link it to a site; its readings can be logged by hand, at an "
        "interval while the screen is open, or every 15 minutes in the background. Background logging needs location "
        "access set to \"Allow all the time\", which Android requires for Bluetooth scans when the app is closed. "
        "Encrypted and vendor-specific formats such as Xiaomi MiBeacon are not supported.")
    d.h(2, "QR labels")
    d.p("Animals, trees and machines can have a QR label. Print it from the record; scan it later with the camera or from "
        "a photo to open the record straight away.")

    # 11
    d.h(1, "Calculators")
    d.p("AARIS has 18 calculators inside the modules. Each shows its inputs with sensible starting values, the formula it "
        "uses in a short description, and a result table with warnings in amber.")
    d.table(["Module", "Calculators"], [
        ["M04", "Climate control; cost estimate"],
        ["M05", "Nutrient recipe; lighting (daily light integral); yield and cost"],
        ["M06", "Feeding plan"],
        ["M07", "Housing and climate"],
        ["M09", "Pump selection; water tank; irrigation timing and run time"],
        ["M10", "Fruit count and yield"],
        ["M12", "Biomass and carbon; harvest planning"],
        ["M16", "Tank mix"],
        ["M17", "Disease risk forecast"],
        ["M19", "Crop growth simulation; cost and profit of two scenarios; climate and microclimate"],
    ], "Calculators by module.", widths=["15%", "85%"])
    d.h(2, "Example: choosing a pump")
    d.p("In <b>M09 &gt; Pump Selection</b>, enter the area to irrigate, the water per irrigation, the pumping hours, the "
        "static lift, the pipe length and inner diameter, the pressure your emitters need and the pump efficiency. For "
        "1 ha, 25 mm in 8 hours, 10 m lift, 300 m of 75 mm pipe, 1.5 bar at the outlets and 60 % efficiency, the "
        "calculator gives a flow of 31.25 m&sup3;/h, a total head of 42.4 m and a shaft power of 6.02 kW, and suggests a "
        "7.5 kW motor. It also warns that the pipe velocity (1.96 m/s) is above 1.5 m/s, so a larger pipe would cut "
        "friction losses.")
    d.shots([("pump", "Pump selection result")], "Result of the pump calculator for the example above.")

    # 12
    d.h(1, "The assistant")
    d.p("Tap the speech-bubble icon at the top of any screen. Ask short questions in English, for example \"tomato "
        "spacing\", \"how big are my fields\" or \"late blight treatment\". The assistant searches the knowledge base and "
        "your own records on the phone and answers with the source of each fact (the table and record it came from). It is "
        "a search tool over local data; it does not invent answers, so questions outside its data get a \"not found\" "
        "reply. <b>Clear history</b> removes the conversation.")
    d.shots([("assistant", "Assistant answers")], "Two answers: one from the crop library, one from the field records.")

    # 13
    d.h(1, "Backup and restore")
    d.p("Back up regularly and before every update. A backup contains the database, photos, AI models and knowledge "
        "files, encrypted with AES-256-GCM under a key made from a passphrase you choose. Without the passphrase the "
        "backup cannot be opened, so keep it safe.")
    d.add("""<ol class="steps"><li>Open <b>My Data &gt; Backup and restore</b> and tap <b>+</b>.</li>
<li>Enter a passphrase twice. The backup is written to <span class="mono">Android/data/com.aaris/files/backups</span>.</li>
<li>Use <b>Export copy</b> to put a copy on a USB drive, an SD card or another folder. Keep at least one copy off the phone.</li></ol>""")
    d.p("To restore, tap a backup (or import one) and enter its passphrase. The app checks every part against its SHA-256 "
        "manifest before it replaces anything; a wrong passphrase or a damaged file stops the restore and leaves your current "
        "data as it was. Imported offline maps are not included in backups because they are large and can be imported again.")
    d.shots([("backup", "Backup and restore")], "The backup screen before the first backup.")

    # 14
    d.h(1, "Users, roles and settings")
    d.h(2, "Roles")
    d.p("The administrator can add users in <b>My Data &gt; Users and roles</b> and give each one a role.")
    d.table(["Permission", "Admin", "Manager", "Worker", "Viewer"], [
        ["View records", "yes", "yes", "yes", "yes"],
        ["Create and edit records", "yes", "yes", "yes", ""],
        ["Delete records", "yes", "yes", "", ""],
        ["Backups, AI models, settings", "yes", "yes", "", ""],
        ["Manage users", "yes", "", "", ""],
    ], "Permissions by role.", widths=["40%", "15%", "15%", "15%", "15%"])
    d.h(2, "Settings")
    d.p("Settings (gear icon) holds the theme, the interface language, AI settings (CPU threads and confidence threshold), "
        "password and PIN changes and biometric unlock. Text size follows the phone's font size setting.")

    # 15
    d.h(1, "Troubleshooting")
    d.table(["Problem", "What to do"], [
        ["\"This device does not support ARCore\"", "Use camera recognition and GPS measuring; AR placement opens as a 3D view. Farm in AR works without ARCore."],
        ["Results are always Uncertain", "Fill the frame with one leaf, use even daylight, avoid blur. Check the photo-check line. Field photos differ from the training photos; consider importing a model trained on your crops."],
        ["GPS accuracy is poor", "Wait in the open for a minute, away from buildings and trees. Use typed coordinates when you have a survey."],
        ["Farm in AR is turned", "Drag sideways to correct the heading, move away from metal, or use Stand at a known corner."],
        ["A map file is refused", "Use raster MBTiles or GeoPackage tiles in EPSG:3857 or 4326. Vector tiles are not supported."],
        ["A .glb model is refused", "Export it again without Draco or meshopt compression, under 64 MB."],
        ["Sensor not found", "Check that it broadcasts BTHome v2 (unencrypted), pvvx or ATC, and that Bluetooth and location are on."],
        ["Account locked", "Wait one minute after 5 wrong attempts, or log in with the PIN."],
        ["Restore refused", "Check the passphrase. A damaged backup cannot be restored; use another copy."],
    ], "Common problems.", widths=["32%", "68%"])

    # 16
    d.h(1, "Safety and limits")
    d.p("AARIS helps you record and plan. It does not take decisions for you. Confirm AI identifications with your own "
        "inspection or an extension officer before spraying. Follow the label for every pesticide, including the "
        "pre-harvest and re-entry intervals. Check calculator results against local advice before buying equipment. "
        "Drone routes are a planning aid and are not sent to a drone; check them against the drone's own planner and local "
        "flight rules. GPS-based AR is accurate to metres, so never use it to judge distances to hazards.")
    d.h(2, "Glossary")
    d.table(["Term", "Meaning"], [
        ["AR", "Augmented reality: drawings placed over the live camera view"],
        ["ARCore", "Google's AR service for supported Android phones"],
        ["DLI", "Daily light integral: the light a crop receives in a day (mol/m&sup2;/day)"],
        ["GeoJSON, GeoPackage, MBTiles", "Standard file formats for map features and map tiles"],
        ["glTF / GLB", "A standard format for 3D models; GLB is its single-file form"],
        ["PHI / REI", "Pre-harvest interval and re-entry interval after a spray"],
        ["TFLite", "TensorFlow Lite, the format of on-device AI models"],
        ["VPD", "Vapour pressure deficit, a measure of how fast plants lose water"],
    ], "Terms used in this guide.", widths=["28%", "72%"])
    return "".join(d.parts).replace("%%TOC%%", d.toc_html(pages, depth=2))


if __name__ == "__main__":
    build("AARIS_User_Guide", "AARIS User Guide", CSS, body, offset=0)
