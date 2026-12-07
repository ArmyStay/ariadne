package com.ariadne.app.ui.pages

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ariadne.app.AppModel
import com.ariadne.app.AppTextKey
import com.ariadne.app.language
import com.ariadne.design.Action
import com.ariadne.design.Body
import com.ariadne.design.Label
import com.ariadne.design.Paper
import com.ariadne.design.QuietAction
import com.ariadne.design.Rule
import com.ariadne.design.ScrollingMargin
import com.ariadne.design.Title
import com.ariadne.model.Capture
import com.ariadne.model.CaptureState
import com.ariadne.model.DayReconciliation
import com.ariadne.model.Money

@Composable
internal fun BatchReconciliationPage(rows: List<Capture>, model: AppModel, paper: Paper, wide: Boolean) {
    val t = language()
    val ready = rows.count(DayReconciliation::ready)
    ScrollingMargin(paper, wide) { _ ->
        Title(t.text(AppTextKey.BatchTitle), paper)
        Body(t.text(AppTextKey.BatchLede, "count" to ready), paper)
        Spacer(Modifier.height(20.dp))
        rows.forEach { row ->
            Label(row.merchant ?: t.text(AppTextKey.BatchFrame, "id" to row.id), paper)
            val amount = row.amountMinor?.let { minor -> row.currency?.let { Money.ofMinor(minor).format(it, false) + " " + it.code } }
                ?: t.text(AppTextKey.BatchNoAmount)
            Body(amount, paper)
            Body(when {
                row.integrityIssues.isNotEmpty() -> t.text(AppTextKey.BatchNeedsIntegrity)
                DayReconciliation.ready(row) -> t.text(AppTextKey.BatchProposed)
                row.state == CaptureState.EXTRACTING || row.state == CaptureState.QUEUED -> t.text(AppTextKey.BatchStillReading)
                else -> t.text(AppTextKey.BatchNeedsCheck)
            }, paper, color = paper.inkSoft)
            QuietAction(t.text(AppTextKey.BatchReviewFrame), paper, { model.dismissReconciliation(); model.openDetail(row.id) })
            Rule(paper); Spacer(Modifier.height(12.dp))
        }
        if (ready > 0) Action(t.count(ready, AppTextKey.BatchConfirmOne, AppTextKey.BatchConfirmMany), paper, model::confirmReconciliationPreview, accent = true)
        QuietAction(t.text(AppTextKey.BatchReturn), paper, model::dismissReconciliation)
    }
}
