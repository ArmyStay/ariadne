# Capture flow: wiring and verification

## Intended flow

Open a started, open trip → centre dock → the existing capture surface. Android asks
for CAMERA access on the first entry (not on app startup). Granting access starts the
preview; denial keeps the other paths usable. Later retries are explicit, with an app
permission-settings link for permanent denial. Returning from settings rechecks access.

- **Shutter / tap frame:** uses connected, streaming glasses, otherwise the ready phone
  camera. Camera readiness, permission and errors are observable UI state. Missing or
  failed images are errors, not placeholder expenses. Late phone callbacks after closing
  the preview are ignored; the disposed preview cannot bind CameraX later.
- **Library:** Android system photo picker (no broad storage/media permission). One
  selected image opens the existing review sheet; multiple images enter the waiting
  stack. Cancel changes nothing; unreadable selections report an error. Picker requests
  are released on cancellation/timeout rather than permanently blocking later imports.
- **Skip photo · enter manually:** opens the existing manual editor, carrying the selected
  date. Existing draft details are retained. No photo, OCR task or expense is created by
  skipping; the normal manual Save validation and persistence apply.
- **Filing date:** the trip's elapsed dates only, newest first. The selected date is used
  by the phone, glasses, imports and manual entry. Closing/navigating away clears the
  capture date so it cannot leak into a later, unrelated capture.
- **Meta icon:** Connect requests Bluetooth on Android 12+ and resumes after approval;
  Android 10/11 use the manifest's legacy Bluetooth permission. Registration happens in
  Meta AI, followed by the SDK's separate glasses CAMERA permission when needed. Only
  a STREAMING state is reported as connected. Rejection, timeout, pause, disconnect and
  failed photos have distinct non-success paths. Connection attempts can be cancelled;
  activity destruction cancels observers and stops the session.
- **Review:** the existing FramePage still offers Keep for later / Open the full editor.
  Direct capture-route entry delegates to the same capture surface as the dock.

## Automated evidence (this change)

`bash tools/adversarial-check.sh`: 121 tests passed. Added regression coverage for:

- real model open/close without creating a photo;
- selected date persisted through camera, single import and batch import;
- invalid/outside/future date choices ignored;
- skipping into manual entry and saving a confirmed photo-free expense on the selected date;
- preserving existing manual draft fields;
- unavailable capture and cancelled import leaving no record;
- source wiring for dock, direct capture, permission/settings/resume, Meta permission
  callback, manual action, date action, and no placeholder fallback.

These are model and source-contract tests, **not native UI or SDK execution**.
The browser suite also contains a real pointer test for dock → capture with no file
chooser, but it has not been run against this change in this workspace.

The native/Wasm compile command was attempted:

```
JAVA_HOME="$HOME/.cache/tools/jdk21" ./gradlew :app:android:compileDebugKotlin :app:wasm:compileKotlinWasmJs --console=plain
```

It stopped before compilation: Gradle distribution download failed with
`SSLHandshakeException: Remote host terminated the handshake`. No native compile,
installed APK, emulator, physical camera or glasses result is claimed here.

## Still required on a device / CI

1. Build Android and Wasm; run strict browser pointer/screenshot checks.
2. Clean Android install: enter capture, Allow, verify live preview, shutter, image
   review, selected-day record and relaunch persistence.
3. Deny / deny permanently: use Library and manual entry successfully; retry or grant
   in settings; return without restarting and confirm the shutter becomes ready.
4. Cancel picker; choose an unreadable image; select one and multiple real photos;
   verify the correct dates and no empty record on cancellation/failure.
5. Close/skip while CameraX starts or captures; rotate and resume; verify no leaked
   preview, late record or repeated permission prompt.
6. With supported Meta glasses + Meta AI and valid developer/release registration:
   deny/allow Bluetooth, deny/allow glasses-camera permission, connect, take a photo,
   verify its bytes/date, pause/fold/unpair/disconnect, cancel pairing and retry.
   Exercise timeout and missing Meta AI. The current 0/0 identity is a developer-mode
   configuration, **not evidence that a release is authorized**.
7. Check controls at small phone height, landscape and large text; verify TalkBack.

Browser and desktop have no live camera binding in this checkout. Native iPhone provisioning
was added subsequently; see `docs/IPHONE.md`. A browser smoke pass cannot prove either
platform’s camera or glasses hardware integration.

## SDK cross-check

Inspected Meta's CameraAccess sample and changelog for the project's DAT 1.1.0:

- https://github.com/facebook/meta-wearables-dat-android/blob/main/samples/CameraAccess/app/src/main/java/com/meta/wearable/dat/externalsampleapps/cameraaccess/MainActivity.kt
- https://github.com/facebook/meta-wearables-dat-android/blob/main/samples/CameraAccess/app/src/main/java/com/meta/wearable/dat/externalsampleapps/cameraaccess/camera/CameraViewModel.kt
- https://github.com/facebook/meta-wearables-dat-android/blob/main/CHANGELOG.md

Used the activity-result Wearables.RequestPermissionContract, Permission.CAMERA,
PermissionStatus.Granted, DeviceSession state, Camera.stream and StreamState.STREAMING.
This source cross-check is not a replacement for a build or hardware test.
