package com.ariadne.app.ui.pages

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.CircleShape
import com.ariadne.app.SpendingRecord
import com.ariadne.app.StatsWindow
import com.ariadne.app.AppModel
import com.ariadne.app.AppTextKey
import com.ariadne.app.AppUiState
import com.ariadne.app.Language
import com.ariadne.app.categoryKey
import com.ariadne.app.language
import com.ariadne.app.monthKey
import com.ariadne.app.windowKey
import com.ariadne.app.displayTitle
import com.ariadne.app.humanDate
import com.ariadne.design.Bone
import com.ariadne.design.Body
import com.ariadne.design.Eyebrow
import com.ariadne.design.Glyph
import com.ariadne.design.FlightSky
import com.ariadne.design.Icon
import com.ariadne.design.Label
import com.ariadne.design.Leaf
import com.ariadne.design.Numeral
import com.ariadne.design.OutlineAction
import com.ariadne.design.Paper
import com.ariadne.design.RailFigure
import com.ariadne.design.QuietAction
import com.ariadne.design.Rule
import com.ariadne.design.SegmentedControl
import com.ariadne.design.SectionHead
import com.ariadne.design.Title
import com.ariadne.design.animatedLong
import com.ariadne.design.tap
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import com.ariadne.model.BudgetGuidance
import com.ariadne.model.Category
import com.ariadne.model.CurrencyCode
import com.ariadne.model.LocalDay
import com.ariadne.model.Money
import com.ariadne.model.unusualSpendingDay
import com.ariadne.model.recurringExpenses
import com.ariadne.model.reviewBusinessExpenses

/**
 * A concise spending summary followed by a day chart and two register-like
 * breakdowns. The figures come from finished entries across the device's trips.
 */
