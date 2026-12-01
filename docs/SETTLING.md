# Settling a day, closing a trip

## Day reconciliation

“Reconcile day” opens a **preview**, never a silent batch write. Proposed figures
are shown in capture order, with their merchant, currency and disposition. One
confirmation settles the clear totals; missing, weak, ambiguous and integrity-held
frames remain in the review sequence. A clear OCR total needs a total-line score,
confidence ≥0.55 and a margin ≥0.15 over another candidate. Those eligibility facts
are persisted. Legacy/weak readings are conservatively excluded from bulk consent.

Consent is bound to the saved amount/currency/merchant/category/hash/state, review
key and eligibility. The outbox rechecks each previewed frame under its edit/OCR
lock. If anything changed, that frame stays pending for a new preview. A batch is
not one enormous transaction: interruptions keep completed confirmations and leave
the rest pending. Nothing disappears and no amount is inferred for an exception.

## Trip lifecycle

`TripLifecycle.next` is total:

- **Active → Closing** opens the summary and stops new photographs/manual entries.
- **Closing → Closed** requires either zero outstanding frames or an explicit
  “close with frames marked unsettled” decision. Flags are not waived. Unsettled
  amounts stay out of totals, and every outstanding frame remains named in summary.
- **Closing → Active** is an explicit cancellation.
- **Closed → Active** requires a nonblank reason (up to 500 characters), with one
  timestamped `REOPEN` line. Repeating the same action from Active is refused; it
  cannot duplicate the audit line. Later close/reopen cycles get their own lines.

A missing/invalid start date refuses the transition. Domain trips normally have a
non-null `LocalDay`; the reducer also handles a missing start, and the SQL store
validates the raw stored date rather than treating its display fallback as valid.

Migration 11 persists the phase, audit lines, reimbursement and settlement flags.
Existing `closedAt` records migrate to Closed, not Active. Closure, outstanding
markers, conversion snapshots and the audit line are one database transaction.
The UI invokes transitions under the same outbox lock as recognition completion.
A late recognizer cannot change a closed record. Reopening requeues an interrupted
extraction instead of leaving a permanently “reading” frame.

Closed records reject capture insertion, amount/category/payment/reimbursement
edits, individual deletion, traveller changes and day-state changes. Database
predicates also protect capture updates against stale callers. The register says
Closed/Closing, the shutter explains the block, and no new day rows are created.
Explicit whole-trip deletion is still available as the existing “forget this trip”
action. Global display preferences do not rewrite a closed trip's currencies.

On new closures, saved conversion rates are pinned; unavailable conversion is
pinned as unavailable too, so fetching a rate later cannot silently change the
closed summary. Original amounts remain stored in their own currency. Pre-upgrade
closed records retain their historical rate metadata; the new closure snapshot
is installed when the explicit close flow runs.

## Summary

`TripSummary.of` is a pure reducer over one trip's captures, day cards, audit lines,
quoted travellers and rate table. Yours is calculated exclusively from settled,
integrity-cleared local entries. Theirs is kept as a separate list and never enters
that arithmetic.

The printed summary includes:

- One total in the trip's base currency. Unconvertible entries are individually
  named with their original currency, outside that total.
- Static Canvas per-day columns and category bars, with exact textual figures.
  No chart dependency, chart gestures, red warning or interactive tooltip.
- Cash, Card and Unspecified payment subtotals, using the same converted amounts.
- Separate quoted traveller block, current kept-frame count, outstanding count
  and each outstanding frame's name/ID, date and known amount.
- Deleted count from durable deletion lines, minus frames since restored. It is
  **tracked deletions**, not invented history from before this version. Whole-trip
  deletion removes its audit as part of deliberately forgetting the trip.
- Timestamped record lines, including reopen reasons.

## Artifacts

Export controls are at the bottom and run only after a tap. No export HTTP client,
background upload or automatic sharing has been added.

1. **CSV:** `LedgerExport.csv` is a pure function. Columns are exactly
   `date,amount_minor,currency,category,merchant,cash_or_card,reimbursable,has_photo,settled`.
   Minor units are integers; missing reimbursement is blank, not false. Commas,
   quotes and line breaks are RFC 4180 escaped. Formula-like merchant strings get
   a leading apostrophe in the CSV (as in the existing archive export); the stored
   merchant is unchanged. Import those cells as text.
2. **Text ledger:** `LedgerExport.text` prints readable own entries and quoted
   traveller entries separately, with record lines. The same text is available to
   Copy and Save. Compact handoff codes retain their existing format.
3. **Card PNG:** the existing graphics-layer exporter now targets the closed-trip
   summary. The PNG action is absent for Active/Closing trips. CSV/text remain
   available for explicitly chosen interim exports.
4. **PDF:** intentionally not built in this pass; optional, not a hidden dependency.

Android uses the document-save picker with CSV/text MIME types; desktop uses a file
save dialog, browser a download and iPhone a document-export picker for text files.
The app itself uploads nothing. The destination chosen in an OS picker remains
under the person's control. The existing user-initiated PNG platform surface is
retained. Browser records live in IndexedDB and survive a reload; a blocked store
falls back to memory for the session.
ZIP archives also include phase, reimbursement, unsettled/frozen metadata and audit.

## Android OCR: reproduced shared-code failures

Two code paths could leave a visible receipt's field blank:

- `AppModel.refreshAfterExtraction` refreshed the day/stack but did not refresh the
  open detail/sheet amount. It now updates untouched fields from the recognized row,
  preserving a typed draft or chosen alternative currency.
- `ReceiptParser` can return `Nothing` with ranked numeric candidates below its
  confidence floor. `ExtractionService` previously discarded those candidates when
  writing the amount. It now keeps the top weak candidate as an **unconfirmed**
  suggestion, explicitly ineligible for batch settlement. No new recognition
  service, paid dependency or confidence-floor reduction is involved.

The regression tests reproduce a sheet opened before OCR completion, a weak
`45.00` reading and an in-flight human edit. These establish the shared plumbing;
they do not prove that ML Kit successfully reads every photograph. No failing
photo/device log was supplied. Native recognition failures, glare, focus and script
coverage still require the real image/device for diagnosis.

## Tests and verification

- `SettlingTest`: missing start date; total lifecycle transition matrix; reason
  validation; exact CSV columns/escaping; preview freshness; unsettled exclusion.
- `TripSummaryTest`: settled base-currency arithmetic; traveller isolation; per-day,
  category and payment agreement; frozen missing-FX and snapshot conversion;
  deleted/restored counts.
- `SettlingIntegrationTest`: fourteen-frame preview with one confirmation; stale
  preview refusal; exceptions; closed shutter/store refusal; once-only reopening;
  late OCR rejection/requeue; sheet updates; local CSV and quoted-text separation.
- Android instrumented migration test: phase, unsettled/reimbursement and reopen
  history across database reopen. SQLite probe checks migration and closed-write
  predicates independently of UI.

Two older test fixtures used to insert historical rows directly into an already
closed trip. They now seed while Active and close explicitly, retaining their
original trip-scoping/Stats assertions. The old assertion that global preferences
rewrite *every* trip is replaced with active-trip updates plus an explicit closed-
trip immutability assertion, following the new read-only requirement. FlowCheck
now checks the intermediate Closing phase before explicitly finishing closure.

Local no-Gradle gates are not native/device or visual proof. Platform compilation,
instrumented migration/reopen tests and simulator launch remain separate CI gates.
