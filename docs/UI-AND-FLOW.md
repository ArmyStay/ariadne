# Ariadne — product, design and interface reference

This is the consolidated source-level reference for Ariadne's product behavior, design
language, and interface flows. It is not a roadmap or a changelog. The detailed surface
inventory was last fully reconciled on 2026-11-27 and has not been re-audited line by
line since then; confirm current behavior against the source and the
[automated checks](TESTING.md). Device and visual verification still require the
[human checklist](HUMAN-TASKS.md).

Screenshots are generated from the current source with `tools/run-preview.sh --shots`.
Generated frames are not maintained as proof that every described surface has passed
visual or device review.

**How strings are quoted here.** Exactly as they appear in the source. Two rules of the
design system change how they appear on screen and are worth stating once:

- **`Label`, `Action`, `OutlineAction`, `QuietAction`, `PageAction`, `Pill`, `StatusTag`
  and `MarkHead` uppercase their text.** So `Label("finished today")` renders **FINISHED TODAY**, and
  `Action("Create a trip")` renders **CREATE A TRIP**. The strings below are quoted in
  source form.
- **`Title`, `Body`, `Numeral`, `NavRow` and field placeholders do not.** A serif title
  reads as written, in sentence case.
- Text in `·` sets is a tracked `Label`; `—` is an em dash; `…` is a real ellipsis.

**Where the truth lives.**

| Question | File |
| --- | --- |
| What surfaces exist | `ui/app/src/commonMain/kotlin/com/ariadne/app/Route.kt` |
| What each route draws; the shell | `ui/app/.../ui/AriadneApp.kt` |
| The bar, the tabs, tab↔route mapping | `ui/app/.../ui/Nav.kt` |
| What the model can do | `ui/app/.../AppModel.kt` |
| What a screen can read | `AppUiState` in `Route.kt` |
| Home, Timeline, Preferences | `ui/app/.../ui/pages/TabPages.kt` |
| Stats | `ui/app/.../ui/pages/StatsPage.kt` |
| Everything else | `ui/app/.../ui/pages/*.kt` |
| Design primitives, palette, glyphs | `core/design/src/commonMain/kotlin/com/ariadne/design/` |

---

## 0. Glossary

| Term | Meaning in this codebase |
| --- | --- |
| **Trip** | A dated container for captures. Exactly one is *active*; photographs land in it. |
| **Capture** | One expense record. It may have a photograph or be entered manually; photo captures move through `QUEUED → EXTRACTING → NEEDS_AMOUNT / NEEDS_CONFIRMATION → CONFIRMED → ARCHIVED`. |
| **Stack** | The opened day's captures that still owe something, in pager order. Counted on Home and settled by Close Day. |
| **Sheet** | The capture editor that rises over the page after a photograph (`FramePage`, driven by `state.sheetCaptureId`). Not a route. |
| **Shutter** | The camera cover (`CaptureOverlay`, driven by `state.shutterOpen`). Not a route. |
| **The card** | The keepsake summary of a finished trip (`TripCardPage`). |
| **Fence** | The optional trip budget. Never called a target; over-spending is stated in the same voice as under-spending. |
| **Base / home currency** | Every total is stated in the base currency; the home currency is what a foreign amount is notionally converted back to. |
| **Plate number** | The `01`–`04` mark in a tab page's masthead (`Masthead(number = …)`). Pages outside the sequence pass `""` and get no mark. |

---

## 1. The shell

`AriadneApp(model, wide)` measures the available Compose window, then composes the shell.
Desktop and browser omit `wide`: they reflow at widths above 900 dp, including live
window resizing (no one-time DOM width and no permanently-wide desktop). Explicit
mobile/preview overrides remain available; Android retains its approved compact layout
on phones, foldables and tablets. Wide reading spreads are bounded and centred while
paper/artwork fills the viewport. This is window responsiveness, not hinge-aware
multi-pane positioning.

Inside the shell, in this order:

1. the current route's page (`Destination(route, …)`);
2. the **notice bar** (undo), if `state.notice != null`;
3. the **shutter cover**, if `state.shutterOpen`;
4. the **sheet**, if `state.sheetCaptureId != null`;
5. the **bottom dock**, if the route supports it and neither capture overlay is open.

The shutter and sheet are layered over the page, not placed as full-height siblings in
its content column. The sheet draws after the shutter, and the dock is hidden under either
overlay.

### 1.1 The bottom dock (`Nav.kt`)

A Material 3 `NavigationBar`, `containerColor = paper.raised`, zero tonal elevation, four
destinations around the central shutter's reserved slot:

| Slot | Content |
| --- | --- |
| 1 | **HOME** — today's record and recent expenses |
| 2 | **TIMELINE** — trip overview and its days |
| 3 | *empty* — a reserved central seat for the shutter |
| 4 | **STATS** — spending breakdown and daily totals |
| 5 | **MORE** — Trips, manual entry, profile/settings, privacy, and terms |

- Item labels are 11sp, sentence case, tracking 0.2sp: `Home`, `Timeline`, `Stats`,
  `More`. Settings is reached from More rather than occupying its own tab.
- Selected item: `paper.ink` icon and text on a `paper.sunk` indicator.
- The **shutter** is a `FloatingActionButton`: 56dp, `CircleShape`, **`paper.navy`**
  (`#1C3155`, sampled from the supplied dock artwork; `paper.edge` when a trip is
  closed), aligned top-centre and offset up 20dp. Its mark is the `ApertureGlyph`.
  The FAB's accessible name remains `Take a photograph` (with the trip-wide waiting
  count when present).
- **Badge** beside the shutter, never over it: a `paper.blue` numeral on `paper.raised`,
  anchored to the shutter's End and offset `x = 28dp, y = 14dp`, with a **44dp minimum
  touch box** so it is a control rather than a label. It used to sit at `x = 6dp,
  y = -4dp` with the same 44dp box, and that box contained the shutter's centre at all
  four demo viewports — tapping the middle of the camera opened a waiting photograph
  instead. The demo gate reported it as `desktop home: timeout … route=detail`; the
  offset, not the touch size, was the fix. `tools/android_build_config_test.py` checks
  the arithmetic.
- **Content descriptions**: a stacked Trips or Preferences dock includes its actual
  history parent; the FAB says `"Take a photograph"`,
  `"Take a photograph. N waiting for a figure"`, or
  `"A closed trip takes no photographs"`.

### 1.2 Where the bar is, and where it is not

`showsTabBar()` is one `when`:

| Bar | Routes |
| --- | --- |
| **shown** | `Home`, `Days`/`Timeline`, `Stats`, `More`, `Record`, `Trips`, `Preferences`, `ManualEntry`, `DataExport`, `PrivacyPolicy`, `Terms`, `Search` |
| **hidden** | `Onboarding`, `NewTrip`, `Capture`, `CloseDay`, `TripCard`, `Detail`, `Frame` |

`Route.tab()` maps `Home→Home`, `Days/Trip/Record/CloseDay→Timeline`, `Stats→Stats`,
and `More/Trips/Preferences/Settings/ManualEntry/TripCard→More`. Other stacked pages
have no selected destination.

### 1.3 The notice bar (`NoticeBar` in `AriadneApp.kt`)

A full-width strip above the dock: hairline, then one row —
the notice text in a tracked `Label` (10sp, `inkSoft`), an optional action
(`QuietAction`, `paper.blue`) and always `close` (`inkFaint`). The row is a
`LiveRegionMode.Polite` live region, so an undo offer is announced.

Notices are deferred while the shutter or photograph sheet is open so they cannot
obstruct the capture decision.

### 1.4 Where the app opens

The app holds on a quiet startup page (`StartupPage` in `AriadneApp.kt`) while settings
and trips are read, so a returning person never sees the first-run welcome page flash
before their saved destination appears.

It is set like a cover, not like a spinner:

- `Ariadne` in Instrument Serif at 62sp, centred, then a 62×2dp rule in `paper.blue`;
- **OPENING YOUR RECORD** — a `Label` at 9sp, tracking 2.6sp, `paper.inkSoft`;
- a serif italic line, centred, 17sp: *“Every journey / leaves a trace”*;
- the globe-and-flight artwork hanging off the bottom edge — `TravelGlobeArtwork` at
  full width, `aspectRatio 0.5333`, `ContentScale.Crop`, offset `y = +120dp` from the
  bottom end, at 94 % opacity (22 % on night stock). Its top edge is dissolved by a
  `verticalGradient` in `paper.bg` (`0 → 1`, `0.34 → 0.55`, `0.55 → transparent`), so
  the wallpaper joins the paper without a seam. The aeroplane lands at about 56 % of
  the frame;
- at the foot, `StartupBar`: a 150×3dp hairline track in `paper.edgeStrong` with a
  34 %-wide `paper.navy` segment sweeping along it (`infiniteRepeatable`,
  1300 ms, `RepeatMode.Reverse`) — a sweep, not a percentage, because nothing here can
  measure the wait;
- under it, **PREPARING YOUR JOURNEY** — 8sp, tracking 2.6sp.

`startRoute(hasAnyTrip, hasOpenTrip)`:

| Device state | Opens on |
| --- | --- |
| No trips, setup or introduction unfinished | `Onboarding` |
| No trips, setup and introduction finished | `NewTrip` |
| A trip is open | `Home` |
| Trips exist, all closed | `Trips` (the register) |

---

## 2. Navigation

### 2.1 The route set

