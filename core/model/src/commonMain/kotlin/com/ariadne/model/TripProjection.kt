package com.ariadne.model

/** An estimate, never a posting to the record. All money arithmetic stays in minor-unit Longs. */
public data class TripProjection(
    public val estimatedMinor: Long,
    public val sampledDays: Int,
    public val totalDays: Int,
    public val remainingAgainstBudget: Long?,
    public val recurringPatterns: Int = 0,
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
                !allAmountsConverted || knownSpentMinor < 0
            ) {
                return null
            }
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
            return TripProjection(
                estimate,
                samples.size,
                days,
                trip.budgetMinor?.takeIf { it > 0 }?.minus(estimate),
            )
        }
    }
}

/** A detected pattern expressed entirely in the trip currency. */
public data class RecurringProjectionInput(
    public val lastDate: LocalDay,
    public val intervalDays: Int,
    public val latestMinor: Long,
    public val sampledAmounts: Map<LocalDay, Long>,
)

/**
 * Replaces recurring amounts in the closed-day average with explicit future occurrences.
 * Today's recorded spending is already in knownSpentMinor; only future days are projected.
 * When assumptions cannot be safely computed the caller should use the ordinary estimate.
 */
public fun recurringProjection(
    trip: Trip,
    today: LocalDay,
    closedDayTotals: Map<LocalDay, Long>,
    knownSpentMinor: Long,
    patterns: List<RecurringProjectionInput>,
    allAmountsConverted: Boolean,
): TripProjection? {
    if (patterns.isEmpty() || trip.isClosed || today < trip.startDate || today >= trip.endDate ||
        knownSpentMinor < 0 || !allAmountsConverted
    ) {
        return null
    }
    val days = trip.startDate.daysUntil(trip.endDate) + 1
    val futureDays = today.daysUntil(trip.endDate)
    if (days <= 0 || futureDays <= 0) return null
    val samples = closedDayTotals.filterKeys { it >= trip.startDate && it <= today }
    if (samples.isEmpty() || samples.size >= days || samples.values.any { it < 0 }) return null
    val nonRecurring = samples.toMutableMap()
    var futureRecurring = 0L
    for (pattern in patterns) {
        if (pattern.intervalDays !in listOf(1, 7) || pattern.lastDate > today || pattern.latestMinor <= 0L) return null
        for ((day, amount) in pattern.sampledAmounts) {
            if (amount < 0) return null
            val current = nonRecurring[day] ?: continue
            if (amount > current) return null
            nonRecurring[day] = current - amount
        }
        val elapsed = pattern.lastDate.daysUntil(today)
        val throughEnd = pattern.lastDate.daysUntil(trip.endDate)
        val occurrences = throughEnd / pattern.intervalDays - elapsed / pattern.intervalDays
        if (occurrences < 0 || pattern.latestMinor > Long.MAX_VALUE / occurrences.coerceAtLeast(1)) return null
        val amount = pattern.latestMinor * occurrences
        if (amount > Long.MAX_VALUE - futureRecurring) return null
        futureRecurring += amount
    }
    var sum = 0L
    for (amount in nonRecurring.values) {
        if (amount > Long.MAX_VALUE - sum) return null
        sum += amount
    }
    val count = samples.size.toLong()
    val whole = sum / count
    if (whole > Long.MAX_VALUE / futureDays) return null
    val base = whole * futureDays
    val remainder = sum % count
    if (remainder > (Long.MAX_VALUE - count / 2) / futureDays) return null
    val fraction = (remainder * futureDays + count / 2) / count
    if (fraction > Long.MAX_VALUE - base) return null
    val other = base + fraction
    if (other > Long.MAX_VALUE - knownSpentMinor || futureRecurring > Long.MAX_VALUE - knownSpentMinor - other) return null
    val estimate = knownSpentMinor + other + futureRecurring
    return TripProjection(estimate, samples.size, days, trip.budgetMinor?.takeIf { it > 0L }?.minus(estimate), patterns.size)
}

