#!/usr/bin/env python3
"""Train multinomial logistic regression classifier for Ariadne Sense."""

import json
from pathlib import Path
import joblib
import numpy as np
from scipy.sparse import csr_matrix
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import classification_report, f1_score

from features import NUM_BUCKETS, SPEC_HASH, text_to_buckets

ROOT = Path(__file__).resolve().parent

CATEGORIES = [
    "Food",
    "Transport",
    "Accommodation",
    "Shopping",
    "Groceries",
    "Activities",
    "Health",
    "Other",
]


def load_dataset(path: Path):
    texts = []
    merchants = []
    labels = []
    with open(path, "r", encoding="utf-8") as f:
        for line in f:
            if not line.strip():
                continue
            item = json.loads(line)
            texts.append(item.get("text", ""))
            merchants.append(item.get("merchant", None))
            labels.append(CATEGORIES.index(item["category"]))
    return texts, merchants, np.array(labels, dtype=np.int32)


def build_feature_matrix(texts, merchants, num_buckets=NUM_BUCKETS):
    """Build a CSR sparse matrix from raw texts using hashed features."""
    rows = []
    cols = []
    data = []
    for row_idx, (text, merchant) in enumerate(zip(texts, merchants)):
        buckets = text_to_buckets(text, merchant, num_buckets)
        # count occurrences per bucket
        bucket_counts = {}
        for b in buckets:
            bucket_counts[b] = bucket_counts.get(b, 0) + 1
        for b, count in bucket_counts.items():
            rows.append(row_idx)
            cols.append(b)
            data.append(count)

    n_samples = len(texts)
    return csr_matrix((data, (rows, cols)), shape=(n_samples, num_buckets), dtype=np.float32)


def main():
    print("Loading datasets...")
    train_texts, train_merchants, train_y = load_dataset(ROOT / "dataset" / "train.jsonl")
    val_texts, val_merchants, val_y = load_dataset(ROOT / "dataset" / "val.jsonl")

    print(f"Building feature matrices (num_buckets={NUM_BUCKETS})...")
    X_train = build_feature_matrix(train_texts, train_merchants, NUM_BUCKETS)
    X_val = build_feature_matrix(val_texts, val_merchants, NUM_BUCKETS)

    print("Training Logistic Regression (multinomial, C=1.0)...")
    clf = LogisticRegression(
        C=1.0,
        max_iter=300,
        solver="lbfgs",
        random_state=42,
    )
    clf.fit(X_train, train_y)

    val_pred = clf.predict(X_val)
    macro_f1 = f1_score(val_y, val_pred, average="macro")
    print(f"Validation Macro F1: {macro_f1:.4f}")
    print("\nClassification Report:")
    print(classification_report(val_y, val_pred, target_names=CATEGORIES))

    out_file = ROOT / "trained_model.joblib"
    joblib.dump({
        "clf": clf,
        "classes": CATEGORIES,
        "spec_hash": SPEC_HASH,
        "num_buckets": NUM_BUCKETS,
        "macro_f1": float(macro_f1),
    }, out_file)
    print(f"Saved trained model to {out_file.name}")


if __name__ == "__main__":
    main()
