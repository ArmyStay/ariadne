package com.ariadne.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.AppModel
import com.ariadne.app.AppTextKey
import com.ariadne.app.AppUiState
import com.ariadne.app.language
import com.ariadne.app.Route
import com.ariadne.design.Action
import com.ariadne.design.Body
import com.ariadne.design.Bone
import com.ariadne.design.Eyebrow
import com.ariadne.design.Glyph
import com.ariadne.design.Icon
import com.ariadne.design.Label
import com.ariadne.design.LocalReadingTypeface
import com.ariadne.design.LocalTextTranslation
import com.ariadne.design.OnboardingWindow
import com.ariadne.design.OutlineAction
import com.ariadne.design.Paper
import com.ariadne.design.QuietAction
import com.ariadne.design.Rule
import com.ariadne.design.SelectableChip
import com.ariadne.design.Title
import com.ariadne.design.tap
import com.ariadne.model.CurrencyCatalog
import com.ariadne.model.LocalDay

/** Clean, editorial New Trip form with quick duration chips and inline currency selector. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
public fun NewTripPage(state: AppUiState, model: AppModel, paper: Paper, wide: Boolean) {
    val t = language()
    val d = state.draft
    var calendar by rememberSaveable { mutableStateOf<String?>(null) }
    var moreCurrenciesOpen by rememberSaveable { mutableStateOf(false) }
    var currencyQuery by rememberSaveable { mutableStateOf("") }

    val startDay = LocalDay.parseOrNull(d.startIso) ?: state.calendarToday ?: state.today
    val endDay = LocalDay.parseOrNull(d.endIso)
    val spanDays = if (startDay != null && endDay != null && endDay >= startDay) {
        startDay.daysUntil(endDay) + 1
    } else null

    Box(
        Modifier
            .fillMaxSize()
            .background(paper.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
            OnboardingWindow(Modifier.align(Alignment.TopEnd).width(if (wide) 330.dp else 220.dp).height(300.dp).alpha(if (paper.isNight) 0.28f else 0.8f))
            TravelFlight(paper, Modifier.align(Alignment.TopEnd).padding(top = 80.dp, end = 100.dp).width(150.dp).height(52.dp).alpha(0.45f))
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = if (wide) 36.dp else Bone.Margin)
                    .padding(top = 10.dp, bottom = 36.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .tap(t.text(AppTextKey.Back)) {
                                if (state.trips.isEmpty()) {
                                    model.onboardingPage(2)
                                    model.go(Route.Onboarding)
                                } else if (!model.back()) {
                                    model.go(Route.Home)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Glyph.Back, paper, size = 20.dp)
                    }
                    if (state.trips.isEmpty()) {
                        QuietAction(t.text(AppTextKey.NewTripJoinWithCode), paper, { if (!state.busy) model.openJoinTrip() }, color = paper.inkSoft)
                    }
                }

                Spacer(Modifier.height(16.dp))
                Eyebrow("Ariadne", paper)
                Spacer(Modifier.height(8.dp))
                Title(
                    t.text(if (state.trips.isEmpty()) AppTextKey.NewTripFirstTitle else AppTextKey.NewTripNextTitle),
                    paper,
                    italic = true,
                    size = if (wide) 44.sp else 38.sp,
                    lineHeight = if (wide) 48.sp else 42.sp,
                )
                Spacer(Modifier.height(6.dp))
                Body(
                    t.text(AppTextKey.NewTripTagline),
                    paper,
                    serif = true,
                    color = paper.inkSoft,
                    size = 20.sp,
                    lineHeight = 26.sp,
                )

                Spacer(Modifier.height(20.dp))
                TravelPanel(paper = paper) {
                    TripInput(
                        label = t.text(AppTextKey.NewTripNameLabel),
                        placeholder = t.text(AppTextKey.NewTripNamePlaceholder),
                        value = d.name,
                        glyph = Glyph.Trip,
                        paper = paper,
                        enabled = !state.busy,
                    ) { model.editDraft(name = it.replaceFirstChar { c -> c.titlecase() }) }
                    Rule(paper, color = paper.edge)
                    TripInput(
                        label = t.text(AppTextKey.NewTripDestinationLabel),
                        placeholder = t.text(AppTextKey.NewTripDestinationPlaceholder),
                        value = d.place,
                        glyph = Glyph.Place,
                        paper = paper,
                        enabled = !state.busy,
                    ) { model.editDraft(place = it.replaceFirstChar { c -> c.titlecase() }) }
                }

                Spacer(Modifier.height(14.dp))
                TravelPanel(paper = paper) {
                    var showDurations by rememberSaveable { mutableStateOf(false) }
                    TripDate(t.text(AppTextKey.NewTripStartLabel), d.startIso, paper, !state.busy) { calendar = "start" }
                    Rule(paper, color = paper.edge)
                    TripDate(t.text(AppTextKey.NewTripEndLabel), d.endIso, paper, !state.busy) { calendar = "end" }
                    QuietAction(t.text(if (showDurations) AppTextKey.NewTripHideDurations else AppTextKey.NewTripQuickDurations), paper, { showDurations = !showDurations }, color = paper.inkSoft)
                    if (showDurations) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Label(t.text(AppTextKey.NewTripDatesLabel), paper, color = paper.inkSoft)
                            if (spanDays != null) {
                                Body(t.text(if (spanDays == 1) AppTextKey.NewTripDayOne else AppTextKey.DayCount, "count" to spanDays), paper, color = paper.inkSoft, size = 12.sp, tnum = true)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(AppTextKey.NewTripSpanWeekend to 3, AppTextKey.NewTripSpanOneWeek to 7, AppTextKey.NewTripSpanTwoWeeks to 14).forEach { (titleKey, length) ->
                                val title = t.text(titleKey)
                                SelectableChip(
                                    label = title,
                                    selected = spanDays == length,
                                    paper = paper,
                                    enabled = !state.busy && startDay != null,
                                ) {
                                    val anchor = startDay ?: return@SelectableChip
                                    model.editDraft(
                                        startIso = anchor.iso,
                                        endIso = anchor.plusDays(length - 1).iso,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                }

                Spacer(Modifier.height(14.dp))
                TravelPanel(paper = paper) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 78.dp)
                            .tap(t.text(AppTextKey.AddChooseCurrency), enabled = !state.busy) { moreCurrenciesOpen = !moreCurrenciesOpen },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TravelIcon(Glyph.Budget, paper)
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Body(t.text(AppTextKey.NewTripTripCurrency), paper, serif = true, size = 16.sp)
                            Body(t.text(AppTextKey.NewTripHomeCurrency, "code" to state.homeCurrency), paper, color = paper.inkSoft, size = 11.sp)
                        }
                        Body(d.currency, paper, serif = true, size = 22.sp, color = paper.blue)
                        Spacer(Modifier.width(10.dp))
                        Icon(Glyph.Edit, paper, size = 16.dp, color = paper.blue)
                    }
                    if (moreCurrenciesOpen) {
                        Spacer(Modifier.height(12.dp))
                        val searchShape = RoundedCornerShape(Bone.RadiusSmall)
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(searchShape)
                                .background(paper.sunk, searchShape)
                                .border(Bone.Hairline, paper.edge, searchShape)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            val searchDescription = t.text(AppTextKey.SettingsCurrencySearchA11y)
                            if (currencyQuery.isEmpty()) {
                                Body(t.text(AppTextKey.NewTripSearchPlaceholder), paper, size = 14.sp, color = paper.inkFaint)
                            }
                            BasicTextField(
                                value = currencyQuery,
                                onValueChange = { currencyQuery = it.take(40) },
                                singleLine = true,
                                textStyle = TextStyle(fontFamily = Bone.Sans, color = paper.ink, fontSize = 15.sp),
                                cursorBrush = SolidColor(paper.blue),
                                modifier = Modifier.fillMaxWidth().semantics { contentDescription = searchDescription },
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Column(Modifier.heightIn(max = 200.dp).verticalScroll(rememberScrollState())) {
                            val matches = CurrencyCatalog.all.filter {
                                it.code.contains(currencyQuery, true) || it.name.contains(currencyQuery, true)
                            }
                            if (matches.isEmpty()) {
                                Body(t.text(AppTextKey.NewTripNoMatch), paper, size = 13.sp, color = paper.inkSoft)
                            }
                            matches.forEach { option ->
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 44.dp)
                                        .tap(t.text(AppTextKey.NewTripChooseCode, "code" to option.code)) {
                                            model.editDraft(currency = option.code)
                                            moreCurrenciesOpen = false
                                            currencyQuery = ""
                                        }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Body("${option.code} · ${option.name}", paper, size = 14.sp, modifier = Modifier.weight(1f))
                                    if (option.code == d.currency) {
                                        Body("✓", paper, color = paper.blue, size = 14.sp)
                                    }
                                }
                                Rule(paper, color = paper.edge.copy(alpha = 0.6f))
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Rule(paper, color = paper.edge)
                    TripInput(
                        label = t.text(AppTextKey.NewTripBudgetLabel),
                        placeholder = t.text(AppTextKey.NewTripBudgetPlaceholder),
                        value = d.budget,
                        glyph = Glyph.Budget,
                        paper = paper,
                        enabled = !state.busy,
                        keyboard = KeyboardType.Decimal,
                    ) { model.editDraft(budget = it) }

                }

                if (d.error != null) {
                    Spacer(Modifier.height(12.dp))
                    Body(d.error, paper, color = paper.blue, size = 13.sp)
                }

                Spacer(Modifier.height(22.dp))
                Action(
                    text = t.text(if (state.busy) AppTextKey.NewTripCreating else AppTextKey.NewTripCreate),
                    paper = paper,
                    onClick = { model.commitDraft() },
                    accent = true,
                    enabled = !state.busy,
                    corner = Bone.RadiusFull,
                )

                if (state.trips.isEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    OutlineAction(
                        text = t.text(AppTextKey.NewTripExploreSample),
                        paper = paper,
                        onClick = model::startTripDemo,
                        enabled = !state.busy,
                        corner = Bone.RadiusFull,
                    )
                }
            }
        }
    }

    calendar?.let { field ->
        val initial = LocalDay.parseOrNull(if (field == "start") d.startIso else d.endIso)
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = initial?.let { LocalDay.toEpochDay(it) * 86_400_000L },
        )
        DatePickerDialog(
            onDismissRequest = { calendar = null },
            confirmButton = {
                SetupLink(t.text(AppTextKey.NewTripUseDate), paper, enabled = picker.selectedDateMillis != null) {
                    picker.selectedDateMillis?.let { value ->
                        val day = LocalDay.fromEpochDay(value / 86_400_000L).iso
                        if (field == "start") model.editDraft(startIso = day) else model.editDraft(endIso = day)
                    }
                    calendar = null
                }
            },
            dismissButton = { SetupLink(t.text(AppTextKey.LabelCancel), paper) { calendar = null } },
        ) {
            DatePicker(picker, modifier = Modifier.verticalScroll(rememberScrollState()))
        }
    }
}

@Composable
private fun TripInput(
    label: String,
    placeholder: String,
    value: String,
    glyph: Glyph,
    paper: Paper,
    enabled: Boolean,
    keyboard: KeyboardType = KeyboardType.Text,
    onChange: (String) -> Unit,
) {
    val focus = remember { FocusRequester() }
    val translatedLabel = LocalTextTranslation.current(label)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .tap(label, enabled = enabled) { focus.requestFocus() }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TravelIcon(glyph, paper, coins = glyph == Glyph.Budget)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Body(label, paper, serif = true, color = paper.inkSoft, size = 15.sp)
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxWidth()) {
                if (value.isEmpty()) {
                    Body(placeholder, paper, serif = true, color = paper.inkFaint, size = 20.sp)
                }
                BasicTextField(
                    value = value,
                    onValueChange = onChange,
                    enabled = enabled,
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = LocalReadingTypeface.current ?: Bone.Serif,
                        fontSize = 20.sp,
                        color = paper.ink,
                        fontFeatureSettings = if (keyboard == KeyboardType.Decimal) "tnum" else null,
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = keyboard, capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                    cursorBrush = SolidColor(paper.blue),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = translatedLabel },
                )
            }
        }
    }
}

@Composable
private fun TripDate(label: String, value: String, paper: Paper, enabled: Boolean, onClick: () -> Unit) {
    val t = language()
    val shown = LocalDay.parseOrNull(value)?.localizedDate() ?: value.ifBlank { t.text(AppTextKey.NewTripSelectDate) }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .tap(label, enabled = enabled, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TravelIcon(Glyph.Date, paper)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Body(label, paper, serif = true, color = paper.inkSoft, size = 15.sp)
            Spacer(Modifier.height(3.dp))
            Body(shown, paper, serif = true, size = 20.sp, lineHeight = 25.sp, color = paper.ink)
        }
        Icon(Glyph.Chevron, paper, size = 15.dp, color = paper.inkFaint)
    }
}
