package com.ariadne.app.ui.pages

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.selected
import com.ariadne.app.LegalContent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.ariadne.design.SectionHead
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.Brush
import com.ariadne.design.Fade
import com.ariadne.design.TravelGlobeArtwork
import com.ariadne.design.TripStockPhoto
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.AppModel
import com.ariadne.app.AppUiState
import com.ariadne.app.DataArchiveExporter
import com.ariadne.app.Route
import com.ariadne.app.displayTitle
import com.ariadne.app.humanDate
import com.ariadne.design.Action
import com.ariadne.design.Body
import com.ariadne.design.Bone
import com.ariadne.design.FlightSky
import com.ariadne.design.Glyph
import com.ariadne.design.Icon
import com.ariadne.design.Label
import com.ariadne.design.Leaf
import com.ariadne.design.LocalContainerInnerRadius
import com.ariadne.design.Masthead
import com.ariadne.design.OutlineAction
import com.ariadne.design.Page
import com.ariadne.design.Paper
import com.ariadne.design.PillButton
import com.ariadne.design.QuietAction
import com.ariadne.design.Rule
import com.ariadne.design.SectionMark
import com.ariadne.design.SelectableChip
import com.ariadne.design.Title
import com.ariadne.design.tap
import com.ariadne.model.symbol
import com.ariadne.model.Category

public val LocalDataArchiveExporter = staticCompositionLocalOf<DataArchiveExporter?> { null }

/** These cards only restyle the existing More destinations; no new navigation state. */
@Composable
private fun MoreDestination(glyph: Glyph, title: String, detail: String, paper: Paper, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 76.dp).tap("Open $title", onClick = onClick)
        .padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(44.dp).background(paper.blueWash, CircleShape), contentAlignment = Alignment.Center) {
            Icon(glyph, paper, size = 23.dp, color = paper.blue)
        }
        Column(Modifier.weight(1f)) {
            Title(title, paper, size = 19.sp, lineHeight = 24.sp)
            Spacer(Modifier.height(3.dp))
            Body(detail, paper, color = paper.inkSoft, size = 13.sp, lineHeight = 18.sp)
        }
        Icon(Glyph.Chevron, paper, size = 14.dp, color = paper.blue)
    }
}

@Composable
private fun MoreSection(title: String, paper: Paper, subtitle: String? = null) {
    Row(horizontalArrangement = Arrangement.spacedBy(13.dp)) {
        Box(Modifier.padding(top = 4.dp).width(3.dp).height(18.dp).background(paper.blue, CircleShape))
        Column {
            Title(title, paper, size = 24.sp, lineHeight = 28.sp)
            if (subtitle != null) {
                Spacer(Modifier.height(3.dp))
                Body(subtitle, paper, color = paper.inkSoft, size = 13.sp)
            }
        }
    }
}

/**
 * More: the back of the book.
 *
 * It used to be a mood board — a photographic context strip, a "Quick Access" panel of
 * two shadowed cards, a "On this device" card of three rows, a feedback form, and one
 * of those controls opened a page for adding an expense that the shutter already owns.
 * Everything on it was true and none of it was organised: a person looking for their
 * trips had to read four headings to find the word "Trips".
 *
 * So it is a list now, grouped the way a traveller thinks about the app rather than the
 * way the modules are named:
 *
 *   Trips · Categories · Language & currency · The evening reminder ·
 *   Export & backup · How Ariadne works · Privacy · Version
 *
 * One row shape at 64dp, an icon, a name, a line saying what is behind it, a chevron.
 * No shadows, no second colour, no shortcut panel: a destination appears once, where a
 * person would look for it.
 */
