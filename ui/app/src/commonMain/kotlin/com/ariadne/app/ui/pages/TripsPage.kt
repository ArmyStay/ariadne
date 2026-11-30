package com.ariadne.app.ui.pages

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import com.ariadne.app.*
import com.ariadne.design.*
import com.ariadne.model.LocalDay
import com.ariadne.model.Money
import com.ariadne.model.Trip

/** Photo-led register, matching the supplied Trips reference without changing the shared dock. */
@Composable
public fun TripsPage(state: AppUiState, model: AppModel, paper: Paper, wide: Boolean) {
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
        Row(Modifier.widthIn(max = 820.dp).fillMaxSize().padding(horizontal = if (wide) 40.dp else 16.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(scroll).padding(top = 8.dp, bottom = Bone.DockClearance)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).clip(CircleShape).tap("Back from Trips") { model.back() }, contentAlignment = Alignment.Center) {
                        Icon(Glyph.Back, paper, size = 25.dp)
                    }
                    Box(Modifier.size(48.dp).clip(CircleShape).tap("Add a new trip") { model.startNewTrip() }, contentAlignment = Alignment.Center) {
                        Box(Modifier.size(34.dp).background(paper.ink.copy(alpha = 0.07f), CircleShape), contentAlignment = Alignment.Center) {
                            Box(Modifier.width(15.dp).height(1.5.dp).background(paper.ink))
                            Box(Modifier.width(1.5.dp).height(15.dp).background(paper.ink))
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Column(Modifier.padding(horizontal = 12.dp)) {
                    Title("Trips", paper, italic = true, size = if (wide) 68.sp else 56.sp, lineHeight = 64.sp)
                    Spacer(Modifier.height(10.dp))
                    if (LocalDensity.current.fontScale > 1.25f) {
                        Body("YOUR JOURNEYS, IN ONE PLACE", paper, color = paper.inkSoft, size = 10.sp, lineHeight = 16.sp)
                    } else Label("Your journeys, in one place", paper, color = paper.inkSoft, size = 10.sp, tracking = 2.sp)
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.width(128.dp).height(1.dp).background(paper.ink.copy(alpha = 0.4f)))
                }
                Spacer(Modifier.height(24.dp))
                TripsFilters(selected, paper) { filter = it.name }
                Spacer(Modifier.height(24.dp))
                if (visible.isEmpty()) {
                    EmptyState(if (state.trips.isEmpty()) "Your first journey starts here." else "No ${selected.label.lowercase()} trips yet.",
                        if (selected == TripsFilter.PAST) "Finished journeys will be kept here."
                        else "Give a journey a name and dates. Its expenses stay together.", paper)
                } else {
                    visible.forEach { trip ->
                        key(trip.id) {
                            TripEntry(trip, trip.id == state.activeTripId && !trip.isPast(today),
                                covers.getValue(trip.id), today, state.tripRegisterMetrics[trip.id], paper) { model.switchTrip(trip.id) }
                            Spacer(Modifier.height(16.dp))
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(CircleShape)
                    .border(1.dp, paper.inkSoft, CircleShape).tap("Add a New Trip") { model.startNewTrip() }
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(21.dp).background(paper.ink, CircleShape), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.size(13.dp)) {
                            val needle = Path().apply {
                                moveTo(size.width * 0.8f, size.height * 0.2f)
                                lineTo(size.width * 0.6f, size.height * 0.65f)
                                lineTo(size.width * 0.2f, size.height * 0.8f)
                                lineTo(size.width * 0.4f, size.height * 0.35f)
                                close()
                            }
                            drawPath(needle, paper.onBlue, style = Stroke(1.dp.toPx()))
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Title("Add a New Trip", paper, italic = true, size = 23.sp, lineHeight = 28.sp)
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
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).border(0.8.dp, paper.inkSoft, CircleShape)
        .padding(2.dp).selectableGroup()) {
        TripsFilter.entries.forEach { filter ->
            Box(Modifier.weight(1f).heightIn(min = 44.dp).clip(CircleShape)
                .background(if (filter == selected) paper.ink else Color.Transparent)
                .selectable(selected = filter == selected, role = Role.Tab, onClick = { choose(filter) })
                .semantics { contentDescription = if (filter == TripsFilter.ALL) "All trips" else "${filter.label} trips" }
                .padding(horizontal = 4.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                Title(filter.label, paper, size = 15.sp, lineHeight = 20.sp,
                    color = if (filter == selected) paper.onBlue else paper.ink)
            }
        }
    }
}

@Composable
private fun TripEntry(trip: Trip, highlighted: Boolean, cover: Int, today: LocalDay,
    metrics: TripRegisterMetrics?, paper: Paper, onOpen: () -> Unit) {
    val cardRadius = 22.dp
    val cardInset = 10.dp
    val imageRadius = nestedCornerRadius(cardRadius, cardInset)
    val badgeInset = 6.dp
    val badgeRadius = nestedCornerRadius(imageRadius, badgeInset)
    val shape = RoundedCornerShape(cardRadius)
    val tint = if (paper.isNight) paper.raised else Color(0xFFFAF9F7)
    val colors = if (highlighted) {
        if (paper.isNight) listOf(paper.blueWash, paper.raised) else listOf(Color(0xFFD6D9E3), Color(0xFFBFC6D6))
    } else listOf(tint, tint)
    val status = trip.registerStatus(today)
    BoxWithConstraints(Modifier.fillMaxWidth().shadow(if (highlighted) 7.dp else 3.dp, shape)
        .clip(shape).background(Brush.horizontalGradient(colors))
        .tap("Open ${trip.name}", onClick = onOpen)
        .semantics(mergeDescendants = true) {
            contentDescription = "${trip.name}, ${trip.registerDates(today)}, $status" +
                (if (highlighted) ", current trip" else "") +
                ", ${metrics?.days ?: trip.startDate.daysUntil(trip.endDate) + 1} days, " +
                (metrics?.let { "${it.openDays} open days" } ?: "loading open days") +
                ", budget " + (trip.budgetMinor?.let { Money.ofMinor(it).formatWithSymbol(trip.baseCurrency) } ?: "not set")
        }.padding(cardInset)) {
        val reflow = maxWidth < 310.dp || LocalDensity.current.fontScale > 1.25f
        val imageWidth = if (highlighted && !reflow) 104.dp else 80.dp
        Column {
            Row(horizontalArrangement = Arrangement.spacedBy(if (reflow) 14.dp else 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(imageWidth).height(if (highlighted && !reflow) 122.dp else 90.dp).clip(RoundedCornerShape(imageRadius))) {
                    TripStockPhoto(cover, Modifier.fillMaxSize())
                    if (highlighted && !reflow) {
                        Box(Modifier.padding(badgeInset).background(Color(0xFF21344F), RoundedCornerShape(badgeRadius)).padding(horizontal = 7.dp, vertical = 4.dp)) {
                            Body("• $status", paper, color = Color.White, size = 10.sp, lineHeight = 14.sp)
                        }
                    }
                }
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Title(trip.name, paper, size = if (highlighted) 27.sp else 24.sp, lineHeight = 30.sp, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(6.dp))
                        Icon(Glyph.Chevron, paper, size = 15.dp)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Glyph.Date, paper, size = 13.dp, color = paper.inkSoft)
                        Body(trip.registerDates(today), paper, color = paper.inkSoft, size = 11.sp, lineHeight = 16.sp)
                    }
                    if (reflow || (status == "Upcoming" && !highlighted)) {
                        Spacer(Modifier.height(5.dp))
                        Body(status, paper, color = paper.inkSoft, size = 11.sp, lineHeight = 16.sp)
                    }
                    if (!reflow) TripMetrics(trip, metrics, paper, false)
                }
            }
            if (reflow) TripMetrics(trip, metrics, paper, LocalDensity.current.fontScale > 1.5f)
        }
    }
}

