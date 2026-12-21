"""Thesis chapters 6-12 and appendices. Evaluation numbers are read from data/*.json."""
import thesis_c
import json
import os

from common import bar_chart

HERE = os.path.dirname(os.path.abspath(__file__))


def load_eval():
    path = os.environ.get("AARIS_EVAL") or os.path.join(HERE, "data", "eval_tflite.json")
    return json.load(open(path, encoding="utf-8"))


def pct(x, nd=1):
    return ("%." + str(nd) + "f %%") % (100 * x)


TESTS = [
    ("AgroCalcTest", 3, "Tomato plant density; invalid spacing; irrigation volume and run time"),
    ("BackupCryptoTest", 6, "Round trips of various sizes; wrong passphrase; changed byte; truncation; changed final flag; foreign files"),
    ("BleSensorFormatsTest", 7, "BTHome v2 values incl. negative temperature, CO2 and light; unknown objects; encrypted BTHome recognised; pvvx; ATC"),
    ("FarmCalcTest", 8, "Pump sizing; irrigation timing; nutrient dose; light and climate; degree days with base and cap; crops and animals; tree carbon; blight risk"),
    ("GeoJsonTest", 3, "Polygon parsing; write-read keeps area; invalid coordinates refused"),
    ("GeoProjectorTest", 8, "Points ahead, to the east and on the ground; heading offset; segment clipping behind the camera; focal length"),
    ("GeoUtilsTest", 7, "One-hectare square; orientation independence; 1-degree cell at the equator; known haversine distance; point in field"),
    ("GltfModelTest", 7, "Bundled models parse with named parts; transforms and normals; refusal of unsupported files; tap picking"),
    ("GpkgGeometryTest", 4, "Polygon with envelope; multipolygon with Z and holes; points and lines; damaged blobs"),
    ("InsidePointTest", 2, "Label point inside a square and an L-shaped field"),
    ("KnowledgePackageTest", 3, "Package round trip keeps fields and crop links; foreign files refused"),
    ("LeafAnalyzerTest", 4, "Leaf green is tissue; brown and yellow lesions are spots; pale veins, glare and shadow are neither; severity wording"),
    ("MapImageFormatTest", 2, "Raster tiles recognised and vector tiles refused; SQL table names quoted"),
    ("MapTilesTest", 5, "Mercator round trip; tile of a known place; tile bounds; zoom level choice; geographic grids"),
    ("ModuleCalcTest", 11, "Greenhouse and tunnel geometry; plant capacity; vertical racks; flocks; harvest yield; ponds; basal area; service due; drone plan"),
    ("PasswordHasherTest", 3, "Correct and wrong passwords; salt makes hashes differ; malformed stored values"),
    ("QrCodesTest", 4, "Label round trip through pixels; inverted label; blank image; own and foreign codes"),
    ("QuizBuilderTest", 5, "Four distinct options with the right answer; answers match records; topic filtering"),
    ("RotationTest", 4, "Empty field; cereal followed by legume; repeated family warned; long-break families"),
    ("StripsTest", 6, "Rows and plants in a square; rotated rows; concave field gives two pieces per line; serpentine route; real field"),
    ("TranslationsTest", 2, "Every string has a Chinese entry; format placeholders match"),
]


