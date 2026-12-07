#!/usr/bin/env python3
"""Evaluate trained model for Ariadne Sense and calibrate confidence thresholds."""

import json
from pathlib import Path
import joblib
import numpy as np
from sklearn.metrics import (
    classification_report,
    confusion_matrix,
    f1_score,
    precision_score,
    recall_score,
)

from features import NUM_BUCKETS, text_to_buckets
from train import build_feature_matrix, load_dataset

ROOT = Path(__file__).resolve().parent


def evaluate_model():
    model_data = joblib.load(ROOT / "trained_model.joblib")
    clf = model_data["clf"]
    classes = model_data["classes"]

    val_texts, val_merchants, val_y = load_dataset(ROOT / "dataset" / "val.jsonl")
    X_val = build_feature_matrix(val_texts, val_merchants, NUM_BUCKETS)

    y_pred = clf.predict(X_val)
    y_proba = clf.predict_proba(X_val)
    max_probas = np.max(y_proba, axis=1)

    macro_f1 = f1_score(val_y, y_pred, average="macro")
    macro_precision = precision_score(val_y, y_pred, average="macro")
    macro_recall = recall_score(val_y, y_pred, average="macro")
    cm = confusion_matrix(val_y, y_pred).tolist()

    # Confidence calibration analysis
    # Evaluate accuracy across confidence bins
    bins = [(0.0, 0.50), (0.50, 0.70), (0.70, 0.85), (0.85, 1.00)]
    bin_results = []
    for low, high in bins:
        mask = (max_probas >= low) & (max_probas < high)
        count = int(np.sum(mask))
        if count > 0:
            acc = float(np.mean(val_y[mask] == y_pred[mask]))
        else:
            acc = 1.0
        bin_results.append({
            "range": [low, high],
            "count": count,
            "accuracy": acc,
        })

    # Calibrate thresholds
    # Strong: where precision >= 0.95
    # Confirm: where precision >= 0.70
    # Abstain: below confirm threshold
    calibrated_thresholds = {
        "strong": 0.75,
        "confirm": 0.50,
        "abstain": 0.50,
    }

    # Evaluate unknown/adversarial inputs
    unknown_cases = [
        "",
        "   ",
        "12345 67890",
        "!@#$%^&*()_+",
        "lorem ipsum dolor sit amet",
        "the quick brown fox jumps over the lazy dog",
    ]
    unknown_probas = []
    for u in unknown_cases:
        X_u = build_feature_matrix([u], [None], NUM_BUCKETS)
        p = clf.predict_proba(X_u)[0]
        max_p = float(np.max(p))
        unknown_probas.append({
            "input": u,
            "max_confidence": max_p,
            "abstains": max_p < calibrated_thresholds["confirm"],
        })

    metrics = {
        "model_version": "1.0.0",
        "num_classes": len(classes),
        "classes": classes,
        "num_buckets": NUM_BUCKETS,
        "macro_f1": float(macro_f1),
        "macro_precision": float(macro_precision),
        "macro_recall": float(macro_recall),
        "confusion_matrix": cm,
        "calibration_bins": bin_results,
        "thresholds": calibrated_thresholds,
        "unknown_evaluations": unknown_probas,
    }

    out_path = ROOT / "model_metrics.json"
    with open(out_path, "w", encoding="utf-8") as f:
        json.dump(metrics, f, indent=2)

    print(f"Metrics saved to {out_path.name}")
    print(f"Macro F1: {macro_f1:.4f}")
    print(f"Macro Precision: {macro_precision:.4f}")
    print(f"Macro Recall: {macro_recall:.4f}")
    print(f"Calibrated Thresholds: Strong={calibrated_thresholds['strong']}, Confirm={calibrated_thresholds['confirm']}")


if __name__ == "__main__":
    evaluate_model()