@Composable
private fun TripMetrics(trip: Trip, metrics: TripRegisterMetrics?, paper: Paper, stacked: Boolean) {
    Spacer(Modifier.height(12.dp))
    Rule(paper, color = paper.ink.copy(alpha = 0.10f))
    Spacer(Modifier.height(10.dp))
    val days = (metrics?.days ?: (trip.startDate.daysUntil(trip.endDate) + 1)).toString()
    val open = metrics?.openDays?.toString() ?: "—"
    val budget = trip.budgetMinor?.let { Money.ofMinor(it).format(trip.baseCurrency) } ?: "—"
    if (stacked) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TripMetric(days, "Days", paper)
            TripMetric(open, "Open days", paper)
            TripMetric(budget, "Budget · ${trip.baseCurrency.code}", paper)
        }
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(0.75f)) { TripMetric(days, "Days", paper) }
            Box(Modifier.width(0.5.dp).height(30.dp).background(paper.ink.copy(alpha = 0.10f)))
            Column(Modifier.weight(0.75f)) { TripMetric(open, "Open", paper) }
            Box(Modifier.width(0.5.dp).height(30.dp).background(paper.ink.copy(alpha = 0.10f)))
            Column(Modifier.weight(1.8f)) { TripMetric(budget, "Budget · ${trip.baseCurrency.code}", paper) }
        }
    }
}

@Composable
private fun TripMetric(value: String, label: String, paper: Paper) {
    Body(value, paper, size = 14.sp, lineHeight = 20.sp)
    Spacer(Modifier.height(3.dp))
    Body(label.uppercase(), paper, color = paper.inkSoft, size = 7.sp, lineHeight = 11.sp)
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
