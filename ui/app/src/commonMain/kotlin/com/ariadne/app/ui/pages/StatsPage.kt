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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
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
import com.ariadne.app.AppTextKey
import com.ariadne.app.categoryKey
import com.ariadne.app.language
import com.ariadne.app.windowKey
import com.ariadne.app.AppModel
import com.ariadne.app.AppUiState
import com.ariadne.app.displayTitle
import com.ariadne.app.Route
import com.ariadne.app.SpendingRecord
import com.ariadne.app.WaitingRecord
import com.ariadne.app.humanDate
import com.ariadne.design.Bone
import com.ariadne.design.TravelGlobeArtwork
import com.ariadne.design.Fade
import com.ariadne.design.Body
import com.ariadne.design.Eyebrow
import com.ariadne.design.Glyph
import com.ariadne.design.Icon
import com.ariadne.design.Label
import com.ariadne.design.Leaf
import com.ariadne.design.MarkHead
import com.ariadne.design.Numeral
import com.ariadne.design.Money
import com.ariadne.design.PageTitle
import com.ariadne.design.PillButton
import com.ariadne.design.RowTitle
import com.ariadne.design.Paper
import com.ariadne.design.RailFigure
import com.ariadne.design.Rule
import com.ariadne.design.SegmentedControl
import com.ariadne.design.Title
import com.ariadne.design.animatedLong
import com.ariadne.design.tap
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import com.ariadne.app.humanShort
import com.ariadne.model.Category
import com.ariadne.model.CurrencyCode
import com.ariadne.model.LocalDay
import com.ariadne.model.DayCounts
import com.ariadne.model.PaceScope
import com.ariadne.model.dailyPace
import com.ariadne.model.elapsedDays
import com.ariadne.model.Money as MoneyValue

/**
 * A concise spending summary followed by a day chart and two register-like
 * breakdowns. The figures come from finished entries across the device's trips.
 */
