package com.ariadne.app

import com.ariadne.core.time.Clock
import com.ariadne.model.Capture
import com.ariadne.model.Category
import com.ariadne.model.CaptureState as CaptureStatus
import com.ariadne.model.CurrencyCode
import com.ariadne.model.LocalDay
import com.ariadne.model.Money
import com.ariadne.model.RecordDates
import com.ariadne.model.Trip
import com.ariadne.queue.Outbox
import com.ariadne.store.Store
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException


internal class CaptureWorkflowState(
    store: Store,
    files: PhotoFiles?,
    outbox: Outbox,
    clock: Clock,
) {
    val photoLifecycle = PhotoLifecycle(store, files, outbox, clock::nowMillis)

/**
     * Saves a photo-free expense as already confirmed. It never enters the OCR
     * outbox, and its empty photo path is rendered as a manual record marker.
     */
    internal fun AppModel.openManualEntryWithVoiceImpl() {
        _state.value = _state.value.copy(manualVoiceRequested = true)
        go(Route.ManualEntry)
    }

    internal fun AppModel.skipPhotoAndEnterManuallyImpl() {
        val state = _state.value
        val trip = state.trip ?: return
        if (trip.isClosed) return
        val day = RecordDates.chosenOrFiling(
            chosen = state.shutterDay, today = clock.today(), start = trip.startDate, end = trip.endDate,
        ) ?: return
        val draft = state.manualDraft?.takeIf { it.tripId == trip.id }
            ?: ManualExpenseDraft(trip.id, "", trip.baseCurrency.code, day.iso, "", "", null)
        _state.value = state.copy(
            manualDraft = draft.copy(date = day.iso), manualVoiceRequested = false,
            shutterOpen = false, shutterDay = null, captureError = null,
        )
        go(Route.ManualEntry)
    }

    internal fun AppModel.photoCaptureUnavailableImpl(message: String) {
        _state.value = _state.value.copy(captureError = message)
    }

    internal fun AppModel.consumeManualVoiceRequestImpl() {
        _state.value = _state.value.copy(manualVoiceRequested = false)
    }

    internal fun AppModel.keepManualDraftImpl(draft: ManualExpenseDraft) {
        _state.value = _state.value.copy(manualDraft = draft)
    }

    internal fun AppModel.saveManualEntryImpl(
        amountText: String,
        currencyCode: String,
        dateText: String,
        merchant: String,
        category: Category?,
        note: String,
    ): String? {
        val trip = _state.value.trip ?: return "Create or open a trip before adding an expense."
        if (!trip.acceptsCaptures) return "This trip is ${trip.phase.name.lowercase()}. Reopen it or cancel closing before adding an expense."
        val currency = CurrencyCode.parseOrNull(currencyCode)
            ?: return "Choose a supported currency."
        if (amountText.none { it.isDigit() }) return "Enter an amount."
        val amount = Money.parseOrNull(amountText, currency)
            ?: return "Enter an amount using ${currency.code}'s decimal places."
        val day = LocalDay.parseOrNull(dateText.trim())
            ?: return "Enter the date as YYYY-MM-DD."
        if (day < trip.startDate || day > trip.endDate) {
            return "Choose a date within this trip (${trip.startDate.iso} to ${trip.endDate.iso})."
        }
        // The record is a record. A day that has not happened is not one, however
        // the date arrived here — typed, remembered wrongly, or pasted from a
        // booking confirmation for tomorrow.
        if (!RecordDates.isFiled(day, clock.today())) {
            return "That day hasn't happened yet. Add it on the day, or choose today or an earlier day."
        }
        if (note.length > ExpenseNotes.Limit) return "Keep the note within ${ExpenseNotes.Limit} characters."
        scope.launch {
            _state.value = _state.value.copy(busy = true)
            val createdAt = clock.nowMillis()
            try {
                val capture = Capture(
                    id = newId(),
                    tripId = trip.id,
                    localDate = day,
                    photoPath = "",
                    createdAt = createdAt,
                    state = CaptureStatus.CONFIRMED,
                    amountMinor = amount.minorUnits,
                    currency = currency,
                    merchant = merchant.trim().take(60).ifBlank { null },
                    confirmedAt = createdAt,
                    category = category,
                    paymentMethod = store.trip(trip.id)?.lastPaymentMethod,
                    note = note.trim().ifBlank { null },
                )
                store.insert(capture)
                pinRate(capture, capture.amountMinor, currency)
                index.rebuild(store.confirmedForTrip(trip.id))
                refreshDay(day)
                loadTripDays(trip)
                _state.value = _state.value.copy(busy = false)
                go(Route.Home)
                _state.value = _state.value.copy(manualDraft = null)
                val held = store.findById(capture.id)?.integrityIssues?.isNotEmpty() == true
                say(if (held) "Saved for review; not included in totals. Open the expense to resolve it." else "Manual expense saved.")
                if (held) openDetail(capture.id)
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                report(failure)
                _state.value = _state.value.copy(busy = false)
                say("The manual expense could not be saved.")
            }
        }
        return null
    }

/**
     * A real capture: photo bytes arrive already downscaled by the platform.
     *
     * The caller is told the id because the shutter now hands the frame straight
     * back to the person holding it: keep it for nightfall, or fill it in now.
     */
    internal fun AppModel.capturePhotoImpl(
        bytes: ByteArray,
        downscaleAdjusted: Boolean = true,
        openSheet: Boolean = true,
    ) {
        val trip = _state.value.trip ?: return
        // A closed trip is a finished record, not a destination for new paper.
        if (!trip.acceptsCaptures) { say("This trip is ${trip.phase.name.lowercase()}. Reopen it or cancel closing to use the shutter."); return }
        // The shutter names its day when it opens. A capture that arrives with no
        // open shutter (a platform callback after the sheet was dismissed) still
        // files, but on a day that has happened.
        val day = _state.value.shutterDay ?: RecordDates.filingDay(
            today = clock.today(),
            start = trip.startDate,
            end = trip.endDate,
        ) ?: return
        scope.launch {
            val capture = try {
                persistPhotograph(trip, day, bytes)
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                captureFailed(failure)
                return@launch
            }

            _state.value = if (openSheet) {
                _state.value.copy(
                    shutterOpen = false,
                    sheetCaptureId = capture.id,
                    detailAmountEdited = false,
                    detail = capture,
                    detailOrigin = DetailOrigin.Record,
                    detailAmount = "",
                    detailMerchant = capture.merchant ?: "",
                    detailNote = "",
                    detailCategory = capture.category,
                    captureError = null,
                )
            } else {
                _state.value.copy(shutterOpen = false, captureError = null)
            }

            // The kept photograph is visible before OCR begins. A slow recognizer
            // must not turn a zero-decision shutter into a wait screen.
            extraction.drain()
            refreshDay(day)
            if (openSheet) {
                val saved = store.findById(capture.id)
                _state.value = _state.value.copy(
                    detail = saved,
                    detailMerchant = saved?.merchant ?: "",
                    detailCategory = saved?.category,
                )
            }
        }
    }

    internal suspend fun AppModel.persistPhotographImpl(trip: Trip, day: LocalDay, bytes: ByteArray): Capture {
        return photoLifecycle.persist(trip.id, day, newId(), clock.nowMillis(), bytes)
    }

    internal fun AppModel.captureFailedImpl(failure: Exception) {
        report(failure)
        val message = if (failure is PendingPhotoException)
            "The photograph is saved, but its record could not be written. Restart to recover it."
        else "The photograph could not be kept. Try again."
        _state.value = _state.value.copy(captureError = message)
        say(message)
    }

    internal fun AppModel.photoImportFailedImpl(failure: Exception) {
        report(failure)
        val message = "That photograph could not be read. Choose it again."
        _state.value = _state.value.copy(captureError = message)
        say(message)
    }

    internal fun AppModel.startTripDemoImpl() {
        fillDraftFromDemo()
        commitDraft(withDemoRoll = true)
    }

    internal fun AppModel.capturePlaceholderImpl() {
        capturePhoto(ByteArray(0))
    }

/**
     * A photograph that arrived from somewhere other than the shutter.
     *
     * Deliberately the same path as [capturePhoto] once the bytes exist: the
     * record does not care, and should not care, whether an image came from the
     * sensor or from the photo library. Imported captures go straight into the
     * queue like any other, so they meet the same two taps when the day is closed.
     */
    internal fun AppModel.importPhotoImpl(bytes: ByteArray) {
        capturePhoto(bytes)
    }

/**
     * Several photographs from the library, filed in one act.
     *
     * No sheet opens: the point of a batch is to get the photographs into the record
     * and out of the way, and each one meets the same "add the amount later" pager
     * whenever the day is closed. A single photograph still opens its sheet, because
     * a person who picked one thing probably wants to type the figure now.
     */
    internal fun AppModel.importPhotosImpl(photos: List<ByteArray>) {
        val selected = photos.filter { it.isNotEmpty() }
        if (selected.isEmpty()) return
        if (selected.size == 1) {
            capturePhoto(selected.first())
            return
        }
        val trip = _state.value.trip ?: return
        if (!trip.acceptsCaptures) { say("This trip is ${trip.phase.name.lowercase()}. Reopen it or cancel closing to use the shutter."); return }
        val day = _state.value.shutterDay ?: RecordDates.filingDay(
            today = clock.today(),
            start = trip.startDate,
            end = trip.endDate,
        ) ?: return
        scope.launch {
            var saved = 0
            var failed = 0
            selected.forEach { bytes ->
                try {
                    persistPhotograph(trip, day, bytes)
                    saved++
                } catch (failure: CancellationException) {
                    throw failure
                } catch (failure: Exception) {
                    captureFailed(failure)
                    failed++
                }
            }
            if (saved > 0) {
                extraction.drain()
                refreshDay(day)
            }
            _state.value = _state.value.copy(shutterOpen = false, captureError = null)
            // The day is named when it is not today: a photograph filed on Tuesday
            // is not in the stack the person is looking at, and saying so is the
            // difference between "it vanished" and "it is on Tuesday".
            val where = if (day == clock.today()) "" else " on ${day.iso}"
            say(
                when {
                    saved == 0 -> "None of the selected photographs could be kept."
                    failed == 0 && where.isEmpty() -> "$saved photographs added to the waiting stack."
                    failed == 0 -> "$saved photographs filed$where."
                    else -> "$saved photographs kept$where; $failed could not be saved."
                },
            )
        }
    }

    internal fun AppModel.keepFrameForLaterImpl() {
        // "Add the amount later" is not a journey: it closes the sheet and leaves
        // the person on the page they were on, with their photograph filed.
        if (_state.value.sheetCaptureId != null) {
            closeSheet()
            return
        }
        // Reached from the standalone sheet route (an older link, or the whole-page
        // escape): land on Today, which is where a filed photograph belongs.
        go(Route.Home)
    }

    internal fun AppModel.openFrameImpl(captureId: String) {
        _state.value = _state.value.copy(sheetCaptureId = null)
        openDetail(captureId)
    }

    internal suspend fun AppModel.refreshDetailMetadataImpl() {
        val draft = _state.value.detail ?: return
        val fresh = store.findById(draft.id) ?: return
        _state.value = _state.value.copy(detail = draft.copy(
            reimbursable = fresh.reimbursable, paymentMethod = fresh.paymentMethod, photoPath = fresh.photoPath,
            photoPresent = fresh.photoPresent, photoHash = fresh.photoHash,
            integrityIssues = fresh.integrityIssues, integrityReview = fresh.integrityReview,
        ))
    }

    internal fun AppModel.choosePaymentImpl(method: com.ariadne.model.PaymentMethod, captureId: String? = null) {
        val trip = _state.value.trip ?: return
        if (trip.isClosed) return
        scope.launch {
            store.setPayment(trip.id, captureId, method)
            _state.value = _state.value.copy(trip = store.trip(trip.id))
            refreshDetailMetadata()
            _state.value.today?.let { refreshDay(it) }
        }
    }

    internal fun AppModel.setReceiptRequiredImpl(category: Category, required: Boolean) {
        val trip = _state.value.trip ?: return
        if (trip.isClosed) return
        scope.launch {
            val fresh = store.trip(trip.id) ?: return@launch
            store.updateTrip(fresh.copy(receiptRequiredCategories = if (required)
                fresh.receiptRequiredCategories + category else fresh.receiptRequiredCategories - category))
            _state.value = _state.value.copy(trip = store.trip(trip.id))
            _state.value.today?.let { refreshDay(it) }
            say("Receipt policy updated. Expenses without required photos stay out of totals.")
        }
    }

    internal fun AppModel.acceptIntegrityImpl(id: String) {
        if (_state.value.trip?.isClosed == true) return
        scope.launch {
            outbox.exclusive {
                val capture = store.findById(id) ?: return@exclusive
                if (capture.tripId != _state.value.trip?.id) return@exclusive
                store.reviewIntegrity(id, com.ariadne.model.CaptureIntegrity.reviewKey(capture))
            }
            val capture = store.findById(id) ?: return@launch
            refreshDetailMetadata()
            refreshDay(capture.localDate)
            say("Review saved. Confirm the amount when ready; a required photo is still needed.")
        }
    }

    internal fun AppModel.attachDetailReceiptImpl(bytes: ByteArray) {
        val capture = _state.value.detail ?: return
        if (_state.value.trip?.isClosed == true) return
        scope.launch {
            try {
                photoLifecycle.attach(capture.id, bytes)
                refreshDetailMetadata()
                refreshDay(capture.localDate)
            } catch (failure: CancellationException) { throw failure }
            catch (failure: Exception) { report(failure); say("The photograph could not be attached. Your expense is kept.") }
        }
    }

/**
     * The shutter, opened over whatever is showing.
     *
     * No navigation happens here, and that is the whole point: the old shutter was a
     * route, so keeping a receipt cost three screens — the page you were on, the
     * viewfinder, and the frame. Two of those were the same nothing, and the one you
     * wanted to come back to had to be rebuilt on the way back.
     *
     * With no trip, or a closed one, there is nothing a photograph could belong to,
     * so the explanation page is still the right answer rather than a camera that
     * files into nowhere.
     */
    internal fun AppModel.openCaptureImpl(day: LocalDay? = null) {
        val trip = _state.value.trip
        if (trip == null) { go(Route.Capture); return }
        if (!trip.acceptsCaptures) {
            say("This trip is ${trip.phase.name.lowercase()}. Reopen it or cancel closing to use the shutter.")
            go(Route.TripCard(trip.id))
            return
        }
        // Which day this photograph will belong to. The page the shutter was opened
        // from can name it — the record for Tuesday asks for Tuesday — and the answer
        // is never a day in the future, because there is nothing there to photograph.
        val filing = RecordDates.chosenOrFiling(
            chosen = day,
            today = clock.today(),
            start = trip.startDate,
            end = trip.endDate,
        )
        if (filing == null) {
            // The journey has not begun. A shutter here would file into a day that
            // does not exist yet, so it does not open.
            say("This journey starts on ${trip.startDate.iso}. There is nothing to photograph yet.")
            return
        }
        _state.value = _state.value.copy(
            shutterOpen = true,
            shutterDay = filing,
            captureError = null,
        )
    }

/**
     * Whether a day has happened, for a page that has to know before it offers a
     * control. The record's one rule, in one line, so no page re-implements it.
     */
    internal fun AppModel.hasHappenedImpl(day: LocalDay?): Boolean =
        day != null && RecordDates.isFiled(day, clock.today())

/**
     * The days the shutter may file into, newest first.
     *
     * The day sheet is this list and nothing else, which is why a future day is not
     * merely refused there — it is absent, so there is nothing to press.
     */
    internal fun AppModel.daysOpenForFilingImpl(): List<LocalDay> {
        val trip = _state.value.trip ?: return emptyList()
        return RecordDates.openDays(clock.today(), trip.startDate, trip.endDate).asReversed()
    }

/**
     * Files the open shutter into another day of the trip.
     *
     * Only days that have happened are on offer, so this cannot move the shutter
     * forward: a day in the future, or a day outside the trip, is ignored and the
     * shutter keeps the day it had.
     */
    internal fun AppModel.chooseShutterDayImpl(day: LocalDay) {
        val trip = _state.value.trip ?: return
        val allowed = RecordDates.chosenOrFiling(
            chosen = day,
            today = clock.today(),
            start = trip.startDate,
            end = trip.endDate,
        ) ?: return
        if (allowed != day) return
        _state.value = _state.value.copy(shutterDay = allowed)
    }

    internal fun AppModel.closeShutterImpl() {
        _state.value = _state.value.copy(shutterOpen = false, shutterDay = null, captureError = null)
    }

    internal fun AppModel.closeSheetImpl() {
        _state.value = _state.value.copy(sheetCaptureId = null)
    }
}
