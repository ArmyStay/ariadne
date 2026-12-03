# Gradle: the build, and what each line is protecting

This file exists because the build is the part of the repository nobody reads until it
is slow or broken, and because several decisions in it look arbitrary until you know
what they cost. Every claim here is about a file in this repository; nothing is a
general opinion about Gradle.

**What was measured.** There is no Gradle, no Android SDK and no device in the sandbox
this was written in, so nothing below is a benchmark: the evidence is `git grep` over the
dependency catalogue and the source tree (which is how the unused declarations were
found — "declared and never imported" is a fact, not an estimate) and the configuration
itself. Where a change is expected to help without a number to prove it, the text says
so rather than inventing a percentage. The one command that turns any of this into
measurement is in §6, and it needs the machine that has the SDK.

## 1. What is declared, and where

| File | Holds | Why there |
| --- | --- | --- |
| `gradle/libs.versions.toml` | every version, every alias | one place a bump can happen; Dependabot reads it |
| `build.gradle.kts` | the compiler agreement for all modules | one `jvmTarget`, one expect/actual opt-in |
| `settings.gradle.kts` | the module set, and the iOS-on-macOS rule | a Linux leg must not fail on a module it cannot build |
| `gradle.properties` | daemon memory, caching, parallel | the same flags locally and in CI |
| `<module>/build.gradle.kts` | that module's targets and its one-line dependency lists | short enough to review |

## 2. Outdated and unversioned libraries

Everything is pinned in the catalogue except three declarations that bypassed it, and
those are the ones that go stale silently:

| Declaration | Where | Problem | Now |
| --- | --- | --- | --- |
| `com.alphacephei:vosk-android:0.3.75@aar` | `app/android` | hardcoded version, `@aar` ignores transitive metadata by hand | moved into the catalogue as `vosk-android`, same version |
| `net.java.dev.jna:jna:5.18.1@aar` | `app/android` | hardcoded; JNA is pulled by Vosk and pinning it here risks a mismatch | catalogue alias `jna`, with a comment that it exists only for Vosk |
| `net.sourceforge.tess4j:tess4j:5.12.0` | `app/desktop` | hardcoded; it is also the desktop module's only OCR fallback | catalogue alias `tess4j` |

Version numbers that are current but worth naming, because they are new enough that a
reader should not "helpfully" downgrade them: Kotlin 2.4.21, Compose Multiplatform
1.12.2, AGP 9.5.3 (built-in Kotlin; there is no `kotlin-android` plugin in this build
and adding one breaks it), SQLDelight 2.4.1, Gradle 9.9.2.

`android-compileSdk = 37` with `targetSdk = 36` is deliberate and should stay: the
compile SDK is what the APIs are checked against, the target SDK is what the platform's
behaviour changes are opted into, and moving the second is a product decision.

## 3. Redundant and unused dependencies

Several catalogue aliases had no module consumers and have been removed. The table also
records direct test dependencies retained where test sources import them.

