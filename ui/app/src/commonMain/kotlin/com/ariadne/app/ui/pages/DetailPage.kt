package com.ariadne.app.ui.pages

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.AppModel
import com.ariadne.app.AppTextKey
import com.ariadne.app.AppUiState
import com.ariadne.app.categoryKey
import com.ariadne.app.language
import com.ariadne.app.humanDate
import com.ariadne.app.ui.LocalKeyboardUp
import com.ariadne.design.Action
import com.ariadne.design.Body
import com.ariadne.design.Bone
import com.ariadne.design.Label
import com.ariadne.design.LocalReadingTypeface
import com.ariadne.design.Numeral
import com.ariadne.design.OutlineAction
import com.ariadne.design.Masthead
import com.ariadne.design.Paper
import com.ariadne.design.QuietAction
import com.ariadne.design.RuledKeypad
import com.ariadne.design.Rule
import com.ariadne.design.Title
import com.ariadne.model.Category
import com.ariadne.model.CurrencyCatalog
import com.ariadne.model.CurrencyCode
import com.ariadne.model.symbol
import com.ariadne.design.tap

/**
 * Page — one capture, open in the hand.
 *
 * The photograph is the largest thing on the page and stays that way: the fields
 * are set beneath it in a single column, each on its own hairline, so the screen
 * reads as the back of a print rather than as a form. Everything here is
 * optional except the decision to leave.
 *
 * This page exists because a night of triage cannot be the whole editing surface:
 * some receipts need a shop name corrected, a currency changed, or a line saying
 * what it was for. It is the *only* thing the reference screens justified adding
 * as a plain need — the rest of their feature list (SMS import, voice capture,
 * splitting a bill with friends) is either on nobody's critical path or a
 * different product.
 */
