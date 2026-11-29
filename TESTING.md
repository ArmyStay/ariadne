# Testing Ariadne

Three ways, ordered by how little you have to install. None of them need an
Apple developer account, an emulator, or a network connection.

> **Workspace note:** Android OCR is bound to on-device ML Kit in source, extraction refreshes UI state after settling, and Close Day can batch-confirm ready captures. CI compiles all five targets on every push; the device checks below are what CI cannot do.

---

## 1. Look at it (10 seconds)

```bash
./tools/run-preview.sh --shots docs/shots   # render the current build first
open docs/shots/contact-sheet.png
```

The frames are rendered from the **real** shared Compose UI — not a mockup, not a
Figma export. `docs/shots/` holds each page at full size, including the desktop
spread, the night paper and the 200% text stills (44 frames in the harness).

**Render before you look.** Everything from before 2026-11-26 has been moved to
`docs/shots/archive-2026-11-26-pre-third-review/`, behind a README that lists what
it predates. Those files still show a design that no longer exists; none of them is
evidence for the current one.

This exists because "it compiles" is not the same as "it looks right", and the
only honest way to check a layout is to see the frame.

---

## 2. Run it and touch it (2 minutes)

```bash
./tools/run-preview.sh            # 1180×820 desktop window
./tools/run-preview.sh --phone    # 420×860, the phone layout
./tools/run-preview.sh --night    # the night paper
```

This compiles the shared `ui/` module with `kotlinc` and launches it in a real
window — no Gradle, no Android Studio, no emulator. What opens is the same
`AriadneApp` composable that Android, iOS, desktop and Wasm all call, wired to an
in-memory store and a preview recognizer that returns OcrResult.Failure (a designed fallback path: the capture stays queued and the amount field stays editable). Android app builds are wired to on-device ML Kit OCR in source.

**What to try, in order** — this is the whole product in about ninety seconds:

1. **Begin with the demo roll.** You land on Home with five photographs waiting,
   the shutter in the notch and four destinations under it.
2. **Finish 5 photographs** (the blue block) → Close Day. The tea glass fills the
   plate; the merchant and the amount were "read from the photograph". Type over
   the number. Both decisions — **Confirm** and **No amount** — are on screen
   above the keypad, so nothing needs a scroll.
3. **No amount** on the next card — the record keeps things you didn't price.
4. Keep confirming; the last card's second button becomes **Close the day**. The
   day locks and the total appears on Home and under Stats.
5. **Timeline → a day** opens the record: the five lines are the day you just
   finished, and the figures match what you confirmed.
6. **Prefs → Close the trip** → Closing summary and stopped shutter. Choose to settle outstanding frames or explicitly mark them unsettled; only then is it Closed.

Keyboard on desktop, at Close Day only: `0–9` and `.` type, `Backspace` deletes,
`Enter` confirms, `J`/`K` move through the stack, `Esc` leaves.

> The window is real AWT. On a headless box you need `Xvfb`:
> `xvfb-run -s "-screen 0 1400x1000x24" ./tools/run-preview.sh`

To regenerate the stills after a UI change:

```bash
./tools/run-preview.sh --shots docs/shots
```

This renders through `ImageComposeScene` — Skia straight to PNG, no window and no
display at all. It is also the fastest way to see a layout change.

---

## 3. Check the logic (30 seconds)

```bash
./tools/test-domain.sh
```

Money never a float, `HALF_UP` only at the FX boundary, the retry backoff surviving
a restart, JPY at scale 0, the parser's confidence gate, search ranking, share-code
parsing, and the queue state machine. Pure Kotlin, no Gradle, no device.

### Untrusted input and subprocess regressions

```bash
./gradlew :core:model:jvmTest :core:queue:jvmTest :app:desktop:jvmTest
```

- `ShareCodeFuzzTest` is deterministic common Kotlin coverage: arbitrary UTF-16,
  valid-checksum garbage, mutations of valid ledgers, truncations, 200-entry round
  trips, signed amount bounds and giant pastes. Seeds are fixed in each test. Raw
  codes over 8,192 characters are rejected before normalization. Checksums detect
  damage, **not** malicious senders or forged figures.
