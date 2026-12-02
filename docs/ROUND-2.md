# Round two — the polish list, and what it cost

Base: `2ef0df0` (merge of #46, the G/P design-system round). Work on
`arena/b337f471-ariadne`. Fifteen commits, 43 files, +3,476 / −881.

The round was a numbered list of defects: an A-series (attention, targets, touch),
a B-series (type, ground, "sparkle") and a numbered rebuild of the More page. This is
the record of what was changed, what was deliberately *not* changed, and what the
verification actually measured. Every claim below is a file you can open.

## The state it started from

`tools/kotlin-syntax-check.sh` type-checks nothing, so it cannot see a broken
`copy(bg = navy)`; `tools/contrast-check.py` did not exist. The palette had an
unchecked warm accent, five pages were printing `RoundedCornerShape(14.dp)` or
`(18.dp)` or `(22.dp)`, and the same trip on four pages was described four ways
("3 expenses", "1 entry", "1 waiting", "1"). Three of those were counts of three
different things; the fourth was a count with no noun.

## A-series — attention, targets, touch

**A1, the deck's waiting badge.** The shutter's badge said `1` and did nothing. It is
now a 44dp labelled target — "Open the 1 waiting photograph" — that opens the queue
from wherever you are, and the spoken text says *waiting for a figure*, which is what
the state is. `Nav.kt`, `AriadneApp.kt`.

**A2, one back control.** Two arrows with two hit areas and two weights became the
single 44dp circular outlined arrow, used by every stacked page. `79bf79b`.

**A3, the home panel.** The daily panel's waiting chip was a 30dp tap; it is 44dp. The
close-day pill inverted at night instead of printing a white slab on dark stock. The
budget bar and the pace figure were re-derived from the panel's own ground rather than
from the page's (`Bone.PanelBrass`, later removed — see "the reversal").

**A4, New Trip.** `Create trip` sat at the bottom of a scroll, so on a phone it was
below the fold behind a keyboard. It is a pinned bar: a bottom-aligned column under an
`edgeStrong` rule, with a 96dp trailing spacer on the content so nothing is ever
hidden behind it. `38f4cba`.

**A5, the add-expense microphone.** A 44dp filled white disc on the same navy as the
figure it was a shortcut for. Now a 40dp ghost control: hairline ring, mic mark, on the
card's own ground. `f396cf8`.

## B-series — type, ground, sparkle

**B1, one type scale, by role.** `TypeScale.kt`: `PageTitle` (italic serif, 34–56,
sentence case, one per page), `RowTitle` (sans semibold 17–18), `Money` (sans tabular
13–40), `EyebrowLabel` (the only capitals in the product). "New Trip" and "Trip" were
alternating between the upright condensed serif and the italic one; a card title was
sometimes serif 19 and sometimes sans 15. `74a2548`.

**B2, sentence case everywhere but the eyebrow.** Includes the trip-name title case,
which is display-only and never rewrites stored data.

**B3, the ground.** Background art bleeds to the window edge and ends by an alpha mask
against the page's own `bg`, never by a rectangle of paper: `Fade.Vertical` /
`Fade.Horizontal` in `TravelGlobeArtwork`, drawn with `BlendMode.DstOut`. The timeline
backdrop used to cut a 420dp block out of the page with `clipToBounds()` and lay two
gradient rectangles over it; it is now one faded picture and no clip. `2e637c2`,
`e5c841a`.

**B4, the paper's tooth.** `GrainOverlay()`: a fixed lattice of 3% black hairlines, one
every 7dp at a prime-ish row offset so the field never rules. Drawn, not imported —
a tiled texture would be a second asset to keep in step with a palette that has already
moved twice. `AriadneApp.kt` draws it once above the page ground.

**B5, one pace and three day states.** `dailyPace()` is a tested value type; a day is
`Open`, `Counted` or `Closed` and nothing else ("settled" was being used for both of the
last two, so it meant neither). One `DayCounts.summary` sentence is printed by the hero,
the timeline row, the record and the shutter badge. `57e0733`, `170fc20`.

**B6, honest notices.** Stats' trip scope is stated in one sentence in all three places
it can be chosen, and a rupee expense no longer claims it needs an exchange rate.

**B7, the timeline clip** — removed with the backdrop rewrite (B3); there is no
`clipToBounds()` left in `TabPages.kt`.

**B8, timeline identity.** Today's node on the thread was a second navy with a navy dot
inside it, and the word "Today" beside the day was a navy chip, so the warmest thing on
the page was the same colour as every closed day behind it. Today is now the blue at
double ring weight with the dot inside, and `PillButton` gained a `solid` state (paper
fill, hairline edge, ink label) so the timeline's one live control reads as a printed
button rather than as another tag. Past empty days say "Nothing kept" instead of
offering Add. `2fcaa3a`.

**B9, the photograph's page.** Rebuilt: chips, tap-to-edit, one quiet delete, no
competing second action. `c1f589a`.

## C — the More page

Grouped `MoreGroup` / `MoreRow` list in the order a traveller thinks: *Trips ·
Categories · Language & currency · The evening reminder* | *Export & backup · How
Ariadne works · Privacy* | `Ariadne 1.1.0`. "How Ariadne works" was a page with its own
route in this round: *The ritual*, *The three states of a day*, *What it will not do*,
each sentence a claim the code can back. The interface was later restored to PR #46
(`2ef0df0`), which does not have that route, so this paragraph describes the round and
not the current tree. The version
footer reads from `AppVersion`, which `tools/release-version-check.sh` holds identical
to `version.properties`. Seven unused More composables were deleted. `503ecb3`,
`03ff3c4`.

## D — shape, colour, spacing

**D1, radii.** Four values, named: `HairlineRadius` 3, `RadiusSmall` 12, `RadiusMedium`
20, `RadiusFull` 999. Eleven call sites were passing their own number (14, 18, 22, 24,
`RoundedCornerShape(50)`); every one now names a token, and anything nested derives its
corner from its container with `nestedCornerRadius`. `docs/DESIGN.md` states the rule.

**D2, a measured palette.** `tools/contrast-check.py` reads `Bone.kt`, computes the
pairs the app actually prints, and fails below 4.5:1 for text or 3:1 for a mark. It also
fails any hand-written `Color(0x…)` outside the theme package, because a hex in a page
is a colour that skipped the check. Two palette values were failing and were raised:
`InkFaint` `#64748B → #5F6E85` (4.31:1 on `PaperSunk`) and `NightInkFaint`
`#616C7A → #7F8B9A`. Six literals in pages became tokens (`Capture*`, `Onboarding*`).
**20 pairs pass, lowest 4.69:1.** `38f4cba`.

**D3, the trip name's spacing.** A destination is typed, pasted or dictated: the report
was a country name arriving out of a booking confirmation as "Tokyo,  Japan" and being
printed at 40sp with a hole in it. `normalisePlaceSpacing` collapses whitespace, takes
the gap out from before a comma and puts one after it; nothing else is touched, so
hyphens, accents, apostrophes and non-Latin scripts survive. The title-case pass used to
return the raw string as soon as it found a capital letter — which is why the defect
survived on a properly-typed name — and now runs the spacing pass in both branches.
`TripTitleTest` (8 assertions) covers the pasted double space, the missing space, the
space before the comma, a capitalised name, a lowercase name, 東京, and an absent
destination. `e5c841a`.

## The reversal: brass is gone

Round one added a warm accent (`Brass #B38446`, `BrassInk`, `NightBrass`, and
`PanelBrass` added this round) to separate *where you are in the story* from *the thing
to do*. The user's instruction for this round was explicit: **the scheme is navy, white
and grey; do not add brass.** It is removed — every token, both `Paper` accessors, its
eight contrast pairs and its `DESIGN.md` rows — and what it was doing is described
above: today's chip is solid navy with white on it, today's node is blue at double ring
weight, the tick in a chosen chip is the chip's own blue, the panel's budget bar and pace
figure are white like every other figure on it. `190141e`.

The instruction is the right one on the merits as well as by instruction: two meanings in
one hue is one meaning too many when the hue is the only warm thing on a page of cool
grey, and the navy already carries "this one, now" wherever it is asked to.

## What was verified, and what was not

Run on this branch, after the last commit:

| Check | Result |
| --- | --- |
| `bash tools/kotlin-syntax-check.sh` | 266 files, 0 syntax errors (parses only — not type checking) |
| `bash tools/a11y-check.sh` | every one of the 82 presses carries a label a screen reader can read |
| `python3 tools/contrast-check.py` | 20 pairs at or above their minimum; lowest 4.69:1 |
| `bash tools/release-version-check.sh` | `1.1.0 (2)` in both places |
| `core:model` tests via `kotlinc` + the kotlin.test shim | 138 passed, 0 failed |
| `TripTitleTest` | 8 passed, 0 failed |

**Not verified:** there is no Gradle, no Android SDK and no device in this sandbox, so
nothing here has been compiled as a whole module, rendered, or run. No screenshot in
`docs/shots/` has been regenerated this round; the two images there
(`01-home-phone.png`, `02-record-phone.png`) predate it and must not be read as
approval of the current build. The type-argument-level correctness of every edited
Composable rests on parsing plus review, not on a compiler.

**One known-open item**, small and not hidden: `Glyph.Place`'s KDoc carries the pin's
comment twice — a rewrite left the old paragraph above the new one. It is a comment, not
behaviour, and it is the only loose thread the round leaves behind.

### After the report was first drafted

Two follow-ups landed on the same branch, both from the list above rather than from the
defect list:

- **D4, the serif as a masthead.** Four `Body(serif = true)` sentences were running text
  in the display serif at 15–18sp, and `LineField` drew a value in the serif in one state
  and the sans in another, so a line changed shape when you opened it to edit. All five
  are sans now; `LineField` has no `serif` parameter at all. `23c2954`.
- **D5, the shape rule written down.** `docs/DESIGN.md` still described 2dp controls and
  a 1dp tag corner from the previous round while the code had been on
  `HairlineRadius`/`Small`/`Medium`/`Full` since D1. `bbc2f12`.
