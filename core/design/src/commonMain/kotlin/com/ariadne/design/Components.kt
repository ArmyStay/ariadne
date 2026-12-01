package com.ariadne.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The component set, in the language of the reference.
 *
 * Six things: a rule, a label, two text styles, a numeral, and four kinds of
 * control (filled button, outlined field, quiet link, ink block). Every page is
 * built from those, which is why the app reads as one printed object rather than
 * a pile of widgets.
 *
 * The one rule worth stating: **blue appears once per surface**, on the single
 * action that finishes the page. If two things are blue, one of them is wrong.
 */

private fun shape(radius: Dp) = RoundedCornerShape(radius)

@Composable
public fun Eyebrow(
    text: String,
    paper: Paper,
    modifier: Modifier = Modifier,
    number: String? = null,
    color: Color = paper.inkSoft,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (!number.isNullOrBlank()) {
            EyebrowLabel(number, paper, color = paper.inkFaint)
            Spacer(Modifier.width(10.dp))
            Box(Modifier.width(18.dp).height(Bone.Hairline).background(paper.edgeStrong))
            Spacer(Modifier.width(10.dp))
        }
        // The one place capitals are allowed: 11sp, 1.5sp, medium — see [EyebrowLabel].
        EyebrowLabel(text, paper, color = color)
    }
}

/** A hairline. */
@Composable
public fun Rule(
    paper: Paper,
    modifier: Modifier = Modifier,
    color: Color = paper.edge,
    thickness: Dp = Bone.Hairline,
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(thickness)
            .background(color)
            // Rules are drawn lines: without this a screen reader announces nothing
            // where the eye sees a divider.
            .semantics { contentDescription = "Rule line" },
    )
}

/** A short rule that marks a section without spanning the page. */
@Composable
public fun Tick(paper: Paper, width: Dp = 28.dp, color: Color = paper.ink) {
    Box(
        Modifier
            .width(width)
            .height(2.dp)
            .background(color)
            .semantics { contentDescription = "Tick mark" },
    )
}

/**
 * A field name or a tab: sans, medium, 12sp, sentence case.
 *
 * This used to shout. Every field name, every button, every chip and every dock label
 * was set in capitals at 10sp with 1.5sp of tracking, so a page of six controls read as
 * six announcements and there was no quiet left for the one word that mattered. Capitals
 * now belong to [EyebrowLabel] alone — 11sp, tracked, one per page — and everything a
 * person presses or reads as a name is written the way they would say it.
 *
 * [tracking] survives only so a caller can ask for the old voice deliberately. Nothing
 * in the app should.
 */
