package com.ariadne.app.ui.pages

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.StatsWindow
import com.ariadne.app.AppModel
import com.ariadne.app.AppUiState
import com.ariadne.app.displayTitle
import com.ariadne.app.humanDate
import com.ariadne.design.Bone
import com.ariadne.design.Body
import com.ariadne.design.Label
import com.ariadne.design.Numeral
import com.ariadne.design.Paper
import com.ariadne.design.RailFigure
import com.ariadne.design.Rule
import com.ariadne.design.Title
import com.ariadne.design.animatedLong
import com.ariadne.design.tap
import com.ariadne.model.Category
import com.ariadne.model.CurrencyCode
import com.ariadne.model.LocalDay
import com.ariadne.model.Money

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
    val currencyTotals = inRange.groupBy { it.sourceCurrency }
        .map { (currency, rows) ->
            currency to Pair(rows.sumOf { it.sourceMinor }, rows.size)
        }
        .sortedByDescending { it.second.first }
    val chartValues = chartBuckets(inRange, start, today, window.value)

    TabPage(
        paper,
        wide,
        railDocked = state.railDocked,
        onToggleRail = { model.toggleRail() },
        rail = {
            RailFigure(
                "all trips",
                Money.ofMinor(appTotal).formatWithSymbol(state.spendingHomeCurrency),
                paper,
                16.sp,
            )
            Spacer(Modifier.height(26.dp))
            RailFigure("entries", "${records.size}", paper, 26.sp)
            Spacer(Modifier.height(26.dp))
            Label(state.spendingHomeCurrency.code, paper, color = paper.inkFaint, size = 9.sp, tracking = 1.2.sp)
        },
    ) {
        Spacer(Modifier.height(if (wide) 8.dp else 2.dp))
        Title("Spending", paper, size = if (wide) 46.sp else 38.sp, italic = true)
        Spacer(Modifier.height(4.dp))
        Body(
            "Across all trips · ${state.spendingHomeCurrency.code}",
            paper,
            color = paper.inkSoft,
            size = 12.sp,
            lineHeight = 17.sp,
        )
        Spacer(Modifier.height(14.dp))
        Rule(paper, color = paper.edgeStrong)
        Spacer(Modifier.height(12.dp))
        WindowSelector(window.value, paper) { window.value = it }
        Spacer(Modifier.height(10.dp))
        Body(windowLabel(window.value, start, today, firstDate), paper, color = paper.inkFaint, size = 12.sp)
        Spacer(Modifier.height(24.dp))
        if (!state.spendingLoaded) {
            Body("Loading your spending…", paper, color = paper.inkSoft, size = 13.sp)
        } else {
            SpendingSummary(
                rangeTotal = rangeTotal,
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
            )

            state.trip?.budgetMinor?.let { budget ->
                Spacer(Modifier.height(20.dp))
                TripBudget(state, budget, paper)
            }

            Spacer(Modifier.height(24.dp))
            WhereMoneyWent(
                totals = categoryTotals,
                total = rangeTotal,
                unconvertedCount = unconvertedCount,
                currency = state.spendingHomeCurrency,
                paper = paper,
                wide = wide,
            )

            if (currencyTotals.isNotEmpty()) {
                Spacer(Modifier.height(32.dp))
                CurrencyBreakdown(currencyTotals, paper)
            }

            if (chartValues.isNotEmpty()) {
                Spacer(Modifier.height(32.dp))
                DailySpending(chartValues, state.spendingHomeCurrency, window.value, paper)
            }
        }
        if (state.spendingLoaded && records.isEmpty()) {
            Spacer(Modifier.height(22.dp))
            Rule(paper, color = paper.edge)
            Spacer(Modifier.height(14.dp))
            Body(
                "No finished expenses yet. Confirm an expense and it will appear here.",
                paper,
                color = paper.inkSoft,
                size = 14.sp,
                lineHeight = 21.sp,
            )
        }
        Spacer(Modifier.height(40.dp))
    }
}

