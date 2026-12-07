package com.ariadne.extract

import com.ariadne.model.CurrencyCode
import com.ariadne.model.LocalDay
import com.ariadne.queue.CaptureRepository
import com.ariadne.queue.Outbox
import com.ariadne.queue.QueueEvent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import com.ariadne.model.CaptureState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Best-effort extraction, off the capture path.
 *
 * OCR failure does not delete a capture or its photo: it leaves a human-editable
 * row for Close Day. drain() schedules work without blocking the shutter;
 * suspend entry points propagate cancellation and may report storage failures.
 */
public class ExtractionService(
    private val recognizer: TextRecognizer,
    private val repository: CaptureRepository,
    private val outbox: Outbox,
    private val parserFor: (CurrencyCode) -> ReceiptParser,
    private val baseCurrency: () -> CurrencyCode,
    private val extractionDispatcher: CoroutineDispatcher,
    private val retryDelayMillis: (attempt: Int) -> Long = { com.ariadne.queue.Backoff.delayMillis(it) },
    private val onSettled: suspend () -> Unit = {},
    parentScope: CoroutineScope? = null,
    private val rememberedCategory: suspend (String) -> com.ariadne.model.Category? = { null },
    private val categorizeReceipt: (suspend (text: String, merchant: String?) -> com.ariadne.model.Category?)? = null,
) {
    private val scope = CoroutineScope(
        (parentScope?.coroutineContext ?: extractionDispatcher) +
            SupervisorJob(parentScope?.coroutineContext?.get(Job)) + extractionDispatcher,
    )
    private val _lastOutcome = MutableStateFlow<ExtractionOutcome?>(null)
    public val lastOutcome: StateFlow<ExtractionOutcome?> = _lastOutcome

    // OCR alternatives are a bounded session cache, not a second receipt database.
    // After restart the persisted top suggestion remains; explicit reread restores alternatives.
    private val choices = MutableStateFlow<Map<String, List<com.ariadne.model.AmountCandidate>>>(emptyMap())
    public fun candidatesFor(id: String): List<com.ariadne.model.AmountCandidate> = choices.value[id].orEmpty()
    private val suggestedDates = MutableStateFlow<Map<String, LocalDay>>(emptyMap())
    /** OCR dates are session-only hints, never silently moved into the record. */
    public fun suggestedDateFor(id: String): LocalDay? = suggestedDates.value[id]
    private val taxHints = MutableStateFlow<Map<String, TaxHint>>(emptyMap())
    public fun taxHintFor(id: String): TaxHint? = taxHints.value[id]

    private val requests = Channel<Unit>(Channel.CONFLATED)
    // One owner, not a volatile check-then-set. A request arriving during an empty
    // scan remains in the channel; there is no lost-wakeup window at loop exit.
    private val worker = scope.launch(start = CoroutineStart.LAZY) {
        for (request in requests) {
            while (isActive) {
                try {
                    val next = outbox.nextForExtraction()
                    if (next != null) {
                        if (next.state == CaptureState.FAILED) outbox.apply(next.id, QueueEvent.Retried)
                        extractOne(next.id, next.photoPath)
                    } else {
                        val wait = outbox.nextRetryDelay() ?: break
                        // Backoff only waits when no ready capture exists. New arrivals wake it.
                        withTimeoutOrNull(wait) { requests.receive() }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    _lastOutcome.value = ExtractionOutcome.Failed(failure.message ?: "Extraction storage failed")
                    // Do not spin on a broken store. The next explicit drain request retries.
                    break
                }
            }
        }
    }

    public fun drain() {
        if (requests.trySend(Unit).isSuccess) worker.start()
    }

    public fun close() {
        requests.close()
        scope.cancel()
        choices.value = emptyMap()
        suggestedDates.value = emptyMap()
        taxHints.value = emptyMap()
    }

    /** Manual reread must explicitly requeue an editable row, never bypass the claim. */
    public suspend fun reread(id: String, photoPath: String): Boolean {
        if (!outbox.requestRetry(id)) return false
        extractOne(id, photoPath)
        return true
    }

    /** An atomic state claim prevents two callers from recognizing the same row. */
    public suspend fun extractOne(id: String, photoPath: String) {
        if (outbox.apply(id, QueueEvent.ExtractionStarted) != CaptureState.EXTRACTING) return
        try {
            val outcome = try {
                extract(photoPath)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                ExtractionOutcome.Failed(failure.message ?: "recognizer threw")
            }
            currentCoroutineContext().ensureActive()
            _lastOutcome.value = outcome
            val committed = when (outcome) {
                is ExtractionOutcome.Failed -> outbox.completeExtraction(
                    id, QueueEvent.ExtractionFailed(outcome.reason),
                    retryDelay = retryDelayMillis(outbox.failuresFor(id) + 1),
                )
                is ExtractionOutcome.Nothing -> outbox.completeExtraction(
                    id, QueueEvent.ExtractionFoundAmount(confident = false),
                ) { current ->
                    // A weak reading is still useful as an explicitly unconfirmed suggestion.
                    // It must not vanish just because it missed the parser's auto-fill floor.
                    val candidate = outcome.candidates.firstOrNull()
                    val merchant = outcome.merchant ?: current.merchant
                    val category = current.category ?: (categorizeReceipt?.invoke(outcome.text, merchant)
                        ?: merchant?.let { rememberedCategoryOrNull(it) })
                    repository.updateDetail(id, candidate?.amountMinor ?: current.amountMinor,
                        candidate?.currency?.code ?: current.currency?.code, merchant, category?.name, current.note)
                    repository.recordOcrQuality(id, outcome.confidence, false)
                }
                is ExtractionOutcome.AmountOnly, is ExtractionOutcome.AmountAndMerchant -> {
                    val merchant = outcome.merchantOrNull
                    outbox.completeExtraction(id, QueueEvent.ExtractionFoundAmount(
                        confident = merchant != null || outcome.confidence >= ReceiptParser.MERCHANT_MIN_CONFIDENCE,
                    )) { current ->
                        val ranked = outcome.candidates
                        val clear = outcome.confidence >= 0.55 && ranked.firstOrNull()?.reason == "Total line" &&
                            (ranked.size == 1 || ranked[0].confidence - ranked[1].confidence >= 0.15)
                        repository.recordOcrQuality(id, outcome.confidence, clear)
                        repository.updateDetails(id, outcome.amountMinorOrNull, outcome.currencyOrNull?.code,
                            merchant, markedNoAmount = false, confirmedAt = null)
                        val suggested = if (current.category == null) {
                            val text = when (outcome) {
                                is ExtractionOutcome.AmountAndMerchant -> outcome.text
                                is ExtractionOutcome.AmountOnly -> outcome.text
                                else -> ""
                            }
                            categorizeReceipt?.invoke(text, merchant)
                                ?: (if (merchant != null) rememberedCategoryOrNull(merchant) else null)
                        } else null
                        if (current.category == null && suggested != null) {
                            repository.updateDetail(id, outcome.amountMinorOrNull, outcome.currencyOrNull?.code,
                                merchant, suggested.name, current.note)
                        }
                    }
                }
            }
            if (committed) {
                val date = when (outcome) {
                    is ExtractionOutcome.AmountAndMerchant -> outcome.date
                    is ExtractionOutcome.AmountOnly -> outcome.date
                    else -> null
                }
                taxHints.update { previous ->
                    val next = previous - id
                    val tax = outcome.taxHint
                    if (tax == null) next else next.entries.toList().takeLast(63).associate { it.key to it.value } + (id to tax)
                }
                suggestedDates.update { previous ->
                    val next = previous - id
                    if (date == null) next else next.entries.toList().takeLast(63).associate { it.key to it.value } + (id to date)
                }
            }
            if (committed) choices.update { previous ->
                val next = previous - id
                if (outcome.candidates.isEmpty()) next else
                    (next.entries.toList().takeLast(63).associate { it.key to it.value } + (id to outcome.candidates))
            }
        } finally {
            // Cancellation is lifecycle control, never an OCR failure or a disposed-UI refresh.
            if (currentCoroutineContext().isActive) {
                try { onSettled() } catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { /* the committed capture must survive a UI refresh failure */ }
            }
        }
    }

    private suspend fun rememberedCategoryOrNull(merchant: String): com.ariadne.model.Category? = try {
        rememberedCategory(merchant)
    } catch (cancelled: CancellationException) { throw cancelled }
    catch (_: Exception) { null } // Memory lookup must not turn otherwise readable OCR into failure.

    private suspend fun extract(photoPath: String): ExtractionOutcome = withContext(extractionDispatcher) {
        when (val result = recognizer.recognize(photoPath)) {
            is OcrResult.Failure -> ExtractionOutcome.Failed(result.reason)
            is OcrResult.Text -> parserFor(baseCurrency()).parse(result.lines)
        }
    }

    public companion object {
        /** No-op recognizer for Wasm and for platforms where OCR is not yet wired. */
        public fun unavailable(reason: String): TextRecognizer = object : TextRecognizer {
            override suspend fun recognize(imagePath: String): OcrResult = OcrResult.Failure(reason)
        }

        /** Date helper so callers do not have to reach into the model layer. */
        public fun dateOrNull(day: LocalDay?): LocalDay? = day
    }
}
