# Capture integrity

A suspicious figure stays visible, with its photograph. It does not become money
spent just because OCR returned a number. No photo is deleted and no decimal point
is silently moved by these checks. All decisions are local; no image or merchant
history is sent to a service.

## Rules

- **Duplicate frame:** decode the photograph, sample a 9×8 luminance thumbnail,
  and calculate a 64-bit difference hash. Blank/near-blank thumbnails do not get
  identifying hashes. A later capture is flagged only when it has the same trip,
  normalized merchant (case/whitespace), amount and currency, a hash within six
  bits, and a capture timestamp within ten minutes of an earlier frame. Ties use
  IDs for deterministic ordering. The window is stored per trip. A different
  filename or JPEG encoding is not a different receipt.
- **Magnitude:** use the upper median of the most recent twenty earlier settled,
  unflagged receipts for that merchant and currency on the trip. At least three
  observations are required. A figure within ±10% of 10× or 100× that median asks
  for a decimal-point check. It does not correct the figure. Missing history,
  currencies that differ, zero values and overflow are not evidence.
- **Receipt policy:** a total function of category, amount presence, decoded-photo
  presence and the trip's required-category set. New trips require a photo for
  **Lodging and Tickets**; Food does not. **Existing trips migrate with an empty
  required-category set**, preserving their receipt-policy behavior. The Trip
  page explicitly enables/disables each requirement and warns that it applies
  to existing entries too. Tickets is appended to the category enum, preserving
  existing handoff ordinals (seven categories still fit the three-bit field).
- **Payment:** Cash/Card is one tap on manual entry, receipt details or day review.
  An explicit choice is stored on that expense and remembered for subsequent
  expenses on that trip. Earlier expenses are not rewritten. Old entries remain
  unspecified. Other trips have independent defaults.

The thresholds are conservative heuristics, not identity or fraud proof. Cropping,
rotation, perspective changes, glare or missing merchant text can prevent a match;
visually similar receipts can still be false positives. The magnitude rule is a
10×/100× decimal-shift check, not a general anomaly detector or a price predictor.

## Review and counting

Details/day review explain the hold. Correct and save the amount, or explicitly
acknowledge the **saved** amount as a separate genuine expense. That durable review
is tied to the amount, currency, normalized merchant, hash, timestamp and category;
editing those facts invalidates it. Review cannot waive a required photograph.
A manual entry can be saved without losing its information and then have a receipt
attached in Details. Keeping an entry without an amount remains possible.

`CaptureIntegrity.evaluate` derives issues from current rows and the trip policy.
Both stores use it on ledger reads; flags supplied by an old saved row are not
trusted. `Capture.countsTowardTotal`, FX/category reducers, handoff generation,
Stats and projection inputs exclude held amounts. Outbox confirmation checks the
newly saved facts under its OCR/edit lock, including bulk and detail paths.
Closing a day with unresolved flags is refused. Trip closing requires settlement
or an explicit unsettled decision; those flags remain visible and excluded. See
[Settling](SETTLING.md).
Legacy raw SQL diagnostic aggregations are not used for application totals.

## Files and persistence

Migration `10.sqm` adds nullable payment/review/hash metadata and explicit legacy
policy defaults without changing amounts or deleting rows. Repair-path columns
are included in `Open.kt`. ZIP exports retain the policy, payment, hash and review
metadata; the hash is a decimal string to avoid JavaScript's integer precision loss.
The existing compact handoff remains a copy of amounts, not a transfer of private
receipt images/payment metadata.

`PhotoLifecycle` inspects persisted bytes before inserting a capture and again on
recovery, including legacy paths and missing files. `demo:` paths/empty bytes are
not proof of a receipt. Android/Desktop use bounded thumbnail decoders; iPhone
and browser inspect decoded pixels from their already size-normalized imports.
Missing/corrupt/unsupported images yield no new evidence. Recovery retains a
previously decoded fingerprint when bytes go missing, so losing a file cannot
silently release a known duplicate; that retained hash never satisfies photo presence. Failed row insertion keeps
the completed photo for recovery. Attaching a manual receipt preserves identity
and amount, and recovery can finish a file-before-metadata interruption.

Browser storage is durable on the same terms as the native database: the manifest
and the photographs are written to IndexedDB after every change, so they survive a
reload and an offline launch, and clearing site data removes them exactly as
uninstalling the app does. Where IndexedDB is blocked (strict private browsing) the
session falls back to memory and the record is lost on reload. Recovery of an orphan
photo without any row cannot recover payment/amount information that never reached
the database. Fingerprints are heuristics, not cryptographic verification of stored
bytes.

## Evidence and limits

- `CaptureIntegrityTest`: hash/contrast, same-merchant/amount/currency/time rules,
  distance boundaries, timestamps, magnitude fixtures/overflow, policy truth table,
  review invalidation, history exclusion, Tickets wire compatibility.
- `CaptureIntegrityIntegrationTest`: actual PNG/JPEG decoding, changed encoding/
  brightness, file recovery/restore/missing files, interrupted attachment, queue
  gates, all total reducers, payment scoping, handoff and new-trip defaults.
- `sqlite_probe.py`: real SQLite migration defaults and metadata after reopen.
- Android instrumented migration test: generated SQLDelight store round-trip of
  hash, policy, review and payment, including resolved duplicate totals.

Run `tools/adversarial-check.sh` and `tools/bootstrap-toolchain.sh`. Platform
compilation and Android instrumented tests run in CI; local JVM tests do not
prove camera permissions, physical-device recognition, or kill timing. No claim
of calibrated real-world duplicate accuracy is made by the synthetic fixtures.
