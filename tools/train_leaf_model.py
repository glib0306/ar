"""Trains the bundled leaf-disease classifier (SRS acceptance criterion 8).

Data: PlantVillage, 39 classes (38 crop/disease classes plus "background without leaves"),
CC0 1.0 (Arun Pandian J. and Geetharamani G., Mendeley Data, doi:10.17632/tywbtsjrjv.1), read from
the Hugging Face copy DScomp380/plant_village (two parquet files).
Model: MobileNetV2 1.0/224 with ImageNet weights (Keras Applications, Apache-2.0), frozen, plus a new
39-class softmax head. Exported as TFLite with dynamic-range weight quantisation.

Usage: python tools/train_leaf_model.py <folder with the parquet files> <output folder>
Writes leaf_disease_v1.tflite, leaf_disease_v1.labels.txt and leaf_disease_v1.report.json.
"""
import io
import json
import os
import sys
import time

import numpy as np
import pyarrow.parquet as pq
import tensorflow as tf
from PIL import Image

SIZE = 224
SEED = 20261220


FIXES = {   # PlantVillage folder names with typos or run-together names
    "Corn: Cercospora leaf spot Gray leaf spot": "Corn: Cercospora leaf spot (gray leaf spot)",
    "Corn: Northern Leaf Blight": "Corn: Northern leaf blight",
    "Grape: Esca (Black Measles)": "Grape: Esca (black measles)",
    "Grape: Leaf blight (Isariopsis Leaf Spot)": "Grape: Leaf blight (Isariopsis leaf spot)",
    "Orange: Haunglongbing (Citrus greening)": "Orange: Huanglongbing (citrus greening)",
    "Tomato: Leaf Mold": "Tomato: Leaf mold",
    "Tomato: Spider mites Two-spotted spider mite": "Tomato: Spider mites (two-spotted spider mite)",
    "Tomato: Target Spot": "Tomato: Target spot",
    "Tomato: Tomato Yellow Leaf Curl Virus": "Tomato: Yellow leaf curl virus",
    "Tomato: Tomato mosaic virus": "Tomato: Mosaic virus",
}


def readable(raw):
    """'Tomato___Early_blight' -> 'Tomato: Early blight'."""
    text = _readable(raw)
    return FIXES.get(text, text)


def _readable(raw):
    if raw.startswith("Background"):
        return "No leaf (background)"
    crop, _, disease = raw.partition("___")
    crop = crop.replace("_(maize)", "").replace("_(including_sour)", "").replace(",_bell", " (bell)").replace("_", " ")
    disease = disease.replace("_", " ").strip()
    disease = disease[0].upper() + disease[1:] if disease else disease
    if disease.lower() == "healthy":
        disease = "Healthy"
    return "%s: %s" % (crop.strip(), disease)


def load(folder):
    images, labels, names = [], [], None
    for f in sorted(os.listdir(folder)):
        if not f.endswith(".parquet"):
            continue
        t = pq.read_table(os.path.join(folder, f))
        if names is None:
            meta = json.loads(t.schema.metadata[b"huggingface"])
            names = meta["info"]["features"]["label"]["names"]
        col = t.column("image").to_pylist()
        images += [c["bytes"] for c in col]
        labels += t.column("label").to_pylist()
    return images, np.array(labels), names


