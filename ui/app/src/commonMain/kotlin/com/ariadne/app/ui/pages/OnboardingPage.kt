package com.ariadne.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.*
import com.ariadne.design.*
import com.ariadne.model.*

/** Preferences first; two optional, swipeable pages; then the existing trip form. */
@Composable
public fun OnboardingPage(model: AppModel, paper: Paper, wide: Boolean) {
    val state by model.state.collectAsState()
    var language by rememberSaveable(state.appLanguage) { mutableStateOf(state.appLanguage) }
    var currency by rememberSaveable(state.preferencesConfirmed, state.homeCurrency, state.suggestedCurrency) {
        mutableStateOf(if (state.preferencesConfirmed) state.homeCurrency else state.suggestedCurrency.orEmpty())
    }
    val step = state.onboardingStep
    val copy: (SetupText) -> String = { OnboardingCopy.text(language, it) }
    val direction = if (language == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides direction, LocalReadingTypeface provides OnboardingTypeface(language)) {
        Box(Modifier.fillMaxSize().background(paper.bg).windowInsetsPadding(WindowInsets.safeDrawing).imePadding(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 560.dp).fillMaxSize().padding(horizontal = 24.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Glyph.Shutter, paper, size = 20.dp)
                    Spacer(Modifier.width(9.dp))
                    Text("Ariadne", color = paper.ink, fontFamily = LocalReadingTypeface.current ?: Bone.Sans, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    if (step > 0) SetupLink(copy(SetupText.Skip), paper, !state.busy, model::finishIntro)
                }
                // Only this area scrolls. The primary action doesn't vanish below a long paragraph.
                val scroll = rememberScrollState()
                LaunchedEffect(step) { scroll.scrollTo(0) }
                val threshold = with(LocalDensity.current) { 64.dp.toPx() }
                var distance by remember { mutableStateOf(0f) }
                val swipe = if (step == 0) Modifier else Modifier.draggable(
                    state = rememberDraggableState { distance += it },
                    orientation = Orientation.Horizontal,
                    enabled = !state.busy,
                    onDragStarted = { distance = 0f },
                    onDragStopped = {
                        val forward = if (direction == LayoutDirection.Rtl) distance else -distance
                        if (forward > threshold && step == 1) model.onboardingPage(2)
                        if (forward < -threshold && step == 2) model.onboardingPage(1)
                    },
                )
                Column(Modifier.weight(1f).fillMaxWidth().then(swipe).verticalScroll(scroll).padding(bottom = 16.dp)) {
                    // A restrained crop of bundled stock, not a claimed destination or a remote image.
                    TripStockPhoto(if (step == 2) 5 else 2,
                        Modifier.fillMaxWidth().height(if (wide) 130.dp else 96.dp).clip(RoundedCornerShape(12.dp)))
                    Spacer(Modifier.height(22.dp))
                    val title = when (step) { 0 -> SetupText.Title; 1 -> SetupText.ExpenseTitle; else -> SetupText.TotalTitle }
                    Text(copy(title), color = paper.ink, fontFamily = LocalReadingTypeface.current ?: Bone.Sans, fontWeight = FontWeight.SemiBold,
                        fontSize = 28.sp, lineHeight = 34.sp)
                    Spacer(Modifier.height(10.dp))
                    Body(copy(when (step) { 0 -> SetupText.Intro; 1 -> SetupText.ExpenseBody; else -> SetupText.TotalBody }),
                        paper, size = 15.sp, lineHeight = 23.sp)
                    Spacer(Modifier.height(22.dp))
                    if (step == 0) {
                        SetupPreferenceFields(language, currency, paper,
                            suggested = !state.preferencesConfirmed && currency == state.suggestedCurrency,
                            enabled = !state.busy, onLanguage = { language = it }, onCurrency = { currency = it })
                        Spacer(Modifier.height(12.dp))
                        Body(copy(SetupText.ChangedLater), paper, size = 12.sp)
                    } else {
                        IntroPreview(step, state.homeCurrency, language, paper, wide)
                    }
                    if (state.onboardingError) {
                        Spacer(Modifier.height(12.dp))
                        Body(copy(SetupText.SaveError), paper, color = paper.blue, size = 14.sp)
                    }
                }
                Column(Modifier.fillMaxWidth().background(paper.bg).padding(top = 10.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (step > 0) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        SetupLink(copy(SetupText.Back), paper, !state.busy) { model.onboardingPage(step - 1) }
                        Spacer(Modifier.weight(1f))
                        for (page in 1..2) Box(Modifier.size(44.dp)
                            .tap("${copy(SetupText.Replay)} $page / 2", enabled = !state.busy) { model.onboardingPage(page) }
                            .semantics {
                                selected = step == page
                                contentDescription = "${copy(SetupText.Replay)} $page / 2"
                            }, contentAlignment = Alignment.Center) {
                            Box(Modifier.size(if (step == page) 9.dp else 6.dp).background(if (step == page) paper.ink else paper.edgeStrong, CircleShape))
                        }
                        Body("$step / 2", paper, size = 12.sp)
                    }
                    SetupButton(copy(if (step == 0) SetupText.Continue else if (step == 1) SetupText.Next else if (state.onboardingReturnToSettings) SetupText.Done else SetupText.CreateTrip),
                        paper, !state.busy && (step != 0 || CurrencyCatalog.of(currency) != null)) {
                        when (step) {
                            0 -> model.confirmSetup(language, currency)
                            1 -> model.onboardingPage(2)
                            else -> model.finishIntro()
                        }
                    }
                }
            }
        }
    }
}