| Route | Draws | Bar | Reached from |
| --- | --- | --- | --- |
| `Onboarding` | `OnboardingPage` | no | cold start with no trips |
| `NewTrip` | `NewTripPage` | no | Onboarding **Create my first trip** after setup; Trips **BEGIN A NEW TRIP**; Home no-trip **START A TRIP** |
| `Home` | `HomePage` | yes | start, **HOME**, Trips **HOME** |
| `Days` | `TimelinePage` | yes | **TIMELINE** |
| `Trip` | `TimelinePage` | yes | legacy route redirected to Timeline |
| `Stats` | `StatsPage` | yes | **STATS** |
| `More` | `MorePage` | yes | **MORE** |
| `Record(day?)` | `RecordPage` | yes | Timeline plate, record's day tabs, Home **THE RECORD** row, Timeline **RECORD**, Search **RECORD**, Close day **BACK TO THE DAY**, Detail **LEAVE IT OPEN** |
| `CloseDay(day)` | `CloseDayPage` | no | Home **CLOSE DAY**, Stats **CLOSE TODAY**, record **CLOSE DAY**, the shutter page's **TODAY** |
| `Detail(captureId)` | `DetailPage` | no | any receipt line or photograph; Close day **EDIT**; sheet **OPEN THE WHOLE PAGE** |
| `TripCard(tripId)` | `TripCardPage` | no | Trip **THE CARD** / **CLOSE THE TRIP**; Home closed **SEE THE CARD**; Preferences **CLOSE THE TRIP** / **SEE THE CARD** |
| `Trips` | `TripsPage` | yes | More **TRIPS**; register itself from `startRoute` |
| `Search` | `SearchPage` | yes | Home **SEARCH WHAT YOU KEPT** row, record **SEARCH** |
| `Preferences` | `PreferencesPage` | yes | More **SETTINGS & PROFILE** |
| `ManualEntry` | `ManualEntryPage` | yes | More **ADD MANUALLY**; Home manual-entry action |
| `DataExport` | `DataExportPage` | yes | Preferences **EXPORT ALL DATA AS A ZIP ARCHIVE** |
| `PrivacyPolicy` / `Terms` | `LegalPage` | yes | More **PRIVACY POLICY** / **TERMS OF USE**; both are marked drafts |
| `Capture` | `CapturePage` | no | **only** `openCapture()` with no trip or a closed trip, and Escape from the pager (desktop) — legacy (§9) |
| `Frame(captureId)` | `FramePage` as a page | no | **only** a restored route — legacy (§9) |
| `Settings` | `PreferencesPage` | yes | retired name, still resolves |

### 2.2 The stack, Back, Escape

- `go(route)`: moving **between** destinations replaces the stack; moving **into** a page
  pushes the current route onto `history`; any navigation clears the capture overlays.
- `back()`: closes the sheet → closes the shutter → closes the reminder question (which
  is an answer, so it is written) → pops `history` → returns `false`, which is the app's
  cue to leave.
- `canGoBack` = an overlay is open **or** `history` is not empty.
- A stacked page with a history parent shows a consistent top-left **BACK TO [PARENT]**
  action; its destination is read from the same route history as system Back.
- Escape mirrors Back for overlays; on the pager it leaves for `Route.Capture`.

### 2.3 The three overlays

| State | Drawn by | Opened by | Closed by |
| --- | --- | --- | --- |
| `shutterOpen` | `CaptureOverlay`, full cover | `openCapture()` with an open trip; the FAB; record **CAPTURE**; record **ADD A PHOTOGRAPH**; Home **TAKE PHOTO** | **CLOSE**, Back, Escape, taking a frame |
| `sheetCaptureId` | `FramePage`, photograph sheet | one successful photo from camera or picker | **KEEP FOR LATER**, **OPEN THE FULL EDITOR**, Back, Escape |
| `reminderSheetOpen` | `ReminderOverlay`, the evening reminder question | `offerReminderOnce()` once a trip exists; Settings' evening row | **SET THE REMINDER**, **TURN IT OFF**, **NOT FOR ME**, **NOT NOW**, the scrim |

Picking multiple photographs files them into the shutter's day and returns to the
underlying page. A single picked photograph opens the same sheet as a camera photo.

The **day sheet** is drawn inside `CaptureOverlay`, not by the shell, so it is not a
fourth entry in this table: it is the shutter's own choice of day, and it closes with
**DONE**, the scrim, or a day.

The reminder panel is drawn **last**, over the page, the notice bar and the dock — it is a
question about the app rather than about where you are in it — and it is suppressed while
the shutter or the photograph sheet is open, because a question asked there is a question
interrupting a photograph.

### 2.4 Desktop keys (`handleKey`)

| Key | Where | Effect |
| --- | --- | --- |
| Escape | anywhere, overlay open | closes the overlay |
| Escape | `CloseDay` | `go(Route.Capture)` |
| Enter / NumPadEnter | `CloseDay` | `confirmCurrent()` |
| J / ↓ · K / ↑ | `CloseDay` | `next()` · `previous()` |
| 0–9, `.` | `CloseDay` | type into the amount |
| Backspace | `CloseDay` | delete a digit |

No other page responds to keys.

---

## 3. The flows, with the controls named

### 3.1 First run

`Onboarding` now follows the user-approved references: welcome **1/3**, expenses **2/3**,
then language and home currency **3/3**. **Skip for now** goes to preferences, not the trip form.
Only a successful final preference/completion save opens `NewTrip`; **Create trip** remains
an explicit action and is the first operation that creates a real trip. The landing choice
is the traveller's shared home currency and the default for new trips. Existing trips keep
their own base currency; changing home currency updates their conversion target without
rewriting expense amounts.

**Try a sample trip** and **Join with a code** remain secondary actions on the first-trip
form. The explicit browser reviewer link `?seed=demo` can still open sample data directly.
Existing users with trips are not forced through setup again.

### 3.1b Two phones, one ledger

1. A closed day → **THE CODES** (trip page) or wherever the hand-off is offered →
   `HandoffPage`.
2. **COPY THE TRIP CODE** → sixteen characters after `AR1`; the other phone types them
   into `JoinTrip` and the plan exists there.
3. **COPY THE DAY** → one line per confirmed figure on that closed day; the other phone
   pastes it under `their figures` and taps **ADD THEIR FIGURES**.
4. The same line pasted twice is refused by its fingerprint: `That ledger is already on
   this trip.`

### 3.2 The everyday loop

1. FAB (or record **CAPTURE**, or record **ADD A PHOTOGRAPH**) → `CaptureOverlay` over
   the same page. Opened from a day's record, the shutter files into that day; opened
   from the dock, it files into today. Under the frame it says which:
   `THIS GOES ON TODAY, 27 NOV`, or `THIS GOES ON 24 NOV`.
2. **LIBRARY** instead of the plate → the system picker, the desktop's file dialog, or
   the browser's file chooser → `importPhotos()` → filed on the selected day. A single image opens its review sheet; a batch goes to the waiting stack.
3. Tap the plate → `capturePhoto()` → the saved photograph appears in the sheet over the
   same page.
4. **KEEP FOR LATER** is the primary action; **OPEN THE FULL EDITOR** is secondary.
   The amount is not required on the post-capture path. OCR remains unconfirmed until
   Close Day.

Camera permission is requested on first entry on Android, not at app launch. Denial
leaves Library and **Skip photo · enter manually** usable; the latter opens the shared
manual editor with the selected date and creates no record until Save. The date sheet
only offers elapsed days within the trip. Failed sensor/glasses captures create no
placeholder expense. See [TESTING.md](TESTING.md) for automated verification limits.

### 3.3 Settling a day

