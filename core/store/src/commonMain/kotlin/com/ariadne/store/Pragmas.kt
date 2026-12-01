package com.ariadne.store

import app.cash.sqldelight.db.SqlDriver

/**
 * The pragmas that decide whether two writes, or a write and a read, can collide.
 *
 * None of these were set anywhere in this app, and the consequence differs by platform
 * in a way that is easy to miss because Android hides it:
 *
 * - **Journal mode.** Android's `SQLiteOpenHelper` turns on write-ahead logging for us,
 *   so on a phone a reader is never blocked by a writer. The desktop driver
 *   (`JdbcSqliteDriver`) opens the file with SQLite's default, which is `delete`: a write
 *   takes an exclusive lock on the whole database, and a day screen redrawing while the
 *   extraction worker saves a capture waits for it. The desktop build also runs the
 *   extraction worker and the UI in one process, so this is the platform where the wait
 *   was actually visible. `journal_mode` is a property of the file, not the connection, so
 *   setting it here means it is set once and stays set.
 *
 * - **Busy timeout.** With no timeout, a lock held for a millisecond is reported as a
 *   failure instead of waited out. Anything that catches that as "the write failed" and
 *   retries later is doing the database's job badly. Five seconds is longer than any
 *   single write this app makes and shorter than a person's patience.
 *
 * - **Foreign keys.** SQLite does not enforce `REFERENCES ... ON DELETE CASCADE` unless
 *   asked, per connection. Every foreign key in this schema was decorative: deleting a
 *   trip did not cascade to its captures, day cards or audit lines, and the store only
 *   got away with it because `deleteTrip` deletes each table by hand and happens to be
 *   right. A hand-written cascade is correct only until a new table is added — which has
 *   already happened twice (traveller, recordLine). Turning enforcement on makes the
 *   schema's own declaration the thing that decides.
 *
 * - **Synchronous.** `NORMAL` in WAL mode is the standard trade: it is durable against
 *   a process crash and can lose the last commits only on a power cut, which for a
 *   locally-kept travel record is the right side of the trade against an fsync per
 *   capture.
 *
 * Every call is best-effort. A driver that refuses a pragma (an in-memory test driver,
 * a platform that has already fixed the setting) must not stop the app from opening, and
 * the failure mode of a missing pragma is the behaviour we had before this function
 * existed.
 */
public fun SqlDriver.tuneForLocalRecord() {
    runCatching { execute(identifier = null, sql = "PRAGMA journal_mode = WAL", parameters = 0) }
    runCatching { execute(identifier = null, sql = "PRAGMA busy_timeout = 5000", parameters = 0) }
    runCatching { execute(identifier = null, sql = "PRAGMA foreign_keys = ON", parameters = 0) }
    runCatching { execute(identifier = null, sql = "PRAGMA synchronous = NORMAL", parameters = 0) }
    // Not a durability setting: it is what makes a large archive import tolerable. The
    // restore path writes every capture of every trip inside one transaction, and the
    // default 2 MB page cache evicts constantly on a trip archive of any size.
    runCatching { execute(identifier = null, sql = "PRAGMA cache_size = -8000", parameters = 0) }
}
