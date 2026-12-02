# Approved offline interface localization — outstanding work

**Status: the copy layer is finished and green; the screens it was wired into are not in the tree.**

On 2026-12-02 the interface was restored to PR #46 (`2ef0df0`), on the owner's instruction.
That put back that pull request's pages, and it undid the wiring that the sections below
describe: the catalogues, the generated Kotlin, the gates and the tests are all still here
and still passing, but at this commit **no page draws from them** — `TabPages.kt`,
`StatsPage.kt`, `SecondaryPages.kt`, `CurrencyPicker.kt` and `OnboardingPage.kt` are PR #46's
versions again, and the app is English-only on screen. The wiring is one commit back, at
`f3d3743`, and is re-applied file by file onto the restored layout rather than merged
wholesale. The one exception is `EntryChips.kt`, which is PR #47's file and does draw
translated category names where a screen passes a language.

Everything from here down describes the finished copy layer, not the current screen state.

Done, and checked on every pull request: Home, Timeline, Stats, More and Add expense draw
every one of the app's own words from a bundled catalogue in all twelve languages below
(in the commit before the restore).
201 keys, in `tools/i18n/keys.txt`; the catalogues are `tools/i18n/catalogues.py`; the
Kotlin is generated from them by `tools/i18n/build.py`, and the gate fails if the
committed file is stale or a catalogue is incomplete.

Still English, deliberately and visibly: **legal wording (Privacy, Terms)**, the evening
reminder sheet, the assistant's spoken replies, the Android document picker, validation
messages outside Add expense, and "How Ariadne works". The pages among those that are
reachable show one sentence — translated — that says the screen is still in English
(`EnglishOnlyNotice`), rather than leaving a reader to guess whether the app lost their
setting.

Not started: locale-aware number and date formatting for translated pages, native-speaker
review of the translated copy, and screenshots of every route in long-word German/Polish,
Arabic RTL and CJK/Indic scripts. The setup flow's own translation is described in
[ONBOARDING.md](ONBOARDING.md).

## User-approved scope

| Locale | Name in its language | Direction |
| --- | --- | --- |
| en | English | LTR |
| ta | தமிழ் | LTR |
| hi | हिन्दी | LTR |
| fr | Français | LTR |
| de | Deutsch | LTR |
| pl | Polski | LTR |
| es | Español | LTR |
| ko | 한국어 | LTR |
| ja | 日本語 | LTR |
| zh-Hans | 简体中文 | LTR |
| ar | العربية | RTL |
| ru | Русский | LTR |

The twelve are the eleven most-spoken languages with Polish and Tamil kept on purpose,
plus Russian: a list built from world totals alone would drop the two places this app is
actually used, and one that leaves out the eighth most-spoken language in the world is
not a list of the most common. No bundled font subset is needed for Russian — the
already-shipped `inter_tight` family covers Cyrillic — which is worth stating because the
other scripts each cost a `.ttf`.

Use bundled translations, **not** an inference model, remote translator, or runtime
language-pack download. Only app-owned interface text is translated: never translate a
person's trip name, merchant, notes, OCR contents, or clipboard/export records merely
because their text happens to match an English label. OS dialogs remain under OS locale.
English voice dictation remains English regardless of display language.

## Inventory and implementation boundary

A first source scan of common UI/design plus AppModel/LegalContent found **1,045 candidate
text occurrences / 859 unique literal or template fragments**. These are candidates, not
859 proven UI strings: the scan includes some internal strings and does not yet cover
all Android native dialogs, domain display labels, plural/date grammar or all platform
messages. This is why swapping a handful of labels is not “translate the entire app.”

What was required, and where it stands: (1) keyed messages and a separate `AppTextKey` per
string — done for the core flow; (2) complete catalogues — done for those keys, and the
gate refuses a partial one; (3) the persisted setting already existed and now drives these
pages too; (4) display-time resolution — done, with one-pass `{placeholder}` substitution,
but locale-aware plurals/dates are still open; (5) RTL — the setup flow mirrors, the core
flow is not yet checked in Arabic; (6) the coverage/placeholder gates exist and run on every
PR; screenshots and native review do not.

What is actually left, in the order it should be taken:

1. **Legal and the reminder sheet.** These need a person qualified to sign the wording off,
   not a translation pass. Until then they stay English and labelled.
2. **The remaining screens** — Capture, Record, Detail, Trip card, Trips, Search, Close day,
   Budget, Import, the setup trip form. Same mechanism, more keys: `keys.txt` grows, twelve
   columns follow, and `build.py --check` keeps them honest.
3. **Number and date formatting.** Totals currently use the same digit grouping in every
   language. Arabic and Hindi readers expect their own grouping and separators for
   *display* while stored values stay canonical — the same rule the currencies already
   follow.
4. **Native-speaker review** of the 201 translated strings, especially the two sentences
   that describe what leaves the phone.
5. **Screenshots per route per script**, which `tools/demo-browser/check.mjs` can produce
   and nothing yet runs for the translated languages.

English voice notes remain English: the bundled model is English, and inventing a
translation of what it heard would be a claim the app cannot keep.