def chapters(d, c, ev):
    from thesis_a import PIPE_SVG
    # ---------------------------------------------------------------- 6
    d.h(1, "On-device plant health recognition", new_page=True)
    d.p("Recognition in AARIS combines a neural network that names the most likely condition with an image analysis "
        "step that measures what the user can see: how sharp the photo is and how much of the leaf is discoloured. "
        "Figure 6.1 shows the pipeline.")
    d.figure(PIPE_SVG, "Recognition pipeline. The classifier and the leaf analysis run on the same photo.")
    d.h(2, "Dataset and split")
    d.p("The bundled model was trained on the 39-class PlantVillage set of %s, read from a public copy of 55,447 images: "
        "38 classes of healthy or diseased leaves of 14 crops plus one background class without leaves. Each class was "
        "shuffled with a fixed seed and split 80 / 10 / 10 into training, validation and test sets, giving %s test "
        "images. Splitting per class keeps the class balance of the original set in each part."
        % (c.t("pandian2019data"), "{:,}".format(ev["test_images"])))
    d.h(2, "Model and training")
    d.p("The network is MobileNetV2 with width multiplier 1.0 and 224 &times; 224 input %s, initialised with ImageNet "
        "weights and kept frozen. Its 1,280-dimensional pooled features feed a new head made of dropout (0.3) and a "
        "39-way softmax layer. Only the head was trained, with Adam at a learning rate of 10<sup>-3</sup>, batch size 128, "
        "and early stopping on validation loss with a patience of 5 epochs. Training stopped after 26 epochs and restored "
        "the best weights. Freezing the backbone was a deliberate choice: it trains in minutes on a laptop CPU, which "
        "lets a user retrain the head for their own crops with the provided script." % c.p("sandler2018"),
        "Input photos are centre-cropped to a square, resized to 224 &times; 224 with bilinear interpolation and scaled "
        "to [&minus;1, 1]. The Keras model reached a test accuracy of 96.45 %% in floating point. It was then converted to "
        "TensorFlow Lite with dynamic-range quantisation, which stores weights as 8-bit integers %s. The exported file is "
        "%s bytes (%.1f MB)." % (c.p("jacob2018"), "{:,}".format(ev["model_bytes"]), ev["model_bytes"] / 1e6))
    d.h(2, "Inference in the app")
    d.p("A model is a record in the <span class=\"mono\">ai_models</span> table with its file path, input size, data type, "
        "class labels and SHA-256 digest. The digest is computed on import and checked again before each load, so a "
        "changed or damaged file is refused. The interpreter runs on the CPU with a user-set number of threads. The app "
        "supports float32, uint8 and int8 inputs and reads the quantisation parameters from the model.",
        "The softmax output is sorted and the top three classes are shown with their probabilities. If the top "
        "probability is below a threshold (60 %% by default, adjustable), the answer is labelled <i>Uncertain</i> and "
        "phrased as \"Closest: ...\". This follows the observation of %s that confidence on field photos varies widely: "
        "a low-confidence answer is still shown, because it may be right, but it is not presented as a finding. Every "
        "prediction is stored with its model, time and probabilities." % c.t("ramcharan2019"))
    d.h(2, "Colour-based leaf analysis")
    d.p("The classifier names a condition but does not say how much of the leaf is affected. A separate OpenCV step "
        "%s measures this on the same photo, scaled so its longer side is at most 800 px:" % c.p("bradski2000"))
    d.add("""<ol><li>Sharpness is the variance of the Laplacian of the grey image; values under 60 trigger a blur warning.
Mean grey level gives a brightness warning.</li>
<li>Pixels with hue 30-90, saturation at least 45 and value at least 35 (OpenCV HSV ranges) are green tissue. A morphological
closing with a 15 px elliptical kernel joins them, and outer contours larger than 1 % of the image are filled to form the leaf
outline, which includes spots inside it. Pixels darker than value 25 are removed as shadow.</li>
<li>Inside the outline, pixels with hue up to 30 or from 165, saturation at least 50 and value at least 40 are discoloured
(yellow, brown or reddish). An opening with a 3 px kernel removes noise, and contours of at least 12 px or 0.003 % of the
image count as spots.</li>
<li>The discoloured share of the leaf area gives a severity band: under 0.25 % little or none, under 5 % light, under 25 %
moderate, otherwise severe. The band pre-fills the observation's severity.</li></ol>""")
    d.p("The thresholds were tuned on PlantVillage photos so that healthy tomato, potato, apple and grape leaves read "
        "under 1 %. The method measures colour, not cause: spots from disease, nutrient deficiency, sun scorch or dirt "
        "look alike, and dark or black lesions are under-counted because they fall below the saturation and value "
        "limits. The app tells the user both facts on the result screen.")

    # ---------------------------------------------------------------- 7
    d.h(1, "Augmented reality and 3D", new_page=True)
    d.h(2, "Two AR modes")
    d.p("AARIS offers two kinds of AR because no single method serves every phone and task. ARCore tracking gives "
        "centimetre-level registration within a few metres and is used for measuring and for placing 3D models on a "
        "detected surface. Location-based AR (Section 5.6) works on every phone and over a whole farm, with metre-level "
        "accuracy. ARCore's geospatial mode would combine the two, but it localises against Google's servers and so "
        "conflicts with the offline requirement.")
    d.h(2, "ARCore measuring and placement")
    d.p("On supported phones the app checks ARCore availability first and never sends the user to an app store; on "
        "unsupported phones the AR buttons open the 3D view instead. The ARCore session detects horizontal and vertical "
        "planes. A tap is converted to a hit test against them and creates an anchor. Distances are measured between "
        "anchors, and areas from a polygon of anchors on a plane.",
        "For placement, the first tap sets the origin of a layout. Models are then added, moved by dragging, scaled by "
        "pinching and turned by twisting, and each can be labelled. A layout is saved as an "
        "<span class=\"mono\">ar_projects</span> row with one <span class=\"mono\">ar_anchors</span> row per model, holding "
        "the model reference and its pose relative to the origin, so it can be reopened and placed again.")
    d.h(2, "Reading and rendering glTF models")
    d.p("Models use glTF 2.0 in its binary form, GLB %s. AARIS includes its own reader: it parses the JSON chunk and "
        "the binary chunk, walks the node tree with each node's transform, reads mesh primitives (positions, normals, "
        "texture coordinates and indices, with accessor strides and component types), and reads materials with base "
        "colour and base-colour textures. Files that require extensions the reader does not implement, such as Draco or "
        "meshopt compression, are refused with a reason rather than drawn wrongly. Imported files are limited to 64 MB "
        "and stored with their SHA-256 digest. The renderer draws lit, textured meshes with OpenGL ES 2.0." % c.p("khronos2017"))
    d.p("The six bundled models were generated by a script from simple geometric parts, each with a name and a note "
        "stored in the glTF <span class=\"mono\">extras</span> field. Tapping the screen casts a ray from the camera "
        "through the touch point, intersects it with the triangles of each part in model space, and selects the nearest "
        "hit; the part's name and note are shown and translated like the rest of the interface.")
    d.h(2, "Generated 3D content")
    d.p("Besides the bundled models, the app builds 3D views from records: greenhouse frames from their design "
        "parameters, vertical farm units, ponds, fields with their fences and a north arrow, crop plans with every row and "
        "plant position, and drone routes at flight altitude. These are line models in the same scene system, so the "
        "orbit, zoom and picking interactions are shared. For large plans, plant markers are thinned to at most 25,000 "
        "so the view stays responsive, and the screen states the thinning factor.")

    # ---------------------------------------------------------------- 8
    d.h(1, "Agronomic calculators", new_page=True)
    d.p("The 18 calculators turn standard agronomic and engineering formulas into short forms. Each shows its formula in "
        "words, starts from typical values and flags results outside common limits. This chapter gives the main "
        "formulas, with the sources the code cites.")
    d.h(2, "Irrigation and pumps")
    d.p("The flow needed to apply a depth h (mm) over an area A (m&sup2;) in t hours is Q = A&middot;h / (1000&middot;t) "
        "m&sup3;/h. Friction loss in the main pipe uses the Hazen-Williams equation %s in SI form, for flow q in m&sup3;/s, "
        "length L, inner diameter D in metres and roughness coefficient C (140 for PE and PVC):" % c.p("williams1905"))
    d.eqn("h<sub>f</sub> = 10.67 &middot; L &middot; q<sup>1.852</sup> / (C<sup>1.852</sup> &middot; D<sup>4.8704</sup>)")
    d.p("The calculator adds 10 % for fittings. Total head is the static lift plus friction plus the outlet pressure "
        "(1 bar = 10.2 m), and the shaft power is P = &rho;&middot;g&middot;q&middot;H / &eta;. A motor 20 % above P is "
        "suggested, rounded up to a standard size, and a warning appears when pipe velocity exceeds 1.5 m/s.",
        "Irrigation run time comes from the readily available water in the root zone, the product of available water "
        "per metre of soil, root depth and the allowed depletion fraction, following the approach of %s." % c.t("allen1998"))
    d.h(2, "Climate under cover")
    d.p("Saturation vapour pressure uses the form given by %s, and the vapour pressure deficit follows from relative "
        "humidity:" % c.t("allen1998"))
    d.eqn("e<sub>s</sub>(T) = 0.6108 &middot; exp(17.27 T / (T + 237.3)) kPa, &nbsp;&nbsp; VPD = e<sub>s</sub>(T) &middot; (1 &minus; RH/100)")
    d.p("Dew point uses the matching Magnus inversion. The daily light integral is DLI = PPFD &middot; hours &middot; "
        "0.0036 mol m<sup>-2</sup> d<sup>-1</sup>, which converts &mu;mol m<sup>-2</sup> s<sup>-1</sup> over the "
        "photoperiod into moles per day; the inverse gives the hours of light needed for a target DLI.")
    d.h(2, "Crop development and yield")
    d.p("Growing degree days use the averaging method with a base temperature and an upper cut-off, in which both "
        "daily extremes are first limited to the range between base and cut-off, one of the two interpretations "
        "discussed by %s:" % c.t("mcmaster1997"))
    d.eqn("GDD = max(0, (T<sub>max</sub>* + T<sub>min</sub>*)/2 &minus; T<sub>base</sub>), &nbsp; T* = min(max(T, T<sub>base</sub>), T<sub>cap</sub>)")
    d.p("The growth simulation accumulates GDD over a season from typical temperatures and reports when a crop's "
        "requirement is reached. Yield from fruit counts multiplies fruits per sample plant, mean fruit mass and plant "
        "count; the break-even yield divides the cost per hectare by the price.")
    d.h(2, "Trees and carbon")
    d.p("Above-ground biomass of a tree uses the pantropical model of %s, with wood density &rho; in g/cm&sup3;, diameter "
        "D at 1.3 m in cm and height H in m:" % c.t("chave2014"))
    d.eqn("AGB = 0.0673 &middot; (&rho; D<sup>2</sup> H)<sup>0.976</sup> kg")
    d.p("Carbon is (1 + root-to-shoot ratio) &middot; AGB &middot; 0.47, using the default carbon fraction of %s, and "
        "CO<sub>2</sub> equivalent multiplies carbon by 44/12. Stem volume for timber planning is basal area times "
        "height times a form factor of about 0.5." % c.t("ipcc2006"))
    d.h(2, "Other calculators")
    d.p("The remaining calculators cover greenhouse geometry and cost (cover area from wall height, span and roof "
        "shape, with Ramanujan's approximation for arched roofs), heat loss through the cover (U-value times area times "
        "temperature difference), ventilation rate per floor area, nutrient solution recipes (grams of fertiliser for a "
        "target ppm, with P<sub>2</sub>O<sub>5</sub> and K<sub>2</sub>O converted to elemental P and K), livestock dry "
        "matter intake as a share of body weight, poultry house space and equipment, spray tank mixes, and a weather "
        "disease-risk check from temperature, humidity and leaf wetness hours. They are simple formulas; their value in "
        "the app is that they sit next to the records they apply to.")

    # ---------------------------------------------------------------- 9
    d.h(1, "Security and data management", new_page=True)
    d.h(2, "Threat model")
    d.p("AARIS assumes a phone that may be shared among farm staff, lost or stolen, and backups that may be copied to "
        "USB drives. It does not defend against an attacker with root access to an unlocked phone, which Android's own "
        "sandbox does not either. Within that model the goals are: only authorised users can read or change records, "
        "every change can be traced, backups are unreadable without the passphrase, restores cannot leave the database "
        "half-written, and imported files cannot silently replace trusted ones.")
    d.h(2, "Authentication and roles")
    d.p("Passwords and PINs are hashed with PBKDF2-HMAC-SHA256 with 120,000 iterations and a 16-byte random salt %s. "
        "The stored string records the iteration count, so it can be raised later without breaking existing accounts. "
        "After 5 failed attempts an account is locked for 60 s. Biometric unlock uses a key in the Android Keystore that "
        "requires user authentication, so the fingerprint never reaches the app." % c.p("turan2010"),
        "Authorisation uses four roles. Administrators hold all seven permissions; managers can create, edit and "
        "delete records and manage backups, models and settings; workers can create and edit records; viewers can only "
        "read. Every service call checks the permission it needs and writes an audit record with the user, action, "
        "table and record.")
    d.h(2, "Encrypted backups")
    d.p("A backup is a ZIP of the database, photos, models and knowledge files with a SHA-256 manifest, encrypted as a "
        "stream. The key is derived from the user's passphrase with PBKDF2-HMAC-SHA256 (200,000 iterations, 16-byte "
        "salt) and used with AES-256 in GCM mode %s. The stream is split into 1 MiB chunks, each encrypted with its own "
        "nonce made of an 8-byte random prefix and a chunk counter, and the last chunk carries a final flag. This "
        "detects reordered, removed or truncated chunks as well as changed bytes, and it lets the app encrypt backups "
        "larger than memory. The header holds a magic string, the iteration count (accepted only between 10,000 and "
        "10,000,000), the salt and the nonce prefix." % c.p("dworkin2007"),
        "Restore is staged. The file is decrypted to a temporary area, every entry is checked against the manifest, and "
        "only then is the live database closed and replaced. A wrong passphrase or a damaged file stops the restore before "
        "anything changes. Restored databases from older schema versions are migrated on open.")
    d.h(2, "Offline by construction")
    d.p("The manifest declares no <span class=\"mono\">INTERNET</span> permission. Android enforces this at the operating "
        "system level, so no library inside the APK can open a network socket, whatever its code does. This is a "
        "stronger guarantee than a setting in the app, and it is easy for a user or auditor to check from the "
        "installed app's permission list. All libraries are bundled in the APK; the project also builds without "
        "network access from vendored copies of ZXing and OpenCV.")

    # ---------------------------------------------------------------- 10
    d.h(1, "Evaluation", new_page=True)
    d.p("This chapter reports what was measured, on what, and with what result. Table 10.1 lists the test environment. "
        "All on-device figures come from the emulator listed there and should be read as indicative of a mid-range "
        "phone, not as measurements of one.")
    d.table(["Item", "Value"], [
        ["Build", "AARIS 0.9.0 (version code 2); release APK signed (scheme v2/v3), shrunk with R8, 64-bit ARM"],
        ["Device for app measurements", "LDPlayer 14 emulator: Android 14 (API 34), x86_64, 4 cores, 6 GB RAM"],
        ["Host", "Intel Core i5-10210U at 1.60 GHz, Windows 11"],
        ["Model evaluation", "Shipped .tflite file run by TensorFlow Lite 2.11 (Python) on the same host, 4 threads"],
        ["Test data", "PlantVillage, 39 classes, %s held-out images (10 %% per class, fixed seed)" % "{:,}".format(ev["test_images"])],
    ], "Test environment.", widths=["30%", "70%"])
    d.h(2, "Unit tests and static analysis")
    d.p("The project has 104 JVM unit tests in 21 classes (Table 10.2). All pass on the final build. Android lint "
        "reports no errors; its warnings concern style and API suggestions. The tests focus on the parts where a "
        "silent error would mislead a user: geometry, calculators, parsers for external formats, cryptography and the "
        "completeness of the translations.")
    d.table(["Test class", "Tests", "What is checked"], [[a, str(b), t] for a, b, t in TESTS] + [["Total", "104", ""]],
            "Unit tests.", widths=["26%", "8%", "66%"], cls="long")
    d.h(2, "Worked examples checked by hand")
    d.p("Unit tests check functions in isolation. To check the path from the screen to the result, I entered inputs in "
        "the running app and compared the displayed outputs with independent calculations (Table 10.3).")
    d.table(["Example", "App result", "Independent value", "Difference"], [
        ["Field area, 4 typed corners (38.907&deg;N)", "6,943.0 m&sup2;", "6,933.06 m&sup2; (WGS84 geodesic, GeographicLib)", "+0.14 %"],
        ["Field perimeter", "341.5 m", "341.39 m (WGS84 geodesic)", "+0.03 %"],
        ["Tomato density, 120 &times; 45 cm", "18,519 plants/ha", "10<sup>4</sup> / (1.2 &times; 0.45) = 18,518.5", "rounding"],
        ["Plants on 6,943 m&sup2; (density)", "12,857", "18,518.5 &times; 0.6943 = 12,857.4", "rounding"],
        ["Rows across the 66.3 m short side", "55", "floor((66.32 &minus; 0.6) / 1.2) + 1 = 55", "none"],
        ["Pump flow (1 ha, 25 mm, 8 h)", "31.25 m&sup3;/h", "10,000 &times; 25 / 1000 / 8 = 31.25", "none"],
        ["Pipe velocity, 75 mm", "1.96 m/s", "0.008681 / (&pi; &middot; 0.075&sup2; / 4) = 1.965", "rounding"],
        ["Friction loss + 10 %", "17.1 m", "Hazen-Williams 15.58 m &times; 1.1 = 17.14", "rounding"],
        ["Shaft power, 42.4 m head, &eta; 0.6", "6.02 kW", "9.81 &times; 0.008681 &times; 42.4 / 0.6 = 6.02", "none"],
    ], "Results entered in the app compared with independent calculations.", widths=["30%", "16%", "38%", "16%"])
    d.p("The area difference comes from the spherical Earth model. Repeating the comparison for a 1 km &times; 1 km "
        "square showed a difference of +0.67 % at the equator, +0.14 % at 38.9&deg;N and &minus;0.34 % at 60&deg;N. For a "
        "1 ha field, 0.67 % is 67 m&sup2;, while a 3 m GNSS error along one side of a 100 m square field changes the area "
        "by 300 m&sup2;. The spherical formula is therefore not the limiting factor, but an ellipsoidal formula would "
        "remove a systematic bias at little cost and is listed as future work.")
    _model_results(d, c, ev)
    d.h(2, "Speed and resources on the device")
    d.p("Table 10.6 collects the timing and resource measurements. Inference was measured in three ways: the app's "
        "built-in benchmark (10 runs on a fixed input with the default 2 threads), the time the app reported for single "
        "photos, and the shipped model run on the host CPU by the Python interpreter.")
    lat = ev["latency_ms_pc_4threads"]
    d.table(["Measurement", "Result"], [
        ["In-app benchmark, 2 threads, 10 runs", "mean 1,135 ms, worst 1,371 ms"],
        ["Single photos in the app (3 photos)", "1,497 ms, 1,540 ms, 1,620 ms"],
        ["Host CPU, Python TFLite, 4 threads, %s images" % "{:,}".format(ev["test_images"]), "mean %.0f ms, median %.0f ms, 95th percentile %.0f ms" % (lat["mean"], lat["p50"], lat["p95"])],
        ["Cold start to first screen (5 runs)", "1,762 to 2,144 ms, mean 1,959 ms"],
        ["Memory on the dashboard after login", "67.5 MB PSS (161 MB RSS)"],
        ["Release APK size", "34.1 MB (64-bit ARM only; debug APK with x86_64: 107.9 MB)"],
        ["Bundled model size", "%.1f MB" % (ev["model_bytes"] / 1e6)],
    ], "Timing and resource measurements.", widths=["45%", "55%"])
    d.p("All inference times are below the 3 s target of NFR-002. The emulator translates no ARM code here (the debug "
        "build includes x86_64 libraries), but it shares the host CPU with Windows and its own overhead, so a current "
        "mid-range ARM phone may be faster or slower; the in-app benchmark exists so that users can check their own "
        "device. AR frame rate (the 30 FPS target) could not be measured without ARCore hardware.")
    d.h(2, "Acceptance criteria")
    d.p("The SRS lists 24 acceptance criteria. Table 10.7 gives the status of each in three categories: met and "
        "verified on the emulator, built but not verifiable without hardware, and not yet verified.")
    rows = [
        ["1", "APK installs locally", "Met"], ["2", "Launches without internet", "Met (no INTERNET permission)"],
        ["3", "Local authentication works", "Met"], ["4", "Dashboard works", "Met"], ["5", "Camera works", "Met (emulator camera)"],
        ["6", "AR on compatible devices", "Built; needs an ARCore phone"], ["7", "Camera fallback", "Met"],
        ["8", "Bundled AI model performs local inference", "Met"], ["9", "Information retrieved from SQLite", "Met"],
        ["10", "AR annotations displayed", "Met for location-based AR; ARCore annotations need hardware"],
        ["11", "Crop records created and retrieved", "Met"], ["12", "Field area calculated", "Met (Table 10.3)"],
        ["13", "Local 3D assets displayed", "Met"], ["14", "Livestock records managed", "Met"], ["15", "Soil records managed", "Met"],
        ["16", "Irrigation projects created", "Met"], ["17", "Observations saved", "Met"], ["18", "Offline maps imported and displayed", "Met (test MBTiles and GeoPackage files)"],
        ["19", "Encrypted backup created", "Met (unit tests; emulator)"], ["20", "Restore works offline", "Met on one device; cross-device restore not yet tested"],
        ["21", "Database integrity maintained", "Met (integrity checks after migrations and restore)"], ["22", "Security tests pass", "Unit tests pass; no external security review"],
        ["23", "Performance targets on qualified devices", "Inference target met on emulator; AR frame rate not measured"],
        ["24", "User documentation available", "Met (user guide)"],
    ]
    d.table(["#", "Criterion", "Status"], rows, "Status of the SRS acceptance criteria.", widths=["6%", "44%", "50%"], cls="long")
    thesis_c.demo(d, c)


