"""Additional thesis sections: literature on FMIS, data model, module coverage, device integration,
system demonstration and the inventory appendices."""

ER_SVG = """<svg width="640" height="330" viewBox="0 0 640 330" xmlns="http://www.w3.org/2000/svg" font-family="Calibri,Arial" font-size="10.5">
<g fill="#f5f9f5" stroke="#2e7d32">
<rect x="10" y="10" width="110" height="30" rx="4"/><rect x="150" y="10" width="110" height="30" rx="4"/><rect x="290" y="10" width="110" height="30" rx="4"/>
<rect x="430" y="10" width="200" height="30" rx="4"/>
<rect x="10" y="100" width="110" height="30" rx="4"/><rect x="150" y="100" width="110" height="30" rx="4"/><rect x="290" y="100" width="130" height="30" rx="4"/>
<rect x="150" y="180" width="110" height="30" rx="4"/><rect x="290" y="180" width="130" height="30" rx="4"/><rect x="460" y="180" width="130" height="30" rx="4"/>
<rect x="10" y="180" width="110" height="30" rx="4"/>
<rect x="150" y="270" width="110" height="30" rx="4"/><rect x="290" y="270" width="130" height="30" rx="4"/><rect x="460" y="270" width="130" height="30" rx="4"/>
<rect x="460" y="100" width="130" height="30" rx="4"/></g>
<g text-anchor="middle">
<text x="65" y="29">users</text><text x="205" y="29">user_roles</text><text x="345" y="29">roles</text><text x="530" y="29">role_permissions / permissions</text>
<text x="65" y="119">farms</text><text x="205" y="119">fields</text><text x="355" y="119">field_boundaries</text>
<text x="205" y="199">crop_plans</text><text x="355" y="199">crop_species</text><text x="525" y="199">diseases</text>
<text x="65" y="199">audit_logs</text>
<text x="205" y="289">plant_observations</text><text x="355" y="289">ai_predictions</text><text x="525" y="289">ai_models</text>
<text x="525" y="119">drone_missions</text></g>
<g stroke="#555" fill="none">
<line x1="120" y1="25" x2="150" y2="25"/><line x1="260" y1="25" x2="290" y2="25"/><line x1="400" y1="25" x2="430" y2="25"/>
<line x1="120" y1="115" x2="150" y2="115"/><line x1="260" y1="115" x2="290" y2="115"/>
<line x1="205" y1="130" x2="205" y2="180"/><line x1="260" y1="195" x2="290" y2="195"/>
<line x1="205" y1="210" x2="205" y2="270"/><line x1="260" y1="285" x2="290" y2="285"/><line x1="420" y1="285" x2="460" y2="285"/>
<path d="M240,270 C300,240 330,225 340,210"/><path d="M260,205 C380,250 470,240 500,210"/>
<path d="M260,108 C330,80 430,80 470,100"/>
<line x1="65" y1="40" x2="65" y2="180" stroke-dasharray="3,3"/></g>
<g font-size="9" fill="#555"><text x="135" y="20">1:n</text><text x="275" y="20">n:1</text><text x="135" y="110">1:n</text><text x="275" y="110">1:n</text>
<text x="210" y="160">1:n</text><text x="210" y="245">n:1 (optional)</text><text x="72" y="160">user_id</text><text x="425" y="276">n:1</text></g>
</svg>"""


def lit_extra(d, c):
    d.h(2, "Farm management information systems and offline design")
    d.p("Farm management information systems (FMIS) record field operations, inputs and yields so that decisions can be "
        "traced and reviewed. %s point out that the value of such records depends on whether they can be combined with "
        "sensor and image data, and that ownership and governance of the data are open problems. Most commercial FMIS "
        "keep the master copy of the data on a server and treat the phone as a client. An offline design reverses this: "
        "the phone holds the master copy and the user decides when and where a copy goes, for example to a USB drive as "
        "an encrypted backup." % c.t("wolfert2017"),
        "Offline operation changes several engineering decisions. Map data must be imported in advance as files, so "
        "standard containers such as MBTiles and GeoPackage matter more than tile services. Models must be small enough "
        "to ship inside the app and fast enough on a CPU. Security cannot rely on a server to check passwords or keep "
        "audit logs, so both must be designed for the device. Table %s summarises how these needs map to the approaches "
        "found in the literature." % d.next_tab())
    d.table(["Need", "Connected approach", "Offline approach used in AARIS"], [
        ["Plant problem identification", "Photo sent to a server model", "Quantised model on the phone CPU with confidence threshold"],
        ["Base maps", "Streamed tiles", "Imported MBTiles or GeoPackage raster tiles"],
        ["AR registration over a farm", "Cloud visual positioning", "GNSS, compass and declination, with manual correction"],
        ["Record storage", "Cloud database", "SQLite on the device, encrypted backup files"],
        ["Access control and audit", "Server accounts and logs", "Local accounts, PBKDF2 hashes, local audit table"],
        ["Knowledge and advice", "Online search or chat service", "Local knowledge base and keyword assistant with cited sources"],
    ], "Connected and offline approaches to the main functions.", widths=["24%", "32%", "44%"])


