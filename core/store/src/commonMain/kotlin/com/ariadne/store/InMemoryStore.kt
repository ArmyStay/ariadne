package com.ariadne.store

import com.ariadne.model.Capture
import com.ariadne.model.CaptureIntegrity
import com.ariadne.queue.CaptureRepository
import com.ariadne.model.CaptureState
import com.ariadne.model.Category
import com.ariadne.model.CategoryTotal
import com.ariadne.model.CurrencyCode
import com.ariadne.model.DayCard
import com.ariadne.model.DayReconciliation
import com.ariadne.model.LocalDay
import com.ariadne.model.PaymentMethod
import com.ariadne.model.PhotoEvidence
import com.ariadne.model.Rate
import com.ariadne.model.RecordLine
import com.ariadne.model.Settings
import com.ariadne.model.Traveller
import com.ariadne.model.Trip
import com.ariadne.model.TripEvent
import com.ariadne.model.TripLifecycle
import com.ariadne.model.TripPhase
import com.ariadne.model.TripTransition
import com.ariadne.model.dayRange
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * In-memory stand-in for [AriadneStore], implementing exactly the same surface.
 *
 * Two reasons it exists and both are honest: it is the reference implementation
 * the SQLDelight queries are checked against, and it makes the whole UI layer
 * compilable and testable without code generation on any target — including the
 * JVM harness in `tools/verify-ui.sh`.
 */
public class InMemoryStore : Store {

    private val records = mutableListOf<RecordLine>()
    private val trips = LinkedHashMap<String, Trip>()
    private val captures = LinkedHashMap<String, Capture>()
    private val dayCards = LinkedHashMap<String, DayCard>()
    private val rates = LinkedHashMap<String, Rate>()
    private val travellers = LinkedHashMap<String, Traveller>()
    private var settings = Settings()
    private val revision = MutableStateFlow(0L)

    private fun evaluated(tripId: String): List<Capture> = trips[tripId]?.let { trip ->
        com.ariadne.model.CaptureIntegrity.evaluate(trip, captures.values.filter { it.tripId == tripId }.sortedBy { it.createdAt })
    }.orEmpty()

    override suspend fun savePhotoEvidence(id: String, path: String, evidence: com.ariadne.model.PhotoEvidence) {
        if (!canEdit(id)) return
        captures[id]?.let { captures[id] = it.copy(photoPath = path, photoPresent = evidence.present, photoHash = evidence.hash) }
        bump()
    }
    override suspend fun reviewIntegrity(id: String, reviewKey: String?) {
        if (!canEdit(id)) return
        captures[id]?.let { captures[id] = it.copy(integrityReview = reviewKey) }
        bump()
    }
    override suspend fun setPayment(tripId: String, captureId: String?, method: com.ariadne.model.PaymentMethod) {
        if (trips[tripId]?.isClosed != false) return
        trips[tripId]?.let { trips[tripId] = it.copy(lastPaymentMethod = method) }
        captures[captureId]?.takeIf { it.tripId == tripId }?.let { captures[it.id] = it.copy(paymentMethod = method) }
        bump()
    }

    private fun bump() {
        revision.value = revision.value + 1
    }

    // -- trips ---------------------------------------------------------------

    public override suspend fun trips(): List<Trip> = trips.values.sortedByDescending { LocalDay.toEpochDay(it.startDate) }

    public override suspend fun trip(id: String): Trip? = trips[id]

    public override suspend fun activeTrip(): Trip? = trips.values.firstOrNull { !it.isClosed }

    public override suspend fun createTrip(trip: Trip) {
        trips[trip.id] = trip
        dayRange(trip.startDate, trip.endDate).forEach { day ->
            dayCards[dayKey(trip.id, day)] = DayCard("${trip.id}:$day", trip.id, day, null)
        }
        bump()
    }

    public override suspend fun capturesForTrip(tripId: String): List<Capture> =
        evaluated(tripId)