@Composable
public fun StatsPage(state: AppUiState, model: AppModel, paper: Paper, wide: Boolean) {
    // Stats is the densest page in the app: figures, captions, sentences that explain a
    // missing rate. Every one of them is a key now; amounts and currency codes are not.
    val t = language()
    val window = rememberSaveable { mutableStateOf(StatsWindow.Default) }
    // Trip scope, not device scope, is the default: Home and the timeline both
    // describe the current trip, and Stats saying "Across all trips" while they did
    // made three pages look like three records. "All trips" is now the other
    // setting rather than the only one.
    val allTrips = rememberSaveable { mutableStateOf(false) }
    val records = state.spendingRecords
    val currentTripId = state.trip?.id
    val tripScoped = records.filter { it.tripId == currentTripId }
    val scoped = if (allTrips.value) records else tripScoped
    val today = state.calendarToday ?: state.today
        ?: scoped.maxByOrNull { LocalDay.toEpochDay(it.date) }?.date
        ?: LocalDay.fromEpochDay(0)
    val firstDate = scoped.minByOrNull { LocalDay.toEpochDay(it.date) }?.date
    val start = window.value.start(today, firstDate)
    val inRange = scoped.filter { it.date >= start && it.date <= today }
    // The other scope's total, printed where the old "All trips" figure sat: the
    // same period, the other set of trips, so the two rows answer one question.
    val otherScope = if (allTrips.value) tripScoped else records
    val otherScopeTotal = otherScope
        .filter { it.date >= start && it.date <= today }
        .sumOf { it.homeMinor ?: 0L }
    val converted = inRange.filter { it.homeMinor != null }
    val rangeTotal = converted.sumOf { it.homeMinor ?: 0L }
    // Amounts that have a figure and no rate: those are the only ones that can be
    // called unconverted. A photograph with no amount at all is a different problem
    // and gets its own sentence and its own button below.
    val unconvertedInRange = inRange.filter { it.homeMinor == null }
    val waitingInRange = state.spendingWaiting.filter { row ->
        row.date >= start && row.date <= today && (allTrips.value || row.tripId == currentTripId)
    }
    // The divisor: days of this period that have actually been lived, from the one
    // function Home and the timeline use. A seven-day window opened on day three of a
    // trip is three days of pace, not seven.
    val paceScope = PaceScope.Window(start, today)
    val averageDays = elapsedDays(paceScope, today)
    val average = dailyPace(rangeTotal, paceScope, today)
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
    // The four figures the summary strip prints. All of them are already in this
    // frame — nothing here is a second query — and each answers a question the total
    // alone cannot: how big the biggest day was, what the arithmetic worked out per
    // day, what is still owed an amount, and what the trip as a whole has come to.
    val daysWithSpend = converted.groupBy { it.date }.mapValues { (_, rows) -> rows.sumOf { it.homeMinor ?: 0L } }
    val busiestDay = daysWithSpend.maxByOrNull { it.value }?.let { (day, spent) -> spent to day }
    val largestRow = converted.maxByOrNull { it.homeMinor ?: 0L }?.homeMinor ?: 0L
    val daysInWindow = elapsedDays(PaceScope.Window(start, today), today)
    val tripStretch = scoped.filter { it.date <= today }
    val tripDays = elapsedDays(PaceScope.Trip(tripStretch.minByOrNull { LocalDay.toEpochDay(it.date) }?.date ?: start, today), today)
    // "3 kept · 1 waiting" for the scope on screen, counted from the same function the
    // timeline and the record use, so the three pages cannot disagree again.
    val scopeCounts = DayCounts(
        kept = inRange.size + waitingInRange.size,
        withAmount = inRange.size,
        waiting = waitingInRange.size,
    )

    TabPage(
        paper,
        wide,
        railDocked = state.railDocked,
        onToggleRail = { model.toggleRail() },
        // The page had no backdrop at all, which is why it read as the plainest of
        // the four. The same globe the timeline uses, hung off the top corner and
        // dissolved downwards, so Stats belongs to the book without a second picture
        // being drawn for it.
        backdrop = {
            TravelGlobeArtwork(
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopEnd,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (wide) 460.dp else 380.dp)
                    .offset(x = if (wide) 110.dp else 80.dp, y = if (wide) (-160).dp else (-130).dp),
                opacity = if (paper.isNight) 0.22f else 0.72f,
                edgeFade = Fade.Vertical,
                paper = paper,
            )
        },
        rail = {
            RailFigure(
                if (allTrips.value) "all trips" else "this trip",
                MoneyValue.ofMinor(rangeTotal).formatWithSymbol(state.spendingHomeCurrency),
                paper,
                16.sp,
            )
            Spacer(Modifier.height(26.dp))
            RailFigure("kept", "${scopeCounts.kept}", paper, 26.sp)
            Spacer(Modifier.height(26.dp))
            Label(state.spendingHomeCurrency.code, paper, color = paper.inkFaint, size = 9.sp, tracking = 1.2.sp)
        },
    ) {
        Spacer(Modifier.height(if (wide) 8.dp else 4.dp))
        Eyebrow(t.text(AppTextKey.StatsInsights), paper, number = "03")
        Spacer(Modifier.height(12.dp))
        PageTitle(t.text(AppTextKey.StatsSpending), paper, size = if (wide) 46.sp else 38.sp)
        Spacer(Modifier.height(4.dp))
        Body(
            if (allTrips.value) t.text(AppTextKey.StatsEveryTripOnDevice, "currency" to state.spendingHomeCurrency.code)
            else t.text(
                AppTextKey.StatsScope,
                // The trip's own name is the person's data: inserted as written.
                "name" to (state.trip?.displayTitle() ?: t.text(AppTextKey.ThisTrip)),
                "currency" to state.spendingHomeCurrency.code,
            ),
            paper,
            color = paper.inkSoft,
            size = 13.sp,
            lineHeight = 18.sp,
        )
        Spacer(Modifier.height(16.dp))
        ScopeSelector(
            allTrips = allTrips.value,
            label = if (allTrips.value) "All trips" else "This trip",
            paper = paper,
        ) { allTrips.value = it }
        Spacer(Modifier.height(10.dp))
        WindowSelector(window.value, paper) { window.value = it }
        Spacer(Modifier.height(16.dp))
        if (!state.spendingLoaded) {
            Body("Loading your spending…", paper, color = paper.inkSoft, size = 13.sp)
        } else {
            SpendingSummary(
                rangeTotal = rangeTotal,
                dateSpan = windowLabel(window.value, start, today, firstDate),
                average = average,
                averageDays = averageDays,
                otherTotal = otherScopeTotal,
                otherLabel = if (allTrips.value) "This trip" else "All trips",
                window = window.value,
                currency = state.spendingHomeCurrency,
                paper = paper,
                wide = wide,
            )

            // Two problems, two sentences, two buttons. A photograph with no figure
            // cannot be fixed by setting a rate, and an amount with no rate cannot be
            // fixed by adding a figure; they were once one sentence that named the
            // wrong remedy for both.
            // The strip: four asked-and-answered pairs, in the same card the rest of
            // the page uses. It sits under the total rather than above it, because the
            // total is still the headline and these are the footnotes it earns.
            Spacer(Modifier.height(14.dp))
            Leaf(paper = paper, inset = 18.dp, radius = Bone.RadiusMedium) {
                StatsFigureRow(
                    left = t.text(AppTextKey.StatsBusiestDay) to (
                        busiestDay?.let { (spent, day) ->
                            t.text(
                                AppTextKey.StatsOnDay,
                                "amount" to MoneyValue.ofMinor(spent).formatWithSymbol(state.spendingHomeCurrency),
                                "day" to day.humanShort(),
                            )
                        } ?: t.text(AppTextKey.StatsNoDayWithFigure)
                        ),
                    right = t.text(AppTextKey.StatsLargestExpense) to if (largestRow > 0L) {
                        MoneyValue.ofMinor(largestRow).formatWithSymbol(state.spendingHomeCurrency)
                    } else {
                        "—"
                    },
                    paper = paper,
                )
                Spacer(Modifier.height(12.dp))
                Rule(paper, color = paper.edge.copy(alpha = 0.7f))
                Spacer(Modifier.height(12.dp))
                StatsFigureRow(
                    left = t.text(AppTextKey.StatsDaysInView) to t.count(
                        daysInWindow, AppTextKey.UnitDay, AppTextKey.UnitDays,
                    ),
                    right = if (allTrips.value) {
                        t.text(AppTextKey.StatsTripsOnDevice) to "${state.trips.size}"
                    } else {
                        t.text(AppTextKey.StatsDaysWithSpending) to
                            t.text(AppTextKey.StatsOfTotalDays, "withSpend" to daysWithSpend.size, "total" to tripDays)
                    },
                    paper = paper,
                )
            }

            UnresolvedNotices(
                waiting = waitingInRange,
                unconverted = unconvertedInRange,
                currency = state.spendingHomeCurrency,
                paper = paper,
                onAddAmount = { row -> model.openWaitingPhotograph(row.captureId) },
                onSetRate = { model.go(Route.Preferences) },
            )

            state.trip?.budgetMinor?.let { budget ->
                if (!allTrips.value) {
                    Spacer(Modifier.height(16.dp))
                    TripBudget(state, budget, paper)
                }
            }

            Spacer(Modifier.height(16.dp))
            WhereMoneyWent(
                totals = categoryTotals,
                total = rangeTotal,
                unconvertedCount = unconvertedInRange.size,
                currency = state.spendingHomeCurrency,
                paper = paper,
                wide = wide,
                onChooseCategories = { model.go(Route.Trip) },
            )

            if (chartValues.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                DailySpending(chartValues, state.spendingHomeCurrency, window.value, paper)
            }

            if (currencyTotals.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                CurrencyBreakdown(currencyTotals, paper)
            }
        }
        // ── Export, beside the figures it exports ─────────────────────────────
        //
        // The archive was a Settings concern with a whole page behind it, three taps
        // from the numbers it contains. It is a Stats concern: this is the page where
        // somebody looks at what a trip cost and decides they want a copy. The page it
        // opens has not changed; the shortcut to it now sits where the spending is.
        Spacer(Modifier.height(24.dp))
        MarkHead(t.text(AppTextKey.StatsExport), paper, trailing = t.text(AppTextKey.StatsALocalCopy), topGap = 0.dp)
        Leaf(paper = paper, inset = 18.dp, radius = Bone.RadiusMedium) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Glyph.Share, paper, size = 18.dp, color = paper.blue)
                Spacer(Modifier.width(12.dp))
                RowTitle(t.text(AppTextKey.StatsKeepACopy), paper, size = 16.sp)
            }
            Spacer(Modifier.height(8.dp))
            Body(
                t.text(AppTextKey.StatsExportBody),
                paper,
                color = paper.inkSoft,
                size = 12.sp,
                lineHeight = 17.sp,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(t.text(AppTextKey.StatsExportArchive), paper, solid = true) { model.go(Route.DataExport) }
                PillButton(t.text(AppTextKey.StatsRestore), paper) { model.go(Route.DataExport) }
            }
        }

        if (state.spendingLoaded && records.isEmpty()) {
            Spacer(Modifier.height(16.dp))
            Leaf(paper = paper, inset = 18.dp, radius = Bone.RadiusMedium) {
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

/**
 * The scope switch: this trip, or everything on the device.
 *
 * Two segments in the segmented control the rest of the book already uses, because
 * this is the same kind of choice as the report window beneath it — and because a
 * toggle labelled "All trips" that silently changed every figure on the page would be
 * a filter pretending to be a switch.
 */
@Composable
private fun ScopeSelector(allTrips: Boolean, label: String, paper: Paper, onChoose: (Boolean) -> Unit) {
    // A private composable in this file; it reads the same language the page does.
    val t = language()
    val options = listOf(t.text(AppTextKey.ThisTrip), t.text(AppTextKey.AllTrips))
    SegmentedControl(
        options = options,
        selectedIndex = if (allTrips) 1 else 0,
        paper = paper,
        onSelect = { index -> onChoose(index == 1) },
    )
}

@Composable
private fun SpendingSummary(
    rangeTotal: Long,
    dateSpan: String,
    average: Long,
    averageDays: Int,
    otherTotal: Long,
    otherLabel: String,
    window: StatsWindow,
    currency: CurrencyCode,
    paper: Paper,
    wide: Boolean,
) {
    val t = language()
    Leaf(paper = paper, inset = 20.dp, radius = Bone.RadiusMedium) {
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
        // The page's figure: sans, tabular, one face, so it agrees digit for digit
        // with the same total printed on Home or in the timeline's trip card.
        Money(
            MoneyValue.ofMinor(animatedLong(rangeTotal)).formatWithSymbol(currency),
            paper,
            size = if (wide) 40.sp else 34.sp,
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
                Money(
                    MoneyValue.ofMinor(average).formatWithSymbol(currency),
                    paper,
                    size = 16.sp,
                )
                Body(
                    if (averageDays == 1) t.text(AppTextKey.StatsOverOneDay)
                    else t.text(AppTextKey.StatsOverDays, "count" to averageDays),
                    paper,
                    color = paper.inkFaint,
                    size = 11.sp,
                    tnum = true,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                // The other scope's figure for the same period, not the other scope's
                // whole history: the old "All trips ₹847.00" sat here whatever the
                // window said, so the two rows measured different things.
                Label(otherLabel, paper, color = paper.inkFaint)
                Spacer(Modifier.height(3.dp))
                Money(
                    MoneyValue.ofMinor(otherTotal).formatWithSymbol(currency),
                    paper,
                    color = paper.inkMid,
                    size = 16.sp,
                )
            }
        }
    }
}

/**
 * The two things that stop a period's total being the whole story, each with the one
 * action that fixes it.
 *
 * The old single sentence — "1 amount without a saved rate excluded" — named the wrong
 * remedy for the item that needed it: an INR receipt needs no rate at all, and a
 * photograph with "NEEDS AMOUNT" on it was being counted as an unconverted amount
 * because it had no home figure. They are two problems with two different next steps,
 * so they are two rows.
 */
@Composable
private fun UnresolvedNotices(
    waiting: List<WaitingRecord>,
    unconverted: List<SpendingRecord>,
    currency: CurrencyCode,
    paper: Paper,
    onAddAmount: (WaitingRecord) -> Unit,
    onSetRate: () -> Unit,
) {
    if (waiting.isEmpty() && unconverted.isEmpty()) return
    val t = language()
    Spacer(Modifier.height(14.dp))
    Leaf(paper = paper, inset = 16.dp, radius = Bone.RadiusMedium) {
        if (waiting.isNotEmpty()) {
            NoticeRow(
                title = t.count(waiting.size, AppTextKey.StatsPhotosNoAmountOne, AppTextKey.StatsPhotosNoAmountMany),
                detail = t.text(AppTextKey.StatsPhotosNoAmountDetail),
                action = t.text(AppTextKey.StatsAddAmount),
                paper = paper,
            ) { onAddAmount(waiting.first()) }
        }
        if (waiting.isNotEmpty() && unconverted.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Rule(paper, color = paper.edge)
            Spacer(Modifier.height(12.dp))
        }
        if (unconverted.isNotEmpty()) {
            val one = unconverted.size == 1
            val codes = unconverted.map { it.sourceCurrency.code }.distinct()
            NoticeRow(
                title = t.count(unconverted.size, AppTextKey.StatsRateOne, AppTextKey.StatsRateMany),
                detail = if (one) {
                    t.text(AppTextKey.StatsRateDetailOne, "code" to codes.first(), "target" to currency.code)
                } else {
                    t.text(
                        AppTextKey.StatsRateDetailMany,
                        "codes" to codes.joinToString(", "),
                        "target" to currency.code,
                    )
                },
                action = t.text(AppTextKey.StatsSetARate),
                paper = paper,
            ) { onSetRate() }
        }
    }
}

@Composable
private fun NoticeRow(
    title: String,
    detail: String,
    action: String,
    paper: Paper,
    onClick: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        RowTitle(title, paper, size = 16.sp)
        Spacer(Modifier.height(3.dp))
        Body(detail, paper, color = paper.inkSoft, size = 12.sp, lineHeight = 17.sp)
        Spacer(Modifier.height(10.dp))
        PillButton(action, paper, onClick = onClick)
    }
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
    val t = language()
    val spent = state.tripTotalMinor.coerceAtLeast(0L)
    val remaining = budget - spent
    val progress = (spent.toDouble() / budget.coerceAtLeast(1L).toDouble()).toFloat().coerceIn(0f, 1f)
    Leaf(paper = paper, inset = 18.dp, radius = Bone.RadiusMedium) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                RowTitle(t.text(AppTextKey.StatsBudgetTitle, "name" to trip.displayTitle()), paper, size = 18.sp)
                Label(t.text(AppTextKey.StatsCurrentTrip, "currency" to trip.baseCurrency.code), paper, color = paper.inkFaint)
            }
            Numeral(
                if (spent > 0L && progress < 0.01f) "<1%" else "${(progress * 100).toInt()}%",
                paper,
                color = paper.blue,
                size = 15.sp,
            )
        }
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(Bone.RadiusFull))
                .background(paper.edge),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(progress)
                    .fillMaxSize()
                    .background(paper.blue, RoundedCornerShape(Bone.RadiusFull)),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Body(
                t.text(
                    AppTextKey.StatsSpentOfBudget,
                    "spent" to MoneyValue.ofMinor(spent).formatWithSymbol(trip.baseCurrency),
                    "budget" to MoneyValue.ofMinor(budget).formatWithSymbol(trip.baseCurrency),
                ),
                paper,
                color = paper.inkSoft,
                size = 11.sp,
                tnum = true,
            )
            Body(
                if (remaining >= 0L) t.text(
                    AppTextKey.StatsLeft,
                    "amount" to MoneyValue.ofMinor(remaining).formatWithSymbol(trip.baseCurrency),
                ) else t.text(
                    AppTextKey.StatsOver,
                    "amount" to MoneyValue.ofMinor(-remaining).formatWithSymbol(trip.baseCurrency),
                ),
                paper,
                color = paper.inkMid,
                size = 11.sp,
                tnum = true,
            )
        }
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
    onChooseCategories: () -> Unit = {},
) {
    val t = language()
    Leaf(paper = paper, inset = 18.dp, radius = Bone.RadiusMedium) {
        RowTitle(t.text(AppTextKey.StatsByCategory), paper, size = 18.sp)
        Spacer(Modifier.height(3.dp))
        Body(
            t.text(AppTextKey.StatsShareOf, "currency" to currency.code),
            paper, color = paper.inkSoft, size = 12.sp,
        )
        Spacer(Modifier.height(12.dp))
        Rule(paper, color = paper.edge)
        Spacer(Modifier.height(12.dp))

        if (totals.isEmpty() || total <= 0L) {
            Body(
                if (unconvertedCount > 0) {
                    t.text(AppTextKey.StatsCategoriesAwaitRate, "count" to unconvertedCount)
                } else {
                    t.text(AppTextKey.StatsNoExpensesPeriod)
                },
                paper,
                color = paper.inkSoft,
                size = 13.sp,
                lineHeight = 19.sp,
            )
            return@Leaf
        }

        // One bar at 100% of a page-wide card is not a breakdown — it is a navy
        // rectangle telling someone that everything they spent was uncategorised.
        // The empty state offers the thing that would make the chart meaningful.
        if (totals.size == 1 && totals.first().category == null) {
            Body(
                t.text(AppTextKey.StatsAllUncategorised),
                paper,
                color = paper.inkSoft,
                size = 13.sp,
                lineHeight = 19.sp,
            )
            Spacer(Modifier.height(4.dp))
            Money(
                MoneyValue.ofMinor(totals.first().amount).formatWithSymbol(currency),
                paper,
                size = 17.sp,
            )
            Spacer(Modifier.height(10.dp))
            PillButton(t.text(AppTextKey.StatsChooseCategories), paper, onClick = onChooseCategories)
            return@Leaf
        }

        CategoryRows(totals, total, currency, paper)
    }
}