@Composable
public fun Label(
    text: String,
    paper: Paper,
    color: Color = paper.inkSoft,
    modifier: Modifier = Modifier,
    size: TextUnit = Bone.label,
    tracking: TextUnit = Bone.labelTracking,
) {
    Text(
        text = text,
        style = TextStyle(
            fontFamily = LocalReadingTypeface.current ?: Bone.Sans,
            fontSize = size,
            letterSpacing = tracking,
            fontWeight = FontWeight.Medium,
            lineHeight = size * 1.4f,
        ),
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/** Running text. */
@Composable
public fun Body(
    text: String,
    paper: Paper,
    color: Color = paper.inkMid,
    size: TextUnit = Bone.body,
    serif: Boolean = false,
    italic: Boolean = false,
    align: TextAlign = TextAlign.Start,
    lineHeight: TextUnit = size * 1.62f,
    tnum: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val useItalic = italic && (!serif || size.value >= 24f)
    Text(
        text = text,
        style = TextStyle(
            fontFamily = LocalReadingTypeface.current ?: if (serif) Bone.Serif else Bone.Sans,
            fontSize = size,
            lineHeight = lineHeight,
            fontWeight = FontWeight.Normal,
            fontStyle = if (useItalic) FontStyle.Italic else FontStyle.Normal,
            fontFeatureSettings = if (tnum) "tnum" else null,
            letterSpacing = when {
                serif && useItalic -> Optical.italicTracking
                serif -> Optical.headingTracking
                else -> Optical.bodyTracking
            },
        ),
        color = color,
        textAlign = align,
        modifier = modifier,
    )
}

/**
 * A headline. Instrument Serif, set large, tracked tight. This is the element
 * that carries every page — if a page has no headline it has no voice.
 */
@Composable
public fun Title(
    text: String,
    paper: Paper,
    color: Color = paper.ink,
    size: TextUnit = Bone.title,
    italic: Boolean = false,
    modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.Start,
    lineHeight: TextUnit = size * 1.04f,
    tnum: Boolean = false,
) {
    // Italic serif is reserved for display/accent words (>= 24sp) and never tracked negative.
    val useItalic = italic && size.value >= 24f
    // And the display serif is reserved for display sizes. Below 24sp this is a card
    // title, a row name, a day label or a section heading — the things that are read
    // many times per page — and the high-contrast serif set small reads as a masthead
    // that has been shrunk until it is hard to read rather than as a name. Sans,
    // semibold, from the same family as the body: one book, two voices.
    val displayFace = size.value >= 24f
    Text(
        text = text,
        style = TextStyle(
            fontFamily = LocalReadingTypeface.current ?: if (displayFace) Bone.Serif else Bone.Sans,
            fontSize = size,
            fontWeight = if (displayFace) FontWeight.Normal else FontWeight.SemiBold,
            lineHeight = lineHeight,
            fontStyle = if (useItalic) FontStyle.Italic else FontStyle.Normal,
            fontFeatureSettings = if (tnum) "tnum" else null,
            letterSpacing = when {
                useItalic -> Optical.italicTracking
                size.value >= 36f -> Optical.displayTracking
                size.value >= 24f -> Optical.titleTracking
                else -> Optical.headingTracking
            },
        ),
        color = color,
        textAlign = align,
        modifier = modifier,
    )
}

/** A tracked-out italic headline, used where a page wants to whisper grandly. */
@Composable
public fun Display(
    text: String,
    paper: Paper,
    color: Color = paper.ink,
    size: TextUnit = Bone.display,
    modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.Start,
) {
    Title(text, paper, color, size, italic = true, modifier = modifier, align = align)
}

/**
 * A number. Tabular figures so a column of amounts never shifts by a pixel when
 * one of them updates — the single most important detail in a ledger.
 */
@Composable
public fun Numeral(
    text: String,
    paper: Paper,
    color: Color = paper.ink,
    size: TextUnit = Bone.monoLarge,
    weight: FontWeight = FontWeight.Medium,
    modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.Start,
    maxLines: Int = 1,
    serif: Boolean = false,
) {
    Text(
        text = text,
        style = TextStyle(
            // The ledger's figures are the grotesque, tabular, so a column of
            // amounts lines up digit for digit. A *headline* figure — the day's
            // total under its date, the sum at the top of a page — is set in the
            // serif instead, because at 32px and above it is read as a headline
            // and a column of them never has to align with anything.
            fontFamily = if (serif) Bone.Serif else Bone.Mono,
            fontSize = size,
            lineHeight = size * 1.1f,
            fontWeight = if (serif) FontWeight.Normal else weight,
            fontFeatureSettings = "tnum",
            letterSpacing = when {
                serif && size.value >= 34f -> Optical.displayTracking
                serif -> Optical.titleTracking
                size.value >= 34f -> Optical.numeralTracking
                else -> (-0.2).sp
            },
        ),
        color = color,
        textAlign = align,
        maxLines = maxLines,
        softWrap = false,
        // Never ellipsised. A numeral is an amount, and "₹7,395.00 L…" is not an
        // amount — it is a number with its meaning cut off. The layout around a
        // numeral is what has to make room; when it cannot, drawing the figure
        // past its box is a visible mistake that gets fixed, where an ellipsis is
        // an invisible one that ships.
        overflow = TextOverflow.Visible,
        modifier = modifier,
    )
}

/**
 * The primary action: a blue bar with the type tracked out like a page footer.
 *
 * Square-cornered, full width, and it sits at the *edge* of its container rather
 * than floating in the middle of a padded card. Material's default is a 12dp
 * rounded filled button centred in a gutter; this is a ruled bar that belongs to
 * the page, which is why it reads as print rather than as a widget.
 */
@Composable
public fun Action(
    text: String,
    paper: Paper,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    enabled: Boolean = true,
    fill: Boolean = true,
    /**
     * A glyph inside the button. The shutter is the product, and a word alone in
     * a blue block was doing the least interesting possible version of that.
     */
    icon: Glyph? = null,
    /**
     * The corner radius. Defaults to the enclosing container's nested corner radius
     * (`outer - inset`, clamped to 2 dp) when inside a rounded card/sheet, or 2 dp
     * when sitting directly on a ruled page.
     */
    corner: Dp = LocalContainerInnerRadius.current ?: Bone.HairlineRadius,
) {
    // A blue action claims its surface's one blue. Disabled actions are drawn on
    // sunk paper, so they do not claim it: an inert bar is not the thing to do.
    if (accent && enabled) ClaimAccent(text)
    val bg = when {
        !enabled -> paper.sunk
        accent || fill -> paper.blue
        else -> paper.ink
    }
    val fg = when {
        !enabled -> paper.inkFaint
        else -> paper.onBlue
    }
    val actionShape = shape(corner)
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = Bone.ButtonHeight)
            .clip(actionShape)
            .background(bg, actionShape)
            .tap(text, enabled = enabled) { onClick() }
            .semantics { contentDescription = text }
            .padding(horizontal = 20.dp, vertical = 17.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Sentence case, 15sp semibold: the filled action is a sentence a person acts
        // on, not a placard. 11sp capitals with 2sp of tracking made every button in
        // the app shout at the same volume, including the ones that were not important.
        if (icon == null) {
            Text(
                text = text,
                style = TextStyle(
                    fontFamily = LocalReadingTypeface.current ?: Bone.Sans,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.1.sp,
                ),
                color = fg,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        } else {
            androidx.compose.foundation.layout.Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, paper, size = 17.dp, color = fg)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = text,
                    style = TextStyle(
                        fontFamily = LocalReadingTypeface.current ?: Bone.Sans,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.1.sp,
                    ),
                    color = fg,
                    maxLines = 2,
                )
            }
        }
    }
}

