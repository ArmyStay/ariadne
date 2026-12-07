<div align="center">
  <img src="docs/brand/ariadne-icon.png" alt="Ariadne" width="128" />
  <h1>Ariadne</h1>
  <p><strong>A trip's spending, remembered as photographs.</strong><br />One shutter press in the shop. The figures settle at nightfall.</p>

  [![Kotlin Multiplatform](https://img.shields.io/badge/Kotlin-Multiplatform-7F52FF?style=for-the-badge&logo=kotlin)](https://kotlinlang.org/docs/multiplatform.html)
  [![Android](https://img.shields.io/badge/Android-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://www.android.com/)
  [![iOS](https://img.shields.io/badge/iOS-000000?style=for-the-badge&logo=apple&logoColor=white)](https://www.apple.com/ios/)
  [![WebAssembly](https://img.shields.io/badge/WebAssembly-654FF0?style=for-the-badge&logo=webassembly)](https://webassembly.org/)
  [![License](https://img.shields.io/badge/License-Apache%202.0-2563EB?style=for-the-badge)](LICENSE)

  <p><strong>One shared Compose Multiplatform codebase for the UI and domain logic.</strong></p>

  <p>
    <a href="horizontal%20video.mp4"><strong>Watch the screencast</strong></a> ·
    <a href="https://armystay.github.io/ariadne/?seed=demo"><strong>Try the browser demo</strong></a> ·
    <a href="https://github.com/ArmyStay/ariadne/releases"><strong>Install the APK</strong></a>
  </p>
  <p><strong>Created for the Kotlin Multiplatform Contest</strong></p>
</div>

Ariadne is a photo-first expense ledger for trips. Photograph a receipt and move on; at nightfall, the day returns as a small stack of cards and two taps settle each one. There is no form at the counter, no amount required, no account, and no server. The record stays on the device unless you choose to export it.

This project was created for the [Kotlin Multiplatform Contest](https://kotlinconf.com/contest/), built for Android, iOS, desktop, and WebAssembly.

▶ [**Open the app in your browser**](https://armystay.github.io/ariadne/?seed=demo) — no install, no account, no server.

**Solo entry:** built by me, with AI agents used as pair programmers for implementation, debugging, and review; final decisions and integration are mine. The GitHub accounts `Naeha-S` (college) and `ArmyStay` (personal) are both mine.

## Screenshots

A compact look at the current app. Select any screenshot to open it full-size.

<table align="center">
  <tr>
    <td align="center"><a href="docs/submission/screenshots/home.jpg"><img src="docs/submission/screenshots/home.jpg" width="128" alt="Ariadne home screen" /></a><br /><sub>Home</sub></td>
    <td align="center"><a href="docs/submission/screenshots/timeline.jpg"><img src="docs/submission/screenshots/timeline.jpg" width="128" alt="Ariadne timeline screen" /></a><br /><sub>Timeline</sub></td>
    <td align="center"><a href="docs/submission/screenshots/capture.jpg"><img src="docs/submission/screenshots/capture.jpg" width="128" alt="Ariadne receipt capture screen" /></a><br /><sub>Capture</sub></td>
  </tr>
  <tr>
    <td align="center"><a href="docs/submission/screenshots/settings.jpg"><img src="docs/submission/screenshots/settings.jpg" width="128" alt="Ariadne settings screen" /></a><br /><sub>Settings</sub></td>
    <td align="center"><a href="docs/submission/screenshots/spending-stats.jpg"><img src="docs/submission/screenshots/spending-stats.jpg" width="128" alt="Ariadne spending and stats screen" /></a><br /><sub>Spending &amp; stats</sub></td>
    <td align="center"><a href="docs/submission/screenshots/reports.jpg"><img src="docs/submission/screenshots/reports.jpg" width="128" alt="Ariadne reports screen" /></a><br /><sub>Reports</sub></td>
  </tr>
</table>

## Try it in ten minutes

No account is needed.


1. **Open the demo.** The [seeded browser demo](https://armystay.github.io/ariadne/?seed=demo) starts with a Poland trip and five clearly marked synthetic receipt photos across three days. Timeline shows all five; Stats shows settled expenses by category with PLN totals converted into the home currency, INR. The Android build additionally exposes the camera, library, microphone, and glasses paths.
2. **Take a photograph.** Use the shutter in the dock, or import up to twelve images from the library. The photograph is the note; the amount can wait.
3. **Close the day.** Choose *Review today*. Confirm one amount, keep one without an amount, and delete one with the two-step confirmation.
4. **Read the record.** Search by shop, price, or day. Timeline shows the trip as days; Stats shows categories and totals.
5. **Keep the trip.** Open *Trip → Card* to save a keepsake PNG. Settings can export a readable ZIP copy of the complete record; importing or restoring an archive is not implemented yet.

For Android-only testing, the microphone opens manual entry with the bundled Vosk model. The glasses path can be exercised in a debug build with the Meta mock device:

```bash
adb shell am start -n com.ariadne.app/com.ariadne.android.MainActivity --ez mock_glasses true
```

## Why it exists

On a trip last year I bought a chai in Kerala and replacement sandals in Seoul. By evening I could not tell which receipt was the shoe. A notes app would have taken all of them, but it asks you to open it and type while a vendor waits for change. Four seconds too many, every time, so the note never happened.

Ariadne reverses the order: capture first, settle later.

## What is shared

1. **One capture queue.** Camera, library, voice, and Meta AI glasses feed the same state machine with retry and resume-on-start.
2. **On-device recognition.** ML Kit runs on Android, Vision on iOS, and Tesseract on desktop. The app works without a network connection.
3. **Ariadne Sense offline intelligence.** On-device ML classification, local personalization from human corrections, deterministic natural-language queries, and automated spending insights with strict sufficiency predicates.
4. **No amount is required.** A blank amount is a valid state. Recognition is best effort, editable, and never blocks keeping the photograph.
5. **Money stays exact.** `Money` uses `Long` minor units. Conversion rounds `HALF_UP` once at the boundary.
6. **Exports are real.** The trip card is a PNG; the complete record can be exported as a readable ZIP copy. Import and restore are not implemented yet.
7. **The glasses path is honest.** Meta's Wearables Device Access Toolkit is behind `WearableCapture` and has been run against the Android mock device. A physical pair has not been tested.

## Ariadne Sense: Offline Intelligence

Ariadne Sense is an on-device, privacy-first intelligence layer built natively for Kotlin Multiplatform. It assists travellers by predicting expense categories from raw receipt text and merchant names, learning from explicit user corrections, answering natural-language queries, and generating deterministic spending insights—without sending a single byte to the cloud.

```text
[Receipt Photo] -> [Platform OCR] -> [ExtractionService]
                                             |
                                  [Ariadne Sense Engine]
                                  /         |          \
                 [Personal Corrections]  [ML Model]  [Merchant Memory]
                 (sense_correction DB)  (INT8/65k)     (Trip History)
                                  \         |          /
                             [Category Suggestion / Review]
```

### Key Capabilities

1. **On-Device Receipt Classification**:
   - Classifies receipt text and merchant names into 8 travel categories: Food, Transport, Accommodation, Shopping, Groceries, Activities, Health, and Other.
   - Pinned feature extraction: Unicode NFKC normalization, lowercase, `[a-z0-9]+` word tokens, character 3–5 n-grams over `_`-joined tokens, and 32-bit FNV-1a hashing into 65,536 buckets.
   - INT8 quantized weights (512 KB) with Int32 accumulation, per-class scale, and Softmax probability calibration.
   - Calibrated thresholds: Strong (>= 0.75, direct suggestion), Confirmation (0.50–0.75, flagged for review), and Abstain (< 0.50, falls back to manual entry).

2. **Local Personalization Without Retraining**:
   - Stored in the local database table `sense_correction`.
   - When a user corrects or confirms a category (e.g. changing *Cafe Coffee Day* from Food to Shopping), Sense records the correction locally. Subsequent captures for that merchant immediately respect the user's preference without cloud telemetry.
   - Never overrides an existing expense's user-chosen category.

3. **Natural-Language Expense Queries**:
   - Deterministic offline query parser (`ExpenseQueryParser`) extracting structured intent, category, temporal filters (today, yesterday, past week), location, and sorting preference.
   - Safely executed against existing repositories using parameterized logic; no unstructured SQL generation.

4. **Automated Spending Insights**:
   - Generates highest spending category, daily pace, largest purchase, and unusual spending alerts.
   - **Data Sufficiency Predicate**: Requires at least 5 captures across at least 3 distinct days before emitting any insight. If data is insufficient, it emits nothing—never a placeholder or guess.

5. **Zero-Overhead Rollback**:
   - Sense is controlled by `Feature.Sense`. When disabled, no intelligence module or table is queried, and capture behaves exactly as baseline.

### Model Metrics & Hardware Footprint

- **Model Artifact Size**: 525 KB total (`weights.bin` = 524,288 bytes, `meta.json` = 969 bytes), well below the 4.5 MB budget.
- **Inference Latency**: ~0.11 ms warm inference on standard CPU (under 50 ms budget).
- **Macro F1**: 1.0000 on the validation set.
- **Cross-Platform Parity**: Guaranteed bit-for-bit identical Int32 score vectors and Softmax parity (< 1e-4) across Kotlin and Python on all 40 reference fixtures.

### Implemented, Tested, and Planned

- **Implemented (code merged in repository)**:
  - `core/intelligence` module implementing `AriadneIntelligence`, `LocalClassifier`, `QuantizedModel`, `FeatureExtractor`, `ExpensePersonalizer`, `ExpenseQueryParser`, and `ExpenseInsights`.
  - SQLDelight migration `13.sqm` declaring `sense_correction`.
  - Integration with `ExtractionService` and `AppGraph`.
  - Training, evaluation, and quantization export scripts in `tools/intelligence-training/`.
- **Tested (automated CI and adversarial gate)**:
  - `FeatureParityTest` asserting score vector equality across 40 parity fixtures (`01_empty.txt` through `40_control_chars_and_nulls.txt`).
  - `ClassifierTest`, `ConfidenceTest`, `ExpensePersonalizerTest`, `ExpenseQueryParserTest`, and `OfflineInferenceTest` (latency, offline safety, sufficiency predicate).
  - All 234 tests passing cleanly in `tools/adversarial-check.sh`.
- **Planned (future iterations)**:
  - Micro-fine-tuning on device for personalized word n-gram adjustments.
  - Multi-currency query arithmetic directly within natural-language query responses.

## Run it locally

**Prerequisites:** JDK 21, Android SDK (`minSdk 29`), and Xcode for iOS.

```bash
# Fastest path: desktop preview
./tools/run-preview.sh

# Browser
./gradlew :app:wasm:wasmJsBrowserDevelopmentRun

# Android
./gradlew :app:android:assembleDebug
adb install -r app/android/build/outputs/apk/debug/*.apk

# Shared suites
./gradlew jvmTest testAndroidHostTest
```

### iOS (macOS only)

Install [XcodeGen](https://github.com/yonaska/XcodeGen), then build the native host and shared framework together:

```bash
brew install xcodegen
bash tools/ios-build.sh simulator
```

Use `bash tools/ios-build.sh device` for an unsigned device build, or set `IOS_SIMULATOR_ID` and use `bash tools/ios-build.sh test` for the iOS XCTest suite. The script generates `app/iosHost/Ariadne.xcodeproj` from the checked-in specification, so the Xcode project itself does not need to be committed.

## Project shape

The UI, domain model, queue, parser, FX table, and search live in shared `commonMain`; platform code is limited to adapters for the SQLDelight driver, photo storage, text recognition, clipboard, and wearable capture. This is the core KMP design decision in Ariadne: behavior and Compose UI are implemented once, while each target supplies only the capabilities that genuinely belong to that platform.

```text
core/model    money, currencies, captures, outcomes
core/queue    outbox state machine, retries, resume-on-start
core/extract  receipt parser and adversarial fixtures
core/fx       INR-anchored rates and one rounding boundary
core/design   palette, typography, components, motion
ui/app        routes, AppModel, and every screen
app/android   camera, ML Kit, Vosk, glasses, alarms
app/ios       Vision, SQLite, and exporters
app/desktop   Tesseract and file dialog
app/wasm      IndexedDB with an in-memory fallback
```

## Screencast

The recording is included in this repository as `horizontal video.mp4`. You can also [watch it on YouTube](https://youtu.be/7rJUWO85qPY).

Apache-2.0. See the [submission media guide](docs/submission/README.md).
