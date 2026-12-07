package com.ariadne.app

import com.ariadne.fx.Tally
import com.ariadne.model.Capture
import com.ariadne.model.Category
import com.ariadne.model.CaptureState as CaptureStatus
import com.ariadne.model.CurrencyCode
import com.ariadne.model.LocalDay
import com.ariadne.model.Money
import com.ariadne.model.RecordDates
import com.ariadne.model.Trip
import com.ariadne.queue.QueueEvent
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException


internal class LedgerState {
    internal var lastDeleted: DeletedPhoto? = null
    internal var lastEdit: EditSnapshot? = null
    internal var noticeSeq = 0L

    internal data class EditSnapshot(
        val id: String,
        val day: LocalDay,
        val amountMinor: Long?,
        val currency: String?,
        val merchant: String?,
        val category: String?,
        val note: String?,
        val rateScaled: Long?,
        val rateDate: String?,
        val state: CaptureStatus,
    )

    internal fun AppModel.settleOutstandingTripImpl() {
        val trip = _state.value.trip ?: return
        scope.launch {
            val day = store.capturesForTrip(trip.id).filter(com.ariadne.model.DayReconciliation::pending)
                .minByOrNull { it.localDate.iso }?.localDate
            if (day != null) { openCloseDay(day); previewDayReconciliation(day) }
            else finishTripClosing(false)
        }
    }

    internal fun AppModel.previewDayReconciliationImpl(day: LocalDay? = null) {
        val trip = _state.value.trip ?: return
        if (trip.isClosed) return
        val target = day ?: (_state.value.route as? Route.CloseDay)?.day ?: _state.value.today ?: return
        scope.launch {
            refreshDay(target)
            _state.value = _state.value.copy(reconcilePreview = store.capturesForDay(trip.id, target)
                .filter(com.ariadne.model.DayReconciliation::pending).sortedWith(compareBy<Capture> { it.createdAt }.thenBy { it.id }))
            go(Route.CloseDay(target))
        }
    }

    internal fun AppModel.dismissReconciliationImpl() { _state.value = _state.value.copy(reconcilePreview = null) }

    internal fun AppModel.confirmReconciliationPreviewImpl() {
        val preview = _state.value.reconcilePreview ?: return
        val trip = _state.value.trip ?: return
        if (trip.isClosed) return
        scope.launch {
            var confirmed = 0
            for (capture in preview.filter(com.ariadne.model.DayReconciliation::ready)) {
                if (outbox.editCapture(capture.id, confirm = true,
                        expectedReviewKey = com.ariadne.model.DayReconciliation.key(capture)) { current ->
                    store.updateDetails(current.id, current.amountMinor, current.currency?.code, current.merchant, false, clock.nowMillis())
                    current.currency?.let { pinRate(current, current.amountMinor, it) }
                }) confirmed++
            }
            _state.value = _state.value.copy(reconcilePreview = null)
            val day = preview.firstOrNull()?.localDate ?: _state.value.today ?: trip.startDate
            refreshDay(day)
            selectStackIndex(0)
            say("$confirmed frames settled. Any exceptions remain in the review sequence.")
            if (_state.value.stack.isEmpty() && trip.phase == com.ariadne.model.TripPhase.CLOSING) go(Route.TripCard(trip.id))
        }
    }

    internal fun AppModel.setReimbursableImpl(id: String, value: Boolean?) {
        scope.launch { store.setReimbursable(id, value); refreshDetailMetadata() }
    }

    internal fun AppModel.openCloseDayImpl(day: LocalDay? = null) {
        val trip = _state.value.trip ?: return
        scope.launch {
            val today = clock.today()
            val asked = day ?: today
            // Closing a day is filing everything on it, so it obeys the same rule as
            // the shutter: only a day that has happened can be closed.
            if (!RecordDates.isFiled(asked, today)) {
                say("That day hasn't happened yet. A day is closed after it, not before.")
                return@launch
            }
            val target = asked.coerceInto(trip)
            refreshDay(target)
            go(Route.CloseDay(target))
        }
    }

    internal fun AppModel.typeAmountImpl(digit: Char) {
        val current = _state.value.amountInput
        if (digit == '.') {
            if (current.contains('.')) return
            _state.value = _state.value.copy(amountInput = if (current.isEmpty()) "0." else current + ".")
            return
        }
        if (digit !in '0'..'9') return
        if (current.length >= 9) return
        _state.value = _state.value.copy(amountInput = current + digit)
    }

    internal fun AppModel.backspaceImpl() {
        val current = _state.value.amountInput
        _state.value = _state.value.copy(amountInput = current.dropLast(1))
    }

    internal fun AppModel.selectStackIndexImpl(index: Int) {
        val stack = _state.value.stack
        if (index !in stack.indices) return
        val capture = stack[index]
        val currency = capture.currency ?: _state.value.trip?.baseCurrency
        val amountMinor = capture.amountMinor
        _state.value = _state.value.copy(
            stackIndex = index,
            amountInputCurrency = null,
            amountInput = if (amountMinor != null && currency != null) {
                Money.ofMinor(amountMinor).format(currency, grouping = false)
            } else {
                ""
            },
        )
    }