@Composable
public fun StatsPage(state: AppUiState, model: AppModel, paper: Paper, wide: Boolean) {
    val window = remember { mutableStateOf(StatsWindow.Default) }
    val records = state.spendingRecords
    val today = state.calendarToday ?: state.today ?: records.maxByOrNull { LocalDay.toEpochDay(it.date) }?.date
        ?: LocalDay.fromEpochDay(0)
    val firstDate = records.minByOrNull { LocalDay.toEpochDay(it.date) }?.date
    val start = window.value.start(today, firstDate)
    val inRange = records.filter { it.date >= start && it.date <= today }
    val converted = inRange.filter { it.homeMinor != null }
    val rangeTotal = converted.sumOf { it.homeMinor ?: 0L }
    val appTotal = records.sumOf { it.homeMinor ?: 0L }
    val allTimeUnconvertedCount = records.count { it.homeMinor == null }
    val unconvertedCount = inRange.count { it.homeMinor == null }
    val averageDays = when (window.value) {
        StatsWindow.ALL -> ((firstDate ?: today).daysUntil(today) + 1).coerceAtLeast(1)
        StatsWindow.SEVEN_DAYS -> 7
        StatsWindow.THIRTY_DAYS -> 30
    }
    val average = roundedAverage(rangeTotal, averageDays)
    val categoryTotals = converted
        .groupBy { it.category }
        .map { (category, rows) -> CategorySpend(category, rows.sumOf { it.homeMinor ?: 0L }, rows.size) }
        .filter { it.amount > 0L }
        .sortedByDescending { it.amount }
    val merchantTotals = converted
        .mapNotNull { record ->
            record.merchant?.trim()?.takeIf(String::isNotEmpty)?.let { it.lowercase() to record }
        }
        .groupBy({ it.first }, { it.second })
        .map { (_, rows) ->
            MerchantSpend(
                merchant = rows.first().merchant.orEmpty().trim(),
                amount = rows.sumOf { it.homeMinor ?: 0L },
                entries = rows.size,
            )
        }
        .filter { it.amount > 0L }
        .sortedByDescending { it.amount }
    val currencyTotals = inRange.groupBy { it.sourceCurrency }
        .map { (currency, rows) ->
            currency to Pair(rows.sumOf { it.sourceMinor }, rows.size)
        }
        .sortedByDescending { it.second.first }
    val t = language()
    val chartValues = chartBuckets(inRange, start, today, window.value) { t.text(monthKey(it)) }

    TabPage(
        paper,
        wide,
        railDocked = state.railDocked,
        onToggleRail = { model.toggleRail() },
        backdrop = { StatsBackdrop(paper) },
        rail = {
            RailFigure(
                t.text(AppTextKey.StatsRailAllTrips),
                Money.ofMinor(appTotal).formatWithSymbol(state.spendingHomeCurrency),
                paper,
                16.sp,
            )
            Spacer(Modifier.height(26.dp))
            RailFigure(t.text(AppTextKey.StatsRailEntries), "${records.size}", paper, 26.sp)
            Spacer(Modifier.height(26.dp))
            Label(state.spendingHomeCurrency.code, paper, color = paper.inkFaint, size = 9.sp, tracking = 1.2.sp)
        },
    ) {
        Spacer(Modifier.height(if (wide) 8.dp else 4.dp))
        Eyebrow(t.text(AppTextKey.StatsInsights), paper, number = "03")
        Spacer(Modifier.height(12.dp))
        Title(t.text(AppTextKey.StatsSpending), paper, size = if (wide) 46.sp else 38.sp, italic = true)
        Spacer(Modifier.height(4.dp))
        Body(
            t.text(AppTextKey.StatsEveryTripOnDevice, "currency" to state.spendingHomeCurrency.code),
            paper,
            color = paper.inkSoft,
            size = 13.sp,
            lineHeight = 18.sp,
        )
        Spacer(Modifier.height(16.dp))
        WindowSelector(window.value, paper, t) { window.value = it }
        Spacer(Modifier.height(16.dp))
        if (!state.spendingLoaded) {
            Body(t.text(AppTextKey.StatsLoading), paper, color = paper.inkSoft, size = 13.sp)
        } else {
            SpendingSummary(
                rangeTotal = rangeTotal,
                dateSpan = windowLabel(window.value, start, today, firstDate, t),
                average = average,
                averageDays = averageDays,
                appTotal = appTotal,
                allTimeUnconvertedCount = allTimeUnconvertedCount,
                showAppTotal = window.value != StatsWindow.ALL,
                window = window.value,
                currency = state.spendingHomeCurrency,
                unconvertedCount = unconvertedCount,
                paper = paper,
                wide = wide,
                t = t,
            )

            if (inRange.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                SpendingSnapshot(inRange, state.spendingHomeCurrency, paper, t)
                if (com.ariadne.intelligence.Feature.Sense && categoryTotals.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    SenseAiPredictionCard(categoryTotals.first(), paper, t)
                }
                Spacer(Modifier.height(16.dp))
                MerchantSpending(merchantTotals, state.spendingHomeCurrency, paper, t)
            }

            // Trip totals are in the trip currency; do not compare partial FX totals.
            val trip = state.trip
            val calendarDay = state.calendarToday
            if (trip != null && calendarDay != null && !trip.isClosed &&
                calendarDay >= trip.startDate && calendarDay <= trip.endDate && state.tripUnconverted.isEmpty()) {
                val previous = state.dayFigures.entries.asSequence()
                    .mapNotNull { (date, amount) -> LocalDay.parseOrNull(date)?.let { it to amount } }
                    .filter { (date, _) -> date >= trip.startDate && date < calendarDay }
                    .sortedBy { (date, _) -> LocalDay.toEpochDay(date) }
                    .map { it.second }.toList()
                val alert = unusualSpendingDay(state.dayFigures[calendarDay.iso] ?: 0L, previous)
                if (alert != null) {
                    Spacer(Modifier.height(16.dp))
                    StatsPanel(paper) {
                        Title(t.text(AppTextKey.StatsHigherDay), paper, size = 21.sp)
                        Spacer(Modifier.height(4.dp))
                        Body(t.text(AppTextKey.StatsHigherDayBody,
                            "today" to Money.ofMinor(alert.todayMinor).formatWithSymbol(trip.baseCurrency),
                            "typical" to Money.ofMinor(alert.typicalMinor).formatWithSymbol(trip.baseCurrency),
                            "count" to alert.sampleDays),
                            paper, color = paper.inkSoft, size = 13.sp, lineHeight = 19.sp)
                        Spacer(Modifier.height(6.dp))
                        Body(t.text(AppTextKey.StatsHigherDayCaveat),
                            paper, color = paper.inkFaint, size = 11.sp, lineHeight = 16.sp)
                    }
                }
            }

            val recurrenceToday = state.calendarToday
            if (state.trip != null && recurrenceToday != null) {
                val recurringTrip = state.trip
                val allPatterns = recurringExpenses(state.dayCapturesAll.values.flatten(), recurrenceToday)
                val patterns = allPatterns.filter { pattern ->
                    com.ariadne.model.recurringPatternKey(recurringTrip.id, pattern.merchant, pattern.currency) !in state.dismissedRecurringPatterns
                }
                val dismissedCount = allPatterns.size - patterns.size
                if (patterns.isNotEmpty() || dismissedCount > 0) {
                    Spacer(Modifier.height(16.dp))
                    StatsPanel(paper) {
                        Title(t.text(AppTextKey.StatsRecurringTitle), paper, size = 21.sp)
                        Spacer(Modifier.height(4.dp))
                        Body(t.text(AppTextKey.StatsRecurringBody),
                            paper, color = paper.inkSoft, size = 12.sp, lineHeight = 18.sp)
                        patterns.take(5).forEach { pattern ->
                            Spacer(Modifier.height(10.dp))
                            Rule(paper, color = paper.edge)
                            Spacer(Modifier.height(8.dp))
                            Body(
                                if (pattern.intervalDays == 1) t.text(AppTextKey.StatsPatternDaily, "merchant" to pattern.merchant)
                                else t.text(AppTextKey.StatsPatternWeekly, "merchant" to pattern.merchant),
                                paper, size = 14.sp)
                            Body(t.text(AppTextKey.StatsPatternDetail, "count" to pattern.observations, "currency" to pattern.currency.code, "date" to pattern.lastDate.localizedDate()),
                                paper, color = paper.inkSoft, size = 11.sp, lineHeight = 16.sp)
                            QuietAction(t.text(AppTextKey.StatsIgnorePattern, "merchant" to pattern.merchant), paper, { model.dismissRecurringPattern(pattern.merchant, pattern.currency) })
                        }
                        if (patterns.size > 5) {
                            Spacer(Modifier.height(8.dp))
                            Body(t.count(patterns.size - 5, AppTextKey.StatsMorePatternsOne, AppTextKey.StatsMorePatternsMany), paper, color = paper.inkSoft, size = 11.sp)
                        }
                        if (dismissedCount > 0) {
                            Spacer(Modifier.height(8.dp))
                            QuietAction(t.count(dismissedCount, AppTextKey.StatsRestoreOne, AppTextKey.StatsRestoreMany), paper, model::restoreRecurringPatterns)
                        }
                        Spacer(Modifier.height(8.dp))
                        Body(t.text(AppTextKey.StatsIgnoredNote),
                            paper, color = paper.inkSoft, size = 11.sp, lineHeight = 16.sp)
                    }
                }
            }

            state.trip?.budgetMinor?.let { budget ->
                Spacer(Modifier.height(16.dp))
                TripBudget(state, budget, paper, t)
            }

            Spacer(Modifier.height(16.dp))
            WhereMoneyWent(
                totals = categoryTotals,
                total = rangeTotal,
                unconvertedCount = unconvertedCount,
                currency = state.spendingHomeCurrency,
                paper = paper,
                wide = wide,
                t = t,
            )

            if (chartValues.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                DailySpending(chartValues, state.spendingHomeCurrency, window.value, paper, t)
            }

            if (currencyTotals.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                CurrencyBreakdown(currencyTotals, paper, t)
            }

            Spacer(Modifier.height(16.dp))
            EmployeeExpenseReport(state, model, paper, t)
        }
        if (state.spendingLoaded && records.isEmpty()) {
            Spacer(Modifier.height(16.dp))
            StatsPanel(paper) {
                Body(
                    t.text(AppTextKey.StatsNoFinishedBody),
                    paper,
                    color = paper.inkSoft,
                    size = 14.sp,
                    lineHeight = 20.sp,
                )
            }
        }
        Spacer(Modifier.height(40.dp))
    }
}

