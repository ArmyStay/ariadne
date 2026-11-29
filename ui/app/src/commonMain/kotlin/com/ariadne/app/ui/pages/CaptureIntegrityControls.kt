package com.ariadne.app.ui.pages

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ariadne.app.AppModel
import com.ariadne.design.*
import com.ariadne.model.*

@Composable
internal fun PaymentChoices(selected: PaymentMethod?, paper: Paper, enabled: Boolean = true, choose: (PaymentMethod) -> Unit) {
    Label("Paid by · ${selected?.label ?: "not specified"}", paper)
    if (enabled) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PaymentMethod.entries.forEach { method ->
            QuietAction(if (selected == method) "${method.label} ✓" else method.label, paper, { choose(method) })
        }
    }
}

@Composable
internal fun CaptureIntegrityControls(capture: Capture, model: AppModel, paper: Paper, readOnly: Boolean = false, attach: Boolean = false) {
    Column(Modifier.fillMaxWidth()) {
        capture.integrityIssues.forEach { issue ->
            val message = when (issue) {
                is IntegrityIssue.Duplicate -> "Possible duplicate frame. A similar photo, amount and merchant were recorded nearby in time."
                is IntegrityIssue.Magnitude -> "${issue.factor}× your usual here. Check the decimal point against the receipt."
                is IntegrityIssue.ReceiptRequired -> "${issue.category.label} needs a receipt photo on this trip."
            }
            Body(message + " Not counted yet.", paper, color = paper.inkSoft)
        }
        if (!readOnly && capture.integrityIssues.any { it !is IntegrityIssue.ReceiptRequired }) {
            QuietAction("I checked the saved amount — count this expense separately", paper, { model.acceptIntegrity(capture.id) })
            Body("Review applies to the saved figure. Save any correction first.", paper, color = paper.inkFaint)
        }
        if (attach && !readOnly && capture.photoPath.isBlank()) {
            val import = rememberPhotoImport(model::attachDetailReceipt,
                { model.photoCaptureUnavailable("Photo import is unavailable on this device.") }, model::photoImportFailed)
            OutlineAction("Attach receipt photo", paper, import)
        }
        Spacer(Modifier.height(8.dp))
        PaymentChoices(capture.paymentMethod, paper, !readOnly) { model.choosePayment(it, capture.id) }
        if (attach) {
            Label("Reimbursable · ${capture.reimbursable?.let { if (it) "yes" else "no" } ?: "unspecified"}", paper)
            if (!readOnly) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                QuietAction("Yes", paper, { model.setReimbursable(capture.id, true) })
                QuietAction("No", paper, { model.setReimbursable(capture.id, false) })
                QuietAction("Unspecified", paper, { model.setReimbursable(capture.id, null) })
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
