package com.ariadne.app.ui.pages

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.layout
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.TimelinePhase
import com.ariadne.app.timelinePhase
import com.ariadne.app.journeyProgress
import com.ariadne.app.AppModel
import com.ariadne.app.AppUiState
import com.ariadne.app.Route
import com.ariadne.app.displayTitle
import com.ariadne.app.formatHumanRange
import com.ariadne.app.humanDate
import com.ariadne.app.humanShort
import com.ariadne.design.Action
import com.ariadne.design.Body
import com.ariadne.design.Bone
import com.ariadne.design.ScrollRail
import com.ariadne.design.Label
import com.ariadne.design.Leaf
import com.ariadne.design.LocalContainerInnerRadius
import com.ariadne.design.NavRow
import com.ariadne.design.nestedCornerRadius
import com.ariadne.design.Reveal
import com.ariadne.design.SectionBreak
import com.ariadne.design.Rule
import com.ariadne.design.Numeral
import com.ariadne.design.OutlineAction
import com.ariadne.design.Masthead
import com.ariadne.design.Page
import com.ariadne.design.RailFigure
import com.ariadne.design.SectionHead
import com.ariadne.design.Glyph
import com.ariadne.design.MarkHead
import com.ariadne.design.StatusTag
import com.ariadne.design.Icon
import com.ariadne.design.Paper
import com.ariadne.design.QuietAction
import com.ariadne.design.Tick
import com.ariadne.design.Title
import com.ariadne.design.TravelGlobeArtwork
import com.ariadne.model.CurrencyCode
import com.ariadne.model.DaySummary
import com.ariadne.model.LocalDay
import com.ariadne.model.Money
import com.ariadne.model.Settings
import com.ariadne.model.dayRange
import com.ariadne.design.tap

/**
 * Wraps every tab view in the same page furniture.
 *
 * The shell is the grid from `:core:design`: a hanging rail on the left for dates
 * and figures, the measure-bounded column on the right. On a phone the rail folds
 * away and the same content is one column at 24dp margins.
 */
@Composable
internal fun TabPage(
    paper: Paper,
    wide: Boolean,
    railDocked: Boolean,
    onToggleRail: () -> Unit,
    rail: (@Composable ColumnScope.() -> Unit)? = null,
    backdrop: (@Composable () -> Unit)? = null,
    // A sheet that belongs to the page but not to its scroller: it covers the page,
    // not the bottom bar, so the four destinations stay where they are.
    overlay: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Page(
            paper,
            wide,
            railDocked = railDocked,
            onToggleRail = onToggleRail,
            rail = rail,
            backdrop = backdrop,
        ) {
            val scroll = rememberScrollState()
            if (wide) {
                Row(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier
                            .weight(1f)
                            .verticalScroll(scroll)
                            .padding(bottom = Bone.DockClearance),
                    ) { content() }
                    Box(Modifier.fillMaxHeight().padding(start = 10.dp)) {
                        ScrollRail(scroll, paper, Modifier.fillMaxHeight().offset(x = 4.dp))
                    }
                }
            } else {
                Box(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .verticalScroll(scroll)
                            .padding(bottom = Bone.DockClearance),
                    ) { content() }
                    ScrollRail(
                        scroll,
                        paper,
                        Modifier.align(Alignment.TopEnd).fillMaxHeight().offset(x = Bone.Margin),
                        showTrack = wide,
                    )
                }
            }
        }
        // Outside `Page`, so the sheet is a sibling of the page rather than a child of
        // its content column: it draws over the scroller and stays put.
        if (overlay != null) overlay()
    }
}


/**
 * The four destinations in the bottom bar, as single views.
 *
 * They are not "screens" in the routed sense — the routed pages (a trip, a day,
 * the card) still sit on top of these. Each one is a scroller with a headline, a
 * figure and a list, in the reference's language: white panels on paper, hairline
 * rules, tracked-out labels, one blue action.
 */

// ── 1. Home ─────────────────────────────────────────────────────────────────

