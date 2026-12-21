"""Builds the bundled low-poly GLB models in app/src/main/assets/models3d/.

Every model is built from simple solids in metres (y up, origin on the ground at the centre).
Each named part is its own glTF node and mesh, so the app can list parts and show which one was
tapped. The models are schematic teaching models drawn for AARIS, not scans of real objects.

Run:  python tools/make_glb_models.py
"""
import json
import math
import os
import struct

import numpy as np

OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "assets", "models3d")


# ----------------------------------------------------------------------------- solids

class Mesh:
    def __init__(self):
        self.pos = []
        self.nrm = []
        self.idx = []

    def add(self, pos, nrm, idx):
        base = len(self.pos)
        self.pos.extend(pos)
        self.nrm.extend(nrm)
        self.idx.extend(i + base for i in idx)
        return self


def _frame(axis):
    axis = np.asarray(axis, float)
    axis = axis / np.linalg.norm(axis)
    helper = np.array([1.0, 0, 0]) if abs(axis[0]) < 0.9 else np.array([0, 0, 1.0])
    u = np.cross(axis, helper)
    u /= np.linalg.norm(u)
    v = np.cross(axis, u)
    return u, v, axis


def cylinder(p0, p1, r0, r1=None, seg=16, caps=True):
    r1 = r0 if r1 is None else r1
    p0 = np.asarray(p0, float)
    p1 = np.asarray(p1, float)
    u, v, a = _frame(p1 - p0)
    length = np.linalg.norm(p1 - p0)
    slope = (r0 - r1) / length if length > 0 else 0
    pos, nrm, idx = [], [], []
    for i in range(seg + 1):
        t = 2 * math.pi * i / seg
        d = math.cos(t) * u + math.sin(t) * v
        n = d + slope * a
        n /= np.linalg.norm(n)
        pos += [tuple(p0 + r0 * d), tuple(p1 + r1 * d)]
        nrm += [tuple(n), tuple(n)]
    for i in range(seg):
        a0, b0, a1, b1 = 2 * i, 2 * i + 1, 2 * i + 2, 2 * i + 3
        idx += [a0, a1, b0, b0, a1, b1]
    m = Mesh().add(pos, nrm, idx)
    if caps:
        for centre, r, sign in ((p0, r0, -1), (p1, r1, 1)):
            if r <= 0:
                continue
            cpos = [tuple(centre)]
            cn = tuple(sign * a)
            for i in range(seg + 1):
                t = 2 * math.pi * i / seg
                cpos.append(tuple(centre + r * (math.cos(t) * u + math.sin(t) * v)))
            cidx = []
            for i in range(seg):
                cidx += [0, i + 2, i + 1] if sign < 0 else [0, i + 1, i + 2]
            m.add(cpos, [cn] * len(cpos), cidx)
    return m


def ellipsoid(c, r, seg=18, rings=12):
    c = np.asarray(c, float)
    r = np.asarray(r, float)
    pos, nrm, idx = [], [], []
    for j in range(rings + 1):
        phi = math.pi * j / rings
        for i in range(seg + 1):
            th = 2 * math.pi * i / seg
            unit = np.array([math.sin(phi) * math.cos(th), math.cos(phi), math.sin(phi) * math.sin(th)])
            pos.append(tuple(c + r * unit))
            n = unit / r
            nrm.append(tuple(n / np.linalg.norm(n)))
    for j in range(rings):
        for i in range(seg):
            a = j * (seg + 1) + i
            b = a + seg + 1
            idx += [a, a + 1, b, b, a + 1, b + 1]
    return Mesh().add(pos, nrm, idx)


def box(lo, hi):
    lo = np.asarray(lo, float)
    hi = np.asarray(hi, float)
    m = Mesh()
    faces = [((0, 1, 0), 1), ((0, -1, 0), 0), ((1, 0, 0), 1), ((-1, 0, 0), 0), ((0, 0, 1), 1), ((0, 0, -1), 0)]
    for n, high in faces:
        n = np.array(n, float)
        ax = int(np.argmax(np.abs(n)))
        others = [k for k in range(3) if k != ax]
        val = hi[ax] if high else lo[ax]
        quad = []
        for s, t in ((0, 0), (1, 0), (1, 1), (0, 1)):
            p = np.zeros(3)
            p[ax] = val
            p[others[0]] = hi[others[0]] if s else lo[others[0]]
            p[others[1]] = hi[others[1]] if t else lo[others[1]]
            quad.append(tuple(p))
        e1 = np.subtract(quad[1], quad[0])
        e2 = np.subtract(quad[2], quad[0])
        if np.dot(np.cross(e1, e2), n) > 0:
            idx = [0, 1, 2, 0, 2, 3]
        else:
            idx = [0, 2, 1, 0, 3, 2]
        m.add(quad, [tuple(n)] * 4, idx)
    return m