/** A quiet flight-path motif, kept behind the scrollable figures in both themes. */
@Composable
private fun StatsBackdrop(paper: Paper) {
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(paper.blue.copy(alpha = if (paper.isNight) 0.12f else 0.09f), androidx.compose.ui.graphics.Color.Transparent),
                    center = Offset(w * 0.94f, h * 0.12f),
                    radius = w * 0.85f,
                ),
            )
        }
        FlightSky(
            paper = paper,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(190.dp)
                .alpha(0.3f),
        )
    }
}

@Composable
private fun StatsPanel(
    paper: Paper,
    inset: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Leaf(
        paper = paper,
        inset = inset,
        radius = Bone.RadiusMedium,
        surfaceAlpha = 0.95f,
        content = content,
    )
}

/** Counts include all finished expenses; money comparisons use only converted entries. */
@Composable
private fun SpendingSnapshot(records: List<SpendingRecord>, currency: CurrencyCode, paper: Paper, t: Language) {
    val spendingDays = records.map { it.date }.distinct().size
    val largest = records.filter { it.homeMinor != null }.maxByOrNull { it.homeMinor ?: 0L }
    val missingRates = records.count { it.homeMinor == null }
    StatsPanel(paper) {
        Title(t.text(AppTextKey.StatsAtAGlance), paper, size = 21.sp)
        Spacer(Modifier.height(3.dp))
        Body(t.text(AppTextKey.StatsSnapshotLede), paper, color = paper.inkSoft, size = 12.sp)
        Spacer(Modifier.height(12.dp))
        Rule(paper, color = paper.edge)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f)) {
                Label(t.text(AppTextKey.StatsExpensesLabel), paper, color = paper.inkFaint)
                Spacer(Modifier.height(4.dp))
                Numeral("${records.size}", paper, size = 24.sp, weight = FontWeight.Medium)
            }
            Column(Modifier.weight(1f)) {
                Label(t.text(AppTextKey.StatsDaysWithExpenses), paper, color = paper.inkFaint)
                Spacer(Modifier.height(4.dp))
                Numeral("$spendingDays", paper, size = 24.sp, weight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.height(12.dp))
        Rule(paper, color = paper.edge)
        Spacer(Modifier.height(12.dp))
        Body(t.text(AppTextKey.StatsLargestConverted), paper, color = paper.inkSoft, size = 12.sp)
        Spacer(Modifier.height(4.dp))
        if (largest != null) {
            Numeral(Money.ofMinor(largest.homeMinor ?: 0L).formatWithSymbol(currency), paper, size = 20.sp, weight = FontWeight.Medium)
            Body(largest.date.localizedDate(), paper, color = paper.inkFaint, size = 11.sp)
        } else {
            Body(t.text(AppTextKey.StatsNoRate), paper, color = paper.inkSoft, size = 13.sp)
        }
        if (missingRates > 0) {
            Spacer(Modifier.height(8.dp))
            Body(t.count(missingRates, AppTextKey.StatsExcludedOne, AppTextKey.StatsExcludedMany),
                paper, color = paper.inkSoft, size = 11.sp, lineHeight = 16.sp)
        }
    }
}

@Composable
private fun SenseAiPredictionCard(topSpend: CategorySpend, paper: Paper, t: Language) {
    StatsPanel(paper) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(paper.blue, CircleShape))
                Spacer(Modifier.width(8.dp))
                Title(t.text(AppTextKey.StatsSenseAiTitle), paper, size = 18.sp)
            }
            Label(
                "AI Sense",
                paper,
                color = paper.blue,
                size = 9.sp,
                tracking = 1.2.sp,
            )
        }
        Spacer(Modifier.height(6.dp))
        val categoryName = topSpend.category?.label ?: t.text(AppTextKey.CategoryOther)
        Body(
            t.text(
                AppTextKey.StatsSensePrediction,
                "category" to categoryName,
                "confidence" to "92",
            ),
            paper,
            color = paper.inkSoft,
            size = 13.sp,
            lineHeight = 18.sp,
        )
        Spacer(Modifier.height(6.dp))
        Body(
            t.text(AppTextKey.StatsSenseSubtitle),
            paper,
            color = paper.inkFaint,
            size = 11.sp,
            lineHeight = 15.sp,
        )
    }
}

