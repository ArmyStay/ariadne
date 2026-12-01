# The store, measured

A review of `:core:store` — the schema, the queries and the repository layer — and the
changes that came out of it. Every number below was produced by replaying this
repository's own migrations into SQLite 3.40.1 and timing them; none of them are
estimated, and the method is at the end so it can be repeated.

Two things this document is not. It is not a benchmark of the app: measurements here are
plain SQLite through Python's driver, without SQLDelight's mapping in the middle, so they
compare query shapes to each other, not to a wall clock on a phone. And it is not a list
of everything that could be faster. Several plausible improvements were tried, measured,
found to change nothing and dropped — those are written down too, because the next person
to have the same idea deserves to know it was already had.

---

## 1. What the schema is asked to do

Nine tables, four of which matter for performance:

| table | rows per trip (measured shape) | read | written |
|---|---|---|---|
| `capture` | 1,500 over 14 days | whole trip, per day, open queue, per trip-day | every capture, several times |
| `recordLine` | 10–40 | whole trip, append | one per review action |
| `travellerEntry` | 0–200 | per trip | batch on add |
| `dayCard` | one per day (14–90) | per trip | on close/reopen |
| `rate` | ~20 | all | on fetch |

The schema itself is sound: `capture` is wide and denormalised in exactly the way a local
record should be, money is integer minor units, days are ISO strings that sort
lexicographically, and nothing is joined at read time that could have been stored. The
problems were all in *how* it was read, not in what it holds.

## 2. The repository layer was the expensive part

### 2.1 Reads done twice, then thrown away

`capturesForDay` is what the day screen calls. It read the **entire trip**, filtered it in
Kotlin, and — because `evaluated(tripId)` appeared twice in one expression — did the whole
read twice:

```kotlin
// before
evaluated(tripId).filter { it.localDate == day }
// where evaluated() reads the trip row AND every capture of the trip
```

Against a 1,500-capture trip that is **10.5 ms per call** to render one day. Asking the
database for the day it actually wants is **0.37 ms** — a 28× difference on the same
data, with the same numbers on screen, because the day read is still passed through the
same integrity evaluator as the record view. What changed is the number of rows that leave
SQLite, not what the app decides about them.

`categoryTotals` had the same shape in smaller form: `trip(id)` and `evaluated(id)` each
read the trip row, so the Stats screen read the same row twice per call.

### 2.2 A lookup inside a filter predicate

`openCaptures()` — every capture still asking for something — was:

```kotlin
q.selectTrips().executeAsList()
    .flatMap { evaluated(it.id) }                                  // all captures of every trip
    .filter { it.state.isOpen && q.selectTripById(it.tripId)… != CLOSED }  // a query per row
```

Three trips of a hundred captures each came to **310 statements**, measured with SQLite's
trace callback. The closed-trip question was asked once per *capture* rather than once per
*trip*, and every trip was read twice on the way. Excluding closed trips first, evaluating
each trip once and holding the open ids in a set does the same work in **7 statements** —
the same result, in the same order, for a twenty-fourth of the round trips.

`findById` was 3–4 statements per call for the same reason: it reads the row, then
re-evaluates the whole trip to find the one row again. It is left alone for now — it is
called from a detail screen, not a list — but it is noted here rather than silently fixed
so the shape is not mistaken for an accident.

### 2.3 Eight updates after every insert

Filing a capture was one `INSERT` followed by eight `UPDATE`s against the row it had just
written (`recordReimbursable`, `recordOcrQuality`, `recordCaptureEvidence`,
`recordCaptureReview`, `recordCapturePayment`, `recordCaptureRate`, `recordSettlement`,
`updateCaptureRetry`), because each of those columns is also set individually later in the
day and somebody wanted the `INSERT` to stay readable.

Every column is known at construction. The `INSERT` now writes all 26 of them: **one
statement instead of nine**, one index-maintenance pass instead of nine, on the one path a
person repeats dozens of times a day. The individual setters stay, unchanged, for the
after-the-fact edits they were written for. The archive-restore path had the same
nine-statement preamble per capture and now uses the same single insert.

### 2.4 An audit-line id that read the whole trail

Record-line ids were `"$tripId:$sequence"` where the sequence was
`selectRecordLines(tripId).size` — a full read of the trip's audit trail to compute a
`suspend` string. It was also a race: two appends computing the same count produce the
same primary key and the second one fails. It is now a `COUNT(*)` on an index, evaluated
inside the write lock, producing byte-identical ids — order on disk is unchanged, so
nothing already stored has to be rewritten.

