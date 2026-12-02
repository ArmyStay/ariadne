package com.ariadne.app.ui.pages

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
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
import com.ariadne.design.Label
import com.ariadne.design.Paper
import com.ariadne.design.QuietAction
import com.ariadne.design.ReceiptCard
import com.ariadne.design.ReceiptHeadLine
import com.ariadne.design.Rule
import com.ariadne.design.Title
import com.ariadne.design.nestedCornerRadius
import com.ariadne.model.Capture
import com.ariadne.model.CurrencyCode
import com.ariadne.model.EntryStatus
import com.ariadne.model.Money
import com.ariadne.model.SpokenExpense
import com.ariadne.model.SpokenAmount
import com.ariadne.model.entryStatus
import com.ariadne.design.tap

/**
 * The photograph you have just kept.
 *
 * This surface has one job and it is not data entry: it says *the picture is safe,
 * the amount can wait*, and it offers the two things a thumb might want — keep it,
 * or go and fill it in. The old version of this page said that in small type over a
 * sheet that covered its own photograph; the photograph was a 16 % sliver at the top
 * of the screen and the rest of the sheet was empty.
 *
 * So the picture is the page now. It lies on a torn-off receipt card — the same
 * mark a shop makes when it tears a bill off the roll — under a head that prints
 * `RECEIPT` on the left and the time on the right, and the state of the entry is
 * worn in the corner of the masthead as a pill, exactly where the reference puts it.
 * Under the card, three lines: that it was kept, what still has to happen, and
 * where that happens. Then the two answers, pinned where a thumb is.
 *
 * Nothing here is a Material sheet. The card is paper with a hairline and a cut
 * foot; the primary action is an ink block with a 14 dp corner, because the
 * reference draws that button round and it is the only round control in the book.
 */
