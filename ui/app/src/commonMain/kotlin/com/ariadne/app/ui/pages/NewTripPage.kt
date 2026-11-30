package com.ariadne.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.AppModel
import com.ariadne.app.AppUiState
import com.ariadne.app.humanDate
import com.ariadne.app.Route
import com.ariadne.design.*
import com.ariadne.model.CurrencyCatalog
import com.ariadne.model.LocalDay

/** Live form in the reference's three soft cards; field values and validation stay in AppModel. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun NewTripPage(state: AppUiState, model: AppModel, paper: Paper, wide: Boolean) {
    val d = state.draft
    val stock = paper.copy(ground = if (paper.isNight) paper.bg else Color(0xFFF5F5FA))
    var calendar by rememberSaveable { mutableStateOf<String?>(null) }
    var currenciesOpen by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(stock.bg).windowInsetsPadding(WindowInsets.safeDrawing).imePadding(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = 560.dp).fillMaxSize()) {
            TravelFlight(stock, Modifier.align(Alignment.TopCenter).padding(top = 65.dp, start = 90.dp).width(160.dp).height(60.dp))
            OnboardingWindow(Modifier.align(Alignment.TopEnd).width(150.dp).height(290.dp).alpha(if (paper.isNight) .3f else 1f))
            OnboardingLandmarks(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(145.dp).alpha(if (paper.isNight) .18f else 1f))
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
                Spacer(Modifier.height(6.dp))
                TravelBrand(stock, onBack = {
                    if (state.trips.isEmpty()) { model.onboardingPage(2); model.go(Route.Onboarding) }
                    else if (!model.back()) model.go(Route.Home)
                })
                Spacer(Modifier.height(22.dp))
                Column(Modifier.padding(horizontal = 8.dp)) {
                    Label("ARIADNE", stock, size = 11.sp, tracking = 1.7.sp, color = stock.blue)
                    Spacer(Modifier.height(7.dp))
                    Box(Modifier.width(54.dp).height(1.dp).background(stock.blue.copy(alpha = .4f)))
                    Spacer(Modifier.height(19.dp))
                    TravelHeading(if(state.trips.isEmpty()) "Your first trip" else "Your next trip", stock, size = 40.sp)
                    Spacer(Modifier.height(10.dp))
                    Body("Plan. Track. Spend.", stock, serif = true, size = 18.sp, color = stock.blue)
                    Spacer(Modifier.height(22.dp))
                }
                TravelPanel(stock) {
                    TripInput("Trip Name", "Weekend in Warsaw", d.name, Glyph.Trip, stock, enabled = !state.busy) { model.editDraft(name = it) }
                    Rule(stock, color = stock.edge.copy(alpha = .7f))
                    TripInput("Destination (Optional)", "Warsaw, Poland", d.place, Glyph.Place, stock, enabled = !state.busy, chevron = true) { model.editDraft(place = it) }
                }
                Spacer(Modifier.height(14.dp))
                TravelPanel(stock) {
                    TripDate("Start Date", d.startIso, stock, !state.busy) { calendar = "start" }
                    Rule(stock, color = stock.edge.copy(alpha = .7f))
                    TripDate("End Date", d.endIso, stock, !state.busy) { calendar = "end" }
                }
                Spacer(Modifier.height(14.dp))
                TravelPanel(stock) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).tap("Choose trip currency", enabled = !state.busy) { currenciesOpen = true }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        TravelIcon(Glyph.Budget, stock)
                        Spacer(Modifier.width(18.dp))
                        Column(Modifier.weight(1f)) {
                            Body("Trip Currency", stock, serif = true, size = 14.sp, lineHeight = 18.sp, color = stock.blue)
                            Text("Home currency: ${state.homeCurrency}. This trip can use a different currency.",
                                fontFamily = Bone.Serif, fontSize = 11.sp, color = stock.inkSoft,
                                maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(d.currency, color = stock.blue, fontFamily = Bone.Serif, fontSize = 19.sp)
                        Spacer(Modifier.width(8.dp))
                        Icon(Glyph.Edit, stock, size = 15.dp, color = stock.blue)
                    }
                    Rule(stock, color = stock.edge.copy(alpha = .7f))
                    TripInput("Budget (Optional)", "25000", d.budget, Glyph.Budget, stock, enabled = !state.busy, keyboard = KeyboardType.Decimal) { model.editDraft(budget = it) }
                }
                if(d.error != null) {
                    Spacer(Modifier.height(12.dp))
                    Body(d.error, stock, color = stock.blue, size = 13.sp)
                }
                Spacer(Modifier.height(23.dp))
                TravelButton("Create trip", stock, enabled = !state.busy) { model.commitDraft() }
                Spacer(Modifier.height(9.dp))
                if(state.trips.isEmpty()) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TravelLink("Try a sample trip", stock, !state.busy, onClick = model::startTripDemo)
                    }
                    // Preserve the existing join path, without adding another prominent action.
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        SetupLink("Join with a code", stock, !state.busy, model::openJoinTrip)
                    }
                }
                Spacer(Modifier.height(75.dp))
            }
        }
    }
    calendar?.let { field ->
        val initial = LocalDay.parseOrNull(if(field == "start") d.startIso else d.endIso)
        val picker = rememberDatePickerState(initialSelectedDateMillis = initial?.let { LocalDay.toEpochDay(it) * 86_400_000L })
        DatePickerDialog(onDismissRequest = { calendar = null }, confirmButton = {
            SetupLink("Use date", stock, enabled = picker.selectedDateMillis != null) {
                picker.selectedDateMillis?.let { value ->
                    val day = LocalDay.fromEpochDay(value / 86_400_000L).iso
                    if(field == "start") model.editDraft(startIso = day) else model.editDraft(endIso = day)
                }
                calendar = null
            }
        }, dismissButton = { SetupLink("Cancel", stock) { calendar = null } }) {
            DatePicker(picker, modifier = Modifier.verticalScroll(rememberScrollState()))
        }
    }
    if(currenciesOpen) TripCurrencyDialog(d.currency, stock, { currenciesOpen = false }) {
        model.editDraft(currency = it); currenciesOpen = false
    }
}

@Composable
private fun TripInput(label: String, placeholder: String, value: String, glyph: Glyph, paper: Paper,
    enabled: Boolean, chevron: Boolean = false, keyboard: KeyboardType = KeyboardType.Text, onChange: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).tap(label, enabled = enabled) { focus.requestFocus() }
        .padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        TravelIcon(glyph, paper, coins = keyboard == KeyboardType.Decimal)
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Body(label, paper, serif = true, size = 14.sp, lineHeight = 18.sp, color = paper.blue)
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxWidth()) {
                if(value.isEmpty()) Text(placeholder, color = paper.inkSoft, fontFamily = Bone.Serif, fontSize = 20.sp)
                BasicTextField(value, onChange, enabled = enabled, singleLine = true,
                    textStyle = TextStyle(fontFamily = Bone.Serif, fontSize = 20.sp, color = paper.ink),
                    keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = ImeAction.Next),
                    cursorBrush = SolidColor(paper.blue), modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = label })
            }
        }
        if(chevron) { Spacer(Modifier.width(8.dp)); Icon(Glyph.Chevron,paper,size=15.dp,color=paper.blue) }
    }
}

@Composable
private fun TripDate(label: String, value: String, paper: Paper, enabled: Boolean, onClick: () -> Unit) {
    val shown = LocalDay.parseOrNull(value)?.humanDate() ?: value.ifBlank { "Select date" }
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).tap(label, enabled = enabled, onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        TravelIcon(Glyph.Date,paper);Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Body(label,paper,serif=true,size=14.sp,lineHeight=18.sp,color=paper.blue)
            Body(shown,paper,serif=true,size=20.sp,lineHeight=25.sp,color=paper.ink)
        }
        Icon(Glyph.Chevron,paper,size=15.dp,color=paper.blue)
    }
}

@Composable
private fun TripCurrencyDialog(code: String, paper: Paper, dismiss: () -> Unit, choose: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    AlertDialog(onDismissRequest = dismiss, title = { Body("Trip currency",paper,serif=true,size=24.sp) },
        confirmButton = {}, dismissButton = { SetupLink("Cancel",paper,onClick=dismiss) }, text = {
            Column {
                Box(Modifier.fillMaxWidth().padding(vertical=12.dp)) {
                    if(query.isEmpty()) Body("Search by name or code",paper,size=14.sp,color=paper.inkFaint)
                    BasicTextField(query,{ query=it.take(40) },singleLine=true,textStyle=TextStyle(color=paper.ink,fontSize=16.sp),
                        modifier=Modifier.fillMaxWidth().semantics { contentDescription="Search currencies" })
                }
                Column(Modifier.heightIn(max=280.dp).verticalScroll(rememberScrollState())) {
                    val matches = CurrencyCatalog.all.filter { it.code.contains(query,true) || it.name.contains(query,true) }
                    if(matches.isEmpty()) Body("No matching currency",paper,size=14.sp)
                    matches.forEach { option ->
                        Row(Modifier.fillMaxWidth().heightIn(min=48.dp).tap("Choose ${option.code}") { choose(option.code) }
                            .padding(vertical=10.dp)) {
                            Body("${option.code} · ${option.name}",paper,size=14.sp,modifier=Modifier.weight(1f))
                            if(option.code==code) Text("✓",color=paper.blue)
                        }
                    }
                }
            }
        })
}
