# Changelog

Version numbers apply to code and release candidates, not a claim of store approval.

## 1.1.0 — 2026-12-02

### Added
- Preview-first day reconciliation; persisted Active/Closing/Closed trip lifecycle, explicit unsettled closure and audited reopening. Static trip summary, reimbursement tags, local CSV/text export and closed-trip PNG.
- Local capture-integrity holds: perceptual duplicate-frame and merchant magnitude checks, durable review, trip-local Cash/Card, and separate Tickets category. New trips require Lodging/Tickets photos; existing trips opt in.
- Local merchant-category memory from settled receipts, ranked OCR amount choices, and a separate closed-day spending projection; no AI or network service.
- Native iPhone host, simulator launch evidence and captured-screen artifacts.
- Fresh-private-browser entry checks for the sample and ordinary onboarding paths.
- Local Android release-keystore configuration and artifact-level signature/version checks.
- Standalone web manifest and versioned offline application-asset caching.
- Release, contribution, security and issue-reporting guidance.

### Changed
- Currency conversion now uses fixed INR-anchored reference estimates for the named catalog. No runtime rate-fetch integration is included; manual corrections remain local.

### Fixed
- **Every language is listed, by its own name.** The language row searched eleven; it now
  searches eighty-five, and says which are written out and which are not yet, so nobody
  scrolls a list that cannot show them ภาษาไทย. **Russian is the twelfth written-out
  language**, completing the MVP set — the eleven most-spoken with Polish and Tamil kept,
  plus the eighth most-spoken language in the world, which the old list had no column for.
- Background OCR now fills untouched open receipt fields; weak numeric candidates remain visible as unconfirmed suggestions rather than being discarded.
- Sample-trip reminder overlay intercepting the centre dock action.
- Android migration CI shell invocation and test-APK fixture loading.
- Release notes incorrectly describing a release-signed APK as a debug build.
- **The shared UI compiles again.** The i18n merge left `CapturePage` declaring
  `language()` twice and `SecondaryPages`/`TabPages` calling `AppTextKey` and
  `language()` with neither imported, so every CI job failed before running a test;
  `Language.count` now carries every hole its sentences use.
- The release workflow publishes the APK under the stable `ariadne.apk` name as well as
  the versioned one, so `releases/latest/download/ariadne.apk` stops 404ing per release.

### Still limited
- Browser trips, rates, settings and photographs persist in IndexedDB (see README); the service worker caches the app, it does not store records.
- Native picker/glasses, notification delivery and production-key upgrades need device verification.
- No Play/App Store/TestFlight distribution is offered. GitHub Releases, Pages and source are the supported routes.

## 1.0.0 — Existing preview

The existing APK attachment was a debug-signed preview. Do not assume a future
release key can update it in place. See [release and recovery](docs/RELEASE-AND-RECOVERY.md).
