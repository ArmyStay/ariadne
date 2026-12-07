package com.ariadne.app.ui.pages

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.AppModel
import com.ariadne.app.AppTextKey
import com.ariadne.app.AppUiState
import com.ariadne.app.TripRegisterMetrics
import com.ariadne.app.TripsFilter
import com.ariadne.app.displayPlace
import com.ariadne.app.displayTitle
import com.ariadne.app.isPast
import com.ariadne.app.language
import com.ariadne.app.registerStatusKey
import com.ariadne.app.tripCoverSlots
import com.ariadne.app.tripsForRegister
import com.ariadne.design.Action
import com.ariadne.design.Body
import com.ariadne.design.Bone
import com.ariadne.design.Eyebrow
import com.ariadne.design.Glyph
import com.ariadne.design.Icon
import com.ariadne.design.Label
import com.ariadne.design.Leaf
import com.ariadne.design.Numeral
import com.ariadne.design.Paper
import com.ariadne.design.PillButton
import com.ariadne.design.Rule
import com.ariadne.design.ScrollRail
import com.ariadne.design.SegmentedControl
import com.ariadne.design.StatusTag
import com.ariadne.design.Title
import com.ariadne.design.TravelGlobeArtwork
import com.ariadne.design.TripStockPhoto
import com.ariadne.design.nestedCornerRadius
import com.ariadne.design.tap
import com.ariadne.model.LocalDay
import com.ariadne.model.Money
import com.ariadne.model.Trip

/** Photo-led register, matching the supplied Trips reference without changing the shared dock. */
@Composable
public fun TripsPage(state: AppUiState, model: AppModel, paper: Paper, wide: Boolean) {
    val t = language()
    var filter by rememberSaveable { mutableStateOf(TripsFilter.ALL.name) }
    val selected = TripsFilter.valueOf(filter)
    val today = state.calendarToday ?: state.today ?: LocalDay.fromEpochDay(0)
    val covers = tripCoverSlots(state.trips)
    val visible = tripsForRegister(state.trips, selected, today, state.activeTripId)
    val scroll = rememberScrollState()
    // Also covers Back to Trips after creating/editing a journey, not only go(Trips).
    LaunchedEffect(Unit) { model.refreshCalendar(); model.refreshTrips() }
    Box(Modifier.fillMaxSize().background(paper.bg), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = 820.dp).fillMaxWidth().height(400.dp)) {
            TripsSky(paper, Modifier.fillMaxWidth().height(220.dp))
            TravelGlobeArtwork(Modifier.align(Alignment.TopEnd).offset(x = 128.dp, y = 95.dp)
                .width(290.dp).height(350.dp), opacity = if (paper.isNight) 0.12f else 0.15f)
        }
        Row(Modifier.widthIn(max = 820.dp).fillMaxSize().padding(horizontal = if (wide) 40.dp else Bone.Margin)) {
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(scroll).padding(top = 8.dp, bottom = Bone.DockClearance)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(paper.raised, CircleShape)
                            .border(Bone.Hairline, paper.edge, CircleShape)
                            .tap(t.text(AppTextKey.TripsBackAction)) { model.back() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Glyph.Back, paper, size = 20.dp)
                    }
                    PillButton(t.text(AppTextKey.TripsNewButton), paper, filled = false) { model.startNewTrip() }
                }
                Spacer(Modifier.height(18.dp))
                Eyebrow(t.text(AppTextKey.TripsEyebrow), paper)
                Spacer(Modifier.height(10.dp))
                Title(t.text(AppTextKey.TripsTitle), paper, italic = true, size = if (wide) 52.sp else 42.sp, lineHeight = if (wide) 56.sp else 46.sp)
                Spacer(Modifier.height(6.dp))
                Body(t.text(AppTextKey.TripsLede), paper, color = paper.inkSoft, size = 14.sp, lineHeight = 20.sp)
                Spacer(Modifier.height(20.dp))
                TripsFilters(selected, paper) { filter = it.name }
                Spacer(Modifier.height(20.dp))
                if (visible.isEmpty()) {
                    Leaf(paper = paper, inset = 22.dp, radius = Bone.RadiusMedium) {
                        Title(
                            when {
                                state.trips.isEmpty() -> t.text(AppTextKey.TripsFirstJourney)
                                selected == TripsFilter.PAST -> t.text(AppTextKey.TripsFilterEmptyPast)
                                selected == TripsFilter.ONGOING -> t.text(AppTextKey.TripsFilterEmptyOngoing)
                                else -> t.text(AppTextKey.TripsFilterEmptyAll)
                            },
                            paper,
                            size = 22.sp,
                            italic = true,
                        )
                        Spacer(Modifier.height(6.dp))
                        Body(
                            if (selected == TripsFilter.PAST) t.text(AppTextKey.TripsPastEmpty)
                            else t.text(AppTextKey.TripsOtherEmpty),
                            paper,
                            color = paper.inkSoft,
                            size = 14.sp,
                            lineHeight = 20.sp,
                        )
                        if (selected != TripsFilter.PAST) {
                            Spacer(Modifier.height(18.dp))
                            Action(t.text(AppTextKey.TripsStartAction), paper, { model.startNewTrip() }, accent = true)
                        }
                    }
                } else {
                    visible.forEach { trip ->
                        key(trip.id) {
                            val isActiveHero = trip.id == state.activeTripId && !trip.isPast(today)
                            TripEntry(
                                trip = trip,
                                highlighted = isActiveHero,
                                activeSpentMinor = if (trip.id == state.trip?.id) state.tripTotalMinor else null,
                                cover = covers.getValue(trip.id),
                                today = today,
                                metrics = state.tripRegisterMetrics[trip.id],
                                paper = paper,
                            ) { model.switchTrip(trip.id) }
                            Spacer(Modifier.height(14.dp))
                        }
                    }
                }
            }
            if (wide) {
                Spacer(Modifier.width(16.dp))
                ScrollRail(scroll, paper, Modifier.fillMaxHeight(), showTrack = false)
            }
        }
    }
}

