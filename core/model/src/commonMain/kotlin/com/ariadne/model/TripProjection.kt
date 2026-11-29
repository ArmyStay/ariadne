package com.ariadne.model

/** An estimate, never a posting to the record. All money arithmetic stays in minor-unit Longs. */
public data class TripProjection(
    public val estimatedMinor: Long,
    public val sampledDays: Int,
    public val totalDays: Int,
    public val remainingAgainstBudget: Long?,
) {
    public companion object {
        /**
         * Extrapolate the average closed day over the planned trip. Zero-spend closed days count.
         * Open/future/out-of-trip days are not samples. Clamp to known spend so a costly open day
         * cannot make the estimate lower than money already kept. Missing FX or overflow => no estimate.
         */
        public fun estimate(
            trip: Trip,
            today: LocalDay,
            closedDayTotals: Map<LocalDay, Long>,
            knownSpentMinor: Long,
            allAmountsConverted: Boolean = true,
        ): TripProjection? {
            if (trip.isClosed || today < trip.startDate || today > trip.endDate ||
                !allAmountsConverted || knownSpentMinor < 0) return null
            val days = trip.startDate.daysUntil(trip.endDate) + 1
            if (days <= 0) return null
            val samples = closedDayTotals.filterKeys { it >= trip.startDate && it <= today && it <= trip.endDate }.values
            if (samples.isEmpty() || samples.size >= days || samples.any { it < 0 }) return null
            var sum = 0L
            for (amount in samples) {
                if (amount > Long.MAX_VALUE - sum) return null
                sum += amount
            }
            val count = samples.size.toLong()
            // Divide before multiplying, retaining the remainder. Round half up exactly once.
            val whole = sum / count
            if (whole > Long.MAX_VALUE / days) return null
            val fraction = ((sum % count) * days + count / 2) / count
            val projected = whole * days
            if (fraction > Long.MAX_VALUE - projected) return null
            val estimate = maxOf(projected + fraction, knownSpentMinor)
            return TripProjection(estimate, samples.size, days,
                trip.budgetMinor?.takeIf { it > 0 }?.minus(estimate))
        }
    }
}