| Declared | Used by | Action |
| --- | --- | --- |
| `okio` | nothing (`git grep 'import okio'` is empty) | removed from `:core:store` and the catalogue; SQLDelight's drivers bring the version they were built against |
| `sqldelight-coroutines` | nothing (no `asFlow` extension is used; the store exposes its own `changes` flow) | removed from `:core:store` and the catalogue |
| `ktor-client-*` (4 modules) | nothing | removed from the catalogue; every module reference was already gone |
| `coil-compose`, `coil-network-ktor` | nothing (images are decoded by `PhotoImageRenderer` per platform) | removed from the catalogue |
| `junit` | Android instrumentation tests import JUnit 4 directly | declared explicitly by `:app:android` for `androidTest` |
| `core` test-library alias | nothing; `androidx-test-core` is the used alias | removed from the catalogue |
| `kotlinx-serialization-json` | nothing | alias and unused version removed; the serialization **plugin** remains available at the root |
| `androidx-lifecycle-runtime-compose`, `androidx-lifecycle-viewmodel` | nothing | removed; `androidx-lifecycle-compose` is the one used by `app/android` for `LocalLifecycleOwner` |
| `compose.material3` in `:ui:app` | four files (`Nav.kt`, `NewTripPage.kt`, `AppDiagnostics.kt`, `AriadneTheme.kt`'s theme wrapper) | kept, and now declared by `:ui:app` itself |

**A dependency is declared by the module that imports it.** `:ui:app` compiled partly on
another module's classpath: `compose.material3` and `compose.components.resources` are
`implementation` in `:core:design`, which means they are *not* part of what
`:core:design` offers to consumers — they were simply present because both modules
resolved together in one build. `:ui:app` now declares `compose.material3` itself. This
is the difference between "it compiles today" and "it is allowed to compile", and it is
the kind of thing that only breaks when somebody splits the build, which is exactly when
nobody wants to be debugging it.

## 4. Better alternatives — and one that is not taken

| Current | Alternative | Verdict |
| --- | --- | --- |
| Napier (`io.github.aakira:napier`) | `kotlin-logging`, or a 20-line `expect fun log` | **Keep.** It is 2.7.1, multiplatform, and the wrapper in `AppLogger.kt` is thin. Replacing it is churn with no user-visible effect. |
| ML Kit text recognition, 5 bundled models | on-device MediaPipe/ML Kit "unbundled" via Play Services | **Keep.** The bundled models are the reason recognition works in a shop with no signal, and the ~120 MB APK is a documented, deliberate cost. |
| `net.sourceforge.tess4j` on desktop | drop the fallback; desktop OCR is a convenience | **Keep, but scoped.** It is a JVM-only dependency of one module and must never leak into `:core:extract`. |
| JUnit 4 for instrumented Android tests | JUnit 5 on Android | **Not worth it.** AndroidX's runner, rules and `androidx.test.ext:junit` are all JUnit 4; a JUnit 5 migration on Android means a custom runner and a vintage engine, to test code that already has kotlin.test coverage on the JVM. |
| `kotlin("test")` in `app/desktop` | `libs.kotlin.test` | **Changed** — one alias, so the version cannot drift from the compiler. |

## 5. Build performance

What is on, and why:

| Setting | Value | Reason |
| --- | --- | --- |
| `org.gradle.parallel` | `true` | 12 modules, 4 targets: the graph is wide |
| `org.gradle.caching` | `true` | local build cache; CI can be pointed at a remote one with one flag |
| `org.gradle.jvmargs` | `-Xmx3g -XX:MaxMetaspaceSize=1g` | Compose + K2 needs the heap; 3 GB is the smallest that has not OOM'd with all four targets configured |
| `org.gradle.configuration-cache` | `false` | turned on, broke every Gradle job, turned back off |
| `android.nonTransitiveRClass` | `true` | smaller `R` classes, faster incremental Android compiles |
| `kotlin.native.ignoreDisabledTargets` | `true` | a Linux host must not fail on `iosArm64` |

**Configuration cache: off, because it was tried and it broke the build.** It was turned
on in `74c5f19` on the argument that nothing here reads the environment during
*execution*, which is the only thing the cache forbids. That argument was correct and
irrelevant: the cache also refuses values it cannot serialise, and the Compose Gradle
plugin's hot-reload runtime builds its runtime configuration lazily during configuration
(`ComposeHotReloadRuntime.getComposeHotReloadRuntimeConfiguration`). Gradle recorded that
as a problem, and the parallel configuration cache turned the problem into a failure.

The failure mode is worth remembering, because it is not the one people expect: `shared
tests`, the APK build and the release build all failed *while configuring*, in seconds,
before any test or compilation ran — and the log line that explains it is a stack trace
into Gradle internals, not a Kotlin error. `main` was red from that merge onward.

Turning it back on is a real option and needs real evidence: a Compose version whose
plugin is configuration-cache safe (or a build without the hot-reload runtime), and a
full four-target run with `--configuration-cache-problems=fail`. Until then the setting
stays `false`, and the release workflow keeps passing `--no-configuration-cache`
explicitly (`.github/workflows/release.yml`) so signing cannot come from a stale cached
configuration — the one caveat that was real when the cache was on, and still true of any
future attempt.

**Kotlin compiler daemon, not a new JVM per module.**
`kotlin.compiler.execution.strategy=daemon` is the default; it is stated here because CI
logs are the only place anyone notices it being overridden. `kotlin.incremental=true`
is likewise default and stated for the same reason.

**Native test binaries.** Not changed, and the reason is worth writing down so nobody
"optimises" it by hand: Gradle links test binaries per module, and each iOS link pulls
the Compose runtime, so the iOS leg is dominated by linking rather than by tests. A
`KotlinNativeLink` block that adds `-Xbinary=bundle=…` looks like it collapses those links
and does not — it only bundles service files into a binary that is still linked once per
binary. The honest lever is running the iOS leg once per PR rather than per push.

**What was deliberately not done:**

- **No `buildSrc` or convention plugins.** They earn their place at 30+ modules. At 12,
  the root `subprojects { }` block is readable in one screen, and a convention plugin
  would move the same dozen lines into a compiled module that has to be rebuilt.
- **No `dependencyUpdates`-style plugin.** Dependabot already opens weekly PRs against
  the catalogue; a second mechanism would report the same bumps twice.
- **No `com.android.build.api` variant filtering.** The Android app has one variant that
  ships; adding a flavour now would double the assembly time to save nothing.

## 6. How to see what the build is doing

```bash
./gradlew help --scan                    # a build scan, if the Gradle account allows it
./gradlew :core:model:compileKotlinJvm --rerun-tasks --profile
                                         # writes build/reports/profile/ — where the time goes
./gradlew --configuration-cache-problems=fail <task>
                                         # refuse to silently drop the cache
```

`tools/store-check.sh`, `tools/test-domain.sh`, `tools/flow-check.sh` and
`tools/entry-check.sh` are deliberately **not** Gradle: they run without an Android SDK
and without a 3 GB daemon, which is why they are what runs on a machine that is not CI.
