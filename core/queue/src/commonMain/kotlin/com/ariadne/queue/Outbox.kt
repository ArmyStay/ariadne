package com.ariadne.queue

import com.ariadne.model.Capture
import com.ariadne.model.CaptureState
import com.ariadne.model.LocalDay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The outbox: every capture the app has accepted but not yet archived.
 *
 * Durable writes belong to [CaptureRepository]; this class owns ordering,
 * transition legality and retry accounting, and holds no I/O of its own so the
 * whole thing is testable in `commonTest` with an in-memory repository.
 */
public class Outbox(
    private val repository: CaptureRepository,
    private val now: () -> Long,
) {

    private val mutex = Mutex()
    // Retry accounting lives in Capture/repository fields, not a session-only map.
    private val _pending = MutableStateFlow<List<Capture>>(emptyList())
    public val pending: StateFlow<List<Capture>> = _pending.asStateFlow()

    /**
     * Resume-on-start: anything left mid-flight (a process death during
     * extraction) is returned to [CaptureState.QUEUED] before the UI binds.
     */
    public suspend fun resume() = mutex.withLock {
        val open = repository.openCaptures()
        open.filter { it.state == CaptureState.EXTRACTING }.forEach { stale ->
            repository.updateState(stale.id, CaptureState.QUEUED)
        }
        publish()
    }

    /** Commits a capture. The caller must persist the photo *before* this returns. */
    public suspend fun enqueue(capture: Capture): Unit = mutex.withLock {
        repository.insert(capture.copy(state = CaptureState.QUEUED, createdAt = capture.createdAt))
        publish()
    }

    /** Enqueues a batch in capture order, one durable write per capture. */
    public suspend fun enqueueAll(captures: List<Capture>) {
        captures.forEach { enqueue(it) }
    }

    /** The next capture the extractor should look at, oldest first. */
    public suspend fun nextForExtraction(): Capture? = mutex.withLock {
        repository.nextReadyForExtraction(now())
    }

    /** Only wait when no ready work remains; a new capture wakes the drain immediately. */
    public suspend fun nextRetryDelay(): Long? = mutex.withLock {
        repository.nextRetryAt()?.let { (it - now()).coerceAtLeast(1L) }
    }

    /** Serialize file/row lifecycle work with extraction completion. */
    public suspend fun <T> exclusive(block: suspend () -> T): T = mutex.withLock { block() }

    /** Explicit reread is different from an automatic retry: start a fresh attempt budget. */
    public suspend fun requestRetry(id: String): Boolean = mutex.withLock {
        if (!repository.canEdit(id)) return@withLock false
        val current = repository.findById(id) ?: return@withLock false
        val target = if (current.state == CaptureState.QUEUED) CaptureState.QUEUED else
            (QueueState.next(current.state, QueueEvent.Retried) as? QueueTransition.Accepted)?.to
                ?: return@withLock false
        repository.updateStateAndRetry(id, target, 0, null)
        publishOne(id)
        true
    }

    /** Keep a human's field writes and settlement under the same lock as OCR completion. */
    public suspend fun editCapture(
        id: String,
        confirm: Boolean = false,
        noAmount: Boolean = false,
        expectedReviewKey: String? = null,
        update: suspend (Capture) -> Unit,
    ): Boolean = mutex.withLock {
        if (!repository.canEdit(id)) return@withLock false
        val current = repository.findById(id) ?: return@withLock false
        if (expectedReviewKey != null && (com.ariadne.model.DayReconciliation.key(current) != expectedReviewKey ||
                !com.ariadne.model.DayReconciliation.ready(current))) return@withLock false
        val events = if (confirm && !current.state.isFinished) listOf(
            if (noAmount) QueueEvent.MarkedNoAmount else QueueEvent.AmountEntered,
            QueueEvent.Confirmed,
        ) else emptyList()
        var state = current.state
        for (event in events) {
            state = (QueueState.next(state, event) as? QueueTransition.Accepted)?.to ?: return@withLock false
        }
        update(current)
        if (confirm) repository.recordUnsettled(id, false)
        for (event in events) applyLocked(id, event)
        if (repository.findById(id)?.integrityIssues?.isNotEmpty() == true)
            repository.updateState(id, CaptureState.NEEDS_CONFIRMATION)
        publishOne(id)
        true
    }

    /** Stale OCR must not write over a deleted or human-settled row. */
    public suspend fun completeExtraction(
        id: String,
        event: QueueEvent,
        retryDelay: Long? = null,
        update: suspend (Capture) -> Unit = {},
    ): Boolean = mutex.withLock {
        if (!repository.canEdit(id)) return@withLock false
        val current = repository.findById(id) ?: return@withLock false
        if (current.state != CaptureState.EXTRACTING) return@withLock false
        update(current)
        applyLocked(id, event, retryDelay) != null
    }

    /** When a backed-off capture becomes eligible again. Exposed for the UI's honesty, not for polling. */
    public fun retryNotBefore(id: String): Long? = _pending.value.firstOrNull { it.id == id }?.retryNotBefore

    /**
     * Applies an event to one capture. Returns the resulting state, or null if
     * the machine refused the move (which is a programming error, not a user one).
     */
    public suspend fun apply(id: String, event: QueueEvent): CaptureState? = mutex.withLock {
        applyLocked(id, event)
    }

    private suspend fun applyLocked(id: String, event: QueueEvent, retryDelay: Long? = null): CaptureState? {
        if (!repository.canEdit(id)) return null
        val current = repository.findById(id) ?: return null
        if (event == QueueEvent.Confirmed && current.integrityIssues.isNotEmpty()) {
            publishOne(id)
            return null
        }
        val result = QueueState.next(current.state, event)
        if (result !is QueueTransition.Accepted) return null
        var attempts = current.failedAttempts
        var due = current.retryNotBefore
        when (event) {
            is QueueEvent.ExtractionFailed -> {
                attempts += 1
                due = if (Backoff.shouldRetry(attempts)) now() + (retryDelay ?: Backoff.delayMillis(attempts)) else null
            }
            is QueueEvent.ExtractionFoundAmount, QueueEvent.Confirmed, QueueEvent.Discarded -> {
                attempts = 0
                due = null
            }
            else -> Unit
        }
        repository.updateStateAndRetry(id, result.to, attempts, due)
        publishOne(id)
        return result.to
    }

    /** True when the capture has exhausted [Backoff.MAX_ATTEMPTS] and should be handed to the human. */
    public fun exhaustedRetries(id: String): Boolean = !Backoff.shouldRetry(failuresFor(id))

    public fun failuresFor(id: String): Int = _pending.value.firstOrNull { it.id == id }?.failedAttempts ?: 0

    /** The day's captures, oldest first — the order Close Day stacks them in. */
    public suspend fun forDay(tripId: String, day: LocalDay): List<Capture> =
        repository.capturesForDay(tripId, day).sortedBy { it.createdAt }

    /** Captures still needing the human's attention on [day]. */
    public suspend fun unconfirmedForDay(tripId: String, day: LocalDay): List<Capture> =
        repository.capturesForDay(tripId, day)
            .filter { it.state.isOpen || it.state == CaptureState.CONFIRMED }
            .sortedBy { it.createdAt }

    private suspend fun publishOne(id: String) {
        val row = repository.findById(id)
        val previous = _pending.value
        _pending.value = when {
            row == null || !row.state.isOpen -> previous.filterNot { it.id == id }
            previous.any { it.id == id } -> previous.map { if (it.id == id) row else it }
            else -> (previous + row).sortedBy { it.createdAt }
        }
    }

    private suspend fun publish() {
        _pending.value = repository.openCaptures().sortedBy { it.createdAt }
    }
}

