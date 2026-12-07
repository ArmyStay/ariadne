package com.ariadne.app

import com.ariadne.fx.FxTable
import com.ariadne.fx.MvpRates
import com.ariadne.model.Capture
import com.ariadne.model.CaptureState as CaptureStatus
import com.ariadne.model.Category
import com.ariadne.model.CurrencyCode
import com.ariadne.model.LocalDay
import com.ariadne.model.Money
import com.ariadne.model.MerchantName
import com.ariadne.model.Settings
import com.ariadne.model.Trip
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

private data class LegacyDemoEntry(
    val photoPath: String,
    val merchant: String,
    val amountMinor: Long,
    val currency: String,
    val category: Category,
    val confidence: Double,
    val note: String? = null,
)

private val legacyDemoEntries = listOf(
    LegacyDemoEntry("demo:CHAI_GLASS", "Shree Ganesh Chai", 4_000, "INR", Category.Food, 0.92),
    LegacyDemoEntry("demo:SHOE", "Bata Footwear", 120_000, "INR", Category.Shopping, 0.88),
    LegacyDemoEntry("demo:KIOSK_BAG", "Chatuchak Kiosk", 8_000, "THB", Category.Shopping, 0.41, "price read, merchant unsure"),
    LegacyDemoEntry("demo:STALL_BOWL", "Night Market Stall", 2_500, "THB", Category.Food, 0.0, "extraction failed — type it"),
    LegacyDemoEntry("demo:MUSEUM_TICKET", "City Museum", 35_000, "INR", Category.Entertainment, 0.94),
)

private val previousPolandDemoEntries = listOf(
    LegacyDemoEntry("demo:photo:CAFE", "Old Town Cafe", 1_800, "PLN", Category.Food, 0.92),
    LegacyDemoEntry("demo:photo:SHOE", "Market Shoe Shop", 26_900, "PLN", Category.Shopping, 0.88),
    LegacyDemoEntry("demo:photo:KIOSK", "Market Kiosk", 2_500, "PLN", Category.Shopping, 0.41, "price read, merchant unsure"),
    LegacyDemoEntry("demo:photo:PIEROGI", "Pierogi Stand", 4_500, "PLN", Category.Food, 0.0, "extraction failed — type it"),
    LegacyDemoEntry("demo:MUSEUM_TICKET", "City Museum", 6_000, "PLN", Category.Entertainment, 0.94),
)

private fun matchesLegacyDemoCaptures(trip: Trip, captures: List<Capture>, entries: List<LegacyDemoEntry>): Boolean {
    if (captures.size != entries.size) return false
    val byPhotoPath = captures.associateBy { it.photoPath }
    if (byPhotoPath.size != entries.size) return false
    return entries.all { entry ->
        val capture = byPhotoPath[entry.photoPath] ?: return@all false
        capture.localDate == trip.startDate &&
            capture.tripId == trip.id &&
            capture.state == CaptureStatus.NEEDS_AMOUNT &&
            capture.amountMinor == entry.amountMinor &&
            capture.currency?.code == entry.currency &&
            capture.merchant == entry.merchant &&
            capture.category == entry.category &&
            capture.extractionConfidence == entry.confidence &&
            capture.note == entry.note &&
            capture.confirmedAt == null &&
            !capture.markedNoAmount &&
            capture.rateScaled == null &&
            capture.rateDate == null &&
            capture.failedAttempts == 0 &&
            capture.retryNotBefore == null &&
            !capture.photoPresent &&
            capture.photoHash == null &&
            capture.integrityReview == null &&
            capture.integrityIssues.isEmpty() &&
            capture.paymentMethod == null &&
            capture.reimbursable == null &&
            !capture.unsettled &&
            !capture.batchEligible &&
            !capture.rateFrozen
    }
}

internal fun isLegacyDemoSeed(trip: Trip, captures: List<Capture>): Boolean {
    if (trip.name != "Bangkok & Home" || trip.place != "Bangkok" ||
        trip.baseCurrency.code != "INR" || trip.homeCurrency.code != "INR" ||
        trip.budgetMinor != 2_500_000L || trip.endDate != trip.startDate.plusDays(6) ||
        trip.isClosed || trip.phase != com.ariadne.model.TripPhase.ACTIVE ||
        trip.lastPaymentMethod != null ||
        trip.duplicateWindowMillis != com.ariadne.model.CaptureIntegrity.DEFAULT_WINDOW_MILLIS ||
        trip.receiptRequiredCategories != com.ariadne.model.ReceiptPolicy.newTripDefaults
    ) return false

    return matchesLegacyDemoCaptures(trip, captures, legacyDemoEntries)
}

