# Native iPhone build and capture flow

The iPhone host is **implemented in source**, not a browser wrapper or placeholder.
It uses the same shared Compose screens and model as Android. Implementation is not
hardware verification; build/test results must be recorded separately.

## What's provisioned

- `app/iosHost/project.yml`: reproducible XcodeGen application + XCTest targets, iOS 17.2+,
  iPhone/iPad; DAT 1.1.0 pinned Swift Package dependencies (`MWDATCore`, `MWDATCamera`).
- `AppDelegate.swift`: runnable UIKit host and Meta callback URL forwarding.
- `IphoneMedia.swift`: AVFoundation preview/still capture, first-use camera permission,
  denied/settings/retry paths, rotation, background pause, PhotosUI multi-selection
  (1–12 images), bounded/orientation-correct JPEG conversion, cancellation and stale
  callback rejection. Library uses PHPicker, not broad Photo Library authorization.
- `IphonePhotoFiles.swift`: private Application Support photo storage, exclusion from
  iCloud backup, temporary-write/sync/publish, safe paths, deletion-intent markers and
  inventory for the shared restart-recovery logic. No saving into the user's Photos app.
- `IphoneGlasses.swift`: native Meta registration, Bluetooth via SDK, glasses-camera
  permission, state-driven connection, photo result delivery, timeouts/disconnect,
  callback scheme, and stopping active streams on background. SDK analytics opted out.
- `IosMediaBridge.kt`: real composition providers for camera, library, photo renderer,
  photo files and glasses. The shared date chooser, manual editor and photo-review screen
  are reused; all photos feed the same model/persistence/OCR paths. Native Vision OCR
  and SQLite remain in the iOS target.

The iPhone simulator has no physical camera or glasses. Library, manual entry and the
ledger must still work there. Voice remains the previously agreed Android-only feature;
manual Notes can be typed on iPhone. This does not add a browser/Safari camera binding.

## Build on a Mac

Install Xcode with iOS SDK, JDK 21 and XcodeGen (`brew install xcodegen`), select Xcode,
and accept its first-launch licence/components. Apple Silicon simulator is the current
Kotlin target; an Intel x86 simulator target is not configured.

```
bash tools/ios-build.sh simulator
bash tools/ios-build.sh device
```

The simulator build is under `build/ios-simulator/Build/Products/Debug-iphonesimulator/`.
The unsigned device build is under `build/ios-device/Build/Products/Debug-iphoneos/`.
Xcode's pre-build phase builds/embeds the Kotlin framework and Compose resources.
`app/iosHost/Ariadne.xcodeproj` is generated, ignored, and reproducible from project.yml.

CI's existing macOS job is configured to build the native Swift host for simulator and device,
compiles XCTest, and uploads the simulator products. It does **not** claim camera or
Meta verification merely because a framework compiles.

## CI launch and screenshot verification

The independent `ios` job in `.github/workflows/ci.yml` runs on `macos-latest`
(Apple Silicon is required by the current arm64 simulator target). It now:

1. Records checkout SHA, Xcode version and runner architecture.
2. Explicitly links `:app:ios:linkDebugFrameworkIosSimulatorArm64` and retains device compilation.
3. Builds the **actual** `app/iosHost/Ariadne.xcodeproj`, scheme `Ariadne`, including
   native test compilation. This is not a hypothetical `iosApp` project.
4. Runs `bash tools/ios-verify.sh`: selects a locally installed iOS 17.2+ runtime and
   iPhone type (prefers iPhone 16 within the latest runtime; otherwise an available
   iPhone). Creates a disposable simulator so screenshots cannot reuse old app data.
5. Boots by UDID with at most three attempts, 180 seconds per bootstatus wait. A failed
   boot command is tolerated only if bootstatus confirms readiness. Exhaustion is red.
6. Installs the built Ariadne.app, launches `com.ariadne.app`, waits six seconds, confirms
   the exact launched PID/executable is live (not zombie/stopped), captures
   `ios-first-launch.png` via simctl, then checks the same process again.
