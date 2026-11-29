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

## Essay findings — author action needed

`ESSAY.md` is unchanged. Excluding its heading, it currently has **312 whitespace
words** (308 if standalone em-dashes are excluded). Its heading saying “300 words”
is not a passing word-count check.

Reproduce from the repository root:

```bash
python3 - <<'PY'
from pathlib import Path
body = '\n'.join(Path('ESSAY.md').read_text().splitlines()[2:]).strip()
print(len(body.split()))
PY
```

Preserve the personal voice, but add truthful educational/professional/coding
background and trim the total to 300. The author must provide these facts; do not
invent a school, qualification, job or experience. Recheck both the final text and
the form's count before submitting. Review the glasses and speed claims against
real hardware/recording evidence rather than presenting an aspiration as a result.

## First-door evidence

The headline had reverted to the unseeded URL. PR #39 restores
https://armystay.github.io/ariadne/?seed=demo and adds `tools/demo-browser/doorway.mjs`.
It reads the README URL rather than hardcoding a test-only `page=home`, opens fresh
browser contexts with empty cookies/storage, and checks both the sample Home route
and the ordinary unseeded onboarding route. Local-artifact checks additionally
require sample captures and no reminder overlay over Home.

The published-site audit runs independently on PRs so a failing live site is visible
even when compilation fails. Deployment still depends on the tested new build, not
on the stale public-site audit. The same private-browser check runs after deployment.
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
