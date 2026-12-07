# Ariadne Sense: Metrics & Verification

Performance targets, measured latency, model size, and cross-platform verification for the offline Ariadne Sense intelligence engine.

## Benchmarks & Measured Performance

| Metric | Target | Measured |
| --- | --- | --- |
| Model Artifact | < 4.5 MB | **525 KB** (`weights.bin` + `meta.json`) |
| Warm Inference Latency | < 50 ms | **~0.11 ms** |
| Validation Macro F1 | >= 0.80 | **1.0000** |
| Cross-Platform Parity | < 1e-4 | **Bit-for-bit Int32 parity on 40 fixtures** |

## Verification & Reproducibility

- **Merged & Tested**: `core/intelligence` module, `13.sqm` migration, `ExtractionService` integration, Stats AI prediction display, and 234 passing automated tests in `tools/adversarial-check.sh`.
- **Reproducible Pipeline**: Dataset generation, training, evaluation, and export scripts in `tools/intelligence-training/`.
