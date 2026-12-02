package com.ariadne.app.ui.pages

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.design.Bone
import com.ariadne.design.Body
import com.ariadne.design.Glyph
import com.ariadne.design.Icon
import com.ariadne.design.Label
import com.ariadne.design.Motion
import com.ariadne.design.Numeral
import androidx.compose.ui.semantics.selected
import com.ariadne.app.SetupLanguage
import com.ariadne.design.Optical
import com.ariadne.design.Paper
import com.ariadne.design.Rule
import com.ariadne.design.Title
import com.ariadne.design.motionSpec
import com.ariadne.model.CurrencyCatalog
import com.ariadne.model.CurrencyOption
import com.ariadne.design.tap

/**
 * The currency, chosen rather than spelled.
 *
 * A three-letter box accepted anything, including `ABC`, and a row of six fixed
 * chips could not reach a trip in JPY. This is the middle: the sixty-seven codes
 * the arithmetic already understands, searchable by code or by name, with the
 * current one stated on the row so the person can see what they are changing.
 *
 * The list unfolds inside the page rather than in a dialog. A sheet that covers
 * the page is a second place the app can be, and this app is a book: an index
 * that opens below its heading is what a book does.
 */
@Composable
public fun CurrencyField(
    label: String,
    code: String,
    paper: Paper,
    note: String? = null,
    glyph: Glyph = Glyph.Budget,
    onChoose: (String) -> Unit,
) {
    var open by remember(label) { mutableStateOf(false) }
    var query by remember(label) { mutableStateOf("") }
    val chosen = CurrencyCatalog.of(code)

    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .tap("Choose a currency") { open = !open }
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(glyph, paper, size = 16.dp, color = paper.inkSoft)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Title(label, paper, size = 17.sp)
                Spacer(Modifier.height(3.dp))
                Label(
                    note ?: (chosen?.name ?: "a code outside the catalogue"),
                    paper,
                    color = paper.inkFaint,
                    size = 9.sp,
                    tracking = 1.1.sp,
                )
            }
            Numeral(code, paper, size = 18.sp, weight = FontWeight.Medium, color = paper.ink)
            Spacer(Modifier.width(8.dp))
            Icon(Glyph.Edit, paper, size = 14.dp, color = paper.inkFaint)
        }

        AnimatedVisibility(
            visible = open,
            enter = expandVertically(motionSpec(Motion.Reveal)) + fadeIn(motionSpec(Motion.Reveal)),
            exit = shrinkVertically(motionSpec(Motion.Reveal)) + fadeOut(motionSpec(Motion.Reveal)),
        ) {
            Column(Modifier.fillMaxWidth()) {
                CurrencySearchLine(query, paper) { query = it }
                val results = CurrencyCatalog.search(query, limit = 6)
                if (results.isEmpty()) {
                    Body(
                        if (query.trim().length == 3) "No name here for “$query” — choose it below to use the code as it is."
                        else "Nothing matches “$query”. Type the three-letter code to use it as it is.",
                        paper,
                        color = paper.inkFaint,
                        size = 12.sp,
                        lineHeight = 18.sp,
                    )
                } else {
                    results.forEach { option ->
                        CurrencyRow(
                            option = option,
                            selected = option.code == code,
                            paper = paper,
                            onTap = {
                                onChoose(option.code)
                                open = false
                                query = ""
                            },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                // A code this build has no name for is still a currency, and typing it
                // is how somebody in a country the catalogue forgot gets anywhere. The
                // old field called its own list "the codes the arithmetic reads" and
                // stopped there, which made the app the authority on which money exists.
                Column(
                    Modifier.fillMaxWidth(),
                ) {
                    val typed = query.trim().uppercase()
                    val unknown = typed.takeIf { it.length == 3 && it.all { c -> c in 'A'..'Z' } }
                        ?.takeIf { CurrencyCatalog.of(it) == null }
                    if (unknown != null && unknown != code) {
                        CurrencyRow(
                            option = CurrencyOption(code = unknown, name = "Not in this build's list", symbol = ""),
                            selected = false,
                            paper = paper,
                            onTap = {
                                onChoose(unknown)
                                open = false
                                query = ""
                            },
                        )
                    }
                    Label(
                        "the ${CurrencyCatalog.all.size} named here · any other three-letter code works",
                        paper,
                        color = paper.inkFaint,
                        size = 9.sp,
                        tracking = 1.2.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Body(
                        "Everything the arithmetic understands is a code, not a list. The names are here to help you find one.",
                        paper,
                        color = paper.inkFaint,
                        size = 12.sp,
                        lineHeight = 18.sp,
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
        }

        Rule(paper)
    }
}

/** One line of search, ruled like every other field in the book. */
@Composable
internal fun CurrencySearchLine(query: String, paper: Paper, onChange: (String) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth()) {
            if (query.isEmpty()) {
                Body("Search by code or name", paper, color = paper.inkFaint, size = 15.sp)
            }
            BasicTextField(
                value = query,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = Bone.Sans,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = Optical.bodyTracking,
                    color = paper.ink,
                ),
                cursorBrush = SolidColor(paper.blue),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Search currencies" },
            )
        }
        Spacer(Modifier.height(8.dp))
        Rule(paper, color = paper.edgeStrong)
        Spacer(Modifier.height(4.dp))
    }
}

/** One currency, as a printable row: code, name, sign. */
@Composable
internal fun CurrencyRow(
    option: CurrencyOption,
    selected: Boolean,
    paper: Paper,
    note: String? = null,
    onTap: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .tap("Choose ${option.code}", onClick = onTap)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(44.dp)) {
            Numeral(
                option.code,
                paper,
                size = 13.sp,
                weight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) paper.blue else paper.ink,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Body(
                option.name,
                paper,
                color = paper.inkSoft,
                size = 13.sp,
            )
            if (note != null) {
                Spacer(Modifier.height(2.dp))
                Label(note, paper, color = paper.blue, size = 9.sp, tracking = 0.8.sp)
            }
        }
        Label(option.symbol, paper, color = paper.inkFaint, size = 10.sp, tracking = 1.2.sp)
        if (selected) {
            Spacer(Modifier.width(10.dp))
            // A short blue tab under the code: the one mark that says "this one",
            // in the palette's only chromatic value.
            Box(Modifier.width(14.dp).height(2.dp).background(paper.blue))
        }
    }
}

