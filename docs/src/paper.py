"""AARIS journal manuscript (PDF, two columns). Needs data/eval_tflite.json. Run: python paper.py"""
from common import Doc, build, BASE_CSS, bar_chart
from refs import Cite
import thesis_b
from thesis_a import ARCH_SVG

CSS = BASE_CSS + """
@page{size:A4;margin:18mm 16mm 18mm 16mm;
  @bottom-center{content:counter(page);font-family:'Times New Roman',serif;font-size:9pt;}
  @top-center{content:"Manuscript - AARIS: offline AR, on-device deep learning and GIS for farm decision support";font-family:'Times New Roman',serif;font-size:8pt;color:#555;}}
@page:first{@top-center{content:none;}}
body{font-family:'Times New Roman',Times,'Microsoft YaHei',serif;font-size:10pt;line-height:1.38;color:#111;text-align:justify;hyphens:auto;}
.head{text-align:left;margin-bottom:10px;}
.head .kind{font-size:9pt;text-transform:uppercase;letter-spacing:1px;color:#2e5d32;}
.head .ti{font-size:17pt;font-weight:bold;line-height:1.25;margin:6px 0 8px;}
.head .au{font-size:10.5pt;}
.head .af{font-size:8.5pt;color:#333;margin-top:3px;}
.abs{border-top:1px solid #333;border-bottom:1px solid #333;padding:8px 0;margin:10px 0 12px;display:flex;gap:16px;}
.abs .hl{width:34%;font-size:8.8pt;}
.abs .hl ul{margin:2px 0 0 0;padding-left:14px;}
.abs .ab{width:66%;font-size:9.3pt;}
.abs b.lbl{display:block;font-size:9pt;text-transform:uppercase;letter-spacing:0.5px;margin-bottom:3px;}
.cols{column-count:2;column-gap:7mm;}
h1{font-size:11pt;margin:12px 0 5px;break-after:avoid;}
h2{font-size:10pt;font-style:italic;font-weight:normal;margin:9px 0 4px;break-after:avoid;}
h1 .num,h2 .num{margin-right:5px;}
p{margin:0 0 6px;text-indent:0;}
.wide{column-span:all;}
figure,.tablewrap{break-inside:avoid;}
table{font-size:8pt;font-family:Arial,sans-serif;}
figcaption,.tcap{font-size:8.3pt;}
.eqb{font-size:10pt;}
.ref{font-size:8.2pt;line-height:1.3;margin:0 0 3px;padding-left:20px;text-indent:-20px;text-align:left;}
.ref .rn{display:inline-block;width:20px;text-indent:0;}
.decl{font-size:8.8pt;}
"""


def nice(k):
    return k.replace("___", ": ").replace("_", " ").replace(",", ", ").replace("  ", " ")


