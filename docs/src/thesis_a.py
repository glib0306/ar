"""Thesis chapters 1-6."""
import thesis_c
from common import bar_chart

ARCH_SVG = """<svg width="640" height="360" viewBox="0 0 640 360" xmlns="http://www.w3.org/2000/svg" font-family="Calibri,Arial" font-size="11">
<defs><marker id="ar" markerWidth="8" markerHeight="8" refX="7" refY="4" orient="auto"><path d="M0,0 L8,4 L0,8 z" fill="#555"/></marker></defs>
<rect x="10" y="10" width="620" height="62" rx="6" fill="#e8f5e9" stroke="#2e7d32"/>
<text x="20" y="28" font-weight="bold" fill="#1b5e20">Presentation (ui)</text>
<text x="20" y="46">Activities and fragments; 20 module screens generated from one definition (Modules.java); calculators;</text>
<text x="20" y="62">3D views (SceneView, ArSceneActivity, GeoArActivity); map view; I18n (English, Simplified Chinese)</text>
<rect x="10" y="88" width="620" height="78" rx="6" fill="#f1f8e9" stroke="#558b2f"/>
<text x="20" y="106" font-weight="bold" fill="#33691e">Services (service) - every call checks role permissions and input, returns Result&lt;T&gt;, writes an audit record</text>
<text x="20" y="124">Authentication, Field (GIS), Crop, CropPlanning, Observation, Livestock, Soil, Irrigation, Ops (M04-M18),</text>
<text x="20" y="140">FarmLog, PlantRecognition (TFLite), LocalAI (assistant), Backup, Map, KnowledgePackage, Settings, Audit</text>
<text x="20" y="156">Service locator (core/Services), session, background executor (core/Async)</text>
<rect x="10" y="182" width="300" height="96" rx="6" fill="#fffde7" stroke="#9e9d24"/>
<text x="20" y="200" font-weight="bold" fill="#827717">Domain computation (pure Java, unit-tested)</text>
<text x="20" y="218">gis: GeoUtils, LocalFrame, Strips, FlightRoute,</text>
<text x="20" y="234">WebMercator, TileGrid, GpkgGeometry, GeoProjector</text>
<text x="20" y="250">agro: AgroCalc, FarmCalc, ModuleCalc, Rotation</text>
<text x="20" y="266">gltf, scene (Ray picking), vision (LeafAnalyzer)</text>
<rect x="330" y="182" width="300" height="96" rx="6" fill="#e3f2fd" stroke="#1565c0"/>
<text x="340" y="200" font-weight="bold" fill="#0d47a1">Security</text>
<text x="340" y="218">PasswordHasher: PBKDF2-HMAC-SHA256, 120,000 iter.</text>
<text x="340" y="234">BackupCrypto: AES-256-GCM, 1 MiB chunks</text>
<text x="340" y="250">KeystoreHelper: Android Keystore (biometric)</text>
<text x="340" y="266">Hashing: SHA-256 for models, files, manifests</text>
<rect x="10" y="294" width="620" height="56" rx="6" fill="#fbe9e7" stroke="#bf360c"/>
<text x="20" y="312" font-weight="bold" fill="#bf360c">Platform and libraries (all on the device)</text>
<text x="20" y="330">Room/SQLite (45 tables, schema v6) - CameraX - ARCore 1.31 - OpenGL ES 2.0 - TensorFlow Lite 2.11 (CPU) -</text>
<text x="20" y="346">OpenCV 4.10 - ZXing 3.3.3 - WorkManager - Bluetooth LE scanner - GNSS and rotation-vector sensors</text>
<line x1="320" y1="72" x2="320" y2="88" stroke="#555" marker-end="url(#ar)"/>
<line x1="160" y1="166" x2="160" y2="182" stroke="#555" marker-end="url(#ar)"/>
<line x1="480" y1="166" x2="480" y2="182" stroke="#555" marker-end="url(#ar)"/>
<line x1="320" y1="166" x2="320" y2="294" stroke="#555" marker-end="url(#ar)"/>
</svg>"""