/** A secondary action: an outlined block in ink. Same shape, no colour. */
@Composable
public fun OutlineAction(
    text: String,
    paper: Paper,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    corner: Dp = LocalContainerInnerRadius.current ?: 2.dp,
) {
    val actionShape = shape(corner)
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = Bone.ButtonHeight)
            .clip(actionShape)
            .border(Bone.Hairline, if (enabled) paper.edgeStrong else paper.edge, actionShape)
            .tap(text, enabled = enabled) { onClick() }
            .semantics { contentDescription = text }
            .padding(horizontal = 20.dp, vertical = 17.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            // Sentence case and 15sp: a second action is a sentence a person reads,
            // not a placard. Capitals and 2sp of tracking are the eyebrow's voice.
            text = text,
            style = TextStyle(
                fontFamily = LocalReadingTypeface.current ?: Bone.Sans,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.1.sp,
            ),
            color = if (enabled) paper.ink else paper.inkFaint,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

/**
 * A quiet action: small uppercase type with a hairline under it. This is how the
 * reference marks "back", "share", "skip" — present, never competing.
 */
@Composable
public fun QuietAction(
    text: String,
    paper: Paper,
    onClick: () -> Unit,
    color: Color = Color.Unspecified,
    modifier: Modifier = Modifier,
    underline: Boolean = true,
) {
    val c = if (color == Color.Unspecified) paper.inkMid else color
    // The whole control is 44dp square-ish even though the mark is small: a quiet
    // action is quiet in weight, not in the area a thumb has to find, and at 200%
    // text the box grows with the label rather than clipping it.
    Box(
        modifier
            .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
            .tap(text) { onClick() }
            .semantics { contentDescription = text }
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Column {
            // 13sp sentence case over a full-weight rule. It read as a caption before
            // because it was set as one: 10sp capitals, 1.4sp apart, which is the
            // eyebrow's voice and not a control's. The rule under it is what makes it
            // pressable, and a rule is cheap.
            Label(text, paper, color = c, size = 13.sp, tracking = 0.1.sp)
            if (underline) {
                Spacer(Modifier.height(4.dp))
                Box(Modifier.width(if (text.length > 8) 44.dp else 26.dp).height(1.5.dp).background(c))
            }
        }
    }
}

/** A text-link in blue. Used for "Forgot password?"-shaped things. */
@Composable
public fun LinkAction(
    text: String,
    paper: Paper,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .tap(text) { onClick() }
            .semantics { contentDescription = text }
            .padding(vertical = 6.dp),
    ) {
        Text(
            text = text,
            style = TextStyle(
                fontFamily = LocalReadingTypeface.current ?: Bone.Sans,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.2.sp,
            ),
            color = paper.blue,
        )
    }
}

/**
 * A field, as the reference draws one: 52dp tall, white on paper, hairline edge,
 * label inside. Not a Material text field — no floating label, no underline.
 */
