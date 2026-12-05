# Ariadne — 300 words

Ariadne lets two people carry the same trip plan between phones without a server: one reads a code, the other types it.

Like PayFlo, it starts with receipts; my question is what two travellers can share without sharing ownership of their records. A sixteen-character payload carries dates, currency and budget. Each phone keeps a copy, not a live link. When a day closes, a longer code carries its figures back. Those figures sit beside mine, attributed to their traveller, never merged into my entries. Photographs and private notes stay out of the handoff.

That boundary matters more to me than another automatic total. A chai in Kerala and replacement sandals in Seoul are easy to photograph and easy to forget. Ariadne lets the amount wait until evening. No amount is a valid state, not an error that blocks saving the memory.

Kotlin Multiplatform keeps the handoff codec, money arithmetic, queue transitions and Compose interface in one implementation across Android, iOS, desktop and Wasm. Native bridges handle cameras, pickers and local speech where available. I chose this separation so a platform adapter cannot quietly invent different financial rules. Money uses Long minor units; shared round-trip tests exercise the codes. I also made documentation testable: a check rejects nonexistent routes, missing hooks and permission claims that disagree with the Android manifest.

I used AI assistance for implementation, debugging and review; the agent sessions are credited in the README. That assistance does not turn a build into hardware evidence. The README distinguishes compiled bindings, simulator checks and the camera, glasses and notification behavior still needing device tests.

The repository's first commits are dated November 24, 2026, after the contest opened on September 16. My aim is a trip record people can exchange deliberately, without an account, a backend or a silent rewrite of what somebody else kept.