@Composable
public fun MorePage(state: AppUiState, model: AppModel, paper: Paper, wide: Boolean) {
    val trip = state.trip
    Page(paper, wide, backdrop = {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(paper.blueWash.copy(alpha = 0.48f), paper.bg)))) {
            // Full bleed behind the page's own inset, faded by alpha rather than by a
            // rectangle of paper: the washing runs off the edge of the window in both
            // directions and dissolves into the stock.
            TravelGlobeArtwork(
                Modifier.align(Alignment.TopEnd).offset(x = 80.dp, y = (-80).dp)
                    .width(if (wide) 520.dp else 340.dp).height(380.dp),
                opacity = if (paper.isNight) 0.12f else 0.48f,
                edgeFade = Fade.Horizontal,
                paper = paper,
            )
        }
    }) {
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
                .padding(bottom = Bone.DockClearance),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Eyebrow("More", paper, number = "04", color = paper.blue, modifier = Modifier.weight(1f))
                Box(
                    Modifier.size(44.dp).shadow(3.dp, CircleShape).clip(CircleShape)
                        .background(paper.raised).border(Bone.Hairline, paper.edge, CircleShape)
                        .tap("Open settings and profile") { model.go(Route.Preferences) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Glyph.Gear, paper, size = 22.dp, color = paper.blue)
                }
            }
            Spacer(Modifier.height(12.dp))
            PageTitle("More", paper, size = if (wide) 56.sp else 48.sp)
            Spacer(Modifier.height(8.dp))
            Body(
                "Everything about this book that is not the book itself.",
                paper, color = paper.inkSoft, size = 14.sp, lineHeight = 21.sp,
            )
            Spacer(Modifier.height(26.dp))

            // The journey, once: a solid card with a chevron. It used to be a photograph
            // with a graded wash over it and a two-column "View / Details ›" tail, which
            // was three ways of saying "this opens the trip" in one card.
            MoreTripCard(state, paper) {
                when {
                    trip == null -> model.go(Route.Trips)
                    trip.isClosed -> model.go(Route.TripCard(trip.id))
                    else -> model.go(Route.Trip)
                }
            }

            Spacer(Modifier.height(26.dp))

            MoreGroup(paper) {
                MoreRow(Glyph.Trip, "Trips", "${state.trips.size} on this device", paper) { model.go(Route.Trips) }
                MoreRow(Glyph.Record, "Categories", "What your money is filed under", paper) {
                    if (trip == null) model.go(Route.NewTrip) else model.go(Route.Trip)
                }
                MoreRow(Glyph.Place, "Language & currency", "One currency for every total", paper) {
                    model.go(Route.Preferences)
                }
                MoreRow(
                    Glyph.Night,
                    "The evening reminder",
                    if (state.reminder.enabled) "On at ${state.reminder.clock}" else "Off — nothing leaves this phone",
                    paper,
                ) { model.openReminderSheet() }
            }

            Spacer(Modifier.height(24.dp))

            MoreGroup(paper) {
                MoreRow(Glyph.Share, "Export & backup", "Save or restore a local ZIP archive", paper) {
                    model.go(Route.DataExport)
                }
                MoreRow(Glyph.Record, "How Ariadne works", "The ritual, the record, and what it will not do", paper) {
                    model.go(Route.HowItWorks)
                }
                MoreRow(Glyph.Shield, "Privacy", "Nothing leaves this phone", paper) {
                    model.go(Route.PrivacyPolicy)
                }
            }

            Spacer(Modifier.height(24.dp))

            // The version is a fact about the copy in your hand, not a destination, so it
            // is the one row that does not open anything.
            Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(2.dp))
                Body("Ariadne ${AppVersion.name}", paper, color = paper.inkFaint, size = 12.sp, lineHeight = 17.sp)
                Spacer(Modifier.weight(1f))
                Body("Made for one trip at a time", paper, color = paper.inkGhost, size = 12.sp, lineHeight = 17.sp)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** One group of rows: a hairline card, no shadow, rows separated by rules. */
@Composable
private fun MoreGroup(paper: Paper, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(Bone.RadiusMedium)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(paper.raised)
            .border(Bone.Hairline, paper.edge, shape).padding(horizontal = 16.dp),
    ) {
        content()
    }
}

/** A destination: icon, name, one line, chevron. Sixty-four dp tall, never taller. */
@Composable
private fun MoreRow(glyph: Glyph, title: String, detail: String, paper: Paper, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp)
            .tap("Open $title", onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(glyph, paper, size = 20.dp, color = paper.inkSoft)
        Column(Modifier.weight(1f)) {
            RowTitle(title, paper, size = 16.sp)
            Spacer(Modifier.height(2.dp))
            Body(detail, paper, color = paper.inkFaint, size = 12.sp, lineHeight = 17.sp)
        }
        Icon(Glyph.Chevron, paper, size = 13.dp, color = paper.inkFaint)
    }
    Rule(paper, color = paper.edge.copy(alpha = 0.7f))
}

/** The journey: one solid card, the day's number and the currency, and a chevron. */
@Composable
private fun MoreTripCard(state: AppUiState, paper: Paper, onClick: () -> Unit) {
    val trip = state.trip
    val shape = RoundedCornerShape(Bone.RadiusMedium)
    val title = trip?.displayTitle() ?: "No trip open"
    val detail = trip?.let {
        val today = state.calendarToday ?: state.today
        // The same progress the timeline draws, so "Day 3 of 7" is not a second count.
        val day = if (today == null) null else com.ariadne.app.journeyProgress(it.startDate, it.endDate, today)
        listOfNotNull(
            it.place,
            day?.let { progress -> "Day ${progress.reached} of ${progress.total}" },
            it.baseCurrency.code,
        ).joinToString(" · ").ifBlank { it.baseCurrency.code }
    } ?: "Start one, and the record begins"
    Box(
        Modifier.fillMaxWidth().clip(shape).background(paper.ink)
            .tap(if (trip == null) "Start a trip" else "Open $title", onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(Glyph.Trip, paper, size = 24.dp, color = paper.onBlue.copy(alpha = 0.85f))
            Column(Modifier.weight(1f)) {
                Body(detail, paper, color = paper.onBlue.copy(alpha = 0.7f), size = 12.sp, lineHeight = 17.sp)
                Spacer(Modifier.height(3.dp))
                RowTitle(title, paper, size = 19.sp, color = paper.onBlue)
            }
            Icon(Glyph.Chevron, paper, size = 15.dp, color = paper.onBlue.copy(alpha = 0.8f))
        }
    }
}