def body(pages):
    ev = thesis_b.load_eval()
    c = Cite("num")
    d = Doc(numbered=True, fig_word="Fig.", tab_word="Table", per_chapter=False)
    d.chapter_prefix = ""
    top1, top3, f1 = 100 * ev["top1"], 100 * ev["top3"], ev["macro_f1"]
    d.add("""<div class="head"><div class="kind">Original research article &middot; manuscript prepared for submission</div>
<div class="ti">AARIS: an offline Android platform combining augmented reality, on-device deep learning and GIS for farm decision support</div>
<div class="au">[Author 1]<sup>a,*</sup>, [Author 2]<sup>b</sup></div>
<div class="af"><sup>a</sup> [Department, Institution, City, Country] &nbsp; <sup>b</sup> [Department, Institution, City, Country]<br>* Corresponding author: [e-mail address]</div></div>""")
    d.add("""<div class="abs"><div class="hl"><b class="lbl">Highlights</b><ul>
<li>One Android app runs recognition, mapping, planning, AR and records with no network permission.</li>
<li>A 2.6 MB quantised MobileNetV2 reached %.1f %% top-1 accuracy on 5,544 held-out PlantVillage images.</li>
<li>Inference took 1.1-1.6 s per image on an emulated 4-core device, inside the 3 s target.</li>
<li>GPS-and-compass AR draws fields, crop rows and drone routes without ARCore.</li>
<li>Field area differed by 0.14 %% from a WGS84 geodesic reference.</li></ul></div>
<div class="ab"><b class="lbl">Abstract</b>
Farm decision-support apps usually depend on a data connection, which is often missing where farm work happens. We designed
and built AARIS, an Android application that runs every function on the phone and declares no internet permission. It
combines leaf disease recognition with a compact convolutional network, colour-based measurement of discoloured leaf tissue,
field mapping on offline raster maps, crop row layout clipped to field boundaries, location-based augmented reality (AR) that
needs only GPS and the compass, ARCore placement of 3D models where supported, 18 agronomic calculators and encrypted
record keeping across 20 modules. We evaluated the system with 104 unit tests, worked examples checked against independent
calculation, a held-out test of the shipped model and timing measurements on an Android 14 emulator. The dynamic-range
quantised MobileNetV2 (2.6 MB) reached a top-1 accuracy of %.2f %%, a top-3 accuracy of %.2f %% and a macro F1 of %.3f on
5,544 held-out PlantVillage images, and the model's confidence separated reliable from unreliable answers. Inference took
1.1 to 1.6 s per image. The spherical area computation was within 0.14 %% of an ellipsoidal reference for a 0.69 ha field.
The results show that the main functions of a farm decision-support tool can run fully offline on phone-class hardware.
Accuracy on field photos, AR registration on farms and usability with farmers have not yet been measured and are the
next steps.<br><br><b>Keywords:</b> offline agriculture; edge AI; plant disease recognition; augmented reality; mobile GIS;
farm management information system</div></div>""" % (top1, top1, top3, f1))
    d.add('<div class="cols">')

    d.h(1, "Introduction")
    d.p("Data-driven farming relies on moving data between the field and computing services %s. Machine learning now "
        "supports many farm tasks %s, and image-based plant disease recognition has reached high accuracy on curated "
        "datasets %s. Yet the users who would gain most often farm where connectivity is weak, and most of the world's "
        "farms are small %s. A tool that needs a server fails at the moment a problem is seen in the field."
        % (c.p("wolfert2017"), c.p("liakos2018", "kamilaris2018"), c.p("mohanty2016", "ferentinos2018"), c.p("lowder2016")),
        "Keeping data on the device also keeps farmers in control of their records. On-device inference is now feasible: "
        "compact networks such as MobileNetV2 %s and 8-bit quantisation %s make classification on phone CPUs fast enough, "
        "and %s showed an offline cassava disease app working in the field. AR has been proposed for field visualisation and "
        "training %s, but outdoor registration remains difficult."
        % (c.p("sandler2018"), c.p("jacob2018"), c.t("ramcharan2019"), c.p("hurst2021", "caria2019")),
        "These capabilities are usually studied one at a time. This paper presents AARIS, a single Android application in "
        "which recognition, mapping, measurement, crop planning, AR and record keeping share one local database and run with "
        "no network access. We describe its design and report a measured evaluation. The contributions are (i) the system "
        "and its architecture, (ii) a location-based AR method for field geometry that works without ARCore, (iii) a row "
        "generator shared by planning, 3D and AR views, and (iv) an evaluation of the on-device model, the geometry and "
        "the timing, with an explicit list of what remains untested.")

    d.h(1, "Related work")
    d.p("%s trained deep networks on PlantVillage %s and reported 99.35 %% accuracy on a held-out split, but about 31 %% on "
        "images from other sources. %s and %s explained this gap by dataset size and variety, and %s found that models "
        "trained on PlantVillage generalised poorly to their field dataset, PlantDoc. These findings motivate two features of "
        "AARIS: explicit confidence reporting and a retraining path for local data."
        % (c.t("mohanty2016"), c.p("hughes2015"), c.t("barbedo2018"), c.t("barbedo2019"), c.t("singh2020")),
        "For AR, %s define the registration problem, and %s review its use in precision farming. Visual-inertial "
        "frameworks give centimetre accuracy at short range on supported phones, while location-based AR trades accuracy for "
        "coverage. For geometry, geodesic polygon areas on the ellipsoid %s and the simpler spherical formula %s are standard; "
        "offline maps use GeoJSON %s and tile containers such as GeoPackage %s."
        % (c.t("azuma1997"), c.t("hurst2021"), c.p("karney2013"), c.p("chamberlain2007"), c.p("butler2016"), c.p("ogc_gpkg")),
        "Farm management information systems combine records with sensor and image data, but most keep the master copy on "
        "a server %s. Table %s compares the usual connected design with the offline design taken here, function by "
        "function. We compare approaches rather than named products, because the internals of commercial apps are not "
        "documented well enough to compare fairly." % (c.p("wolfert2017"), d.next_tab()))
    d.add('<div class="wide">')
    d.table(["Function", "Typical connected approach", "Offline approach in AARIS", "Trade-off of the offline approach"], [
        ["Problem identification", "Photo uploaded to a server model", "Quantised CNN on the phone CPU, confidence threshold", "Smaller model; update by importing a file"],
        ["Base maps", "Streamed web tiles", "Imported MBTiles / GeoPackage", "Maps must be prepared in advance"],
        ["Field AR", "Cloud visual positioning", "GNSS + compass + declination, manual correction", "Metre-level, not centimetre-level"],
        ["Records", "Cloud database, multi-user", "SQLite on the device, encrypted backups", "No live sharing between phones"],
        ["Accounts and audit", "Server identity provider", "Local PBKDF2 accounts, roles, audit table", "Trust rests on the device"],
        ["Advice", "Online search or chat", "Local knowledge base, keyword assistant with sources", "Narrower answers"],
    ], "Connected and offline designs for the main functions.", widths=["17%", "24%", "32%", "27%"])
    d.add('</div>')

    d.h(1, "System design")
    d.h(2, "Functional scope")
    d.p("The requirements specification groups the farm functions into 20 modules (Table %s). Each module screen offers "
        "the records, guides and calculators of its domain, and all of them share the farm, field and observation "
        "records, so that, for example, a disease seen in the camera becomes an observation on the map and a row in the "
        "spray planner. Fig. %s shows the path from a mapped field to its AR view." % (d.next_tab(), d.next_fig()))
    d.add('<div class="wide">')
    d.table(["Module", "Main functions", "Module", "Main functions"], [
        ["M01 Crops", "Recognition, crop library, requirements", "M11 Aquaculture", "Ponds, biomass, water quality, 3D pond"],
        ["M02 Disease and pest", "Recognition, library, sprays with PHI/REI", "M12 Forestry", "Tree inventory, biomass and carbon"],
        ["M03 Layout", "Plans, rows clipped to fields, 3D and AR", "M13 Machinery", "Service schedule, logs, 3D tractor"],
        ["M04 Greenhouse", "Designs, 3D frame, climate, cost", "M14 Drone", "Missions, serpentine routes, photo import"],
        ["M05 Vertical farming", "Racks and towers, DLI, nutrients", "M15 Insects", "Pests, pollinators, beekeeping, 3D hive"],
        ["M06 Livestock", "Register, pedigree, health, QR and NFC", "M16 Weeds", "Weed library, herbicides, tank mix"],
        ["M07 Poultry", "Flocks, eggs, mortality, housing", "M17 Treatment", "IPM workflow, disease risk forecast"],
        ["M08 Soil", "Samples by source, interpretation", "M18 Education", "Quizzes, training records, media"],
        ["M09 Irrigation", "Pump, tank, timing, BLE sensors", "M19 3D and simulation", "GDD growth, cost and profit"],
        ["M10 Harvest", "Records, fruit-count yield, prices", "M20 Knowledge", "Knowledge base, assistant, packages"],
    ], "The 20 modules.", widths=["15%", "35%", "15%", "35%"])
    d.shots([("home", "Dashboard"), ("field_editor", "Field from corners"), ("cropplan", "Crop plan"), ("layout3d", "3D layout"),
             ("geoar", "Location-based AR"), ("identify", "Recognition")],
            "Screens from the walkthrough on the emulator with example data: the dashboard, a field typed from four corners "
            "(6,943.0 m<sup>2</sup>), a tomato plan of 55 rows, its 3D layout, the same field in location-based AR, and a "
            "recognition result marked uncertain.", width=92)
    d.add('</div>')
    d.h(2, "Architecture")
    d.p("AARIS is written in Java for Android 10 and later (204 source files, about 30,300 lines). Screens call services; "
        "every service call checks the user's role, validates input, writes an audit record and returns a result object. "
        "Geometry, agronomy, 3D parsing and image analysis are pure Java packages with unit tests. The database has 45 "
        "tables in schema version 6, reached through additive migrations. The 20 module screens and 18 calculators are "
        "generated from declarative definitions, and the interface is available in English and Simplified Chinese from a "
        "checked dictionary of 2,566 strings.")
    d.add('<div class="wide">')
    d.figure(ARCH_SVG.replace('width="640"', 'width="560"').replace('height="360"', 'height="315"'), "Layered architecture of AARIS.")
    d.add('</div>')
    d.h(2, "Recognition")
    d.p("The bundled classifier is MobileNetV2 (1.0, 224 px) with frozen ImageNet weights %s and a new dropout and "
        "39-way softmax head, trained on the PlantVillage version of %s (55,447 images; 38 leaf classes of 14 crops and a "
        "background class) with a per-class 80/10/10 split. It was exported to TensorFlow Lite %s with dynamic-range "
        "quantisation. In the app, each model is registered with its SHA-256 digest, verified before every load and run on "
        "the CPU. The top three classes are shown; below a confidence threshold (default 0.6) the answer is labelled "
        "uncertain. An OpenCV analysis %s on the same photo reports sharpness (Laplacian variance), brightness, the leaf "
        "outline from HSV green segmentation and the share of discoloured tissue, which pre-fills the severity of the "
        "saved observation." % (c.p("deng2009"), c.t("pandian2019data"), c.p("abadi2016"), c.p("bradski2000")))
    d.h(2, "Field geometry, rows and routes")
    d.p("Field areas use the spherical polygon formula with R = 6,378,137 m:")
    d.eqn("A = (R<sup>2</sup>/2) | &Sigma;<sub>i</sub> (&lambda;<sub>i+1</sub> &minus; &lambda;<sub>i</sub>)(2 + sin &phi;<sub>i</sub> + sin &phi;<sub>i+1</sub>) |")
    d.p("For rows, the boundary is converted to a local east-north frame, rotated so rows run along the longest edge, and "
        "cut by scan lines spaced at the row spacing, starting half a spacing from the edge. Edge crossings are found with a "
        "half-open rule and paired, which handles concave fields. Plants are placed along each piece. The same rows feed the "
        "planner's counts, the 3D layout and the AR view. Drone routes reuse the generator with the swath width and join the "
        "lanes in serpentine order.")
    d.h(2, "Location-based AR")
    d.p("Points in east-north-up metres around the user are transformed with the rotation-vector sensor's matrix R and a "
        "heading offset &psi; (magnetic declination plus a user drag correction), then projected with a pinhole model:")
    d.eqn("P<sub>d</sub> = R<sup>T</sup> R<sub>z</sub>(&psi;) P, &nbsp; u = c<sub>x</sub> + f x<sub>d</sub>/(&minus;z<sub>d</sub>), &nbsp; v = c<sub>y</sub> &minus; f y<sub>d</sub>/(&minus;z<sub>d</sub>)")
    d.p("Segments crossing the near plane (0.3 m) are clipped. The user can fix the position to a field corner or centre "
        "when GNSS is poor. ARCore is used separately for surface-based measurement and model placement; its cloud-based "
        "geospatial mode is not used, to keep the app offline.")
    d.h(2, "Device and data integration")
    d.p("Hardware support was limited to devices that work without vendor software or a network. Bluetooth LE "
        "thermometers are read from their advertisements without pairing, in the open BTHome v2 format (service data "
        "UUID 0xFCD2, typed little-endian objects) and the pvvx and ATC1441 formats (UUID 0x181A); readings outside "
        "physical limits are dropped. A WorkManager job can log them every 15 min in the background. Printed QR labels "
        "(payload AARIS:KIND:ID, error correction M) and NFC ear tags identify animals, trees and machines. Drone photos are "
        "imported with their EXIF position, and fields move in and out as GeoJSON.")
    d.h(2, "Security")
    d.p("Passwords use PBKDF2-HMAC-SHA256 with 120,000 iterations %s and a lockout after five failures. Four roles map to "
        "seven permissions. Backups are ZIP archives with a SHA-256 manifest, encrypted in 1 MiB AES-256-GCM chunks %s with "
        "a passphrase-derived key and a final-chunk flag, and restored only after full verification in a staging area."
        % (c.p("turan2010"), c.p("dworkin2007")))

    d.h(1, "Evaluation methods")
    d.p("We used four kinds of evidence. (1) 104 JVM unit tests in 21 classes covering geometry, calculators, file "
        "parsers, cryptography and translation completeness. (2) Worked examples entered in the running app and compared "
        "with independent values, including a geodesic reference from GeographicLib (WGS84) %s. (3) The shipped TFLite "
        "file run on the 5,544 held-out test images with TensorFlow Lite 2.11 on the host CPU (4 threads). (4) Timing on an "
        "Android 14 x86_64 emulator with 4 cores and 6 GB RAM, hosted on an Intel Core i5-10210U, using the app's built-in "
        "benchmark, single-photo timings and cold starts measured with the activity manager." % c.p("karney2013"),
        "In addition, we walked through the main tasks in the running app in both interface languages with a new account "
        "and example data, and scored each of the 24 acceptance criteria of the specification as met, built but not "
        "verifiable without hardware, or not yet verified.")

    d.h(1, "Results")
    d.h(2, "Correctness")
    d.p("All 104 unit tests passed and Android lint reported no errors. Table %s compares app outputs with independent "
        "values. The area was 0.14 %% above the ellipsoidal reference. Repeating the comparison for 1 km squares gave "
        "+0.67 %% at the equator and &minus;0.34 %% at 60&deg;N; for farm fields this is small next to the effect of GNSS "
        "error, which for a 3 m error along one side of a 1 ha square changes the area by about 3 %%." % d.next_tab())
    d.table(["Quantity", "App", "Reference"], [
        ["Field area (4 corners, 38.9&deg;N)", "6,943.0 m&sup2;", "6,933.06 m&sup2;"],
        ["Field perimeter", "341.5 m", "341.39 m"],
        ["Tomato density, 1.2 &times; 0.45 m", "18,519 /ha", "18,518.5 /ha"],
        ["Rows across 66.32 m at 1.2 m", "55", "55"],
        ["Pump flow, 1 ha, 25 mm, 8 h", "31.25 m&sup3;/h", "31.25 m&sup3;/h"],
        ["Friction loss (Hazen-Williams + 10 %)", "17.1 m", "17.14 m"],
        ["Shaft power, 42.4 m, &eta; = 0.6", "6.02 kW", "6.02 kW"],
    ], "App outputs compared with independent calculation.", widths=["50%", "24%", "26%"])
    d.h(2, "Classifier")
    pc = ev["per_class"]
    worst = sorted(pc.items(), key=lambda kv: kv[1]["recall"])[:3]
    d.p("On the held-out set the quantised model reached %.2f %% top-1 and %.2f %% top-3 accuracy, with a macro F1 of "
        "%.3f. The floating-point model had reached 96.45 %% on the same split. The lowest recalls were for %s. Table %s shows "
        "accuracy by the model's confidence and Table %s the most frequent confusions."
        % (top1, top3, f1, ", ".join("%s (%.1f %%)" % (nice(k), 100 * v["recall"]) for k, v in worst),
           d.next_tab(), d.next_tab(2)))
    rows = [["%.0f-%.0f %%" % (100 * b["from"], 100 * b["to"]), "{:,}".format(b["n"]),
             ("%.1f %%" % (100 * b["accuracy"])) if b["accuracy"] is not None else "-"] for b in ev["confidence_bins"]]
    d.table(["Confidence", "Images", "Accuracy"], rows, "Test accuracy by top-class confidence.", widths=["40%", "25%", "35%"])
    d.table(["True class", "Predicted as", "Images"],
            [[nice(k.split(" -> ")[0]), nice(k.split(" -> ")[1]), str(n)] for k, n in ev["top_confusions"][:6]],
            "The six most frequent confusions.", widths=["42%", "42%", "16%"])
    data = sorted(((k, v["recall"]) for k, v in pc.items()), key=lambda kv: kv[1])[:12]
    d.figure(bar_chart(data, width=330, label_w=190, low=0.9, bar_h=9, gap=2, axis_ticks=(0, 0.5, 1.0), fmt="{:.0%}"),
             "Recall of the twelve weakest classes (red: below 90 %).")
    d.h(2, "Timing and resources")
    lat = ev["latency_ms_pc_4threads"]
    d.table(["Measurement", "Result"], [
        ["In-app benchmark (2 threads, 10 runs)", "1,135 ms mean; 1,371 ms worst"],
        ["Single photos in the app", "1,497-1,620 ms"],
        ["Host CPU, 4 threads", "%.0f ms mean; %.0f ms p95" % (lat["mean"], lat["p95"])],
        ["Cold start (5 runs)", "1,959 ms mean"],
        ["Memory after login (PSS)", "67.5 MB"],
        ["Release APK / model", "34.1 MB / %.1f MB" % (ev["model_bytes"] / 1e6)],
    ], "Timing and resource use.", widths=["58%", "42%"])
    d.p("All inference times were within the 3 s target of the requirements. AR frame rate and ARCore placement accuracy "
        "could not be measured because the emulator has no ARCore support.")
    d.h(2, "Functional verification")
    d.p("Of the 24 acceptance criteria, 19 were met and verified on the emulator. Five were met only in part: ARCore "
        "functions and AR annotations on detected surfaces need an ARCore phone, restore was tested on one device only, "
        "security was checked by unit tests without an external review, and the AR frame-rate target was not measured. "
        "The walkthrough found two defects, which were fixed before the measurements above. The crop planner estimated "
        "rows from the square root of the field area (69 rows for the test field) while the 3D layout counted clipped "
        "rows (55); both now count distinct clipped rows. On the recognition screen a long result could slide under the "
        "status banner; the panel now has a fixed margin and scrolls.")

    d.h(1, "Discussion")
    d.p("The results support the central claim: recognition, geometry, planning, AR drawing and secure record keeping "
        "can all run on phone-class hardware with no network. The geometry and calculators matched independent values, and "
        "quantisation cost almost no accuracy. The confidence analysis shows why the app reports uncertainty instead of a "
        "single label: answers given with high confidence were almost always right, while low-confidence answers were "
        "frequently wrong.",
        "The main limitation is domain shift. PlantVillage photos show one leaf on a plain background, and earlier work "
        "%s found large accuracy drops on field photos. In our own check, a leaf photo from another source was reported as "
        "uncertain (48 %% for the top class). Location-based AR inherits GNSS and compass errors of several metres and degrees, "
        "which suits field-scale orientation but not plant-level guidance. All timings come from an emulator, and no user "
        "study has been carried out. Planned work therefore includes field photo collection with ground truth, RTK-surveyed "
        "checks of AR registration, tests on ARCore phones, an ellipsoidal area formula and a usability study with farmers."
        % c.p("mohanty2016", "singh2020"),
        "Two design decisions carry most of the offline claim. The first is to leave out the INTERNET permission rather "
        "than to promise not to use it: Android then blocks every socket, which a user or auditor can confirm from the "
        "permission list. The second is to make every external input a file (models, maps, 3D assets, learning packages, "
        "drone photos) that is validated before use. The cost is that updates travel by hand. For a farm with occasional "
        "access to a town, this is workable; for a large operation with many staff, peer-to-peer synchronisation between "
        "phones would be needed.",
        "Sharing one row generator between the planner, the 3D view and the AR view proved valuable beyond saving code: "
        "the walkthrough exposed the row-count mismatch only because two views of the same plan disagreed. We expect the "
        "same benefit for other derived quantities, and we suggest that systems that show the same plan in several forms "
        "compute it once.")

    d.h(1, "Conclusions")
    d.p("AARIS shows that a farm decision-support app can do its main work entirely on the phone. Because Android enforces "
        "the absence of network access, users can verify the offline property themselves, and their records stay under their "
        "control. The measured accuracy and speed of the on-device parts meet the stated targets on PlantVillage data and an "
        "emulated device. What remains open is how the system performs in the hands of farmers, on real fields and with real "
        "photos, which is the subject of the next study.")

    d.h(1, "Declarations", numbered=False)
    d.add("""<div class="decl"><p><b>CRediT authorship contribution statement.</b> [To be completed by the authors.]</p>
<p><b>Declaration of competing interest.</b> [To be completed by the authors.]</p>
<p><b>Declaration of generative AI use.</b> [The authors must state here, as the target journal requires, whether and how
AI tools were used in developing the software and preparing this manuscript.]</p>
<p><b>Data availability.</b> The PlantVillage data used are openly available (CC0) at doi:10.17632/tywbtsjrjv.1. The
application source code, training and evaluation scripts are [to be stated by the authors].</p>
<p><b>Funding.</b> [To be completed by the authors.]</p></div>""")
    d.h(1, "References", numbered=False)
    d.add(c.list_html())
    d.add("</div>")
    return "".join(d.parts)


if __name__ == "__main__":
    build("AARIS_Journal_Article", "AARIS: an offline Android platform combining augmented reality, on-device deep learning and GIS for farm decision support", CSS, body)