@Composable
public fun Field(
    label: String,
    paper: Paper,
    value: String = "",
    placeholder: String = "",
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    emphasised: Boolean = false,
) {
    Column(
        modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .tap(label) { onClick() }
                        .semantics { contentDescription = label }
                } else {
                    Modifier
                }
            )
            .padding(vertical = 12.dp),
    ) {
        Label(label, paper, color = paper.inkFaint, size = 9.sp, tracking = 1.6.sp)
        Spacer(Modifier.height(7.dp))
        Text(
            text = value.ifEmpty { placeholder },
            style = TextStyle(
                fontFamily = LocalReadingTypeface.current ?: Bone.Sans,
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = Optical.bodyTracking,
            ),
            color = if (value.isEmpty()) paper.inkFaint else paper.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(9.dp))
        // The rule *is* the field. A rounded 52dp box with an inset label is the
        // default shape every generated form uses; a labelled hairline is not.
        Rule(paper, color = if (emphasised) paper.edgeStrong else paper.edge)
    }
}

/**
 * A tag: "OPEN", "3 WAITING", a count.
 *
 * Square, not a capsule. Capsules are the single most over-used shape in
 * generated interfaces; a rule-bordered rectangle on paper is what a printed
 * index uses, and it sits beside hairlines instead of fighting them.
 */
@Composable
public fun Pill(
    text: String,
    paper: Paper,
    tone: PillTone = PillTone.Quiet,
) {
    val bg = when (tone) {
        PillTone.Quiet -> Color.Transparent
        PillTone.Blue -> paper.blueWash
        PillTone.Ink -> paper.ink
    }
    val edge = when (tone) {
        PillTone.Quiet -> paper.edgeStrong
        PillTone.Blue -> paper.blueEdge
        PillTone.Ink -> paper.ink
    }
    val fg = when (tone) {
        PillTone.Quiet -> paper.inkSoft
        PillTone.Blue -> paper.blue
        PillTone.Ink -> paper.onBlue
    }
    Box(
        Modifier
            .background(bg, shape(1.dp))
            .border(Bone.Hairline, edge, shape(1.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Label(text, paper, color = fg, size = 9.sp, tracking = 1.3.sp)
    }
}

public enum class PillTone { Quiet, Blue, Ink }

/**
 * A state a row wears: "Closed", "Counted", "Open", "Today", "Upcoming".
 *
 * [Pill] is a ruled tag — a rectangle with an edge, which is what a printed index
 * puts beside a comma. This is the other mark: the state of a day, set as a stamp
 * beside its date rather than as something to press.
 *
 * Five states, five treatments, because one grey capsule for all of them was a
 * capsule that told nobody anything:
 *
 * | State | Mark |
 * | --- | --- |
 * | Closed | navy tint, with a tick |
 * | Counted | navy outline, with a tick |
 * | Open | plain outline |
 * | Today | brass fill |
 * | Upcoming | muted text, no mark at all |
 *
 * Sentence case, not capitals: capitals are for eyebrows now (see [EyebrowLabel]).
 */
@Composable
public fun StatusTag(
    text: String,
    paper: Paper,
    tone: PillTone = PillTone.Blue,
    /** The state being worn. [DayMark.Upcoming] draws no pill. */
    mark: DayMark = DayMark.Open,
) {
    if (mark == DayMark.Upcoming) {
        // A day that has not happened yet is not badged. A badge would say "this is
        // a state of the record"; the honest mark for the future is plain quiet text.
        Label(
            text,
            paper,
            color = paper.inkFaint,
            size = 11.sp,
            tracking = 0.sp,
        )
        return
    }
    val pillShape = shape(Bone.RadiusFull)
    val (bg, edge, fg) = when (mark) {
        DayMark.Closed -> Triple(paper.blueWash, paper.blueWash, paper.blue)
        DayMark.Counted -> Triple(Color.Transparent, paper.blueEdge, paper.blue)
        // Today is the one brass fill in the book, and the word on it is the ink the
        // rest of the book prints with: #1F1F20 on #B38446 is 4.95:1, where the navy
        // would be 3.9:1 and fail the text floor at 11sp.
        DayMark.Today -> Triple(paper.brass, paper.brass, paper.ink)

        DayMark.Open -> when (tone) {
            PillTone.Quiet -> Triple(Color.Transparent, paper.edge, paper.inkSoft)
            PillTone.Blue -> Triple(Color.Transparent, paper.blueEdge, paper.blue)
            PillTone.Ink -> Triple(paper.ink, paper.ink, paper.onBlue)
        }
        DayMark.Upcoming -> Triple(Color.Transparent, Color.Transparent, paper.inkFaint)
    }
    Row(
        Modifier
            .clip(pillShape)
            .background(bg, pillShape)
            .then(if (edge == Color.Transparent) Modifier else Modifier.border(Bone.Hairline, edge, pillShape))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (mark == DayMark.Closed || mark == DayMark.Counted) {
            // A tick, drawn rather than typed: a "✓" glyph falls back to whatever the
            // platform has and lands at the wrong weight beside 11sp text.
            androidx.compose.foundation.Canvas(Modifier.size(11.dp)) {
                val ink = if (mark == DayMark.Closed) paper.blue else paper.brass
                val w = size.width
                val h = size.height
                val stroke = 1.6.dp.toPx()
                drawLine(ink, androidx.compose.ui.geometry.Offset(w * 0.12f, h * 0.55f), androidx.compose.ui.geometry.Offset(w * 0.42f, h * 0.86f), stroke)
                drawLine(ink, androidx.compose.ui.geometry.Offset(w * 0.42f, h * 0.86f), androidx.compose.ui.geometry.Offset(w * 0.9f, h * 0.16f), stroke)
            }
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = text,
            style = TextStyle(
                fontFamily = LocalReadingTypeface.current ?: Bone.Sans,
                fontSize = 11.sp,
                fontWeight = if (mark == DayMark.Today) FontWeight.SemiBold else FontWeight.Medium,
                letterSpacing = 0.sp,
                lineHeight = 14.sp,
            ),
            color = fg,
            maxLines = 1,
        )
    }
}

/** The five marks a day can wear, matching [StatusTag]'s five treatments. */
public enum class DayMark { Closed, Counted, Open, Today, Upcoming }

/** A row of a matrix: a name on the left, a figure on the right, hairline under. */
@Composable
public fun FigureRow(
    label: String,
    figure: String,
    paper: Paper,
    emphasised: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.tap(label) { onClick() }
                } else {
                    Modifier
                }
            )
            .padding(vertical = 13.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = TextStyle(
                    fontFamily = LocalReadingTypeface.current ?: Bone.Sans,
                    fontSize = if (emphasised) 15.sp else 14.sp,
                    fontWeight = if (emphasised) FontWeight.Medium else FontWeight.Normal,
                ),
                color = if (emphasised) paper.ink else paper.inkMid,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(12.dp))
            Numeral(figure, paper, size = if (emphasised) 17.sp else 15.sp, weight = FontWeight.Medium)
        }
        Spacer(Modifier.height(13.dp))
        Rule(paper)
    }
}

