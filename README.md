<p align="center">
  <img src="docs/brand/ariadne-icon.png" width="112" alt="Ariadne — a paper square with the wordmark, a spark, and an aeroplane crossing a globe">
</p>

# Ariadne

**Spending photographed in the shop, settled at the end of the day. One trip, two phones, no server.**

### ▶ [**Open the app in your browser**](https://armystay.github.io/ariadne/?seed=demo)

Sample-trip entry: `?seed=demo`. No install, no account, no server. The link runs the
same shared Compose UI used on Android, iOS and desktop.

- **What it is** — photograph a receipt now, settle the figure later. **No amount is a legal entry**; records belong to a trip and a day, on your device.
- **What's different** — two people share a plan without a backend: one reads a code, the other types its sixteen characters after the `AR1` prefix. A second code carries a closed day's figures back, quoted beside your total, **never merged**. The `ShareCodes` codec is pure Kotlin and round-trip tested.
- **What's proven** — CI checks shared Kotlin and all four platform entry points. Browser tests drive the real Compose UI; deployment checks require HTTP 200 and the app's own bundle. `tools/claim-check.sh` rejects nonexistent routes, hooks and permission claims.
- **What's not** — glasses hardware, physical iOS, browser-picker interaction and reminder delivery remain unverified; there is no continuous recording. The tested sample-entry fix is not yet deployed. See [What is proven where](#what-is-proven-where).

<p align="center">
  <img src="docs/shots/demo-loop.gif" width="300" alt="A six-frame phone screenshot loop: trip home, receipt, amount entry, close-day total, record, and trip card">
</p>

<p align="center"><em>Six phone screenshots from the seeded browser demo, in order: home, a receipt, an amount entered, the running close-day total, the record, and the trip card. This is a sequenced GIF, not a continuous screen recording.</em></p>

**Four platforms, one shared codebase. The shared-core check is listed separately below.**

| Target | Checked by | What it can do |
| --- | --- | --- |
| Shared domain + UI | `./gradlew jvmTest` | money, dates, handoff codes, queue rules and shared Compose UI |
| Android | `:app:android:assembleDebug` | camera, photo library, offline English voice notes and Meta SDK wiring (glasses hardware unverified) |
| Desktop | `:app:desktop:compileKotlinJvm` | the record, import from a file dialog, Tesseract |
| iOS | `:app:ios:compileKotlinIosArm64` + `compileKotlinIosSimulatorArm64`; native host CI | shared app + camera, picker, private photos and Meta SDK wiring (device verification pending) |
| WebAssembly | `:app:wasm:compileKotlinWasmJs` | the record, import from a file input, no OCR; trips and photos in IndexedDB |

