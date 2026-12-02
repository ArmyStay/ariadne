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
import com.ariadne.app.AppTextKey
import com.ariadne.app.language
import com.ariadne.app.AppUiState
import com.ariadne.app.DataArchiveExporter
import com.ariadne.app.Route
import com.ariadne.app.displayPlace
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
import com.ariadne.design.RowTitle
import com.ariadne.design.Rule
import com.ariadne.design.ThreadMark
import com.ariadne.design.SectionMark
import com.ariadne.design.SelectableChip
import com.ariadne.design.Title
import com.ariadne.design.tap
import com.ariadne.model.symbol
import com.ariadne.model.Category
import com.ariadne.design.Eyebrow
import com.ariadne.design.PageTitle
import com.ariadne.app.AppVersion

public val LocalDataArchiveExporter = staticCompositionLocalOf<DataArchiveExporter?> { null }

/** These cards only restyle the existing More destinations; no new navigation state. */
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
    val t = language()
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
                Eyebrow(t.text(AppTextKey.MoreTitle), paper, number = "04", color = paper.blue, modifier = Modifier.weight(1f))
                Box(
                    Modifier.size(44.dp).shadow(3.dp, CircleShape).clip(CircleShape)
                        .background(paper.raised).border(Bone.Hairline, paper.edge, CircleShape)
                        .tap(t.text(AppTextKey.MoreOpenSettings)) { model.go(Route.Preferences) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Glyph.Gear, paper, size = 22.dp, color = paper.blue)
                }
            }
            Spacer(Modifier.height(12.dp))
            PageTitle(t.text(AppTextKey.MoreTitle), paper, size = if (wide) 56.sp else 48.sp)
            Spacer(Modifier.height(8.dp))
            Body(
                t.text(AppTextKey.MoreLede),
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
                MoreRow(
                    Glyph.Trip, t.text(AppTextKey.MoreTripsRow),
                    t.text(AppTextKey.MoreTripsOnDevice, "count" to state.trips.size), paper,
                ) { model.go(Route.Trips) }
                MoreRow(
                    Glyph.Record, t.text(AppTextKey.MoreCategoriesRow),
                    t.text(AppTextKey.MoreCategoriesCaption), paper,
                ) {
                    if (trip == null) model.go(Route.NewTrip) else model.go(Route.Trip)
                }
                MoreRow(
                    Glyph.Place, t.text(AppTextKey.MoreLanguageRow),
                    t.text(AppTextKey.MoreLanguageCaption), paper,
                ) {
                    model.go(Route.Preferences)
                }
                MoreRow(
                    Glyph.Night,
                    t.text(AppTextKey.MoreReminderRow),
                    if (state.reminder.enabled) t.text(AppTextKey.MoreReminderOn, "clock" to state.reminder.clock)
                    else t.text(AppTextKey.MoreReminderOff),
                    paper,
                ) { model.openReminderSheet() }
            }

            Spacer(Modifier.height(24.dp))

            MoreGroup(paper) {
                // Export lives on Stats now, beside the figures it exports, because that
                // is the page where somebody is looking at a number and wants it out of
                // the app. The row stays here as the shortcut it always was; the page it
                // opens is unchanged.
                MoreRow(
                    Glyph.Share, t.text(AppTextKey.MoreExportRow),
                    t.text(AppTextKey.MoreExportCaption), paper,
                ) {
                    model.go(Route.DataExport)
                }
                MoreRow(
                    Glyph.Record, t.text(AppTextKey.MoreHowRow),
                    t.text(AppTextKey.MoreHowCaption), paper,
                ) {
                    model.go(Route.HowItWorks)
                }
            }

            Spacer(Modifier.height(24.dp))

            // The feedback form sits above the two legal pages rather than below a
            // heading of its own: a person who has just read the privacy note is the
            // person most likely to have something to say about it.
            FeedbackCard(state, model, paper)

            Spacer(Modifier.height(12.dp))

            MoreGroup(paper) {
                MoreRow(
                    Glyph.Shield, t.text(AppTextKey.MorePrivacyRow),
                    t.text(AppTextKey.MorePrivacyCaption), paper,
                ) {
                    model.go(Route.PrivacyPolicy)
                }
                MoreRow(
                    Glyph.Ledger, t.text(AppTextKey.MoreTermsRow),
                    t.text(AppTextKey.MoreTermsCaption), paper,
                ) {
                    model.go(Route.Terms)
                }
            }

            Spacer(Modifier.height(24.dp))

            // The version is a fact about the copy in your hand, not a destination, so it
            // is the one row that does not open anything.
            Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(2.dp))
                Body(
                    t.text(AppTextKey.MoreVersion, "version" to AppVersion.name),
                    paper, color = paper.inkFaint, size = 12.sp, lineHeight = 17.sp,
                )
                Spacer(Modifier.weight(1f))
                Body(t.text(AppTextKey.MoreMadeFor), paper, color = paper.inkGhost, size = 12.sp, lineHeight = 17.sp)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/**
 * "This screen is still in English", said in the reader's language.
 *
 * The setup pages and the core flow are translated; legal wording, the evening reminder
 * sheet and the assistant's spoken replies are not, and a person who chose Tamil has a
 * right to be told that before reading a privacy note in English rather than after
 * assuming the app forgot their setting.
 */
