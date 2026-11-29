#!/usr/bin/env bash
# android-emulator-runner executes each input line under sh, where pipefail is invalid.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"
./gradlew :app:android:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.ariadne.android.AndroidDatabaseMigrationTest \
  --console=plain --stacktrace 2>&1 | tee "${GITHUB_WORKSPACE:-$ROOT}/migration-test.log"
