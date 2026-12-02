package com.ariadne.app.ui.pages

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
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.ariadne.design.Numeral
import com.ariadne.design.OutlineAction
import com.ariadne.design.Paper
import com.ariadne.design.QuietAction
import com.ariadne.design.RuledKeypad
import com.ariadne.design.Rule
import com.ariadne.design.Title
import com.ariadne.model.Capture
import com.ariadne.model.DaySummary
import com.ariadne.model.CurrencyCode
import com.ariadne.model.Money
import com.ariadne.model.symbol

/**
 * Page 5 — Close day.
 *
 * The ritual. One card at a time, photographed plate above, one figure below,
 * two actions underneath. On a wide screen the plate gets the left page and the
 * triage gets the right, like a spread; on a phone it is one column and the
 * keypad is a grid of hairlines.
 *
 * Nothing here warns, scolds, or suggests a target. The only judgement on the
 * page is the total, and it is just a number.
 */
@Composable
public fun CloseDayPage(
    state: AppUiState,
    model: AppModel,
    paper: Paper,
    wide: Boolean,
) {
    val t = language()
    if (state.reconcilePreview != null) {
        BatchReconciliationPage(state.reconcilePreview, model, paper, wide)
        return
    }
    val capture = state.current.takeUnless { state.trip?.isClosed == true }
    val day = (state.route as? Route.CloseDay)?.day
    // Read here, once, and passed down as values. Everything below is boxed on
    // its own keys, so a keypress recomposes the amount and nothing else.
    val typed = state.amountInput

    Column(
        Modifier
            .fillMaxSize()
            // Closing the day is the one page that is not a "record of something" — it
            // is a calm commit — so it gets the sunk ground, the same warm
            // paper the table headers read on.
            .background(if (paper.isNight) paper.bg else paper.sunk)
            .padding(horizontal = if (wide) 56.dp else Bone.Margin, vertical = 22.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Title(t.text(AppTextKey.DayCloseDay), paper, size = if (wide) 40.sp else 30.sp, italic = true)
                Spacer(Modifier.height(4.dp))
                Label(
                    day?.localizedShortDate() ?: t.text(AppTextKey.RailToday),
                    paper,
                    color = paper.inkFaint,
                    size = 10.sp,
                    tracking = 0.4.sp,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Label(t.text(AppTextKey.TripSpent), paper, color = paper.inkFaint, size = 9.sp, tracking = 0.6.sp)
                Spacer(Modifier.height(3.dp))
                Numeral(
                    Money.ofMinor(state.dayTotalMinor).formatWithSymbol(CurrencyCode.of(state.dayCurrency)),
                    paper,
                    size = 19.sp,
                )
            }
        }

        if (state.trip?.isClosed == false) QuietAction(t.text(AppTextKey.DayReconcilePreview), paper, { model.previewDayReconciliation() })
        Spacer(Modifier.height(20.dp))

        if (capture == null) {
            DaySummaryPanel(state, paper, model, day, closedTrip = state.trip?.isClosed == true)
            return@Column
        }

        if (wide) {
            Row(
                Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(44.dp),
            ) {
                // The plate takes the space that is left, not a fixed ratio: a 4:5
                // box in a weighted row overran the viewport on a laptop.
                Column(Modifier.weight(1.05f)) {
                    Box(Modifier.weight(1f)) {
                        PhotographOf(capture, paper, Modifier.fillMaxSize())
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Label(
                            t.text(AppTextKey.DayPlateOf, "index" to (state.stackIndex + 1), "count" to state.stack.size),
                            paper,
                            color = paper.inkFaint,
                            size = 9.sp,
                            tracking = 1.4.sp,
                        )
                        Spacer(Modifier.weight(1f))
                        QuietAction(t.text(AppTextKey.DayEarlier), paper, { model.previous() }, color = paper.inkFaint)
                        Spacer(Modifier.width(16.dp))
                        QuietAction(t.text(AppTextKey.DayLater), paper, { model.next() }, color = paper.inkFaint)
                    }
                }
                Column(Modifier.weight(1f)) {
                    // Boxing on the card, not on the state: the whole of the
                    // right-hand column only has to recompose when the card
                    // changes. The amount it holds is boxed again further down.
                    val card = state.current
                    val typedIn = state.amountInput
                    key(card?.id, card?.amountMinor, card?.markedNoAmount, card?.currency) {
                        Triage(state, model, paper, capture, wide = true, typed = typedIn)
                    }
                }
            }
        } else {
            // Phone: the plate, the merchant and the typed amount stay put; the
            // keypad is pinned to the bottom edge so a number is always one tap
            // away, and the ritual never needs a scroll to finish a card.
            Column(Modifier.fillMaxWidth().weight(1f)) {
                // The photograph is the thing being read, so it does not scroll.
                //
                // It used to live in a scrolling column above a pinned keypad, and
                // the moment the amount was typed the receipt it came from was
                // gone — the one screen where you need to look at the paper showed
                // a keypad and a number with nothing behind them. Now the plate
                // takes whatever space the pinned parts below do not need, and at
                // 200% text it gets smaller instead of leaving the screen.
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    // The same plate as everywhere else: 1:1. A 16:9 crop here
                    // made the triage card look like a different app.
                    PhotographOf(capture, paper, Modifier.fillMaxSize())
                }
                Spacer(Modifier.height(12.dp))
                CaptureIntegrityControls(capture, model, paper)
                Header(state, model, paper, capture)
                Spacer(Modifier.height(10.dp))
                Amount(typed, state.amountInputCurrency?.code ?: capture.currency?.code ?: state.dayCurrency, paper)
                OcrAmountChoices(state.ocrCandidates[capture.id].orEmpty(), paper, model::chooseCurrentAmountCandidate)
                Spacer(Modifier.height(12.dp))
                // The decision never scrolls away: two taps finish a card, so both
                // taps have to be on screen at the same time as the number.
                Decisions(state, model, paper, wide = false)
                if (!capture.hasUnconfirmedAmount) {
                    RuledKeypad(
                        paper = paper,
                        onDigit = { model.typeAmount(it) },
                        onBackspace = { model.backspace() },
                    )
                }
            }
        }
    }
}

