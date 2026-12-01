# Local intelligence, not AI

These features add no model service, account, telemetry, permission or network call.
Their rules live in `core/model`; existing platform OCR supplies text where available.
They do not make browser OCR or durable browser storage exist.

## 1. Merchant memory

`MerchantMemory.categoryFor` derives a category from the latest matching **settled
local receipt** (confirmed or archived). Case and whitespace are normalized through
`MerchantName`; no fuzzy brand matching. Confirmation time, then capture time and ID,
make selection deterministic. Records from all local trips can contribute; a
traveller's imported figures cannot, because they are not local captures.

Extraction applies this silently only when the new capture has no category. It works
when OCR reads a merchant but not an amount. A user-set category is never overwritten.
Unknown merchants stay uncategorized: this replaces the extraction path's broad
keyword guesses (for example, a name containing “cafe” always becoming Food).

There is no duplicate memory table to drift from the record. Editing/deleting the
source receipts changes future results; a null category on the latest matching
settled receipt suppresses an older category. An inherited category only becomes
history once its receipt is settled. No manual category choice is required.
Memory survives restarting the extraction service because it is rebuilt from the
store. It lasts only as long as the platform's records, and in the browser those
records are IndexedDB-backed and survive a reload. It is not a separate persistent
profile or a shared profile.

## 2. Ranked OCR amounts

`AmountCandidates.rank` extracts up to five distinct amount/currency pairs and orders
them by deterministic rule score. Total labels, adjacent currency and position help;
subtotal/tax/change/refund and identifier contexts are rejected unless the line is
also a total. Malformed grouping, signed values, hidden controls and oversized OCR
input are rejected. Scores are **not statistical probabilities**.

The existing receipt parser now uses that same ranking for its top suggestion.
Detail and Close Day show horizontally scrollable choices, strongest first, with
currency codes and strong/possible/weak labels. Picking fills the amount/currency;
Save or Confirm is still required. Manual entry and keeping no amount remain.
A draft selected in Close Day survives background extraction refreshes.

Explicit currency codes on different lines stay attached to their own candidates;
a line with several different codes is omitted rather than paired by guesswork.
When a line has no explicit code, it inherits the parser's receipt currency or trip
fallback. Symbols such as `$` are ambiguous: check the displayed code. This is a
heuristic receipt reader, not a guarantee that every offered number is a total.

The winning amount is stored as before. **Alternatives are a bounded session cache**
for the last 64 extraction results, not a schema migration or raw-OCR archive. After
restart or eviction, use the existing reread action on an unsettled photograph to
regenerate alternatives. A failed reread clears its cached alternatives. Platforms
without OCR still support typing; no chooser is fabricated for them.

## 3. End-of-trip projection

`TripProjection.estimate` scales the average of closed-day base-currency totals over
the planned trip length. Closed zero-spend days count; open, future and out-of-trip
days do not become samples. The displayed estimate cannot be below known settled
spending. It appears on the Trip page separately from the recorded total, with the
number of sampled days and optional projected budget room/overrun.

Money uses Long minor units. Division retains its remainder and rounds half up once;
overflow or negative input returns no estimate. No estimate is shown before evidence,
after the planned end, after trip closure, when all days are closed, or when a settled
amount lacks conversion into the trip currency. Existing stored FX rules are reused;
projection never requests a rate. Only your local totals contribute, not a traveller's
quoted figures. This assumes the sampled spending pace continues; it cannot predict a
future flight or other exceptional purchase.

## Verification

- `core/model/src/commonTest/kotlin/com/ariadne/model/LocalIntelligenceTest.kt` tests
  normalization, settled-only history, corrections/clearing, deterministic ranking,
  currencies/scales, hostile OCR input, zero days, budget comparisons and overflow.
- `tools/adversarial/LocalIntelligenceIntegrationTest.kt` exercises real extraction,
  merchant memory, explicit category preservation, amount selection versus saving,
  Close Day currency/refresh behavior, and projection from stored closed days.
- The suites run through the existing no-Gradle harness and ordinary KMP tests.
  Shared UI compilation is separate; these tests are not a claim of device or
  screen-reader testing. No screenshot is substituted for a real receipt test.
