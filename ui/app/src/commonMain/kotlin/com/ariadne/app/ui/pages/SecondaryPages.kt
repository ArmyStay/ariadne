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
import com.ariadne.design.TravelGlobeArtwork
import com.ariadne.design.TripStockPhoto
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.AppModel
import com.ariadne.app.AppTextKey
import com.ariadne.app.categoryKey
import com.ariadne.app.language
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
import com.ariadne.design.NightBackdrop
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
    Row(Modifier.fillMaxWidth().heightIn(min = 76.dp).tap(title, onClick = onClick)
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

@Composable
public fun MorePage(state: AppUiState, model: AppModel, paper: Paper, wide: Boolean) {
    val t = language()
    Page(paper, wide, backdrop = {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(paper.blueWash.copy(alpha = 0.48f), paper.bg)))) {
            TravelGlobeArtwork(Modifier.align(Alignment.TopEnd).offset(x = 80.dp, y = (-80).dp)
                .width(if (wide) 480.dp else 300.dp).height(350.dp), opacity = if (paper.isNight) 0.12f else 0.48f)
        }
    }) {
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
                .padding(bottom = Bone.DockClearance),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            com.ariadne.design.Eyebrow(t.text(AppTextKey.MoreTitle), paper, number = "04", color = paper.blue, modifier = Modifier.weight(1f))
                Box(Modifier.size(44.dp).shadow(3.dp, CircleShape).clip(CircleShape)
                    .background(paper.raised).border(Bone.Hairline, paper.edge, CircleShape)
                    .tap(t.text(AppTextKey.MoreOpenSettings)) { model.go(Route.Preferences) }, contentAlignment = Alignment.Center) {
                    Icon(Glyph.Gear, paper, size = 22.dp, color = paper.blue)
                }
            }
            Spacer(Modifier.height(12.dp))
            Title(t.text(AppTextKey.MoreTitle), paper, italic = true, size = if (wide) 64.sp else 56.sp, lineHeight = 64.sp)
            Spacer(Modifier.height(7.dp))
            Body(t.text(AppTextKey.MoreJourneyPrefs), paper,
                color = paper.inkSoft, size = 14.sp, lineHeight = 21.sp)
            Spacer(Modifier.height(32.dp))
            MoreContextStrip(state, paper) {
                val trip = state.trip
                when {
                    trip == null -> model.go(Route.Trips)
                    trip.isClosed -> model.go(Route.TripCard(trip.id))
                    else -> model.go(Route.Trip)
                }
            }
            Spacer(Modifier.height(28.dp))
            MoreSection(t.text(AppTextKey.MoreQuickAccessNow), paper, t.text(AppTextKey.MoreJumpRightIn))
            Spacer(Modifier.height(14.dp))
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val stacked = maxWidth < 320.dp || (!wide && LocalDensity.current.fontScale > 1.3f)
                val tripsDetail = t.text(AppTextKey.MoreTripsOnDevice, "count" to state.trips.size)
                if (stacked) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        MoreShortcut(Glyph.Trip, t.text(AppTextKey.MoreTripsRow), tripsDetail, paper, Modifier.fillMaxWidth()) { model.go(Route.Trips) }
                        MoreShortcut(Glyph.Budget, t.text(AppTextKey.AddTitle), t.text(AppTextKey.MoreNoPhotoExpense), paper, Modifier.fillMaxWidth()) { model.go(Route.ManualEntry) }
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MoreShortcut(Glyph.Trip, t.text(AppTextKey.MoreTripsRow), tripsDetail, paper, Modifier.weight(1f)) { model.go(Route.Trips) }
                        MoreShortcut(Glyph.Budget, t.text(AppTextKey.AddTitle), t.text(AppTextKey.MoreNoPhotoNeeded), paper, Modifier.weight(1f)) { model.go(Route.ManualEntry) }
                    }
                }
            }
            Spacer(Modifier.height(30.dp))
            if (wide) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(32.dp), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) { MoreTools(state, model, paper) }
                    Column(Modifier.weight(1f)) { FeedbackCard(state, model, paper) }
                }
                Spacer(Modifier.height(18.dp))
                MoreAbout(model, paper)
            } else {
                MoreTools(state, model, paper)
                Spacer(Modifier.height(18.dp))
                FeedbackCard(state, model, paper)
                Spacer(Modifier.height(18.dp))
                MoreAbout(model, paper)
            }
            Spacer(Modifier.height(18.dp))
            Body(t.text(AppTextKey.MorePrivacyBoundariesNow),
                paper, color = paper.inkFaint, size = 11.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun MoreContextStrip(state: AppUiState, paper: Paper, onClick: () -> Unit) {
    val t = language()
    val trip = state.trip
    val title = trip?.displayTitle() ?: t.text(AppTextKey.MoreNoOpenTripNow)
    val detail = trip?.let {
        t.text(AppTextKey.MoreTripCurrency, "place" to (it.place ?: t.text(AppTextKey.MoreYourJourney)), "currency" to it.baseCurrency.code)
    } ?: t.text(AppTextKey.MoreRegisterReady)
    val shape = RoundedCornerShape(22.dp)
    val largeType = LocalDensity.current.fontScale > 1.3f
    Box(Modifier.fillMaxWidth().shadow(5.dp, shape).clip(shape).background(paper.raised)
        .border(Bone.Hairline, paper.edge, shape)
        .tap(t.text(if (trip == null) AppTextKey.MoreOpenTripsNow else AppTextKey.MoreOpenCurrentTrip), onClick = onClick)) {
        // Bundled, decorative stock — never a claim about this journey's destination.
        TripStockPhoto(8, Modifier.matchParentSize().alpha(if (paper.isNight) 0.18f else 0.5f))
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(
            paper.raised, paper.raised.copy(alpha = 0.94f), paper.raised.copy(alpha = 0.2f)))))
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(4.dp).height(57.dp).background(paper.blue, CircleShape))
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Label(t.text(when { trip == null -> AppTextKey.MoreTravelBook; trip.isClosed -> AppTextKey.MoreLastJourney; else -> AppTextKey.MoreCurrentJourney }),
                    paper, color = paper.inkSoft, size = 8.5.sp, tracking = 1.sp)
                Spacer(Modifier.height(6.dp))
                Title(title, paper, size = 22.sp, lineHeight = 26.sp)
                Spacer(Modifier.height(4.dp))
                Body(detail, paper, color = paper.inkSoft, size = 12.sp, lineHeight = 17.sp)
                if (largeType) {
                    Spacer(Modifier.height(8.dp))
                    Body(t.text(AppTextKey.MoreViewDetails), paper, color = paper.blue, size = 12.sp)
                }
            }
            if (!largeType) {
                Spacer(Modifier.width(12.dp))
                Box(Modifier.width(1.dp).height(42.dp).background(paper.blueEdge))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.width(52.dp)) {
                    Label(t.text(AppTextKey.MoreView), paper, color = paper.inkSoft)
                    Spacer(Modifier.height(5.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Body(t.text(AppTextKey.MoreDetails), paper, color = paper.blue, size = 12.sp)
                        Icon(Glyph.Chevron, paper, size = 11.dp, color = paper.blue)
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreShortcut(glyph: Glyph, title: String, detail: String, paper: Paper, modifier: Modifier, onClick: () -> Unit) {
    val t = language()
    val shape = RoundedCornerShape(22.dp)
    Row(modifier.heightIn(min = 88.dp).shadow(4.dp, shape).clip(shape).background(paper.raised)
        .border(Bone.Hairline, paper.edge, shape).tap(title, onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Box(Modifier.size(36.dp).background(paper.blueWash, CircleShape)
            .border(Bone.Hairline, paper.edge, CircleShape), contentAlignment = Alignment.Center) {
            Icon(glyph, paper, size = 20.dp, color = paper.blue)
        }
        Column(Modifier.weight(1f)) {
            Title(title, paper, size = if (title == t.text(AppTextKey.MoreTripsRow)) 19.sp else 16.sp, lineHeight = 21.sp)
            Spacer(Modifier.height(4.dp))
            Body(detail, paper, color = paper.inkSoft, size = 12.sp, lineHeight = 16.sp)
        }
        Icon(Glyph.Chevron, paper, size = 11.dp, color = paper.blue)
    }
}

@Composable
private fun MoreTools(state: AppUiState, model: AppModel, paper: Paper) {
    val t = language()
    MoreSection(t.text(AppTextKey.MoreOnDevice), paper)
    Spacer(Modifier.height(14.dp))
    val shape = RoundedCornerShape(24.dp)
    Column(Modifier.fillMaxWidth().shadow(4.dp, shape).clip(shape).background(paper.raised)
        .border(Bone.Hairline, paper.edge, shape).padding(horizontal = 14.dp, vertical = 2.dp)) {
        MoreDestination(Glyph.Edit, t.text(AppTextKey.MoreSettingsProfileNow), t.text(AppTextKey.MoreSettingsProfileDesc), paper) { model.go(Route.Preferences) }
        Rule(paper)
        MoreDestination(Glyph.Date, t.text(AppTextKey.MoreRemindersNow),
            if (state.reminder.enabled) t.text(AppTextKey.MoreReminderAt, "clock" to state.reminder.clock) else t.text(AppTextKey.MoreReminderOffNow),
            paper) { model.openReminderSheet() }
        Rule(paper)
        MoreDestination(Glyph.Share, t.text(AppTextKey.MoreExportRestore), t.text(AppTextKey.MoreExportRestoreDesc), paper) { model.go(Route.DataExport) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoreAbout(model: AppModel, paper: Paper) {
    val t = language()
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center,
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        QuietAction(t.text(AppTextKey.MorePrivacyPolicy), paper, { model.go(Route.PrivacyPolicy) }, color = paper.inkSoft)
        Box(Modifier.height(44.dp).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
            Body("|", paper, color = paper.inkFaint, size = 12.sp)
        }
        QuietAction(t.text(AppTextKey.MoreTermsOfUse), paper, { model.go(Route.Terms) }, color = paper.inkSoft)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeedbackCard(state: AppUiState, model: AppModel, paper: Paper) {
    val t = language()
    var message by rememberSaveable { mutableStateOf("") }
    var topic by rememberSaveable { mutableStateOf(t.text(AppTextKey.FeedbackProblem)) }
    LaunchedEffect(Unit) { model.clearFeedbackCopy() }
    Leaf(paper = paper, radius = 22.dp, inset = 16.dp, tint = paper.blueWash, edge = paper.blueEdge.copy(alpha = 0.65f)) {
        val innerShape = RoundedCornerShape(LocalContainerInnerRadius.current ?: 6.dp)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 400.dp) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
                    Title(t.text(AppTextKey.FeedbackCardTitle), paper, size = 24.sp, lineHeight = 28.sp, modifier = Modifier.weight(0.9f))
                    Body(t.text(AppTextKey.FeedbackCardPrompt), paper, color = paper.inkSoft, size = 12.sp, lineHeight = 18.sp, modifier = Modifier.weight(1.1f))
                }
            } else {
                Title(t.text(AppTextKey.FeedbackCardTitle), paper, size = 26.sp, lineHeight = 30.sp)
                Spacer(Modifier.height(6.dp))
                Body(t.text(AppTextKey.FeedbackCardPrompt), paper, color = paper.inkSoft, size = 13.sp, lineHeight = 19.sp)
            }
        }
        Spacer(Modifier.height(16.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(AppTextKey.FeedbackProblem, AppTextKey.FeedbackSuggestion, AppTextKey.FeedbackSomethingElse).forEach { choiceKey ->
                val choice = t.text(choiceKey)
                Box(Modifier.heightIn(min = 44.dp).clip(innerShape)
                    .background(if (topic == choice) paper.ink else paper.raised, innerShape)
                    .border(Bone.Hairline, if (topic == choice) paper.ink else paper.edge, innerShape)
                    .tap(t.text(AppTextKey.FeedbackTopicAccessible, "topic" to choice)) { topic = choice; model.clearFeedbackCopy() }
                    .semantics { selected = topic == choice }.padding(horizontal = 12.dp, vertical = 12.dp)) {
                    Body(choice, paper, color = if (topic == choice) paper.onBlue else paper.inkMid, size = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        LineField(t.text(AppTextKey.FeedbackYourNote), message, t.text(AppTextKey.FeedbackPromptHint), paper,
            onChange = { message = it.take(2000); model.clearFeedbackCopy() }, serif = false, textSize = 16.sp, singleLine = false)
        Spacer(Modifier.height(16.dp))
        OutlineAction(if (state.feedbackCopied) t.text(AppTextKey.FeedbackCopiedReady) else t.text(AppTextKey.FeedbackCopy), paper,
            { model.copyFeedbackNote(message, topic) }, enabled = message.isNotBlank())
        state.feedbackCopyError?.let {
            Spacer(Modifier.height(10.dp))
            Body(it, paper, color = paper.inkSoft, size = 12.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.height(12.dp))
        Body(t.text(AppTextKey.FeedbackPrivacyNote), paper, color = paper.inkFaint, size = 11.sp, lineHeight = 17.sp)
    }
}

@Composable
public fun ManualEntryPage(state: AppUiState, model: AppModel, paper: Paper, wide: Boolean) {
    val t = language()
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
    val ink = if (paper.isNight) paper.blueWash else paper.blue
    val white = Bone.Paper
    val fieldShape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp)
    var active by remember { mutableStateOf(true) }
    androidx.compose.runtime.DisposableEffect(voice) {
        active = true
        onDispose { active = false; voice?.cancel() }
    }
    fun listen() {
        if (voice?.available != true) {
            error = t.text(AppTextKey.AddVoiceUnavailable)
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
                        if (result.overflow) error = t.text(AppTextKey.AddNoteTooLong)
                    }
                } else if (heard != null) error = t.text(AppTextKey.AddNoVoice)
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
        if (paper.isNight) NightBackdrop(paper, Modifier.fillMaxSize())
        else ScannerBackdrop(paper, Modifier.fillMaxSize())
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
                            .tap(t.text(AppTextKey.AddBack)) {
                                focus.clearFocus(); keyboard?.hide(); model.back()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Glyph.Back, paper, size = 20.dp)
                    }
                    PillButton(t.text(AppTextKey.AddDayRecord), paper) {
                        model.keepManualDraft(com.ariadne.app.ManualExpenseDraft(tripId, amount, currency, date, merchant, note, categoryName))
                        focus.clearFocus(); keyboard?.hide()
                        model.go(Route.Record(com.ariadne.model.LocalDay.parseOrNull(date)))
                    }
                }
                Spacer(Modifier.height(14.dp))
                com.ariadne.design.Eyebrow(state.trip?.displayTitle() ?: t.text(AppTextKey.AddYourJourney), paper)
                Spacer(Modifier.height(6.dp))
                Title(t.text(AppTextKey.AddTitle), paper, italic = true, size = if (wide) 40.sp else 34.sp, lineHeight = if (wide) 44.sp else 38.sp)
                Spacer(Modifier.height(18.dp))
                if (state.trip == null || !state.trip.acceptsCaptures) {
                    Leaf(paper = paper, inset = 18.dp, radius = Bone.RadiusMedium) {
                        Body(
                            if (state.trip == null) t.text(AppTextKey.AddNoTrip)
                            else t.text(AppTextKey.AddClosedTrip),
                            paper,
                            color = paper.inkSoft,
                        )
                        Spacer(Modifier.height(14.dp))
                        OutlineAction(t.text(AppTextKey.AddOpenYourTrips), paper, { model.go(Route.Trips) })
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
                            Label(t.text(AppTextKey.AddAmount), paper, color = white.copy(alpha = 0.78f))
                            Row(
                                Modifier
                                    .clip(CircleShape)
                                    .background(white.copy(alpha = 0.14f), CircleShape)
                                    .border(Bone.Hairline, white.copy(alpha = 0.28f), CircleShape)
                                    .tap(t.text(AppTextKey.AddChooseCurrency)) { currencyOpen = !currencyOpen }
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
                                    Body("0.00", paper, color = white.copy(alpha = 0.42f), size = 36.sp, lineHeight = 42.sp, tnum = true)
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
                                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = t.text(AppTextKey.AddAmount) },
                                )
                            }
                            MicDisc(
                                paper = paper,
                                listening = listening,
                                description = t.text(AppTextKey.AddVoiceHint),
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
                    Spacer(Modifier.height(10.dp))
                    CurrencyField(t.text(AppTextKey.AddCurrency), currency, paper, onChoose = { currency = it; currencyOpen = false; error = null })
                }

                pendingVoiceAmount?.let { heard ->
                    val heardCurrency = heard.currency
                        ?: com.ariadne.model.CurrencyCode.parseOrNull(currency)
                        ?: state.trip.baseCurrency
                    val heardPlace = heard.remainder.trim().replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                    Spacer(Modifier.height(12.dp))
                    Leaf(paper = paper, tint = paper.blueWash, edge = paper.blueEdge, inset = 14.dp) {
                        Label(t.text(AppTextKey.AddHeardByVoice), paper, color = paper.blue)
                        Spacer(Modifier.height(4.dp))
                        Title(com.ariadne.model.Money.ofMinor(heard.minor).formatWithSymbol(heardCurrency), paper, size = 26.sp, tnum = true)
                        if (heardPlace.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Body(t.text(AppTextKey.AddHeardPlace, "place" to heardPlace), paper, color = paper.ink, size = 13.sp)
                        }
                        Spacer(Modifier.height(4.dp))
                        Body(t.text(AppTextKey.AddHeardCheck), paper, color = paper.inkSoft, size = 12.sp, lineHeight = 16.sp)
                        Spacer(Modifier.height(10.dp))
                        PillButton(
                            label = if (heardPlace.isNotBlank() && merchant.isBlank()) t.text(AppTextKey.AddUsePricePlace) else t.text(AppTextKey.AddUseThisPrice),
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
                            QuietAction(t.text(AppTextKey.AddKeepAsNote), paper, {
                                val fallbackText = buildString {
                                    if (heardPlace.isNotBlank()) append(heardPlace).append(" · ")
                                    append(com.ariadne.model.Money.ofMinor(heard.minor).formatWithSymbol(heardCurrency))
                                }
                                val result = com.ariadne.app.ExpenseNotes.append(note, fallbackText)
                                note = result.text
                                notesOpen = true
                                pendingVoiceAmount = null
                            }, color = paper.inkSoft)
                            QuietAction(t.text(AppTextKey.AddDismiss), paper, { pendingVoiceAmount = null }, color = paper.inkFaint)
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Leaf(paper = paper, inset = 16.dp, radius = Bone.RadiusMedium) {
                    val parsedDate = com.ariadne.model.LocalDay.parseOrNull(date)
                    val todayRef = state.calendarToday ?: state.today
                    val dateShown = when {
                        parsedDate == null -> t.text(AppTextKey.AddSelectDate)
                        todayRef != null && parsedDate == todayRef -> t.text(AppTextKey.AddTodayDate, "date" to parsedDate.localizedDate())
                        else -> parsedDate.localizedDate()
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .tap(t.text(AppTextKey.AddChooseDate)) { dateOpen = !dateOpen }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Glyph.Date, paper, size = 18.dp, color = paper.inkSoft)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Label(t.text(AppTextKey.LabelDate), paper, color = paper.inkSoft)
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
                                    val label = if (todayRef != null && d == todayRef) t.text(AppTextKey.Today) else d.localizedDate(includeYear = false)
                                    SelectableChip(label = label, selected = d.iso == date, paper = paper) {
                                        date = d.iso
                                        error = null
                                        dateOpen = false
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                        LineField(t.text(AppTextKey.AddDateField), date, "YYYY-MM-DD", paper, onChange = { date = it; error = null }, serif = false)
                    }

                    Spacer(Modifier.height(14.dp))
                    Rule(paper, color = paper.edge)
                    Spacer(Modifier.height(14.dp))

                    Label(t.text(AppTextKey.AddCategory), paper, color = paper.inkSoft)
                    Spacer(Modifier.height(8.dp))
                    ManualCategories(category, paper) { categoryName = if (category == it) null else it.name }
                    val requiredCategory = category?.takeIf { it in state.trip.receiptRequiredCategories }
                    if (requiredCategory != null) {
                        Spacer(Modifier.height(8.dp))
                        Body(
                            t.text(AppTextKey.AddReceiptRequired, "category" to t.text(categoryKey(requiredCategory))),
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
                            .tap(t.text(AppTextKey.AddToggleMerchant)) { detailsOpen = !detailsOpen; notesOpen = detailsOpen },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Label(t.text(AppTextKey.AddMerchantNote), paper, color = paper.inkSoft)
                            Spacer(Modifier.height(2.dp))
                            val summary = listOfNotNull(
                                merchant.takeIf { it.isNotBlank() },
                                note.takeIf { it.isNotBlank() }?.take(48),
                            ).joinToString(" · ").ifBlank { t.text(AppTextKey.AddMerchantHint) }
                            Body(summary, paper, color = if (merchant.isBlank() && note.isBlank()) paper.inkFaint else paper.ink, size = 13.sp)
                        }
                        Icon(Glyph.Chevron, paper, size = 15.dp, color = paper.inkFaint)
                    }
                    if (detailsOpen || notesOpen || merchant.isNotBlank() || note.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        LineField(
                            t.text(AppTextKey.AddMerchantField),
                            merchant,
                            t.text(AppTextKey.AddMerchantPlaceholder),
                            paper,
                            onChange = { merchant = it.take(60) },
                            serif = false,
                        )
                        Spacer(Modifier.height(10.dp))
                        LineField(
                            t.text(AppTextKey.LabelNote),
                            note,
                            t.text(AppTextKey.AddNotePlaceholder),
                            paper,
                            onChange = { note = it; error = null },
                            serif = false,
                            textSize = 14.sp,
                            singleLine = false,
                        )
                        if (note.length > 1800) {
                            Spacer(Modifier.height(4.dp))
                            Body(t.text(AppTextKey.AddNoteCount, "count" to note.length), paper, size = 11.sp, tnum = true)
                        }
                    }
                }

                val duplicateCurrency = com.ariadne.model.CurrencyCode.parseOrNull(currency)
                val duplicateDay = com.ariadne.model.LocalDay.parseOrNull(date)
                val duplicateAmount = duplicateCurrency?.let { com.ariadne.model.Money.parseOrNull(amount, it) }
                val possibleDuplicate = if (tripId != null && duplicateCurrency != null && duplicateDay != null && duplicateAmount != null) {
                    com.ariadne.model.CaptureIntegrity.possibleManualDuplicate(tripId, duplicateDay, duplicateAmount.minorUnits,
                        duplicateCurrency, merchant, state.dayCapturesAll.values.flatten())
                } else null
                if (possibleDuplicate != null) {
                    Spacer(Modifier.height(12.dp))
                    Body(t.text(AppTextKey.AddPossibleDuplicate),
                        paper, color = paper.inkSoft, size = 13.sp, lineHeight = 18.sp)
                    QuietAction(t.text(AppTextKey.AddViewDuplicate), paper, {
                        model.keepManualDraft(com.ariadne.app.ManualExpenseDraft(tripId, amount, currency, date, merchant, note, categoryName))
                        model.openDetail(possibleDuplicate.id)
                    })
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
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (wide) 36.dp else Bone.Margin, vertical = 12.dp),
                    ) {
                        Action(
                            text = if (state.busy) t.text(AppTextKey.AddSaving) else t.text(AppTextKey.AddSaveExpense),
                            paper = paper,
                            onClick = {
                                error = model.saveManualEntry(amount, currency, date, merchant, category, note)
                                if (error == null) { focus.clearFocus(); keyboard?.hide() }
                            },
                            accent = true,
                            enabled = !state.busy && !listening,
                            corner = Bone.RadiusFull,
                        )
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
    val t = language()
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Category.entries.forEach { category ->
            SelectableChip(
                label = t.text(categoryKey(category)),
                selected = category == selected,
                paper = paper,
            ) { onSelect(category) }
        }
    }
}

@Composable
public fun DataExportPage(state: AppUiState, model: AppModel, paper: Paper, wide: Boolean) {
    val t = language()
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
                eyebrow = t.text(AppTextKey.ExportEyebrow),
                title = t.text(AppTextKey.ExportTitle),
                paper = paper,
                wide = wide,
                lede = t.text(AppTextKey.ExportLede),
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

@Composable
private fun ExportContents(paper: Paper) {
    val t = language()
    Label(t.text(AppTextKey.ExportInsideLabel), paper, color = paper.blue, size = 9.sp, tracking = 1.5.sp)
    Spacer(Modifier.height(10.dp))
    Title(t.text(AppTextKey.ExportTogetherTitle), paper, size = 24.sp, lineHeight = 29.sp)
    Spacer(Modifier.height(9.dp))
    Body(t.text(AppTextKey.ExportContentsBody),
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
    val t = language()
    Rule(paper, color = paper.edgeStrong)
    Spacer(Modifier.height(13.dp))
    Label(t.text(AppTextKey.ExportBeforeLabel), paper, color = paper.inkSoft, size = 9.sp, tracking = 1.5.sp)
    Spacer(Modifier.height(8.dp))
    Body(t.text(AppTextKey.ExportWarning),
        paper, color = paper.inkMid, size = 13.sp, lineHeight = 20.sp)
    Spacer(Modifier.height(18.dp))
    if (unavailable) {
        Body(t.text(AppTextKey.ExportUnavailable),
            paper, color = paper.inkFaint, size = 12.sp, lineHeight = 18.sp)
    } else {
        Action(if (busy) t.text(AppTextKey.ExportWorking) else t.text(AppTextKey.ExportCreateZip), paper, onExport,
            accent = true, enabled = !busy)
        if (canImport) {
            Spacer(Modifier.height(22.dp))
            Rule(paper)
            Spacer(Modifier.height(14.dp))
            Label(t.text(AppTextKey.ExportRestoreLabel), paper, color = paper.inkSoft, size = 9.sp, tracking = 1.5.sp)
            Spacer(Modifier.height(8.dp))
            Body(
                if (hasExistingTrips) t.text(AppTextKey.ExportRestoreReplaces) else t.text(AppTextKey.ExportRestoreChoose),
                paper,
                color = paper.inkMid,
                size = 13.sp,
                lineHeight = 20.sp,
            )
            Spacer(Modifier.height(14.dp))
            if (hasExistingTrips && !restoreArmed) {
                OutlineAction(t.text(AppTextKey.ExportRestoreAction), paper, onArmRestore)
            } else if (hasExistingTrips) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Action(t.text(AppTextKey.ExportChooseReplace), paper, onImport, fill = false, enabled = !busy)
                    OutlineAction(t.text(AppTextKey.LabelCancel), paper, onCancelRestore)
                }
            } else {
                OutlineAction(t.text(AppTextKey.ExportRestoreAction), paper, onImport)
            }
        }
    }
}

@Composable
public fun LegalPage(state: AppUiState, paper: Paper, wide: Boolean, terms: Boolean) {
    val t = language()
    // The wording below the masthead is legal text and stays in English until a
    // person qualified to sign it off has reviewed a translation; the page says so,
    // in the reader's own language, rather than leaving them to guess.
    val sections = if (terms) LegalContent.terms() else LegalContent.privacy(state.storageDisclosure, state.rateDisclosure)
    Page(paper, wide) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {
            Label(t.text(AppTextKey.LegalAboutBuild), paper, color = paper.inkSoft)
            Spacer(Modifier.height(14.dp))
            Title(t.text(if (terms) AppTextKey.MoreTermsOfUse else AppTextKey.MorePrivacyPolicy), paper,
                size = if (wide) 44.sp else 34.sp, lineHeight = if (wide) 49.sp else 39.sp)
            Spacer(Modifier.height(12.dp))
            Body(t.text(AppTextKey.LegalUpdated, "revision" to LegalContent.Revision), paper,
                color = paper.inkFaint, size = 11.sp, lineHeight = 17.sp)
            Spacer(Modifier.height(14.dp))
            Body(t.text(AppTextKey.EnglishOnlyNotice), paper,
                color = paper.inkSoft, size = 12.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(14.dp))
            Column(Modifier.fillMaxWidth().background(paper.sunk).padding(18.dp)) {
                Title(t.text(AppTextKey.LegalShortVersion), paper, size = 22.sp)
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
