package com.ariadne.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.ariadne.design.Reveal
import com.ariadne.design.Rule
import com.ariadne.design.Numeral
import com.ariadne.design.OutlineAction
import com.ariadne.design.Page
import com.ariadne.design.RailFigure
import com.ariadne.design.SectionHead
import com.ariadne.design.Glyph
import com.ariadne.design.Icon
import com.ariadne.design.Paper
import com.ariadne.design.QuietAction
import com.ariadne.design.Title
import com.ariadne.design.TravelGlobeArtwork
import com.ariadne.model.CurrencyCode
import com.ariadne.model.LocalDay
import com.ariadne.model.Money
import com.ariadne.model.dayRange
import com.ariadne.design.tap


@Composable
public fun HomePage(state: AppUiState, model: AppModel, paper: Paper, wide: Boolean) {
    val t = language()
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
                    if (model.hasHappened(state.today)) t.text(AppTextKey.RailToday) else t.text(AppTextKey.RailStarts),
                    state.today?.iso ?: "—",
                    paper,
                    13.sp,
                )
                Spacer(Modifier.height(22.dp))

                RailFigure(t.text(AppTextKey.Days), "${dayRange(trip.startDate, trip.endDate).size}", paper, 26.sp)
                Spacer(Modifier.height(4.dp))
                Label(t.text(AppTextKey.RailClosedDays, "count" to state.dayCards.count { it.isClosed }), paper, color = paper.inkFaint, size = 9.sp, tracking = 1.2.sp)
                Spacer(Modifier.height(26.dp))
                // The same number the dock's badge counts, from the same list: the
                // rail used to say "waiting today" and count only the day that
                // happened to be open, while the badge counted the whole trip — so on
                // a trip with an old unsettled day the two disagreed by exactly that
                // day. One scope, named: the trip, and then today underneath it.
                RailFigure(t.text(AppTextKey.Waiting), "${state.tripPending.size}", paper, 26.sp)
                Spacer(Modifier.height(4.dp))
                Label(t.text(AppTextKey.HomeAcrossThisTrip), paper, color = paper.inkFaint, size = 9.sp, tracking = 1.2.sp)
                Spacer(Modifier.height(10.dp))
                Label(
                    t.text(AppTextKey.HomeDayCount, "count" to state.stack.size),
                    paper,
                    color = paper.inkFaint,
                    size = 9.sp,
                    tracking = 1.2.sp,
                )
            }
        },
    ) {
        HomeHero(
            title = trip?.displayTitle()
                ?: if (state.trips.isEmpty()) t.text(AppTextKey.HomeSomewhereNew) else t.text(AppTextKey.HomeChooseTrip),
            paper = paper,
            wide = wide,
            compact = trip != null,
        )

        if (trip == null) {
            Spacer(Modifier.height(28.dp))
            Body(
                if (state.trips.isEmpty()) t.text(AppTextKey.HomeNoTripsBody) else t.text(AppTextKey.HomeAllTripsClosedBody),
                paper,
                serif = true,
                color = paper.inkSoft,
                size = 18.sp,
                lineHeight = 27.sp,
            )
            Spacer(Modifier.height(30.dp))
            Action(t.text(AppTextKey.HomeCreateTrip), paper, { model.startEmptyTrip() }, accent = true)
            Spacer(Modifier.height(12.dp))
            if (state.trips.isEmpty()) {
                QuietAction(t.text(AppTextKey.HomeOpenRegister), paper, { model.go(Route.Trips) }, color = paper.inkSoft)
            }
            return@TabPage
        }

        // A finished trip is read, not photographed. Home says so and offers the
        // two real places: its card, and the register where another trip begins.
        if (closedTrip != null) {
            Spacer(Modifier.height(26.dp))
            Body(
                t.text(AppTextKey.HomeTripClosedBody),
                paper,
                serif = true,
                color = paper.inkSoft,
                size = 18.sp,
                lineHeight = 27.sp,
            )
            Spacer(Modifier.height(28.dp))
            Action(t.text(AppTextKey.HomeSeeCard), paper, { model.go(Route.TripCard(closedTrip.id)) }, accent = true)
            Spacer(Modifier.height(12.dp))
            OutlineAction(t.text(AppTextKey.HomeTheRegister), paper, { model.go(Route.Trips) })
            return@TabPage
        }

        val elapsedDays = state.today?.let { today ->
            when {
                today < trip.startDate -> 0
                today > trip.endDate -> dayRange(trip.startDate, trip.endDate).size
                else -> trip.startDate.daysUntil(today) + 1
            }
        } ?: 0
        val dailyAverage = if (elapsedDays > 0) {
            t.text(AppTextKey.HomeAvgPerDay, "amount" to Money.ofMinor(state.tripTotalMinor / elapsedDays).formatWithSymbol(trip.baseCurrency))
        } else {
            t.text(AppTextKey.HomeAveragePerDayNone)
        }
        HomeBalancePanel(
            amount = Money.ofMinor(state.tripTotalMinor)
                .formatWithSymbol(trip.baseCurrency),
            status = dailyAverage,
            homeAmount = if (trip.baseCurrency == CurrencyCode.of(state.homeCurrency)) null else if (state.tripHomeTotalMinor == 0L && state.tripHomeUnconvertedCount > 0) {
                t.text(AppTextKey.NoRateHere)
            } else {
                t.text(AppTextKey.HomeHomeEstimate,
                    "amount" to Money.ofMinor(state.tripHomeTotalMinor).formatWithSymbol(CurrencyCode.of(state.homeCurrency)),
                    "code" to state.homeCurrency)
            },
            homeNote = if (state.tripHomeUnconvertedCount > 0) t.text(AppTextKey.HomeWithoutRate, "count" to state.tripHomeUnconvertedCount) else null,
            paper = paper,
            wide = wide,
            onCloseDay = { model.openCloseDay(state.today) },
        )
        Spacer(Modifier.height(14.dp))
        HomeManualEntry(
            paper = paper,
            onClick = { model.go(Route.ManualEntry) },
            onVoiceClick = model::openManualEntryWithVoice,
            voiceDescription = t.text(AppTextKey.NavAddVoiceExpense),
        )
        Spacer(Modifier.height(22.dp))
        HomeTripHeading(
            start = trip.startDate,
            end = trip.endDate,
            paper = paper,
        )
        Spacer(Modifier.height(8.dp))

        // The shelf, first: everything else on this page is about the trip you are
        // in, and this is the way out of it.
        Reveal(0) {
            HomeShortcut(
                glyph = Glyph.Trip,
                title = t.text(AppTextKey.HomeTripsRow),
                detail = if (state.trips.size <= 1) t.text(AppTextKey.HomeTheRegisterLower) else t.text(AppTextKey.HomeRegisterCount, "count" to state.trips.size),
                paper = paper,
                onClick = { model.go(Route.Trips) },
            )
        }
        Spacer(Modifier.height(4.dp))

        // The index settles in, one row behind the next. Each row is a Reveal, so
        // the page arrives as a composed set rather than as a block that appears.
        Reveal(1) {
            HomeShortcut(
                glyph = Glyph.Date,
                title = t.text(AppTextKey.TimelineTitle),
                detail = t.text(AppTextKey.HomeDaysClosed, "closed" to state.dayCards.count { it.isClosed }, "total" to state.dayCards.size),
                paper = paper,
                onClick = { model.go(Route.Days) },
            )
        }
        Spacer(Modifier.height(4.dp))
        Reveal(2) {
            HomeShortcut(
                glyph = Glyph.Record,
                title = t.text(AppTextKey.HomeTheRecord),
                detail = t.text(AppTextKey.HomeKeptToday, "count" to state.dayCaptures.size),
                paper = paper,
                onClick = { model.go(Route.Record(state.today)) },
            )
        }
        Spacer(Modifier.height(4.dp))
        Reveal(3) {
            HomeShortcut(
                glyph = Glyph.Search,
                title = t.text(AppTextKey.HomeSearchWhatYouKept),
                detail = t.text(AppTextKey.HomeSearchCaption),
                paper = paper,
                onClick = { model.go(Route.Search) },
            )
        }
        Spacer(Modifier.height(24.dp))
        SectionHead("III", t.text(AppTextKey.HomeRecentEntries), paper, trailing = t.text(AppTextKey.HomeAcrossThisTrip))
        val recent = state.dayCapturesAll.values.flatten()
            .sortedByDescending { it.createdAt }
            .take(4)
        if (recent.isEmpty()) {
            Body(
                t.text(AppTextKey.HomeEmptyRecords),
                paper,
                color = paper.inkFaint,
                size = 12.sp,
                lineHeight = 18.sp,
            )
        } else {
            recent.forEach { capture ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .tap(t.text(AppTextKey.HomeOpenThisPhotograph)) { model.openDetail(capture.id) }
                        .semantics {
                            contentDescription = t.text(AppTextKey.HomeOpenPhotoNamed, "title" to model.titleOf(capture), "date" to capture.localDate.iso)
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
                        Label(capture.localDate.iso, paper, color = paper.inkFaint, size = 9.sp)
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
            t.text(AppTextKey.HomePrivacyLine),
            paper,
            color = paper.inkFaint,
            size = 12.sp,
            lineHeight = 19.sp,
        )
        Spacer(Modifier.height(96.dp))
    }
}

@Composable
private fun HomeHero(title: String, paper: Paper, wide: Boolean, compact: Boolean) {
    val t = language()
    val heroHeight = when {
        compact && wide -> 218.dp
        compact -> 157.dp
        wide -> 218.dp
        else -> 190.dp
    }
    val titleSize = when {
        title.length > 18 -> if (wide) 48.sp else 38.sp
        title.length > 12 -> if (wide) 56.sp else 46.sp
        else -> if (wide) 72.sp else 62.sp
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
                    // Keep the full artwork ratio behind the hero. The
                    // required-size child is centred by Compose, so this offset
                    // places its plane and globe limb in the visible band.
                    .offset(y = 72.dp)
                    .requiredSize(
                        width = if (wide) 350.dp else 310.dp,
                        height = if (wide) 657.dp else 581.dp,
                    ),
                opacity = if (paper.isNight) 0.3f else 0.92f,
            )
        }
        Box(Modifier.fillMaxSize()) {
            // Protect the trip name without veiling the plane.
            Box(
                Modifier.fillMaxSize().background(
                    Brush.horizontalGradient(
                        0f to paper.bg.copy(alpha = 0.99f),
                        0.45f to paper.bg.copy(alpha = 0.94f),
                        0.66f to paper.bg.copy(alpha = 0.28f),
                        0.84f to Color.Transparent,
                        1f to Color.Transparent,
                    ),
                ),
            )
            // Let the globe dissolve into the page at the bottom of the hero.
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to paper.bg.copy(alpha = 0.94f),
                            0.08f to paper.bg.copy(alpha = 0.62f),
                            0.20f to paper.bg.copy(alpha = 0.14f),
                            0.30f to Color.Transparent,
                            0.48f to Color.Transparent,
                            0.66f to paper.bg.copy(alpha = 0.08f),
                            0.80f to paper.bg.copy(alpha = 0.30f),
                            0.92f to paper.bg.copy(alpha = 0.68f),
                            1f to paper.bg,
                        ),
                    ),
                ),
            )
            // The art washes past the scroll rail, then into the page stock.
            Box(
                Modifier.fillMaxSize().background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0f to Color.Transparent,
                            0.72f to Color.Transparent,
                            0.84f to paper.bg.copy(alpha = 0.10f),
                            0.93f to paper.bg.copy(alpha = 0.42f),
                            1f to paper.bg.copy(alpha = 0.88f),
                        ),
                    ),
                ),
            )
        }
        Column(Modifier.fillMaxSize().padding(top = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label("01", paper, color = paper.inkFaint, size = 9.sp, tracking = 1.6.sp)
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier
                        .width(18.dp)
                        .height(Bone.Hairline)
                        .background(paper.edgeStrong),
                )
                Spacer(Modifier.width(10.dp))
                Label("Ariadne", paper, color = paper.inkSoft, size = 9.sp, tracking = 1.6.sp)
            }
            Spacer(Modifier.height(if (wide) 22.dp else if (compact) 10.dp else 18.dp))
            Title(
                title,
                paper,
                size = titleSize,
                italic = true,
                lineHeight = titleSize * 0.98f,
                modifier = Modifier.padding(start = 8.dp).offset(x = 2.dp, y = 2.dp),
            )
            Spacer(Modifier.height(1.dp))
            Label(
                t.text(AppTextKey.HomeTagline),
                paper,
                color = paper.inkFaint,
                size = 10.sp,
                tracking = 1.5.sp,
            )
        }
    }
}

