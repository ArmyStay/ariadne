# Adversarial audit

**Target:** `fcbf831` (`main`, clean checkout at audit start). The repository advanced to this commit while the review was starting; the audit did not create or request the commits in its history. No production code, tests, or files were changed by the audit. This document and `HYGIENE.md` are the requested reports only.

Severity is ranked by user harm and likelihood. Runtime claims are labeled separately from source-based evidence. No finding has been fixed; approval is still required before changes or cleanup.

## Agent 1 — whitebox review

### High — A process stop can strand a saved photo without a capture row

`AppModel.persistPhotograph` awaits the photo write, then constructs and inserts the capture row ([AppModel.kt:633](../ui/app/src/commonMain/kotlin/com/ariadne/app/AppModel.kt#L633), [AppModel.kt:651](../ui/app/src/commonMain/kotlin/com/ariadne/app/AppModel.kt#L651)). A process death after `PhotoFiles.write` returns and before `store.insert` commits leaves a complete photo with no row. The exception handler cleans up when insertion throws, but cannot run after process death. The README names `CaptureCommitter`, but a full-repository `git grep -n 'CaptureCommitter' -- core ui app tools` finds only its declaration at `core/store/src/commonMain/kotlin/com/ariadne/store/PhotoStore.kt:34`; the live app path uses `persistPhotograph`. `PhotoStore.collectOrphans` is only an interface declaration ([PhotoStore.kt:27](../core/store/src/commonMain/kotlin/com/ariadne/store/PhotoStore.kt#L27)); no live photo-store implementation or launch sweep calls it. Android can also leave a `.part` file if killed during its temporary write ([AndroidFiles.kt:35](../app/android/src/main/kotlin/com/ariadne/android/AndroidFiles.kt#L35)).

**Suggested fix:** use a recoverable pending-row protocol or reconcile files and rows at startup; make the recovery idempotent. **README:** contradicts “A capture cannot be lost” ([README.md:43](../README.md#L43)). The source proves the crash window; process-kill injection was not available.

### High — Trip deletion can discard rows after a photo-delete failure

`deleteTripNow` suppresses photo deletion failures and then deletes the trip row ([AppModel.kt:811](../ui/app/src/commonMain/kotlin/com/ariadne/app/AppModel.kt#L811), [AppModel.kt:820](../ui/app/src/commonMain/kotlin/com/ariadne/app/AppModel.kt#L820), [AppModel.kt:827](../ui/app/src/commonMain/kotlin/com/ariadne/app/AppModel.kt#L827)). Android and desktop implementations ignore the Boolean result of `File.delete()` ([AndroidFiles.kt:52](../app/android/src/main/kotlin/com/ariadne/android/AndroidFiles.kt#L52), [DesktopFiles.kt:34](../app/desktop/src/main/kotlin/com/ariadne/desktop/DesktopFiles.kt#L34)). A failed deletion can therefore leave private photo bytes after cascading away the only database references.

**Suggested fix:** propagate deletion failure and retain a retryable cleanup record until bytes are removed. **README:** weakens the local-only/deletion story and the “A capture cannot be lost” row; this is an orphan/privacy issue, not a network exfiltration finding. The failure path is source-proven; filesystem failure was not injected.

### Medium — Concurrent outbox events can validate against stale state

`Outbox.apply` reads the row and computes `QueueState.next` before entering its mutex ([Outbox.kt:75](../core/queue/src/commonMain/kotlin/com/ariadne/queue/Outbox.kt#L75)). Two callers can both validate from the same old state, then serialize writes that would not both be legal in sequence.

**Suggested fix:** put read, validation, and update under one lock, or perform the transition atomically in the repository. **README:** puts “Every state transition is legal or refused” at risk ([README.md:44](../README.md#L44)). A deterministic racing-caller test is still needed.

### Medium — An extraction job can outlive the app graph

`ExtractionService` owns a private coroutine scope ([ExtractionService.kt:34](../core/extract/src/commonMain/kotlin/com/ariadne/extract/ExtractionService.kt#L34)); `AppGraph.close` cancels the graph scope but not that service scope ([AppGraph.kt:112](../ui/app/src/commonMain/kotlin/com/ariadne/app/AppGraph.kt#L112)). Activity recreation can leave an old drain running while a new graph resumes the same persisted work. The old service's callback can still target the disposed graph.

**Suggested fix:** inject the graph-owned scope or close the extraction service as part of graph disposal. **README:** weakens the queue's single-owner/durable-work story. Lifecycle overlap was source-inferred, not reproduced on a device.

### Low — Blocking SQL defaults to the CPU dispatcher

`AriadneStore` defaults its blocking database context to `Dispatchers.Default` ([AriadneStore.kt:32](../core/store/src/commonMain/kotlin/com/ariadne/store/AriadneStore.kt#L32)). Long database work can compete with CPU-bound work.

**Suggested fix:** inject a blocking-work dispatcher appropriate to each platform. **README:** no direct contradiction; performance risk only.

### Refuted/limited observations

- `selectOpenCaptures` is deliberately global for extraction and resume ([Ariadne.sq:47](../core/store/src/commonMain/sqldelight/com/ariadne/store/db/Ariadne.sq#L47)); it is not the Nightfall query. Nightfall closes `capturesForDay(trip.id, target)` ([AppModel.kt:1452](../ui/app/src/commonMain/kotlin/com/ariadne/app/AppModel.kt#L1452)), and trip timeline loading filters open captures by `tripId` ([AppModel.kt:2659](../ui/app/src/commonMain/kotlin/com/ariadne/app/AppModel.kt#L2659)). A previous trip's capture is not shown in the current trip's Nightfall stack.
- Photo paths are built from IDs without an additional containment check, but no current untrusted value was found flowing into those IDs. Treat as defense in depth, not a demonstrated traversal.
- No SQL interpolation of traveller input was found.

## Agent 2 — adversarial input

### Medium — Receipt parsing has no input-size/work bound

`ReceiptParser.parse` joins and processes all supplied lines ([ReceiptParser.kt:23](../core/extract/src/commonMain/kotlin/com/ariadne/extract/ReceiptParser.kt#L23)); amount, currency, and date detection scan or rejoin the text ([ReceiptParser.kt:97](../core/extract/src/commonMain/kotlin/com/ariadne/extract/ReceiptParser.kt#L97), [ReceiptParser.kt:180](../core/extract/src/commonMain/kotlin/com/ariadne/extract/ReceiptParser.kt#L180), [ReceiptParser.kt:241](../core/extract/src/commonMain/kotlin/com/ariadne/extract/ReceiptParser.kt#L241)). A 1 MB line or 10,000 long lines trigger multiple full-input passes and allocations. There is no early size rejection. The amount regex is flat rather than a nested-quantifier catastrophic-backtracking pattern, so the demonstrated concern is unbounded input and repeated work, not a proven regex hang.

**Suggested fix:** set a documented OCR text/line bound before joins and parsing; add size and hostile-character fixtures in the no-Gradle gate. **README:** no direct claim contradicted, but unbounded parser work can make the local app unresponsive. Timing was not measured because the standalone Kotlin toolchain was unavailable.

### Medium — Malformed and negative amounts can become positive values

The numeric matcher excludes a sign and `parseNumber` removes punctuation from the whole part ([ReceiptParser.kt:137](../core/extract/src/commonMain/kotlin/com/ariadne/extract/ReceiptParser.kt#L137), [ReceiptParser.kt:286](../core/extract/src/commonMain/kotlin/com/ariadne/extract/ReceiptParser.kt#L286)). Source trace: `TOTAL 1.2.3` is parsed as `12.3`; `TOTAL -12.50` is parsed as positive `12.50`. A zero amount is intentionally ignored; an 18-digit whole amount exceeds the current plausibility ceiling; `,,` does not produce a number.

**Suggested fix:** reject ambiguous punctuation and signed values unless a deliberate, tested grammar accepts them. **README:** conflicts with the claim that parsed amounts are evidence rather than guesses ([README.md:41](../README.md#L41)). These are source traces; executable confirmation was unavailable.

### Low — Parser stress cases are absent from the standalone gate

`ReceiptParserTrapTest` covers five semantic traps, not 1 MB/10,000-line, NUL, RTL, emoji, or malformed-number stress ([ReceiptParserTrapTest.kt:98](../core/extract/src/commonTest/kotlin/com/ariadne/extract/ReceiptParserTrapTest.kt#L98)). `tools/test-domain.sh` invokes `ReceiptParserFixtureTest` but not `ReceiptParserTrapTest` ([test-domain.sh:33](../tools/test-domain.sh#L33)).

**Suggested fix:** add deterministic bounded cases to the standalone runner and define the intended behavior for malformed/negative text. **README:** no direct contradiction.

### Share-code results and test-style gap

`ShareCode` rejects pasted text above 8,192 characters before normalization and caps decoded entries at 200 ([ShareCode.kt:73](../core/model/src/commonMain/kotlin/com/ariadne/model/ShareCode.kt#L73), [ShareCode.kt:154](../core/model/src/commonMain/kotlin/com/ariadne/model/ShareCode.kt#L154), [ShareCode.kt:223](../core/model/src/commonMain/kotlin/com/ariadne/model/ShareCode.kt#L223), [ShareCode.kt:240](../core/model/src/commonMain/kotlin/com/ariadne/model/ShareCode.kt#L240)). `ShareCodeFuzzTest` exercises arbitrary UTF-16, NUL, emoji/surrogates, mutations, truncations, and oversized input ([ShareCodeFuzzTest.kt:15](../core/model/src/commonTest/kotlin/com/ariadne/model/ShareCodeFuzzTest.kt#L15), [ShareCodeFuzzTest.kt:69](../core/model/src/commonTest/kotlin/com/ariadne/model/ShareCodeFuzzTest.kt#L69)); it is included by the standalone runner ([test-domain.sh:31](../tools/test-domain.sh#L31)).

The desktop subprocess suite is in `app/desktop/src/jvmTest`, so it currently runs through Gradle rather than a `tools/*.sh` gate. That does not meet the request's no-Gradle rule for new tests.

## Agent 3 — stress and soak

### Medium — Queue drain work scales quadratically and failures block later rows

`nextForExtraction` reads all open rows and scans them for the next item ([Outbox.kt:57](../core/queue/src/commonMain/kotlin/com/ariadne/queue/Outbox.kt#L57)); each transition republishes and sorts all open rows ([Outbox.kt:116](../core/queue/src/commonMain/kotlin/com/ariadne/queue/Outbox.kt#L116)). Combined across thousands of rows, source structure implies quadratic or worse aggregate work. `ExtractionService.drain` is serial ([ExtractionService.kt:52](../core/extract/src/commonMain/kotlin/com/ariadne/extract/ExtractionService.kt#L52)), and each retry delay happens inline ([ExtractionService.kt:83](../core/extract/src/commonMain/kotlin/com/ariadne/extract/ExtractionService.kt#L83)). Four delays (2, 8, 30, 120 seconds) make one repeatedly failing row block newer work for up to 160 seconds. At 5,000 such rows, the theoretical delay is about 9.3 days, excluding OCR time.

**Suggested fix:** schedule retries by due time without sleeping inside the serial drain, and avoid rescanning/resorting every open row after every transition. **README:** weakens queue responsiveness; no explicit queue-size SLA. No 5,000-row benchmark was run.

### Medium — retry deadlines are not durable across restart

Retry counts/deadlines are in-memory maps ([Outbox.kt:28](../core/queue/src/commonMain/kotlin/com/ariadne/queue/Outbox.kt#L28), [Outbox.kt:82](../core/queue/src/commonMain/kotlin/com/ariadne/queue/Outbox.kt#L82)). `resume` resets `EXTRACTING` rows only ([Outbox.kt:36](../core/queue/src/commonMain/kotlin/com/ariadne/queue/Outbox.kt#L36)); persisted `FAILED` rows remain failed, and production code does not call the persistent retry store methods. Captures remain visible for manual handling, so this is loss of automatic retry/backoff, not loss of the capture itself.

**Suggested fix:** persist retry attempts and due time through the production outbox path, or explicitly make failed rows human-only. **README:** overstates queue resume if read to include retry schedules; no direct explicit retry-survives-process-death statement found.

### Runtime stress matrix — not proven

No 5,000-capture, 300-day, deletion-during-drain, fail-every-row, process-kill, or two-drains race soak completed. The existing `OutboxTest.retry_accounting_climbs_then_exhausts` covers state-machine exhaustion in memory, not durable restart or concurrent drain behavior. Trip deletion includes open captures in its `capturesForTrip` snapshot; a concurrent drain can race that snapshot and the cascading row delete. These are open test cases, not asserted failures.

The no-Gradle store gate stopped before SQLite checks because the local JDK/kotlinc toolchain was missing; Git Bash also failed to start under the sandbox.

## Agent 4 — privacy and permission audit

### Medium — The packaged APK drops `neverForLocation`

The source manifest declares `BLUETOOTH_SCAN` with `android:usesPermissionFlags="neverForLocation"` ([AndroidManifest.xml:9](../app/android/src/main/AndroidManifest.xml#L9)). The built merged manifest has only `android:name` at line 19 (`app/android/build/intermediates/merged_manifests/debug/processDebugManifest/AndroidManifest.xml:19`); the merger report lists no flag (`app/android/build/outputs/logs/manifest-merger-debug-report.txt:189-194`). `aapt2 dump xmltree` on the built APK likewise contains no `neverForLocation`. The flag is described by Android as the assertion that the app does not derive physical location from Bluetooth scans; the APK currently fails to carry that assertion. [Android Bluetooth permissions](https://developer.android.com/develop/connectivity/bluetooth/bt-permissions).

No `ACCESS_FINE_LOCATION` is declared, so this audit does **not** claim the app currently requests location permission or that a permission dialog was observed. **Suggested fix:** inspect the merged manifest and make the source declaration survive packaging; verify the packaged artifact. **README:** no direct claim; `docs/SDK-SETUP.md:99` says the packaged scan declaration has this flag, which is inaccurate.

### H1–H4 verdicts

| Hypothesis | Verdict | Evidence |
| --- | --- | --- |
| H1: README says “no network permission”, contradicted by INTERNET | **Refuted as phrased; broader wording is inconsistent.** The current README does not claim there is no network permission. It explicitly discloses the rate feed and currency pairs/IP at [README.md:50](../README.md#L50). INTERNET is explicitly declared at [AndroidManifest.xml:11](../app/android/src/main/AndroidManifest.xml#L11) and used by the allowlisted Android rate client. Separately, “nothing leaves the device except a rate lookup” at [README.md:76](../README.md#L76) conflicts with its voice-recognizer and export caveat at [README.md:121](../README.md#L121). |
| H2: SpeechRecognizer can upload audio; check offline extra | **Confirmed, conditional.** The in-app warning says the external recognizer may send audio ([AndroidVoiceEntry.kt:37](../app/android/src/main/kotlin/com/ariadne/android/AndroidVoiceEntry.kt#L37)); `EXTRA_PREFER_OFFLINE=true` is set at [AndroidVoiceEntry.kt:47](../app/android/src/main/kotlin/com/ariadne/android/AndroidVoiceEntry.kt#L47), but is only a preference. Ariadne has no `RECORD_AUDIO` permission because it invokes another app. |
| H3: BLUETOOTH_SCAN lacks `neverForLocation` and may force location | **Confirmed for the packaged flag; “force location” not demonstrated.** The source flag is lost in the merged APK. There is no fine-location permission, and no runtime permission dialog/scan test was performed. |
| H4: Tesseract temp output is world-readable | **Refuted for the active OCR path.** `DesktopOcr.kt:25-26` asks Tesseract for `stdout`, avoiding its output-base text file. The old Tess4J class is not the active recognizer. Android photo files are in private `filesDir`; the user-selected archive export writes to the URI chosen through the system picker, outside `filesDir` by design. |

### Permission inventory (built debug manifest)

| Permission | Origin/use | Avoidable? |
| --- | --- | --- |
| `CAMERA` | App manifest; CameraX requests it when using the shutter (`AndroidCamera.kt:77-108`). | Yes, by omitting camera; picker/manual entry remain. |
| `BLUETOOTH_CONNECT` | App manifest; wearable connection checks/requests it (`AndroidWearableCapture.kt:86-91`). | Yes, by removing optional glasses integration. |
| `BLUETOOTH_SCAN` | App manifest + Meta wearable scanner; source has flag, packaged APK drops it. | Yes with wearable integration. |
| `INTERNET` | Explicit app permission for user-triggered exchange-rate GET to `api.frankfurter.app` (`AndroidRateSource.kt:25-39,64-75`). | Yes if rate fetching is removed; manual/offline rates remain. |
| `POST_NOTIFICATIONS` | App manifest; requested only after user enables the evening reminder (`Reminders.kt:47-79`). | Yes; in-app fallback remains. |
| `BLUETOOTH` | Added by Meta Wearable Device Access dependencies; merger report lines 604-611. | Likely with those dependencies removed; verify target needs. |
| `ACCESS_NETWORK_STATE` | Added by Media3/DataTransport dependencies; merger report lines 782-789; no direct app use found. | Dependency/version driven. It reports connectivity and does not itself transmit data. |
| `com.ariadne.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | AndroidX Core signature-protected dynamic receiver plumbing; merger report 768-775. | Internal dependency plumbing; not a user-granted platform permission. |

No `RECORD_AUDIO`, `ACCESS_FINE_LOCATION`, `READ_EXTERNAL_STORAGE`, or `WRITE_EXTERNAL_STORAGE` appears in the merged debug manifest.

### Other Android surface checks

- `allowBackup=false` in source and merged manifest ([AndroidManifest.xml:30](../app/android/src/main/AndroidManifest.xml#L30)).
- `MainActivity` is exported only for `MAIN`/`LAUNCHER`; `ReminderReceiver` is `exported=false`; no `VIEW`/URI deep-link filter exists in the app manifest. The merged Meta `ACDCRegistrationService` is exported and has no manifest permission; this is SDK-provided IPC that needs review, not enough evidence alone to call it exploitable. AndroidX `ProfileInstallReceiver` is exported but guarded by `android.permission.DUMP`.
- `?seed=demo` is Wasm-only and selects an in-memory demo state ([Main.kt:33](../app/wasm/src/wasmJsMain/kotlin/com/ariadne/wasm/Main.kt#L33), [Main.kt:63](../app/wasm/src/wasmJsMain/kotlin/com/ariadne/wasm/Main.kt#L63)); it is not an Android deep link or upload path.
- Android photos use private `filesDir`. User-selected ZIP/PNG export writes to the URI chosen in the system file picker, which can be outside `filesDir` by explicit user choice. No other app-controlled photo path outside the private directory was found.

**Suggested fix:** correct the merged Bluetooth declaration and reconcile the top-level “nothing leaves” copy with the specific rate, voice, and export disclosures. **README:** internal privacy-copy contradiction at lines 76 and 121; SDK setup has the merged-manifest discrepancy.

## Agent 5 — offline and loss proof

### Source supports offline core operation; end-to-end offline claim is unverified

Rate fetch is explicitly user-triggered (`AppModel.refreshRates`, lines 134-136); the Android HTTP source is optional and fails back to saved rates (`AndroidRateSource.kt:25-39`; `AppGraph.kt:154-160`). Startup does not make a rate request. The app's own speech warning documents that the external recognizer can send audio; the offline hint is best-effort. Source therefore supports using the ledger offline, but no airplane-mode walkthrough of every screen/capture path was run.

**README:** “nothing leaves the device except a rate lookup” is too broad because voice can be external and exports can leave by user choice.

### Exact process-death window and Nightfall result

The unindexed-photo window is `PhotoFiles.write` completion at [AppModel.kt:640](../ui/app/src/commonMain/kotlin/com/ariadne/app/AppModel.kt#L640) to capture-row insert commit at [AppModel.kt:651](../ui/app/src/commonMain/kotlin/com/ariadne/app/AppModel.kt#L651). No production orphan sweep exists. This is the precise source-level counterexample to “a capture cannot be lost”; runtime kill injection did not run.

Nightfall processes the trip/day query one capture at a time and closes the day after those transitions ([AppModel.kt:1452](../ui/app/src/commonMain/kotlin/com/ariadne/app/AppModel.kt#L1452)). A process stop can leave a partially transitioned but persisted day. The source shows no row deletion in that loop, and a later close can continue unfinished transitions; no process-kill test was performed, so idempotent recovery remains unproven.

### Queue restart is partial

`Outbox.resume` resets `EXTRACTING` to `QUEUED` ([Outbox.kt:36](../core/queue/src/commonMain/kotlin/com/ariadne/queue/Outbox.kt#L36)); `FAILED` stays failed. Retry count and due time are in-memory, while the capture remains visible for manual handling. So an extraction failure can lose its automatic retry schedule after process death without losing the capture row.

**README:** “Retries survive a dead zone” at [README.md:48](../README.md#L48) needs a narrower description if it is meant to include process restarts.

## Agent 6 — repository hygiene

See [HYGIENE.md](HYGIENE.md) for the path-by-path inventory and inline `git grep` evidence. No files were deleted, moved, or committed during this audit.

## Test evidence and unverified work

- **Passed:** `:core:model:jvmTest :core:queue:jvmTest :core:extract:jvmTest :app:desktop:jvmTest` (`BUILD SUCCESSFUL`; 135 test cases, zero failures/errors in the generated XML reports). This includes deterministic ShareCode fuzz tests, parser fixtures/traps, and fake Tesseract subprocess tests for pipe-filling stderr, stdout/stderr floods, sleep/timeout, cancellation, and a next job after a hang.
- **Standalone gate unavailable:** `tools/test-domain.sh` and `tools/store-check.sh` could not be executed here because Bash/Git Bash could not start reliably under the sandbox and the documented `$HOME/.cache/tools/{kotlinc,jdk21,libs}` toolchain was absent. The standalone no-Gradle requirement is not proven for `DesktopOcrProcessTest`; it currently lives under `app/desktop/src/jvmTest` and only the Gradle test task runs it.
- **Not run:** 5,000-capture and 300-day stress, delete/drain race, extraction failure soak, concurrent-drain race, process-kill injection, offline/airplane-mode all-screen walkthrough, Android permission prompts, and a real exported-component IPC probe. These remain unverified, not passing.
- The hygiene report identifies no deletion that currently passes the strict reference rules: the only duplicate under `bin/` has a historical path reference, and screenshot/document/editor candidates remain used or ambiguous. No deletion was performed, so post-deletion gates (`flow-check`, `test-domain`, `store-check`, `entry-check`, `run-preview`, `verify-hero-shots`) were not applicable. If that inventory changes after review, run every listed gate after deletion.

## Three fixes to prioritize after approval

1. **Make photo persistence recoverable across crashes and file-delete failures.** This closes the proven invisible-photo window and prevents cascading away rows when bytes remain.
2. **Serialize the outbox transition and bind extraction work to graph lifetime.** This prevents invalid concurrent state changes and duplicate work after activity recreation.
3. **Bound and tighten receipt parsing.** A size limit and explicit numeric grammar avoid excessive work and stop malformed/negative OCR text from silently changing the amount.

The packaged Bluetooth flag and privacy-copy mismatch should be corrected alongside those changes, with verification against the merged APK rather than source manifest alone.