internal fun isPreviousPolandDemoSeed(trip: Trip, captures: List<Capture>): Boolean {
    if (trip.name != "A week in Poland" || trip.place != "Poland" ||
        trip.baseCurrency.code != "PLN" || trip.homeCurrency.code != "INR" ||
        trip.budgetMinor != 150_000L || trip.endDate != trip.startDate.plusDays(6) ||
        trip.isClosed || trip.phase != com.ariadne.model.TripPhase.ACTIVE ||
        trip.lastPaymentMethod != null ||
        trip.duplicateWindowMillis != com.ariadne.model.CaptureIntegrity.DEFAULT_WINDOW_MILLIS ||
        trip.receiptRequiredCategories != com.ariadne.model.ReceiptPolicy.newTripDefaults
    ) return false

    return matchesLegacyDemoCaptures(trip, captures, previousPolandDemoEntries)
}

internal class TripState {
    var fx = FxTable(MvpRates.rates)
    var fxRates: List<com.ariadne.model.Rate> = MvpRates.rates

    private companion object {
        const val MAX_HISTORY = 24
    }

    internal suspend fun AppModel.bindTripImpl(trip: Trip, offerReminder: Boolean = true) {
        val day = clock.today().coerceInto(trip)
        val cards = store.dayCards(trip.id)
        val confirmed = store.confirmedForTrip(trip.id)
        index.rebuild(confirmed)
        val register = runCatching { store.trips() }.getOrDefault(_state.value.trips)
        _state.value = _state.value.copy(
            trip = trip,
            // A closed trip can be opened and read, but it is not the journey a
            // new photograph belongs to, so it is not marked active.
            activeTripId = trip.id.takeIf { !trip.isClosed },
            trips = register,
            today = day,
            dayCards = cards,
            route = Route.Home,
        )
        refreshDay(day)
        loadTripDays(trip)
        loadTravellers(trip)
        // A trip exists now, and a reminder needs a trip to be about. This is the
        // one moment the app asks — the answer, either way, is remembered.
        // A sample is a tour, not consent to reminders. Do not cover its first
        // screen or persist a notification/onboarding decision for the visitor.
        if (offerReminder) offerReminderOnce()
    }

    internal suspend fun AppModel.ensureDemoSeedCurrentImpl() {
        val trip = _state.value.trip
        if (trip == null) {
            startTripDemo()
            return
        }
        val legacySeed = try {
            val captures = store.capturesForTrip(trip.id)
            (isLegacyDemoSeed(trip, captures) || isPreviousPolandDemoSeed(trip, captures)) &&
                store.dayCards(trip.id).isEmpty() &&
                store.travellers(trip.id).isEmpty() &&
                store.recordLines(trip.id).isEmpty()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            report(failure)
            say("The saved sample could not be checked. Your trip was left unchanged.")
            return
        }
        if (!legacySeed) return

        _state.value = _state.value.copy(busy = true)
        try {
            photoLifecycle.deleteTrip(trip.id)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            report(failure)
            _state.value = _state.value.copy(busy = false)
            say("The older sample could not be refreshed. No new sample was created.")
            return
        }

        val previous = _state.value
        index.rebuild(emptyList())
        _state.value = previous.copy(
            route = Route.NewTrip,
            isStartingUp = false,
            trip = null,
            today = clock.today(),
            dayCards = emptyList(),
            dayCaptures = emptyList(),
            stack = emptyList(),
            stackIndex = 0,
            amountInput = "",
            amountInputCurrency = null,
            dayTotalMinor = 0,
            dayCurrency = settings.baseCurrency.code,
            dayHomeTotalMinor = 0,
            dayHomeUnconvertedCount = 0,
            dayPerCurrency = emptyMap(),
            tripPerCurrency = emptyMap(),
            tripTotalMinor = 0,
            tripProjection = null,
            dismissedRecurringPatterns = emptySet(),
            ocrCandidates = emptyMap(),
            ocrSuggestedDate = null,
            ocrTaxHint = null,
            tripHomeTotalMinor = 0,
            tripHomeUnconvertedCount = 0,
            dayUnconverted = emptyMap(),
            dayRateDates = emptyMap(),
            tripUnconverted = emptyMap(),
            detail = null,
            detailOrigin = DetailOrigin.Record,
            detailAmount = "",
            detailAmountEdited = false,
            detailMerchant = "",
            detailNote = "",
            detailCategory = null,
            reconcilePreview = null,
            tripSummary = null,
            recordLines = emptyList(),
            categoryTotals = emptyList(),
            dayCapturesAll = emptyMap(),
            dayFigures = emptyMap(),
            searchQuery = "",
            searchResults = emptyList(),
            busy = false,
            draft = TripDraft(),
            deleteArmed = false,
            entryDeleteArmed = false,
            trips = previous.trips.filterNot { it.id == trip.id },
            tripRegisterMetrics = previous.tripRegisterMetrics - trip.id,
            activeTripId = null,
            shutterOpen = false,
            sheetCaptureId = null,
            travellers = emptyList(),
            travellerShares = emptyList(),
            travellerSharesForDay = emptyList(),
            reminderSheetOpen = false,
            reminderIsOffer = false,
            notice = null,
            captureError = null,
            shutterDay = null,
        )
        startTripDemo()
    }