def _model_results(d, c, ev):
    d.h(2, "Classifier accuracy")
    pc = ev["per_class"]
    worst = sorted(pc.items(), key=lambda kv: kv[1]["recall"])[:6]
    d.p("The shipped TFLite file, evaluated on the %s held-out test images, reached a top-1 accuracy of %s and a top-3 "
        "accuracy of %s; the macro-averaged F1 score over the 39 classes was %.3f. The floating-point Keras model had "
        "reached 96.45 %% on the same split, so dynamic-range quantisation changed accuracy by %+.2f percentage points."
        % ("{:,}".format(ev["test_images"]), pct(ev["top1"], 2), pct(ev["top3"], 2), ev["macro_f1"], 100 * ev["top1"] - 96.45))
    d.p("Accuracy is not uniform across classes (Figure 10.1). The weakest classes by recall were %s. These are mostly "
        "classes with similar-looking symptoms on the same crop, which is where a frozen ImageNet backbone has the least "
        "specific features." % "; ".join("%s (%s, n = %d)" % (k, pct(v["recall"]), v["n"]) for k, v in worst))
    data = sorted(((k, v["recall"]) for k, v in pc.items()), key=lambda kv: kv[1])
    d.figure(bar_chart(data, width=640, label_w=300, low=0.9, bar_h=11, gap=3),
             "Recall per class on the held-out test set, lowest first. Bars below 90 % are shown in red.")
    conf = ev["top_confusions"][:8]
    d.table(["True class &rarr; predicted class", "Count"], [[k.replace("->", "&rarr;"), str(n)] for k, n in conf],
            "Most frequent confusions on the test set.", widths=["85%", "15%"])
    bins = ev["confidence_bins"]
    rows = []
    for b in bins:
        rows.append(["%.0f-%.0f %%" % (100 * b["from"], 100 * b["to"]), "{:,}".format(b["n"]),
                     pct(b["n"] / ev["test_images"]), pct(b["accuracy"]) if b["accuracy"] is not None else "-"])
    d.table(["Top-class confidence", "Images", "Share", "Accuracy"], rows,
            "Accuracy by the model's own confidence. The app's default threshold is 60 %.", widths=["30%", "20%", "20%", "30%"])
    hi = [b for b in bins if b["from"] >= 0.9][0]
    lo = [b for b in bins if b["to"] <= 0.5 + 1e-9]
    d.p("The confidence is informative. Images on which the model was at least 90 %% confident were classified correctly "
        "%s of the time, while %s fell below 50 %% confidence, with an accuracy of %s. This supports the design decision "
        "to show low-confidence answers as uncertain rather than hiding them or presenting them as findings."
        % (pct(hi["accuracy"]), "{:,} images".format(lo[0]["n"]) if lo else "few images",
           pct(lo[0]["accuracy"]) if lo and lo[0]["accuracy"] is not None else "n/a"))
    d.p("These numbers describe PlantVillage photos only. %s and %s both found large drops when such models meet photos "
        "taken in the field, and the one leaf photo from a different source that I tested in the app (labelled early "
        "blight at its source) was reported as uncertain, with spider mites at 48 %% as the closest class. Field accuracy "
        "must be measured separately before the model's answers are relied on." % (c.t("mohanty2016"), c.t("singh2020")))