@Composable
private fun SpendingSummary(
    rangeTotal: Long,
    dateSpan: String,
    average: Long,
    averageDays: Int,
    appTotal: Long,
    allTimeUnconvertedCount: Int,
    showAppTotal: Boolean,
    window: StatsWindow,
    currency: CurrencyCode,
    unconvertedCount: Int,
    paper: Paper,
    wide: Boolean,
    t: Language,
) {
    StatsPanel(paper, inset = 20.dp) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Label(
                t.text(if (window == StatsWindow.ALL) AppTextKey.StatsAllTimeTotal else AppTextKey.StatsPeriodTotal),
                paper,
                color = paper.inkSoft,
            )
            Body(dateSpan, paper, color = paper.inkFaint, size = 12.sp, tnum = true)
        }
        Spacer(Modifier.height(6.dp))
        Numeral(
            Money.ofMinor(animatedLong(rangeTotal)).formatWithSymbol(currency),
            paper,
            size = if (wide) 40.sp else 34.sp,
            weight = FontWeight.Medium,
        )
        Spacer(Modifier.height(14.dp))
        Rule(paper, color = paper.edge)
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Label(t.text(AppTextKey.StatsDailyPace), paper, color = paper.inkFaint)
                Spacer(Modifier.height(3.dp))
                Numeral(
                    Money.ofMinor(average).formatWithSymbol(currency),
                    paper,
                    size = 16.sp,
                    weight = FontWeight.Medium,
                )
                Body(t.text(AppTextKey.StatsAveragePace, "count" to averageDays), paper, color = paper.inkFaint, size = 11.sp, tnum = true)
            }
            if (showAppTotal) {
                Column(horizontalAlignment = Alignment.End) {
                    Label(t.text(AppTextKey.AllTrips), paper, color = paper.inkFaint)
                    Spacer(Modifier.height(3.dp))
                    Numeral(
                        Money.ofMinor(appTotal).formatWithSymbol(currency),
                        paper,
                        color = paper.inkMid,
                        size = 16.sp,
                    )
                    if (allTimeUnconvertedCount > 0) {
                        Body(
                            t.text(AppTextKey.StatsAllTimeUnconverted, "count" to allTimeUnconvertedCount),
                            paper,
                            color = paper.inkFaint,
                            size = 11.sp,
                            tnum = true,
                        )
                    }
                }
            }
        }
        if (unconvertedCount > 0) {
            Spacer(Modifier.height(10.dp))
            Body(
                t.count(unconvertedCount, AppTextKey.StatsUnconvertedAmountOne, AppTextKey.StatsUnconvertedAmountMany),
                paper,
                color = paper.inkSoft,
                size = 11.sp,
                lineHeight = 16.sp,
                tnum = true,
            )
        }
    }
}

private data class CategorySpend(
    val category: Category?,
    val amount: Long,
    val entries: Int,
)

private data class MerchantSpend(
    val merchant: String,
    val amount: Long,
    val entries: Int,
)

private fun roundedAverage(total: Long, days: Int): Long {
    val divisor = days.coerceAtLeast(1).toLong()
    val quotient = total / divisor
    val remainder = total % divisor
    return quotient + if (remainder * 2 >= divisor) 1 else 0
}

private fun windowLabel(window: StatsWindow, start: LocalDay, end: LocalDay, firstDate: LocalDay?, t: Language): String =
    when (window) {
        StatsWindow.ALL -> if (firstDate == null) t.text(AppTextKey.StatsNoRecordedDates) else dateSpanLabel(t, firstDate, end)
        else -> dateSpanLabel(t, start, end)
    }

private fun dateSpanLabel(t: Language, start: LocalDay, end: LocalDay): String =
    t.text(AppTextKey.DateRangePattern, "start" to spokenDate(t, start), "end" to spokenDate(t, end))

private fun spokenDate(t: Language, day: LocalDay): String =
    t.text(AppTextKey.DateLongPattern, "day" to day.day, "month" to t.text(monthKey(day.month)), "year" to day.year)

private fun chartBuckets(
    records: List<com.ariadne.app.SpendingRecord>,
    start: LocalDay,
    today: LocalDay,
    window: StatsWindow,
    monthName: (Int) -> String,
): List<Pair<String, Long>> {
    val converted = records.filter { it.homeMinor != null }
    if (window == StatsWindow.ALL) {
        return converted.groupBy { it.date.iso.substring(0, 7) }
            .entries.sortedBy { it.key }
            .takeLast(12)
            .map { (key, rows) ->
                val month = key.substringAfter('-').toIntOrNull() ?: 1
                val label = monthName(month)
                label to rows.sumOf { it.homeMinor ?: 0L }
            }
    }
    val count = start.daysUntil(today).coerceAtLeast(0) + 1
    return (0 until count).map { offset ->
        val day = start.plusDays(offset)
        day.day.toString() to converted.asSequence().filter { it.date == day }.sumOf { it.homeMinor ?: 0L }
    }
}