@Composable
private fun Triage(
    state: AppUiState,
    model: AppModel,
    paper: Paper,
    capture: Capture,
    wide: Boolean = false,
    typed: String = "",
) {
    Column(Modifier.fillMaxWidth()) {
        CaptureIntegrityControls(capture, model, paper)
        Header(state, model, paper, capture)
        Spacer(Modifier.height(18.dp))
        Rule(paper)
        Spacer(Modifier.height(18.dp))
        key(typed) { Amount(typed, state.amountInputCurrency?.code ?: capture.currency?.code ?: state.dayCurrency, paper) }
        OcrAmountChoices(state.ocrCandidates[capture.id].orEmpty(), paper, model::chooseCurrentAmountCandidate)
        Spacer(Modifier.height(18.dp))
        Rule(paper)
        Spacer(Modifier.height(20.dp))
        // Decisions reads only two facts: which card, and whether anything has
        // been typed. Keying on those keeps the buttons still under a keystroke.
        key(state.current?.id, typed.isEmpty(), state.stackIndex, state.stack.size) {
            Decisions(state, model, paper, wide = true, typed = typed)
        }
    }
}

/** Merchant, currency and the claim about where the figure came from. */
@Composable
private fun Header(state: AppUiState, model: AppModel, paper: Paper, capture: Capture) {
    val t = language()
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Title(model.titleOf(capture), paper, size = 24.sp)
                Spacer(Modifier.height(6.dp))
                Label(
                    when {
                        capture.markedNoAmount -> t.text(AppTextKey.DayKeptNoAmount)
                        capture.amountMinor == null -> t.text(AppTextKey.DayNothingRead)
                        else -> t.text(AppTextKey.DayReadFromPhoto)
                    },
                    paper,
                    color = paper.inkFaint,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Label(state.amountInputCurrency?.code ?: capture.currency?.code ?: state.dayCurrency, paper, color = paper.inkFaint)
                Spacer(Modifier.height(6.dp))
                // Opens the full sheet for this one photograph: currency, category,
                // a note. The ritual still ends in two taps if you never come here.
                QuietAction(t.text(AppTextKey.SettingsEdit), paper, { model.openDetail(capture.id) }, color = paper.inkSoft)
            }
        }

    }
}

/** The amount: the largest thing on the page, monospace, tabular. */
@Composable
private fun Amount(amountInput: String, dayCurrency: String, paper: Paper) {
    val t = language()
    Column(Modifier.fillMaxWidth()) {
        Label(t.text(AppTextKey.AddAmount), paper, color = paper.inkSoft)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Numeral(
                CurrencyCode.of(dayCurrency).symbol(),
                paper,
                color = paper.inkSoft,
                size = 20.sp,
            )
            Spacer(Modifier.width(8.dp))
            Numeral(
                amountInput.ifEmpty { "0" },
                paper,
                size = 44.sp,
                weight = androidx.compose.ui.text.font.FontWeight.Medium,
            )
        }
    }
}

