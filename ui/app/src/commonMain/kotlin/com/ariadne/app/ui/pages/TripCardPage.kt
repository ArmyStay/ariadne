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
import com.ariadne.app.AppUiState
import com.ariadne.app.displayTitle
import com.ariadne.app.humanDate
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

private val CardMonths = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

private fun LocalDay.shortDate(): String = "$day ${CardMonths[month - 1]}"

/** Static, printable editorial keepsake. All amounts belong to yours; theirs is a separate quotation. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
public fun TripCardPage(state: AppUiState, model: AppModel, paper: Paper, wide: Boolean) {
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
                trip.isClosed -> "CLOSED KEEPSAKE · READ-ONLY"
                trip.phase == TripPhase.CLOSING -> "NIGHTFALL CLOSING RITUAL"
                else -> "LIVE JOURNEY RECORD"
            },
            paper,
            color = paper.blue,
            size = 9.sp,
            tracking = 1.8.sp,
        )
        Spacer(Modifier.height(10.dp))
        Title(
            when {
                trip.phase == TripPhase.CLOSING -> "Close the trip"
                trip.isClosed -> "The Trip Card"
                else -> "Trip summary"
            },
            paper,
            size = if (wide) 42.sp else 34.sp,
            italic = trip.isClosed,
        )
        Spacer(Modifier.height(8.dp))
        Body(
            when {
                trip.isClosed -> "Every figure below is frozen at the rate it carried when the journey closed."
                trip.phase == TripPhase.CLOSING -> "The shutter is paused. Settle or explicitly mark the remaining frames before sealing the card."
                else -> "A live proof of your journey so far. Close the trip when the final day is settled to seal and export the card."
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
                        "Settle ${summary.unsettled.size} outstanding frames",
                        paper,
                        model::settleOutstandingTrip,
                        accent = true,
                    )
                    OutlineAction(
                        "Close with ${summary.unsettled.size} frames marked unsettled",
                        paper,
                        { model.finishTripClosing(true) },
                    )
                } else {
                    Action(
                        "Close the trip · all frames settled",
                        paper,
                        { model.finishTripClosing(false) },
                        accent = true,
                    )
                }
                QuietAction("Cancel closing", paper, model::cancelTripClosing)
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
            SectionBreak("AMENDMENTS", paper, top = 4.dp, bottom = 12.dp)
            LineField(
                "Reason for reopening",
                reopenReason,
                "Why does the record need to change?",
                paper,
                onChange = { reopenReason = it.take(500) },
                serif = false,
            )
            Spacer(Modifier.height(10.dp))
            OutlineAction("Reopen the trip and record the reason", paper, { model.reopenTrip(reopenReason) })
            Spacer(Modifier.height(22.dp))
        }

        SectionBreak("BUSINESS EXPENSE REVIEW", paper, top = 4.dp, bottom = 12.dp)
        val reviewItems = reviewBusinessExpenses(state.dayCapturesAll.values.flatten())
        Leaf(paper = paper, inset = 18.dp) {
            Title("Before you submit", paper, size = 21.sp)
            Spacer(Modifier.height(5.dp))
            Body("Review is optional and does not determine what your employer will reimburse. Only finished entries are checked.",
                paper, color = paper.inkSoft, size = 12.sp, lineHeight = 18.sp)
            if (state.tripPending.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Body("${state.tripPending.size} entries still need review or settlement and may not appear in the expense spreadsheet.",
                    paper, color = paper.inkSoft, size = 12.sp, lineHeight = 18.sp)
            }
            Spacer(Modifier.height(10.dp))
            if (reviewItems.isEmpty()) {
                Body("No missing details found in finished expenses.", paper, color = paper.inkSoft, size = 13.sp)
            } else {
                Body("${reviewItems.size} ${if (reviewItems.size == 1) "entry has" else "entries have"} details to check:", paper, color = paper.inkSoft, size = 13.sp)
                reviewItems.forEach { item ->
                    Spacer(Modifier.height(10.dp))
                    Rule(paper, color = paper.edge)
                    Spacer(Modifier.height(8.dp))
                    Body("${item.capture.localDate.humanDate()} · ${item.capture.merchant ?: "Expense"}", paper, size = 13.sp)
                    Body(item.issues.joinToString(" · "), paper, color = paper.inkSoft, size = 11.sp, lineHeight = 16.sp)
                    QuietAction("Open entry", paper, { model.openDetail(item.capture.id) })
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        OutlineAction("Save expense spreadsheet (CSV)", paper, { model.exportBusinessCsv(textExporter) })
        Spacer(Modifier.height(6.dp))
        Body("Actual settled expenses only. Receipt photos are not embedded in the spreadsheet.",
            paper, color = paper.inkSoft, size = 11.sp, lineHeight = 16.sp)
        Spacer(Modifier.height(10.dp))
        if (textExporter?.canExportBusinessPdf == true) {
            OutlineAction(if (state.busy) "Preparing PDF…" else "Save PDF with receipts", paper,
                { model.exportBusinessPdf(textExporter) }, enabled = !state.busy)
            Body("Includes actual settled expenses and their available receipt images. An unreadable photo stops the export.",
                paper, color = paper.inkSoft, size = 11.sp, lineHeight = 16.sp)
        } else {
            Body("PDF with receipts is currently available on Android only. Export the local archive for receipt photos on other devices.",
                paper, color = paper.inkSoft, size = 11.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.height(20.dp))

        SectionBreak("KEEP OR SHARE YOUR COPY", paper, top = 4.dp, bottom = 12.dp)
        Body(
            "Files are saved locally through your device; Ariadne never uploads them. CSV contains your entries only — treat merchant cells as plain text in spreadsheets.",
            paper,
            color = paper.inkSoft,
            size = 13.sp,
            lineHeight = 20.sp,
        )
        Spacer(Modifier.height(14.dp))

        if (trip.isClosed && exporter != null) {
            Action(
                if (exporting) "Rendering keepsake PNG…" else "Save keepsake card PNG",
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
                                    "Keepsake card saved."
                                } else {
                                    "Save cancelled."
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (failure: Exception) {
                                model.tripCardExportFailed(failure)
                                message = "Card could not be saved."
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
            OutlineAction("Save CSV", paper, { model.exportTripText(textExporter, true) })
            OutlineAction("Save text ledger", paper, { model.exportTripText(textExporter, false) })
        }
        Spacer(Modifier.height(6.dp))
        QuietAction(if (state.cardCopied) "Text copied" else "Copy text ledger", paper, model::copyCardToClipboard)
        message?.let {
            Spacer(Modifier.height(8.dp))
            Body(it, paper, color = paper.blue, size = 13.sp)
        }
        Spacer(Modifier.height(8.dp))
        QuietAction("Back to the trip", paper, { model.go(Route.Trip) })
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
                        append("ARIADNE LEDGER")
                        trip.place?.takeIf { it.isNotBlank() }?.let { append(" · ").append(it) }
                    },
                    paper,
                    color = paper.blue,
                    size = 9.sp,
                    tracking = 1.9.sp,
                )
                Spacer(Modifier.height(6.dp))
                Label(
                    "${trip.localizedRegisterDates(today)} · ${dayCount} ${if (dayCount == 1) "day" else "days"}",
                    paper,
                    color = paper.inkSoft,
                    size = 10.sp,
                    tracking = 1.3.sp,
                )
            }
            Stamp(
                paper = paper,
                text = when {
                    trip.isClosed -> "CLOSED"
                    trip.phase == TripPhase.CLOSING -> "CLOSING"
                    else -> "OPEN"
                },
            )
        }

        Spacer(Modifier.height(16.dp))
        Title(trip.displayTitle(), paper, size = if (wide) 40.sp else 32.sp, lineHeight = if (wide) 43.sp else 35.sp)
        Spacer(Modifier.height(14.dp))
        Tick(paper, width = 36.dp, color = paper.blue)
        Spacer(Modifier.height(20.dp))

        // Settled headline figure
        Label("YOUR SETTLED TOTAL · ${trip.baseCurrency.code}", paper, color = paper.inkFaint, size = 9.sp, tracking = 1.6.sp)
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
                RailFigure("DAILY PACE", money(dailyAverage), paper, size = 15.sp)
            }
            Box(Modifier.weight(1f)) {
                RailFigure("FRAMES KEPT", summary.frames.toString(), paper, size = 15.sp)
            }
            Box(Modifier.weight(1f)) {
                if (remaining != null) {
                    val label = if (remaining >= 0L) "BUDGET ROOM" else "OVER FENCE"
                    RailFigure(label, money(kotlin.math.abs(remaining)), paper, size = 15.sp)
                } else {
                    RailFigure(
                        "STATUS",
                        if (summary.unsettled.isEmpty()) "All settled" else "${summary.unsettled.size} open",
                        paper,
                        size = 15.sp,
                    )
                }
            }
        }
        if (summary.deleted > 0 || summary.unsettled.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Body(
                "${summary.frames} frames kept · ${summary.unsettled.size} unsettled · ${summary.deleted} deleted (audited)",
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
                    Label("OUTSIDE THE BASE TOTAL · UNCONVERTED", paper, color = paper.inkSoft, size = 9.sp)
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
        Label("DAILY RHYTHM · ${trip.baseCurrency.code}", paper, color = paper.inkSoft, size = 9.sp, tracking = 1.6.sp)
        Spacer(Modifier.height(12.dp))
        val maxDay = summary.days.values.maxOrNull()?.coerceAtLeast(1L) ?: 1L
        val sunkLine = paper.edge
        val barInk = paper.blue
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(92.dp)
                .semantics { contentDescription = "Daily spending chart; exact dates and figures below" },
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
            FigureRow(day.shortDate(), money(minor), paper)
        }

        // Category breakdown
        if (summary.categories.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            Label("BY CATEGORY", paper, color = paper.inkSoft, size = 9.sp, tracking = 1.6.sp)
            Spacer(Modifier.height(8.dp))
            val maxCategory = summary.categories.maxOfOrNull { it.baseMinor }?.coerceAtLeast(1L) ?: 1L
            summary.categories.forEach { category ->
                val share = if (summary.total > 0L) ((category.baseMinor * 100L + summary.total / 2) / summary.total) else 0L
                val title = "${category.category?.label ?: "Uncategorised"} · $share%"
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
        Label("TENDER · SETTLED AMOUNTS", paper, color = paper.inkSoft, size = 9.sp, tracking = 1.6.sp)
        Spacer(Modifier.height(6.dp))
        listOf(PaymentMethod.CASH, PaymentMethod.CARD, null).forEach { payment ->
            val amount = summary.payments[payment] ?: 0L
            if (amount > 0L || payment != null) {
                FigureRow(payment?.label ?: "Unspecified", money(amount), paper)
            }
        }

        // Unsettled items if any
        if (summary.unsettled.isNotEmpty()) {
            Spacer(Modifier.height(22.dp))
            Label("UNSETTLED FRAMES · ${summary.unsettled.size}", paper, color = paper.ink, size = 9.sp, tracking = 1.6.sp)
            Spacer(Modifier.height(8.dp))
            summary.unsettled.forEach { row ->
                val figure = row.amountMinor?.let { value ->
                    row.currency?.let { Money.ofMinor(value).formatWithSymbol(it) }
                } ?: "amount missing"
                val reason = if (row.integrityIssues.isNotEmpty()) "integrity review needed" else "not settled"
                Body(
                    "${row.localDate.shortDate()} · ${row.merchant ?: row.id} · $figure · $reason",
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
        Label("COMPANIONS · QUOTED BESIDE YOURS, NEVER SUMMED", paper, color = paper.inkSoft, size = 9.sp, tracking = 1.5.sp)
        Spacer(Modifier.height(8.dp))
        if (summary.travellers.isEmpty()) {
            Body("Solo ledger — no companion share codes pasted.", paper, color = paper.inkFaint, size = 13.sp)
        } else {
            summary.travellers.forEach { traveller ->
                Spacer(Modifier.height(6.dp))
                Body(traveller.name, paper, serif = true, italic = true, color = paper.ink, size = 17.sp)
                Spacer(Modifier.height(4.dp))
                traveller.entries.forEach { row ->
                    val tag = row.merchantInitials?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                    Body(
                        "${row.day.shortDate()} · ${Money.ofMinor(row.amountMinor).formatWithSymbol(row.currency)}$tag",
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
            Label("AUDIT TRAIL", paper, color = paper.inkFaint, size = 9.sp, tracking = 1.5.sp)
            Spacer(Modifier.height(6.dp))
            recordLines.forEach { line ->
                val date = LocalDay.fromEpochDay(line.at / 86_400_000).localizedDate()
                val hour = (line.at / 3_600_000 % 24).toString().padStart(2, '0')
                val minute = (line.at / 60_000 % 60).toString().padStart(2, '0')
                val reasonSuffix = line.reason.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                Body(
                    "$date $hour:$minute UTC · ${line.kind.lowercase().replace('_', ' ')}$reasonSuffix",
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
            Label("KEPT LOCALLY ON DEVICE", paper, color = paper.inkFaint, size = 8.sp, tracking = 1.6.sp)
            Label("ARIADNE · ${trip.startDate.year}", paper, color = paper.inkFaint, size = 8.sp, tracking = 1.6.sp)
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