Home **CLOSE DAY** / record **CLOSE DAY** / Stats **CLOSE TODAY** → `CloseDay`, one card
at a time: **YES, SAVE IT** or **NO, LET ME ENTER IT**; **CONFIRM**; **KEEP IT WITHOUT AN
AMOUNT**; **EDIT**; **EARLIER**/**LATER**; **CONFIRM N READY**; **CONFIRM REST AS NO
AMOUNT**; **CLOSE THE DAY** → the summary → **BACK TO THE DAY**.

### 3.4 Reading the record

`Days` → a day row on the timeline spine → `Record(day)`: receipt lines → `Detail`; **CLOSE DAY**;
**SEARCH**; **TRIP**.

### 3.5 The card

`Trip` → **CLOSE THE TRIP** (or **THE CARD**) → **COPY TEXT** or
**SAVE PNG**. PNG export uses the platform's local save/share surface; no server is used.

### 3.6 Registers, settings, switching

`More` → **TRIPS** → tap a row (`switchTrip`); **SETTINGS & PROFILE** → `Preferences`.
Settings keeps a local display name, appearance and currencies, provides the ZIP export
action, and holds the evening reminder (see 3.7). **ADD MANUALLY** saves a confirmed expense without a photo or OCR queue.
Privacy and terms are in-app drafts that need review before publication.

### 3.7 The evening reminder

One line a day, at an hour the person chooses, saying how many photographs are still
waiting for a figure. It is the only thing in the app that can speak while the app is
closed, and the only thing in the app that asks for a system permission.

There is no push service. Nothing is sent from a server, no device token exists, and the
app has no account to attach one to. What happens instead is one of three honest things,
and the panel says which:

| Where | What actually happens |
| --- | --- |
| Android, permission granted | An inexact daily `AlarmManager` alarm plus `ReminderReceiver` → one notification on the `evening` channel, the app closed or not. Re-armed at every launch; no boot receiver, so a reboot needs the app opened once. |
| Android, permission refused | Nothing in the tray. The line appears inside the app once a day, at or after the hour, while the app is open. |
| Desktop, iOS, browser | Nothing in the tray. The same in-app line. |

**The offer.** Once, and only after a trip exists: a popup over whatever page is showing
(`reminderIsOffer`), with EARLIER / `HH:MM` / LATER, the sentence about what will be
delivered, **SET THE REMINDER**, and **NOT FOR ME**. Declining counts as an answer:
`reminderAsked` is written either way, so the question is asked once in a
lifetime — the same panel reached later from Settings does not bring it back.

**The setting.** Settings → **V · the evening** → a `Date` icon row reading
`Reminder · every evening at 20:00` or `Reminder · off`, with the same panel behind it.
When it is on, the row carries the honest line underneath: `One notification a day, from
an alarm on this phone. Nothing leaves the device.` — or, where that is not what this
build does, the sentence that says so.

**Changing the hour** while it is on re-arms immediately: a time you moved and did not
get is a setting that lied. **TURN IT OFF** cancels the alarm and writes the setting.

**Nothing to remind about** is not a reminder: the in-app line is skipped before the
trip's first day, and the popup never appears with no trip.

---

## 4. State the UI reads

| Field | Read by |
| --- | --- |
| `route`, `history`, `canGoBack` | the shell |
| `shutterOpen`, `sheetCaptureId` | the shell (overlays) |
| `shutterDay` | the shutter's day line and day sheet; `capturePhoto`, `importPhotos` |
| `theme`, `displayName` | `AriadneApp` → `AriadneTheme`; More, Settings |
| `reminder`, `reminderAsked` | Settings' evening row; the reminder panel; `AppModel`'s daily tick |
| `reminderSheetOpen`, `reminderIsOffer`, `reminderNote` | `ReminderOverlay` and the row's note; written by `openReminderSheet`, `offerReminderOnce`, `enableReminder`, `disableReminder` |
| `trip` | every page |
| `today` | Home, Record, CloseDay, Preferences, Search |
| `dayCards` | Home, Timeline, Record, Stats' "Close today" |
| `dayCaptures`, `dayTotalMinor`, `dayCurrency`, `dayPerCurrency`, `dayUnconverted`, `dayRateDates` | Home, Record, CloseDay, Detail |
| `tripPerCurrency`, `tripTotalMinor`, `tripUnconverted` | Timeline, Stats, Trip Card |
| `stack`, `stackIndex`, `amountInput` | the current day's Close Day flow and Home |
| `tripPending` | the Timeline dock badge and shutter's trip-wide waiting action |
| `dayCapturesAll`, `dayFigures` | Home, Timeline, Stats, the sheet's lookup |
| `categoryTotals` | Stats, Timeline, Home |
| `detail`, `detailAmount/Merchant/Note/Category` | Detail, the sheet |
| `storageDisclosure`, `rateDisclosure` | Preferences |
| `searchQuery`, `searchResults` | Search |
| `trips`, `activeTripId` | Trips, Timeline, Home, More |
| `draft` | NewTrip |
| `railDocked` | every tab page |
| `notice` | the notice bar |
| `busy`, `failureNote` | Preferences, the sheet |
| `deleteArmed`, `cardCopied` | Preferences, TripCard |

---

## 5. Every surface, in full

The current refresh adds a photo-free manual expense form, a local ZIP data-export flow,
the four-destination dock, and a welcome screen without a demo-roll choice. Home now
summarizes the active trip/day and recent expenses; Timeline combines the trip overview
with its day list; Stats includes daily spending; More opens Trips, Settings & Profile,
manual entry, and the in-app legal drafts. Fresh settings default to Light appearance.
The detailed surface descriptions below remain subject to device-level visual review.

Each tab page is framed by `TabPage`: a scrolling column, the hanging margin on a wide
window with a scroll rail, and a bottom spacer of 96–104dp so the bar never covers the
last row. Non-tab pages use `ScrollingMargin` or a bare column.

### 5.1 Onboarding — `OnboardingPage.kt`, no bar

The three user-supplied visual references define this flow. Onboarding is capped at
520dp on larger windows, with scrollable content and a reachable primary action. The
welcome uses the original wing/cloud image, curved image edge, italic serif heading
**Every journey, remembered.**, progress pills and **Get started**. The expenses page
uses **Track your expenses effortlessly.**, a tilted illustrative card, three benefits,
**Next**, and **Skip for now**. The third page confirms language and home currency in
the same travel style. All three retain actual text, semantic actions and RTL support.

Currency suggestions still require an explicit primary-locale region. User preferences
are saved before opening the first-trip form, without creating records. The 12 setup
catalogues and script-font subsets are bundled, and the core flow — Home, Timeline, Stats,
More and Add expense — draws its own words from the same twelve catalogues
(`tools/i18n/`, 201 keys). Legal wording, the reminder sheet, the assistant's replies and
the Android document picker remain English and are labelled as such on screen.
Human review of localized text remains on the checklist in [HUMAN-TASKS.md](HUMAN-TASKS.md).
Exact rendered fidelity must be reviewed against the new screenshots, not older checks.

### 5.1b Join a trip — `JoinPage.kt`, no bar

`Masthead(number = "01c", eyebrow = "a trip, shared", title = "Join a trip", italic = true,
lede = "Type the code they read out. Sixteen characters, in groups of four.")`

| Element | Text |
| --- | --- |
| field | label `the code`, placeholder `AR1-K7QM-2X9B-4HDR-8TQP`, capitals, no autocorrect |
| as it reads | label `this is the plan`, then the dates as a `Title` (`2026-12-03 to 2026-12-08`), then `INR · budget 40,000.00` |
| if it does not read | the reason in the serif: `A trip code is sixteen characters after AR1 — this one has 4.` · `One character is wrong — check the code and try again.` · `'X' is not one of a code's characters.` |
| field (after the readback) | label `what to call it here`, placeholder `the shared trip` |
| primary | **JOIN THIS TRIP** (`joinTrip()`) — only offered once the code reads |
| footnote | "A code is a copy, not a link. The plan lands on this phone and stays yours — nothing here updates when theirs does." |
| quiet | **NOT NOW** (`back()`) |

The readback is the point of the page: a wrong character is a sentence here, not a trip in
the register with the wrong dates on it. The name is asked for because the code does not
carry one (§9).

### 5.2 New trip — `NewTripPage.kt`, no bar

The reference heading is **Your first trip** (or **Your next trip**), with *Plan. Track.
Spend.*, an airplane-window crop and a landmark footer. Three rounded panels group:
(1) trip name/destination, (2) dates, (3) currency/budget. Dates are real calendar controls;
currency opens a searchable chooser. All draft data and validation remain in AppModel.
Reference names/budget are placeholders; real dates and currencies are not hardcoded.

**Create trip** is a navy pill action. **Try a sample trip** and **Join with a code** remain
secondary first-trip paths. The Back control returns a first-time user to preferences.

### 5.3 Home — `HomePage` in `TabPages.kt`, Today tab

A trip whose dates are all in the future is a real state — every day of it has a card —
and Home says which one it is in: the balance panel's status reads **NOT BEGUN YET**
instead of `Finished today` / `N waiting today`, and the rail's date is labelled
**STARTS** rather than `today`.

**Header.** `HomeHero`: the `01 - ARIADNE` plate, current trip name in large Instrument
Serif italic, and `PLAN / TRACK / SPEND`. The globe-and-flight artwork is rendered at
its full **310 by 581 dp** source ratio (350 by 657 dp wide), pinned `TopEnd`, and clipped
to the hero. A 72 dp downward placement reveals the plane and globe limb in the upper
right, while the paper wash protects the title on the left. A second wash starts at the
hero's lower third and fades the artwork into the page background. It bleeds 12 dp past
the scroll rail at the right before fading back to the page stock. The balance panel's
crop follows the same globe scene beneath its deeper navy overlay.

The hero's height is its content's, not a fixed box: the block measures a little over
the display line (62–66 dp) plus the dated subtitle, so the gap between the eyebrow and
the title is the type's own leading. A fixed 158–190 dp box with the words centred in it
left a hole under the rule on a short name — "korea" sat under a gap wide enough to read
as a missing element — and gave back nothing when the name was long.

**Night stock.** `TravelGlobeArtwork` prints one of two paintings: `home_globe` on light
paper and `home_globe_night` at night, chosen from `Paper.isNight` (or an explicit
`night` argument). Passing the palette through rather than brightening the day painting
is what lets the artwork stay at the brightness it was made for while the type over it
keeps its contrast. The navy balance panel is dark in both themes and keeps the day
painting, which is why it passes `night = false` explicitly.

**Rail (wide).** `today` = today's ISO or `—`; `days` = the trip's length; `closed N`;
`waiting today` = `stack.size`; `on this day`.

**Open trip, top to bottom:**

1. a dark, rounded balance panel: the correctly scoped `tripTotalMinor`, today's figure,
   the waiting count when there is one, and **Close Day** (`openCloseDay(today)`) — or
   **Set a budget** when the trip has no fence. Globe artwork is repeated at low opacity
   inside the panel. It carries no per-day pace line: the pace belongs on Stats, beside
   the report window it is measured over, and two figures under one headline read as a
   dashboard;
2. one wide **pill**, **Add an expense manually** (filled disc, `Glyph.Plus`), opening the
   photo-free form, with a **56 dp round microphone** (`MicDisc`) beside it — the home
   page's voice entry (see below). The card is a pill rather than a panel because it
   floats between the balance and the ledger;
3. `MarkHead` **The Trip** with the trip's start and end dates on the right;
4. four `HomeLedgerRow` rows in one hairline card — a serif name over a tracked caption:

| Row (serif name) | Caption | Lands on |
| --- | --- | --- |
| `Trips` | `the register` (one trip) / `N in the register` | `Trips` |
| `Timeline` | `N of M days closed` | `Days` |
| `The record` | `nothing kept today` / `N kept today` | `Record(today)` |
| `Search what you kept` | `by shop, price, day` | `Search` |

5. closing line: "No account. No sync. The record stays here."

The recent-entries strip that used to sit under the ledger is gone: the four rows above
it already answer "what have I kept", and on a phone the strip pushed the last two rows
of the index below the fold.

**The home microphone.** Opens the shared `Route.ManualEntry` page and requests an
offline English dictation. Android uses the bundled Vosk model, never a recognition-service
intent or online fallback. The model warm-up and listening state show an animated buffer
indicator. A spoken price is parsed into a proposed amount and must be confirmed before it
fills the amount field; the expense itself is still saved only when **Add Expense** is
pressed. Speech without a recognizable price is appended to Notes and remains editable.
Cancel, permission denial, leaving the page and backgrounding stop the recording. See
See [HUMAN-TASKS.md](HUMAN-TASKS.md#android-device-checks) for device verification limits.

**No trip.** The Home text explains either first-run or all-trips-closed state, then
**CREATE A TRIP** (`startEmptyTrip()`). With no trips, **OPEN THE TRIP REGISTER** is
also available. There is no demo-roll option.

**Closed trip.** Body — *"This trip is closed. Nothing new can be filed against it; the
record and the card stay exactly as they were."* → **SEE THE CARD** → **THE REGISTER**.

### 5.4 Timeline — `TimelinePage` in `TabPages.kt`, Timeline tab

The page is built on the reference: a watercolour globe hung off the top-right corner,
a masthead set over it, then **THE JOURNEY** and **THE DAYS** as two bar-marked
sections. It is the one tab with a picture on it.

**Backdrop.** `GlobeSky` (`core/design/.../Sky.kt`, the asset
`core/design/src/commonMain/composeResources/drawable/globe_hero.png`) — the earth's limb
with a plane crossing it, keyed to transparency so it sits on the paper with no edge.
Size 322×434 dp on a phone, 470×633 wide; offset `x = +52 dp` (`+96` wide) and
`y = −24 dp` (`−44` wide), so it bleeds off the page edge. It is drawn by `Page`'s
`backdrop` slot — behind the content and *outside* the scroller, so it stays put while
the days move — carries `contentDescription = null`, and prints at 18 % on night stock.
It cannot be tapped.

**Header.** `Masthead(number = "02", eyebrow = trip name \| "Timeline",
title = "Timeline", titleSize = 50 sp (76 wide), lede = "The journey and every day in
it.", trailing = QuietAction("Record") → Record(today), color = paper.ink)`. Upright, not
italic. On screen:

```
02 — KOREA                                   RECORD
                                              ‾‾‾‾‾‾
Timeline
The journey and every day in it.
________________________________________________________________
```

**Rail (wide only).** `closed N`, `open N`, `the trip as a run of days`.

**I · THE JOURNEY** — `MarkHead("The journey")`: a 2 dp upright ink bar, 12 dp, then the
tracked label. Under it:

1. the trip's name as a serif `Title`, 34 sp (46 wide) — `Korea`;
2. `KOREA · 2026-11-27 — 2026-12-03` — name, start, em dash, end, 9 sp tracked,
   `paper.inkFaint`;
3. **SPENT SO FAR** (9 sp, tracking 0.4) in the trip's base currency, with an optional saved-rate home-currency estimate below it, set
   in the *serif* at 33 sp (44 wide) — `₹0.00`. It is the sum of `state.dayFigures`,
   which `loadTripDays` converts per capture, so it is one currency's money;
4. opposite it, on the same baseline: `0 OF 7 DAYS CLOSED`;
5. a calendar-progress bar and day-of-trip label. It counts dates reached, independently
   of the number of days manually closed.

**II · THE DAYS** — `MarkHead("The days")`, then one row per day of the trip — every
day, empty ones included — each opening `openRecord(day)`:

- the spine fills through past days, marks today with an outlined navy dot and a partial
  segment, and leaves future days pale. Before departure the progress is empty; after
  the scheduled final day it is full. Calendar progress never confirms entries or closes
  days automatically;
- the date as a printed block: `27` in the serif at 30 sp, then `NOV`, then `FRI`
  (9 sp tracked, `paper.inkFaint`);
- an upright hairline between the date and the content, the height of the row;
- a `StatusTag` — a rounded wash, `paper.blueWash` behind `paper.blue`: **IN THE RECORD**
  (closed), **SETTLED**, or **N TO SETTLE** for past records; today is explicitly named,
  and future dates say **UPCOMING** / **Still to come**, never Settled;
- one line under it — **NOTHING KEPT**, or `3 KEPT · ₹1,240.00` (10 sp, tracking 1.5,
  `paper.inkMid`);
- a chevron at the row's centre in `paper.inkFaint`, and a hairline under the content
  only (not under the date);
- the whole row is one tap target (`Modifier.tap`) and one TalkBack node, described as
  `2026-11-27, in the record, nothing kept`.

The wall-clock date refreshes on navigation and in the existing 30-second model loop,
so crossing midnight does not require closing the day or recreating the app.
The row's minimum height is 84 dp and it grows with the text: the spine and the column
rule fill whatever height the date block takes.

**Empty.** *"A trip has no days until it has dates."* + **START A TRIP**
(`startEmptyTrip()`), with the globe and masthead still drawn behind it.

### 5.5 Record — `RecordPage.kt`, stacked over Days

**Header.** `Masthead("", eyebrow = trip name \| "Record", title = "The record", trailing = PageAction("Capture") → openCapture(shown))`.
The capture is carried into the shutter: opened from Tuesday's record, it files into
Tuesday.

**Backdrop.** A quiet viewport-sized wash and postmark-style lines stay fixed behind
the scrolling record. The decoration never intercepts taps or changes the receipt list.

1. the day being read as a serif `Title` at 24sp: `2026-11-27` or **No day yet**;
2. a horizontally scrolling strip of day tabs (day number + month; closed days on
   `paper.sunk`, selected tab with an ink border) — each tab opens `Record(day)`;
3. the day's receipt lines: index, photograph thumbnail, title, state label
   (`Needs an amount`, `Confirmed`, …), the figure **with its symbol** (`฿450.00`,
   `₹1,240.00`) or `—`; each → `Detail(id)`;
4. if the day is empty: *"Nothing kept on this day. An empty day is still part of the
   trip — it is the one you spent walking."* + **ADD A PHOTOGRAPH** (`openCapture(shown)`);
   if the day has not happened yet — every day of the trip has a tab from the moment the
   trip exists — the page says *"This day hasn't happened yet. There is nothing on it —
   it is the part of the journey still ahead."* with **GO TO TODAY** (`openRecord(today)`),
   the header's **CAPTURE** is not drawn, and **CLOSE DAY** is disabled;
5. a rule, then the day's per-currency rows (`THB` + `฿2,555.00`), then **Tallied** with the
   day total, prefixed `≈` when anything was converted;
6. `ConversionNote`: `≈ converted at the rate for 20 Nov` (one rate) or
   `≈ converted at the rates in force 18 Nov – 20 Nov`, and for money that could not be
   converted, `฿2,555.00 not counted — no THB rate yet`;
7. when captures are still open: *"1 card is still open. Nothing is in the total until
   you close the day — the figures above are what the photographs said, not what you have
   confirmed."* (plural: `N cards are still open. …`);
8. **CLOSE DAY** (`openCloseDay(shown)`, accent; disabled when the day or the trip is
   closed);
9. **SEARCH** → `Search`, **TRIP** → `Trip`;
10. footnotes and the second closing control:
    - trip closed: *"This trip is closed. The record is readable and its card is yours;
      nothing can be added to it."*
    - day closed: *"This day is closed. Its cards can still be edited from here."*
    - day open: **CLOSE THIS DAY** (`closeDay(shown)`).

### 5.6 Close day — `CloseDayPage.kt`, no bar

**Top.** A row: `Title("Close day", 30sp/40sp, italic)` on the left, and on the right
`spent` + the day's figure (19sp); under it the day — `15 Nov` or `today` — then the card
counter `plate 3 of 7` with **EARLIER** (`previous()`) and **LATER** (`next()`).

**The card.**

- the photograph, or the engraved plate when there is no image;
- the merchant title (`Receipt · 21:09` when nothing better is known);
- the state line: `kept without an amount` / `nothing read — type it, or leave it` /
  `read from the photograph`;
- **EDIT** → `Detail(captureId)`;
- `Amount` + the figure (or `0`) + the ruled keypad (digits, one decimal point,
  backspace; each key a `contentDescription` of its own label);
- when extraction offered a figure: *"Is it ₹1,240.00?"* → **YES, SAVE IT**
  (`confirmCurrent()`) / **NO, LET ME ENTER IT** (`rejectCurrentExtractedAmount()`);
- otherwise **CONFIRM** (`confirmCurrent()`);
- **CONFIRM N READY** (`confirmReadyInStack()`) with the note *"Keeps every photograph
  that already has an amount; the rest stay in the stack."*;
- **KEEP IT WITHOUT AN AMOUNT** (`confirmCurrent(noAmount = true)`) — reads **NO AMOUNT**
  in the narrow variant;
- **CONFIRM REST AS NO AMOUNT** (`confirmRestAsNoAmount()`);
- **CLOSE THE DAY** (`closeDay(day)`) with the note *"Closing files the day. Any card can
  still be edited from the record."*;
- footer row: `N of M` and **NEXT PHOTOGRAPH** or **CLOSE THE DAY** (`remaining > 1`).

**When nothing is left.** `Title` — **Nothing left to settle** / **N left to settle**;
the day's figure + `on 15 Nov`; the conversion note; four summary rows —
`photographs`, `confirmed` (confirmed + in-record), `no amount`, `still open`; then
**CLOSE THE DAY** (`closeDay(day)`, accent) and **BACK TO THE DAY** (`openRecord(day)`),
or, when the trip is closed, the line *"This trip is closed, so there is no day left to
file."* and **BACK TO THE DAY** alone.

### 5.7 Detail — `DetailPage.kt`, no bar

**Header.** The original masthead and date remain. The × is always **Close photograph**
(`closeDetail()`), never Delete. A separate 44 dp trash target, **Delete photograph**,
opens a modal warning with **KEEP PHOTOGRAPH** and **DELETE PHOTOGRAPH**. Back/outside
cancels the warning. Delete is absent on closed trips and also guarded in the model.

After confirmation, the photo and its row leave the record and the notice offers
**RESTORE** for 15 seconds. Restore returns the same ID, photograph, figures, note,
category and pinned rate; totals and search are refreshed. The most recent deletion is
held only in memory while its notice is current. Dismissal, expiry, a replacement notice,
or app/process closure ends the offer; this is not a persistent trash folder. The warning
states that limit. An in-flight OCR claim is restored as an editable NEEDS_AMOUNT row,
not as a stale EXTRACTING job. A transient restore failure retains the offer for retry.

1. the photograph, large;
2. `Amount` + the figure (or `0`), with an opt-in keypad, or, when the row has an unconfirmed
   amount, *"Is it ₹1,240.00?"* + **YES, SAVE IT** (`saveDetail()`) / **NO, LET ME ENTER
   IT** (`rejectDetailExtractedAmount()`);
3. currency chips — the shortlist, each with `contentDescription` "Currency SGD", "the
   one on this photograph", or "not changeable on a closed trip";
4. `Where` — placeholder *"the shop, if you want it named"*;
5. `What it was` with the note *"optional · nothing is sorted for you"*, then the six
   category chips in two rows (`FOOD`, `TRANSPORT`, `LODGING`, `SHOPPING`,
   `ENTERTAINMENT`, `OTHER`; a chosen chip is filled ink, an unchosen one is a bordered
   tag on raised paper);
6. `Remember it by` — placeholder *"a line for later"*, serif;
7. actions: **SAVE** (`saveDetail()`, accent), **KEEP IT WITHOUT AN AMOUNT**
   (`saveDetail(keepWithoutAmount = true)`), **LEAVE IT OPEN** (`openRecord(day)`);
8. on a closed trip the fields print instead of typing, with the paragraph *"This trip is
   closed. The photograph and its figures stay exactly as they were; nothing new can be
   filed against a finished journey."*

**Typing.** Opening a receipt is a reading view: the app's numeric keypad starts closed.
Tap the amount or **EDIT AMOUNT** to reveal it; **DONE ENTERING AMOUNT** closes it again.
Opening a receipt also clears inherited focus and hides the IME; it never requests
text-field focus. Field composition is keyed by capture ID, not edited text, so entering
characters does not recreate the editor. Focused fields request visibility after layout;
IME Done clears focus and dismisses the keyboard. Under 560 dp of available height the
whole compact detail page scrolls instead of reserving a fixed keypad area. Currency
and category chips can wrap in a narrow column or at larger text scales.

On a phone the photograph and the fields share a scrolling column with the
ruled keypad pinned under it. When the keyboard rises (`LocalKeyboardUp`, read by the shell
above its own `imePadding()` — the modifier consumes the insets, so a page asking for them
would always be told zero) the page becomes a page about typing: the photograph becomes a
44 dp line with the same name the record uses (`PhotoLine`, *"typing · the photograph is
safe"*), and the pinned keypad is not drawn, so two keyboards are never on screen at once.
The focused field scrolls itself into view; the save buttons sit directly under it.

**Missing capture.** *"That photograph is not in the record any more."* + **BACK TO THE
RECORD** (`closeDetail()`).

### 5.8 The photograph sheet — `FramePage.kt`, overlay over the shutter

Full-screen paper; the shutter is covered, not peeking. On a wide window the same
blocks are a two-column spread: the card on the left, the readout and the two answers on
the right.

**Header.** A drawn back chevron (44dp target, `contentDescription = "Back"`, calls
`keepFrameForLater()`), then the serif title at 24sp — the merchant's name if the
recogniser found one, otherwise `Receipt` — then, on the right, a hairline pill
(`CircleShape`, `paper.ink` edge) carrying the entry status: `NEEDS AN AMOUNT`,
`NOT CONFIRMED`, `CONFIRMED`, `NO AMOUNT`, `IN THE RECORD` or `COULDN'T READ IT`. Under
it, a rule inset by the page margin, in `paper.edgeStrong`.

**The card** (`ReceiptCard`, `core/design/.../Receipt.kt`) — white paper, 16dp top
corners, and a bottom edge cut into 7dp scallops, the mark a shop makes tearing a bill
off a roll. Inside:

1. the head line: `RECEIPT` (9sp, tracking 2.4) — a hairline — the time it was taken,
   `04:54`;
2. the photograph, the full width of the card less 18dp a side, on `paper.sunk`; on a
   wide page it is 520dp tall, and on a phone it takes whatever height the card has
   left, so the card grows and shrinks with the window instead of pushing the amount
   off the bottom. Whatever cannot be decoded falls back to the plate study, exactly as
   everywhere else.

**The readout**, under the card:

- `PHOTOGRAPH KEPT` (8sp, `inkGhost`);
- the state as a serif headline at 27sp — `No amount is needed now.`, `Found ₹1,240.00.`,
  `Confirmed.`, `Kept without an amount.`, or `In the record.`;
- one serif line under it, 15sp `inkSoft` — `You can finish it at Close Day.`,
  `Confirm it at Close Day.`, `It is already counted.`, `It stays in the record as it
  is.`, or `The day it belongs to is closed.`

**The two answers, pinned to the foot.**

- **KEEP FOR LATER** — an ink block (`Action(fill = false)`) with a 14dp corner, the one
  round control in the book; reads **DONE** once the entry is resolved
  (`Confirmed`, `No amount`, `In the record`);
- **OPEN THE FULL EDITOR** — a quiet underlined action (`openFrame(capture.id)`);
- **SAY THE AMOUNT** — a drawn microphone (`MicAction`: the 16 dp mark `MicMark` beside
  the words, inside a hairline capsule that fills the column), shown only while the
  entry is open. It opens the platform's speech dialog and reads the sentence with
  `SpokenExpense`. A recognized price appears as a review card with **Yes, use this price**
  and **No — edit it**; only the affirmative action calls `hearAmount` and confirms the
  amount. While the recogniser is preparing/listening, animated bars show activity; with
  no recogniser it reads **No microphone in this build**.

Nothing on this page scrolls: the head, the card, the three lines and the answers are
one column that fits the window.

**Missing capture.** *"That photograph is not here any more."* + **BACK TO TODAY**.

### 5.9 The shutter — `CaptureOverlay.kt`, full cover

Paper, with the page's weather drawn on it (`ScannerArt.kt`, §5.9.1): soft fields of
`blueWash`, two tides at the foot, a dashed arc and a faint one, a globe and a paper
plane — all placed in fractions of the canvas, so a tall phone and a wide window get
the same page composed twice. Nothing is a bitmap and nothing is cropped.

The page follows the theme. It used to be dark in every theme (`Bone.CaptureWell`,
`CaptureSurface`, white ink) — right for a viewfinder, wrong for a page: on light paper
it looked like a different app one tap from Home. On light stock the well is now the
page's own `bg` with the frame inset on `raised` paper and ink at full strength; at night
it is the dark ground it always was. The frame itself is dark in both.

| Element | Text | Control |
| --- | --- | --- |
| top-left | **CLOSE** | `closeShutter()` |
| top-right | the trip's name, or `Ariadne`, under a 44dp hairline | — |
| the frame | dark, 22dp corners, four crop marks 12dp in from its corners (20dp arms, 2dp); `contentDescription = "Viewfinder. Tap to keep the photograph."` | tap fires the camera |
| hint | `Tap the frame to keep it`, the platform permission/error status, or `Use Library or enter manually` — on one line between two hairlines | — |
| the day | under the hint, a 12dp calendar mark and `This goes on today, 27 Nov`, or `This goes on 24 Nov`, in tracked capitals with a rule under it; `No day to file into yet` when there is none | opens the day sheet |
| glasses | a 38dp mark in the corner, right of the journey's name: rims in `inkSoft`, or in `blue` on a `blueWash` disc once paired; `contentDescription = "Meta AI glasses: <status>"` | opens the glasses panel |
| left of the shutter | **LIBRARY**, shown only where a picker exists — Android, desktop, and the browser; also in the native iPhone host | `rememberPhotoImportMany` → `importPhotos`, up to twelve at once |
| the shutter | an 88dp paper ring holding a 68dp disc in `blue` with a camera mark in `onBlue`; `contentDescription = "Shutter"` | the connected glasses, else the ready phone camera; unavailable/failed capture shows an explanation and creates no record |
| right of the shutter | `Nothing waiting` / `N waiting` | `closeShutter()`, then `openCloseDay(today)` |
| skip photo | **Skip photo · enter manually** | opens the shared manual editor with the selected filing date |
| the foot | `no figure here · the amount comes after`, in a `blueWash` capsule with the budget mark; a failed capture prints its own line above it | — |

The arrangement follows the window, not a flag. Anything wider than it is tall — a
desktop window, a tablet, or a phone turned on its side — takes the two-column page:
the frame on the left, and the hint, shutter row and foot in a column on the right. Only a taller-than-wide window stacks them, with the frame taking the height
and the controls beneath it. (`MainActivity` passes `wide = false` for every phone, so
the rotation case is decided inside the overlay from the window's own measurements,
not from that flag.)

**The glasses panel.** Opened by the corner mark, over a 45 % scrim; tapping the scrim
closes it. A card in `paper.raised` with a hairline, 24dp corners, and 18dp inset (concentric 6dp inner controls):

- `META AI GLASSES` (8sp, `inkGhost`);
- the serif headline — *"They are paired."* or *"Not paired yet."* (24sp);
- one serif line — *"This device has no glasses to reach."*, *"The shutter takes the
  picture the glasses see, so the phone can stay in your pocket."*, or *"Pair once in
  Meta AI. After that the shutter uses the glasses, and this panel is only a status."*;
- a rule, then the raw state word from the platform (`Not set up`, `Pairing in Meta AI`,
  `Connecting`, `Connected`, `Not paired`, `Bluetooth permission needed`, `No glasses
  answered`, …) in 9sp `inkFaint`;
- **CONNECT**, **Cancel connection** while connecting, or **DISCONNECT** once connected as an ink block, and **DONE** as a quiet
  action.

The mark itself appears only where the platform provides `LocalWearableCapture` — the
Android and iPhone hosts, through their native DAT bindings. Where there is none, the corner is
the journey's name and nothing else.

**The day sheet.** Opened by the day line, over the same 45 % scrim and in the same
`paper.raised` card as the glasses panel:

- `THE DAY` (8sp, `inkGhost`);
- the serif headline — *"Which day is this for?"* (24sp);
- one serif line — *"A photograph belongs to a day that has happened. Yesterday's receipt
  can be filed on yesterday; tomorrow's cannot be filed at all."*;
- the trip's days that have happened, newest first, four to a row and scrolling past
  232dp: each a concentric 6dp-cornered pip (`24dp - 18dp`) with the weekday in 7sp caps over the date in 10sp
  (`TUE` / `24 NOV`, and `TODAY` where today would be the weekday). The shutter's day is
  filled `blue` with `onBlue` text; `contentDescription = "File on 24 Nov"`;
- **DONE** as a quiet action.

Days that have not happened are **not in the list** — not disabled, absent — so the rule
is visible rather than reported after the fact. Choosing a pip calls `chooseShutterDay`,
which ignores anything later than today, and closes the sheet. A journey that has not
started has no pips at all: *"None of this journey's days has happened yet, so there is
nothing here to file into."*

**No trip / closed trip.** Title — *"This trip is closed."* or *"No trip is open."*;
body — *"Its photographs are still here, and its card is still yours."* or *"A photograph
needs a journey to belong to."*; **THE REGISTER** → `Trips`.

### 5.9.1 The weather — `ScannerArt.kt`

Three parts, all drawn, none a resource:

- `ScannerBackdrop` — the page's ground: three radial fields of `blueWash` at 85% or
  less, a field of `blueEdge` at 18%, two cubic *tides* filled with a vertical gradient
  fading upward, one dashed arc (5dp on, 7dp off) and one solid faint arc at 0.5 and
  0.26 alpha, an outlined globe with one meridian at 0.20, and a two-triangle paper
  plane at 0.70. Every mark is a fraction of `size`, so the composition reflows rather
  than scales: portrait puts the plane at 70% across and 8.5% down, and a landscape
  window puts it in the same place of a wider sky.
- `PlateMarks` — the four crop marks over the frame, drawn in `paper.raised` so they
  read on the dark plate: 20dp arms, 2dp thick, 12dp in from each corner.
- `GlassesMark` — the mark in the capsule: two 0.3-radius rings joined by a bridge,
  with two temples running up to the corners of a 16dp box.

### 5.10 The viewfinder page — `CapturePage.kt`, no bar (legacy, §9)

For an open, started trip this route delegates to the same `CaptureOverlay` as the
dock, including Library, manual entry, Meta controls and the filing date. Close returns
to the previous page. A future trip has an explanation instead of an unusable sensor.
The old viewfinder implementation remains in source but is not used for active trips.

No trip: *"No trip is open. A photograph needs a journey to belong to."* + **THE
REGISTER**. Closed: *"This trip is closed. Its photographs are still here, and its card is
still yours."* + **SEE THE CARD** + **THE REGISTER**.

### 5.11 Stats — `StatsPage.kt`, Stats tab

**Header.** An editorial `Spending` title and `Across all trips · CODE` in the saved,
shared home currency, independent of which trip is open. Confirmed expenses across trips
are included; amounts without a saved conversion rate are omitted from converted totals
and counted. **Rail:** all-time converted total, entry count, and home currency.

Stats opens on **7 days** (today and the preceding six calendar days); the selector also
offers **30 days** and **All time**. It uses the wall-clock `calendarToday`, not the date
of an old record the person last browsed. The phone summary stacks the period total,
daily average and all-time figure so large values cannot compete for one row. Section
gaps and row padding are more generous, budget captions stack, and the bottom spacer is
reduced. Date labels and range selection have their own space.

1. **Summary and snapshot:** period spend, daily average, all-time context, entry count,
   days with spending, largest converted expense, and any amounts excluded for missing
   rates. All-time average uses calendar days from the first expense through today;
   fixed ranges use seven or thirty days.
2. **Merchant spending:** the five highest merchant totals in the selected date range,
   converted to the shared home currency. Blank merchant names are not invented, and
   entries without a saved conversion rate are excluded from amounts.
3. **Trip budget and pace:** when the active trip has a budget, the card shows current
   spend, a progress line, the prominent amount left or over, daily allowance, and the
   deterministic end-of-trip projection when enough settled days are available.
4. **Local patterns:** recurring-spend observations and unusually high days are
   deterministic heuristics, not machine learning. They remain tied to the active trip.
5. **Where your money went and by currency:** ranked category totals use converted
   period spend; the currency list keeps original amounts separate.
6. **Spending over time:** monthly totals (up to the most recent twelve months) for
   `All time`, or daily totals for shorter ranges. Empty days remain in the daily plot so
   gaps are legible.
7. **Business report readiness:** review issues for the active trip, open affected
   entries, and save an Excel-compatible CSV or a PDF when the platform supports it.
   Export applies to the active trip, not every trip on the device.
8. **On-device intelligence:** the page discloses the OCR engines by platform and the
   bundled offline Android Vosk voice model, and distinguishes those ML systems from
   deterministic spending rules. The browser build has no OCR.

Stats panels use a lightly translucent raised-paper surface; the report and local-model
disclosures follow the same treatment and remain readable in both themes.

**Backdrop.** Stats now carries the same globe as the timeline — cropped to the top
corner and dissolved downwards — instead of bare stock. It is the page's only picture and
it is the reason the page no longer reads as the plainest of the four.

### 5.12 Trip — legacy route

`Route.Trip` is retained for old links and routes but draws `TimelinePage`. The separate
`TripPage.kt` is no longer the active-trip overview; the overview is now at the top of
Timeline (§5.4).

### 5.13 The register — `TripsPage.kt`, stacked

**Reference-led Trips page.** A large italic **Trips** headline, **YOUR JOURNEYS, IN
ONE PLACE**, a short underline, faint globe/flight decoration, and an icon-only back/add
header. Trips owns its header, so the shell does not draw a duplicate Back text row.
The shared bottom dock and other phone pages are unchanged. The entire register scrolls;
wide windows retain a constrained reading width and draggable scroll gutter.

- pill-shaped **All Trips / Ongoing / Past** filters, with announced selected-tab state;
- ongoing means not explicitly closed and not past the scheduled end; upcoming journeys
  stay in this group with an **Upcoming** label. Past includes elapsed or explicitly
  closed trips. Filtering never writes closure state;
- rounded photo-led cards, a larger blue-grey highlighted current ongoing card, smaller
  paper-coloured cards for the rest, date/calendar row and open chevron;
- real **days / open days / budget** figures per trip, not invented journey-group counts.
  Open days are unclosed stored day cards (including scheduled future days). Missing
  budget/temporarily unloaded open-day count is a dash, not a fabricated zero. Currency
  appears with the budget label;
- dates omit the year only when both ends are in the current year;
- three metrics remain side by side on regular phone sizes. Narrow widths move metrics
  below the photo/name row; large text stacks them. Names and money can wrap;
- ten bundled generic travel photos cycle by full-register position before filtering
  or highlighting. Photos work offline.
  licensing and assignment details;
- cards continue to call `switchTrip()`. Both the top plus and outlined **Add a New Trip**
  action call `startNewTrip()`. Empty registers and empty filter results have explicit
  messages. No fake destination data is inserted in production.

### 5.14 Trip summary — `TripCardPage.kt`, no bar

“Close the trip” enters persisted **Closing**, opens this page and stops the shutter.
It does not export or silently settle. The person settles the outstanding frames or
explicitly closes with them marked unsettled. **Closed** is read-only; reopening
requires a reason and appends a timestamped record line once per transition.

The printed block holds one base-currency total, individually named unconvertible
amounts, static Canvas day columns/category bars, Cash/Card/Unspecified, kept-frame,
unsettled and tracked-deletion counts. Unsettled frames are named, not hidden.
Traveller entries are quoted in a separate **THEIRS** block and never enter **YOURS**.

Export controls are at the bottom: **Save CSV**, **Save text ledger**, **Copy text
ledger**, and **Save card PNG** for a closed trip. They are user-initiated and do not
upload. See [TESTING.md](TESTING.md) for automated test scope.

### 5.15 Search — `SearchPage.kt`, stacked

**Header.** `Masthead("", eyebrow = "The record", title = "Remember a thing", trailing = PageAction("Record") → Record(today))`.

- an empty field showing the serif example `shoes · 1200 · THB · 21 Nov`, described as
  "Search the record";
- before any query: the paragraph *"Type a shop, a price, a currency, or a day.
  Everything you kept is in here - including the things you left without an amount."*,
  then `SectionBreak("how you can ask")` and four examples — `By the shop` "shoes", `By
  the figure` "1200", `By the currency` "THB", `By the day` "21";
- with results: `N kept` and a row per result (photograph, title, figure or `—`) →
  `Detail(id)` with `DetailOrigin.Search`;
- no results: **Nothing by that name.** — *"Try a price, the shop, or the day it
  happened. Search reads what you typed on the photograph, and what the recogniser read
  off it."*

### 5.16 Preferences — `PreferencesPage` in `TabPages.kt`

**Header.** `Masthead(04, "Ariadne", title = "Settings")`; it is reached from More.
Stacked entry points use the shell's **BACK TO [PARENT]**
action.
**Rail:** `on device only`, `no account · no sync`.

The page groups controls into five compact raised-paper accordions: profile; currencies,
dates, and appearance; exchange rates; local data; and the current trip. Each has a serif
heading and one-line purpose; Currencies & dates opens by default and the other sections
expand on demand, reducing the phone scroll without hiding what each section contains.

**Your profile.** A display-name field (`Your name`) saved only on this device.

**Currencies & dates**

| Row | Type | Note under it |
| --- | --- | --- |
| `Home currency` | `CurrencyField` → `editTripHomeCurrency` | `Shared across all trips and spending stats` |
| `Trip base currency` | `CurrencyField` → `editTripCurrency` | `Totals for the current trip`; picked from the same searchable list |
| `Language` | `LanguageField` → `confirmSetup(tag, …)` | `English · the whole interface`, `Written out for the setup pages`, or `Listed, not written out yet` |
| `Dates` | read-out | today's ISO date + `, ISO order`; `—, ISO order` when no day is open |
| `Appearance` | `SegmentedControl` | `Light paper, always` · `Follows this device's light or dark setting` · `Night paper: the same design on dark stock` |

`CurrencyField` is a search over **153 named currencies** plus an escape hatch: a
three-letter code the list has never heard of is offered as a row of its own, so the
picker is never the authority on which money exists. Names are for finding a code; the
code is the currency.

`LanguageField` is a search too, over **every language by its own name** — ภาษาไทย,
ქართული, Kiswahili — because somebody looking for their language cannot type "Thai".
The twelve languages the first-run pages are written out in sit at the top and are
selectable; the rest are listed underneath under a `not written out yet` rule and are
not chips. That asymmetry is the honesty: a preference the app cannot keep is worse than
a list that says which is which.

The appearance chips read `Light`, `Dark`, `System` and call `setTheme(...)`; fresh
settings default to `Light`, and the chosen one is drawn in `paper.blue`. The words are
the ones every phone uses: the book's own names for the two papers survive in the note
underneath, where there is room for them.

The list is deliberately two-tiered. The twelve languages whose first-run copy exists are
selectable; the other seventy-three are named in their own script under a
`not written out yet` rule and cannot be chosen. Anything else would be a promise: a
settings row that switches the app to Thai and then leaves every screen in English is
worse than a list that says, in Thai, that Thai is coming.

Language appears once. It used to be offered twice on this page — a row, and then the
setup card immediately below it with its own field, its own Save button and the bundled
script typeface — which is two designs for one preference. The card belongs to first run,
where somebody who cannot read English needs the native names set in their own script;
`LanguageField` is the row, and it sets its list in the app's reading face.

**Exchange rates.** The app bundles fixed INR-anchored estimates for the named currency
catalog; the values are a snapshot, not live or historical rates, and no platform fetches
updates. Rates are derived locally through INR when the trip uses another base currency.
Codes with no defensible current or fixed conversion remain unconverted rather than
guessed. A person can still enter a manual correction, which is saved locally.

Each row, top to bottom:

- a budget glyph, the currency **code** as a serif `Title` (e.g. `SGD`), a blue tick when
  the currency is actually in use, and **CLEAR** (`clearFxRate(code)`) — only when a rate
  is on file;
- the sentence `1 SGD = 74.6298 INR`, or `no rate on file — this currency is not being
  converted` (in use) / `no rate on file` (not in use);
- when a rate is saved with a date, `rate dated 27 Nov` beneath the pair;
- **SET RATE** (no rate) or **CHANGE** → opens the one open editor: `1 SGD =` + a field
  (`rate` label beside it) and **SET** / **CANCEL**; a refused value reads `not a number`;
- the row is followed by a rule; only one editor can be open at a time.

With nothing foreign: *"Everything so far is already in the base currency."*

**Your data.** A `Storage` read-out (`Local to this build`) followed by
platform-specific `storageDisclosure` and `rateDisclosure` text. This states where the
record and photographs are kept, whether data persists across launches, and how fixed
rates and manual corrections are handled. If a failure was recorded, Preferences shows
its message explicitly. **EXPORT ALL DATA AS A ZIP ARCHIVE** opens the local export
flow.

Notifications are listed in More under “your copy”; that row shows the evening reminder's
current time or off state and opens `openReminderSheet()`.

**This trip.** The trip's name (or `No trip`), the place (or `no place set`), then
icon rows: **SEE THE TRIP'S PAGE**; **CLOSE THE TRIP** (`closeTripIntoCard()`)
or **SEE THE CARD** when already closed; **DELETE THIS TRIP** (`armTripDeletion()`) with
the paragraph *"Deletes its photographs and its record. Nothing is kept anywhere else, so
this is the one action in the app you cannot take back."* Armed, the block becomes
`this deletes everything, now` (blue label) and **DELETE FOR GOOD** (`deleteTripNow()`) /
**KEEP IT** (`armTripDeletion()`).

### 5.17 More, manual entry, export, and legal pages

**More.** One `PageTitle`, a solid trip card, then groups of `MoreRow`s at 64 dp:

| Group | Rows |
| --- | --- |
| — | `Trips` · `Categories` · `Language & currency` · `The evening reminder` |
| — | `Export & backup` (a shortcut to the same page Stats links to) · `How Ariadne works` |
| The feedback card | see below |
| — | `Privacy` · `Terms of use` |

Privacy and Terms sit under the feedback card rather than in a group of their own above
it: somebody who has just read the privacy note is the person most likely to have
something to say about it. Export is a Stats concern now — it is the page where a person
is looking at what a trip cost and wants a copy — and the row here is the shortcut.

**Feedback.** A card, not a form floating on the page: a heart, `Tell us how it went`, then
one sentence saying plainly that the app has no server and the note is copied for the
person to paste somewhere they choose. Three chips (`Problem`, `Suggestion`, `Question`),
a note field (`LineField`, capped at 2,000 characters with a live counter), **Clear** and
**Copy the note** (`copyFeedbackNote`).

Only the topic and the text are copied; no trip names, currencies, counts, amounts or
photographs are attached. Nothing is sent, no ticket is opened and no reply is promised.
The result is printed on the card directly under the control that caused it — `Copied.` or
the clipboard's own failure — because a button that reports somewhere else is how the old
form left people pressing it twice. Editing the note clears the confirmation
(`clearFeedbackCopy`).

**Manual entry.** All entry points use the same reference-led **Add an Expense** page.
It owns its icon back header and hides the shared dock on this route only. The italic
heading and travel backdrop lead into a navy wallet/amount card with a decimal keyboard
and currency control. The rounded **Add from your expenses list** button opens the
existing day's Record; it does not copy/create an expense. An in-memory draft restores
the current form when returning from that list. Date and category rows expand their
controls. Notes expands into an editable multiline field, with an offline-English mic
control; optional merchant/place is under More details. The supplied reference's skyline
is a local transparent asset. The final pill says **Add Expense**.

Date, amount/currency and trip-state checks still run in `saveManualEntry`. Future dates,
out-of-trip dates, closed trips and missing/invalid amounts remain rejected. Notes accept
up to 2,000 characters; dictation never silently truncates overflow, and save rejects an
over-limit note for the person to edit. If speech contains a price, a review prompt asks
whether it is right before filling the amount; other speech is offered as editable note
text. Nothing is inserted until explicit save. Manual records remain `CONFIRMED`, photo-free
and outside OCR.

**Data export.** Settings opens a local ZIP save/share/download surface. The archive
contains `data/ariadne.json`, `data/trips.csv`, `data/days.csv`, `data/captures.csv`,
and `README.txt`; receipt photos are included when the target has readable local files.
The JSON contains settings, trips, days, captures, exchange rates, and photo-entry paths
inside the archive. No server is involved.

**Legal.** Privacy and terms use one page inset, a compact title, revision date, a
short-version panel, and numbered sections with readable paragraph spacing. The text
lives in `LegalContent.kt` and incorporates each platform's storage/rate disclosures.
It covers optional rate/network requests, bundled offline English voice, device permissions,
exports and clipboard, temporary Restore, data-loss limits, OCR/rate accuracy and feedback.
Both remain explicitly draft: operator identity, contact details and jurisdiction-specific
legal review are still required before publication. No identity or contact is invented.

---

### 5.18 Two phones, one ledger — `HandoffPage.kt`, stacked over the timeline

`Masthead(number = "09", eyebrow = "two phones", title = "One ledger,\nhanded over",
italic = true, lede = "A code goes out with the plan. A code comes back with the figures.
No account, no server.")`

| Element | Text |
| --- | --- |
| label | `the plan`, then the code itself as body text — `AR1-K7QM-2X9B-4HDR-8TQP` |
| note | "Read it out, or send the line. They join with it and have the same dates, currency and budget — the trip's name is theirs to choose." |
| note | "The budget is too large for a code to carry, so it is not in it. Everything else is." — only when the trip's budget exceeds 32 bits of minor units |
| action | **COPY THE TRIP CODE** (`copyTripCode()`), then the label `on the clipboard` |
| label | `a day, handed back`, then one row per closed day that has a figure: the ISO date, the day's total, and **COPY THE DAY** (`copyLedgerCode(day)`) |
| empty | "No day is closed with a figure on it yet. Close a day first — the hand-over is what a finished day is for." |
| label | `their figures`, then a field for the pasted line |
| as it reads | `Priya · 7 lines · 2026-12-03 to 2026-12-05`, then **ADD THEIR FIGURES** (`addPastedLedger()`) |
| if it does not read | the reason, e.g. `Line 3 of the ledger is damaged.` · `That ledger is already on this trip.` |
| list | each traveller: name, `₹4,120.00 · 7 lines` (and any figure with no rate, named in its own currency), with **REMOVE** (`removeTraveller(id)`) |
| footnote | "A code can be handed over twice; the second paste is refused. A code can be edited by hand — the checksum catches an accident, not a fraud. And there is still no sync: nothing here updates on its own." |

The same page shows both directions because they are one idea. The record quotes them: on
the day's page a traveller appears under **Tallied** as `Priya ₹4,120.00`, followed by
**With them** and the combined figure — quoted, never merged, and never in your card.

## 6. Shared strings and formatting

**Money.** `Money.formatWithSymbol(currency)` = symbol + `format`, e.g. `₹82,141.92`,
`S$18.41`. Grouping is Indian lakh style for `INR, NPR, LKR, PKR, BDT`, three-digit groups
elsewhere; scale follows the currency (JPY has none). Negative figures carry a `-`
sign; the app prefers `₹8,240.00 left` / `₹8,240.00 over` over a negative numeral.

**The `≈`.** Printed before a figure that contains converted money. Where the record's
conversion note is shown, it includes the effective rate date, for example
`≈ converted at the rate for 20 Nov`.

**Capture titles.** `MerchantName.receiptTitle(merchant, "21:09")`: a cleaned merchant
name, else `Receipt · 21:09`, else `Receipt`. Never a raw OCR line, never "Untitled".

**Entry status labels.** `Needs an amount`, `Not confirmed`, `Confirmed`, `No amount`,
`In the record`, `Couldn't read it`.

**Dates.** ISO (`2026-11-27`) in fields and rows; spoken form `27 Nov` in sentences;
times as 24-hour `HH:MM`.

**Empty states (verbatim).** `No trips yet.` · `nothing kept` (a day on the timeline) ·
`Nothing kept on this day. An empty day is still part of the trip — it is the one you
spent walking.` · `Nothing by that name.` · `Nothing has been tallied yet. The figures
appear here the first time you confirm an entry.` · `Everything so far is already in the
base currency.` · `Nothing left to settle` · `No figures recorded yet. The entries are
still the record.`

**Error copy.** *"The trip could not be saved. … — nothing was lost; try again."* ·
*"Your trip could not be opened. …"* · *"That trip could not be opened. …"* · `not a
number` (rate field) · `no rate on file — this currency is not being converted`.

**Press labels as well as descriptions.** Every control in the app — the components in
`:core:design` as much as the pages — is a press through `Modifier.tap`
(`design/Tap.kt`): `clickable` with no ripple, a role, and the words for what the action
will perform — `"Keep the photograph"`, `"Open this photograph"`, `"Delete this
photograph"`, `"Close the microphone"`. A raw gesture is refused by
`tools/a11y-check.sh`, which runs in CI over both trees and also refuses a press with no
label or a generic one (`"Select"`); the only exceptions are the two dimmed scrims that
close a sheet, where the sheet itself carries the labelled control.

**Accessibility descriptions written in source.** `"Take a photograph"` (and
`"Take a photograph. N waiting across this trip"`, `"A closed trip takes no photographs"`) ·
`"Viewfinder. Tap to keep the photograph."` · `"Back"` (the sheet's chevron, whose press label is `"Go back one page"`) ·
`"Search the record"` · `"Search currencies"` · `"Camera viewfinder"` ·
`"Backspace"` and every keypad digit · the currency chips' three variants
(`"Currency SGD"`, `"Currency SGD, the one on this photograph"`,
`"Currency SGD, not changeable on a closed trip"`) · register rows,
`"name, dates, state"` · stacked dock destination descriptions include the actual history
parent, such as `"Preferences, stacked over More"`. Settings is reached from More.

---

## 7. Cross-cutting behaviour

**Type.** Instrument Serif for titles (sentence case, tight tracking above 36sp); sans
for labels (tracked uppercase, 8–11sp) and running text; mono with tabular figures for
money. Money never passes through `Label`, which ellipsises.

**Colour.** Paper, ink (a five-step ladder `ink` → `inkGhost`) and exactly one blue per
surface: the primary action (`ClaimAccent` records the claim), the waiting badge, the
over-budget figure. Night paper is the same design on dark stock.

**Rules.** 1dp hairlines are the structural device. No shadows. Corners are 1–2dp; only
the FAB, the badges and the shutter's ring are round.

**Days.** One edge, and every surface obeys it: a day may hold a record only if it has
happened — today or earlier. `RecordDates` in `core/model` is the single definition, with
tests: `isFiled`, `filingDay` (null before a journey starts, the last day after it ends),
`openDays` (the day sheet's list), `chosenOrFiling` (a request for a future or outside day
becomes today). The shutter (`openCapture`, `capturePhoto`, `importPhotos`), Close Day
(`openCloseDay`, `closeDay`) and manual entry all ask it. Nothing refuses with a dialog:
the shutter does not open and the notice bar says why, in one sentence.

**Motion.** `Reveal` (Home's rows, staggered) and `animatedLong` (Stats' figure)
respect reduced motion and settle on the first frame when it is on.

**Theme.** Light / System / Night, chosen in Preferences, persisted in settings.

**Insets and length.** The shell applies window insets; tab pages end with a 96–104dp
spacer so the bar and FAB never cover the last row.

**Not verified.** Physical-device layout and 200% text behavior have not been reviewed
for every surface. The palette contrast check is automated, but it does not establish
screen-reader or device usability. This inventory is read from source; see §11 and
[HUMAN-TASKS.md](HUMAN-TASKS.md).

---

## 8. Platforms, as wired

| | Camera | Photo picker | OCR | Rates | Storage | Review |
| --- | --- | --- | --- | --- | --- | --- |
| **Android** | CameraX binding via `LocalCamera` | `PickMultipleVisualMedia(12)` | ML Kit on-device | Fixed offline estimates; manual corrections stored locally | SQLDelight + private files | none |
| **Desktop** | none — the engraved plate | system file dialog | Tess4J | Fixed offline estimates; manual corrections stored locally | SQLDelight (`~/.ariadne/ariadne.db`) | none |
| **Wasm** | none | `BrowserPhotoPicker` — an `<input type="file" accept="image/*">` built by a `@JsFun`, read as data URLs, rescaled to 1600px on a canvas, up to twelve | **none** — `WasmBrowserRecognizer` returns a failure by design, so a card waits for a figure at Close Day | Fixed offline estimates; manual corrections stored locally | IndexedDB for trips, rates, settings and photos; session-memory fallback when IndexedDB is unavailable (`BrowserPhotoFiles`; `BrowserPhotoImageRenderer` draws photos) | none |
| **iOS native host** | AVFoundation | PHPickerViewController | Vision | Fixed offline estimates; manual corrections stored locally | native SQLite + private Application Support photo files | StoreKit |

Visible consequences. The centre dock always opens the capture surface, never a file
dialog. Library is a separate action wherever a picker is supplied; manual entry remains
available without a camera or picker. Android asks for camera access at first entry and
offers Allow camera / Permission settings after denial. Browser/desktop still have
no live camera binding. The native iPhone host supplies camera, picker and Meta SDK bindings;
see [BUILD.md](BUILD.md) and [HUMAN-TASKS.md](HUMAN-TASKS.md#ios-device-and-accessibility-checks)
for build and device-verification limits. On Wasm, trips, rates, settings
and photographs survive reloads through IndexedDB when available. If the browser blocks
IndexedDB, the app uses session memory and says records will not survive a reload. No
target fetches rates online. Every target now has a clipboard
(`UIPasteboard`, AWT, `execCommand('copy')`, Android's `ClipboardManager`), which is what the
trip and ledger codes are copied with.

---

## 9. Legacy, unreachable, absent

**Kept and compiling, effectively unreachable:**

- `Route.Capture` → `CapturePage` (the standalone viewfinder page). Reached only by
  `openCapture()` when there is no trip or the trip is closed, and by Escape from the
  pager on desktop.
- `Route.Frame(captureId)` → `FramePage` as a full page. `openFrame()` now closes the
  sheet and opens `Detail`, so only a restored route lands here.
- `Route.Settings` → `PreferencesPage` (retired name).

**Not implemented anywhere in the UI:** editing an entry's date; SMS import; bill
splitting; accounts, sync, analytics; more than one photograph per entry; crop or rotate;
importing an archive back into Ariadne. Local ZIP export, Trip Card PNG/text sharing, and
deleting one photograph (confirmation and temporary Restore, §5.7) are implemented.

Voice *is* implemented — `SpokenExpense` in `core/model` with its tests, a microphone on
Home and a `Say the amount` row on the kept photograph (§5.3, §5.7) — and it needs a
device with a recogniser app, which is the only reason it is ever absent.

---

## 10. Scope notes

1. **Exchange rates are fixed for this MVP.** No exchange-rate API client or runtime
   fetch path remains. Rates use the bundled fixed table; manual corrections stay local.
2. **Currency rows are scoped to the page:** Record uses `dayPerCurrency`; the trip
   summary uses `tripPerCurrency`. Neither should be described as the other scope.
3. **Pending counts are trip-wide on Home and the dock.** Home separately labels the
   current day's stack count; these are two intentionally different figures.

---

## 11. Verification status

This file is a product reference, not a run ledger. Current automated checks and their
limits are in [TESTING.md](TESTING.md); physical-device, accessibility, and visual
verification still needed are in [HUMAN-TASKS.md](HUMAN-TASKS.md). The documentation
claim gate checks routes, host hooks, permissions, paths, and relative links, but it
does not validate every prose statement.

## 12. Design language

- **Palette:** paper and ink establish the page; blue is reserved for the primary
  action or the one emphasized state; destructive actions use a distinct restrained
  treatment. Light and night themes use the same semantic tokens.
- **Type:** serif display/title text contrasts with sans-serif labels and body copy;
  numeric expense values use tabular figures. Labels use tracked uppercase, while
  titles and body copy remain in sentence case.
- **Structure:** hairlines, measured spacing, and restrained geometry carry hierarchy.
  Cards and photo plates have distinct roles; decoration must not compete with a
  decision or figure.
- **Interaction:** actions are explicit and reachable, the primary action is visually
  unambiguous, and reduced-motion preferences are respected.
- **Legibility:** `tools/contrast-check.py` measures the palette pairs used by the app
  against its text/mark thresholds. That source check does not replace large-text or
  screen-reader review on a device.

`core/design/src/commonMain/kotlin/com/ariadne/design/` is the implementation source
for palette, typography, shapes, components, and motion.

## 13. Expense intelligence and business reporting

Analysis stays local and deterministic. Suggestions are advisory; they do not change
the ledger, decide reimbursement eligibility, or turn projections into actual expenses.

| Area | Implemented behavior | Remaining limit |
| --- | --- | --- |
| Budget awareness | Closed-day projections include their sample count; unusual-day notices use a personal history baseline. | Individual-expense follow-up and incomplete-amount handling need further review. |
| Recurring expenses | Repeated confirmed entries can inform future projections; historical charges are removed from the baseline to avoid double counting. | Ignore/restore choices are session-only; persistence and broader device verification remain open. |
| Receipt assistance | OCR amount candidates and merchant memory are advisory; same-trip/same-day possible duplicates can be reviewed. | Tax/category suggestions and broader cross-day duplicate matching are not complete. |
| Business reports | Actuals-only CSV and Android PDF-with-receipts are available; unfinished entries are excluded from report totals. | PDF export is not implemented on other targets and still needs device verification. |
| Natural-language search | A bounded English grammar handles supported categories, dates, and explicit-currency amount comparisons; ordinary text search remains available. | This is not general language understanding; ambiguity and broader localization remain open. |
| Slow phones and networks | Photo inputs are bounded; Android OCR is on-device with a timeout; queued work retries locally. The web service worker caches versioned assets, not receipt data. | Physical low-end-device and throttled-network profiling has not been performed. The expense/OCR flow has no app-level HTTP client, so the app has no response-header control. |

The outstanding work and the required human checks are consolidated in
[HUMAN-TASKS.md](HUMAN-TASKS.md).