def leaf(base, direction, length, width, tilt=0.35, seg=8):
    """A flat, double-sided leaf blade from base along direction (horizontal), tilted upward."""
    base = np.asarray(base, float)
    d = np.asarray(direction, float)
    d = d / np.linalg.norm(d)
    d = d * math.cos(tilt) + np.array([0, math.sin(tilt), 0])
    side = np.cross(d, [0, 1, 0])
    side /= np.linalg.norm(side)
    up = np.cross(side, d)
    pos, idx = [base], []
    for i in range(1, seg):
        t = i / seg
        half = width / 2 * math.sin(math.pi * t)
        p = base + d * length * t
        pos += [p + side * half, p - side * half]
    pos.append(base + d * length)
    tip = len(pos) - 1
    idx += [0, 1, 2]
    for i in range(seg - 2):
        a, b, c2, d2 = 1 + 2 * i, 2 + 2 * i, 3 + 2 * i, 4 + 2 * i
        idx += [a, c2, b, b, c2, d2]
    idx += [tip - 2, tip, tip - 1]
    m = Mesh().add([tuple(p) for p in pos], [tuple(up)] * len(pos), idx)
    back = [(c, b, a) for a, b, c in zip(idx[0::3], idx[1::3], idx[2::3])]
    m.add([tuple(p) for p in pos], [tuple(-up)] * len(pos), [i for tri in back for i in tri])
    return m


def disc(c, r, y_normal=1, seg=32):
    c = np.asarray(c, float)
    pos = [tuple(c)] + [tuple(c + [r * math.cos(2 * math.pi * i / seg), 0, r * math.sin(2 * math.pi * i / seg)])
                        for i in range(seg + 1)]
    idx = []
    for i in range(seg):
        idx += [0, i + 2, i + 1] if y_normal > 0 else [0, i + 1, i + 2]
    return Mesh().add(pos, [(0, float(y_normal), 0)] * len(pos), idx)


def merge(*meshes):
    out = Mesh()
    for m in meshes:
        out.add(m.pos, m.nrm, m.idx)
    return out


# ----------------------------------------------------------------------------- GLB writer

def write_glb(path, title, parts, notes):
    """parts: list of (name, rgba, Mesh, description)."""
    bin_data = bytearray()
    accessors, views, meshes, nodes, materials = [], [], [], [], []

    def add_view(data, target):
        while len(bin_data) % 4:
            bin_data.append(0)
        views.append({"buffer": 0, "byteOffset": len(bin_data), "byteLength": len(data), "target": target})
        bin_data.extend(data)
        return len(views) - 1

    for name, rgba, mesh, desc in parts:
        pos = np.asarray(mesh.pos, np.float32)
        nrm = np.asarray(mesh.nrm, np.float32)
        idx = np.asarray(mesh.idx, np.uint32 if len(pos) > 65535 else np.uint16)
        pv = add_view(pos.tobytes(), 34962)
        accessors.append({"bufferView": pv, "componentType": 5126, "count": len(pos), "type": "VEC3",
                          "min": [float(v) for v in pos.min(0)], "max": [float(v) for v in pos.max(0)]})
        pa = len(accessors) - 1
        nv = add_view(nrm.tobytes(), 34962)
        accessors.append({"bufferView": nv, "componentType": 5126, "count": len(nrm), "type": "VEC3"})
        na = len(accessors) - 1
        iv = add_view(idx.tobytes(), 34963)
        accessors.append({"bufferView": iv, "componentType": 5125 if idx.dtype == np.uint32 else 5123,
                          "count": len(idx), "type": "SCALAR"})
        ia = len(accessors) - 1
        mat = {"name": name, "pbrMetallicRoughness": {"baseColorFactor": list(rgba), "metallicFactor": 0.0,
                                                      "roughnessFactor": 0.8}, "doubleSided": True}
        if rgba[3] < 1:
            mat["alphaMode"] = "BLEND"
        materials.append(mat)
        meshes.append({"name": name, "primitives": [{"attributes": {"POSITION": pa, "NORMAL": na}, "indices": ia,
                                                     "material": len(materials) - 1, "mode": 4}]})
        nodes.append({"name": name, "mesh": len(meshes) - 1, "extras": {"description": desc}})

    while len(bin_data) % 4:
        bin_data.append(0)
    gltf = {
        "asset": {"version": "2.0", "generator": "AARIS make_glb_models.py",
                  "copyright": "AARIS project, schematic model"},
        "scene": 0,
        "scenes": [{"name": title, "nodes": list(range(len(nodes))), "extras": {"notes": notes}}],
        "nodes": nodes, "meshes": meshes, "materials": materials,
        "accessors": accessors, "bufferViews": views,
        "buffers": [{"byteLength": len(bin_data)}],
    }
    js = json.dumps(gltf, separators=(",", ":")).encode("utf-8")
    while len(js) % 4:
        js += b" "
    total = 12 + 8 + len(js) + 8 + len(bin_data)
    with open(path, "wb") as f:
        f.write(struct.pack("<4sII", b"glTF", 2, total))
        f.write(struct.pack("<I4s", len(js), b"JSON"))
        f.write(js)
        f.write(struct.pack("<I4s", len(bin_data), b"BIN\x00"))
        f.write(bin_data)
    print("%-22s %3d parts %7d bytes" % (os.path.basename(path), len(parts), total))


