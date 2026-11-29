# Font inventory and cleanup

The user confirmed that required non-Latin language fonts should remain alongside
Newsreader. The app now ships exactly nine font files:

- Newsreader Regular 400, Medium 500 and Semibold 600 (text optical size 16).
- Six existing onboarding script subsets: Arabic, Tamil, Devanagari (Hindi),
  Japanese, Korean and Simplified Chinese.

Newsreader does not contain all those scripts. Removing the script fonts would
make rendering depend on platform fallbacks and could break browser text.
Their existing provenance manifest and six OFL notices remain unchanged.

## Licensing and network boundary

These fonts are bundled Compose resources, not remote Google Fonts requests.
The Newsreader SIL Open Font License 1.1 permits embedding and redistribution with
software subject to its terms; no font license fee is required by that license.
Keep the copyright/license notices and comply with modification, reserved-name
and redistribution conditions. This inventory is not a legal opinion or a guarantee
against claims. A font's presence in Google Fonts alone is not a legal clearance.

The shipped Newsreader notice is `core/design/src/commonMain/composeResources/files/newsreader-OFL.txt`.
The six script-font notices and provenance manifest are in the sibling
`onboarding-fonts/` directory. Historical Google Fonts references in development
scripts/docs are not runtime network requests. Agent-tool font catalogue metadata
is not an application font and was not pruned.

## Deletion-only commit

`cc29425` removes only:

- `instrument_serif_italic.ttf` and `instrument_serif_regular.ttf`;
- `inter_tight_light.ttf`, `inter_tight_medium.ttf`, `inter_tight_regular.ttf` and
  `inter_tight_semibold.ttf`;
- their two obsolete standalone notices under `core/design/licenses/`.

The six font binaries total **1,372,872 bytes** (about 1.31 MiB). This is source
resource reduction, not a measured compressed APK saving. Git history is not rewritten;
old revisions still contain their original font binaries and notices.

Before deletion, `git grep -n -F` across the full tracked repository returned no
matches for each exact font filename or resource stem. The two obsolete notice
paths also had no consumers. A separate family-name scan found historical prose,
negative regression assertions and the agent-tool font catalogue; those references
were reviewed, not silently erased to manufacture a zero-match result. The active
font role implementation references only Newsreader. No source/resource loading
code, platform code or UI behavior needed changing for this cleanup.

Documentation and the stricter inventory test are a separate follow-up commit so
the deletion itself remains independently revertible.

## Checks

- 190 adversarial tests plus 10 Python checks pass after the cleanup. New coverage
  asserts the exact nine-file inventory, all six script resource bindings, and
  presence of each required script license. Existing Newsreader tests cover its
  font roles, size budget, file format and OFL notice.
- Kotlin syntax, accessibility labels, documentation claims and whitespace are
  checked separately; none is a substitute for Compose compilation.
- All six legacy cleanup gates were attempted, with logs under ignored
  `build/font-cleanup-gates/`: flow-check and run-preview could not produce their
  main classes because local compiler/runtime prerequisites are missing;
  test-domain lacks JUnit; store-check and entry-check lack SQLDelight runtime
  jars; verify-hero-shots cannot render. Canonical golden images are also absent.
  **These gates are blocked, not green**, and no test or gate was weakened.
- Final-revision desktop/Android/web compilation and browser checks are delegated
  to CI. Prior-revision successes are not evidence for the post-deletion build.