    internal fun AppModel.nextImpl() = selectStackIndex((_state.value.stackIndex + 1).coerceAtMost(_state.value.stack.lastIndex.coerceAtLeast(0)))

    internal fun AppModel.previousImpl() = selectStackIndex((_state.value.stackIndex - 1).coerceAtLeast(0))

/**
     * Pins the rate a confirmed amount was converted at to the capture row.
     *
     * Called from every door that confirms a figure — the stack, "confirm all
     * ready", the detail page. One helper, because the ₹2,605 bug was three pages
     * converting the same captures at three different dates: the day being read,
     * the trip's first capture, and the trip's start date.
     *
     * The rate is looked up on the capture's own day, so a receipt photographed in
     * Bangkok is converted at Bangkok's rate for that day, and is never revisited
     * when the rate table moves. No rate available is recorded as such: the amount
     * stays, and the total names it as unconverted instead of quietly pretending.
     */
    internal suspend fun AppModel.pinRateImpl(capture: Capture, amountMinor: Long?, currency: CurrencyCode) {
        val trip = _state.value.trip ?: return
        if (amountMinor == null || currency == trip.baseCurrency) {
            // Nothing to convert: clear any stale snapshot so a currency edit
            // cannot leave an old rate attached to a rupee amount.
            store.recordRate(capture.id, null, null)
            return
        }
        val day = capture.localDate
        val rate = fx.rateOrNull(currency, trip.baseCurrency, day)
        store.recordRate(capture.id, rate, if (rate == null) null else day.iso)
    }

/**
     * Confirm the card on screen. Two taps from card open at most: the amount is
     * pre-filled when extraction was confident, so Confirm alone is often enough.
     */
    internal fun AppModel.confirmCurrentImpl(noAmount: Boolean = false) {
        val capture = _state.value.current ?: return
        val currentIndex = _state.value.stackIndex
        val currency = _state.value.amountInputCurrency ?: capture.currency ?: _state.value.trip?.baseCurrency ?: CurrencyCode.of("INR")
        val parsed = if (noAmount) null else Money.parseOrNull(_state.value.amountInput, currency)
        scope.launch {
            if (!outbox.editCapture(capture.id, confirm = true, noAmount = noAmount) {
                store.updateDetails(
                    id = capture.id,
                    amountMinor = parsed?.minorUnits,
                    currencyCode = if (noAmount) null else currency.code,
                    merchant = capture.merchant,
                    markedNoAmount = noAmount,
                    confirmedAt = clock.nowMillis(),
                )
                pinRate(capture, parsed?.minorUnits, currency)
            }) return@launch
            val day = capture.localDate
            refreshDay(day)
            if (store.findById(capture.id)?.integrityIssues?.isNotEmpty() == true) {
                say("Saved for review, not counted. Check the flag on this expense.")
                return@launch
            }
            val remaining = _state.value.stack.filter { it.id != capture.id }
            _state.value = _state.value.copy(stack = remaining)
            if (remaining.isEmpty()) {
                _state.value = _state.value.copy(route = Route.Record(day), amountInput = "", stackIndex = 0)
            } else {
                selectStackIndex(currentIndex.coerceAtMost(remaining.lastIndex))
            }
        }
        // Ported from the KMP contest starter kit: offer the trusted in-app review
        // after the first confirmed card — best effort, never blocking.
        runCatching { reviewManager.requestReview() }
    }

    internal fun AppModel.rejectCurrentExtractedAmountImpl() {
        val capture = _state.value.current ?: return
        if (!capture.hasUnconfirmedAmount) return

        _state.value = _state.value.copy(
            stack = _state.value.stack.map {
                if (it.id == capture.id) it.copy(amountMinor = null) else it
            },
            amountInput = "",
        )
        scope.launch {
            store.updateDetails(
                id = capture.id,
                amountMinor = null,
                currencyCode = capture.currency?.code,
                merchant = capture.merchant,
                markedNoAmount = false,
                confirmedAt = null,
            )
            refreshDay(capture.localDate)
        }
    }

    internal fun AppModel.confirmRestAsNoAmountImpl() {
        val stack = _state.value.stack
        if (stack.isEmpty()) return
        val now = clock.nowMillis()
        val day = (state.value.route as? Route.CloseDay)?.day ?: state.value.today ?: stack.first().localDate
        scope.launch {
            stack.forEach { capture ->
                outbox.editCapture(capture.id, confirm = true, noAmount = true) { current ->
                    store.updateDetails(current.id, null, null, current.merchant, true, now)
                }
            }
            refreshDay(day)
            _state.value = _state.value.copy(stack = emptyList(), stackIndex = 0, amountInput = "", route = Route.Record(day))
        }
    }

    internal fun AppModel.isReadyToConfirmImpl(capture: Capture): Boolean =
        !capture.markedNoAmount && capture.integrityIssues.isEmpty() &&
            capture.amountMinor != null &&
            !capture.hasUnconfirmedAmount &&
            capture.state != CaptureStatus.QUEUED &&
            capture.state != CaptureStatus.EXTRACTING

    internal fun AppModel.confirmReadyInStackImpl() = previewDayReconciliation()

