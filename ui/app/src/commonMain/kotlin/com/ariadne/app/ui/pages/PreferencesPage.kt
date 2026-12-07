package com.ariadne.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.AppModel
import com.ariadne.app.AppTextKey
import com.ariadne.app.AppUiState
import com.ariadne.app.Route
import com.ariadne.app.displayTitle
import com.ariadne.app.language
import com.ariadne.design.Body
import com.ariadne.design.Bone
import com.ariadne.design.Label
import com.ariadne.design.Leaf
import com.ariadne.design.LocalContainerInnerRadius
import com.ariadne.design.NavRow
import com.ariadne.design.Rule
import com.ariadne.design.OutlineAction
import com.ariadne.design.Masthead
import com.ariadne.design.Glyph
import com.ariadne.design.MarkHead
import com.ariadne.design.Icon
import com.ariadne.design.Paper
import com.ariadne.design.PillButton
import com.ariadne.design.QuietAction
import com.ariadne.design.SegmentedControl
import com.ariadne.design.Tick
import com.ariadne.design.Title
import com.ariadne.model.Settings
import com.ariadne.design.tap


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
internal fun SettingsRow(
    glyph: Glyph,
    title: String,
    value: String,
    paper: Paper,
    onClick: (() -> Unit)? = null,
) {
    val t = language()
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(if (onClick != null) Modifier.tap(t.text(AppTextKey.SettingsEditAccessible, "label" to title)) { onClick() } else Modifier)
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
    val t = language()
    var editingName by rememberSaveable { mutableStateOf(false) }
    var manageRates by remember { mutableStateOf(false) }

    TabPage(
        paper,
        wide,
        railDocked = state.railDocked,
        onToggleRail = { model.toggleRail() },
        rail = {
            Label(t.text(AppTextKey.SettingsOnDevice), paper, color = paper.inkFaint, size = 9.sp, tracking = 1.2.sp)
            Spacer(Modifier.height(10.dp))
            Label(t.text(AppTextKey.SettingsNoAccount), paper, color = paper.inkFaint, size = 9.sp, tracking = 1.2.sp)
        },
    ) {
        Masthead(
            number = "04",
            eyebrow = "Ariadne",
            title = t.text(AppTextKey.SettingsTitle),
            paper = paper,
            wide = wide,
            lede = t.text(AppTextKey.SettingsLede),
        )

        Spacer(Modifier.height(8.dp))
        PreferencesGroup(t.text(AppTextKey.SettingsAppearance), t.text(AppTextKey.SettingsTheme), paper) {
            PrefPaper(paper, state.theme) { model.setTheme(it) }
        }

        PreferencesGroup(t.text(AppTextKey.SettingsProfile), t.text(AppTextKey.SettingsIdentityMoney), paper) {
            SettingsRow(
                glyph = Glyph.Edit,
                title = t.text(AppTextKey.SettingsDisplayName),
                value = state.displayName.ifBlank { t.text(AppTextKey.SettingsSetName) },
                paper = paper,
                onClick = { editingName = !editingName },
            )
            if (editingName) {
                Spacer(Modifier.height(6.dp))
                LineField(
                    label = t.text(AppTextKey.SettingsDisplayName),
                    value = state.displayName,
                    placeholder = t.text(AppTextKey.SettingsYourName),
                    paper = paper,
                    onChange = model::editProfileName,
                    serif = false,
                )
                Spacer(Modifier.height(8.dp))
            }
            Rule(paper, color = paper.edge)
            CurrencyField(
                label = t.text(AppTextKey.SettingsHomeCurrency),
                code = state.homeCurrency,
                note = t.text(AppTextKey.SettingsSharedHome),
                glyph = Glyph.Trip,
                paper = paper,
                onChoose = { model.editTripHomeCurrency(it) },
            )
            CurrencyField(
                label = t.text(AppTextKey.SettingsTripBase),
                code = state.trip?.baseCurrency?.code ?: state.homeCurrency,
                note = t.text(AppTextKey.SettingsTripTotals),
                glyph = Glyph.Budget,
                paper = paper,
                onChoose = { model.editTripCurrency(it) },
            )
            SettingsRow(
                glyph = Glyph.Date,
                title = t.text(AppTextKey.SettingsEveningReminder),
                value = if (state.reminder.enabled) state.reminder.clock else t.text(AppTextKey.SettingsOff),
                paper = paper,
                onClick = { model.openReminderSheet() },
            )
        }

        PreferencesGroup(t.text(AppTextKey.SettingsLanguage), t.text(AppTextKey.SettingsInterface), paper) {
            SetupPreferencesSection(state, model, paper)
        }

        PreferencesGroup(t.text(AppTextKey.SettingsExchangeRates), t.text(AppTextKey.SettingsManualRates), paper) {
            val inUse = model.currenciesInUse()
            val base = state.trip?.baseCurrency?.code ?: "INR"
            val commonRates = (listOf("USD", "EUR", "GBP", "JPY", "THB", "AUD", "CAD", "SGD", "AED", "CHF", "INR"))
                .filter { it != base }
                .take(10)
            val foreign = (inUse + state.homeCurrency + commonRates)
                .filter { it != state.trip?.baseCurrency?.code }
                .distinct()
            val savedCount = foreign.count { model.rateLabel(it) != null }
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Title(t.text(AppTextKey.SettingsSavedRates), paper, size = 17.sp)
                    Spacer(Modifier.height(2.dp))
                    Body(
                        if (savedCount == 0) t.text(AppTextKey.SettingsNoForeignRates)
                        else t.count(savedCount, AppTextKey.SettingsPinnedRateOne, AppTextKey.SettingsPinnedRateMany),
                        paper,
                        color = paper.inkSoft,
                        size = 12.sp,
                        tnum = true,
                    )
                    Spacer(Modifier.height(4.dp))
                    Body(
                        t.text(AppTextKey.SettingsRatesFixedEstimates),
                        paper,
                        color = paper.inkSoft,
                        size = 12.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(if (manageRates) t.text(AppTextKey.SettingsHide) else t.text(AppTextKey.SettingsEdit), paper) { manageRates = !manageRates }
                }
            }

            if (manageRates) {
                Rule(paper, color = paper.edge)
                var openCode by remember { mutableStateOf<String?>(null) }
                if (foreign.isEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Body(t.text(AppTextKey.SettingsAlreadyBase), paper, color = paper.inkSoft, size = 12.sp)
                } else {
                    foreign.forEachIndexed { index, code ->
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
                            )
                        }
                        if (index < foreign.lastIndex) Rule(paper, color = paper.edge)
                    }
                }
            }

        }

        PreferencesGroup(t.text(AppTextKey.SettingsLocalData), t.text(AppTextKey.SettingsPrivateDevice), paper) {
            val totalReceipts = state.dayCapturesAll.values.sumOf { it.size }
            SettingsRow(
                glyph = Glyph.Ledger,
                title = t.text(AppTextKey.SettingsStoredOnDevice),
                value = t.text(
                    if (state.trips.size == 1) AppTextKey.SettingsTripSingular else AppTextKey.SettingsTripsPlural,
                    "count" to state.trips.size,
                    "entries" to totalReceipts,
                ),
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
                text = t.text(AppTextKey.SettingsExportArchive),
                paper = paper,
                onClick = { model.go(Route.DataExport) },
                corner = Bone.RadiusFull,
            )

            if (lastFailure != null) {
                Spacer(Modifier.height(16.dp))
                Rule(paper, color = paper.edge)
                Spacer(Modifier.height(10.dp))
                Label(t.text(AppTextKey.SettingsLastDiagnostic), paper, color = paper.inkSoft)
                Spacer(Modifier.height(4.dp))
                Body(lastFailure, paper, color = paper.inkFaint, size = 12.sp, lineHeight = 17.sp)
            }
        }

        PreferencesGroup(t.text(AppTextKey.SettingsCurrentTrip), state.trip?.displayTitle() ?: t.text(AppTextKey.SettingsNoTrip), paper) {
            SettingsRow(
                glyph = Glyph.Trip,
                title = state.trip?.displayTitle() ?: t.text(AppTextKey.SettingsNoTripOpen),
                value = state.trip?.place ?: t.text(AppTextKey.SettingsTripOverview),
                paper = paper,
                onClick = { model.go(Route.Trip) },
            )
            Rule(paper, color = paper.edge)
            if (state.trip?.isClosed == true) {
                SettingsRow(
                    glyph = Glyph.Done,
                    title = t.text(AppTextKey.SettingsSettledCard),
                    value = t.text(AppTextKey.SettingsView),
                    paper = paper,
                    onClick = { model.go(Route.TripCard(state.trip.id)) },
                )
            } else if (state.trip != null) {
                SettingsRow(
                    glyph = Glyph.Done,
                    title = if (state.trip.phase == com.ariadne.model.TripPhase.CLOSING) t.text(AppTextKey.SettingsContinueClosing) else t.text(AppTextKey.SettingsCloseTrip),
                    value = t.text(AppTextKey.SettingsSettle),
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
                            .tap(t.text(AppTextKey.SettingsDeleteThisTrip)) { model.armTripDeletion() }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Title(t.text(AppTextKey.SettingsDeleteTrip), paper, size = 17.sp, color = paper.destructive)
                            Spacer(Modifier.height(2.dp))
                            Body(
                                t.text(AppTextKey.SettingsDeleteDescription),
                                paper,
                                color = paper.inkFaint,
                                size = 12.sp,
                                lineHeight = 17.sp,
                            )
                        }
                        Icon(Glyph.Remove, paper, size = 16.dp, color = paper.destructive)
                    }
                } else {
                    Label(t.text(AppTextKey.SettingsConfirmDelete), paper, color = paper.destructive)
                    Spacer(Modifier.height(6.dp))
                    Body(
                        t.text(AppTextKey.SettingsExportBeforeDelete),
                        paper,
                        color = paper.inkSoft,
                        size = 12.sp,
                        lineHeight = 17.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.weight(1f)) {
                            DestructiveAction(t.text(AppTextKey.SettingsDeletePermanently), paper, enabled = !state.busy) { model.deleteTripNow() }
                        }
                        Box(Modifier.weight(1f)) {
                            OutlineAction(t.text(AppTextKey.SettingsKeepTrip), paper, { model.armTripDeletion() }, corner = Bone.RadiusFull)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(48.dp))
    }
}

