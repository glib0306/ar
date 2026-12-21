# AARIS: Agricultural Augmented Reality Intelligence System

Android (Java) foundation build for SRS AARIS-SRS-001. Fully offline: the APK declares **no INTERNET permission**, so Android itself blocks any network traffic.

## Build

Requirements: Android SDK (platform 32), JDK 11 (Android Studio's bundled `jre` works).

```
set JAVA_HOME=C:\Program Files\Android\Android Studio\jre
gradlew assembleDebug        # APK: app/build/outputs/apk/debug/app-debug.apk
gradlew testDebugUnitTest    # 104 JVM unit tests
gradlew lintDebug
gradlew assembleRelease      # signed APK: app/build/outputs/apk/release/app-release.apk
```

### Release signing

`assembleRelease` signs with the key in `signing/aaris-release.jks` (RSA 4096, valid to 2056, APK signature scheme v2/v3), reading the passwords from `signing/keystore.properties`. Both are kept out of version control by `.gitignore`. Without that folder the release APK is built unsigned.

**Back up the `signing/` folder somewhere safe and private.** Android only installs an update if it is signed with the same key; if the key is lost, users must uninstall (and lose their data) to move to a new build. Certificate SHA-256: `B4:C3:24:EF:D7:A7:46:1B:F8:37:82:85:44:04:11:58:18:41:C5:25:1A:35:01:00:EA:59:A2:0C:DB:73:9A:67`.

A release build cannot replace a debug build on the same phone (different signatures); uninstall the debug build first, after taking an AARIS backup.

ZXing core 3.3.3 (Apache-2.0, for QR codes) and OpenCV 4.10.0 (Apache-2.0; Java classes in `app/libs/`, native libraries in `app/src/main/jniLibs/`) are vendored so the project builds offline. The release build is shrunk with R8 (rules in `app/proguard-rules.pro`) and contains 64-bit ARM code only; debug builds add x86_64 for PC emulators.

Helper scripts in `tools/` (Python 3):

| Script | What it does |
|---|---|
| `train_leaf_model.py` | Trains the bundled leaf-disease model from PlantVillage and writes the `.tflite`, labels and an accuracy report |
| `tune_leaf_spots.py` | Measures the OpenCV spot rule on PlantVillage photos (healthy against diseased) |
| `make_glb_models.py` | Builds the bundled 3D models in `assets/models3d/` (named parts with descriptions) |
| `extract_ui_strings.py` | Lists the interface labels to translate into `assets/i18n/en.json` and reports translation coverage |

Install: `adb install app/build/outputs/apk/debug/app-debug.apk`. On first launch, create the administrator account and name the farm.

Tested on LDPlayer (Android 14, no ARCore): setup, login, every module screen, the logs, calculators, guides, 3D viewer, report export, package import, QR labels (create, save, read back from a photo), the Bluetooth sensors screen and its permissions, the farm map (MBTiles and GeoPackage import, refusal of a damaged file, tiles checked against known coordinates, switching and deleting maps, field and point taps, adding an observation at a map point), GeoPackage polygons imported as fields, the database upgrades from versions 1 to 4 with existing records, the 3D planting layout of a crop plan on an L-shaped field, a drone mission's flight route (details, 3D route, route on the map), and drone photo import (three geotagged photos placed, one without GPS skipped), Farm in AR from a chosen field corner and the field centre (field edge, crop rows, route and an observation pin drawn where hand calculation puts them; heading correction by dragging; layers), in English and Chinese. Not tested: AR on an ARCore phone, a real AI model, a real Bluetooth sensor, live camera QR scanning, biometric unlock, GPS walking, pinch and double-tap zoom on the map, a real map exported from QGIS, the release APK on a phone (the release build was opened on the emulator: setup, Farm in AR, its layers and help).

## Architecture

```
com.aaris
├── core/      Result (standard service result), Session, Services (service locator), Async, Perm,
│              QrCodes (QR labels), BleSensorFormats (BTHome, pvvx, ATC sensor broadcasts)
├── data/      Room database aaris_database.db, 42 entities, DAOs, KnowledgeSeeder
├── service/   AuthenticationService, FieldService (GIS), CropService, CropPlanningService,
│              ObservationService, LivestockService, SoilService, IrrigationService,
│              PlantRecognitionService (TFLite), LocalAIService (assistant), BackupService,
│              AuditService, SettingsService, OpsService (M04–M18 records),
│              FarmLogService (tasks, sprays, prices, climate log, notes, media),
│              KnowledgePackage (offline learning package import/export), QuizBuilder,
│              MapService (offline map import, checks and tile reading; GeoPackage fields)
├── security/  PasswordHasher (PBKDF2-SHA256), BackupCrypto (AES-256-GCM), KeystoreHelper, Hashing
├── gis/       GeoUtils (geodesic area/distance, point in field), GeoJson, WebMercator, TileGrid
│              (tile pyramids, level choice), GpkgGeometry (GeoPackage geometry blobs),
│              Strips (rows or lanes clipped to a field), LocalFrame (metres around a field), GeoProjector (location-based AR),
│              FlightRoute (back-and-forth drone route)
├── agro/      AgroCalc, ModuleCalc, FarmCalc (pump, tank, climate, VPD, DLI, nutrients, GDD,
│              tree carbon, feed, profit, disease risk), Rotation (plant-family rotation)
├── ar/        ARCore background and marker renderers, GpuModel (lit, textured meshes; OpenGL ES 2)
├── gltf/      GltfModel (glTF 2.0 / GLB reader: nodes, materials, textures, named parts), Mat
├── scene/     SceneObject, Ray (picking), LineModel (wireframes)
├── vision/    LeafAnalyzer (OpenCV: photo quality, leaf area, yellow/brown spots)
└── ui/        Activities and fragments; SceneView/SceneActivity (3D layouts), ArSceneActivity (AR placement),
               I18n (interface language), AppDialog
```

Every service checks permissions and input, returns `Result<T>`, and writes an audit record. The exported schemas in `app/schemas/` are the versioned SQL record. Database version 2 added 12 tables for M04–M18 and version 3 added 6 (farm tasks, spray records, prices, climate readings, community notes, media) version 4 added sensor_devices, version 5 map_layers and version 6 ar_projects, ar_anchors and models_3d; Room migrates installs and backups from versions 1 to 5 automatically (new tables only). Later changes that alter existing tables need a hand-written `Migration`.

## SRS coverage in this build

| Area | Status |
|---|---|
| FR-001 Users | Local accounts, PBKDF2 passwords, PIN, lockout after 5 failures, roles (Admin/Manager/Worker/Viewer), Keystore-backed biometric unlock, audit log |
| FR-002 Camera | CameraX preview, capture, gallery import, app-private image storage, EXIF rotation |
| FR-003 AR | ARCore surface detection, anchors, distance and area measurement. AR placement of 3D models: tap a surface to set the layout's origin, add models, move by dragging, pinch to scale, twist to turn, label them, save as a 3D layout (ar_projects/ar_anchors). ARCore support is checked first; phones without it go straight to the 3D view (no Play Store detour) |
| 3D models | glTF 2.0 / GLB viewer and layout editor: orbit, zoom, tap a part to name and describe it. Six bundled models with named parts (plant, dairy cow, fruit tree, raised bed, beehive, tractor) plus the app's designs, fields and wireframes. Import your own .glb (up to 64 MB, SHA-256 kept; Draco/meshopt-compressed files are refused with a reason) |
| FR-004 AI | TFLite CPU inference, SHA-256 checked at import and before each load, float/uint8/int8 models, confidence threshold, thread setting, benchmark, prediction history. A leaf-disease model ships with the app and is installed on first run (see below) |
| Computer vision | OpenCV 4.10 on the photo before classification: sharpness (blur warning), brightness, leaf area and the share of yellow/brown tissue with the spots marked (tap the photo). Pre-fills the observation's severity. Dark or black lesions are under-counted |
| FR-007 Sensors | Bluetooth LE climate sensors that broadcast BTHome v2 (unencrypted), pvvx or ATC data: temperature, humidity, CO₂, light, soil moisture, conductivity; logged into the site's climate log by hand, at an interval while the screen is open, and (optional) in the background every 15 minutes with the app closed (WorkManager; needs location "Allow all the time", which Android requires for background Bluetooth scans). NFC/RFID tags for livestock. No USB serial devices |
| NFR-007 Multilingual labels | English and Simplified Chinese (Settings → Change language, or follow the phone). All on-screen text comes from `assets/i18n/zh.json` (2,566 strings): labels, buttons, dialogs, messages, guides, calculator explanations, list subtitles, report lines, assistant answer templates, and the names and notes inside the bundled 3D models. Text built from pieces uses translated format strings, and a "Label:" followed by a value uses `I18n.label`, so Chinese gets a full-width colon. Notes the app writes into records (sensor notes, drone photo titles, import and restore notes) are saved in the language in use at the time. Still in English: farm records as typed, knowledge-base data (crop and disease names, references), and the assistant only understands English keywords. A unit test fails the build if a string has no Chinese entry or its placeholders differ. Translations are machine-made and should be checked by a native speaker |
| FR-006 GIS | GPS boundary walking or typed coordinates, geodesic area and perimeter, accuracy shown, GeoJSON import/export, GeoPackage polygon import (EPSG:4326 or 3857) as fields |
| Farm map (SRS M20 GIS, FR-008) | Bottom bar Maps & GIS. Fields, geotagged observations, soil samples, trees and the GPS position drawn over an imported offline map: raster MBTiles or GeoPackage tiles (PNG, JPEG, WebP; EPSG:3857 or 4326). Files are copied into the app and checked with SQLite `quick_check`; vector (pbf) tiles and other projections are refused with a reason. Pan, pinch, double-tap; tap a field or marker for details; long-press for coordinates or to add an observation there. Planned drone routes are drawn in amber with a green start dot. **Drone photos** imports geotagged photos (EXIF GPS; altitude, time and camera go into the notes) as blue aerial observations; photos without a position are skipped and listed. Without a map, the layers are drawn on a grid. Maps are not in backups (large, and can be imported again) |
| Spatial information in AR (SRS GIS) | **Farm in AR (GPS)** (Farm tab, the map's AR view button, M03 and M14): field boundaries with corner posts on the ground, crop rows of the field you are in (within 60 m), planned drone routes at flight height and geotagged observations as pins with their distance, drawn over the live camera from the GPS position and the phone's compass and tilt sensors (rotation vector, or accelerometer and magnetometer when that is missing or gives no numbers), with magnetic declination applied. Works offline and without ARCore. Drag sideways to correct the heading; Stand at a field corner or centre when GPS is poor; Layers turns each kind on or off. Accuracy is that of phone GPS (about 3-10 m) and compass (a few degrees) |
| FR-009 Backup | AES-256-GCM chunked format, passphrase-derived key, SHA-256 manifest, staged and verified restore, export to USB/SD |

### Modules (numbering of the design screens)

Every module has its own screen (`ModuleActivity`, built from `Modules.java`): title, tab strip, live camera with scan frame, information panel with action buttons, chips and a bottom bar. The panel shows only records stored on the phone. Every tab, button and bottom-bar item opens a working screen; chips without a screen filter the panel.

| Module | Status | What works |
|---|---|---|
| M01 Crop AR Intelligence | Built | Camera recognition, crop library (12 crops) with requirements per crop, observations |
| M02 Plant Disease & Pest | Built | Camera recognition, disease/pest library, observations, spray records with PHI/REI and "do not harvest before" alerts |
| M03 Crop Layout & Planning | Built | Crop plans, spacing/density/plant counts, AR measuring, crop rotation advice by plant family. Tap a plan for its planting layout in 3D: rows clipped to the field boundary along its longest side, plant positions marked (thinned above 25,000), or place the layout in AR |
| M04 Greenhouse | Built | Designs (gable, even-span, tunnel), 3D wireframe model, climate control (heater, fans, VPD), cost estimate, climate log, hydroponics guide |
| M05 Vertical Farming | Built | Racks, towers, A-frames, containers; 3D model; lighting (DLI), nutrient recipe (g per tank for target ppm), yield and cost; climate log; tasks |
| M06 Livestock | Built | Register, pedigree, health/vaccination/breeding/production events, QR labels (print, scan with the camera or from a photo), NFC/RFID lookup, daily feed calculator |
| M07 Poultry | Built | Flocks with eggs, mortality, sales, feed, weight, vaccination; housing (space, feeders, drinkers, ventilation); house climate log |
| M08 Soil | Built | Samples (lab kept apart from meter readings and estimates), interpretation |
| M09 Irrigation | Built | Projects; pump sizing (Hazen-Williams friction, head, motor power), tank and rainwater, run time from soil water; irrigation log; Bluetooth soil and climate sensors |
| M10 Fruit & Harvest | Built | Harvest records and grades, fruit count yield estimate, maturity by crop plan, market prices (latest, average, range) |
| M11 Aquaculture | Built | Ponds and tanks: stock, biomass, density, water readings; 3D pond model |
| M12 Forestry | Built | Tree inventory with GPS, DBH, height, health; biomass and carbon (Chave et al. 2014) for one tree and the inventory; timber harvest planning |
| M13 Machinery | Built | Register, service due/overdue, logs with costs, operation and safety guide, 3D tractor and drone, work tasks |
| M14 Drone | Built | Mission planning over mapped fields, with a back-and-forth flight route (lanes one swath apart along the field's longest side, length, time with 6 s per turn, battery packs) shown in 3D at flight altitude and on the farm map; drone photo import onto the map; 3D drone; farm report (alerts and every module) saved as a text file |
| M15 Insect & Pollinator | Built | Pest library and records, crop–pollinator dependence guide, beekeeping guide |
| M16 Weed | Built | Weed library, records, herbicide guide per weed, timing guide, tank-mix calculator |
| M17 Disease Treatment & IPM | Built | Disease library with treatment references, IPM workflow, weather disease-risk check, spray records |
| M18 Education | Built | Quizzes from the local library, training records, video/PDF library played offline, knowledge community (posts and replies), learning packages |
| M19 3D Modeling & Simulation | Built | 3D models of saved designs and templates, crop growth (degree days), cost and profit, climate (VPD, dew point), scenario comparison |
| M20 Knowledge & Database Center | Built | Knowledge base, offline assistant with cited sources, database counts, standards guide, media library, package import/export |

The dashboard sensor strip reads the phone's own temperature, humidity, light and pressure sensors and shows a dash for any sensor the phone lacks. Bluetooth field sensors write into the climate logs (Farm Management → Bluetooth sensors).

### Bundled AI model

`assets/models/leaf_disease_v1.tflite`: MobileNetV2 (ImageNet weights, Apache-2.0) with a 39-class head trained by `tools/train_leaf_model.py` on PlantVillage (CC0 1.0; Arun Pandian J. and Geetharamani G., Mendeley Data, doi:10.17632/tywbtsjrjv.1): 38 crop/disease classes over 14 crops plus "no leaf". Accuracy on 5,544 held-out PlantVillage photos: 96.4 %; size 2.6 MB (weights quantised to 8 bits). It is installed and audited as "system (first run)"; deleting it in AI models removes it for good. PlantVillage photos are single leaves on plain backgrounds, so accuracy on field photos will be lower: treat the result as a suggestion and import a model trained on your own crops when you have one.

Known gaps against the SRS: sensor readings come from the phone, from Bluetooth sensors that broadcast an open format (BTHome, pvvx, ATC), or are typed in; encrypted or vendor-format sensors (for example Xiaomi MiBeacon) and USB serial devices are not supported; the farm map draws raster tiles only (no vector tiles, no reprojection beyond EPSG:3857/4326), GeoPackage feature layers come in only as field polygons, map information in AR is placed by GPS and compass, so it is metres off rather than centimetres (ARCore's Geospatial API needs Google's servers, which an offline app cannot use), and the ARCore layout editor still places layouts by hand on a detected surface; drone routes are a planning aid and are not sent to a drone (no flight-controller link, no obstacle or no-fly data), and drone photos are placed as points, not stitched (make an orthomosaic MBTiles in QGIS or the drone software and add it under Maps); one farm per installation; interface languages are English and Chinese only.

## Verification still needed (on a device)

1. First-run setup, login, PIN and biometric unlock.
2. AR measure and AR model placement on an ARCore device (place, move, scale, save, reopen); fallback on a non-ARCore device.
3. Photograph real leaves in the field and compare the bundled model's answer and the OpenCV spot share with what you see.
4. Walk a field with GPS and compare the area with a known plot.
5. Create a backup, restore it on a second device, and confirm a wrong passphrase is refused.
6. Calculator results checked against your own references or extension advice before field use.
7. A real BTHome or pvvx sensor: add it, confirm the values match its display, leave the screen open past one log interval, then turn on background logging, close the app and check the climate log an hour later.
8. Scan a printed QR label with the camera in daylight and in a dim shed.
9. Install the signed release APK on a clean phone.
10. Make an MBTiles of your farm in QGIS (drone image or a map you may use), import it, and check that walked field boundaries sit on the right features; pinch and double-tap to zoom.
11. Switch to Chinese and have a Chinese-speaking user check the wording on the main screens.
12. Import photos from a real drone (for example DJI JPEGs) and check the markers land where they were taken; compare a mission's route length and time with the drone's own planner before relying on it.
13. Place a crop plan's planting layout in AR on an ARCore phone and check the row spacing against a tape.
14. Walk to a mapped field with Farm in AR open: check that the green edge and corner posts sit near the real ones from several corners, how much heading correction is needed, and that the view follows the phone smoothly (the emulator's sensors do not move).

## Documents

`docs/` holds the user guide, a PhD thesis draft and a journal manuscript draft as PDF files. They are generated from the Python sources in `docs/src/` (HTML printed to PDF by Microsoft Edge in headless mode; screenshots in `docs/src/img/`):

```
cd docs/src
python guide.py     # AARIS_User_Guide.pdf
python thesis.py    # AARIS_PhD_Thesis.pdf (reads data/eval_tflite.json)
python paper.py     # AARIS_Journal_Article.pdf (reads data/eval_tflite.json)
```

`docs/src/data/eval_tflite.json` holds the evaluation of the shipped model on the held-out PlantVillage split. Author, university and declaration fields in the thesis and article are placeholders to be completed by the authors.