def decode(b):
    img = Image.open(io.BytesIO(b)).convert("RGB")
    w, h = img.size
    s = min(w, h)
    img = img.crop(((w - s) // 2, (h - s) // 2, (w - s) // 2 + s, (h - s) // 2 + s)).resize((SIZE, SIZE), Image.BILINEAR)
    return np.asarray(img, np.float32) / 127.5 - 1.0


def features(base, images, idx, batch=64):
    out = np.zeros((len(idx), 1280), np.float32)
    t0 = time.time()
    for s in range(0, len(idx), batch):
        x = np.stack([decode(images[i]) for i in idx[s:s + batch]])
        out[s:s + batch] = base.predict_on_batch(x)
        if s % (batch * 50) == 0:
            print("  features %d/%d  %.0f s" % (s, len(idx), time.time() - t0), flush=True)
    return out


def main():
    src, dst = sys.argv[1], sys.argv[2]
    os.makedirs(dst, exist_ok=True)
    images, labels, names = load(src)
    print("images", len(images), "classes", len(names), flush=True)

    rng = np.random.default_rng(SEED)
    train, val, test = [], [], []
    for c in range(len(names)):
        idx = np.where(labels == c)[0]
        rng.shuffle(idx)
        n_test = max(1, int(round(len(idx) * 0.1)))
        n_val = max(1, int(round(len(idx) * 0.1)))
        test += list(idx[:n_test])
        val += list(idx[n_test:n_test + n_val])
        train += list(idx[n_test + n_val:])
    train, val, test = (np.array(sorted(x)) for x in (train, val, test))

    base = tf.keras.applications.MobileNetV2(input_shape=(SIZE, SIZE, 3), include_top=False, weights="imagenet", pooling="avg")
    base.trainable = False
    cache = os.path.join(dst, "features.npz")
    if os.path.exists(cache):
        z = np.load(cache)
        ftr, fva, fte = z["tr"], z["va"], z["te"]
    else:
        ftr, fva, fte = (features(base, images, ix) for ix in (train, val, test))
        np.savez(cache, tr=ftr, va=fva, te=fte)

    tf.random.set_seed(SEED)
    head = tf.keras.Sequential([tf.keras.layers.Dropout(0.3, input_shape=(1280,)),
                                tf.keras.layers.Dense(len(names), activation="softmax", name="classes")])
    head.compile(optimizer=tf.keras.optimizers.Adam(1e-3), loss="sparse_categorical_crossentropy", metrics=["accuracy"])
    head.fit(ftr, labels[train], validation_data=(fva, labels[val]), epochs=40, batch_size=128, verbose=2,
             callbacks=[tf.keras.callbacks.EarlyStopping(patience=5, restore_best_weights=True)])
    test_acc = float(head.evaluate(fte, labels[test], verbose=0)[1])
    pred = head.predict(fte, verbose=0).argmax(1)
    per_class = {}
    for c, n in enumerate(names):
        m = labels[test] == c
        per_class[readable(n)] = {"test_images": int(m.sum()), "accuracy": round(float((pred[m] == c).mean()), 4)}
    print("test accuracy (Keras, float):", test_acc, flush=True)

    inp = tf.keras.Input((SIZE, SIZE, 3), name="image")
    full = tf.keras.Model(inp, head(base(inp, training=False)))
    conv = tf.lite.TFLiteConverter.from_keras_model(full)
    conv.optimizations = [tf.lite.Optimize.DEFAULT]
    tfl = conv.convert()
    model_path = os.path.join(dst, "leaf_disease_v1.tflite")
    open(model_path, "wb").write(tfl)

    # Check the exported model itself on part of the test set.
    it = tf.lite.Interpreter(model_content=tfl)
    it.allocate_tensors()
    i_in = it.get_input_details()[0]["index"]
    i_out = it.get_output_details()[0]["index"]
    sub = test[rng.permutation(len(test))[:2000]]
    ok = 0
    for i in sub:
        it.set_tensor(i_in, decode(images[i])[None])
        it.invoke()
        ok += int(it.get_tensor(i_out)[0].argmax() == labels[i])
    tfl_acc = ok / len(sub)
    print("test accuracy (TFLite, %d images): %.4f" % (len(sub), tfl_acc), flush=True)

    with open(os.path.join(dst, "leaf_disease_v1.labels.txt"), "w", encoding="utf-8") as f:
        for n in names:
            f.write(readable(n) + "\n")
    report = {
        "model": "AARIS leaf disease v1", "architecture": "MobileNetV2 1.0/224 (ImageNet, frozen) + softmax head",
        "input": "1x224x224x3 float32, RGB scaled to [-1, 1] (mean 127.5, std 127.5)",
        "classes": len(names), "train_images": int(len(train)), "validation_images": int(len(val)),
        "test_images": int(len(test)), "test_accuracy_keras": round(test_acc, 4),
        "test_accuracy_tflite_subset": round(tfl_acc, 4), "tflite_subset_size": int(len(sub)),
        "tflite_bytes": len(tfl), "per_class": per_class,
        "dataset": "PlantVillage (39 classes), CC0 1.0, Arun Pandian J. and Geetharamani G., Mendeley Data, "
                   "doi:10.17632/tywbtsjrjv.1",
        "caveat": "Photos are single leaves on plain backgrounds; accuracy on field photos is lower.",
    }
    json.dump(report, open(os.path.join(dst, "leaf_disease_v1.report.json"), "w"), indent=1)
    print(json.dumps({k: v for k, v in report.items() if k != "per_class"}, indent=1))


if __name__ == "__main__":
    main()