@Composable
public fun HomePage(state: AppUiState, model: AppModel, paper: Paper, wide: Boolean) {
    val trip = state.trip
    val closedTrip = trip?.takeIf { it.isClosed }
    var voiceOpen by remember { mutableStateOf(false) }
    TabPage(
        paper,
        wide,
        railDocked = state.railDocked,
        onToggleRail = { model.toggleRail() },
        overlay = if (voiceOpen) {
            { HomeVoicePanel(state, model, paper) { voiceOpen = false } }
        } else {
            null
        },
        rail = {
            if (trip != null) {
                // A trip that has not begun has no "today" inside it: the date in
                // the rail is the day it starts, and it says so.
                RailFigure(
                    if (model.hasHappened(state.today)) "today" else "starts",
                    state.today?.humanShort() ?: "—",
                    paper,
                    13.sp,
                )
                Spacer(Modifier.height(22.dp))

                RailFigure("days", "${dayRange(trip.startDate, trip.endDate).size}", paper, 26.sp)
                Spacer(Modifier.height(4.dp))
                Label("closed ${state.dayCards.count { it.isClosed }}", paper, color = paper.inkFaint, size = 9.sp, tracking = 1.2.sp)
                Spacer(Modifier.height(26.dp))
                // The same number the dock's badge counts, from the same list: the
                // rail used to say "waiting today" and count only the day that
                // happened to be open, while the badge counted the whole trip — so on
                // a trip with an old unsettled day the two disagreed by exactly that
                // day. One scope, named: the trip, and then today underneath it.
                RailFigure("waiting", "${state.tripPending.size}", paper, 26.sp)
                Spacer(Modifier.height(4.dp))
                Label("across this trip", paper, color = paper.inkFaint, size = 9.sp, tracking = 1.2.sp)
                Spacer(Modifier.height(10.dp))
                Label(
                    "${state.stack.size} on this day",
                    paper,
                    color = paper.inkFaint,
                    size = 9.sp,
                    tracking = 1.2.sp,
                )
            }
        },
    ) {
        HomeTopBar(
            displayName = state.displayName,
            paper = paper,
            onOpenTrips = { model.go(Route.Trips) },
            onOpenSearch = { model.go(Route.Search) },
        )
        Spacer(Modifier.height(8.dp))
        HomeHero(
            title = trip?.displayTitle()
                ?: if (state.trips.isEmpty()) "Somewhere New" else "Choose a Trip",
            subtitle = trip?.let {
                val totalDays = dayRange(it.startDate, it.endDate).size
                val dayNum = state.today?.let { today ->
                    if (today >= it.startDate && today <= it.endDate) {
                        it.startDate.daysUntil(today) + 1
                    } else null
                }
                if (dayNum != null) "${formatHumanRange(it.startDate, it.endDate)} · Day $dayNum of $totalDays"
                else "${formatHumanRange(it.startDate, it.endDate)} · $totalDays days"
            } ?: "Plan · Track · Spend",
            paper = paper,
            wide = wide,
            compact = trip != null,
        )

        if (trip == null) {
            Spacer(Modifier.height(24.dp))
            Body(
                if (state.trips.isEmpty()) {
                    "A journey, from its first day to its last. Photographs now; figures at nightfall."
                } else {
                    "Every trip on this device is closed. Open one from the register, or begin another."
                },
                paper,
                color = paper.inkSoft,
                size = 15.sp,
                lineHeight = 23.sp,
            )
            Spacer(Modifier.height(28.dp))
            Action("Create a trip", paper, { model.startEmptyTrip() }, accent = true)
            Spacer(Modifier.height(12.dp))
            if (state.trips.isEmpty()) {
                OutlineAction("Open the trip register", paper, { model.go(Route.Trips) })
            }
            return@TabPage
        }

        // A finished trip is read, not photographed. Home says so and offers the
        // two real places: its card, and the register where another trip begins.
        if (closedTrip != null) {
            Spacer(Modifier.height(24.dp))
            Body(
                "This trip is closed. Nothing new can be filed against it; the record " +
                    "and the card stay exactly as they were.",
                paper,
                color = paper.inkSoft,
                size = 15.sp,
                lineHeight = 23.sp,
            )
            Spacer(Modifier.height(26.dp))
            Action("See the card", paper, { model.go(Route.TripCard(closedTrip.id)) }, accent = true)
            Spacer(Modifier.height(12.dp))
            OutlineAction("The register", paper, { model.go(Route.Trips) })
            return@TabPage
        }

        val elapsedDays = state.today?.let { today ->
            when {
                today < trip.startDate -> 0
                today > trip.endDate -> dayRange(trip.startDate, trip.endDate).size
                else -> trip.startDate.daysUntil(today) + 1
            }
        }?.coerceAtLeast(1) ?: 1
        val dailyPaceMinor = state.tripTotalMinor / elapsedDays
        val budgetMinor = trip.budgetMinor
        val budgetFraction = if (budgetMinor != null && budgetMinor > 0L) {
            (state.tripTotalMinor.toFloat() / budgetMinor.toFloat()).coerceIn(0f, 1f)
        } else null
        val budgetLine = if (budgetMinor != null && budgetMinor > 0L) {
            val remaining = budgetMinor - state.tripTotalMinor
            val totalFmt = Money.ofMinor(budgetMinor).formatWithSymbol(trip.baseCurrency)
            if (remaining >= 0L) {
                "of $totalFmt budget · ${Money.ofMinor(remaining).formatWithSymbol(trip.baseCurrency)} left"
            } else {
                "of $totalFmt budget · ${Money.ofMinor(-remaining).formatWithSymbol(trip.baseCurrency)} over"
            }
        } else null

        HomeBalancePanel(
            amount = Money.ofMinor(state.tripTotalMinor).formatWithSymbol(trip.baseCurrency),
            todayAmount = Money.ofMinor(state.dayTotalMinor)
                .formatWithSymbol(CurrencyCode.of(state.dayCurrency)),
            dailyPace = "${Money.ofMinor(dailyPaceMinor).formatWithSymbol(trip.baseCurrency)} / day",
            budgetFraction = budgetFraction,
            budgetLine = budgetLine,
            status = when {
                !model.hasHappened(state.today) -> "Trip not started yet"
                state.stack.isEmpty() -> "Today settled"
                else -> "${state.stack.size} waiting to review"
            },
            homeAmount = if (trip.baseCurrency == CurrencyCode.of(state.homeCurrency)) null else if (state.tripHomeTotalMinor == 0L && state.tripHomeUnconvertedCount > 0) {
                "No home estimate yet"
            } else {
                "≈ ${Money.ofMinor(state.tripHomeTotalMinor).formatWithSymbol(CurrencyCode.of(state.homeCurrency))} ${state.homeCurrency} home"
            },
            homeNote = if (state.tripHomeUnconvertedCount > 0) "${state.tripHomeUnconvertedCount} without a saved rate" else null,
            paper = paper,
            wide = wide,
            onCloseDay = { model.openCloseDay(state.today) },
        )
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HomeQuickActionCard(
                title = "Add manually",
                subtitle = "Amount & note",
                glyph = Glyph.Edit,
                paper = paper,
                modifier = Modifier.weight(1f),
                onClick = { model.go(Route.ManualEntry) },
            )
            HomeQuickActionCard(
                title = "Voice note",
                subtitle = "Speak expense",
                glyph = Glyph.Mic,
                paper = paper,
                modifier = Modifier.weight(1f),
                onClick = { model.openManualEntryWithVoice() },
            )
        }
        Spacer(Modifier.height(20.dp))

        Leaf(paper = paper, inset = 16.dp, radius = Bone.RadiusMedium) {
            HomeShortcut(
                glyph = Glyph.Date,
                title = "Timeline",
                detail = "${state.dayCards.count { it.isClosed }} of ${state.dayCards.size} days closed",
                paper = paper,
                onClick = { model.go(Route.Days) },
            )
            Rule(paper, color = paper.edge.copy(alpha = 0.7f))
            HomeShortcut(
                glyph = Glyph.Record,
                title = "Today's record",
                detail = "${state.dayCaptures.size} kept today",
                paper = paper,
                onClick = { model.go(Route.Record(state.today)) },
            )
            Rule(paper, color = paper.edge.copy(alpha = 0.7f))
            HomeShortcut(
                glyph = Glyph.Trip,
                title = "Your trips",
                detail = if (state.trips.size <= 1) "1 trip on device" else "${state.trips.size} trips on device",
                paper = paper,
                onClick = { model.go(Route.Trips) },
            )
        }
        Spacer(Modifier.height(22.dp))
        MarkHead("Recent entries", paper, trailing = "across this trip", topGap = 4.dp)
        val recent = state.dayCapturesAll.values.flatten()
            .sortedByDescending { it.createdAt }
            .take(4)
        if (recent.isEmpty()) {
            Leaf(paper = paper, inset = 16.dp, radius = Bone.RadiusMedium) {
                Body(
                    "No expenses recorded yet. Tap the shutter below to photograph a receipt, or add an expense manually above.",
                    paper,
                    color = paper.inkSoft,
                    size = 13.sp,
                    lineHeight = 19.sp,
                )
            }
        } else {
            recent.forEach { capture ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .tap("Open this photograph") { model.openDetail(capture.id) }
                        .semantics {
                            contentDescription = "Open ${model.titleOf(capture)}, ${capture.localDate.humanShort()}"
                        }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(48.dp)
                            .border(Bone.Hairline, paper.edge),
                    ) {
                        PhotoPreview(
                            capture.photoPath,
                            model.titleOf(capture),
                            paper,
                            Modifier.fillMaxSize(),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Title(model.titleOf(capture), paper, size = 15.sp)
                        Spacer(Modifier.height(3.dp))
                        Label(capture.localDate.humanShort(), paper, color = paper.inkFaint, size = 9.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    Numeral(
                        capture.amountMinor?.let {
                            Money.ofMinor(it).format(capture.currency ?: trip.baseCurrency)
                        } ?: "—",
                        paper,
                        color = if (capture.amountMinor == null) paper.inkFaint else paper.ink,
                        size = 15.sp,
                    )
                }
                Rule(paper, color = paper.edge.copy(alpha = 0.7f))
            }
        }
        Spacer(Modifier.height(22.dp))
        // One line, no argument. The old sentence argued with an imaginary
        // competitor; a guest book does not do that.
        Body(
            "No account. No sync. The record stays here.",
            paper,
            color = paper.inkFaint,
            size = 12.sp,
            lineHeight = 19.sp,
        )
        Spacer(Modifier.height(96.dp))
    }
}