    internal fun AppModel.startTripImpl(
        name: String,
        start: LocalDay,
        end: LocalDay,
        baseCurrency: CurrencyCode,
        homeCurrency: CurrencyCode,
        withDemoRoll: Boolean,
    ) {
        scope.launch {
            _state.value = _state.value.copy(busy = true)
            val trip = Trip(
                receiptRequiredCategories = com.ariadne.model.ReceiptPolicy.newTripDefaults,
                id = newId(),
                name = name.ifBlank { "Untitled trip" },
                startDate = start,
                endDate = if (end < start) start else end,
                baseCurrency = baseCurrency,
                homeCurrency = homeCurrency,
            )
            store.createTrip(trip)
            store.saveSettings(settings.copy(baseCurrency = baseCurrency, homeCurrency = homeCurrency))
            if (withDemoRoll) seedDemoRoll(trip)
            bindTrip(trip, offerReminder = !withDemoRoll)
            _state.value = _state.value.copy(busy = false)
        }

    }

    internal suspend fun AppModel.seedDemoRollImpl(trip: Trip) {
        DemoRoll.entries.forEachIndexed { i, entry ->
            val id = newId()
            val createdAt = clock.nowMillis() + i
            store.insert(
                Capture(
                    id = id,
                    tripId = trip.id,
                    localDate = trip.startDate.plusDays(entry.dayOffset),
                    photoPath = entry.receiptPhoto?.photoPath ?: "demo:${entry.sketch}",
                    createdAt = createdAt,
                    state = if (entry.confirmed) CaptureStatus.CONFIRMED else CaptureStatus.NEEDS_AMOUNT,
                    amountMinor = entry.amountMinor,
                    currency = CurrencyCode.of(entry.currency),
                    merchant = entry.merchant,
                    extractionConfidence = entry.confidence,
                    confirmedAt = createdAt.takeIf { entry.confirmed },
                    category = entry.category,
                    note = entry.note,
                ),
            )
        }
    }

    internal fun AppModel.startEmptyTripImpl() {
        startNewTrip()
    }

    internal fun AppModel.startSeedTripImpl() {
        startTripDemo()
    }

/**
     * Closes the trip and shows it as a card.
     *
     * Closing is not deletion: the record stays, the totals stay, and a closed
     * trip simply stops being the one the shutter points at. The card is the
     * thing you keep, so this is the one-way door that is not frightening.
     */
    internal fun AppModel.closeTripIntoCardImpl() = changeTripPhase(com.ariadne.model.TripEvent.BEGIN_CLOSE)

    internal fun AppModel.finishTripClosingImpl(markUnsettled: Boolean) = changeTripPhase(if (markUnsettled)
        com.ariadne.model.TripEvent.FINISH_UNSETTLED else com.ariadne.model.TripEvent.FINISH_SETTLED)

    internal fun AppModel.cancelTripClosingImpl() = changeTripPhase(com.ariadne.model.TripEvent.CANCEL_CLOSE)

    internal fun AppModel.reopenTripImpl(reason: String) = changeTripPhase(com.ariadne.model.TripEvent.REOPEN, reason)