7. Keeps `result.json` (stage, source SHA, selected runtime/device, PID, image dimensions
   and SHA-256), simulator/app logs, new app-specific crash reports and build logs.
   Shuts down/deletes only the simulator this run created.
8. Uploads `ios-verification-<sha>` **even on failure**. Build failures may have only
   environment/build logs and no screenshot; no image is fabricated to fill the gap.

The unsigned device build is retained and runs even if the new launch smoke fails,
provided the simulator build succeeded. Existing Android/desktop jobs and the Pages
workflow do not depend on this iOS job. iOS remains submission upside, not a new
release dependency for the other platforms. No tests are bypassed to obtain a green run.

After a successful run, inspect the screenshot from the artifact before adding it to
README/docs, and retain its run URL + source SHA + simulator model/runtime alongside it.
A first install normally shows onboarding, **not Home**; the filename deliberately does
not claim a seeded Home route. A PNG and a surviving process are not an automated visual
correctness assertion. They do not prove picker interactions, permission denial flows,
VoiceOver, real sensors, Meta glasses, signing, or physical-device installation.

On a Mac after building, run the same harness locally:

```
bash tools/ios-verify.sh
```

On Linux, test only the orchestration (fake subprocess responses, not iOS):

```
python3 -m unittest discover -s tools -p ios_verify_test.py -v
```

These tests are also invoked by `tools/adversarial-check.sh`. They cover available
runtime selection, retries/already-booted/exhaustion, fresh simulator creation, missing
bundles/executables, launch failure/early crash, PNG validation and Linux refusal.
No new real simulator screenshots are claimed until a CI run actually supplies them.

## Run later in Simulator

```
xcrun simctl list devices available
xcrun simctl boot <iphone-simulator-udid>
open -a Simulator
xcrun simctl install booted build/ios-simulator/Build/Products/Debug-iphonesimulator/Ariadne.app
xcrun simctl launch booted com.ariadne.app
xcrun simctl addmedia booted /absolute/path/to/a/test-receipt.jpg
IOS_SIMULATOR_ID=<iphone-simulator-udid> bash tools/ios-build.sh test
```

The XCTest cases exercise private storage, traversal/symlink rejection, overwrite
refusal, deletion, backup exclusion and bounded JPEG conversion. They do not fake a
physical camera. Run them on Simulator; source-contract checks on Linux aren't XCTest.

## Physical iPhone / distribution

Generate the project, open it in Xcode, choose your Apple development team and signing
identity, then select your phone and Run. An unsigned `.app` cannot be installed on a
physical iPhone. TestFlight/App Store distribution additionally requires your Apple
Developer provisioning and archive workflow; this change does not claim a signed IPA.

For Meta, install Meta AI, pair supported glasses, and configure developer mode or a
valid Wearables Developer Center registration. Override `META_APP_ID`, `META_CLIENT_TOKEN`
and `DEVELOPMENT_TEAM` in local Xcode settings as appropriate. The committed 0/0 values
are development defaults, not production credentials/authorization. Keep private local
settings out of Git. The callback URL scheme is `ariadne://`. No secrets are needed in chat.

## Acceptance checks still requiring runtime evidence

1. Fresh install → open/create trip → centre capture → camera permission. Grant gives a
   preview and photo; deny keeps Library/manual usable; Settings grant works on return.
2. Capture portrait/landscape, then verify real photo review, Keep for later and editor.
3. Cancel Library; select one/multiple photos, rotated JPEG/HEIC and an unreadable file.
   Verify no empty record on cancel/error and no stranded picker after retry.
4. Choose yesterday → photo, import and manual entry all save into yesterday. Future and
   out-of-trip dates stay unavailable. Skip creates nothing until manual Save.
5. Kill/relaunch after saving/deleting; verify images and recovery. Close/background during
   camera startup/capture; late callbacks must not attach a photo to another session.
6. Connect Meta → permission callback returns to Ariadne → actual STREAMING state → photo
   arrives and saves on chosen date. Deny, cancel, missing Meta AI, disconnect, timeout,
   folded glasses and backgrounding must not create phantom photos or false success.