@Composable
private fun HomeTopBar(
    displayName: String,
    paper: Paper,
    onOpenTrips: () -> Unit,
    onOpenSearch: () -> Unit,
) {
    val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A"
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            Modifier
                .clip(RoundedCornerShape(Bone.RadiusFull))
                .tap("Switch or manage trips") { onOpenTrips() }
                .padding(vertical = 4.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(34.dp)
                    .background(paper.blueWash, CircleShape)
                    .border(Bone.Hairline, paper.blueEdge, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Label(initial, paper, color = paper.blue, size = 12.sp, tracking = 0.sp)
            }
            Spacer(Modifier.width(10.dp))
            com.ariadne.design.Eyebrow("Ariadne", paper, number = "01")
        }
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(paper.raised, CircleShape)
                .border(Bone.Hairline, paper.edge, CircleShape)
                .tap("Search receipts and expenses") { onOpenSearch() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Glyph.Search, paper, size = 16.dp, color = paper.inkMid)
        }
    }
}

@Composable
private fun HomeHero(
    title: String,
    subtitle: String,
    paper: Paper,
    wide: Boolean,
    compact: Boolean,
) {
    val heroHeight = when {
        compact && wide -> 182.dp
        compact -> 158.dp
        wide -> 196.dp
        else -> 170.dp
    }
    val titleSize = when {
        title.length > 18 -> if (wide) 46.sp else 36.sp
        title.length > 12 -> if (wide) 54.sp else 42.sp
        else -> if (wide) 64.sp else 52.sp
    }
    Box(
        Modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val bleed = 12.dp.roundToPx()
                val expandedWidth = constraints.maxWidth + bleed
                val placeable = measurable.measure(
                    constraints.copy(minWidth = expandedWidth, maxWidth = expandedWidth),
                )
                layout(constraints.maxWidth, placeable.height) {
                    placeable.place(0, 0)
                }
            }
            .height(heroHeight)
            .drawWithContent {
                val bleed = 12.dp.toPx()
                clipRect(left = 0f, top = 0f, right = size.width + bleed, bottom = size.height) {
                    this@drawWithContent.drawContent()
                }
            },
    ) {
        Box(Modifier.fillMaxSize()) {
            TravelGlobeArtwork(
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopEnd,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(y = 58.dp)
                    .requiredSize(
                        width = if (wide) 340.dp else 290.dp,
                        height = if (wide) 638.dp else 544.dp,
                    ),
                opacity = if (paper.isNight) 0.24f else 0.78f,
            )
        }
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.horizontalGradient(
                        0f to paper.bg.copy(alpha = 0.99f),
                        0.48f to paper.bg.copy(alpha = 0.94f),
                        0.70f to paper.bg.copy(alpha = 0.34f),
                        0.88f to Color.Transparent,
                        1f to Color.Transparent,
                    ),
                ),
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to paper.bg.copy(alpha = 0.92f),
                            0.12f to paper.bg.copy(alpha = 0.48f),
                            0.30f to Color.Transparent,
                            0.66f to paper.bg.copy(alpha = 0.14f),
                            0.88f to paper.bg.copy(alpha = 0.68f),
                            1f to paper.bg,
                        ),
                    ),
                ),
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0f to Color.Transparent,
                            0.74f to Color.Transparent,
                            0.90f to paper.bg.copy(alpha = 0.42f),
                            1f to paper.bg.copy(alpha = 0.90f),
                        ),
                    ),
                ),
            )
        }
        Column(
            Modifier.fillMaxSize().padding(top = 6.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Title(
                title,
                paper,
                size = titleSize,
                italic = true,
                lineHeight = titleSize * 1.02f,
            )
            Spacer(Modifier.height(6.dp))
            Body(
                subtitle,
                paper,
                color = paper.inkSoft,
                size = 13.sp,
                lineHeight = 18.sp,
                tnum = true,
            )
        }
    }
}

