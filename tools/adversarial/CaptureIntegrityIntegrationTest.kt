package com.ariadne.audit

import com.ariadne.app.*
import com.ariadne.core.time.Clock
import com.ariadne.desktop.DesktopFiles
import com.ariadne.extract.ExtractionService
import com.ariadne.fx.*
import com.ariadne.model.*
import com.ariadne.queue.*
import com.ariadne.search.SearchIndex
import com.ariadne.store.InMemoryStore
import kotlinx.coroutines.*
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.test.*

class CaptureIntegrityIntegrationTest {
    private val day = LocalDay.of(2026, 11, 24)
    private val usd = CurrencyCode.of("USD")
    private val trip = Trip("t", "Trip", day, day.plusDays(4), usd, usd)
    private fun receipt(id: String, at: Long = 1) = Capture(id, "t", day, "$id.jpg", at,
        state = CaptureState.CONFIRMED, amountMinor = 4500, currency = usd, merchant = "Blue Cafe",
        photoPresent = true, photoHash = 0x5555555555555555)

    @Test fun totals_categories_and_queue_all_hold_a_duplicate_until_explicit_review() = runBlocking {
        val store = InMemoryStore(); store.createTrip(trip)
        store.insert(receipt("a")); store.insert(receipt("b", 2).copy(state = CaptureState.NEEDS_CONFIRMATION))
        val outbox = Outbox(store) { 100 }
        assertNull(outbox.apply("b", QueueEvent.Confirmed))
        assertEquals(4500L, Tally(FxTable(emptyList()), usd).total(store.capturesForTrip("t")).baseTotal.minorUnits)
        assertEquals(4500L, store.categoryTotals("t").single().baseMinor)
        assertEquals(4500L, CategoryTotals.of(store.capturesForTrip("t"), FxTable(emptyList()), usd).single().baseMinor)
        outbox.editCapture("b", confirm = true) { }
        assertEquals(CaptureState.NEEDS_CONFIRMATION, store.findById("b")?.state)
        store.reviewIntegrity("b", CaptureIntegrity.reviewKey(store.findById("b")!!))
        outbox.editCapture("b", confirm = true) { }
        assertEquals(9000L, Tally(FxTable(emptyList()), usd).total(store.capturesForTrip("t")).baseTotal.minorUnits)
        assertTrue(store.findById("b")!!.photoPresent, "Review never deletes the second frame")
    }

    @Test fun receipt_policy_is_opt_in_on_old_trips_and_review_cannot_override_it() = runBlocking {
        val store = InMemoryStore(); store.createTrip(trip)
        val manual = receipt("a").copy(photoPath = "", photoPresent = false, photoHash = null, category = Category.Tickets)
        store.insert(manual)
        assertTrue(store.findById("a")!!.countsTowardTotal)
        store.updateTrip(trip.copy(receiptRequiredCategories = ReceiptPolicy.newTripDefaults))
        assertFalse(store.findById("a")!!.countsTowardTotal)
        store.reviewIntegrity("a", CaptureIntegrity.reviewKey(manual))
        assertFalse(store.findById("a")!!.countsTowardTotal)
        store.savePhotoEvidence("a", "receipt.jpg", PhotoEvidence(true, 1))
        assertTrue(store.findById("a")!!.countsTowardTotal)
        store.updateTrip(trip)
        store.savePhotoEvidence("a", "receipt.jpg", PhotoEvidence(false))
        assertTrue(store.findById("a")!!.countsTowardTotal)
    }

    @Test fun actual_thumbnail_survives_reencoding_and_lifecycle_recovery() = runBlocking {
        val root = Files.createTempDirectory("receipt-integrity").toFile()
        try {
            val files = DesktopFiles(root)
            val store = InMemoryStore(); store.createTrip(trip)
            store.setPayment("t", null, PaymentMethod.CARD)
            val outbox = Outbox(store) { 100 }
            val lifecycle = PhotoLifecycle(store, files, outbox)
            val first = lifecycle.persist("t", day, "a", 1, image("png", 0))
            val second = lifecycle.persist("t", day, "b", 2, image("jpg", 5))
            assertTrue(first.photoPresent)
            assertNotNull(first.photoHash)
            assertTrue(ReceiptFingerprint.distance(first.photoHash!!, second.photoHash!!) <= CaptureIntegrity.MAX_HASH_DISTANCE)
            assertEquals(PaymentMethod.CARD, second.paymentMethod)
            for (id in listOf("a", "b")) {
                store.updateDetails(id, 4500, "USD", "Blue Cafe", false, 100)
                store.updateState(id, CaptureState.CONFIRMED)
            }
            assertTrue(store.findById("b")!!.integrityIssues.any { it is IntegrityIssue.Duplicate })
            val deleted = lifecycle.deleteForRestore("b")
            lifecycle.restore(deleted)
            assertEquals(second.photoHash, store.findById("b")?.photoHash)
            files.write("t", day, "orphan", image("png", 0))
            assertEquals(1, lifecycle.recover())
            assertTrue(store.findById("orphan")!!.photoPresent)
            assertNotNull(store.findById("orphan")!!.photoHash)
            files.delete(first.photoPath)
            lifecycle.recover()
            assertFalse(store.findById("a")!!.photoPresent)
            assertEquals(first.photoHash, store.findById("a")!!.photoHash)
            assertTrue(store.findById("b")!!.integrityIssues.any { it is IntegrityIssue.Duplicate },
                "A missing earlier file must not silently release a known duplicate")
        } finally { root.deleteRecursively() }
    }

