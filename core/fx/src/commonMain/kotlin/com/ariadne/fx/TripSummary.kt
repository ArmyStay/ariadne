package com.ariadne.fx

import com.ariadne.model.Capture
import com.ariadne.model.CategoryTotal
import com.ariadne.model.DayCard
import com.ariadne.model.DayReconciliation
import com.ariadne.model.LocalDay
import com.ariadne.model.PaymentMethod
import com.ariadne.model.RecordLine
import com.ariadne.model.Traveller
import com.ariadne.model.Trip

public data class TripSummary(
    public val total: Long,
    public val days: Map<LocalDay, Long>,
    public val categories: List<CategoryTotal>,
    public val payments: Map<PaymentMethod?, Long>,
    public val unconverted: List<Capture>,
    public val frames: Int,
    public val unsettled: List<Capture>,
    public val deleted: Int,
    public val travellers: List<Traveller>,
) {
    public companion object {
        /** One base currency; quoted travellers can never reach the arithmetic. */
        public fun of(
            trip: Trip,
            captures: List<Capture>,
            cards: List<DayCard>,
            records: List<RecordLine>,
            travellers: List<Traveller>,
            fx: FxTable,
        ): TripSummary {
            val own = captures.filter { it.tripId == trip.id }
            val settled = own.filter { it.countsTowardTotal }
            val tally = Tally(fx, trip.baseCurrency)
            val days =
                (
                    cards
                        .filter {
                            it.tripId == trip.id
                        }.map { it.localDate } + own.map { it.localDate }
                ).distinct().sortedBy { it.iso }
            val deletedIds =
                records.filter { it.tripId == trip.id && it.kind == "DELETED" }.mapNotNull { it.captureId }.toSet() -
                    own.map { it.id }.toSet()
            return TripSummary(
                tally.total(settled).baseTotal.minorUnits,
                days.associateWith { day -> tally.total(settled.filter { it.localDate == day }).baseTotal.minorUnits },
                CategoryTotals.of(settled, fx, trip.baseCurrency),
                settled.groupBy { it.paymentMethod }.mapValues { tally.total(it.value).baseTotal.minorUnits },
                settled.filter { tally.total(listOf(it)).unconvertedCount > 0 },
                own.size,
                own.filter(DayReconciliation::pending),
                deletedIds.size,
                travellers.filter { it.tripId == trip.id },
            )
        }
    }
}