@Composable
private fun HomeBalancePanel(
    amount: String,
    todayAmount: String,
    dailyPace: String,
    budgetFraction: Float?,
    budgetLine: String?,
    status: String,
    homeAmount: String?,
    homeNote: String?,
    paper: Paper,
    wide: Boolean,
    onCloseDay: () -> Unit,
) {
    val navy = if (paper.isNight) paper.bluePressed else Color(0xFF0F1F39)
    val panelRadius = Bone.RadiusMedium
    val panelVerticalInset = 18.dp
    val shape = RoundedCornerShape(panelRadius)
    Box(
        Modifier
            .fillMaxWidth()
            .shadow(if (paper.isNight) 0.dp else 6.dp, shape)
            .clip(shape)
            .background(navy),
    ) {
        TravelGlobeArtwork(
            contentScale = ContentScale.Crop,
            alignment = BiasAlignment(horizontalBias = 1f, verticalBias = 0.42f),
            modifier = Modifier.matchParentSize(),
            opacity = 0.16f,
        )
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = panelVerticalInset),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(7.dp).background(Color.White.copy(alpha = 0.85f), CircleShape))
                    Spacer(Modifier.width(8.dp))
                    Label("Spent so far", paper, color = Color.White.copy(alpha = 0.82f))
                }
                Body("Today $todayAmount", paper, color = Color.White.copy(alpha = 0.78f), size = 12.sp, tnum = true)
            }
            Spacer(Modifier.height(6.dp))
            Title(
                amount,
                paper,
                color = Color.White,
                size = if (amount.length > 14) 34.sp else if (wide) 46.sp else 40.sp,
                tnum = true,
            )
            if (homeAmount != null) {
                Spacer(Modifier.height(2.dp))
                Body(homeAmount, paper, color = Color.White.copy(alpha = 0.76f), size = 11.sp, lineHeight = 15.sp, tnum = true)
                if (homeNote != null) {
                    Body(homeNote, paper, color = Color.White.copy(alpha = 0.56f), size = 10.sp, lineHeight = 14.sp)
                }
            }
            if (budgetFraction != null && budgetLine != null) {
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(Bone.RadiusFull))
                        .background(Color.White.copy(alpha = 0.18f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(budgetFraction)
                            .fillMaxHeight()
                            .background(Color.White.copy(alpha = 0.90f), RoundedCornerShape(Bone.RadiusFull)),
                    )
                }
                Spacer(Modifier.height(5.dp))
                Body(budgetLine, paper, color = Color.White.copy(alpha = 0.76f), size = 11.sp, lineHeight = 15.sp, tnum = true)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Body("Daily pace $dailyPace", paper, color = Color.White.copy(alpha = 0.86f), size = 12.sp, tnum = true)
                    Body(status, paper, color = Color.White.copy(alpha = 0.64f), size = 11.sp)
                }
                HomeCloseDayAction(paper, onCloseDay, corner = nestedCornerRadius(panelRadius, panelVerticalInset))
            }
        }
    }
}

@Composable
private fun HomeCloseDayAction(paper: Paper, onClick: () -> Unit, corner: Dp = 2.dp) {
    val outline = Color.White.copy(alpha = 0.72f)
    val shape = RoundedCornerShape(corner)
    Row(
        Modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .border(1.dp, outline, shape)
            .tap("Close today") { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Body("Close Day", paper, color = Color.White, size = 12.sp)
        Spacer(Modifier.width(6.dp))
        Icon(Glyph.Chevron, paper, color = Color.White, size = 14.dp)
    }
}

@Composable
private fun HomeQuickActionCard(
    title: String,
    subtitle: String,
    glyph: Glyph,
    paper: Paper,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(Bone.RadiusMedium)
    Row(
        modifier
            .heightIn(min = 64.dp)
            .clip(shape)
            .background(paper.raised, shape)
            .border(Bone.Hairline, paper.edge, shape)
            .tap(title) { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .background(paper.blueWash, CircleShape)
                .border(Bone.Hairline, paper.blueEdge, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(glyph, paper, size = 17.dp, color = paper.blue)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Body(title, paper, color = paper.ink, size = 13.sp, lineHeight = 17.sp)
            Body(subtitle, paper, color = paper.inkSoft, size = 11.sp, lineHeight = 15.sp)
        }
    }
}

@Composable
private fun HomeShortcut(
    glyph: Glyph,
    title: String,
    detail: String,
    paper: Paper,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .tap(title) { onClick() }
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(glyph, paper, size = 19.dp, color = paper.inkSoft)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Title(title, paper, size = 17.sp)
            Spacer(Modifier.height(2.dp))
            Body(detail, paper, color = paper.inkSoft, size = 12.sp, lineHeight = 16.sp)
        }
        Icon(Glyph.Chevron, paper, size = 14.dp, color = paper.inkFaint)
    }
}

