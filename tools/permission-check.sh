#!/usr/bin/env bash
# Verify the supplied artifact, never silently fall back from an APK to source XML.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
INPUT="${1:?usage: tools/permission-check.sh <merged-manifest.xml|app.apk>}"
TMP="$(mktemp)"
trap 'rm -f "$TMP"' EXIT
case "$INPUT" in
  *.apk)
    ANALYZER="${APKANALYZER:-${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}/cmdline-tools/latest/bin/apkanalyzer}"
    [ -x "$ANALYZER" ] || { echo 'APK verification requires apkanalyzer (set APKANALYZER)' >&2; exit 1; }
    "$ANALYZER" manifest print "$INPUT" > "$TMP"
    ;;
  *.xml) cp "$INPUT" "$TMP" ;;
  *) echo 'Supply an APK or an XML manifest' >&2; exit 1 ;;
esac
python3 "$ROOT/tools/adversarial/check_manifest.py" "$TMP"
echo "permission-check: passed for $INPUT (XML alone is not packaging proof)"
