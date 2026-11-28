# What is left for a human

Everything here needs a device, a browser, an account, or a decision — the four things a
sandbox does not have. Nothing here is code. Each item says what to do, why it matters,
and what "done" looks like.

Ordered by what a judge meets first.

---

## 1. Check the demo, logged out (2 minutes)

**Where:** <https://armystay.github.io/ariadne/> in a private window.

**Already done:** the Pages source is **GitHub Actions** (it was the blocker in earlier
guides), and the page is now committed rather than left to the toolchain —
`app/wasm/src/wasmJsMain/resources/index.html` is the site's front door. `pages.yml`
finds it, serves the site locally under `/ariadne/` before uploading it, and then a
`verify` job fetches the public URL with no credentials and asserts a 200 whose HTML
carries `ariadne.js`. That job has passed on `main` (run `46045980294`), so a green deploy
now means the link answers, not that an upload finished.

**Why you and not CI:** a job proves the bytes are served; it cannot see the first frame.

**Done when:** the URL opens on the first instalment — `01 — THE FIRST INSTALMENT`,
*A trip, kept in photographs.*, three beats, one blue **BEGIN A TRIP** — and
[`?seed=demo`](https://armystay.github.io/ariadne/?seed=demo) opens on a trip that is
already kept. If either 404s, the `verify` job on the last `main` run is the first place
to look: it prints the status code it got.

---

## 2. The About box (2 minutes)

**Where:** repository home → the gear beside *About*.

The API refuses this from the integration (`403 Resource not accessible by integration`),
so it has to be typed. Copy-paste:

- **Description:** `A photo-first trip ledger in Kotlin Multiplatform: one press of the
  shutter, the figures at Close Day, the record kept on the device. Android, iOS, desktop
  and the browser from one Compose UI.`
- **Website:** `https://armystay.github.io/ariadne/`
- **Topics:** `kotlin-multiplatform`, `compose-multiplatform`, `android`, `ios`, `wasm`,
  `expense-tracker`, `travel`

**Why:** the current description ends "capture now, tally at nightfall" — the word
"nightfall" appears nowhere in the app, and the About box is the first sentence anyone
reads about the project.

---

## 3. Film the loop (30 minutes, the highest-value half hour here)

**What:** a phone screen recording, 45–60 seconds, no music, no title cards:

1. Home with a trip open;
2. the shutter, one photograph taken;
3. the frame that comes back — amount typed, kept;
4. **Close day** and the day's figure moving;
5. the record for that day;
6. the trip card.

**Why:** it is the one artefact that proves the ritual is as fast as the README says. The
stills prove the layout; only a recording proves the loop.

**Done when:** the file is in `docs/shots/` and the README embeds it above the two stills.
(`tools/record-phone-video.sh` automates the adb side of the capture.)

---

## 4. Two stills, navy dock (10 minutes)

The README stills and six-frame loop were refreshed on 29 November 2026 from the
seeded browser demo on a phone. They show the current browser UI; they are not proof of
the native Android build's appearance.

**Done when:** replace these with native Android captures if native-build screenshots
are needed for the README.

---

## 5. Install the APK and tell me what breaks (15 minutes)

**Where:** <https://github.com/ArmyStay/ariadne/releases/tag/v1.0.0> — `ariadne.apk`,
about 120 MB (five bundled OCR models), a debug build signed with the debug key.

This is the *second* door and the notes to a judge lead with the first one: the demo at
<https://armystay.github.io/ariadne/?seed=demo> needs no install at all, and the QR in the
README (`docs/brand/demo-qr.png`) is there for a phone held over a printed page. Everything
below is what the browser cannot show — the sensor, the library, the recogniser, the
reminder.

On the phone: download it and tap it, after allowing your files app to install. With a
machine that has `adb`:

```bash
adb install -r ariadne.apk
```

**What to look at, in this order:**

1. The first page — three beats, one blue button. Is it crisp, or is the imprint crowded?
2. **Begin a trip** → name, dates → the ledger Home.
3. The shutter → a real receipt → the amount the recogniser read.
4. **Close day** → the day's figure.
5. Trip page → **the codes** → copy the trip code, paste it into a note to check it is the
   sixteen characters the page claims.
6. Settings → **the evening** → the reminder row → pick the next hour, **SET THE
   REMINDER**, allow notifications when Android asks. Then close the app from the
   switcher and wait for that hour: the notification should arrive with the app closed,
   and tapping it should open Ariadne. If nothing arrives, say so — the fallback line
   inside the app is the only thing tested so far, and the alarm path has never run on a
   device.

**Why:** none of this has been seen on a screen. CI compiles; it does not look.

---

## 6. A second phone, one ledger (20 minutes, two devices)

This is Phase 3's claim and it needs two phones.

1. Phone A: open a trip → **the codes** → **Copy the trip code**.
2. Phone B: first page → **Somebody gave you a code?** → paste → the readback should name
   the same dates and the same budget → name it → **Join this trip**.
3. Phone A: photograph something, confirm a figure, **Close day**.
4. Phone A: **the codes** → **Copy the day**.
5. Phone B: **the codes** → paste the line → **Add their figures** → open the day's record:
   the traveller's name and figure sit under **Tallied**, with **With them** below.
6. Paste the same line again: it must be refused ("That ledger is already on this trip.").

**Done when:** both phones show the same plan and the same combined day figure, with no
network between them.

---

## 7. Accessibility: 200% and a screen reader (20 minutes)

**What (text):** set the system font size to 200% and open, in order: Home, the record for
a day, the shutter, the codes page. Photograph anything that clips, overlaps or scrolls
sideways.

**What (speech):** turn TalkBack on and make four presses — the shutter, a row in the
register, the delete mark twice (once to arm, once to delete), and **Say the amount**.
Write down what was said before each press. What should happen: the control announces
what it *is* and what the press will *do* ("Delete this photograph… double tap to delete
it now"), and the press works. Every control in the source is now a labelled click
action (`tools/a11y-check.sh`, in CI), but only a device can say that a screen reader
reaches it, and only you can say whether the sentence it reads is the right sentence.

**Why:** the design claims a reading typography and no measured proof exists; three stills
at 200% would be the proof. The screen reader half is the one claim the source can only
half keep — `UI-AND-FLOW.md` §11 lists it as *not yet*.

---

## 8. iOS: the decision, not the work

The README and `docs/UI-AND-FLOW.md` now say what is true: **iOS is the ledger, search and
the trip card — no camera, no photo import.** No `PlatformPhotos` bridge exists, so the
shutter has no sensor and the picker has no library.

The work, if you want parity, is one `PHPickerViewController` bridge in
`app/ios/src/iosMain/.../MainViewController.kt` plus the `NSPhotoLibraryUsageDescription`
Info.plist key — a day, most of it in Swift/Xcode rather than in this repository.

**Done when:** either the bridge exists and the target table says "camera and library", or
the table stays as it is now and nobody has to guess.

---

## 9. Hardware: glasses and voice

- **Glasses.** The mock path is compiled and tested (`--ez mock_glasses true`); no real
  Meta Connect device has ever been in this loop. Pairing needs the developer switch in
  Meta AI and the app id/token from the Wearables Developer Center
  (`manifestPlaceholders` in `app/android/build.gradle.kts` are `0`/`0` today).
- **Voice.** Bundled Vosk English dictation now requires Ariadne microphone permission,
  not an external recognition service. Test a clean install in airplane mode; permission
  denial/revocation; cancellation, background/rotation; first-use extraction with low
  storage; 60-second timeout; and real Indian-English speech on an Android phone. Native
  model inference was checked on desktop, not Android. Confirm APK native-library/16 KB
  page compatibility, actual peak RAM, model-load latency and transcript accuracy before
  claiming device validation. See `docs/OFFLINE-VOICE.md`.

---

## 10. Merge, then tag

The PRs are yours to merge — that has been the rule throughout.

After merge, if you want a real release rather than a release candidate:

```bash
git checkout main && git pull
git tag -a v1.0.0 -m "Ariadne 1.0"
git push origin v1.0.0
```

`release.yml` builds and attaches `ariadne.apk` and `ariadne-web.zip` from the tag, with
notes that say the APK is a debug build.

---

## 11. The essay

`ESSAY.md` is a draft at 312 words in your voice and about your reasons. It should ship in
your words or not at all — that was the rule from the start, and nothing in this pass
changed it.
