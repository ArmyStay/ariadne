# Reference-led onboarding (second design approval)

The user supplied three images and explicitly chose **welcome 1/3 → expenses 2/3 →
language/currency 3/3 → first-trip form**. This supersedes the earlier preferences-first
order in ONBOARDING.md. Skipping the explanation goes to step 3; it never bypasses the
language/currency confirmation or creates a trip.

## What changes
- Shared Compose screens, not a web-specific replacement or a full-screen screenshot.
- Large italic serif headlines, original airplane/cloud photography, a curved hero,
  navy pill buttons, soft travel landmarks, a tilted illustrative expense card and
  three icon-backed form panels. Night mode retains legible contrast.
- First-trip field values remain actual draft data. Reference names are placeholders,
  dates come from the clock, and trip/home currencies remain independent. Calendar
  chevrons open a real date picker; currency editing opens a searchable chooser.
- The expense illustration is sample data only, matching the supplied figures and
  labelled as illustrative in accessibility semantics. It never writes any records.
- Setup and onboarding completion save together on the last page; a failed write
  leaves both unconfirmed. Existing users' trips and saved preferences are retained.
- Back/Next, swipe and Skip all have explicit paths. Settings replay returns to Settings.

## Artwork provenance

User attachment `file_00000000c858821193e51cd74afcc1a1.png` supplies the original wing/cloud
photograph and footer. `file_0000000081f08211ba754ce8b836b6b5.png` supplies the airplane-window
crop. Decorative crops are `onboarding_wing.jpg`, `onboarding_landmarks.png` and
the `onboarding_window` PNG in the existing design drawable directory. Five isolated circular field glyphs are also cropped from the form reference. The status bar,
buttons and form labels were not retained in the assets; UI text is real Compose text.
The wing crop replaces the header/status area with a neutral sky band sampled from the
image. Footer/window alpha fades avoid rectangular seams. No runtime image requests.

`file_00000000ad248211bc1649bc0d74337d.png` is the expense-page layout reference; its
card, icons and copy are reconstructed as UI, not shipped as a flattened screenshot.
No illustrated dropdown or sample amount is presented as editable user financial data.

## Tests and limitations

The old test assertion that preferences must precede the tour was intentionally updated
because the user chose a different order. The stronger invariant—no first-trip form/save
before preference confirmation—remains tested. A new test verifies skip-to-preferences,
Back semantics, failed atomic saves and successful retry without creating a trip.

The browser gate reads the rendered primary button bounds and clicks that real position;
it has no model-mutating test API. It captures welcome, expenses and preferences at
320/393/820/1280 widths. New screenshots must be visually reviewed before claiming an exact
pixel match. OS status/navigation bars in references are not fabricated by the app.

The core flow is now translated into the same twelve languages (see
[LOCALIZATION-PLAN.md](LOCALIZATION-PLAN.md)); legal wording and the reminder sheet remain
English and are labelled on screen.
Reference intro copy has twelve bundled translations; script subsets were regenerated.


## Browser integration found by the real gate

Runs 46262265817 and 46262833108 compiled the production Wasm UI. The second run
passed both 320px and 393px onboarding flows but failed strict runtime checks with
`Cache.put() encountered a network error` during resource loading/navigation. The
upstream Compose reader uses CacheStorage in that load path. `BrowserResources` now
uses a same-origin HTTP reader with build-versioned URLs and an in-page byte cache;
it does not patch browser APIs, suppress rejection events or ignore missing assets.
The browser test remains strict. This is not a claim of an offline-capable website.
The explicit sample-review link also has a regression test: it must work without
silently marking a fresh user's preference setup complete.
