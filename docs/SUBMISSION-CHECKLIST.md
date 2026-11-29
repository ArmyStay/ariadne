# Submission preflight — do not submit yet

## Work order

1. Main green; first verify the exact README headline URL in a fresh private browser.
2. Native iOS shell.
3. iOS photo store and picker.
4. Drive the browser file picker (not just open its route).
5. Real receipt fixtures with permission to redistribute; no generated evidence.
6. Real glasses app ID/configuration, not the development placeholders.
7. Notification permission and delivery on a device.
8. Audit `brand/` duplication, `.tmp/`, and the stray README line. Use the existing
   grep/reference and deletion-only-commit rules; do not delete by name alone.

Native screenshots and a real recording fit wherever a build is running. iOS is not
an extra submission prerequisite: the contest requires at least two platforms.

## Rules checked

Sources:
- https://kotlinconf.com/contest/
- https://kotlinconf.com/contest-rules/ — sections 2–4
- https://forms.gle/vh24TG4hvBhrtMja8 (contest page)
- https://forms.gle/B4QsY1ZgiotK9ZqX8 (rules page)

Both form links resolved to the same Kotlin Foundation form:
https://docs.google.com/forms/d/e/1FAIpQLSdlNnfipzp6ShNhaUZfBpIzreylJCxIuor9wB24hDraYLpQPg/viewform

- Deadline: **7 December 2026, 23:59 CET** (8 December, 04:29 IST). Do not aim for
  the deadline minute.
- A **300-word essay** is required. The rules ask for educational/professional
  background, coding experience, relevant hobbies, project idea and technologies.
- Submit GitHub repository link(s) containing **code and essay together** in one entry.
- **One entry per person**; attempts to obtain additional entries can disqualify.
  Treat submission as one-shot: no second entry or re-submission. The fetched rules
  do not explicitly promise post-submission editing; do not rely on it.
- The entrant must submit personally. Automated submissions are disallowed.
- The repository needs an accepted open-source LICENSE, an English README, and
  reproducible launch/key-feature instructions. At least two platforms must run.
- The publicly accessible form exposes email and terms on its first page. Later
  fields and any edit-after-submit behavior were **not inspected**. No terms were
  accepted, no personal information entered, and no submission made.

## Essay and history verification

`ESSAY.md` now has **300 whitespace-delimited words**, excluding the heading. It
opens on the no-server handoff, acknowledges receipt-app adjacency and AI assistance,
and describes why shared Kotlin rules and native platform adapters fit this design.
It does not claim Kotlin is the only technology capable of doing this.

Reproduce from the repository root:

```bash
python3 - <<'PY_COUNT'
from pathlib import Path
body = '\n'.join(Path('ESSAY.md').read_text().splitlines()[2:]).strip()
print(len(body.split()))
PY_COUNT
```

The author still needs to confirm the wording and add truthful educational/professional
background requested by the rules, keeping the final total at 300. No school,
qualification, employment or prior coding experience has been invented. Recheck the
form's own count before the one submission. Do not submit this draft automatically.

After unshallowing the Git checkout, the full history reachable from this branch has
two root commits, both on **24 November 2026**, after the **16 September 2026** opening:

- `81df38b9a123ce2de9790c9125d37033c66dfd8e`: 07:15:29 UTC, “Ink: the reference palette, and the reference's bones”.
- `13cbe9d1ebfd411be29af42bca70ec5e28e713b1`: 13:06:05 +05:30, “Initial commit”.

Both author and committer dates agree. Reproduce with `git rev-list --max-parents=0 HEAD`
and `git show --no-patch --format=fuller` for each hash. Commit dates document the
repository history; they do not prove there was no pre-contest work. The entrant must
still confirm the original-work/created-for-this-contest requirement.

Sources for the essay's brief comparison and official naming:
- https://kotlinfoundation.org/news/kmp-contest-winners/ — PayFlo is among the three announced winners receiving a trip to KotlinConf 2025.
- https://github.com/Valerii3/PayFlo — receipt images and bill splitting.
- https://kotlinconf.com/contest/ — official public name: **Kotlin Multiplatform Contest**.

### GitHub description — owner action required

The requested metadata update was attempted but GitHub returned HTTP 403,
“Resource not accessible by integration”. The description is **not updated**.
Set the repository's About description to:

> A photo-first trip record for Kotlin Multiplatform. Two phones, no server. Android, iOS, desktop and Wasm from one shared Compose UI.

## First-door evidence

The headline had reverted to the unseeded URL. PR #39 restores
https://armystay.github.io/ariadne/?seed=demo and adds `tools/demo-browser/doorway.mjs`.
It reads the README URL rather than hardcoding a test-only `page=home`, opens fresh
browser contexts with empty cookies/storage, and checks both the sample Home route
and the ordinary unseeded onboarding route. Local-artifact checks additionally
require sample captures and no reminder overlay over Home.

The published-site audit now runs separately in the live-site health workflow,
not as a correctness check of an unrelated PR artifact. The PR still requires the
new build's private-browser checks, and the public check runs again after deployment.
The failed historical live-site result below has not been rewritten as a pass.
`doorway-results.json` and actual browser screenshots are artifacts; a text page fetch
alone is **not** private-browser runtime proof.

[Browser run 46276592894](https://github.com/ArmyStay/ariadne/actions/runs/46276592894),
branch commit `76867f2`, tested merge `78259dd91802b269d43d334e7b32804ab3fb4647`:
- **Published seeded URL failed:** HTTP 200, but no ready/Home signal after 90 seconds
  in a fresh context; no JavaScript page errors were reported.
- **Published unseeded URL passed:** onboarding, step 0, preferences unconfirmed.
- **New build passed:** seeded Home with sample captures and no reminder overlay,
  unseeded onboarding, all four viewport checks and real dock clicks.
- Published screenshots/results: artifact `15316995242`; new-build browser review:
  artifact `15317065497`. Images have not been visually reviewed.

The live `build-info.json` reported commit `acce74582fe6c4791fe94b9810b8a9c3ec19c22a`
and `dirty: true`; it is not this PR's freshly tested artifact. No fix is claimed live
until it is merged/deployed and the public check passes.
