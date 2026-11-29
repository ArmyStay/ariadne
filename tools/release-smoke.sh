#!/usr/bin/env bash
# CI-only disposable identity. NEVER publish this APK or use this key for user updates.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"
TEMP="$(mktemp -d)"
trap 'rm -rf "$TEMP"' EXIT
umask 077
export ARIADNE_KEYSTORE_PATH="$TEMP/ci-only.jks"
export ARIADNE_STORE_PASSWORD="$(openssl rand -hex 24)"
export ARIADNE_KEY_PASSWORD="$ARIADNE_STORE_PASSWORD"
export ARIADNE_KEY_ALIAS=ci-only
keytool -genkeypair -noprompt -keystore "$ARIADNE_KEYSTORE_PATH" -alias "$ARIADNE_KEY_ALIAS" \
  -storepass:env ARIADNE_STORE_PASSWORD -keypass:env ARIADNE_KEY_PASSWORD \
  -keyalg RSA -keysize 4096 -validity 2 -dname 'CN=Ariadne CI ONLY - NOT FOR DISTRIBUTION' >/dev/null 2>&1
./gradlew :app:android:assembleRelease --console=plain --stacktrace
shopt -s nullglob
apks=(app/android/build/outputs/apk/release/*.apk)
[ "${#apks[@]}" -eq 1 ] || { echo 'Expected one release APK' >&2; exit 1; }
bash tools/verify-release-apk.sh "${apks[0]}"
# Keep a disposable-signed build out of artifact/release publishing paths.
rm -f "${apks[0]}"