    public override suspend fun updateTrip(trip: Trip) {
        if (!trips.containsKey(trip.id)) return
        // Payment is written only by setPayment, just like the SQL updateTrip query.
        if (trips[trip.id]?.isClosed == true) return
        trips[trip.id] = trip.copy(lastPaymentMethod = trips[trip.id]?.lastPaymentMethod, phase = trips.getValue(trip.id).phase, closedAt = trips.getValue(trip.id).closedAt)
        bump()
    }

    override suspend fun transitionTrip(id: String, event: TripEvent, at: Long, reason: String): TripTransition {
        val trip = trips[id] ?: return TripTransition.Refused("Trip not found.")
        val rows = evaluated(id)
        val result = TripLifecycle.next(if (trip.isClosed) TripPhase.CLOSED else trip.phase, event, trip.startDate, rows.count(DayReconciliation::pending), reason)
        if (result !is TripTransition.Accepted) return result
        if (result.phase == TripPhase.CLOSED) {
            val fx = com.ariadne.fx.FxTable(rates.values.toList())
            rows.forEach { row ->
                val rate = row.rateScaled ?: row.currency?.let { fx.rateOrNull(it, trip.baseCurrency, row.localDate) }
                captures[row.id] = row.copy(unsettled = DayReconciliation.pending(row), rateFrozen = true,
                    rateScaled = rate, rateDate = row.rateDate ?: row.localDate.takeIf { rate != null })
            }
        }
        trips[id] = trip.copy(phase = result.phase, closedAt = if (result.phase == TripPhase.CLOSED) at else null)
        if (event == TripEvent.REOPEN) rows.filter { it.state == CaptureState.EXTRACTING }.forEach {
            captures[it.id] = it.copy(state = CaptureState.QUEUED, failedAttempts = 0, retryNotBefore = null)
        }
        records += RecordLine("$id:${records.size}", id, at, event.name,
            if (event == TripEvent.FINISH_UNSETTLED) "${rows.count(DayReconciliation::pending)} frames explicitly left unsettled" else reason.trim())
        bump()
        return result
    }

    override suspend fun recordLines(tripId: String): List<RecordLine> = records.filter { it.tripId == tripId }
    override suspend fun setReimbursable(id: String, value: Boolean?) {
        if (!canEdit(id)) return
        captures[id]?.let { captures[id] = it.copy(reimbursable = value) }; bump()
    }
    override suspend fun recordOcrQuality(id: String, confidence: Double?, batchEligible: Boolean) {
        if (!canEdit(id)) return
        captures[id]?.let { captures[id] = it.copy(extractionConfidence = confidence, batchEligible = batchEligible) }; bump()
    }
    override suspend fun recordUnsettled(id: String, unsettled: Boolean) {
        if (!canEdit(id)) return
        captures[id]?.let { captures[id] = it.copy(unsettled = unsettled) }; bump()
    }
    override suspend fun deleteRecorded(id: String, at: Long) {
        if (!canEdit(id)) return
        captures[id]?.let { records += RecordLine("${it.tripId}:${records.size}", it.tripId, at, "DELETED", it.merchant ?: it.id, id) }
        delete(id)
    }

    public override suspend fun deleteTrip(id: String) {
        records.removeAll { it.tripId == id }
        trips.remove(id)
        captures.values.filter { it.tripId == id }.map { it.id }.forEach(captures::remove)
        dayCards.values.filter { it.tripId == id }.map { it.id }.forEach(dayCards::remove)
        travellers.values.filter { it.tripId == id }.map { it.id }.forEach(travellers::remove)
        bump()
    }

    // -- captures (CaptureRepository) ----------------------------------------

    override suspend fun insert(capture: Capture) {
        check(trips[capture.tripId]?.acceptsCaptures == true) { "The trip is closing or closed; no new frames can be filed." }
        check(!captures.containsKey(capture.id)) { "Capture already exists" }
        captures[capture.id] = capture
        bump()
    }

    override suspend fun recordRate(id: String, rateScaled: Long?, rateDate: String?) {
        if (!canEdit(id)) return
        captures[id]?.let { captures[id] = it.copy(rateScaled = rateScaled, rateDate = LocalDay.parseOrNull(rateDate), rateFrozen = false) }
        bump()
    }

