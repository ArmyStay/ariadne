package com.ariadne.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.AppModel
import com.ariadne.app.AppUiState
import com.ariadne.app.humanDate
import com.ariadne.app.ui.LocalKeyboardUp
import com.ariadne.design.Action
import com.ariadne.design.Body
import com.ariadne.design.Bone
import com.ariadne.design.DayMark
import com.ariadne.design.Eyebrow
import com.ariadne.design.Glyph
import com.ariadne.design.Icon
import com.ariadne.design.Label
import com.ariadne.design.Money
import com.ariadne.design.OutlineAction
import com.ariadne.design.PageTitle
import com.ariadne.design.Paper
import com.ariadne.design.PillTone
import com.ariadne.design.QuietAction
import com.ariadne.design.RowTitle
import com.ariadne.design.RuledKeypad
import com.ariadne.design.Rule
import com.ariadne.design.StatusTag
import com.ariadne.design.Title
import com.ariadne.design.tap
import com.ariadne.model.CurrencyCode
import com.ariadne.model.symbol
import com.ariadne.model.CurrencyCatalog
import androidx.compose.foundation.layout.ExperimentalLayoutApi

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
        DeleteSheet(
            paper = paper,
            busy = state.busy,
            title = "Delete this photograph?",
            sentence = "Its photo and figures leave the record.",
            undo = "You can put it back for fifteen seconds, while this app stays open.",
            confirm = "Delete the photograph",
            onKeep = { if (!state.busy) model.armEntryDeletion() },
            onDelete = { model.deleteEntryNow() },
        )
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
            // One arrow, at the top left, where it is on every other page. The × and
            // the bin that used to sit here were the second and third ways off this
            // page: the × did what the arrow does, and the bin was a destructive
            // control parked beside a reading surface. Deleting is now the quiet line
            // at the foot of the page, which is where a person is when they have
            // finished reading and decided they do not want the thing.
            BackButton(
                paper,
                description = "Close the photograph",
                onClick = {
                    focusManager.clearFocus(force = true)
                    keyboard?.hide()
                    model.closeDetail()
                },
            )
            Spacer(Modifier.height(18.dp))
            Eyebrow(capture?.localDate?.humanDate() ?: "Photograph", paper)
            Spacer(Modifier.height(8.dp))
            PageTitle("The photograph", paper)
            Spacer(Modifier.height(18.dp))
            Rule(paper, color = paper.ink)
            Spacer(Modifier.height(20.dp))

            if (capture == null) {
                Body(
                    "That photograph is not in the record any more.",
                    paper,
                    color = paper.inkSoft,
                    size = 16.sp,
                )
                Spacer(Modifier.height(22.dp))
                Action("Back to the record", paper, { model.closeDetail() }, accent = true)
                return@Column
            }

            if (wide) {
                // A spread: the plate on the left page, the fields on the right.
                // Both are boxed on the facts they read, so the plate and the
                // header stay still while a figure is typed beside them.
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(44.dp)) {
                    Column(Modifier.weight(1f)) {
                        key(capture.id, capture.state) {
                            Photograph(capture, paper)
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        key(capture.id) {
                            Fields(
                                capture = capture,
                                typedAmount = typedAmount,
                                candidates = state.ocrCandidates[capture.id].orEmpty(),
                                merchant = merchant,
                                category = category,
                                typedNote = typedNote,
                                model = model,
                                paper = paper,
                                currency = currency,
                                tripCurrency = state.trip?.baseCurrency?.code,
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
                                Photograph(capture, paper)
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                        key(capture.id) {
                            Fields(
                                capture = capture,
                                typedAmount = typedAmount,
                                candidates = state.ocrCandidates[capture.id].orEmpty(),
                                merchant = merchant,
                                category = category,
                                typedNote = typedNote,
                                model = model,
                                paper = paper,
                                currency = currency,
                                tripCurrency = state.trip?.baseCurrency?.code,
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

            // The bar sits at the foot of the page, above nothing: the same bar Add
            // Expense uses, so finishing a photograph and finishing an expense are the
            // same gesture in the same place. It never scrolls away.
            if (capture != null && !readOnly) {
                DetailSaveBar(
                    capture = capture,
                    paper = paper,
                    busy = state.busy,
                    wide = wide,
                    onSave = {
                        focusManager.clearFocus(force = true)
                        keyboard?.hide()
                        model.saveDetail()
                    },
                    onKeepWithoutAmount = {
                        focusManager.clearFocus(force = true)
                        keyboard?.hide()
                        model.saveDetail(keepWithoutAmount = true)
                    },
                )
            }

            if (wide) Spacer(Modifier.height(28.dp))
        }
    }
}

/**
 * Finishing the page: one filled bar, one quiet line beside it.
 *
 * Save is the bar, because adding a figure is what this page is for. "Keep without an
 * amount" is a text button on the same row rather than a second bar: it is a legitimate
 * outcome — a market stall with no receipt, a gift — but it is not the common one, and
 * two filled bars would be two equal answers to a question with one right answer.
 *
 * When the row still holds an unconfirmed figure the bar is absent on purpose: the
 * page's own *"Is it ₹1,240?"* question is the decision, and two ways to accept the
 * same number would be a race.
 */
@Composable
private fun DetailSaveBar(
    capture: com.ariadne.model.Capture,
    paper: Paper,
    busy: Boolean,
    wide: Boolean,
    onSave: () -> Unit,
    onKeepWithoutAmount: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(12.dp))
        Rule(paper, color = paper.edgeStrong)
        Spacer(Modifier.height(12.dp))
        if (!capture.hasUnconfirmedAmount) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                QuietAction("Keep without an amount", paper, onKeepWithoutAmount, color = paper.inkMid)
                Spacer(Modifier.weight(1f))
                Box(Modifier.widthIn(min = if (wide) 220.dp else 168.dp)) {
                    Action(
                        if (busy) "Saving…" else "Save",
                        paper,
                        onSave,
                        accent = true,
                        enabled = !busy,
                        corner = Bone.RadiusFull,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Body(
                "Without a figure, add it at Close Day — or never.",
                paper,
                color = paper.inkFaint,
                size = 12.sp,
                lineHeight = 17.sp,
            )
        }
    }
}

/**
 * The bottom sheet that asks before a photograph goes.
 *
 * A sheet, not a dialog: a dialog in the middle of the screen interrupts a page, and
 * this question is about the thing the page is showing. It rises from the foot, states
 * one sentence about what happens, offers the fifteen-second undo, and puts the two
 * answers in reading order — keep first, because the safe choice should be the one a
 * thumb finds without aiming.
 *
 * The destructive line is indigo, not red: this book has no red (see `docs/DESIGN.md`),
 * and a colour used for nothing else means the warning lands harder than turning the
 * whole screen a traffic colour would.
 */
@Composable
private fun DeleteSheet(
    paper: Paper,
    busy: Boolean,
    title: String,
    sentence: String,
    undo: String,
    confirm: String,
    onKeep: () -> Unit,
    onDelete: () -> Unit,
) {
    val sheetShape = RoundedCornerShape(topStart = Bone.RadiusMedium, topEnd = Bone.RadiusMedium)
    // The scrim is not a button. A dimmed page that closes a sheet when it is touched
    // anywhere is a full-screen unlabelled control, and a person with a screen reader
    // cannot find it — so the sheet carries its own way out and the scrim stays inert.
    Box(
        Modifier
            .fillMaxSize()
            .background(Bone.Scrim),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .clip(sheetShape)
                .background(paper.raised, sheetShape)
                .border(Bone.Hairline, paper.edge, sheetShape)
                .padding(horizontal = Bone.Margin, vertical = 20.dp),
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(paper.edgeStrong, CircleShape),
                )
            }
            Spacer(Modifier.height(18.dp))
            Title(title, paper, size = 24.sp, italic = true)
            Spacer(Modifier.height(10.dp))
            Body(sentence, paper, color = paper.inkMid, size = 15.sp, lineHeight = 22.sp)
            Spacer(Modifier.height(4.dp))
            Body(undo, paper, color = paper.inkFaint, size = 13.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(20.dp))
            OutlineAction("Keep the photograph", paper, onKeep, enabled = !busy, corner = Bone.RadiusFull)
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                QuietAction(
                    if (busy) "Deleting…" else confirm,
                    paper,
                    { if (!busy) onDelete() },
                    color = paper.blue,
                )
            }
        }
    }
}

