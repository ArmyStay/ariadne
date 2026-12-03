# Automated testing

This guide covers automated checks. It does not claim that a real device, browser
render, camera, OCR result, screen reader, or release installation has been verified.
See [HUMAN-TASKS.md](HUMAN-TASKS.md) for the remaining human checks and
[BUILD.md](BUILD.md) for platform build commands.

## Fast repository gates

Run shell scripts from the repository root with Bash:

```bash
./tools/bootstrap-toolchain.sh
./tools/adversarial-check.sh
./tools/test-domain.sh
./tools/flow-check.sh
./tools/store-check.sh
./tools/entry-check.sh
./tools/claim-check.sh
./tools/a11y-check.sh
```

`bootstrap-toolchain.sh` prepares the standalone Kotlin harness. The adversarial gate
exercises production model, queue, extraction, file-lifecycle, and subprocess behavior;
it is not a native OCR-accuracy or platform-permission test. `store-check.sh` generates
the SQLDelight interface and drives the store against SQLite; it needs its documented
local JDK/Kotlin/SQLDelight toolchain. The other source-level gates do not replace a
Gradle build.

The documentation claim gate checks named routes, browser hooks, Android permissions,
relative links, and backticked paths. It is not a semantic review of every statement.
The accessibility gate checks source labels and press wiring; it does not prove that
TalkBack or VoiceOver reaches and announces controls correctly.

## Gradle and platform checks

The CI workflow is the authoritative current task matrix. Its primary shared build and
test job runs:

```bash
./gradlew jvmTest testAndroidHostTest
./gradlew :app:android:assembleDebug \
  :app:wasm:compileKotlinWasmJs \
  :app:wasm:wasmJsBrowserDistribution
```

The workflow also checks the Android packaged permissions, desktop compilation, web
distribution, iOS framework/native-host build and simulator launch, source/import/
localization checks, and the staged Pages artifact. Individual jobs and steps live in
`.github/workflows/ci.yml` and `.github/workflows/pages.yml`; their successful runs
should be linked when recording evidence.

For a locally staged web site:

```bash
./tools/demo-check.sh --stage path/to/staged-site
python3 tools/demo_site.py verify path/to/staged-site
python3 tools/demo_site_test.py
```

For the Android manifest packaged in an APK:

```bash
./tools/permission-check.sh path/to/application.apk
```

This requires Android's `apkanalyzer`; a missing analyzer is a failure, not a source-XML
fallback. See [BUILD.md](BUILD.md) for complete platform build and run commands.

## Store-test scope

The shared store tests cover the in-memory implementation, schema create/migrate
decisions, SQLite pragmas, photo-path validation, and photo/row commit ordering. The
generated SQLDelight implementation is exercised separately by `tools/store-check.sh`
against a real SQLite file. Tests focus on observable behavior and migration safety;
they do not guarantee a production backup/restore flow, which is not implemented.

## Evidence and limits

- Keep test output and CI run links with the commit they validate; do not copy old pass
  counts into a new result.
- Preview rendering is a useful visual aid, not a golden approval or a native-platform
  test.
- Source checks and simulated services do not establish OCR accuracy, camera/picker
  behavior, physical-device performance, offline network behavior, or release signing.
- The app's own limitations and open actions are consolidated in
  [HUMAN-TASKS.md](HUMAN-TASKS.md).
