package com.ariadne.app.ui.pages

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntSize
import androidx.compose.ui.unit.sp
import com.ariadne.app.AppModel
import com.ariadne.app.AppTextKey
import com.ariadne.app.AppUiState
import com.ariadne.app.categoryKey
import com.ariadne.app.displayTitle
import com.ariadne.app.language
import com.ariadne.app.paymentMethodKey
import com.ariadne.app.Route
import com.ariadne.app.registerDates
import com.ariadne.design.Action
import com.ariadne.design.Body
import com.ariadne.design.Bone
import com.ariadne.design.FigureRow
import com.ariadne.design.Leaf
import com.ariadne.design.Label
import com.ariadne.design.Numeral
import com.ariadne.design.OutlineAction
import com.ariadne.design.Paper
import com.ariadne.design.QuietAction
import com.ariadne.design.RailFigure
import com.ariadne.design.Rule
import com.ariadne.design.ScrollingMargin
import com.ariadne.design.SectionBreak
import com.ariadne.design.Tick
import com.ariadne.design.Title
import com.ariadne.fx.TripSummary
import com.ariadne.model.LocalDay
import com.ariadne.model.Money
import com.ariadne.model.PaymentMethod
import com.ariadne.model.Trip
import com.ariadne.model.TripPhase
import com.ariadne.model.reviewBusinessExpenses
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** The audit trail's kind, as the store writes it: a TripEvent name, or DELETED. */
private fun recordKindKey(kind: String): AppTextKey? = when (kind) {
    "BEGIN_CLOSE" -> AppTextKey.AuditBeginClose
    "FINISH_SETTLED" -> AppTextKey.AuditFinishSettled
    "FINISH_UNSETTLED" -> AppTextKey.AuditFinishUnsettled
    "CANCEL_CLOSE" -> AppTextKey.AuditCancelClose
    "REOPEN" -> AppTextKey.AuditReopen
    "DELETED" -> AppTextKey.AuditDeleted
    else -> null
}

