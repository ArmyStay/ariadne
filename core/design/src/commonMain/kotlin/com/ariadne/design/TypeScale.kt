package com.ariadne.design

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * The type scale, by role.
 *
 * Before these existed, every page decided for itself: a "page title" was sometimes
 * the upright condensed serif and sometimes the italic one, a card title was
 * sometimes serif at 19 and sometimes sans at 15, and money was set in four
 * different faces depending on which page was printing it. None of those choices is
 * wrong on its own; together they made one product look like four.
 *
 * So there are exactly four roles, and a page picks a role rather than a face:
 *
 * | Role | Face | Size | Where |
 * | --- | --- | --- | --- |
 * | [PageTitle] | Instrument Serif **italic** | 34–56 | One per page, sentence case. |
 * | [RowTitle] | Inter Tight **semibold** | 17–18 | Card titles, row names, day labels, section headings. |
 * | [Money] | Inter Tight, tabular | 13–40 | Every figure that is a price. |
 * | [EyebrowLabel] | Inter Tight, tracked caps | 11 | The only place capitals are allowed. |
 *
 * Money keeps one more rule: the Home hero may set the trip total in the display
 * serif, because at 40sp it is a headline and is read as one — but never with
 * negative tracking, and never with tabular figures switched off.
 */

/**
 * A page's one headline. Italic display serif, sentence case, never tracked negative
 * (italic swashes collide when they are pulled together).
 */
@Composable
public fun PageTitle(
    text: String,
    paper: Paper,
    modifier: Modifier = Modifier,
    size: TextUnit = Bone.display,
    color: Color = paper.ink,
    align: TextAlign = TextAlign.Start,
) {
    Text(
        text = text,
        style = TextStyle(
            fontFamily = Bone.Serif,
            fontSize = size,
            lineHeight = size * 1.04f,
            fontWeight = FontWeight.Normal,
            fontStyle = FontStyle.Italic,
            letterSpacing = Optical.italicTracking,
        ),
        color = color,
        textAlign = align,
        modifier = modifier,
    )
}

/**
 * A name in a list: a card title, a row title, a day label, a section heading.
 * Sans, semibold, 17sp — never the condensed serif, which at 17px reads as a
 * masthead that has been shrunk until it is hard to read.
 */
@Composable
public fun RowTitle(
    text: String,
    paper: Paper,
    modifier: Modifier = Modifier,
    size: TextUnit = 17.sp,
    color: Color = paper.ink,
    maxLines: Int = 2,
    align: TextAlign = TextAlign.Start,
) {
    Text(
        text = text,
        style = TextStyle(
            fontFamily = Bone.Sans,
            fontSize = size,
            lineHeight = size * 1.28f,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.1).sp,
        ),
        color = color,
        textAlign = align,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/**
 * An amount. Sans, tabular, medium — the same face on the timeline row, in the
 * stats card, on the photograph's page and in the register, so a column of figures
 * lines up digit for digit wherever it is printed.
 */
@Composable
public fun Money(
    text: String,
    paper: Paper,
    modifier: Modifier = Modifier,
    size: TextUnit = 15.sp,
    color: Color = paper.ink,
    weight: FontWeight = FontWeight.Medium,
    align: TextAlign = TextAlign.Start,
    /** The hero of a page may be set in the serif. Never below 34sp, never tracked. */
    display: Boolean = false,
) {
    Text(
        text = text,
        style = TextStyle(
            fontFamily = if (display) Bone.Serif else Bone.Sans,
            fontSize = size,
            lineHeight = size * 1.16f,
            fontWeight = if (display) FontWeight.Normal else weight,
            fontStyle = FontStyle.Normal,
            fontFeatureSettings = if (display) null else "tnum",
            // A display serif figure is given air rather than pulled tight: at 40px
            // with negative tracking a long amount closes up and the digits touch.
            letterSpacing = if (display) 0.sp else (-0.2).sp,
        ),
        color = color,
        textAlign = align,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Visible,
        modifier = modifier,
    )
}

/**
 * An eyebrow and nothing else. This is the only role allowed to set capitals: 11sp,
 * 1.5sp tracking, medium. Buttons, chips, status marks and dock labels are all
 * sentence case now — a screen where every second word is shouted in caps has no
 * quiet left for the words that matter.
 */
@Composable
public fun EyebrowLabel(
    text: String,
    paper: Paper,
    modifier: Modifier = Modifier,
    color: Color = paper.inkSoft,
) {
    Text(
        text = text.uppercase(),
        style = TextStyle(
            fontFamily = LocalReadingTypeface.current ?: Bone.Sans,
            fontSize = 11.sp,
            lineHeight = 15.4.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.5.sp,
        ),
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}
