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
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import com.ariadne.app.TimelinePhase
import com.ariadne.app.timelinePhase
import com.ariadne.app.journeyProgress
import com.ariadne.app.AppModel
import com.ariadne.app.AppUiState
import com.ariadne.app.AppTextKey
import com.ariadne.app.Route
import com.ariadne.app.language
import com.ariadne.app.displayPlace
import com.ariadne.app.displayTitle
import com.ariadne.app.formatHumanRange
import com.ariadne.app.humanDate
import com.ariadne.app.humanShort
import com.ariadne.design.Action
import com.ariadne.design.Body
import com.ariadne.design.Bone
import com.ariadne.design.Optical
import com.ariadne.design.ScrollRail
import com.ariadne.design.Label
import com.ariadne.design.Leaf
import com.ariadne.design.LocalReadingTypeface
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
import com.ariadne.design.DayMark
import com.ariadne.design.Icon
import com.ariadne.design.Paper
import com.ariadne.design.PillButton
import com.ariadne.design.PageTitle
import com.ariadne.design.RowTitle
import com.ariadne.design.Money
import com.ariadne.design.QuietAction
import com.ariadne.design.SegmentedControl
import com.ariadne.design.Tick
import com.ariadne.design.Title
import com.ariadne.design.Fade
import com.ariadne.design.TravelGlobeArtwork
import com.ariadne.model.CurrencyCatalog
import com.ariadne.model.CurrencyCode
import com.ariadne.model.DayCounts
import com.ariadne.model.DayState
import com.ariadne.model.DaySummary
import com.ariadne.model.dayStateOf
import com.ariadne.model.homeDayLineParts
import com.ariadne.model.LocalDay
import com.ariadne.model.Money
import com.ariadne.model.Settings
import com.ariadne.model.dayRange
import com.ariadne.design.tap
import androidx.compose.ui.text.font.FontWeight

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
    // The one place this page asks for words. Every literal below is a key now; the
    // English it used to be lives in tools/i18n/keys.txt beside its eleven translations.
    val t = language()
    val trip = state.trip
    val closedTrip = trip?.takeIf { it.isClosed }
    // The home microphone goes straight to the shared manual-entry page, which starts
    // listening itself. It used to open a panel whose whole content was "close me and
    // navigate", so this is one composable and one state variable fewer.
    TabPage(
        paper,
        wide,
        railDocked = state.railDocked,
        onToggleRail = { model.toggleRail() },
        rail = {
            if (trip != null) {
                // A trip that has not begun has no "today" inside it: the date in
                // the rail is the day it starts, and it says so.
                RailFigure(
                    t.text(if (model.hasHappened(state.today)) AppTextKey.Today else AppTextKey.Upcoming),
                    state.today?.humanShort() ?: "—",
                    paper,
                    13.sp,
                )
                Spacer(Modifier.height(22.dp))

                RailFigure(t.text(AppTextKey.Days), "${dayRange(trip.startDate, trip.endDate).size}", paper, 26.sp)
                Spacer(Modifier.height(4.dp))
                Label(
                    t.text(AppTextKey.RailClosedDays, "count" to state.dayCards.count { it.isClosed }),
                    paper, color = paper.inkFaint, size = 9.sp, tracking = 1.2.sp,
                )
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
        HomeTopBar(
            displayName = state.displayName,
            paper = paper,
            onOpenTrips = { model.go(Route.Trips) },
            onOpenSearch = { model.go(Route.Search) },
        )
        Spacer(Modifier.height(8.dp))
        HomeHero(
            title = trip?.displayTitle()
                ?: t.text(if (state.trips.isEmpty()) AppTextKey.HomeSomewhereNew else AppTextKey.HomeChooseTrip),
            subtitle = trip?.let {
                val totalDays = dayRange(it.startDate, it.endDate).size
                val dayNum = state.today?.let { today ->
                    if (today >= it.startDate && today <= it.endDate) {
                        it.startDate.daysUntil(today) + 1
                    } else null
                }
                if (dayNum != null) formatHumanRange(it.startDate, it.endDate) + " · " +
                    t.text(AppTextKey.HomeDayOfTrip, "day" to dayNum, "total" to totalDays)
                else formatHumanRange(it.startDate, it.endDate) + " · " +
                    t.text(AppTextKey.HomeTripDays, "count" to totalDays)
            } ?: t.text(AppTextKey.HomeTagline),
            paper = paper,
            wide = wide,
            compact = trip != null,
        )

        if (trip == null) {
            Spacer(Modifier.height(24.dp))
            Body(
                t.text(
                    if (state.trips.isEmpty()) AppTextKey.HomeNoTripsBody
                    else AppTextKey.HomeAllTripsClosedBody,
                ),
                paper,
                color = paper.inkSoft,
                size = 15.sp,
                lineHeight = 23.sp,
            )
            Spacer(Modifier.height(28.dp))
            Action(t.text(AppTextKey.HomeCreateTrip), paper, { model.startEmptyTrip() }, accent = true)
            Spacer(Modifier.height(12.dp))
            if (state.trips.isEmpty()) {
                OutlineAction(t.text(AppTextKey.HomeOpenRegister), paper, { model.go(Route.Trips) })
            }
            return@TabPage
        }

        // A finished trip is read, not photographed. Home says so and offers the
        // two real places: its card, and the register where another trip begins.
        if (closedTrip != null) {
            Spacer(Modifier.height(24.dp))
            Body(
                t.text(AppTextKey.HomeTripClosedBody),
                paper,
                color = paper.inkSoft,
                size = 15.sp,
                lineHeight = 23.sp,
            )
            Spacer(Modifier.height(26.dp))
            Action(t.text(AppTextKey.HomeSeeCard), paper, { model.go(Route.TripCard(closedTrip.id)) }, accent = true)
            Spacer(Modifier.height(12.dp))
            OutlineAction(t.text(AppTextKey.HomeTheRegister), paper, { model.go(Route.Trips) })
            return@TabPage
        }

        // The Home hero's second line: what is on the day, never a word borrowed from
        // another screen's vocabulary. "Today settled" beside a Close Day button on a
        // day holding nothing was the sentence this replaces.
        val todayCounts = DayCounts.of(state.dayCaptures)
        val todayState = dayStateOf(closed = state.dayCards.any { it.localDate == state.today && it.isClosed }, counts = todayCounts)
        // The day's line, in the reader's words: the model says which of the four
        // situations the day is in, the page says it.
        val dayParts = homeDayLineParts(todayState, todayCounts)
        val dayLine = when {
            dayParts.closed && dayParts.counts.kept == 0 -> t.text(AppTextKey.DayClosedNothing)
            dayParts.closed -> t.text(AppTextKey.DayClosedKept, "count" to dayParts.counts.kept)
            dayParts.counts.kept == 0 -> t.text(
                if (dayParts.nothingToday) AppTextKey.NothingKeptToday else AppTextKey.NothingKeptYet,
            )
            dayParts.counted -> t.text(
                AppTextKey.DayKeptNothingWaiting, "kept" to dayParts.counts.kept,
            )
            else -> t.text(
                AppTextKey.DayKeptWaiting,
                "kept" to dayParts.counts.kept - dayParts.counts.waiting,
                "waiting" to dayParts.counts.waiting,
            )
        }
        val budgetMinor = trip.budgetMinor
        val budgetFraction = if (budgetMinor != null && budgetMinor > 0L) {
            (state.tripTotalMinor.toFloat() / budgetMinor.toFloat()).coerceIn(0f, 1f)
        } else null
        val budgetLine = if (budgetMinor != null && budgetMinor > 0L) {
            val remaining = budgetMinor - state.tripTotalMinor
            val totalFmt = Money.ofMinor(budgetMinor).formatWithSymbol(trip.baseCurrency)
            if (remaining >= 0L) {
                t.text(
                    AppTextKey.HomeBudgetLine,
                    "total" to totalFmt,
                    "rest" to Money.ofMinor(remaining).formatWithSymbol(trip.baseCurrency),
                )
            } else {
                t.text(
                    AppTextKey.HomeBudgetOver,
                    "total" to totalFmt,
                    "over" to Money.ofMinor(-remaining).formatWithSymbol(trip.baseCurrency),
                )
            }
        } else null

        HomeBalancePanel(
            amount = Money.ofMinor(state.tripTotalMinor).formatWithSymbol(trip.baseCurrency),
            todayAmount = Money.ofMinor(state.dayTotalMinor)
                .formatWithSymbol(CurrencyCode.of(state.dayCurrency)),
            budgetFraction = budgetFraction,
            budgetLine = budgetLine,
            status = if (!model.hasHappened(state.today)) t.text(AppTextKey.HomeTripNotStarted) else dayLine,
            hasBudget = budgetMinor != null && budgetMinor > 0L,
            onSetBudget = { model.go(Route.Budget) },
            waiting = todayCounts.waiting,
            homeAmount = if (trip.baseCurrency == CurrencyCode.of(state.homeCurrency)) null else if (state.tripHomeTotalMinor == 0L && state.tripHomeUnconvertedCount > 0) {
                t.text(AppTextKey.NoRateHere)
            } else {
                t.text(
                    AppTextKey.HomeHomeEstimate,
                    "amount" to Money.ofMinor(state.tripHomeTotalMinor).formatWithSymbol(CurrencyCode.of(state.homeCurrency)),
                    "code" to state.homeCurrency,
                )
            },
            homeNote = if (state.tripHomeUnconvertedCount > 0) {
                t.text(AppTextKey.HomeWithoutRate, "count" to state.tripHomeUnconvertedCount)
            } else null,
            paper = paper,
            wide = wide,
            // The day is due at nightfall, or the moment it has something on it.
            filledWhenDue = todayCounts.kept > 0 ||
                (model.hasHappened(state.today) && (model.hourOfDay() ?: 12) >= 18),
            onCloseDay = { model.openCloseDay(state.today) },
            onOpenWaiting = { model.go(Route.Record(state.today)) },
        )
        Spacer(Modifier.height(14.dp))
        // One wide pill and the microphone beside it, which is the row this page had
        // before it was split into two equal cards: "Add manually" and "Voice note"
        // side by side made the microphone look like a second door to the same room
        // when it is the same page with the listening already started.
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HomeAddCard(
                paper = paper,
                modifier = Modifier.weight(1f),
                onClick = { model.go(Route.ManualEntry) },
            )
            MicDisc(
                paper = paper,
                listening = false,
                description = t.text(AppTextKey.HomeVoiceHint),
                extent = 56.dp,
                onClick = { model.openManualEntryWithVoice() },
            )
        }
        Spacer(Modifier.height(20.dp))

        // ── The Trip ─────────────────────────────────────────────────────────
        //
        // A heading with the trip's own dates on the right, and under it the four
        // destinations in the book's row language: a serif name, a tracked caption
        // that says what is behind it, and a chevron. This is the page's table of
        // contents, and it is one card rather than three, because four rows of the
        // same shape read as an index and three cards read as a feed.
        MarkHead(t.text(AppTextKey.HomeTheTrip), paper, trailing = formatHumanRange(trip.startDate, trip.endDate), topGap = 26.dp)
        Leaf(paper = paper, inset = 16.dp, radius = Bone.RadiusMedium) {
            val closedDays = state.dayCards.count { it.isClosed }
            HomeLedgerRow(
                glyph = Glyph.Trip,
                title = t.text(AppTextKey.HomeTripsRow),
                caption = if (state.trips.size == 1) t.text(AppTextKey.HomeTheRegisterLower)
                else t.text(AppTextKey.HomeRegisterCount, "count" to state.trips.size),
                paper = paper,
                onClick = { model.go(Route.Trips) },
            )
            Rule(paper, color = paper.edge.copy(alpha = 0.7f))
            HomeLedgerRow(
                glyph = Glyph.Date,
                title = t.text(AppTextKey.TimelineTitle),
                caption = t.text(
                    AppTextKey.HomeDaysClosed,
                    "closed" to closedDays,
                    "total" to state.dayCards.size,
                ),
                paper = paper,
                onClick = { model.go(Route.Days) },
            )
            Rule(paper, color = paper.edge.copy(alpha = 0.7f))
            HomeLedgerRow(
                glyph = Glyph.Record,
                title = t.text(AppTextKey.HomeTheRecord),
                caption = if (todayCounts.kept == 0) t.text(AppTextKey.HomeNothingKeptToday)
                else t.text(AppTextKey.HomeKeptToday, "count" to todayCounts.kept),
                paper = paper,
                onClick = { model.go(Route.Record(state.today)) },
            )
            Rule(paper, color = paper.edge.copy(alpha = 0.7f))
            HomeLedgerRow(
                glyph = Glyph.Search,
                title = t.text(AppTextKey.HomeSearchWhatYouKept),
                caption = t.text(AppTextKey.HomeSearchCaption),
                paper = paper,
                onClick = { model.go(Route.Search) },
            )
        }
        Spacer(Modifier.height(22.dp))
        MarkHead(t.text(AppTextKey.HomeRecentEntries), paper, trailing = t.text(AppTextKey.HomeAcrossThisTrip), topGap = 4.dp)
        val recent = state.dayCapturesAll.values.flatten()
            .sortedByDescending { it.createdAt }
            .take(4)
        if (recent.isEmpty()) {
            Leaf(paper = paper, inset = 16.dp, radius = Bone.RadiusMedium) {
                Body(
                    t.text(AppTextKey.HomeNoEntriesBody),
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
                        .tap(t.text(AppTextKey.HomeOpenThisPhotograph)) { model.openDetail(capture.id) }
                        .semantics {
                            // The control's name is translated; the photograph's own title
                            // is the person's data and is inserted exactly as they wrote it.
                            contentDescription = t.text(
                                AppTextKey.HomeOpenPhotoNamed,
                                "title" to model.titleOf(capture),
                                "date" to capture.localDate.humanShort(),
                            )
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
    // The block ends where the title does. It used to be a fixed 158–190dp with the
    // words centred in it, which left a hole between the eyebrow and a long trip
    // name that the name itself could not fill: "korea" sat under the rule with a
    // gap big enough to look like a missing element. The height is now the height of
    // what is in it, and the artwork is what gets the space back.
    // One number, used twice: as the type size and as the height the block reserves.
    // `titleSize.value + 74f` was neither — `.value` is the number the caller wrote, so
    // the sum was a raw float that `height()` cannot take, and it was only a height by
    // coincidence of 1sp equalling 1dp at font scale 1. A large-text phone would have
    // grown the type and not the box.
    val titleSp = when {
        title.length > 18 -> if (wide) 46 else 36
        title.length > 12 -> if (wide) 54 else 42
        else -> if (wide) 64 else 52
    }
    val titleSize = titleSp.sp
    val heroHeight = if (compact) titleSp.dp + (if (wide) 66.dp else 62.dp) else titleSp.dp + 74.dp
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
            // Full bleed to the page edge and faded by an alpha mask rather than by
            // a rectangle of paper laid over it: a cut edge is a visible seam where
            // the washing ends, and an alpha mask lets the artwork dissolve into the
            // stock the way ink does. It is also behind the insets, so the art does
            // not stop where the safe area starts.
            TravelGlobeArtwork(
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopEnd,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(y = 58.dp)
                    .requiredSize(
                        width = if (wide) 400.dp else 320.dp,
                        height = if (wide) 690.dp else 600.dp,
                    ),
                opacity = if (paper.isNight) 0.24f else 0.78f,
                edgeFade = Fade.Vertical,
                paper = paper,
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
            Modifier.align(Alignment.BottomStart).fillMaxWidth(),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Title(
                title,
                paper,
                size = titleSize,
                italic = true,
                lineHeight = titleSize * 1.02f,
            )
            Spacer(Modifier.height(5.dp))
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
    budgetFraction: Float?,
    budgetLine: String?,
    status: String,
    homeAmount: String?,
    homeNote: String?,
    paper: Paper,
    wide: Boolean,
    onCloseDay: () -> Unit,
    /** "1 waiting" beside the figure, tapping through to the queue that holds it. */
    waiting: Int = 0,
    onOpenWaiting: () -> Unit = {},
    /** False when the trip has no fence: the panel offers to set one instead. */
    hasBudget: Boolean = true,
    onSetBudget: () -> Unit = {},
    /** After 18:00 the day is due to be closed, even before anything is on it. */
    filledWhenDue: Boolean = true,
) {
    val navy = if (paper.isNight) paper.bluePressed else paper.navy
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
            // The panel is a dark ground, so the fade uses the panel's own colour and
            // the globe ends where the panel does rather than at a rectangle's edge.
            edgeFade = Fade.Horizontal,
            paper = paper.copy(ground = navy),
            grain = true,
            // The panel is navy in both themes, so it keeps the daylight painting:
            // the night one in here would be a dark picture on a dark card.
            night = false,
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
                    Label(language().text(AppTextKey.SpentSoFar), paper, color = Color.White.copy(alpha = 0.82f))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // "1 waiting" belongs on the hero: the figure above it is the trip's,
                    // and the one thing that could still change it is the photograph
                    // nobody has priced. Tapping it opens the queue that holds it.
                    if (waiting > 0) {
                        val chipShape = RoundedCornerShape(Bone.RadiusFull)
                        Row(
                            Modifier
                                .heightIn(min = 44.dp)
                                .clip(chipShape)
                                .background(Color.White.copy(alpha = 0.16f), chipShape)
                                .border(Bone.Hairline, Color.White.copy(alpha = 0.34f), chipShape)
                                .tap("Open the $waiting waiting ${if (waiting == 1) "photograph" else "photographs"}") { onOpenWaiting() }
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Body(
                                "$waiting waiting",
                                paper,
                                color = Color.White,
                                size = 11.sp,
                                lineHeight = 13.sp,
                                tnum = true,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                    }
                    // Full white at 14sp: "Today ₹0.00" was being printed at 76% alpha
                    // on navy, which is a figure nobody can read across a table.
                    Body("Today $todayAmount", paper, color = Color.White, size = 14.sp, tnum = true)
                }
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
            if (!hasBudget) {
                Spacer(Modifier.height(8.dp))
                // No fence set is a state, not an absence: the panel says so once and
                // offers the one tap that fixes it, rather than drawing an empty bar.
                QuietAction("Set a budget", paper, onSetBudget, color = Color.White.copy(alpha = 0.82f))
            }
            if (budgetFraction != null && budgetLine != null) {
                Spacer(Modifier.height(10.dp))
                // The bar is the same white as everything else on the panel: a full
                // white track at 18% so the fence is a shape, and the spent part at
                // full strength, because that is the number it is drawing.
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
                            .background(Color.White, RoundedCornerShape(Bone.RadiusFull)),
                    )
                }
                Spacer(Modifier.height(5.dp))
                Body(budgetLine, paper, color = Color.White.copy(alpha = 0.76f), size = 11.sp, lineHeight = 15.sp, tnum = true)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    // "Daily pace" and the per-day figure under it are gone. On a
                    // panel whose whole job is one large number, a second, smaller
                    // figure two lines down was the thing that made it read as a
                    // dashboard rather than a balance. The estimate is still on Stats,
                    // and the sentence that is left is the one a person acts on.
                    Body(status, paper, color = Color.White.copy(alpha = 0.80f), size = 12.sp, lineHeight = 17.sp)
                }
                HomeCloseDayAction(
                    paper,
                    onCloseDay,
                    filled = filledWhenDue,
                )
            }
        }
    }
}

/**
 * Close the day: a pill, filled once there is something to close.
 *
 * It was a sharp 1dp rectangle inside a rounded panel, which read as a box drawn on
 * a card rather than as the panel's own action. Filled when the day has entries on it
 * or the evening has arrived (after 18:00), outlined otherwise — the ritual offers
 * itself when it is due and waits politely when it is not.
 */
@Composable
private fun HomeCloseDayAction(
    paper: Paper,
    onClick: () -> Unit,
    filled: Boolean = true,
) {
    val shape = RoundedCornerShape(Bone.RadiusFull)
    // Night inverts the ladder the same way the rest of the app does: a fill that is
    // white by day is a lifted blue at night, because a white slab on a dark panel is
    // the brightest thing on the screen and this is an invitation, not an alarm.
    // Navy on white and Night on NightBlue are both in the contrast gate.
    val fill = if (paper.isNight) paper.blue else Color.White
    val label = if (paper.isNight) paper.onBlue else Bone.Navy
    Row(
        Modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .then(if (filled) Modifier.background(fill) else Modifier)
            .border(1.dp, Color.White.copy(alpha = if (filled) 1f else 0.72f), shape)
            .tap("Close the day") { onClick() }
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Body(
            "Close the day",
            paper,
            color = if (filled) label else Color.White,
            size = 13.sp,
            lineHeight = 17.sp,
        )
    }
}

/**
 * The way in for an expense that has no photograph.
 *
 * One row, wide enough to be the obvious next tap after the balance: a filled navy
 * disc with a plus, the sentence a person would say, and a hairline panel around the
 * whole thing. The corner is the panel radius rather than a pill — this is a piece of
 * the page, not a floating chip — and the height is the 56 dp a thumb wants.
 */
@Composable
private fun HomeAddCard(
    paper: Paper,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    // A pill, not a panel: this is the one control on the page that floats between
    // the balance and the ledger, and the fully round ends are what say "press me"
    // rather than "this is a section". The filled disc inside stays the darkest
    // thing on the row so the eye lands on the plus first.
    val shape = RoundedCornerShape(Bone.RadiusFull)
    Row(
        modifier
            .heightIn(min = 58.dp)
            .clip(shape)
            .background(paper.raised, shape)
            .border(Bone.Hairline, paper.edgeStrong, shape)
            .tap("Add an expense manually") { onClick() }
            .padding(start = 7.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(42.dp)
                .background(if (paper.isNight) paper.blue else paper.ink, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Glyph.Plus, paper, size = 17.dp, color = paper.onBlue)
        }
        Spacer(Modifier.width(14.dp))
        RowTitle("Add an expense manually", paper, size = 16.sp)
    }
}

/**
 * One line of the home index.
 *
 * A serif name at 19sp over a tracked caption, a hairline glyph in the margin and a
 * chevron at the far edge — the shape the page has had since it was a plate, and the
 * one a printed contents page uses. The caption carries the fact (how many days are
 * closed, how many are kept today) rather than a separate figure column, because on
 * this page the fact belongs under the name it describes.
 */
@Composable
private fun HomeLedgerRow(
    glyph: Glyph,
    title: String,
    caption: String,
    paper: Paper,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .tap("$title, $caption") { onClick() }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(glyph, paper, size = 19.dp, color = paper.inkSoft)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            // The row's name is set in the display serif, deliberately and locally.
            // `Title` steps down to sans below 24sp to keep body text legible, and it
            // is right to: but a contents page is not body text, and four serif names
            // over four tracked captions is the shape this page was drawn with.
            Text(
                title,
                color = paper.ink,
                fontFamily = LocalReadingTypeface.current ?: Bone.Serif,
                fontSize = 19.sp,
                lineHeight = 23.sp,
                letterSpacing = Optical.italicTracking,
            )
            Spacer(Modifier.height(3.dp))
            Label(
                caption.uppercase(),
                paper,
                color = paper.inkFaint,
                size = 9.sp,
                tracking = 1.3.sp,
            )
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
            RailFigure(t.text(AppTextKey.Closed), "$closed", paper, 26.sp)
            Spacer(Modifier.height(26.dp))
            RailFigure(t.text(AppTextKey.TimelineOpen), "${days.size - closed}", paper, 26.sp)
            Spacer(Modifier.height(26.dp))
            Label(t.text(AppTextKey.TimelineRunOfDays), paper, color = paper.inkFaint, size = 9.sp, tracking = 1.2.sp)
        },
        backdrop = {
            // The globe is dissolved into the page rather than cut by a box: the fade
            // is an alpha mask on the picture's own bottom edge, so there is no
            // rectangle of paper to show as a band, and no clip to catch the
            // masthead's descenders. What bleeds to the window edge is the picture;
            // what ends early is its ink.
            TravelGlobeArtwork(
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopEnd,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (wide) 520.dp else 420.dp)
                    .offset(
                        x = if (wide) 90.dp else 70.dp,
                        y = if (wide) (-150).dp else (-120).dp,
                    ),
                opacity = if (paper.isNight) 0.28f else 0.92f,
                edgeFade = Fade.Vertical,
                paper = paper,
            )
        },
    ) {
        Masthead(
            number = "02",
            // The trip's own name is the person's data and is never translated;
            // the fallback is the app's word, and is.
            eyebrow = trip?.displayTitle() ?: t.text(AppTextKey.TimelineTitle),
            title = t.text(AppTextKey.TimelineTitle),
            paper = paper,
            wide = wide,
            compact = true,
            titleSize = if (wide) 62.sp else 40.sp,
            lede = t.text(AppTextKey.TimelineLede),
            trailing = {
                // Solid paper fill, top right: the timeline's one live control, and the
                // one thing on the page that is always about *now*.
                com.ariadne.design.PillButton(t.text(AppTextKey.Today), paper, solid = true) { model.go(Route.Record(state.today)) }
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
                            trip.displayPlace()?.takeIf { !it.equals(trip.name, ignoreCase = true) },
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
                        t.text(if (trip.isClosed) AppTextKey.TripTotal else AppTextKey.SpentSoFar),
                        paper,
                        color = paper.inkFaint,
                    )
                    Spacer(Modifier.height(2.dp))
                    Money(
                        Money.ofMinor(state.tripTotalMinor).formatWithSymbol(currency),
                        paper,
                        size = if (wide) 26.sp else 22.sp,
                        display = true,
                    )
                    val homeCurrency = CurrencyCode.of(state.homeCurrency)
                    if (homeCurrency != currency) {
                        Body(
                            if (state.tripHomeTotalMinor == 0L && state.tripHomeUnconvertedCount > 0) {
                                t.text(AppTextKey.NoRateHere)
                            } else {
                                t.text(
                                    AppTextKey.HomeEstimateShort,
                                    "amount" to Money.ofMinor(state.tripHomeTotalMinor).formatWithSymbol(homeCurrency),
                                )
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
                // "0 closed" beside a row stamped SETTLED was two words for one day;
                // the card now names the three states it actually counts.
                val countedDays = days.count { card ->
                    dayStateOf(card.isClosed, DayCounts.of(state.dayCapturesAll[card.localDate.iso].orEmpty())) == DayState.Counted
                }
                val label = when {
                    journey.reached == 0 -> t.text(AppTextKey.TimelineUpcoming, "count" to days.size)
                    calendarDay != null && calendarDay > trip.endDate ->
                        t.text(AppTextKey.TimelineDaysClosed, "closed" to closed, "total" to days.size)
                    else -> t.text(
                        AppTextKey.TimelineProgress,
                        "day" to journey.reached,
                        "total" to journey.total,
                        "counted" to countedDays,
                        "closed" to closed,
                    )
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
                        .semantics {
                            contentDescription = t.text(AppTextKey.TimelineCalendar, "label" to label)
                        },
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
        MarkHead(
            t.text(AppTextKey.TimelineDaysHeading),
            paper,
            trailing = t.text(AppTextKey.DayCount, "count" to days.size),
            topGap = 20.dp,
        )

        days.forEachIndexed { index, card ->
            val captures = state.dayCapturesAll[card.localDate.iso].orEmpty()
            val minor = state.dayFigures[card.localDate.iso] ?: 0L
            val phase = timelinePhase(card.localDate, calendarDay ?: trip.startDate)
            val counts = DayCounts.of(captures)
            TimelineDayRow(
                day = card.localDate,
                closed = card.isClosed,
                phase = phase,
                pending = counts.waiting,
                kept = counts.kept,
                counts = counts,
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
    counts: DayCounts = DayCounts(kept = kept, withAmount = kept - pending, waiting = pending),
    canAddOrReview: Boolean = false,
    isFirst: Boolean = false,
    isLast: Boolean = false,
    paper: Paper,
    onReview: () -> Unit = {},
    onAdd: () -> Unit = {},
    onClick: () -> Unit,
) {
    // The three states, once: Open / Counted / Closed. "Settled" is retired — it was
    // being used for counted days and for closed ones, so it meant neither.
    val state = dayStateOf(closed, counts)
    val mark = when {
        phase == TimelinePhase.UPCOMING -> DayMark.Upcoming
        phase == TimelinePhase.TODAY && state != DayState.Closed -> DayMark.Today
        state == DayState.Closed -> DayMark.Closed
        state == DayState.Counted -> DayMark.Counted
        else -> DayMark.Open
    }
    val word = when (mark) {
        DayMark.Upcoming -> "Upcoming"
        DayMark.Today -> "Today"
        DayMark.Closed -> "Closed"
        DayMark.Counted -> "Counted"
        DayMark.Open -> "Open"
    }
    // "3 expenses" became four different counts on four pages. One sentence, the one
    // the Home hero and the FAB badge also use.
    val line = when {
        phase == TimelinePhase.UPCOMING -> "Upcoming day"
        kept == 0 -> "Nothing kept"
        else -> counts.summary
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
            // Today is the widest ring on the thread and the only one with a dot
            // inside it: a past counted day is a filled navy dot, an upcoming one is a
            // hairline, and the day you are living is the blue at double weight.
            val markInk = when {
                phase == TimelinePhase.TODAY -> paper.blue
                phase == TimelinePhase.UPCOMING -> paper.edgeStrong
                else -> paper.blue
            }
            drawCircle(
                color = if (settled) paper.blue else paper.bg,
                radius = r,
                center = androidx.compose.ui.geometry.Offset(cx, nodeY),
            )
            drawCircle(
                color = markInk,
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
                        RowTitle(
                            "${weekdayName(day)}, ${day.humanShort()}",
                            paper,
                            size = 18.sp,
                        )
                        StatusTag(word, paper, mark = mark)
                    }
                    Spacer(Modifier.height(4.dp))
                    Body(line, paper, color = paper.inkSoft, size = 12.sp, lineHeight = 17.sp)
                }
                Spacer(Modifier.width(10.dp))
                Column(horizontalAlignment = Alignment.End) {
                    if (figure != null) {
                        Money(figure, paper, size = 16.sp)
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
                            // A past day with nothing on it does not need a call to
                            // action — there is nothing to add to it that the record
                            // cannot take. "Nothing kept" is the honest, quiet mark;
                            // tapping the row still offers Add inside the record.
                            if (phase == TimelinePhase.TODAY) {
                                TimelineInlinePill(
                                    label = "Add",
                                    filled = false,
                                    paper = paper,
                                    onClick = onAdd,
                                )
                            } else {
                                Body(
                                    "Nothing kept",
                                    paper,
                                    color = paper.inkFaint,
                                    size = 12.sp,
                                    lineHeight = 16.sp,
                                )
                            }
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
    Column(Modifier.fillMaxWidth()) {
        MarkHead(title, paper, trailing = detail, topGap = 18.dp)
        Leaf(paper = paper, inset = 16.dp, radius = Bone.RadiusMedium, tint = paper.raised, edge = paper.edge) {
            content()
        }
    }
}

@Composable
private fun SettingsRow(
    glyph: Glyph,
    title: String,
    value: String,
    paper: Paper,
    onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.tap("Edit $title") { onClick() } else Modifier)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(glyph, paper, size = 18.dp, color = paper.inkSoft)
        Spacer(Modifier.width(12.dp))
        Title(title, paper, size = 17.sp, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(10.dp))
        Body(value, paper, color = paper.inkSoft, size = 13.sp, tnum = true)
        if (onClick != null) {
            Spacer(Modifier.width(6.dp))
            Icon(Glyph.Chevron, paper, size = 14.dp, color = paper.inkFaint)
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
    var editingName by rememberSaveable { mutableStateOf(false) }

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
        BackButton(paper, "Back from settings", onClick = { model.back() })
        Spacer(Modifier.height(12.dp))
        Masthead(
            number = "04",
            eyebrow = "Ariadne",
            title = "Settings",
            paper = paper,
            wide = wide,
            lede = "Profile, appearance, currencies, and local data.",
        )

        Spacer(Modifier.height(8.dp))
        PreferencesGroup("Appearance", "Theme", paper) {
            PrefPaper(paper, state.theme) { model.setTheme(it) }
        }

        PreferencesGroup("Profile & Preferences", "Identity & money", paper) {
            SettingsRow(
                glyph = Glyph.Edit,
                title = "Display name",
                value = state.displayName.ifBlank { "Set name" },
                paper = paper,
                onClick = { editingName = !editingName },
            )
            if (editingName) {
                Spacer(Modifier.height(6.dp))
                LineField(
                    label = "Display name",
                    value = state.displayName,
                    placeholder = "Your name",
                    paper = paper,
                    onChange = model::editProfileName,
                )
                Spacer(Modifier.height(8.dp))
            }
            Rule(paper, color = paper.edge)
            CurrencyField(
                label = "Home currency",
                code = state.homeCurrency,
                note = "Shared across all trips and spending stats",
                glyph = Glyph.Trip,
                paper = paper,
                onChoose = { model.editTripHomeCurrency(it) },
            )
            CurrencyField(
                label = "Trip base currency",
                code = state.trip?.baseCurrency?.code ?: state.homeCurrency,
                note = "Totals for the current trip",
                glyph = Glyph.Budget,
                paper = paper,
                onChoose = { model.editTripCurrency(it) },
            )
            // Language lives here, in the page's own row shape, and only here. It used
            // to appear a second time immediately below, inside the setup card — a
            // different typeface, a different field, and its own Save button — so the
            // page offered two answers to one question in two designs. The setup card
            // is for first run; after that a preference is a row, not a form.
            LanguageField(
                language = state.appLanguage,
                paper = paper,
                onChoose = { model.confirmSetup(it, state.homeCurrency, fromSettings = true) },
            )
            SettingsRow(
                glyph = Glyph.Date,
                title = "Evening reminder",
                value = if (state.reminder.enabled) state.reminder.clock else "Off",
                paper = paper,
                onClick = { model.openReminderSheet() },
            )
        }

        PreferencesGroup("Exchange Rates", "Offline conversion", paper) {
            val inUse = model.currenciesInUse()
            val base = state.trip?.baseCurrency?.code ?: state.homeCurrency
            // The list is what the trip asked for, not five guesses. A currency added
            // here is fetched with the rest and stays until it is removed, so the rate
            // is already on file the day a receipt in that currency turns up.
            val listed = model.trackedRateCodes().filter { it != base }
            val savedCount = listed.count { model.rateLabel(it) != null }
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Title("Saved rates", paper, size = 17.sp)
                    Spacer(Modifier.height(2.dp))
                    Body(
                        when {
                            listed.isEmpty() -> "Nothing to convert yet — every total is in $base"
                            savedCount == 0 -> "${listed.size} listed, none priced yet"
                            else -> "$savedCount of ${listed.size} priced · against $base"
                        },
                        paper,
                        color = paper.inkSoft,
                        size = 12.sp,
                        tnum = true,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.canFetchRates) {
                        PillButton(if (state.fetchingRates) "Fetching…" else "Update rates", paper) { model.refreshRates() }
                    }
                }
            }

            // ── add a currency ────────────────────────────────────────────────────
            //
            // A text field and a list, because "the rates I need" is not a fixed set of
            // five. The catalogue supplies names; any three-letter code is accepted,
            // because the picker is not the authority on which currencies exist — the
            // person holding the receipt is.
            var query by rememberSaveable { mutableStateOf("") }
            var addOpen by rememberSaveable { mutableStateOf(false) }
            Rule(paper, color = paper.edge)
            Row(
                Modifier
                    .fillMaxWidth()
                    .tap(if (addOpen) "Close currency search" else "Add a currency to the rate list") { addOpen = !addOpen }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(if (addOpen) Glyph.Remove else Glyph.Plus, paper, size = 15.dp, color = paper.blue)
                Spacer(Modifier.width(10.dp))
                Body(if (addOpen) "Close" else "Add a currency", paper, color = paper.blue, size = 14.sp)
                Spacer(Modifier.weight(1f))
                Label("${CurrencyCatalog.all.size} named", paper, color = paper.inkFaint, size = 9.sp, tracking = 1.2.sp)
            }
            if (addOpen) {
                CurrencySearchLine(query, paper) { query = it.take(40) }
                Spacer(Modifier.height(4.dp))
                val typed = query.trim().uppercase()
                val matches = CurrencyCatalog.search(query, limit = if (query.isBlank()) 6 else 8)
                    .filter { it.code != base && it.code !in listed }
                matches.forEach { option ->
                    CurrencyRow(
                        option = option,
                        selected = false,
                        paper = paper,
                        note = CurrencyCatalog.describe(option.code)?.let { model.rateLabel(option.code) },
                        onTap = {
                            model.trackCurrency(option.code)
                            query = ""
                            addOpen = false
                        },
                    )
                }
                // A code the catalogue has never heard of is still a code. Offer it
                // rather than answering "no match" to a fact.
                val unknown = typed.takeIf { it.length == 3 && it.all { c -> c in 'A'..'Z' } }
                    ?.takeIf { CurrencyCatalog.of(it) == null && it != base && it !in listed }
                if (unknown != null) {
                    Spacer(Modifier.height(6.dp))
                    Body(
                        "$unknown is not in this build's list. It can still be added — a receipt's " +
                            "currency is read whatever the list holds.",
                        paper,
                        color = paper.inkFaint,
                        size = 12.sp,
                        lineHeight = 17.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlineAction("Add $unknown", paper, { model.trackCurrency(unknown); query = ""; addOpen = false }, corner = Bone.RadiusFull)
                }
                if (matches.isEmpty() && unknown == null && query.isNotBlank()) {
                    Body(
                        "Nothing matches “$query”. Type a three-letter code to add it anyway.",
                        paper,
                        color = paper.inkFaint,
                        size = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            // ── the list, with its rates ──────────────────────────────────────────
            Rule(paper, color = paper.edge)
            var openCode by remember { mutableStateOf<String?>(null) }
            if (listed.isEmpty()) {
                Spacer(Modifier.height(10.dp))
                Body(
                    "Everything so far is already in $base. Add a currency above to keep its rate before you travel.",
                    paper,
                    color = paper.inkSoft,
                    size = 12.sp,
                    lineHeight = 17.sp,
                )
            } else {
                listed.forEachIndexed { index, code ->
                    key(code) {
                        RateRow(
                            code = code,
                            label = model.rateLabel(code),
                            effectiveDate = model.rateDateLabel(code),
                            used = inUse.contains(code),
                            paper = paper,
                            base = base,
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
                            onRemove = { model.untrackCurrency(code) },
                        )
                    }
                    if (index < listed.lastIndex) Rule(paper, color = paper.edge)
                }
            }

            if (state.rateError != null) {
                Spacer(Modifier.height(10.dp))
                Body(
                    state.rateError!!,
                    paper,
                    color = if (state.rateError!!.startsWith("Rates could not") || state.rateError!!.contains("No published"))
                        paper.blue else paper.inkMid,
                    size = 12.sp,
                    lineHeight = 17.sp,
                )
                if (state.rateError!!.startsWith("Rates could not") && state.canFetchRates) {
                    Spacer(Modifier.height(6.dp))
                    QuietAction("Try again", paper, { model.refreshRates() }, color = paper.blue)
                }
            }
            Spacer(Modifier.height(4.dp))
            Body(
                if (state.canFetchRates) {
                    "Rates come from frankfurter.dev — reference rates from central banks, a few times a day. " +
                        "Only the pairs above are asked for, and only when you press Update. A saved rate keeps working offline."
                } else {
                    "This build cannot reach the network, so rates are entered by hand. A saved rate keeps working offline."
                },
                paper,
                color = paper.inkFaint,
                size = 11.sp,
                lineHeight = 16.sp,
            )
        }

        PreferencesGroup("Local Data", "Private on device", paper) {
            val totalReceipts = state.dayCapturesAll.values.sumOf { it.size }
            SettingsRow(
                glyph = Glyph.Ledger,
                title = "Stored on device",
                value = "${state.trips.size} ${if (state.trips.size == 1) "trip" else "trips"} · $totalReceipts current entries",
                paper = paper,
            )
            Body(
                state.storageDisclosure,
                paper,
                color = paper.inkSoft,
                size = 12.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(14.dp))
            OutlineAction(
                text = "Export archive (.zip)",
                paper = paper,
                onClick = { model.go(Route.DataExport) },
                corner = Bone.RadiusFull,
            )

            if (lastFailure != null) {
                Spacer(Modifier.height(16.dp))
                Rule(paper, color = paper.edge)
                Spacer(Modifier.height(10.dp))
                Label("Last diagnostic", paper, color = paper.inkSoft)
                Spacer(Modifier.height(4.dp))
                Body(lastFailure, paper, color = paper.inkFaint, size = 12.sp, lineHeight = 17.sp)
            }
        }

        PreferencesGroup("Current Trip", state.trip?.displayTitle() ?: "No trip", paper) {
            SettingsRow(
                glyph = Glyph.Trip,
                title = state.trip?.displayTitle() ?: "No trip open",
                value = state.trip?.displayPlace() ?: "Trip overview",
                paper = paper,
                onClick = { model.go(Route.Trip) },
            )
            Rule(paper, color = paper.edge)
            if (state.trip?.isClosed == true) {
                SettingsRow(
                    glyph = Glyph.Done,
                    title = "Settled trip card",
                    value = "View",
                    paper = paper,
                    onClick = { model.go(Route.TripCard(state.trip.id)) },
                )
            } else if (state.trip != null) {
                SettingsRow(
                    glyph = Glyph.Done,
                    title = if (state.trip.phase == com.ariadne.model.TripPhase.CLOSING) "Continue closing trip" else "Close trip",
                    value = "Settle",
                    paper = paper,
                    onClick = {
                        if (state.trip.phase == com.ariadne.model.TripPhase.CLOSING) {
                            model.go(Route.TripCard(state.trip.id))
                        } else {
                            model.closeTripIntoCard()
                        }
                    },
                )
            }

            if (state.trip != null) {
                Rule(paper, color = paper.edge)
                Spacer(Modifier.height(12.dp))
                if (!state.deleteArmed) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .tap("Delete this trip") { model.armTripDeletion() }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Title("Delete trip", paper, size = 17.sp, color = paper.inkMid)
                            Spacer(Modifier.height(2.dp))
                            Body(
                                "Permanently deletes this trip's entries and photos from this device.",
                                paper,
                                color = paper.inkFaint,
                                size = 12.sp,
                                lineHeight = 17.sp,
                            )
                        }
                        Icon(Glyph.Remove, paper, size = 16.dp, color = paper.inkSoft)
                    }
                } else {
                    Label("Confirm permanent deletion", paper, color = paper.blue)
                    Spacer(Modifier.height(6.dp))
                    Body(
                        "Export a ZIP archive first if you may ever want this trip back.",
                        paper,
                        color = paper.inkSoft,
                        size = 12.sp,
                        lineHeight = 17.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.weight(1f)) {
                            Action("Delete permanently", paper, { model.deleteTripNow() }, enabled = !state.busy, corner = Bone.RadiusFull)
                        }
                        Box(Modifier.weight(1f)) {
                            OutlineAction("Keep trip", paper, { model.armTripDeletion() }, corner = Bone.RadiusFull)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(48.dp))
    }
}

@Composable
private fun PrefPaper(
    paper: Paper,
    theme: Settings.Theme,
    onChoose: (Settings.Theme) -> Unit,
) {
    // Named for what they do, not for the metaphor. "Paper" and "Night" were lovely and
    // asked somebody to learn the book's vocabulary to change a setting; Light and Dark
    // are the two words every phone already uses, and System is what it is. The
    // metaphor survives in the note underneath, where there is room for it.
    val options = listOf(
        Settings.Theme.LIGHT to "Light",
        Settings.Theme.DARK to "Dark",
        Settings.Theme.SYSTEM to "System",
    )
    val note = when (theme) {
        Settings.Theme.LIGHT -> "Warm paper stock in every light"
        Settings.Theme.DARK -> "Night paper for dim cabins and evening review"
        Settings.Theme.SYSTEM -> "Follows your device's light or dark setting"
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        SegmentedControl(
            options = options.map { it.second },
            selectedIndex = options.indexOfFirst { it.first == theme }.coerceAtLeast(0),
            paper = paper,
            onSelect = { index -> options.getOrNull(index)?.let { onChoose(it.first) } },
        )
        Spacer(Modifier.height(8.dp))
        Body(note, paper, color = paper.inkSoft, size = 12.sp)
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
    onRemove: () -> Unit,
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
            // Removing a currency from the list is not the same as clearing its rate:
            // one forgets a figure, the other stops asking for it. Two verbs, adjacent,
            // and neither is hidden behind the other.
            Spacer(Modifier.width(12.dp))
            QuietAction("Remove", paper, onRemove, color = paper.inkFaint)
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
                val rateFieldShape = RoundedCornerShape(LocalContainerInnerRadius.current ?: Bone.HairlineRadius)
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