@Composable
private fun CategoryRows(totals: List<CategorySpend>, total: Long, currency: CurrencyCode, paper: Paper) {
    val t = language()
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
                    // A stored category is an identifier; the label is the app's word for
                    // it. An expense filed with no category at all says so, translated.
                    RowTitle(
                        row.category?.let { t.text(categoryKey(it)) } ?: t.text(AppTextKey.StatsUncategorised),
                        paper, size = 16.sp,
                    )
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
                    Money(
                        MoneyValue.ofMinor(row.amount).formatWithSymbol(currency),
                        paper,
                        size = 15.sp,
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
) {
    val t = language()
    Leaf(paper = paper, inset = 18.dp, radius = Bone.RadiusMedium) {
        RowTitle(t.text(AppTextKey.StatsByCurrency), paper, size = 18.sp)
        Spacer(Modifier.height(3.dp))
        Body(
            t.text(AppTextKey.StatsOriginalCurrencies),
            paper, color = paper.inkSoft, size = 12.sp,
        )
        Spacer(Modifier.height(12.dp))
        Rule(paper, color = paper.edge)
        totals.forEachIndexed { index, (currency, values) ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    RowTitle(currency.code, paper, size = 16.sp)
                    Body(
                        t.count(values.second, AppTextKey.StatsExpenseOne, AppTextKey.StatsExpensesMany),
                        paper,
                        color = paper.inkFaint,
                        size = 11.sp,
                        tnum = true,
                    )
                }
                Money(MoneyValue.ofMinor(values.first).formatWithSymbol(currency), paper, size = 15.sp)
            }
            if (index < totals.lastIndex) Rule(paper, color = paper.edge.copy(alpha = 0.7f))
        }
    }
}