    override suspend fun updateState(id: String, state: CaptureState) {
        if (!canEdit(id)) return
        captures[id]?.let { captures[id] = it.copy(state = state) }
        bump()
    }

    override suspend fun updateDetails(
        id: String,
        amountMinor: Long?,
        currencyCode: String?,
        merchant: String?,
        markedNoAmount: Boolean,
        confirmedAt: Long?,
    ) {
        if (!canEdit(id)) return
        captures[id]?.let {
            captures[id] = it.copy(
                amountMinor = amountMinor,
                currency = CurrencyCode.parseOrNull(currencyCode),
                merchant = merchant ?: it.merchant,
                markedNoAmount = markedNoAmount,
                confirmedAt = confirmedAt,
            )
        }
        bump()
    }

    override suspend fun findById(id: String): Capture? = captures[id]?.let { row -> if (!row.hasAmount || row.markedNoAmount) row.copy(integrityIssues = emptyList()) else evaluated(row.tripId).firstOrNull { it.id == id } }

    override suspend fun openCaptures(): List<Capture> =
        trips.keys.flatMap(::evaluated).filter { it.state.isOpen && trips[it.tripId]?.isClosed == false }.sortedBy { it.createdAt }

    override suspend fun capturesForDay(tripId: String, day: LocalDay): List<Capture> =
        evaluated(tripId).filter { it.localDate == day }

    override suspend fun delete(id: String) {
        if (!canEdit(id)) return
        captures.remove(id)
        bump()
    }

    override suspend fun updateDetail(
        id: String,
        amountMinor: Long?,
        currencyCode: String?,
        merchant: String?,
        category: String?,
        note: String?,
    ) {
        if (!canEdit(id)) return
        captures[id]?.let {
            captures[id] = it.copy(
                amountMinor = amountMinor,
                currency = CurrencyCode.parseOrNull(currencyCode),
                merchant = merchant,
                category = Category.ofOrNull(category),
                note = note,
            )
        }
        bump()
    }

    /**
     * No FX table here, so a total is only ever summed inside one currency and
     * the value reported is in that currency's minor units. The SQL store is the
     * one that converts to base; this reference implementation is deliberately
     * dumber rather than silently wrong.
     */
    override suspend fun categoryTotals(tripId: String): List<CategoryTotal> =
        evaluated(tripId)
            .filter { it.amountMinor != null && it.countsTowardTotal }
            .groupBy { it.category }
            .map { (category, list) ->
                CategoryTotal(
                    category = category,
                    captures = list.size,
                    baseMinor = list.sumOf { it.amountMinor ?: 0L },
                )
            }
            .sortedByDescending { it.baseMinor }

    // -- extras the model layer uses -----------------------------------------

    public override suspend fun capturesReadyForExtraction(nowMillis: Long): List<Capture> =
        captures.values.filter { it.state == CaptureState.QUEUED }.sortedBy { it.createdAt }

    public override suspend fun recordRetry(id: String, failedAttempts: Int, notBefore: Long?) {
        if (!canEdit(id)) return
        captures[id]?.let { captures[id] = it.copy(failedAttempts = failedAttempts, retryNotBefore = notBefore) }
        bump()
    }

    public override suspend fun staleExtractions(): List<Capture> =
        captures.values.filter { it.state == CaptureState.EXTRACTING }

    public override suspend fun confirmedForTrip(tripId: String): List<Capture> =
        evaluated(tripId)
            .filter { it.state.isFinished }
            .sortedWith(compareBy({ LocalDay.toEpochDay(it.localDate) }, { it.createdAt }))

    public fun allCaptures(): List<Capture> = captures.values.sortedBy { it.createdAt }

    // -- days ----------------------------------------------------------------

    public override suspend fun dayCards(tripId: String): List<DayCard> =
        dayCards.values.filter { it.tripId == tripId }.sortedBy { LocalDay.toEpochDay(it.localDate) }

    public override suspend fun closeDay(tripId: String, day: LocalDay, at: Long) {
        if (trips[tripId]?.isClosed != false) return
        dayCards[dayKey(tripId, day)]?.let { dayCards[dayKey(tripId, day)] = it.copy(closedAt = at) }
        bump()
    }