@Composable
public fun FramePage(
    state: AppUiState,
    model: AppModel,
    paper: Paper,
    wide: Boolean,
    captureId: String,
) {
    val t = language()
    val capture = state.dayCapturesAll.values.flatten().firstOrNull { it.id == captureId }
        ?: state.detail?.takeIf { it.id == captureId }
        ?: state.stack.firstOrNull { it.id == captureId }

    if (capture == null) {
        // A route can outlive its row (the photograph was deleted from another
        // page). Say so plainly and give the way out; never a blank screen.
        Column(Modifier.fillMaxSize().background(paper.bg).padding(Bone.Margin)) {
            Title(t.text(AppTextKey.FrameNotHere), paper, size = 24.sp, italic = true)
            Spacer(Modifier.height(16.dp))
            Action(t.text(AppTextKey.FrameBackToToday), paper, { model.go(Route.Home) }, accent = true)
        }
        return
    }

    val status = capture.entryStatus
    // The amount the machine read, offered and never typed in. It is named in the
    // currency on the receipt, not in the trip's.
    val found = capture.amountMinor
        ?.takeIf { status == EntryStatus.HasAmount }
        ?.let { Money.ofMinor(it).formatWithSymbol(capture.currency ?: CurrencyCode.of("INR")) }

    val headline = when {
        found != null -> t.text(AppTextKey.FrameFound, "amount" to found)
        status == EntryStatus.Confirmed -> t.text(AppTextKey.FrameConfirmed)
        status == EntryStatus.NoAmount -> t.text(AppTextKey.FrameKeptNoAmount)
        status == EntryStatus.InRecord -> t.text(AppTextKey.FrameInRecord)
        else -> t.text(AppTextKey.FrameNoAmountNeeded)
    }
    val subline = when {
        found != null -> t.text(AppTextKey.FrameConfirmAtCloseDay)
        status == EntryStatus.Confirmed -> t.text(AppTextKey.FrameAlreadyCounted)
        status == EntryStatus.NoAmount -> t.text(AppTextKey.FrameStaysAsIs)
        status == EntryStatus.InRecord -> t.text(AppTextKey.FrameDayClosed)
        else -> t.text(AppTextKey.FrameFinishAtCloseDay)
    }

    // The amount, said out loud. Offered only where the platform has a recogniser and
    // the entry is still open, and never guessed: a sentence that is not a figure is
    // simply not a figure.
    val voice = LocalVoiceEntry.current
    androidx.compose.runtime.DisposableEffect(voice, capture.id) {
        onDispose { voice?.cancel() }
    }
    var listening by remember { mutableStateOf(false) }
    var voicePhase by remember { mutableStateOf(VoiceEntryPhase.PREPARING) }
    var pendingSpokenAmount by remember(capture.id) { mutableStateOf<SpokenAmount?>(null) }
    var voiceError by remember { mutableStateOf<String?>(null) }
    val say: () -> Unit = {
        val entry = voice
        if (entry != null && !listening) {
            listening = true
            voiceError = null
            entry.listen(onPhaseChanged = { voicePhase = it }) { heard ->
                listening = false
                if (heard.isNullOrBlank()) {
                    // Null is also an explicit Cancel result from the platform UI.
                    // Do not scold somebody for cancelling; they can simply retry.
                    voiceError = null
                } else {
                    pendingSpokenAmount = SpokenExpense.parse(
                        heard,
                        capture.currency ?: state.trip?.baseCurrency,
                    )
                    if (pendingSpokenAmount == null) {
                        voiceError = "I couldn't find a price in that. Try saying the amount, such as ‘twelve fifty’."
                    }
                }
            }
        }
    }
    val confirmSpoken: () -> Unit = {
        pendingSpokenAmount?.let { model.hearAmount(it.minor, it.currency) }
        pendingSpokenAmount = null
    }
    val editSpoken: () -> Unit = {
        pendingSpokenAmount = null
        model.openFrame(capture.id)
    }

    Box(Modifier.fillMaxSize().background(paper.bg), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = if (wide) 1180.dp else Dp.Unspecified).fillMaxSize()) {
            SheetHead(
                title = model.titleOf(capture).substringBefore(" · "),
                status = status.label,
                paper = paper,
            ) { model.keepFrameForLater() }

            Rule(paper, Modifier.padding(horizontal = Bone.Margin), color = paper.edgeStrong)

            if (wide) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 56.dp, vertical = 26.dp),
                    horizontalArrangement = Arrangement.spacedBy(44.dp),
                ) {
                    Box(Modifier.weight(1.05f)) {
                        PhotoCard(capture, model, paper, photoHeight = 520.dp)
                    }
                    Column(
                        Modifier.weight(1f),
                    ) {
                        SheetReadout(headline, subline, paper)
                        Spacer(Modifier.height(30.dp))
                        SheetActions(
                            status = status,
                            paper = paper,
                            onKeep = { model.keepFrameForLater() },
                            onOpen = { model.openFrame(capture.id) },
                            onSay = say,
                            listening = listening,
                            voicePhase = voicePhase,
                            pendingAmount = pendingSpokenAmount,
                            voiceError = voiceError,
                            onConfirmAmount = confirmSpoken,
                            onEditAmount = editSpoken,
                            voiceAvailable = voice?.available == true,
                        )
                    }
                }
            } else {
                // Nothing scrolls and nothing overlaps. The card is given whatever height
                // is left between the head and the two answers, and the photograph inside
                // it takes what the card's own head leaves: on a phone that is the
                // largest picture the page can hold, on a small window it shrinks rather
                // than pushing the amount off the bottom.
                Spacer(Modifier.height(18.dp))
                PhotoCard(
                    capture = capture,
                    model = model,
                    paper = paper,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = Bone.Margin),
                )
                Spacer(Modifier.height(20.dp))
                Column(Modifier.fillMaxWidth().padding(horizontal = Bone.Margin)) {
                    SheetReadout(headline, subline, paper)
                    Spacer(Modifier.height(22.dp))
                    SheetActions(
                        status = status,
                        paper = paper,
                        onKeep = { model.keepFrameForLater() },
                        onOpen = { model.openFrame(capture.id) },
                        onSay = say,
                        listening = listening,
                        voicePhase = voicePhase,
                        pendingAmount = pendingSpokenAmount,
                        voiceError = voiceError,
                        onConfirmAmount = confirmSpoken,
                        onEditAmount = editSpoken,
                        voiceAvailable = voice?.available == true,
                    )
                    Spacer(Modifier.height(18.dp))
                }
            }
        }
    }
}

