# Approved offline interface localization — outstanding work

This is an implementation plan, **not a claim that the app is already translated**.
The new setup flow now has twelve bundled catalogues, script-font subsets, RTL setup,
a persisted language choice, and a Settings editor. A non-English selection explicitly
warns that other app screens may still appear in English. It is **not** presented as
finished full-app localization. See [ONBOARDING.md](ONBOARDING.md).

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

Still required:
1. Extract explicit keyed UI messages; separate user data and internal identifiers.
2. Complete all twelve bundled catalogues, including dialogs, accessibility labels,
   validation, reminders, empty/error states, categories/currencies, privacy and terms.
3. Extend the existing persisted setting (migration 8, settings/export/browser adapters)
   from its current clearly labelled setup coverage to full-app coverage.
4. Resolve messages at display time, including model notices, so switching language does
   not leave queued English messages. Preserve interpolation parameters and implement
   locale-aware plural/date/number formatting without changing stored canonical values.
5. Arabic RTL layout and directional icons; preserve LTR currency codes, ISO input,
   identifiers and appropriate text direction for user-entered notes. Verify Tamil/Hindi,
   Arabic and CJK font shaping and fallback on each target.
6. Coverage/placeholder/plural gates for every catalogue; actual screenshots of every
   route in long-text German/Polish, Arabic RTL and CJK/Indic scripts; native speaker
   review of legal/safety wording. Never use silent English fallback as proof of coverage.

The Settings language control and onboarding catalogues are implemented in source.
Full-app catalogues, translated runtime notices, first-trip form localization, and
full-app RTL/font coverage remain **unfinished**. English voice notes remain English.
