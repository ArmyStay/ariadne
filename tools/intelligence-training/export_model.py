#!/usr/bin/env python3
"""Export quantized INT8 model and metadata for Ariadne Sense."""

import json
from pathlib import Path
import sys
import joblib
import numpy as np

from features import NUM_BUCKETS, SPEC_HASH

ROOT = Path(__file__).resolve().parent
PROJECT_ROOT = ROOT.parents[1]

MAX_EXPORT_BYTES = int(4.5 * 1024 * 1024)  # 4.5 MB strict limit
MAX_CLASSES = 12
MIN_CLASSES = 8


def quantize_and_export():
    trained_file = ROOT / "trained_model.joblib"
    if not trained_file.exists():
        print(f"Error: {trained_file} does not exist. Run train.py first.", file=sys.stderr)
        sys.exit(1)

    data = joblib.load(trained_file)
    clf = data["clf"]
    classes = data["classes"]
    num_classes = len(classes)

    # Budget validations
    if num_classes < MIN_CLASSES or num_classes > MAX_CLASSES:
        print(f"Error: num_classes={num_classes} outside allowed range [{MIN_CLASSES}, {MAX_CLASSES}]", file=sys.stderr)
        sys.exit(1)

    if clf.coef_.shape[1] != NUM_BUCKETS:
        print(f"Error: num_buckets={clf.coef_.shape[1]} != {NUM_BUCKETS}", file=sys.stderr)
        sys.exit(1)

    # Symmetric INT8 quantization per class
    # W_int8 in [-128, 127]
    raw_weights = clf.coef_  # shape: (num_classes, NUM_BUCKETS)
    raw_intercept = clf.intercept_  # shape: (num_classes,)

    scales = []
    zero_points = []
    bias_ints = []
    quantized_weights = np.zeros((num_classes, NUM_BUCKETS), dtype=np.int8)

    for c in range(num_classes):
        w_row = raw_weights[c]
        max_abs = float(np.max(np.abs(w_row)))
        scale = max_abs / 127.0 if max_abs > 0 else 1.0
        zp = 0
        w_int = np.clip(np.round(w_row / scale), -128, 127).astype(np.int8)
        b_int = int(np.round(raw_intercept[c] / scale))

        scales.append(scale)
        zero_points.append(zp)
        bias_ints.append(b_int)
        quantized_weights[c] = w_int

    # Flat binary serialization: row-major int8 bytes
    weights_bytes = quantized_weights.tobytes()

    # Load calibrated thresholds from model_metrics.json if present
    metrics_path = ROOT / "model_metrics.json"
    thresholds = {"strong": 0.75, "confirm": 0.50, "abstain": 0.50}
    if metrics_path.exists():
        with open(metrics_path, "r", encoding="utf-8") as f:
            m = json.load(f)
            thresholds = m.get("thresholds", thresholds)

    meta = {
        "version": "1.0.0",
        "feature_spec_hash": SPEC_HASH,
        "num_classes": num_classes,
        "num_buckets": NUM_BUCKETS,
        "classes": classes,
        "scales": scales,
        "zero_points": zero_points,
        "biases": raw_intercept.tolist(),
        "bias_ints": bias_ints,
        "thresholds": thresholds,
    }

    meta_json = json.dumps(meta, indent=2)
    meta_bytes = meta_json.encode("utf-8")

    total_bytes = len(weights_bytes) + len(meta_bytes)
    print(f"Model artifact size: weights={len(weights_bytes)} bytes, meta={len(meta_bytes)} bytes, total={total_bytes} bytes ({total_bytes / (1024*1024):.2f} MB)")

    if total_bytes > MAX_EXPORT_BYTES:
        print(f"Error: Model artifact ({total_bytes} bytes) exceeds limit ({MAX_EXPORT_BYTES} bytes)!", file=sys.stderr)
        sys.exit(1)

    # Export destinations
    destinations = [
        ROOT / "exported",
        PROJECT_ROOT / "core" / "intelligence" / "src" / "commonMain" / "resources" / "sense",
        PROJECT_ROOT / "app" / "android" / "src" / "main" / "assets" / "sense",
    ]

    for dest in destinations:
        dest.mkdir(parents=True, exist_ok=True)
        (dest / "weights.bin").write_bytes(weights_bytes)
        (dest / "meta.json").write_bytes(meta_bytes)
        print(f"Exported to {dest}")

    print("Model export succeeded within budget.")


if __name__ == "__main__":
    quantize_and_export()