    public override suspend fun reopenDay(tripId: String, day: LocalDay) {
        if (trips[tripId]?.isClosed != false) return
        dayCards[dayKey(tripId, day)]?.let { dayCards[dayKey(tripId, day)] = it.copy(closedAt = null) }
        bump()
    }

    // -- travellers ----------------------------------------------------------

    public override suspend fun travellers(tripId: String): List<Traveller> =
        travellers.values.filter { it.tripId == tripId }.sortedBy { it.addedAt }

    public override suspend fun travellerByCode(tripId: String, fingerprint: String): Traveller? =
        travellers.values.firstOrNull { it.tripId == tripId && it.codeFingerprint == fingerprint }

    public override suspend fun addTraveller(traveller: Traveller) {
        if (trips[traveller.tripId]?.isClosed != false) return
        travellers[traveller.id] = traveller
        bump()
    }

    public override suspend fun removeTraveller(id: String) {
        if (travellers[id]?.let { trips[it.tripId]?.isClosed } != false) return
        travellers.remove(id)
        bump()
    }

    // -- rates & settings ----------------------------------------------------

    public override suspend fun allRates(): List<Rate> = rates.values.toList()

    public override suspend fun deleteRate(base: CurrencyCode, quote: CurrencyCode) {
        // Keyed "BASE:QUOTE:date", so a pair filter has to read the key.
        val prefix = "${base.code}:${quote.code}:"
        rates.keys.removeAll { it.startsWith(prefix) }
        bump()
    }

    public override suspend fun upsertRate(rate: Rate) {
        rates["${rate.base.code}:${rate.quote.code}:${rate.date.iso}"] = rate
        bump()
    }

    public override suspend fun settings(): Settings = settings

    public override suspend fun saveSettings(settings: Settings) {
        this.settings = settings
        bump()
    }

    public override suspend fun replaceWithSnapshot(snapshot: StoreSnapshot) {
        records.clear()
        trips.clear()
        captures.clear()
        dayCards.clear()
        rates.clear()
        travellers.clear()
        settings = snapshot.settings
        snapshot.rates.forEach { rate ->
            rates["${rate.base.code}:${rate.quote.code}:${rate.date.iso}"] = rate
        }
        snapshot.trips.forEach { trip ->
            trips[trip.id] = trip
            dayRange(trip.startDate, trip.endDate).forEach { day ->
                dayCards[dayKey(trip.id, day)] = DayCard("${trip.id}:$day", trip.id, day, null)
            }
        }
        snapshot.days.forEach { day ->
            if (trips.containsKey(day.tripId)) {
                dayCards[dayKey(day.tripId, day.localDate)] = day.copy(id = "${day.tripId}:${day.localDate}")
            }
        }
        snapshot.captures.sortedBy { it.createdAt }.forEach { capture ->
            if (trips.containsKey(capture.tripId)) {
                captures[capture.id] = capture
            }
        }
        snapshot.travellers.forEach { traveller ->
            if (trips.containsKey(traveller.tripId)) {
                travellers[traveller.id] = traveller
            }
        }
        snapshot.recordLines.filter { trips.containsKey(it.tripId) }.forEach(records::add)
        bump()
    }

    private val corrections = mutableMapOf<String, SenseCorrection>()

    public override suspend fun getCorrection(merchantKey: String): SenseCorrection? =
        corrections[merchantKey]

    public override suspend fun saveCorrection(merchantKey: String, category: String, updatedAt: Long) {
        val existing = corrections[merchantKey]
        val hits = (existing?.hits ?: 0) + 1
        corrections[merchantKey] = SenseCorrection(merchantKey, category, hits, updatedAt)
        bump()
    }

    public override suspend fun allCorrections(): List<SenseCorrection> =
        corrections.values.sortedByDescending { it.updatedAt }

    public override suspend fun deleteCorrection(merchantKey: String) {
        corrections.remove(merchantKey)
        bump()
    }

    public override val changes: Flow<Long> get() = revision

    public fun changeFlow(): Flow<Long> = revision.map { it }

    private fun dayKey(tripId: String, day: LocalDay) = "$tripId:${day.iso}"
}
