package com.ariadne.app.ui.pages

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ariadne.app.AppTextKey
import com.ariadne.app.language
import com.ariadne.design.Label
import com.ariadne.design.Paper
import com.ariadne.design.QuietAction
import com.ariadne.model.AmountCandidate
import com.ariadne.model.Money

/** Shared by receipt editing and Close Day. Picking fills a field; Save remains explicit. */
@Composable
internal fun OcrAmountChoices(candidates: List<AmountCandidate>, paper: Paper, onChoose: (AmountCandidate) -> Unit) {
    if (candidates.isEmpty()) return
    val t = language()
    Column {
        Label(t.text(AppTextKey.OcrReadFromPhoto), paper, color = paper.inkFaint)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            candidates.forEachIndexed { index, candidate ->
                val amount = Money.ofMinor(candidate.amountMinor).formatWithSymbol(candidate.currency)
                QuietAction("${index + 1}. $amount ${candidate.currency.code} · ${candidate.confidenceLabel}", paper, { onChoose(candidate) })
            }
        }
    }
}