/**
 * The whole photograph, in the hand.
 *
 * Pinch to zoom and drag to move, doubled-tap not offered: two fingers put a receipt's
 * total at reading size and one tap puts the page back. No chrome beyond one close mark,
 * because the picture is the point, and the close mark is 48dp so it can be found in the
 * dark at the end of a day.
 */
@Composable
private fun PhotoZoom(
    photoPath: String,
    caption: String,
    paper: Paper,
    onClose: () -> Unit,
) {
    var scale by remember(photoPath) { mutableStateOf(1f) }
    var offset by remember(photoPath) { mutableStateOf(Offset.Zero) }
    // The frame's own size, so a drag can be stopped at its edge rather than letting the
    // picture be pushed off the screen and lost.
    var frame by remember(photoPath) { mutableStateOf(Offset.Zero) }
    val gesture = rememberTransformableState { zoom, pan, _ ->
        scale = (scale * zoom).coerceIn(1f, 6f)
        // At 1× the picture sits still: a drag with nothing to reveal only makes the
        // frame wobble.
        offset = if (scale <= 1.01f) {
            Offset.Zero
        } else {
            Offset(offset.x + pan.x, offset.y + pan.y).let {
                Offset(it.x.coerceIn(-frame.x, frame.x), it.y.coerceIn(-frame.y, frame.y))
            }
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Bone.Ink.copy(alpha = 0.96f))
            .tap("Close the photograph") { onClose() },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(12.dp)
                .onSizeChanged { frame = Offset(it.width * 0.5f, it.height * 0.5f) }
                // `transformable` is a gesture modifier with semantics of its own, which
                // is why it is used here rather than a raw pointer detector.
                .transformable(gesture),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
            ) {
                PhotoPreview(
                    photoPath = photoPath,
                    caption = caption,
                    paper = paper,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
                .size(48.dp)
                .clip(CircleShape)
                .background(Bone.Ink.copy(alpha = 0.55f), CircleShape)
                .border(Bone.Hairline, Bone.PaperRaised.copy(alpha = 0.4f), CircleShape)
                .tap("Close the photograph") { onClose() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Glyph.Remove, paper, size = 18.dp, color = Bone.PaperRaised)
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
            RowTitle(title, paper, size = 15.sp)
            Spacer(Modifier.height(2.dp))
            Body("typing · the photograph is safe", paper, color = paper.inkFaint, size = 12.sp)
        }
    }
}