    internal fun AppModel.closeDayImpl(day: LocalDay? = null) {
        val trip = _state.value.trip ?: return
        // Same rule as the shutter: a closed trip cannot be closed again, and its
        // days may not be re-filed into a finished record.
        if (trip.isClosed) return
        val asked = day ?: (_state.value.route as? Route.CloseDay)?.day ?: clock.today()
        if (!RecordDates.isFiled(asked, clock.today())) {
            say("That day hasn't happened yet. A day is closed after it, not before.")
            return
        }
        scope.launch {
            val target = asked
            if (store.capturesForDay(trip.id, target).any { it.integrityIssues.isNotEmpty() }) {
                say("Review the flagged expenses before closing this day.")
                return@launch
            }
            store.capturesForDay(trip.id, target).forEach { capture ->
                if (capture.state.isOpen) {
                    // An untouched capture is not silently dropped: it becomes a
                    // no-amount record the human can still edit.
                    outbox.apply(capture.id, QueueEvent.MarkedNoAmount)
                    outbox.apply(capture.id, QueueEvent.Confirmed)
                }
                outbox.apply(capture.id, QueueEvent.Archived)
            }
            store.closeDay(trip.id, target, clock.nowMillis())
            refreshDay(target)
            _state.value = _state.value.copy(route = Route.Record(target), dayCards = store.dayCards(trip.id))
        }
    }

/**
     * Open one photograph.
     *
     * [from] is where Back goes: the day's record, or the search that found it.
     * Search state is not cleared on the way in, so returning lands on the same
     * list with the same query.
     */
    internal fun AppModel.openDetailImpl(captureId: String, from: DetailOrigin = DetailOrigin.Record) {
        scope.launch {
            val capture = store.findById(captureId) ?: return@launch
            go(Route.Detail(captureId))
            _state.value = _state.value.copy(
                detailOrigin = from,
                detailAmountEdited = false,
                detail = capture,
                ocrCandidates = _state.value.ocrCandidates + (capture.id to extraction.candidatesFor(capture.id)),
                ocrSuggestedDate = extraction.suggestedDateFor(capture.id),
                ocrTaxHint = extraction.taxHintFor(capture.id),
                detailAmount = amountBuffer(capture),
                detailMerchant = capture.merchant ?: "",
                detailNote = capture.note ?: "",
                detailCategory = capture.category,
            )
        }
    }

    internal fun AppModel.amountBufferImpl(capture: Capture): String {
        val minor = capture.amountMinor ?: return ""
        val currency = capture.currency ?: return ""
        return Money.ofMinor(minor).format(currency, grouping = false)
    }

    internal fun AppModel.chooseDetailAmountCandidateImpl(candidate: com.ariadne.model.AmountCandidate) {
        val capture = _state.value.detail ?: return
        if (_state.value.trip?.isClosed == true || !capture.state.isOpen ||
            candidate !in extraction.candidatesFor(capture.id)) return
        _state.value = _state.value.copy(
            detailAmountEdited = true,
            detail = capture.copy(currency = candidate.currency),
            detailAmount = Money.ofMinor(candidate.amountMinor).format(candidate.currency, false),
        )
    }

    internal fun AppModel.chooseCurrentAmountCandidateImpl(candidate: com.ariadne.model.AmountCandidate) {
        val capture = _state.value.current ?: return
        if (_state.value.trip?.isClosed == true || !capture.state.isOpen ||
            candidate !in extraction.candidatesFor(capture.id)) return
        // Draft currency travels with the chosen figure, without mutating the stored receipt.
        _state.value = _state.value.copy(
            amountInputCurrency = candidate.currency,
            amountInput = Money.ofMinor(candidate.amountMinor).format(candidate.currency, false),
        )
    }

    internal fun AppModel.editDetailAmountImpl(digit: Char) {
        _state.value = _state.value.copy(detailAmountEdited = true)
        val current = _state.value.detailAmount
        if (digit == '.') {
            if (current.contains('.')) return
            _state.value = _state.value.copy(detailAmount = if (current.isEmpty()) "0." else current + ".")
            return
        }
        if (digit !in '0'..'9') return
        if (current.length >= 9) return
        _state.value = _state.value.copy(detailAmount = current + digit)
    }

    internal fun AppModel.clearDetailAmountDigitImpl() {
        _state.value = _state.value.copy(detailAmount = _state.value.detailAmount.dropLast(1), detailAmountEdited = true)
    }

/**
     * "Yes, that is the figure": the extracted amount becomes the typed amount and
     * is saved. One call, because it is one decision by the person, not two.
     */
    internal fun AppModel.acceptDetailSuggestionImpl() {
        val capture = _state.value.detail ?: return
        val minor = capture.amountMinor ?: return
        val currency = capture.currency ?: _state.value.trip?.baseCurrency ?: CurrencyCode.of("INR")
        _state.value = _state.value.copy(
            detailAmount = Money.ofMinor(minor).format(currency, grouping = false),
        )
        saveDetail()
    }

