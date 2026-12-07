package com.ariadne.audit

import com.ariadne.app.*
import com.ariadne.core.time.Clock
import com.ariadne.extract.*
import com.ariadne.fx.*
import com.ariadne.model.*
import com.ariadne.queue.*
import com.ariadne.search.SearchIndex
import com.ariadne.store.InMemoryStore
import kotlinx.coroutines.*
import kotlin.test.*

class SettlingIntegrationTest {
    private val day = LocalDay.of(2026, 11, 24)
    private val usd = CurrencyCode.of("USD")
    private val trip = Trip("t", "Trip", day, day.plusDays(2), usd, usd)
    private fun capture(id: String) = Capture(id, "t", day, "", 1, CaptureState.NEEDS_CONFIRMATION,
        amountMinor = 4500, currency = usd, merchant = id, batchEligible = true)
    private inner class Rig(val store: InMemoryStore, lines: List<String> = emptyList()) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val outbox = Outbox(store) { 1000 }
        lateinit var model: AppModel
        val service = ExtractionService(object : TextRecognizer {
            override suspend fun recognize(imagePath: String) = OcrResult.Text(lines)
        }, store, outbox, { ReceiptParser(it) }, { usd }, Dispatchers.Unconfined,
            onSettled = { if (::model.isInitialized) model.refreshAfterExtraction() })
        init {
            model = AppModel(store, outbox, service, SearchIndex(), clock = object : Clock {
                override fun nowMillis() = 1000L
                override fun today() = day
                override fun hourOf(millis: Long) = 12
                override fun minuteOf(millis: Long) = 0
            }, scope = scope, newId = { "shutter" })
        }
        fun close() { service.close(); scope.cancel() }
    }

    @Test fun closing_stops_shutter_and_forces_settle_or_unsettled_without_hiding_frames() = runBlocking {
        val store = InMemoryStore(); store.createTrip(trip); store.insert(capture("pending"))
        val rig = Rig(store)
        try {
            rig.model.bindTrip(trip)
            rig.model.closeTripIntoCard()
            assertEquals(TripPhase.CLOSING, store.trip("t")?.phase)
            rig.model.capturePhoto(byteArrayOf())
            assertNull(store.findById("shutter"))
            assertTrue(rig.model.state.value.notice?.text.orEmpty().contains("shutter"))
            rig.model.finishTripClosing(false)
            assertFalse(store.trip("t")!!.isClosed)
            rig.model.finishTripClosing(true)
            assertTrue(store.trip("t")!!.isClosed)
            assertTrue(store.findById("pending")!!.unsettled)
            assertEquals(1, rig.model.state.value.tripSummary?.unsettled?.size)
            assertEquals("pending", rig.model.state.value.tripSummary?.unsettled?.single()?.merchant)
            assertEquals(0L, rig.model.state.value.tripSummary?.total)
            rig.model.capturePhoto(byteArrayOf())
            assertNull(store.findById("shutter"))
            assertEquals(3, store.dayCards("t").size)
            assertFailsWith<IllegalStateException> { store.insert(capture("direct-bypass")) }
        } finally { rig.close() }
    }

    @Test fun reopening_logs_when_and_why_once_only_and_closed_mutations_are_refused() = runBlocking {
        val store = InMemoryStore(); store.createTrip(trip); store.insert(capture("r").copy(state = CaptureState.CONFIRMED))
        store.closeTrip("t", 100)
        val before = store.findById("r")
        store.updateDetails("r", 999, "USD", "Changed", false, 999)
        store.setPayment("t", "r", PaymentMethod.CARD)
        store.setReimbursable("r", true)
        store.deleteRecorded("r", 101)
        assertEquals(before, store.findById("r"))
        assertTrue(store.transitionTrip("t", TripEvent.REOPEN, 200, " ") is TripTransition.Refused)
        assertTrue(store.transitionTrip("t", TripEvent.REOPEN, 201, "  Omitted taxi receipt  ") is TripTransition.Accepted)
        assertTrue(store.transitionTrip("t", TripEvent.REOPEN, 201, "Omitted taxi receipt") is TripTransition.Refused)
        val lines = store.recordLines("t").filter { it.kind == "REOPEN" }
        assertEquals(1, lines.size)
        assertEquals(201L, lines.single().at)
        assertEquals("Omitted taxi receipt", lines.single().reason)
        assertTrue(store.trip("t")!!.acceptsCaptures)
    }

    @Test fun fourteen_frame_preview_is_one_confirmation_not_fourteen_and_detects_stale_figures() = runBlocking {
        val store = InMemoryStore(); store.createTrip(trip)
        repeat(14) { store.insert(capture("r$it")) }
        val rig = Rig(store)
        try {
            rig.model.bindTrip(trip); rig.model.openCloseDay(day); rig.model.previewDayReconciliation()
            assertEquals(14, rig.model.state.value.reconcilePreview?.size)
            assertEquals(0, store.confirmedForTrip("t").size, "Preview is not consent")
            store.updateDetails("r0", 4700, "USD", "r0", false, null)
            rig.model.confirmReconciliationPreview()
            assertEquals(13, store.confirmedForTrip("t").size)
            assertEquals(13 * 4500L, rig.model.state.value.tripSummary?.total)
            assertFalse(store.findById("r0")!!.state.isFinished, "A changed amount needs a new preview")
            rig.model.previewDayReconciliation()
            rig.model.confirmReconciliationPreview()
            assertEquals(14, store.confirmedForTrip("t").size)
        } finally { rig.close() }
    }

    @Test fun batch_exceptions_stay_in_sequence_and_ocr_completion_cannot_write_to_closed_trip() = runBlocking {
        val store = InMemoryStore(); store.createTrip(trip)
        store.insert(capture("weak").copy(batchEligible = false))
        store.insert(capture("missing").copy(amountMinor = null))
        store.insert(capture("photo-required").copy(category = Category.Tickets))
        store.updateTrip(trip.copy(receiptRequiredCategories = ReceiptPolicy.newTripDefaults))
        val rig = Rig(store)
        try {
            rig.model.bindTrip(store.trip("t")!!); rig.model.previewDayReconciliation(day)
            rig.model.confirmReconciliationPreview()
            assertEquals(0, store.confirmedForTrip("t").size)
            assertEquals(3, rig.model.state.value.stack.size)
            store.updateState("weak", CaptureState.EXTRACTING)
            store.transitionTrip("t", TripEvent.BEGIN_CLOSE, 1)
            store.transitionTrip("t", TripEvent.FINISH_UNSETTLED, 2)
            assertFalse(rig.outbox.completeExtraction("weak", QueueEvent.ExtractionFoundAmount(true)) {
                store.updateDetails("weak", 999, "USD", "Changed", false, null)
            })
            assertEquals(4500L, store.findById("weak")?.amountMinor)
            assertNull(rig.outbox.nextForExtraction())
            store.transitionTrip("t", TripEvent.REOPEN, 3, "Finish the reading")
            assertEquals(CaptureState.QUEUED, store.findById("weak")?.state)
            assertEquals("weak", rig.outbox.nextForExtraction()?.id)
        } finally { rig.close() }
    }

    @Test fun numeric_ocr_populates_the_open_receipt_sheet_without_silently_settling_it() = runBlocking {
        val store = InMemoryStore(); store.createTrip(trip)
        store.insert(Capture("ocr", "t", day, "receipt.jpg", 1))
        val rig = Rig(store, listOf("45.00"))
        try {
            rig.model.bindTrip(trip); rig.model.openDetail("ocr")
            assertEquals("", rig.model.state.value.detailAmount)
            rig.service.extractOne("ocr", "receipt.jpg")
            assertEquals("45.00", rig.model.state.value.detailAmount)
            assertEquals(4500L, store.findById("ocr")?.amountMinor)
            assertFalse(store.findById("ocr")!!.batchEligible)
            assertFalse(store.findById("ocr")!!.countsTowardTotal)
            assertEquals(0L, rig.model.state.value.tripSummary?.total)
        } finally { rig.close() }
    }

    @Test fun confident_ocr_refresh_does_not_overwrite_a_typed_draft() = runBlocking {
        val store = InMemoryStore(); store.createTrip(trip)
        store.insert(Capture("ocr", "t", day, "receipt.jpg", 1))
        val rig = Rig(store, listOf("BLUE CAFE", "TOTAL USD 45.00"))
        try {
            rig.model.bindTrip(trip); rig.model.openDetail("ocr")
            rig.model.editDetailAmount('7')
            rig.service.extractOne("ocr", "receipt.jpg")
            assertEquals("7", rig.model.state.value.detailAmount)
            assertEquals(4500L, store.findById("ocr")?.amountMinor)
            assertTrue(store.findById("ocr")!!.batchEligible)
        } finally { rig.close() }
    }

    @Test fun ocr_respects_an_explicitly_cleared_field_and_chosen_currency() = runBlocking {
        val store = InMemoryStore(); store.createTrip(trip)
        store.insert(Capture("ocr", "t", day, "receipt.jpg", 1))
        val rig = Rig(store, listOf("BLUE CAFE", "TOTAL USD 45.00"))
        try {
            rig.model.bindTrip(trip); rig.model.openDetail("ocr")
            rig.model.editDetailAmount('7'); rig.model.clearDetailAmountDigit()
            rig.model.changeDetailCurrency("EUR")
            rig.service.extractOne("ocr", "receipt.jpg")
            assertEquals("", rig.model.state.value.detailAmount)
            assertEquals("EUR", rig.model.state.value.detail?.currency?.code)
            assertEquals(4500L, store.findById("ocr")?.amountMinor)
        } finally { rig.close() }
    }

    @Test fun base_currency_edit_requires_reopening_and_clears_old_target_snapshots() = runBlocking {
        val store = InMemoryStore(); store.createTrip(trip)
        store.insert(capture("r").copy(state = CaptureState.CONFIRMED, currency = CurrencyCode.of("ZWL"), rateScaled = 2_000_000, rateDate = day))
        store.closeTrip("t", 1)
        val rig = Rig(store)
        try {
            rig.model.bindTrip(store.trip("t")!!)
            rig.model.editTripCurrency("EUR")
            assertEquals(usd, rig.model.state.value.trip?.baseCurrency)
            rig.model.reopenTrip("Restate in euros")
            rig.model.editTripCurrency("EUR")
            assertEquals(CurrencyCode.of("EUR"), rig.model.state.value.trip?.baseCurrency)
            assertNull(store.findById("r")?.rateScaled)
            assertFalse(store.findById("r")!!.rateFrozen)
            assertEquals(0L, rig.model.state.value.tripSummary?.total)
            assertEquals(1, rig.model.state.value.tripSummary?.unconverted?.size)
        } finally { rig.close() }
    }

    @Test fun summary_and_local_exports_keep_quotes_apart_and_deletion_counts_are_durable() = runBlocking {
        val store = InMemoryStore(); store.createTrip(trip)
        store.insert(capture("kept").copy(state = CaptureState.CONFIRMED))
        store.insert(capture("gone"))
        store.deleteRecorded("gone", 99); store.deleteRecorded("gone", 100)
        assertEquals(1, store.recordLines("t").count { it.kind == "DELETED" })
        store.addTraveller(Traveller("friend", "t", "Friend", 1, "code", listOf(TravellerEntry(day, 99999, usd, null, "FR", 1))))
        val rig = Rig(store)
        try {
            rig.model.bindTrip(trip)
            assertEquals(4500L, rig.model.state.value.tripSummary?.total)
            assertEquals(1, rig.model.state.value.tripSummary?.deleted)
            assertTrue(rig.model.tripCardText().contains("THEIRS"))
            var saved = ""
            rig.model.exportTripText(object : DataArchiveExporter {
                override suspend fun saveZip(fileName: String, bytes: ByteArray) = error("Must not zip or upload")
                override suspend fun saveText(fileName: String, text: String, mime: String): Boolean {
                    assertEquals("text/csv", mime); assertTrue(fileName.endsWith(".csv")); saved = text; return true
                }
            }, true)
            assertFalse(saved.contains("99999"))
            assertTrue(saved.contains(",4500,USD,"))
            assertNull(store.findById("kept")?.reimbursable)
        } finally { rig.close() }
    }
}