@Composable
public fun DetailPage(
    state: AppUiState,
    model: AppModel,
    paper: Paper,
    wide: Boolean,
) {
    val t = language()
    val capture = state.detail
    val currency = capture?.currency ?: state.trip?.baseCurrency ?: CurrencyCode.of("INR")
    // A closed trip is read, not edited: no keypad, no Save, and one sentence
    // saying why. The model refuses the write too, so a stale route cannot get
    // around the page.
    val readOnly = state.trip?.isClosed == true
    // The chips are the catalogue's shortlist, not a fixed list: the currency the
    // capture is in comes first, then the trip's own two, then the travel
    // defaults. A trip created in JPY can always be switched back to JPY here,
    // which the old fixed row could not do.
    val currencyOptions = CurrencyCatalog.shortlist(
        currency.code,
        state.trip?.baseCurrency?.code,
        state.homeCurrency,
    )
    // The three values typed on this page, read once here and passed down as
    // primitives. The plate on the left must not recompose because a digit went
    // into the amount on the right, and taking the whole AppUiState is how it did.
    val typedAmount = state.detailAmount
    val merchant = state.detailMerchant
    val category = state.detailCategory
    val typedNote = state.detailNote
    // The shell's own reading of the keyboard, not this page's — see
    // `LocalKeyboardUp`. While it is up, this page becomes a page about typing: the
    // photograph steps aside to a line and the pinned keypad goes, so the field being
    // edited and the buttons that finish it are both above the keyboard rather than
    // behind it.
    val typing = LocalKeyboardUp.current && !wide
    val armed = state.entryDeleteArmed
    // The app's numeric pad is a keyboard too: do not open it just to read a receipt.
    var amountEditing by remember(capture?.id) { mutableStateOf(false) }

    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val toggleAmount: () -> Unit = {
        focusManager.clearFocus(force = true)
        keyboard?.hide()
        amountEditing = !amountEditing
    }
    val systemKeyboardUp = LocalKeyboardUp.current
    LaunchedEffect(systemKeyboardUp) {
        if (systemKeyboardUp) amountEditing = false
    }
    // Opening an old receipt is reading, not a request to type. Do this once per
    // receipt, never on each keystroke or OCR update.
    LaunchedEffect(capture?.id) {
        focusManager.clearFocus(force = true)
        keyboard?.hide()
    }

    if (capture != null && !readOnly && armed) {
        Dialog(onDismissRequest = { if (!state.busy) model.armEntryDeletion() }) {
            Column(Modifier.widthIn(max = 420.dp).fillMaxWidth()
                .background(paper.bg).border(Bone.Hairline, paper.edgeStrong)
                .verticalScroll(rememberScrollState()).padding(24.dp)) {
                Title(t.text(AppTextKey.DetailDeleteTitle), paper, size = 27.sp)
                Spacer(Modifier.height(16.dp))
                Body(t.text(AppTextKey.DetailDeleteBody), paper, size = 14.sp)
                Spacer(Modifier.height(24.dp))
                OutlineAction(t.text(AppTextKey.DetailKeepPhoto), paper, { model.armEntryDeletion() }, enabled = !state.busy)
                Spacer(Modifier.height(12.dp))
                Action(t.text(if (state.busy) AppTextKey.DetailDeleting else AppTextKey.DetailDeletePhoto), paper, { model.deleteEntryNow() }, enabled = !state.busy)
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(paper.bg), contentAlignment = Alignment.TopCenter) {
        // In landscape or above an IME, let the entire compact page scroll rather
        // than spending the available height on a pinned numeric pad.
        val shortWindow = maxHeight < 560.dp
        val scrollWholePage = wide || shortWindow
        // Wide: one centred, scrolling spread. Phone: a fixed frame whose middle
        // scrolls and whose keypad is pinned - so the page ends where a hand does.
        // The scroll is applied to different elements in the two layouts on
        // purpose: `weight(1f)` inside a scrolling parent has unbounded height and
        // collapses to nothing.
        Column(
            Modifier
                .widthIn(max = if (wide) Bone.Measure + 220.dp else Dp.Unspecified)
                .fillMaxWidth()
                .then(
                    if (scrollWholePage) Modifier.verticalScroll(rememberScrollState()) else Modifier.fillMaxSize(),
                )
                .padding(horizontal = if (wide) Bone.MarginWide else Bone.Margin, vertical = 22.dp),
        ) {
            Masthead(
                number = "",
                eyebrow = capture?.localDate?.localizedDate() ?: t.text(AppTextKey.DetailPhotograph),
                title = t.text(AppTextKey.DetailThePhotograph),
                paper = paper,
                italic = true,
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (capture != null && !readOnly) {
                            DetailControl(paper, delete = true) {
                                focusManager.clearFocus(force = true)
                                keyboard?.hide()
                                model.armEntryDeletion()
                            }
                        }
                        DetailControl(paper, delete = false) {
                            focusManager.clearFocus(force = true)
                            keyboard?.hide()
                            model.closeDetail()
                        }
                    }
                },
            )

            Spacer(Modifier.height(24.dp))

            if (capture == null) {
                Body(
                    t.text(AppTextKey.DetailNotInRecord),
                    paper,
                    serif = true,
                    color = paper.inkSoft,
                    size = 16.sp,
                )
                Spacer(Modifier.height(22.dp))
                Action(t.text(AppTextKey.DetailBackToRecord), paper, { model.closeDetail() }, accent = true)
                return@Column
            }

            if (wide) {
                // A spread: the plate on the left page, the fields on the right.
                // Both are boxed on the facts they read, so the plate and the
                // header stay still while a figure is typed beside them.
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(44.dp)) {
                    Column(Modifier.weight(1f)) {
                        key(capture.id, capture.state) {
                            Photograph(capture.state.name, capture.photoPath, capture.merchant, paper)
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        key(capture.id) {
                            Fields(
                                capture = capture,
                                typedAmount = typedAmount,
                                candidates = state.ocrCandidates[capture.id].orEmpty(),
                                history = state.dayCapturesAll.values.flatten(),
                                suggestedDate = state.ocrSuggestedDate,
                                taxHint = state.ocrTaxHint,
                                merchant = merchant,
                                category = category,
                                typedNote = typedNote,
                                model = model,
                                paper = paper,
                                currency = currency,
                                options = currencyOptions,
                                keypad = amountEditing && !LocalKeyboardUp.current,
                                amountEditing = amountEditing,
                                onToggleAmount = toggleAmount,
                                readOnly = readOnly,
                            )
                        }
                    }
                }
            } else {
                // Phone: the plate and the fields scroll; the keypad is pinned to
                // the bottom edge. The page used to be one column that ended
                // wherever its content ended, which on a capture with two fields
                // filled left a screen of white under the Save button.
                Column(Modifier.fillMaxWidth().then(if (scrollWholePage) Modifier else Modifier.weight(1f))) {
                    Column(
                        Modifier.fillMaxWidth().then(if (scrollWholePage) Modifier else
                            Modifier.weight(1f).verticalScroll(rememberScrollState())),
                    ) {
                        // A photograph is the thing you look at; a field is the thing
                        // you type in. While the keyboard is up the picture keeps its
                        // place in the page as a 44dp line, so the field is high
                        // enough to be seen and the page never jumps by a screen.
                        if (typing) {
                            PhotoLine(capture, paper)
                        } else {
                            key(capture.id, capture.state) {
                                Photograph(
                                    capture.state.name,
                                    capture.photoPath,
                                    capture.merchant,
                                    paper,
                                )
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                        key(capture.id) {
                            Fields(
                                capture = capture,
                                typedAmount = typedAmount,
                                candidates = state.ocrCandidates[capture.id].orEmpty(),
                                history = state.dayCapturesAll.values.flatten(),
                                suggestedDate = state.ocrSuggestedDate,
                                taxHint = state.ocrTaxHint,
                                merchant = merchant,
                                category = category,
                                typedNote = typedNote,
                                model = model,
                                paper = paper,
                                currency = currency,
                                options = currencyOptions,
                                keypad = false,
                                amountEditing = amountEditing,
                                onToggleAmount = toggleAmount,
                                readOnly = readOnly,
                            )
                        }
                        Spacer(Modifier.height(20.dp))
                    }
                    // Two keyboards at once is a screen with nowhere left to look:
                    // while the person is typing a name, the figure pad waits below.
                    if (amountEditing && !typing && !capture.hasUnconfirmedAmount && !readOnly) {
                        RuledKeypad(
                            paper = paper,
                            onDigit = { model.editDetailAmount(it) },
                            onBackspace = { model.clearDetailAmountDigit() },
                            rowHeight = 48.dp,
                            digitSize = 19.sp,
                        )
                    }
                }
            }

            if (wide) Spacer(Modifier.height(28.dp))
        }
    }
}

/** Two separate, labelled controls: the X always closes; the bin opens a warning. */
@Composable
private fun DetailControl(paper: Paper, delete: Boolean, onClick: () -> Unit) {
    val t = language()
    val description = if (delete) t.text(AppTextKey.DetailDeletePhoto) else t.text(AppTextKey.DetailClosePhoto)
    Box(Modifier.size(44.dp).tap(description) { onClick() }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(18.dp)) {
            val ink = paper.inkMid
            val stroke = 1.6.dp.toPx()
            val w = size.width; val h = size.height
            if (delete) {
                drawLine(ink, Offset(w * .15f, h * .25f), Offset(w * .85f, h * .25f), stroke)
                drawLine(ink, Offset(w * .35f, h * .1f), Offset(w * .65f, h * .1f), stroke)
                drawLine(ink, Offset(w * .25f, h * .35f), Offset(w * .3f, h * .9f), stroke)
                drawLine(ink, Offset(w * .75f, h * .35f), Offset(w * .7f, h * .9f), stroke)
                drawLine(ink, Offset(w * .3f, h * .9f), Offset(w * .7f, h * .9f), stroke)
                drawLine(ink, Offset(w * .5f, h * .4f), Offset(w * .5f, h * .75f), stroke)
            } else {
                drawLine(ink, Offset(w * .2f, h * .2f), Offset(w * .8f, h * .8f), stroke)
                drawLine(ink, Offset(w * .8f, h * .2f), Offset(w * .2f, h * .8f), stroke)
            }
        }
    }
}

/**
 * The photograph as one line, for the minutes when the keyboard owns the page.
 *
 * A 44dp frame and the same name the record uses: enough to keep the person oriented
 * about which photograph they are typing against, small enough to leave the field
 * room. It is not a thumbnail gallery and it does not open anything.
 */
@Composable
private fun PhotoLine(capture: com.ariadne.model.Capture, paper: Paper) {
    val t = language()
    val title = com.ariadne.model.MerchantName.receiptTitle(capture.merchant)
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).border(Bone.Hairline, paper.edge)) {
            PhotoPreview(
                photoPath = capture.photoPath,
                caption = title,
                paper = paper,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Title(title, paper, size = 15.sp)
            Spacer(Modifier.height(2.dp))
            Label(t.text(AppTextKey.DetailTypingSafe), paper, color = paper.inkFaint)
        }
    }
}