7. Verify real-device small-screen/landscape/iPad layout, safe areas, VoiceOver and large text.

## Source cross-checks

The Meta iOS CameraAccess sample and its package configuration were inspected for
DAT 1.1.0 (registration, handleUrl, DeviceSession, permission, Camera.stream and photoDataPublisher):
https://github.com/facebook/meta-wearables-dat-ios/tree/main/samples/CameraAccess

Analytics opt-out: https://github.com/facebook/meta-wearables-dat-ios#opting-out-of-data-collection

Local environment is Linux: `tools/ios-build.sh` fails explicitly here instead of
pretending to build an Apple app. macOS CI/build and device results are separate evidence.

### Recorded verification evidence

[PR #39 macOS run 46274254365](https://github.com/ArmyStay/ariadne/actions/runs/46274254365),
branch commit `b79d3ff` (tested merge SHA `266c9741e5fb89731f01e4efe68fb2f3ea53c463`):

- Kotlin/Native device compilation and simulator framework linking passed.
- The real Swift simulator host and XCTest target passed `build-for-testing`.
- The unsigned iPhone device app build passed. This is not a signed IPA.
- Simulator verification failed with 180-second/60-second command timeouts; no
  successful launch or screenshot has been verified. See the uploaded
  `ios-verification-266c9741e5fb89731f01e4efe68fb2f3ea53c463` diagnostic artifact.
- The simulator product is uploaded separately as `ariadne-iphone-simulator`.

The Linux no-Gradle suite passed **125 tests**, including the Python orchestration
suite and iPhone source checks. These are not simulator interaction tests. Native
XCTest cases were built but **not executed**. Camera, picker, Meta, manual layout
inspection, signed installation and physical-device behavior remain unverified.
No README screenshot is included until a real successful capture can be inspected.

**Subsequent successful runtime smoke:**
[run 46276592860](https://github.com/ArmyStay/ariadne/actions/runs/46276592860),
branch commit `76867f2`, tested merge SHA `78259dd91802b269d43d334e7b32804ab3fb4647`,
passed the entire iOS job: framework link, simulator app/test build, simulator
install/launch/process-liveness/PNG capture, and unsigned device build. The real
screenshot and logs are in artifact
[`ios-verification-78259dd91802b269d43d334e7b32804ab3fb4647`](https://github.com/ArmyStay/ariadne/actions/runs/46276592860/artifacts/15316981505).

The screenshot has **not been visually inspected**: this sandbox cannot reach the
artifact storage download host. Successful PNG capture is not layout approval or
picker/camera/glasses verification. XCTest remains built, not executed. The overall
workflow is red because the separate Android migration jobs failed; iOS itself is green.

### Liveness probe correction

Run [46283879214](https://github.com/ArmyStay/ariadne/actions/runs/46283879214)
reported an early exit solely because the launchctl service listing did not contain
both the PID and bundle label (iPhone Air, iOS 26.5, Xcode 26.6). App logs showed startup
and Metal compilation; no app crash report was captured. This did **not** establish
that the process had died.

Apple's [launchctl manual](https://github.com/apple-oss-distributions/launchd/blob/main/man/launchctl.1)
defines `list` as jobs loaded into launchd, with no ownership/guarantees for anonymous
jobs—not an exhaustive process table. The harness now checks `/bin/ps` for the exact
PID returned by simctl and the `Ariadne.app/Ariadne` executable, before **and after**
capture, while capturing stdout/stderr from `simctl launch`. Missing, reused, zombie or
stopped PIDs fail; a death during capture removes the image. Capturing launch stderr on
run [46434749507](https://github.com/ArmyStay/ariadne/actions/runs/46434749507) surfaced
Compose Multiplatform's `PlistSanityCheck` requiring `CADisableMinimumFrameDurationOnPhone`
in `app/iosHost/Info.plist` on ProMotion iPhones (`iPhone 17` / `iPhone Air`). Regression
tests cover simulator ranking, wedged migration replacement, PID liveness and the plist entry.
