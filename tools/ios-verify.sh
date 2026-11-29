#!/usr/bin/env bash
# Verify an already-built native iPhone simulator app. See tools/ios-build.sh to build.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"
exec python3 tools/ios_verify.py "$@"