@Composable
private fun TripsFilters(selected: TripsFilter, paper: Paper, choose: (TripsFilter) -> Unit) {
    val t = language()
    val entries = TripsFilter.entries
    SegmentedControl(
        options = entries.map { t.text(it.key) },
        selectedIndex = entries.indexOf(selected).coerceAtLeast(0),
        paper = paper,
        onSelect = { index -> entries.getOrNull(index)?.let(choose) },
    )
}

@Composable
private fun TripEntry(
    trip: Trip,
    highlighted: Boolean,
    activeSpentMinor: Long?,
    cover: Int,
    today: LocalDay,
    metrics: TripRegisterMetrics?,
    paper: Paper,
    onOpen: () -> Unit,
) {
    val t = language()
    val cardRadius = Bone.RadiusMedium
    val cardInset = 14.dp
    val imageRadius = nestedCornerRadius(cardRadius, cardInset)
    val badgeInset = 6.dp
    val badgeRadius = nestedCornerRadius(imageRadius, badgeInset)
    val shape = RoundedCornerShape(cardRadius)
    val statusKey = trip.registerStatusKey(today)
    val status = t.text(statusKey)
    val dateDescription = trip.localizedRegisterDates(today)
    val daysDescription = metrics?.days ?: trip.startDate.daysUntil(trip.endDate) + 1
    val openDaysDescription = metrics?.let { t.text(AppTextKey.TripsOpenDaysCount, "count" to it.openDays) }
        ?: t.text(AppTextKey.TripsLoadingOpenDays)
    // One sentence for a screen reader: name, dates, status, length, open days, budget.
    val cardDescription = t.text(AppTextKey.TripsCardDescription,
        "name" to trip.displayTitle(), "dates" to dateDescription, "status" to status,
        "current" to if (highlighted) ", " + t.text(AppTextKey.TripsCurrentTrip) else "",
        "days" to t.text(AppTextKey.DayCount, "count" to daysDescription),
        "openDays" to openDaysDescription,
        "budget" to (trip.budgetMinor?.let { Money.ofMinor(it).formatWithSymbol(trip.baseCurrency) }
            ?: t.text(AppTextKey.TripsNotSet)))
    val badgeText = if (highlighted && !trip.isClosed) t.text(AppTextKey.Open) else status
    val bgColors = if (highlighted) {
        if (paper.isNight) listOf(paper.blueWash, paper.raised) else listOf(paper.blueWash, paper.raised)
    } else {
        listOf(paper.raised, paper.raised)
    }
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .shadow(if (paper.isNight) 0.dp else if (highlighted) 5.dp else 2.dp, shape)
            .clip(shape)
            .background(Brush.horizontalGradient(bgColors))
            .border(Bone.Hairline, if (highlighted) paper.blueEdge else paper.edge, shape)
            .tap(t.text(AppTextKey.OpenName, "name" to trip.displayTitle()), onClick = onOpen)
            .semantics(mergeDescendants = true) {
                contentDescription = cardDescription
            }
            .padding(cardInset),
    ) {
        val reflow = maxWidth < 310.dp || LocalDensity.current.fontScale > 1.25f
        if (highlighted) {
            val imageWidth = if (reflow) 84.dp else 104.dp
            Column {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .width(imageWidth)
                            .height(if (reflow) 96.dp else 118.dp)
                            .clip(RoundedCornerShape(imageRadius)),
                    ) {
                        TripStockPhoto(cover, Modifier.fillMaxSize())
                        Box(
                            Modifier
                                .padding(badgeInset)
                                .background(paper.navy, RoundedCornerShape(badgeRadius))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Label(badgeText, paper, color = Color.White, size = 9.sp, tracking = 1.sp)
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Title(
                                trip.displayTitle(),
                                paper,
                                size = 25.sp,
                                lineHeight = 29.sp,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(Glyph.Chevron, paper, size = 15.dp, color = paper.blue)
                        }
                        Spacer(Modifier.height(4.dp))
                        Body(trip.localizedRegisterDates(today), paper, color = paper.inkSoft, size = 12.sp, lineHeight = 16.sp)
                        if (activeSpentMinor != null) {
                            Spacer(Modifier.height(8.dp))
                            Numeral(
                                Money.ofMinor(activeSpentMinor).formatWithSymbol(trip.baseCurrency),
                                paper,
                                size = 20.sp,
                            )
                            val budget = trip.budgetMinor
                            if (budget != null && budget > 0L) {
                                val frac = (activeSpentMinor.toFloat() / budget.toFloat()).coerceIn(0f, 1f)
                                Spacer(Modifier.height(6.dp))
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(Bone.RadiusFull))
                                        .background(paper.edge),
                                ) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth(frac)
                                            .fillMaxHeight()
                                            .background(paper.blue, RoundedCornerShape(Bone.RadiusFull)),
                                    )
                                }
                            }
                        }
                    }
                }
                TripMetrics(trip, metrics, paper, reflow && LocalDensity.current.fontScale > 1.5f)
            }
        } else {
            // Compact archive/secondary trip card.
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(imageRadius)),
                ) {
                    TripStockPhoto(cover, Modifier.fillMaxSize())
                }
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Title(
                            trip.displayTitle(),
                            paper,
                            size = 20.sp,
                            lineHeight = 24.sp,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        StatusTag(status, paper)
                    }
                    Spacer(Modifier.height(3.dp))
                    val daysCount = metrics?.days ?: (trip.startDate.daysUntil(trip.endDate) + 1)
                    val budgetSummary = trip.budgetMinor?.let {
                        " · " + t.text(AppTextKey.TripsBudgetAmount, "amount" to Money.ofMinor(it).formatWithSymbol(trip.baseCurrency))
                    }.orEmpty()
                    Body(
                        "${trip.localizedRegisterDates(today)} · ${t.text(AppTextKey.DayCount, "count" to daysCount)}$budgetSummary",
                        paper,
                        color = paper.inkSoft,
                        size = 12.sp,
                        lineHeight = 17.sp,
                        tnum = true,
                    )
                }
                Icon(Glyph.Chevron, paper, size = 15.dp, color = paper.inkFaint)
            }
        }
    }
}