/** Also used in Settings. Choices are independent; changing language never resets currency. */
@Composable
internal fun SetupPreferenceFields(
    language: String, currency: String, paper: Paper, suggested: Boolean = false, enabled: Boolean = true,
    onLanguage: (String) -> Unit, onCurrency: (String) -> Unit,
) {
    val copy: (SetupText) -> String = { OnboardingCopy.text(language, it) }
    var languagesOpen by rememberSaveable { mutableStateOf(false) }
    var currenciesOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SetupField(copy(SetupText.Language), SetupLanguage.of(language)?.nativeName ?: "English", paper, enabled) {
            languagesOpen = !languagesOpen; currenciesOpen = false
        }
        if (languagesOpen) {
            SetupLanguage.entries.forEach { item ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .tap(item.nativeName, enabled = enabled) { onLanguage(item.tag); languagesOpen = false }
                    .semantics { selected = item.tag == language }.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(item.nativeName, color = paper.ink, fontSize = 16.sp, fontFamily = OnboardingTypeface(item.tag), modifier = Modifier.weight(1f))
                    if (item.tag == language) Text("✓", color = paper.blue)
                }
            }
        }
        SetupField(copy(SetupText.HomeCurrency), CurrencyCatalog.of(currency)?.let { "${it.symbol}  ${it.code}" }
            ?: copy(SetupText.ChooseCurrency), paper, enabled) {
            currenciesOpen = !currenciesOpen; languagesOpen = false
        }
        Body(copy(if (suggested) SetupText.Suggested else SetupText.CurrencyHelp), paper, size = 12.sp)
        if (currenciesOpen) {
            // Search uses stable ISO codes, not English-only currency names.
            Box(Modifier.fillMaxWidth().border(1.dp, paper.edge, RoundedCornerShape(8.dp)).padding(14.dp)) {
                if (query.isEmpty()) Body(copy(SetupText.SearchCurrency), paper, size = 14.sp, color = paper.inkFaint)
                BasicTextField(query, { query = it.take(12) }, enabled = enabled, singleLine = true,
                    textStyle = TextStyle(color = paper.ink, fontSize = 16.sp), cursorBrush = SolidColor(paper.blue),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = copy(SetupText.SearchCurrency) })
            }
            val results = CurrencyCatalog.all.filter { it.code.contains(query.trim(), ignoreCase = true) }
            if (results.isEmpty()) Body(copy(SetupText.NoMatch), paper, size = 13.sp)
            Column(Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState())) {
                results.forEach { option ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .tap(option.code, enabled = enabled) { onCurrency(option.code); currenciesOpen = false; query = "" }
                        .semantics { selected = option.code == currency }.padding(12.dp)) {
                        Text("${option.symbol}  ${option.code}", color = paper.ink, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        if (option.code == currency) Text("✓", color = paper.blue)
                    }
                }
            }
        }
        // Do not sell an unfinished full-app translation as a completed feature.
        if (language != "en") Body(copy(SetupText.Partial), paper, size = 12.sp, color = paper.inkSoft)
    }
}