/** Static, printable editorial keepsake. All amounts belong to yours; theirs is a separate quotation. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
public fun TripCardPage(state: AppUiState, model: AppModel, paper: Paper, wide: Boolean) {
    val t = language()
    val trip = state.trip ?: return
    val summary = state.tripSummary ?: return
    val exporter = LocalTripCardImageExporter.current
    val textExporter = LocalDataArchiveExporter.current
    val cardLayer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    var exporting by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var reopenReason by remember(trip.id) { mutableStateOf("") }
    val today = state.today ?: trip.endDate
    fun money(minor: Long) = Money.ofMinor(minor).formatWithSymbol(trip.baseCurrency)

    ScrollingMargin(paper, wide, margin = if (wide) 72.dp else 20.dp, vertical = 24.dp, ground = paper.tripGround) { _ ->
        Label(
            when {
                trip.isClosed -> t.text(AppTextKey.CardClosedKeepsake)
                trip.phase == TripPhase.CLOSING -> t.text(AppTextKey.CardClosingRitual)
                else -> t.text(AppTextKey.CardLiveRecord)
            },
            paper,
            color = paper.blue,
            size = 9.sp,
            tracking = 1.8.sp,
        )
        Spacer(Modifier.height(10.dp))
        Title(
            when {
                trip.phase == TripPhase.CLOSING -> t.text(AppTextKey.CardCloseTheTrip)
                trip.isClosed -> t.text(AppTextKey.CardTheTripCard)
                else -> t.text(AppTextKey.CardTripSummary)
            },
            paper,
            size = if (wide) 42.sp else 34.sp,
            italic = trip.isClosed,
        )
        Spacer(Modifier.height(8.dp))
        Body(
            when {
                trip.isClosed -> t.text(AppTextKey.CardLedeClosed)
                trip.phase == TripPhase.CLOSING -> t.text(AppTextKey.CardLedeClosing)
                else -> t.text(AppTextKey.CardLedeLive)
            },
            paper,
            color = paper.inkSoft,
            size = 14.sp,
            lineHeight = 21.sp,
        )

        if (trip.phase == TripPhase.CLOSING) {
            Spacer(Modifier.height(18.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (summary.unsettled.isNotEmpty()) {
                    Action(
                        t.count(summary.unsettled.size, AppTextKey.CardSettleOne, AppTextKey.CardSettleMany),
                        paper,
                        model::settleOutstandingTrip,
                        accent = true,
                    )
                    OutlineAction(
                        t.count(summary.unsettled.size, AppTextKey.CardCloseUnsettledOne, AppTextKey.CardCloseUnsettledMany),
                        paper,
                        { model.finishTripClosing(true) },
                    )
                } else {
                    Action(
                        t.text(AppTextKey.CardCloseAllSettled),
                        paper,
                        { model.finishTripClosing(false) },
                        accent = true,
                    )
                }
                QuietAction(t.text(AppTextKey.CardCancelClosing), paper, model::cancelTripClosing)
            }
        }

        Spacer(Modifier.height(24.dp))

        // The printable keepsake sheet itself: recorded into cardLayer for crisp PNG export.
        KeepsakeSheet(
            trip = trip,
            summary = summary,
            recordLines = state.recordLines,
            today = today,
            paper = paper,
            wide = wide,
            money = ::money,
            modifier = Modifier
                .fillMaxWidth()
                .drawWithContent {
                    cardLayer.record(this, layoutDirection, size.roundToIntSize()) {
                        this@drawWithContent.drawContent()
                    }
                    drawLayer(cardLayer)
                },
        )

        Spacer(Modifier.height(26.dp))

        if (trip.isClosed) {
            SectionBreak(t.text(AppTextKey.CardAmendments), paper, top = 4.dp, bottom = 12.dp)
            LineField(
                t.text(AppTextKey.CardReasonForReopening),
                reopenReason,
                t.text(AppTextKey.CardWhyChange),
                paper,
                onChange = { reopenReason = it.take(500) },
                serif = false,
            )
            Spacer(Modifier.height(10.dp))
            OutlineAction(t.text(AppTextKey.CardReopenTrip), paper, { model.reopenTrip(reopenReason) })
            Spacer(Modifier.height(22.dp))
        }

        SectionBreak(t.text(AppTextKey.CardBusinessReview), paper, top = 4.dp, bottom = 12.dp)
        val reviewItems = reviewBusinessExpenses(state.dayCapturesAll.values.flatten())
        Leaf(paper = paper, inset = 18.dp) {
            Title(t.text(AppTextKey.CardBeforeYouSubmit), paper, size = 21.sp)
            Spacer(Modifier.height(5.dp))
            Body(t.text(AppTextKey.CardReviewOptional),
                paper, color = paper.inkSoft, size = 12.sp, lineHeight = 18.sp)
            if (state.tripPending.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Body(t.count(state.tripPending.size, AppTextKey.CardPendingOne, AppTextKey.CardPendingMany),
                    paper, color = paper.inkSoft, size = 12.sp, lineHeight = 18.sp)
            }
            Spacer(Modifier.height(10.dp))
            if (reviewItems.isEmpty()) {
                Body(t.text(AppTextKey.CardNoMissing), paper, color = paper.inkSoft, size = 13.sp)
            } else {
                Body(t.count(reviewItems.size, AppTextKey.CardEntriesOne, AppTextKey.CardEntriesMany) , paper, color = paper.inkSoft, size = 13.sp)
                reviewItems.forEach { item ->
                    Spacer(Modifier.height(10.dp))
                    Rule(paper, color = paper.edge)
                    Spacer(Modifier.height(8.dp))
                    Body("${item.capture.localDate.localizedShortDate()} · ${item.capture.merchant ?: t.text(AppTextKey.CardExpense)}", paper, size = 13.sp)
                    Body(item.issues.joinToString(" · ") { t.text(it) }, paper, color = paper.inkSoft, size = 11.sp, lineHeight = 16.sp)
                    QuietAction(t.text(AppTextKey.CardOpenEntry), paper, { model.openDetail(item.capture.id) })
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        OutlineAction(t.text(AppTextKey.CardSaveSpreadsheet), paper, { model.exportBusinessCsv(textExporter) })
        Spacer(Modifier.height(6.dp))
        Body(t.text(AppTextKey.CardSpreadsheetNote),
            paper, color = paper.inkSoft, size = 11.sp, lineHeight = 16.sp)
        Spacer(Modifier.height(10.dp))
        if (textExporter?.canExportBusinessPdf == true) {
            OutlineAction(if (state.busy) t.text(AppTextKey.CardPreparingPdf) else t.text(AppTextKey.CardSavePdf), paper,
                { model.exportBusinessPdf(textExporter) }, enabled = !state.busy)
            Body(t.text(AppTextKey.CardPdfNote),
                paper, color = paper.inkSoft, size = 11.sp, lineHeight = 16.sp)
        } else {
            Body(t.text(AppTextKey.CardPdfAndroidOnly),
                paper, color = paper.inkSoft, size = 11.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.height(20.dp))

        SectionBreak(t.text(AppTextKey.CardKeepOrShare), paper, top = 4.dp, bottom = 12.dp)
        Body(
            t.text(AppTextKey.CardFilesLocal),
            paper,
            color = paper.inkSoft,
            size = 13.sp,
            lineHeight = 20.sp,
        )
        Spacer(Modifier.height(14.dp))

        if (trip.isClosed && exporter != null) {
            Action(
                if (exporting) t.text(AppTextKey.CardRenderingPng) else t.text(AppTextKey.CardSavePng),
                paper,
                {
                    if (!exporting) {
                        exporting = true
                        scope.launch {
                            try {
                                val matte = paper.raised.toArgb() and 0xFFFFFF
                                val png = cardLayer.toImageBitmap().toPngBytes(matteRgb = matte)
                                val safeSlug = trip.name.lowercase()
                                    .replace(Regex("[^a-z0-9]+"), "-")
                                    .trim('-')
                                    .ifBlank { "closed-trip" }
                                message = if (exporter.savePng("Ariadne-$safeSlug-card.png", png)) {
                                    t.text(AppTextKey.CardSaved)
                                } else {
                                    t.text(AppTextKey.CardSaveCancelled)
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (failure: Exception) {
                                model.tripCardExportFailed(failure)
                                message = t.text(AppTextKey.CardSaveFailed)
                            } finally {
                                exporting = false
                            }
                        }
                    }
                },
                accent = true,
                enabled = !exporting,
            )
            Spacer(Modifier.height(12.dp))
        }

        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlineAction(t.text(AppTextKey.CardSaveCsv), paper, { model.exportTripText(textExporter, true) })
            OutlineAction(t.text(AppTextKey.CardSaveTextLedger), paper, { model.exportTripText(textExporter, false) })
        }
        Spacer(Modifier.height(6.dp))
        QuietAction(if (state.cardCopied) t.text(AppTextKey.CardTextCopied) else t.text(AppTextKey.CardCopyTextLedger), paper, model::copyCardToClipboard)
        message?.let {
            Spacer(Modifier.height(8.dp))
            Body(it, paper, color = paper.blue, size = 13.sp)
        }
        Spacer(Modifier.height(8.dp))
        QuietAction(t.text(AppTextKey.HandoffBackToTrip), paper, { model.go(Route.Trip) })
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun KeepsakeSheet(
    trip: Trip,
    summary: TripSummary,
    recordLines: List<com.ariadne.model.RecordLine>,
    today: LocalDay,
    paper: Paper,
    wide: Boolean,
    money: (Long) -> String,
    modifier: Modifier = Modifier,
) {
    val t = language()
    val dayCount = summary.days.size.coerceAtLeast(1)
    val dailyAverage = summary.total / dayCount
    val remaining = trip.remainingAgainstBudget(summary.total)

    Column(
        modifier
            .background(paper.raised)
            .border(1.dp, paper.edgeStrong)
            .padding(4.dp)
            .border(Bone.Hairline, paper.edge)
            .padding(horizontal = if (wide) 32.dp else 22.dp, vertical = if (wide) 30.dp else 24.dp),
    ) {
        // Editorial masthead & colophon header
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Label(
                    buildString {
                        append(t.text(AppTextKey.CardAriadneLedger))
                        trip.place?.takeIf { it.isNotBlank() }?.let { append(" · ").append(it) }
                    },
                    paper,
                    color = paper.blue,
                    size = 9.sp,
                    tracking = 1.9.sp,
                )
                Spacer(Modifier.height(6.dp))
                Label(
                    trip.localizedRegisterDates(today) + " · " + t.count(dayCount, AppTextKey.NewTripDayOne, AppTextKey.DayCount),
                    paper,
                    color = paper.inkSoft,
                    size = 10.sp,
                    tracking = 1.3.sp,
                )
            }
            Stamp(
                paper = paper,
                text = when {
                    trip.isClosed -> t.text(AppTextKey.CardClosed)
                    trip.phase == TripPhase.CLOSING -> t.text(AppTextKey.CardClosing)
                    else -> t.text(AppTextKey.CardOpen)
                },
            )
        }

        Spacer(Modifier.height(16.dp))
        Title(trip.displayTitle(), paper, size = if (wide) 40.sp else 32.sp, lineHeight = if (wide) 43.sp else 35.sp)
        Spacer(Modifier.height(14.dp))
        Tick(paper, width = 36.dp, color = paper.blue)
        Spacer(Modifier.height(20.dp))

        // Settled headline figure
        Label(t.text(AppTextKey.CardYourSettledTotal, "code" to trip.baseCurrency.code), paper, color = paper.inkFaint, size = 9.sp, tracking = 1.6.sp)
        Spacer(Modifier.height(6.dp))
        Numeral(
            money(summary.total),
            paper,
            size = if (wide) 48.sp else 38.sp,
            serif = true,
            color = paper.ink,
        )
        Spacer(Modifier.height(16.dp))
        Rule(paper, color = paper.edgeStrong)
        Spacer(Modifier.height(16.dp))

        // Three-column ledger summary strip
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Box(Modifier.weight(1f)) {
                RailFigure(t.text(AppTextKey.CardDailyPace), money(dailyAverage), paper, size = 15.sp)
            }
            Box(Modifier.weight(1f)) {
                RailFigure(t.text(AppTextKey.CardFramesKept), summary.frames.toString(), paper, size = 15.sp)
            }
            Box(Modifier.weight(1f)) {
                if (remaining != null) {
                    val label = t.text(if (remaining >= 0L) AppTextKey.CardBudgetRoom else AppTextKey.CardOverFence)
                    RailFigure(label, money(kotlin.math.abs(remaining)), paper, size = 15.sp)
                } else {
                    RailFigure(
                        t.text(AppTextKey.CardStatus),
                        if (summary.unsettled.isEmpty()) t.text(AppTextKey.CardAllSettled) else t.count(summary.unsettled.size, AppTextKey.CardOpenOne, AppTextKey.CardOpenMany),
                        paper,
                        size = 15.sp,
                    )
                }
            }
        }
        if (summary.deleted > 0 || summary.unsettled.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Body(
                t.text(AppTextKey.CardFramesSummary, "frames" to summary.frames, "unsettled" to summary.unsettled.size, "deleted" to summary.deleted),
                paper,
                color = paper.inkFaint,
                size = 12.sp,
            )
        }

        if (summary.unconverted.isNotEmpty()) {
            Spacer(Modifier.height(18.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(paper.sunk)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Column {
                    Label(t.text(AppTextKey.CardUnconverted), paper, color = paper.inkSoft, size = 9.sp)
                    Spacer(Modifier.height(6.dp))
                    summary.unconverted.forEach { row ->
                        val amt = row.amountMinor?.let { row.currency?.let { c -> Money.ofMinor(it).formatWithSymbol(c) } } ?: "—"
                        Body("${row.merchant ?: row.id} · $amt", paper, size = 13.sp)
                    }
                }
            }
        }

        // Daily rhythm chart + day-by-day rows
        Spacer(Modifier.height(26.dp))
        Label(t.text(AppTextKey.CardDailyRhythm, "code" to trip.baseCurrency.code), paper, color = paper.inkSoft, size = 9.sp, tracking = 1.6.sp)
        Spacer(Modifier.height(12.dp))
        val maxDay = summary.days.values.maxOrNull()?.coerceAtLeast(1L) ?: 1L
        val sunkLine = paper.edge
        val barInk = paper.blue
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(92.dp)
                .semantics { contentDescription = t.text(AppTextKey.CardChartDescription) },
        ) {
            drawLine(sunkLine, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
            drawLine(sunkLine, Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), strokeWidth = 0.5.dp.toPx())
            val count = summary.days.size.coerceAtLeast(1)
            val slot = size.width / count
            val barWidth = (slot * 0.62f).coerceAtMost(28.dp.toPx())
            summary.days.values.forEachIndexed { index, amount ->
                val h = if (amount <= 0L) 2.dp.toPx() else (amount.toDouble() / maxDay * (size.height - 6.dp.toPx())).toFloat().coerceAtLeast(3.dp.toPx())
                val left = index * slot + (slot - barWidth) * 0.5f
                drawRect(
                    color = if (amount <= 0L) sunkLine else barInk,
                    topLeft = Offset(left, size.height - h),
                    size = Size(barWidth, h),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        summary.days.forEach { (day, minor) ->
            FigureRow(day.localizedShortDate(), money(minor), paper)
        }

        // Category breakdown
        if (summary.categories.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            Label(t.text(AppTextKey.CardByCategory), paper, color = paper.inkSoft, size = 9.sp, tracking = 1.6.sp)
            Spacer(Modifier.height(8.dp))
            val maxCategory = summary.categories.maxOfOrNull { it.baseMinor }?.coerceAtLeast(1L) ?: 1L
            summary.categories.forEach { category ->
                val share = if (summary.total > 0L) ((category.baseMinor * 100L + summary.total / 2) / summary.total) else 0L
                val title = (category.category?.let { t.text(categoryKey(it)) } ?: t.text(AppTextKey.CardUncategorised)) + " · $share%"
                FigureRow(title, money(category.baseMinor), paper)
                Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                    drawRect(sunkLine, size = size)
                    drawRect(
                        barInk,
                        size = Size((category.baseMinor.toDouble() / maxCategory * size.width).toFloat(), size.height),
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        // Payment tender split
        Spacer(Modifier.height(20.dp))
        Label(t.text(AppTextKey.CardTender), paper, color = paper.inkSoft, size = 9.sp, tracking = 1.6.sp)
        Spacer(Modifier.height(6.dp))
        listOf(PaymentMethod.CASH, PaymentMethod.CARD, null).forEach { payment ->
            val amount = summary.payments[payment] ?: 0L
            if (amount > 0L || payment != null) {
                FigureRow(payment?.let { t.text(paymentMethodKey(it)) } ?: t.text(AppTextKey.CardUnspecified), money(amount), paper)
            }
        }

        // Unsettled items if any
        if (summary.unsettled.isNotEmpty()) {
            Spacer(Modifier.height(22.dp))
            Label(t.text(AppTextKey.CardUnsettledFrames, "count" to summary.unsettled.size), paper, color = paper.ink, size = 9.sp, tracking = 1.6.sp)
            Spacer(Modifier.height(8.dp))
            summary.unsettled.forEach { row ->
                val figure = row.amountMinor?.let { value ->
                    row.currency?.let { Money.ofMinor(value).formatWithSymbol(it) }
                } ?: t.text(AppTextKey.CardAmountMissing)
                val reason = t.text(if (row.integrityIssues.isNotEmpty()) AppTextKey.CardIntegrityNeeded else AppTextKey.CardNotSettled)
                Body(
                    "${row.localDate.localizedShortDate()} · ${row.merchant ?: row.id} · $figure · $reason",
                    paper,
                    color = paper.inkMid,
                    size = 13.sp,
                )
                Spacer(Modifier.height(4.dp))
            }
        }

        // Companion quotations — strictly separated from your own sum
        Spacer(Modifier.height(24.dp))
        Rule(paper, color = paper.edgeStrong)
        Spacer(Modifier.height(18.dp))
        Label(t.text(AppTextKey.CardCompanions), paper, color = paper.inkSoft, size = 9.sp, tracking = 1.5.sp)
        Spacer(Modifier.height(8.dp))
        if (summary.travellers.isEmpty()) {
            Body(t.text(AppTextKey.CardSoloLedger), paper, color = paper.inkFaint, size = 13.sp)
        } else {
            summary.travellers.forEach { traveller ->
                Spacer(Modifier.height(6.dp))
                Body(traveller.name, paper, serif = true, italic = true, color = paper.ink, size = 17.sp)
                Spacer(Modifier.height(4.dp))
                traveller.entries.forEach { row ->
                    val tag = row.merchantInitials?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                    Body(
                        "${row.day.localizedShortDate()} · ${Money.ofMinor(row.amountMinor).formatWithSymbol(row.currency)}$tag",
                        paper,
                        color = paper.inkMid,
                        size = 13.sp,
                    )
                }
            }
        }

        // Audit colophon
        if (recordLines.isNotEmpty()) {
            Spacer(Modifier.height(22.dp))
            Rule(paper)
            Spacer(Modifier.height(14.dp))
            Label(t.text(AppTextKey.CardAuditTrail), paper, color = paper.inkFaint, size = 9.sp, tracking = 1.5.sp)
            Spacer(Modifier.height(6.dp))
            recordLines.forEach { line ->
                val date = LocalDay.fromEpochDay(line.at / 86_400_000).localizedDate()
                val hour = (line.at / 3_600_000 % 24).toString().padStart(2, '0')
                val minute = (line.at / 60_000 % 60).toString().padStart(2, '0')
                val reasonSuffix = line.reason.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                val kind = recordKindKey(line.kind)?.let { t.text(it) } ?: line.kind.lowercase().replace('_', ' ')
                Body(
                    "$date $hour:$minute" + " UTC · " + kind + reasonSuffix,
                    paper,
                    color = paper.inkFaint,
                    size = 11.sp,
                    lineHeight = 17.sp,
                )
            }
        }

        Spacer(Modifier.height(22.dp))
        Rule(paper, color = paper.edgeStrong)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Label(t.text(AppTextKey.CardKeptLocally), paper, color = paper.inkFaint, size = 8.sp, tracking = 1.6.sp)
            Label("ARIADNE · " + trip.startDate.year, paper, color = paper.inkFaint, size = 8.sp, tracking = 1.6.sp)
        }
    }
}

/** A stamp-like block used by the onboarding page and the keepsake header. */
@Composable
internal fun Stamp(paper: Paper, text: String) {
    Box(
        Modifier
            .border(Bone.Hairline, paper.ink)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Label(text, paper, color = paper.ink)
    }
}

/** Small centred column helper for onboarding. */
@Composable
internal fun CenteredWidth(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().width(520.dp), horizontalAlignment = Alignment.Start) { content() }
}
