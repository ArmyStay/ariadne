package com.ariadne.store

import app.cash.sqldelight.db.SqlDriver
import com.ariadne.fx.CategoryTotals
import com.ariadne.fx.FxTable
import com.ariadne.model.Capture
import com.ariadne.model.CaptureIntegrity
import com.ariadne.model.CaptureState
import com.ariadne.model.Category
import com.ariadne.model.CategoryTotal
import com.ariadne.model.CurrencyCode
import com.ariadne.model.DayCard
import com.ariadne.model.DayReconciliation
import com.ariadne.model.LocalDay
import com.ariadne.model.Money
import com.ariadne.model.PaymentMethod
import com.ariadne.model.PhotoEvidence
import com.ariadne.model.Rate
import com.ariadne.model.RecordLine
import com.ariadne.model.Settings
import com.ariadne.model.Traveller
import com.ariadne.model.TravellerEntry
import com.ariadne.model.Trip
import com.ariadne.model.TripEvent
import com.ariadne.model.TripLifecycle
import com.ariadne.model.TripPhase
import com.ariadne.model.TripTransition
import com.ariadne.model.dayRange
import com.ariadne.queue.CaptureRepository
import com.ariadne.store.db.AriadneDb
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The one place SQL is touched.
 *
 * Drivers are provided per target (`AndroidSqliteDriver`, `NativeSqliteDriver`,
 * `JdbcSqliteDriver`, web-worker driver); everything above this class sees the
 * domain types only, which is why `:ui:*` never imports a driver.
 */
