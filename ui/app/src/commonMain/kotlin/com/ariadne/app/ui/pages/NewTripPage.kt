package com.ariadne.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.AppModel
import com.ariadne.app.AppUiState
import com.ariadne.app.Route
import com.ariadne.app.humanDate
import com.ariadne.design.*
import com.ariadne.model.CurrencyCatalog
import com.ariadne.model.LocalDay

/** Clean, editorial New Trip form with quick duration chips and inline currency selector. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
public fun NewTripPage(state: AppUiState, model: AppModel, paper: Paper, wide: Boolean) {
    val d = state.draft
    var calendar by rememberSaveable { mutableStateOf<String?>(null) }
    var moreCurrenciesOpen by rememberSaveable { mutableStateOf(false) }
    var currencyQuery by rememberSaveable { mutableStateOf("") }

    val startDay = LocalDay.parseOrNull(d.startIso) ?: state.calendarToday ?: state.today
    val endDay = LocalDay.parseOrNull(d.endIso)
    val spanDays = if (startDay != null && endDay != null && endDay >= startDay) {
        startDay.daysUntil(endDay) + 1
    } else null

    val popularCurrencies = remember(state.homeCurrency, d.currency) {
        (listOf(state.homeCurrency, d.currency, "EUR", "USD", "GBP", "THB", "JPY"))
            .filter { it.isNotBlank() }
            .distinct()
            .take(6)
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(paper.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
            OnboardingWindow(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 58.dp)
                    .width(if (wide) 260.dp else 230.dp)
                    .height(if (wide) 460.dp else 408.dp)
                    .alpha(if (paper.isNight) 0.16f else 0.46f),
            )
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
                    val backLabel = if (state.trips.isEmpty()) "Back to preferences" else "Back to More"
                    Column(
                        Modifier
                            .heightIn(min = 48.dp)
                            .tap(backLabel) {
                                if (state.trips.isEmpty()) {
                                    model.onboardingPage(2)
                                    model.go(Route.Onboarding)
                                } else if (!model.back()) {
                                    model.go(Route.Home)
                                }
                            }
                            .padding(vertical = 8.dp),
                    ) {
                        Label(backLabel.uppercase(), paper, color = paper.inkMid, size = 10.sp, tracking = 1.4.sp)
                        Spacer(Modifier.height(4.dp))
                        Box(Modifier.width(60.dp).height(Bone.Hairline).background(paper.inkMid))
                    }
                    if (state.trips.isEmpty()) {
                        QuietAction("Join with a code", paper, { if (!state.busy) model.openJoinTrip() }, color = paper.inkSoft)
                    }
                }

                Spacer(Modifier.height(16.dp))
                Eyebrow("Ariadne", paper)
                Spacer(Modifier.height(8.dp))
                Title(
                    if (state.trips.isEmpty()) "Your first trip" else "Your next trip",
                    paper,
                    italic = true,
                    size = if (wide) 44.sp else 38.sp,
                    lineHeight = if (wide) 48.sp else 42.sp,
                )
                Spacer(Modifier.height(6.dp))
                Label(
                    "PLAN · TRACK · SPEND",
                    paper,
                    color = paper.inkFaint,
                    size = 10.sp,
                    tracking = 1.5.sp,
                )

                Spacer(Modifier.height(20.dp))
                Leaf(paper = paper, inset = 18.dp, radius = Bone.RadiusMedium) {
                    TripInput(
                        label = "Trip name",
                        placeholder = "Weekend in Warsaw",
                        value = d.name,
                        glyph = Glyph.Trip,
                        paper = paper,
                        enabled = !state.busy,
                        capitalization = KeyboardCapitalization.Sentences,
                    ) { model.editDraft(name = it) }
                    Rule(paper, color = paper.edge)
                    TripInput(
                        label = "Destination (optional)",
                        placeholder = "Warsaw, Poland",
                        value = d.place,
                        glyph = Glyph.Place,
                        paper = paper,
                        enabled = !state.busy,
                    ) { model.editDraft(place = it) }
                }

                Spacer(Modifier.height(14.dp))
                Leaf(paper = paper, inset = 18.dp, radius = Bone.RadiusMedium) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Label("Dates", paper, color = paper.inkSoft)
                        if (spanDays != null) {
                            Body("$spanDays ${if (spanDays == 1) "day" else "days"}", paper, color = paper.inkSoft, size = 12.sp, tnum = true)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("Weekend" to 3, "1 week" to 7, "2 weeks" to 14).forEach { (title, length) ->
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
                    Rule(paper, color = paper.edge)
                    TripDate("Start date", d.startIso, paper, !state.busy) { calendar = "start" }
                    Rule(paper, color = paper.edge)
                    TripDate("End date", d.endIso, paper, !state.busy) { calendar = "end" }
                }

                Spacer(Modifier.height(14.dp))
                Leaf(paper = paper, inset = 18.dp, radius = Bone.RadiusMedium) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OnboardingFormIcon(Glyph.Budget, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Label("Trip currency", paper, color = paper.inkSoft)
                            Spacer(Modifier.height(3.dp))
                            Body(
                                "Home currency: ${state.homeCurrency}. Totals use ${d.currency}.",
                                paper,
                                color = paper.inkFaint,
                                size = 12.sp,
                                lineHeight = 17.sp,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        popularCurrencies.forEach { code ->
                            SelectableChip(
                                label = code,
                                selected = d.currency == code,
                                paper = paper,
                                enabled = !state.busy,
                            ) {
                                model.editDraft(currency = code)
                                moreCurrenciesOpen = false
                            }
                        }
                        SelectableChip(
                            label = if (moreCurrenciesOpen) "Fewer" else "Other…",
                            selected = moreCurrenciesOpen,
                            paper = paper,
                            enabled = !state.busy,
                        ) { moreCurrenciesOpen = !moreCurrenciesOpen }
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
                            if (currencyQuery.isEmpty()) {
                                Body("Search currency by code or country…", paper, size = 14.sp, color = paper.inkFaint)
                            }
                            BasicTextField(
                                value = currencyQuery,
                                onValueChange = { currencyQuery = it.take(40) },
                                singleLine = true,
                                textStyle = TextStyle(fontFamily = Bone.Sans, color = paper.ink, fontSize = 15.sp),
                                cursorBrush = SolidColor(paper.blue),
                                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Search currencies" },
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Column(Modifier.heightIn(max = 200.dp).verticalScroll(rememberScrollState())) {
                            val matches = CurrencyCatalog.all.filter {
                                it.code.contains(currencyQuery, true) || it.name.contains(currencyQuery, true)
                            }
                            if (matches.isEmpty()) {
                                Body("No matching currency", paper, size = 13.sp, color = paper.inkSoft)
                            }
                            matches.forEach { option ->
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 44.dp)
                                        .tap("Choose ${option.code}") {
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
                        label = "Budget (optional)",
                        placeholder = "e.g. 25000",
                        value = d.budget,
                        glyph = Glyph.Budget,
                        paper = paper,
                        enabled = !state.busy,
                        keyboard = KeyboardType.Decimal,
                        capitalization = KeyboardCapitalization.None,
                        iconCoins = true,
                    ) { model.editDraft(budget = it) }
                    Body(
                        "Leave blank if you prefer to track without a cap — you can add or adjust a budget anytime.",
                        paper,
                        color = paper.inkFaint,
                        size = 11.sp,
                        lineHeight = 16.sp,
                    )
                }

                if (d.error != null) {
                    Spacer(Modifier.height(12.dp))
                    Body(d.error, paper, color = paper.blue, size = 13.sp)
                }

                Spacer(Modifier.height(22.dp))
                Action(
                    text = if (state.busy) "Creating…" else "Create trip",
                    paper = paper,
                    onClick = { model.commitDraft() },
                    accent = true,
                    enabled = !state.busy,
                    corner = Bone.RadiusFull,
                )

                if (state.trips.isEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    OutlineAction(
                        text = "Explore with a sample trip",
                        paper = paper,
                        onClick = model::startTripDemo,
                        enabled = !state.busy,
                        corner = Bone.RadiusFull,
                    )
                }

                Spacer(Modifier.height(12.dp))
                OnboardingLandmarks(
                    Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .alpha(if (paper.isNight) 0.18f else 0.55f),
                )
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
                SetupLink("Use date", paper, enabled = picker.selectedDateMillis != null) {
                    picker.selectedDateMillis?.let { value ->
                        val day = LocalDay.fromEpochDay(value / 86_400_000L).iso
                        if (field == "start") model.editDraft(startIso = day) else model.editDraft(endIso = day)
                    }
                    calendar = null
                }
            },
            dismissButton = { SetupLink("Cancel", paper) { calendar = null } },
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
    capitalization: KeyboardCapitalization = KeyboardCapitalization.Words,
    iconCoins: Boolean = false,
    onChange: (String) -> Unit,
) {
    val focus = remember { FocusRequester() }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .tap(label, enabled = enabled) { focus.requestFocus() }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OnboardingFormIcon(glyph, coins = iconCoins, modifier = Modifier.size(44.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Label(label, paper, color = paper.inkSoft)
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxWidth()) {
                if (value.isEmpty()) {
                    Body(placeholder, paper, color = paper.inkFaint, size = 16.sp)
                }
                BasicTextField(
                    value = value,
                    onValueChange = onChange,
                    enabled = enabled,
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = Bone.Serif,
                        fontSize = 16.sp,
                        color = paper.ink,
                        fontFeatureSettings = if (keyboard == KeyboardType.Decimal) "tnum" else null,
                    ),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = keyboard,
                        capitalization = capitalization,
                        imeAction = ImeAction.Next,
                    ),
                    cursorBrush = SolidColor(paper.blue),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = label },
                )
            }
        }
    }
}

@Composable
private fun TripDate(label: String, value: String, paper: Paper, enabled: Boolean, onClick: () -> Unit) {
    val shown = LocalDay.parseOrNull(value)?.localizedDate() ?: value.ifBlank { "Select date" }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .tap(label, enabled = enabled, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OnboardingFormIcon(Glyph.Date, modifier = Modifier.size(44.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Label(label, paper, color = paper.inkSoft)
            Spacer(Modifier.height(3.dp))
            Body(shown, paper, size = 16.sp, lineHeight = 21.sp, color = paper.ink)
        }
        Icon(Glyph.Chevron, paper, size = 15.dp, color = paper.inkFaint)
    }
}