# ----------------------------------------------------------------------------- models

GREEN = (0.30, 0.62, 0.25, 1)
DARK_GREEN = (0.16, 0.42, 0.16, 1)
BROWN = (0.45, 0.30, 0.18, 1)
WOOD = (0.70, 0.52, 0.32, 1)
RED = (0.85, 0.18, 0.12, 1)
YELLOW = (0.98, 0.84, 0.20, 1)
SOIL = (0.36, 0.25, 0.17, 1)


def plant_anatomy():
    rng = np.random.default_rng(7)
    roots = [cylinder((0, 0, 0), (0, -0.22, 0), 0.008, 0.003, 8)]
    for k in range(7):
        a = 2 * math.pi * k / 7
        start = (0, -0.03 - 0.02 * (k % 3), 0)
        end = (0.12 * math.cos(a), -0.10 - 0.06 * rng.random(), 0.12 * math.sin(a))
        roots.append(cylinder(start, end, 0.004, 0.0015, 6))
        roots.append(cylinder(end, (end[0] * 1.4, end[1] - 0.06, end[2] * 1.4), 0.0015, 0.0008, 5))
    stem = merge(cylinder((0, 0, 0), (0, 0.55, 0), 0.010, 0.006, 10),
                 cylinder((0, 0.30, 0), (0.08, 0.42, 0.02), 0.005, 0.003, 8))
    leaves = []
    for k in range(6):
        y = 0.10 + 0.075 * k
        a = k * 2.4
        d = (math.cos(a), 0, math.sin(a))
        base = (0.005 * d[0], y, 0.005 * d[2])
        leaves.append(cylinder(base, (0.05 * d[0], y + 0.015, 0.05 * d[2]), 0.002, 0.0015, 5))
        leaves.append(leaf((0.05 * d[0], y + 0.015, 0.05 * d[2]), d, 0.12, 0.06))
    flowers = []
    for c in ((0.0, 0.57, 0.0), (0.085, 0.435, 0.02)):
        for k in range(5):
            a = 2 * math.pi * k / 5
            flowers.append(leaf(c, (math.cos(a), 0, math.sin(a)), 0.018, 0.010, tilt=-0.2, seg=5))
        flowers.append(ellipsoid(c, (0.004, 0.006, 0.004), 8, 6))
    fruit = merge(ellipsoid((0.06, 0.28, -0.04), (0.028, 0.025, 0.028)),
                  ellipsoid((-0.05, 0.22, 0.05), (0.024, 0.022, 0.024)))
    soil = disc((0, 0, 0), 0.20)
    parts = [
        ("Root system", (0.85, 0.75, 0.55, 1), merge(*roots), "Anchors the plant and takes up water and nutrients."),
        ("Stem", DARK_GREEN, stem, "Carries water up and sugars down; holds leaves toward light."),
        ("Leaves", GREEN, merge(*leaves), "Photosynthesis and transpiration; first place to check for disease spots."),
        ("Flowers", YELLOW, merge(*flowers), "Pollination sets the fruit; flower drop can mean heat or water stress."),
        ("Fruit", RED, fruit, "Develops from the pollinated flower; check for cracking and rot."),
        ("Soil surface", (0.36, 0.25, 0.17, 0.55), soil, "Soil line: roots are below, the shoot above."),
    ]
    write_glb(os.path.join(OUT, "plant_anatomy.glb"), "Plant anatomy", parts,
              "Schematic fruiting plant (tomato-like), about 0.6 m tall.")


