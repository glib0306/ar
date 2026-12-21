"""Collects the interface labels that AARIS translates at run time (SRS NFR-007, multilingual labels).

Reads string literals from the Java UI, calculator and service code plus layout and resource XML,
keeps the ones a person sees as a whole label or message, and writes them to
app/src/main/assets/i18n/en.json as a sorted JSON list. Translations live next to it as
<language>.json objects mapping each English string to its translation.

The translator (com.aaris.ui.I18n) swaps whole strings on screen, so text that the code builds from
pieces is not collected; such code passes its format strings to I18n.t / I18n.label itself.

Usage: python tools/extract_ui_strings.py            (writes en.json and reports coverage)
"""
import glob
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "app", "src", "main")
OUT = os.path.join(SRC, "assets", "i18n")
LITERAL = re.compile(r'"((?:[^"\\]|\\.)*)"')
SKIP_LINE = ("Log.", "@Query", "audit.", "putExtra", "getStringExtra", "getSharedPreferences", "settings.put",
             "settings.get", "loadLibrary", "getAssets", "Pattern.compile", "SimpleDateFormat", "DateTimeFormatter",
             "android.permission", "MIME", "\"application/", "\"image/", "\"text/", "setTag(", "throw new IllegalState")


def unescape(s):
    return s.encode("utf-8").decode("unicode_escape").encode("latin-1").decode("utf-8") if "\\" in s else s


def wanted(t, longest=90):
    if not 2 <= len(t) <= longest or t != t.strip():
        return False
    if "\n" in t or "\t" in t:
        return False
    if not re.match(r"[A-Z0-9(•]", t) or not re.search("[a-z]", t):
        return False
    if re.fullmatch(r"[A-Za-z0-9_.:/#-]+", t) and re.search(r"[_.:/#]", t):
        return False   # ids, keys, file names, enum names
    if re.search(r"\.(java|json|txt|png|jpg|glb|gltf|tflite|db|csv|gpkg|mbtiles)$", t, re.I):
        return False
    if re.match(r"(SELECT|PRAGMA|JOIN|INSERT|UPDATE |DELETE FROM|CREATE |SQLite format|\(\?)", t):
        return False   # SQL and regular expressions
    if re.fullmatch(r"[A-Z][a-z]+(?:[A-Z][a-z]+)+", t):
        return False   # CamelCase identifiers such as lint check names
    return True


def from_java():
    found = set()
    for f in glob.glob(os.path.join(SRC, "java", "com", "aaris", "*", "*.java")):
        pkg = os.path.basename(os.path.dirname(f))
        if pkg not in ("ui", "agro", "service", "vision"):
            continue
        for line in open(f, encoding="utf-8"):
            if any(k in line for k in SKIP_LINE) or line.strip().startswith(("//", "*", "/*")):
                continue
            for m in LITERAL.finditer(line):
                raw = m.group(1)
                if "\\n" in raw or "\\t" in raw:
                    continue
                t = unescape(raw)
                if ">" in t and re.match(r"^[^>]+>[A-Z0-9_:.\-]+", t):   # module action "Label>TARGET"
                    t = t.split(">", 1)[0]
                if wanted(t):
                    found.add(t)
    return found


CHAIN = re.compile(r'"(?:[^"\\\n]|\\.)*"(?:\s*\+\s*"(?:[^"\\\n]|\\.)*")*')


def long_texts():
    """Help paragraphs and long messages: one literal or literals joined with + (91 to 1500 characters)."""
    found = set()
    for f in glob.glob(os.path.join(SRC, "java", "com", "aaris", "*", "*.java")):
        if os.path.basename(os.path.dirname(f)) not in ("ui", "agro", "service", "vision"):
            continue
        src = open(f, encoding="utf-8").read()
        for m in CHAIN.finditer(src):
            line = src[src.rfind("\n", 0, m.start()) + 1:src.find("\n", m.start())]
            if any(k in line for k in SKIP_LINE) or line.strip().startswith(("//", "*", "/*")):
                continue
            parts = re.findall(r'"((?:[^"\\\n]|\\.)*)"', m.group(0))
            t = unescape("".join(parts))
            if not 91 <= len(t) <= 1500 or t != t.strip():
                continue
            if not re.match(r"[A-Z0-9(•]", t) or re.match(r"(SELECT|PRAGMA|CREATE |INSERT)", t):
                continue
            found.add(t)
    return found