    internal fun AppModel.changeTripPhaseImpl(event: com.ariadne.model.TripEvent, reason: String = "") {
        val id = _state.value.trip?.id ?: return
        scope.launch {
            val result = outbox.exclusive { store.transitionTrip(id, event, clock.nowMillis(), reason) }
            if (result is com.ariadne.model.TripTransition.Refused) { say(result.reason); return@launch }
            val fresh = store.trip(id) ?: return@launch
            _state.value = _state.value.copy(trip = fresh, trips = store.trips(), shutterOpen = false,
                sheetCaptureId = null, activeTripId = id.takeIf { fresh.acceptsCaptures }, reconcilePreview = null)
            refreshDay(_state.value.today ?: fresh.startDate)
            go(Route.TripCard(id))
            if (fresh.acceptsCaptures) extraction.drain()
        }
    }

/**
     * Deletes the trip and everything hanging off it: captures, day cards, and
     * the photographs in the app's private folder.
     *
     * Two taps, never one. The first arms it and says what will go; the second
     * does it. There is no undo because there is no copy anywhere else — which is
     * the whole design, and the reason this cannot be a single tap.
     */
    internal fun AppModel.armTripDeletionImpl() {
        _state.value = _state.value.copy(deleteArmed = !_state.value.deleteArmed)
    }

    internal fun AppModel.deleteTripNowImpl() {
        val trip = _state.value.trip ?: return
        if (!_state.value.deleteArmed) return
        scope.launch {
            _state.value = _state.value.copy(busy = true)
            try {
                photoLifecycle.deleteTrip(trip.id)
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                report(failure)
                _state.value = _state.value.copy(busy = false)
                say("The trip could not be fully deleted. Its remaining photographs are kept for retry.")
                return@launch
            }
            index.rebuild(emptyList())
            _state.value = AppUiState(
                route = Route.NewTrip,
                isStartingUp = false,
                // Deleting a trip must not reprint the book: the stock is a
                // preference of the person, not of the record.
                theme = settings.theme,
                appLanguage = _state.value.appLanguage,
                homeCurrency = settings.homeCurrency.code,
                preferencesConfirmed = settings.preferencesConfirmed,
                introCompleted = settings.introCompleted,
                today = clock.today(),
                draft = TripDraft(
                    startIso = clock.today().iso,
                    endIso = clock.today().plusDays(6).iso,
                    currency = settings.baseCurrency.code,
                ),
            )
        }
    }

    internal fun AppModel.tripCardTextImpl(): String {
        val trip = _state.value.trip ?: return ""
        val summary = _state.value.tripSummary
        return "Total: ${Money.ofMinor(summary?.total ?: 0).format(trip.baseCurrency, false)} ${trip.baseCurrency.code}\n" +
            com.ariadne.model.LedgerExport.text(trip, _state.value.dayCapturesAll.values.flatten(), _state.value.travellers, _state.value.recordLines)
    }

/**
     * The hour a capture happened, in the device's zone, for the timeline rail.
     *
     * Asked of the clock rather than computed here: the view has a millis and no
     * zone, and a rail that reads UTC is wrong in every zone but one.
     */
    internal fun AppModel.hourOfImpl(millis: Long): Int = clock.hourOf(millis)

/**
     * "21:09" — the time a photograph was taken, in the device's own zone.
     *
     * Used for the fallback title, which is the only place the clock reaches copy:
     * a receipt the recogniser could not name is "Receipt · 21:09" rather than a
     * guessed merchant or the word "Untitled".
     */
    internal fun AppModel.clockTimeOfImpl(millis: Long): String {
        val hour = clock.hourOf(millis).coerceIn(0, 23).toString().padStart(2, '0')
        val minute = clock.minuteOf(millis).coerceIn(0, 59).toString().padStart(2, '0')
        return "$hour:$minute"
    }

    internal fun AppModel.titleOfImpl(capture: Capture): String =
        MerchantName.receiptTitle(capture.merchant, clockTimeOf(capture.createdAt))

    internal fun AppModel.startNewTripImpl() {
        if (_state.value.trips.isEmpty() && (!settings.preferencesConfirmed || !settings.introCompleted)) {
            _state.value = _state.value.copy(route = Route.Onboarding)
            return
        }
        val today = clock.today()
        _state.value = _state.value.copy(
            route = Route.NewTrip,
            draft = TripDraft(
                startIso = today.iso,
                endIso = today.plusDays(6).iso,
                currency = settings.baseCurrency.code,
            ),
        )
    }