// ── 2. Timeline ─────────────────────────────────────────────────────────────

/**
 * The journey, and every day in it.
 *
 * Three blocks in the order a traveller reads them: *which* trip this is (the
 * masthead, and the trip's own name under it), what it has cost so far, and what
 * each day holds.
 *
 * The days are a ledger spine, not a list of cards: a hairline down the margin
 * with a ring for every date, the date set as a printed block, and the state of
 * the day — `IN THE RECORD`, `SETTLED`, `2 TO SETTLE` — stamped beside it. That
 * is the one shape that makes a run of dates read as one continuous record; the
 * same rows stacked as cards read as a feed.
 *
 * The globe behind the masthead is the only picture in the book. It is drawn
 * outside the scroller (see `Page`'s `backdrop`), so it does not slide under the
 * days as they scroll: a watermark that moves is a banner, one that stays is
 * paper.
 */
@Composable
public fun TimelinePage(state: AppUiState, model: AppModel, paper: Paper, wide: Boolean) {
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
            RailFigure("closed", "$closed", paper, 26.sp)
            Spacer(Modifier.height(26.dp))
            RailFigure("open", "${days.size - closed}", paper, 26.sp)
            Spacer(Modifier.height(26.dp))
            Label("the trip as a run of days", paper, color = paper.inkFaint, size = 9.sp, tracking = 1.2.sp)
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
            eyebrow = trip?.displayTitle() ?: "Timeline",
            title = "Timeline",
            paper = paper,
            wide = wide,
            compact = true,
            titleSize = if (wide) 62.sp else 40.sp,
            lede = "The journey and every day in it.",
            trailing = {
                com.ariadne.design.PillButton("Today", paper) { model.go(Route.Record(state.today)) }
            },
        )

        if (days.isEmpty() || trip == null) {
            Spacer(Modifier.height(18.dp))
            Body("A trip has no days until it has dates.", paper, color = paper.inkSoft, size = 15.sp)
            Spacer(Modifier.height(22.dp))
            Action("Start a trip", paper, { model.startEmptyTrip() }, accent = true)
            Spacer(Modifier.height(120.dp))
            return@TabPage
        }

        Spacer(Modifier.height(16.dp))
        // Compact trip summary card at the top of the timeline.
        Leaf(paper = paper, inset = 18.dp, radius = Bone.RadiusMedium) {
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
                            formatHumanRange(trip.startDate, trip.endDate),
                        ).joinToString(" · "),
                        paper,
                        color = paper.inkSoft,
                        size = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Label(
                        if (trip.isClosed) "Trip total" else "Spent so far",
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
                                "No home estimate yet"
                            } else {
                                "≈ ${Money.ofMinor(state.tripHomeTotalMinor).formatWithSymbol(homeCurrency)}"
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
                    journey.reached == 0 -> "Upcoming · ${days.size} days"
                    calendarDay != null && calendarDay > trip.endDate -> "$closed of ${days.size} days closed"
                    else -> "Day ${journey.reached} of ${journey.total} · $closed closed"
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Body(label, paper, color = paper.inkMid, size = 12.sp, tnum = true)
                    if (state.tripPending.isNotEmpty() && !trip.isClosed) {
                        Body(
                            "${state.tripPending.size} waiting",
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
                        .semantics { contentDescription = "$label. Calendar progress." },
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
        MarkHead("Days", paper, trailing = "${days.size} days", topGap = 20.dp)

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
    val word = when {
        phase == TimelinePhase.UPCOMING -> "Upcoming"
        phase == TimelinePhase.TODAY -> when {
            closed -> "Closed"
            pending > 0 -> "Today"
            else -> "Today"
        }
        closed -> "Closed"
        kept == 0 -> "Open"
        pending == 0 -> "Settled"
        else -> "Open"
    }
    val line = when {
        phase == TimelinePhase.UPCOMING -> "Upcoming day"
        kept == 0 -> "No expenses"
        kept == 1 -> "1 expense"
        else -> "$kept expenses"
    }
    val spoken = "${weekdayName(day)}, ${day.humanShort()}, ${word.lowercase()}, ${line.lowercase()}" +
        (if (figure != null) ", $figure" else "")

    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .tap("Open ${weekdayName(day)}, ${day.humanShort()}") { onClick() }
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
                            "${weekdayName(day)}, ${day.humanShort()}",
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
                                label = "Review $pending",
                                filled = true,
                                paper = paper,
                                onClick = onReview,
                            )
                        } else if (kept == 0) {
                            TimelineInlinePill(
                                label = "+ Add",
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

/** "Nov" from a local day, for the date block on the timeline. */
private fun localMonth(day: LocalDay): String = listOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
)[(day.month - 1).coerceIn(0, 11)]

// ── 4. Preferences ──────────────────────────────────────────────────────────

@Composable
private fun PreferencesGroup(
    title: String,
    detail: String,
    paper: Paper,
    content: @Composable ColumnScope.() -> Unit,
) {
    var expanded by rememberSaveable(title) {
        mutableStateOf(title == "Currencies & dates")
    }
    val rotation by animateFloatAsState(if (expanded) 90f else 0f, label = "settings-chevron")
    Leaf(paper = paper, inset = 12.dp, radius = 16.dp, tint = paper.raised, edge = paper.edge) {
        Row(
            Modifier.fillMaxWidth()
                .heightIn(min = 58.dp)
                .tap(if (expanded) "Collapse $title" else "Expand $title") { expanded = !expanded }
                .semantics {
                    contentDescription = "$title settings"
                    role = Role.Button
                    stateDescription = if (expanded) "Expanded" else "Collapsed"
                }
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(3.dp).height(30.dp).background(paper.blue, RoundedCornerShape(2.dp)))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Title(title, paper, size = 18.sp, lineHeight = 22.sp)
                Spacer(Modifier.height(2.dp))
                Body(detail, paper, color = paper.inkSoft, size = 10.5.sp, lineHeight = 15.sp)
            }
            Icon(Glyph.Chevron, paper, size = 13.dp, color = paper.inkSoft,
                modifier = Modifier.rotate(rotation))
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(Modifier.fillMaxWidth().animateContentSize(), content = content)
        }
    }
}

