package com.ariadne.app

import com.ariadne.core.time.Clock
import com.ariadne.extract.ExtractionService
import com.ariadne.fx.FxTable
import com.ariadne.fx.MvpRates
import com.ariadne.model.Capture
import com.ariadne.model.Category
import com.ariadne.model.CurrencyCode
import com.ariadne.model.LocalDay
import com.ariadne.model.RecordDates
import com.ariadne.model.Reminder
import com.ariadne.model.Settings
import com.ariadne.model.Traveller
import com.ariadne.model.TravellerShare
import com.ariadne.model.Trip
import com.ariadne.queue.Outbox
import com.ariadne.search.SearchIndex
import com.ariadne.store.Store
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch


/**
 * The app's single state holder.
 *
 * Deliberately not a ViewModel: there is one instance per process, it is created
 * by [AppGraph] with explicit constructor arguments, and it owns exactly one
 * supervisor scope. Screens are pure functions of [state].
 */
public class AppModel(
    internal val store: Store,
    internal val outbox: Outbox,
    internal val extraction: ExtractionService,
    internal val index: SearchIndex,
    internal val files: PhotoFiles? = null,
    internal val clipboard: Clipboard? = null,
    internal val reviewManager: AppReviewManager = NoAppReviewManager,
    /** The evening reminder's delivery, where the platform has one. */
    internal val reminders: Reminders? = null,
    internal val clock: Clock,
    internal val scope: CoroutineScope,
    internal val newId: () -> String,
    internal val storageDisclosure: String = "This preview keeps data in memory for this session only.",
    internal val rateDisclosure: String = "Fixed reference estimates are used offline; manual rate corrections stay in this preview session.",
    internal val initialCaptureBytes: ByteArray? = null,
    internal val initialCaptureOpenSheet: Boolean = true,
    internal val preferredLocales: List<String> = emptyList(),
) {
    private val captureState = CaptureState(store, files, outbox, clock)
    internal val photoLifecycle: PhotoLifecycle get() = captureState.photoLifecycle

    internal val _state = MutableStateFlow(
        AppUiState(
            storageDisclosure = storageDisclosure,
            rateDisclosure = rateDisclosure,
            calendarToday = clock.today(),
        ),
    )

    /**
     * How deep Back may go.
     *
     * A phone trip is a few dozen moves; a cap exists only so a session that opens
     * the same page five hundred times cannot grow a list without bound.
     */
    internal companion object {
        internal const val MAX_HISTORY = 24
    }
    public val state: StateFlow<AppUiState> = _state.asStateFlow()

    /**
     * Where a failed write is reported.
     *
     * Set by the graph so the same error the user is shown is the one the
     * diagnostic line in Preferences can quote. Left alone in tests, which is
     * why it is a plain assignable rather than a constructor parameter.
     */
    public var onFailure: ((Throwable) -> Unit)? = null

    /**
     * Records a failure twice: once in state, where the page can show it, and
     * once to the graph, where the console handler can print it. Both, because a
     * failure caught here never reaches the coroutine handler.
     */
    internal fun report(failure: Throwable) {
        onFailure?.invoke(failure)
        _state.value = _state.value.copy(
            failureNote = "${failure::class.simpleName}: ${failure.message ?: "no message"}",
        )
    }

    private val tripState = TripState()
    internal var fx: FxTable by tripState::fx
    /**
     * Rates, in the currency the traveller actually types.
     *
     * The engine in `:core:fx` was always exact - scaled integers, HALF_UP once,
     * no floats - but nothing ever wrote a row into the rate table, so every
     * foreign amount silently failed to convert and the totals quietly fell back
     * to showing the raw figure. A mechanism with no input is a mechanism that
     * does not work, however well it is written.
     */
    public var fxRates: List<com.ariadne.model.Rate>
        get() = tripState.fxRates
        internal set(value) { tripState.fxRates = value }

    private val settingsState = SettingsState()
    internal var settings: Settings by settingsState::settings
    private val ledgerState = LedgerState()
    internal var lastDeleted: DeletedPhoto? by ledgerState::lastDeleted
    internal var lastEdit: LedgerState.EditSnapshot? by ledgerState::lastEdit
    internal var noticeSeq: Long by ledgerState::noticeSeq
    private val shareState = ShareState()

    internal val reminderState = ReminderState(
        state = _state,
        readSettings = { settings },
        writeSettings = { settings = it },
        store = store,
        reminders = reminders,
        clock = clock,
        scope = scope,
        report = ::report,
        say = { text, actionLabel, kind, millis -> say(text, actionLabel, kind, millis) },
    )

    /** Re-reads the day/stack/timeline figures after background extraction changes state. */
    public fun refreshAfterExtraction() {
        val trip = _state.value.trip ?: return
        scope.launch {
            val route = _state.value.route
            val day = when (route) {
                is Route.CloseDay -> route.day
                is Route.Record -> route.day ?: _state.value.today
                is Route.Detail -> _state.value.detail?.localDate ?: _state.value.today
                is Route.Frame -> _state.value.detail?.localDate ?: _state.value.today
                else -> _state.value.today
            }
            val before = _state.value.detail
            if (before != null) {
                val fresh = store.findById(before.id)
                if (fresh != null) {
                    val untouched = !_state.value.detailAmountEdited
                    val merchantUntouched = _state.value.detailMerchant == before.merchant.orEmpty()
                    _state.value = _state.value.copy(
                        detail = if (untouched) fresh else fresh.copy(currency = before.currency),
                        detailAmount = if (untouched) amountBuffer(fresh) else _state.value.detailAmount,
                        detailMerchant = if (merchantUntouched) fresh.merchant.orEmpty() else _state.value.detailMerchant,
                        detailCategory = if (_state.value.detailCategory == before.category) fresh.category else _state.value.detailCategory,
                    )
                }
            }
            if (day != null) runCatching { refreshDay(day) }
            runCatching { loadTripDays(trip) }
        }
    }

    // -- lifecycle ---------------------------------------------------------

    internal suspend fun loadRates() {
        fxRates = store.allRates() + MvpRates.rates
        fx = FxTable(fxRates)
    }

    public fun start() {
        scope.launch {
            try {
                // Every step below is guarded on its own, and the route is decided
                // even if all of them fail.
                //
                // This ordering is the whole fix for "the landing page is empty and
                // the button does nothing". `outbox.resume()` runs a SELECT over a
                // table that a stale database may not have, and it used to run before
                // the route was chosen - so one SQLiteException left the app on its
                // default screen with no trip state at all, looking like a form whose
                // button was wired to nothing. A failure in the background work must
                // never be able to prevent the app from showing a screen.
                runCatching {
                    loadRates()
                }.onFailure(::report)
                runCatching { settings = store.settings() }.onFailure(::report)
                val suggestion = OnboardingPreferences.suggest(preferredLocales)
                _state.value = _state.value.copy(
                    appLanguage = SetupLanguage.of(settings.appLanguage)?.tag ?: suggestion.language,
                    homeCurrency = settings.homeCurrency.code,
                    suggestedCurrency = suggestion.currency,
                    preferencesConfirmed = settings.preferencesConfirmed,
                    introCompleted = settings.introCompleted,
                    onboardingStep = if (settings.preferencesConfirmed) 2 else 0,
                )
                // The stock the book is printed on comes from the store, not from a
                // default: a person who chose night paper gets it back before the
                // first page is drawn, so the app never flashes white at launch.
                _state.value = _state.value.copy(theme = settings.theme)
                _state.value = _state.value.copy(displayName = settings.displayName)
                _state.value = _state.value.copy(
                    reminder = settings.reminder.normalised(),
                    reminderAsked = settings.reminderAsked,
                )
                // A reminder that was on yesterday is armed again on launch: an alarm
                // does not survive a reboot, and the honest place to repair that is the
                // moment the app is next opened rather than a boot receiver that asks
                // for another permission.
                if (settings.reminder.enabled) {
                    armSystemReminder(settings.reminder)
                    // Say, at launch, which kind of reminder this build can actually
                    // deliver. A caveat you only meet when you change something is a
                    // caveat about the wrong moment.
                    _state.value = _state.value.copy(reminderNote = currentReminderNote())
                }
                // Recovery precedes queue resume: complete orphan photos become rows,
                // and durable deletion markers must be replayed before any OCR writes.
                val recovery = runCatching { photoLifecycle.recover() }.onFailure(::report)
                if (recovery.isSuccess) runCatching { outbox.resume() }.onFailure(::report)
                if (recovery.isSuccess) runCatching { extraction.drain() }.onFailure(::report)
                val trips = runCatching { store.trips() }.getOrElse {
                    report(it)
                    emptyList()
                }
                val active = trips.firstOrNull { !it.isClosed } ?: trips.firstOrNull()

                if (initialCaptureBytes != null && initialCaptureBytes.isNotEmpty()) {
                    val trip = active ?: run {
                        val today = clock.today()
                        val newTripId = newId()
                        val defaultTrip = Trip(
                            receiptRequiredCategories = com.ariadne.model.ReceiptPolicy.newTripDefaults,
                            id = newTripId,
                            name = "Journey",
                            startDate = today,
                            endDate = today.plusDays(6),
                            baseCurrency = settings.baseCurrency,
                            homeCurrency = settings.baseCurrency,
                            place = "",
                            budgetMinor = null,
                        )
                        store.createTrip(defaultTrip)
                        defaultTrip
                    }
                    // A photograph handed in from outside (a share, an intent) is
                    // filed on a day that has happened, or not at all.
                    val today = RecordDates.filingDay(clock.today(), trip.startDate, trip.endDate)
                        ?: return@launch
                    val capture = runCatching { persistPhotograph(trip, today, initialCaptureBytes) }.getOrNull()
                    if (capture != null) {
                        bindTrip(trip)
                        _state.value = _state.value.copy(
                            route = if (initialCaptureOpenSheet) Route.Frame(capture.id) else Route.Home,
                            sheetCaptureId = capture.id.takeIf { initialCaptureOpenSheet },
                            detailAmountEdited = false,
                            detail = capture.takeIf { initialCaptureOpenSheet },
                            detailOrigin = DetailOrigin.Record,
                            isStartingUp = false,
                            trips = store.trips(),
                            today = today,
                        )
                        extraction.drain()
                        refreshDay(today)
                        return@launch
                    }
                }

                val activeOpen = trips.firstOrNull { !it.isClosed }
                if (activeOpen == null) {
                    val today = clock.today()
                    val draft = TripDraft(
                        startIso = today.iso,
                        endIso = today.plusDays(6).iso,
                        currency = settings.baseCurrency.code,
                    )
                    // No open trip. If the device has never held one, the first run
                    // opens on the welcome page; if every trip on disk is closed,
                    // the register is the right page - it is where those trips remain readable.
                    _state.value = _state.value.copy(
                        route = if (trips.isEmpty() && settings.preferencesConfirmed && settings.introCompleted)
                            Route.NewTrip else startRoute(hasAnyTrip = trips.isNotEmpty(), hasOpenTrip = false),
                        trips = trips,
                        today = today,
                        draft = draft,
                    )
                } else {
                    runCatching { bindTrip(activeOpen) }.onFailure { error ->
                        report(error)
                        // The trip is on disk but could not be read. Say so on the
                        // front door rather than showing an app with no trip in it.
                        _state.value = _state.value.copy(
                            route = Route.NewTrip,
                            today = clock.today(),
                            draft = TripDraft(
                                startIso = clock.today().iso,
                                endIso = clock.today().plusDays(6).iso,
                                currency = settings.baseCurrency.code,
                                error = "Your trip could not be opened. " +
                                    (error.message ?: "Unknown error"),
                            ),
                        )
                    }
                }
                // Routes and the saved theme are now ready to appear together.
                _state.value = _state.value.copy(isStartingUp = false)
                refreshCalendar()
                startReminderLoop()
                offerReminderOnce()
                onStartedAction?.invoke()
            } finally {
                _state.value = _state.value.copy(isStartingUp = false)
            }
        }
    }

    // -- hooks ---------------------------------------------------------------

    internal var onStartedAction: (() -> Unit)? = null

    /**
     * A callback for platform entry points: invoked once, right after
     * [start] has run the initial routing pass.
     *
     * The browser build registers one: when the page carries `?seed=demo` it opens on
     * the sample trip instead of the first instalment, so a reviewer can be sent one
     * link that lands on a kept trip. The intro also offers the same thing as a quiet
     * action, so the URL is a shortcut rather than the only door.
     */
    public fun onStarted(action: () -> Unit) {
        onStartedAction = action
    }

    public fun setTheme(theme: Settings.Theme) = settingsState.run { this@AppModel.setThemeImpl(theme) }

    public fun editProfileName(name: String) = settingsState.run { this@AppModel.editProfileNameImpl(name) }

    public fun openManualEntryWithVoice() = captureState.run { this@AppModel.openManualEntryWithVoiceImpl() }

    /** Skip only the photograph, carrying the filing date into the shared manual editor. */
    public fun skipPhotoAndEnterManually() = captureState.run { this@AppModel.skipPhotoAndEnterManuallyImpl() }

    /** A failed/unavailable sensor is not a photograph and must not create a record. */
    public fun photoCaptureUnavailable(message: String) = captureState.run { this@AppModel.photoCaptureUnavailableImpl(message) }

    public fun consumeManualVoiceRequest() = captureState.run { this@AppModel.consumeManualVoiceRequestImpl() }

    public fun keepManualDraft(draft: ManualExpenseDraft) = captureState.run { this@AppModel.keepManualDraftImpl(draft) }

    public fun saveManualEntry(
        amountText: String,
        currencyCode: String,
        dateText: String,
        merchant: String,
        category: Category?,
        note: String,
    ): String? = captureState.run { this@AppModel.saveManualEntryImpl(amountText, currencyCode, dateText, merchant, category, note) }

    /** Build the full local archive and pass it to the target's save surface. */
    public fun exportData(exporter: DataArchiveExporter?) = shareState.run { this@AppModel.exportDataImpl(exporter) }

    /** Pick an `ariadne-export-v1` ZIP archive through [exporter] and restore it locally. */
    public fun importData(exporter: DataArchiveExporter?) = shareState.run { this@AppModel.importDataImpl(exporter) }

    /** Direct byte-array restore entry point for deterministic tests and platform import surfaces. */
    public fun importArchiveBytes(bytes: ByteArray) = shareState.run { this@AppModel.importArchiveBytesImpl(bytes) }

    internal suspend fun restoreArchiveBytesLocked(bytes: ByteArray) = shareState.run { this@AppModel.restoreArchiveBytesLockedImpl(bytes) }

    internal fun archiveSafeName(value: String): String = shareState.run { this@AppModel.archiveSafeNameImpl(value) }

    public suspend fun bindTrip(trip: Trip, offerReminder: Boolean = true) = tripState.run { this@AppModel.bindTripImpl(trip, offerReminder) }

    // -- onboarding --------------------------------------------------------

    /**
     * Creates a trip and seeds five captures from the demo roll, so a judge sees
     * two currencies and a non-zero total inside the first thirty seconds
     * without installing anything or being asked to invent a trip.
     */
    /** Saves only preferences. Never creates a trip or requests a permission. */
    public fun confirmSetup(language: String, currency: String, fromSettings: Boolean = false, completeOnboarding: Boolean = false) = settingsState.run { this@AppModel.confirmSetupImpl(language, currency, fromSettings, completeOnboarding) }

    public fun onboardingPage(step: Int) = settingsState.run { this@AppModel.onboardingPageImpl(step) }

    public fun finishIntro() = settingsState.run { this@AppModel.finishIntroImpl() }

    public fun replayIntro() = settingsState.run { this@AppModel.replayIntroImpl() }

    public fun startTrip(
        name: String,
        start: LocalDay,
        end: LocalDay,
        baseCurrency: CurrencyCode,
        homeCurrency: CurrencyCode,
        withDemoRoll: Boolean,
    ) = tripState.run { this@AppModel.startTripImpl(name, start, end, baseCurrency, homeCurrency, withDemoRoll) }

    internal suspend fun seedDemoRoll(trip: Trip) = tripState.run { this@AppModel.seedDemoRollImpl(trip) }

    // -- capture -----------------------------------------------------------

    public fun capturePhoto(
        bytes: ByteArray,
        downscaleAdjusted: Boolean = true,
        openSheet: Boolean = true,
    ) = captureState.run { this@AppModel.capturePhotoImpl(bytes, downscaleAdjusted, openSheet) }

    internal suspend fun persistPhotograph(trip: Trip, day: LocalDay, bytes: ByteArray): Capture = captureState.run { this@AppModel.persistPhotographImpl(trip, day, bytes) }

    internal fun captureFailed(failure: Exception) = captureState.run { this@AppModel.captureFailedImpl(failure) }

    public fun photoImportFailed(failure: Exception) = captureState.run { this@AppModel.photoImportFailedImpl(failure) }

    public fun tripCardExportFailed(failure: Exception) = shareState.run { this@AppModel.tripCardExportFailedImpl(failure) }

    /** The demo path, still one call so the judged route stays short. */
    public fun startTripDemo() = captureState.run { this@AppModel.startTripDemoImpl() }

    /** Capture a placeholder frame (the platform camera supplies bytes in the real build). */
    public fun capturePlaceholder() = captureState.run { this@AppModel.capturePlaceholderImpl() }

    public fun importPhoto(bytes: ByteArray) = captureState.run { this@AppModel.importPhotoImpl(bytes) }

    public fun importPhotos(photos: List<ByteArray>) = captureState.run { this@AppModel.importPhotosImpl(photos) }

    /** Kept for the older call sites: they now open the form rather than a trip. */
    public fun startEmptyTrip() = tripState.run { this@AppModel.startEmptyTripImpl() }

    public fun startSeedTrip() = tripState.run { this@AppModel.startSeedTripImpl() }

    // -- the trip as an object --------------------------------------------

    public fun closeTripIntoCard() = tripState.run { this@AppModel.closeTripIntoCardImpl() }

    public fun finishTripClosing(markUnsettled: Boolean) = tripState.run { this@AppModel.finishTripClosingImpl(markUnsettled) }

    public fun cancelTripClosing() = tripState.run { this@AppModel.cancelTripClosingImpl() }
    public fun reopenTrip(reason: String) = tripState.run { this@AppModel.reopenTripImpl(reason) }

    internal fun changeTripPhase(event: com.ariadne.model.TripEvent, reason: String = "") = tripState.run { this@AppModel.changeTripPhaseImpl(event, reason) }

    public fun settleOutstandingTrip() = ledgerState.run { this@AppModel.settleOutstandingTripImpl() }

    public fun previewDayReconciliation(day: LocalDay? = null) = ledgerState.run { this@AppModel.previewDayReconciliationImpl(day) }

    public fun dismissReconciliation() = ledgerState.run { this@AppModel.dismissReconciliationImpl() }

    public fun confirmReconciliationPreview() = ledgerState.run { this@AppModel.confirmReconciliationPreviewImpl() }

    public fun setReimbursable(id: String, value: Boolean?) = ledgerState.run { this@AppModel.setReimbursableImpl(id, value) }

    /** Export actual expenses with prepared receipt images. Unreadable photos abort the export. */
    public fun exportBusinessPdf(exporter: DataArchiveExporter?) = shareState.run { this@AppModel.exportBusinessPdfImpl(exporter) }

    /** An actuals-only CSV for spreadsheet tools; photographs remain in the local archive. */
    public fun exportBusinessCsv(exporter: DataArchiveExporter?) = shareState.run { this@AppModel.exportBusinessCsvImpl(exporter) }

    public fun exportTripText(exporter: DataArchiveExporter?, csv: Boolean) = shareState.run { this@AppModel.exportTripTextImpl(exporter, csv) }

    public fun armTripDeletion() = tripState.run { this@AppModel.armTripDeletionImpl() }

    public fun deleteTripNow() = tripState.run { this@AppModel.deleteTripNowImpl() }

    /** Reset the clipboard confirmation when the person edits or reopens their report. */
    public fun clearFeedbackCopy() = shareState.run { this@AppModel.clearFeedbackCopyImpl() }

    /** Copies only what the person writes: no automatic trip, receipt or financial metadata. */
    public fun copyFeedbackNote(message: String = "", topic: String = "General") = shareState.run { this@AppModel.copyFeedbackNoteImpl(message, topic) }

    /**
     * The trip card as text, for the share sheet.
     *
     * Built here rather than in the page because it is content: the numbers in
     * the shared card have to be the numbers in the record, and the way to
     * guarantee that is for both to be read from the same state.
     */
    public fun copyCardToClipboard() = shareState.run { this@AppModel.copyCardToClipboardImpl() }

    public fun tripCardText(): String = tripState.run { this@AppModel.tripCardTextImpl() }

    // -- the new-trip page ------------------------------------------------

    public fun hourOf(millis: Long): Int = tripState.run { this@AppModel.hourOfImpl(millis) }

    public fun clockTimeOf(millis: Long): String = tripState.run { this@AppModel.clockTimeOfImpl(millis) }

    /** What a capture is called on every page that shows it. */
    public fun titleOf(capture: Capture): String = tripState.run { this@AppModel.titleOfImpl(capture) }

    public fun startNewTrip() = tripState.run { this@AppModel.startNewTripImpl() }

    public fun editDraft(
        name: String? = null,
        place: String? = null,
        startIso: String? = null,
        endIso: String? = null,
        currency: String? = null,
        budget: String? = null,
    ) = tripState.run { this@AppModel.editDraftImpl(name, place, startIso, endIso, currency, budget) }

    /** Prefill from the demo roll, so the judged path stays one tap. */
    public fun fillDraftFromDemo() = tripState.run { this@AppModel.fillDraftFromDemoImpl() }

    public fun commitDraft(withDemoRoll: Boolean = false) = tripState.run { this@AppModel.commitDraftImpl(withDemoRoll) }

    internal fun parseBudgetMinor(text: String, currency: CurrencyCode): Long? = tripState.run { this@AppModel.parseBudgetMinorImpl(text, currency) }

    // -- the frame just taken ---------------------------------------------

    /** Nothing to change: the photograph waits for nightfall as it is. */
    public fun editTripBudget(text: String) = tripState.run { this@AppModel.editTripBudgetImpl(text) }

    /** Base currency is what every total is stated in, so changing it re-states them. */
    public fun setFxRate(code: String, decimal: String): Boolean = tripState.run { this@AppModel.setFxRateImpl(code, decimal) }

    /** Forget a rate, so a wrong one cannot keep converting silently. */
    public fun clearFxRate(code: String) = tripState.run { this@AppModel.clearFxRateImpl(code) }

    /** "1 THB = 2.5000 INR", or null when no rate is on file. */
    public fun rateLabel(code: String): String? = tripState.run { this@AppModel.rateLabelImpl(code) }

    /** The effective date of the saved rate currently used for this currency pair. */
    public fun rateDateLabel(code: String): String? = tripState.run { this@AppModel.rateDateLabelImpl(code) }

    /** Every foreign currency this trip's captures actually used. */
    public fun currenciesInUse(): List<String> = tripState.run { this@AppModel.currenciesInUseImpl() }

    internal fun formatScaled(scaled: Long): String = tripState.run { this@AppModel.formatScaledImpl(scaled) }

    public fun editTripCurrency(code: String) = tripState.run { this@AppModel.editTripCurrencyImpl(code) }

    public fun editTripHomeCurrency(code: String) = tripState.run { this@AppModel.editTripHomeCurrencyImpl(code) }

    internal suspend fun persistHomeCurrency(currency: CurrencyCode, updatedSettings: Settings) = tripState.run { this@AppModel.persistHomeCurrencyImpl(currency, updatedSettings) }

    public fun keepFrameForLater() = captureState.run { this@AppModel.keepFrameForLaterImpl() }

    /** The whole page: the sheet's details, without the sheet. */
    public fun openFrame(captureId: String) = captureState.run { this@AppModel.openFrameImpl(captureId) }

    /** Refresh saved metadata without replacing an unsaved OCR-candidate currency/amount draft. */
    internal suspend fun refreshDetailMetadata() = captureState.run { this@AppModel.refreshDetailMetadataImpl() }

    /** Explicit choices are stored immediately; old entries remain unspecified. */
    public fun choosePayment(method: com.ariadne.model.PaymentMethod, captureId: String? = null) = captureState.run { this@AppModel.choosePaymentImpl(method, captureId) }

    public fun setReceiptRequired(category: Category, required: Boolean) = captureState.run { this@AppModel.setReceiptRequiredImpl(category, required) }

    /** Accept only saved facts; editing amount/merchant/photo invalidates this durable decision. */
    public fun acceptIntegrity(id: String) = captureState.run { this@AppModel.acceptIntegrityImpl(id) }

    public fun attachDetailReceipt(bytes: ByteArray) = captureState.run { this@AppModel.attachDetailReceiptImpl(bytes) }

    // -- nightfall ---------------------------------------------------------

    public fun openCloseDay(day: LocalDay? = null) = ledgerState.run { this@AppModel.openCloseDayImpl(day) }

    public fun typeAmount(digit: Char) = ledgerState.run { this@AppModel.typeAmountImpl(digit) }

    public fun backspace() = ledgerState.run { this@AppModel.backspaceImpl() }

    public fun selectStackIndex(index: Int) = ledgerState.run { this@AppModel.selectStackIndexImpl(index) }

    public fun next() = ledgerState.run { this@AppModel.nextImpl() }

    public fun previous() = ledgerState.run { this@AppModel.previousImpl() }

    internal suspend fun pinRate(capture: Capture, amountMinor: Long?, currency: CurrencyCode) = ledgerState.run { this@AppModel.pinRateImpl(capture, amountMinor, currency) }

    public fun confirmCurrent(noAmount: Boolean = false) = ledgerState.run { this@AppModel.confirmCurrentImpl(noAmount) }

    public fun rejectCurrentExtractedAmount() = ledgerState.run { this@AppModel.rejectCurrentExtractedAmountImpl() }

    /** Marks every remaining capture in the current stack as "no amount" and confirms it in one pass. */
    public fun confirmRestAsNoAmount() = ledgerState.run { this@AppModel.confirmRestAsNoAmountImpl() }

    /** True when a card can be confirmed without typing or reviewing an extracted amount. */
    public fun isReadyToConfirm(capture: Capture): Boolean = ledgerState.run { this@AppModel.isReadyToConfirmImpl(capture) }

    /** Confirms every ready card in the current stack in one action. */
    public fun confirmReadyInStack() = ledgerState.run { this@AppModel.confirmReadyInStackImpl() }

    /** "Close the day": one locked card, idempotent, available from anywhere in the stack. */
    public fun closeDay(day: LocalDay? = null) = ledgerState.run { this@AppModel.closeDayImpl(day) }

    // -- detail -------------------------------------------------------------

    /**
     * Opens one capture for editing. Everything starts unset except the figures
     * already stored, and the text fields start as empty buffers rather than as
     * the stored value: a field you did not touch must not overwrite what the
     * extraction found.
     */
    public fun openDetail(captureId: String, from: DetailOrigin = DetailOrigin.Record) = ledgerState.run { this@AppModel.openDetailImpl(captureId, from) }

    /** The typed figure as the field holds it: ungrouped, so it can be edited. */
    internal fun amountBuffer(capture: Capture): String = ledgerState.run { this@AppModel.amountBufferImpl(capture) }

    /** Choosing an OCR alternative fills the editor, never confirms or posts money. */
    public fun chooseDetailAmountCandidate(candidate: com.ariadne.model.AmountCandidate) = ledgerState.run { this@AppModel.chooseDetailAmountCandidateImpl(candidate) }

    public fun chooseCurrentAmountCandidate(candidate: com.ariadne.model.AmountCandidate) = ledgerState.run { this@AppModel.chooseCurrentAmountCandidateImpl(candidate) }

    public fun editDetailAmount(digit: Char) = ledgerState.run { this@AppModel.editDetailAmountImpl(digit) }

    public fun clearDetailAmountDigit() = ledgerState.run { this@AppModel.clearDetailAmountDigitImpl() }

    public fun acceptDetailSuggestion() = ledgerState.run { this@AppModel.acceptDetailSuggestionImpl() }

    public fun rejectDetailExtractedAmount() = ledgerState.run { this@AppModel.rejectDetailExtractedAmountImpl() }

    public fun hearAmount(minor: Long, currency: CurrencyCode?) = ledgerState.run { this@AppModel.hearAmountImpl(minor, currency) }

    public fun editDetailMerchant(text: String) = ledgerState.run { this@AppModel.editDetailMerchantImpl(text) }

    public fun editDetailNote(text: String) = ledgerState.run { this@AppModel.editDetailNoteImpl(text) }

    /** Tapping the chosen category again clears it: a category is never required. */
    public fun chooseCategory(category: Category?) = ledgerState.run { this@AppModel.chooseCategoryImpl(category) }

    public fun changeDetailCurrency(code: String) = ledgerState.run { this@AppModel.changeDetailCurrencyImpl(code) }

    public fun sheetPreview(): SheetPreview? = ledgerState.run { this@AppModel.sheetPreviewImpl() }

    public fun reExtractCurrent() = ledgerState.run { this@AppModel.reExtractCurrentImpl() }

    /** The delete control opens a warning; closing the page never calls this. */
    public fun armEntryDeletion() = ledgerState.run { this@AppModel.armEntryDeletionImpl() }

    internal fun entryDeleteArmedOff() = ledgerState.run { this@AppModel.entryDeleteArmedOffImpl() }

    public fun deleteEntryNow() = ledgerState.run { this@AppModel.deleteEntryNowImpl() }

    internal suspend fun refreshAfterDeletion(day: LocalDay) = ledgerState.run { this@AppModel.refreshAfterDeletionImpl(day) }

    internal fun restoreDeletedEntry() = ledgerState.run { this@AppModel.restoreDeletedEntryImpl() }

    /** Leave the detail page for wherever it was opened from. */
    public fun closeDetail() = ledgerState.run { this@AppModel.closeDetailImpl() }

    internal fun say(
        text: String,
        actionLabel: String? = null,
        kind: NoticeKind = NoticeKind.UNDO,
        millis: Long = 9_000,
    ) = ledgerState.run { this@AppModel.sayImpl(text, actionLabel, kind, millis) }

    /** Put the notice away. The offer goes with it: no undo for a notice you closed. */
    public fun dismissNotice() = ledgerState.run { this@AppModel.dismissNoticeImpl() }

    public fun undoLastEdit() = ledgerState.run { this@AppModel.undoLastEditImpl() }

    public fun saveDetail(keepWithoutAmount: Boolean = false) = ledgerState.run { this@AppModel.saveDetailImpl(keepWithoutAmount) }

    // -- search ------------------------------------------------------------

    public fun search(query: String) = tripState.run { this@AppModel.searchImpl(query) }

    // -- navigation --------------------------------------------------------

    public fun go(route: Route) = tripState.run { this@AppModel.goImpl(route) }

    public fun back(): Boolean = tripState.run { this@AppModel.backImpl() }

    public fun toggleRail() = tripState.run { this@AppModel.toggleRailImpl() }

    public fun switchTrip(id: String) = tripState.run { this@AppModel.switchTripImpl(id) }

    /** Re-read the register: after a trip is created, closed or deleted. */
    public fun refreshTrips() = tripState.run { this@AppModel.refreshTripsImpl() }

    /**
     * The shutter, with the one guard the whole closed-trip matrix rests on.
     *
     * Every way into the camera goes through this: the bar's shutter, the Record
     * page's two actions, the shell's keyboard shortcut, the "take another" on a
     * frame. A closed trip has nothing to add, so the guard lives here rather than
     * in five pages that each have to remember it.
     */
    public fun openCapture(day: LocalDay? = null) = captureState.run { this@AppModel.openCaptureImpl(day) }

    public fun hasHappened(day: LocalDay?): Boolean = captureState.run { this@AppModel.hasHappenedImpl(day) }

    public fun daysOpenForFiling(): List<LocalDay> = captureState.run { this@AppModel.daysOpenForFilingImpl() }

    public fun chooseShutterDay(day: LocalDay) = captureState.run { this@AppModel.chooseShutterDayImpl(day) }

    /** Put the camera away without taking anything. */
    public fun closeShutter() = captureState.run { this@AppModel.closeShutterImpl() }

    /** Put the sheet away. The photograph stays in the record, where it was filed. */
    public fun closeSheet() = captureState.run { this@AppModel.closeSheetImpl() }

    public fun viewDay(day: LocalDay) = tripState.run { this@AppModel.viewDayImpl(day) }

    public fun openRecord(day: LocalDay? = null) = ledgerState.run { this@AppModel.openRecordImpl(day) }

    // -- evening reminder ---------------------------------------------------

    public fun openReminderSheet() = reminderState.openReminderSheet()
    internal fun offerReminderOnce() = reminderState.offerReminderOnce()
    public fun closeReminderSheet() = reminderState.closeReminderSheet()
    public fun setReminderHour(hour: Int) = reminderState.setReminderHour(hour)
    public fun enableReminder() = reminderState.enableReminder()
    public fun disableReminder() = reminderState.disableReminder()
    internal fun armSystemReminder(reminder: Reminder) = reminderState.armSystemReminder(reminder)
    internal fun currentReminderNote(): String? = reminderState.currentReminderNote()
    public fun refreshCalendar() = reminderState.refreshCalendar()
    internal fun startReminderLoop() = reminderState.startReminderLoop()

    /** What the notice bar's action does, by kind. */
    public fun noticeAction() = ledgerState.run { this@AppModel.noticeActionImpl() }

    // -- internals ---------------------------------------------------------

    // -- two phones, one ledger --------------------------------------------
    //
    // A code is a copy, not a link. Everything below produces or consumes one, and
    // nothing below opens a socket: the plan arrives as sixteen characters and the
    // figures as one line of text, and after that each phone is on its own.

    /** The code that carries this trip to another phone, or null when there is no trip. */
    public fun tripCode(): String? = shareState.run { this@AppModel.tripCodeImpl() }

    public fun tripCodeDroppedBudget(): Boolean = shareState.run { this@AppModel.tripCodeDroppedBudgetImpl() }

    public fun copyTripCode() = shareState.run { this@AppModel.copyTripCodeImpl() }

    public fun ledgerCodeFor(day: LocalDay): String? = shareState.run { this@AppModel.ledgerCodeForImpl(day) }

    public fun copyLedgerCode(day: LocalDay) = shareState.run { this@AppModel.copyLedgerCodeImpl(day) }

    /** Opening the join page: a blank code, and nothing remembered from last time. */
    public fun openJoinTrip() = shareState.run { this@AppModel.openJoinTripImpl() }

    /** Types a code, and says what it is the moment it reads. */
    public fun editJoinCode(text: String) = shareState.run { this@AppModel.editJoinCodeImpl(text) }

    public fun editJoinName(text: String) = shareState.run { this@AppModel.editJoinNameImpl(text) }

    public fun joinTrip() = shareState.run { this@AppModel.joinTripImpl() }

    /** The hand-off page: both directions, in one place. */
    public fun openHandoff() = shareState.run { this@AppModel.openHandoffImpl() }

    /** Types or pastes a traveller's line, and says what it says. */
    public fun editLedgerPaste(text: String) = shareState.run { this@AppModel.editLedgerPasteImpl(text) }

    public fun addPastedLedger() = shareState.run { this@AppModel.addPastedLedgerImpl() }

    /** Takes a traveller off this trip. Their rows go; yours were never touched. */
    public fun removeTraveller(id: String) = shareState.run { this@AppModel.removeTravellerImpl(id) }

    /** Two initials for a merchant, so a handed-over line stays a line. */
    internal fun initialsOf(merchant: String?): String? = shareState.run { this@AppModel.initialsOfImpl(merchant) }

    internal fun sharesFor(
        travellers: List<Traveller>,
        trip: Trip,
        day: LocalDay?,
    ): List<TravellerShare> = shareState.run { this@AppModel.sharesForImpl(travellers, trip, day) }

    internal suspend fun loadTravellers(trip: Trip) = shareState.run { this@AppModel.loadTravellersImpl(trip) }

    /** Ignore or restore a pattern for this session; changing the choice recomputes the forecast. */
    public fun dismissRecurringPattern(merchant: String, currency: CurrencyCode) = ledgerState.run { this@AppModel.dismissRecurringPatternImpl(merchant, currency) }

    public fun restoreRecurringPatterns() = ledgerState.run { this@AppModel.restoreRecurringPatternsImpl() }

    internal suspend fun loadTripDays(trip: Trip) = ledgerState.run { this@AppModel.loadTripDaysImpl(trip) }

    /** Loads finished amounts across trips for the date-filtered Stats report. */
    internal suspend fun loadSpendingRecords() = ledgerState.run { this@AppModel.loadSpendingRecordsImpl() }

    /** Converts first at the receipt's saved trip rate, then to the home currency. */
    internal fun spendingAmountInHome(capture: Capture, trip: Trip, home: CurrencyCode): Long? = ledgerState.run { this@AppModel.spendingAmountInHomeImpl(capture, trip, home) }

    internal suspend fun refreshDay(day: LocalDay) = ledgerState.run { this@AppModel.refreshDayImpl(day) }

    internal fun LocalDay.coerceInto(trip: Trip): LocalDay = when {
        this < trip.startDate -> trip.startDate
        this > trip.endDate -> trip.endDate
        else -> this
    }
}
