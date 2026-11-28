# Repository hygiene inventory

Inventory basis: commit `fcbf831` (clean `main`, before this report was added). No
files were deleted, moved, or edited as cleanup. The grep results below were collected
against that baseline; the report itself names some paths and is not an application
reader. Commands use `git grep` with no path restriction, so tracked source sets,
resources, Gradle/settings, tools, docs, and README are searched together. Exit 1 means
no text match. Binary content is not searched by `git grep`.

## Candidates and disposition

| Path(s) | Classification and evidence | Proposed action |
| --- | --- | --- |
| `core/extract/bin/jvmMain/tessdata/eng.traineddata` | **Duplicate generated-style asset under a source tree.** It is byte-for-byte identical to `core/extract/src/jvmMain/resources/tessdata/eng.traineddata`: both are 4,113,088 bytes, SHA-256 `7d4322bd2a7749724879683fc3912cb542f19906c83bcc1a52132556427170b2`, and Git blob `bbef4675053b5b468cdb477053e28b1c698ba08e`. The source-resource copy is the one the desktop recognizer loads. Full-scope evidence: `$ git grep -n -F 'eng.traineddata' -- .` → `app/desktop/src/main/kotlin/com/ariadne/desktop/Tess4JTextRecognizer.kt:20,85,88`; `docs/RECOGNISER-TESTING.md:131`; `docs/TIMELINE.md:110`. `$ git grep -n -F 'core/extract/bin' -- .` → `docs/TIMELINE.md:110` (“had been committed under…”). The historical path hit means the strict rule treats the path as referenced. `src/jvmMain/resources` is explicitly protected. | **Keep for now.** After approval, first update the historical mention, then remove only the duplicate `bin/` copy in the separate hygiene commit. Do not remove the resource copy. |
| `docs/shots/archive-2026-11-26-pre-third-review/golden/*.png` (six files) | **Archived visual baselines in a location the active verifier does not read.** The verifier sets `GOLDEN="$ROOT/docs/shots/golden"` (`git grep -n -F 'GOLDEN="$ROOT/docs/shots/golden"' -- .` → `tools/verify-hero-shots.sh:12`), but `git ls-files docs/shots/golden` returns no files. The six baselines are under the archive: `git ls-files docs/shots/archive-2026-11-26-pre-third-review/golden` lists `02b-timeline.png`, `02c-stats.png`, `04-capture.png`, `05-nightfall.png`, `06-record.png`, `07-trip-card.png`. `$ git grep -n -E '02b-timeline|02c-stats|04-capture|05-nightfall|06-record|07-trip-card' -- .` finds the render names in `preview/src/main/kotlin/com/ariadne/preview/Shots.kt` and `tools/verify-hero-shots.sh`, but not the archive/golden paths. The archive README calls these pre-review renders and says they are retained as before-pictures; it does not claim they are current goldens. | **Keep; resolve the verifier/baseline location mismatch separately.** After approval, either restore canonical baselines under `docs/shots/golden/` or intentionally change the verifier to compare the archived set. Do not delete the existing six snapshots to make the gate pass. |
| `docs/shots/archive-2026-11-26-pre-third-review/*.png` | **Historical, unreferenced-by-filename screenshots.** Exact filename probes such as `$ git grep -n -F '02c-stats-filled.png' -- .` and `$ git grep -n -F '04-capture.png' -- .` return no matches. The containing archive is explicitly described in `docs/shots/archive-2026-11-26-pre-third-review/README.md`; full-scope folder probe `$ git grep -n -F 'archive-2026-11-26-pre-third-review' -- .` returns `RUN.md:98`, `TESTING.md:22`, and `docs/UI-AND-FLOW.md:28`. The archive README says the set contains renders of surfaces not otherwise captured and marks them as pre-review, not current evidence. Names like `02c-stats.png`, `02c-stats-filled.png`, and `02c-stats-budget.png` are distinct states, not duplicates proven by name. | **Keep in the documented archive.** Individual images lack text links, but the archive is intentional and the directory is referenced; filename absence alone is insufficient deletion proof. |
| `docs/shots/current/01-home-phone.png`, `docs/shots/current/02-record-phone.png` | **Stale, but actively embedded in README.** Full-scope greps: `$ git grep -n -F 'docs/shots/current/01-home-phone.png' -- .` → `README.md:132`, `docs/HUMAN-TASKS.md:74`; `$ git grep -n -F 'docs/shots/current/02-record-phone.png' -- .` → `README.md:133`, `docs/HUMAN-TASKS.md:74`. `HUMAN-TASKS.md` says both predate the navy dock and asks for new captures. | **Keep until replacement screenshots are captured.** Then update the README and human task entry together; do not remove the only published stills first. |
| `docs/shots/demo-stills.gif` | **Current README media, not a dead duplicate.** `$ git grep -n -F 'demo-stills.gif' -- .` → `README.md:16`, `docs/UI-AND-FLOW.md:27`. It is the looping README presentation while the two PNGs are separate stills. | **Keep.** |
| `README.md`, `RUN.md`, `RUN-WINDOWS.md`, `TESTING.md`, `PLAN.md`, `ESSAY.md`, and `docs/{DESIGN,HUMAN-TASKS,RECOGNISER-TESTING,SDK-SETUP,TIMELINE,UI-AND-FLOW}.md` | **Overlapping documentation, with distinct readers and several stale statements; no zero-reference duplicate is proven.** `$ git grep -n -F 'RUN.md' -- .` → `docs/TIMELINE.md:18`, `tools/store-check.sh:12,24`. `$ git grep -n -F 'RUN-WINDOWS.md' -- .` → `docs/SDK-SETUP.md:132`. `$ git grep -n -F 'PLAN.md' -- .` → `docs/TIMELINE.md:164`. `$ git grep -n -F 'ESSAY.md' -- .` → `docs/HUMAN-TASKS.md:146`. `$ git grep -n -F 'TESTING.md' -- .` → `docs/TIMELINE.md:18` (plus README's own testing content). `RUN-WINDOWS.md` still contains an old “4748ff2 or later” checkpoint and old generated-code recovery steps; `PLAN.md` is a dated judge/review plan, not an operational guide. The `RUN.md` and `RUN-WINDOWS.md` references mean neither qualifies as unreferenced. README is the user-facing project entry; TESTING is gate detail; SDK setup is target/toolchain setup; HUMAN-TASKS is device/manual validation; DESIGN and UI-AND-FLOW describe visual and interaction truth; ESSAY is author-voice content. | **Keep the distinct docs; update stale passages in place.** Do not collapse or move the historical `PLAN.md` while `TIMELINE.md` still cites it. A single index can clarify which document is canonical without deleting these roles. |
| `.vscode/settings.json` | **Editor configuration with no textual reader reference.** `$ git grep -n -F '.vscode/settings.json' -- .` returns no matches; `$ git grep -n -F 'java.configuration.updateBuildConfiguration' -- .` returns `.vscode/settings.json:2`. This is consumed by VS Code's directory convention rather than a code import. | **Keep with a short purpose comment if its intent needs to be clearer.** No proof supports deletion. |
| `.github/agents/*.agent.md`, `.github/hooks/impeccable.json`, `.github/skills/impeccable/**` | **Installed agent/skill tooling, not application output.** The hook manifest directly invokes `.github/skills/impeccable/scripts/impeccable hook`; `$ git grep -n -F 'command-metadata.json' -- .` returns `.github/skills/impeccable/scripts/impeccable:103`; `$ git grep -n -F 'engine-checksums.txt' -- .` returns both launchers and `reference/hooks.md`; `$ git grep -n -F 'live-browser-dom.js' -- .` returns `scripts/live-browser.js:305`; `$ git grep -n -F 'live-browser-session.js' -- .` returns `scripts/live-browser.js:96,9787`; `$ git grep -n -F 'live-browser-ignores.js' -- .` returns `scripts/live-browser.js:12483`. Agent/skill discovery is convention-based. Some bundled data (`scripts/data/font-index*.json`, `modern-screenshot.umd.js`) has no same-name textual reference (`git grep -n -F '<basename>' -- .` → no matches), so static text alone cannot establish whether the external Impeccable engine loads it. The root skill and hook paths are actively used by this project. | **Keep the tool bundle intact.** Do not prune its apparently standalone runtime/data files until the Impeccable loader contract proves they are not convention-loaded. These are not Ariadne build outputs. |
| `gradle/wrapper/gradle-wrapper.jar`, `tools/storecheck/gradle/wrapper/gradle-wrapper.jar` | **Vendored build launchers, not stray build output.** `$ git grep -n -F 'gradle/wrapper/gradle-wrapper.jar' -- .` returns `gradlew:213` and `tools/storecheck/gradlew:213`. `tools/storecheck` is the isolated SQLDelight code-generation wrapper used by the protected store gate. | **Keep.** |
| `core/extract/src/jvmMain/resources/tessdata/eng.traineddata` and every `src/*Main/resources` asset | **Runtime resources.** The desktop loader opens `/tessdata/eng.traineddata` from its classpath (`Tess4JTextRecognizer.kt:85`); user instructions explicitly protect all `src/*Main/resources`. | **Keep.** |

## Build-output and reference scan

On the baseline, `$ git ls-files | Select-String '(^|/)(build|out|bin)/'` returned only
`core/extract/bin/jvmMain/tessdata/eng.traineddata`. No generated `build/` or `out/`
trees are tracked. The `bin/` item is the duplicate row above; the same model under
`src/jvmMain/resources` is required runtime data. Do not infer that every tracked binary
is build output: app launcher images, design art/fonts, synthetic receipt fixtures, and
the two Gradle wrapper jars have runtime, test, or launch roles.

`docs/shots/` contains current README media, a documented historical archive, and the
archived goldens. The verifier's currently expected `docs/shots/golden/` directory is
absent, so run `tools/verify-hero-shots.sh` only after its baseline-location issue is
resolved; the gate is protected and must not be deleted or weakened.

## Protected paths

The following stay regardless of a grep result, as required by the audit request:

- `Route.Settings`, `Route.Trips`, `ExtractionService.unavailable()`, and `dateOrNull`.
- `tools/storecheck/baseline-v1.sql`, `tools/psi-shim`, `preview/`, and every `tools/*.sh` gate.
- `core/design/Plate.kt`, `core/design/Glyphs.kt` entries, `core/design/Motion.kt`, and all `src/*Main/resources`.
- All `mwdat-*` dependencies, including `mockdevice`.

## Change boundary

The inventory has been reviewed and approved. It identifies no deletion that currently
passes the strict repository-wide reference rule: the duplicate `bin/` asset still has a
historical path reference, and the screenshot, documentation, and editor/tooling
candidates are used, intentionally archived, or ambiguous. No cleanup action or commit
was made. If a later inventory establishes a safe deletion, keep it in a deletions-only
hygiene commit with all named gates green, followed by a separate fixes commit. If a
path's use remains ambiguous, preserve it in `attic/` with an `attic/README.md` note
rather than deleting it.
