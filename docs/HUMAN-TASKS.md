# What is left for a human

Everything here needs a device, a browser, an account, or a decision — the four things a
sandbox does not have. Nothing here is code. Each item says what to do, why it matters,
and what "done" looks like.

Ordered by what a judge meets first.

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