@Composable
private fun HomeBalancePanel(
    amount: String,
    status: String,
    homeAmount: String?,
    homeNote: String?,
    paper: Paper,
    wide: Boolean,
    onCloseDay: () -> Unit,
) {
    val t = language()
    // The panel and the pressed blue are one value, so the two darks on this page
    // cannot drift apart in a later edit.
    val navy = paper.bluePressed
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .then(
                if (wide) {
                    Modifier
                } else {
                    Modifier.layout { measurable, constraints ->
                        val bleed = 6.dp.roundToPx()
                        val expandedWidth = constraints.maxWidth + bleed * 2
                        val placeable = measurable.measure(
                            constraints.copy(minWidth = expandedWidth, maxWidth = expandedWidth),
                        )
                        layout(constraints.maxWidth, placeable.height) {
                            placeable.place(-bleed, 0)
                        }
                    }
                },
            )
            .fillMaxWidth()
            .shadow(8.dp, shape)
            .clip(shape)
            .background(navy),
    ) {
        TravelGlobeArtwork(
            contentScale = ContentScale.Crop,
            alignment = BiasAlignment(horizontalBias = 1f, verticalBias = 0.42f),
            modifier = Modifier.matchParentSize(),
            opacity = 0.18f,
        )
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).background(Color.White, CircleShape))
                Spacer(Modifier.width(9.dp))
                Body(t.text(AppTextKey.SpentSoFar), paper, color = Color.White, size = 13.sp)
            }
            Spacer(Modifier.height(1.dp))
            Title(
                amount,
                paper,
                color = Color.White,
                size = if (amount.length > 14) 34.sp else if (wide) 46.sp else 40.sp,
            )
            if (homeAmount != null) {
                Spacer(Modifier.height(1.dp))
                Body(homeAmount, paper, color = Color.White.copy(alpha = 0.76f), size = 10.sp, lineHeight = 14.sp)
                if (homeNote != null) {
                    Body(homeNote, paper, color = Color.White.copy(alpha = 0.56f), size = 9.sp, lineHeight = 12.sp)
                }
            }
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Body(status, paper, color = Color.White.copy(alpha = 0.68f), size = 12.sp)
                Spacer(Modifier.weight(1f))
                HomeCloseDayAction(paper, onCloseDay)
            }
        }
    }
}