    @Test fun manual_receipt_attach_recovers_after_file_before_metadata_failure() = runBlocking {
        val root = Files.createTempDirectory("receipt-attach").toFile()
        try {
            val files = DesktopFiles(root); val store = InMemoryStore(); store.createTrip(trip)
            store.insert(receipt("manual").copy(photoPath = "", photoPresent = false, photoHash = null))
            files.write("t", day, "manual", image("png", 0)) // process stopped before row update
            val lifecycle = PhotoLifecycle(store, files, Outbox(store) { 100 })
            assertEquals(0, lifecycle.recover())
            assertTrue(store.findById("manual")!!.photoPresent)
            assertEquals(4500, store.findById("manual")!!.amountMinor?.toInt())
            assertEquals(1, store.capturesForTrip("t").size)
        } finally { root.deleteRecursively() }
    }

    @Test fun payment_memory_is_trip_scoped_and_does_not_rewrite_previous_expenses() = runBlocking {
        val store = InMemoryStore(); store.createTrip(trip); store.createTrip(trip.copy(id = "other"))
        store.insert(receipt("old")); store.insert(receipt("new", 2))
        store.setPayment("t", "new", PaymentMethod.CASH)
        assertNull(store.findById("old")?.paymentMethod)
        assertEquals(PaymentMethod.CASH, store.findById("new")?.paymentMethod)
        assertEquals(PaymentMethod.CASH, store.trip("t")?.lastPaymentMethod)
        assertNull(store.trip("other")?.lastPaymentMethod)
        store.setPayment("other", "new", PaymentMethod.CARD)
        assertEquals(PaymentMethod.CASH, store.findById("new")?.paymentMethod)
    }

    @Test fun app_handoff_and_confirm_keep_flagged_amounts_out_until_reviewed() = runBlocking {
        val store = InMemoryStore(); store.createTrip(trip)
        store.insert(receipt("a")); store.insert(receipt("b", 2).copy(state = CaptureState.NEEDS_CONFIRMATION))
        val outbox = Outbox(store) { 100 }
        val extraction = ExtractionService(ExtractionService.unavailable("test"), store, outbox,
            { com.ariadne.extract.ReceiptParser(it) }, { usd }, Dispatchers.Unconfined)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val model = AppModel(store, outbox, extraction, SearchIndex(), clock = object : Clock {
            override fun nowMillis() = 100L
            override fun today() = day
            override fun hourOf(millis: Long) = 12
            override fun minuteOf(millis: Long) = 0
        }, scope = scope, newId = { "new-trip" })
        try {
            model.bindTrip(trip); model.openCloseDay(day)
            assertFalse(model.isReadyToConfirm(store.findById("b")!!))
            model.confirmCurrent()
            assertEquals("b", model.state.value.current?.id, "Flag remains visible instead of disappearing")
            assertEquals(4500L, model.state.value.tripTotalMinor)
            assertEquals(1, ShareCodes.decodeLedgerOrNull(model.ledgerCodeFor(day)!!)!!.entries.size)
            model.closeTripIntoCard(); assertFalse(store.trip("t")!!.isClosed)
            model.acceptIntegrity("b"); model.confirmCurrent()
            assertEquals(9000L, model.state.value.tripTotalMinor)
            assertEquals(2, ShareCodes.decodeLedgerOrNull(model.ledgerCodeFor(day)!!)!!.entries.size)
            model.startTrip("New", day, day, usd, usd, false)
            assertEquals(ReceiptPolicy.newTripDefaults, store.trip("new-trip")?.receiptRequiredCategories)
            assertTrue(store.trip("t")!!.receiptRequiredCategories.isEmpty())
        } finally { extraction.close(); scope.cancel() }
    }

    private fun image(format: String, light: Int): ByteArray {
        val image = BufferedImage(180, 160, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until 160) for (x in 0 until 180) {
            val gray = (if ((x / 20 + y / 20) % 2 == 0) 30 else 230) + light
            image.setRGB(x, y, (gray shl 16) or (gray shl 8) or gray)
        }
        return ByteArrayOutputStream().also { ImageIO.write(image, format, it) }.toByteArray()
    }
}
