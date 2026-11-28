package com.ariadne.audit

import com.ariadne.app.PhotoLifecycle
import com.ariadne.desktop.DesktopFiles
import com.ariadne.extract.*
import com.ariadne.model.*
import com.ariadne.queue.*
import com.ariadne.store.InMemoryStore
import java.nio.file.Files
import kotlinx.coroutines.*
import kotlin.test.*

class ExtractionAdversarialTest {
    private val day = LocalDay.of(2026, 11, 28)
    private val currency = CurrencyCode.of("INR")
    private fun capture(id: String) = Capture(id, "trip", day, "$id.jpg", id.hashCode().toLong())
    private fun service(repo: CaptureRepository, outbox: Outbox, recognizer: TextRecognizer,
                        parent: CoroutineScope? = null, retry: Long = 0,
                        settled: suspend () -> Unit = {}) = ExtractionService(
        recognizer, repo, outbox, { ReceiptParser(it) }, { currency }, Dispatchers.Default,
        retryDelayMillis = { retry }, onSettled = settled, parentScope = parent,
    )

    @Test fun ocr_cannot_interleave_between_human_fields_and_confirmation() = runBlocking {
        val repo = InMemoryCaptureRepository(listOf(capture("one").copy(state = CaptureState.EXTRACTING)))
        val outbox = Outbox(repo) { 0 }
        val fieldsWritten = CompletableDeferred<Unit>(); val allowSettlement = CompletableDeferred<Unit>()
        val human = async {
            outbox.editCapture("one", confirm = true) {
                repo.updateDetails("one", 2500L, "INR", "Human", false, 1)
                fieldsWritten.complete(Unit)
                allowSettlement.await()
            }
        }
        fieldsWritten.await()
        val ocr = async {
            outbox.completeExtraction("one", QueueEvent.ExtractionFoundAmount(true)) {
                repo.updateDetails("one", 9999L, "INR", "OCR", false, null)
            }
        }
        yield()
        allowSettlement.complete(Unit)
        assertTrue(human.await()); assertFalse(ocr.await())
        assertEquals(2500L, repo.findById("one")?.amountMinor)
        assertEquals(CaptureState.CONFIRMED, repo.findById("one")?.state)
    }

    @Test fun explicit_reread_requeues_editable_rows_but_not_archived_ones() = runBlocking {
        val repo = InMemoryCaptureRepository(listOf(capture("one").copy(state = CaptureState.NEEDS_AMOUNT)))
        val outbox = Outbox(repo) { 0 }
        val service = service(repo, outbox, object : TextRecognizer {
            override suspend fun recognize(imagePath: String) = OcrResult.Text(listOf("TOTAL INR 12.50"))
        })
        try {
            assertTrue(service.reread("one", "one.jpg"))
            assertEquals(1250L, repo.findById("one")?.amountMinor)
            outbox.apply("one", QueueEvent.Confirmed); outbox.apply("one", QueueEvent.Archived)
            assertFalse(service.reread("one", "one.jpg"))
        } finally { service.close() }
    }

    @Test fun failure_backoff_does_not_block_a_later_capture() = runBlocking {
        val repo = InMemoryCaptureRepository(listOf(capture("bad").copy(createdAt = 1), capture("good").copy(createdAt = 2)))
        val outbox = Outbox(repo, System::currentTimeMillis)
        val good = CompletableDeferred<Unit>()
        val service = service(repo, outbox, object : TextRecognizer {
            override suspend fun recognize(imagePath: String): OcrResult =
                if (imagePath == "bad.jpg") OcrResult.Failure("offline")
                else OcrResult.Text(listOf("TOTAL INR 12.50"))
        }, retry = 60_000, settled = {
            if (repo.findById("good")?.state == CaptureState.NEEDS_CONFIRMATION) good.complete(Unit)
        })
        try {
            service.drain()
            withTimeout(3000) { good.await() }
            assertEquals(CaptureState.FAILED, repo.findById("bad")?.state)
            assertEquals(1, repo.findById("bad")?.failedAttempts)
        } finally { service.close() }
    }

    @Test fun restart_preserves_due_time_attempts_and_exhaustion() = runBlocking {
        var now = 10_000L
        val repo = InMemoryCaptureRepository(listOf(capture("one")))
        var outbox = Outbox(repo) { now }
        repeat(Backoff.MAX_ATTEMPTS) { attempt ->
            assertEquals("one", outbox.nextForExtraction()?.id)
            if (repo.findById("one")?.state == CaptureState.FAILED) outbox.apply("one", QueueEvent.Retried)
            outbox.apply("one", QueueEvent.ExtractionStarted)
            outbox.apply("one", QueueEvent.ExtractionFailed("offline"))
            val due = repo.findById("one")?.retryNotBefore
            outbox = Outbox(repo) { now }
            outbox.resume()
            assertEquals(attempt + 1, outbox.failuresFor("one"))
            assertNull(outbox.nextForExtraction())
            if (due != null) { now = due - 1; assertNull(outbox.nextForExtraction()); now++ }
        }
        assertTrue(outbox.exhaustedRetries("one"))
        assertNull(outbox.nextRetryDelay())
    }