@Composable
public fun PreferencesPage(
    state: AppUiState,
    model: AppModel,
    paper: Paper,
    wide: Boolean,
    lastFailure: String? = null,
) {
    TabPage(
        paper,
        wide,
        railDocked = state.railDocked,
        onToggleRail = { model.toggleRail() },
        rail = {
            Label("on device only", paper, color = paper.inkFaint, size = 9.sp, tracking = 1.2.sp)
            Spacer(Modifier.height(10.dp))
            Label("no account · no sync", paper, color = paper.inkFaint, size = 9.sp, tracking = 1.2.sp)
        },
    ) {
        Masthead(
            number = "04",
            eyebrow = "Ariadne",
            title = "Settings",
            paper = paper,
            wide = wide,
            lede = "Your profile, trip preferences, and local data.",
        )

        Spacer(Modifier.height(24.dp))
        SetupPreferencesSection(state, model, paper)
        Spacer(Modifier.height(14.dp))
        PreferencesGroup("Your profile", "The name shown across Ariadne", paper) {
            LineField(
                label = "display name",
                value = state.displayName,
                placeholder = "Your name",
                paper = paper,
                onChange = model::editProfileName,
                serif = false,
            )
        }
        Spacer(Modifier.height(14.dp))

        // Every row below is a read-out of something real, and the two that can be
        // changed are the two that are actually changeable. A row that says
        // "Date format — 2026-11-23" with no way to set it would be decoration
        // pretending to be a setting; the ones that cannot change say so instead.
        PreferencesGroup("Currencies & dates", "How trip amounts and dates are shown", paper) {

        // Both currencies come from the same catalogue the New trip page uses, so
        // there is one vocabulary for choosing money in the whole app.
        CurrencyField(
            label = "Base currency",
            code = state.trip?.baseCurrency?.code ?: state.homeCurrency,
            note = "Every total is stated in this one",
            glyph = Glyph.Budget,
            paper = paper,
            onChoose = { model.editTripCurrency(it) },
        )
        CurrencyField(
            label = "Home currency",
            code = state.homeCurrency,
            note = "Shared home currency for every trip and report",
            glyph = Glyph.Trip,
            paper = paper,
            onChoose = { model.editTripHomeCurrency(it) },
        )
        PrefReadout(Glyph.Date, "Today", state.today?.humanDate() ?: "—", paper)
        PrefPaper(paper, state.theme) { model.setTheme(it) }
        }

        // ── The exchange rate ────────────────────────────────────────────────
        //
        // Not decoration: without a rate a foreign amount cannot be converted,
        // and every total silently under-reports. The figures are exact scaled
        // integers all the way down; this is the only place a human types one.
        Spacer(Modifier.height(14.dp))
        PreferencesGroup("Exchange rates", "How foreign expenses are converted", paper) {

        val inUse = model.currenciesInUse()
        val foreign = (inUse + state.homeCurrency + listOf("THB", "USD", "EUR", "GBP", "JPY"))
            .filter { it != state.trip?.baseCurrency?.code }
            .distinct()

        // One open field at a time. Two live keyboards' worth of ruled boxes on
        // one page is a form; the page is a ledger with one line you can edit.
        var openCode by remember { mutableStateOf<String?>(null) }

        if (foreign.isEmpty()) {
            Body("Everything so far is already in the base currency.", paper, color = paper.inkFaint, size = 12.sp)
        } else {
            foreign.forEachIndexed { index, code ->
                // Keyed so an opened row's typed text belongs to that currency and
                // does not drift to the next one down when the list changes.
                key(code) {
                    RateRow(
                        code = code,
                        label = model.rateLabel(code),
                        effectiveDate = model.rateDateLabel(code),
                        used = inUse.contains(code),
                        paper = paper,
                        base = state.trip?.baseCurrency?.code ?: "INR",
                        open = openCode == code,
                        onOpen = { openCode = code },
                        onDone = { openCode = null },
                        onSet = { text ->
                            val accepted = model.setFxRate(code, text)
                            if (accepted) openCode = null
                            accepted
                        },
                        onClear = {
                            model.clearFxRate(code)
                            openCode = null
                        },
                    )
                }
                if (index == foreign.lastIndex) Rule(paper)
            }
        }

        if (state.rateError != null) {
            Spacer(Modifier.height(8.dp))
            Body(state.rateError, paper, color = paper.inkMid, size = 12.sp)
        }
        }

        Spacer(Modifier.height(14.dp))
        PreferencesGroup("Your data", "Where this device keeps your record", paper) {
        PrefReadout(Glyph.Ledger, "Storage", "Local to this build", paper)
        Spacer(Modifier.height(12.dp))
        Body(
            state.storageDisclosure,
            paper,
            color = paper.inkMid,
            size = 14.sp,
            lineHeight = 21.sp,
        )
        Spacer(Modifier.height(12.dp))
        Body(
            state.rateDisclosure,
            paper,
            color = paper.inkMid,
            size = 14.sp,
            lineHeight = 21.sp,
        )
        if (state.canFetchRates) {
            Spacer(Modifier.height(12.dp))
            IconAction(Glyph.Ledger, "Fetch exchange rates now", paper) {
                model.refreshRates()
            }
            state.rateError?.let { message ->
                Spacer(Modifier.height(8.dp))
                Body(message, paper, color = paper.inkMid, size = 12.sp)
            }
        }
        Spacer(Modifier.height(16.dp))
        IconAction(Glyph.Ledger, "Export or restore ZIP archive", paper) {
            model.go(Route.DataExport)
        }

        // The honest diagnostic. If anything threw and was swallowed - which is
        // exactly how a dead button happens - it is written here rather than
        // living only in a console nobody has attached to.
        if (lastFailure != null) {
            Spacer(Modifier.height(22.dp))
            SectionBreak("something failed", paper, top = 0.dp)
            Label(lastFailure, paper, color = paper.inkSoft, size = 9.sp, tracking = 0.6.sp)
            Spacer(Modifier.height(6.dp))
            Body(
                "This is the last error the app saw. Nothing was lost; it is written here " +
                    "because a failure that only happens in a log is a failure nobody fixes.",
                paper,
                color = paper.inkFaint,
                size = 12.sp,
                lineHeight = 18.sp,
            )
        }
        }

        Spacer(Modifier.height(14.dp))
        PreferencesGroup("This trip", "Actions for your current journey", paper) {

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(Glyph.Trip, paper, size = 16.dp)
            Spacer(Modifier.width(10.dp))
            Title(state.trip?.displayTitle() ?: "No trip", paper, size = 17.sp)
            Spacer(Modifier.weight(1f))
            Label(
                state.trip?.place ?: "no place set",
                paper,
                color = paper.inkFaint,
                size = 9.sp,
                tracking = 1.3.sp,
            )
        }
        Spacer(Modifier.height(14.dp))

        IconAction(Glyph.Ledger, "See the trip's page", paper) { model.go(Route.Trip) }
        if (state.trip?.isClosed == true) {
            // Closing is not a thing a closed trip can do again; the card is where
            // the finished record lives.
            IconAction(Glyph.Done, "See the card", paper) {
                model.go(Route.TripCard(state.trip.id))
            }
        } else {
            IconAction(Glyph.Done, if (state.trip?.phase == com.ariadne.model.TripPhase.CLOSING) "Continue closing" else "Close the trip", paper) {
                if (state.trip?.phase == com.ariadne.model.TripPhase.CLOSING) model.go(Route.TripCard(state.trip.id)) else model.closeTripIntoCard()
            }
        }

        Spacer(Modifier.height(22.dp))
        Rule(paper, color = paper.edge)
        Spacer(Modifier.height(14.dp))

        if (!state.deleteArmed) {
            IconAction(Glyph.Remove, "Delete this trip", paper, color = paper.inkMid) {
                model.armTripDeletion()
            }
            Spacer(Modifier.height(6.dp))
            Body(
                "Deletes its entries and photographs. Nothing is kept anywhere else, so this " +
                    "is the one action in the app you cannot take back.",
                paper,
                color = paper.inkFaint,
                size = 12.sp,
                lineHeight = 18.sp,
            )
        } else {
            // Armed. The copy says exactly what will go, and the only way out that
            // is not deletion is the quieter of the two controls.
            Label("this deletes everything, now", paper, color = paper.blue, size = 9.sp, tracking = 1.6.sp)
            Spacer(Modifier.height(8.dp))
            Body(
                "Uninstalling or clearing local app data can also remove trips. " +
                    "Export the trip card or a ZIP archive first if you may want to restore it later.",
                paper,
                color = paper.inkFaint,
                size = 12.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Action("Delete for good", paper, { model.deleteTripNow() }, enabled = !state.busy)
                OutlineAction("Keep it", paper, { model.armTripDeletion() })
            }
        }
        }

        Spacer(Modifier.height(96.dp))
    }
}