/** Persistence contract the outbox is written against. Implemented in `:core:store`. */
public interface CaptureRepository {
    public suspend fun canEdit(id: String): Boolean = true
    public suspend fun recordOcrQuality(id: String, confidence: Double?, batchEligible: Boolean) {}
    public suspend fun recordUnsettled(id: String, unsettled: Boolean) {}
    public suspend fun insert(capture: Capture)
    public suspend fun updateState(id: String, state: CaptureState)
    public suspend fun updateDetails(
        id: String,
        amountMinor: Long?,
        currencyCode: String?,
        merchant: String?,
        markedNoAmount: Boolean,
        confirmedAt: Long?,
    )
    public suspend fun findById(id: String): Capture?
    /** Global work queue across trips; day review must use [capturesForDay] instead. */
    public suspend fun openCaptures(): List<Capture>
    public suspend fun nextReadyForExtraction(now: Long): Capture? = openCaptures()
        .filter { it.state == CaptureState.QUEUED ||
            (it.state == CaptureState.FAILED && it.retryNotBefore != null && it.failedAttempts < Backoff.MAX_ATTEMPTS) }
        .filter { (it.retryNotBefore ?: Long.MIN_VALUE) <= now }
        .minByOrNull { it.createdAt }

    public suspend fun nextRetryAt(): Long? = openCaptures()
        .filter { it.state == CaptureState.QUEUED ||
            (it.state == CaptureState.FAILED && it.failedAttempts < Backoff.MAX_ATTEMPTS) }
        .mapNotNull { it.retryNotBefore }.minOrNull()