/**
 * The two taps. Confirm is the page's single blue element; keeping a photograph
 * without a price is deliberately just as reachable, because a record that only
 * holds priced things is a spreadsheet.
 */
@Composable
private fun Decisions(
    state: AppUiState,
    model: AppModel,
    paper: Paper,
    wide: Boolean,
    typed: String = "",
) {
    val t = language()
    // A picked alternative is still a draft; bulk-save must not silently use the old OCR winner.
    val readyCount = if (state.amountInputCurrency != null) 0 else state.stack.count { model.isReadyToConfirm(it) }
    val extractedAmount = state.current
        ?.takeIf(Capture::hasUnconfirmedAmount)
        ?.let { capture ->
            val currency = state.amountInputCurrency ?: capture.currency ?: CurrencyCode.of(state.dayCurrency)
            Money.parseOrNull(typed, currency)?.formatWithSymbol(currency)
        }
    Column(Modifier.fillMaxWidth()) {
        if (extractedAmount != null) {
            Body(
                t.text(AppTextKey.DayIsItAmount, "amount" to extractedAmount),
                paper,
                serif = true,
                color = paper.inkSoft,
                size = 16.sp,
            )
            Spacer(Modifier.height(10.dp))
        }
        if (wide) {
            if (extractedAmount != null) {
                Action(t.text(AppTextKey.DayYesSaveIt), paper, { model.confirmCurrent() }, accent = true)
                Spacer(Modifier.height(8.dp))
                OutlineAction(t.text(AppTextKey.DayNoLetMeEnter), paper, { model.rejectCurrentExtractedAmount() })
            } else {
                Action(t.text(AppTextKey.DayConfirm), paper, { model.confirmCurrent() }, accent = true)
            }
            if (readyCount > 1) {
                Spacer(Modifier.height(8.dp))
                OutlineAction(
                    t.text(AppTextKey.DayConfirmReady, "count" to readyCount),
                    paper,
                    { model.confirmReadyInStack() },
                )
                Spacer(Modifier.height(4.dp))
                Body(
                    t.text(AppTextKey.DayConfirmReadyNote),
                    paper,
                    color = paper.inkFaint,
                    size = 11.sp,
                    lineHeight = 16.sp,
                )
            }
            Spacer(Modifier.height(6.dp))
            QuietAction(
                t.text(if (state.current?.amountMinor == null && typed.isEmpty()) AppTextKey.DayKeepWithoutAmount else AppTextKey.DayNoAmount),
                paper,
                { model.confirmCurrent(noAmount = true) },
            )
            if (state.stack.size > 1) {
                Spacer(Modifier.height(6.dp))
                OutlineAction(
                    t.text(AppTextKey.DayConfirmRestNoAmount),
                    paper,
                    { model.confirmRestAsNoAmount() },
                )
            }
            Spacer(Modifier.height(18.dp))
            Rule(paper)
            Spacer(Modifier.height(12.dp))
            // The only blue thing on the page is Confirm. Closing the day is how you
            // leave, not a second decision competing with the first — so it is a
            // hairline bar, and the caption under it says what it costs you.
            OutlineAction(
                t.text(AppTextKey.DayCloseTheDay),
                paper,
                { model.closeDay((state.route as? Route.CloseDay)?.day) },
            )
            Spacer(Modifier.height(9.dp))
            Body(
                t.text(AppTextKey.DayClosingNote),
                paper,
                color = paper.inkFaint,
                size = 11.sp,
                lineHeight = 16.sp,
            )
        } else {
            if (readyCount > 1) {
                OutlineAction(
                    t.text(AppTextKey.DayConfirmReady, "count" to readyCount),
                    paper,
                    { model.confirmReadyInStack() },
                )
                Spacer(Modifier.height(8.dp))
            }
            // Stacked, not side by side. Two bars in half a measure fit at 100%
            // text and clip at 200%, and the phone is where 200% actually happens:
            // the blue decision comes first, the way out of it under it.
            if (extractedAmount != null) {
                Action(t.text(AppTextKey.DayYesSave), paper, { model.confirmCurrent() }, accent = true)
                Spacer(Modifier.height(8.dp))
                OutlineAction(
                    t.text(AppTextKey.DayNoEnterIt),
                    paper,
                    { model.rejectCurrentExtractedAmount() },
                )
            } else {
                Action(t.text(AppTextKey.DayConfirm), paper, { model.confirmCurrent() }, accent = true)
                Spacer(Modifier.height(8.dp))
                OutlineAction(
                    t.text(AppTextKey.DayNoAmount),
                    paper,
                    { model.confirmCurrent(noAmount = true) },
                )
            }
            if (state.stack.size > 1) {
                Spacer(Modifier.height(8.dp))
                OutlineAction(
                    t.text(AppTextKey.DayConfirmRestNoAmount),
                    paper,
                    { model.confirmRestAsNoAmount() },
                )
            }
            Spacer(Modifier.height(4.dp))
            // A column rather than the ends of one line: at 200% "3 of 5" and
            // "Next photograph" do not both fit across a phone, and a footer that
            // reflows is better than a footer that truncates.
            Column(Modifier.fillMaxWidth()) {
                QuietAction(
                    t.text(AppTextKey.TripOf, "part" to (state.stackIndex + 1), "whole" to state.stack.size),
                    paper,
                    { model.previous() },
                    color = paper.inkFaint,
                )
                QuietAction(
                    t.text(if (state.remaining > 1) AppTextKey.DayNextPhotograph else AppTextKey.DayCloseTheDay),
                    paper,
                    {
                        if (state.remaining > 1) {
                            model.next()
                        } else {
                            model.closeDay((state.route as? Route.CloseDay)?.day)
                        }
                    },
                    color = paper.inkSoft,
                )
            }
        }
    }
}

