package com.ariadne.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.AppModel
import com.ariadne.app.AppUiState
import com.ariadne.app.Language
import com.ariadne.app.OnboardingCopy
import com.ariadne.app.SetupLanguage
import com.ariadne.app.SetupText
import com.ariadne.app.language
import com.ariadne.design.Body
import com.ariadne.design.Bone
import com.ariadne.design.Glyph
import com.ariadne.design.Icon
import com.ariadne.design.LocalContainerInnerRadius
import com.ariadne.design.LocalReadingTypeface
import com.ariadne.design.OnboardingBenefitIcon
import com.ariadne.design.OnboardingLandmarks
import com.ariadne.design.OnboardingTypeface
import com.ariadne.design.OnboardingWing
import com.ariadne.design.Paper
import com.ariadne.design.Rule
import com.ariadne.design.tap
import com.ariadne.model.CurrencyCatalog
import com.ariadne.model.Settings

/** Reference flow: welcome → expenses → preferences; no trip is created by the introduction. */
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
    val stock = paper.copy(ground = if (paper.isNight) paper.bg else if (step == 0) Bone.PaperSunk else Bone.Paper)
    val typeface = if (language in listOf("ta", "hi", "ar", "ja", "ko", "zh-Hans")) OnboardingTypeface(language) else null
    CompositionLocalProvider(LocalLayoutDirection provides direction, LocalReadingTypeface provides typeface) {
        Box(Modifier.fillMaxSize().background(stock.bg).windowInsetsPadding(WindowInsets.safeDrawing).imePadding(), contentAlignment = Alignment.TopCenter) {
            BoxWithConstraints(Modifier.widthIn(max = 520.dp).fillMaxSize()) {
                val pageWidth = maxWidth
                OnboardingLandmarks(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(145.dp).alpha(if (paper.isNight) .18f else 1f))
                if (step != 0) TravelWaves(stock, Modifier.fillMaxSize())
                Column(Modifier.fillMaxSize()) {
                    val scroll = rememberScrollState()
                    LaunchedEffect(step) { scroll.scrollTo(0) }
                    var distance by remember { mutableStateOf(0f) }
                    val threshold = with(LocalDensity.current) { 64.dp.toPx() }
                    val swipe = Modifier.draggable(rememberDraggableState { distance += it }, Orientation.Horizontal,
                        enabled = !state.busy, onDragStarted = { distance = 0f }, onDragStopped = {
                            val delta = if (direction == LayoutDirection.Rtl) distance else -distance
                            if (delta > threshold && step < 2) model.onboardingPage(step + 1)
                            if (delta < -threshold && step > 0) model.onboardingPage(step - 1)
                        })
                    Box(Modifier.weight(1f).fillMaxWidth().then(swipe).verticalScroll(scroll)) {
                        if (step == 0) OnboardingWing(Modifier.fillMaxWidth().height(pageWidth * .90f).alpha(if (paper.isNight) .4f else 1f))
                        if (step > 0) TravelFlight(stock, Modifier.align(Alignment.TopEnd).padding(top = 64.dp, end = 20.dp).width(190.dp).height(74.dp))
                        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                            Spacer(Modifier.height(16.dp))
                            TravelBrand(stock, step + 1)
                            if (step == 0) {
                                Spacer(Modifier.height((pageWidth * .90f - 64.dp).coerceAtLeast(130.dp)))
                                TravelHeading(copy(SetupText.WelcomeTitle), stock, size = 40.sp)
                                Spacer(Modifier.height(20.dp))
                                Body(copy(SetupText.WelcomeBody), stock, serif = true, size = 19.sp, lineHeight = 24.sp)
                                Spacer(Modifier.height(23.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    for (index in 0..2) Box(Modifier.width(if (index == 0) 42.dp else 37.dp).height(44.dp)
                                        .tap("${copy(SetupText.Replay)} ${index + 1} / 3") { model.onboardingPage(index) }
                                        .semantics { selected = index == step; contentDescription = "${index + 1} / 3" },
                                        contentAlignment = Alignment.CenterStart) {
                                        Box(Modifier.width(34.dp).height(5.dp).background(if (index == step) stock.blue else stock.edge, CircleShape))
                                    }
                                }
                            } else if (step == 1) {
                                Spacer(Modifier.height(32.dp))
                                TravelHeading(copy(SetupText.ExpenseTitle), stock, size = 35.sp)
                                Spacer(Modifier.height(18.dp))
                                Body(copy(SetupText.ExpenseBody), stock, size = 16.sp, lineHeight = 22.sp)
                                Spacer(Modifier.height(30.dp))
                                ReferenceExpenseIllustration(language, stock)
                                Spacer(Modifier.height(28.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                    listOf(Triple(Glyph.Ledger, SetupText.TrackSpending, true),
                                        Triple(Glyph.Budget, SetupText.SetBudget, true), Triple(Glyph.Stats, SetupText.ViewInsights, false)).forEachIndexed { index, (_, key, divider) ->
                                        Column(Modifier.weight(1f).padding(horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                            OnboardingBenefitIcon(index, stock, Modifier.size(24.dp))
                                            Spacer(Modifier.height(10.dp))
                                            Text(copy(key), color = stock.inkSoft, fontFamily = LocalReadingTypeface.current ?: Bone.Sans,
                                                fontSize = 13.sp, textAlign = TextAlign.Center, lineHeight = 16.sp)
                                        }
                                        if (divider) Box(Modifier.width(1.dp).height(58.dp).background(stock.edge))
                                    }
                                }
                                Spacer(Modifier.height(16.dp))
                            } else {
                                Spacer(Modifier.height(40.dp))
                                TravelHeading(copy(SetupText.Preferences), stock)
                                Spacer(Modifier.height(14.dp))
                                Body(copy(SetupText.Intro), stock, serif = true, size = 18.sp)
                                Spacer(Modifier.height(26.dp))
                                SetupPreferenceFields(language, currency, stock,
                                    suggested = !state.preferencesConfirmed && currency == state.suggestedCurrency,
                                    enabled = !state.busy, onLanguage = { language = it }, onCurrency = { currency = it })
                                Spacer(Modifier.height(12.dp))
                                Body(copy(SetupText.ChangedLater), stock, size = 12.sp)
                            }
                            if (state.onboardingError) Body(copy(SetupText.SaveError), stock, color = stock.blue, size = 14.sp)
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                        Spacer(Modifier.height(16.dp))
                        TravelButton(copy(when(step) { 0 -> SetupText.GetStarted; 1 -> SetupText.Next
                            else -> if(state.onboardingReturnToSettings) SetupText.Done else SetupText.Continue }), stock,
                            enabled = !state.busy && (step != 2 || CurrencyCatalog.of(currency) != null), observe = true) {
                            if (step < 2) model.onboardingPage(step + 1)
                            else model.confirmSetup(language, currency, completeOnboarding = true)
                        }
                        Spacer(Modifier.height(13.dp))
                        if (step == 0) {
                            Body(copy(SetupText.Tagline), stock, serif = true, size = 15.sp, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(105.dp))
                        } else {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                TravelLink(copy(if (step == 1) SetupText.Skip else SetupText.Back), stock, !state.busy, underline = step == 1) {
                                    model.onboardingPage(if (step == 1) 2 else 1)
                                }
                            }
                            Spacer(Modifier.height(34.dp))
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
    includeCurrency: Boolean = true,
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
        if (includeCurrency) {
            SetupField(copy(SetupText.HomeCurrency), CurrencyCatalog.of(currency)?.let { "${it.symbol}  ${it.code}" }
                ?: copy(SetupText.ChooseCurrency), paper, enabled) {
                currenciesOpen = !currenciesOpen; languagesOpen = false
            }
            Body(copy(if (suggested) SetupText.Suggested else SetupText.CurrencyHelp), paper, size = 12.sp)
            if (currenciesOpen) {
                val searchShape = RoundedCornerShape(LocalContainerInnerRadius.current ?: 8.dp)
                // Search uses stable ISO codes, not English-only currency names.
                Box(Modifier.fillMaxWidth().border(1.dp, paper.edge, searchShape).padding(14.dp)) {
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
        }
        // Do not sell an unfinished full-app translation as a completed feature.
        if (language != "en") Body(copy(SetupText.Partial), paper, size = 12.sp, color = paper.inkSoft)
    }
}

@Composable
private fun SetupField(label: String, value: String, paper: Paper, enabled: Boolean, onClick: () -> Unit) {
    val fieldShape = RoundedCornerShape(LocalContainerInnerRadius.current ?: 20.dp)
    Column(Modifier.fillMaxWidth().clip(fieldShape).border(1.dp, paper.edge, fieldShape).background(paper.raised, fieldShape)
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
    val buttonShape = RoundedCornerShape(LocalContainerInnerRadius.current ?: 10.dp)
    Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(buttonShape).background(if (enabled) paper.blue else paper.sunk, buttonShape)
        .tap(text, enabled = enabled, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp), contentAlignment = Alignment.Center) {
        Body(
            text,
            paper,
            color = if (enabled) paper.onBlue else paper.inkFaint,
            size = 16.sp,
            align = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun SetupLink(text: String, paper: Paper, enabled: Boolean = true, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = 44.dp).tap(text, enabled = enabled, onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center) { Body(text, paper, size = 13.sp) }
}

/** Save explicitly; language changes do not rewrite an existing trip's currencies. */
@Composable
internal fun SetupPreferencesSection(state: AppUiState, model: AppModel, paper: Paper) {
    var language by rememberSaveable(state.appLanguage) { mutableStateOf(state.appLanguage) }
    var languagesOpen by rememberSaveable { mutableStateOf(false) }
    val copy: (SetupText) -> String = { OnboardingCopy.text(language, it) }
    CompositionLocalProvider(
        LocalLayoutDirection provides if (language == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr,
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SettingsRow(
                glyph = Glyph.Edit,
                title = copy(SetupText.Language),
                value = SetupLanguage.of(language)?.nativeName ?: "English",
                paper = paper,
                onClick = { if (!state.busy) languagesOpen = !languagesOpen },
            )
            if (languagesOpen) {
                Rule(paper, color = paper.edge)
                SetupLanguage.entries.forEachIndexed { index, item ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .tap(item.nativeName, enabled = !state.busy) {
                                language = item.tag
                                languagesOpen = false
                            }
                            .semantics { selected = item.tag == language }
                            .padding(horizontal = 30.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            item.nativeName,
                            color = paper.ink,
                            fontSize = 16.sp,
                            fontFamily = OnboardingTypeface(item.tag),
                            modifier = Modifier.weight(1f),
                        )
                        if (item.tag == language) Body("✓", paper, color = paper.blue)
                    }
                    if (index < SetupLanguage.entries.lastIndex) Rule(paper, color = paper.edge)
                }
            }
            SetupButton(
                copy(SetupText.Save),
                paper,
                !state.busy && (language != state.appLanguage || !state.preferencesConfirmed),
            ) {
                model.confirmSetup(language, state.homeCurrency, fromSettings = true)
            }
            if (state.onboardingError) Body(copy(SetupText.SaveError), paper, color = paper.blue, size = 13.sp)
        }
    }
}
