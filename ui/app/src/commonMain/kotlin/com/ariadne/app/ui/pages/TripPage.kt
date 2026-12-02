package com.ariadne.app.ui.pages

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.AppModel
import com.ariadne.app.AppUiState
import com.ariadne.app.Route
import com.ariadne.app.displayTitle
import com.ariadne.app.formatPlaceName
import com.ariadne.app.formatHumanRange
import com.ariadne.app.humanShort
import com.ariadne.design.Action
import com.ariadne.design.Body
import com.ariadne.design.BudgetBar
import com.ariadne.design.Icon
import com.ariadne.design.Label
import com.ariadne.design.MeasuredRule
import com.ariadne.design.Numeral
import com.ariadne.design.OutlineAction
import com.ariadne.design.Paper
import com.ariadne.design.Pill
import com.ariadne.design.PillTone
import com.ariadne.design.QuietAction
import com.ariadne.design.RailFigure
import com.ariadne.design.Rule
import com.ariadne.design.Title
import com.ariadne.design.Glyph
import com.ariadne.model.BudgetPlan
import com.ariadne.model.CurrencyCode
import com.ariadne.model.Money
import com.ariadne.design.tap

/**
 * Trip — the journey as an object, in the bar rather than behind a link.
 *
 * The old page was a contents list for the trip (its dates, its progress, its
 * currencies) with the register and the card reachable from it. Now that the trip
 * has its own place in the bar, the page can be about one thing: what this journey
 * is, what it has cost, and how far through it you are.
 *
 * Four blocks, in the order the questions get asked:
 *
 *   1. **What it is** — the name, the place, the dates.
 *   2. **What it has cost** — spent against the budget, in the base currency, with
 *      the share of the budget drawn rather than described.
 *   3. **How far through it** — days closed of days in the trip.
 *   4. **What it was spent in** — the currencies actually touched, each with its own
 *      subtotal, and then the one figure they add up to.
 *
 * The other trips on the device appear only when there is more than one: a switcher
 * with a single row is a list of one thing you already know.
 */
