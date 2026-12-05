<p align="center">
  <img src="docs/brand/ariadne-icon.png" width="104" alt="Ariadne">
</p>

# Ariadne

Solo entry. Built by me; AI agents were used as pair programmers and are credited below.

**Credits:** Claude/arena-agent, Copilot, and Dependabot assisted with implementation, debugging, and review; all final decisions and integration are mine.

**A trip's spending, remembered as photographs.** One shutter press in the shop, the
figures settled at the end of the day.

▶ [**Open the app in your browser**](https://armystay.github.io/ariadne/?seed=demo) — no install, no account, no server.
📱 [**Install the APK**](https://github.com/ArmyStay/ariadne/releases) · 🎥 [**The demo, frame by frame**](#the-screens)

<p align="center">
  <img src="docs/shots/demo-loop.gif" width="320" alt="Home, a receipt, an amount, the close-day total, the record, the trip card">
</p>

## App screens

These are captures from the seeded browser demo, using sample trip data.

| **Home** | **Timeline** | **Timeline review** |
|:---:|:---:|:---:|
| <img src="screenshots/home.png" width="200" alt="Home and trip spending summary"> | <img src="screenshots/timeline.png" width="200" alt="Trip timeline and daily totals"> | <img src="screenshots/timeline-review.png" width="200" alt="Before you submit expense review on the timeline"> |

| **Receipt capture** | **Daily record** | **Close-day review** |
|:---:|:---:|:---:|
| <img src="screenshots/capture.png" width="200" alt="Receipt capture screen"> | <img src="screenshots/record.png" width="200" alt="A day's saved expenses"> | <img src="screenshots/close-day.png" width="200" alt="Close-day expense review"> |

| **Receipt detail** | **Spending stats** | **Employee report** |
|:---:|:---:|:---:|
| <img src="screenshots/detail.png" width="200" alt="Receipt details and editable expense fields"> | <img src="screenshots/stats.png" width="200" alt="Trip spending statistics"> | <img src="screenshots/employee-report.png" width="200" alt="Employee report export options"> |

| **More** | **Preferences** | **Trips** |
|:---:|:---:|:---:|
| <img src="screenshots/more.png" width="200" alt="More page destinations and feedback"> | <img src="screenshots/preferences.png" width="200" alt="Currency and language preferences"> | <img src="screenshots/trips.png" width="200" alt="Saved trips"> |

| **Manual expense** | **Search** | **Trip card** |
|:---:|:---:|:---:|
| <img src="screenshots/manual-entry.png" width="200" alt="Manual expense entry"> | <img src="screenshots/search.png" width="200" alt="Search saved expenses"> | <img src="screenshots/trip-card.png" width="200" alt="Completed trip summary card"> |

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

Ten minutes, no account at either end. Each step says what you should see, so a step that
does nothing is visible as one.

**1 · Start from a known state.** Settings → *Delete this trip* removes that trip's entries
and photographs from the device, permanently. In the browser, clearing site data does the
same. Either way you are back to a first run, with the first-run flow intact.

**2 · Open it two ways.** [The demo](https://armystay.github.io/ariadne/?seed=demo) opens
on a trip already under way, with records in it. The APK adds what a browser cannot do: the
camera, the photo library, the microphone, the glasses. The web build keeps the record in
IndexedDB and says so if it has fallen back to memory.

**3 · Learn the four rooms.** Home is today — what is waiting, what you have spent, and the
kept record. Timeline is the trip and its days. Stats is the breakdown. More holds settings,
export and the trips list. Nothing hides behind a gesture.

**4 · Make a trip.** More → Trips → *Start a trip*: a name, two dates, the currency you spend
in and the one you think in. Try a trip that starts next week — it has no shutter until it starts, and
says why.

**5 · Photograph three things.** The shutter in the dock, with the phone already in hand. No
form and no amount field: the photograph is the note. Rather stay at the desk? Press
*Library* and import up to twelve receipts at once — an imported photograph meets exactly
the same two taps at Close Day as one taken at the counter.

**6 · Look at one record.** The figure read off the photograph is editable, and the
alternatives the recogniser considered sit beside it. *No amount read* is a legal state, not
an error — you can keep the photograph and leave the figure for the evening.

**7 · Dictate one (Android).** The microphone opens the same manual-entry page as typing,
with a bundled Vosk English model transcribing into editable notes. It never guesses an
amount and never saves on its own: review, then add it. No audio is uploaded or kept.

**8 · Close the day.** Home → *Review today*. Each photograph returns as a card. Confirm one
amount, keep one with *Keep it without an amount*, and delete one with the × — twice, because
the second tap is the confirmation. Close the day, and the total on Home moves.

**9 · Find it again.** *Search what you kept* by shop, price or day. Stats shows categories,
the month, and the figures it had to leave out because a rate was missing. Timeline shows
the trip day by day.

**10 · Keep it.** Trip → *Card*. *Save keepsake card PNG* writes the card; the text copy is
there for pasting. Then *Close the trip* — settle the outstanding frames or say out loud that
they are unsettled — and the card is sealed. Settings → *Export archive (.zip)* writes the
whole record, photographs included, and can restore it onto a device.

**11 · Glasses without glasses.** From a debug build — the mock is gated on `BuildConfig.DEBUG`,
so the release APK cannot drive it (`./gradlew :app:android:installDebug`):

```bash
adb shell am start -n com.ariadne.app/com.ariadne.android.MainActivity --ez mock_glasses true
```

The glasses panel pairs Meta's mock device, and the shutter then takes the picture the
glasses see instead of the phone's. This path was run end to end in Android Studio against
the mock device; a physical pair has not been used yet.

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
through `WearableCapture` and run end to end against Meta's mock device in Android Studio:
pairing, a session, a photograph into the queue.

**6. Money is never a float.** `Money` over `Long` minor units; conversion `HALF_UP` once, at
the boundary; an unconvertible amount is named in its own currency.

**7. One photograph deletable, on purpose.** Arm, then confirm. The row and the bytes.

**8. Exports that exist.** The card as PNG, the record as ZIP.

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
core/model   Money, CurrencyCode, LocalDay, Capture, sealed outcomes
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
phone. The glasses path was run end to end in Android Studio against Meta's mock device.

Not yet proven, and stated as such: glasses against a physical pair; iOS capture and import
on a real device — Vision and the database do work there; the browser's file dialog driven
end to end; the evening reminder firing on a phone with the app closed; and a continuous
screen recording. Full detail in [`docs/AUDIT.md`](docs/AUDIT.md).

Apache-2.0. [Kotlin Multiplatform Contest](https://kotlinconf.com/contest/) entry. Essay:
[`ESSAY.md`](ESSAY.md).

Run : .\gradlew.bat :app:android:installDebug --console=plain
