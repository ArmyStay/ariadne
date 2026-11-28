# Approved offline interface localization — outstanding work

This is an implementation plan, **not a claim that the app is already translated**.
No partial language selector has been exposed as a finished full-app feature.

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
2. Complete all eleven bundled catalogues, including dialogs, accessibility labels,
   validation, reminders, empty/error states, categories/currencies, privacy and terms.
3. Persist the setting with a forward SQLDelight migration and export/schema handling;
   add Settings language selection only with clearly stated coverage.
4. Resolve messages at display time, including model notices, so switching language does
   not leave queued English messages. Preserve interpolation parameters and implement
   locale-aware plural/date/number formatting without changing stored canonical values.
5. Arabic RTL layout and directional icons; preserve LTR currency codes, ISO input,
   identifiers and appropriate text direction for user-entered notes. Verify Tamil/Hindi,
   Arabic and CJK font shaping and fallback on each target.
6. Coverage/placeholder/plural gates for every catalogue; actual screenshots of every
   route in long-text German/Polish, Arabic RTL and CJK/Indic scripts; native speaker
   review of legal/safety wording. Never use silent English fallback as proof of coverage.

The current pass implements the reference-led manual form and real bundled local voice.
The Settings language control and full-app catalogues are **not implemented yet**.