    internal fun AppModel.rejectDetailExtractedAmountImpl() {
        val capture = _state.value.detail ?: return
        if (!capture.hasUnconfirmedAmount) return
        _state.value = _state.value.copy(
            detailAmountEdited = true,
            detail = capture.copy(amountMinor = null),
            detailAmount = "",
        )
        scope.launch {
            store.updateDetails(
                id = capture.id,
                amountMinor = null,
                currencyCode = capture.currency?.code,
                merchant = capture.merchant,
                markedNoAmount = false,
                confirmedAt = null,
            )
            refreshDay(capture.localDate)
        }
    }

/**
     * The amount, said out loud.
     *
     * A spoken figure is a decision, not a reading, so it lands confirmed: the entry
     * stops asking, and the day's figure moves. The capture is resolved the way the
     * sheet resolves it — the one the shutter just kept, else the one being edited,
     * else the top of the stack — so the microphone works wherever the person is.
     */
    internal fun AppModel.hearAmountImpl(minor: Long, currency: CurrencyCode?) {
        if (minor <= 0L) return
        val state = _state.value
        val id = state.sheetCaptureId ?: state.detail?.id ?: state.stack.firstOrNull()?.id ?: return
        val capture = state.dayCapturesAll.values.asSequence().flatten().firstOrNull { it.id == id }
            ?: state.detail?.takeIf { it.id == id }
            ?: state.stack.firstOrNull { it.id == id }
            ?: return
        val code = currency ?: capture.currency ?: state.trip?.baseCurrency ?: CurrencyCode.of("INR")
        scope.launch {
            if (!outbox.editCapture(capture.id, confirm = true) {
                store.updateDetails(
                    id = capture.id,
                    amountMinor = minor,
                    currencyCode = code.code,
                    merchant = capture.merchant,
                    markedNoAmount = false,
                    confirmedAt = clock.nowMillis(),
                )
                pinRate(capture, minor, code)
            }) return@launch
            refreshDay(capture.localDate)
            val fresh = _state.value.dayCapturesAll.values.asSequence()
                .flatten().firstOrNull { it.id == capture.id }
            if (fresh != null) {
                _state.value = _state.value.copy(
                    detail = _state.value.detail?.let { if (it.id == fresh.id) fresh else it },
                )
            }
        }
    }

    internal fun AppModel.editDetailMerchantImpl(text: String) {
        _state.value = _state.value.copy(detailMerchant = text.take(60))
    }

    internal fun AppModel.editDetailNoteImpl(text: String) {
        _state.value = _state.value.copy(detailNote = text.take(ExpenseNotes.Limit))
    }

    internal fun AppModel.chooseCategoryImpl(category: Category?) {
        val current = _state.value.detailCategory
        _state.value = _state.value.copy(detailCategory = if (current == category) null else category)
    }

    internal fun AppModel.changeDetailCurrencyImpl(code: String) {
        val currency = CurrencyCode.parseOrNull(code) ?: return
        val capture = _state.value.detail ?: return
        // Re-parse the typed figure in the new currency's scale, so 12.5 THB does
        // not become 12.5 JPY.
        val minor = Money.parseOrNull(_state.value.detailAmount, currency)?.minorUnits
        _state.value = _state.value.copy(
            detailAmountEdited = true,
            detail = capture.copy(currency = currency),
            detailAmount = minor?.let { Money.ofMinor(it).format(currency, grouping = false) }
                ?: _state.value.detailAmount,
        )
    }

/**
     * What the typed figure will become, for the two figures the sheet prints.
     *
     * Deliberately a pure read of the current state: the sheet asks on every
     * keystroke, so this must not touch the store, the network or the clock's
     * expensive paths. The rate is the same one [saveDetail] will pin, looked up for
     * today rather than for the capture's day — because the figure has not been
     * saved yet, and today is the day it will be.
     */
    internal fun AppModel.sheetPreviewImpl(): SheetPreview? {
        val state = _state.value
        val trip = state.trip ?: return null
        val capture = state.detail ?: return null
        val typed = state.detailAmount
        val from = capture.currency ?: trip.baseCurrency
        // The pair is shown for the machine's reading too, not only for a typed
        // figure: the whole point is knowing what the suggestion is worth before
        // saying yes to it.
        val money = if (typed.isNotEmpty()) {
            Money.parseOrNull(typed, from) ?: return null
        } else {
            capture.amountMinor?.let(Money::ofMinor) ?: return null
        }
        if (from == trip.baseCurrency) {
            return SheetPreview(typed = typed, from = from, base = money, rateLabel = null, sameCurrency = true)
        }
        val scaled = fx.rateOrNull(from, trip.baseCurrency, state.today ?: clock.today())
            ?: return SheetPreview(typed = typed, from = from, base = null, rateLabel = null, sameCurrency = false)
        val converted = fx.convertAt(money, from, trip.baseCurrency, scaled)
        return SheetPreview(
            typed = typed,
            from = from,
            base = if (converted.applied) converted.amount else null,
            rateLabel = "1 ${from.code} \u2248 ${formatScaled(scaled)} ${trip.baseCurrency.code}",
            sameCurrency = false,
        )
    }

/**
     * Read the photograph again.
     *
     * The amount the right-hand machine found is a suggestion, and when it is wrong
     * the person currently has to retype it. This re-runs the same extraction the
     * shutter ran, against the same file, and leaves the sheet holding whatever came
     * back — a new suggestion, nothing, or a failure, all of which the sheet already
     * knows how to show. A figure the person typed is not preserved: the whole point
     * of the tap is that the machine's reading replaces the field.
     */
    internal fun AppModel.reExtractCurrentImpl() {
        val capture = _state.value.detail ?: return
        if (_state.value.trip?.isClosed == true) return
        if (_state.value.busy) return
        scope.launch {
            _state.value = _state.value.copy(busy = true)
            runCatching {
                if (!extraction.reread(capture.id, capture.photoPath)) {
                    say("This photograph is already being read or has been settled.")
                }
            }.onFailure(::report)
            val fresh = runCatching { store.findById(capture.id) }.getOrNull()
            runCatching { refreshDay(capture.localDate) }
            _state.value.trip?.let { loadTripDays(it) }
            _state.value = _state.value.copy(
                busy = false,
                detail = fresh ?: _state.value.detail,
                ocrCandidates = _state.value.ocrCandidates + (capture.id to extraction.candidatesFor(capture.id)),
                ocrSuggestedDate = extraction.suggestedDateFor(capture.id),
                ocrTaxHint = extraction.taxHintFor(capture.id),
                detailAmountEdited = false,
                detailAmount = fresh?.let(::amountBuffer).orEmpty(),
                detailMerchant = fresh?.merchant ?: "",
                detailCategory = fresh?.category,
            )
        }
    }