@Composable
private fun TripMetrics(trip: Trip, metrics: TripRegisterMetrics?, paper: Paper, stacked: Boolean) {
    val t = language()
    Spacer(Modifier.height(12.dp))
    Rule(paper, color = paper.ink.copy(alpha = 0.10f))
    Spacer(Modifier.height(10.dp))
    val days = (metrics?.days ?: (trip.startDate.daysUntil(trip.endDate) + 1)).toString()
    val open = metrics?.openDays?.toString() ?: "—"
    val budget = trip.budgetMinor?.let { Money.ofMinor(it).format(trip.baseCurrency) } ?: "—"
    val budgetLabel = t.text(AppTextKey.TripsBudgetCurrency, "currency" to trip.baseCurrency.code)
    if (stacked) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TripMetric(days, t.text(AppTextKey.Days), paper)
            TripMetric(open, t.text(AppTextKey.TripsOpenDays), paper)
            TripMetric(budget, budgetLabel, paper)
        }
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(0.75f)) { TripMetric(days, t.text(AppTextKey.Days), paper) }
            Box(Modifier.width(0.5.dp).height(30.dp).background(paper.ink.copy(alpha = 0.10f)))
            Column(Modifier.weight(0.75f)) { TripMetric(open, t.text(AppTextKey.TripsOpenDays), paper) }
            Box(Modifier.width(0.5.dp).height(30.dp).background(paper.ink.copy(alpha = 0.10f)))
            Column(Modifier.weight(1.8f)) { TripMetric(budget, budgetLabel, paper) }
        }
    }
}

