package com.ariadne.store

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The connection settings, asserted as statements rather than as behaviour.
 *
 * A pragma cannot be observed from a fake driver — only the statement that sets it can —
 * so that is what these tests check. It is worth doing even though it looks like asserting
 * on an implementation detail, because the failure mode is silence: no pragma, no error,
 * just a desktop build where every write blocks every read and a schema whose foreign keys
 * have never once cascaded.
 */
class PragmaTest {

    @Test
    fun everySettingThatWasNeverSetIsSetExactlyOnce() {
        val driver = ScriptedDriver(userVersion = 0, tables = emptySet())

        driver.tuneForLocalRecord()

        val statements = driver.executed.map { it.trim() }
        assertEquals(listOf(
            "PRAGMA journal_mode = WAL",
            "PRAGMA busy_timeout = 5000",
            "PRAGMA foreign_keys = ON",
            "PRAGMA synchronous = NORMAL",
            "PRAGMA cache_size = -8000",
        ), statements)
    }

    @Test
    fun aDriverThatRefusesAPragmaDoesNotStopTheAppFromOpening() {
        // Some platforms have already fixed these settings and some test drivers reject
        // them outright. The failure mode of a missing pragma is the behaviour we had
        // before this function existed, which is survivable; a crash on launch is not.
        val refusing = object : SqlDriver by ScriptedDriver(userVersion = 0, tables = emptySet()) {
            override fun execute(
                identifier: Int?,
                sql: String,
                parameters: Int,
                binders: (SqlPreparedStatement.() -> Unit)?,
            ): QueryResult<Long> = throw IllegalStateException("this driver has no such pragma")
        }

        refusing.tuneForLocalRecord()
    }

    @Test
    fun theConnectionIsTunedBeforeTheSchemaIsInspected() {
        // Order matters: `migrate` runs dozens of ALTERs, and without a busy timeout a
        // reader on another connection turns any of them into an immediate failure.
        val driver = ScriptedDriver(userVersion = 0, tables = emptySet())

        openOrMigrate(driver, ScriptedSchema(11))

        val firstProbe = driver.executed.indexOfFirst { it.startsWith("PRAGMA user_version") }
        val lastTune = driver.executed.indexOfLast { it.startsWith("PRAGMA journal_mode") || it.startsWith("PRAGMA busy_timeout") }
        assertTrue(lastTune in 0 until firstProbe, "pragmas first, probes after: ${driver.executed.take(firstProbe + 1)}")
    }

    /**
     * The generated schema, delegated to rather than re-implemented.
     *
     * The version is the only thing these assertions need to control, and every other
     * member — including ones the runtime adds later — comes from the real schema.
     */
    private class ScriptedSchema(override val version: Long = 11) :
        app.cash.sqldelight.db.SqlSchema<QueryResult.Value<Unit>> by com.ariadne.store.db.AriadneDb.Schema
}
