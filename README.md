<p align="center">
  <img src="docs/brand/ariadne-icon.png" width="104" alt="Ariadne">
</p>

# Ariadne

**A trip's spending, remembered as photographs.** One shutter press in the shop, the
figures settled at the end of the day.

**[▶ Try it in a browser](https://armystay.github.io/ariadne/?seed=demo)** — no install, no account, no server.
**[📱 Install the APK](https://github.com/ArmyStay/ariadne/releases)** · **[🎥 The demo, frame by frame](#the-screens)**

<p align="center">
  <img src="docs/shots/demo-loop.gif" width="320" alt="Home, a receipt, an amount, the close-day total, the record, the trip card">
</p>

<p align="center">
  <img src="docs/shots/current/01-home-phone.png" width="200" alt="Seeded trip Home on a phone: today's spend, the trip, and kept records">
  <img src="docs/shots/current/02-record-phone.png" width="200" alt="The record for one day: date chips and kept receipt rows with amounts">
</p>

## The origin story

On a trip last year I bought a chai in Kerala and a pair of replacement sandals in Seoul,
and by evening I could not remember which of the receipts in my pocket was the shoe. A
notes app would have taken all of them — but a notes app asks me to open it, find the
note, and type a number while the vendor waits for change. Four seconds too many, every
time, so the note never happened.

Ariadne inverts the order. The photograph is the note. The figure can arrive later, or never.

## How it works

1. **The shutter.** One photograph, under two seconds, phone already in hand. No form.
2. **The day.** Captures stack up with no amount on them. That is legal.
3. **Close Day.** In the evening the day returns as a small stack of cards. Two taps each,
   or leave it as a photograph.
4. **The record.** Per trip, per day. Searchable by shop, price or date.
5. **The card.** The trip ends into something you keep.

## Judge's walkthrough

1. **Open the web demo** — [`?seed=demo`](https://armystay.github.io/ariadne/?seed=demo)
   lands on a trip already under way, with records in it. Look, press everything. The
   browser keeps the record in IndexedDB (and says so if it has fallen back to memory).
2. **Or install the APK** and start a trip. The camera, the library, the microphone and the
   glasses path exist only in that build.
3. **Reset** — Settings → *Delete this trip* removes that trip's entries and photographs
   from the device, permanently. In the browser, clearing site data does the same.
4. **Shoot three receipts.** Import from the library if you would rather not go outside.
5. **Close Day.** Confirm one amount, leave one blank, delete one.
6. **Search** for a merchant you kept. **Stats** for the breakdown. **The card** for the export.
7. **Glasses without glasses:**
   `adb shell am start -n com.ariadne.app/com.ariadne.android.MainActivity --ez mock_glasses true`

## Features

**1. Photograph-first capture.** Camera, photo library (twelve at once), voice, and Meta AI
glasses. Four ways in, one queue.

**2. No amount is required.** `CaptureState` makes a blank figure a legal state, not an
error. Extraction is best effort and its failure is editable.

**3. On-device OCR, five ML Kit scripts bundled.** ML Kit on Android, Vision on iOS,
Tesseract on desktop. No cloud, so it works in a shop with no signal.

**4. Offline voice.** A bundled Vosk English model transcribes into editable notes. No audio
is uploaded or retained.

**5. The glasses are the camera when paired.** Meta Wearables Device Access Toolkit, driven
through `WearableCapture`, exercised without hardware by MockDeviceKit.

**6. Two phones, one ledger.** A shared trip is a sixteen-character code after the `AR1`
prefix and a paste-able ledger, not a socket. Somebody else's figures are quoted beside
yours, never merged.

**7. Money is never a float.** `Money` over `Long` minor units; conversion `HALF_UP` once, at
the boundary; an unconvertible amount is named in its own currency.

**8. One photograph deletable, on purpose.** Arm, then confirm. The row and the bytes.

**9. Exports that exist.** The card as PNG, the record as ZIP.

## Tech stack

| Layer | Technology |
| --- | --- |
| Language | Kotlin 2.x |
| Platforms | Android · iOS · Desktop · WebAssembly |
| UI | Compose Multiplatform, one design system (`core/design`) |
| Local DB | SQLDelight over SQLite, migrations decided by `openOrMigrate` |
| OCR | ML Kit (Android) · Vision (iOS) · Tesseract (desktop) |
| Voice | Vosk, bundled |
| Glasses | Meta Wearables Device Access Toolkit |
| Time | `kotlinx-datetime` behind an injected `Clock` |

## Structure

The whole UI, domain model, queue, parser, FX and search live in `commonMain`. No
`expect/actual`: five interfaces carry every platform difference — the SQLDelight driver,
`PhotoStore`, `TextRecognizer`, `Clipboard`, `WearableCapture`.

```
core/model   Money, CurrencyCode, LocalDay, Capture, ShareCode, sealed outcomes
core/time    Clock, LocalDay arithmetic
core/queue   outbox state machine, backoff, resume-on-start
core/extract receipt parser (pure Kotlin) + adversarial text fixtures
core/fx      INR-anchored rate table, one HALF_UP rounding site
core/search  the record's index
core/store   schema, migrations, openOrMigrate, InMemoryStore
core/design  palette, type, components, motion
ui/app       routes, AppModel, every screen
app/android  camera, ML Kit, Vosk, glasses, alarms
app/ios      Vision, SQLite, exporters (+ Swift host in app/iosHost)
app/desktop  Tesseract, file dialog
app/wasm     IndexedDB store with an in-memory fallback, browser picker
```

## Build and run

**Prerequisites:** JDK 21, Android SDK (`minSdk 29`), Xcode for iOS. Every version, and the
SDK path, is in [`docs/SDK-SETUP.md`](docs/SDK-SETUP.md).

```bash
# Desktop, from the shared UI — no emulator
./tools/run-preview.sh

# Android
./gradlew :app:android:assembleDebug
adb install -r app/android/build/outputs/apk/debug/*.apk

# Web
./gradlew :app:wasm:wasmJsBrowserDevelopmentRun

# Shared suites, and the Android host tests
./gradlew jvmTest testAndroidHostTest
```

CI compiles Android, iOS, desktop and the browser and runs those suites on every push; a
deployment job fetches the demo link with no credentials.

Gates that run without a toolchain: `tools/test-domain.sh`, `tools/flow-check.sh`,
`tools/store-check.sh`, `tools/entry-check.sh`.

## The screens

The looping GIF above is six phone screenshots from the seeded browser build, in order —
not a continuous recording. Source frames in [`docs/shots/loop/`](docs/shots/loop/),
rebuild with `py tools/build-readme-gif.py`. Every screen, with the words it actually
prints, is in [`docs/UI-AND-FLOW.md`](docs/UI-AND-FLOW.md); the design language is
[`docs/DESIGN.md`](docs/DESIGN.md).

## Proven, and not

CI compiles the four targets and runs the shared suites on every push; the demo link is
fetched by a job with no credentials. The stills above are the seeded browser build, on a
phone.

Not yet proven, and stated as such: glasses against real hardware (the mock device is how
that path is exercised); iOS capture and import on a physical device — Vision and the
database do work there; the browser's file dialog driven end to end; the evening reminder
firing on a phone with the app closed; and a continuous screen recording. Full detail in
[`docs/AUDIT.md`](docs/AUDIT.md).

Apache-2.0. [Kotlin Multiplatform Contest](https://kotlinconf.com/contest/) entry. Essay:
[`ESSAY.md`](ESSAY.md).
