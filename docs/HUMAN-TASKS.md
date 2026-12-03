# Human-run checks and remaining work

This is the single checklist for actions that need a physical device, real browser
review, account access, production credentials, or an owner decision. Automated build
and test commands are in [BUILD.md](BUILD.md) and [TESTING.md](TESTING.md). Do not mark
an item complete from source inspection or a test harness alone.

## Open product work

- **Expense projections:** budget guidance and unusual-day notices use local,
  deterministic calculations. Extend review to individual expenses and incomplete
  amounts without presenting estimates as recorded spending.
- **Recurring expenses:** patterns are advisory and require repeated confirmed entries.
  Ignore/restore choices currently last only for the app session; persistence and
  restart behavior remain open.
- **Receipt assistance and duplicates:** amount candidates, merchant memory, and
  same-trip/same-day advisory duplicate warnings exist. Tax/category suggestions and
  broader cross-day matching remain open; never silently overwrite fields or delete a
  possible duplicate.
- **Business reports:** actuals-only CSV and Android PDF export exist. PDF export on
  other targets is not implemented. Verify the Android PDF and its local save flow on a
  device before treating it as ready to share.
- **Natural-language search:** the current parser is a bounded English grammar for
  categories, dates, and explicit-currency amount comparisons, not general language
  understanding. Broader localization and ambiguous-query behavior are not complete.
- **Slow phones and networks:** photo-size bounds, local OCR timeouts, offline
  fallbacks, and durable queue behavior are implemented. Physical low-end-device and
  throttled-network profiling has not been done. The expense/OCR flow has no app-level
  HTTP client, so the app has no response-header control; browser asset loading is the
  network path in scope.
- **Data restore:** exported archives are readable copies, not restorable backups.
  Import/restore is not implemented and must be designed and tested before promising
  recovery.

## Android device checks

Use an expendable device or test installation. Do not remove an existing installation
to work around a signing mismatch.

1. Fresh install; grant camera access, capture a receipt, review the photo, wait for
   on-device OCR, correct the amount, and finish Close Day.
2. Repeat with camera permission denied and later granted through Settings. Library
   import and manual entry must remain usable when camera access is denied.
3. Use receipts with different orientations, currencies, merchants, faint print, and
   missing/ambiguous totals. Confirm OCR is advisory and that uncertain amounts stay
   editable; test airplane mode and an interrupted/retried capture.
4. Export the CSV and Android PDF locally. Check missing-receipt and missing-amount
   handling, totals, currencies, receipt images, cancellation, and a report near the
   documented size limits.
5. Test reminder permission and delivery, offline voice behavior, and glasses only
   with authorized hardware and locally configured credentials. The speech-recognition
   offline preference is a best-effort hint; providers may use network services.
6. Profile a low-end phone and a throttled network. Record device/OS, scenario,
   network profile, elapsed time, peak memory if available, failures, and retry outcome.
   Do not substitute emulator timing for physical-device measurements.

## iOS device and accessibility checks

CI builds and launches the native iOS host in a simulator, but does not prove physical
camera, picker, glasses, signing, or accessibility behavior. On an authorized iPhone:

1. Test first-use camera permission, denial/recovery through Settings, photo capture,
   cancellation, multi-image import, rotated images, HEIC input, backgrounding, and
   interrupted capture.
2. Verify saved photos survive restart and that late camera/picker callbacks cannot
   attach a photo to a different trip or date.
3. If testing Meta glasses, use a valid local developer registration and verify
   permission denial, disconnect, timeout, backgrounding, and successful photo
   delivery. Keep app IDs and tokens out of chat and Git.
4. Inspect small-screen, landscape, iPad, safe-area, large-text, and VoiceOver behavior.
   Repeat the relevant large-text and screen-reader checks with TalkBack on Android.

The simulator has no physical camera or glasses. Use the iOS build/verification
commands in [BUILD.md](BUILD.md); record CI run URLs, commit SHA, simulator model, and
what was actually tested. A screenshot or surviving process is not visual approval.

## Browser review

- Open the published seeded demo in a fresh private context after deployment. Confirm
  the app is ready, the seeded Home is visible, and the unseeded URL still opens
  onboarding.
- Review responsive layouts, text clipping, keyboard behavior, and horizontal overflow
  at phone, tablet, and desktop widths. Browser automation is not visual approval.
- Confirm records survive reload when IndexedDB is available. If storage is blocked,
  verify the app explains the in-memory fallback. OCR is unavailable in the browser.
- Record the deployed commit and artifact evidence. A successful HTTP response alone
  does not establish that the current build was deployed.

## Release, recovery, and owner actions

- **Production signing is not ready until an owner creates and safely backs up the
  production key.** Keep at least two encrypted backups and store passwords separately.
  Configure signing secrets only in the protected release environment; never commit or
  share the key/passwords.
- Verify the signing certificate and test updating an installation signed by the same
  key. Never uninstall an existing differently signed app as a migration shortcut:
  uninstalling removes its private data. A ZIP export is unencrypted and cannot be
  restored by this build.
- Before publishing, verify release metadata, APK signature/version, checksums, and
  installation/update warnings; test the candidate on supported Android versions.
  Publish only after restore limitations and platform availability are stated clearly.
- The repository About description still needs an owner update. Verify it in GitHub.
- For any contest submission, recheck the official current rules and deadline, verify
  the essay's word count and factual/personal claims, and test the public first-door
  URL after deployment. The entrant must submit personally; do not automate the form.
  Confirm the minimum-platform requirement directly from the official rules before
  submitting.

