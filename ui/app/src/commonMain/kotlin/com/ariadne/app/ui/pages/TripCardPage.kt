package com.ariadne.app.ui.pages

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntSize
import androidx.compose.ui.unit.sp
import com.ariadne.app.*
import com.ariadne.design.*
import com.ariadne.model.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Static, printable summary. All amounts belong to yours; theirs is a separate quotation. */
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
    fun money(minor: Long) = Money.ofMinor(minor).format(trip.baseCurrency, false) + " " + trip.baseCurrency.code
    ScrollingMargin(paper, wide, margin = if (wide) 72.dp else 20.dp, vertical = 24.dp, ground = paper.tripGround) { _ ->
        Title(if (trip.phase == TripPhase.CLOSING) "Close the trip" else "Trip summary", paper)
        Body(if (trip.isClosed) "Closed — read-only" else if (trip.phase == TripPhase.CLOSING)
            "Closing — the shutter is stopped. Choose how to finish the outstanding frames." else "Active trip", paper)
        Spacer(Modifier.height(16.dp))
        if (trip.phase == TripPhase.CLOSING) {
            if (summary.unsettled.isNotEmpty()) {
                Action("Settle ${summary.unsettled.size} outstanding frames", paper, model::settleOutstandingTrip, accent = true)
                OutlineAction("Close with ${summary.unsettled.size} frames marked unsettled", paper, { model.finishTripClosing(true) })
            } else Action("Close the trip — all frames settled", paper, { model.finishTripClosing(false) }, accent = true)
            QuietAction("Cancel closing", paper, model::cancelTripClosing)
        }
        Spacer(Modifier.height(20.dp))
        Column(Modifier.fillMaxWidth().drawWithContent {
            cardLayer.record(this, layoutDirection, size.roundToIntSize()) { this@drawWithContent.drawContent() }
            drawLayer(cardLayer)
        }.background(paper.raised).border(Bone.Hairline, paper.edge).padding(24.dp)) {
            Title(trip.name, paper, size = 32.sp)
            Label("${trip.startDate.iso} — ${trip.endDate.iso} — ${trip.phase.name.lowercase()}", paper)
            Spacer(Modifier.height(22.dp))
            Label("YOURS", paper, color = paper.ink)
            FigureRow("Total — ${trip.baseCurrency.code}", money(summary.total), paper, emphasised = true)
            Body("${summary.frames} frames kept — ${summary.unsettled.size} unsettled — ${summary.deleted} deleted (tracked)", paper)
            if (summary.unconverted.isNotEmpty()) {
                Label("Not converted — outside the total", paper)
                summary.unconverted.forEach { row ->
                    Body("${row.merchant ?: row.id}: ${row.amountMinor?.let { Money.ofMinor(it).format(row.currency!!, false) }} ${row.currency?.code}", paper)
                }
            }
            Spacer(Modifier.height(20.dp))
            Label("Per day — ${trip.baseCurrency.code}", paper)
            val maxDay = summary.days.values.maxOrNull()?.coerceAtLeast(1) ?: 1
            Canvas(Modifier.fillMaxWidth().height(110.dp).semantics { contentDescription = "Daily spending; exact dates and figures below" }) {
                val step = size.width / summary.days.size.coerceAtLeast(1)
                summary.days.values.forEachIndexed { i, amount ->
                    val height = (amount.toDouble() / maxDay * size.height).toFloat()
                    drawRect(paper.blue, Offset(i * step, size.height - height), Size(step * .72f, height))
                }
            }
            summary.days.forEach { (day, minor) -> FigureRow(day.iso, money(minor), paper) }
            Spacer(Modifier.height(20.dp))
            Label("Per category", paper)
            val maxCategory = summary.categories.maxOfOrNull { it.baseMinor }?.coerceAtLeast(1) ?: 1
            summary.categories.forEach { category ->
                FigureRow(category.category?.label ?: "Uncategorised", money(category.baseMinor), paper)
                Canvas(Modifier.fillMaxWidth().height(7.dp)) {
                    drawRect(paper.blue, size = Size((category.baseMinor.toDouble() / maxCategory * size.width).toFloat(), size.height))
                }
                Spacer(Modifier.height(9.dp))
            }
            Label("Paid by — converted settled amounts", paper)
            listOf(PaymentMethod.CASH, PaymentMethod.CARD, null).forEach { payment ->
                FigureRow(payment?.label ?: "Unspecified", money(summary.payments[payment] ?: 0), paper)
            }
            if (summary.unsettled.isNotEmpty()) {
                Spacer(Modifier.height(20.dp))
                Label("UNSETTLED — ${summary.unsettled.size}", paper, color = paper.ink)
                summary.unsettled.forEach { row ->
                    Body("${row.localDate.iso} — ${row.merchant ?: row.id} — " +
                        (row.amountMinor?.let { value -> row.currency?.let { Money.ofMinor(value).format(it, false) + " " + it.code } } ?: "amount missing") +
                        if (row.integrityIssues.isNotEmpty()) " — integrity review needed" else " — not settled", paper)
                }
            }
            Spacer(Modifier.height(22.dp)); Rule(paper); Spacer(Modifier.height(18.dp))
            Label("THEIRS — quoted, never included in yours", paper)
            if (summary.travellers.isEmpty()) Body("No traveller entries received.", paper)
            summary.travellers.forEach { traveller ->
                Body(traveller.name, paper, color = paper.ink)
                traveller.entries.forEach { row ->
                    Body("${row.day.iso} — ${Money.ofMinor(row.amountMinor).format(row.currency, false)} ${row.currency.code} — ${row.merchantInitials.orEmpty()}", paper)
                }
            }
            Spacer(Modifier.height(22.dp)); Label("Record", paper)
            state.recordLines.forEach { line ->
                val date = LocalDay.fromEpochDay(line.at / 86_400_000).iso
                val hour = (line.at / 3_600_000 % 24).toString().padStart(2, '0')
                val minute = (line.at / 60_000 % 60).toString().padStart(2, '0')
                Body("$date $hour:$minute UTC — ${line.kind.lowercase().replace('_', ' ')} — ${line.reason}", paper, size = 12.sp)
            }
        }
        Spacer(Modifier.height(24.dp))
        if (trip.isClosed) {
            LineField("Reason for reopening", reopenReason, "Why does the record need to change?", paper,
                onChange = { reopenReason = it.take(500) }, serif = false)
            OutlineAction("Reopen the trip and record the reason", paper, { model.reopenTrip(reopenReason) })
        }
        Spacer(Modifier.height(22.dp))
        Label("Export — only when you choose", paper)
        Body("Files are saved through your device. Ariadne does not upload them. CSV contains your entries only; treat merchant cells as text when importing into a spreadsheet.", paper, size = 12.sp)
        OutlineAction("Save CSV", paper, { model.exportTripText(textExporter, true) })
        OutlineAction("Save text ledger", paper, { model.exportTripText(textExporter, false) })
        QuietAction(if (state.cardCopied) "Text copied" else "Copy text ledger", paper, model::copyCardToClipboard)
        if (trip.isClosed && exporter != null) QuietAction(if (exporting) "Saving…" else "Save card PNG", paper, {
            if (!exporting) {
                exporting = true
                scope.launch {
                    try {
                        val png = cardLayer.toImageBitmap().toPngBytes()
                        message = if (exporter.savePng("Ariadne-closed-trip.png", png)) "Card saved." else "Save cancelled."
                    } catch (cancelled: CancellationException) { throw cancelled }
                    catch (failure: Exception) { model.tripCardExportFailed(failure); message = "Card could not be saved." }
                    finally { exporting = false }
                }
            }
        }, color = paper.blue)
        message?.let { Body(it, paper) }
        QuietAction("Back to the trip", paper, { model.go(Route.Trip) })
    }
}

/** A stamp-like block used only by the onboarding page. */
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
