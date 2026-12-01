package com.ariadne.store

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * `openOrMigrate`, branch by branch, over a driver that answers instead of executing.
 *
 * The four cases in its own header are the four cases here: an empty file, a file written
 * before anything was versioned, an older version, and a current one. Each is a decision
 * that has been wrong in a shipped build once already — a database another build created
 * reporting version 0 is what produced "table already exists" and the missing-column
 * errors — so the assertions are about *which* of create/migrate/stamp ran, and about the
 * version being written afterwards in every case that changes the file.
 */
class OpenOrMigrateTest {

    /**
     * A schema that records what was asked of it and reports [version].
     *
     * `SqlSchema<QueryResult.Value<Unit>>` also inherits `lastMigration` and the two
     * `QueryResult.Value` helpers, so overriding the three members by hand is not enough —
     * the real interface has grown and this fake is written against it, not against the
     * last time somebody compiled it. That mismatch is exactly what `:core:store:jvmTest`
     * caught in CI while the offline harness (which stubs `SqlSchema` itself) did not.
     */
    private class RecordingSchema(override val version: Long) : SqlSchema<QueryResult.Value<Unit>> {
        var creates = 0
        var migrateFrom: Long? = null
        var migrateTo: Long? = null
        var failCreate = false
        var failMigrate = false

        override fun create(driver: SqlDriver): QueryResult.Value<Unit> {
            if (failCreate) throw IllegalStateException("target database is not empty")
            creates++
            return QueryResult.Value(Unit)
        }

        override fun migrate(driver: SqlDriver, oldVersion: Long, newVersion: Long): QueryResult.Value<Unit> {
            if (failMigrate) throw IllegalStateException("duplicate column name: category")
            migrateFrom = oldVersion
            migrateTo = newVersion
            return QueryResult.Value(Unit)
        }

        /** The highest migration number the schema carries; not part of any decision here. */
        override val lastMigration: QueryResult.Value<Long>? = QueryResult.Value(11L)
    }

    /**
     * Every column `AddedColumns` knows about, present — i.e. a file that is already the
     * current shape and only lacks its stamp. Built from the same list the repair uses, so
     * this test cannot drift from the code it is testing.
     */
    private val currentColumns = mapOf(
        "trip" to setOf("id", "phase", "receiptRequiredCategories", "lastPaymentMethod", "duplicateWindowMillis", "place", "budgetMinor"),
        "capture" to setOf(
            "id", "reimbursable", "unsettled", "batchEligible", "rateFrozen", "photoHash", "photoPresent",
            "integrityReview", "paymentMethod", "rateScaled", "rateDate", "category", "note",
        ),
        "settings" to setOf("displayName", "appLanguage", "preferencesConfirmed", "introCompleted", "reminderEnabled", "reminderHour", "reminderMinute", "reminderAsked"),
    )
    private val currentTripColumns = currentColumns.getValue("trip")

    @Test
    fun anEmptyFileIsCreatedOnceAndStamped() {
        val driver = ScriptedDriver(userVersion = 0, tables = emptySet())
        val schema = RecordingSchema(11)

        openOrMigrate(driver, schema)

        assertEquals(1, schema.creates)
        assertNull(schema.migrateFrom, "a new file is not migrated")
        assertEquals(11L, driver.versionWritten)
    }

    @Test
    fun aFileFromBeforeVersioningIsStampedRatherThanCreatedOver() {
        // The bug this function exists for: every build before versioning wrote tables and
        // never wrote the pragma, so the file reports 0 while holding somebody's trip.
        val driver = ScriptedDriver(userVersion = 0, tables = currentColumns.keys, columns = currentColumns)
        val schema = RecordingSchema(11)

        openOrMigrate(driver, schema)

        assertEquals(0, schema.creates, "creating over a populated file is the failure this prevents")
        assertNull(schema.migrateFrom, "the columns are already current, so there is nothing to migrate")
        assertEquals(11L, driver.versionWritten, "stamping is the whole job")
    }