- `DesktopOcrProcessTest` launches portable JVM subprocesses, not Tesseract: a hang,
  pipe-filling stderr, stdout/stderr floods, the combined output boundary, nonzero
  exits, cancellation, and a successful job after a timeout. Production limits are
  eight seconds and 1 MiB of combined output. This tests process handling, not OCR accuracy.
- `OutboxTest.background_work_spans_trips_but_day_review_does_not` keeps work from
  old trips in the extraction queue while restricting day review to its trip and date.
  Nightfall itself uses the trip-and-day store query, not the global pending list.

`tools/bootstrap-toolchain.sh` also runs both share-code suites in the standalone
compiler harness when Gradle dependencies are unreachable. Full platform builds and
on-device speech/Bluetooth behavior still need Gradle/CI and a phone respectively.

### Independent adversarial pass — no Gradle or device

```bash
./tools/bootstrap-toolchain.sh  # first setup needs npm/PyPI access
./tools/adversarial-check.sh    # thereafter: Bash, GNU timeout, Python 3, JDK/Kotlin only
```

This runs real production parsers, outbox/extraction, AppModel state logic and file
lifecycle code with kotlin.test assertions and a hard runtime deadline. It includes
existing receipt traps, ShareCode fuzz tests, the original state-machine tests and the
desktop process suite; new cases cover hostile receipt text, racing claims, cancellation,
retry persistence, 5,000 captures/300 days, deletion during OCR, and real child-process
kills at file/SQLite boundaries. Android file I/O uses a host Context stub: this does **not**
prove Android permissions, rendered Compose screens, or generated SQLDelight driver code.
Full evidence and limitations are in [AUDIT](docs/AUDIT.md) and [HYGIENE](docs/HYGIENE.md).

The CI privacy gate inspects the built artifact rather than trusting source XML:

```bash
./tools/permission-check.sh path/to/application.apk  # requires Android SDK apkanalyzer
```

Neither this gate nor the adversarial runner replaces the six existing cleanup gates.
Do not delete assets or regenerate goldens merely to get a green result.

---

## 4. Check the store against real SQLite (30 seconds)

```bash
./tools/store-check.sh
```

Generates the SQLDelight interface from `Ariadne.sq`, compiles `AriadneStore`
against it, and drives it over an actual SQLite file — 25 checks: money stays in
minor units beside its currency code, the retry backoff hides and reveals
captures, the day closes, the file is written. The last group covers the detail
page and the breakdown: a category is written and read back, a capture with no
category is legal, totals are converted to base currency through the same FX table
the ledger uses, an unfinished capture is *not* yet a figure, and a currency with
no stored rate reports its raw amount rather than a zero.

```bash
./tools/a11y-check.sh
```

Every press in the UI goes through `Modifier.tap` — `clickable` with no ripple, a role,
and the words for what the action does — so a screen reader can make it, not just read
it. The gate fails on raw gesture detection anywhere but the two scrims that close a
sheet, and on a press whose label is missing or generic (`"Select"`). It is the one
accessibility property that can be checked without a device.

```bash
./tools/entry-check.sh
```

Compiles all four platform entry points (Android, iOS, desktop, Wasm) against the
real schema and small stubs for the platform APIs. It cannot prove Gradle resolves
the Android SDK, but it does prove the Ariadne code in each entry point type-checks.

## 5. The real targets

The preview proves the UI and the Gradle-free scripts prove domain/store/flow behavior in this checkout's harnesses. Full platform builds, device behavior, and Pages deployment still need to be run and recorded on your machine/CI.

```bash
# Shared tests
./gradlew jvmTest

# Android debug APK (includes CameraX + ML Kit recognizer wiring)
./gradlew :app:android:assembleDebug

# Desktop compile/run
./gradlew :app:desktop:compileKotlinJvm
./gradlew :app:desktop:run

# Wasm dev server and production distribution (for Pages artifact)
./gradlew :app:wasm:wasmJsBrowserDevelopmentRun
./gradlew :app:wasm:wasmJsBrowserDistribution

# Is that distribution actually a website at the URL the demo lives on?
# Needs python3, not a JDK. CI runs it after every wasm build, and pages.yml
# runs it before uploading — a deploy that 404s is the failure it exists for.
./tools/demo-check.sh

# iOS frameworks (on macOS with Xcode)
./gradlew :app:ios:compileKotlinIosSimulatorArm64 :app:ios:compileKotlinIosArm64 :app:ios:compileKotlinIosX64
```