/** A spending allowance, not a prediction or a limit on recording expenses. */
public data class BudgetGuidance(
    public val daysRemaining: Int,
    public val remainingMinor: Long,
    public val dailyAllowanceMinor: Long,
) {
    public companion object {
        /** Includes today in the remaining days; before departure, includes the whole trip.
         * A missing FX rate makes the recorded total incomplete, so no allowance is offered.
         */
        public fun calculate(
            trip: Trip,
            today: LocalDay,
            spentMinor: Long,
            allAmountsConverted: Boolean,
        ): BudgetGuidance? {
            val budget = trip.budgetMinor?.takeIf { it > 0L } ?: return null
            if (trip.isClosed || today > trip.endDate || trip.startDate > trip.endDate ||
                spentMinor < 0L || !allAmountsConverted
            ) {
                return null
            }
            val firstRemaining = if (today < trip.startDate) trip.startDate else today
            val days = firstRemaining.daysUntil(trip.endDate) + 1
            if (days <= 0) return null
            val remaining = budget - spentMinor
            return BudgetGuidance(days, remaining, remaining.coerceAtLeast(0L) / days)
        }
    }
}

/** An advisory comparison with prior recorded spending days, not a budget violation. */
public data class UnusualDay(
    public val todayMinor: Long,
    public val typicalMinor: Long,
    public val sampleDays: Int,
)

public fun unusualSpendingDay(
    todayMinor: Long,
    priorDays: List<Long>,
): UnusualDay? {
    val samples = priorDays.filter { it > 0L }.takeLast(30).sorted()
    if (todayMinor <= 0L || samples.size < 3) return null
    val typical = samples[samples.size / 2]
    // Compare by division to avoid overflow in 2 * typical.
    if (todayMinor / 2L < typical) return null
    return UnusualDay(todayMinor, typical, samples.size)
}

/** Identity used for a traveler's temporary opt-out of a possible pattern. */
public data class RecurringPatternKey(
    public val tripId: String,
    public val merchant: String,
    public val currency: CurrencyCode,
)

public fun recurringPatternKey(
    tripId: String,
    merchant: String,
    currency: CurrencyCode,
): RecurringPatternKey? = MerchantMemory.key(merchant)?.let { RecurringPatternKey(tripId, it, currency) }

/** Possible repeated spending from the actual ledger. It is never added to the forecast. */
public data class RecurringExpense(
    public val merchant: String,
    public val currency: CurrencyCode,
    public val intervalDays: Int,
    public val observations: Int,
    public val lastDate: LocalDay,
)

/** Only exact normalized merchants, one observation per date, and steady daily/weekly cadence. */
public fun recurringExpenses(
    captures: List<Capture>,
    today: LocalDay,
): List<RecurringExpense> =
    captures
        .asSequence()
        .filter {
            it.countsTowardTotal && it.hasAmount && (it.amountMinor ?: 0L) > 0L && it.localDate <= today &&
                MerchantMemory.key(it.merchant) != null && it.currency != null
        }.groupBy { capture ->
            val currency = capture.currency ?: CurrencyCode.of("INR")
            Triple(capture.tripId, MerchantMemory.key(capture.merchant) ?: "", currency)
        }.values
        .mapNotNull { rows ->
            val byDay = rows.groupBy { it.localDate }.filterValues { it.size == 1 }
            val ordered =
                byDay.values
                    .map { it.single() }
                    .sortedBy { LocalDay.toEpochDay(it.localDate) }
                    .takeLast(8)
            if (ordered.size < 3) return@mapNotNull null
            val lastThree = ordered.takeLast(3)
            val gaps = lastThree.zipWithNext { a, b -> a.localDate.daysUntil(b.localDate) }
            if (gaps[0] != gaps[1] || gaps[0] !in listOf(1, 7)) return@mapNotNull null
            // Do not advertise an old pattern as a current recurring cost.
            if (lastThree.last().localDate.daysUntil(today) > gaps[0] * 2) return@mapNotNull null
            RecurringExpense(
                lastThree.last().merchant ?: return@mapNotNull null,
                lastThree.last().currency ?: return@mapNotNull null,
                gaps[0],
                3,
                lastThree.last().localDate,
            )
        }.sortedWith(compareByDescending<RecurringExpense> { LocalDay.toEpochDay(it.lastDate) }.thenBy { it.merchant })