public class AriadneStore(
    driver: SqlDriver,
    private val io: CoroutineDispatcher = Dispatchers.Default,
) : Store {

    private val db = AriadneDb(driver)
    private val q = db.ariadneQueries
    private val revision = MutableStateFlow(0L)

    /**
     * One writer at a time, per store instance.
     *
     * Every method that reads a fact and then writes a decision based on it — checking
     * the trip is not closed before writing a capture, checking a capture is editable
     * before updating it, deciding a phase — was two statements with an await-free gap
     * between them, and two coroutines on `Dispatchers.IO` could both pass the check.
     * The store is a process-wide singleton in every target (`AppModel` holds one), so
     * this is not defence against multiple processes; it is defence against a single
     * process, which is where the capture queue, the extraction worker and the UI all
     * write from at once.
     *
     * Reads do not take the lock — SQLite gives them a consistent snapshot — and
     * `Dispatchers.IO` keeps blocking writes off the main thread while the lock is held.
     */
    private val writeLock = Mutex()

    private suspend fun <T> withWriteLock(block: suspend () -> T): T =
        writeLock.withLock { withContext(io) { block() } }

    private fun evaluated(tripId: String): List<Capture> {
        val trip = q.selectTripById(tripId).executeAsOneOrNull()?.let(::toTrip) ?: return emptyList()
        return com.ariadne.model.CaptureIntegrity.evaluate(trip, q.selectCapturesForTrip(tripId).executeAsList().map(::toCapture))
    }

    override suspend fun savePhotoEvidence(id: String, path: String, evidence: com.ariadne.model.PhotoEvidence): Unit = withWriteLock {
        if (!editable(id)) return@withWriteLock
        q.recordCaptureEvidence(path, if (evidence.present) 1L else 0L, evidence.hash, id)
        bump()
    }

    override suspend fun reviewIntegrity(id: String, reviewKey: String?): Unit = withWriteLock {
        if (!editable(id)) return@withWriteLock
        q.recordCaptureReview(reviewKey, id)
        bump()
    }

    override suspend fun setPayment(tripId: String, captureId: String?, method: com.ariadne.model.PaymentMethod): Unit = withWriteLock {
        if (q.selectTripById(tripId).executeAsOneOrNull()?.phase == TripPhase.CLOSED.name) return@withWriteLock
        q.transaction {
            q.recordTripPayment(method.name, tripId)
            if (captureId != null) q.recordCapturePayment(method.name, captureId, tripId)
        }
        bump()
    }

    // -- trips -------------------------------------------------------------

    public suspend override fun trips(): List<Trip> = withContext(io) {
        q.selectTrips().executeAsList().map(::toTrip)
    }

    public suspend override fun trip(id: String): Trip? = withContext(io) {
        q.selectTripById(id).executeAsOneOrNull()?.let(::toTrip)
    }

    public suspend override fun activeTrip(): Trip? = withContext(io) {
        q.selectTrips().executeAsList().map(::toTrip).firstOrNull { !it.isClosed }
    }

    /**
     * Creates a trip and its empty day cards in one transaction. A trip with a
     * missing day would be a hole in the record before the first capture.
     */
    public suspend override fun createTrip(trip: Trip): Unit = withWriteLock {
        q.transaction {
            q.insertTrip(
                id = trip.id,
                name = trip.name,
                startDate = trip.startDate.iso,
                endDate = trip.endDate.iso,
                baseCurrency = trip.baseCurrency.code,
                homeCurrency = trip.homeCurrency.code,
                place = trip.place,
                budgetMinor = trip.budgetMinor,
                closedAt = trip.closedAt,
                receiptRequiredCategories = trip.receiptRequiredCategories.joinToString(",") { it.name },
                lastPaymentMethod = trip.lastPaymentMethod?.name,
                duplicateWindowMillis = trip.duplicateWindowMillis,
            )
            q.recordTripPhase(trip.phase.name, trip.closedAt, trip.id)
            dayRange(trip.startDate, trip.endDate).forEach { day ->
                q.upsertDayCard(id = "${trip.id}:$day", tripId = trip.id, localDate = day.iso)
            }
        }
        bump()
    }

    public suspend override fun updateTrip(trip: Trip): Unit = withWriteLock {
        if (q.selectTripById(trip.id).executeAsOneOrNull()?.phase == TripPhase.CLOSED.name) return@withWriteLock
        q.updateTrip(
            name = trip.name,
            place = trip.place,
            startDate = trip.startDate.iso,
            endDate = trip.endDate.iso,
            baseCurrency = trip.baseCurrency.code,
            homeCurrency = trip.homeCurrency.code,
            budgetMinor = trip.budgetMinor,
            receiptRequiredCategories = trip.receiptRequiredCategories.joinToString(",") { it.name },
            duplicateWindowMillis = trip.duplicateWindowMillis,
            id = trip.id,
        )
        bump()
    }

    private fun editable(id: String): Boolean = q.selectCaptureById(id).executeAsOneOrNull()?.let {
        q.selectTripById(it.tripId).executeAsOneOrNull()?.phase != TripPhase.CLOSED.name
    } == true

    override suspend fun recordLines(tripId: String): List<RecordLine> = withContext(io) {
        q.selectRecordLines(tripId).executeAsList().map { RecordLine(it.id, it.tripId, it.at, it.kind, it.reason, it.captureId) }
    }

    /**
     * A trip's phase transition, decided and written under one lock.
     *
     * The transaction below was never the gap. It is a real `BEGIN … COMMIT`, and the
     * phase write, the per-capture settlements and the audit line are atomic with respect
     * to a crash. What it did not give was *mutual exclusion between coroutines*: the
     * decision reads the trip's phase and all of its captures, and two callers — a person
     * tapping Finish twice, or the reminder firing while the sheet is open — could both
     * read the pre-write state, both be told CLOSED is a legal next phase, and both write,
     * the second overwriting the first's settlement rows and appending a second audit
     * line that describes a transition that had already happened.
     *
     * SQLite would have serialised the two writers at COMMIT; it cannot unserialise the
     * decision that came before them. The lock is what makes the read part of the write.
     * The cost is nil — a person closes a trip once — and the reward is that the audit
     * line means what it says.
     */
    override suspend fun transitionTrip(id: String, event: TripEvent, at: Long, reason: String): TripTransition = withWriteLock {
        // `transactionWithResult` rather than `transaction`: the body has to return the
        // decision, and two of its exits are refusals that must leave nothing behind.
        q.transactionWithResult {
            val raw = q.selectTripById(id).executeAsOneOrNull()
                ?: return@transactionWithResult TripTransition.Refused("Trip not found.")
            val trip = toTrip(raw)
            val rows = evaluated(id)
            val result = TripLifecycle.next(trip.phase, event, LocalDay.parseOrNull(raw.startDate), rows.count(DayReconciliation::pending), reason)
            if (result !is TripTransition.Accepted) return@transactionWithResult result
            if (result.phase == TripPhase.CLOSED) {
                val fx = FxTable(q.selectAllRates().executeAsList().map { Rate(CurrencyCode.of(it.base), CurrencyCode.of(it.quote),
                    LocalDay.parseOrNull(it.rateDate) ?: trip.startDate, it.rateScaled) })
                rows.forEach { row ->
                    val rate = row.rateScaled ?: row.currency?.let { fx.rateOrNull(it, trip.baseCurrency, row.localDate) }
                    q.recordSettlement(if (DayReconciliation.pending(row)) 1L else 0L, 1L, rate,
                        (row.rateDate ?: row.localDate.takeIf { rate != null })?.iso, row.id)
                }
            }
            q.recordTripPhase(result.phase.name, if (result.phase == TripPhase.CLOSED) at else null, id)
            if (event == TripEvent.REOPEN) rows.filter { it.state == CaptureState.EXTRACTING }.forEach {
                q.updateCaptureState(CaptureState.QUEUED.name, it.id)
                q.updateCaptureRetry(0, null, it.id)
            }
            val sequence = q.nextRecordLineId(id).executeAsOne()
            q.insertRecordLine("$id:$sequence", id, at, event.name,
                if (event == TripEvent.FINISH_UNSETTLED) "${rows.count(DayReconciliation::pending)} frames explicitly left unsettled" else reason.trim(), null)
            bump()
            result
        }
    }

    override suspend fun setReimbursable(id: String, value: Boolean?): Unit = withWriteLock {
        if (!editable(id)) return@withWriteLock
        q.recordReimbursable(value?.let { if (it) 1L else 0L }, id); bump()
    }
    override suspend fun recordOcrQuality(id: String, confidence: Double?, batchEligible: Boolean): Unit = withWriteLock {
        if (!editable(id)) return@withWriteLock
        q.recordOcrQuality(confidence, if (batchEligible) 1L else 0L, id); bump()
    }
    override suspend fun recordUnsettled(id: String, unsettled: Boolean): Unit = withWriteLock {
        if (!editable(id)) return@withWriteLock
        q.recordUnsettled(if (unsettled) 1L else 0L, id); bump()
    }
    override suspend fun deleteRecorded(id: String, at: Long): Unit = withWriteLock {
        q.transaction {
            if (editable(id)) {
                val row = q.selectCaptureById(id).executeAsOne()
                val sequence = q.nextRecordLineId(row.tripId).executeAsOne()
                q.insertRecordLine("${row.tripId}:$sequence", row.tripId, at, "DELETED", row.merchant ?: id, id)
                q.deleteCapture(id)
            }
        }
        bump()
    }

    public suspend override fun deleteTrip(id: String): Unit = withWriteLock {
        q.transaction {
            q.deleteRecordLines(id)
            q.deleteTravellerEntriesForTrip(id)
            q.deleteTravellersForTrip(id)
            q.deleteCapturesForTrip(id)
            q.deleteDayCardsForTrip(id)
            q.deleteTrip(id)
        }
        bump()
    }

    // -- capture: CaptureRepository ---------------------------------------

    override suspend fun insert(capture: Capture): Unit = withWriteLock {
        q.transaction {
            check(q.selectTripById(capture.tripId).executeAsOneOrNull()?.phase == TripPhase.ACTIVE.name) { "The trip is closing or closed; no new frames can be filed." }
            q.insertCapture(
                id = capture.id,
                tripId = capture.tripId,
                localDate = capture.localDate.iso,
                photoPath = capture.photoPath,
                createdAt = capture.createdAt,
                state = capture.state.name,
                amountMinor = capture.amountMinor,
                currency = capture.currency?.code,
                merchant = capture.merchant,
                extractionConfidence = capture.extractionConfidence,
                confirmedAt = capture.confirmedAt,
                markedNoAmount = if (capture.markedNoAmount) 1L else 0L,
                category = capture.category?.name,
                note = capture.note,
                failedAttempts = capture.failedAttempts.toLong(),
                retryNotBefore = capture.retryNotBefore,
                photoPresent = if (capture.photoPresent) 1L else 0L,
                photoHash = capture.photoHash,
                reimbursable = capture.reimbursable?.let { if (it) 1L else 0L },
                batchEligible = if (capture.batchEligible) 1L else 0L,
                integrityReview = capture.integrityReview,
                paymentMethod = capture.paymentMethod?.name,
                rateScaled = capture.rateScaled,
                rateDate = capture.rateDate?.iso,
                unsettled = if (capture.unsettled) 1L else 0L,
                rateFrozen = if (capture.rateFrozen) 1L else 0L,
            )
        }
        bump()
    }

    override suspend fun updateState(id: String, state: CaptureState): Unit = withWriteLock {
        if (!editable(id)) return@withWriteLock
        q.updateCaptureState(state.name, id)
        bump()
    }

    override suspend fun updateDetails(
        id: String,
        amountMinor: Long?,
        currencyCode: String?,
        merchant: String?,
        markedNoAmount: Boolean,
        confirmedAt: Long?,
    ): Unit = withWriteLock {
        if (!editable(id)) return@withWriteLock
        q.updateCaptureDetails(
            amountMinor = amountMinor,
            currency = currencyCode,
            merchant = merchant,
            markedNoAmount = if (markedNoAmount) 1L else 0L,
            confirmedAt = confirmedAt,
            id = id,
        )
        bump()
    }

    override suspend fun recordRate(id: String, rateScaled: Long?, rateDate: String?): Unit = withWriteLock {
        if (!editable(id)) return@withWriteLock
        q.recordCaptureRate(rateScaled, rateDate, id)
        bump()
    }

    override suspend fun findById(id: String): Capture? = withContext(io) {
        q.selectCaptureById(id).executeAsOneOrNull()?.let { row -> evaluated(row.tripId).firstOrNull { it.id == id } }
    }

    /**
     * Every capture still asking for something, across the trips that can still take one.
     *
     * As written this was O(trips x captures): one `evaluated()` per trip — each of which
     * read the whole trip twice — and then, for every surviving capture, a `selectTripById`
     * *inside the filter predicate*. Three trips of a hundred captures came to 310
     * statements (measured with a SQLite trace callback; see docs/STORE-PERFORMANCE.md).
     *
     * The fix is not a cleverer query, it is not doing the same lookup twice: the closed
     * trips are excluded before any capture is read, each trip is evaluated once, and the
     * closed/not-closed question is answered from a set built once instead of asked per
     * row. Same result, same order, a twenty-fourth of the round trips.
     */
    override suspend fun openCaptures(): List<Capture> = withContext(io) {
        val open = q.selectTrips().executeAsList()
            .filter { it.phase != TripPhase.CLOSED.name }
            .map(::toTrip)
        val openIds = open.mapTo(HashSet()) { it.id }
        open.flatMap { evaluated(it.id) }
            .filter { it.state.isOpen && it.tripId in openIds }
            .sortedWith(compareBy<Capture> { it.createdAt }.thenBy { it.id })
    }

    /**
     * One day of one trip.
     *
     * This read the entire trip and filtered it in Kotlin, and because `evaluated()` was
     * appended to the expression the read happened **twice** — so a page showing one day
     * paid for the whole trip's captures twice over (10.5 ms against a 1,500-capture trip
     * versus 0.37 ms for the indexed day read). It now asks the database for the day it
     * wants and still runs the trip through the integrity evaluator, because a day's
     * figures must be the same numbers the record prints.
     */
    override suspend fun capturesForDay(tripId: String, day: LocalDay): List<Capture> = withContext(io) {
        val trip = q.selectTripById(tripId).executeAsOneOrNull()?.let(::toTrip) ?: return@withContext emptyList()
        com.ariadne.model.CaptureIntegrity.evaluate(trip, q.selectCapturesForDay(tripId, day.iso).executeAsList().map(::toCapture))
    }

    override suspend fun delete(id: String): Unit = withWriteLock {
        if (!editable(id)) return@withWriteLock
        q.deleteCapture(id)
        bump()
    }

    override suspend fun nextReadyForExtraction(now: Long): Capture? = withContext(io) {
        q.selectNextExtraction(now).executeAsOneOrNull()?.let(::toCapture)
    }

    override suspend fun nextRetryAt(): Long? = withContext(io) {
        q.selectNextRetryAt().executeAsOneOrNull()?.retryNotBefore
    }

    override suspend fun updateStateAndRetry(id: String, state: CaptureState, attempts: Int, due: Long?): Unit = withWriteLock {
        if (!editable(id)) return@withWriteLock
        q.transaction {
            q.updateCaptureRetry(attempts.toLong(), due, id)
            q.updateCaptureState(state.name, id)
        }
        bump()
    }

    // -- capture: extras used by the extraction worker ---------------------

    public suspend override fun capturesReadyForExtraction(nowMillis: Long): List<Capture> = withContext(io) {
        q.selectOpenCapturesReady(nowMillis).executeAsList().map(::toCapture)
    }

    public suspend override fun recordRetry(id: String, failedAttempts: Int, notBefore: Long?): Unit = withWriteLock {
        if (!editable(id)) return@withWriteLock
        q.updateCaptureRetry(failedAttempts.toLong(), notBefore, id)
        bump()
    }

    public suspend override fun staleExtractions(): List<Capture> = withContext(io) {
        q.selectExtracting().executeAsList().map(::toCapture)
    }

    public suspend override fun confirmedForTrip(tripId: String): List<Capture> = withContext(io) {
        evaluated(tripId).filter { it.state.isFinished }
    }

    // -- days --------------------------------------------------------------

    public suspend override fun dayCards(tripId: String): List<DayCard> = withContext(io) {
        q.selectDayCards(tripId).executeAsList().map { row ->
            DayCard(
                id = row.id,
                tripId = row.tripId,
                localDate = LocalDay.parseOrNull(row.localDate) ?: LocalDay.of(1970, 1, 1),
                closedAt = row.closedAt,
            )
        }
    }

    public suspend override fun closeDay(tripId: String, day: LocalDay, at: Long): Unit = withWriteLock {
        if (q.selectTripById(tripId).executeAsOneOrNull()?.phase == TripPhase.CLOSED.name) return@withWriteLock
        q.transaction {
            q.closeDay(at, tripId, day.iso)
        }
        bump()
    }

    public suspend override fun reopenDay(tripId: String, day: LocalDay): Unit = withWriteLock {
        if (q.selectTripById(tripId).executeAsOneOrNull()?.phase == TripPhase.CLOSED.name) return@withWriteLock
        q.reopenDay(tripId, day.iso)
        bump()
    }

    // -- rates -------------------------------------------------------------

    public suspend override fun allRates(): List<Rate> = withContext(io) {
        q.selectAllRates().executeAsList().map { row ->
            Rate(
                base = CurrencyCode.of(row.base),
                quote = CurrencyCode.of(row.quote),
                date = LocalDay.parseOrNull(row.rateDate) ?: LocalDay.of(1970, 1, 1),
                rateScaled = row.rateScaled,
            )
        }
    }

    public suspend override fun deleteRate(base: CurrencyCode, quote: CurrencyCode): Unit = withWriteLock {
        q.deleteRate(base.code, quote.code)
    }

    public suspend override fun upsertRate(rate: Rate): Unit = withWriteLock {
        q.upsertRate(rate.base.code, rate.quote.code, rate.date.iso, rate.rateScaled)
        bump()
    }

    // -- travellers --------------------------------------------------------
    //
    // Read and written with explicit mappers rather than the generated row types,
    // for the same reason `capture` is: the generated class for table
    // `travellerEntry` would be a second `TravellerEntry` in this file, and the
    // domain type is the one that should win.

    public suspend override fun travellers(tripId: String): List<Traveller> = withContext(io) {
        val entriesByTraveller = q.selectTravellerEntriesForTrip(tripId)
            .executeAsList()
            .groupBy { it.travellerId }
        q.selectTravellers(tripId).executeAsList().map { row ->
            Traveller(
                id = row.id,
                tripId = row.tripId,
                name = row.name,
                addedAt = row.addedAt,
                codeFingerprint = row.codeFingerprint,
                entries = entriesByTraveller[row.id].orEmpty().map(::toTravellerEntry),
            )
        }
    }

    public suspend override fun travellerByCode(tripId: String, fingerprint: String): Traveller? =
        withContext(io) {
            q.selectTravellerByFingerprint(tripId, fingerprint).executeAsOneOrNull()?.let { row ->
                Traveller(
                    id = row.id,
                    tripId = row.tripId,
                    name = row.name,
                    addedAt = row.addedAt,
                    codeFingerprint = row.codeFingerprint,
                    entries = q.selectTravellerEntries(row.id).executeAsList().map(::toTravellerEntry),
                )
            }
        }

    public suspend override fun addTraveller(traveller: Traveller): Unit = withWriteLock {
        q.transaction {
            check(q.selectTripById(traveller.tripId).executeAsOneOrNull()?.phase != TripPhase.CLOSED.name) { "Reopen the trip before adding a traveller." }
            q.insertTraveller(
                id = traveller.id,
                tripId = traveller.tripId,
                name = traveller.name,
                addedAt = traveller.addedAt,
                codeFingerprint = traveller.codeFingerprint,
            )
            traveller.entries.forEachIndexed { index, entry ->
                q.insertTravellerEntry(
                    id = "${traveller.id}:$index",
                    travellerId = traveller.id,
                    localDate = entry.day.iso,
                    amountMinor = entry.amountMinor,
                    currency = entry.currency.code,
                    category = entry.category?.name,
                    merchantInitials = entry.merchantInitials,
                    digest = entry.digest.toLong(),
                )
            }
        }
        bump()
    }

    public suspend override fun removeTraveller(id: String): Unit = withWriteLock {
        val owner = q.selectTravellerById(id).executeAsOneOrNull() ?: return@withWriteLock
        if (q.selectTripById(owner.tripId).executeAsOneOrNull()?.phase == TripPhase.CLOSED.name) return@withWriteLock
        q.transaction {
            q.deleteTravellerEntries(id)
            q.deleteTraveller(id)
        }
        bump()
    }

    private fun toTravellerEntry(row: com.ariadne.store.db.TravellerEntry): TravellerEntry =
        TravellerEntry(
            day = LocalDay.parseOrNull(row.localDate) ?: LocalDay.of(1970, 1, 1),
            amountMinor = row.amountMinor,
            currency = CurrencyCode.of(row.currency),
            category = Category.ofOrNull(row.category),
            merchantInitials = row.merchantInitials,
            digest = row.digest.toInt(),
        )

    // -- settings ----------------------------------------------------------

    public suspend override fun settings(): Settings = withContext(io) {
        q.selectSettings().executeAsOneOrNull()?.let { row ->
            Settings(
                baseCurrency = CurrencyCode.of(row.baseCurrency),
                homeCurrency = CurrencyCode.of(row.homeCurrency),
                theme = runCatching { Settings.Theme.valueOf(row.theme) }.getOrDefault(Settings.Theme.LIGHT),
                ocrProvider = runCatching { Settings.OcrProvider.valueOf(row.ocrProvider) }
                    .getOrDefault(Settings.OcrProvider.ON_DEVICE),
                displayName = row.displayName,
                reminder = com.ariadne.model.Reminder(
                    enabled = row.reminderEnabled != 0L,
                    hour = row.reminderHour.toInt(),
                    minute = row.reminderMinute.toInt(),
                ).normalised(),
                reminderAsked = row.reminderAsked != 0L,
                appLanguage = row.appLanguage,
                preferencesConfirmed = row.preferencesConfirmed != 0L,
                introCompleted = row.introCompleted != 0L,
            )
        } ?: Settings()
    }

    public suspend override fun saveSettings(settings: Settings): Unit = withWriteLock {
        q.upsertSettings(
            baseCurrency = settings.baseCurrency.code,
            homeCurrency = settings.homeCurrency.code,
            theme = settings.theme.name,
            ocrProvider = settings.ocrProvider.name,
            displayName = settings.displayName,
            reminderEnabled = if (settings.reminder.enabled) 1L else 0L,
            reminderHour = settings.reminder.hour.toLong(),
            reminderMinute = settings.reminder.minute.toLong(),
            reminderAsked = if (settings.reminderAsked) 1L else 0L,
            appLanguage = settings.appLanguage,
            preferencesConfirmed = if (settings.preferencesConfirmed) 1L else 0L,
            introCompleted = if (settings.introCompleted) 1L else 0L,
        )
        bump()
    }

    public suspend override fun replaceWithSnapshot(snapshot: StoreSnapshot): Unit = withWriteLock {
        q.transaction {
            q.selectTrips().executeAsList().forEach { existing ->
                q.deleteRecordLines(existing.id)
                q.deleteTravellerEntriesForTrip(existing.id)
                q.deleteTravellersForTrip(existing.id)
                q.deleteCapturesForTrip(existing.id)
                q.deleteDayCardsForTrip(existing.id)
                q.deleteTrip(existing.id)
            }
            q.selectAllRates().executeAsList()
                .map { it.base to it.quote }
                .distinct()
                .forEach { (base, quote) -> q.deleteRate(base, quote) }
            q.upsertSettings(
                baseCurrency = snapshot.settings.baseCurrency.code,
                homeCurrency = snapshot.settings.homeCurrency.code,
                theme = snapshot.settings.theme.name,
                ocrProvider = snapshot.settings.ocrProvider.name,
                displayName = snapshot.settings.displayName,
                reminderEnabled = if (snapshot.settings.reminder.enabled) 1L else 0L,
                reminderHour = snapshot.settings.reminder.hour.toLong(),
                reminderMinute = snapshot.settings.reminder.minute.toLong(),
                reminderAsked = if (snapshot.settings.reminderAsked) 1L else 0L,
                appLanguage = snapshot.settings.appLanguage,
                preferencesConfirmed = if (snapshot.settings.preferencesConfirmed) 1L else 0L,
                introCompleted = if (snapshot.settings.introCompleted) 1L else 0L,
            )
            snapshot.rates.forEach { rate ->
                q.upsertRate(rate.base.code, rate.quote.code, rate.date.iso, rate.rateScaled)
            }
            snapshot.trips.forEach { trip ->
                q.insertTrip(
                    id = trip.id,
                    name = trip.name,
                    startDate = trip.startDate.iso,
                    endDate = trip.endDate.iso,
                    baseCurrency = trip.baseCurrency.code,
                    homeCurrency = trip.homeCurrency.code,
                    place = trip.place,
                    budgetMinor = trip.budgetMinor,
                    closedAt = null,
                    receiptRequiredCategories = trip.receiptRequiredCategories.joinToString(",") { it.name },
                    lastPaymentMethod = trip.lastPaymentMethod?.name,
                    duplicateWindowMillis = trip.duplicateWindowMillis,
                )
                // Keep ACTIVE while populating captures, day closures and travellers so
                // closed-trip SQL guards never reject restored records.
                q.recordTripPhase(TripPhase.ACTIVE.name, null, trip.id)
                dayRange(trip.startDate, trip.endDate).forEach { day ->
                    q.upsertDayCard(id = "${trip.id}:$day", tripId = trip.id, localDate = day.iso)
                }
                snapshot.days.filter { it.tripId == trip.id }.forEach { day ->
                    q.upsertDayCard(id = "${trip.id}:${day.localDate}", tripId = trip.id, localDate = day.localDate.iso)
                    if (day.closedAt != null) {
                        q.closeDay(day.closedAt, trip.id, day.localDate.iso)
                    }
                }
                snapshot.captures.filter { it.tripId == trip.id }.sortedBy { it.createdAt }.forEach { capture ->
                    q.insertCapture(
                        id = capture.id,
                        tripId = capture.tripId,
                        localDate = capture.localDate.iso,
                        photoPath = capture.photoPath,
                        createdAt = capture.createdAt,
                        state = capture.state.name,
                        amountMinor = capture.amountMinor,
                        currency = capture.currency?.code,
                        merchant = capture.merchant,
                        extractionConfidence = capture.extractionConfidence,
                        confirmedAt = capture.confirmedAt,
                        markedNoAmount = if (capture.markedNoAmount) 1L else 0L,
                        category = capture.category?.name,
                        note = capture.note,
                        failedAttempts = capture.failedAttempts.toLong(),
                        retryNotBefore = capture.retryNotBefore,
                        photoPresent = if (capture.photoPresent) 1L else 0L,
                        photoHash = capture.photoHash,
                        reimbursable = capture.reimbursable?.let { if (it) 1L else 0L },
                        batchEligible = if (capture.batchEligible) 1L else 0L,
                        integrityReview = capture.integrityReview,
                        paymentMethod = capture.paymentMethod?.name,
                        rateScaled = capture.rateScaled,
                        rateDate = capture.rateDate?.iso,
                        unsettled = if (capture.unsettled) 1L else 0L,
                        rateFrozen = if (capture.rateFrozen) 1L else 0L,
                    )
                }
                snapshot.travellers.filter { it.tripId == trip.id }.forEach { traveller ->
                    q.insertTraveller(
                        id = traveller.id,
                        tripId = traveller.tripId,
                        name = traveller.name,
                        addedAt = traveller.addedAt,
                        codeFingerprint = traveller.codeFingerprint,
                    )
                    traveller.entries.forEachIndexed { index, entry ->
                        q.insertTravellerEntry(
                            id = "${traveller.id}:$index",
                            travellerId = traveller.id,
                            localDate = entry.day.iso,
                            amountMinor = entry.amountMinor,
                            currency = entry.currency.code,
                            category = entry.category?.name,
                            merchantInitials = entry.merchantInitials,
                            digest = entry.digest.toLong(),
                        )
                    }
                }
                snapshot.recordLines.filter { it.tripId == trip.id }.forEach { line ->
                    q.insertRecordLine(line.id, line.tripId, line.at, line.kind, line.reason, line.captureId)
                }
                q.recordTripPhase(trip.phase.name, trip.closedAt, trip.id)
            }
        }
        bump()
    }

    /** Bumped after every write so screens can re-read without polling. */
    public override val changes: Flow<Long> = revision

    public fun changeFlow(): Flow<Long> = revision.map { it }.flowOn(io)

    private fun bump() {
        revision.value = revision.value + 1
    }

    // -- mapping -----------------------------------------------------------

    override suspend fun capturesForTrip(tripId: String): List<Capture> = withContext(io) {
        evaluated(tripId)
    }

    private fun toTrip(row: com.ariadne.store.db.Trip) = Trip(
        id = row.id,
        name = row.name,
        startDate = LocalDay.parseOrNull(row.startDate) ?: LocalDay.of(1970, 1, 1),
        endDate = LocalDay.parseOrNull(row.endDate) ?: LocalDay.of(1970, 1, 1),
        baseCurrency = CurrencyCode.of(row.baseCurrency),
        homeCurrency = CurrencyCode.of(row.homeCurrency),
        closedAt = row.closedAt,
        place = row.place,
        budgetMinor = row.budgetMinor,
        receiptRequiredCategories = row.receiptRequiredCategories.split(',').mapNotNull(Category::ofOrNull).toSet(),
        lastPaymentMethod = com.ariadne.model.PaymentMethod.entries.firstOrNull { it.name == row.lastPaymentMethod },
        duplicateWindowMillis = row.duplicateWindowMillis,
        phase = TripPhase.entries.firstOrNull { it.name == row.phase } ?: if (row.closedAt == null) TripPhase.ACTIVE else TripPhase.CLOSED,
    )

    private fun toCapture(row: com.ariadne.store.db.Capture) = Capture(
        id = row.id,
        tripId = row.tripId,
        localDate = LocalDay.parseOrNull(row.localDate) ?: LocalDay.of(1970, 1, 1),
        photoPath = row.photoPath,
        createdAt = row.createdAt,
        state = CaptureState.entries.firstOrNull { it.name == row.state } ?: CaptureState.QUEUED,
        amountMinor = row.amountMinor,
        currency = CurrencyCode.parseOrNull(row.currency),
        merchant = row.merchant,
        extractionConfidence = row.extractionConfidence,
        confirmedAt = row.confirmedAt,
        markedNoAmount = row.markedNoAmount != 0L,
        category = Category.ofOrNull(row.category),
        note = row.note,
        rateScaled = row.rateScaled,
        rateDate = LocalDay.parseOrNull(row.rateDate),
        failedAttempts = row.failedAttempts.toInt(),
        retryNotBefore = row.retryNotBefore,
        reimbursable = row.reimbursable?.let { it != 0L },
        unsettled = row.unsettled != 0L,
        batchEligible = row.batchEligible != 0L,
        rateFrozen = row.rateFrozen != 0L,
        photoHash = row.photoHash,
        photoPresent = row.photoPresent != 0L,
        integrityReview = row.integrityReview,
        paymentMethod = com.ariadne.model.PaymentMethod.entries.firstOrNull { it.name == row.paymentMethod },
    )

    override suspend fun updateDetail(
        id: String,
        amountMinor: Long?,
        currencyCode: String?,
        merchant: String?,
        category: String?,
        note: String?,
    ): Unit = withWriteLock {
        if (!editable(id)) return@withWriteLock
        q.updateCaptureDetail(
            amountMinor = amountMinor,
            currency = currencyCode,
            merchant = merchant,
            category = category,
            note = note,
            id = id,
        )
        revision.value++
    }

    /**
     * Category totals, aggregated by the same rules the ledger uses.
     *
     * This used to be a `GROUP BY category, currency` in SQL, which was wrong twice:
     * the same category came back once per currency (two "Uncategorised" rows for
     * one trip), and each row was converted at the *trip's start date* while the day
     * pages converted at the capture's own day. Stats and Home therefore disagreed
     * about the same money.
     *
     * The aggregation now lives in `:core:fx` as [CategoryTotals], over the same
     * captures the trip total is computed from, so there is one answer and not two.
     * The store's job is to hand over the finished rows, which is what it does here.
     */
    override suspend fun categoryTotals(tripId: String): List<CategoryTotal> = withContext(io) {
        // `trip(id)` and `evaluated(id)` each read the trip row; on the Stats path that was
        // two reads of the same row per call. One read, then the evaluator is handed the
        // trip it needs.
        val trip = q.selectTripById(tripId).executeAsOneOrNull()?.let(::toTrip) ?: return@withContext emptyList()
        val finished = com.ariadne.model.CaptureIntegrity
            .evaluate(trip, q.selectCapturesForTrip(tripId).executeAsList().map(::toCapture))
            .filter { it.state.isFinished }
        CategoryTotals.of(finished, FxTable(allRates()), trip.baseCurrency)
    }

}
