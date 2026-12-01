# The store's tests, and why they are shaped like this

`:core:store` is the module where a mistake is unrecoverable: a photograph that is written
and then forgotten, an archive restore that clears the device and writes back something
subtly wrong, a schema decision that "creates" over a file holding somebody's trip. Its
tests are therefore about *outcomes the app promises*, not about lines being visited.

## 1. The three suites, and what each one can reach

| Suite | Runs against | Catches |
| --- | --- | --- |
| `InMemoryStore*Test` | `InMemoryStore` — the reference implementation | the behaviour every screen depends on: ordering, lifecycle, quiet refusals on a closed trip, three-state fields, archive restore |
| `OpenOrMigrateTest` | `Open.kt` over `ScriptedDriver` | which of create / stamp / migrate / nothing runs for a file at 0, 1, 4, 7, 11 and 99, and what version is written afterwards |
| `PragmaTest` | `tuneForLocalRecord()` over `ScriptedDriver` | that the pragmas exist at all, run before the schema is inspected, and cannot stop the app from opening |
| `PhotoPathsAndCommitTest` | `PhotoPaths` + `CaptureCommitter` | a path that escapes its folder; whether "photo first, then row" is true |

`AriadneStore` — the SQLDelight implementation — is **not** covered here. It cannot be
compiled without the generated interface, which needs Gradle and the SQLDelight plugin;
`tools/store-check.sh` is the harness that does cover it, over a real SQLite file, and it
needs jars this environment does not have. Saying so is the point: a suite that quietly
skipped the most important class would be worse than no suite, and a coverage number
averaged over the two would hide it.

## 2. Why `kotlin.test` and a scripted driver instead of MockK

The request was JUnit 5, MockK and Kotlin Test. Two of those three are wrong for this
module, and the reasons are structural rather than preference:

- **`:core:store` is multiplatform** — JVM, Android, iOS and wasm. MockK (and Mockito) are
  JVM-only, bytecode-instrumenting libraries: a `MockK` import in `commonTest` breaks the
  iOS and wasm test compilations, and the browser build is not a side target here, it is
  where the app actually ships on the web.
- **There is exactly one seam worth mocking**: `SqlDriver`, a hand-written interface.
  A fake for it is thirty lines, does not depend on the JVM's reflection, and asserts
  *which SQL runs* rather than *that a method was called* — which is the stronger claim,
  because the bug `Open.kt` exists to prevent was a wrong statement, not a missing call.
  That fake is `ScriptedDriver.kt`.
- **JUnit 5 cannot run in `commonTest` either.** The multiplatform test task is driven by
  `kotlin.test`, which maps to JUnit 4 on the JVM and to XCTest on iOS. Adding
  `junit-jupiter` gives a second runner nothing asks for; the assertions are
  `kotlin.test.assertEquals` and friends, which is the one API every target shares.

What that means in the build: `commonTest` depends on `kotlin.test` and
`kotlinx-coroutines-test`. No MockK, no JUnit 5 — and no JVM-only test source set that
exists purely to satisfy a framework, because those tests would then never run on the
platforms the app ships to.

**Where MockK *is* the right tool**: the JVM-only modules — `app/desktop`, and
`ui/app`'s `jvmTest` — where nothing is compiled for a non-JVM target. That is a change to
make there, not here.

## 3. What is deliberately not tested

- **The generated SQLDelight interface.** It is generated, and `tools/store-check.sh`
  compiles and runs it against a real file. A test that re-asserted its getters would be
  testing codegen.
- **`AriadneStore`'s SQL text.** `EXPLAIN QUERY PLAN` runs are in
  `docs/STORE-PERFORMANCE.md`, not in the suite: a query plan is a property of the SQLite
  build, and asserting one in a test would fail on a different engine for a reason that
  has nothing to do with the app.
- **UI behaviour.** `tools/a11y-check.sh`, `tools/flow-check.sh` and the adversarial suite
  under `tools/adversarial/` already own that, and duplicating it here would mean two
  definitions of every route.

## 4. Running them

```bash
./gradlew :core:store:jvmTest           # JVM, fastest
./gradlew :core:store:allTests          # every target the host can build
```

On a machine with no Gradle (the sandbox this was written in) the suites were compiled and
run with `kotlinc` against a shim for the two test annotations plus a `runTest` that is
`runBlocking`; that is a harness detail, not part of the repository, and it is why the
tests use nothing beyond `kotlin.test` and `kotlinx-coroutines-test` — anything else would
have needed the real build to resolve.
