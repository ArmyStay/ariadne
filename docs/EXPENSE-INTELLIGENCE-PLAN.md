# Expense intelligence and business reporting plan

All analysis stays on device. Suggestions are advisory, distinguish estimates from
recorded expenses, and never automatically change the ledger or decide eligibility
for reimbursement. Use deterministic methods first; only introduce a local trained
model when it demonstrably improves the result and can run on supported targets.

## Phase 1 — Budget awareness (started)
- Surface the existing closed-day projection and its sample size, alongside actual spending.
- Show remaining budget per remaining day and avoid guidance when currency conversion is incomplete.
- Flag unusually costly days using a transparent personal baseline. Require enough history;
  do not conflate an alert with a policy violation.
- Test dates, currency gaps, zero history and arithmetic boundaries.
- Follow-up: extend to individual expenses and carefully evaluate incomplete amounts.

## Phase 2 — Recurring expenses (started)
- Added advisory daily/weekly patterns from three recent settled entries for the same
  merchant, trip and currency. The projection removes their historical costs from the
  daily baseline and estimates future occurrences at the most recent converted cost.
- Detect candidates only from repeated confirmed entries, with a merchant/category and
  currency, enough observations, and explicit cadence and confidence.
- Patterns can be ignored and restored for the current app session; choices are not
  yet persisted. Test cadence, FX, export and incomplete entries on real devices.
- Test sparse data, FX, date boundaries, irregular charges and duplicate entries.

## Phase 3 — Receipt assistance and duplicates (started)
- Added advisory exact-match warnings in manual entry and receipt detail against
  finished entries on the same trip and filing date. Existing photo-hash checks remain separate.
- Audit existing on-device OCR, amount candidates, merchant category memory and
  photo-based duplicate checks before extending them.
- Suggest merchant, date, total, currency, tax and category with evidence and user
  confirmation; retain the source photo and never silently overwrite fields.
- Extend duplicate detection to manual entries and cross-day imports as advisory
  matches, avoiding automatic deletion. Test refunds, same-price legitimate purchases,
  multi-currency receipts and ambiguous OCR.

## Phase 4 — Business expense review and reports (started)
- Added an advisory review for finished entries and an actuals-only CSV. The CSV
  records whether a receipt is marked present, but does not include receipt images.
- Added Android PDF generation with actual expense rows and their receipt images;
  PDF export on other targets and real-device verification are still outstanding.
- Review confirmed actual entries for missing amounts, categories and receipts; allow
  users to inspect and correct them without asserting company policy or reimbursement approval.
- Produce a spreadsheet-compatible report with explicit currency and amount formatting,
  and a PDF with actual entries and receipt images. Keep predictions out of both.
- Define the platform save/share adapters, receipt availability and clear handling for
  missing files; sanitize spreadsheet cells and test exports on each supported platform.
- Existing CSV/text ledger and local archive are useful foundations, not the finished
  PDF/receipt report.

## Phase 5 — Natural-language search (started)
- Added a bounded English grammar for category, recent weekday/relative or ISO date,
  and over/under amounts with an explicit currency. Ordinary search is retained.
- Extend the local search index with explicit, inspectable category, date, amount and
  currency filters. Resolve relative dates against the device clock; do not compare
  amounts across currencies without conversion.
- Test ambiguity, localization and unsupported queries; preserve ordinary text search.

## Slow phones and networks
- [x] Receipt photos are bounded before processing: Android rejects inputs over 20 MiB,
  40 megapixels or 12,000 pixels per edge, downsizes OCR/camera images to 1,600 pixels,
  and caps multi-photo selection at 12. Browser imports reject files over 20 MiB.
- [x] Android receipt OCR uses bundled on-device ML Kit script models with an 8-second
  timeout per recognizer. Accepted captures and photos remain local; the durable outbox
  resumes interrupted work and retries failures with capped backoff.
- [x] The web service worker caches versioned application assets only; it does not cache
  receipt data or API responses. The expense/OCR flow has no app-level HTTP API client,
  so there are no response headers for the app to control.
- [ ] Profile on physical low-end devices and under throttled-network conditions. These
  measurements have not been performed; browser asset loading is the only network path
  in scope for this plan.

## Release gates
- Add unit tests for pure calculations and parsers; integration tests for storage,
  receipt permissions and each platform exporter; verify light/dark and accessible UI.
- Validate real builds and manually test Android, desktop, web and iOS where supported.
  Document limitations instead of treating syntax checks as a successful app build.
