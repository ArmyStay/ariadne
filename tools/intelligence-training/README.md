# Ariadne Sense: Intelligence Training Pipeline

This directory contains the dataset preparation, training, evaluation, and quantization export pipeline for **Ariadne Sense**, Ariadne's offline travel expense intelligence engine.

## Taxonomy

Ariadne Sense categorizes travel expenses into 8 primary categories:
1. **Food**: Dining, cafes, street food, restaurants, bakeries, bars.
2. **Transport**: Rideshare, trains, metro, buses, airlines, parking, fuel, tolls.
3. **Accommodation**: Hotels, hostels, apartments, resorts, tourist lodging taxes.
4. **Shopping**: Apparel, electronics, souvenirs, gifts, cosmetics, books.
5. **Groceries**: Supermarkets, convenience stores, snacks, water, produce.
6. **Activities**: Museum admission, attractions, tours, concert/theater tickets.
7. **Health**: Pharmacies, medical care, first-aid supplies, travel clinics.
8. **Other**: Laundry, SIM cards, currency exchange, luggage storage, fees.

## Feature Extraction Specification

- **Text Normalization**: Unicode NFKC normalization followed by locale-invariant lowercase.
- **Tokenizer**: Matches `[a-z0-9]+` word tokens.
- **N-Grams**:
  - Word unigrams prefixed with `w:`.
  - Character 3-, 4-, and 5-grams extracted over `_`-joined tokens, prefixed with `c:`.
- **Feature Hashing**: Unsigned 32-bit FNV-1a hash mapped into 65,536 buckets (`hash % 65536`).
- **Quantization**: Symmetric per-class INT8 quantization (`[-128, 127]`).
- **Scoring**: Dot-product accumulated in `Int32`, scaled by class scale and mapped to probabilities via Softmax.

## Reproducing Training

```bash
# 1. Generate dataset
python3 dataset/generate_dataset.py

# 2. Train model
python3 train.py

# 3. Evaluate & Calibrate Thresholds
python3 evaluate.py

# 4. Export Quantized Model
python3 export_model.py
```

## Model Artifacts

- `weights.bin`: 524,288 bytes (8 classes × 65,536 INT8 weights).
- `meta.json`: Quantization scales, zero points, feature spec hash, and calibrated thresholds.
- Total artifact size: ~0.50 MB (well below the 4.5 MB budget).
