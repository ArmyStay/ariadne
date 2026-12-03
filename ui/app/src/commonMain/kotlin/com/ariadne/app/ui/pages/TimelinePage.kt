package com.ariadne.app.ui.pages

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.TimelinePhase
import com.ariadne.app.timelinePhase
import com.ariadne.app.journeyProgress
import com.ariadne.app.AppModel
import com.ariadne.app.AppTextKey
import com.ariadne.app.AppUiState
import com.ariadne.app.Route
import com.ariadne.app.displayTitle
import com.ariadne.app.language
import com.ariadne.design.Action
import com.ariadne.design.Body
import com.ariadne.design.Bone
import com.ariadne.design.Label
import com.ariadne.design.Leaf
import com.ariadne.design.Rule
import com.ariadne.design.Numeral
import com.ariadne.design.Masthead
import com.ariadne.design.RailFigure
import com.ariadne.design.Glyph
import com.ariadne.design.MarkHead
import com.ariadne.design.StatusTag
import com.ariadne.design.Icon
import com.ariadne.design.Paper
import com.ariadne.design.PillButton
import com.ariadne.design.Title
import com.ariadne.design.TravelGlobeArtwork
import com.ariadne.model.CurrencyCode
import com.ariadne.model.DaySummary
import com.ariadne.model.LocalDay
import com.ariadne.model.Money
import com.ariadne.design.tap


