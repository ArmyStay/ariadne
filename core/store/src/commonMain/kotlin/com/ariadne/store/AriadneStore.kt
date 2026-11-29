package com.ariadne.store

import app.cash.sqldelight.db.SqlDriver
import com.ariadne.fx.CategoryTotals
import com.ariadne.fx.FxTable
import com.ariadne.model.Capture
import com.ariadne.model.Category
import com.ariadne.model.CategoryTotal
import com.ariadne.model.CaptureState
import com.ariadne.model.CurrencyCode
import com.ariadne.model.DayCard
import com.ariadne.model.LocalDay
import com.ariadne.model.Money
import com.ariadne.model.Rate
import com.ariadne.model.Settings
import com.ariadne.model.Traveller
import com.ariadne.model.TravellerEntry
import com.ariadne.model.Trip
import com.ariadne.model.dayRange
import com.ariadne.queue.CaptureRepository
import com.ariadne.store.db.AriadneDb
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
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

    private fun evaluated(tripId: String): List<Capture> {
        val trip = q.selectTripById(tripId).executeAsOneOrNull()?.let(::toTrip) ?: return emptyList()
        return com.ariadne.model.CaptureIntegrity.evaluate(trip, q.selectCapturesForTrip(tripId).executeAsList().map(::toCapture))
    }

    override suspend fun savePhotoEvidence(id: String, path: String, evidence: com.ariadne.model.PhotoEvidence): Unit = withContext(io) {
        q.recordCaptureEvidence(path, if (evidence.present) 1L else 0L, evidence.hash, id)
        bump()
    }

    override suspend fun reviewIntegrity(id: String, reviewKey: String?): Unit = withContext(io) {
        q.recordCaptureReview(reviewKey, id)
        bump()
    }

    override suspend fun setPayment(tripId: String, captureId: String?, method: com.ariadne.model.PaymentMethod): Unit = withContext(io) {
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
    public suspend override fun createTrip(trip: Trip): Unit = withContext(io) {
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
            dayRange(trip.startDate, trip.endDate).forEach { day ->
                q.upsertDayCard(id = "${trip.id}:$day", tripId = trip.id, localDate = day.iso)
            }
        }
        bump()
    }

    public suspend override fun updateTrip(trip: Trip): Unit = withContext(io) {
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

    public suspend override fun closeTrip(id: String, at: Long): Unit = withContext(io) {
        q.closeTrip(at, id)
        bump()
    }

    public suspend override fun deleteTrip(id: String): Unit = withContext(io) {
        q.transaction {
            q.deleteTravellerEntriesForTrip(id)
            q.deleteTravellersForTrip(id)
            q.deleteCapturesForTrip(id)
            q.deleteDayCardsForTrip(id)
            q.deleteTrip(id)
        }
        bump()
    }

    // -- capture: CaptureRepository ---------------------------------------

    override suspend fun insert(capture: Capture): Unit = withContext(io) {
        q.transaction {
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
            )
            q.recordCaptureEvidence(capture.photoPath, if (capture.photoPresent) 1L else 0L, capture.photoHash, capture.id)
            q.recordCaptureReview(capture.integrityReview, capture.id)
            q.recordCapturePayment(capture.paymentMethod?.name, capture.id, capture.tripId)
            q.recordCaptureRate(capture.rateScaled, capture.rateDate?.iso, capture.id)
            q.updateCaptureRetry(capture.failedAttempts.toLong(), capture.retryNotBefore, capture.id)
        }
        bump()
    }

    override suspend fun updateState(id: String, state: CaptureState): Unit = withContext(io) {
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
    ): Unit = withContext(io) {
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

    override suspend fun recordRate(id: String, rateScaled: Long?, rateDate: String?): Unit = withContext(io) {
        q.recordCaptureRate(rateScaled, rateDate, id)
        bump()
    }

    override suspend fun findById(id: String): Capture? = withContext(io) {
        q.selectCaptureById(id).executeAsOneOrNull()?.let { row -> evaluated(row.tripId).firstOrNull { it.id == id } }
    }

    override suspend fun openCaptures(): List<Capture> = withContext(io) {
        q.selectTrips().executeAsList().flatMap { evaluated(it.id) }.filter { it.state.isOpen }
    }

    override suspend fun capturesForDay(tripId: String, day: LocalDay): List<Capture> = withContext(io) {
        evaluated(tripId).filter { it.localDate == day }
    }

    override suspend fun delete(id: String): Unit = withContext(io) {
        q.deleteCapture(id)
        bump()
    }

    override suspend fun nextReadyForExtraction(now: Long): Capture? = withContext(io) {
        q.selectNextExtraction(now).executeAsOneOrNull()?.let(::toCapture)
    }

    override suspend fun nextRetryAt(): Long? = withContext(io) {
        q.selectNextRetryAt().executeAsOneOrNull()?.retryNotBefore
    }

    override suspend fun updateStateAndRetry(id: String, state: CaptureState, attempts: Int, due: Long?): Unit = withContext(io) {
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

    public suspend override fun recordRetry(id: String, failedAttempts: Int, notBefore: Long?): Unit = withContext(io) {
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

    public suspend override fun closeDay(tripId: String, day: LocalDay, at: Long): Unit = withContext(io) {
        q.transaction {
            q.closeDay(at, tripId, day.iso)
        }
        bump()
    }

    public suspend override fun reopenDay(tripId: String, day: LocalDay): Unit = withContext(io) {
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

    public suspend override fun deleteRate(base: CurrencyCode, quote: CurrencyCode): Unit = withContext(io) {
        q.deleteRate(base.code, quote.code)
    }

    public suspend override fun upsertRate(rate: Rate): Unit = withContext(io) {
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

    public suspend override fun addTraveller(traveller: Traveller): Unit = withContext(io) {
        q.transaction {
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

    public suspend override fun removeTraveller(id: String): Unit = withContext(io) {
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

    public suspend override fun saveSettings(settings: Settings): Unit = withContext(io) {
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
    ): Unit = withContext(io) {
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
        val trip = trip(tripId) ?: return@withContext emptyList()
        val finished = evaluated(tripId).filter { it.state.isFinished }
        CategoryTotals.of(finished, FxTable(allRates()), trip.baseCurrency)
    }

}