    internal fun AppModel.editDraftImpl(
        name: String? = null,
        place: String? = null,
        startIso: String? = null,
        endIso: String? = null,
        currency: String? = null,
        budget: String? = null,
    ) {
        val d = _state.value.draft
        _state.value = _state.value.copy(
            draft = d.copy(
                name = name ?: d.name,
                place = place?.let(::formatPlaceName) ?: d.place,
                startIso = startIso ?: d.startIso,
                endIso = endIso ?: d.endIso,
                currency = currency ?: d.currency,
                budget = budget ?: d.budget,
                error = null,
            ),
        )
    }

    internal fun AppModel.fillDraftFromDemoImpl() {
        val today = clock.today()
        _state.value = _state.value.copy(
            draft = TripDraft(
                name = "A week in Poland",
                place = "Poland",
                startIso = today.plusDays(-2).iso,
                endIso = today.plusDays(4).iso,
                currency = "PLN",
                budget = "1500",
            ),
        )
    }

/**
     * Create the trip the draft describes.
     *
     * Every rejection carries a sentence a person can act on. A silent no-op on a
     * page with five fields is the worst possible answer, because the human cannot
     * tell which field was wrong.
     */
    internal fun AppModel.commitDraftImpl(withDemoRoll: Boolean = false) {
        if (_state.value.busy) return
        if (!withDemoRoll && _state.value.trips.isEmpty() && (!settings.preferencesConfirmed || !settings.introCompleted)) {
            _state.value = _state.value.copy(route = Route.Onboarding)
            return
        }
        val d = _state.value.draft
        val start = LocalDay.parseOrNull(d.startIso.trim())
        val end = LocalDay.parseOrNull(d.endIso.trim())
        val error = when {
            d.name.isBlank() -> "A trip needs a name."
            start == null -> "The start date should look like 2026-11-24."
            end == null -> "The end date should look like 2026-11-30."
            end < start -> "The trip cannot end before it starts."
            else -> null
        }
        if (error != null) {
            _state.value = _state.value.copy(draft = d.copy(error = error))
            return
        }
        val currency = CurrencyCode.parseOrNull(d.currency.trim().uppercase()) ?: settings.baseCurrency
        val budgetMinor = parseBudgetMinor(d.budget, currency)
        val trip = Trip(
            receiptRequiredCategories = com.ariadne.model.ReceiptPolicy.newTripDefaults,
            id = newId(),
            name = d.name.trim(),
            place = formatPlaceName(d.place.trim()).ifBlank { null },
            startDate = checkNotNull(start),
            endDate = checkNotNull(end),
            baseCurrency = currency,
            homeCurrency = settings.homeCurrency,
            budgetMinor = budgetMinor,
        )
        scope.launch {
            _state.value = _state.value.copy(busy = true)
            // Whatever goes wrong here has to reach the page. This is the call
            // that used to fail silently: it threw inside a launched coroutine,
            // the exception was swallowed, and "Open the trip" simply did
            // nothing, which reads as a dead button rather than as an error.
            val failure = runCatching {
                store.createTrip(trip)
                settings = settings.copy(baseCurrency = currency)
                store.saveSettings(settings)
                if (withDemoRoll) seedDemoRoll(trip)
                bindTrip(trip, offerReminder = !withDemoRoll)
            }.exceptionOrNull()
            if (failure != null) {
                report(failure)
                _state.value = _state.value.copy(
                    busy = false,
                    draft = d.copy(
                        error = "The trip could not be saved. " +
                            (failure.message ?: failure::class.simpleName ?: "Unknown error") +
                            " — nothing was lost; try again.",
                    ),
                )
                return@launch
            }
            _state.value = _state.value.copy(busy = false, draft = TripDraft(), route = Route.Home)
        }
    }

/**
     * "2500", "2,500", "2500.50" -> minor units. Blank means no budget at all,
     * which is a different thing from a budget of zero and is stored as null.
     */
    internal fun AppModel.parseBudgetMinorImpl(text: String, currency: CurrencyCode): Long? {
        val cleaned = text.trim().replace(",", "").replace(" ", "")
        if (cleaned.isEmpty()) return null
        val parts = cleaned.split('.')
        if (parts.size > 2) return null
        val whole = parts[0].toLongOrNull() ?: return null
        val fraction = parts.getOrNull(1)?.padEnd(2, '0')?.take(2)?.toLongOrNull() ?: 0L
        return whole * 100 + fraction
    }

/**
     * Sets or clears the trip's fence, in base-currency minor units.
     *
     * A separate call from creation because a budget is a thing people revise on
     * the third day, not only when they open the trip.
     */
    internal fun AppModel.editTripBudgetImpl(text: String) {
        val trip = _state.value.trip ?: return
        if (trip.isClosed) { say("Reopen the trip before changing its budget."); return }
        val minor = parseBudgetMinor(text, trip.baseCurrency)
        val updated = trip.copy(budgetMinor = minor)
        scope.launch {
            store.updateTrip(updated)
            _state.value = _state.value.copy(trip = store.trip(trip.id) ?: trip)
        }
    }

/**
     * Record how one unit of [code] trades against the trip's base currency.
     *
     * Stated as "1 THB = 2.5 INR" rather than as a pair of abstract numbers,
     * because that is the sentence a person can check against a receipt or a
     * board at the airport. Stored scaled by 1e6, so it survives the database
     * exactly and converts without ever becoming a float.
     *
     * Returns false when the text is not a number, so the page can say so rather
     * than leaving a field that silently did nothing.
     */
    internal fun AppModel.setFxRateImpl(code: String, decimal: String): Boolean {
        val trip = _state.value.trip ?: return false
        val from = com.ariadne.model.CurrencyCode.parseOrNull(code.trim().uppercase()) ?: return false
        val scaled = FxTable.rateFromDecimal(decimal) ?: return false
        if (scaled <= 0L) return false
        val rate = com.ariadne.model.Rate(
            base = from,
            quote = trip.baseCurrency,
            date = _state.value.today ?: clock.today(),
            rateScaled = scaled,
        )
        scope.launch {
            store.upsertRate(rate)
            loadRates()
            // Every figure on every page is downstream of this table, so the day
            // and the trip both have to be re-read.
            _state.value.today?.let { refreshDay(it) }
            loadTripDays(trip)
            loadSpendingRecords()
        }
        return true
    }