@Composable
private fun SpendingSummary(
    rangeTotal: Long,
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
) {
    Column(Modifier.fillMaxWidth()) {
        SpendingAmount(if (window == StatsWindow.ALL) "Spent across all trips" else "Spent in this period",
            rangeTotal, currency, paper, wide)
        Spacer(Modifier.height(18.dp))
        Column {
            Body("Average per day", paper, color = paper.inkFaint, size = 11.sp)
            Spacer(Modifier.height(4.dp))
            Numeral(Money.ofMinor(average).formatWithSymbol(currency), paper,
                size = if (wide) 18.sp else 15.sp, weight = FontWeight.Medium)
            Body("over $averageDays days", paper, color = paper.inkFaint, size = 9.sp)
        }
    }
    if (showAppTotal) {
        Spacer(Modifier.height(12.dp))
        Rule(paper, color = paper.edge)
        Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Body("All-time total · all trips", paper, color = paper.inkSoft, size = 12.sp)
            Numeral(Money.ofMinor(appTotal).formatWithSymbol(currency), paper, color = paper.inkMid, size = 14.sp)
        }
        if (allTimeUnconvertedCount > 0) {
            Spacer(Modifier.height(4.dp))
            Body("$allTimeUnconvertedCount couldn't be converted.", paper,
                color = paper.inkFaint, size = 10.sp)
        }
    }
    if (unconvertedCount > 0) {
        Spacer(Modifier.height(7.dp))
        Body("$unconvertedCount ${if (unconvertedCount == 1) "amount" else "amounts"} couldn't be converted and aren't included.",
            paper, color = paper.inkFaint, size = 10.sp, lineHeight = 15.sp)
    }
    Spacer(Modifier.height(14.dp))
    Rule(paper, color = paper.edgeStrong)
}

private data class CategorySpend(
    val category: Category?,
    val amount: Long,
    val entries: Int,
)

private fun roundedAverage(total: Long, days: Int): Long {
    val divisor = days.coerceAtLeast(1).toLong()
    val quotient = total / divisor
    val remainder = total % divisor
    return quotient + if (remainder * 2 >= divisor) 1 else 0
}

private fun windowLabel(window: StatsWindow, start: LocalDay, end: LocalDay, firstDate: LocalDay?): String =
    when (window) {
        StatsWindow.ALL -> if (firstDate == null) "No recorded dates" else "${spokenDate(firstDate)} – ${spokenDate(end)}"
        else -> "${spokenDate(start)} – ${spokenDate(end)}"
    }

private fun spokenDate(day: LocalDay): String =
    "${day.day} ${listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")[day.month - 1]} ${day.year}"