def arch_extra(d, c):
    d.h(2, "Core data model")
    d.p("Figure %s shows the tables at the centre of the data model. Users get permissions through roles. A farm has "
        "fields, and each field has an ordered list of boundary points with the GNSS accuracy of each. Crop plans link a "
        "field to a crop species from the library. Observations are the meeting point of the recognition and mapping "
        "functions: each one may reference a field, a prediction and the model that produced it, and carries its own "
        "position, so it can be drawn on the map and in AR even when it was taken outside a mapped field. Every service "
        "that changes a table writes a row to <span class=\"mono\">audit_logs</span> with the user's identifier." % d.next_fig())
    d.figure(ER_SVG, "Core tables and their relations (simplified; 15 of the 45 tables).")
    d.p("Two rules keep the data consistent without a server. Foreign keys are declared in Room so that SQLite enforces "
        "them, and deletions that would leave orphans are either cascaded (a field's boundary points) or refused with a "
        "message (a crop species used by a plan). Derived values such as a field's area and perimeter are always "
        "recomputed from the boundary when it is saved, so they cannot drift from the geometry.")
    d.h(2, "Coverage of the specified modules")
    d.p("Table %s traces each module of the SRS to what was implemented and how it was checked. \"Emulator\" means the "
        "functions were exercised in the running app on the emulator in English and Chinese; \"unit\" means unit tests "
        "cover its computations." % d.next_tab())
    d.table(["Module", "Implemented functions", "Check"], [
        ["M01 Crop intelligence", "Recognition, crop library (12 crops), requirements, observations", "Emulator"],
        ["M02 Disease and pest", "Recognition, disease library, observations, spray records with PHI/REI alerts", "Emulator"],
        ["M03 Layout and planning", "Plans, density and counts, rows clipped to fields, 3D and AR layouts, rotation", "Emulator, unit"],
        ["M04 Greenhouse", "Gable, even-span and tunnel designs, 3D frame, climate, cost, climate log", "Emulator, unit"],
        ["M05 Vertical farming", "Racks, towers, A-frames, containers; DLI, nutrients, yield and cost", "Emulator, unit"],
        ["M06 Livestock", "Register, pedigree, health and production events, QR labels, NFC lookup, feed", "Emulator, unit"],
        ["M07 Poultry", "Flocks, eggs, mortality, feed, weight, vaccination, housing", "Emulator, unit"],
        ["M08 Soil", "Samples by source (lab, meter, estimate), interpretation", "Emulator"],
        ["M09 Irrigation", "Projects, pump, tank, run time, irrigation log, Bluetooth sensors", "Emulator, unit"],
        ["M10 Fruit and harvest", "Harvest records, fruit-count yield, maturity, market prices", "Emulator, unit"],
        ["M11 Aquaculture", "Ponds and tanks, stock, biomass, density, water readings, 3D pond", "Emulator, unit"],
        ["M12 Forestry", "Tree inventory with GPS, biomass and carbon, timber planning", "Emulator, unit"],
        ["M13 Machinery", "Register, service due, logs, safety guide, 3D tractor", "Emulator, unit"],
        ["M14 Drone", "Missions, serpentine routes, photo import, farm report", "Emulator, unit"],
        ["M15 Insect and pollinator", "Pest library, records, pollinator and beekeeping guides, 3D hive", "Emulator"],
        ["M16 Weed", "Weed library, records, herbicide guide, tank mix", "Emulator, unit"],
        ["M17 Disease treatment", "Treatment references, IPM workflow, risk forecast, sprays", "Emulator, unit"],
        ["M18 Education", "Quizzes, training records, media library, community notes, packages", "Emulator, unit"],
        ["M19 3D and simulation", "3D designs, GDD growth, cost and profit, microclimate", "Emulator, unit"],
        ["M20 Knowledge centre", "Knowledge base, assistant, database counts, package import and export", "Emulator, unit"],
    ], "Module coverage. The SRS names M16-M20 differently; AARIS follows the numbering of the design screens.",
            widths=["24%", "60%", "16%"], cls="long")
    d.h(2, "Device and data integration")
    d.p("The SRS asks for hardware integration without naming devices. I limited it to devices that need no vendor "
        "software and no network, so that the offline property holds.")
    d.h(3, "Bluetooth LE climate sensors")
    d.p("Many low-cost sensors broadcast their readings in Bluetooth LE advertisements, so the phone can read them "
        "without pairing. AARIS decodes three open formats. BTHome v2 uses the 16-bit service data UUID 0xFCD2 followed by "
        "a list of objects, each an identifier byte and a fixed-size little-endian value: for example 0x02 is temperature "
        "in 0.01 &deg;C (signed 16-bit), 0x03 humidity in 0.01 %, 0x12 CO<sub>2</sub> in ppm and 0x05 illuminance in "
        "0.01 lx (24-bit). Because each object identifier implies its length, the parser can skip objects it does not "
        "use and stops at the first unknown identifier while keeping the values read so far. The pvvx and ATC1441 formats "
        "of open thermometer firmware use the Environmental Sensing UUID 0x181A with fixed layouts of 15 and 13 bytes. "
        "Encrypted BTHome packets are recognised and reported as unreadable. Values outside physical limits are dropped, "
        "which guards against other devices that use the same UUID.",
        "Readings are written into the climate logs by hand, at an interval while the screen is open, or every "
        "15 minutes in the background through Android's WorkManager. Background scanning requires the user to grant "
        "location access \"all the time\", which Android demands for Bluetooth scans from closed apps.")
    d.h(3, "QR labels and NFC tags")
    d.p("Animals, trees and machines can carry printed QR labels with the payload <span class=\"mono\">AARIS:KIND:ID</span>. "
        "Labels are generated with ZXing at error-correction level M, which tolerates about 15 % damage, and read from "
        "the camera or a photo; inverted labels are read too. Codes from other systems are accepted as free text and "
        "matched against tag numbers. NFC and RFID ear tags are read with Android's reader mode on the livestock screen "
        "and matched by tag identifier.")
    d.h(3, "Drone photos and files")
    d.p("Drone photos are imported from the file system, and their EXIF GPS position, altitude, time and camera model "
        "become an aerial observation. Photos without a valid position, or with the position 0&deg;, 0&deg; that some "
        "cameras write when they have no fix, are skipped and listed. Fields move in and out as GeoJSON %s, learning "
        "content as offline packages, and the farm report as a text file. Every import is validated before it touches "
        "the database." % c.p("butler2016"))