/**
 * The head of the page: the way back, what this is called, and what it still owes.
 *
 * The title is the merchant's name when the recogniser found one and `Receipt`
 * when it did not — the same rule as everywhere else in the app, minus the time,
 * which the card prints for itself.
 */
@Composable
private fun SheetHead(
    title: String,
    status: String,
    paper: Paper,
    onBack: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = Bone.Margin - 10.dp, end = Bone.Margin, top = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Back keeps the photograph. Putting it away is not the same as throwing
        // it away, and this app has no button for the second thing.
        SheetBack(paper, onBack)
        Spacer(Modifier.width(2.dp))
        Title(title, paper, size = 24.sp, lineHeight = 28.sp)
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.width(10.dp))
        StatusPill(status, paper)
    }
}

/** The entry's state, worn as a hairline pill rather than announced in a sentence. */
@Composable
private fun StatusPill(text: String, paper: Paper) {
    Box(
        Modifier
            .border(Bone.Hairline, paper.ink, CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Label(text, paper, color = paper.ink, size = 9.sp, tracking = 1.2.sp)
    }
}

/**
 * The photograph, on the card.
 *
 * The card's head prints the word and the time the way a bill does; the picture
 * fills everything under it. This is the block that was missing: the image used to
 * be a strip behind a sheet that covered it.
 */
@Composable
private fun PhotoCard(
    capture: Capture,
    model: AppModel,
    paper: Paper,
    modifier: Modifier = Modifier,
    photoHeight: Dp? = null,
) {
    val t = language()
    ReceiptCard(paper, modifier) {
        ReceiptHeadLine(
            left = t.text(AppTextKey.FrameReceipt),
            paper = paper,
            right = model.clockTimeOf(capture.createdAt),
        )
        Spacer(Modifier.height(14.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .then(if (photoHeight != null) Modifier.height(photoHeight) else Modifier.weight(1f))
                .background(paper.sunk),
        ) {
            PhotoPreview(
                photoPath = capture.photoPath,
                caption = model.titleOf(capture),
                paper = paper,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** What was kept, what is still owed, and where it is owed. */
@Composable
private fun SheetReadout(headline: String, subline: String, paper: Paper) {
    val t = language()
    // A compact status module, visually separate from the photograph and the
    // decisions below. The inset rail makes the reassurance feel like a receipt
    // annotation rather than another headline competing with the image.
    val outerRadius = 14.dp
    val verticalInset = 12.dp
    val barRadius = nestedCornerRadius(outerRadius, verticalInset, minRadius = 1.5.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .background(paper.raised, RoundedCornerShape(outerRadius))
            .border(Bone.Hairline, paper.edge, RoundedCornerShape(outerRadius))
            .padding(horizontal = 16.dp, vertical = verticalInset),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(3.dp)
                .height(42.dp)
                .background(paper.inkGhost, RoundedCornerShape(barRadius)),
        )
        Spacer(Modifier.width(13.dp))
        Column {
            Label(t.text(AppTextKey.FramePhotographKept), paper, color = paper.inkGhost, size = 8.sp, tracking = 1.1.sp)
            Spacer(Modifier.height(4.dp))
            Title(headline, paper, size = 20.sp, lineHeight = 25.sp)
            Spacer(Modifier.height(2.dp))
            Body(subline, paper, serif = true, color = paper.inkSoft, size = 13.sp, lineHeight = 18.sp)
        }
    }
}

/**
 * The two answers: keep the photograph for Close Day, or open the full editor.
 *
 * Pinned to the foot in both layouts, and in that order — the safe answer first,
 * the one that asks more of you second and quieter.
 */
@Composable
private fun SheetActions(
    status: EntryStatus,
    paper: Paper,
    onKeep: () -> Unit,
    onOpen: () -> Unit,
    onSay: () -> Unit,
    listening: Boolean,
    voicePhase: VoiceEntryPhase,
    pendingAmount: SpokenAmount?,
    voiceError: String?,
    onConfirmAmount: () -> Unit,
    onEditAmount: () -> Unit,
    voiceAvailable: Boolean,
) {
    val t = language()
    Action(
        if (status.isResolved) t.text(AppTextKey.LabelDone) else t.text(AppTextKey.FrameKeepForLater),
        paper,
        onKeep,
        fill = false,
        corner = 14.dp,
    )
    Spacer(Modifier.height(10.dp))
    QuietAction(t.text(AppTextKey.FrameOpenEditor), paper, onOpen, color = paper.inkSoft)
    if (pendingAmount != null) {
        Spacer(Modifier.height(12.dp))
        VoicePriceReview(pendingAmount, paper, onConfirmAmount, onEditAmount)
    }
    if (voiceError != null) {
        Spacer(Modifier.height(8.dp))
        Body(voiceError, paper, color = paper.inkSoft, size = 11.sp, lineHeight = 16.sp)
    }
    // The microphone, where one exists and the entry is still open: the figure can be
    // said now, at the shop, or left for Close Day. It is a drawn button rather than
    // a line of underlined type, because it is the one action here you take without
    // looking at the screen.
    if (!status.isResolved) {
        Spacer(Modifier.height(10.dp))
        MicAction(
            paper,
            listening = listening,
            enabled = voiceAvailable && !listening,
            onClick = onSay,
        )
        if (listening) {
            Spacer(Modifier.height(8.dp))
            VoiceActivity(voicePhase, paper)
        }
    }
}

@Composable
private fun VoicePriceReview(
    amount: SpokenAmount,
    paper: Paper,
    onConfirm: () -> Unit,
    onEdit: () -> Unit,
) {
    val t = language()
    val code = amount.currency ?: CurrencyCode.of("INR")
    val outerRadius = 18.dp
    val inset = 14.dp
    val shape = RoundedCornerShape(outerRadius)
    Column(
        Modifier.fillMaxWidth()
            .clip(shape)
            .background(paper.blueWash, shape)
            .border(Bone.Hairline, paper.blueEdge, shape)
            .padding(inset),
    ) {
        Label(t.text(AppTextKey.FramePriceHeard), paper, color = paper.blue, size = 8.5.sp, tracking = 1.4.sp)
        Spacer(Modifier.height(4.dp))
        Title(Money.ofMinor(amount.minor).formatWithSymbol(code), paper, size = 25.sp)
        Spacer(Modifier.height(3.dp))
        Body(t.text(AppTextKey.FrameIsThisTheAmount),
            paper, color = paper.inkSoft, size = 11.sp, lineHeight = 16.sp)
        Spacer(Modifier.height(10.dp))
        Action(t.text(AppTextKey.FrameUseThisPrice), paper, onConfirm, accent = true, corner = nestedCornerRadius(outerRadius, inset))
        Spacer(Modifier.height(4.dp))
        QuietAction(t.text(AppTextKey.FrameNoEditIt), paper, onEdit, color = paper.inkSoft)
    }
}

// ── small parts ────────────────────────────────────────────────────────────────

/** The way back out of the sheet, drawn rather than lettered. */
@Composable
private fun SheetBack(paper: Paper, onClick: () -> Unit) {
    val t = language()
    Box(
        Modifier
            .size(44.dp)
            .semantics { contentDescription = t.text(AppTextKey.Back) }
            .tap(t.text(AppTextKey.FrameGoBackOnePage)) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(15.dp)) {
            val w = this.size.width
            val h = this.size.height
            drawLine(paper.ink, Offset(w * 0.78f, h * 0.06f), Offset(w * 0.22f, h * 0.5f), 1.7f)
            drawLine(paper.ink, Offset(w * 0.22f, h * 0.5f), Offset(w * 0.78f, h * 0.94f), 1.7f)
        }
    }
}
