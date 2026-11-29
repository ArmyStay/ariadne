#!/usr/bin/env bash
# Real native host build, not just the Kotlin framework. Run on macOS with Xcode.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"
[ "$(uname -s)" = Darwin ] || { echo 'ios-build: macOS with Xcode is required; no simulated success on Linux' >&2; exit 1; }
command -v xcodegen >/dev/null || { echo 'Install XcodeGen: brew install xcodegen' >&2; exit 1; }
xcodegen generate --spec app/iosHost/project.yml
case "${1:-simulator}" in
  simulator)
    xcodebuild -project app/iosHost/Ariadne.xcodeproj -scheme Ariadne -configuration Debug \
      -sdk iphonesimulator -destination 'generic/platform=iOS Simulator' \
      -derivedDataPath build/ios-simulator ARCHS=arm64 ONLY_ACTIVE_ARCH=NO CODE_SIGNING_ALLOWED=NO build-for-testing ;;
  device)
    xcodebuild -project app/iosHost/Ariadne.xcodeproj -scheme Ariadne -configuration Debug \
      -sdk iphoneos -destination 'generic/platform=iOS' -derivedDataPath build/ios-device \
      ARCHS=arm64 CODE_SIGNING_ALLOWED=NO build ;;
  test)
    : "${IOS_SIMULATOR_ID:?Set IOS_SIMULATOR_ID to an Apple Silicon iPhone simulator UDID from xcrun simctl list devices}"
    xcodebuild -project app/iosHost/Ariadne.xcodeproj -scheme Ariadne -configuration Debug \
      -destination "platform=iOS Simulator,id=$IOS_SIMULATOR_ID" -derivedDataPath build/ios-simulator \
      ARCHS=arm64 CODE_SIGNING_ALLOWED=NO test ;;
  *) echo 'Usage: tools/ios-build.sh [simulator|device|test]' >&2; exit 2 ;;
esac