/**
 * The stock the book is printed on.
 *
 * Three choices, as chips — not a switch, because "System" is a real third answer
 * and a switch has only two. The note under the label says what the current one
 * means, which is the difference between a setting and a riddle.
 */
@Composable
private fun PrefPaper(
    paper: Paper,
    theme: Settings.Theme,
    onChoose: (Settings.Theme) -> Unit,
) {
    val options = listOf(
        Settings.Theme.LIGHT to "Light",
        Settings.Theme.SYSTEM to "System",
        Settings.Theme.DARK to "Night",
    )
    val note = when (theme) {
        Settings.Theme.LIGHT -> "Light paper, always"
        Settings.Theme.SYSTEM -> "Follows this device's light or dark setting"
        Settings.Theme.DARK -> "Night paper: the same design on dark stock"
    }
    Column {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Glyph.Paper, paper, size = 16.dp, color = paper.inkSoft)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Title("Paper", paper, size = 17.sp)
                Spacer(Modifier.height(3.dp))
                Label(note, paper, color = paper.inkFaint, size = 9.sp, tracking = 1.1.sp)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val chipShape = RoundedCornerShape(LocalContainerInnerRadius.current ?: 2.dp)
            options.forEach { (value, text) ->
                val chosen = value == theme
                Box(
                    Modifier
                        .heightIn(min = 44.dp)
                        .clip(chipShape)
                        .border(Bone.Hairline, if (chosen) paper.blue else paper.edge, chipShape)
                        .tap("Choose $text") { onChoose(value) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Label(
                        text,
                        paper,
                        color = if (chosen) paper.blue else paper.inkSoft,
                        size = 9.sp,
                        tracking = 1.2.sp,
                    )
                }
            }
        }
        Rule(paper)
    }
}