def cow_anatomy():
    hide = (0.92, 0.90, 0.86, 1)
    patch = (0.18, 0.16, 0.15, 1)
    pink = (0.93, 0.66, 0.66, 1)
    body = ellipsoid((0, 1.05, 0), (0.33, 0.38, 0.85))
    neck = cylinder((0, 1.15, 0.70), (0, 1.25, 1.05), 0.20, 0.15, 14)
    head = merge(ellipsoid((0, 1.25, 1.22), (0.13, 0.16, 0.24)), ellipsoid((0, 1.17, 1.43), (0.10, 0.10, 0.08)))
    ears = merge(ellipsoid((0.17, 1.36, 1.12), (0.09, 0.03, 0.05)), ellipsoid((-0.17, 1.36, 1.12), (0.09, 0.03, 0.05)))
    legs = []
    hooves = []
    for x in (-0.18, 0.18):
        for z in (-0.58, 0.55):
            legs.append(cylinder((x, 0.90, z), (x, 0.08, z), 0.075, 0.05, 10))
            hooves.append(cylinder((x, 0.08, z), (x, 0.0, z), 0.055, 0.06, 10))
    udder = ellipsoid((0, 0.66, -0.42), (0.17, 0.12, 0.17))
    teats = [cylinder((x, 0.58, z), (x, 0.50, z), 0.018, 0.014, 8) for x in (-0.07, 0.07) for z in (-0.49, -0.35)]
    tail = merge(cylinder((0, 1.30, -0.82), (0, 0.55, -0.92), 0.025, 0.018, 8), ellipsoid((0, 0.50, -0.93), (0.04, 0.08, 0.04)))
    spots = merge(ellipsoid((0.22, 1.18, -0.2), (0.13, 0.17, 0.27)), ellipsoid((-0.24, 1.0, 0.25), (0.11, 0.16, 0.2)))
    parts = [
        ("Body (barrel)", hide, body, "Holds the rumen; a deep, wide barrel means good feed capacity."),
        ("Coat patches", patch, spots, "Coat colour; check the coat for dullness, lice or ringworm."),
        ("Neck", hide, neck, "Check the dewlap and neck for swelling."),
        ("Head", hide, head, "Eyes, nose and muzzle: discharge or a dry nose can mean illness."),
        ("Ears", hide, ears, "Ear tags and ear temperature; drooping ears can mean fever."),
        ("Legs", hide, merge(*legs), "Check joints for swelling and watch the gait for lameness."),
        ("Hooves", patch, merge(*hooves), "Overgrown or cracked hooves cause lameness; trim regularly."),
        ("Udder", pink, udder, "Feel for heat, hardness or swelling (mastitis)."),
        ("Teats", pink, merge(*teats), "Check for injuries; clean and dip before and after milking."),
        ("Tail", hide, tail, "Tail-head area is used for body condition scoring."),
    ]
    write_glb(os.path.join(OUT, "cow_anatomy.glb"), "Dairy cow (external anatomy)", parts,
              "Schematic dairy cow, about 1.45 m at the withers and 2.4 m long.")