@Composable
private fun TripMetric(value: String, label: String, paper: Paper) {
    Body(value, paper, size = 14.sp, lineHeight = 20.sp, tnum = true)
    Spacer(Modifier.height(3.dp))
    Label(label, paper, color = paper.inkSoft)
}

/** Orbit, small aircraft and dashed flight thread; decorative, never a control. */
@Composable
private fun TripsSky(paper: Paper, modifier: Modifier) {
    Canvas(modifier) {
        val ink = paper.inkSoft
        drawCircle(ink.copy(alpha = 0.14f), radius = size.width * 0.44f,
            center = Offset(size.width * 0.85f, -30.dp.toPx()), style = Stroke(0.7.dp.toPx()))
        val thread = Path().apply {
            moveTo(size.width * 0.56f, 168.dp.toPx())
            cubicTo(
                size.width * 0.66f, 156.dp.toPx(),
                size.width * 0.76f, 146.dp.toPx(),
                size.width * 0.84f, 134.dp.toPx(),
            )
        }
        drawPath(
            path = thread,
            color = ink.copy(alpha = 0.36f),
            style = Stroke(
                width = 0.9.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
            ),
        )
        drawCircle(ink.copy(alpha = 0.42f), radius = 1.8.dp.toPx(), center = Offset(size.width * 0.56f, 168.dp.toPx()))
        val plane = Offset(size.width * 0.86f, 130.dp.toPx())
        val unit = 0.7.dp.toPx()
        val silhouette = listOf(16f to 0f, 11f to -2f, 2f to -2f, -7f to -13f,
            -10f to -13f, -6f to -2f, -13f to -2f, -17f to -6f, -19f to -6f,
            -16f to 0f, -19f to 6f, -17f to 6f, -13f to 2f, -6f to 2f,
            -10f to 13f, -7f to 13f, 2f to 2f, 11f to 2f)
        rotate(-32f, plane) {
            val path = Path().apply {
                silhouette.forEachIndexed { index, (x, y) ->
                    if (index == 0) moveTo(plane.x + x * unit, plane.y + y * unit)
                    else lineTo(plane.x + x * unit, plane.y + y * unit)
                }
                close()
            }
            drawPath(path, ink.copy(alpha = 0.8f))
        }
    }
}