private fun chartBuckets(
    records: List<com.ariadne.app.SpendingRecord>,
    start: LocalDay,
    today: LocalDay,
    window: StatsWindow,
): List<Pair<String, Long>> {
    val converted = records.filter { it.homeMinor != null }
    if (window == StatsWindow.ALL) {
        return converted.groupBy { it.date.iso.substring(0, 7) }
            .entries.sortedBy { it.key }
            .takeLast(12)
            .map { (key, rows) ->
                val month = key.substringAfter('-').toIntOrNull() ?: 1
                val label = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")[(month - 1).coerceIn(0, 11)]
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
private fun TripBudget(state: AppUiState, budget: Long, paper: Paper) {
    val trip = state.trip ?: return
    val spent = state.tripTotalMinor.coerceAtLeast(0L)
    val remaining = budget - spent
    val progress = (spent.toDouble() / budget.coerceAtLeast(1L).toDouble()).toFloat().coerceIn(0f, 1f)
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Title("${trip.displayTitle()} budget", paper, size = 17.sp)
                Label("current trip · ${trip.baseCurrency.code}", paper, color = paper.inkFaint, size = 9.sp)
            }
            Numeral(
                if (spent > 0L && progress < 0.01f) "<1%" else "${(progress * 100).toInt()}%",
                paper,
                color = paper.inkMid,
                size = 14.sp,
            )
        }
        Spacer(Modifier.height(9.dp))
        Box(Modifier.fillMaxWidth().height(5.dp).background(paper.edge)) {
            Box(Modifier.fillMaxWidth(progress).fillMaxSize().background(paper.blue))
        }
        Spacer(Modifier.height(7.dp))
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Body("Spent ${Money.ofMinor(spent).formatWithSymbol(trip.baseCurrency)} of ${Money.ofMinor(budget).formatWithSymbol(trip.baseCurrency)}",
                paper, color = paper.inkSoft, size = 10.sp, tnum = true)
            Body(
                if (remaining >= 0L) "${Money.ofMinor(remaining).formatWithSymbol(trip.baseCurrency)} left"
                else "${Money.ofMinor(-remaining).formatWithSymbol(trip.baseCurrency)} over",
                paper,
                color = paper.inkMid,
                size = 10.sp,
                tnum = true,
            )
        }
        Spacer(Modifier.height(14.dp))
        Rule(paper, color = paper.edge)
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
) {
    Title("Where it went", paper, size = 23.sp)
    Spacer(Modifier.height(4.dp))
    Body("By category · ${currency.code} · selected period", paper, color = paper.inkFaint, size = 11.sp)
    Spacer(Modifier.height(12.dp))
    Rule(paper, color = paper.edge)
    Spacer(Modifier.height(12.dp))

    if (totals.isEmpty() || total <= 0L) {
        Body(
            if (unconvertedCount > 0) {
                "Category totals will appear when the $unconvertedCount unconverted ${if (unconvertedCount == 1) "expense has" else "expenses have"} a saved rate."
            } else {
                "No expenses in this period yet. Categories appear here after an expense is recorded."
            },
            paper,
            color = paper.inkSoft,
            size = 14.sp,
            lineHeight = 20.sp,
        )
        return
    }

    val leader = totals.first()
    val leadingName = leader.category?.label ?: "Uncategorised"
    val leadSentence = if (totals.size == 1 && leader.category == null) {
        "No categories chosen yet — ${Money.ofMinor(total).formatWithSymbol(currency)} is unassigned."
    } else if (totals.size == 1) {
        "All categorized spend in this range went to $leadingName: ${Money.ofMinor(leader.amount).formatWithSymbol(currency)}."
    } else {
        "$leadingName led at ${Money.ofMinor(leader.amount).formatWithSymbol(currency)} (${shareLabel(leader.amount, total)} of this period)."
    }
    Body(leadSentence, paper, color = paper.inkSoft, size = 13.sp, lineHeight = 18.sp)
    Spacer(Modifier.height(5.dp))
    val splitExplanation = buildString {
        append(
            when {
                totals.size >= 2 -> "Segment size shows each category's share of spending."
                leader.category == null -> "Add a category to an expense to see a category split."
                else -> "Only $leadingName has spending in this range."
            },
        )
        if (unconvertedCount > 0) {
            append(" $unconvertedCount ${if (unconvertedCount == 1) "expense has" else "expenses have"} no saved currency rate, so ${if (unconvertedCount == 1) "it is" else "they are"} left out.")
        }
    }
    Body(splitExplanation, paper, color = paper.inkFaint, size = 10.sp, lineHeight = 15.sp)
    Spacer(Modifier.height(12.dp))

    // A full ring says nothing when one category owns every expense, so let the
    // ranked figure tell that story directly and reserve the chart for a real split.
    if (totals.size < 2) {
        CategoryRows(totals, total, currency, paper)
        return
    }

    if (wide) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryDonut(totals, total, currency, paper, Modifier.size(136.dp))
            Column(Modifier.weight(1f)) { CategoryRows(totals, total, currency, paper) }
        }
    } else {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            CategoryDonut(totals, total, currency, paper, Modifier.size(136.dp))
        }
        Spacer(Modifier.height(10.dp))
        CategoryRows(totals, total, currency, paper)
    }
}