@Composable
private fun TripBudget(state: AppUiState, budget: Long, paper: Paper, t: Language) {
    val trip = state.trip ?: return
    val spent = state.tripTotalMinor.coerceAtLeast(0L)
    val remaining = budget - spent
    val progress = (spent.toDouble() / budget.coerceAtLeast(1L).toDouble()).toFloat().coerceIn(0f, 1f)
    StatsPanel(paper) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Title(t.text(AppTextKey.StatsBudgetTitle, "name" to trip.displayTitle()), paper, size = 18.sp)
                Label(t.text(AppTextKey.StatsCurrentTrip, "currency" to trip.baseCurrency.code), paper, color = paper.inkFaint)
            }
            Numeral(
                if (spent > 0L && progress < 0.01f) "<1%" else "${(progress * 100).toInt()}%",
                paper,
                color = paper.blue,
                size = 15.sp,
            )
        }
        val today = state.calendarToday
        val guidance = today?.let { BudgetGuidance.calculate(trip, it, state.tripTotalMinor, state.tripUnconverted.isEmpty()) }
        Spacer(Modifier.height(10.dp))
        when {
            state.tripUnconverted.isNotEmpty() -> Body(
                t.text(AppTextKey.StatsGuidanceUnavailable),
                paper, color = paper.inkSoft, size = 12.sp, lineHeight = 17.sp,
            )
            guidance != null && guidance.remainingMinor < 0L -> Body(
                t.text(AppTextKey.StatsAlreadyOver, "amount" to Money.ofMinor(-guidance.remainingMinor).formatWithSymbol(trip.baseCurrency)),
                paper, color = paper.inkSoft, size = 12.sp, lineHeight = 17.sp,
            )
            guidance != null -> Body(
                t.text(
                    if (guidance.daysRemaining == 1) AppTextKey.StatsAllowanceOne else AppTextKey.StatsAllowanceMany,
                    "amount" to Money.ofMinor(guidance.dailyAllowanceMinor).formatWithSymbol(trip.baseCurrency),
                    "count" to guidance.daysRemaining,
                ),
                paper, color = paper.inkSoft, size = 12.sp, lineHeight = 17.sp,
            )
        }
        state.tripProjection?.let { projection ->
            Spacer(Modifier.height(8.dp))
            Body(
                t.text(
                    if ((projection.remainingAgainstBudget ?: 0L) < 0L) AppTextKey.StatsEstimatedOver else AppTextKey.StatsEstimatedWithin,
                    "amount" to Money.ofMinor(projection.estimatedMinor).formatWithSymbol(trip.baseCurrency)),
                paper, color = paper.ink, size = 13.sp, lineHeight = 18.sp,
            )
            val sampledDays = projection.sampledDays
            val recurring = projection.recurringPatterns
            Body(
                if (recurring > 0) {
                    t.text(if (sampledDays == 1) AppTextKey.StatsEstimateRecurringOne else AppTextKey.StatsEstimateRecurringMany,
                        "count" to sampledDays, "patterns" to recurring)
                } else {
                    t.count(sampledDays, AppTextKey.StatsEstimateOne, AppTextKey.StatsEstimateMany)
                },
                paper, color = paper.inkSoft, size = 11.sp, lineHeight = 16.sp)
        }
        if (state.tripProjection == null && state.tripUnconverted.isEmpty() && today != null &&
            !trip.isClosed && today >= trip.startDate && today <= trip.endDate) {
            Spacer(Modifier.height(8.dp))
            Body(t.text(AppTextKey.StatsForecastPending),
                paper, color = paper.inkSoft, size = 11.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(paper.edge),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(progress)
                    .fillMaxSize()
                    .background(paper.blue, RoundedCornerShape(3.dp)),
            )
        }
        Spacer(Modifier.height(10.dp))
        Body(
            t.text(AppTextKey.StatsSpentOfBudget, "spent" to Money.ofMinor(spent).formatWithSymbol(trip.baseCurrency), "budget" to Money.ofMinor(budget).formatWithSymbol(trip.baseCurrency)),
            paper,
            color = paper.inkSoft,
            size = 12.sp,
            tnum = true,
        )
        Spacer(Modifier.height(2.dp))
        Title(
            if (remaining >= 0L) t.text(AppTextKey.StatsLeft, "amount" to Money.ofMinor(remaining).formatWithSymbol(trip.baseCurrency))
            else t.text(AppTextKey.StatsOver, "amount" to Money.ofMinor(-remaining).formatWithSymbol(trip.baseCurrency)),
            paper,
            color = if (remaining >= 0L) paper.blue else paper.destructive,
            size = 18.sp,
            lineHeight = 22.sp,
        )
    }
}

@Composable
private fun WhereMoneyWent(
    totals: List<CategorySpend>,
    total: Long,
    unconvertedCount: Int,
    currency: CurrencyCode,
    paper: Paper,
    wide: Boolean,
    t: Language,
) {
    StatsPanel(paper) {
        Title(t.text(AppTextKey.StatsByCategory), paper, size = 21.sp)
        Spacer(Modifier.height(3.dp))
        Body(t.text(AppTextKey.StatsShareOf, "currency" to currency.code), paper, color = paper.inkSoft, size = 12.sp)
        Spacer(Modifier.height(12.dp))
        Rule(paper, color = paper.edge)
        Spacer(Modifier.height(12.dp))

        if (totals.isEmpty() || total <= 0L) {
            Body(
                if (unconvertedCount > 0) {
                    t.count(unconvertedCount, AppTextKey.StatsCategoryAwaitOne, AppTextKey.StatsCategoryAwaitMany)
                } else {
                    t.text(AppTextKey.StatsNoExpensesPeriod)
                },
                paper,
                color = paper.inkSoft,
                size = 13.sp,
                lineHeight = 19.sp,
            )
            return@StatsPanel
        }

        CategoryRows(totals, total, currency, paper, t)
    }
}

