package com.ariadne.audit

import com.ariadne.app.*
import com.ariadne.core.time.Clock
import com.ariadne.extract.*
import com.ariadne.model.*
import com.ariadne.queue.*
import com.ariadne.search.SearchIndex
import com.ariadne.store.InMemoryStore
import kotlinx.coroutines.*
import kotlin.test.*

class LocalIntelligenceIntegrationTest {
    private val day = LocalDay.of(2026, 11, 24)
    private val currency = CurrencyCode.of("INR")
    private val trip = Trip("t", "Trip", day, day.plusDays(4), currency, currency)
    private fun capture(id: String, category: Category? = null) =
        Capture(id, "t", day, "$id.jpg", 100, category = category)
    private fun service(store: InMemoryStore, outbox: Outbox, text: List<String>) = ExtractionService(
        object : TextRecognizer { override suspend fun recognize(imagePath: String) = OcrResult.Text(text) },
        store, outbox, { ReceiptParser(it) }, { currency }, Dispatchers.Unconfined,
        rememberedCategory = { merchant -> MerchantMemory.categoryFor(merchant,
            store.trips().flatMap { store.confirmedForTrip(it.id) }) },
    )

    @Test fun extraction_remembers_settled_merchant_without_overwriting_manual_category() = runBlocking {
        val store = InMemoryStore(); store.createTrip(trip)
        store.insert(capture("old").copy(state = CaptureState.CONFIRMED, merchant = "Blue Cafe", category = Category.Shopping))
        val outbox = Outbox(store) { 1000 }
        val service = service(store, outbox, listOf("BLUE CAFE", "Item INR 20.00", "TOTAL INR 25.00"))
        try {
            store.insert(capture("new")); service.extractOne("new", "new.jpg")
            assertEquals(Category.Shopping, store.findById("new")?.category, "History, not the Cafe keyword")
            store.insert(capture("manual", Category.Transport)); service.extractOne("manual", "manual.jpg")
            assertEquals(Category.Transport, store.findById("manual")?.category)
            assertEquals(listOf(2500L, 2000L), service.candidatesFor("new").map { it.amountMinor })
            assertEquals(CaptureState.NEEDS_CONFIRMATION, store.findById("new")?.state)
        } finally { service.close() }
        val restarted = service(store, outbox, listOf("Blue Cafe", "TOTAL INR 30.00"))
        try {
            assertTrue(restarted.candidatesFor("new").isEmpty(), "Alternatives are explicitly session-only")
            store.insert(capture("after-restart")); restarted.extractOne("after-restart", "x.jpg")
            assertEquals(Category.Shopping, store.findById("after-restart")?.category)
        } finally { restarted.close() }
    }

    @Test fun merchant_memory_does_not_require_a_readable_amount() = runBlocking {
        val store = InMemoryStore(); store.createTrip(trip)
        store.insert(capture("old").copy(state = CaptureState.ARCHIVED, merchant = "Blue Cafe", category = Category.Food))
        store.insert(capture("new"))
        val service = service(store, Outbox(store) { 1000 }, listOf("BLUE CAFE", "Thank you"))
        try {
            service.extractOne("new", "new.jpg")
            val row = store.findById("new")!!
            assertNull(row.amountMinor)
            assertEquals("BLUE CAFE", row.merchant)
            assertEquals(Category.Food, row.category)
            assertEquals(CaptureState.NEEDS_AMOUNT, row.state)
        } finally { service.close() }
    }