    internal fun AppModel.armEntryDeletionImpl() {
        if (_state.value.busy || _state.value.trip?.isClosed != false) return
        _state.value = _state.value.copy(entryDeleteArmed = !_state.value.entryDeleteArmed)
    }

    internal fun AppModel.entryDeleteArmedOffImpl() {
        _state.value = _state.value.copy(entryDeleteArmed = false)
    }

    internal fun AppModel.deleteEntryNowImpl() {
        val capture = _state.value.detail ?: return
        if (!_state.value.entryDeleteArmed || _state.value.busy || _state.value.trip?.isClosed != false) return
        _state.value = _state.value.copy(busy = true)
        scope.launch {
            try {
                val deleted = photoLifecycle.deleteForRestore(capture.id)
                lastDeleted = deleted
                _state.value = _state.value.copy(detail = null,
                    sheetCaptureId = null, entryDeleteArmed = false)
                refreshAfterDeletion(capture.localDate)
                if (!back()) openRecord(capture.localDate)
                _state.value = _state.value.copy(busy = false)
                say("Photograph deleted.", actionLabel = "Restore", kind = NoticeKind.RESTORE, millis = 15_000)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                _state.value = _state.value.copy(busy = false, entryDeleteArmed = false)
                report(failure)
                say("The photograph could not be deleted. Please try again.")
            }
        }
    }

    internal suspend fun AppModel.refreshAfterDeletionImpl(day: LocalDay) {
        // Refresh failures cannot change a successful delete/restore into a false failure.
        _state.value.trip?.let { trip ->
            runCatching {
                index.rebuild(store.confirmedForTrip(trip.id))
                search(_state.value.searchQuery)
            }.onFailure(::report)
            runCatching { refreshDay(day) }.onFailure(::report)
            runCatching { loadTripDays(trip) }.onFailure(::report)
        }
    }

    internal fun AppModel.restoreDeletedEntryImpl() {
        val deleted = lastDeleted ?: return
        if (_state.value.busy) return
        _state.value = _state.value.copy(busy = true)
        scope.launch {
            try {
                val restored = photoLifecycle.restore(deleted)
                lastDeleted = null
                refreshAfterDeletion(restored.localDate)
                _state.value = _state.value.copy(busy = false)
                extraction.drain()
                say("Photograph restored.")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                _state.value = _state.value.copy(busy = false)
                report(failure)
                // Keep the same snapshot available for a transient storage failure.
                lastDeleted = deleted
                say("Could not restore. Try again before leaving the app.", "Restore", NoticeKind.RESTORE, 15_000)
            }
        }
    }

    internal fun AppModel.closeDetailImpl() {
        // Back, not a guessed destination: the detail page no longer has to
        // remember where it came from, because the stack does.
        if (back()) return
        when (_state.value.detailOrigin) {
            DetailOrigin.Search -> go(Route.Search)
            // openRecord refreshes the day and its cards, so the record shows the
            // edit that was just made.
            DetailOrigin.Record -> openRecord(_state.value.detail?.localDate)
        }
    }

    internal fun AppModel.sayImpl(
        text: String,
        actionLabel: String? = null,
        kind: NoticeKind = NoticeKind.UNDO,
        // Long enough to read and reach, short enough that a stale offer never sits
        // there claiming to undo something three edits ago. A reminder is not an
        // offer about the last tap, so it is allowed to sit a little longer.
        millis: Long = 9_000,
    ) {
        if (kind != NoticeKind.RESTORE) lastDeleted = null
        noticeSeq += 1
        val id = noticeSeq
        _state.value = _state.value.copy(notice = Notice(text, actionLabel, id, kind))
        scope.launch {
            kotlinx.coroutines.delay(millis)
            if (_state.value.notice?.id == id) {
                _state.value = _state.value.copy(notice = null)
                lastDeleted = null
            }
        }
    }