@Composable
private fun Photograph(
    stateName: String,
    photoPath: String,
    merchant: String?,
    paper: Paper,
) {
    Column(Modifier.fillMaxWidth()) {
        // One plate geometry in the whole book: 1:1, hairline, no rounding. It was
        // 4:5 here, 16:10 on a phone, 16:9 in the triage card and 1.4:1 on a wide
        // frame, which meant the same photograph was a different object on every
        // page. Square matches the viewfinder, so the shutter and the print are
        // visibly the same frame.
        Box(Modifier.fillMaxWidth().aspectRatio(1f).border(Bone.Hairline, paper.edge)) {
            PhotoPreview(
                photoPath = photoPath,
                // The same name the row and the search result carry, so a screen
                // reader describes one photograph one way throughout.
                caption = com.ariadne.model.MerchantName.receiptTitle(merchant),
                paper = paper,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.height(10.dp))
        Label(stateName.replace('_', ' '), paper, color = paper.inkFaint)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Fields(
    capture: com.ariadne.model.Capture,
    typedAmount: String,
    candidates: List<com.ariadne.model.AmountCandidate>,
    history: List<com.ariadne.model.Capture>,
    suggestedDate: com.ariadne.model.LocalDay?,
    taxHint: com.ariadne.extract.TaxHint?,
    merchant: String,
    category: com.ariadne.model.Category?,
    typedNote: String,
    model: AppModel,
    paper: Paper,
    currency: CurrencyCode,
    options: List<String>,
    keypad: Boolean,
    amountEditing: Boolean,
    onToggleAmount: () -> Unit,
    readOnly: Boolean = false,
) {
    val t = language()
    // Named `state` on purpose in this file, but it shadows the page's AppUiState, so
    // anything from the page is passed in rather than read here.
    val state = capture
    Column(Modifier.fillMaxWidth()) {
        CaptureIntegrityControls(capture, model, paper, readOnly, attach = true)
        if (suggestedDate != null) {
            Spacer(Modifier.height(8.dp))
            Body(t.text(AppTextKey.DetailReceiptDateHint, "suggested" to suggestedDate.localizedDate(), "filed" to capture.localDate.localizedDate()),
                paper, color = paper.inkSoft, size = 12.sp, lineHeight = 17.sp)
            Spacer(Modifier.height(8.dp))
        }
        if (taxHint != null) {
            Spacer(Modifier.height(8.dp))
            Body(t.text(AppTextKey.DetailTaxHint, "amount" to com.ariadne.model.Money.ofMinor(taxHint.amountMinor).formatWithSymbol(taxHint.currency)),
                paper, color = paper.inkSoft, size = 12.sp, lineHeight = 17.sp)
            Spacer(Modifier.height(8.dp))
        }
        val entered = com.ariadne.model.Money.parseOrNull(typedAmount, currency)
        val possibleDuplicate = entered?.let {
            com.ariadne.model.CaptureIntegrity.possibleManualDuplicate(capture.tripId, capture.localDate,
                it.minorUnits, currency, merchant, history, excludeId = capture.id)
        }
        if (possibleDuplicate != null) {
            Spacer(Modifier.height(8.dp))
            Body(t.text(AppTextKey.DetailDuplicateHint),
                paper, color = paper.inkSoft, size = 12.sp, lineHeight = 17.sp)
            Spacer(Modifier.height(10.dp))
        }
        // The figure, set as type rather than as a box: it is the page's subject.
        Label(t.text(AppTextKey.AddAmount), paper, color = paper.inkSoft)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().tap(t.text(AppTextKey.DetailEditAmount), enabled = !readOnly && !capture.hasUnconfirmedAmount) {
            onToggleAmount()
        }, verticalAlignment = Alignment.Bottom) {
            Numeral(currency.symbol(), paper, color = paper.inkSoft, size = 20.sp)
            Spacer(Modifier.width(8.dp))
            Numeral(
                typedAmount.ifEmpty { "0" },
                paper,
                size = 44.sp,
                weight = FontWeight.Medium,
            )
        }
        if (!readOnly && !capture.hasUnconfirmedAmount) {
            QuietAction(t.text(if (amountEditing) AppTextKey.DetailDoneEntering else AppTextKey.DetailEditAmount), paper, onToggleAmount,
                color = paper.inkSoft)
        }
        if (capture.state.isOpen && !readOnly) {
            OcrAmountChoices(candidates, paper, model::chooseDetailAmountCandidate)
        }
        if (capture.hasUnconfirmedAmount && !readOnly) {
            val extractedAmount = com.ariadne.model.Money.parseOrNull(typedAmount, currency)?.formatWithSymbol(currency)
            if (extractedAmount != null) {
                Spacer(Modifier.height(8.dp))
                Body(
                    t.text(AppTextKey.DayIsItAmount, "amount" to extractedAmount),
                    paper,
                    serif = true,
                    color = paper.inkSoft,
                    size = 15.sp,
                )
                Spacer(Modifier.height(8.dp))
                Action(t.text(AppTextKey.DayYesSaveIt), paper, { model.saveDetail() }, accent = true)
                Spacer(Modifier.height(8.dp))
                OutlineAction(t.text(AppTextKey.DayNoLetMeEnter), paper, {
                    model.rejectDetailExtractedAmount()
                    if (!amountEditing) onToggleAmount()
                })
            }
        }
        Spacer(Modifier.height(14.dp))
        Rule(paper)
        Spacer(Modifier.height(14.dp))
        if (keypad && !readOnly) {
            if (!capture.hasUnconfirmedAmount) {
                RuledKeypad(
                    paper = paper,
                    onDigit = { model.editDetailAmount(it) },
                    onBackspace = { model.clearDetailAmountDigit() },
                    rowHeight = 48.dp,
                    digitSize = 19.sp,
                )
            }
            Spacer(Modifier.height(10.dp))
        }

        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { code ->
                CurrencyChip(
                    code,
                    paper,
                    selected = code == currency.code,
                    enabled = !readOnly,
                ) {
                    model.changeDetailCurrency(code)
                }
            }
        }

        Spacer(Modifier.height(28.dp))

        // Merchant: one line, written over the hairline rather than boxed.
        LineField(
            label = t.text(AppTextKey.DetailWhere),
            value = merchant,
            placeholder = t.text(AppTextKey.DetailWherePlaceholder),
            paper = paper,
            enabled = !readOnly,
            onChange = model::editDetailMerchant,
            serif = false,
        )

        Spacer(Modifier.height(20.dp))

        // Category: a claim, never a guess. Tap the same chip again to clear it.
        Label(t.text(AppTextKey.DetailWhatItWas), paper, color = paper.inkSoft)
        Spacer(Modifier.height(10.dp))
        CategoryChips(category, paper, enabled = !readOnly) { model.chooseCategory(it) }
        if (category != null && com.ariadne.intelligence.Feature.Sense) {
            Spacer(Modifier.height(6.dp))
            Label(
                "Suggested by Ariadne Sense",
                paper,
                color = paper.blue,
                size = 10.sp,
                tracking = 0.8.sp,
            )
        }
        Spacer(Modifier.height(8.dp))
        Label(
            t.text(AppTextKey.DetailCategoryHint),
            paper,
            color = paper.inkFaint,
            tracking = 1.2.sp,
            size = 9.sp,
        )

        Spacer(Modifier.height(24.dp))

        LineField(
            label = t.text(AppTextKey.DetailRememberBy),
            value = typedNote,
            placeholder = t.text(AppTextKey.DetailNotePlaceholder),
            paper = paper,
            enabled = !readOnly,
            onChange = model::editDetailNote,
            serif = true,
        )

        Spacer(Modifier.height(28.dp))

        if (readOnly) {
            Body(
                t.text(AppTextKey.DetailClosedBody),
                paper,
                color = paper.inkFaint,
                size = 12.sp,
                lineHeight = 18.sp,
            )
        } else {
            if (!capture.hasUnconfirmedAmount) {
                Action(t.text(AppTextKey.LabelSave), paper, { model.saveDetail() }, accent = true)
                Spacer(Modifier.height(10.dp))
                OutlineAction(t.text(AppTextKey.DayKeepWithoutAmount), paper, { model.saveDetail(keepWithoutAmount = true) })
            }
            Spacer(Modifier.height(10.dp))
            QuietAction(t.text(AppTextKey.DetailLeaveOpen), paper, { model.openRecord(capture.localDate) }, color = paper.inkSoft)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LineField(
    label: String,
    value: String,
    placeholder: String,
    paper: Paper,
    onChange: (String) -> Unit,
    serif: Boolean,
    enabled: Boolean = true,
    keyboardType: androidx.compose.ui.text.input.KeyboardType = androidx.compose.ui.text.input.KeyboardType.Text,
    textSize: androidx.compose.ui.unit.TextUnit = if (serif) 22.sp else 18.sp,
    singleLine: Boolean = true,
    minLines: Int = if (singleLine) 1 else 3,
    maxLines: Int = if (singleLine) 1 else 6,
) {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val bringIntoView = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val keyboardUp = LocalKeyboardUp.current
    LaunchedEffect(focused, keyboardUp) {
        if (focused) {
            androidx.compose.runtime.withFrameNanos { }
            bringIntoView.bringIntoView()
        }
    }
    Column(Modifier.fillMaxWidth()) {
        Label(label, paper, color = paper.inkSoft)
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth()) {
            if (value.isEmpty()) {
                if (serif) {
                    Title(placeholder, paper, size = textSize, color = paper.inkFaint)
                } else {
                    Body(placeholder, paper, size = textSize, color = paper.inkFaint, lineHeight = textSize * 1.35f)
                }
            }
            // A closed trip's fields are printed, not typed: the same type in the
            // same place, without a cursor, because a cursor promises a change.
            if (!enabled) {
                if (value.isNotEmpty()) {
                    Title(
                        value,
                        paper,
                        size = textSize,
                        color = paper.inkMid,
                    )
                }
            } else BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = singleLine,
                minLines = minLines,
                maxLines = maxLines,
                textStyle = TextStyle(
                    fontFamily = LocalReadingTypeface.current ?: if (serif) Bone.Serif else Bone.Sans,
                    fontSize = textSize,
                    color = paper.ink,
                ),
                cursorBrush = SolidColor(paper.blue),
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = if (singleLine) ImeAction.Done else ImeAction.Default),
                keyboardActions = KeyboardActions(onDone = {
                    focusManager.clearFocus()
                    keyboard?.hide()
                }),
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(bringIntoView)
                    .onFocusChanged { focused = it.isFocused }
                    .semantics { contentDescription = label },
            )
        }
        Spacer(Modifier.height(10.dp))
        Rule(paper, color = paper.edgeStrong)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CategoryChips(
    selected: Category?,
    paper: Paper,
    enabled: Boolean = true,
    onSelect: (Category) -> Unit,
) {
    val t = language()
    // Two rows of three on a phone: the whole vocabulary visible at once, no menu.
    val rows = Category.entries.chunked(3)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { category ->
                    val chosen = category == selected
                    // The chip stays a small printed tag; the tap target around it
                    // is a finger's width. Density and reach are separate decisions.
                    Box(
                        Modifier
                            .heightIn(min = 48.dp)
                            .tap(t.text(AppTextKey.DetailChooseCategory, "category" to t.text(categoryKey(category))), enabled = enabled) { onSelect(category) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .background(
                                    // A chosen chip is filled, not tinted: the same
                                    // mark the currency chips already use, so a row of
                                    // chips reads the same way wherever it appears.
                                    if (chosen) paper.ink else paper.raised,
                                    androidx.compose.foundation.shape.RoundedCornerShape(1.dp),
                                )
                                .border(
                                    Bone.Hairline,
                                    if (chosen) paper.ink else paper.edge,
                                    androidx.compose.foundation.shape.RoundedCornerShape(1.dp),
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Label(
                                category.label,
                                paper,
                                color = if (chosen) paper.onBlue else paper.inkSoft,
                                size = 9.sp,
                                tracking = 1.5.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CurrencyChip(
    code: String,
    paper: Paper,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val t = language()
    val chipRadius = com.ariadne.design.LocalContainerInnerRadius.current ?: 1.dp
    val chipShape = androidx.compose.foundation.shape.RoundedCornerShape(chipRadius)
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .tap(t.text(AppTextKey.DetailChooseCurrency, "code" to code), enabled = enabled && !selected) { onClick() }
            .semantics {
                contentDescription = when {
                    selected -> t.text(AppTextKey.DetailCurrencyThis, "code" to code)
                    enabled -> t.text(AppTextKey.DetailCurrency, "code" to code)
                    else -> t.text(AppTextKey.DetailCurrencyLocked, "code" to code)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .background(if (selected) paper.ink else paper.raised, chipShape)
                .border(Bone.Hairline, if (selected) paper.ink else paper.edge, chipShape)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Label(
                code,
                paper,
                // An unactionable chip is still readable, and stops looking pressable.
                color = when {
                    selected -> paper.onBlue
                    enabled -> paper.inkMid
                    else -> paper.inkFaint
                },
                size = 9.sp,
                tracking = 1.4.sp,
            )
        }
    }
}