@Composable
private fun HomeCloseDayAction(paper: Paper, onClick: () -> Unit) {
    val t = language()
    val outline = Color.White.copy(alpha = 0.72f)
    val shape = RoundedCornerShape(2.dp)
    Row(
        Modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .border(1.dp, outline, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Body(t.text(AppTextKey.TimelineReviewToday), paper, color = Color.White, size = 12.sp)
        Spacer(Modifier.width(7.dp))
        Icon(Glyph.Chevron, paper, color = Color.White, size = 14.dp)
    }
}

@Composable
private fun HomeManualEntry(
    paper: Paper,
    onClick: () -> Unit,
    onVoiceClick: () -> Unit,
    voiceDescription: String,
) {
    val t = language()
    val shape = RoundedCornerShape(Bone.RadiusFull)
    Row(
        Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(shape)
            .background(paper.raised.copy(alpha = 0.82f))
            .border(1.dp, paper.edgeStrong, shape)
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).fillMaxSize()
                .tap(t.text(AppTextKey.HomeAddManually), onClick = onClick)
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(26.dp).background(paper.blue, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Body("+", paper, color = paper.onBlue, size = 19.sp, lineHeight = 20.sp)
            }
            Spacer(Modifier.width(12.dp))
            Body(t.text(AppTextKey.HomeAddManually), paper, color = paper.blue, size = 14.sp)
        }
        Spacer(Modifier.width(6.dp))
        MicDisc(
            paper = paper,
            listening = false,
            description = voiceDescription,
            extent = 36.dp,
            onClick = onVoiceClick,
        )
    }
}

