package com.ariadne.app.ui.pages

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ariadne.app.AppModel
import com.ariadne.design.*
import com.ariadne.model.*

@Composable
internal fun BatchReconciliationPage(rows: List<Capture>, model: AppModel, paper: Paper, wide: Boolean) {
    val ready = rows.count(DayReconciliation::ready)
    ScrollingMargin(paper, wide) { _ ->
        Title("Reconcile day", paper)
        Body("Review these proposed figures together. One confirmation settles the $ready clear totals. Missing, ambiguous or flagged frames stay in sequence for individual review.", paper)
        Spacer(Modifier.height(20.dp))
        rows.forEach { row ->
            Label(row.merchant ?: "Frame ${row.id}", paper)
            val amount = row.amountMinor?.let { minor -> row.currency?.let { Money.ofMinor(minor).format(it, false) + " " + it.code } } ?: "No amount read"
            Body(amount, paper)
            Body(when {
                row.integrityIssues.isNotEmpty() -> "Needs integrity review · not in this batch"
                DayReconciliation.ready(row) -> "Proposed for confirmation"
                row.state == CaptureState.EXTRACTING || row.state == CaptureState.QUEUED -> "Still reading · not in this batch"
                else -> "Needs an individual amount check · not in this batch"
            }, paper, color = paper.inkSoft)
            QuietAction("Review this frame", paper, { model.dismissReconciliation(); model.openDetail(row.id) })
            Rule(paper); Spacer(Modifier.height(12.dp))
        }
        if (ready > 0) Action("Confirm $ready previewed totals", paper, model::confirmReconciliationPreview, accent = true)
        QuietAction("Return to the review sequence", paper, model::dismissReconciliation)
    }
}
