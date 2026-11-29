# Performance and resilience checklist

Ariadne is a **local-first, offline-capable Compose Multiplatform app**, not a server-backed web service. This checklist adapts the supplied web/API optimization prompt to the code that exists. A checked N/A item means it was reviewed and does not belong in this architecture; it is not a request to add infrastructure for its own sake.

## Audit checklist

- [x] **Loading screens / skeletons** — Android has the system splash; shared UI keeps a startup page until local recovery/routing finishes; the browser has a boot status and timeout/failure message. There is no remote page-data fetch to skeletonize.
- [x] **WebP / AVIF images** — Receipt images are local, resized to a 1600px long edge, and kept in a broadly supported JPEG form for OCR, portability, and exports. No image CDN/network download exists; changing archival photo format is not justified by this checklist.
- [x] **Duplicate API calls** — Fixed: rate refresh now allows only one in-flight request, including rapid repeated taps.
- [x] **Debounced search/autocomplete** — Not needed now: search runs locally against an in-memory index capped at 5,000 captures; currency search is over a fixed catalog. No server query is issued per keystroke.
- [x] **API pagination** — N/A: no server API. Search returns at most 50 matches; local date/trip data is read from SQLite.
- [x] **CDN for static files** — N/A in app code: app assets are bundled/local and the browser demo is published by GitHub Pages. CDN configuration belongs to the external hosting layer.
- [x] **Background queue for slow tasks** — Already present: OCR/extraction runs through a durable local outbox with retry/backoff and restart recovery. There are no server jobs.
- [x] **N+1 database reads** — Fixed: `travellers(tripId)` now reads traveller rows and all their entries in a single batched entries query, then groups in memory. The individual lookup-by-code path remains a bounded pair of reads.
- [x] **Brotli / Gzip** — N/A to the app: no HTTP server or API responses are generated here. Compression at GitHub Pages is a hosting concern.
- [x] **Frequently accessed data cache** — Already present where useful: the bounded in-memory search index is rebuilt from SQLite; FX rates persist locally and serve as the offline fallback. No Redis/server cache is appropriate.
- [x] **Unused dependencies** — Reviewed the declared app/runtime libraries: platform-specific dependencies are for camera, OCR, storage, voice, Compose, or wearable paths. A formal Gradle dead-dependency analyzer could not run in this environment (no Gradle/JDK dependency cache), so no speculative dependency removal was made.
- [x] **External API timeouts** — Verified: the only outbound API is the explicit Android FX refresh, restricted to the HTTPS Frankfurter host/path, with 5-second connect/read timeouts, redirect refusal, and a 64 KiB response limit.
- [x] **Token-streaming AI responses** — N/A: Ariadne has no AI endpoint or generated AI response.
- [x] **Optimistic UI before server response** — N/A: no server mutation. Local durable writes intentionally report completion/failure rather than implying a write succeeded before SQLite does.
- [x] **Lazy-load images below the screen** — No remote image feed exists. Receipt images are loaded from local paths on the page that displays them and decoded/downscaled on Android; static artwork is bundled with its page/app resources.
- [x] **Parallel independent requests** — Only one network request exists. Startup recovery and outbox/extraction steps are deliberately ordered because they depend on one another; parallelizing shared SQLite startup work would add risk without independent network latency to hide.
- [x] **Database indexes** — Added migration 9 indexes for ordered extraction-state reads and the trip/code-fingerprint duplicate lookup; legacy database repair creates the same indexes. SQLite plan assertions cover both paths.
- [x] **OpenTelemetry / slow backend traces** — N/A: no backend. App diagnostics are local and do not upload receipt or trip data.
- [x] **Place servers near the database** — N/A: data and SQLite live on the user's device; there is no application server.
- [x] **Server-side / build-time rendering** — N/A for the interactive Compose/Wasm app: its UI runs client-side. The HTML shell shows a startup status while the Wasm app initializes.
- [x] **Defer third-party scripts** — Verified: the shell has no third-party script or remote font; its own app bundle is loaded at the end of the body.
- [x] **Split JavaScript by page** — N/A in current architecture: the browser app is one shared Kotlin/Wasm UI bundle; individual pages are Compose routes, not separately loaded JavaScript applications.
- [ ] **Virtualize long lists** — Not yet verified/fixed: search results are bounded to 50, but the trip register and a day's receipt list are composed eagerly. Profile with large real ledgers; if they become a measurable cost, convert those surfaces to lazy lists while preserving their scrolling/scroll-rail behavior.
- [x] **Select only needed database columns** — Reviewed: row mappers currently consume the persisted fields they select; receipt bytes are stored outside SQLite, not loaded by `SELECT *`.
- [x] **Database connection pooling** — N/A: a local SQLite database with short queries on the platform's driver; multiple pooled connections would not improve this workload.
- [x] **Avoid unnecessary recompositions** — Shared UI state is a `StateFlow`, pages are route-scoped, and animated/expensive surfaces use existing `remember`/keying. No evidence from this repository justified broad state splitting.
- [ ] **Browser caching of static files** — App code has no response-header control. GitHub Pages deployment cache headers were not validated from this checkout; verify in the published response if cache tuning becomes necessary.
- [x] **Load balancing** — N/A: there are no app server instances.
- [x] **Fonts** — Fonts are self-hosted as bundled Compose resources. Main typography uses a deliberately small set of Inter Tight weights plus Instrument Serif; script-specific onboarding fonts are bundled for language coverage.
- [ ] **Real-user performance monitoring** — Not present, deliberately: Ariadne keeps trips/photos local and does not send usage telemetry. No RUM tool is wired in.
- [ ] **Slow phones / networks** — Code paths have timeouts, offline fallbacks, bounded photo sizes, and local OCR/queue behavior; physical low-end-device and throttled-network profiling was not possible in this environment.
- [x] **DDoS exposure** — N/A for the app/backend because there is no app API or account service. The public static demo is hosted externally; its host handles its own traffic protection.
- [x] **Accessibility** — Static press-target audit passes: all 60 `.tap` actions have screen-reader labels (`tools/a11y-check.sh`). This is an automated source check, not a legal opinion or substitute for assistive-technology/device testing.

## Changes made in this audit

1. Suppressed duplicate concurrent FX API refreshes in `AppModel`.
2. Removed the traveller-list N+1 by batching entries per trip.
3. Added migration 9 indexes and matching legacy repair indexes; extended SQLite plan/data probes and the real-store smoke test.

## Verification

- `python3 tools/adversarial/sqlite_probe.py` — passed (schema/migrations, query plans, batch grouping, 5,000-row ledger, retry/transaction probes).
- `tools/adversarial-check.sh` — passed, 113 tests (including a held-open fake FX request proving rapid repeats produce one outbound call).
- `tools/a11y-check.sh` — passed, all 60 press actions labelled.
- `git diff --check` — passed.
- `tools/store-check.sh` could not run because the SQLDelight/SQLite driver jars are not available in the sandbox cache. After bootstrapping Java from PyPI, the Gradle task was attempted but the wrapper could not download Gradle from `services.gradle.org` (outbound host restriction). The shared model/FX suites passed (112 tests); generated-store integration could not run here.

The unchecked items above are explicit follow-ups, not assumed-complete features. In particular, list virtualization, published hosting cache headers, real-device performance, and RUM require either UI/device profiling or access to the deployed host.