@Composable
private fun PhotographOf(capture: Capture, paper: Paper, modifier: Modifier) {
    Box(modifier.border(Bone.Hairline, paper.edge)) {
        PhotoPreview(
            photoPath = capture.photoPath,
            caption = com.ariadne.model.MerchantName.receiptTitle(capture.merchant),
            paper = paper,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun DaySummaryPanel(
    state: AppUiState,
    paper: Paper,
    model: AppModel,
    day: com.ariadne.model.LocalDay?,
    closedTrip: Boolean,
) {
    val t = language()
    val summary = DaySummary.of(state.dayCaptures)
    val currency = CurrencyCode.of(state.dayCurrency)
    Column(Modifier.fillMaxWidth().padding(top = 26.dp)) {
        Title(
            if (summary.pending == 0) t.text(AppTextKey.DayNothingLeftToSettle) else t.text(AppTextKey.DayLeftToSettle, "count" to summary.pending),
            paper,
            size = 26.sp,
            italic = true,
        )
        Spacer(Modifier.height(14.dp))

        // The day as a summary rather than a sentence: what it came to, what it
        // holds, and what it still owes. This is the screen after the last card,
        // and it is the receipt for the whole day.
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Numeral(
                Money.ofMinor(state.dayTotalMinor).formatWithSymbol(currency),
                paper,
                size = 34.sp,
            )
            Spacer(Modifier.width(10.dp))
            Label(
                t.text(AppTextKey.DayOn, "date" to day?.localizedShortDate()?.orEmpty()),
                paper,
                color = paper.inkFaint,
                size = 10.sp,
                tracking = 0.4.sp,
            )
        }
        Spacer(Modifier.height(4.dp))
        ConversionNote(state.dayRateDates, state.dayUnconverted, paper)

        Spacer(Modifier.height(14.dp))
        Rule(paper)
        SummaryRow(t.text(AppTextKey.DayPhotographs), "${summary.total}", paper)
        Rule(paper)
        SummaryRow(t.text(AppTextKey.DayConfirmed), "${summary.confirmed + summary.inRecord}", paper)
        Rule(paper)
        SummaryRow(t.text(AppTextKey.DayNoAmount), "${summary.noAmount}", paper)
        Rule(paper)
        SummaryRow(t.text(AppTextKey.DayStillOpen), "${summary.pending}", paper)
        Rule(paper)

        Spacer(Modifier.height(22.dp))
        if (closedTrip) {
            Body(
                t.text(AppTextKey.DayTripClosedNoDay),
                paper,
                color = paper.inkFaint,
                size = 12.sp,
            )
            Spacer(Modifier.height(12.dp))
            QuietAction(t.text(AppTextKey.DayBackToDay), paper, { model.openRecord(day) })
        } else {
            Action(t.text(AppTextKey.DayCloseTheDay), paper, { model.closeDay(day) }, accent = true)
            Spacer(Modifier.height(10.dp))
            QuietAction(t.text(AppTextKey.DayBackToDay), paper, { model.openRecord(day) })
        }
        // The bar is hidden on this page, so the last action needs its own room
        // rather than a spacer sized for a bar that is not there.
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun SummaryRow(label: String, value: String, paper: Paper) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label(label, paper, color = paper.inkSoft, size = 11.sp, tracking = 0.4.sp)
        Spacer(Modifier.weight(1f))
        Numeral(value, paper, size = 15.sp)
    }
}
