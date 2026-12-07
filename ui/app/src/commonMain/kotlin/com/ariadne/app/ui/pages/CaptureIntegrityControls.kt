package com.ariadne.app.ui.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ariadne.app.AppModel
import com.ariadne.app.AppTextKey
import com.ariadne.app.categoryKey
import com.ariadne.app.language
import com.ariadne.app.paymentMethodKey
import com.ariadne.design.Body
import com.ariadne.design.Label
import com.ariadne.design.OutlineAction
import com.ariadne.design.Paper
import com.ariadne.design.QuietAction
import com.ariadne.design.SelectableChip
import com.ariadne.model.Capture
import com.ariadne.model.IntegrityIssue
import com.ariadne.model.PaymentMethod

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PaymentChoices(selected: PaymentMethod?, paper: Paper, enabled: Boolean = true, choose: (PaymentMethod) -> Unit) {
    val t = language()
    Column(Modifier.fillMaxWidth()) {
        Label(t.text(AppTextKey.PaidBy), paper, color = paper.inkSoft)
        Spacer(Modifier.height(8.dp))
        if (enabled) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PaymentMethod.entries.forEach { method ->
                    SelectableChip(
                        label = t.text(paymentMethodKey(method)),
                        selected = selected == method,
                        paper = paper,
                    ) { choose(method) }
                }
            }
        } else {
            Body(selected?.let { t.text(paymentMethodKey(it)) } ?: t.text(AppTextKey.PaymentNotSpecified), paper, color = paper.inkMid)
        }
    }
}

@Composable
internal fun CaptureIntegrityControls(capture: Capture, model: AppModel, paper: Paper, readOnly: Boolean = false, attach: Boolean = false) {
    val t = language()
    Column(Modifier.fillMaxWidth()) {
        capture.integrityIssues.forEach { issue ->
            val message = when (issue) {
                is IntegrityIssue.Duplicate -> t.text(AppTextKey.IntegrityDuplicate)
                is IntegrityIssue.Magnitude -> t.text(AppTextKey.IntegrityMagnitude, "factor" to issue.factor)
                is IntegrityIssue.ReceiptRequired -> t.text(AppTextKey.IntegrityReceiptRequired, "category" to t.text(categoryKey(issue.category)))
            }
            Body(message + " " + t.text(AppTextKey.IntegrityNotCounted), paper, color = paper.inkSoft)
        }
        if (!readOnly && capture.integrityIssues.any { it !is IntegrityIssue.ReceiptRequired }) {
            QuietAction(t.text(AppTextKey.IntegrityAccept), paper, { model.acceptIntegrity(capture.id) })
            Body(t.text(AppTextKey.IntegrityReviewNote), paper, color = paper.inkFaint)
        }
        if (attach && !readOnly && capture.photoPath.isBlank()) {
            val import = rememberPhotoImport(model::attachDetailReceipt,
                { model.photoCaptureUnavailable(t.text(AppTextKey.PhotoImportUnavailable)) }, model::photoImportFailed)
            OutlineAction(t.text(AppTextKey.AttachReceiptPhoto), paper, import)
        }
        Spacer(Modifier.height(8.dp))
        PaymentChoices(capture.paymentMethod, paper, !readOnly) { model.choosePayment(it, capture.id) }
        if (attach) {
            Label(t.text(AppTextKey.Reimbursable) + " · " + t.text(
                when (capture.reimbursable) {
                    true -> AppTextKey.ReimbursableYes
                    false -> AppTextKey.ReimbursableNo
                    null -> AppTextKey.ReimbursableUnspecified
                },
            ), paper)
            if (!readOnly) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                QuietAction(t.text(AppTextKey.ReimbursableYes), paper, { model.setReimbursable(capture.id, true) })
                QuietAction(t.text(AppTextKey.ReimbursableNo), paper, { model.setReimbursable(capture.id, false) })
                QuietAction(t.text(AppTextKey.ReimbursableUnspecified), paper, { model.setReimbursable(capture.id, null) })
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
