# The public demo is the shared app, not a second design

`app/wasm/.../Main.kt` mounts `AriadneApp(model = graph.model)` without a fixed `wide`
override. The same common Kotlin router renders Home, Timeline, Stats, More, Trips,
Manual Entry, Settings, legal pages and all other routes on Android and in the browser.
`index.html` is only the viewport/loading/error shell; it must never contain recreated
app screens. Browser-only differences are capabilities, not a separate UI: the tab's
store is in-memory, photo import/download is browser-native, OCR and bundled Android
voice are unavailable. Refreshing clears the browser demo's record.

## Why the published page was old

GitHub Pages configuration is Actions-based. The last successful Pages run observed
while investigating was `46180786125`, commit `fcbf831f43b95b07fe44299f97dc445bb2dc8748`.
The main run after PR #35 (`46196760397`, commit `78b6fa5`) failed its Wasm build and
skipped deployment. The shared-build annotation named SQLDelight generation failure.
`Ariadne.sq` contained **two** `deleteTravellersForTrip` declarations. SQLite-only probes
missed it because they selected the first labelled statement; SQLDelight cannot generate
two methods of that name. The duplicate was removed without removing the operation,
and the SQLite gate now explicitly rejects duplicate query names. The first repaired
CI build then exposed two further common-source blockers: a duplicate `Dp` import in
FramePage, and JVM-only `toSortedMap()` in Stats. The import was deduplicated and monthly
buckets now use common `entries.sortedBy { it.key }`, preserving chronological order
without relying on a JVM API.

New UI work on this branch was also not deployed: Pages publishes main, not unsaved
working-branch files. The `github-pages` environment only permits main. This restriction
is retained; PR/branch checks build and review artifacts but cannot publish production.

## Freshness controls

- Clean production Wasm distribution; no fallback to an old development output.
- Stage only the canonical current `index.html`; verify every dynamic shared artwork
  file against source (including the ten stock photos and manual-entry skyline).
- A build-time `demo-source.sha256` marker prevents an old output directory being
  restamped as if it had been compiled from the newest shared UI source.
- `build-info.json` records commit, dirty status, source hashes, artifact hashes and build
  time. `ariadne.js?v=<source hash>` changes when shared UI source changes.
- After deployment, verify the public build's commit equals the workflow's commit
  and the public HTML/JS/Wasm checksums match that manifest, with CDN propagation retries;
  an HTTP 200 from an old site is not success.
- Compiler diagnostics are surfaced as Checks annotations, not only inaccessible logs.
- `python3 tools/demo_site_test.py` covers stale shell/photos, missing bundles, artifact
  tampering and source drift. This is provenance verification, not visual verification.

## Responsive browser checks

The viewport follows actual window/visual-viewport height, including mobile browser bars
and the on-screen keyboard at normal zoom. Shared `ViewportPolicy` controls phone/wide
layout from available Compose width; no device-name heuristic or fixed desktop override.
The loader waits for app readiness, not just an empty canvas node, and exposes a recovery
message when loading fails rather than leaving a blank screen.

The Pages workflow runs Playwright against the real Wasm artifact under `/ariadne/`:
19 routes × 320, 393, 820 and 1280px windows, canvas/readiness/runtime and failed-request
checks, root sizing/horizontal-document-overflow checks, screenshots, and live resizing.
Screenshots are review artifacts, not automatically blessed pixel goldens: canvas text
clipping, keyboard behavior, type scale and reference fidelity still need visual review.
A successful smoke suite does **not** prove pixel-perfect native/browser equivalence.

For direct review, use `?seed=demo&page=trips`, `page=manual`, `page=more`, `page=stats`,
`page=settings`, `page=privacy`, `page=terms`, `page=export`, `page=record`, `page=search`,
`page=capture`, `page=trip-card`, `page=detail`, `page=close-day`, `page=new-trip`, or
`page=join-trip`. `?page=onboarding` opens the genuine first-run page. These links navigate
the existing model/router; they do not mount mock pages or change the native design.
