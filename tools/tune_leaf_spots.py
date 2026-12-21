"""Checks the leaf-spot rule used by LeafAnalyzer.java on real PlantVillage photos.

Reports the discoloured share of the leaf for healthy and diseased tomato and potato leaves, so
the rule can be chosen to separate them. Usage: python tools/tune_leaf_spots.py <parquet folder>
"""
import io
import json
import os
import sys

import cv2
import numpy as np
import pyarrow.parquet as pq

PER_CLASS = 60
CLASSES = ["Tomato___healthy", "Tomato___Early_blight", "Tomato___Septoria_leaf_spot", "Tomato___Bacterial_spot",
           "Potato___healthy", "Potato___Early_blight", "Apple___healthy", "Apple___Apple_scab", "Grape___healthy",
           "Grape___Black_rot"]


def analyse(rgb, rule):
    hsv = cv2.cvtColor(rgb, cv2.COLOR_RGB2HSV)
    green = cv2.inRange(hsv, (30, 45, 35), (90, 255, 255))
    closed = cv2.morphologyEx(green, cv2.MORPH_CLOSE, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (15, 15)))
    cs, _ = cv2.findContours(closed, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE)
    total = rgb.shape[0] * rgb.shape[1]
    leaf = np.zeros(green.shape, np.uint8)
    cv2.drawContours(leaf, [c for c in cs if cv2.contourArea(c) >= total * 0.01], -1, 255, cv2.FILLED)
    lit = cv2.inRange(hsv, (0, 0, 25), (179, 255, 255))
    leaf = cv2.bitwise_and(leaf, lit)
    if rule == "not_green":
        spots = cv2.bitwise_and(leaf, cv2.bitwise_not(green))
    else:
        lo = cv2.inRange(hsv, (0, rule["s"], rule["v"]), (rule["h"], 255, 255))
        hi = cv2.inRange(hsv, (165, rule["s"], rule["v"]), (179, 255, 255))
        spots = cv2.bitwise_or(lo, hi)
        if rule.get("dark"):
            spots = cv2.bitwise_or(spots, cv2.inRange(hsv, (0, 0, 25), (179, 255, rule["dark"])))
        spots = cv2.bitwise_and(leaf, spots)
    spots = cv2.morphologyEx(spots, cv2.MORPH_OPEN, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (3, 3)))
    area = cv2.countNonZero(leaf)
    return 100.0 * cv2.countNonZero(spots) / area if area else float("nan")


def main():
    folder = sys.argv[1]
    f = os.path.join(folder, "train-00001-of-00002.parquet")
    names = json.loads(pq.read_schema(f).metadata[b"huggingface"])["info"]["features"]["label"]["names"]
    samples = {c: [] for c in CLASSES}
    for fn in sorted(os.listdir(folder)):
        if not fn.endswith(".parquet"):
            continue
        pf = pq.ParquetFile(os.path.join(folder, fn))
        for rg in range(pf.num_row_groups):
            tb = pf.read_row_group(rg, columns=["image", "label"])
            for img, lab in zip(tb.column("image").to_pylist(), tb.column("label").to_pylist()):
                n = names[lab]
                if n in samples and len(samples[n]) < PER_CLASS:
                    arr = cv2.imdecode(np.frombuffer(img["bytes"], np.uint8), cv2.IMREAD_COLOR)
                    samples[n].append(cv2.cvtColor(arr, cv2.COLOR_BGR2RGB))
            if all(len(v) >= PER_CLASS for v in samples.values()):
                break
    rules = {"hue<30 sat>=50": {"h": 30, "s": 50, "v": 40}}
    for d in (50, 60, 70, 80):
        rules["h30 s50 dark<%d" % d] = {"h": 30, "s": 50, "v": 40, "dark": d}
        rules["h28 s60 dark<%d" % d] = {"h": 28, "s": 60, "v": 40, "dark": d}
    print("%-20s" % "rule" + "".join("%11s" % c.split("___")[0][:6] + c.split("___")[1][:4] for c in CLASSES) + "  sep")
    for name, rule in rules.items():
        vals = {c: [analyse(im, rule) for im in samples[c]] for c in CLASSES}
        med = {c: np.nanmedian(v) for c, v in vals.items()}
        healthy = [np.nanpercentile(vals[c], 90) for c in CLASSES if "healthy" in c]
        sick = [np.nanmedian(vals[c]) for c in CLASSES if "healthy" not in c]
        print("%-20s" % name + "".join("%11.1f" % med[c] for c in CLASSES) + "  %.1f/%.1f" % (max(healthy), min(sick)))


if __name__ == "__main__":
    main()