def discussion(d, c, ev):
    d.h(1, "Discussion", new_page=True)
    d.h(2, "RQ1: one offline application")
    d.p("The first question was whether the SRS functions fit in one Android app with no network permission, and "
        "how to keep it maintainable. The answer from this work is yes, with qualifications. All 20 modules and the "
        "nine functional requirement groups are implemented in one APK of 34.1 MB, and Android enforces the offline "
        "property. Three design choices kept the code base manageable at about 30,000 lines: a single service contract "
        "with permission checks, validation, audit and a result type; module screens and calculators generated from "
        "declarative definitions; and pure, tested computation packages with no Android dependencies. The schema grew "
        "from 22 to 45 tables over six versions with automatic migrations, which shows that the design accepts new "
        "modules without rewriting old ones, as NFR-009 asks.",
        "The qualification is that maintainability was judged by the developer. An independent code review and a second "
        "developer extending the system would give stronger evidence.")
    d.h(2, "RQ2: on-device recognition")
    d.p("A 2.6 MB model classified a held-out PlantVillage image in about 1.1 to 1.6 s on the emulated device, with the "
        "accuracy reported in Section 10.3, and quantisation cost almost nothing in accuracy. These results confirm that "
        "on-device inference is practical on phone-class CPUs. They do not show that the model is useful in the field; "
        "the literature and my single out-of-domain test both point the other way. The more durable result is the design "
        "around the model: a checksum-verified model registry, a confidence threshold that labels weak answers as "
        "uncertain, a colour-based measurement of affected tissue that does not depend on the model, and a retraining "
        "script that lets users replace the head with one trained on their own crops.")
    d.h(2, "RQ3: spatial accuracy without ARCore")
    d.p("The geometry itself is not the weak link. The spherical area formula differed from the ellipsoidal reference "
        "by 0.14 % for the test field, and the row generator matched hand calculation exactly. The limit is the "
        "inputs: phone GNSS errors of a few metres and compass errors of a few degrees. Location-based AR therefore "
        "places field edges and rows to within several metres, which is enough to show which field one is in and where "
        "its rows run, but not to guide work at the plant level. Fixing the position to a known corner and correcting "
        "the heading by hand reduce these errors, and I expect that their real-world effect will be the first thing a "
        "field trial shows.")
    d.h(2, "RQ4: security without a server")
    d.p("Role-based access, salted password hashing, lockout, an audit trail and authenticated encryption of backups "
        "were all achievable on the device. The chunked AES-GCM format detects every kind of tampering covered by the "
        "unit tests, and staged restore prevents half-written databases. The main residual risks are a weak passphrase "
        "chosen by the user and an unlocked, rooted phone, both outside the app's control.")
    d.h(2, "Threats to validity")
    d.p("Internal validity: the worked examples and the test suite were written by the same person who wrote the code, "
        "so shared misunderstandings could pass both. I reduced this risk by checking against external references "
        "(GeographicLib for geodesy, published formulas for the calculators) where possible. Construct validity: "
        "PlantVillage accuracy measures recognition of single leaves on plain backgrounds, not field diagnosis. External "
        "validity: emulator timings depend on the host computer, and no farmer has used the app. The translation into "
        "Chinese was machine-assisted and has not been reviewed by a native speaker.")

    d.h(1, "Conclusion and future work", new_page=True)
    d.p("This thesis set out to test whether a farm decision-support app could do its main work with no network at all. "
        "AARIS shows that it can. Recognition, measurement, planning, mapping, AR, records and encrypted backup all run "
        "on the phone, the operating system enforces the offline property, and the measured accuracy and speed of the "
        "on-device parts meet the targets set in the requirements. For farms with poor connectivity, and for farmers who "
        "want to keep their records to themselves, this removes the main technical reason to depend on a server.",
        "The work also shows where the remaining uncertainty lies. It is not in the software's arithmetic, which tests and "
        "independent checks confirm, but in the meeting point between the app and the field: photos taken in real "
        "light, GNSS and compass readings on a real farm, and the habits of real users. That is where the next stage of "
        "this research must go.")
    d.h(2, "Future work")
    d.add("""<ol><li><b>Field trials.</b> Collect photos with ground-truth diagnoses on working farms, measure the model's field
accuracy, and fine-tune the head (or the whole network) on those photos.</li>
<li><b>ARCore hardware tests.</b> Measure placement accuracy against a tape and the AR frame rate on supported phones.</li>
<li><b>Location-based AR accuracy.</b> Survey field corners with RTK GNSS and measure how far the drawn edges are from them
at several distances, with and without the corner fix.</li>
<li><b>Ellipsoidal geometry.</b> Replace the spherical area formula with the geodesic polygon area to remove the latitude-dependent bias.</li>
<li><b>Usability study.</b> Observe farmers and extension officers using the app and measure task completion.</li>
<li><b>Assistant.</b> The assistant currently matches English keywords against local data. A small on-device language model
or a bilingual keyword index would let it answer in both interface languages.</li>
<li><b>Data exchange.</b> Peer-to-peer synchronisation between phones on the same farm, still without a server.</li></ol>""")