The iPhone host is in `app/iosHost`, with AVFoundation camera access, PhotosUI selection,
private receipt storage and the iOS Meta DAT SDK. See [iPhone build and test steps](docs/IPHONE.md).
CI is configured to link the framework, build the Swift app, boot an iPhone simulator,
launch Ariadne and capture the real first-run screen. The independent `ios` job uploads
`ios-verification-<sha>` with screenshots and logs, including failures. See the
[iOS verification guide](docs/IPHONE.md#ci-launch-and-screenshot-verification). Screenshots
will be added here only after a successful run and visual review—not generated stand-ins.
Hardware verification and signing are separate from this simulator smoke check.
Visual Studio's Remote iOS Simulator for Windows is a .NET MAUI workflow and does not
launch this Kotlin Multiplatform/Swift host. Building and running Ariadne in an iOS
simulator requires the Mac/Xcode workflow described in [docs/IPHONE.md](docs/IPHONE.md).

## The promise this repo keeps in code, not in slides

| Claim | Where it lives |
|---|---|
| Money is never a float | `Money` over `Long` minor units — `core/model` |
| Completed photos have restart recovery | `PhotoLifecycle`: photo → row → shutter returns; Android/desktop startup recovers completed files and replays deletion intents. A stop before photo publication can lose an unacknowledged frame; hardware/storage loss is not covered |
| Extraction failure is editable, not fatal | `ExtractionOutcome.Failed`/blank results leave the capture queued for Close Day |
| Every state transition is legal or refused | `QueueState.next`, a total function |
| No red, ever | `AriadneColors` has no red; Material's `error` is mapped to indigo |
| Retries survive a dead zone | retry/backoff by outbox + extraction service, resumed on start |
| A button never silently does nothing | `commitDraft` reports a failed write on the page; `failureNote` in Preferences |
| An old install keeps its data | `openOrMigrate`: decides from the columns present, not from `PRAGMA user_version` alone |
| Currency conversion works offline | A fixed INR-anchored reference table covers the named catalog where a defensible rate exists; values are estimates and are not refreshed online |
| Startup cannot be blocked by background work | every step in `AppModel.start()` is guarded on its own |
| The trip card holds the trip | `Trip`, `TripCard` — the product screen and where it ends |
| A spoken amount is parsed by a pure function, not by a service | `SpokenExpense` over word and digit tokens — `core/model`, with tests |
| A shared trip is a copy, not a link | `ShareCodes` — a sixteen-character plan and a paste-able ledger, round-trip tested in `core/model`; no socket in either direction |
| Somebody else's figures are never merged into yours | `Traveller` / `TravellerEntry` in their own tables; quoted beside the day and in a separate summary block; never in your total |
| A familiar merchant can remember its category locally | `MerchantMemory` in `core/model`: latest matching settled local receipt; applies only to blank categories, never imported traveller figures |
| OCR offers a choice instead of demanding retyping | `AmountCandidates` in `core/model`: up to five ranked amount/currency pairs in Detail and Close Day; selection is not confirmation; alternatives are session-only and regenerated by reread |
| Suspicious captures stay out of totals until reviewed | `CaptureIntegrity` in `core/model`: perceptual duplicate frames, merchant decimal-shift checks, explicit receipt policy and trip-local Cash/Card; [rules and limits](docs/CAPTURE-INTEGRITY.md) |
| Closing is a record state, not an export | `TripLifecycle.next`, preview-first day reconciliation, separate own/quoted summary, explicit unsettled decision and timestamped reopening; [settling and exports](docs/SETTLING.md) |
| A forecast is not money already spent | `TripProjection` in `core/model`: closed-day average, integer arithmetic, separate Trip-page estimate; withheld for missing FX or insufficient evidence |
| One photograph can be deleted, and only on purpose | the × in the corner of `DetailPage`, twice — the bytes and the row, and no undo that pretends otherwise |
| The glasses are the camera when they are paired | `LocalWearableCapture` → `AndroidWearableCapture` over Meta's Wearables Device Access Toolkit |
| A missing recogniser or a missing pair is a sentence, not a crash | `VoiceEntry.listen` may answer null; every DAT call is wrapped and reported as `status` |

---

## What it is

[Local intelligence, not AI](docs/LOCAL-INTELLIGENCE.md): merchant memory, ranked OCR amounts,
and an end-of-trip estimate—all local rules, with explicit limits and tests.

You buy something small — a chai, a book, an extra train — and the receipt is in your
pocket until it isn't. Ariadne's capture gesture is one photograph, with the phone
already in your hand. **No amount is a legal entry**: the figure can
arrive while the card is on screen, later at Close Day, or never.

Two people can be on one trip without a server: one reads a code out, the other types it
in, and both phones have the same plan. When a day closes, a second code carries its
figures back — quoted beside your total, never merged into it. Nothing syncs. See
[**two phones, one ledger**](docs/UI-AND-FLOW.md#9-two-phones-one-ledger).

The record is per trip and per day. Home shows today's spend and what is waiting;
Timeline shows the trip and its days; Stats breaks it down; the record lists what you
kept. Records are local, with no account or sync. Fixed reference rates are bundled and
never trigger a network request; optional manual rate corrections stay local. Android
English voice notes run locally with a bundled model and no cloud fallback; user-chosen
exports can leave the device. The ledger works without these features.

One thing reaches out of the app, and only as far as your own phone: the **evening
reminder**. Turn it on once (a single popup after the first trip, or Settings → *the
evening*), choose the hour, and at that time each day Ariadne says how many photographs
are still waiting for a figure. On Android it is an alarm the system keeps after the app
is closed; on desktop, iOS and the browser there is nothing to arm, so the same line
appears inside the app while it is open — and the panel says which of the two you are
getting rather than promising the first and delivering the second. No server, no push
service, no account.

## A photograph is the note

The reason a spending app gets abandoned is that it asks for the receipt to be re-typed.
So Ariadne asks for the picture first and lets the figure wait. Four ways in, cheapest
to rarest:

1. **The phone's camera** — the shutter in the dock. Nothing to enable, no hardware.
2. **The library** — a receipt you already photographed. **Library** on the shutter
   opens the system photo picker (up to twelve at once), the desktop's file dialog, or,
   in the browser demo, the page's own file chooser, which rescales to 1600px before the
   image is kept. It is the same record either way: an imported photograph meets the
   same two taps at Close Day as one taken at the counter.
3. **Your voice** — Home's microphone opens the same manual-entry page as typing.
   On Android, a bundled Vosk English model transcribes into editable Notes; it never
   guesses the amount/category or saves a new expense automatically. Grant microphone
   permission, dictate, review, then explicitly add the expense. No audio is uploaded
   or retained as an audio file, and there is no cloud fallback. The model adds 41.2 MB
   to app assets and extracts to 70.9 MB of private no-backup storage on first use.
   The existing photograph's “Say the amount” action uses the same offline engine and
   its existing deterministic parser; it is separate from manual note dictation.
4. **Meta AI glasses** — optional, and **no hardware is needed to try this app**. If you
   own a pair, pair once (one panel, one trip to Meta AI), and the shutter takes the
   picture the glasses see instead of the phone's. The wiring is written against Meta's
   published SDK and compiles on every target; it has not been run against glasses from
   the machine it was written on, and a build needs your own app id to pair (see
   [What is proven where](#what-is-proven-where)).

## The rules

Five things the app will not do, because a record that bends is not a record:

- **A day that hasn't happened yet is not a record.** The shutter files into today, or
  into an earlier day of the trip if you say so — tap the day under the frame to change
  it, and the list of days it offers stops at today. Tomorrow is not on the list. A
  typed date is refused with a sentence, not an error dialog, and a trip that starts
  next month has no shutter at all until it starts.
- **No red.** Failure is a sentence in the same ink as everything else.
- **Local records, no sync.** Fixed exchange-rate estimates are bundled; they are not
  refreshed online. English voice transcription runs inside the app using a bundled
  model. Exports can leave the device.
- **A photograph needs a journey.** With no open trip the shutter explains itself
  instead of filing into nowhere.
- **Money is never a float**, and an amount you cannot convert is named in its own
  currency rather than added to the total.

## The screens

<p align="center">
  <img src="docs/shots/current/01-home-phone.png" width="240" alt="Seeded trip Home on a phone: globe artwork, today's spend, trip links, and bottom navigation" />
  <img src="docs/shots/current/02-record-phone.png" width="240" alt="The phone record for 29 November: date chips and kept receipt rows with amounts" />
</p>

Current phone captures from the seeded browser build, 29 November 2026. The six source
frames are in [`docs/shots/loop/`](docs/shots/loop/); rebuild the looping GIF with
`py tools/build-readme-gif.py`. The design language is one file —
[`docs/DESIGN.md`](docs/DESIGN.md) — and every screen is described, screen by screen,
with the words it actually prints, in [`docs/UI-AND-FLOW.md`](docs/UI-AND-FLOW.md).

## Run it, install it, build it

### Free distribution, no store account

Ariadne's distribution routes are **GitHub Releases, GitHub Pages and source**—not
Play, the App Store or TestFlight. A release APK must be maintainer-signed and
non-debuggable; Android may ask you to allow installation from the downloading app.
This is expected for sideloading, not a claim that the APK is unsigned.

See [release signing and recovery](docs/RELEASE-AND-RECOVERY.md) before building or
upgrading, especially from the legacy debug APK. Do not uninstall to force a signature
change: that deletes private data. The release workflow creates drafts for review;
this PR does not publish a new APK. Changes are in [CHANGELOG.md](CHANGELOG.md).

The browser has standalone install metadata and app-asset offline caching after a
successful first load. **Trips and photographs persist in IndexedDB**, so a reload and
an offline launch both come back to the same record; the service worker caches the app,
not the ledger. Clearing site data deletes the record the way uninstalling does, so
export a ZIP if you want a second copy. A browser in which IndexedDB is blocked (strict
private mode) falls back to memory for that session, and the app says which of the two
you are in rather than promising the first and delivering the second.


**In a browser, one click:** [armystay.github.io/ariadne](https://armystay.github.io/ariadne/).
The updated source opens with a reference-led welcome, an expense introduction, then
language/home currency before the first-trip form (see [onboarding references](docs/ONBOARDING-REFERENCES.md)). Publishing this flow requires
a successful deployment; a working-branch change does not update the live site. Add
[`?seed=demo`](https://armystay.github.io/ariadne/?seed=demo) to land on a trip that has
already been kept instead. No install, no account; the browser build keeps trips, days
and photographs in IndexedDB, so reloading comes back to them. Setup preferences are
additionally remembered in this browser when local storage is available, so the setup
screen opens in the right language before the record loads; they contain no receipt or
trip data.

**On a phone:** the [releases](https://github.com/ArmyStay/ariadne/releases) carry
`ariadne.apk`, a debug build signed with the debug key. It is large — around 120 MB —
because five on-device OCR models are bundled rather than downloaded, which is also why
recognition works in a shop with no signal:

```bash
adb install -r ariadne.apk
```

`-r` updates an installed app and preserves its data only when the package name and
signing key match. A signature mismatch is rejected; uninstalling first makes a clean
install but removes local trips and photos. Export the trip card or ZIP before uninstalling;
ZIP export is a copy, not an in-app restore.

Debug builds are the ones that can drive the glasses path without glasses:

```bash
adb shell am start -n com.ariadne.app/com.ariadne.android.MainActivity --ez mock_glasses true
```

**From source** — every version, and the SDK path, is in
[`docs/SDK-SETUP.md`](docs/SDK-SETUP.md). How the demo is published, and everything else
that happened to get here, is in [`docs/TIMELINE.md`](docs/TIMELINE.md).
For Windows Android builds, see the [build-log audit and verification commands](docs/ANDROID-BUILD-AUDIT.md):
AGP migration, host tests, each compiler warning, and native-stripping diagnostics.

```bash
# The app, in a desktop window, from the shared UI
./tools/run-preview.sh

# Render every page to PNG — no emulator, no device
./tools/run-preview.sh --shots docs/shots

# Real targets (need a JDK and, for Android/iOS, an SDK or Xcode)
./gradlew :app:android:assembleDebug
./gradlew :app:desktop:run
./gradlew jvmTest
./gradlew :app:wasm:wasmJsBrowserDevelopmentRun   # or the local web demo
```

Every version those targets need — the JDK, the Android SDK path, `minSdk 29`, the
glasses artifacts, Xcode — is in [`docs/SDK-SETUP.md`](docs/SDK-SETUP.md).

The gates are plain shell scripts, so they run without a full toolchain; **the Gradle
build is the shipping path** and is what CI runs.

```bash
./tools/test-domain.sh      # the domain suites
./tools/flow-check.sh       # end-to-end state checks
./tools/store-check.sh      # the store on real SQLite, including the migration
./tools/entry-check.sh      # all four entry points, signature-checked
```

Audit/recovery evidence and remaining gaps: [Adversarial audit](docs/AUDIT.md).
Cleanup decisions and reference evidence: [Hygiene inventory](docs/HYGIENE.md).
Reproduction commands: [Testing](TESTING.md).

## What is proven where

Same facts as a claim table, sorted by who checks them.

**Proven by CI on every push** — the five targets above, plus the dependency review.
Green on `main` means the app compiles for Android, iOS, desktop and the browser, and the
shared test suites pass.

**Proven by CI on every deploy** — the demo link is fetched by a job with no
credentials: HTTP 200, and the page carries the wasm build's own script tag. Before it is
uploaded, `tools/demo-check.sh` serves the artifact locally under `/ariadne/`, the prefix
a project page actually uses, and every asset reference has to resolve there; `ci.yml`
runs the same check on every pull request. A green deploy means the link opens; it does
not mean an upload finished.

**Proven on a phone** — capture on the device, the day's stack, the record, the date
chips, and settings that survive a restart. The stills above show the seeded browser
build running on a phone; they are not screenshots of the native Android build.

**Not proven yet, and stated as such:**

- **A continuous screen recording.** The GIF above sequences six phone screenshots from
  the seeded browser demo; it does not record the transitions between them.
- **Meta AI glasses against real hardware.** The DAT code compiles
  (`com.meta.wearable:mwdat-core` / `:mwdat-camera` / `:mwdat-mockdevice`, 1.1.0) and
  follows the documented flow — `Wearables.initialize` at launch,
  `startRegistration(activity)`, then a session with `AutoDeviceSelector`, `addCamera`
  and `stream.capturePhoto()` — but it has never run against a pair of glasses. The mock
  device is how the path is exercised without hardware, and a build only pairs once the
  app id / client token are set from the Wearables Developer Center (they are `0`/`0`
  here, which is why Developer Mode is required).
- **The Android floor.** `minSdk 29`, moved up from 26 for the glasses SDK — that is the
  whole reason, and it is the only feature in the app that costs a device generation.
- **Speech** needs a device with a recogniser app; where there is none, the control says
  `No microphone in this build` and **Type it instead** stays available.
- **The browser's file dialog.** It compiles, and the photograph it returns is stored as
  a base64 row in IndexedDB and drawn in the record like any other (`app/wasm`:
  `BrowserPhotoPicker`, `BrowserPhotoFiles`, `BrowserPhotoImageRenderer`). It has not
  been driven from a browser in this build, so "open the chooser, keep the photo, reload,
  see it in the record" is not among the things tested on a device.
- **iOS device verification.** Native camera, picker, photo storage and Meta bindings are
  provisioned in the iPhone host. Real permission dialogs, camera/glasses capture, process-kill
  recovery and native layout still require the device/simulator checks in `docs/IPHONE.md`.
- **A link that opens your trip for someone else.** The card saves as a PNG and copies as
  text, and the record exports as a ZIP — but there is no share link, no route pretending
  to be one, and nothing that syncs two phones.
- **The evening reminder firing on a real phone.** The Android path compiles —
  `AndroidReminders` arms an inexact daily `AlarmManager` alarm and `ReminderReceiver`
  posts one notification on a channel of its own — but no build in this repository has
  sat on a device until 20:00 with the app closed. The in-app fallback, the setting, and
  the once-only offer are exercised by the shared tests and the desktop renderer.

Apache-2.0. [Kotlin Multiplatform Contest](https://kotlinconf.com/contest/) entry. The entry essay is
[`ESSAY.md`](ESSAY.md); the history is [`docs/TIMELINE.md`](docs/TIMELINE.md).


Run : .\gradlew.bat :app:android:installDebug --console=plain
