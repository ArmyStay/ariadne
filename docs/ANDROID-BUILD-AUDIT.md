# Android build-log audit

This tracks every distinct diagnostic in the reported Windows
`:app:android:installDebug --console=plain` run. Source fixes and build-script
migration are not a claim that an APK was built or installed locally: this sandbox
can run the registry-based Kotlin harness but cannot resolve the full Gradle/Android
toolchain. Real Gradle CI and the Windows rerun remain the acceptance checks.

## Fatal error

The merged source contained six Git conflict-marker lines inside
`AndroidWearableCapture.capture()`. They explain the syntax errors at original
lines 188–225 and the cascading unresolved `bytesFromCamera`, `catch`, and
`cancelled` diagnostics. This was a repository defect, not a Windows or daemon issue.

The resolution keeps the typed DAT `stream.capturePhoto().fold(...)`, bitmap/HEIC
conversion, null on failure, and cancellation propagation. Explicit debug mock mode
returns a clearly labelled synthetic image; failure of a real capture never falls
back to a mock receipt. Mock connection text now says “Mock connected — debug only”.
Neither the mock nor compilation proves glasses hardware works.

## Warning-by-warning disposition

| Diagnostic from the log | Change or required evidence |
| --- | --- |
| `android.builtInKotlin=false` deprecated | Removed the opt-out and the app/root Kotlin Android plugin declarations. The app uses AGP 9 built-in Kotlin. |
| `android.newDsl=false` deprecated | Removed the legacy DSL opt-out. No warning-suppression property was added. |
| Obsolete `applicationVariants`, `testVariants`, `unitTestVariants`, `libraryVariants` | Removed the old Kotlin Android plugin and legacy KMP/Android-library combinations that used those integration paths. There are no direct calls to these APIs in project build scripts. If a plugin still emits this after migration, use the diagnostic command below to identify its caller rather than suppressing it. |
| Deprecated `org.jetbrains.kotlin.android` usage | Removed the alias from the version catalog, root and application build scripts. Kept the Compose compiler plugin. |
| KMP + `com.android.library` incompatibility in design, extract, fx, queue, search, store, time | All seven now use `com.android.kotlin.multiplatform.library` and `kotlin { android { ... } }`. Namespace, SDK levels, dependencies, other platforms and JVM 17 are preserved. No module/source-directory moves. The single-variant library also avoids selecting a legacy debug/release variant for each shared dependency. |
| Missing Android host tests in model and ui/app | Enabled `withHostTest {}` in both and in all seven migrated libraries, so migration does not drop their existing common tests. CI now runs `testAndroidHostTest` alongside `jvmTest`; it retains XML/HTML reports. These are host tests, not device tests; the API 29/35 instrumented database tests remain separate. |
| Compose resources during migration (not an original warning) | Explicitly enabled Android resources in core/design, which owns the shared fonts/drawables. Without this the plugin migration could compile but fail to package the UI assets. |
| `Open.kt:51,270`: redundant conversions | Removed `.toLong()` from the already-Long schema version in both places. No migration policy changes. |
| `Motion.kt:59`: unnecessary safe call | Read the non-null motion preference directly. |
| `Motion.kt:120`: redundant conversion | Removed `.toInt()` from the already-Int page duration; kept the needed conversion of the Long stagger calculation. |
| `AppGraph.kt:62`: unnecessary `lateinit` | Made extraction an immutable `val`, assigned in the existing initializer. |
| `CaptureOverlay.kt:96`: condition always true | Removed the duplicate null test; `glassesReady` already comes from `glasses?.connected == true`. |
| `JoinPage.kt:93`: Elvis always takes left side | Used the smart-cast non-null error inside its existing null-checked branch. |
| `ReferenceExpenseIllustration.kt:108`: deprecated path method | Switched to `quadraticTo` with the identical coordinates. |
| `SecondaryPages.kt:407`: unnecessary trip safe call | Used the trip already guarded by the early return; removed the unreachable INR fallback there. Earlier nullable-trip handling remains. |
| `TabPages.kt:1371`: unnecessary trip safe call | Used the trip already proven non-null by the closed-trip condition. |
| `BLUETOOTH_SCAN` merge override has no competing declaration | Removed only `tools:replace` and the now-unused tools namespace. Kept `neverForLocation`. Source privacy checks pass; CI still checks the **packaged APK**, so a future conflicting dependency cannot silently weaken the policy. |
| Native `.so` libraries could not be stripped | **Not diagnosed by this log alone.** AGP explicitly says it packaged them unchanged. See the investigation below; no `.so` was removed and no blanket `keepDebugSymbols` rule was added. |
| Gradle deprecated-features / Gradle 10 summary | The log does not enumerate all callers. Addressed the named legacy plugins/options; CI now captures `--warning-mode all`. This is not a Gradle 10 compatibility claim and the wrapper version has not been bumped. |
| Busy/incompatible/stopped Gradle daemons | Informational: Gradle started another daemon and continued. Align IDE/terminal Java homes if needed; `--status` diagnoses reuse. Do not kill a busy build or delete caches as a source-code fix. |
| `UP-TO-DATE`, `FROM-CACHE`, `NO-SOURCE`, `SKIPPED` | Task outcomes, not missing-dependency errors. For example, no Java files means a Java compile task can be `NO-SOURCE`; a plugin configuration-error check can be skipped when it has nothing to report. Test reports and compilation—not these labels—establish coverage. |
| Incubating problems report | Keep and inspect the generated report under the root build directory. It is a diagnostic artifact, not the cause of the failure. |

