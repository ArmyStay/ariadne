# Changelog

Version numbers apply to code and release candidates, not a claim of store approval.

## 1.1.0 — Unreleased

### Added
- Local capture-integrity holds: perceptual duplicate-frame and merchant magnitude checks, durable review, trip-local Cash/Card, and separate Tickets category. New trips require Lodging/Tickets photos; existing trips opt in.
- Local merchant-category memory from settled receipts, ranked OCR amount choices, and a separate closed-day spending projection; no AI or network service.
- Native iPhone host, simulator launch evidence and captured-screen artifacts.
- Fresh-private-browser entry checks for the sample and ordinary onboarding paths.
- Local Android release-keystore configuration and artifact-level signature/version checks.
- Standalone web manifest and versioned offline application-asset caching.
- Release, contribution, security and issue-reporting guidance.

### Fixed
- Sample-trip reminder overlay intercepting the centre dock action.
- Android migration CI shell invocation and test-APK fixture loading.
- Release notes incorrectly describing a release-signed APK as a debug build.

### Still limited
- Browser records/photos remain session-local; service-worker caching is not IndexedDB persistence.
- Native picker/glasses, notification delivery and production-key upgrades need device verification.
- No Play/App Store/TestFlight distribution is offered. GitHub Releases, Pages and source are the supported routes.

## 1.0.0 — Existing preview

The existing APK attachment was a debug-signed preview. Do not assume a future
release key can update it in place. See [release and recovery](docs/RELEASE-AND-RECOVERY.md).
