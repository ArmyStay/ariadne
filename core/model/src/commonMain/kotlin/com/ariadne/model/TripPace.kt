package com.ariadne.model

/**
 * What a trip has cost per day so far — asked once, answered the same way everywhere.
 *
 * There used to be two answers on two pages of the same app. Home divided the trip
 * total by the days since the trip began and printed `₹282.33 / day`; Stats divided
 * the same total by the width of its report window and printed `₹121.00 over 7
 * days`. Both sentences were arithmetically defensible and together they told the
 * person their own record did not agree with itself, which is the one thing a ledger
 * may never do.
 *
 * The rule is: **divide by the days that have actually been lived inside the
 * period**, not by the days the period spans. A three-day-old trip spending ₹847 has
 * spent ₹282.33 a day, however wide the calendar is drawn around it. Before the trip
 * starts there is no pace to quote and the figure is zero rather than a division by
 * nothing; after it ends every day of it has been lived, so the divisor settles at
 * the trip's own length and stops growing.
 *
 * The scope is not "the app" or "this device": it is the window a page is drawing. A
 * trip is the ordinary window, an explicit date range is the other one, and both are
 * answered by this function so the two can never round differently.
 */
public sealed interface PaceScope {

    /** The whole of one trip, from its first day to today. The ordinary scope. */
    public data class Trip(val start: LocalDay, val end: LocalDay) : PaceScope

    /** A report window over every trip on the device. */
    public data class Window(val start: LocalDay, val end: LocalDay) : PaceScope
}

public data class DailyPace(
    /** The divisor the figure was made from: days lived inside the period, at least 1. */
    public val days: Int,
    /** Whether [days] is the whole period (it has finished, or it never began). */
    public val complete: Boolean,
)

/**
 * How many days of [scope] have been lived by [today].
 *
 * Never zero: a period nobody has started is quoted as one day, because the
 * alternative is a division by nothing and a page that says "infinite per day".
 */
public fun elapsedDays(scope: PaceScope, today: LocalDay): Int {
    val start = when (scope) {
        is PaceScope.Trip -> scope.start
        is PaceScope.Window -> scope.start
    }
    val end = when (scope) {
        is PaceScope.Trip -> scope.end
        is PaceScope.Window -> scope.end
    }
    val length = (start.daysUntil(end) + 1).coerceAtLeast(1)
    if (today < start) return 1
    if (today >= end) return length
    return (start.daysUntil(today) + 1).coerceIn(1, length)
}

/** Whether every day of [scope] has happened by [today]. */
public fun paceIsComplete(scope: PaceScope, today: LocalDay): Boolean {
    val end = when (scope) {
        is PaceScope.Trip -> scope.end
        is PaceScope.Window -> scope.end
    }
    return today >= end
}

/**
 * The one daily-pace figure: what the period's money comes to per day lived.
 *
 * Integer division of minor units, rounded **half up**, so a figure quoted on Home
 * and the same figure quoted on Stats land on the same paisa. Negative totals (a
 * refund-heavy period) round away from zero, which is what a person expects a pace
 * to do at the moment they are handed money back.
 */
public fun dailyPace(totalMinor: Long, scope: PaceScope, today: LocalDay): Long {
    val days = elapsedDays(scope, today)
    return divideRounded(totalMinor, days)
}

/** [totalMinor] over [days], half up, without a float anywhere near the money. */
internal fun divideRounded(totalMinor: Long, days: Int): Long {
    val divisor = days.coerceAtLeast(1).toLong()
    val negative = totalMinor < 0
    val abs = if (negative) {
        if (totalMinor == Long.MIN_VALUE) return Long.MIN_VALUE / divisor
        -totalMinor
    } else {
        totalMinor
    }
    val quotient = abs / divisor
    val remainder = abs % divisor
    val rounded = quotient + if (remainder * 2 >= divisor) 1 else 0
    return if (negative) -rounded else rounded
}

/** The pace as the sentence a page prints: "₹282.33 a day over 3 days". */
public fun paceLabel(totalMinor: Long, currency: CurrencyCode, scope: PaceScope, today: LocalDay): String {
    val days = elapsedDays(scope, today)
    val figure = Money.ofMinor(dailyPace(totalMinor, scope, today)).formatWithSymbol(currency)
    return "$figure a day over $days ${if (days == 1) "day" else "days"}"
}