@Composable
public fun EnglishOnlyNotice(paper: Paper) {
    val t = language()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Bone.RadiusSmall))
            .background(paper.sunk).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Glyph.Record, paper, size = 14.dp, color = paper.inkFaint)
        Spacer(Modifier.width(10.dp))
        Body(t.text(AppTextKey.EnglishOnlyNotice), paper, color = paper.inkSoft, size = 11.sp, lineHeight = 16.sp)
    }
}

/**
 * The feedback form: a card that admits it cannot send anything.
 *
 * The app has no server, so the honest shape of "tell us" is a note the person writes
 * here and copies into whatever channel they already use. That constraint is the
 * design: the form states it once, at the top, rather than promising a ticket and
 * producing a clipboard. What was here before was a heading, a topic field and a
 * button with no feedback on the button's own result, laid on the page with nothing
 * tying it together.
 *
 * The topics are the three things people actually write in, and the note opens with
 * three prompts in the shape of a report — what I was doing, what happened, what I
 * expected — because "describe the bug" is a question most people answer badly.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeedbackCard(state: AppUiState, model: AppModel, paper: Paper) {
    val t = language()
    // The topics are labels; the topic that gets copied into the note is the label the
    // person actually saw and read, so the pasted text and the chip agree.
    val topics = listOf(
        t.text(AppTextKey.FeedbackProblem),
        t.text(AppTextKey.FeedbackSuggestion),
        t.text(AppTextKey.FeedbackQuestion),
    )
    var topic by rememberSaveable { mutableStateOf(topics.first()) }
    var note by rememberSaveable { mutableStateOf("") }
    val shape = RoundedCornerShape(Bone.RadiusMedium)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(paper.raised)
            .border(Bone.Hairline, paper.edge, shape).padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Glyph.Heart, paper, size = 17.dp, color = paper.blue)
            Spacer(Modifier.width(10.dp))
            RowTitle(t.text(AppTextKey.MoreFeedbackTitle), paper, size = 17.sp)
            Spacer(Modifier.weight(1f))
            Label(t.text(AppTextKey.MoreFeedbackNoAccount), paper, color = paper.inkFaint, size = 9.sp, tracking = 1.2.sp)
        }
        Spacer(Modifier.height(6.dp))
        Body(
            t.text(AppTextKey.MoreFeedbackBody),
            paper,
            color = paper.inkSoft,
            size = 12.sp,
            lineHeight = 17.sp,
        )
        Spacer(Modifier.height(14.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            topics.forEach { option ->
                SelectableChip(
                    label = option,
                    selected = option == topic,
                    paper = paper,
                ) { topic = option }
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(Bone.RadiusSmall))
                .background(paper.bg).border(Bone.Hairline, paper.edge)
                .padding(horizontal = 12.dp, vertical = 4.dp),
        ) {
            LineField(
                label = t.text(AppTextKey.MoreTheNote),
                value = note,
                placeholder = t.text(AppTextKey.MorePlaceholder),
                paper = paper,
                onChange = { note = it.take(2000) },
                textSize = 15.sp,
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            QuietAction(
                t.text(AppTextKey.MoreClear), paper,
                { note = ""; model.clearFeedbackCopy() }, color = paper.inkFaint,
            )
            Spacer(Modifier.weight(1f))
            Label("${note.length}/2000", paper, color = paper.inkFaint, size = 9.sp, tracking = 0.6.sp)
            Spacer(Modifier.width(12.dp))
            PillButton(
                label = t.text(if (state.feedbackCopied) AppTextKey.MoreCopied else AppTextKey.MoreCopy),
                paper = paper,
                solid = true,
            ) { model.copyFeedbackNote(note, topic) }
        }
        // The result is on the card, under the control that caused it. A button that
        // either says "copied" in a place you are not looking or says nothing at all is
        // how the old form left people pressing it twice.
        val error = state.feedbackCopyError
        when {
            error != null -> {
                Spacer(Modifier.height(10.dp))
                Body(error, paper, color = paper.blue, size = 12.sp, lineHeight = 17.sp)
            }
            state.feedbackCopied -> {
                Spacer(Modifier.height(10.dp))
                Body(
                    t.text(AppTextKey.MoreCopiedThanks, "topic" to topic),
                    paper,
                    color = paper.inkSoft,
                    size = 12.sp,
                    lineHeight = 17.sp,
                )
            }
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
            it.displayPlace(),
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

@OptIn(ExperimentalLayoutApi::class)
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
    // The hero card is the book's own navy, not a hand-written shade of it: one blue
    // means one blue, and the ink on it is the palette's own onBlue.
    val ink = if (paper.isNight) paper.bluePressed else paper.navy
    val white = paper.onBlue
    // The card is Medium (20dp); the fields inside it nest one size down from it
    // rather than inventing a 22dp radius of their own.
    val fieldShape = androidx.compose.foundation.shape.RoundedCornerShape(Bone.RadiusSmall)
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
                Spacer(Modifier.height(8.dp))
                com.ariadne.design.PageTitle(t.text(AppTextKey.AddTitle), paper, size = if (wide) 48.sp else 38.sp)
                Spacer(Modifier.height(18.dp))
                if (state.trip == null || !state.trip.acceptsCaptures) {
                    Leaf(paper = paper, inset = 18.dp, radius = Bone.RadiusMedium) {
                        Body(
                            t.text(
                                if (state.trip == null) AppTextKey.AddNoTrip else AppTextKey.AddClosedTrip,
                            ),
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
                                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = t.text(AppTextKey.AddAmount) },
                                )
                            }
                            // A ghost control on the card's own ground rather than a
                            // second filled disc: the microphone is a shortcut, and on
                            // navy a 40dp outlined circle reads as an ornament where a
                            // white disc competed with the figure it sits beside.
                            MicDisc(
                                paper = paper,
                                listening = listening,
                                description = t.text(AppTextKey.AddVoiceHint),
                                extent = 40.dp,
                                ghost = true,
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
                    Label(t.text(AppTextKey.AddCurrency), paper, color = paper.inkSoft)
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
                    CurrencyField(t.text(AppTextKey.AddAnotherCurrency), currency, paper, onChoose = { currency = it; currencyOpen = false; error = null })
                }

                // ── the rate this expense needs ───────────────────────────────
                //
                // The form used to accept a foreign amount silently and save a row that
                // never reached the trip total, because conversion needs a rate and
                // nothing had provided one. Rather than let that happen quietly, the
                // form says which of the three states the pair is in, above the button
                // that is about to act on it.
                run {
                    val typedCode = com.ariadne.model.CurrencyCode.parseOrNull(currency)
                    val hasFigure = amount.any { it.isDigit() }
                    val base = state.trip.baseCurrency
                    if (typedCode != null && typedCode != base && hasFigure) {
                        val saved = model.rateLabel(typedCode.code)
                        val dateLabel = model.rateDateLabel(typedCode.code)
                        Spacer(Modifier.height(12.dp))
                        Leaf(
                            paper = paper,
                            tint = if (saved == null) paper.blueWash else paper.raised,
                            edge = if (saved == null) paper.blueEdge else paper.edge,
                            inset = 14.dp,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Glyph.Budget, paper, size = 15.dp, color = if (saved == null) paper.blue else paper.inkSoft)
                                Spacer(Modifier.width(10.dp))
                                Label(
                                    if (saved == null) "No rate for this pair yet" else "In ${base.code}",
                                    paper,
                                    color = if (saved == null) paper.blue else paper.inkSoft,
                                )
                            }
                            Spacer(Modifier.height(5.dp))
                            Body(
                                when {
                                    saved != null -> "$saved${dateLabel?.let { " · $it" } ?: ""}"
                                    state.canFetchRates -> "Saving will fetch ${typedCode.code} to ${base.code} and use it. " +
                                        "If that fails the expense is still kept, and the trip total will say it is not counted."
                                    else -> "This build cannot fetch rates. Set the rate in Settings, or this expense will be kept but left out of the trip total."
                                },
                                paper,
                                color = paper.ink,
                                size = 12.sp,
                                lineHeight = 17.sp,
                            )
                            if (saved == null && state.canFetchRates) {
                                Spacer(Modifier.height(8.dp))
                                QuietAction("Fetch rates now", paper, { model.refreshRates() }, color = paper.blue)
                            }
                        }
                    }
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
                        LineField("Date · YYYY-MM-DD", date, "YYYY-MM-DD", paper, onChange = { date = it; error = null })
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
                        )
                        Spacer(Modifier.height(10.dp))
                        LineField(
                            "Note",
                            note,
                            "Add a note…",
                            paper,
                            onChange = { note = it; error = null },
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
            // Long prose about the app's own behaviour, not yet translated: labelled like
            // the legal pages rather than left to look like an oversight.
            EnglishOnlyNotice(paper)
            Spacer(Modifier.height(16.dp))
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
        ThreadMark(paper.blue, 18.dp)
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
            // The scope note, in the reader's language, above the English it is warning
            // about. Legal wording is deliberately out of this round: it needs a person
            // qualified to sign it off, and a machine translation of a privacy notice is
            // worse than an honest English one. So the page says which it is.
            EnglishOnlyNotice(paper)
            Spacer(Modifier.height(18.dp))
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