## Windows acceptance run

From the updated checkout, run these **separately**, continuing only if the preceding
build succeeds. No `clean`, cache deletion, keystore replacement or app uninstall is
needed. Installing over the existing debug build should preserve its data when the
signing key matches; do not uninstall to work around a signing error without backup.

```powershell
.\gradlew.bat --version
.\gradlew.bat --status
.\gradlew.bat jvmTest testAndroidHostTest --console=plain --warning-mode all --stacktrace
.\gradlew.bat :app:android:assembleDebug --console=plain --warning-mode all --stacktrace
.\gradlew.bat :app:android:installDebug --console=plain --warning-mode all --stacktrace
```

The last command needs a connected, authorized phone or running emulator. Compilation
success does not establish installation or app launch. For the migrated design module,
launch the app and check the first-run screen, fonts and trip artwork as well.
CI uses Java 21; Android compile SDK is 37, target SDK 36, minimum API 29.

If a legacy-variant warning survives, identify the plugin caller with the exact
property recommended by AGP:

```powershell
.\gradlew.bat :app:android:assembleDebug -Pandroid.debug.obsoleteApi=true --warning-mode all --console=plain --stacktrace
```

Do **not** copy the suggested `android.sync.suppressAgpWarnings` settings: they hide
messages rather than migrate the affected configuration. Do not publish a build scan
by default; it sends build diagnostics to an external service.

## Native stripping: evidence still needed

The listed libraries come from the packaged native dependency stack (including
Vosk/JNA, ML Kit, AndroidX and Meta). The plain log does **not** establish whether the
NDK strip executable is unavailable, a specific binary is unsupported by that tool,
or some other tool invocation failed. Already-stripped binaries should not be assumed
to be the cause without inspecting the detailed output.

Re-run just the stripping task with the recommended detail, preserving the log in an
ignored build directory. The PowerShell exit code is checked explicitly after Tee:

```powershell
New-Item -ItemType Directory -Force build\android-audit | Out-Null
.\gradlew.bat :app:android:stripDebugDebugSymbols --rerun-tasks --info --warning-mode all --console=plain 2>&1 | Tee-Object build\android-audit\native-strip.log
if ($LASTEXITCODE -ne 0) { throw "Native stripping diagnostic task failed: $LASTEXITCODE" }
```

Use that log's selected NDK version/path and tool error. If the NDK is missing, install
**that exact version** in Android Studio's SDK Manager (SDK Tools → NDK Side by side,
Show Package Details); do not guess a version or add an arbitrary pin. If the tool
rejects a vendor binary, identify its ABI/dependency and pursue a compatible vendor
artifact/toolchain. A deliberate per-library symbol-retention exception would need
its own evidence, not a wildcard workaround.

The current message is non-fatal and can increase APK size if debug symbols remain.
It neither proves native code is broken nor proves it runs. Device smoke tests still
need to exercise OCR, offline voice and the real glasses path. Do not remove native
libraries, change ABI filters, or enable untested shrinking to make the message vanish.

## Regression checks and evidence limits

- Before the fix, the existing adversarial merge-marker test failed on the reported file:
  **131 passed, 1 failed**. After resolution, **132 passed, 0 failed**.
- `python3 tools/source_check.py` checks tracked text before the expensive toolchain
  bootstrap and before the web build can deploy. Its tests cover ordinary/diff3/custom
  markers and Windows line endings.
- `bash tools/kotlin-syntax-check.sh` uses the actual bootstrap Kotlin parser on tracked
  `.kt` and `.kts` files, without Android dependencies. It checks syntax only, **not**
  symbol resolution, Gradle DSL compatibility, native linking or packaging.
- `python3 tools/android_build_config_test.py` guards the plugin migration, host-test
  opt-ins, resource packaging opt-in and lack of suppression flags. Static assertions
  are not a substitute for resolving the Gradle plugins.
- The four-target workflow still builds Android debug/release, desktop, Wasm and the
  native iOS host. Android APK privacy and database-upgrade gates remain enabled.
- Shared-build logs now retain all Gradle warnings and test reports even on failure.
  An absent result is not a pass. Native stripping on the user's Windows SDK remains
  unresolved until the detailed diagnostic is available.

## Migration references

- [JetBrains AGP 9 migration overview](https://github.com/JetBrains/kotlin-multiplatform-dev-docs/blob/master/topics/development/multiplatform-project-agp-9-migration.md)
- [JetBrains migration guide: built-in Kotlin and library plugins](https://github.com/Kotlin/kotlin-agent-skills/blob/main/skills/kotlin-tooling-agp9-migration/SKILL.md)
- [Library resources, host tests and JVM options](https://github.com/Kotlin/kotlin-agent-skills/blob/main/skills/kotlin-tooling-agp9-migration/references/MIGRATION-LIBRARY.md)
