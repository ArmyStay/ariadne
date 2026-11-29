# Kotlin audit and fixes

Audit date: 2026-11-29

The review covered Kotlin source files under `app/`, `ui/`, `core/`, `tools/`, and `preview/`, including platform-specific code and tests, while excluding generated build output. Kotlin coding guidance was checked through the Kotlin documentation MCP and against the [official Kotlin coding conventions](https://kotlinlang.org/docs/coding-conventions.html), including its scope-function section. The convention recommends choosing a scope function by its intent and cautions against nesting or overusing them; it does not require replacing valid `let` or `apply` calls.

## Fixes made

- `app/android/src/main/kotlin/com/ariadne/android/WidgetCameraActivity.kt`: replaced deprecated `startActivityForResult` and `onActivityResult` with `ComponentActivity` and `ActivityResultContracts.StartActivityForResult`. Saved the in-flight camera state and output path across activity recreation.
- `app/android/src/main/kotlin/com/ariadne/android/AndroidFiles.kt` and `app/desktop/src/main/kotlin/com/ariadne/desktop/DesktopFiles.kt`: removed redundant explicit `Unit` expressions reported by Kotlin compilation.
- `core/model/src/commonMain/kotlin/com/ariadne/model/Money.kt`: reject decimal values whose fractional minor units overflow `Long`; format `Long.MIN_VALUE` without negating it.
- `core/fx/src/commonMain/kotlin/com/ariadne/fx/Fx.kt`: combine currency scale conversion and rate conversion into one rational calculation before HALF_UP rounding. Checked multiplication prevents wrapped results; if an intermediate product exceeds `ULong`, the conversion is left unapplied instead of adding a corrupted amount to totals. Some extreme conversions that mathematically fit can therefore be left unapplied. Fixed the same fractional overflow boundary in `rateFromDecimal`.
- `core/model/src/commonMain/kotlin/com/ariadne/model/LocalDay.kt`: constrain dates to the four-digit year format used by the type, validate epoch-day conversion bounds, and avoid `Int.MIN_VALUE` negation in `minusDays`.

The Android result API migration follows the [official `ComponentActivity` reference](https://developer.android.com/reference/androidx/activity/ComponentActivity), which directs callers from the deprecated methods to `registerForActivityResult` and `StartActivityForResult`.

## Findings reviewed

- No remaining deprecated Kotlin standard-library calls were found by source search.
- The earlier `quadraticBezierTo` warning is already addressed in the current source with `quadraticTo`.
- No broad scope-function rewrites were justified by the Kotlin conventions.

## Verification

- `:app:android:compileDebugKotlin` and `:app:desktop:compileKotlinJvm` both completed successfully. No Kotlin compiler warnings were emitted by those tasks. Gradle still reports its existing build-script deprecations related to the upcoming Gradle 10 compatibility change; those are separate from deprecated Kotlin API calls and were outside this source audit.
- No tests were added or run as part of this audit.