@Composable
private fun CategoryDonut(
    totals: List<CategorySpend>,
    total: Long,
    currency: CurrencyCode,
    paper: Paper,
    modifier: Modifier,
) {
    Box(
        modifier.semantics {
            contentDescription = "Spending by category: " + totals.joinToString { row ->
                "${row.category?.label ?: "Uncategorised"}, ${Money.ofMinor(row.amount).formatWithSymbol(currency)}, ${shareLabel(row.amount, total)}"
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val thickness = 8.dp.toPx()
            var angle = -90f
            val gap = if (totals.size > 1) 1.5f else 0f
            totals.forEachIndexed { index, row ->
                val sweep = (row.amount.toDouble() / total.toDouble() * 360.0).toFloat()
                val tint = (index.toFloat() / (totals.lastIndex.coerceAtLeast(1))) * 0.30f
                drawArc(
                    color = lerp(paper.blue, paper.bg, tint),
                    startAngle = angle + gap / 2f,
                    sweepAngle = (sweep - gap).coerceAtLeast(0.3f),
                    useCenter = false,
                    topLeft = Offset(thickness / 2f, thickness / 2f),
                    size = Size(size.width - thickness, size.height - thickness),
                    style = Stroke(width = thickness, cap = StrokeCap.Butt),
                )
                angle += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Label("PERIOD TOTAL", paper, color = paper.inkFaint, size = 8.sp, tracking = 1.sp)
            Spacer(Modifier.height(3.dp))
            Numeral(Money.ofMinor(total).formatWithSymbol(currency), paper, size = 15.sp, weight = FontWeight.Medium)
        }
    }
}

@Composable
private fun CategoryRows(totals: List<CategorySpend>, total: Long, currency: CurrencyCode, paper: Paper) {
    totals.forEachIndexed { index, row ->
        val fraction = (row.amount.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f)
        val tint = (index.toFloat() / (totals.lastIndex.coerceAtLeast(1))) * 0.48f
        val color = lerp(paper.blue, paper.bg, tint)
        Row(
            Modifier.fillMaxWidth().padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(9.dp).background(color))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Title(row.category?.label ?: "Uncategorised", paper, size = 15.sp, italic = row.category == null)
                Label(
                    "${row.entries} ${if (row.entries == 1) "entry" else "entries"} · ${shareLabel(row.amount, total)}",
                    paper,
                    color = paper.inkFaint,
                    size = 9.sp,
                )
            }
            Numeral(Money.ofMinor(row.amount).formatWithSymbol(currency), paper, size = 14.sp, weight = FontWeight.Medium)
        }
        if (index < totals.lastIndex) Rule(paper, color = paper.edge)
    }
    Spacer(Modifier.height(4.dp))
    Rule(paper, color = paper.edgeStrong)
}

private fun shareLabel(amount: Long, total: Long): String {
    val share = amount.toDouble() / total.coerceAtLeast(1L).toDouble()
    return if (share > 0.0 && share < 0.01) "<1%" else "${(share * 100.0).toInt()}%"
}

@Composable
private fun CurrencyBreakdown(
    totals: List<Pair<CurrencyCode, Pair<Long, Int>>>,
    paper: Paper,
) {
    Title("By currency", paper, size = 23.sp)
    Spacer(Modifier.height(4.dp))
    Body("Amounts as paid · kept in their original currencies", paper, color = paper.inkFaint, size = 11.sp)
    Spacer(Modifier.height(12.dp))
    Rule(paper, color = paper.edge)
    totals.forEachIndexed { index, (currency, values) ->
        Row(
            Modifier.fillMaxWidth().padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Title(currency.code, paper, size = 16.sp)
                Label("${values.second} ${if (values.second == 1) "expense" else "expenses"}",
                    paper, color = paper.inkFaint, size = 9.sp)
            }
            Numeral(Money.ofMinor(values.first).formatWithSymbol(currency), paper, size = 15.sp, weight = FontWeight.Medium)
        }
        if (index < totals.lastIndex) Rule(paper, color = paper.edge)
    }
}

@Composable
private fun DailySpending(values: List<Pair<String, Long>>, currency: CurrencyCode, window: StatsWindow, paper: Paper) {
    Title("Spending over time", paper, size = 23.sp)
    Spacer(Modifier.height(4.dp))
    Body(
        when (window) {
            StatsWindow.ALL -> "Monthly · most recent 12 months · ${currency.code}"
            else -> "Daily · ${currency.code}"
        },
        paper, color = paper.inkFaint, size = 11.sp,
    )
    Spacer(Modifier.height(10.dp))
    Rule(paper, color = paper.edge)
    Spacer(Modifier.height(13.dp))
    SpendChart(values, currency, paper)
}

@Composable
private fun WindowSelector(selected: StatsWindow, paper: Paper, onChoose: (StatsWindow) -> Unit) {
    Row(Modifier.fillMaxWidth()) {
        StatsWindow.entries.forEach { window ->
            val chosen = window == selected
            Column(
                Modifier.weight(1f).heightIn(min = 44.dp)
                    .tap("Show ${window.optionLabel}") { onChoose(window) }
                    .semantics { this.selected = chosen }
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Body(window.optionLabel, paper,
                    color = if (window == selected) paper.blue else paper.inkFaint, size = 12.sp)
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth().height(if (window == selected) 2.dp else Bone.Hairline)
                    .background(if (window == selected) paper.blue else paper.edge))
            }
        }
    }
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