    internal fun AppModel.dismissNoticeImpl() {
        lastDeleted = null
        _state.value = _state.value.copy(notice = null)
        lastEdit = null
    }

/**
     * Take the last edit back.
     *
     * Restores the row as it was — amount, currency, merchant, category, note, the
     * pinned rate and the queue state — and re-derives the day and the index from
     * the store rather than patching the UI's copy. One write per column group, in
     * the order the record has always used.
     */
    internal fun AppModel.undoLastEditImpl() {
        val snapshot = lastEdit ?: return
        lastEdit = null
        _state.value = _state.value.copy(notice = null)
        scope.launch {
            store.updateDetail(
                id = snapshot.id,
                amountMinor = snapshot.amountMinor,
                currencyCode = snapshot.currency,
                merchant = snapshot.merchant,
                category = snapshot.category,
                note = snapshot.note,
            )
            store.recordRate(snapshot.id, snapshot.rateScaled, snapshot.rateDate)
            store.updateState(snapshot.id, snapshot.state)
            val restored = store.findById(snapshot.id)
            index.rebuild(store.confirmedForTrip(_state.value.trip?.id ?: return@launch))
            refreshDay(snapshot.day)
            _state.value = _state.value.copy(
                detail = restored,
                detailAmount = restored?.let { amountBuffer(it) } ?: "",
                detailMerchant = restored?.merchant ?: "",
                detailNote = restored?.note ?: "",
                detailCategory = restored?.category,
            )
        }
    }

/**
     * Saves and steps back. An empty amount field clears the figure rather than
     * writing a zero: "I did not record this" and "this cost nothing" are
     * different claims and the record keeps them apart.
     */
    internal fun AppModel.saveDetailImpl(keepWithoutAmount: Boolean = false) {
        val capture = _state.value.detail ?: return
        // A closed trip is a finished record. Its photographs are readable and its
        // card is still yours, but nothing can be filed against it - including an
        // edit that would move its totals.
        if (_state.value.trip?.isClosed == true) return
        val currency = capture.currency ?: _state.value.trip?.baseCurrency ?: CurrencyCode.of("INR")
        val parsed = if (keepWithoutAmount) null else Money.parseOrNull(_state.value.detailAmount, currency)
        // The pre-image, taken before anything is written. Without it an edit is a
        // one-way door, and a one-way door on a figure someone already read is the
        // reason people stop trusting a ledger.
        val before = EditSnapshot(
            id = capture.id,
            day = capture.localDate,
            amountMinor = capture.amountMinor,
            currency = capture.currency?.code,
            merchant = capture.merchant,
            category = capture.category?.name,
            note = capture.note,
            rateScaled = capture.rateScaled,
            rateDate = capture.rateDate?.iso,
            state = capture.state,
        )
        scope.launch {
            if (!outbox.editCapture(capture.id, confirm = parsed != null || keepWithoutAmount,
                    noAmount = keepWithoutAmount) {
                store.updateDetail(
                    id = capture.id,
                    amountMinor = parsed?.minorUnits,
                    currencyCode = if (parsed == null) null else currency.code,
                    merchant = _state.value.detailMerchant.trim().ifBlank { null },
                    category = _state.value.detailCategory?.name,
                    note = _state.value.detailNote.trim().ifBlank { null },
                )
                // Same rule as the stack: the figure someone just saved is converted at
                // the rate of that capture's day, and pinned there.
                pinRate(capture, parsed?.minorUnits, currency)
                val confirmedMerchant = _state.value.detailMerchant.trim().ifBlank { null }
                val confirmedCategory = _state.value.detailCategory
                if (confirmedMerchant != null && confirmedCategory != null) {
                    intelligence?.recordCorrection(confirmedMerchant, confirmedCategory.name)
                }
            }) return@launch
            val saved = store.findById(capture.id)
            index.rebuild(store.confirmedForTrip(capture.tripId))
            refreshDay(capture.localDate)
            if (saved?.integrityIssues?.isNotEmpty() == true) {
                _state.value = _state.value.copy(detail = saved, detailCategory = saved.category)
                say("Saved for review, not counted. Check the flag on this expense.")
                return@launch
            }
            val fromSheet = _state.value.sheetCaptureId != null
            _state.value = if (fromSheet) {
                // Filed from the sheet: the sheet closes, the page underneath is the
                // page it was opened on, and the day's figure has already moved.
                _state.value.copy(
                    sheetCaptureId = null,
                    detail = saved,
                    detailCategory = saved?.category,
                )
            } else {
                // Filed from the whole page: that page was a destination of its own,
                // so it leaves for the day it belongs to.
                _state.value.copy(
                    route = Route.Record(capture.localDate),
                    detail = saved,
                    detailCategory = saved?.category,
                )
            }
            lastEdit = before
            say("Saved", "Undo")
        }
    }

    internal fun AppModel.openRecordImpl(day: LocalDay? = null) {
        scope.launch {
            val trip = _state.value.trip
            if (trip != null) {
                _state.value = _state.value.copy(dayCards = store.dayCards(trip.id))
            }
            if (day != null) refreshDay(day)
            go(Route.Record(day))
        }
    }

    internal fun AppModel.noticeActionImpl() {
        if (_state.value.notice?.actionLabel == null) return
        when (_state.value.notice?.kind) {
            NoticeKind.CLOSE_DAY -> {
                dismissNotice()
                openCloseDay(_state.value.today)
            }

            NoticeKind.RESTORE -> restoreDeletedEntry()
            NoticeKind.UNDO, null -> undoLastEdit()
        }
    }

