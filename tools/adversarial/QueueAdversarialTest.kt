package com.ariadne.audit

import com.ariadne.model.*
import com.ariadne.queue.*
import kotlinx.coroutines.*
import kotlin.test.*

class QueueAdversarialTest {
    private val day = LocalDay.of(2026, 11, 28)
    private fun capture(id: String) = Capture(id, "trip", day, "$id.jpg", 1, CaptureState.QUEUED)

    @Test fun two_callers_cannot_both_claim_the_same_capture() = runBlocking {
        val delegate = InMemoryCaptureRepository(listOf(capture("one")))
        val repo = object : CaptureRepository by delegate {
            override suspend fun findById(id: String): Capture? {
                val value = delegate.findById(id)
                delay(30) // Force both callers to observe QUEUED in the old implementation.
                return value
            }
        }
        val outbox = Outbox(repo) { 0L }
        val results = List(2) { async { outbox.apply("one", QueueEvent.ExtractionStarted) } }.awaitAll()
        assertEquals(1, results.count { it == CaptureState.EXTRACTING })
    }
}