@Composable
public fun TimelinePage(state: AppUiState, model: AppModel, paper: Paper, wide: Boolean) {
    val t = language()
    val days = state.dayCards
    val trip = state.trip
    val closed = days.count { it.isClosed }
    val calendarDay = state.calendarToday ?: state.today ?: trip?.startDate
    val progress = if (trip != null && calendarDay != null)
        journeyProgress(trip.startDate, trip.endDate, calendarDay) else null
    // `tripTotalMinor` and every `dayFigures` entry come out of the same pass in
    // `loadTripDays`, each capture converted at its own pinned rate, so the total
    // is one currency's money rather than a sum of currencies.
    val currency = trip?.baseCurrency ?: CurrencyCode.of(state.dayCurrency)

    TabPage(
        paper,
        wide,
        railDocked = state.railDocked,
        onToggleRail = { model.toggleRail() },
        rail = {
            RailFigure(t.text(AppTextKey.TimelineClosed), "$closed", paper, 26.sp)
            Spacer(Modifier.height(26.dp))
            RailFigure(t.text(AppTextKey.TimelineOpen), "${days.size - closed}", paper, 26.sp)
            Spacer(Modifier.height(26.dp))
            Label(t.text(AppTextKey.TimelineRunOfDays), paper, color = paper.inkFaint, size = 9.sp, tracking = 1.2.sp)
        },
        backdrop = {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(if (wide) 520.dp else 420.dp)
                    .clipToBounds(),
                contentAlignment = Alignment.TopEnd,
            ) {
                TravelGlobeArtwork(
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopEnd,
                    modifier = Modifier
                        .offset(
                            x = if (wide) 90.dp else 70.dp,
                            y = if (wide) (-150).dp else (-120).dp,
                        )
                        .width(if (wide) 430.dp else 360.dp)
                        .aspectRatio(0.5333f),
                    opacity = if (paper.isNight) 0.28f else 0.92f,
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colorStops = arrayOf(
                                    0f to paper.bg,
                                    0.34f to paper.bg,
                                    0.56f to paper.bg.copy(alpha = 0.72f),
                                    0.8f to Color.Transparent,
                                    1f to Color.Transparent,
                                ),
                            ),
                        ),
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0f to Color.Transparent,
                                    0.68f to Color.Transparent,
                                    1f to paper.bg,
                                ),
                            ),
                        ),
                )
            }
        },
    ) {
        Masthead(
            number = "02",
            eyebrow = trip?.displayTitle() ?: t.text(AppTextKey.TimelineTitle),
            title = t.text(AppTextKey.TimelineTitle),
            paper = paper,
            wide = wide,
            compact = true,
            titleSize = if (wide) 62.sp else 40.sp,
            lede = t.text(AppTextKey.TimelineLede),
            trailing = {
                com.ariadne.design.PillButton(t.text(AppTextKey.Today), paper) { model.go(Route.Record(state.today)) }
            },
        )

        if (days.isEmpty() || trip == null) {
            Spacer(Modifier.height(18.dp))
            Body(t.text(AppTextKey.TimelineNoDaysBody), paper, color = paper.inkSoft, size = 15.sp)
            Spacer(Modifier.height(22.dp))
            Action(t.text(AppTextKey.TimelineStartTrip), paper, { model.startEmptyTrip() }, accent = true)
            Spacer(Modifier.height(120.dp))
            return@TabPage
        }

        Spacer(Modifier.height(16.dp))
        // Compact trip summary card at the top of the timeline.
        Leaf(paper = paper, inset = 18.dp, radius = Bone.RadiusSmall) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(Modifier.weight(1f)) {
                    Title(
                        trip.displayTitle(),
                        paper,
                        size = if (wide) 28.sp else 24.sp,
                        lineHeight = if (wide) 31.sp else 27.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    Body(
                        listOfNotNull(
                            trip.place?.takeIf { it.isNotBlank() && !it.equals(trip.name, ignoreCase = true) },
                            localizedDateRange(trip.startDate, trip.endDate),
                        ).joinToString(" · "),
                        paper,
                        color = paper.inkSoft.copy(alpha = 0.95f),
                        size = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Label(
                        if (trip.isClosed) t.text(AppTextKey.TripTotal) else t.text(AppTextKey.SpentSoFar),
                        paper,
                        color = paper.inkFaint,
                    )
                    Spacer(Modifier.height(2.dp))
                    Numeral(
                        Money.ofMinor(state.tripTotalMinor).formatWithSymbol(currency),
                        paper,
                        size = if (wide) 26.sp else 22.sp,
                        serif = true,
                    )
                    val homeCurrency = CurrencyCode.of(state.homeCurrency)
                    if (homeCurrency != currency) {
                        Body(
                            if (state.tripHomeTotalMinor == 0L && state.tripHomeUnconvertedCount > 0) {
                                t.text(AppTextKey.NoRateHere)
                            } else {
                                t.text(AppTextKey.HomeEstimateShort, "amount" to Money.ofMinor(state.tripHomeTotalMinor).formatWithSymbol(homeCurrency))
                            },
                            paper,
                            color = paper.inkSoft,
                            size = 11.sp,
                            tnum = true,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            progress?.let { journey ->
                val label = when {
                    journey.reached == 0 -> t.text(AppTextKey.TimelineUpcoming, "count" to days.size)
                    calendarDay != null && calendarDay > trip.endDate -> t.text(AppTextKey.TimelineDaysClosed, "closed" to closed, "total" to days.size)
                    else -> t.text(AppTextKey.TimelineProgressShort, "day" to journey.reached, "total" to journey.total, "closed" to closed)
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Body(label, paper, color = paper.inkMid, size = 12.sp, tnum = true)
                    if (state.tripPending.isNotEmpty() && !trip.isClosed) {
                        Body(
                            t.text(AppTextKey.WaitingCount, "count" to state.tripPending.size),
                            paper,
                            color = paper.blue,
                            size = 12.sp,
                            tnum = true,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(Bone.RadiusFull))
                        .background(paper.edge)
                        .semantics { contentDescription = t.text(AppTextKey.TimelineCalendar, "label" to label) },
                ) {
                    if (journey.fraction > 0f) {
                        Box(
                            Modifier
                                .fillMaxWidth(journey.fraction)
                                .height(4.dp)
                                .background(paper.blue, RoundedCornerShape(Bone.RadiusFull)),
                        )
                    }
                }
            }
        }

        // ── the days ─────────────────────────────────────────────────────────
        MarkHead(t.text(AppTextKey.TimelineDaysHeading), paper, trailing = t.text(AppTextKey.DayCount, "count" to days.size), topGap = 20.dp)

        days.forEachIndexed { index, card ->
            val captures = state.dayCapturesAll[card.localDate.iso].orEmpty()
            val minor = state.dayFigures[card.localDate.iso] ?: 0L
            val phase = timelinePhase(card.localDate, calendarDay ?: trip.startDate)
            val pending = DaySummary.of(captures).pending
            TimelineDayRow(
                day = card.localDate,
                closed = card.isClosed,
                phase = phase,
                pending = pending,
                kept = captures.size,
                figure = if (captures.isEmpty()) null else {
                    Money.ofMinor(minor).formatWithSymbol(currency)
                },
                canAddOrReview = !trip.isClosed && phase != TimelinePhase.UPCOMING,
                isFirst = index == 0,
                isLast = index == days.lastIndex,
                paper = paper,
                onReview = { model.openCloseDay(card.localDate) },
                onAdd = { model.openCapture(card.localDate) },
            ) { model.openRecord(card.localDate) }
        }

        Spacer(Modifier.height(24.dp))
        ExpenseReviewReadiness(state, model, paper, t)
        Spacer(Modifier.height(48.dp))
    }
}

/**
 * One day of the journey: Ariadne thread node on the left, human date header
 * ("Sun, 30 Nov"), status badge, day total, and an inline Review / + Add pill.
 */
@Composable
private fun TimelineDayRow(
    day: LocalDay,
    closed: Boolean,
    phase: TimelinePhase,
    pending: Int,
    kept: Int,
    figure: String?,
    canAddOrReview: Boolean = false,
    isFirst: Boolean = false,
    isLast: Boolean = false,
    paper: Paper,
    onReview: () -> Unit = {},
    onAdd: () -> Unit = {},
    onClick: () -> Unit,
) {
    val t = language()
    val word = when {
        phase == TimelinePhase.UPCOMING -> t.text(AppTextKey.Upcoming)
        phase == TimelinePhase.TODAY -> when {
            closed -> t.text(AppTextKey.Closed)
            pending > 0 -> t.text(AppTextKey.Today)
            else -> t.text(AppTextKey.Today)
        }
        closed -> t.text(AppTextKey.Closed)
        kept == 0 -> t.text(AppTextKey.Open)
        pending == 0 -> t.text(AppTextKey.TimelineSettled)
        else -> t.text(AppTextKey.Open)
    }
    val line = when {
        phase == TimelinePhase.UPCOMING -> t.text(AppTextKey.TimelineUpcomingDay)
        kept == 0 -> t.text(AppTextKey.TimelineNoExpenses)
        else -> t.count(kept, AppTextKey.StatsExpenseOne, AppTextKey.StatsExpensesMany)
    }
    val spoken = "${day.localizedWeekday()}, ${day.localizedDate(includeYear = false)}, ${word.lowercase()}, ${line.lowercase()}" +
        (if (figure != null) ", $figure" else "")

    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .tap(t.text(AppTextKey.OpenName, "name" to "${day.localizedWeekday()}, ${day.localizedDate(includeYear = false)}")) { onClick() }
            .semantics(mergeDescendants = true) { contentDescription = spoken },
        verticalAlignment = Alignment.Top,
    ) {
        Canvas(Modifier.width(24.dp).fillMaxHeight()) {
            val cx = size.width / 2f
            val nodeY = 22.dp.toPx()
            val topY = if (isFirst) nodeY else 0f
            val bottomY = if (isLast) nodeY else size.height
            if (topY < nodeY) {
                drawLine(
                    color = if (phase == TimelinePhase.UPCOMING) paper.edgeStrong else paper.blue,
                    start = androidx.compose.ui.geometry.Offset(cx, topY),
                    end = androidx.compose.ui.geometry.Offset(cx, nodeY),
                    strokeWidth = if (phase == TimelinePhase.UPCOMING) Bone.Hairline.toPx() else 1.6.dp.toPx(),
                )
            }
            if (bottomY > nodeY) {
                drawLine(
                    color = if (phase == TimelinePhase.PAST) paper.blue else paper.edgeStrong,
                    start = androidx.compose.ui.geometry.Offset(cx, nodeY),
                    end = androidx.compose.ui.geometry.Offset(cx, bottomY),
                    strokeWidth = if (phase == TimelinePhase.PAST) 1.6.dp.toPx() else Bone.Hairline.toPx(),
                )
            }
            val r = if (phase == TimelinePhase.TODAY) 5.5.dp.toPx() else 4.dp.toPx()
            val settled = closed || (phase == TimelinePhase.PAST && kept > 0 && pending == 0)
            drawCircle(
                color = if (settled) paper.blue else paper.bg,
                radius = r,
                center = androidx.compose.ui.geometry.Offset(cx, nodeY),
            )
            drawCircle(
                color = if (phase == TimelinePhase.UPCOMING) paper.edgeStrong else paper.blue,
                radius = r,
                center = androidx.compose.ui.geometry.Offset(cx, nodeY),
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = if (phase == TimelinePhase.TODAY) 2.dp.toPx() else 1.2.dp.toPx(),
                ),
            )
            if (phase == TimelinePhase.TODAY) {
                drawCircle(
                    color = paper.blue,
                    radius = 2.dp.toPx(),
                    center = androidx.compose.ui.geometry.Offset(cx, nodeY),
                )
            }
        }

        Column(Modifier.weight(1f).fillMaxHeight().padding(start = 10.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Title(
                            "${day.localizedWeekday()}, ${day.localizedDate(includeYear = false)}",
                            paper,
                            size = 19.sp,
                            lineHeight = 23.sp,
                        )
                        StatusTag(word, paper)
                    }
                    Spacer(Modifier.height(4.dp))
                    Body(line, paper, color = paper.inkSoft, size = 12.sp, lineHeight = 17.sp)
                }
                Spacer(Modifier.width(10.dp))
                Column(horizontalAlignment = Alignment.End) {
                    if (figure != null) {
                        Numeral(figure, paper, size = 16.sp)
                    }
                    if (canAddOrReview && !closed) {
                        if (figure != null) Spacer(Modifier.height(4.dp))
                        if (pending > 0) {
                            TimelineInlinePill(
                                label = t.text(AppTextKey.TimelineReviewCount, "count" to pending),
                                filled = true,
                                paper = paper,
                                onClick = onReview,
                            )
                        } else if (kept == 0) {
                            TimelineInlinePill(
                                label = t.text(AppTextKey.TimelineAdd),
                                filled = false,
                                paper = paper,
                                onClick = onAdd,
                            )
                        }
                    }
                }
                Spacer(Modifier.width(6.dp))
                Icon(Glyph.Chevron, paper, size = 14.dp, color = paper.inkFaint)
            }
            Rule(paper, color = paper.edge)
        }
    }
}

@Composable
private fun TimelineInlinePill(
    label: String,
    filled: Boolean,
    paper: Paper,
    onClick: () -> Unit,
) {
    val pillShape = RoundedCornerShape(Bone.RadiusFull)
    Box(
        Modifier
            .clip(pillShape)
            .background(if (filled) paper.blueWash else paper.raised, pillShape)
            .border(Bone.Hairline, if (filled) paper.blueEdge else paper.edge, pillShape)
            .tap(label) { onClick() }
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Body(
            label,
            paper,
            color = if (filled) paper.blue else paper.inkMid,
            size = 11.sp,
            lineHeight = 14.sp,
            tnum = true,
        )
    }
}

// ── 4. Preferences ──────────────────────────────────────────────────────────