def demo(d, c):
    d.h(2, "Demonstration")
    d.p("Design science asks that an artefact be demonstrated in use as well as measured %s. I walked through the main "
        "tasks on the emulator with a new account and an example farm, and Figures %s to %s show the screens that "
        "resulted. The example data were typed in for the demonstration and are not farm records."
        % (c.p("peffers2007"), d.next_fig(1), d.next_fig(4)))
    d.shots([("setup", "First-run setup"), ("home", "Dashboard"), ("module_m01", "Module M01"), ("home_zh", "Chinese interface")],
            "Start-up and navigation: account setup, the dashboard with the 20 modules, a module screen and the dashboard in Chinese.", width=128)
    d.shots([("field_editor", "Field from 4 corners"), ("cropplan", "Crop plan"), ("layout3d", "3D planting layout"), ("geoar", "Farm in AR")],
            "From a field to AR: four typed corners give 6,943.0 m<sup>2</sup>; a tomato plan gives 55 rows, drawn in 3D and in "
            "location-based AR (plain background on the emulator).", width=128)
    d.shots([("identify", "Recognition result"), ("identify_spots", "Spots marked"), ("models", "Model registry"), ("bench", "Benchmark")],
            "Recognition: an out-of-domain photo reported as uncertain, the leaf analysis overlay, the model registry with its "
            "checksum, and the on-device benchmark.", width=128)
    d.shots([("pump", "Pump calculator"), ("tractor", "3D tractor"), ("assistant", "Assistant"), ("backup", "Backup")],
            "Supporting tools: the pump calculator (Table 10.3), the 3D model viewer with a part selected, the assistant with "
            "cited sources, and the backup screen.", width=128)
    d.p("The walkthrough also found two defects, which were fixed before the measurements reported above. The crop "
        "planner estimated the number of rows from the square root of the field area (69 rows for the test field) while "
        "the 3D layout counted the rows actually clipped to the boundary (55); both now count clipped rows, and both count "
        "distinct rows rather than row pieces, which matters for concave fields. On the recognition screen, a long result "
        "could grow under the status banner; the panel now has a fixed top margin and its text scrolls, with a tap "
        "(and only a tap, not a drag) shrinking it. Finding such issues is the purpose of the demonstration step, and "
        "they are a reminder that a field study will find more.")