    internal fun AppModel.dismissRecurringPatternImpl(merchant: String, currency: CurrencyCode) {
        val trip = _state.value.trip ?: return
        val key = com.ariadne.model.recurringPatternKey(trip.id, merchant, currency) ?: return
        _state.value = _state.value.copy(dismissedRecurringPatterns = _state.value.dismissedRecurringPatterns + key, tripProjection = null)
        scope.launch { loadTripDays(trip) }
    }

    internal fun AppModel.restoreRecurringPatternsImpl() {
        val trip = _state.value.trip ?: return
        _state.value = _state.value.copy(dismissedRecurringPatterns = _state.value.dismissedRecurringPatterns.filterNot { it.tripId == trip.id }.toSet(), tripProjection = null)
        scope.launch { loadTripDays(trip) }
    }

/**
     * The whole trip in one pass: two queries, grouped by day.
     *
     * The timeline shows every day with its own band, so loading only the open day
     * would leave the others claiming "no photographs here" — a statement the app
     * has not earned the right to make. Figures are converted through the same FX
     * table the ritual uses.
     */
    internal suspend fun AppModel.loadTripDaysImpl(trip: Trip) {
        val all = store.capturesForTrip(trip.id)
        val lines = store.recordLines(trip.id)
        _state.value = _state.value.copy(recordLines = lines, tripSummary = com.ariadne.fx.TripSummary.of(
            trip, all, store.dayCards(trip.id), lines, store.travellers(trip.id), fx))
        val byDay = all.groupBy { it.localDate.iso }
        val figures = byDay.mapValues { (_, captures) ->
            Tally(fx, trip.baseCurrency)
                // No date argument: each capture converts at its own pinned rate,
                // or at the rate table for its own day. Passing the first capture's
                // day here is what made the timeline disagree with the day page.
                .total(captures.filter { it.countsTowardTotal })
                .baseTotal.minorUnits
        }
        val confirmed = all.filter { it.countsTowardTotal }
        val tripTally = Tally(fx, trip.baseCurrency).total(confirmed)
        val homeAmounts = confirmed.mapNotNull { spendingAmountInHome(it, trip, settings.homeCurrency) }
        val closedDayTotals = store.dayCards(trip.id).filter { it.isClosed }.associate { day ->
            day.localDate to (figures[day.localDate.iso] ?: 0L)
        }
        val today = clock.today()
        val allConverted = tripTally.unconvertedCount == 0
        val recurringInputs = com.ariadne.model.recurringExpenses(confirmed, today).filter { pattern ->
            com.ariadne.model.recurringPatternKey(trip.id, pattern.merchant, pattern.currency) !in _state.value.dismissedRecurringPatterns
        }.mapNotNull { pattern ->
            val matching = confirmed.filter {
                it.currency == pattern.currency && it.localDate <= today &&
                    com.ariadne.model.MerchantMemory.key(it.merchant) == com.ariadne.model.MerchantMemory.key(pattern.merchant)
            }
            val last = matching.filter { it.localDate == pattern.lastDate }.singleOrNull() ?: return@mapNotNull null
            val latest = Tally(fx, trip.baseCurrency).total(listOf(last))
            if (latest.unconvertedCount != 0 || latest.baseTotal.minorUnits <= 0L) return@mapNotNull null
            val samples = mutableMapOf<LocalDay, Long>()
            var invalid = false
            matching.filter { it.localDate in closedDayTotals }.forEach { capture ->
                val result = Tally(fx, trip.baseCurrency).total(listOf(capture))
                val amount = result.baseTotal.minorUnits
                val previous = samples[capture.localDate] ?: 0L
                if (result.unconvertedCount != 0 || amount < 0 || amount > Long.MAX_VALUE - previous) invalid = true
                else samples[capture.localDate] = previous + amount
            }
            if (invalid) null else com.ariadne.model.RecurringProjectionInput(pattern.lastDate, pattern.intervalDays,
                latest.baseTotal.minorUnits, samples)
        }
        val projection = com.ariadne.model.recurringProjection(trip, today, closedDayTotals,
            tripTally.baseTotal.minorUnits, recurringInputs, allConverted)
            ?: com.ariadne.model.TripProjection.estimate(trip, today, closedDayTotals,
                tripTally.baseTotal.minorUnits, allConverted)
        _state.value = _state.value.copy(
            tripProjection = projection,
            dayCapturesAll = byDay.mapKeys { it.key },
            dayFigures = figures,
            tripUnconverted = tripTally.unconverted.mapKeys { it.key.code }.mapValues { it.value },
            tripPerCurrency = tripTally.perCurrency.mapKeys { it.key.code }.mapValues { it.value },
            tripTotalMinor = tripTally.baseTotal.minorUnits,
            tripHomeTotalMinor = homeAmounts.sum(),
            tripHomeUnconvertedCount = confirmed.size - homeAmounts.size,
        )
    }