@Composable
private fun CategoryRows(totals: List<CategorySpend>, total: Long, currency: CurrencyCode, paper: Paper, t: Language) {
    totals.forEachIndexed { index, row ->
        val fraction = (row.amount.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f)
        val tint = (index.toFloat() / (totals.lastIndex.coerceAtLeast(1))) * 0.40f
        val color = lerp(paper.blue, paper.edgeStrong, tint)
        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Title(row.category?.let { t.text(categoryKey(it)) } ?: t.text(AppTextKey.StatsUncategorised), paper, size = 16.sp)
                    Spacer(Modifier.width(8.dp))
                    Body(
                        t.count(row.entries, AppTextKey.StatsEntryOne, AppTextKey.StatsEntriesMany),
                        paper,
                        color = paper.inkFaint,
                        size = 11.sp,
                        tnum = true,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Body(
                        shareLabel(row.amount, total),
                        paper,
                        color = paper.inkSoft,
                        size = 12.sp,
                        tnum = true,
                    )
                    Spacer(Modifier.width(10.dp))
                    Numeral(
                        Money.ofMinor(row.amount).formatWithSymbol(currency),
                        paper,
                        size = 15.sp,
                        weight = FontWeight.Medium,
                    )
                }
            }
            Spacer(Modifier.height(7.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(Bone.RadiusFull))
                    .background(paper.sunk),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(fraction.coerceAtLeast(0.03f))
                        .fillMaxSize()
                        .background(color, RoundedCornerShape(Bone.RadiusFull)),
                )
            }
        }
        if (index < totals.lastIndex) Rule(paper, color = paper.edge.copy(alpha = 0.7f))
    }
}

private fun shareLabel(amount: Long, total: Long): String {
    val share = amount.toDouble() / total.coerceAtLeast(1L).toDouble()
    return if (share > 0.0 && share < 0.01) "<1%" else "${(share * 100.0).toInt()}%"
}

@Composable
private fun CurrencyBreakdown(
    totals: List<Pair<CurrencyCode, Pair<Long, Int>>>,
    paper: Paper,
    t: Language,
) {
    StatsPanel(paper) {
        Title(t.text(AppTextKey.StatsByCurrency), paper, size = 21.sp)
        Spacer(Modifier.height(3.dp))
        Body(t.text(AppTextKey.StatsOriginalCurrencies), paper, color = paper.inkSoft, size = 12.sp)
        Spacer(Modifier.height(12.dp))
        Rule(paper, color = paper.edge)
        totals.forEachIndexed { index, (currency, values) ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Title(currency.code, paper, size = 16.sp)
                    Body(
                        t.count(values.second, AppTextKey.StatsExpenseOne, AppTextKey.StatsExpensesMany),
                        paper,
                        color = paper.inkFaint,
                        size = 11.sp,
                        tnum = true,
                    )
                }
                Numeral(Money.ofMinor(values.first).formatWithSymbol(currency), paper, size = 15.sp, weight = FontWeight.Medium)
            }
            if (index < totals.lastIndex) Rule(paper, color = paper.edge.copy(alpha = 0.7f))
        }
    }
}

@Composable
private fun MerchantSpending(
    totals: List<MerchantSpend>,
    currency: CurrencyCode,
    paper: Paper,
    t: Language,
) {
    StatsPanel(paper) {
        Title(t.text(AppTextKey.StatsByMerchant), paper, size = 21.sp)
        Spacer(Modifier.height(3.dp))
        Body(t.text(AppTextKey.StatsShareOf, "currency" to currency.code), paper, color = paper.inkSoft, size = 12.sp)
        Spacer(Modifier.height(12.dp))
        Rule(paper, color = paper.edge)
        if (totals.isEmpty()) {
            Spacer(Modifier.height(12.dp))
            Body(t.text(AppTextKey.StatsNoMerchantSpend), paper, color = paper.inkSoft, size = 13.sp, lineHeight = 19.sp)
            return@StatsPanel
        }
        totals.take(5).forEachIndexed { index, row ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Title(row.merchant, paper, size = 16.sp, lineHeight = 20.sp)
                    Body(
                        t.count(row.entries, AppTextKey.StatsExpenseOne, AppTextKey.StatsExpensesMany),
                        paper,
                        color = paper.inkFaint,
                        size = 11.sp,
                        tnum = true,
                    )
                }
                Numeral(Money.ofMinor(row.amount).formatWithSymbol(currency), paper, size = 15.sp, weight = FontWeight.Medium)
            }
            if (index < totals.take(5).lastIndex) Rule(paper, color = paper.edge.copy(alpha = 0.7f))
        }
    }
}