def fruit_tree():
    rng = np.random.default_rng(3)
    trunk = cylinder((0, 0, 0), (0, 1.0, 0), 0.11, 0.08, 14)
    branches = []
    tips = []
    for k in range(4):
        a = 2 * math.pi * k / 4 + 0.4
        tip = (0.75 * math.cos(a), 1.9, 0.75 * math.sin(a))
        branches.append(cylinder((0, 0.95, 0), tip, 0.06, 0.03, 10))
        tips.append(tip)
    canopy = [ellipsoid((0, 2.35, 0), (1.25, 0.95, 1.25), 20, 14)]
    for t in tips:
        canopy.append(ellipsoid((t[0] * 1.1, 2.15, t[2] * 1.1), (0.55, 0.5, 0.55), 14, 10))
    fruits = []
    for _ in range(18):
        a = rng.random() * 2 * math.pi
        y = 1.7 + rng.random() * 1.1
        r = 1.15 * math.sqrt(max(0.05, 1 - ((y - 2.35) / 0.95) ** 2)) + 0.05
        fruits.append(ellipsoid((r * math.cos(a), y, r * math.sin(a)), (0.045, 0.045, 0.045), 8, 6))
    ring = []
    for k in range(48):
        a0 = 2 * math.pi * k / 48
        a1 = 2 * math.pi * (k + 1) / 48
        ring.append(cylinder((1.35 * math.cos(a0), 0.01, 1.35 * math.sin(a0)), (1.35 * math.cos(a1), 0.01, 1.35 * math.sin(a1)),
                             0.012, 0.012, 6, caps=False))
    drip = merge(*ring)
    parts = [
        ("Trunk", BROWN, trunk, "Check the trunk base for collar rot and borer holes."),
        ("Scaffold branches", BROWN, merge(*branches), "Main framework branches chosen at pruning."),
        ("Canopy", (0.22, 0.55, 0.22, 1), merge(*canopy), "Leaf area; keep it open for light and air to reduce disease."),
        ("Fruit", (0.95, 0.55, 0.12, 1), merge(*fruits), "Thin crowded fruit early for size and to protect branches."),
        ("Drip line", (0.30, 0.65, 0.95, 1), drip, "Edge of the canopy: feeder roots are here, so water and fertilise here."),
    ]
    write_glb(os.path.join(OUT, "fruit_tree.glb"), "Fruit tree", parts, "Schematic open-centre fruit tree, about 3.3 m tall.")


def tractor():
    body_col = (0.20, 0.55, 0.22, 1)
    tyre = (0.12, 0.12, 0.12, 1)
    rim = (0.95, 0.80, 0.15, 1)
    chassis = box((-0.35, 0.45, -1.2), (0.35, 0.75, 1.1))
    hood = box((-0.32, 0.75, 0.1), (0.32, 1.25, 1.15))
    cab = merge(box((-0.55, 0.75, -1.05), (0.55, 0.95, 0.05)),
                *[cylinder((x, 0.95, z), (x, 2.2, z), 0.03, 0.03, 8) for x in (-0.52, 0.52) for z in (-1.0, 0.0)],
                box((-0.6, 2.2, -1.1), (0.6, 2.28, 0.1)))
    glass = box((-0.5, 1.0, -0.98), (0.5, 2.15, -0.02))
    rear = merge(*[cylinder((s * 0.6, 0.8, -0.65), (s * 1.0, 0.8, -0.65), 0.8, 0.8, 24) for s in (-1, 1)])
    front = merge(*[cylinder((s * 0.45, 0.45, 0.85), (s * 0.70, 0.45, 0.85), 0.45, 0.45, 20) for s in (-1, 1)])
    rims = merge(*[cylinder((s * 1.005, 0.8, -0.65), (s * 1.02, 0.8, -0.65), 0.42, 0.42, 16) for s in (-1, 1)],
                 *[cylinder((s * 0.705, 0.45, 0.85), (s * 0.715, 0.45, 0.85), 0.22, 0.22, 12) for s in (-1, 1)])
    exhaust = cylinder((0.22, 1.25, 0.95), (0.22, 2.0, 0.95), 0.04, 0.04, 8)
    linkage = merge(cylinder((-0.3, 0.6, -1.2), (-0.35, 0.4, -1.7), 0.03), cylinder((0.3, 0.6, -1.2), (0.35, 0.4, -1.7), 0.03),
                    cylinder((0, 1.0, -1.15), (0, 0.85, -1.7), 0.03), cylinder((0, 0.6, -1.2), (0, 0.6, -1.35), 0.025))
    parts = [
        ("Chassis", (0.25, 0.25, 0.25, 1), chassis, "Frame carrying the engine and transmission."),
        ("Engine hood", body_col, hood, "Engine bay: check oil, coolant and air filter daily."),
        ("Cab and ROPS", body_col, cab, "Roll-over protective structure: always wear the seat belt."),
        ("Cab glass", (0.6, 0.8, 0.9, 0.35), glass, "Keep clean for visibility."),
        ("Rear wheels", tyre, rear, "Drive wheels: check tyre pressure and ballast."),
        ("Front wheels", tyre, front, "Steering wheels: check toe-in and wheel nuts."),
        ("Wheel rims", rim, rims, "Check rim bolts for tightness."),
        ("Exhaust", (0.3, 0.3, 0.3, 1), exhaust, "Hot surface; check for leaks."),
        ("Three-point linkage", (0.15, 0.15, 0.15, 1), linkage, "Hitches implements; match the implement category."),
    ]
    write_glb(os.path.join(OUT, "tractor.glb"), "Tractor", parts, "Schematic two-wheel-drive tractor, about 2.3 m tall.")