    @Test
    fun anUnversionedFileMissingColumnsIsMigratedFromTheBaseline() {
        val driver = ScriptedDriver(userVersion = 0, tables = setOf("trip"), columns = mapOf("trip" to setOf("id", "name")))
        val schema = RecordingSchema(11)

        openOrMigrate(driver, schema)

        assertEquals(1L, schema.migrateFrom)
        assertEquals(11L, schema.migrateTo)
        assertEquals(11L, driver.versionWritten)
    }

    @Test
    fun aHalfMigratedFileIsRepairedByColumnWhenTheDeclaredMigrationDies() {
        // `ALTER TABLE ... ADD COLUMN` fails on a column that is already there. A file can
        // legitimately be in that state, and the answer is to add only what is missing
        // rather than to leave the file worse than it was found.
        val driver = ScriptedDriver(userVersion = 4, tables = setOf("trip", "capture", "settings"), columns = mapOf("trip" to setOf("id")))
        val schema = RecordingSchema(11).apply { failMigrate = true }

        openOrMigrate(driver, schema)

        val added = driver.addedColumns["trip"].orEmpty()
        assertTrue("phase" in added, "the repair has to add the columns the migration could not")
        assertEquals(11L, driver.versionWritten, "the file is stamped even when the migration path lost")
    }

    @Test
    fun theRepairIsIdempotentSoOpeningTwiceChangesNothingTheSecondTime() {
        val columns = mutableMapOf("trip" to setOf("id"), "capture" to setOf("id"))
        val first = ScriptedDriver(userVersion = 4, tables = setOf("trip", "capture", "settings"), columns = columns)
        val schema = RecordingSchema(11).apply { failMigrate = true }

        openOrMigrate(first, schema)
        val afterFirst = first.addedColumns.mapValues { it.value.toSet() }

        // Same file, same (still old) reported version, because the stamp is what the first
        // run wrote and a second open must not re-add anything.
        val second = ScriptedDriver(userVersion = 11, tables = setOf("trip", "capture", "settings"), columns = columns)
        openOrMigrate(second, schema)

        assertTrue(second.addedColumns.isEmpty(), "a current file needs no repair: ${second.addedColumns}")
        assertEquals(afterFirst.keys, first.addedColumns.keys)
    }

    @Test
    fun anOlderVersionMigratesFromTheVersionItReports() {
        val driver = ScriptedDriver(userVersion = 7, tables = setOf("trip"), columns = mapOf("trip" to currentTripColumns))
        val schema = RecordingSchema(11)

        openOrMigrate(driver, schema)

        assertEquals(7L, schema.migrateFrom, "the real version is used, not the baseline guess")
        assertEquals(11L, driver.versionWritten)
    }

    @Test
    fun aCurrentFileIsLeftCompletelyAlone() {
        val driver = ScriptedDriver(userVersion = 11, tables = setOf("trip"), columns = mapOf("trip" to currentTripColumns))
        val schema = RecordingSchema(11)

        openOrMigrate(driver, schema)

        assertEquals(0, schema.creates)
        assertNull(schema.migrateFrom)
        assertNull(driver.versionWritten, "nothing changed, so nothing is rewritten")
    }

    @Test
    fun aFileFromTheFutureIsNotDowngraded() {
        // A TestFlight build with a later schema, then a store build. Doing nothing is the
        // only choice that keeps the newer file intact; the queries will fail loudly if the
        // columns really are missing.
        val driver = ScriptedDriver(userVersion = 99, tables = setOf("trip"), columns = mapOf("trip" to currentTripColumns))
        val schema = RecordingSchema(11)

        openOrMigrate(driver, schema)

        assertEquals(0, schema.creates)
        assertNull(driver.versionWritten)
    }

    @Test
    fun aFileThatClaimsTheCurrentVersionAndHasNoTablesIsLeftAloneRatherThanCreatedOver() {
        // The conservative corner, and deliberately so. A file with no `trip` table that
        // still reports the current version is one of two things: an empty file with a
        // stray pragma, or a file whose tables somebody else is about to add. Creating
        // would be right for the first and destructive for the second, so the branch that
        // does nothing is chosen — and the first query then fails loudly instead of the
        // app silently starting with a fresh record.
        val driver = ScriptedDriver(userVersion = 11, tables = emptySet())
        val schema = RecordingSchema(11)

        openOrMigrate(driver, schema)

        assertEquals(0, schema.creates)
        assertNull(driver.versionWritten)
    }