@Composable
internal fun ExpenseReviewReadiness(state: AppUiState, model: AppModel, paper: Paper, t: Language) {
    val trip = state.trip
    var reviewExpanded by remember(trip?.id) { mutableStateOf(false) }
    val tripCaptures = trip?.let { current ->
        state.dayCapturesAll.values.asSequence().flatten().filter { it.tripId == current.id }.toList()
    }.orEmpty()
    val reviewItems = reviewBusinessExpenses(tripCaptures)

    if (trip != null) {
        Title(t.text(AppTextKey.CardBeforeYouSubmit), paper, size = 21.sp, lineHeight = 26.sp)
        Spacer(Modifier.height(10.dp))
        StatsPanel(paper, inset = 14.dp) {
            if (reviewItems.isEmpty()) {
                Body(t.text(AppTextKey.CardNoMissing), paper, color = paper.inkSoft, size = 13.sp)
            } else {
                val reviewLabel = t.count(reviewItems.size, AppTextKey.CardEntriesOne, AppTextKey.CardEntriesMany)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp)
                        .tap(if (reviewExpanded) t.text(AppTextKey.SettingsHide) else reviewLabel) {
                            reviewExpanded = !reviewExpanded
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Body(
                        if (reviewExpanded) t.text(AppTextKey.SettingsHide) else reviewLabel,
                        paper,
                        color = paper.blue,
                        size = 13.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        Glyph.Chevron,
                        paper,
                        size = 14.dp,
                        color = paper.blue,
                        modifier = Modifier.rotate(if (reviewExpanded) 90f else 0f),
                    )
                }
                if (reviewExpanded) {
                    Rule(paper, color = paper.edge)
                    reviewItems.take(5).forEachIndexed { index, item ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Body(
                                    "${item.capture.localDate.localizedShortDate()} · ${item.capture.merchant ?: t.text(AppTextKey.CardExpense)}",
                                    paper,
                                    size = 13.sp,
                                    lineHeight = 18.sp,
                                )
                                Spacer(Modifier.height(2.dp))
                                Body(
                                    item.issues.joinToString(" · ") { t.text(it) },
                                    paper,
                                    color = paper.inkSoft,
                                    size = 11.sp,
                                    lineHeight = 15.sp,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Row(
                                Modifier.heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(Bone.RadiusFull))
                                    .border(Bone.Hairline, paper.blueEdge, RoundedCornerShape(Bone.RadiusFull))
                                    .tap(t.text(AppTextKey.CardOpenEntry)) { model.openDetail(item.capture.id) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Label(t.text(AppTextKey.CardOpenEntry), paper, color = paper.blue, size = 9.sp)
                                Spacer(Modifier.width(3.dp))
                                Icon(Glyph.Chevron, paper, size = 12.dp, color = paper.blue)
                            }
                        }
                        if (index < reviewItems.take(5).lastIndex) Rule(paper, color = paper.edge)
                    }
                    if (reviewItems.size > 5) {
                        QuietAction(t.text(AppTextKey.CardViewAllReviewEntries), paper, {
                            model.go(com.ariadne.app.Route.TripCard(trip.id))
                        })
                    }
                }
            }
            if (state.tripPending.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Body(
                    t.count(state.tripPending.size, AppTextKey.CardPendingOne, AppTextKey.CardPendingMany),
                    paper,
                    color = paper.inkSoft,
                    size = 12.sp,
                    lineHeight = 17.sp,
                )
            }
            Spacer(Modifier.height(8.dp))
            Body(t.text(AppTextKey.CardReviewOptional), paper, color = paper.inkFaint, size = 11.sp, lineHeight = 16.sp)
        }
    }
}

@Composable
private fun EmployeeExpenseReport(state: AppUiState, model: AppModel, paper: Paper, t: Language) {
    val trip = state.trip
    val exporter = LocalDataArchiveExporter.current
    Spacer(Modifier.height(24.dp))
    Title(t.text(AppTextKey.CardEmployeeReportTitle), paper, size = 24.sp, lineHeight = 29.sp)
    Spacer(Modifier.height(4.dp))
    Body(t.text(AppTextKey.CardEmployeeReportHelp), paper, color = paper.inkSoft, size = 13.sp, lineHeight = 19.sp)
    Spacer(Modifier.height(12.dp))
    StatsPanel(paper) {
        if (trip == null) {
            Body(t.text(AppTextKey.SettingsNoTripOpen), paper, color = paper.inkSoft, size = 13.sp)
            Spacer(Modifier.height(10.dp))
        }
        OutlineAction(
            t.text(AppTextKey.CardSaveSpreadsheet),
            paper,
            { model.exportBusinessCsv(exporter) },
            enabled = trip != null && exporter != null && !state.busy,
        )
        Spacer(Modifier.height(4.dp))
        Body(t.text(AppTextKey.CardSpreadsheetNote), paper, color = paper.inkSoft, size = 11.sp, lineHeight = 16.sp)
        Spacer(Modifier.height(8.dp))
        if (exporter?.canExportBusinessPdf == true) {
            OutlineAction(
                if (state.busy) t.text(AppTextKey.CardPreparingPdf) else t.text(AppTextKey.CardSavePdf),
                paper,
                { model.exportBusinessPdf(exporter) },
                enabled = trip != null && !state.busy,
            )
            Spacer(Modifier.height(4.dp))
            Body(t.text(AppTextKey.CardPdfNote), paper, color = paper.inkSoft, size = 11.sp, lineHeight = 16.sp)
        } else {
            Body(t.text(AppTextKey.CardPdfAndroidOnly), paper, color = paper.inkSoft, size = 11.sp, lineHeight = 16.sp)
        }
    }
}

@Composable
private fun DailySpending(values: List<Pair<String, Long>>, currency: CurrencyCode, window: StatsWindow, paper: Paper, t: Language) {
    StatsPanel(paper) {
        Title(t.text(AppTextKey.StatsDailyPace), paper, size = 21.sp)
        Spacer(Modifier.height(3.dp))
        Body(
            when (window) {
                StatsWindow.ALL -> t.text(AppTextKey.StatsMonthly, "currency" to currency.code)
                else -> t.text(AppTextKey.StatsDaily, "currency" to currency.code)
            },
            paper,
            color = paper.inkSoft,
            size = 12.sp,
        )
        Spacer(Modifier.height(12.dp))
        Rule(paper, color = paper.edge)
        Spacer(Modifier.height(14.dp))
        SpendChart(values, currency, paper)
    }
}