def beehive():
    wood = WOOD
    white = (0.95, 0.95, 0.92, 1)
    stand = merge(*[cylinder((x, 0, z), (x, 0.35, z), 0.03, 0.03, 8) for x in (-0.2, 0.2) for z in (-0.26, 0.26)],
                  box((-0.25, 0.35, -0.3), (0.25, 0.40, 0.3)))
    bottom = box((-0.23, 0.40, -0.30), (0.23, 0.44, 0.28))
    brood = box((-0.23, 0.44, -0.26), (0.23, 0.68, 0.25))
    super_ = box((-0.23, 0.69, -0.26), (0.23, 0.85, 0.25))
    inner = box((-0.23, 0.855, -0.26), (0.23, 0.87, 0.25))
    outer = box((-0.25, 0.87, -0.28), (0.25, 0.94, 0.27))
    entrance = box((-0.15, 0.44, 0.25), (0.15, 0.465, 0.30))
    parts = [
        ("Hive stand", (0.4, 0.4, 0.4, 1), stand, "Keeps the hive off damp ground and away from ants."),
        ("Bottom board", wood, bottom, "Floor of the hive; check for debris and mites."),
        ("Brood box", white, brood, "Queen, eggs and larvae; inspect for brood pattern and disease."),
        ("Honey super", (0.98, 0.85, 0.45, 1), super_, "Honey storage; add when the brood box is 70-80 % full."),
        ("Inner cover", wood, inner, "Insulating layer under the lid."),
        ("Outer cover", (0.65, 0.65, 0.68, 1), outer, "Weatherproof lid."),
        ("Entrance", (0.15, 0.1, 0.05, 1), entrance, "Reduce the entrance in cold weather or to stop robbing."),
    ]
    write_glb(os.path.join(OUT, "beehive.glb"), "Beehive (Langstroth)", parts, "Standard Langstroth hive on a stand, about 0.95 m tall.")


def raised_bed():
    l, w, h = 2.4, 1.2, 0.3
    t = 0.05
    frame = merge(box((-w / 2, 0, -l / 2), (w / 2, h, -l / 2 + t)), box((-w / 2, 0, l / 2 - t), (w / 2, h, l / 2)),
                  box((-w / 2, 0, -l / 2), (-w / 2 + t, h, l / 2)), box((w / 2 - t, 0, -l / 2), (w / 2, h, l / 2)))
    soil = box((-w / 2 + t, 0, -l / 2 + t), (w / 2 - t, h - 0.03, l / 2 - t))
    plants = []
    drip = []
    for row, x in enumerate((-0.35, 0.0, 0.35)):
        drip.append(cylinder((x + 0.06, h - 0.02, -l / 2 + t), (x + 0.06, h - 0.02, l / 2 - t), 0.008, 0.008, 6))
        for k in range(6):
            z = -l / 2 + 0.25 + k * 0.38
            plants.append(cylinder((x, h - 0.03, z), (x, h + 0.12, z), 0.006, 0.004, 6))
            for j in range(4):
                a = j * math.pi / 2 + row
                plants.append(leaf((x, h + 0.05 + 0.02 * j, z), (math.cos(a), 0, math.sin(a)), 0.09, 0.05, tilt=0.5, seg=6))
    parts = [
        ("Bed frame", WOOD, frame, "2.4 x 1.2 m frame, 0.3 m deep: reachable from both sides."),
        ("Soil mix", SOIL, soil, "Fill with a loose mix of soil and compost."),
        ("Plants (3 rows)", GREEN, merge(*plants), "Three rows 35 cm apart, plants 38 cm apart in the row."),
        ("Drip lines", (0.15, 0.15, 0.18, 1), merge(*drip), "One drip line beside each row."),
    ]
    write_glb(os.path.join(OUT, "raised_bed.glb"), "Raised bed crop layout", parts,
              "Raised bed with three planted rows and drip irrigation.")


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    plant_anatomy()
    cow_anatomy()
    fruit_tree()
    tractor()
    beehive()
    raised_bed()
