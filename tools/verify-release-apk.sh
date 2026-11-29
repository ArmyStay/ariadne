#!/usr/bin/env bash
# Verify the artifact itself, not just build.gradle. Usage: script apk [expected-version]
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
APK="${1:?Supply the signed APK}"
VERSION="${2:-$(sed -n 's/^versionName=//p' "$ROOT/version.properties")}"
CODE="$(sed -n 's/^versionCode=//p' "$ROOT/version.properties")"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
ANALYZER="${APKANALYZER:-$SDK/cmdline-tools/latest/bin/apkanalyzer}"
SIGNER="${APKSIGNER:-$(find "$SDK/build-tools" -name apksigner -type f | sort -V | tail -1)}"
[ -x "$ANALYZER" ] && [ -x "$SIGNER" ] || { echo 'Android SDK apkanalyzer/apksigner required' >&2; exit 1; }
cert="$("$SIGNER" verify --verbose --print-certs "$APK")"
printf '%s\n' "$cert"
if grep -qi 'CN=Android Debug' <<< "$cert"; then echo 'Refusing Android debug certificate' >&2; exit 1; fi
[ "$("$ANALYZER" manifest debuggable "$APK")" = false ]
[ "$("$ANALYZER" manifest application-id "$APK")" = com.ariadne.app ]
[ "$("$ANALYZER" manifest version-name "$APK")" = "$VERSION" ]
[ "$("$ANALYZER" manifest version-code "$APK")" = "$CODE" ]
bash "$ROOT/tools/permission-check.sh" "$APK"
echo "Verified signed, non-debuggable APK: $VERSION ($CODE)"