@Composable
private fun HomeTripHeading(start: LocalDay, end: LocalDay, paper: Paper) {
    val t = language()
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Label("II", paper, color = paper.inkFaint, size = 9.sp, tracking = 1.4.sp)
                Spacer(Modifier.width(10.dp))
                Title(t.text(AppTextKey.HomeTheTrip), paper, size = 19.sp)
            }
            Spacer(Modifier.width(10.dp))
            Label(localizedDateRange(start, end), paper, color = paper.inkSoft, size = 9.sp)
        }
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .padding(start = 22.dp)
                .width(68.dp)
                .height(Bone.Hairline)
                .background(paper.edgeStrong),
        )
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
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clip(shape)
            .background(paper.raised.copy(alpha = 0.92f), shape)
            .border(Bone.Hairline, paper.edge.copy(alpha = 0.8f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(36.dp).background(paper.blueWash, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(glyph, paper, size = 18.dp, color = paper.blue)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Title(title, paper, size = 16.sp)
            Spacer(Modifier.height(2.dp))
            Label(detail, paper, color = paper.inkFaint, size = 8.sp, tracking = 0.8.sp)
        }
        Body("›", paper, color = paper.inkFaint, size = 22.sp)
    }
}

@Suppress("unused")
@Composable
private fun HomeTopBar(
    displayName: String,
    paper: Paper,
    onOpenTrips: () -> Unit,
    onOpenSearch: () -> Unit,
) {
    val t = language()
    val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A"
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            Modifier
                .clip(RoundedCornerShape(Bone.RadiusFull))
                .tap(t.text(AppTextKey.NavManageTrips)) { onOpenTrips() }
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
                .tap(t.text(AppTextKey.NavSearch)) { onOpenSearch() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Glyph.Search, paper, size = 16.dp, color = paper.inkMid)
        }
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