### 2.5 Reads and writes that could interleave

This is the part that was not visible on screen and would have been the hardest to
diagnose later. Every guarded write follows the same shape:

```kotlin
if (!editable(id)) return          // statement 1: is the trip closed?
q.updateCaptureDetails(…)          // statement 2: write
```

Nothing between the two statements is ordered. Two coroutines on `Dispatchers.IO` — the
capture queue, the extraction worker and the UI all write from the same process — can both
pass statement 1, and the second write wins. The same applies to `insert()`
(`check(phase == ACTIVE)` then insert), `updateTrip`, `closeDay`, `reopenDay`,
`setPayment`, `addTraveller`, `recordRetry` and the rest.

SQLite serialises the two *writes*; it cannot take back the decision that preceded them.
So every mutating method now takes a per-store `Mutex` around the check and the write
together (`withWriteLock`). This is not multi-process defence — the store is a
process-wide singleton per target — it is single-process defence, which is where the
concurrency actually is.

`transitionTrip` was the one place that looked protected and was not: it had a real
transaction (so a crash could not leave a half-settlement), but two callers could still
both read the pre-write phase, both be told `CLOSED` is legal, and both write — the second
overwriting the first's settlement rows and appending a second audit line for a transition
that had already happened. It keeps its transaction and gains the lock.

**Deadlock note.** `Mutex` is not reentrant, so no locked method may call another one.
The nesting here is exactly one level: the locked bodies call `editable()`, `evaluated()`
and the generated queries, and nothing else on this class. That invariant is the thing to
check before adding a method — a helper that takes `withWriteLock` and is called from a
locked body freezes that path, and it does so only when two callers overlap, which is the
worst possible way to find out.

## 3. Indexes: one added, one dropped, three rejected

`EXPLAIN QUERY PLAN` over a 1,500-capture trip and a 20,000-capture one, before and after:

| query | plan before | plan after |
|---|---|---|
| `selectCapturesForTrip` (behind `evaluated()`) | `capture_trip_day` + **TEMP B-TREE ORDER BY** | `capture_trip_created`, no sort |
| `capturesForDay` | `capture_trip_day` + TEMP B-TREE | `capture_trip_day`, ordered |
| `selectOpenCaptures` | `capture_state` + TEMP B-TREE | `capture_state_created` + TEMP B-TREE (unchanged in practice) |
| `selectNextExtraction` | MULTI-INDEX OR + **LIST SUBQUERY SCAN trip** + TEMP B-TREE | unchanged (see below) |
| `dayCards`, `recordLines`, `selectRate` | already index-ordered | unchanged |

Note what the open-queue row is *not* saying: removing that sort was §2.2's work (one read
per trip instead of one per capture), not an index's — two candidate indexes were tried and
neither changed the plan. The index change in that row is only the redundant one going
away.

- **Added** `capture_trip_created (tripId, createdAt)` (12.sqm). This is the single
  hottest read in the app — `evaluated()` is behind the day stack, the record, the trip
  total, Stats and integrity review — and it sorted a temporary B-tree on every call,
  because the only index on those columns had `localDate` in the middle.
- **Dropped** `capture_state (state)` (12.sqm). `capture_state_created (state, createdAt)`
  from 9.sqm has it as a leftmost prefix, so nothing could ever prefer it. Verified:
  the plans are identical without it, and an index is a row written on every capture.
- **Tried and rejected**, because measurement said no:
  - `capture(tripId, state, localDate, createdAt)` for `confirmedForTrip` — planner kept
    `capture_trip_day`, 3.7 ms either way.
  - a partial index on `createdAt` for the open queue — 14.5 ms with, 17.1 ms without
    against 20,000 rows, inside noise; the sort is over a handful of open rows, not the
    table.
  - `capture_merchant` matched no query in `Ariadne.sq` at all. It is left in place: a
    migration that drops an index cannot be undone by a later one adding it back with the
    same meaning, and it is the one index that is plausibly for a future merchant-history
    query. It costs a row write; that is noted, not hidden.

`selectNextExtraction` still has a `LIST SUBQUERY` scan of `trip` and a `MULTI-INDEX OR`.
That is correct for a queue head read once per extraction cycle over a table with a
handful of trips, and rewriting it to a join for a plan that is already 1.2 ms would be
churn. It is written down so that the next reader knows it was seen.

