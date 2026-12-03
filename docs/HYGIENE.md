# Repository hygiene inventory

> **Later cleanup (2026-12-04):** At the user's direction, the Impeccable project
> integration and the dated pre-review screenshot archive were removed. The inventory
> below records the earlier `fcbf831` baseline; its keep recommendations and file
> references are historical, not the current file set. The user also selected
> `CHANGELOG.md`, `CONTRIBUTING.md`, and `PLAN.md` for removal after reviewing the
> Markdown inventory.

Inventory basis: commit `fcbf831` (clean `main`, before this report was added). No
files were deleted, moved, or edited as cleanup. The grep results below were collected
against that baseline; the report itself names some paths and is not an application
reader. Commands use `git grep` with no path restriction, so tracked source sets,
resources, Gradle/settings, tools, docs, and README are searched together. Exit 1 means
no text match. Binary content is not searched by `git grep`.

## Independent recheck on arena/f6c10c9f-ariadne

The original inventory below was retrieved from the supplied GitHub URL. The exact,
repository-wide grep output in the appendix was independently regenerated against
`fcbf831`; new reports therefore cannot create circular reference evidence. No file
was deleted or moved. In particular, historical references were not erased to make a
file appear unused. The six required cleanup gates were attempted: all are blocked by
missing local dependencies/rendering prerequisites (see AUDIT.md). There is no honest
“deletions only, gates green” hygiene commit to make here.

Extra inventory: `.tmp/` contains eleven tracked device screenshots, not application
build output. They have scratch/stale names but have not been proven disposable or
visually equivalent; retain pending visual review and runnable gates. `.editorconfig`
and `.vscode/settings.json` are convention-consumed editor settings. The documented
screenshot archive stays in place, not copied into a second attic. None of the protected
source/resources/gates/SDK dependencies has been removed.

## Candidates and disposition

| Path(s) | Classification and evidence | Proposed action |
| --- | --- | --- |
| `core/extract/bin/jvmMain/tessdata/eng.traineddata` | **Duplicate generated-style asset under a source tree.** It is byte-for-byte identical to `core/extract/src/jvmMain/resources/tessdata/eng.traineddata`: both are 4,113,088 bytes, SHA-256 `7d4322bd2a7749724879683fc3912cb542f19906c83bcc1a52132556427170b2`, and Git blob `bbef4675053b5b468cdb477053e28b1c698ba08e`. The source-resource copy is the one the desktop recognizer loads. Full-scope evidence: `$ git grep -n -F 'eng.traineddata' -- .` → `app/desktop/src/main/kotlin/com/ariadne/desktop/Tess4JTextRecognizer.kt:20,85,88`; `docs/RECOGNISER-TESTING.md:131`; `docs/TIMELINE.md:110`. `$ git grep -n -F 'core/extract/bin' -- .` → `docs/TIMELINE.md:110` (“had been committed under…”). The historical path hit means the strict rule treats the path as referenced. `src/jvmMain/resources` is explicitly protected. | **Keep.** The duplicate is proven, but the path is historically referenced and the required post-deletion gates cannot run here. Do not erase the reference to manufacture deletion proof. Never remove the resource copy. |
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
- `core/design/src/commonMain/kotlin/com/ariadne/design/Plate.kt`, `core/design/src/commonMain/kotlin/com/ariadne/design/Glyphs.kt` entries, `core/design/src/commonMain/kotlin/com/ariadne/design/Motion.kt`, and all `src/*Main/resources`.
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

## Follow-up audit

The earlier inventory was tied to `fcbf831`. A later byte-for-byte check confirmed that
`core/extract/bin/jvmMain/tessdata/eng.traineddata` duplicates the runtime resource at
`core/extract/src/jvmMain/resources/tessdata/eng.traineddata`; the duplicate was removed
with approval. The retained resource is present in `extract-jvm.jar` as
`tessdata/eng.traineddata`.

The repository scan found no tracked `.klib` files and no `.klib` files in the local
`.gradle`, `.kotlin`, or `build` directories. No Markdown files were deleted: the
existing audit did not establish any as safely unused. The focused
`:core:extract:jvmTest` and `:core:extract:jvmJar` tasks passed. The desktop test task
remains blocked by unrelated compilation errors in `ui/app`; no changes were made to
those files.

## Exact grep evidence, per candidate

The verbatim output below is HTML-escaped only for display (including embedded Markdown links),
so copied source links are not reinterpreted as links relative to this report.
All probes search **all tracked paths**, without a source-set or extension filter.
Filename and stem probes catch string-built screenshot names. A zero textual match
is not proof against convention-based loading; archive/folder references still count.

<details><summary>.editorconfig — keep pending the conditions above</summary>

<pre>$ git grep -n -F '.editorconfig' fcbf831 -- .
(no matches; exit 1)</pre>

</details>

<details><summary>.tmp/device-home-check.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F '.tmp/device-home-check.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F 'device-home-check.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F 'device-home-check' fcbf831 -- .
(no matches; exit 1)</pre>

</details>

