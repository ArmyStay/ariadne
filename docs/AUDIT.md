# Adversarial audit — independent verification and implementation

Reviewed base: `fcbf831f43b95b07fe44299f97dc445bb2dc8748`. Work remains on
`arena/f6c10c9f-ariadne`. The supplied [original audit](https://github.com/ArmyStay/ariadne/blob/main/docs/AUDIT.md)
and [hygiene report](https://github.com/ArmyStay/ariadne/blob/main/docs/HYGIENE.md) were
retrieved from GitHub because they were not in the branch's base snapshot.

**Authority:** the user's request to rerun the review and implement the two reports
is approval for verified fixes. Findings below cite reproductions or concrete source
evidence; the baseline runtime failures are recorded separately.
No existing test was deleted, weakened or changed. No cleanup deletion was made.

**Scope honesty:** these are six review workstreams performed by one agent, not six
independent agents. Repository-wide path/reference scans and a focused whitebox review
covered capture, queue, parsing, file, database, privacy and lifecycle paths. This is
**not** a claim to have manually read every line of every UI/resource file, performed a
complete SDK audit, or rendered every screen offline. Those parts of the requested
exhaustive pass remain unverified. The original report's Gradle/APK observations are
attributed to that report, not presented as measurements from this sandbox.

## Reproduction before fixes

`tools/adversarial-check.sh` compiles real production Kotlin and unchanged existing
fixtures with `kotlin.test`, the registry-installed compiler, and bundled coroutines.
It has a hard 120-second process timeout and needs neither Gradle nor a device.

```text
FAIL ReceiptAdversarialTest.ambiguous_or_signed_amounts_are_not_invented:
  1.2.3. Expected value to be null, but was: <1230>.
FAIL ReceiptAdversarialTest.oversize_text_is_rejected_without_echoing_it:
  oversized OCR must fail closed
FAIL QueueAdversarialTest.two_callers_cannot_both_claim_the_same_capture:
  Expected <1>, actual <2>.
passed=41 failed=3
```

A subsequent test against the actual AppModel exposed another failure **before** its fix:

```text
FAIL ModelAdversarialTest.offline_capture_and_close_day_can_override_in_flight_ocr:
  Expected <ARCHIVED>, actual <EXTRACTING>.
passed=58 failed=1
```

## Agent 1 — whitebox: persistence, lifecycle, paths

### High — completed photo could have no row after process death — addressed

At the reviewed base, `AppModel.persistPhotograph` wrote bytes before `store.insert`,
and only an exception handler attempted cleanup. A killed process does not run that
handler. The old README named `CaptureCommitter`, which was not the live app path.
**Contradicted README:** yes, the absolute “A capture cannot be lost” claim.

**Fix/evidence:** [PhotoLifecycle.kt:20](../ui/app/src/commonMain/kotlin/com/ariadne/app/PhotoLifecycle.kt#L20) and
[PhotoLifecycle.kt:63](../ui/app/src/commonMain/kotlin/com/ariadne/app/PhotoLifecycle.kt#L63). Completed private trip/day/id files are
recovery records. Startup reconstructs missing rows for known trips; repeated recovery
is idempotent. An insert failure preserves the complete photo and reports that a restart
is needed, instead of deleting the only copy. Startup recovery is wired before extraction
at [AppModel.kt:217](../ui/app/src/commonMain/kotlin/com/ariadne/app/AppModel.kt#L217). Android and desktop fsync photo bytes and publish by
rename; rename failure no longer falls back to an unsafe direct write.

**Runtime evidence:** `PhotoLifecycleTest.failed_insert_keeps_complete_photo_for_restart_recovery`
and `hard_kill_at_file_boundaries_is_recoverable` actually kill child JVMs after a partial
write, after final publication/before row insert, and after deletion intent. The recovered
store in this file-boundary test is the real in-memory Store implementation; independent
SQLite transaction-kill tests below cover the SQL side. This is not an Android process-kill test.

**Limits:** incomplete `.part` files are discarded and no row is fabricated for them;
a frame not yet published/acknowledged can be lost. Files for unknown trips or conflicting
IDs are not silently deleted or attached to a different trip. Hardware loss, corrupt
media, malicious same-UID code, and power-loss/directory-fsync guarantees are not proven.
The README now states these narrower, testable guarantees.

### High — failed deletion could cascade away the last references — addressed

The baseline trip and single-entry deletion paths suppressed file failures, then removed
rows. File.delete() Boolean failures were ignored. **README contradiction:** deletion
and preservation guarantees were too broad; not evidence of network exfiltration.

**Fix/evidence:** [PhotoLifecycle.kt:51](../ui/app/src/commonMain/kotlin/com/ariadne/app/PhotoLifecycle.kt#L51),
[AppModel.kt:796](../ui/app/src/commonMain/kotlin/com/ariadne/app/AppModel.kt#L796), [AppModel.kt:1678](../ui/app/src/commonMain/kotlin/com/ariadne/app/AppModel.kt#L1678).
A durable `.delete` marker precedes byte removal; row removal precedes marker cleanup.
Java NIO deletion propagates permission/I/O failures rather than treating them as absence.
A partial trip deletion retains the trip and remaining rows for retry, rather than
blindly cascading. Store deletion now explicitly removes child rows inside its transaction,
without relying on a driver's foreign-key enforcement default; the SQLite probe also
checks capture/day/traveller cleanup with `foreign_keys=OFF`. Startup replays markers, so a deliberate deletion cannot be undone
by orphan recovery. File/row operations share a lock with extraction completion.

**Tests:** real directory-delete failure in `AndroidFileAlgorithmTest`; injected file
failure and retained intent/row/bytes in `PhotoLifecycleTest`; deletion during suspended
OCR in `ExtractionAdversarialTest`. AndroidFiles is compiled and exercised with a **host
Context stub**, not an Android device or Android permission enforcement.

### Medium — stale-state validation and extraction lifetime — addressed

The pre-fix racing test got two successful claims for one QUEUED row. Read, validation
and update now share the outbox mutex at [Outbox.kt:118](../core/queue/src/commonMain/kotlin/com/ariadne/queue/Outbox.kt#L118).
Human confirmation field writes and state transitions also share that lock via
`Outbox.editCapture`, so OCR cannot slip between writing the typed amount and confirming
it (`ocr_cannot_interleave_between_human_fields_and_confirmation`).
Completion rechecks EXTRACTING under that lock before writing OCR details at
[Outbox.kt:99](../core/queue/src/commonMain/kotlin/com/ariadne/queue/Outbox.kt#L99). A conflated wakeup channel and
one worker replace the racy volatile flag at [ExtractionService.kt:51](../core/extract/src/commonMain/kotlin/com/ariadne/extract/ExtractionService.kt#L51).
The service is a child of the graph scope and explicitly closed at
[AppGraph.kt:114](../ui/app/src/commonMain/kotlin/com/ariadne/app/AppGraph.kt#L114). Cancellation is propagated, not recorded as OCR failure;
disposed callbacks are skipped. Explicit rereads requeue editable rows through legal
transitions rather than bypassing the state claim.

**Tests:** two callers, two services sharing one outbox, 50 simultaneous drain requests,
parent cancellation/resume, deletion during OCR and manual reread. These do not prove
coordination between two independent OS processes or two independent databases/outboxes.
**README contradiction:** the old race undermined “Every state transition is legal or refused.”

### Low — blocking SQL on the CPU dispatcher — addressed at platform bindings

The portable store default remains Dispatchers.Default (Wasm has no IO dispatcher),
but Android, desktop and iOS constructors now explicitly supply Dispatchers.IO.
Native's IO extension is imported explicitly. Full platform compilation still needs CI.
**README contradiction:** no; resource contention rather than data-loss proof.

### Path and query checks

`PhotoPaths.requireSafeId` restricts trip/capture IDs to single ASCII path components.
Both disk targets additionally check canonical containment on writes, reads, deletion
and recovery. Recovery does not traverse directory symlinks. Traversal/NUL/absolute-ID
and symlink-escape probes pass. This is defense in depth: no traveller-code field was
found feeding a photo filename, and no parameter interpolation was found in capture or
traveller SQL. Picker input and user-selected export destinations are intentional paths
outside photo storage. The legacy PhotoStore contract is retained and marked as legacy,
not falsely described as the live recovery path.

## Agent 2 — adversarial input

### Medium — unbounded OCR work and invented amounts — addressed

Baseline executable evidence above confirms unbounded acceptance and `1.2.3 → 12.30`.
Signed values could lose their signs. **README contradiction:** treating these values
as a reading rather than a guess was not justified.

**Fix/evidence:** [ReceiptParser.kt:26](../core/extract/src/commonMain/kotlin/com/ariadne/extract/ReceiptParser.kt#L26) rejects more than 512 lines,
4,096 characters per line or 65,536 total characters **before joins/normalization**.
It rejects hidden NUL/bidi controls, never truncates a receipt into a misleading subtotal,
and returns a short failure without echoing oversized input. Currency detection is reused.
Numeric grouping has an explicit Western/Indian grammar and one decimal separator;
signed/parenthesized and malformed tokens stay blank for manual entry.

**Tests:** 1 MiB/no-newline input, 10,000 lines, empty strings, RTL/control characters,
emoji, NUL, zero/negative/18-digit numbers, malformed separators and long regex candidates.
Per-case time checks sit inside the hard process deadline. Small worst cases are permanent
text fixtures under `core/extract/src/commonTest/resources/fixtures/text/`; large cases
are generated deterministically, not committed as megabytes. All existing receipt fixtures
and semantic traps remain unchanged and pass. No catastrophic-backtracking exploit was
established; the old finding was an input/work bound, not proof of a regex hang.

ShareCodes retains its 8,192-character early bound and 200-entry limit. Existing seeded
UTF-16/checksum-repaired mutation/round-trip tests run unchanged in the standalone gate.
Checksums detect damage, not forged senders or authenticated amounts.

## Agent 3 — stress, races and retry persistence

### Medium — sleeping behind a failed row / lost retry schedule — addressed

The old serial retry sleeps blocked newer work, and attempts/deadlines lived only in
session maps despite existing SQL columns. **README contradiction:** “Retries survive
a dead zone” was not proof of restart-persistent scheduling.

Attempts/deadlines now round-trip on Capture, including SQL row mapping. State and retry
columns commit in one SQL transaction at [AriadneStore.kt:189](../core/store/src/commonMain/kotlin/com/ariadne/store/AriadneStore.kt#L189).
The worker waits only when no ready capture exists, and new captures interrupt that wait.
An exhausted row remains FAILED and editable, with no automatic retry deadline. Legacy
FAILED rows with no saved deadline stay human-only rather than being retried indefinitely
on upgrade. Manual
reread starts a fresh retry budget. SQL selects one ready row rather than materializing
all open captures for every choice ([Ariadne.sq:71](../core/store/src/commonMain/sqldelight/com/ariadne/store/db/Ariadne.sq#L71)); pending snapshots
update one row without re-querying and sorting the full store on every transition.

**Evidence:** `ExtractionAdversarialTest` writes **5,000 real photo files over 300 days**,
fails every attempt through the five-attempt limit, asserts 5,000 retained rows/files,
zero QUEUED/EXTRACTING leftovers, and no unknown files. Other tests show a later good row
completing while the earlier failure has a 60-second deadline, and a new Outbox retaining
due time/attempt count/exhaustion. Python's standard SQLite engine executes the actual
repository migrations/queries on 5,000 rows; hard-killed child transactions prove rollback
before commit and retained retry columns after commit. This checks SQL, **not** generated
SQLDelight Kotlin or Android SQLite driver behavior.

**Residual limit:** StateFlow's list snapshots still cost O(n), and ready selection needs
query-plan profiling on device. The soak is a bounded regression, not a claim of linear
scaling or a throughput SLA for 5,000 real OCR calls. No index/schema migration is being
smuggled into this fix without migration verification.

## Agent 4 — privacy and permissions

| Hypothesis | Independent verdict | Evidence / action |
|---|---|---|
| H1: README says no network permission | Refuted as phrased; inconsistent broader copy was real | App explicitly declares INTERNET; no app-owned rate API client remains. “Nothing leaves except rates” was corrected to include voice and exports. Dependency SDK behavior is still not fully audited. |
| H2: voice can upload audio | Confirmed as a provider-dependent possibility | [AndroidVoiceEntry.kt:47](../app/android/src/main/kotlin/com/ariadne/android/AndroidVoiceEntry.kt#L47) plus the existing pre-launch warning. Offline is a hint; no on-device-only promise is made. |
| H3: scan lacks neverForLocation | Source refutes it; original report says its built APK dropped the flag | [AndroidManifest.xml:11](../app/android/src/main/AndroidManifest.xml#L11). Added an explicit merger replacement and an APK inspection gate. **No APK was built/re-inspected here**, so packaging remains unverified. The missing-flag negative fixture fails the gate. |
| H4: Tesseract temp receipt output is world-readable | Refuted for active OCR | [DesktopOcr.kt:26](../app/desktop/src/main/kotlin/com/ariadne/desktop/DesktopOcr.kt#L26): text goes through stdout, not a scratch receipt file. Inactive Tess4J extracts public trained data, not receipt text. |

### Permission inventory

| Permission | Source/use | Avoidable? |
|---|---|---|
| CAMERA | App; CameraX shutter | Omit camera; picker/manual paths remain |
| BLUETOOTH_CONNECT | App/DAT connection | Omit optional glasses |
| BLUETOOTH_SCAN | App/DAT scanning; neverForLocation source assertion | Omit optional glasses; packaged flag must be checked |
| INTERNET | Declared by app; no app-owned rate API client remains; SDK behavior is not fully audited | Retain for platform/dependency networking and independently audit SDK dependencies |
| POST_NOTIFICATIONS | App; requested only for reminders | Use the in-app fallback |
| BLUETOOTH | Original report attributes merged permission to DAT | Dependency-driven; not independently inspected here |
| ACCESS_NETWORK_STATE | Original report attributes it to Media3/DataTransport | Dependency-driven; not itself an upload permission |
| App DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION | Original report: AndroidX signature-protected plumbing | Dependency-driven |

Source allowBackup remains false. ReminderReceiver remains unexported. MainActivity is a
launcher, with no app VIEW/URI deep-link filter. Source declares no fine/coarse location,
microphone or storage permissions. The original report's exported DAT registration service
and protected AndroidX receiver require a real merged-APK/IPC review, not speculative
removal of SDK components. `?seed=demo` is the Wasm in-memory demo, not an Android deep link.
Android photos are under filesDir; ZIP/PNG exports, clipboard and system input providers
are intentional boundaries. An entirely-local/no-network claim for all optional features
is therefore not supportable.

`tools/permission-check.sh <apk>` uses apkanalyzer and fails closed if tooling is absent;
it never substitutes source XML for the APK. CI checks the built debug artifact. Source
XML checks pass here; real packaging, speech-provider traffic and Bluetooth pairing do not
become “proven” from that result.

## Agent 5 — offline operation and loss proof

### Medium — closing a day during OCR left an EXTRACTING row — newly found and addressed

The actual model test reproduced a closed-day path with an unsettled capture. A human
amount/no-amount decision can now move EXTRACTING to NEEDS_CONFIRMATION at
[QueueState.kt:84](../core/queue/src/commonMain/kotlin/com/ariadne/queue/QueueState.kt#L84); a separate confirmation is still mandatory.
The existing `confirmation_cannot_be_skipped_from_the_outbox_while_extracting` test remains
unchanged and passes. Late OCR completion cannot mutate the now-settled row.

`ModelAdversarialTest` runs the real AppModel/Route code without Compose: startup, a real
file capture and Nightfall make **zero** calls to a rate source that throws if used.
Previous-trip captures do not enter the current stack. A deterministic cancellation at
one Nightfall archive boundary leaves the already-written rows intact; a fresh model
finishes the day without losing or duplicating captures. This is not a hard-killed
Android Nightfall process test; the separate file and SQLite subprocess tests prove their
respective lower-level crash boundaries only.

The real Clock and Reminders **interfaces** are extracted unchanged into the host build;
platform clock/reminder implementations and rendering are not stubbed into claims of
coverage. Every-screen rendering with airplane mode, native picker/provider behavior,
hardware OCR quality and full on-device process death remain unverified.

## Agent 6 — hygiene

See [HYGIENE.md](HYGIENE.md): the original inventory plus independent, full-tree grep
output for 57 candidate paths and byte-identical Git-blob groups. The extra `.tmp/`
screenshots and convention-loaded editor settings are covered. Protected routes, helper
APIs, preview/gates, resources and mwdat dependencies remain intact. No source files were
moved, no modules/packages were reorganized, and no existing tests/baselines were removed.

There is **no hygiene deletion commit**: the report recommends keeping the referenced or
ambiguous candidates, and the six required cleanup gates cannot go green in this sandbox.
The missing canonical visual goldens were not “fixed” by silently adopting stale archived
images or weakening the verifier. That needs a real render and human baseline review.

## Validation and limits

- `tools/bootstrap-toolchain.sh`: **74 model / 38 FX tests passed** before implementation;
  rerun after implementation with the same result. Uses npm/PyPI, not Gradle.
- `tools/adversarial-check.sh`: **74 tests passed** (about 41 seconds including compilation
  in this sandbox; not a performance SLA). Kotlin production parser, queue, extraction service,
  AppModel, photo lifecycle, both disk-file algorithms (Android Context host stub),
  existing ShareCode/receipt/state-machine/subprocess tests, real file-kill probes and
  actual SQLite queries. Test assertions are kotlin.test; CPython SQLite/apkanalyzer
  fixtures are invoked by the shell/Kotlin gate. **No native OCR accuracy claim.**
- Cleanup gates were **attempted**, not skipped or called green:

| Gate | Result here |
|---|---|
| flow-check | Blocked: compiler/runtime dependencies missing; FlowCheckKt not produced |
| test-domain | Blocked: standalone libs/JUnit/coroutines-test/datetime jars absent |
| store-check | Blocked: SQLDelight runtime/driver jars absent |
| entry-check | Blocked: SQLDelight runtime/driver jars absent |
| run-preview --shots | Blocked: preview dependencies/compiler prerequisites absent; ShotsKt not produced |
| verify-hero-shots | Render prerequisite fails; canonical docs/shots/golden is also absent |
| Gradle target suites | Wrapper download fails TLS handshake to services.gradle.org |

No gate was weakened to conceal those failures. The new no-Gradle adversarial gate is a
separate, reproducible proof, not a replacement claim for these platform/render gates.
The fixes are submitted as one fixes commit after approval, with no artificial empty
hygiene commit or unverified deletion.

### Remaining transaction and model-review limits

The shared Outbox mutex serializes human confirmation against OCR **within this graph**;
it does not turn field writes, rate pinning and state updates into one SQLite transaction.
A crash or storage exception between those writes can leave a partially applied edit.
`AppModel.undoLastEdit` still restores several column groups and the prior queue state
directly; undo/OCR interleavings and broader model cancellation handling have not been
exhaustively tested. These are open review areas, not covered by the photo-recovery or
SQLite single-transaction kill proofs. Generated SQLDelight interfaces and platform
compilation must be checked in an environment with the required dependencies.

## The three priorities, and their disposition

1. **Recover completed photos; preserve deletion intent until cleanup succeeds.** Highest
   impact because the previous protocol could leave invisible or undeletable private bytes.
   Implemented and exercised at file/row boundaries, with limits stated above.
2. **Serialize claims/completion and bind the worker to graph lifetime; persist due times.**
   Prevents duplicate/stale work and head-of-line retry delays. Implemented with race,
   cancellation, restart and 5,000-row failure tests.
3. **Bound OCR text and refuse malformed numeric guesses.** Protects responsiveness and
   financial correctness. Implemented without changing any existing expected fixture.

Packaged Bluetooth verification, full SQLDelight/platform builds, full offline rendering
and hardware/process-death validation remain required before calling the wider mission
“proven.” The audit is evidence, not a security certification.