## 4. Connections: the pragmas that were never set

`grep -rn "journal_mode\|busy_timeout\|foreign_keys\|synchronous"` over the tree returned
nothing outside this change. Four consequences, one of which is platform-specific:

- **Journal mode.** Android's `SQLiteOpenHelper` enables WAL for us; the desktop
  `JdbcSqliteDriver` uses SQLite's default `delete`, where a write takes an exclusive lock
  on the whole file. On desktop, which runs the extraction worker in the same process as
  the UI, a day screen redrawing during a save waited for the save.
  `journal_mode = WAL` is a property of the *file*, so setting it once sets it for good.
- **Busy timeout.** With none, a lock held for a millisecond is reported as a failure
  rather than waited out — and the app's answer to a failed write is a retry later, which
  is the database's job done badly. 5 s.
- **Foreign keys.** SQLite ignores `REFERENCES … ON DELETE CASCADE` unless asked, per
  connection. Every foreign key in this schema was decorative: deleting a trip did not
  cascade to captures, day cards or audit lines. It works today only because `deleteTrip`
  deletes each table by hand — correct until the next table is added, which has already
  happened twice (`traveller`, `recordLine`). Turning enforcement on makes the declaration
  the thing that decides.
- **`synchronous = NORMAL`** under WAL: durable against a process crash, can lose the last
  commits only on a power cut. For a locally-kept record that is the right side of the
  trade against an fsync per capture.

These live in `tuneForLocalRecord()` (`Pragmas.kt`) and are applied by `openOrMigrate` on
Android and desktop, and directly on iOS — because on iOS the `NativeSqliteDriver` runs
its own create/migrate at construction and has already decided the file's shape before a
caller can see it. That asymmetry is real and was previously undocumented.

## 5. What was deliberately not changed

- **`changes` / `changeFlow()`**: declared on the store and on `InMemoryStore`, consumed
  nowhere. `AppModel` refreshes explicitly from ~20 `refreshDay(...)` call sites, which is
  the design that actually shipped. Dead API is a liability — it invites a future screen
  to rely on a flow nothing emits to — but removing it is a UI-layer change, and this
  review is scoped to the store. Flagged, not deleted.
- **`trip.phase != 'CLOSED'` as a subquery in ~12 statements**: each guarded write
  re-checks the trip's phase in SQL. That is a correctness feature (the guard has to be in
  the same statement as the write or it is not a guard) and it costs an index seek on a
  few rows. Denormalising the phase onto `capture` would remove the seek and add a whole
  class of staleness bugs. No.
- **`findById`'s 3–4 statements**: measured, bounded, called from a detail screen. Written
  down above; not worth the risk of a behaviour change to save two index seeks.
- **Statement batching in the archive importer**: it already runs inside one transaction,
  which is what matters. Batching further would change SQLDelight's generated API for a
  once-per-restore path.

## 6. How this was measured, so it can be re-measured

No Gradle, no SDK, no device in the environment this was written in — deliberately, so the
numbers are about SQL shapes and not about a particular machine's Thermals. The method:

```bash
# 1. Replay the migrations in numeric order into a throwaway SQLite.
python3 - <<'PY'
import sqlite3, glob, os
db = sqlite3.connect(":memory:")
for f in sorted(glob.glob("core/store/src/commonMain/sqldelight/com/ariadne/store/db/*.sqm"),
                key=lambda p: int(os.path.basename(p).split('.')[0])):
    db.executescript("\n".join(l for l in open(f).read().splitlines()
                               if not l.strip().startswith("--")))
PY
# 2. Fill it with a realistic trip (1,500 captures / 14 days, or 20,000 for scale).
# 3. EXPLAIN QUERY PLAN <statement>            — which index, and in what order.
# 4. Time it in a loop                          — ratios, not absolute ms.
# 5. db.set_trace_callback(counter)             — statement counts, for the N+1 shapes.
```

`tools/store-check.sh` is the real proof — it generates the interface from this schema and
drives a real store over a real file — but it needs the SQLDelight jars and a network the
sandbox did not have. **The queries in this document were validated with `python3 sqlite3`,
which is the same engine, not with the Gradle build.** Where that matters it is said so.

A `PRAGMA user_version` note for whoever runs the store-check next: `12.sqm` adds an index
and drops one. Both are inside `BEGIN`/`COMMIT` on every driver, so a crash cannot leave
the schema between them.