PIPE_SVG = """<svg width="640" height="150" viewBox="0 0 640 150" xmlns="http://www.w3.org/2000/svg" font-family="Calibri,Arial" font-size="10.5">
<defs><marker id="a2" markerWidth="8" markerHeight="8" refX="7" refY="4" orient="auto"><path d="M0,0 L8,4 L0,8 z" fill="#555"/></marker></defs>
<g fill="#f1f8e9" stroke="#558b2f">
<rect x="5" y="20" width="92" height="50" rx="5"/><rect x="112" y="20" width="100" height="50" rx="5"/><rect x="227" y="20" width="100" height="50" rx="5"/>
<rect x="342" y="20" width="96" height="50" rx="5"/><rect x="453" y="20" width="86" height="50" rx="5"/><rect x="554" y="20" width="80" height="50" rx="5"/></g>
<g text-anchor="middle"><text x="51" y="41">Photo</text><text x="51" y="56">(CameraX or file)</text>
<text x="162" y="41">EXIF rotation,</text><text x="162" y="56">centre crop 224 px</text>
<text x="277" y="41">Model check:</text><text x="277" y="56">SHA-256 vs record</text>
<text x="390" y="41">TFLite CPU,</text><text x="390" y="56">N threads</text>
<text x="496" y="41">Softmax top-3,</text><text x="496" y="56">threshold</text>
<text x="594" y="41">Result +</text><text x="594" y="56">observation</text></g>
<g stroke="#555" marker-end="url(#a2)"><line x1="97" y1="45" x2="111" y2="45"/><line x1="212" y1="45" x2="226" y2="45"/><line x1="327" y1="45" x2="341" y2="45"/><line x1="438" y1="45" x2="452" y2="45"/><line x1="539" y1="45" x2="553" y2="45"/></g>
<rect x="112" y="95" width="326" height="44" rx="5" fill="#fffde7" stroke="#9e9d24"/>
<text x="275" y="113" text-anchor="middle">OpenCV LeafAnalyzer (in parallel): sharpness, brightness,</text>
<text x="275" y="129" text-anchor="middle">leaf outline (HSV green), discoloured share, spot count</text>
<line x1="51" y1="70" x2="111" y2="117" stroke="#555" marker-end="url(#a2)"/>
<line x1="438" y1="117" x2="594" y2="71" stroke="#555" marker-end="url(#a2)"/>
</svg>"""