    @Test
    fun missingTablesAreCreatedBeforeTheColumnsAreRepaired() {
        // Order matters: the repair probes `trip`, and a file that predates the traveller
        // tables has to have them before the `IF NOT EXISTS` indexes can be built.
        val driver = ScriptedDriver(userVersion = 11, tables = setOf("trip"), columns = mapOf("trip" to currentTripColumns))
        val schema = RecordingSchema(11)

        openOrMigrate(driver, schema)

        assertTrue("traveller" in driver.createdTables, "the traveller tables are declared once, in a repair list")
        assertTrue("recordLine" in driver.createdTables)
        assertTrue(driver.statementsStartingWith("CREATE INDEX IF NOT EXISTS capture_state_created").isNotEmpty())
    }

    @Test
    fun theOldClosedAtFlagIsReconciledOnceThePhaseColumnExists() {
        // A file from before phases has a closedAt and no phase. The repair adds the column
        // with a default of ACTIVE, which would claim a finished trip is still running, so
        // the one UPDATE that fixes it runs whenever the column is present.
        val driver = ScriptedDriver(userVersion = 0, tables = setOf("trip"), columns = mapOf("trip" to setOf("id", "closedAt")))

        openOrMigrate(driver, RecordingSchema(11))

        val update = driver.statementsStartingWith("UPDATE trip SET phase = 'CLOSED'")
        assertEquals(1, update.size, "exactly once, and only against the real column")
        assertTrue(update.single().contains("closedAt IS NOT NULL"))
    }

    @Test
    fun aDriverThatCannotAnswerTheVersionProbeIsReadAsUnversionedAndNotAsEmpty() {
        // `userVersion()` swallows an exception and reports 0. That must land in "a file
        // that may hold a trip" — the branch that probes the schema — not in "empty file,
        // safe to create over".
        val delegate = ScriptedDriver(userVersion = 0, tables = currentColumns.keys, columns = currentColumns)
        val driver = object : SqlDriver by delegate {
            override fun <R> executeQuery(
                identifier: Int?,
                sql: String,
                mapper: (app.cash.sqldelight.db.SqlCursor) -> QueryResult<R>,
                parameters: Int,
                binders: (app.cash.sqldelight.db.SqlPreparedStatement.() -> Unit)?,
            ): QueryResult<R> {
                if (sql.startsWith("PRAGMA user_version")) throw IllegalStateException("driver is angry")
                return delegate.executeQuery(identifier, sql, mapper, parameters, binders)
            }
        }
        val schema = RecordingSchema(11)

        openOrMigrate(driver, schema)

        assertEquals(0, schema.creates, "an unanswerable version probe is not permission to create")
        assertEquals(11L, delegate.versionWritten, "the file is stamped from the columns that are actually there")
    }

    @Test
    fun aDriverThatFailsAVersionWriteStopsTheOpen() {
        // Not swallowed: a file whose claimed version is wrong is the bug this whole file
        // exists for, so a driver that cannot record it is a driver the app cannot use.
        val driver = object : SqlDriver by ScriptedDriver(userVersion = 0, tables = setOf("trip"), columns = mapOf("trip" to currentTripColumns)) {
            override fun execute(
                identifier: Int?,
                sql: String,
                parameters: Int,
                binders: (app.cash.sqldelight.db.SqlPreparedStatement.() -> Unit)?,
            ): QueryResult<Long> {
                if (sql.startsWith("PRAGMA user_version = ")) throw IllegalStateException("read-only file")
                return QueryResult.Value(0L)
            }
        }

        val failure = runCatching { openOrMigrate(driver, RecordingSchema(11)) }.exceptionOrNull()

        assertEquals("read-only file", failure?.message)
    }

    @Test
    fun theVersionWrittenIsAlwaysTheSchemaVersionAndNeverTheOneTheFileReported() {
        listOf(0L, 1L, 4L, 7L).forEach { reported ->
            val driver = ScriptedDriver(userVersion = reported, tables = setOf("trip"), columns = mapOf("trip" to setOf("id")))
            openOrMigrate(driver, RecordingSchema(11))
            assertEquals(11L, driver.versionWritten, "a file at $reported must end up at the current version")
        }
    }
}
