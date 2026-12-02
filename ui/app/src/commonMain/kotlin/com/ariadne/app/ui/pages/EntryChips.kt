package com.ariadne.app.ui.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.categoryKey
import com.ariadne.app.language
import com.ariadne.design.Bone
import com.ariadne.design.Body
import com.ariadne.design.Paper
import com.ariadne.design.Rule
import com.ariadne.design.SelectableChip
import com.ariadne.model.Category
import com.ariadne.model.CurrencyCatalog
import com.ariadne.model.PaymentMethod

/**
 * The three chip rows an expense is described with — what it was, the money it is in,
 * and who it is owed to.
 *
 * These are shared by the photograph's page and by Add Expense, and that is the point:
 * the same question was being asked twice with two different sets of chips (a flat,
 * letter-spaced rectangle here, a navy pill there), so a category looked like one kind
 * of thing on one page and another kind on the next. One control, one look, one set of
 * words.
 *
 * Every row is a [FlowRow] at 8dp across and 10dp down: a chip never wraps mid-word,
 * and the rows breathe without a fixed grid pushing the widest label to the edge.
 * Selection is navy, with the same navy in the tick ([SelectableChip]); the chips are
 * 48dp tall, so the print can stay small and the target can stay a finger's width.
 *
 * Order matters and is not alphabetical: the catalogue's own order roughly follows a
 * day (a coffee before a museum), and the currency row leads with the code actually on
 * this expense, then the trip's own base currency, then the travel defaults — which is
 * what keeps JPY on the row for a trip to Japan even when the receipt in hand is in THB.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CategoryChips(
    selected: Category?,
    paper: Paper,
    enabled: Boolean = true,
    onSelect: (Category) -> Unit,
) {
    val t = language()
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Category.entries.forEach { category ->
            SelectableChip(
                label = t.text(categoryKey(category)),
                selected = category == selected,
                paper = paper,
                enabled = enabled,
            ) {
                // Tapping the chosen chip again clears the claim — the model toggles
                // it — because a category is a decision a person made and can unmake
                // without opening a menu.
                onSelect(category)
            }
        }
    }
}

/**
 * The currency row: four codes, the useful ones first.
 *
 * [CurrencyCatalog.shortlist] takes the codes that matter, in order, and tops the row
 * up from the catalogue, so the row is the same width on every entry. The expense's
 * own code comes first and the trip's base currency second; a trip created in JPY can
 * therefore always be switched back to JPY here.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CurrencyPicker(
    selected: String,
    paper: Paper,
    tripCurrency: String?,
    enabled: Boolean = true,
    onSelect: (String) -> Unit,
) {
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val codes = CurrencyCatalog.shortlist(selected, tripCurrency)
    Column(Modifier.fillMaxWidth()) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            codes.forEach { code ->
                SelectableChip(
                    label = code,
                    selected = code == selected,
                    paper = paper,
                    enabled = enabled,
                ) { onSelect(code) }
            }
            // The fourth chip is no longer a guess from the catalogue: it opens the
            // search. Sixty-six currencies used to be the whole reachable world here,
            // and a receipt from Tbilisi had no chip and no door.
            SelectableChip(
                label = if (selected !in codes) selected else "Other…",
                selected = selected !in codes || searching,
                paper = paper,
                enabled = enabled,
            ) { searching = !searching; query = "" }
        }
        if (searching) {
            Spacer(Modifier.height(10.dp))
            CurrencySearchField(query, paper, enabled) { query = it }
            Spacer(Modifier.height(6.dp))
            val matches = CurrencyCatalog.search(query, limit = if (query.isBlank()) 4 else 6)
            if (matches.isEmpty()) {
                Body(
                    "No currency here is called that. A three-letter code still works: " +
                        "it is read from the receipt, whatever the list holds.",
                    paper,
                    color = paper.inkFaint,
                    size = 12.sp,
                    lineHeight = 17.sp,
                )
            } else {
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    matches.forEach { option ->
                        SelectableChip(
                            label = option.code,
                            selected = option.code == selected,
                            paper = paper,
                            enabled = enabled,
                        ) {
                            onSelect(option.code)
                            searching = false
                            query = ""
                        }
                    }
                }
            }
        }
    }
}

/**
 * One line of search, ruled like every other field.
 *
 * Local to this file rather than shared with the settings picker: the settings field
 * searches a row list with names and symbols, this one searches for four chips, and the
 * two were only ever going to diverge.
 */
@Composable
private fun CurrencySearchField(query: String, paper: Paper, enabled: Boolean, onChange: (String) -> Unit) {
    Box(Modifier.fillMaxWidth()) {
        if (query.isEmpty()) {
            Body("Search by code or name", paper, color = paper.inkFaint, size = 14.sp)
        }
        BasicTextField(
            value = query,
            onValueChange = { onChange(it.take(40)) },
            enabled = enabled,
            singleLine = true,
            textStyle = TextStyle(fontFamily = Bone.Sans, color = paper.ink, fontSize = 14.sp),
            cursorBrush = SolidColor(paper.blue),
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "Search currencies" },
        )
    }
    Spacer(Modifier.height(6.dp))
    Rule(paper, color = paper.edge)
}

/**
 * Paid by: cash or card, nothing else.
 *
 * A third option ("other") would be a chip meaning "we do not know", and the app
 * already has a way to say that — no chip chosen. Two chips also mean the row never
 * needs a second line at a large font scale.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PaidByChips(
    selected: PaymentMethod?,
    paper: Paper,
    enabled: Boolean = true,
    onSelect: (PaymentMethod) -> Unit,
) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PaymentMethod.entries.forEach { method ->
            SelectableChip(
                label = method.label,
                selected = selected == method,
                paper = paper,
                enabled = enabled,
            ) { onSelect(method) }
        }
    }
}

/**
 * Reimbursable, as three states in one row.
 *
 * The model stores `null` for "not said", and that is the resting state: most expenses
 * are nobody's to repay. It used to be a label reading "Reimbursable · unspecified"
 * over three underlined words, which asked a person to parse a boolean and then hunt
 * for the control. Three chips say the same thing and can be read at a glance.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReimbursableChips(
    selected: Boolean?,
    paper: Paper,
    enabled: Boolean = true,
    onSelect: (Boolean?) -> Unit,
) {
    val options = listOf<Pair<String, Boolean?>>(
        "Not said" to null,
        "Yes" to true,
        "No" to false,
    )
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        options.forEach { (label, value) ->
            SelectableChip(
                label = label,
                selected = selected == value,
                paper = paper,
                enabled = enabled,
            ) { onSelect(value) }
        }
    }
}