@Composable
private fun SetupField(label: String, value: String, paper: Paper, enabled: Boolean, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().border(1.dp, paper.edge, RoundedCornerShape(10.dp))
        .tap(label, enabled = enabled, onClick = onClick).padding(14.dp)) {
        Body(label, paper, size = 12.sp)
        Spacer(Modifier.height(5.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(value, color = paper.ink, fontSize = 17.sp, fontFamily = LocalReadingTypeface.current ?: Bone.Sans, modifier = Modifier.weight(1f))
            Icon(Glyph.Edit, paper, size = 16.dp, color = paper.inkSoft)
        }
    }
}

@Composable
internal fun SetupButton(text: String, paper: Paper, enabled: Boolean = true, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).background(if (enabled) paper.blue else paper.sunk, RoundedCornerShape(10.dp))
        .tap(text, enabled = enabled, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp), contentAlignment = Alignment.Center) {
        Text(text, color = if (enabled) paper.onBlue else paper.inkFaint, fontSize = 16.sp, fontFamily = LocalReadingTypeface.current ?: Bone.Sans,
            fontWeight = FontWeight.Medium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
internal fun SetupLink(text: String, paper: Paper, enabled: Boolean = true, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = 44.dp).tap(text, enabled = enabled, onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center) { Body(text, paper, size = 13.sp) }
}

@Composable
private fun IntroPreview(step: Int, code: String, language: String, paper: Paper, wide: Boolean) {
    val copy: (SetupText) -> String = { OnboardingCopy.text(language, it) }
    val currency = CurrencyCode.of(code)
    val unit = when (currency.scale) { 0 -> 1L; 3 -> 1000L; else -> 100L }
    Column(Modifier.fillMaxWidth().border(1.dp, paper.edge, RoundedCornerShape(12.dp)).padding(16.dp)) {
        Body(copy(SetupText.Sample), paper, size = 11.sp, color = paper.inkFaint)
        Spacer(Modifier.height(8.dp))
        // Shared Record/Stats components, not screenshots or a second rendering of those pages.
        if (step == 1) listOf(SetupText.Coffee to 4L, SetupText.Train to 12L, SetupText.Dinner to 24L).forEachIndexed { index, (label, amount) ->
            ReceiptLine(Capture("intro-$index", "intro", LocalDay.of(2026, 1, 1), "demo:coffee", index.toLong(),
                CaptureState.CONFIRMED, amountMinor = amount * unit, currency = currency), copy(label), index, paper, null)
        } else {
            SpendingAmount(copy(SetupText.Total), 40L * unit, currency, paper, wide)
            Spacer(Modifier.height(20.dp))
            listOf(SetupText.Coffee to 0.1f, SetupText.Train to 0.3f, SetupText.Dinner to 0.6f).forEach { (label, share) ->
                Body(copy(label), paper, size = 13.sp)
                Box(Modifier.fillMaxWidth().padding(top = 5.dp, bottom = 14.dp).height(6.dp).background(paper.sunk, CircleShape)) {
                    Box(Modifier.fillMaxWidth(share).fillMaxHeight().background(paper.blue, CircleShape))
                }
            }
        }
    }
}

/** Save explicitly; language changes do not rewrite an existing trip's currencies. */
@Composable
internal fun SetupPreferencesSection(state: AppUiState, model: AppModel, paper: Paper) {
    var language by rememberSaveable(state.appLanguage) { mutableStateOf(state.appLanguage) }
    var currency by rememberSaveable(state.homeCurrency) { mutableStateOf(state.homeCurrency) }
    val copy: (SetupText) -> String = { OnboardingCopy.text(language, it) }
    CompositionLocalProvider(LocalLayoutDirection provides if (language == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr,
        LocalReadingTypeface provides OnboardingTypeface(language)) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Body(copy(SetupText.Preferences), paper, size = 18.sp)
            SetupPreferenceFields(language, currency, paper, enabled = !state.busy,
                onLanguage = { language = it }, onCurrency = { currency = it })
            SetupButton(copy(SetupText.Save), paper, !state.busy &&
                (language != state.appLanguage || currency != state.homeCurrency || !state.preferencesConfirmed)) {
                model.confirmSetup(language, currency, fromSettings = true)
            }
            if (state.onboardingError) Body(copy(SetupText.SaveError), paper, color = paper.blue, size = 13.sp)
            SetupLink(copy(SetupText.Replay), paper, !state.busy, model::replayIntro)
        }
    }
}