    internal suspend fun AppModel.loadSpendingRecordsImpl() {
        val trips = store.trips()
        val home = settings.homeCurrency
        val records = trips.flatMap { trip ->
            store.confirmedForTrip(trip.id).filter { it.countsTowardTotal }.mapNotNull { capture ->
                val raw = capture.amountMinor ?: return@mapNotNull null
                val currency = capture.currency ?: return@mapNotNull null
                SpendingRecord(
                    date = capture.localDate,
                    category = capture.category,
                    homeMinor = spendingAmountInHome(capture, trip, home),
                    sourceMinor = raw,
                    sourceCurrency = currency,
                    merchant = capture.merchant,
                )
            }
        }.sortedBy { LocalDay.toEpochDay(it.date) }
        _state.value = _state.value.copy(
            spendingRecords = records,
            spendingHomeCurrency = home,
            spendingLoaded = true,
        )
    }

    internal fun AppModel.spendingAmountInHomeImpl(capture: Capture, trip: Trip, home: CurrencyCode): Long? {
        if (!capture.countsTowardTotal) return null
        val raw = capture.amountMinor ?: return null
        val source = capture.currency ?: return null
        val date = capture.rateDate ?: capture.localDate
        if (source == home) return raw

        if (capture.rateFrozen && capture.rateScaled == null && source != trip.baseCurrency) return null
        val sourceMoney = Money.ofMinor(raw)
        val tripBase = if (source == trip.baseCurrency) {
            sourceMoney
        } else {
            val intoTrip = capture.rateScaled?.let {
                fx.convertAt(sourceMoney, source, trip.baseCurrency, it)
            } ?: fx.convert(sourceMoney, source, trip.baseCurrency, date)
            if (!intoTrip.applied) return fx.convert(sourceMoney, source, home, date)
                .takeIf { it.applied }?.amount?.minorUnits
            intoTrip.amount
        }
        if (trip.baseCurrency == home) return tripBase.minorUnits
        return fx.convert(tripBase, trip.baseCurrency, home, date)
            .takeIf { it.applied }?.amount?.minorUnits
            ?: fx.convert(sourceMoney, source, home, date)
                .takeIf { it.applied }?.amount?.minorUnits
    }

    internal suspend fun AppModel.refreshDayImpl(day: LocalDay) {
        val trip = _state.value.trip ?: return
        // Close Day is trip-and-day scoped; the global open-capture queue is only for background work.
        val editingId = _state.value.current?.id
        val editingAmount = _state.value.amountInput
        val editingCurrency = _state.value.amountInputCurrency
        val captures = store.capturesForDay(trip.id, day).sortedBy { it.createdAt }
        val stack = captures.filter {
            it.state == CaptureStatus.QUEUED ||
                it.state == CaptureStatus.EXTRACTING ||
                it.state == CaptureStatus.NEEDS_AMOUNT ||
                it.state == CaptureStatus.NEEDS_CONFIRMATION ||
                it.state == CaptureStatus.FAILED || it.integrityIssues.isNotEmpty() || it.unsettled
        }
        val confirmed = captures.filter { it.countsTowardTotal }
        val tally = Tally(fx, trip.baseCurrency).total(confirmed)
        val homeAmounts = confirmed.mapNotNull { spendingAmountInHome(it, trip, settings.homeCurrency) }
        val indexNow = _state.value.stackIndex.coerceIn(0, (stack.size - 1).coerceAtLeast(0))
        _state.value = _state.value.copy(
            today = day,
            dayCaptures = captures,
            ocrCandidates = captures.associate { it.id to extraction.candidatesFor(it.id) },
            stack = stack,
            stackIndex = indexNow,
            dayTotalMinor = tally.baseTotal.minorUnits,
            dayCurrency = trip.baseCurrency.code,
            dayHomeTotalMinor = homeAmounts.sum(),
            dayHomeUnconvertedCount = confirmed.size - homeAmounts.size,
            dayPerCurrency = tally.perCurrency.mapKeys { it.key.code }.mapValues { it.value },
            dayUnconverted = tally.unconverted.mapKeys { it.key.code }.mapValues { it.value },
            dayRateDates = tally.rateDates.mapKeys { it.key.code }.mapValues { it.value.iso },
            // Aggregated here, from the same finished captures the trip total is
            // computed from, and not by a SQL GROUP BY that returned one row per
            // currency. Stats and Home now add up the same money or neither does.
            categoryTotals = com.ariadne.fx.CategoryTotals.of(
                captures = store.confirmedForTrip(trip.id),
                fx = fx,
                baseCurrency = trip.baseCurrency,
            ),
            // Somebody else's figures, quoted beside the day rather than merged into
            // it: the same conversion rule, and the same refusal to add an amount that
            // has no rate.
            travellerSharesForDay = sharesFor(_state.value.travellers, trip, day),
        )
        loadTripDays(trip)
        _state.value = _state.value.copy(
            amountInputCurrency = editingCurrency.takeIf { stack.getOrNull(indexNow)?.id == editingId },
            amountInput = if (stack.getOrNull(indexNow)?.id == editingId && editingAmount.isNotEmpty()) editingAmount else stack.getOrNull(indexNow)
                ?.takeIf { it.amountMinor != null }
                ?.let { c -> c.amountMinor?.let { Money.ofMinor(it).format(c.currency ?: trip.baseCurrency, false) } }
                ?: "",
        )
        if (_state.value.route == Route.Stats) loadSpendingRecords()
    }

}