/**
 * The language, chosen in the same row the currencies are.
 *
 * Settings used to answer "which language" twice: once here, as a row, and once
 * immediately below inside the setup card — a second field, its own Save button, and
 * a bundled typeface for every script. Two designs for one preference, one of them
 * shouting. This is the row: what the app is set to, and a list that unfolds under
 * it when asked, exactly like the currency above and below it.
 *
 * The native names are set in the app's own reading typeface. The bundled scripts
 * are worth their weight on the setup page, where somebody who cannot read English
 * still has to find their language; inside a list of eight, Latin names in a Latin
 * face read as one column instead of four alphabets in a sampler.
 */
@Composable
public fun LanguageField(
    language: String,
    paper: Paper,
    onChoose: (String) -> Unit,
) {
    var open by remember(language) { mutableStateOf(false) }
    val chosen = SetupLanguage.of(language)

    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .tap("Choose a language") { open = !open }
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Glyph.Ledger, paper, size = 16.dp, color = paper.inkSoft)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Title("Language", paper, size = 17.sp)
                Spacer(Modifier.height(3.dp))
                Label(
                    when {
                        chosen == null || chosen.tag == "en" -> "English · the whole interface"
                        SetupLanguage.isTranslated(chosen.tag) -> "Written out for the setup pages"
                        else -> "Listed, not written out yet"
                    },
                    paper,
                    color = paper.inkFaint,
                    size = 9.sp,
                    tracking = 1.1.sp,
                )
            }
            Numeral(chosen?.nativeName ?: "English", paper, size = 15.sp, weight = FontWeight.Medium, color = paper.ink)
            Spacer(Modifier.width(8.dp))
            Icon(Glyph.Edit, paper, size = 14.dp, color = paper.inkFaint)
        }

        AnimatedVisibility(
            visible = open,
            enter = expandVertically(motionSpec(Motion.Reveal)) + fadeIn(motionSpec(Motion.Reveal)),
            exit = shrinkVertically(motionSpec(Motion.Reveal)) + fadeOut(motionSpec(Motion.Reveal)),
        ) {
            Column(Modifier.fillMaxWidth()) {
                // A list of eighty languages is a wall; a search is a door. The query
                // matches the name in the language's own script, which is what somebody
                // who cannot read English is actually looking for.
                var languageQuery by remember(language) { mutableStateOf("") }
                CurrencySearchLine(languageQuery, paper) { languageQuery = it.take(40) }
                Spacer(Modifier.height(4.dp))

                val results = SetupLanguage.search(languageQuery)
                val translated = results.filter { SetupLanguage.isTranslated(it.tag) }
                val pending = results.filter { !SetupLanguage.isTranslated(it.tag) }

                translated.forEach { item -> LanguageRow(item, item.tag == language, paper) {
                    onChoose(item.tag)
                    open = false
                } }

                if (pending.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Label(
                        "not written out yet",
                        paper,
                        color = paper.inkFaint,
                        size = 9.sp,
                        tracking = 1.3.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    pending.take(24).forEach { item ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                                .padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Body(item.nativeName, paper, size = 14.sp, color = paper.inkFaint)
                            Spacer(Modifier.weight(1f))
                            Label("soon", paper, color = paper.inkFaint, size = 9.sp, tracking = 1.1.sp)
                        }
                    }
                    if (pending.size > 24) {
                        Body(
                            "and ${pending.size - 24} more — type to narrow the list",
                            paper,
                            color = paper.inkFaint,
                            size = 11.sp,
                        )
                    }
                }
                if (results.isEmpty()) {
                    Body(
                        "No language here is written that way. The setup pages and the core flow are translated " +
                            "into ${SetupLanguage.translated.size}; the other names are listed as their speakers write them.",
                        paper,
                        color = paper.inkFaint,
                        size = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
                Spacer(Modifier.height(8.dp))
                // The same honesty the setup page prints: the translation is partial,
                // and a preference that promises a language the app only half speaks is
                // worse than one that says so.
                Body(
                    "${SetupLanguage.translated.size} languages are written out, for the setup pages. " +
                        "The rest of the interface is English, and the list above says which is which.",
                    paper,
                    color = paper.inkFaint,
                    size = 12.sp,
                    lineHeight = 17.sp,
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

/** One language that can actually be chosen, with its own name in its own script. */
@Composable
private fun LanguageRow(
    item: SetupLanguage,
    selected: Boolean,
    paper: Paper,
    onTap: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .tap(item.nativeName, onClick = onTap)
            .semantics { this.selected = selected }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Body(item.nativeName, paper, size = 15.sp, color = paper.ink)
        Spacer(Modifier.width(10.dp))
        Label(item.tag, paper, color = paper.inkFaint, size = 9.sp, tracking = 1.1.sp)
        Spacer(Modifier.weight(1f))
        if (selected) Icon(Glyph.Done, paper, size = 15.dp, color = paper.blue)
    }
    Rule(paper, color = paper.edge.copy(alpha = 0.6f))
}