@Composable
private fun MoreContextStrip(state: AppUiState, paper: Paper, onClick: () -> Unit) {
    val trip = state.trip
    val title = trip?.displayTitle() ?: "No open trip"
    val detail = trip?.let { "${it.place ?: "Your journey"} · ${it.baseCurrency.code} trip currency" }
        ?: "Your trip register is ready when you are"
    val shape = RoundedCornerShape(22.dp)
    val largeType = LocalDensity.current.fontScale > 1.3f
    Box(Modifier.fillMaxWidth().shadow(5.dp, shape).clip(shape).background(paper.raised)
        .border(Bone.Hairline, paper.edge, shape)
        .tap(if (trip == null) "Open trips" else "Open current trip", onClick = onClick)) {
        // Bundled, decorative stock — never a claim about this journey's destination.
        TripStockPhoto(8, Modifier.matchParentSize().alpha(if (paper.isNight) 0.18f else 0.5f))
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(
            paper.raised, paper.raised.copy(alpha = 0.94f), paper.raised.copy(alpha = 0.2f)))))
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(4.dp).height(57.dp).background(paper.blue, CircleShape))
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Label(when { trip == null -> "Your travel book"; trip.isClosed -> "Last journey"; else -> "Current journey" },
                    paper, color = paper.inkSoft, size = 8.5.sp, tracking = 1.sp)
                Spacer(Modifier.height(6.dp))
                Title(title, paper, size = 22.sp, lineHeight = 26.sp)
                Spacer(Modifier.height(4.dp))
                Body(detail, paper, color = paper.inkSoft, size = 12.sp, lineHeight = 17.sp)
                if (largeType) {
                    Spacer(Modifier.height(8.dp))
                    Body("View details ›", paper, color = paper.blue, size = 12.sp)
                }
            }
            if (!largeType) {
                Spacer(Modifier.width(12.dp))
                Box(Modifier.width(1.dp).height(42.dp).background(paper.blueEdge))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.width(52.dp)) {
                    Label("View", paper, color = paper.inkSoft)
                    Spacer(Modifier.height(5.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Body("Details", paper, color = paper.blue, size = 12.sp)
                        Icon(Glyph.Chevron, paper, size = 11.dp, color = paper.blue)
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreShortcut(glyph: Glyph, title: String, detail: String, paper: Paper, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Row(modifier.heightIn(min = 88.dp).shadow(4.dp, shape).clip(shape).background(paper.raised)
        .border(Bone.Hairline, paper.edge, shape).tap("Open $title", onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Box(Modifier.size(36.dp).background(paper.blueWash, CircleShape)
            .border(Bone.Hairline, paper.edge, CircleShape), contentAlignment = Alignment.Center) {
            Icon(glyph, paper, size = 20.dp, color = paper.blue)
        }
        Column(Modifier.weight(1f)) {
            Title(title, paper, size = if (title == "Trips") 19.sp else 16.sp, lineHeight = 21.sp)
            Spacer(Modifier.height(4.dp))
            Body(detail, paper, color = paper.inkSoft, size = 12.sp, lineHeight = 16.sp)
        }
        Icon(Glyph.Chevron, paper, size = 11.dp, color = paper.blue)
    }
}

@Composable
private fun MoreTools(state: AppUiState, model: AppModel, paper: Paper) {
    MoreSection("On this device", paper)
    Spacer(Modifier.height(14.dp))
    val shape = RoundedCornerShape(24.dp)
    Column(Modifier.fillMaxWidth().shadow(4.dp, shape).clip(shape).background(paper.raised)
        .border(Bone.Hairline, paper.edge, shape).padding(horizontal = 14.dp, vertical = 2.dp)) {
        MoreDestination(Glyph.Edit, "Settings & profile", "Currencies, appearance and your name", paper) { model.go(Route.Preferences) }
        Rule(paper)
        MoreDestination(Glyph.Date, "Reminders", if (state.reminder.enabled) "Evening reminder · ${state.reminder.clock}" else "Evening reminder is off", paper) { model.openReminderSheet() }
        Rule(paper)
        MoreDestination(Glyph.Share, "Export or restore record", "Save or import a local ZIP archive", paper) { model.go(Route.DataExport) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoreAbout(model: AppModel, paper: Paper) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center,
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        QuietAction("Privacy policy", paper, { model.go(Route.PrivacyPolicy) }, color = paper.inkSoft)
        Box(Modifier.height(44.dp).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
            Body("|", paper, color = paper.inkFaint, size = 12.sp)
        }
        QuietAction("Terms of use", paper, { model.go(Route.Terms) }, color = paper.inkSoft)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeedbackCard(state: AppUiState, model: AppModel, paper: Paper) {
    var message by rememberSaveable { mutableStateOf("") }
    var topic by rememberSaveable { mutableStateOf("Problem") }
    LaunchedEffect(Unit) { model.clearFeedbackCopy() }
    Leaf(paper = paper, radius = 22.dp, inset = 16.dp, tint = paper.blueWash, edge = paper.blueEdge.copy(alpha = 0.65f)) {
        val innerShape = RoundedCornerShape(LocalContainerInnerRadius.current ?: 6.dp)
        Title("Help make it better", paper, size = 26.sp, lineHeight = 30.sp)
        Spacer(Modifier.height(8.dp))
        Body("Something confusing, broken, or missing? Write a note you can review before sharing.", paper, color = paper.inkSoft, size = 13.sp, lineHeight = 20.sp)
        Spacer(Modifier.height(16.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Problem", "Suggestion", "Something else").forEach { choice ->
                Box(Modifier.heightIn(min = 44.dp).clip(innerShape)
                    .background(if (topic == choice) paper.ink else paper.raised, innerShape)
                    .border(Bone.Hairline, if (topic == choice) paper.ink else paper.edge, innerShape)
                    .tap("Feedback topic: $choice") { topic = choice; model.clearFeedbackCopy() }
                    .semantics { selected = topic == choice }.padding(horizontal = 12.dp, vertical = 12.dp)) {
                    Body(choice, paper, color = if (topic == choice) paper.onBlue else paper.inkMid, size = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        LineField("Your note", message, "What happened? What would help?", paper,
            onChange = { message = it.take(2000); model.clearFeedbackCopy() }, serif = false, textSize = 16.sp, singleLine = false)
        Spacer(Modifier.height(16.dp))
        OutlineAction(if (state.feedbackCopied) "Copied — ready to paste" else "Copy feedback", paper,
            { model.copyFeedbackNote(message, topic) }, enabled = message.isNotBlank())
        state.feedbackCopyError?.let {
            Spacer(Modifier.height(10.dp))
            Body(it, paper, color = paper.inkSoft, size = 12.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.height(12.dp))
        Body("Nothing is sent automatically. No trip names, amounts or photos are attached. Paste your note into a channel you choose.", paper, color = paper.inkFaint, size = 11.sp, lineHeight = 17.sp)
    }
}

@Composable
public fun ManualEntryPage(state: AppUiState, model: AppModel, paper: Paper, wide: Boolean) {
    val tripId = state.trip?.id
    val draft = state.manualDraft?.takeIf { it.tripId == tripId }
    var amount by rememberSaveable(tripId) { mutableStateOf(draft?.amount ?: "") }
    var currency by rememberSaveable(tripId) { mutableStateOf(draft?.currency ?: state.trip?.baseCurrency?.code ?: "INR") }
    var date by rememberSaveable(tripId) { mutableStateOf(draft?.date ?: (state.calendarToday ?: state.today)?.iso.orEmpty()) }
    var merchant by rememberSaveable(tripId) { mutableStateOf(draft?.merchant ?: "") }
    var note by rememberSaveable(tripId) { mutableStateOf(draft?.note ?: "") }
    var categoryName by rememberSaveable(tripId) { mutableStateOf(draft?.category) }
    var dateOpen by rememberSaveable { mutableStateOf(false) }
    var categoryOpen by rememberSaveable { mutableStateOf(false) }
    var detailsOpen by rememberSaveable { mutableStateOf(false) }
    var currencyOpen by rememberSaveable { mutableStateOf(false) }
    var listening by remember { mutableStateOf(false) }
    var voicePhase by remember { mutableStateOf(VoiceEntryPhase.PREPARING) }
    var pendingVoiceAmount by remember { mutableStateOf<com.ariadne.model.SpokenAmount?>(null) }
    var notesOpen by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val category = Category.ofOrNull(categoryName)
    val voice = LocalVoiceEntry.current
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    // The hero card is the book's own navy, not a hand-written shade of it: one blue
    // means one blue, and the ink on it is the palette's own onBlue.
    val ink = if (paper.isNight) paper.bluePressed else paper.navy
    val white = paper.onBlue
    val fieldShape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp)
    var active by remember { mutableStateOf(true) }
    androidx.compose.runtime.DisposableEffect(voice) {
        active = true
        onDispose { active = false; voice?.cancel() }
    }
    fun listen() {
        if (voice?.available != true) {
            error = "Offline English voice is available in the Android build. You can type your note here."
            return
        }
        if (listening) return
        focus.clearFocus(); keyboard?.hide()
        listening = true; notesOpen = true; error = null
        pendingVoiceAmount = null
        val defaultCurrency = com.ariadne.model.CurrencyCode.parseOrNull(currency) ?: state.trip?.baseCurrency
        voice.listen(onPhaseChanged = { voicePhase = it }) { heard ->
            if (active) {
                listening = false
                if (!heard.isNullOrBlank()) {
                    val amountHeard = com.ariadne.model.SpokenExpense.parse(heard, defaultCurrency)
                    if (amountHeard != null) {
                        pendingVoiceAmount = amountHeard
                    } else {
                        val result = com.ariadne.app.ExpenseNotes.append(note, heard)
                        note = result.text
                        if (result.overflow) error = "Your note is over 2,000 characters. Edit it before saving; no words were discarded."
                    }
                } else if (heard != null) error = "No voice note was added. You can try again or type."
            }
        }
    }
    LaunchedEffect(state.manualVoiceRequested) {
        if (state.manualVoiceRequested) {
            model.consumeManualVoiceRequest()
            if (state.trip != null && !state.trip.isClosed) listen()
        }
    }
    Box(Modifier.fillMaxSize().background(paper.bg), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 740.dp).fillMaxSize()) {
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = if (wide) 36.dp else Bone.Margin)
                    .padding(top = 10.dp, bottom = 18.dp),
            ) {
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
                            .tap("Back from manual entry") {
                                focus.clearFocus(); keyboard?.hide(); model.back()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Glyph.Back, paper, size = 20.dp)
                    }
                    PillButton("Day's record", paper) {
                        model.keepManualDraft(com.ariadne.app.ManualExpenseDraft(tripId, amount, currency, date, merchant, note, categoryName))
                        focus.clearFocus(); keyboard?.hide()
                        model.go(Route.Record(com.ariadne.model.LocalDay.parseOrNull(date)))
                    }
                }
                Spacer(Modifier.height(14.dp))
                com.ariadne.design.Eyebrow(state.trip?.displayTitle() ?: "Your journey", paper)
                Spacer(Modifier.height(8.dp))
                com.ariadne.design.PageTitle("Add expense", paper, size = if (wide) 48.sp else 38.sp)
                Spacer(Modifier.height(18.dp))
                if (state.trip == null || !state.trip.acceptsCaptures) {
                    Leaf(paper = paper, inset = 18.dp, radius = Bone.RadiusMedium) {
                        Body(
                            if (state.trip == null) "Create or open a trip before adding an expense."
                            else "This trip is closing or closed. Reopen it or cancel closing before adding an expense.",
                            paper,
                            color = paper.inkSoft,
                        )
                        Spacer(Modifier.height(14.dp))
                        OutlineAction("Open your trips", paper, { model.go(Route.Trips) })
                    }
                    return@Column
                }

                // Hero amount card with currency selector pill and mic shortcut.
                val amountCardShape = androidx.compose.foundation.shape.RoundedCornerShape(Bone.RadiusMedium)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .shadow(if (paper.isNight) 0.dp else 4.dp, amountCardShape)
                        .clip(amountCardShape)
                        .background(ink),
                ) {
                    Column(Modifier.fillMaxWidth().padding(18.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Label("Amount", paper, color = white.copy(alpha = 0.78f))
                            Row(
                                Modifier
                                    .clip(CircleShape)
                                    .background(white.copy(alpha = 0.14f), CircleShape)
                                    .border(Bone.Hairline, white.copy(alpha = 0.28f), CircleShape)
                                    .tap("Choose expense currency") { currencyOpen = !currencyOpen }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Body("$currency ▾", paper, color = white, size = 12.sp, lineHeight = 15.sp)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val code = com.ariadne.model.CurrencyCode.parseOrNull(currency) ?: state.trip.baseCurrency
                            Body(code.symbol(), paper, color = white.copy(alpha = 0.85f), size = 32.sp, lineHeight = 38.sp)
                            Box(Modifier.weight(1f)) {
                                if (amount.isEmpty()) {
                                    // A placeholder is still a word someone has to read:
                                    // at 0.42 alpha this was a whisper on navy (about
                                    // 2.1:1). Ink at this size reads at 6.9:1, and it is
                                    // the shape of the number, not a hint.
                                    Body("0.00", paper, color = white.copy(alpha = 0.62f), size = 36.sp, lineHeight = 42.sp, tnum = true)
                                }
                                androidx.compose.foundation.text.BasicTextField(
                                    value = amount,
                                    onValueChange = { amount = it; error = null },
                                    singleLine = true,
                                    textStyle = androidx.compose.ui.text.TextStyle(
                                        fontFamily = Bone.Sans,
                                        fontSize = 36.sp,
                                        color = white,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    cursorBrush = androidx.compose.ui.graphics.SolidColor(white),
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Amount" },
                                )
                            }
                            MicDisc(
                                paper = paper,
                                listening = listening,
                                description = "Speak amount or note",
                                extent = 44.dp,
                                enabled = !listening,
                            ) { listen() }
                        }
                        if (listening) {
                            Spacer(Modifier.height(10.dp))
                            VoiceActivity(voicePhase, paper)
                        }
                    }
                }
                if (currencyOpen) {
                    Spacer(Modifier.height(14.dp))
                    Label("Currency", paper, color = paper.inkSoft)
                    Spacer(Modifier.height(10.dp))
                    // The same four chips as the photograph's page, plus the full list
                    // underneath for the codes that are not in the shortlist: a person
                    // paying in ISK should not have to leave the page to say so.
                    CurrencyPicker(
                        selected = currency,
                        paper = paper,
                        tripCurrency = state.trip.baseCurrency.code,
                    ) { chosen ->
                        currency = chosen
                        error = null
                    }
                    Spacer(Modifier.height(6.dp))
                    CurrencyField("Another currency", currency, paper, onChoose = { currency = it; currencyOpen = false; error = null })
                }

                pendingVoiceAmount?.let { heard ->
                    val heardCurrency = heard.currency
                        ?: com.ariadne.model.CurrencyCode.parseOrNull(currency)
                        ?: state.trip.baseCurrency
                    val heardPlace = heard.remainder.trim().replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                    Spacer(Modifier.height(12.dp))
                    Leaf(paper = paper, tint = paper.blueWash, edge = paper.blueEdge, inset = 14.dp) {
                        Label("Heard by voice", paper, color = paper.blue)
                        Spacer(Modifier.height(4.dp))
                        com.ariadne.design.Money(
                            com.ariadne.model.Money.ofMinor(heard.minor).formatWithSymbol(heardCurrency),
                            paper,
                            size = 26.sp,
                        )
                        if (heardPlace.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Body("Place or item · $heardPlace", paper, color = paper.ink, size = 13.sp)
                        }
                        Spacer(Modifier.height(4.dp))
                        Body("Check what was heard before filling your expense.", paper, color = paper.inkSoft, size = 12.sp, lineHeight = 16.sp)
                        Spacer(Modifier.height(10.dp))
                        PillButton(
                            label = if (heardPlace.isNotBlank() && merchant.isBlank()) "Use price & place" else "Use this price",
                            paper = paper,
                            filled = true,
                        ) {
                            amount = com.ariadne.model.Money.ofMinor(heard.minor).format(heardCurrency, grouping = false)
                            currency = heardCurrency.code
                            if (heardPlace.isNotBlank() && merchant.isBlank()) {
                                merchant = heardPlace.take(60)
                                detailsOpen = true
                            }
                            pendingVoiceAmount = null
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            QuietAction("Keep as note instead", paper, {
                                val fallbackText = buildString {
                                    if (heardPlace.isNotBlank()) append(heardPlace).append(" · ")
                                    append(com.ariadne.model.Money.ofMinor(heard.minor).formatWithSymbol(heardCurrency))
                                }
                                val result = com.ariadne.app.ExpenseNotes.append(note, fallbackText)
                                note = result.text
                                notesOpen = true
                                pendingVoiceAmount = null
                            }, color = paper.inkSoft)
                            QuietAction("Dismiss", paper, { pendingVoiceAmount = null }, color = paper.inkFaint)
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Leaf(paper = paper, inset = 16.dp, radius = Bone.RadiusMedium) {
                    val parsedDate = com.ariadne.model.LocalDay.parseOrNull(date)
                    val todayRef = state.calendarToday ?: state.today
                    val dateShown = when {
                        parsedDate == null -> "Select date"
                        todayRef != null && parsedDate == todayRef -> "Today, ${parsedDate.humanDate()}"
                        else -> parsedDate.humanDate()
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .tap("Choose date") { dateOpen = !dateOpen }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Glyph.Date, paper, size = 18.dp, color = paper.inkSoft)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Label("Date", paper, color = paper.inkSoft)
                                Spacer(Modifier.height(2.dp))
                                Body(dateShown, paper, color = paper.ink, size = 14.sp)
                            }
                        }
                        Icon(Glyph.Chevron, paper, size = 15.dp, color = paper.inkFaint)
                    }
                    if (dateOpen) {
                        Spacer(Modifier.height(10.dp))
                        val openDays = model.daysOpenForFiling().takeLast(6)
                        if (openDays.isNotEmpty()) {
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                openDays.forEach { d ->
                                    val label = if (todayRef != null && d == todayRef) "Today" else "${d.day} ${listOf("Jan","Feb","Mar","Apr","May","Jun","Jul","Aug","Sep","Oct","Nov","Dec")[(d.month - 1).coerceIn(0, 11)]}"
                                    SelectableChip(label = label, selected = d.iso == date, paper = paper) {
                                        date = d.iso
                                        error = null
                                        dateOpen = false
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                        LineField("Date · YYYY-MM-DD", date, "YYYY-MM-DD", paper, onChange = { date = it; error = null }, serif = false)
                    }

                    Spacer(Modifier.height(14.dp))
                    Rule(paper, color = paper.edge)
                    Spacer(Modifier.height(14.dp))

                    Label("Category", paper, color = paper.inkSoft)
                    Spacer(Modifier.height(8.dp))
                    ManualCategories(category, paper) { categoryName = if (category == it) null else it.name }
                    if (category in state.trip.receiptRequiredCategories) {
                        Spacer(Modifier.height(8.dp))
                        Body(
                            "${category?.label} needs a receipt photo. Save keeps this expense for review until a photo is attached.",
                            paper,
                            color = paper.inkSoft,
                            size = 12.sp,
                            lineHeight = 17.sp,
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    Rule(paper, color = paper.edge)
                    Spacer(Modifier.height(14.dp))

                    PaymentChoices(state.trip.lastPaymentMethod, paper) { model.choosePayment(it) }
                }

                Spacer(Modifier.height(14.dp))
                Leaf(paper = paper, inset = 16.dp, radius = Bone.RadiusMedium) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .tap("Toggle merchant and note") { detailsOpen = !detailsOpen; notesOpen = detailsOpen },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Label("Merchant & note (optional)", paper, color = paper.inkSoft)
                            Spacer(Modifier.height(2.dp))
                            val summary = listOfNotNull(
                                merchant.takeIf { it.isNotBlank() },
                                note.takeIf { it.isNotBlank() }?.take(48),
                            ).joinToString(" · ").ifBlank { "Add shop name or note…" }
                            Body(summary, paper, color = if (merchant.isBlank() && note.isBlank()) paper.inkFaint else paper.ink, size = 13.sp)
                        }
                        Icon(Glyph.Chevron, paper, size = 15.dp, color = paper.inkFaint)
                    }
                    if (detailsOpen || notesOpen || merchant.isNotBlank() || note.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        LineField(
                            "Merchant or place",
                            merchant,
                            "Where was it?",
                            paper,
                            onChange = { merchant = it.take(60) },
                            serif = false,
                        )
                        Spacer(Modifier.height(10.dp))
                        LineField(
                            "Note",
                            note,
                            "Add a note…",
                            paper,
                            onChange = { note = it; error = null },
                            serif = false,
                            textSize = 14.sp,
                            singleLine = false,
                        )
                        if (note.length > 1800) {
                            Spacer(Modifier.height(4.dp))
                            Body("${note.length} / 2,000 characters", paper, size = 11.sp, tnum = true)
                        }
                    }
                }

                error?.let {
                    Spacer(Modifier.height(12.dp))
                    Body(it, paper, color = paper.blue, size = 13.sp, lineHeight = 18.sp)
                }
            }

            // Sticky bottom CTA bar so Save expense stays immediately reachable.
            if (state.trip != null && state.trip.acceptsCaptures) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(paper.raised)
                ) {
                    Rule(paper, color = paper.edge)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (wide) 36.dp else Bone.Margin, vertical = 12.dp),
                    ) {
                        val canSaveWithoutAmount = amount.none { it.isDigit() }
                        Action(
                            text = when {
                                state.busy -> "Saving…"
                                canSaveWithoutAmount -> "Keep without an amount"
                                else -> "Save expense"
                            },
                            paper = paper,
                            onClick = {
                                error = model.saveManualEntry(amount, currency, date, merchant, category, note)
                                if (error == null) { focus.clearFocus(); keyboard?.hide() }
                            },
                            accent = true,
                            enabled = !state.busy && !listening,
                            corner = Bone.RadiusFull,
                        )
                        if (canSaveWithoutAmount) {
                            // The bar changes its word rather than going grey: an empty
                            // amount is a choice the person made, not a mistake, and a
                            // disabled button would tell them they had made one.
                            Spacer(Modifier.height(6.dp))
                            Body(
                                "You can add the figure at Close Day.",
                                paper,
                                color = paper.inkFaint,
                                size = 12.sp,
                                lineHeight = 17.sp,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Natural-width category chips that wrap cleanly at any font scale. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManualCategories(selected: Category?, paper: Paper, onSelect: (Category) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Category.entries.forEach { category ->
            SelectableChip(
                label = category.label,
                selected = category == selected,
                paper = paper,
            ) { onSelect(category) }
        }
    }
}

@Composable
public fun DataExportPage(state: AppUiState, model: AppModel, paper: Paper, wide: Boolean) {
    val dataExporter = LocalDataArchiveExporter.current
    var restoreArmed by rememberSaveable { mutableStateOf(false) }
    Page(
        paper = paper,
        wide = wide,
        railDocked = state.railDocked,
        onToggleRail = { model.toggleRail() },
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = if (wide) Bone.MarginWide else Bone.Margin, vertical = 22.dp),
        ) {
            Masthead(
                number = "",
                eyebrow = "Your copy",
                title = "Archive & restore",
                paper = paper,
                wide = wide,
                lede = "Save a complete local ZIP copy of your record, or restore one onto this device.",
            )
            Spacer(Modifier.height(24.dp))
            val canImport = dataExporter?.canImportZip == true
            val hasExistingTrips = state.trips.isNotEmpty()
            if (wide) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(44.dp), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) { ExportContents(paper) }
                    Column(Modifier.weight(1f)) {
                        ExportSafety(
                            paper = paper,
                            unavailable = dataExporter == null,
                            canImport = canImport,
                            hasExistingTrips = hasExistingTrips,
                            restoreArmed = restoreArmed,
                            busy = state.busy,
                            onExport = { dataExporter?.let { model.exportData(it) } },
                            onArmRestore = { restoreArmed = true },
                            onCancelRestore = { restoreArmed = false },
                            onImport = {
                                restoreArmed = false
                                dataExporter?.let { model.importData(it) }
                            },
                        )
                    }
                }
            } else {
                ExportContents(paper)
                Spacer(Modifier.height(24.dp))
                ExportSafety(
                    paper = paper,
                    unavailable = dataExporter == null,
                    canImport = canImport,
                    hasExistingTrips = hasExistingTrips,
                    restoreArmed = restoreArmed,
                    busy = state.busy,
                    onExport = { dataExporter?.let { model.exportData(it) } },
                    onArmRestore = { restoreArmed = true },
                    onCancelRestore = { restoreArmed = false },
                    onImport = {
                        restoreArmed = false
                        dataExporter?.let { model.importData(it) }
                    },
                )
            }
            Spacer(Modifier.height(14.dp))
            state.notice?.let { Body(it.text, paper, color = paper.inkSoft, size = 12.sp, lineHeight = 18.sp) }
        }
    }
}

/**
 * How the book works: the ritual, the record, and the things it refuses to do.
 *
 * Three short sections, in the order a person meets them: what the shutter does and
 * when the day closes; what the three states of a day mean (so "Counted" and "Closed"
 * are not a puzzle); and what this app will never do — no account, no server, no
 * currency conversion it cannot state the rate for.
 *
 * It exists because the first page explains the app once, on day one, and a person
 * three weeks into a trip has no way to re-read any of it. The copy is the app's own
 * voice: short sentences, no feature list, no promises about the future.
 */
@Composable
public fun HowItWorksPage(paper: Paper, wide: Boolean) {
    Page(paper = paper, wide = wide, railDocked = false, onToggleRail = {}) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = if (wide) Bone.MarginWide else Bone.Margin, vertical = 22.dp),
        ) {
            // No arrow here: this page is reached from More and the shell draws the one
            // back control, in the same place as on every other stacked page.
            Spacer(Modifier.height(6.dp))
            Eyebrow("How it works", paper)
            Spacer(Modifier.height(8.dp))
            PageTitle("One trip at a time", paper, size = if (wide) 48.sp else 40.sp)
            Spacer(Modifier.height(16.dp))
            Rule(paper, color = paper.ink)
            Spacer(Modifier.height(22.dp))

            HowSection(
                "The ritual",
                listOf(
                    "The shutter takes the photograph. Nothing is typed here unless you want to.",
                    "An amount read from the photograph is a guess until you say it is right, and the app says so.",
                    "At night the day closes: every frame is kept, priced, or left open, and then the page is signed.",
                ),
                paper,
            )
            HowSection(
                "The three states of a day",
                listOf(
                    "Open — there are photographs, or it is today, and nobody has closed it.",
                    "Counted — every kept photograph has an amount. The arithmetic is complete.",
                    "Closed — you closed the day. It is part of the record now; it can still be edited, deliberately.",
                ),
                paper,
            )
            HowSection(
                "What it will not do",
                listOf(
                    "No account, no sync, no upload. Everything stays in this app's own folder.",
                    "No currency total without the rate it used: an amount it cannot convert is named, never silently dropped.",
                    "No zeros in place of unknowns. A photograph without a figure says it has none.",
                ),
                paper,
            )

            Spacer(Modifier.height(26.dp))
            Rule(paper, color = paper.edge)
            Spacer(Modifier.height(14.dp))
            Body(
                "Ariadne ${com.ariadne.app.AppVersion.name} · kept locally on this device",
                paper,
                color = paper.inkFaint,
                size = 12.sp,
                lineHeight = 17.sp,
            )
        }
    }
}

@Composable
private fun HowSection(title: String, lines: List<String>, paper: Paper) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ThreadMark(paper.brassInk, 18.dp)
        Spacer(Modifier.width(10.dp))
        RowTitle(title, paper, size = 18.sp)
    }
    Spacer(Modifier.height(10.dp))
    lines.forEach { line ->
        Body(line, paper, color = paper.inkMid, size = 14.sp, lineHeight = 21.sp)
        Spacer(Modifier.height(8.dp))
    }
    Spacer(Modifier.height(18.dp))
}

@Composable
private fun ExportContents(paper: Paper) {
    Label("Inside the archive", paper, color = paper.blue, size = 9.sp, tracking = 1.5.sp)
    Spacer(Modifier.height(10.dp))
    Title("Your record, together.", paper, size = 24.sp, lineHeight = 29.sp)
    Spacer(Modifier.height(9.dp))
    Body("One local ZIP with your trips, entries, exchange rates, travellers, audit lines, and receipt photos (`ariadne-export-v1`), alongside CSV summaries you can inspect anywhere.",
        paper, color = paper.inkSoft, size = 14.sp, lineHeight = 21.sp)
}

@Composable
private fun ExportSafety(
    paper: Paper,
    unavailable: Boolean,
    canImport: Boolean,
    hasExistingTrips: Boolean,
    restoreArmed: Boolean,
    busy: Boolean,
    onExport: () -> Unit,
    onArmRestore: () -> Unit,
    onCancelRestore: () -> Unit,
    onImport: () -> Unit,
) {
    Rule(paper, color = paper.edgeStrong)
    Spacer(Modifier.height(13.dp))
    Label("Before you save or restore", paper, color = paper.inkSoft, size = 9.sp, tracking = 1.5.sp)
    Spacer(Modifier.height(8.dp))
    Body("The ZIP is not encrypted and contains sensitive records and photos. A cloud-backed save location may upload it. Store and share it carefully.",
        paper, color = paper.inkMid, size = 13.sp, lineHeight = 20.sp)
    Spacer(Modifier.height(18.dp))
    if (unavailable) {
        Body("This build does not provide a file surface, so it cannot save or open an archive here.",
            paper, color = paper.inkFaint, size = 12.sp, lineHeight = 18.sp)
    } else {
        Action(if (busy) "Working…" else "Create ZIP archive", paper, onExport,
            accent = true, enabled = !busy)
        if (canImport) {
            Spacer(Modifier.height(22.dp))
            Rule(paper)
            Spacer(Modifier.height(14.dp))
            Label("Restore from archive", paper, color = paper.inkSoft, size = 9.sp, tracking = 1.5.sp)
            Spacer(Modifier.height(8.dp))
            Body(
                if (hasExistingTrips) {
                    "Restoring an Ariadne ZIP archive replaces the trips, rates, and receipt photos currently on this device. Export a fresh copy first if you want to keep both."
                } else {
                    "Choose a previously exported Ariadne ZIP archive to restore its trips, rates, preferences, and receipt photos onto this device."
                },
                paper,
                color = paper.inkMid,
                size = 13.sp,
                lineHeight = 20.sp,
            )
            Spacer(Modifier.height(14.dp))
            if (hasExistingTrips && !restoreArmed) {
                OutlineAction("Restore from ZIP archive", paper, onArmRestore)
            } else if (hasExistingTrips) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Action("Choose ZIP and replace", paper, onImport, fill = false, enabled = !busy)
                    OutlineAction("Cancel", paper, onCancelRestore)
                }
            } else {
                OutlineAction("Restore from ZIP archive", paper, onImport)
            }
        }
    }
}