Human/device verification still required:
- Install and run Android on a real device/emulator; verify shutter → capture → OCR extraction/fallback → Close Day → card flow.
- Speech: needs a device with a recogniser app installed; there is no offline fallback by design.
- Meta glasses: the path compiles and the mock device exercises it, but it has not been run against real hardware.
- If you run Gradle/CI successfully, update this file with the exact commands, dates, and outcomes.

## What is deliberately unfinished

| Gap | Where | Consequence today |
| --- | --- | --- |
| No OCR binding on any target | `app/*/…Services.kt` | Every capture falls back to a typed amount. The whole flow still works. |
| ~~`AriadneStore` never compiled~~ | — | **Done:** `tools/store-check.sh` generates and tests it. |
| Wasm store is in-memory | `app/wasm` | A reload loses the trip. IndexedDB lands with the Pages deploy. |
| No photo picker on desktop | `MediaPicker` | "From photos" jumps to the record. |
| Home's "Start a trip" is unbound | `AppModel.startEmptyTrip` | Creates a trip with no demo roll, which is correct, but there is no date picker yet. |
| iOS interactions unverified | `app/ios`, `app/iosHost` | macOS CI builds both hosts and passes simulator launch/PNG smoke; image unreviewed, XCTest not executed, picker/hardware untested. [Recorded evidence](docs/IPHONE.md#recorded-verification-evidence). |

The design decisions behind all of this are in `docs/DESIGN.md`.


## Responsive windows and receipt detail regression pass

The standalone `tools/adversarial-check.sh` now also covers window breakpoint policy,
Close/cancel without deletion, explicit deletion confirmation, repeated delete/restore
requests, exact photo/figure/rate/note/category restoration, restore-write retry, missing
photo refusal, a deleted parent trip, and stale OCR after restoration. The SQL probe
checks the rate/retry queries used by the restored-row insert transaction. These are
model/file/SQL tests, **not** rendered UI or keyboard tests. This pass measured
**83 passing tests** in that gate; the new restore cases also cover leftover deletion
intent cleanup before republishing a photo, and displayed search-result refresh.

`preview/src/main/kotlin/com/ariadne/preview/Shots.kt` adds small/narrow/short-window detail frames and laptop/ultrawide/night
record frames alongside all existing shots. No phone golden has been replaced. Run:

```bash
./tools/run-preview.sh --shots build/responsive-shots
./tools/verify-hero-shots.sh
./gradlew :app:desktop:compileKotlinJvm :app:android:assembleDebug :app:wasm:compileKotlinWasmJs
```

Manual acceptance (still required on devices/a dependency-complete build):

- Preserve the existing Android phone/fold/tablet layouts; compare unchanged screens to
  their approved images. The requested detail interactions and record wash are intentional changes.
- Resize desktop/browser repeatedly through 800, 900, 1024, 1366 and 2560 dp, and down to
  500 dp high. Content reflows; the paper remains full-window; actions stay reachable by scrolling.
- Open an old record from both Record and Search. Neither numeric pad nor IME opens just
  to view it. Edit Amount reveals the pad; Done closes it. Tap Where/Remember it by,
  type several characters, and verify cursor stability and visibility above the IME.
- At 200% font size, check detail chip wrapping, the confirmation dialog, and Save.
- X closes without deletion. Trash opens a warning; Cancel/Back leaves the record intact.
  Confirm removes it and updates totals; Restore returns the original data. Dismiss/expiry
  ends the offer. Only the latest deletion notice is restorable, for 15 seconds in-process.
- Repeat in night mode, with a hardware keyboard, and with TalkBack/VoiceOver.

Sandbox validation limits for this change: the preview cannot compile without its cached
Compose/compiler dependencies; entry-check lacks SQLDelight runtime jars; Gradle wrapper
fetch fails TLS; the hero verifier consequently cannot render. Do not call these green
or replace the phone goldens to hide that missing visual verification.


### More: Trips and manual-entry layout checks

The screenshot-driven refresh removes the manual form's duplicate horizontal inset,
uses wrapping full-text category buttons, and makes the whole Trips page scroll with
one header rule and a compact count summary. The phone navigation and unrelated screens
are unchanged. `LineField` has opt-in keyboard/type-size parameters; its defaults remain
the same for receipt detail and other callers.

New preview shots cover manual entry at 320/440/1200 widths, 200% text (including the
category area), and night mode; Trips also has small-phone and night cases. Existing shots
and goldens are retained. Inspect the full category names, form alignment with Back to
More, long trip names/budgets, one/no/many trips, cross-year dates, and Save above the IME.
Rotation should retain a draft for the same trip; changing trips must not reuse it.
These render/device checks still require the unavailable Compose/platform dependencies.

The no-Gradle adversarial gate also checks manual-entry field preservation, confirmed
photo-free saving, and validation without partial writes. Currency-code validation in
that test uses malformed `12`: the production `CurrencyCode.parseOrNull` deliberately
accepts arbitrary three-letter codes, so an unknown three-letter code is not an invalid
syntax fixture. No existing tests or expected results were changed.


### More hub, calendar progress, seven-day Stats, legal and feedback

`tools/adversarial-check.sh` covers calendar progress before/during/after a trip,
single-day and cross-year boundaries, seven-/thirty-day ranges including leap day,
and wall-clock rollover while browsing an old record without closing days or confirming
expenses. Feedback tests check the exact copied payload, absence of automatic trip data,
clipboard failure, and no rate-source calls. Legal-content tests check platform disclosures
and key privacy/retention/draft limitations; they are not legal review.

New real-UI preview scenarios include More at phone/small/200%/desktop/night sizes,
the scrolled feedback panel, privacy and terms, and small-window seven-day Stats.
No existing golden or test was replaced. Device checks still needed: cross midnight
(or change the local date) with Timeline open, browse an old record then open Stats,
edit/copy feedback above the IME, verify large-text navigation, and scroll each legal page.
The graph's existing 30-second loop updates calendar presentation; navigation refreshes
it immediately. An elapsed day must never become financially settled automatically.

Validation for this change (2026-11-28): adversarial **93 passed / 0 failed**;
bootstrap model **74/0**, FX **38/0**; claim gate **73 documents / 28 routes**;
a11y source gate **46 labelled presses**; Kotlin PSI parsed **11 changed/new files**;
`git diff --check` clean. PSI and source gates do not prove Compose typing or device layout.
Desktop compilation was blocked while fetching Gradle 9.9.2 (TLS handshake/EOF).
The preview runner was blocked by a missing embeddable compiler (`K2JVMCompiler`),
then could not load `ShotsKt`. No screenshots, APK or on-device validation were produced.


### Reference-led Trips register and local stock covers

The register now follows the supplied photo-card reference. Added regression checks:
calendar/closed-state filtering (including future and boundary dates), date labels across
years, active-trip ordering, ten-cover cycling through trip 25, cover stability under
filtering/reordering, per-trip open-day metrics and existing switch behavior. Asset checks
decode all ten bundled JPEGs, verify distinct checksums/provenance/resource references,
and enforce the pack's <1 MB budget. No existing test or golden was removed.

Real-UI shot fixtures now include three named/budgeted trips at the reference's phone
width, 200% text, 320dp compact layout, and a 12-trip scrolled register. They are preview
fixtures only. Device acceptance: exercise all three tabs, both New Trip entry points,
Back and trip switching; add trip 11/21; reopen offline; check long names, absent/large
budgets, 200% text, dark mode and fold/desktop widths. Verify the existing dock is unchanged.

Trips validation: **98 passed / 0 failed** in the adversarial gate; all 10 stock files
successfully decoded and verified. Claim gate: **74 documents / 28 routes**; accessibility
source gate: **49 labelled presses**; cumulative Kotlin PSI check: **16 files**; diff
whitespace clean. The updated real-UI preview attempt is still blocked by the missing
embeddable compiler (`K2JVMCompiler`, then `ShotsKt`). Full Compose compilation remains
unverified because Gradle distribution download is blocked as recorded above. The asset
contact sheet was visually checked, but the app has **not** been rendered or compared
pixel-for-pixel with the reference in this environment; device/layout acceptance is pending.

### Reference-led manual entry and bundled offline Android voice

All manual-entry links still route to the one `ManualEntryPage`; Home voice now routes
there too, appending a transcript to Notes instead of parsing/auto-saving an expense.
The route owns its back header and hides the dock. The expenses-list button opens Record
and keeps the draft. Tests exercise explicit save, long notes, refusal without truncation
above 2,000 characters, and restoration after viewing existing expenses.

The `OfflineVoiceTest` no-Gradle tests install the actual 41.2 MB bundled ZIP, check its
pinned SHA and atomic completion/retry, reject traversal/foreign roots/corruption, and
verify note append and no external recognizer/automatic Home save. The manifest gate was
updated for the user's explicit on-device recording requirement: RECORD_AUDIO is now
required, microphone hardware must remain optional, and external speech-service queries
are rejected. Existing location/storage/backup and Bluetooth privacy tests remain intact.
Mutation tests prove the new requirements fail when removed or changed.

Actual native desktop inference using the bundled model and Vosk's example waveform was
successful; this is not an Android speech-accuracy result. `OfflineVoiceDeviceTest` adds a
native Android ABI/model-load smoke test, **not run here**. Device gates still needed:
airplane-mode first use, permission denial/revocation, low storage/interrupted unpack,
cancel/navigation/background/rotation, 60-second timeout, Indian-English accuracy,
real peak RAM, 16 KB native compatibility and keyboard/large-text screenshot inspection.
See `docs/OFFLINE-VOICE.md`. Full-app localization is still pending, explicitly tracked in
`docs/LOCALIZATION-PLAN.md`; there is no claim of an eleven-language release yet.

Latest manual/voice validation: **104 passed / 0 failed**; claim gate **76 documents /
28 routes**; a11y source gate **54 labelled presses**; cumulative PSI syntax **27 Kotlin
files**; diff whitespace clean. Attempted `:app:android:compileDebugKotlin` with the
bootstrapped JDK; it failed before compilation while downloading Gradle 9.9.2 (TLS
handshake/EOF). No APK, Android instrumentation result, device microphone test or rendered
pixel-match result is claimed. The actual desktop-native Vosk inference result above is
separate from these Android build/device limitations.


## Reference-led onboarding

`tools/adversarial-check.sh` compiles the actual onboarding model and bundled catalogues.
It tests explicit-region suggestions, unsupported/script language fallback, all eleven
catalogue key sets, the setup-before-trip gate (the optional tour now comes first), separate trip/home currency, restart,
save-failure retry, and returning-user/replay behavior. The SQLite probe tests migration 8
against an existing settings row and exercises the real upsert query.

The Playwright gate in `tools/demo-browser/check.mjs` now also clicks through the real
welcome, expenses and preference confirmation, captures those pages, and verifies a reload skips completed
onboarding. It must run against a newly compiled distribution: results from an earlier
Wasm build do not validate this redesign. Preview fixtures include 320px, 200% text,
Polish, Tamil and Arabic setup. Native glyph shaping, touch swipes, RTL, keyboard and
safe-area behavior still need rendered/device review; syntax/source gates cannot prove them.

## Native iPhone host

The previous framework-only check is not enough. `bash tools/ios-build.sh simulator`
on macOS builds the Swift app and its XCTest bundle; `bash tools/ios-build.sh device`
builds unsigned for an iPhone. `IOS_SIMULATOR_ID=<udid> bash tools/ios-build.sh test`
runs native storage/image tests on an Apple Silicon simulator. See `docs/IPHONE.md`
for installation and the permission/camera/picker/Meta acceptance checklist.

`bash tools/ios-verify.sh` then boots a disposable iPhone simulator, installs the built
app, checks that it stays alive and takes a real first-launch screenshot. The `ios` CI
job runs this after the simulator build and uploads `ios-verification-<sha>` even on
failure. It uses bounded boot retries; install/launch/crash failures are not suppressed.
`python3 -m unittest discover -s tools -p ios_verify_test.py -v` tests the harness on
Linux with fake subprocess results; those tests are not iOS screenshots/runtime proof.