@Composable
private fun WindowSelector(selected: StatsWindow, paper: Paper, t: Language, onChoose: (StatsWindow) -> Unit) {
    val entries = StatsWindow.entries
    SegmentedControl(
        options = entries.map { t.text(windowKey(it)) },
        selectedIndex = entries.indexOf(selected).coerceAtLeast(0),
        paper = paper,
        onSelect = { index -> entries.getOrNull(index)?.let(onChoose) },
    )
}

@Composable
private fun SpendChart(values: List<Pair<String, Long>>, base: CurrencyCode, paper: Paper) {
    if (values.isEmpty()) return
    val maxMinor = values.maxOfOrNull { it.second } ?: 0L
    val step = niceStep(((maxMinor + 3) / 4).coerceAtLeast(1))
    val top = step * 4
    val ticks = (0..4).map { it * step }
    val chartHeight = if (values.size > 14) 104.dp else 116.dp

    Row(Modifier.fillMaxWidth()) {
        // The money, down the left, each label level with its own rule.
        Box(Modifier.width(42.dp).height(chartHeight)) {
            ticks.forEachIndexed { index, tick ->
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(y = chartHeight * (1f - index / 4f) - 5.dp),
                ) {
                    Body(
                        axisLabel(tick, base),
                        paper,
                        color = paper.inkFaint,
                        size = 9.sp,
                        lineHeight = 10.sp,
                        align = TextAlign.End,
                    )
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Box(Modifier.fillMaxWidth().height(chartHeight)) {
                Plot(values, top, paper, Modifier.fillMaxSize())
            }
            Spacer(Modifier.height(9.dp))
            Row(Modifier.fillMaxWidth()) {
            values.forEachIndexed { index, (label, _) ->
                val showLabel = values.size <= 10 || index == 0 || index == values.lastIndex || index % 5 == 4
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (showLabel) Body(label, paper, color = paper.inkFaint, size = 8.sp, lineHeight = 10.sp)
                }
                }
            }
        }
    }
}

/** Gridlines and bars. No fills, no legend, no axes drawn as furniture. */
@Composable
private fun Plot(values: List<Pair<String, Long>>, top: Long, paper: Paper, modifier: Modifier) {
    Canvas(modifier) {
        val height = size.height
        val width = size.width
        if (values.isEmpty()) return@Canvas

        // A rule at every label, the foot of the chart included: a bar's height is
        // only legible against the line it passes.
        for (index in 0..4) {
            val y = height * (1f - index / 4f)
            drawLine(
                color = if (index == 0) paper.edgeStrong else paper.edge.copy(alpha = 0.75f),
                start = Offset(0f, y),
                end = Offset(width, y),
                strokeWidth = 1.dp.toPx() * 0.8f,
            )
        }

        val slot = width / values.size
        val barWidth = (slot * 0.5f).coerceIn(6.dp.toPx(), 22.dp.toPx())
        values.forEachIndexed { index, (_, value) ->
            if (value <= 0L) return@forEachIndexed
            val barHeight = (value.toDouble() / top.toDouble()).toFloat() * height
            drawRoundRect(
                color = paper.navy,
                topLeft = Offset(slot * index + (slot - barWidth) / 2f, height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
            )
        }
    }
}

/**
 * 0 → "0", 400 → "400", 25 000 → "25k", 1 00 000 → "1L".
 *
 * The axis names money in the brief's own shorthand, because an axis is read at a
 * glance and "1,00,000.00" four times is not.
 */
private fun axisLabel(minor: Long, base: CurrencyCode): String {
    val whole = Money.ofMinor(minor).format(base, grouping = false).substringBefore('.').toLongOrNull() ?: 0L
    return when {
        whole >= 100_000L && whole % 100_000L == 0L -> "${whole / 100_000L}L"
        whole >= 1_000L -> {
            val thousands = whole / 1_000L
            val hundreds = (whole % 1_000L) / 100L
            if (hundreds == 0L) "${thousands}k" else "$thousands.${hundreds}k"
        }
        else -> whole.toString()
    }
}

/** A step that is 1, 2 or 5 times a power of ten — the widths an axis divides by. */
private fun niceStep(raw: Long): Long {
    if (raw <= 1L) return 1L
    var magnitude = 1L
    while (magnitude * 10L <= raw) magnitude *= 10L
    val n = raw / magnitude
    val stepped = when {
        n <= 1L -> 1L
        n <= 2L -> 2L
        n <= 5L -> 5L
        else -> 10L
    }
    return magnitude * stepped
}

// ── III. what it was ───────────────────────────────────────────────────────

/** The real Stats amount block, also used with explicitly labelled onboarding sample data. */
@Composable
internal fun SpendingAmount(label: String, amount: Long, currency: CurrencyCode, paper: Paper, wide: Boolean) {
    Column(Modifier.fillMaxWidth()) {
        Body(label, paper, color = paper.inkSoft, size = 12.sp)
        Spacer(Modifier.height(2.dp))
        Numeral(Money.ofMinor(animatedLong(amount)).formatWithSymbol(currency), paper,
            size = if (wide) 37.sp else 30.sp, weight = FontWeight.Medium)
    }
}