    internal fun AppModel.clearFxRateImpl(code: String) {
        val trip = _state.value.trip ?: return
        val from = com.ariadne.model.CurrencyCode.parseOrNull(code.trim().uppercase()) ?: return
        scope.launch {
            store.deleteRate(from, trip.baseCurrency)
            loadRates()
            _state.value.today?.let { refreshDay(it) }
            loadTripDays(trip)
            loadSpendingRecords()
        }
    }

    internal fun AppModel.rateLabelImpl(code: String): String? {
        val trip = _state.value.trip ?: return null
        val from = com.ariadne.model.CurrencyCode.parseOrNull(code.trim().uppercase()) ?: return null
        if (from == trip.baseCurrency) return null
        val scaled = fx.rateOrNull(from, trip.baseCurrency, _state.value.today ?: clock.today())
            ?: return null
        return "1 ${from.code} = ${formatScaled(scaled)} ${trip.baseCurrency.code}"
    }

    internal fun AppModel.rateDateLabelImpl(code: String): String? {
        val trip = _state.value.trip ?: return null
        val from = com.ariadne.model.CurrencyCode.parseOrNull(code.trim().uppercase()) ?: return null
        if (from == trip.baseCurrency) return null
        val date = _state.value.today ?: clock.today()
        val direct = fxRates
            .filter { it.base == from && it.quote == trip.baseCurrency && it.date <= date }
            .maxByOrNull { LocalDay.toEpochDay(it.date) }
        val selected = direct ?: fxRates
            .filter { it.base == trip.baseCurrency && it.quote == from && it.date <= date }
            .maxByOrNull { LocalDay.toEpochDay(it.date) }
        return selected?.date?.takeUnless { it == MvpRates.referenceDate }?.iso
    }

    internal fun AppModel.currenciesInUseImpl(): List<String> {
        val base = _state.value.trip?.baseCurrency?.code ?: return emptyList()
        return (_state.value.dayCapturesAll.values.flatten() + _state.value.dayCaptures)
            .mapNotNull { it.currency?.code }
            .distinct()
            .filter { it != base }
            .sorted()
    }

    internal fun AppModel.formatScaledImpl(scaled: Long): String {
        val whole = scaled / FxTable.SCALE
        val fraction = (scaled % FxTable.SCALE).toString().padStart(6, '0').trimEnd('0')
        return if (fraction.isEmpty()) whole.toString() else "$whole.$fraction"
    }