    @Test fun two_drains_and_two_services_cannot_recognize_the_same_claim() = runBlocking {
        val repo = InMemoryCaptureRepository(listOf(capture("one")))
        val outbox = Outbox(repo) { 0 }
        val entered = CompletableDeferred<Unit>(); val finish = CompletableDeferred<Unit>()
        val calls = java.util.concurrent.atomic.AtomicInteger()
        val settled = CompletableDeferred<Unit>()
        val recognizer = object : TextRecognizer {
            override suspend fun recognize(imagePath: String): OcrResult {
                calls.incrementAndGet(); entered.complete(Unit); finish.await()
                return OcrResult.Text(emptyList())
            }
        }
        val services = List(2) { service(repo, outbox, recognizer, settled = { settled.complete(Unit) }) }
        try {
            coroutineScope { repeat(50) { launch(Dispatchers.Default) { services[it % 2].drain() } } }
            withTimeout(3000) { entered.await() }
            finish.complete(Unit)
            withTimeout(3000) { settled.await() }
            assertEquals(1, calls.get())
        } finally { services.forEach { it.close() } }
    }

    @Test fun cancellation_leaves_resumable_state_without_disposed_callback() = runBlocking {
        val repo = InMemoryCaptureRepository(listOf(capture("one")))
        val outbox = Outbox(repo) { 0 }
        val parent = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val entered = CompletableDeferred<Unit>(); val stopped = CompletableDeferred<Unit>()
        var callbacks = 0
        val service = service(repo, outbox, object : TextRecognizer {
            override suspend fun recognize(imagePath: String): OcrResult {
                entered.complete(Unit)
                try { awaitCancellation() } finally { stopped.complete(Unit) }
            }
        }, parent, settled = { callbacks++ })
        try {
            service.drain(); withTimeout(3000) { entered.await() }
            parent.cancel(); withTimeout(3000) { stopped.await() }
            assertEquals(0, callbacks)
            assertEquals(CaptureState.EXTRACTING, repo.findById("one")?.state)
            outbox.resume()
            assertEquals(CaptureState.QUEUED, repo.findById("one")?.state)
        } finally { service.close() }
    }

    @Test fun trip_deletion_during_ocr_does_not_resurrect_rows_or_photos() = runBlocking {
        val root = Files.createTempDirectory("ariadne-drain-delete-").toFile()
        val repo = InMemoryStore()
        repo.createTrip(Trip("trip", "Test", day, day, currency, currency))
        val outbox = Outbox(repo) { 0 }
        val lifecycle = PhotoLifecycle(repo, DesktopFiles(root), outbox)
        val row = lifecycle.persist("trip", day, "one", 1, byteArrayOf(1))
        val entered = CompletableDeferred<Unit>(); val finish = CompletableDeferred<Unit>(); val settled = CompletableDeferred<Unit>()
        val service = service(repo, outbox, object : TextRecognizer {
            override suspend fun recognize(imagePath: String): OcrResult {
                entered.complete(Unit); finish.await(); return OcrResult.Text(listOf("TOTAL INR 99.00"))
            }
        }, settled = { settled.complete(Unit) })
        try {
            service.drain(); withTimeout(3000) { entered.await() }
            lifecycle.deleteTrip("trip")
            finish.complete(Unit); withTimeout(3000) { settled.await() }
            assertNull(repo.findById(row.id)); assertNull(repo.trip("trip"))
            assertFalse(java.io.File(row.photoPath).exists())
            assertEquals(0, lifecycle.recover())
        } finally { service.close(); root.deleteRecursively() }
    }

    @Test fun five_thousand_captures_over_three_hundred_days_fail_without_loss_or_stuck_queue() = runBlocking {
        val root = Files.createTempDirectory("ariadne-soak-").toFile()
        val repo = InMemoryStore()
        repo.createTrip(Trip("trip", "Soak", day.plusDays(-299), day, currency, currency))
        val outbox = Outbox(repo, System::currentTimeMillis)
        val lifecycle = PhotoLifecycle(repo, DesktopFiles(root), outbox)
        val complete = CompletableDeferred<Unit>()
        var settledCount = 0
        val service = service(repo, outbox, object : TextRecognizer {
            override suspend fun recognize(imagePath: String) = OcrResult.Failure("always offline")
        }, settled = {
            settledCount++
            if (settledCount == 5000 * Backoff.MAX_ATTEMPTS) complete.complete(Unit)
        })
        try {
            repeat(5000) { lifecycle.persist("trip", day.plusDays(-(it % 300)), "c$it", it.toLong(), byteArrayOf(1, 2, 3)) }
            outbox.resume()
            service.drain(); service.drain()
            withTimeout(60_000) { complete.await() }
            val rows = repo.capturesForTrip("trip")
            assertEquals(5000, rows.size)
            assertEquals(300, rows.map { it.localDate }.toSet().size)
            assertTrue(rows.all { it.state == CaptureState.FAILED && it.failedAttempts == Backoff.MAX_ATTEMPTS })
            assertTrue(rows.all { java.io.File(it.photoPath).isFile })
            assertEquals(5000, root.walk().count { it.isFile })
            assertNull(outbox.nextForExtraction())
            assertEquals(0, lifecycle.recover())
        } finally { service.close(); root.deleteRecursively() }
    }
}