@Composable
private fun DestructiveAction(text: String, paper: Paper, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(Bone.RadiusFull)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clip(shape)
            .background(paper.destructiveWash, shape)
            .border(Bone.Hairline, paper.destructive, shape)
            .tap(text, enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Label(text, paper, color = paper.destructive, tracking = 1.sp)
    }
}

@Composable
private fun PrefPaper(
    paper: Paper,
    theme: Settings.Theme,
    onChoose: (Settings.Theme) -> Unit,
) {
    val t = language()
    val options = listOf(
        Settings.Theme.LIGHT to t.text(AppTextKey.SettingsPaper),
        Settings.Theme.DARK to t.text(AppTextKey.SettingsNight),
        Settings.Theme.SYSTEM to t.text(AppTextKey.SettingsSystem),
    )
    val note = when (theme) {
        Settings.Theme.LIGHT -> t.text(AppTextKey.SettingsPaperNote)
        Settings.Theme.DARK -> t.text(AppTextKey.SettingsNightNote)
        Settings.Theme.SYSTEM -> t.text(AppTextKey.SettingsSystemNote)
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
) {
    var text by remember { mutableStateOf("") }
    var refused by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val t = language()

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
                QuietAction(t.text(AppTextKey.SettingsClear), paper, onClear, color = paper.inkFaint)
            }
        }
        Spacer(Modifier.height(8.dp))
        if (!open) {
            // A closed row still says what is true; only the field is put away.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Label(
                        label ?: if (used) t.text(AppTextKey.SettingsNoRateUsed) else t.text(AppTextKey.SettingsNoRate),
                        paper,
                        color = paper.inkSoft,
                        size = 9.5.sp,
                        tracking = 1.2.sp,
                    )
                    if (label != null && effectiveDate != null) {
                        Spacer(Modifier.height(3.dp))
                        Label(
                            t.text(AppTextKey.SettingsRateDated, "date" to effectiveDate),
                            paper,
                            color = paper.inkFaint,
                            size = 9.sp,
                            tracking = 0.8.sp,
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                QuietAction(if (label == null) t.text(AppTextKey.SettingsSetRate) else t.text(AppTextKey.SettingsChange), paper, onOpen, color = paper.blue)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label(t.text(AppTextKey.SettingsRateSentence, "code" to code), paper, color = paper.inkSoft, size = 10.sp, tracking = 1.2.sp)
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
                        Label(t.text(AppTextKey.SettingsRate), paper, color = paper.inkFaint, size = 10.sp, tracking = 1.2.sp)
                    }
                }
                Spacer(Modifier.width(10.dp))
                Label(base, paper, color = paper.inkSoft, size = 10.sp, tracking = 1.2.sp)
                Spacer(Modifier.weight(1f))
                if (text.isNotEmpty()) {
                    QuietAction(t.text(AppTextKey.SettingsSet), paper, {
                        val accepted = onSet(text)
                        refused = !accepted
                        if (accepted) text = ""
                    }, color = paper.blue)
                }
                QuietAction(t.text(AppTextKey.LabelCancel), paper, onDone, color = paper.inkFaint)
            }
            Spacer(Modifier.height(6.dp))
            Label(
                if (refused) t.text(AppTextKey.SettingsNotNumber) else label ?: t.text(AppTextKey.SettingsNoRate),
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
@Suppress("unused")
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
@Suppress("unused")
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
