package com.ariadne.intelligence

import com.ariadne.fx.FxTable
import com.ariadne.model.Capture
import com.ariadne.model.CaptureIntegrity
import com.ariadne.model.Money
import com.ariadne.model.Trip
import com.ariadne.model.dayRange
import com.ariadne.model.unusualSpendingDay
import com.ariadne.store.Store

/**
 * Deterministic local insights derived from settled trip records.
 *
 * Adheres strictly to the data sufficiency predicate:
 * Requires >= 3 active days and >= 5 valid captures before emitting any insight.
 * Below this predicate, emits emptyList() — no guesses, no dummy zeros.
 */
public object ExpenseInsights {

    public const val MIN_CAPTURES_REQUIRED: Int = 5
    public const val MIN_DAYS_REQUIRED: Int = 3

    public suspend fun generate(
        tripId: String,
        store: Store,
        fxTable: FxTable? = null,
    ): List<ExpenseInsight> {
        val trip = store.trip(tripId) ?: return emptyList()
        val allCaptures = store.capturesForTrip(tripId)
        val validCaptures = CaptureIntegrity.evaluate(trip, allCaptures).filter {
            it.state.isFinished && it.amountMinor != null && it.currency != null
        }

        // Strict sufficiency predicate
        val distinctDays = validCaptures.map { it.localDate }.distinct()
        if (validCaptures.size < MIN_CAPTURES_REQUIRED || distinctDays.size < MIN_DAYS_REQUIRED) {
            return emptyList()
        }

        val fx = fxTable ?: FxTable(store.allRates())
        val insights = ArrayList<ExpenseInsight>()

        // 1. Highest spending category
        val categoryTotals = validCaptures.groupBy { it.category }
            .mapValues { (_, caps) ->
                caps.sumOf { cap ->
                    val minor = cap.amountMinor ?: 0L
                    val curr = cap.currency ?: trip.baseCurrency
                    if (curr == trip.baseCurrency) {
                        minor
                    } else {
                        fx.convert(Money.ofMinor(minor), curr, trip.baseCurrency, cap.localDate).amount.minorUnits
                    }
                }
            }

        val topCategoryEntry = categoryTotals.maxByOrNull { it.value }
        if (topCategoryEntry != null && topCategoryEntry.value > 0L && topCategoryEntry.key != null) {
            val formatted = Money.ofMinor(topCategoryEntry.value).formatWithSymbol(trip.baseCurrency)
            insights.add(
                ExpenseInsight(
                    id = "insight:top_category:$tripId",
                    title = "Highest Spending: ${topCategoryEntry.key?.label ?: "Other"}",
                    detail = "$formatted spent on ${topCategoryEntry.key?.label ?: "uncategorized"} across this trip",
                    kind = InsightKind.TOP_CATEGORY,
                    metricMinor = topCategoryEntry.value,
                    currency = trip.baseCurrency,
                ),
            )
        }

        // 2. Largest transaction
        val largestCapture = validCaptures.maxByOrNull { cap ->
            val minor = cap.amountMinor ?: 0L
            val curr = cap.currency ?: trip.baseCurrency
            if (curr == trip.baseCurrency) {
                minor
            } else {
                fx.convert(Money.ofMinor(minor), curr, trip.baseCurrency, cap.localDate).amount.minorUnits
            }
        }
        if (largestCapture != null && largestCapture.amountMinor != null) {
            val merchant = largestCapture.merchant ?: "Single Expense"
            val minor = largestCapture.amountMinor ?: 0L
            val curr = largestCapture.currency ?: trip.baseCurrency
            val formatted = Money.ofMinor(minor).formatWithSymbol(curr)
            insights.add(
                ExpenseInsight(
                    id = "insight:largest_expense:$tripId",
                    title = "Largest Expense",
                    detail = "$formatted at $merchant on ${largestCapture.localDate.iso}",
                    kind = InsightKind.LARGEST_EXPENSE,
                    metricMinor = minor,
                    currency = curr,
                ),
            )
        }

        // 3. Daily Pace
        val tripDays = dayRange(trip.startDate, trip.endDate).size.coerceAtLeast(1)
        val totalSpentMinor = validCaptures.sumOf { cap ->
            val minor = cap.amountMinor ?: 0L
            val curr = cap.currency ?: trip.baseCurrency
            if (curr == trip.baseCurrency) {
                minor
            } else {
                fx.convert(Money.ofMinor(minor), curr, trip.baseCurrency, cap.localDate).amount.minorUnits
            }
        }
        val dailyPaceMinor = totalSpentMinor / tripDays
        if (dailyPaceMinor > 0L) {
            val formatted = Money.ofMinor(dailyPaceMinor).formatWithSymbol(trip.baseCurrency)
            insights.add(
                ExpenseInsight(
                    id = "insight:daily_pace:$tripId",
                    title = "Daily Pace",
                    detail = "$formatted average per day over $tripDays trip days",
                    kind = InsightKind.DAILY_PACE,
                    metricMinor = dailyPaceMinor,
                    currency = trip.baseCurrency,
                ),
            )
        }

        // 4. Unusual spending detection
        val daySpendMap = validCaptures.groupBy { it.localDate }
            .mapValues { (_, caps) ->
                caps.sumOf { cap ->
                    val minor = cap.amountMinor ?: 0L
                    val curr = cap.currency ?: trip.baseCurrency
                    if (curr == trip.baseCurrency) {
                        minor
                    } else {
                        fx.convert(Money.ofMinor(minor), curr, trip.baseCurrency, cap.localDate).amount.minorUnits
                    }
                }
            }
        val dayTotals = daySpendMap.values.toList()
        for ((day, spend) in daySpendMap) {
            val baseline = dayTotals.filter { it != spend }
            if (baseline.isNotEmpty()) {
                val alert = unusualSpendingDay(spend, baseline)
                if (alert != null) {
                    val formatted = Money.ofMinor(spend).formatWithSymbol(trip.baseCurrency)
                    val percentage = if (alert.typicalMinor > 0L) {
                        ((alert.todayMinor - alert.typicalMinor) * 100L / alert.typicalMinor)
                    } else 0L
                    insights.add(
                        ExpenseInsight(
                            id = "insight:unusual_spending:${day.iso}",
                            title = "Unusual Spending Day",
                            detail = "$formatted on ${day.iso} ($percentage% above typical baseline)",
                            kind = InsightKind.UNUSUAL_SPENDING,
                            metricMinor = spend,
                            currency = trip.baseCurrency,
                        ),
                    )
                    break // Emit at most one unusual day alert
                }
            }
        }

        return insights
    }
}
