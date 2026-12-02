package com.ariadne.store

import app.cash.sqldelight.Query
import app.cash.sqldelight.Transacter
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement

/**
 * A driver that answers instead of executing, so `Open.kt` can be tested without a file.
 *
 * `openOrMigrate` is the piece of this module with the worst possible failure mode — get
 * it wrong and it either throws "table already exists" over a full database or leaves the
 * tables a version behind — and it is also the piece that is least testable, because the
 * decision is made from the *file*: a version pragma, whether `trip` exists, which columns
 * exist. A driver interface is the only seam there is, so the tests drive the decision
 * through one.
 *
 * It doubles as the mock layer for this module: the tests are written with `kotlin.test`
 * and this driver rather than with MockK, because `:core:store` is compiled for wasm and
 * iOS as well as the JVM and MockK's instrumentation does not reach those targets. Where a
 * mock would have been used to answer "was this called with these arguments", the fake
 * records the statement and the test asserts on the text, which is stricter — it pins the
 * SQL that runs, not just that something ran.
 *
 * It is deliberately not a SQL engine. A test that needed one would be testing SQLite;
 * this file exists to test the *branching* — which of create / stamp / migrate / nothing
 * runs, in what order, and what is written afterwards — plus the exact statements and
 * pragmas that reach the connection, which is what [executed] is for.
 */
class ScriptedDriver(
    private var userVersion: Long,
    private val tables: Set<String>,
    private val columns: Map<String, Set<String>> = emptyMap(),
    /** Statements that should throw, matched by substring — e.g. a migration that dies halfway. */
    private val failing: List<String> = emptyList(),
) : SqlDriver {

    /** Every statement in the order it was handed over, probes included. */
    val executed = mutableListOf<String>()
    var versionWritten: Long? = null
    var transactionDepth = 0

    fun statementsStartingWith(prefix: String): List<String> = executed.filter { it.startsWith(prefix) }

    private fun note(sql: String) {
        executed += sql
        if (failing.any { sql.contains(it) }) throw IllegalStateException("scripted failure: $sql")
    }

    /**
     * The mapper overload, which is now the only `executeQuery` on `SqlDriver`.
     *
     * SQLDelight 2.4.1's interface has one query method — the one that maps inside the
     * driver — and this fake used to declare a second, four-argument version "because
     * both exist". They did, in an older runtime. Against 2.4.1 that second declaration
     * overrides nothing, which is a compile error in `:core:store:compileTestKotlinJvm`
     * and is what kept the shared-tests job red.
     */
    override fun <R> executeQuery(
        identifier: Int?,
        sql: String,
        mapper: (SqlCursor) -> QueryResult<R>,
        parameters: Int,
        binders: (SqlPreparedStatement.() -> Unit)?,
    ): QueryResult<R> = mapper(cursor(sql))

    private fun cursor(sql: String): SqlCursor {
        executed += sql
        val rows = when {
            sql.startsWith("PRAGMA user_version") -> listOf(mapOf(0 to userVersion))
            // `hasTable` matches on `type = 'table' AND name = '<name>'`; the index probe in
            // `hasEveryCurrentColumn`'s neighbourhood must not be answered as a table.
            sql.contains("sqlite_master") -> {
                val name = Regex("name = '([^']*)'").find(sql)?.groupValues?.get(1)
                val isTable = !sql.contains("type = 'index'")
                listOf(mapOf(0 to if (isTable && name != null && name in tables) 1L else 0L))
            }
            sql.startsWith("PRAGMA table_info(") -> {
                val table = sql.substringAfter("table_info(").substringBefore(")")
                // Columns the repair path ADDed are present for every read after that.
                ((columns[table] ?: emptySet()) + (addedColumns[table] ?: emptySet()))
                    .map { name -> mapOf(1 to name) }
            }
            else -> emptyList()
        }
        return RowCursor(rows)
    }

    override fun execute(
        identifier: Int?,
        sql: String,
        parameters: Int,
        binders: (SqlPreparedStatement.() -> Unit)?,
    ): QueryResult<Long> {
        note(sql)
        if (sql.startsWith("PRAGMA user_version = ")) {
            versionWritten = sql.substringAfterLast('=').trim().toLong()
            userVersion = versionWritten!!
        }
        // A real ALTER/CREATE changes the file; the fake has to follow it or a repair path
        // that runs twice would look idempotent when it is not.
        Regex("CREATE TABLE IF NOT EXISTS (\\w+)").find(sql)?.let { match ->
            createdTables += match.groupValues[1]
        }
        Regex("ALTER TABLE (\\w+) ADD COLUMN (\\w+)").find(sql)?.let { match ->
            addedColumns[match.groupValues[1]] = (addedColumns[match.groupValues[1]] ?: emptySet()) + match.groupValues[2]
        }
        if (sql.startsWith("BEGIN")) transactionDepth++
        if (sql.startsWith("COMMIT") || sql.startsWith("ROLLBACK")) transactionDepth--
        return QueryResult.Value(1L)
    }

    val createdTables = mutableSetOf<String>()
    val addedColumns = mutableMapOf<String, Set<String>>()

    /**
     * A transaction that only counts depth.
     *
     * `Transacter.Transaction` is an **abstract class**, not an interface, and it lives on
     * `Transacter` rather than on `SqlDriver` — both of which this fake had wrong until
     * the 2.4.1 interface was read rather than remembered. `object : Interface` cannot
     * satisfy an abstract class that owns state, so this subclasses it. `close()` is the
     * only member of the class's hierarchy a driver has to honour; the hooks are already
     * implemented by the base.
     */
    override fun newTransaction(): QueryResult<Transacter.Transaction> = QueryResult.Value(
        object : Transacter.Transaction() {
            // The two abstract members the base leaves to a driver. Neither has anything
            // to do here: the fake has no connection to end and no parent to nest in.
            override val enclosingTransaction: Transacter.Transaction? get() = null
            override fun endTransaction(successful: Boolean): QueryResult<Unit> =
                QueryResult.AsyncValue { }
        },
    )

    override fun currentTransaction(): Transacter.Transaction? = null

    override fun addListener(vararg queryKeys: String, listener: Query.Listener) = Unit
    override fun removeListener(vararg queryKeys: String, listener: Query.Listener) = Unit
    override fun notifyListeners(vararg queryKeys: String) = Unit

    override fun close() = Unit

    private class RowCursor(private val rows: List<Map<Int, Any?>>) : SqlCursor {
        private var row = -1

        override fun next(): QueryResult<Boolean> {
            row++
            return QueryResult.Value(row < rows.size)
        }

        override fun getString(index: Int): String? = rows.getOrNull(row)?.get(index) as? String
        override fun getLong(index: Int): Long? = rows.getOrNull(row)?.get(index) as? Long
        override fun getDouble(index: Int): Double? = rows.getOrNull(row)?.get(index) as? Double
        override fun getBoolean(index: Int): Boolean? = rows.getOrNull(row)?.get(index) as? Boolean
        override fun getBytes(index: Int): ByteArray? = null
    }
}
