#!/usr/bin/env bash
# One version, printed in two places.
#
# version.properties is what the Android release build reads; Version.kt is what the
# More page prints on every target. They drifted once (a build said 1.1.0 and the page
# said nothing at all), so this fails when they disagree rather than when a tester
# quotes a number nobody can find.
set -uo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

props=$(grep -E '^versionName=' version.properties | cut -d= -f2- | tr -d '\r')
kt=$(grep -oE 'name: String = "[^"]+"' ui/app/src/commonMain/kotlin/com/ariadne/app/Version.kt | head -1 | sed -E 's/.*"([^"]+)"/\1/')
code_props=$(grep -E '^versionCode=' version.properties | cut -d= -f2- | tr -d '\r')
code_kt=$(grep -oE 'code: Int = [0-9]+' ui/app/src/commonMain/kotlin/com/ariadne/app/Version.kt | head -1 | grep -oE '[0-9]+')

fail=0
if [ -z "$kt" ] || [ -z "$props" ]; then
  echo "release-version-check: could not read a version from version.properties or Version.kt" >&2
  fail=1
fi
if [ "$props" != "$kt" ]; then
  echo "release-version-check: version.properties says $props, Version.kt says $kt" >&2
  fail=1
fi
if [ "$code_props" != "$code_kt" ]; then
  echo "release-version-check: version.properties says versionCode $code_props, Version.kt says $code_kt" >&2
  fail=1
fi
if [ "$fail" -ne 0 ]; then exit 1; fi
echo "release-version-check: $props ($code_props) in both places"