def appendices(d, c):
    d.h(1, "Appendix A: Database tables", new_page=True, numbered=False, prefix="A")
    tables = ("ai_models, ai_predictions, animal_health_events, app_settings, ar_anchors, ar_projects, assistant_messages, "
              "audit_logs, backup_records, community_notes, crop_plans, crop_species, diseases, drone_missions, env_readings, "
              "farm_tasks, farms, field_boundaries, fields, flock_events, greenhouse_designs, harvest_records, "
              "irrigation_projects, livestock_animals, machine_logs, machines, map_layers, media_items, models_3d, "
              "permissions, plant_observations, pond_logs, ponds, poultry_flocks, price_records, role_permissions, roles, "
              "sensor_devices, soil_samples, spray_records, training_results, trees, user_roles, users, vertical_units")
    d.p("The 45 tables of schema version 6, in alphabetical order: <span class=\"mono\">%s</span>." % tables)
    d.h(1, "Appendix B: Reproducing the build and the evaluation", numbered=False, prefix="B")
    d.p("The source tree builds offline with the Gradle wrapper and JDK 11:")
    d.add("<pre>gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease</pre>")
    d.p("The classifier is retrained with <span class=\"mono\">tools/train_leaf_model.py</span> from the PlantVillage "
        "parquet files; the evaluation in Section 10.3 uses the same per-class split (seed 20261220) and the shipped "
        "<span class=\"mono\">leaf_disease_v1.tflite</span>. The worked examples in Table 10.3 can be repeated in the app "
        "with the inputs given there; the geodesic reference values were computed with GeographicLib 2.1 (WGS84).")
    d.p("The interface strings are extracted with <span class=\"mono\">tools/extract_ui_strings.py</span>, and the "
        "bundled 3D models are generated with <span class=\"mono\">tools/make_glb_models.py</span>.")