<details><summary>.tmp/device-home-final.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F '.tmp/device-home-final.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F 'device-home-final.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F 'device-home-final' fcbf831 -- .
(no matches; exit 1)</pre>

</details>

<details><summary>.tmp/device-home-refined.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F '.tmp/device-home-refined.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F 'device-home-refined.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F 'device-home-refined' fcbf831 -- .
(no matches; exit 1)</pre>

</details>

<details><summary>.tmp/device-home.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F '.tmp/device-home.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F 'device-home.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F 'device-home' fcbf831 -- .
(no matches; exit 1)</pre>

</details>

<details><summary>.tmp/device-more-final.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F '.tmp/device-more-final.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F 'device-more-final.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F 'device-more-final' fcbf831 -- .
(no matches; exit 1)</pre>

</details>

<details><summary>.tmp/device-more.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F '.tmp/device-more.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F 'device-more.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F 'device-more' fcbf831 -- .
(no matches; exit 1)</pre>

</details>

<details><summary>.tmp/device-settings-check.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F '.tmp/device-settings-check.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F 'device-settings-check.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F 'device-settings-check' fcbf831 -- .
(no matches; exit 1)</pre>

</details>

<details><summary>.tmp/device-settings-final.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F '.tmp/device-settings-final.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F 'device-settings-final.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F 'device-settings-final' fcbf831 -- .
(no matches; exit 1)</pre>

</details>

<details><summary>.tmp/device-settings-refined.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F '.tmp/device-settings-refined.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F 'device-settings-refined.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F 'device-settings-refined' fcbf831 -- .
(no matches; exit 1)</pre>

</details>

<details><summary>.tmp/device-settings.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F '.tmp/device-settings.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F 'device-settings.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F 'device-settings' fcbf831 -- .
(no matches; exit 1)</pre>

</details>

<details><summary>.tmp/device-stats.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F '.tmp/device-stats.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F 'device-stats.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F 'device-stats' fcbf831 -- .
(no matches; exit 1)</pre>

</details>

<details><summary>.vscode/settings.json — keep pending the conditions above</summary>