def appendix_extra(d, c):
    d.h(1, "Appendix C: Calculator inventory", new_page=True, numbered=False, prefix="C")
    d.table(["Module", "Calculator", "Main inputs", "Basis"], [
        ["M04", "Climate control", "Cover area, U-value, temperatures, floor area", "Heat loss U&middot;A&middot;&Delta;T; ventilation per floor area; VPD"],
        ["M04", "Cost estimate", "Design dimensions, unit costs", "Cover and frame quantities from geometry"],
        ["M05", "Nutrient recipe", "Tank volume, target ppm, fertiliser analysis", "Mass balance; oxide to element conversion"],
        ["M05", "Lighting (DLI)", "PPFD, photoperiod, target DLI", "DLI = PPFD &middot; h &middot; 0.0036"],
        ["M05", "Yield and cost", "Sites, cycles, yield per site, prices", "Production and margin"],
        ["M06", "Feeding plan", "Body weight, intake share, dry matter of feed", "Dry matter intake and as-fed mass"],
        ["M07", "Housing and climate", "Birds, stocking density, temperatures", "Floor, feeder, drinker and ventilation needs"],
        ["M09", "Pump selection", "Area, depth, hours, lift, pipe, pressure, efficiency", "Hazen-Williams; P = &rho;gQH/&eta;"],
        ["M09", "Water tank", "Daily need, days, height, roof, rain", "Volume; round tank diameter; roof harvest"],
        ["M09", "Irrigation timing", "Soil water, root depth, depletion, flow", "Readily available water %s" % c.p("allen1998")],
        ["M10", "Fruit count and yield", "Fruits per plant, mass, plant count", "Yield per area"],
        ["M12", "Biomass and carbon", "Wood density, DBH, height, root ratio", "%s; IPCC carbon fraction %s" % (c.t("chave2014"), c.p("ipcc2006"))],
        ["M12", "Harvest planning", "DBH, height, form factor, stems", "Basal area &middot; height &middot; form factor"],
        ["M16", "Tank mix", "Tank volume, rate per ha, spray volume", "Product per tank and area per tank"],
        ["M17", "Disease risk forecast", "Temperature, humidity, leaf wetness hours", "Rule-based risk bands"],
        ["M19", "Crop growth simulation", "Daily temperatures, base, cap, crop GDD", "Averaging GDD with cut-offs"],
        ["M19", "Cost and profit", "Yield, price and cost for two scenarios", "Profit and break-even yield"],
        ["M19", "Climate and microclimate", "Temperature, humidity", "Tetens e<sub>s</sub>, VPD, Magnus dew point"],
    ], "The 18 calculators.", widths=["9%", "20%", "36%", "35%"], cls="long")
    d.h(1, "Appendix D: Functional and non-functional requirements", new_page=True, numbered=False, prefix="D")
    d.table(["Requirement", "Implementation", "Status"], [
        ["FR-001 Users", "Local accounts, PBKDF2, PIN, lockout, four roles, biometric unlock via Keystore, audit", "Met; biometric not tested (no sensor)"],
        ["FR-002 Camera", "CameraX preview and capture, gallery import, EXIF rotation, private storage", "Met on emulator camera"],
        ["FR-003 AR", "ARCore planes, anchors, measurement, model placement; location-based AR", "Location AR met; ARCore needs hardware"],
        ["FR-004 AI", "TFLite CPU, checksums, threshold, threads, benchmark, history", "Met"],
        ["FR-005 Data", "45 tables, services with validation and audit", "Met"],
        ["FR-006 Measurement", "GNSS walking or typed points; geodesic area and perimeter; GeoJSON, GeoPackage", "Met; GNSS walking not tested"],
        ["FR-007 Sensors", "Phone sensors; BLE BTHome, pvvx, ATC; NFC", "Decoding unit-tested; no real sensor tested"],
        ["FR-008 Files and maps", "MBTiles, GeoPackage, GLB, packages, reports", "Met with test files"],
        ["FR-009 Backup", "AES-256-GCM chunks, manifest, staged restore, export", "Met on one device"],
        ["NFR-001 Offline", "No INTERNET permission", "Met (enforced by Android)"],
        ["NFR-002 Performance", "Inference 1.1-1.6 s on emulator", "Inference met; AR frame rate not measured"],
        ["NFR-003 Reliability", "Transactions, staged restore, camera and model error handling", "Met in tests"],
        ["NFR-004 Security", "Hashing, encryption, Keystore, checksums, audit", "Met; no external review"],
        ["NFR-005 Maintainability", "Layered packages, schemas, migrations, tests", "Met"],
        ["NFR-006 Compatibility", "Android 10+, ARCore checked at run time with fallback", "Met on Android 14 emulator only"],
        ["NFR-007 Usability", "Touch UI, dark theme, system font size, English and Chinese", "Met; no user study"],
        ["NFR-008 Data ownership", "All data on the device; user-held backup key", "Met"],
        ["NFR-009 Scalability", "Declarative modules, model import, GLB import, packages", "Met"],
    ], "Status of the functional and non-functional requirements.", widths=["22%", "48%", "30%"], cls="long")