    public suspend fun recordRetry(id: String, failedAttempts: Int, notBefore: Long?) {}

    /** SQL stores override this with one transaction; simple doubles may compose the writes. */
    public suspend fun updateStateAndRetry(id: String, state: CaptureState, attempts: Int, due: Long?) {
        recordRetry(id, attempts, due)
        updateState(id, state)
    }

    public suspend fun capturesForDay(tripId: String, day: LocalDay): List<Capture>
    public suspend fun delete(id: String)

    /**
     * Writes the whole editable surface of a capture in one statement. Used by the
     * detail page, where someone corrects a figure the OCR got wrong minutes after
     * the fact — the amount and its currency must move together or not at all.
     */
    public suspend fun updateDetail(
        id: String,
        amountMinor: Long?,
        currencyCode: String?,
        merchant: String?,
        category: String?,
        note: String?,
    )

    /**
     * Pins the rate an amount was confirmed at to the capture.
     *
     * The default body is deliberate: a repository that does not persist rates —
     * the in-memory double in a test that only exercises the queue — keeps
     * compiling and keeps working, and the real store writes the two columns. A
     * rate is not the record the way the amount is; losing it must never lose the
     * photograph.
     */
    public suspend fun recordRate(id: String, rateScaled: Long?, rateDate: String?) {}

    /** Category totals for the trip, largest first, with an uncategorised row. */
    public suspend fun categoryTotals(tripId: String): List<com.ariadne.model.CategoryTotal>
}

/** In-memory implementation: the test double, and the shape every driver must match. */
public class InMemoryCaptureRepository(
    initial: List<Capture> = emptyList(),
) : CaptureRepository {
    private val items = initial.associateBy { it.id }.toMutableMap()

    override suspend fun insert(capture: Capture) {
        items[capture.id] = capture
    }

    override suspend fun updateState(id: String, state: CaptureState) {
        items[id]?.let { items[id] = it.copy(state = state) }
    }

    override suspend fun updateDetails(
        id: String,
        amountMinor: Long?,
        currencyCode: String?,
        merchant: String?,
        markedNoAmount: Boolean,
        confirmedAt: Long?,
    ) {
        items[id]?.let {
            items[id] = it.copy(
                amountMinor = amountMinor,
                currency = currencyCode?.let(com.ariadne.model.CurrencyCode::of),
                merchant = merchant,
                markedNoAmount = markedNoAmount,
                confirmedAt = confirmedAt,
            )
        }
    }

    override suspend fun recordRate(id: String, rateScaled: Long?, rateDate: String?) {
        items[id]?.let {
            items[id] = it.copy(
                rateScaled = rateScaled,
                rateDate = rateDate?.let { com.ariadne.model.LocalDay.parseOrNull(it) },
            )
        }
    }

    override suspend fun recordRetry(id: String, failedAttempts: Int, notBefore: Long?) {
        items[id]?.let { items[id] = it.copy(failedAttempts = failedAttempts, retryNotBefore = notBefore) }
    }

    override suspend fun findById(id: String): Capture? = items[id]

    override suspend fun openCaptures(): List<Capture> = items.values.filter { it.state.isOpen }

    override suspend fun capturesForDay(tripId: String, day: LocalDay): List<Capture> =
        items.values.filter { it.tripId == tripId && it.localDate == day }

    override suspend fun delete(id: String) {
        items.remove(id)
    }

    override suspend fun updateDetail(
        id: String,
        amountMinor: Long?,
        currencyCode: String?,
        merchant: String?,
        category: String?,
        note: String?,
    ) {
        items[id]?.let {
            items[id] = it.copy(
                amountMinor = amountMinor,
                currency = currencyCode?.let(com.ariadne.model.CurrencyCode::of),
                merchant = merchant,
                category = com.ariadne.model.Category.ofOrNull(category),
                note = note,
            )
        }
    }

    /**
     * No FX table here, so totals are reported per category in raw base-currency
     * units. The interface allows that: a caller without rates must not invent a
     * conversion, and this repository never has rates.
     */
    override suspend fun categoryTotals(tripId: String): List<com.ariadne.model.CategoryTotal> =
        items.values
            .filter { it.tripId == tripId && it.amountMinor != null && it.state.isFinished }
            .groupBy { it.category }
            .map { (category, list) ->
                com.ariadne.model.CategoryTotal(
                    category = category,
                    captures = list.size,
                    baseMinor = list.sumOf { it.amountMinor ?: 0L },
                )
            }
            .sortedByDescending { it.baseMinor }
}
