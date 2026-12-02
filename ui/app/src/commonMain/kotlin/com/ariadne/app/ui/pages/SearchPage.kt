package com.ariadne.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.AppModel
import com.ariadne.app.AppUiState
import com.ariadne.app.humanDate
import com.ariadne.app.DetailOrigin
import com.ariadne.design.EmptyState
import com.ariadne.design.Body
import com.ariadne.design.Bone
import com.ariadne.design.Glyph
import com.ariadne.design.Label
import com.ariadne.design.NavRow
import com.ariadne.design.SectionBreak
import com.ariadne.design.Numeral
import com.ariadne.design.Masthead
import com.ariadne.design.ScrollRail
import com.ariadne.design.Paper
import com.ariadne.design.Reveal
import com.ariadne.design.Rule
import com.ariadne.design.Title
import com.ariadne.model.Capture
import com.ariadne.model.Money
import com.ariadne.design.tap

/**
 * Page 8 — Search.
 *
 * A single field, ruled underneath, sized like a title. Results are photographs
 * with a price beneath — never text rows, because you recognise the shoe and not
 * the string "Bata Footwear".
 */
@Composable
public fun SearchPage(state: AppUiState, model: AppModel, paper: Paper, wide: Boolean) {
    val focus = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    // The query is pinned at the top and the results take everything below it.
    // It used to be one scrolling column, which left a single result floating in
    // two thirds of white - the page read as an unfinished form rather than as a
    // search. Now the answer area is the body of the page, and it is sized.
    Column(
        Modifier
            .fillMaxSize()
            .background(paper.bg)
            .padding(horizontal = if (wide) 56.dp else Bone.Margin, vertical = 22.dp),
    ) {
        Masthead(
            number = "",
            eyebrow = "The record",
            title = "Remember a thing",
            paper = paper,
        )

        Spacer(Modifier.height(26.dp))

        // The query, set as type rather than as a form field.
        Box(Modifier.fillMaxWidth()) {
            if (state.searchQuery.isEmpty()) {
                Title("shoes · 1200 · THB · 21 Nov", paper, size = 26.sp, color = paper.inkFaint)
            }
            BasicTextField(
                value = state.searchQuery,
                onValueChange = model::search,
                textStyle = TextStyle(
                    fontFamily = Bone.Serif,
                    fontSize = 26.sp,
                    color = paper.ink,
                ),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(paper.ink),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
                    .semantics { contentDescription = "Search the record" },
            )
        }
        Spacer(Modifier.height(12.dp))
        Rule(paper, color = paper.ink)

        Spacer(Modifier.height(24.dp))

        Row(Modifier.fillMaxWidth().weight(1f)) {
        val railScroll = rememberScrollState()
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(railScroll)) {
        when {
            state.searchQuery.isEmpty() -> {
                Body(
                    "Type a shop, a price, a currency, or a day. Everything you kept is in here - " +
                        "including the things you left without an amount. Try ‘taxi receipts from Tuesday’ or ‘meals over ₹1000’. Weekdays mean the most recent occurrence; amount filters use the stated currency.",
                    paper,
                    serif = true,
                    color = paper.inkSoft,
                    size = 16.sp,
                )
                Spacer(Modifier.height(26.dp))
                // Four ways in, each one a real search rather than a caption. An
                // empty page with one sentence in it reads as unfinished; the
                // same page with the four ways to start reads as an index.
                SectionBreak("how you can ask", paper, top = 0.dp)
                listOf(
                    Triple(Glyph.Place, "By the shop", "shoes"),
                    Triple(Glyph.Budget, "By the figure", "1200"),
                    Triple(Glyph.Ledger, "By the currency", "THB"),
                    Triple(Glyph.Date, "By the day", "21"),
                ).forEachIndexed { i, (glyph, label, example) ->
                    Reveal(i, Modifier.fillMaxWidth()) {
                        NavRow(glyph, label, example, paper, onClick = { model.search(example) })
                    }
                    Rule(paper)
                }
            }

            state.searchResults.isEmpty() -> EmptyState(
                title = "Nothing by that name.",
                body = "Try a price, the shop, or the day it happened. Search reads what you " +
                    "typed on the photograph, and what the recogniser read off it.",
                paper = paper,
            )

            else -> {
                Label("${state.searchResults.size} kept", paper, color = paper.inkFaint)
                Spacer(Modifier.height(16.dp))
                state.searchResults.forEachIndexed { i, capture ->
                    Reveal(i) {
                        // A result is a photograph, so it opens the photograph.
                        // The day is one quiet Back away, from the detail page.
                        SearchRow(capture, model, paper) {
                            // Opened from search, so Back returns to the results
                            // with the query still in the field.
                            keyboardController?.hide()
                            model.openDetail(capture.id, from = DetailOrigin.Search)
                        }
                    }
                }
            }
        }
        }
        // The results scroll on their own; the field above never moves.
        ScrollRail(railScroll, paper, Modifier.fillMaxHeight())
        }
    }
}

@Composable
private fun SearchRow(capture: Capture, model: AppModel, paper: Paper, onClick: () -> Unit) {
    val title = model.titleOf(capture)
    Row(
        Modifier.fillMaxWidth().tap("Open this result", onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(58.dp).aspectRatio(1f).border(Bone.Hairline, paper.edge)) {
            PhotoPreview(
                photoPath = capture.photoPath,
                caption = title,
                paper = paper,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Title(title, paper, size = 16.sp)
            Spacer(Modifier.height(3.dp))
            Label(capture.localDate.localizedDate(), paper, color = paper.inkFaint)
        }
        Numeral(
            capture.amountMinor?.let { minor ->
                capture.currency?.let { Money.ofMinor(minor).formatWithSymbol(it) } ?: "—"
            } ?: "—",
            paper,
            color = if (capture.amountMinor == null) paper.inkFaint else paper.ink,
            size = 16.sp,
        )
    }
    Rule(paper, color = paper.edge.copy(alpha = 0.7f))
}