<pre>$ git grep -n -F '.vscode/settings.json' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F 'settings.json' fcbf831 -- .
fcbf831:.github/skills/impeccable/reference/hooks.md:17:Supported harnesses: Claude Code (`.claude/settings.local.json` for a project-scope install; `$CLAUDE_CONFIG_DIR/settings.json` for a user-scope install, defaulting to `~/.claude/settings.json`; a project hook moved into shared `.claude/settings.json` is honored in place too), Codex (`.codex/hooks.json` in the project; `$CODEX_HOME/hooks.json`, default `~/.codex/hooks.json`, for a user-scope install), Cursor (`.cursor/hooks.json` in the project; `~/.cursor/hooks.json` for a user-scope install), Grok Build (`.grok/hooks/impeccable.json` in the project, which requires `/hooks-trust` or `--trust`; the personal `~/.grok/hooks/impeccable.json` for a user-scope install), GitHub Copilot (`.github/hooks/impeccable.json` in the project, a team-shared committed file that both the Copilot CLI and the cloud agent read), and Hermes Agent (the `impeccable-design-hook` plugin in `~/.hermes/plugins/`; the user enables it once with `hermes plugins enable impeccable-design-hook`; a project install's launcher runs only in a project Hermes trusts, via `hermes skills trust`). For the Copilot CLI, repo-level hooks fire once `.github/hooks/impeccable.json` is committed to the repository's default branch.
fcbf831:.github/skills/impeccable/reference/hooks.md:21:Gemini installs session and completion hooks in `.gemini/settings.json`, merged into the settings already there (comments are tolerated; a commented file is backed up to `settings.json.bak` before the rewrite, and a file that is not valid JSON is left alone). It does not install a per-edit detector hook. The `BeforeTool` hook only rewrites shell commands that run `build-phase`, and only on macOS and Linux; on Windows (where Gemini runs hooks through PowerShell) no session id reaches the shell, so a comp build is not tied to the session and the completion reminder stays silent.
fcbf831:.github/skills/impeccable/reference/hooks.md:23:When there is no project Claude skill, `hooks on` looks for `skills/impeccable/scripts/impeccable` inside `CLAUDE_CONFIG_DIR` (default `~/.claude`) and writes the hook into that account's `settings.json`, using the installed launcher's absolute path. Relative account directories resolve against the caller's working directory. An explicit account directory is exclusive: another account's default skill and settings are never substituted. Status and context read the same account settings. If no design harness can be wired, `hooks on` says so, reports skipped invalid settings or the missing skill lookup paths, and gives the next step.
fcbf831:.github/skills/impeccable/reference/hooks.md:43:| `reset` | Delete the project config, dedup cache, and Cursor pending queue, and remove the hook's entries from every provider manifest `on` installs, the committed Copilot file included (a team-shared `settings.json` that `on` never writes is never touched). |
fcbf831:.github/skills/impeccable/reference/hooks.md:115:- The hook is bundled with the Impeccable skill. Project installs use `.claude/settings.local.json`, `.codex/hooks.json`, `.cursor/hooks.json`, `.github/hooks/impeccable.json`, and `.gemini/settings.json`; a user-scope Claude install uses the active account's `$CLAUDE_CONFIG_DIR/settings.json` (default `~/.claude/settings.json`), and a user-scope Codex, Cursor or Grok install uses `~/.codex/hooks.json`, `~/.cursor/hooks.json` or `~/.grok/hooks/impeccable.json`. On Codex, the user must approve the hook via `/hooks` the first time. On Cursor, confirm hooks are enabled under Settings -&gt; Hooks. On GitHub Copilot, the CLI loads `.github/hooks/impeccable.json` once it is committed to the repository's default branch, and the cloud agent reads it from the repo directly.</pre>

</details>

<details><summary>ESSAY.md — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'ESSAY.md' fcbf831 -- .
fcbf831:README.md:247:[`ESSAY.md`]&#40;ESSAY.md); the history is [`docs/TIMELINE.md`]&#40;docs/TIMELINE.md).
fcbf831:docs/HUMAN-TASKS.md:204:`ESSAY.md` is a draft at 312 words in your voice and about your reasons. It should ship in
fcbf831:docs/TIMELINE.md:14:| [`../ESSAY.md`]&#40;../ESSAY.md) | the 300-word entry essay |
fcbf831:docs/TIMELINE.md:84:- **the essay** landed at `ESSAY.md`;</pre>

</details>

<details><summary>PLAN.md — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'PLAN.md' fcbf831 -- .
fcbf831:docs/TIMELINE.md:164:`#24`, after the merge of `#23`. The judge's read of the repository (`PLAN.md`) said the</pre>

</details>

<details><summary>README.md — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'README.md' fcbf831 -- .
fcbf831:PLAN.md:28:| **Does it run when I click?** | **2/10** | 10 | `armystay.github.io/ariadne` is a Jekyll render of `README.md`; Pages is still on `build_type: legacy`, source `main:/`. Nothing in that page is an app. |
fcbf831:PLAN.md:85:| 5 | `README.md:189` — "The `TripShare` route exists in the router" | **there is no `TripShare` route.** `Route` has 21 members and none is that. |
fcbf831:PLAN.md:89:| 9 | `README.md:113` — "Stills from a phone running the 27 November build" | `01-home-phone.png` shows the dock's shutter in **blue**; the code has been `paper.navy` since #21. The caption is true of a build, not of this code. |
fcbf831:docs/RECOGNISER-TESTING.md:55:If you want samples shown in docs/README, copy **redacted** images to `docs/` (or reference from there) and update `README.md`. Do not commit sensitive personal data.
fcbf831:docs/RECOGNISER-TESTING.md:174:4. Update `README.md` and `TESTING.md` with exact commands run, devices/emulators used, results, and any known script/OCR gaps.
fcbf831:docs/TIMELINE.md:13:| [`../README.md`]&#40;../README.md) | the front door: demo link, stills, targets, promises |</pre>

</details>

<details><summary>RUN-WINDOWS.md — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'RUN-WINDOWS.md' fcbf831 -- .
fcbf831:docs/SDK-SETUP.md:132:distribution — `RUN-WINDOWS.md` covers the classpath if Gradle cannot find them.</pre>

</details>

<details><summary>RUN.md — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'RUN.md' fcbf831 -- .
fcbf831:docs/TIMELINE.md:18:| [`RUN.md`]&#40;../RUN.md), [`TESTING.md`]&#40;../TESTING.md) | how to run it, and what has been verified |
fcbf831:tools/store-check.sh:12:# jars in $ARIADNE_TOOLS/sdl — see RUN.md, or just run it and read what's missing.
fcbf831:tools/store-check.sh:24:  [ -f "$SD/$j.jar" ] || fail "missing $SD/$j.jar (see RUN.md, 'store jars')"</pre>

</details>

<details><summary>TESTING.md — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'TESTING.md' fcbf831 -- .
fcbf831:docs/RECOGNISER-TESTING.md:174:4. Update `README.md` and `TESTING.md` with exact commands run, devices/emulators used, results, and any known script/OCR gaps.
fcbf831:docs/TIMELINE.md:18:| [`RUN.md`]&#40;../RUN.md), [`TESTING.md`]&#40;../TESTING.md) | how to run it, and what has been verified |
fcbf831:docs/TIMELINE.md:19:| [`RECOGNISER-TESTING.md`]&#40;RECOGNISER-TESTING.md) | exercising the receipt fixtures |
fcbf831:recogniser-fixtures/README.md:17:- See [docs/RECOGNISER-TESTING.md]&#40;../docs/RECOGNISER-TESTING.md) for step-by-step testing instructions (Android phone/emulator without Mac/iPhone).</pre>

</details>

<details><summary>core/extract/bin/jvmMain/tessdata/eng.traineddata — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'core/extract/bin/jvmMain/tessdata/eng.traineddata' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F 'eng.traineddata' fcbf831 -- .
fcbf831:app/desktop/src/main/kotlin/com/ariadne/desktop/Tess4JTextRecognizer.kt:20: * Prefers bundled `eng.traineddata` from resources to avoid TESSDATA_PREFIX "works on my machine" issues.
fcbf831:app/desktop/src/main/kotlin/com/ariadne/desktop/Tess4JTextRecognizer.kt:85:            val stream = Tess4JTextRecognizer::class.java.getResourceAsStream("/tessdata/eng.traineddata")
fcbf831:app/desktop/src/main/kotlin/com/ariadne/desktop/Tess4JTextRecognizer.kt:88:            val out = File(dir, "eng.traineddata")
fcbf831:docs/RECOGNISER-TESTING.md:131:- Bundled English traineddata is included at `core/extract/src/jvmMain/resources/tessdata/eng.traineddata`; you can also set `TESSDATA_PREFIX`.
fcbf831:docs/TIMELINE.md:110:`eng.traineddata` that had been committed under `core/extract/bin/`. The two OFL licence</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/01-new-trip-desktop.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/01-new-trip-desktop.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '01-new-trip-desktop.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '01-new-trip-desktop' fcbf831 -- .
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:56:        Shot("01-new-trip-desktop", 1200, 800, seed = false, route = { it.startNewTrip() }),</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/01-new-trip.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/01-new-trip.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '01-new-trip.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '01-new-trip' fcbf831 -- .
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:55:        Shot("01-new-trip", 440, 900, seed = false, route = { it.startNewTrip() }),
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:56:        Shot("01-new-trip-desktop", 1200, 800, seed = false, route = { it.startNewTrip() }),
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:155:        Shot("01-new-trip-200", 440, 900, seed = false, fontScale = 2f, route = { it.startNewTrip() }),</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/01-onboarding.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/01-onboarding.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '01-onboarding.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '01-onboarding' fcbf831 -- .
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:57:        Shot("01-onboarding", 440, 900, seed = false),
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:154:        Shot("01-onboarding-200", 440, 900, seed = false, fontScale = 2f),</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/02-home-desktop.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/02-home-desktop.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '02-home-desktop.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '02-home-desktop' fcbf831 -- .
(no matches; exit 1)</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/02-home-scrolled.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/02-home-scrolled.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '02-home-scrolled.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '02-home-scrolled' fcbf831 -- .
(no matches; exit 1)</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/02-home.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/02-home.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '02-home.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '02-home' fcbf831 -- .
(no matches; exit 1)</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/02a-trips-desktop.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/02a-trips-desktop.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '02a-trips-desktop.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '02a-trips-desktop' fcbf831 -- .
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:68:        Shot("02a-trips-desktop", 1200, 800, route = { it.go(Route.Trips) }),</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/02a-trips.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/02a-trips.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '02a-trips.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '02a-trips' fcbf831 -- .
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:67:        Shot("02a-trips", 440, 900, route = { it.go(Route.Trips) }),
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:68:        Shot("02a-trips-desktop", 1200, 800, route = { it.go(Route.Trips) }),
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:156:        Shot("02a-trips-200", 440, 900, fontScale = 2f, route = { it.go(Route.Trips) }),
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:168:        Shot("02a-trips-200-landscape", 900, 440, fontScale = 2f, route = { it.go(Route.Trips) }),</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/02b-timeline-scrolled.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/02b-timeline-scrolled.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '02b-timeline-scrolled.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '02b-timeline-scrolled' fcbf831 -- .
(no matches; exit 1)</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/02b-timeline.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/02b-timeline.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '02b-timeline.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '02b-timeline' fcbf831 -- .
fcbf831:tools/verify-hero-shots.sh:15:SHOTS=(04-capture 05-nightfall 06-record 07-trip-card 02b-timeline 02c-stats)</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/02c-stats-budget.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/02c-stats-budget.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '02c-stats-budget.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '02c-stats-budget' fcbf831 -- .
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:117:        Shot("02c-stats-budget", 440, 900, settle = 12, route = { m -&gt;</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/02c-stats-filled.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/02c-stats-filled.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '02c-stats-filled.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '02c-stats-filled' fcbf831 -- .
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:74:            "02c-stats-filled", 440, 900, settle = 8,</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/02c-stats.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/02c-stats.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '02c-stats.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '02c-stats' fcbf831 -- .
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:69:        Shot("02c-stats", 440, 900, route = { it.go(Route.Stats) }),
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:70:        Shot("02c-stats-desktop", 1200, 800, route = { it.go(Route.Stats) }),
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:74:            "02c-stats-filled", 440, 900, settle = 8,
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:117:        Shot("02c-stats-budget", 440, 900, settle = 12, route = { m -&gt;
fcbf831:tools/verify-hero-shots.sh:15:SHOTS=(04-capture 05-nightfall 06-record 07-trip-card 02b-timeline 02c-stats)</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/02d-prefs.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/02d-prefs.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '02d-prefs.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '02d-prefs' fcbf831 -- .
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:79:        Shot("02d-prefs", 440, 900, route = { it.go(Route.Preferences) }),
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:148:        Shot("02d-prefs-200", 440, 900, fontScale = 2f, route = { it.go(Route.Preferences) }),</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/03-trip.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/03-trip.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '03-trip.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '03-trip' fcbf831 -- .
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:80:        Shot("03-trip", 440, 900, route = { it.go(Route.Trip) }),
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:81:        Shot("03-trip-desktop", 1200, 800, route = { it.go(Route.Trip) }),
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:158:        Shot("03-trip-200", 440, 900, fontScale = 2f, route = { it.go(Route.Trip) }),</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/04-capture.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/04-capture.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '04-capture.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '04-capture' fcbf831 -- .
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:104:        Shot("04-capture-no-trip", 440, 900, route = { it.go(Route.Capture) }),
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:178:            "04-capture-closed", 440, 900, settle = 3,
fcbf831:tools/verify-hero-shots.sh:15:SHOTS=(04-capture 05-nightfall 06-record 07-trip-card 02b-timeline 02c-stats)</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/04b-frame.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/04b-frame.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '04b-frame.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '04b-frame' fcbf831 -- .
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:107:            "04b-frame", 440, 900, settle = 4,</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/05-nightfall-desktop.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/05-nightfall-desktop.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '05-nightfall-desktop.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '05-nightfall-desktop' fcbf831 -- .
(no matches; exit 1)</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/05-nightfall.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/05-nightfall.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '05-nightfall.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '05-nightfall' fcbf831 -- .
fcbf831:tools/verify-hero-shots.sh:15:SHOTS=(04-capture 05-nightfall 06-record 07-trip-card 02b-timeline 02c-stats)</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/06-record-scrolled.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/06-record-scrolled.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '06-record-scrolled.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '06-record-scrolled' fcbf831 -- .
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:64:        Shot("06-record-scrolled", 440, 900, route = { it.openRecord(null) }, settle = 1, scrollTo = 0.6f),</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/06-record.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/06-record.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '06-record.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '06-record' fcbf831 -- .
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:64:        Shot("06-record-scrolled", 440, 900, route = { it.openRecord(null) }, settle = 1, scrollTo = 0.6f),
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:130:        Shot("06-record", 440, 900, route = { it.openRecord(null) }, settle = 1),
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:160:        Shot("06-record-200", 440, 900, fontScale = 2f, route = { it.openRecord(null) }, settle = 1),
fcbf831:tools/verify-hero-shots.sh:15:SHOTS=(04-capture 05-nightfall 06-record 07-trip-card 02b-timeline 02c-stats)</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/06b-detail-desktop.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/06b-detail-desktop.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '06b-detail-desktop.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '06b-detail-desktop' fcbf831 -- .
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:132:        Shot("06b-detail-desktop", 1200, 800, route = { it.openDetailFirst() }, settle = 1),</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/06b-detail.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/06b-detail.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '06b-detail.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '06b-detail' fcbf831 -- .
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:131:        Shot("06b-detail", 440, 900, route = { it.openDetailFirst() }, settle = 1),
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:132:        Shot("06b-detail-desktop", 1200, 800, route = { it.openDetailFirst() }, settle = 1),
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:161:        Shot("06b-detail-200", 440, 900, fontScale = 2f, route = { it.openDetailFirst() }, settle = 1),
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:167:        Shot("06b-detail-200-landscape", 900, 440, fontScale = 2f, route = { it.openDetailFirst() }, settle = 1),</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/07-trip-card.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/07-trip-card.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '07-trip-card.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '07-trip-card' fcbf831 -- .
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:133:        Shot("07-trip-card", 440, 1000, route = { it.go(Route.TripCard("0")) }),
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:162:        Shot("07-trip-card-200", 440, 1000, fontScale = 2f, route = { it.go(Route.TripCard("0")) }),
fcbf831:tools/verify-hero-shots.sh:15:SHOTS=(04-capture 05-nightfall 06-record 07-trip-card 02b-timeline 02c-stats)</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/08-search.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/08-search.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '08-search.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '08-search' fcbf831 -- .
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:134:        Shot("08-search", 440, 900, route = { it.go(Route&#46;Search) }),
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:163:        Shot("08-search-200", 440, 900, fontScale = 2f, route = { it.go(Route&#46;Search) }),</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/10-night.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/10-night.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '10-night.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '10-night' fcbf831 -- .
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:136:        Shot("10-night", 440, 900, theme = Settings.Theme.DARK, route = { it.go(Route.Home) }),
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:138:            "10-night-card",</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/README.md — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/README.md' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F 'README.md' fcbf831 -- .
fcbf831:PLAN.md:28:| **Does it run when I click?** | **2/10** | 10 | `armystay.github.io/ariadne` is a Jekyll render of `README.md`; Pages is still on `build_type: legacy`, source `main:/`. Nothing in that page is an app. |
fcbf831:PLAN.md:85:| 5 | `README.md:189` — "The `TripShare` route exists in the router" | **there is no `TripShare` route.** `Route` has 21 members and none is that. |
fcbf831:PLAN.md:89:| 9 | `README.md:113` — "Stills from a phone running the 27 November build" | `01-home-phone.png` shows the dock's shutter in **blue**; the code has been `paper.navy` since #21. The caption is true of a build, not of this code. |
fcbf831:docs/RECOGNISER-TESTING.md:55:If you want samples shown in docs/README, copy **redacted** images to `docs/` (or reference from there) and update `README.md`. Do not commit sensitive personal data.
fcbf831:docs/RECOGNISER-TESTING.md:174:4. Update `README.md` and `TESTING.md` with exact commands run, devices/emulators used, results, and any known script/OCR gaps.
fcbf831:docs/TIMELINE.md:13:| [`../README.md`]&#40;../README.md) | the front door: demo link, stills, targets, promises |</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/contact-sheet.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/contact-sheet.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F 'contact-sheet.png' fcbf831 -- .
fcbf831:RUN.md:97:open docs/shots/contact-sheet.png           # macOS  (xdg-open on Linux, start on Windows)
fcbf831:TESTING.md:14:open docs/shots/contact-sheet.png
$ git grep -n -F 'contact-sheet' fcbf831 -- .
fcbf831:RUN.md:97:open docs/shots/contact-sheet.png           # macOS  (xdg-open on Linux, start on Windows)
fcbf831:TESTING.md:14:open docs/shots/contact-sheet.png</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/golden/02b-timeline.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/golden/02b-timeline.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '02b-timeline.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '02b-timeline' fcbf831 -- .
fcbf831:tools/verify-hero-shots.sh:15:SHOTS=(04-capture 05-nightfall 06-record 07-trip-card 02b-timeline 02c-stats)</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/golden/02c-stats.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/golden/02c-stats.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '02c-stats.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '02c-stats' fcbf831 -- .
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:69:        Shot("02c-stats", 440, 900, route = { it.go(Route.Stats) }),
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:70:        Shot("02c-stats-desktop", 1200, 800, route = { it.go(Route.Stats) }),
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:74:            "02c-stats-filled", 440, 900, settle = 8,
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:117:        Shot("02c-stats-budget", 440, 900, settle = 12, route = { m -&gt;
fcbf831:tools/verify-hero-shots.sh:15:SHOTS=(04-capture 05-nightfall 06-record 07-trip-card 02b-timeline 02c-stats)</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/golden/04-capture.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/golden/04-capture.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '04-capture.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '04-capture' fcbf831 -- .
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:104:        Shot("04-capture-no-trip", 440, 900, route = { it.go(Route.Capture) }),
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:178:            "04-capture-closed", 440, 900, settle = 3,
fcbf831:tools/verify-hero-shots.sh:15:SHOTS=(04-capture 05-nightfall 06-record 07-trip-card 02b-timeline 02c-stats)</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/golden/05-nightfall.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/golden/05-nightfall.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '05-nightfall.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '05-nightfall' fcbf831 -- .
fcbf831:tools/verify-hero-shots.sh:15:SHOTS=(04-capture 05-nightfall 06-record 07-trip-card 02b-timeline 02c-stats)</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/golden/06-record.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/golden/06-record.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '06-record.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '06-record' fcbf831 -- .
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:64:        Shot("06-record-scrolled", 440, 900, route = { it.openRecord(null) }, settle = 1, scrollTo = 0.6f),
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:130:        Shot("06-record", 440, 900, route = { it.openRecord(null) }, settle = 1),
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:160:        Shot("06-record-200", 440, 900, fontScale = 2f, route = { it.openRecord(null) }, settle = 1),
fcbf831:tools/verify-hero-shots.sh:15:SHOTS=(04-capture 05-nightfall 06-record 07-trip-card 02b-timeline 02c-stats)</pre>

</details>

<details><summary>docs/shots/archive-2026-11-26-pre-third-review/golden/07-trip-card.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/archive-2026-11-26-pre-third-review/golden/07-trip-card.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '07-trip-card.png' fcbf831 -- .
(no matches; exit 1)
$ git grep -n -F '07-trip-card' fcbf831 -- .
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:133:        Shot("07-trip-card", 440, 1000, route = { it.go(Route.TripCard("0")) }),
fcbf831:preview/src/main/kotlin/com/ariadne/preview/Shots.kt:162:        Shot("07-trip-card-200", 440, 1000, fontScale = 2f, route = { it.go(Route.TripCard("0")) }),
fcbf831:tools/verify-hero-shots.sh:15:SHOTS=(04-capture 05-nightfall 06-record 07-trip-card 02b-timeline 02c-stats)</pre>

</details>

<details><summary>docs/shots/current/01-home-phone.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/current/01-home-phone.png' fcbf831 -- .
fcbf831:README.md:132:  &lt;img src="docs/shots/current/01-home-phone.png" width="240" alt="Home: trip name in serif italic, today's spend panel, the trip rows, the dock" /&gt;
fcbf831:docs/HUMAN-TASKS.md:74:`docs/shots/current/01-home-phone.png` and `02-record-phone.png` were taken before the
$ git grep -n -F '01-home-phone.png' fcbf831 -- .
fcbf831:PLAN.md:89:| 9 | `README.md:113` — "Stills from a phone running the 27 November build" | `01-home-phone.png` shows the dock's shutter in **blue**; the code has been `paper.navy` since #21. The caption is true of a build, not of this code. |
fcbf831:README.md:132:  &lt;img src="docs/shots/current/01-home-phone.png" width="240" alt="Home: trip name in serif italic, today's spend panel, the trip rows, the dock" /&gt;
fcbf831:docs/HUMAN-TASKS.md:74:`docs/shots/current/01-home-phone.png` and `02-record-phone.png` were taken before the
$ git grep -n -F '01-home-phone' fcbf831 -- .
fcbf831:PLAN.md:89:| 9 | `README.md:113` — "Stills from a phone running the 27 November build" | `01-home-phone.png` shows the dock's shutter in **blue**; the code has been `paper.navy` since #21. The caption is true of a build, not of this code. |
fcbf831:README.md:132:  &lt;img src="docs/shots/current/01-home-phone.png" width="240" alt="Home: trip name in serif italic, today's spend panel, the trip rows, the dock" /&gt;
fcbf831:docs/HUMAN-TASKS.md:74:`docs/shots/current/01-home-phone.png` and `02-record-phone.png` were taken before the</pre>

</details>

<details><summary>docs/shots/current/02-record-phone.png — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/current/02-record-phone.png' fcbf831 -- .
fcbf831:README.md:133:  &lt;img src="docs/shots/current/02-record-phone.png" width="240" alt="The record: a day's date chips and the receipt rows with amounts" /&gt;
$ git grep -n -F '02-record-phone.png' fcbf831 -- .
fcbf831:README.md:133:  &lt;img src="docs/shots/current/02-record-phone.png" width="240" alt="The record: a day's date chips and the receipt rows with amounts" /&gt;
fcbf831:docs/HUMAN-TASKS.md:74:`docs/shots/current/01-home-phone.png` and `02-record-phone.png` were taken before the
$ git grep -n -F '02-record-phone' fcbf831 -- .
fcbf831:README.md:133:  &lt;img src="docs/shots/current/02-record-phone.png" width="240" alt="The record: a day's date chips and the receipt rows with amounts" /&gt;
fcbf831:docs/HUMAN-TASKS.md:74:`docs/shots/current/01-home-phone.png` and `02-record-phone.png` were taken before the</pre>

</details>

<details><summary>docs/shots/demo-stills.gif — keep pending the conditions above</summary>

<pre>$ git grep -n -F 'docs/shots/demo-stills.gif' fcbf831 -- .
fcbf831:README.md:16:  &lt;img src="docs/shots/demo-stills.gif" width="300" alt="The home screen, then one day's record: date chips and receipt rows with amounts"&gt;
fcbf831:docs/UI-AND-FLOW.md:27:`docs/shots/current/` (two stills from a phone) and `docs/shots/demo-stills.gif` (those
$ git grep -n -F 'demo-stills.gif' fcbf831 -- .
fcbf831:README.md:16:  &lt;img src="docs/shots/demo-stills.gif" width="300" alt="The home screen, then one day's record: date chips and receipt rows with amounts"&gt;
fcbf831:docs/UI-AND-FLOW.md:27:`docs/shots/current/` (two stills from a phone) and `docs/shots/demo-stills.gif` (those
$ git grep -n -F 'demo-stills' fcbf831 -- .
fcbf831:README.md:16:  &lt;img src="docs/shots/demo-stills.gif" width="300" alt="The home screen, then one day's record: date chips and receipt rows with amounts"&gt;
fcbf831:docs/UI-AND-FLOW.md:27:`docs/shots/current/` (two stills from a phone) and `docs/shots/demo-stills.gif` (those</pre>

</details>

## Byte-identical groups across the tracked tree

Git blob identity proves byte equality, not that distinct conventional paths are removable.

| Git blob | Paths | Decision |
|---|---|---|
| `5a7a19b96d2031caf1e70c7501a1355e9baf56b1` | `.tmp/device-home-final.png`<br>`.tmp/device-settings-final.png` | Keep: references, platform paths or gate proof still required |
| `f2d95e856398806af2274871413c87c0edd8686a` | `app/android/src/androidTest/assets/migration/baseline-v1.sql`<br>`tools/storecheck/baseline-v1.sql` | Keep: references, platform paths or gate proof still required |
| `8f174a64194e38265b152a175fe7af4cf5bf895d` | `app/android/src/androidTest/assets/recogniser-fixtures/android/cafe-receipt.expected.txt`<br>`recogniser-fixtures/android/cafe-receipt.expected.txt` | Keep: references, platform paths or gate proof still required |
| `98bfcf2f07cb5645f6e381f54c8f568278f744f7` | `app/android/src/androidTest/assets/recogniser-fixtures/android/synthetic-receipt.png`<br>`recogniser-fixtures/android/synthetic-receipt.png`<br>`recogniser-fixtures/desktop/synthetic-receipt.png`<br>`recogniser-fixtures/ios/synthetic-receipt.png`<br>`recogniser-fixtures/wasm/synthetic-receipt.png` | Keep: references, platform paths or gate proof still required |
| `723572ac43268e1d0a277e0a71bf22edc4770ce6` | `app/android/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`<br>`app/android/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml` | Keep: references, platform paths or gate proof still required |
| `4fe972b0c1128f9aa5587f4b0f6be9e255a711c9` | `app/android/src/main/res/mipmap-hdpi/ic_launcher.png`<br>`app/android/src/main/res/mipmap-hdpi/ic_launcher_round.png` | Keep: references, platform paths or gate proof still required |
| `1409589b7fb8730955f4fc19c27057a1fc478480` | `app/android/src/main/res/mipmap-mdpi/ic_launcher.png`<br>`app/android/src/main/res/mipmap-mdpi/ic_launcher_round.png` | Keep: references, platform paths or gate proof still required |
| `bb1552f730ed9321beb58211b53cad4b80ea1fe8` | `app/android/src/main/res/mipmap-xhdpi/ic_launcher.png`<br>`app/android/src/main/res/mipmap-xhdpi/ic_launcher_round.png` | Keep: references, platform paths or gate proof still required |
| `f0be584d83806b628367e56785d4a25b7f8eec24` | `app/android/src/main/res/mipmap-xxhdpi/ic_launcher.png`<br>`app/android/src/main/res/mipmap-xxhdpi/ic_launcher_round.png` | Keep: references, platform paths or gate proof still required |
| `c82821d6a75e284bee8c98f9e467908f77ffefdb` | `app/android/src/main/res/mipmap-xxxhdpi/ic_launcher.png`<br>`app/android/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png` | Keep: references, platform paths or gate proof still required |
| `bbef4675053b5b468cdb477053e28b1c698ba08e` | `core/extract/bin/jvmMain/tessdata/eng.traineddata`<br>`core/extract/src/jvmMain/resources/tessdata/eng.traineddata` | Keep: references, platform paths or gate proof still required |
| `bac98c3ecdc7880ef94dde86b461ecd4b83943fa` | `docs/shots/archive-2026-11-26-pre-third-review/01-new-trip.png`<br>`docs/shots/archive-2026-11-26-pre-third-review/01-onboarding.png` | Keep: references, platform paths or gate proof still required |
| `8cd1f4c534bd35639ec89e2de6962e90fc470d45` | `docs/shots/archive-2026-11-26-pre-third-review/02b-timeline.png`<br>`docs/shots/archive-2026-11-26-pre-third-review/golden/02b-timeline.png` | Keep: references, platform paths or gate proof still required |
| `0b93873382458781aa43fe61ab265a514f34fd1d` | `docs/shots/archive-2026-11-26-pre-third-review/02c-stats.png`<br>`docs/shots/archive-2026-11-26-pre-third-review/golden/02c-stats.png` | Keep: references, platform paths or gate proof still required |
| `f0d31a8239f75c1d3c00ebdd2f460edc039f9cf4` | `docs/shots/archive-2026-11-26-pre-third-review/04-capture.png`<br>`docs/shots/archive-2026-11-26-pre-third-review/golden/04-capture.png` | Keep: references, platform paths or gate proof still required |
| `377ee6640a54f749b557b93ffdb9ffc264fac968` | `docs/shots/archive-2026-11-26-pre-third-review/05-nightfall.png`<br>`docs/shots/archive-2026-11-26-pre-third-review/golden/05-nightfall.png` | Keep: references, platform paths or gate proof still required |
| `c9d8e57b4b57e5b33691841b939b17fc9dab3618` | `docs/shots/archive-2026-11-26-pre-third-review/06-record.png`<br>`docs/shots/archive-2026-11-26-pre-third-review/golden/06-record.png` | Keep: references, platform paths or gate proof still required |
| `49e44fffc060833f8fbcf81c3957d4ef91b1fc44` | `docs/shots/archive-2026-11-26-pre-third-review/07-trip-card.png`<br>`docs/shots/archive-2026-11-26-pre-third-review/golden/07-trip-card.png` | Keep: references, platform paths or gate proof still required |
| `b1b8ef56b44f16b14dc800fa8103a6d89abb526f` | `gradle/wrapper/gradle-wrapper.jar`<br>`tools/storecheck/gradle/wrapper/gradle-wrapper.jar` | Keep: references, platform paths or gate proof still required |
| `d0d1a39c1f537238813e3f36df7524a05d7f6765` | `gradle/wrapper/gradle-wrapper.properties`<br>`tools/storecheck/gradle/wrapper/gradle-wrapper.properties` | Keep: references, platform paths or gate proof still required |
| `b9bb139f790567973216cd313e69ae65789c3754` | `gradlew`<br>`tools/storecheck/gradlew` | Keep: references, platform paths or gate proof still required |
