package com.ariadne.android

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.cash.sqldelight.db.QueryResult
import com.ariadne.store.db.AriadneDb
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Exercises SQLiteOpenHelper's real onCreate/onUpgrade paths, not just a JDBC driver. */
@RunWith(AndroidJUnit4::class)
class AndroidDatabaseMigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val name = "migration-instrumented.db"

    @After
    fun cleanUp() { context.deleteDatabase(name) }

    @Test
    fun unversionedDatabaseIsUpgradedWithoutLosingTrip() = checkUpgrade(0)

    @Test
    fun baselineVersionIsUpgradedWithoutLosingTrip() = checkUpgrade(1)

    @Test
    fun integrityAndPaymentSurviveReopen() = kotlinx.coroutines.runBlocking {
        context.deleteDatabase(name)
        val day = com.ariadne.model.LocalDay.of(2026, 11, 24)
        val usd = com.ariadne.model.CurrencyCode.of("USD")
        val trip = com.ariadne.model.Trip("t", "Trip", day, day, usd, usd,
            receiptRequiredCategories = com.ariadne.model.ReceiptPolicy.newTripDefaults)
        var driver = openAndroidDatabase(context, name)
        var store = com.ariadne.store.AriadneStore(driver)
        try {
            store.createTrip(trip)
            val a = com.ariadne.model.Capture("a", "t", day, "a.jpg", 1,
                state = com.ariadne.model.CaptureState.CONFIRMED, amountMinor = 4500, currency = usd,
                merchant = "Blue Cafe", photoPresent = true, photoHash = Long.MIN_VALUE)
            store.insert(a)
            store.insert(a.copy(id = "b", createdAt = 2, photoPath = "b.jpg"))
            assertTrue(store.findById("b")!!.integrityIssues.isNotEmpty())
            store.reviewIntegrity("b", com.ariadne.model.CaptureIntegrity.reviewKey(store.findById("b")!!))
            store.setPayment("t", "b", com.ariadne.model.PaymentMethod.CARD)
            driver.close()
            driver = openAndroidDatabase(context, name)
            store = com.ariadne.store.AriadneStore(driver)
            val restored = store.findById("b")!!
            assertEquals(Long.MIN_VALUE, restored.photoHash)
            assertTrue(restored.photoPresent)
            assertTrue(restored.integrityIssues.isEmpty())
            assertEquals(com.ariadne.model.PaymentMethod.CARD, restored.paymentMethod)
            assertEquals(com.ariadne.model.PaymentMethod.CARD, store.trip("t")!!.lastPaymentMethod)
            assertEquals(com.ariadne.model.ReceiptPolicy.newTripDefaults, store.trip("t")!!.receiptRequiredCategories)
            assertEquals(9000L, store.categoryTotals("t").single().baseMinor)
        } finally { driver.close() }
    }

    @Test
    fun closingAndReopenAuditSurviveRestart() = kotlinx.coroutines.runBlocking {
        context.deleteDatabase(name)
        val day = com.ariadne.model.LocalDay.of(2026, 11, 24)
        val usd = com.ariadne.model.CurrencyCode.of("USD")
        var driver = openAndroidDatabase(context, name)
        var store = com.ariadne.store.AriadneStore(driver)
        try {
            store.createTrip(com.ariadne.model.Trip("t", "Trip", day, day, usd, usd))
            store.insert(com.ariadne.model.Capture("r", "t", day, "receipt.jpg", 1,
                state = com.ariadne.model.CaptureState.NEEDS_AMOUNT, amountMinor = 4500, currency = usd))
            store.setReimbursable("r", true)
            assertTrue(store.transitionTrip("t", com.ariadne.model.TripEvent.BEGIN_CLOSE, 10) is com.ariadne.model.TripTransition.Accepted)
            assertTrue(store.transitionTrip("t", com.ariadne.model.TripEvent.FINISH_SETTLED, 11) is com.ariadne.model.TripTransition.Refused)
            store.transitionTrip("t", com.ariadne.model.TripEvent.FINISH_UNSETTLED, 12)
            driver.close()
            driver = openAndroidDatabase(context, name)
            store = com.ariadne.store.AriadneStore(driver)
            assertTrue(store.trip("t")!!.isClosed)
            assertTrue(store.findById("r")!!.unsettled)
            assertEquals(true, store.findById("r")!!.reimbursable)
            store.updateDetails("r", 999, "USD", "Changed", false, 13)
            assertEquals(4500L, store.findById("r")!!.amountMinor)
            assertTrue(store.openCaptures().isEmpty())
            store.transitionTrip("t", com.ariadne.model.TripEvent.REOPEN, 20, "Missing taxi receipt")
            store.transitionTrip("t", com.ariadne.model.TripEvent.REOPEN, 20, "Missing taxi receipt")
            driver.close()
            driver = openAndroidDatabase(context, name)
            store = com.ariadne.store.AriadneStore(driver)
            assertTrue(store.trip("t")!!.acceptsCaptures)
            val audit = store.recordLines("t").filter { it.kind == "REOPEN" }
            assertEquals(1, audit.size)
            assertEquals(20L, audit.single().at)
            assertEquals("Missing taxi receipt", audit.single().reason)
        } finally { driver.close() }
    }

    private fun checkUpgrade(version: Int) {
        context.deleteDatabase(name)
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            // The database belongs to the target app; the baseline fixture is
            // packaged in androidTest's separate APK, not the target app's assets.
            val assets = InstrumentationRegistry.getInstrumentation().context.assets
            val sql = assets.open("migration/baseline-v1.sql").bufferedReader().use { it.readText() }
            // The fixture's comments contain semicolons, so discard comments first.
            val statements = sql.lineSequence().filterNot { it.trimStart().startsWith("--") }
                .joinToString("\n").split(';')
            statements.map { it.trim() }.filter { it.isNotEmpty() }.forEach(db::execSQL)
            db.execSQL("INSERT INTO trip (id,name,startDate,endDate,baseCurrency,homeCurrency) VALUES ('kept','Kept','2026-11-01','2026-11-02','INR','INR')")
            db.execSQL("INSERT INTO capture (id,tripId,localDate,photoPath,createdAt,state,amountMinor,currency,merchant) VALUES ('receipt','kept','2026-11-01','photo.jpg',123,'CONFIRMED',1250,'INR','Tea')")
            db.execSQL("INSERT INTO dayCard (id,tripId,localDate,closedAt) VALUES ('day','kept','2026-11-01',456)")
            db.version = version
        }
        repeat(2) {
            val driver = openAndroidDatabase(context, name)
            try {
                val nameFromDb = driver.executeQuery(null, "SELECT name FROM trip WHERE id = 'kept'", { cursor ->
                    QueryResult.Value(if (cursor.next().value) cursor.getString(0) else null)
                }, 0).value
                assertEquals("Kept", nameFromDb)
                val capture = driver.executeQuery(null, "SELECT photoPath, amountMinor, merchant FROM capture WHERE id = 'receipt'", { cursor ->
                    QueryResult.Value(if (cursor.next().value) listOf(cursor.getString(0), cursor.getLong(1).toString(), cursor.getString(2)) else emptyList())
                }, 0).value
                assertEquals(listOf("photo.jpg", "1250", "Tea"), capture)
                val closedAt = driver.executeQuery(null, "SELECT closedAt FROM dayCard WHERE id = 'day'", { cursor ->
                    QueryResult.Value(if (cursor.next().value) cursor.getLong(0) else null)
                }, 0).value
                assertEquals(456L, closedAt)
                val columns = driver.executeQuery(null, "PRAGMA table_info(capture)", { cursor ->
                    val found = mutableListOf<String>()
                    while (cursor.next().value) cursor.getString(1)?.let(found::add)
                    QueryResult.Value(found)
                }, 0).value
                assertTrue(columns.contains("category"))
                assertTrue(columns.containsAll(listOf("photoHash", "photoPresent", "integrityReview", "paymentMethod")))
                val legacyPolicy = driver.executeQuery(null, "SELECT receiptRequiredCategories,lastPaymentMethod FROM trip WHERE id = 'kept'", { cursor ->
                    QueryResult.Value(if (cursor.next().value) listOf(cursor.getString(0), cursor.getString(1)) else emptyList())
                }, 0).value
                assertEquals(listOf("", null), legacyPolicy)
                val actualVersion = driver.executeQuery(null, "PRAGMA user_version", { cursor ->
                    QueryResult.Value(if (cursor.next().value) cursor.getLong(0) else null)
                }, 0).value
                assertEquals(AriadneDb.Schema.version.toLong(), actualVersion)
            } finally {
                driver.close()
            }
        }
    }
}