@Composable
public fun LegalPage(state: AppUiState, paper: Paper, wide: Boolean, terms: Boolean) {
    val sections = if (terms) LegalContent.terms() else LegalContent.privacy(state.storageDisclosure, state.rateDisclosure)
    Page(paper, wide) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {
            Label("About this build", paper, color = paper.inkSoft)
            Spacer(Modifier.height(14.dp))
            Title(if (terms) "Terms of use" else "Privacy policy", paper,
                size = if (wide) 44.sp else 34.sp, lineHeight = if (wide) 49.sp else 39.sp)
            Spacer(Modifier.height(12.dp))
            Body("Updated ${LegalContent.Revision} · Product disclosure draft", paper,
                color = paper.inkFaint, size = 11.sp, lineHeight = 17.sp)
            Spacer(Modifier.height(24.dp))
            Column(Modifier.fillMaxWidth().background(paper.sunk).padding(18.dp)) {
                Title("The short version", paper, size = 22.sp)
                Spacer(Modifier.height(10.dp))
                Body(if (terms) "Keep your own copy. Check suggested figures. Choose what you share."
                    else "Your record is local. Optional services can connect outside the app. You control exports and sharing.",
                    paper, size = 15.sp, lineHeight = 23.sp)
            }
            Spacer(Modifier.height(12.dp))
            sections.forEachIndexed { index, section ->
                LegalSection("${(index + 1).toString().padStart(2, '0')}  ${section.title}", section.text, paper)
            }
            Spacer(Modifier.height(20.dp))
            Body("Operator and contact details are still required before public release. These pages do not claim that legal review is complete.",
                paper, color = paper.inkFaint, size = 12.sp, lineHeight = 19.sp)
        }
    }
}

@Composable
private fun LegalSection(title: String, text: String, paper: Paper) {
    Spacer(Modifier.height(24.dp))
    Title(title, paper, size = 22.sp, lineHeight = 28.sp)
    Spacer(Modifier.height(10.dp))
    Body(text, paper, color = paper.inkSoft, size = 15.sp, lineHeight = 25.sp)
    Spacer(Modifier.height(24.dp))
    Rule(paper)
}