/**
 * The photograph, at the size a photograph is.
 *
 * 4:3 and 20dp corners, exactly as the capture sheet prints a frame, so the picture on
 * this page is recognisably the same object the shutter produced. It fills the width on
 * a phone and caps itself on a wide window rather than stretching into a letterbox.
 *
 * Two marks sit on the plate: a "Needs amount" chip when the row has no figure — the one
 * thing about this picture that is still unresolved — and, when the file cannot be read,
 * the tile from [PhotoPreview] with its retry.
 *
 * Tapping it opens the full-screen view ([PhotoZoom]) rather than doing nothing: a
 * receipt is a document, and the reason someone opens it is to read a line the app did
 * not read for them.
 */
@Composable
private fun Photograph(capture: com.ariadne.model.Capture, paper: Paper) {
    var zoomed by remember(capture.id) { mutableStateOf(false) }
    var attempt by remember(capture.id) { mutableStateOf(0) }
    val title = com.ariadne.model.MerchantName.receiptTitle(capture.merchant)
    val plateShape = RoundedCornerShape(Bone.RadiusMedium)
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .clip(plateShape)
                .background(paper.sunk)
                .border(Bone.Hairline, paper.edge, plateShape),
        ) {
            Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f)) {
                key(attempt) {
                    PhotoPreview(
                        photoPath = capture.photoPath,
                        caption = title,
                        paper = paper,
                        modifier = Modifier.fillMaxSize(),
                        onRetry = { attempt += 1 },
                    )
                }
                if (capture.photoPath.isNotBlank()) {
                    // The whole plate is the target; the label says what the tap does.
                    Box(
                        Modifier
                            .matchParentSize()
                            .tap("Open the photograph full screen") { zoomed = true },
                    )
                }
                val needsAmount = capture.amountMinor == null && !capture.markedNoAmount
                if (needsAmount) {
                    Box(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.TopStart) {
                        StatusTag("Needs amount", paper, tone = PillTone.Quiet, mark = DayMark.Open)
                    }
                }
            }
        }
        if (zoomed && capture.photoPath.isNotBlank()) {
            PhotoZoom(capture.photoPath, title, paper) { zoomed = false }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Fields(
    capture: com.ariadne.model.Capture,
    typedAmount: String,
    candidates: List<com.ariadne.model.AmountCandidate>,
    merchant: String,
    category: com.ariadne.model.Category?,
    typedNote: String,
    model: AppModel,
    paper: Paper,
    currency: CurrencyCode,
    tripCurrency: String?,
    keypad: Boolean,
    amountEditing: Boolean,
    onToggleAmount: () -> Unit,
    readOnly: Boolean = false,
) {
    // Named `state` on purpose in this file, but it shadows the page's AppUiState, so
    // anything from the page is passed in rather than read here.
    val state = capture
    Column(Modifier.fillMaxWidth()) {
        CaptureIntegrityControls(capture, model, paper, readOnly, attach = true)

        // ── the figure ──────────────────────────────────────────────────────────
        // The number is the page's subject, so it is set as type on the paper rather
        // than in a box: the symbol at about a third of the figure's size and in the
        // same face, so "8,000 ฿" reads as one amount and not as a label plus a number.
        // Tapping the figure opens the pad; the pencil beside it is the same promise in
        // a smaller voice, because an invisible tap target is not an affordance.
        Label("Amount", paper, color = paper.inkSoft)
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .tap("Edit the amount", enabled = !readOnly && !capture.hasUnconfirmedAmount) { onToggleAmount() },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Money(currency.symbol(), paper, color = paper.inkSoft, size = 22.sp)
            Spacer(Modifier.width(8.dp))
            Money(
                typedAmount.ifEmpty { "0" },
                paper,
                size = 42.sp,
                color = if (typedAmount.isEmpty()) paper.inkGhost else paper.ink,
            )
            if (!readOnly && !capture.hasUnconfirmedAmount) {
                Spacer(Modifier.width(10.dp))
                Icon(Glyph.Edit, paper, size = 15.dp, color = paper.inkFaint)
            }
        }
        if (!readOnly && !capture.hasUnconfirmedAmount) {
            Body(
                if (amountEditing) "Tap the figure again when you are done." else "Tap the figure to change it.",
                paper,
                color = paper.inkFaint,
                size = 12.sp,
                lineHeight = 17.sp,
            )
        }
        if (capture.state.isOpen && !readOnly) {
            Spacer(Modifier.height(10.dp))
            OcrAmountChoices(candidates, paper, model::chooseDetailAmountCandidate)
        }
        if (capture.hasUnconfirmedAmount && !readOnly) {
            val extractedAmount = com.ariadne.model.Money.parseOrNull(typedAmount, currency)?.formatWithSymbol(currency)
            if (extractedAmount != null) {
                Spacer(Modifier.height(10.dp))
                Body(
                    "Is it $extractedAmount?",
                    paper,
                    color = paper.inkSoft,
                    size = 15.sp,
                )
                Spacer(Modifier.height(8.dp))
                Action("Yes, save it", paper, { model.saveDetail() }, accent = true)
                Spacer(Modifier.height(8.dp))
                OutlineAction("No, let me enter it", paper, {
                    model.rejectDetailExtractedAmount()
                    if (!amountEditing) onToggleAmount()
                })
            }
        }
        Spacer(Modifier.height(18.dp))
        Rule(paper)
        Spacer(Modifier.height(10.dp))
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

        // ── the money ───────────────────────────────────────────────────────────
        PartHead("The money", paper)
        Spacer(Modifier.height(10.dp))
        CurrencyPicker(
            selected = currency.code,
            paper = paper,
            tripCurrency = tripCurrency,
            enabled = !readOnly,
        ) { code -> model.changeDetailCurrency(code) }
        Spacer(Modifier.height(24.dp))
        Label("Paid by", paper, color = paper.inkSoft)
        Spacer(Modifier.height(10.dp))
        PaidByChips(capture.paymentMethod, paper, enabled = !readOnly) {
            model.choosePayment(it, capture.id)
        }
        Spacer(Modifier.height(24.dp))
        Label("Reimbursable", paper, color = paper.inkSoft)
        Spacer(Modifier.height(10.dp))
        ReimbursableChips(capture.reimbursable, paper, enabled = !readOnly) {
            model.setReimbursable(capture.id, it)
        }

        // ── what it was ─────────────────────────────────────────────────────────
        Spacer(Modifier.height(24.dp))
        PartHead("What it was", paper)
        Spacer(Modifier.height(10.dp))
        // A claim, never a guess. Tap the same chip again to clear it.
        CategoryChips(category, paper, enabled = !readOnly) { model.chooseCategory(it) }
        Spacer(Modifier.height(8.dp))
        Body(
            "Optional. Nothing is ever sorted for you.",
            paper,
            color = paper.inkFaint,
            size = 12.sp,
            lineHeight = 17.sp,
        )

        // ── the words ───────────────────────────────────────────────────────────
        Spacer(Modifier.height(24.dp))
        PartHead("The words", paper)
        Spacer(Modifier.height(10.dp))
        LineField(
            label = "Where",
            value = merchant,
            placeholder = "the shop, if you want it named",
            paper = paper,
            enabled = !readOnly,
            onChange = model::editDetailMerchant,
        )
        Spacer(Modifier.height(20.dp))
        LineField(
            label = "Remember it by",
            value = typedNote,
            placeholder = "a line for later",
            paper = paper,
            enabled = !readOnly,
            onChange = model::editDetailNote,
        )

        Spacer(Modifier.height(28.dp))

        if (readOnly) {
            Body(
                "This trip is closed. The photograph and its figures stay exactly as they " +
                    "were; nothing new can be filed against a finished journey.",
                paper,
                color = paper.inkFaint,
                size = 12.sp,
                lineHeight = 18.sp,
            )
        } else {
            QuietAction("Leave it open", paper, { model.openRecord(capture.localDate) }, color = paper.inkSoft)
            // Deleting is the quietest thing on the page and the last thing on it: a
            // plain sentence, one line of text, no icon, and no red — there is no red
            // in this book (see `docs/DESIGN.md`).
            Spacer(Modifier.height(20.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                QuietAction(
                    "Delete this photograph",
                    paper,
                    { model.armEntryDeletion() },
                    color = paper.inkFaint,
                )
            }
        }
    }
}

/** A section heading inside the page: sans, semibold, 17sp — never a tracked eyebrow. */
@Composable
private fun PartHead(text: String, paper: Paper) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        RowTitle(text, paper, size = 17.sp, modifier = Modifier.weight(1f))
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
    enabled: Boolean = true,
    keyboardType: androidx.compose.ui.text.input.KeyboardType = androidx.compose.ui.text.input.KeyboardType.Text,
    textSize: androidx.compose.ui.unit.TextUnit = 19.sp,
    singleLine: Boolean = true,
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
            // Placeholder, printed value and typed value are the same type at the same
            // weight, so opening a field does not reshuffle the line: the word the
            // person wrote stays where their eye left it, in the same shape.
            if (value.isEmpty()) {
                Body(placeholder, paper, color = paper.inkFaint, size = textSize)
            }
            // A closed trip's fields are printed, not typed: the same type in the
            // same place, without a cursor, because a cursor promises a change.
            if (!enabled) {
                if (value.isNotEmpty()) {
                    Body(value, paper, color = paper.inkMid, size = textSize)
                }
            } else BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = singleLine,
                minLines = if (singleLine) 1 else 3,
                maxLines = if (singleLine) 1 else 6,
                textStyle = TextStyle(
                    // One face for a line of typed text: a field the person is about
                    // to edit should not change shape when they open it. The serif is
                    // for a masthead that is read, not for a line that is written.
                    fontFamily = Bone.Sans,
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