/**
 * One exchange rate, as a sentence.
 *
 * "1 THB = [ 2.5 ] INR" is the form a traveller can check against a receipt or a
 * board at the airport. The alternative - two abstract numbers - is what an
 * engineer would write and what nobody can verify.
 *
 * When a rate is on file the field shows it and the row carries the pair; when
 * one is not, the row says so plainly, because a missing rate is the difference
 * between a total that is right and a total that is quietly wrong.
 */
@Composable
private fun RateRow(
    code: String,
    label: String?,
    effectiveDate: String?,
    used: Boolean,
    paper: Paper,
    base: String,
    open: Boolean,
    onOpen: () -> Unit,
    onDone: () -> Unit,
    onSet: (String) -> Boolean,
    onClear: () -> Unit,
) {
    var text by remember { mutableStateOf("") }
    var refused by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }

    // Opening the row is what asks for the keyboard; closing it throws away a
    // half-typed rate rather than leaving it to look like a saved one.
    LaunchedEffect(open) {
        if (open) focus.requestFocus() else {
            text = ""
            refused = false
        }
    }

    Column(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(26.dp)) {
                Icon(Glyph.Budget, paper, size = 15.dp, color = paper.inkSoft)
            }
            Title(code, paper, size = 17.sp)
            Spacer(Modifier.width(10.dp))
            if (used) {
                // Marks the currencies this trip actually holds, so the list is
                // not four speculative rows.
                Tick(paper, width = 14.dp, color = paper.blue)
            }
            Spacer(Modifier.weight(1f))
            if (label != null) {
                QuietAction("Clear", paper, onClear, color = paper.inkFaint)
            }
        }
        Spacer(Modifier.height(8.dp))
        if (!open) {
            // A closed row still says what is true; only the field is put away.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Label(
                        label ?: if (used) {
                            "no rate on file — this currency is not being converted"
                        } else {
                            "no rate on file"
                        },
                        paper,
                        color = paper.inkSoft,
                        size = 9.5.sp,
                        tracking = 1.2.sp,
                    )
                    if (label != null && effectiveDate != null) {
                        Spacer(Modifier.height(3.dp))
                        Label(
                            "rate dated $effectiveDate",
                            paper,
                            color = paper.inkFaint,
                            size = 9.sp,
                            tracking = 0.8.sp,
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                QuietAction(if (label == null) "Set rate" else "Change", paper, onOpen, color = paper.blue)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label("1 $code =", paper, color = paper.inkSoft, size = 10.sp, tracking = 1.2.sp)
                Spacer(Modifier.width(12.dp))
                // The field is the thing you have to find and hit, so it is a ruled
                // box with a visible baseline rather than a line of floating type.
                val rateFieldShape = RoundedCornerShape(LocalContainerInnerRadius.current ?: 2.dp)
                Box(
                    Modifier
                        .width(104.dp)
                        .clip(rateFieldShape)
                        .background(paper.sunk, rateFieldShape)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                ) {
                    BasicTextField(
                        value = text,
                        onValueChange = { v ->
                            text = v.filter { it.isDigit() || it == '.' }.take(12)
                            refused = false
                        },
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(
                            fontFamily = Bone.Sans,
                            fontSize = 16.sp,
                            color = paper.ink,
                        ),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(paper.ink),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                    if (text.isEmpty()) {
                        Label("rate", paper, color = paper.inkFaint, size = 10.sp, tracking = 1.2.sp)
                    }
                }
                Spacer(Modifier.width(10.dp))
                Label(base, paper, color = paper.inkSoft, size = 10.sp, tracking = 1.2.sp)
                Spacer(Modifier.weight(1f))
                if (text.isNotEmpty()) {
                    QuietAction("Set", paper, {
                        val accepted = onSet(text)
                        refused = !accepted
                        if (accepted) text = ""
                    }, color = paper.blue)
                }
                QuietAction("Cancel", paper, onDone, color = paper.inkFaint)
            }
            Spacer(Modifier.height(6.dp))
            Label(
                if (refused) "not a number" else label ?: "no rate on file",
                paper,
                // Every state of a rate row is information, so every state is legible.
                // inkGhost is for line work, never for a sentence.
                color = paper.inkSoft,
                size = 9.5.sp,
                tracking = 1.2.sp,
            )
        }
    }
}

/** A setting that is a fact, not a choice. It says so rather than pretending. */
@Composable
private fun PrefReadout(glyph: Glyph, label: String, value: String, paper: Paper) {
    // Same block as the index rows on the front page: glyph in the hanging
    // margin, title, a figure set in the sans face. A read-out is simply a row
    // that does nothing when tapped, which is why it is the shared one with a
    // no-op rather than a second copy that looks almost the same.
    NavRow(glyph, label, value, paper, onClick = {})
    Rule(paper)
}

/** An icon and a tracked label that is a control. Nothing about it is a link blue. */
@Composable
private fun IconAction(
    glyph: Glyph,
    text: String,
    paper: Paper,
    color: androidx.compose.ui.graphics.Color? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
            .tap(text, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(glyph, paper, size = 16.dp, color = color ?: paper.inkSoft)
        Spacer(Modifier.width(12.dp))
        Label(text, paper, color = color ?: paper.ink, size = 10.sp, tracking = 1.5.sp)
    }
}

