> **Superseded flow/design:** the user subsequently approved welcome 1/3 → expenses 2/3 →
> language/currency 3/3 → first-trip form. See [ONBOARDING-REFERENCES.md](ONBOARDING-REFERENCES.md).
> The persistence/localization limitations below still apply; preferences are required before
> trip creation, not before viewing the tour. Font subsets have been regenerated for the new copy.

# Preferences first, then a short introduction

## Approved design

The user approved **language/home currency → two skippable intro pages → first trip**,
with restrained travel character. This replaces the long “first instalment” manifesto,
not unrelated app screens. No extra welcome/splash step or signup was added.

- One column, max 560dp, navy/off-white. A small bundled travel-photo crop provides
  context without implying it is the user's destination. Photo sources remain in
  [TRIP-STOCK-PHOTOS.md](TRIP-STOCK-PHOTOS.md).
- The content scrolls independently of the primary action. Controls have labelled
  click actions; swipes are an alternative, never the only way to proceed.
- Intro copy: **Coffee, trains, dinner.** / **See what the trip cost.**
  Real shared Record receipt rows and Stats amount blocks display labelled, ephemeral
  example data. Nothing is inserted into the store, and no permissions are requested.
- Back, Next, two selectable dots, Skip intro; no timer or automatic advance.
- Existing users with trips retain their current landing page. Settings offers replay;
  finishing replay returns to Settings rather than creating another trip.
- The first-trip form uses shorter labels and a compact heading. Sample and join-code
  entry points remain available there. Explicit `?seed=demo` reviewer links still work.

## Suggestions and persistence

`PlatformServices.preferredLocales()` reads OS/browser locale tags, without GPS, timezone,
IP lookup, network requests or permission prompts. The first supported language wins;
Traditional Chinese is not silently offered as Simplified Chinese. Currency is suggested
only from an explicit region in the **primary** locale. `en-IN` suggests INR; plain `en`
leaves the currency unset. Unknown/unmapped regions likewise require a choice.

A prior saved selection always wins. Selecting a different language does not change the
currency. Confirming setup stores preferences but no trip; a failed save cannot advance.
Completing/skipping the tour is also persisted before the first-trip form opens. A new
trip can use PLN while the person's home currency remains INR, for example.

Native persistence uses settings migration **8.sqm** with safe defaults; the migration
itself does not rewrite stored trips. When the traveller later changes the shared home
currency, existing trips' conversion target is updated while each trip's base currency and
expense values are preserved. Data export includes the settings. Browser trips, days,
photographs and rates persist in IndexedDB alongside the settings; language, home
currency and setup/intro completion additionally live in `ariadne.setup.v1` localStorage,
which is what lets the setup screen open on the right language before the record loads.
Blocked browser storage falls back to session-only data, and the browser storage
disclosure says which of the two you are in.

## Translation scope — explicitly incomplete

Setup, the two intro pages and the preference editor have keyed bundled translations for
en, ta, hi, fr, de, pl, es, ko, ja, zh-Hans and ar. Arabic setup is RTL. Non-English choices
show a translated warning that other app screens may still be English. The saved language
is not an assertion that the remaining whole-interface translation project is finished.
In particular the first-trip form, other pages/model notices, native dialogs and whole-app
RTL still need localization. Voice dictation remains English. Personal text is not translated.

Six bundled **Noto Sans-derived subsets**, 634,792 bytes combined, supply Tamil,
Devanagari, Arabic, Japanese, Korean and Simplified Chinese setup glyphs. Latin languages
use the existing Inter font. These are setup-specific subsets, not fonts for arbitrary
trip names or receipt text. They are not downloaded by the app.

- Upstream: https://github.com/google/fonts (`ofl/notosanstamil`, `notosansdevanagari`,
  `notosansarabic`, `notosansjp`, `notosanskr`, `notosanssc`).
- SIL Open Font License copies and upstream/output SHA-256 hashes:
  `core/design/src/commonMain/composeResources/files/onboarding-fonts/`.
- Derivative families renamed to Ariadne Setup; static weight 400; shaping tables retained.
- Reproduce with `tools/subset-onboarding-fonts.py <upstream-ttf-and-license-directory>`
  using fontTools. Regenerate/recheck glyph coverage when setup copy changes.

## Validation in this sandbox

- 112 adversarial tests passed after the initial redesign implementation; final results
  are recorded in the task response, not assumed from older build runs.
- Real SQLite migration from pre-onboarding settings preserves currency, theme, name and
  reminders; new preference fields round-trip through the actual SQL query.
- Code-point coverage checked against each script subset for its complete setup catalogue.
  Glyph presence is **not** proof of correct shaping or readable visual layout.
- Local Wasm compilation was attempted, but Gradle download failed with
  `SSLHandshakeException: Remote host terminated the handshake` before compilation.
- New browser interaction and preview fixtures are added, but have **not run** for this
  redesign here. The preceding turn's successful browser checks do not cover these changes.
- No claim of rendered/pixel match, Android/iOS build, native font shaping, keyboard,
  touch gesture, screen-reader or 200%-text success until those builds/checks actually run.

## Research used for the approved flow

- Apple HIG, Onboarding: https://developer.apple.com/design/human-interface-guidelines/onboarding
  (brief/optional explanations, interaction, contextual permission requests).
- MDN, Navigator.languages: https://developer.mozilla.org/en-US/docs/Web/API/Navigator/languages
  (ordered browser language preferences, possibly privacy-reduced).
- MDN, Intl.NumberFormat constructor:
  https://developer.mozilla.org/en-US/docs/Web/JavaScript/Reference/Global_Objects/Intl/NumberFormat/NumberFormat
  (currency is supplied explicitly; no universal browser saved-currency preference).