@Composable
private fun DailySpending(values: List<Pair<String, Long>>, currency: CurrencyCode, window: StatsWindow, paper: Paper) {
    val t = language()
    Leaf(paper = paper, inset = 18.dp, radius = Bone.RadiusMedium) {
        RowTitle(t.text(AppTextKey.StatsDayByDay), paper, size = 18.sp)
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
private fun WindowSelector(selected: StatsWindow, paper: Paper, onChoose: (StatsWindow) -> Unit) {
    val entries = StatsWindow.entries
    val t = language()
    SegmentedControl(
        // The window's own name is a word the page draws, not a value it stores.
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
    val whole = MoneyValue.ofMinor(minor).format(base, grouping = false).substringBefore('.').toLongOrNull() ?: 0L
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
        Money(
            MoneyValue.ofMinor(animatedLong(amount)).formatWithSymbol(currency),
            paper,
            size = if (wide) 37.sp else 30.sp,
        )
    }
}

/** Two labelled figures side by side: the strip's one row shape. */
@Composable
private fun StatsFigureRow(left: Pair<String, String>, right: Pair<String, String>, paper: Paper) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        listOf(left, right).forEach { (label, value) ->
            Column(Modifier.weight(1f)) {
                Label(label, paper, color = paper.inkFaint, size = 9.sp, tracking = 1.1.sp)
                Spacer(Modifier.height(3.dp))
                Body(value, paper, color = paper.ink, size = 13.sp, lineHeight = 18.sp, tnum = true)
            }
        }
    }
}