    @Test fun close_day_keeps_selected_currency_and_amount_during_background_refresh() = runBlocking {
        val store = InMemoryStore(); store.createTrip(trip); store.insert(capture("new"))
        val outbox = Outbox(store) { 1000 }
        val service = service(store, outbox, listOf("BLUE CAFE", "Item EUR 20.00", "TOTAL USD 25.00"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val model = AppModel(store, outbox, service, SearchIndex(), clock = object : Clock {
            override fun nowMillis() = 1000L
            override fun today() = day
            override fun hourOf(millis: Long) = 12
            override fun minuteOf(millis: Long) = 0
        }, scope = scope, newId = { "unused" })
        try {
            service.extractOne("new", "new.jpg")
            assertEquals("USD", store.findById("new")?.currency?.code)
            model.bindTrip(trip); model.openCloseDay(day)
            model.chooseCurrentAmountCandidate(service.candidatesFor("new").last())
            model.refreshAfterExtraction()
            assertEquals("20.00", model.state.value.amountInput)
            assertEquals("EUR", model.state.value.amountInputCurrency?.code)
            model.confirmCurrent()
            assertEquals(2000L, store.findById("new")?.amountMinor)
            assertEquals("EUR", store.findById("new")?.currency?.code)
        } finally { service.close(); scope.cancel() }
    }

    @Test fun unknown_merchant_is_not_categorized_by_a_keyword() = runBlocking {
        val store = InMemoryStore(); store.createTrip(trip); store.insert(capture("new"))
        val service = service(store, Outbox(store) { 1000 }, listOf("UNKNOWN CAFE", "TOTAL INR 25.00"))
        try {
            service.extractOne("new", "new.jpg")
            assertNull(store.findById("new")?.category)
        } finally { service.close() }
    }

    @Test fun selecting_an_alternative_only_edits_until_save_and_requires_current_capture_membership() = runBlocking {
        val store = InMemoryStore(); store.createTrip(trip); store.insert(capture("new"))
        val outbox = Outbox(store) { 1000 }
        val service = service(store, outbox, listOf("BLUE CAFE", "Item INR 20.00", "TOTAL INR 25.00"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val model = AppModel(store, outbox, service, SearchIndex(), clock = object : Clock {
            override fun nowMillis() = 1000L
            override fun today() = day.plusDays(1)
            override fun hourOf(millis: Long) = 12
            override fun minuteOf(millis: Long) = 0
        }, scope = scope, newId = { "unused" })
        try {
            service.extractOne("new", "new.jpg")
            model.bindTrip(trip); model.openDetail("new")
            val alternate = service.candidatesFor("new").last()
            val before = model.state.value.detailAmount
            model.chooseDetailAmountCandidate(alternate.copy(amountMinor = 99999))
            assertEquals(before, model.state.value.detailAmount)
            model.chooseDetailAmountCandidate(alternate)
            assertEquals("20.00", model.state.value.detailAmount)
            assertEquals(2500L, store.findById("new")?.amountMinor)
            assertFalse(store.findById("new")!!.state.isFinished)
            model.saveDetail()
            assertEquals(2000L, store.findById("new")?.amountMinor)
            assertTrue(store.findById("new")!!.state.isFinished)
        } finally { service.close(); scope.cancel() }
    }

    @Test fun payment_metadata_does_not_replace_a_selected_detail_currency() = runBlocking {
        val store = InMemoryStore(); store.createTrip(trip); store.insert(capture("new"))
        val outbox = Outbox(store) { 1000 }
        val service = service(store, outbox, listOf("BLUE CAFE", "Item EUR 20.00", "TOTAL USD 25.00"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val model = AppModel(store, outbox, service, SearchIndex(), clock = object : Clock {
            override fun nowMillis() = 1000L
            override fun today() = day.plusDays(1)
            override fun hourOf(millis: Long) = 12
            override fun minuteOf(millis: Long) = 0
        }, scope = scope, newId = { "unused" })
        try {
            service.extractOne("new", "new.jpg")
            model.bindTrip(trip); model.openDetail("new")
            val alternate = service.candidatesFor("new").last()
            val before = model.state.value.detailAmount
            model.chooseDetailAmountCandidate(alternate.copy(amountMinor = 99999))
            assertEquals(before, model.state.value.detailAmount)
            model.chooseDetailAmountCandidate(alternate)
            assertEquals("20.00", model.state.value.detailAmount)
            assertEquals(2500L, store.findById("new")?.amountMinor)
            assertFalse(store.findById("new")!!.state.isFinished)
            model.choosePayment(PaymentMethod.CARD, "new")
            assertEquals("EUR", model.state.value.detail?.currency?.code)
            assertEquals("20.00", model.state.value.detailAmount)
            assertEquals("USD", store.findById("new")?.currency?.code)
            model.saveDetail()
            assertEquals("EUR", store.findById("new")?.currency?.code)
            assertEquals(PaymentMethod.CARD, store.findById("new")?.paymentMethod)
            assertEquals(2000L, store.findById("new")?.amountMinor)
            assertTrue(store.findById("new")!!.state.isFinished)
        } finally { service.close(); scope.cancel() }
    }

    @Test fun projection_is_wired_to_closed_local_days_and_not_the_browsed_date() = runBlocking {
        val store = InMemoryStore(); store.createTrip(trip)
        store.insert(capture("old").copy(state = CaptureState.ARCHIVED, amountMinor = 1000, currency = currency))
        store.closeDay("t", day, 1); store.closeDay("t", day.plusDays(1), 2)
        val outbox = Outbox(store) { 1000 }
        val service = service(store, outbox, emptyList())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val model = AppModel(store, outbox, service, SearchIndex(), clock = object : Clock {
            override fun nowMillis() = 1000L
            override fun today() = day.plusDays(2)
            override fun hourOf(millis: Long) = 12
            override fun minuteOf(millis: Long) = 0
        }, scope = scope, newId = { "unused" })
        try {
            model.bindTrip(trip)
            assertEquals(2500L, model.state.value.tripProjection?.estimatedMinor)
            assertEquals(1000L, model.state.value.tripTotalMinor, "Forecast never alters actual totals")
            store.reopenDay("t", day.plusDays(1)); model.bindTrip(trip)
            assertEquals(5000L, model.state.value.tripProjection?.estimatedMinor)
            store.insert(capture("foreign").copy(state = CaptureState.CONFIRMED, amountMinor = 1000, currency = CurrencyCode.of("KWD")))
            model.bindTrip(trip)
            assertNull(model.state.value.tripProjection, "Missing FX must not become a misleading estimate")
        } finally { service.close(); scope.cancel() }
    }
}