@Composable
public fun TripPage(state: AppUiState, model: AppModel, paper: Paper, wide: Boolean = false) {
    val trip = state.trip ?: return
    val currency = trip.baseCurrency
    val place = trip.place?.let(::formatPlaceName)
    val spent = state.tripTotalMinor
    val days = state.dayCards.size
    val closed = state.dayCards.count { it.isClosed }
    // One plan, one arithmetic: the bar, the pace tick and the day's share all come
    // from the tested value type, so this page cannot round differently from Stats.
    val plan = BudgetPlan.of(
        budgetMinor = trip.budgetMinor,
        days = days,
        spentMinor = spent,
        daysClosed = closed,
    )

    TabShellPage(
        paper = paper,
        wide = wide,
        railDocked = state.railDocked,
        onToggleRail = { model.toggleRail() },
        rail = {
            RailFigure("spent", Money.ofMinor(spent).formatWithSymbol(currency), paper)
            Spacer(Modifier.height(22.dp))
            RailFigure("days closed", "$closed of $days", paper)
            Spacer(Modifier.height(22.dp))
            RailFigure("since", trip.startDate.localizedDate(includeYear = false), paper)
        },
    ) {
        // ── 1. what it is ───────────────────────────────────────────────────
        Label("trip", paper, color = paper.inkFaint, size = 9.sp, tracking = 1.6.sp)
        Spacer(Modifier.height(8.dp))
        Title(trip.displayTitle(), paper, size = if (wide) 44.sp else 34.sp, italic = true)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (place != null) {
                Icon(Glyph.Place, paper, size = 13.dp, color = paper.inkFaint)
                Spacer(Modifier.width(7.dp))
                Label(place, paper, color = paper.inkSoft, size = 11.sp, tracking = 0.4.sp)
                Spacer(Modifier.width(14.dp))
            }
            Label(
                "${localizedDateRange(trip.startDate, trip.endDate)} · $days days",
                paper,
                color = paper.inkFaint,
                size = 10.sp,
                tracking = 0.5.sp,
            )
        }
        if (trip.isClosed) {
            Spacer(Modifier.height(10.dp))
            Pill("closed", paper, PillTone.Quiet)
        }

        Spacer(Modifier.height(26.dp))

        // ── 2. what it has cost ─────────────────────────────────────────────
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Numeral(
                Money.ofMinor(spent).formatWithSymbol(currency),
                paper,
                size = if (wide) 52.sp else 40.sp,
                weight = FontWeight.Medium,
            )
            Spacer(Modifier.width(10.dp))
            Label("spent", paper, color = paper.inkFaint, size = 10.sp, tracking = 1.2.sp)
        }
        val homeCurrency = CurrencyCode.of(state.homeCurrency)
        if (homeCurrency != currency) {
            Spacer(Modifier.height(5.dp))
            Body(
                if (state.tripHomeTotalMinor == 0L && state.tripHomeUnconvertedCount > 0) {
                    "No home estimate yet"
                } else {
                    "≈ ${Money.ofMinor(state.tripHomeTotalMinor).formatWithSymbol(homeCurrency)} ${homeCurrency.code} in your home currency"
                },
                paper,
                color = paper.inkSoft,
                size = 11.sp,
                lineHeight = 16.sp,
            )
            if (state.tripHomeUnconvertedCount > 0) {
                Spacer(Modifier.height(3.dp))
                Body(
                    "${state.tripHomeUnconvertedCount} ${if (state.tripHomeUnconvertedCount == 1) "amount has" else "amounts have"} no saved rate and are left out.",
                    paper,
                    color = paper.inkFaint,
                    size = 10.sp,
                    lineHeight = 15.sp,
                )
            }
        }

        state.tripProjection?.let { projection ->
            Spacer(Modifier.height(16.dp))
            Label("At this pace · estimate", paper, color = paper.inkSoft)
            Title(Money.ofMinor(projection.estimatedMinor).formatWithSymbol(currency), paper, size = 26.sp)
            Body("By the end of the trip, based on ${projection.sampledDays} closed " +
                "${if (projection.sampledDays == 1) "day" else "days"}" +
                (if (projection.recurringPatterns > 0) " and ${projection.recurringPatterns} possible recurring ${if (projection.recurringPatterns == 1) "pattern" else "patterns"} at the latest recorded cost" else "") +
                ". Not a recorded total.",
                paper, color = paper.inkFaint, size = 11.sp, lineHeight = 16.sp)
            projection.remainingAgainstBudget?.let { left ->
                Body(if (left >= 0) "About ${Money.ofMinor(left).formatWithSymbol(currency)} within your budget."
                    else "About ${Money.ofMinor(-left).formatWithSymbol(currency)} above your budget.",
                    paper, color = paper.inkSoft, size = 11.sp, lineHeight = 16.sp)
            }
        }

        if (plan.hasBudget) {
            val left = plan.leftMinor ?: 0L
            Spacer(Modifier.height(10.dp))
            Label(
                "of ${Money.ofMinor(plan.budgetMinor ?: 0L).formatWithSymbol(currency)} · " +
                    if (left >= 0) {
                        "${Money.ofMinor(left).formatWithSymbol(currency)} left"
                    } else {
                        "${Money.ofMinor(-left).formatWithSymbol(currency)} over"
                    },
                paper,
                color = if (left >= 0) paper.inkSoft else paper.blue,
                size = 11.sp,
                tracking = 0.3.sp,
            )
            Spacer(Modifier.height(8.dp))
            // The tick is the trip's own pace: how much of the trip's time has
            // passed. Being past the bar and behind the tick is the one thing a bar
            // alone cannot tell you.
            BudgetBar(
                fraction = plan.spendFraction,
                paper = paper,
                pace = plan.paceFraction,
                over = plan.isOver,
            )
            Spacer(Modifier.height(10.dp))
            if (plan.isAheadOfPace) {
                Label(
                    "ahead of the trip's own pace",
                    paper,
                    color = paper.inkFaint,
                    size = 9.sp,
                    tracking = 0.6.sp,
                )
                Spacer(Modifier.height(6.dp))
            }
            QuietAction("change the budget", paper, { model.go(Route.Preferences) }, color = paper.inkFaint)
        } else {
            Spacer(Modifier.height(10.dp))
            QuietAction("set a budget", paper, { model.go(Route.Preferences) }, color = paper.inkFaint)
        }

        Spacer(Modifier.height(24.dp))
        Rule(paper)
        Spacer(Modifier.height(20.dp))

        // ── 3. how far through it ───────────────────────────────────────────
        Label("how far", paper, color = paper.inkFaint, size = 9.sp, tracking = 1.6.sp)
        Spacer(Modifier.height(8.dp))
        Title("$closed of $days days closed", paper, size = 22.sp)
        Spacer(Modifier.height(10.dp))
        MeasuredRule(closed, days, paper)
        Spacer(Modifier.height(12.dp))
        QuietAction("see the days", paper, { model.go(Route.Days) }, color = paper.inkMid)

        Spacer(Modifier.height(24.dp))
        Rule(paper)
        Spacer(Modifier.height(20.dp))

        // ── 4. what it was spent in ─────────────────────────────────────────
        Label("what it was spent in", paper, color = paper.inkFaint, size = 9.sp, tracking = 1.6.sp)
        Spacer(Modifier.height(12.dp))

        if (state.tripPerCurrency.isEmpty()) {
            Body(
                "Nothing tallied yet. The first capture is a photograph, not a form.",
                paper,
                serif = true,
                color = paper.inkSoft,
                size = 15.sp,
            )
        } else {
            state.tripPerCurrency.forEach { (code, minor) ->
                CurrencyLine(code, Money.ofMinor(minor).format(CurrencyCode.of(code)), paper)
            }
            Spacer(Modifier.height(8.dp))
            Rule(paper, color = paper.edgeStrong)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Label("all of it", paper, color = paper.inkSoft, size = 11.sp, tracking = 0.4.sp)
                Spacer(Modifier.weight(1f))
                Numeral(
                    Money.ofMinor(spent).formatWithSymbol(currency),
                    paper,
                    size = 17.sp,
                    weight = FontWeight.Medium,
                )
            }
            if (state.tripUnconverted.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                ConversionNote(emptyMap(), state.tripUnconverted, paper)
            }
        }

        Spacer(Modifier.height(24.dp))
        Rule(paper)
        Spacer(Modifier.height(20.dp))

        Label("currency", paper, color = paper.inkFaint, size = 9.sp, tracking = 1.6.sp)
        Spacer(Modifier.height(8.dp))
        Body(
            "Base ${currency.code} · home ${state.homeCurrency}. The original amount is never " +
                "converted away — it stays under the figure it became.",
            paper,
            color = paper.inkSoft,
            size = 13.sp,
            lineHeight = 19.sp,
        )
        Spacer(Modifier.height(10.dp))
        QuietAction("the rates", paper, { model.go(Route.Preferences) }, color = paper.inkFaint)

        // ── two phones, one ledger ───────────────────────────────────────────
        Spacer(Modifier.height(24.dp))
        Rule(paper)
        Spacer(Modifier.height(20.dp))
        Label("two phones", paper, color = paper.inkFaint, size = 9.sp, tracking = 1.6.sp)
        Spacer(Modifier.height(8.dp))
        Body(
            if (state.travellers.isEmpty()) {
                "Hand this trip to someone with a code — the dates, the currency, the budget. " +
                    "No account, no server, nothing that syncs."
            } else {
                state.travellers.joinToString(", ") { it.name } +
                    " — figures handed over, quoted beside yours and never merged into them."
            },
            paper,
            color = paper.inkSoft,
            size = 13.sp,
            lineHeight = 19.sp,
        )
        Spacer(Modifier.height(10.dp))
        QuietAction("the codes", paper, { model.openHandoff() }, color = paper.inkFaint)

        Spacer(Modifier.height(20.dp))
        Label("Receipt policy", paper)
        Body("Required photos keep an expense out of totals until attached. Changing this also applies to existing entries on this trip.", paper, color = paper.inkSoft)
        listOf(com.ariadne.model.Category.Lodging, com.ariadne.model.Category.Tickets).forEach { category ->
            val required = category in trip.receiptRequiredCategories
            if (!trip.isClosed) QuietAction("${category.label}: photo ${if (required) "required" else "optional"} · tap to change", paper,
                { model.setReceiptRequired(category, !required) })
            else Label("${category.label}: photo ${if (required) "required" else "optional"}", paper)
        }

        // ── other trips, only when there are some ───────────────────────────
        val others = state.trips.filter { it.id != trip.id }
        if (others.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            Rule(paper)
            Spacer(Modifier.height(20.dp))
            Label("also on this device", paper, color = paper.inkFaint, size = 9.sp, tracking = 1.6.sp)
            Spacer(Modifier.height(6.dp))
            others.forEach { other ->
                OtherTripRow(other.displayTitle(), localizedDateRange(other.startDate, other.endDate), paper) {
                    model.switchTrip(other.id)
                }
                Rule(paper)
            }
        }

        Spacer(Modifier.height(26.dp))
        if (trip.isClosed) {
            Action("The card", paper, { model.go(Route.TripCard(trip.id)) }, accent = true)
        } else {
            Action(if (trip.phase == com.ariadne.model.TripPhase.CLOSING) "Continue closing" else "Close the trip", paper, { if (trip.phase == com.ariadne.model.TripPhase.CLOSING) model.go(Route.TripCard(trip.id)) else model.closeTripIntoCard() }, accent = true)
        }
        Spacer(Modifier.height(12.dp))
        if (others.isNotEmpty()) {
            OutlineAction("Start another trip", paper, { model.startNewTrip() })
            Spacer(Modifier.height(10.dp))
        }
        QuietAction("the register", paper, { model.go(Route.Trips) }, color = paper.inkMid)
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun CurrencyLine(code: String, value: String, paper: Paper) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label(code, paper, color = paper.inkSoft, size = 11.sp, tracking = 0.6.sp)
        Spacer(Modifier.weight(1f))
        Numeral(value, paper, size = 15.sp)
    }
}

@Composable
private fun OtherTripRow(name: String, dates: String, paper: Paper, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .tap("Open this trip") { onClick() }
            .heightIn(min = 48.dp)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Title(name, paper, size = 17.sp)
            Spacer(Modifier.height(2.dp))
            Label(dates, paper, color = paper.inkFaint, size = 9.sp, tracking = 0.5.sp)
        }
        Label("open", paper, color = paper.inkMid, size = 10.sp, tracking = 1.2.sp)
    }
}
