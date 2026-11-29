# UI design audit and Newsreader

This pass supersedes the typography and decorative treatment in the earlier
More/camera reference refresh. The user chose **Newsreader**, replacing both
Instrument Serif and Inter Tight in the active UI. No trip, capture, settlement,
permission, storage or export logic is changed.

## Checklist

| Indicator | Finding and treatment |
| --- | --- |
| Arrows on every button | Removed the onboarding CTA arrow and redundant More shortcut/device-row arrows; labels now occupy the available space. Back, disclosure and navigation affordances remain where they explain an action. |
| Dots between words | Replaced UI copy's middle-dot separators with punctuation. User-entered text and exported/stored records are untouched. |
| Overused eyebrows | Removed the duplicate More/Home page labels. Shared page headers lead with the title and actions; meaningful journey context moves below the title. Field labels remain. |
| Cream backgrounds | Trip-summary stock and Trips card tint now use the neutral app palette. |
| One italic word in a headline | Shared headings and onboarding display text use upright weights; no decorative italic emphasis. |
| Sparkle icons | Dock capture now uses a camera. Removed drawn star ornaments; replaced the globe bitmap containing a sparkle with flat cartographic linework. Old unused resources/helpers are retained, not rendered. |
| Everything in a card | Untinted `Leaf` sections are open, ruled sections. More shortcuts/device tools and Settings groups are aligned lists. Cards remain for photos, explicit summary emphasis and form grouping. |
| “Quiet” | No user-facing promotional use found. Internal names such as `QuietAction` describe the control API and are not displayed. |
| Numbered sections | Shared mastheads/sections, Home/More decoration and legal-section numbering removed. Calendar dates and genuine onboarding step progress remain. |
| Pulsing green dots | No such indicator found. Active recording/loading feedback is not a decorative availability claim and remains. |
| Blurry hero glows | Removed the scanner soft-field calls and record radial wash. Shared globe art is now flat linework; the example receipt no longer has a large glow/shadow. |
| Instrument Serif | No longer selected by any UI font role. Newsreader is bundled locally; no remote font service. |
| Colored left borders | Removed decorative More, Settings, section-heading and capture-readout rails, including the spacing they reserved. Timeline progress lines remain data-bearing. |
| Three icon cards in a row | Onboarding benefits are a single aligned vertical list, not three equal icon columns. |
| Pills above headlines | No decorative marketing badges retained above page titles. Capture/closed-trip status and actual filters remain because they convey state or accept input. |
| “Real” | No promotional use found in screen copy. The Brazilian real currency name and implementation/test comments are not marketing copy. |
| Made-up stats | Removed invented onboarding totals, amounts and dates; the empty illustration is visibly labelled as an example. App totals remain calculated from records; explicitly requested demo fixtures remain separate from personal trips. |
| Two-word sentences | Replaced the English fragmented onboarding tagline with a complete sentence. Short action labels and factual statuses remain concise rather than being padded. |
| Sections fading on scroll | `Reveal` now displays content immediately with its modifier intact. User-triggered expansion and route transitions remain distinct from scroll decoration. |
| Dithering | No active UI dithering effect found. No replacement needed. |

## Typography and reflow

- `Bone.Reading` is Newsreader; the legacy `Serif`, `Sans` and `Mono` accessors all
  resolve to it. Keeping these API names avoids an unrelated call-site refactor.
- Material text styles use that family too. Settings' language/currency heading,
  adjacent preference headings, currency-search input and picker rows no longer
  fall back to a different Latin font. Non-Latin onboarding/language choices keep
  the bundled script-specific fonts needed to render their text.
- Newsreader text optical size 16 is instantiated at weights 400, 500 and 600.
  Tabular figures are supported and the existing amount style keeps `tnum`.
- Headings use medium/semibold upright hierarchy; line height accommodates the
  serif. Small shared labels have an 11sp floor and reduced letter spacing.
  Primary/outlined action labels can wrap instead of being confined to one line.
- More's title/settings action share one row. Removed rail/number gutters are
  reclaimed. Home's hero height now follows content instead of a fixed decorative
  block. Settings groups use aligned dividers rather than nested cards.
- Scroll containers, responsive layouts, tap callbacks and labelled targets remain.

## Font source and license

Google Fonts `ofl/newsreader`, latest font-directory revision at download:
`8b0a1d0f5983c89bc2b93f1b5fb55f9e252744b5`.

Source: <https://github.com/google/fonts/tree/8b0a1d0f5983c89bc2b93f1b5fb55f9e252744b5/ofl/newsreader>.
The upright `Newsreader[opsz,wght].ttf` was instantiated with fontTools at
`opsz=16` and the three weights above. The three static files total about 347 KiB.
SIL OFL 1.1 is bundled at `core/design/src/commonMain/composeResources/files/newsreader-OFL.txt`.
The later [font cleanup](FONT-CLEANUP.md) removes the six unused earlier font assets
and their obsolete standalone licenses in a separate deletion-only commit. The superseded, untracked Cormorant trial files
were discarded before staging.

## Verification and limits

Local: 189 adversarial checks plus 10 Python checks pass, including new font-budget,
font-role, licensing, camera-icon, section-mark and immediate-render regressions.
Kotlin syntax is not a Compose type check. CI must compile the final revision and
run the existing real shared-UI browser matrix at four viewport sizes.

The preview fixture set includes More, camera and Settings at 200% type; Settings
now also has small, landscape and night fixtures. Fixtures alone are not render
proof. Screenshot artifacts cannot currently be downloaded from GitHub's blob
storage in this sandbox, so local manual visual inspection is not claimed.
Hardware camera/OCR behavior is not reverified by this presentation-only pass.
