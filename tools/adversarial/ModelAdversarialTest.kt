package com.ariadne.audit

import com.ariadne.app.*
import com.ariadne.core.time.Clock
import com.ariadne.desktop.DesktopFiles
import com.ariadne.extract.*
import com.ariadne.fx.RateSource
import com.ariadne.model.*
import com.ariadne.queue.*
import com.ariadne.search.SearchIndex
import com.ariadne.store.*
import java.nio.file.Files
import kotlinx.coroutines.*
import kotlin.test.*

class ModelAdversarialTest {
    private val day = LocalDay.of(2026, 11, 28)
    private val currency = CurrencyCode.of("INR")
    private suspend fun store(): InMemoryStore = InMemoryStore().also {
        it.createTrip(Trip("current", "Current", day, day, currency, currency))
        it.createTrip(Trip("old", "Old", day, day, currency, currency, closedAt = 1))
    }
    private inner class Rig(val store: Store, files: PhotoFiles? = null) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val outbox = Outbox(store) { 1000 }
        val extraction = ExtractionService(object : TextRecognizer {
            override suspend fun recognize(imagePath: String): OcrResult = awaitCancellation()
        }, store, outbox, { ReceiptParser(it) }, { currency }, Dispatchers.Unconfined, parentScope = scope)
        var requests = 0
        private var sequence = 0
        val model = AppModel(store, outbox, extraction, SearchIndex(), files = files,
            clock = object : Clock {
                override fun nowMillis() = 1000L
                override fun today() = day
                override fun hourOf(millis: Long) = 12
                override fun minuteOf(millis: Long) = 0
            }, scope = scope, newId = { "c${sequence++}" },
            rateSource = object : RateSource {
                override suspend fun get(url: String): String? { requests++; error("network disabled") }
            })
        fun close() { extraction.close(); scope.cancel() }
    }

    @Test fun nightfall_is_trip_scoped_in_the_actual_model() = runBlocking {
        val store = store()
        for (trip in listOf("current", "old")) {
            store.insert(Capture(trip, trip, day, "demo:$trip", 1, CaptureState.NEEDS_AMOUNT))
        }
        val rig = Rig(store)
        try {
            rig.model.start(); rig.model.openCloseDay(day)
            assertEquals(listOf("current"), rig.model.state.value.stack.map { it.id })
            rig.model.closeDay(day)
            assertEquals(CaptureState.ARCHIVED, store.findById("current")?.state)
            assertEquals(CaptureState.NEEDS_AMOUNT, store.findById("old")?.state)
            assertEquals(0, rig.requests)
        } finally { rig.close() }
    }

    @Test fun offline_capture_and_close_day_can_override_in_flight_ocr() = runBlocking {
        val root = Files.createTempDirectory("ariadne-model-").toFile()
        val store = store()
        val rig = Rig(store, DesktopFiles(root))
        try {
            rig.model.start()
            withTimeout(3000) { while (rig.model.state.value.isStartingUp) delay(10) }
            rig.model.capturePhoto(byteArrayOf(1, 2, 3))
            withTimeout(3000) { while (store.findById("c0")?.state != CaptureState.EXTRACTING) delay(10) }
            rig.model.openCloseDay(day); rig.model.closeDay(day)
            assertEquals(CaptureState.ARCHIVED, store.findById("c0")?.state)
            assertTrue(java.io.File(store.findById("c0")!!.photoPath).isFile)
            assertEquals(0, rig.requests)
        } finally { rig.close(); root.deleteRecursively() }
    }

    @Test fun interruption_mid_nightfall_can_resume_without_losing_rows() = runBlocking {
        val actual = store()
        for (id in listOf("a", "b", "c")) actual.insert(Capture(id, "current", day, "demo:$id", 1, CaptureState.NEEDS_AMOUNT))
        val broken = object : Store by actual {
            override suspend fun updateStateAndRetry(id: String, state: CaptureState, attempts: Int, due: Long?) {
                if (id == "b" && state == CaptureState.ARCHIVED) throw CancellationException("stop at boundary")
                actual.updateStateAndRetry(id, state, attempts, due)
            }
        }
        val first = Rig(broken)
        try {
            first.model.start(); first.model.closeDay(day)
            assertEquals(CaptureState.ARCHIVED, actual.findById("a")?.state)
            assertEquals(CaptureState.CONFIRMED, actual.findById("b")?.state)
            assertNull(actual.dayCards("current").single().closedAt)
        } finally { first.close() }
        val restarted = Rig(actual)
        try {
            restarted.model.start(); restarted.model.closeDay(day)
            assertEquals(3, actual.capturesForTrip("current").size)
            assertTrue(actual.capturesForTrip("current").all { it.state == CaptureState.ARCHIVED })
            assertNotNull(actual.dayCards("current").single().closedAt)
        } finally { restarted.close() }
    }
}