def explicit():
    """Strings the code passes to I18n.t("...") itself, format strings (%s, %d) included."""
    found = set()
    for f in glob.glob(os.path.join(SRC, "java", "com", "aaris", "**", "*.java"), recursive=True):
        for m in re.finditer(r'(?:I18n\.t|I18n\.label|tr\.apply|(?<![\w.])tr)\("((?:[^"\\]|\\.)*)"[,)]', open(f, encoding="utf-8").read()):
            found.add(unescape(m.group(1)))
    return found


def model_labels():
    """Class names of the bundled AI models, and the words the result panel puts before them."""
    found = {"Possible: ", "Uncertain. Closest: ", "AARIS leaf disease (PlantVillage)"}
    for f in glob.glob(os.path.join(SRC, "assets", "models", "*.labels.txt")):
        found.update(line.strip() for line in open(f, encoding="utf-8") if line.strip())
    return found


def tile_names():
    """Dashboard tiles show shortened module names (HomeFragment.shortName); same rules here."""
    found = set()
    src = open(os.path.join(SRC, "java", "com", "aaris", "ui", "Modules.java"), encoding="utf-8").read()
    for m in re.finditer(r'new Module\("M\d+", "[^"]*", "([^"]+)"', src):
        n = m.group(1)
        n = (n.replace(" & AR", "").replace(" AR Intelligence", " Intelligence").replace(" AR Management", " Management")
             .replace(" AR Designer", " Designer").replace(" AR", "").replace("Agricultural ", "Agri "))
        found.add(n)
    return found


def from_xml():
    found = set()
    for f in glob.glob(os.path.join(SRC, "res", "layout", "*.xml")):
        for m in re.finditer(r'android:(?:text|hint|contentDescription)="([^"@?]+)"', open(f, encoding="utf-8").read()):
            if wanted(m.group(1), 200):
                found.add(m.group(1))
    strings = os.path.join(SRC, "res", "values", "strings.xml")
    for m in re.finditer(r"<string name=\"[^\"]+\"[^>]*>([^<]+)</string>", open(strings, encoding="utf-8").read()):
        t = m.group(1).replace("\\'", "'")
        if wanted(t, 200):
            found.add(t)
    return found


def model_texts():
    """Titles, notes, part names and part descriptions inside the bundled 3D models (GltfModel translates them)."""
    import struct
    found = set()
    for f in glob.glob(os.path.join(SRC, "assets", "**", "*.glb"), recursive=True):
        b = open(f, "rb").read()
        j = json.loads(b[20:20 + struct.unpack_from("<I", b, 12)[0]].decode("utf-8"))
        for sc in j.get("scenes", []):
            found.add(sc.get("name"))
            found.add((sc.get("extras") or {}).get("notes"))
        for n in j.get("nodes", []):
            found.add(n.get("name"))
            found.add((n.get("extras") or {}).get("description"))
        for m in j.get("meshes", []):
            found.add(m.get("name"))
    return {t for t in found if t and re.search("[a-z]", t)}


def main():
    strings = sorted(from_java() | from_xml() | explicit() | tile_names() | model_labels() | long_texts() | model_texts())
    os.makedirs(OUT, exist_ok=True)
    with open(os.path.join(OUT, "en.json"), "w", encoding="utf-8") as f:
        json.dump(strings, f, ensure_ascii=False, indent=0)
    print("%d strings, %d characters" % (len(strings), sum(len(s) for s in strings)))
    for lang in sorted(glob.glob(os.path.join(OUT, "*.json"))):
        name = os.path.basename(lang)[:-5]
        if name == "en":
            continue
        tr = json.load(open(lang, encoding="utf-8"))
        missing = [s for s in strings if s not in tr]
        print("%s: %d of %d translated" % (name, len(strings) - len(missing), len(strings)))
    return 0


if __name__ == "__main__":
    sys.exit(main())