    internal fun AppModel.editTripCurrencyImpl(code: String) {
        val trip = _state.value.trip ?: return
        if (trip.isClosed) { say("Reopen the trip before changing its currency."); return }
        val currency = CurrencyCode.parseOrNull(code) ?: return
        scope.launch {
            val changed = outbox.exclusive {
                val fresh = store.trip(trip.id) ?: return@exclusive false
                if (fresh.isClosed) return@exclusive false
                store.updateTrip(fresh.copy(baseCurrency = currency))
                if (fresh.baseCurrency != currency) {
                    // A snapshot is against the old trip base. Never reinterpret it as a
                    // rate against the newly chosen base after an explicit reopening.
                    store.capturesForTrip(trip.id).forEach { store.recordRate(it.id, null, null) }
                }
                true
            }
            if (!changed) { say("Reopen the trip before changing its currency."); return@launch }
            settings = settings.copy(baseCurrency = currency)
            store.saveSettings(settings)
            val saved = store.trip(trip.id) ?: trip
            _state.value = _state.value.copy(trip = saved)
            _state.value.today?.let { refreshDay(it) }
            loadTripDays(saved)
            loadSpendingRecords()
            // Rates for the new base can be fetched explicitly from Preferences.
        }
    }

/**
     * The selected landing currency is the one home currency for the account on
     * this device. Changing it updates every trip's conversion target while leaving
     * each trip's own base currency and original expense amounts untouched.
     */
    internal fun AppModel.editTripHomeCurrencyImpl(code: String) {
        val currency = CurrencyCode.parseOrNull(code) ?: return
        if (currency == settings.homeCurrency) return
        val updated = settings.copy(homeCurrency = currency, baseCurrency = currency)
        scope.launch {
            try {
                persistHomeCurrency(currency, updated)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (failure: Exception) {
                report(failure)
            }
        }
    }

    internal suspend fun AppModel.persistHomeCurrencyImpl(currency: CurrencyCode, updatedSettings: Settings) {
        val trips = store.trips()
        val updatedTrips = trips.map { trip ->
            if (trip.homeCurrency == currency) trip else trip.copy(homeCurrency = currency)
        }
        updatedTrips.forEachIndexed { index, trip ->
            if (trip != trips[index]) store.updateTrip(trip)
        }
        store.saveSettings(updatedSettings)
        settings = updatedSettings
        val currentTrip = _state.value.trip?.let { if (it.isClosed) it else it.copy(homeCurrency = currency) }
        _state.value = _state.value.copy(
            homeCurrency = currency.code,
            trips = updatedTrips,
            trip = currentTrip,
            draft = if (currentTrip == null) _state.value.draft.copy(currency = currency.code) else _state.value.draft,
        )
        if (currentTrip != null) {
            val day = _state.value.today
            if (day != null) refreshDay(day) else loadTripDays(currentTrip)
        }
        loadSpendingRecords()
    }

    internal fun AppModel.searchImpl(query: String) {
        val results = index.search(query, today = clock.today())
        _state.value = _state.value.copy(searchQuery = query, searchResults = results)
    }

    internal fun AppModel.goImpl(route: Route) {
        if (route == Route.NewTrip && _state.value.trips.isEmpty() &&
            (!settings.preferencesConfirmed || !settings.introCompleted)) {
            _state.value = _state.value.copy(route = Route.Onboarding)
            return
        }
        refreshCalendar()
        val current = _state.value.route
        if (current == route) return
        // Moving between pages closes whatever is open over them: an overlay belongs
        // to the page it was raised from, not to the app.
        if (_state.value.shutterOpen || _state.value.sheetCaptureId != null || _state.value.shutterDay != null) {
            _state.value = _state.value.copy(shutterOpen = false, shutterDay = null, sheetCaptureId = null)
        }
        // An armed delete is about one photograph. Carried to the next page it would
        // be one tap from deleting the wrong one, so travel disarms it — the same
        // rule the two-tap delete exists for.
        if (_state.value.entryDeleteArmed) entryDeleteArmedOff()
        // "Today" is a promise about a date, not just a page: arriving on it reads
        // the calendar's today, even if the last thing looked at was the 14th.
        if (route == Route.Home) {
            _state.value.trip?.let { trip ->
                val day = clock.today().coerceInto(trip)
                if (day != _state.value.today) scope.launch { runCatching { refreshDay(day) } }
            }
        }
        // A move between the four places starts a fresh stack; a move into a page
        // pushes the place it came from. One rule, stated once, so Back means the
        // same thing on every surface.
        _state.value = _state.value.copy(
            route = route,
            history = if (route.isDestination()) {
                // Landing on a place still gives Back one move: to the place you
                // came from, if it was a place.
                if (current.isDestination() && current != route) listOf(current) else emptyList()
            } else {
                (current.takeIf { current != Route.Onboarding && current != Route.NewTrip }
                    ?.let { _state.value.history + it } ?: _state.value.history)
                    .takeLast(MAX_HISTORY)
            },
        )
        if (route == Route.Trips) refreshTrips()
        if (route == Route.Stats) {
            _state.value = _state.value.copy(spendingLoaded = false)
            scope.launch { runCatching { loadSpendingRecords() }.onFailure(::report) }
        }
    }

/**
     * One step back, or false when there is nowhere left to go.
     *
     * Returning false is the signal the shell needs: with an empty stack the
     * platform's own Back (leave the app) is the right answer, and swallowing it
     * to do nothing is how an app gets a reputation for ignoring the gesture.
     */
    internal fun AppModel.backImpl(): Boolean {
        if (_state.value.route == Route.Onboarding) {
            if (_state.value.busy) return true
            if (_state.value.onboardingStep > 0) {
                onboardingPage(_state.value.onboardingStep - 1)
                return true
            }
            if (_state.value.onboardingReturnToSettings) {
                _state.value = _state.value.copy(route = Route.Preferences, onboardingReturnToSettings = false)
                return true
            }
        }
        refreshCalendar()
        val state = _state.value
        // Whatever is open over the page is what Back closes first. That is the
        // platform's own expectation, and it is also the reason the overlays are
        // state rather than routes: one gesture, one meaning.
        if (state.sheetCaptureId != null) {
            closeSheet()
            return true
        }
        if (state.shutterOpen) {
            closeShutter()
            return true
        }
        // Same rule for Back: leaving the photograph puts the delete away.
        if (state.entryDeleteArmed) entryDeleteArmedOff()
        // The reminder question is answered, not navigated past: Back closes it and
        // records the answer, exactly like **NOT FOR ME**.
        if (state.reminderSheetOpen) {
            closeReminderSheet()
            return true
        }
        val target = state.history.lastOrNull() ?: return false
        _state.value = state.copy(route = target, history = state.history.dropLast(1), shutterDay = null)
        // The place being returned to owns its own figures; re-read them rather
        // than showing what it looked like before the page that was open on top.
        val trip = state.trip
        if (trip != null) scope.launch {
            runCatching { loadTripDays(trip) }
            if (target == Route.Stats) runCatching { loadSpendingRecords() }.onFailure(::report)
        }
        return true
    }

/**
     * Fold or unfold the hanging rail.
     *
     * A view preference, so it is not persisted: reopening the app returns to the
     * full spread, which is the composition the app was designed to be read in.
     */
    internal fun AppModel.toggleRailImpl() {
        _state.value = _state.value.copy(railDocked = !_state.value.railDocked)
    }

/**
     * Make another trip the active one.
     *
     * Switching is a read, not a write: it re-binds the pages to a trip already on
     * disk. Nothing is moved or merged, because nothing here has a home other than
     * the device it was written on.
     */
    internal fun AppModel.switchTripImpl(id: String) {
        val target = _state.value.trips.firstOrNull { it.id == id } ?: return
        scope.launch {
            _state.value = _state.value.copy(busy = true)
            runCatching { bindTrip(target) }.onFailure { error ->
                report(error)
                _state.value = _state.value.copy(
                    busy = false,
                    draft = _state.value.draft.copy(
                        error = "That trip could not be opened. " +
                            (error.message ?: "Unknown error"),
                    ),
                )
            }
            _state.value = _state.value.copy(busy = false)
        }
    }

    internal fun AppModel.refreshTripsImpl() {
        scope.launch {
            runCatching {
                val register = store.trips()
                val metrics = register.associate { trip ->
                    val cards = store.dayCards(trip.id)
                    trip.id to TripRegisterMetrics(cards.size, cards.count { !it.isClosed })
                }
                _state.value = _state.value.copy(trips = register, tripRegisterMetrics = metrics)
            }.onFailure(::report)
        }
    }

/**
     * Show a day without leaving the page.
     *
     * The Days tab picks a date out of a strip, which is a *look*, not a move: the
     * page it is looking at is the same page. Routing to the record and back for
     * every date would make a strip into a maze.
     */
    internal fun AppModel.viewDayImpl(day: LocalDay) {
        scope.launch { runCatching { refreshDay(day) }.onFailure(::report) }
    }

}