/**
 * A raised panel. White on paper with a hairline and a generous radius — the
 * card the reference puts its sign-in fields inside.
 */
@Composable
public fun Panel(
    paper: Paper,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .fillMaxWidth()
            .background(paper.raised, shape(Bone.RadiusSmall))
            .border(Bone.Hairline, paper.edge, shape(Bone.RadiusSmall))
            .padding(horizontal = 22.dp, vertical = 20.dp),
    ) { content() }
}

/** An ink-filled square control, as the reference uses for "+". */
@Composable
public fun InkBlock(
    glyph: String,
    paper: Paper,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
) {
    Box(
        modifier
            .size(size)
            .background(paper.ink, shape(2.dp))
            .tap(glyph) { onClick() }
            .semantics { contentDescription = glyph },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = glyph,
            style = TextStyle(
                fontFamily = LocalReadingTypeface.current ?: Bone.Sans,
                fontSize = 24.sp,
                fontWeight = FontWeight.Light,
                lineHeight = 26.sp,
            ),
            color = paper.onBlue,
        )
    }
}

/**
 * The page head: an eyebrow, a headline, and an optional trailing action, over a
 * hairline. Every page opens this way, which is what makes the app feel bound as
 * one book rather than a set of screens.
 */
@Composable
public fun PageHeader(
    eyebrow: String,
    title: String,
    paper: Paper,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    italicTitle: Boolean = false,
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) {
                Box(Modifier.weight(1f)) { leading() }
            } else {
                Label(eyebrow, paper, color = paper.inkSoft, modifier = Modifier.weight(1f))
            }
            if (trailing != null) trailing()
        }
        Spacer(Modifier.height(14.dp))
        Title(
            title,
            paper,
            size = Bone.display,
            italic = italicTitle,
            lineHeight = Bone.display * 1.02f,
        )
        Spacer(Modifier.height(16.dp))
        Rule(paper, color = paper.edgeStrong)
    }
}