def front(d, c, pages):
    d.add("""<div class="title">
<div class="tt1">Design and Evaluation of an Offline Mobile Platform Combining Augmented Reality, <span style="white-space:nowrap">On-Device</span> Deep Learning and GIS for Farm Decision Support</div>
<div class="tt2">The AARIS system</div>
<div class="tt3">A thesis submitted in fulfilment of the requirements for the degree of<br><b>Doctor of Philosophy</b><br>in [field of study]</div>
<div class="tt4">by<br><b>[Candidate's full name]</b></div>
<div class="tt5">[Department]<br>[Faculty]<br>[University]</div>
<div class="tt6">Supervisor: [name] &middot; Co-supervisor: [name]</div>
<div class="tt7">December 2026</div></div>""")
    d.h(1, "Declaration", numbered=False, new_page=True, toc=False)
    d.p("[The candidate completes this page according to the university's rules.]",
        "I declare that this thesis is my own work and that it has not been submitted for a degree at any other "
        "institution. Where I have used the work of others, it is acknowledged in the text and in the list of references.",
        "[Statement on the use of software tools, including any AI-based writing or coding assistance, as required by the "
        "university's policy. This statement must describe accurately which parts of the software, the analysis and the "
        "text were produced with such tools.]",
        "Signature: ____________________ &nbsp;&nbsp;&nbsp; Date: ______________")
    d.h(1, "Abstract", numbered=False, new_page=True)
    d.p("Farm decision-support apps usually assume a data connection: images go to a server for classification, maps "
        "stream from a tile service and records live in a cloud account. Many farms work with weak or no coverage, and "
        "farmers often prefer to keep their records on their own device. This thesis asks whether the main functions such "
        "apps provide (image-based plant health assessment, field mapping and measurement, crop planning, augmented "
        "reality (AR) visualisation and farm record keeping) can run entirely on a mid-range Android phone with no network "
        "access at all, and what accuracy and speed such a design reaches.",
        "To answer this, I designed and built AARIS (Agricultural Augmented Reality Intelligence System), an Android "
        "application of about 30,000 lines of Java organised in 20 functional modules over a shared SQLite database of 45 "
        "tables. The app declares no internet permission. It classifies leaf photos with a MobileNetV2 model quantised to "
        "2.6 MB and run by TensorFlow Lite on the CPU, measures discoloured leaf tissue with OpenCV, computes field areas "
        "on the sphere, lays out crop rows clipped to field boundaries, draws fields, rows and drone routes over the camera "
        "image from GPS and compass readings without ARCore, places 3D models with ARCore where it is available, and keeps "
        "records under PBKDF2 password hashing and AES-256-GCM encrypted backups.",
        "The evaluation combines 104 automated unit tests, hand-checked worked examples, a held-out test of the "
        "classifier and timing measurements. The quantised model reached a top-1 accuracy of %%TOP1%% on 5,544 "
        "held-out PlantVillage images, and single-image inference took about 1.1 to 1.6 s on a 4-core emulated device, "
        "inside the 3 s target set in the requirements. The spherical area formula differed from an ellipsoidal "
        "reference by 0.14 % for a 0.69 ha test field. All measurements were made on a PC Android emulator; field trials "
        "with farmers, ARCore hardware and photos taken under field conditions remain to be done, and the thesis states "
        "which conclusions depend on them.",
        "<b>Keywords:</b> offline agriculture; on-device deep learning; augmented reality; plant disease recognition; "
        "mobile GIS; farm management information systems; TensorFlow Lite")
    d.h(1, "Acknowledgements", numbered=False, new_page=True)
    d.p("[To be written by the candidate.]")
    d.add('<div class="newpage"></div>%%TOC%%')
    d.add('<div class="newpage"></div>%%LOF%%')
    d.add('<div class="newpage"></div>%%LOT%%')
    d.h(1, "Abbreviations", numbered=False, new_page=True)
    _abbr = [
        ["AES-GCM", "Advanced Encryption Standard in Galois/Counter Mode"],
        ["APK", "Android application package"],
        ["AR", "Augmented reality"],
        ["ARCore", "Google's AR software development kit for Android"],
        ["CPU", "Central processing unit"],
        ["DLI", "Daily light integral"],
        ["DSR", "Design science research"],
        ["EXIF", "Exchangeable image file format (photo metadata)"],
        ["GDD", "Growing degree days"],
        ["GIS", "Geographic information system"],
        ["GLB / glTF", "Binary form / GL Transmission Format for 3D models"],
        ["GNSS / GPS", "Global navigation satellite system / Global Positioning System"],
        ["IPM", "Integrated pest management"],
        ["MBTiles", "SQLite container for map tiles"],
        ["PBKDF2", "Password-Based Key Derivation Function 2"],
        ["PHI / REI", "Pre-harvest interval / re-entry interval"],
        ["SRS", "Software requirements specification"],
        ["TFLite", "TensorFlow Lite"],
        ["VPD", "Vapour pressure deficit"],
    ]
    d.add('<div class="tablewrap"><table><colgroup><col style="width:22%%"><col style="width:78%%"></colgroup><thead><tr><th>Term</th><th>Meaning</th></tr></thead><tbody>%s</tbody></table></div>' % "".join("<tr><td>%s</td><td>%s</td></tr>" % (a, b) for a, b in _abbr))

    # ---------------------------------------------------------------- 1
    d.h(1, "Introduction", new_page=True)
    d.h(2, "Background")
    d.p("Digital tools have changed how farms are run. %s describe a shift towards data-driven decisions in which "
        "sensors, images and records feed models that advise the farmer. Machine learning has been applied to yield "
        "prediction, disease detection, weed detection and livestock monitoring, as the review by %s documents. "
        "Most of this work assumes that data can move freely between the farm and a server."
        % (c.t("wolfert2017"), c.t("liakos2018")),
        "That assumption does not hold everywhere. Most of the world's farms are small: %s estimate that more than 570 "
        "million farms exist and that most of them are smaller than 2 ha. Such farms are often in areas where mobile "
        "data is slow, expensive or missing, and the phone in the farmer's pocket is a mid-range Android device. A tool "
        "that only works with a connection fails exactly where it would be used: in the field, at the moment a problem "
        "is seen." % c.t("lowder2016"),
        "A second reason to keep data local is ownership. Farm records describe yields, costs, animal health and the "
        "positions of fields. When they are kept on a vendor's server, the farmer depends on that vendor to keep them and "
        "to use them fairly. Keeping the records on the device, under the farmer's own password and backup key, removes "
        "that dependency.")
    d.h(2, "Problem statement")
    d.p("Research on image-based plant disease recognition has produced models with high accuracy on curated datasets "
        "%s, and work on AR in agriculture has shown prototypes for visualising field data %s. These results have "
        "mostly been studied one at a time. A farmer needs them together: the photo of a sick leaf is useful only when "
        "it is linked to the field it came from, the crop plan for that field and the treatment that follows. I found no "
        "published system that combines recognition, mapping, measurement, planning, AR and record keeping in one "
        "application that runs fully offline on a phone and reports how well each part performs under that constraint."
        % (c.p("mohanty2016", "ferentinos2018"), c.p("hurst2021", "caria2019")))
    d.h(2, "Research questions")
    d.p("The thesis addresses four questions.")
    d.add("""<ol class="rq"><li><b>RQ1.</b> Can the functions listed in the AARIS requirements specification be built into a single
Android application that has no network permission, and which design keeps such a large application maintainable?</li>
<li><b>RQ2.</b> What classification accuracy and inference time does a compact convolutional network reach on a phone CPU
for leaf disease recognition, and how should the app present uncertain results?</li>
<li><b>RQ3.</b> How accurately can field geometry (area, perimeter, crop rows, drone routes) be computed and shown in AR
using only phone sensors, without ARCore's cloud-based geospatial services?</li>
<li><b>RQ4.</b> Can farm records be protected on a shared device (access control, audit, encrypted backup) without any server?</li></ol>""")
    d.h(2, "Contributions")
    d.p("The thesis makes five contributions. The first is the design and implementation of AARIS itself, an offline "
        "Android platform with 20 modules, released as a signed APK with its source code. The second is a "
        "location-based AR method that projects field boundaries, crop rows and flight routes onto the camera image from "
        "GNSS position, the rotation-vector sensor and the magnetic declination model, with a manual heading correction, "
        "for phones without ARCore. The third is a crop-row and plant-position generator that clips rows to an arbitrary "
        "field polygon in a local metric frame and drives the planner, the 3D layout and the AR view from the same "
        "computation. The fourth is an on-device recognition pipeline that pairs a 2.6 MB quantised classifier with a "
        "colour-based leaf analysis and an explicit uncertainty threshold. The fifth is an evaluation of these parts "
        "with unit tests, hand-checked examples, a held-out test set and timing measurements, together with an honest "
        "account of what remains untested.")
    d.h(2, "Scope and limits")
    d.p("The work is a design and engineering study. All performance figures come from a PC-hosted Android emulator and "
        "from a desktop run of the same model file; I did not run trials on farms or with farmers. ARCore functions were "
        "built against the ARCore SDK but could not be exercised because the emulator lacks ARCore support. The "
        "classifier was trained and tested on PlantVillage photos, which show single leaves on plain backgrounds, so its "
        "test accuracy is an upper bound for field use. Chapter 11 discusses what these limits mean for each research "
        "question.")
    d.h(2, "Structure of the thesis")
    d.p("Chapter 2 reviews related work. Chapter 3 summarises the requirements and the research method. Chapter 4 "
        "describes the architecture and data model. Chapters 5 to 9 cover the spatial computations, the recognition "
        "pipeline, AR and 3D, the agronomic calculators and the security design. Chapter 10 reports the evaluation, "
        "Chapter 11 discusses the results against the research questions, and Chapter 12 concludes.")

    # ---------------------------------------------------------------- 2
    d.h(1, "Literature review", new_page=True)
    d.h(2, "Digital agriculture and decision support")
    d.p("%s frame smart farming as a cycle in which data from the farm is collected, analysed and turned into "
        "decisions, and they point out that the value of the data depends on who controls it. Machine learning is now "
        "the main analysis tool in this cycle. %s group agricultural applications into crop management, livestock "
        "management, water management and soil management, and note that most studies stop at a model and do not reach a "
        "tool that farmers use." % (c.t("wolfert2017"), c.t("liakos2018")),
        "This gap between models and tools motivates the integration work in this thesis. A model that classifies a leaf "
        "is one step; a farmer also needs the result stored with the field, the date and the follow-up action.")
    d.h(2, "Image-based plant disease recognition")
    d.p("PlantVillage made large-scale work on this problem possible. %s released more than 50,000 images of healthy and "
        "diseased leaves of 14 crops, photographed one leaf at a time against a plain background. %s trained AlexNet and "
        "GoogLeNet on these images and reached 99.35 %% accuracy on a held-out split, but accuracy fell to about 31 %% on "
        "images from other sources, which showed how strongly such models depend on the photo conditions."
        % (c.t("hughes2015"), c.t("mohanty2016")),
        "%s compared several architectures on an extended set of 87,848 images and reported up to 99.53 %% accuracy. "
        "%s studied why such results do not transfer: with small and narrow datasets, models learn the background and "
        "lighting of the training photos. In a later study, %s showed that classifying individual lesions and spots, "
        "rather than whole leaves, makes better use of limited data." % (c.t("ferentinos2018"), c.t("barbedo2018"), c.t("barbedo2019")),
        "Datasets with field photos have appeared to address this. %s collected PlantDoc from images taken in the field "
        "and found that models trained on PlantVillage alone performed poorly on them. The dataset used in this thesis "
        "is the 39-class version of PlantVillage prepared by %s, which adds a background class "
        "%s." % (c.t("singh2020"), c.t("geetharamani2019"), c.p("pandian2019data")))
    d.h(2, "Deep learning on mobile devices")
    d.p("Running a network on the phone removes the need for a connection but limits model size and computation. "
        "%s introduced MobileNets with depthwise separable convolutions for this purpose, and %s improved them with "
        "inverted residual blocks and linear bottlenecks in MobileNetV2, which reaches good ImageNet accuracy %s at a "
        "fraction of the cost of larger networks." % (c.t("howard2017"), c.t("sandler2018"), c.p("deng2009")),
        "Quantisation reduces the size further. %s describe integer quantisation schemes in which weights and activations "
        "are stored as 8-bit integers. TensorFlow Lite, part of the TensorFlow ecosystem %s, supports dynamic-range "
        "quantisation, in which only the weights are stored as 8-bit values; this is the scheme used for the AARIS model."
        % (c.t("jacob2018"), c.p("abadi2016")),
        "Field use of such models has been demonstrated. %s trained a model to recognise cassava diseases and %s deployed "
        "it in a mobile app, where it ran offline and was tested on images taken in the field. Their results showed that "
        "accuracy on real leaves depends strongly on how the photo is taken, which supports showing the user the "
        "model's confidence instead of a single label." % (c.t("ramcharan2017"), c.t("ramcharan2019")))
    d.h(2, "Augmented reality in agriculture")
    d.p("%s defines AR as a system that combines real and virtual content, is interactive in real time and is "
        "registered in three dimensions. Registration is the hard part outdoors: virtual content must stay attached to "
        "real places. %s review AR in precision farming and identify field visualisation, guidance and training as the "
        "main uses, with registration accuracy and hardware cost as the main barriers. %s tested smart glasses for "
        "livestock farm tasks and found them useful for hands-free information but limited by battery life and display "
        "quality." % (c.t("azuma1997"), c.t("hurst2021"), c.t("caria2019")),
        "Two registration approaches are relevant on phones. Visual-inertial tracking, as in ARCore, gives centimetre "
        "accuracy within a few metres but needs supported hardware, and its geospatial mode needs Google's servers. "
        "Location-based AR uses GNSS and the compass; it works on any phone and offline, at the cost of metre-level "
        "accuracy. AARIS uses both, each where it fits.")
    d.h(2, "Mobile GIS and field measurement")
    d.p("Field areas on a phone are usually computed from GNSS points. On an ellipsoid the exact method is the geodesic "
        "polygon area described by %s. A simpler formula for a polygon on a sphere, given by %s, is accurate to a "
        "fraction of a percent for farm-sized fields, which is far below the error of phone GNSS positions. Offline map "
        "display relies on open formats: GeoJSON for features %s, and MBTiles or GeoPackage %s for raster tiles."
        % (c.t("karney2013"), c.t("chamberlain2007"), c.p("butler2016"), c.p("ogc_gpkg")))
    thesis_c.lit_extra(d, c)
    d.h(2, "Research gap")
    d.p("The studies above treat recognition, AR and mapping separately, and most deployed recognition apps send images "
        "to a server. None of the work I reviewed combines these functions in one offline application with shared "
        "records, nor reports their accuracy and speed on a phone-class CPU together. This thesis fills that gap with a "
        "working system and a measured evaluation, while being explicit that farm trials are the next step.")

    # ---------------------------------------------------------------- 3
    d.h(1, "Requirements and research method", new_page=True)
    d.h(2, "The requirements specification")
    d.p("The project started from a requirements specification, AARIS-SRS-001. It defines 20 modules (M01 to M20), nine "
        "functional requirement groups (FR-001 to FR-009), nine non-functional requirements (NFR-001 to NFR-009), the "
        "database tables, AI, AR and GIS requirements, and 24 acceptance criteria. Its central constraints are that "
        "the app is a single Android APK written in Java, that it works fully offline with SQLite as its database, and "
        "that AI runs on the phone's CPU.")
    d.table(["Group", "Requirement (summary)"], [
        ["FR-001", "Local user accounts, roles, secure login"],
        ["FR-002", "Camera capture and image management"],
        ["FR-003", "AR surface detection, anchors, measurement and 3D placement"],
        ["FR-004", "Local AI recognition with model management"],
        ["FR-005", "Agricultural data management for all modules"],
        ["FR-006", "Spatial measurement: distance, area, perimeter"],
        ["FR-007", "Sensor integration"],
        ["FR-008", "Local file and map management"],
        ["FR-009", "Encrypted backup and restoration"],
        ["NFR-001", "All core functions work without internet"],
        ["NFR-002", "Performance: AI inference under 3 s on qualified hardware; 30 FPS AR"],
        ["NFR-004", "Security: credential protection, encrypted backups, model checksums, audit"],
        ["NFR-007", "Usability, including multilingual labels"],
    ], "Main requirement groups of AARIS-SRS-001.", widths=["16%", "84%"])
    d.h(2, "Research method")
    d.p("The work follows design science research (DSR). %s describe DSR as building and evaluating artefacts that solve "
        "a stated problem, and %s give a process of six activities: problem identification, objectives, design and "
        "development, demonstration, evaluation and communication. In this thesis the problem and objectives are "
        "Chapter 1 and the SRS, design and development are Chapters 4 to 9, demonstration and evaluation are Chapter 10, "
        "and this document is the communication step." % (c.t("hevner2004"), c.t("peffers2007")),
        "Development was iterative. Each module was built, tested on the emulator in English and Chinese, and revised. "
        "The database schema went through six versions with automatic migrations, which is itself evidence that the "
        "design can grow without losing user data.")
    d.h(2, "Evaluation design")
    d.p("Each research question is matched to evidence that can be collected without farm trials. I used four kinds of "
        "evaluation.")
    d.table(["Kind", "What it shows", "Research question"], [
        ["Automated unit tests (104)", "Correctness of geometry, calculators, parsers, cryptography and translations", "RQ1, RQ3, RQ4"],
        ["Hand-checked worked examples", "End-to-end results on the device match independent calculation", "RQ3"],
        ["Held-out test of the classifier", "Accuracy, per-class errors and confidence behaviour of the shipped model file", "RQ2"],
        ["Timing and resource measurement", "Inference time, start-up time, memory and package size", "RQ1, RQ2"],
    ], "Evaluation methods and the questions they address.", widths=["28%", "50%", "22%"])
    d.p("The evidence has a clear boundary. None of it shows how farmers use the app, how accurate the model is on "
        "field photos, or how well AR registration holds on a real field. I state these gaps where they matter instead "
        "of estimating them.")

    # ---------------------------------------------------------------- 4
    d.h(1, "System architecture", new_page=True)
    d.h(2, "Overview")
    d.p("AARIS is a single Android application (package <span class=\"mono\">com.aaris</span>, minimum API 29) written in "
        "Java 11. The main source has 204 Java files with about 30,300 lines, and the tests add 21 files with 1,571 lines. "
        "Figure 4.1 shows the layers. The presentation layer never touches the database directly; it calls services, "
        "and services call the database and the pure computation packages.")
    d.figure(ARCH_SVG, "Layered architecture of AARIS. Arrows show allowed calls.")
    d.table(["Package", "Files", "Lines", "Responsibility"], [
        ["ui", "88", "18,436", "Screens, module definitions, calculators, 3D and AR views, translation"],
        ["service", "21", "5,123", "Business logic with permission checks, validation and audit"],
        ["data", "60", "2,426", "Room entities, DAOs, migrations, seed data"],
        ["gis", "9", "1,006", "Geodesy, local frames, rows, routes, tiles, GeoPackage, AR projection"],
        ["gltf", "2", "752", "glTF 2.0 / GLB reader"],
        ["core", "8", "630", "Result type, session, service locator, QR codes, BLE formats"],
        ["agro", "4", "573", "Agronomic calculations"],
        ["ar", "4", "448", "ARCore renderers and GPU meshes"],
        ["security", "4", "358", "Password hashing, backup encryption, Keystore, hashing"],
        ["vision", "1", "270", "OpenCV leaf analysis"],
        ["scene", "3", "246", "Scene objects, ray picking, wireframes"],
    ], "Source packages (main source set).", widths=["14%", "9%", "10%", "67%"])
    d.h(2, "Services and the Result type")
    d.p("Every service method follows one contract. It checks that the logged-in user's role grants the needed "
        "permission, validates its input, performs the work in a database transaction where needed, writes an audit "
        "record and returns a <span class=\"mono\">Result&lt;T&gt;</span> holding either a value or a plain-language error. "
        "Screens run service calls on a background executor and show the error text when a call fails. This contract made "
        "it possible to add twelve operational modules (M04 to M18) in one schema version without changing the screens' "
        "error handling.")
    d.h(2, "Data model and schema evolution")
    d.p("The database has 45 tables in schema version 6. Table 4.2 shows how the schema grew. Versions 2 to 6 only added "
        "tables, so Room's automatic migrations carry existing installations and restored backups forward without data "
        "loss; the exported JSON schema of every version is kept in the source tree as the reference.")
    d.table(["Version", "Tables", "Added"], [
        ["1", "22", "Users, roles, farms, fields and boundaries, crops, diseases, observations, livestock, soil, irrigation, AI models, audit"],
        ["2", "34", "Twelve tables for M04-M18 (greenhouse designs, vertical units, flocks, ponds, trees, machines, drone missions and others)"],
        ["3", "40", "Farm tasks, spray records, prices, climate readings, community notes, media"],
        ["4", "41", "Sensor devices"],
        ["5", "42", "Map layers"],
        ["6", "45", "AR projects, AR anchors, 3D models"],
    ], "Growth of the database schema.", widths=["11%", "11%", "78%"])
    d.h(2, "Module screens from one definition")
    d.p("The SRS describes 20 module screens with the same structure. Instead of 20 hand-built screens, one activity "
        "builds each module from a declarative definition that lists its tabs, panel rows, buttons and bottom-bar actions. "
        "An action string such as <span class=\"mono\">GLB:tractor.glb</span> or <span class=\"mono\">CALC:pump</span> names "
        "the screen it opens. The 18 calculators are defined the same way, as a list of inputs and a function that "
        "returns result rows. This keeps the module layer small and testable: the calculator functions are pure and "
        "covered by unit tests.")
    d.h(2, "Interface language")
    d.p("The interface supports English and Simplified Chinese. Translation happens at display time: every label, "
        "message and format string is looked up in a dictionary of 2,566 entries. Text built from pieces uses translated "
        "format strings, so word order can differ between languages. A build-time script extracts the strings from the "
        "source, and a unit test fails the build if any string lacks a Chinese entry or if a format string's placeholders "
        "differ between the two languages.")

    thesis_c.arch_extra(d, c)

    # ---------------------------------------------------------------- 5
    d.h(1, "Spatial computation", new_page=True)
    d.p("This chapter describes how AARIS turns GNSS coordinates into areas, rows, routes, map tiles and AR drawings. "
        "All the code is in the <span class=\"mono\">gis</span> package, has no Android dependencies and is unit-tested.")
    d.h(2, "Distance and area")
    d.p("Distances between two points use the haversine formula on a sphere of radius R = 6,378,137 m, the WGS84 "
        "equatorial radius:")
    d.eqn("d = 2R &middot; atan2(&radic;a, &radic;(1 &minus; a)), &nbsp; a = sin<sup>2</sup>(&Delta;&phi;/2) + cos &phi;<sub>1</sub> cos &phi;<sub>2</sub> sin<sup>2</sup>(&Delta;&lambda;/2)")
    d.p("The area of a field with vertices (&phi;<sub>i</sub>, &lambda;<sub>i</sub>) uses the spherical polygon formula "
        "of %s:" % c.t("chamberlain2007"))
    d.eqn("A = (R<sup>2</sup>/2) &middot; | &Sigma;<sub>i</sub> (&lambda;<sub>i+1</sub> &minus; &lambda;<sub>i</sub>) (2 + sin &phi;<sub>i</sub> + sin &phi;<sub>i+1</sub>) |")
    d.p("Longitude differences are normalised to (&minus;180&deg;, 180&deg;] so fields that cross the antimeridian are "
        "handled. Chapter 10 compares this formula with the ellipsoidal geodesic area of %s. For each point the app also "
        "keeps the GNSS accuracy reported by Android and stores the worst value with the field, so the user can judge the "
        "area's reliability." % c.t("karney2013"))
    d.h(2, "Local metric frame")
    d.p("Rows, routes and AR need metres, not degrees. For a field, AARIS defines a local east-north frame centred on the "
        "mean of the vertices and converts each point with an equirectangular approximation:")
    d.eqn("x = R &middot; (&lambda; &minus; &lambda;<sub>0</sub>) &middot; cos &phi;<sub>0</sub>, &nbsp;&nbsp; y = R &middot; (&phi; &minus; &phi;<sub>0</sub>)")
    d.p("Over a few hundred metres the distortion of this frame is far smaller than GNSS error, and it allows plain "
        "Euclidean geometry for the steps that follow.")
    d.h(2, "Crop rows clipped to the field")
    d.p("Given a polygon in the local frame, a row spacing s and a direction angle &theta;, the row generator rotates the "
        "polygon so that rows are horizontal (u along the row, v across it), then places scan lines at "
        "v = v<sub>min</sub> + s/2 + k&middot;s. For each scan line it intersects every polygon edge using a half-open "
        "rule, so a vertex shared by two edges is counted once, sorts the crossings and keeps alternate pairs as row "
        "pieces inside the polygon. Concave fields therefore produce several pieces on one row, each tagged with the "
        "row index. By default &theta; is the direction of the longest edge, which matches how most fields are planted.",
        "Plant positions are placed along each piece at the plant spacing, starting half a spacing from the end, so the "
        "count of plants that fit is &Sigma; floor(L<sub>j</sub> / p) over the pieces of length L<sub>j</sub>. The same "
        "computation drives the planner's row count, the 3D planting layout and the crop rows in AR, so the three views "
        "always agree. During this work I found that the planner had first estimated rows from the square root of the "
        "area (69 rows for the test field) while the 3D layout counted 55; both now count distinct row indices from the "
        "clipped rows.")
    d.p("The planner also reports a density-based plant count, D &middot; A, where D = 10<sup>4</sup> / (r &middot; p) plants "
        "per hectare for row spacing r and plant spacing p in metres. This differs slightly from the count of plants that "
        "fit, because edge effects are ignored. AARIS shows both so the user sees the difference.")
    d.h(2, "Drone flight routes")
    d.p("A drone mission covers a field with parallel lanes one swath apart. The route generator reuses the row "
        "generator with the swath width as spacing, then joins the lane pieces in a back-and-forth (serpentine) order, "
        "reversing every second lane. The route length is the sum of segment lengths, and the flight time adds a fixed "
        "6 s per turn to the straight-line time at the planned speed. The route is drawn on the map, in 3D at flight "
        "altitude and in AR. It is a planning aid only: the app has no link to a flight controller and no data on "
        "obstacles or restricted airspace.")
    d.h(2, "Offline map tiles")
    d.p("Base maps come from MBTiles or GeoPackage files. Both are SQLite databases of image tiles in a pyramid of zoom "
        "levels. AARIS copies an imported file into private storage, runs SQLite's <span class=\"mono\">quick_check</span>, "
        "reads the tile matrix, and refuses vector tiles and projections other than EPSG:3857 and EPSG:4326 with a reason. "
        "For EPSG:3857 the standard Web Mercator tile scheme converts a coordinate to tile indices; the TMS row order "
        "used by MBTiles is flipped. For each screen the renderer chooses the zoom level whose resolution is closest to "
        "the screen's, falls back to coarser tiles while finer ones are missing, and caches decoded tiles. GeoPackage "
        "polygon layers can also be imported as fields by decoding the GeoPackage geometry blob (header, envelope and "
        "WKB body).")
    d.h(2, "Location-based AR without ARCore")
    d.p("Farm in AR draws field edges, rows, routes and observation pins over the camera image on any phone. Each point "
        "is first expressed in east-north-up metres relative to the user. The phone's orientation comes from Android's "
        "rotation-vector sensor as a rotation matrix R<sub>wd</sub> from device to world axes; when that sensor is missing "
        "or returns no data, R is built from the accelerometer and magnetometer. Because the compass gives magnetic "
        "north, the heading is corrected by the magnetic declination at the user's position from Android's geomagnetic "
        "model, plus a correction &delta; the user can set by dragging sideways. With heading offset &psi; = declination "
        "+ &delta;, a world point P is rotated about the vertical axis and transformed into device coordinates:")
    d.eqn("P<sub>d</sub> = R<sub>wd</sub><sup>T</sup> &middot; R<sub>z</sub>(&psi;) &middot; P")
    d.p("The back camera looks along the device's negative z axis, so a point is visible when "
        "z<sub>d</sub> &lt; &minus;0.3 m. Its screen position follows the pinhole model with focal length f in pixels, "
        "computed from the camera's focal length and sensor size as Android reports them, and screen centre (c<sub>x</sub>, c<sub>y</sub>):")
    d.eqn("u = c<sub>x</sub> + f &middot; x<sub>d</sub> / (&minus;z<sub>d</sub>), &nbsp;&nbsp; v = c<sub>y</sub> &minus; f &middot; y<sub>d</sub> / (&minus;z<sub>d</sub>)")
    d.p("Line segments that cross the near plane are clipped before projection, so a field edge that passes behind the "
        "user is still drawn correctly in front. The accuracy of this method is set by its inputs: phone GNSS is "
        "typically accurate to a few metres, and compass heading to a few degrees, which at 50 m moves a drawing by "
        "2 to 4 m. To reduce the position error when GNSS is poor, the user can fix the position to a known field corner "
        "or the field centre.")
