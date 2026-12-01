package com.ariadne.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Leaves: the card, and the four things that sit on one.
 *
 * The book was ruled for a year — figures straight on the paper, hairlines instead
 * of boxes, nothing that casts a shadow. That reads well on a page of type and
 * badly on a phone held at arm's length, where a figure needs an edge to sit on
 * before the eye will trust it. A leaf is that edge, and only that: raised paper,
 * one hairline, a soft corner and a shadow measured in single dp. It is still a
 * sheet, not a material — no tint, no elevation that implies a sheet of glass.
 *
 * The rules a leaf obeys, so the app does not quietly become a dashboard:
 *
 *  - **One figure a card.** A card holds a number, a list, or a form; never two
 *    numbers of equal weight.
 *  - **A disc, not an icon set.** The mark is a wash circle with a glyph in it,
 *    the same size on every card, so the cards line up down the left edge.
 *  - **The note goes inside.** Whatever qualifies the figure — "finished entries
 *    only", "not converted" — is set in the same card, under a hairline.
 */

/**
 * The CSS nested border-radius rule (`inner = outer - padding`): concentric rounded
 * containers share one centre of curvature only when the inner radius subtracts the
 * inset between them. Clamped so an inner block inside generous padding lands on a
 * crisp 2dp printing corner rather than going negative or zero.
 */
public val LocalContainerInnerRadius = androidx.compose.runtime.compositionLocalOf<Dp?> { null }

public fun nestedCornerRadius(outer: Dp, inset: Dp, minRadius: Dp = 2.dp): Dp =
    (outer - inset).coerceAtLeast(minRadius)

/** The corner a leaf wears: soft enough to be a card, tight enough to be paper. */
public val LeafRadius: Dp = Bone.RadiusMedium

@Composable
public fun Leaf(
    paper: Paper,
    modifier: Modifier = Modifier,
    inset: Dp = 18.dp,
    radius: Dp = LeafRadius,
    tint: Color? = null,
    edge: Color = paper.edge,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    val childRadius = nestedCornerRadius(radius, inset)
    androidx.compose.runtime.CompositionLocalProvider(LocalContainerInnerRadius provides childRadius) {
        Column(
            modifier
                .fillMaxWidth()
                .then(
                    // A shadow on night stock is a smudge; the hairline does the work there.
                    if (paper.isNight || tint != null) {
                        Modifier
                    } else {
                        Modifier.shadow(
                            elevation = 6.dp,
                            shape = shape,
                            clip = false,
                            ambientColor = paper.ink.copy(alpha = 0.035f),
                            spotColor = paper.ink.copy(alpha = 0.06f),
                        )
                    }
                )
                .clip(shape)
                .background(tint ?: paper.raised)
                .border(Bone.Hairline, edge, shape)
                .padding(inset),
            content = content,
        )
    }
}

/** A disc of wash with a glyph or a code inside it: the card's one mark. */
@Composable
public fun DiscBadge(
    paper: Paper,
    glyph: Glyph? = null,
    text: String? = null,
    size: Dp = 38.dp,
) {
    Box(
        Modifier
            .size(size)
            .background(paper.blueWash, CircleShape)
            .border(Bone.Hairline, paper.blueEdge.copy(alpha = 0.7f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (glyph != null) {
            Icon(glyph, paper, size = size * 0.46f, color = paper.blue)
        } else {
            val label = text.orEmpty()
            Numeral(
                label,
                paper,
                color = paper.blue,
                size = if (label.length > 2) 9.sp else 13.sp,
                weight = FontWeight.Medium,
            )
        }
    }
}

/** The card's footnote: an i in a ring, and the sentence that qualifies the figure. */
@Composable
public fun Note(text: String, paper: Paper, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Box(
            Modifier.size(17.dp).border(Bone.Hairline, paper.edgeStrong, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Numeral("i", paper, color = paper.inkFaint, size = 9.sp)
        }
        Spacer(Modifier.width(10.dp))
        Body(
            text,
            paper,
            color = paper.inkFaint,
            size = 12.sp,
            lineHeight = 18.sp,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * A section, on a page that is a list of cards: a short navy rule, then the words.
 *
 * The roman numeral the rest of the book uses would be wrong here — these sections
 * are places, not chapters — and a bare tracked label floats. A rule is what a
 * designer reaches for, and it costs one box.
 */
@Composable
public fun SectionMark(label: String, paper: Paper, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(3.dp).height(13.dp).background(paper.navy, RoundedCornerShape(Bone.HairlineRadius)))
        Spacer(Modifier.width(10.dp))
        Label(label, paper, color = paper.inkSoft, size = 9.sp, tracking = 1.6.sp)
    }
}

/**
 * One row of an index, as a card: a disc, a serif name, the quiet fact about it,
 * and the angle that says it opens.
 */
@Composable
public fun IndexCard(
    glyph: Glyph,
    label: String,
    detail: String,
    paper: Paper,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Leaf(
        paper = paper,
        modifier = modifier.tap(label) { onClick() },
        inset = 14.dp,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            DiscBadge(paper, glyph = glyph)
            Spacer(Modifier.width(14.dp))
            // The name and its fact are a stack, not a line: "an expense without a
            // photograph" is a sentence, and a sentence set beside a name ends in an
            // ellipsis on the phone this book is mostly read on.
            Column(Modifier.weight(1f)) {
                Title(label, paper, size = 19.sp)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = detail,
                    style = TextStyle(
                        fontFamily = Bone.Sans,
                        fontSize = 11.sp,
                        letterSpacing = Optical.bodyTracking,
                    ),
                    color = paper.inkFaint,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            Icon(Glyph.Chevron, paper, size = 14.dp, color = paper.inkFaint)
        }
    }
}

@Composable
public fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    paper: Paper,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit,
) {
    val trackShape = RoundedCornerShape(Bone.RadiusFull)
    Row(
        modifier
            .fillMaxWidth()
            .background(paper.sunk, trackShape)
            .border(Bone.Hairline, paper.edge, trackShape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEachIndexed { index, label ->
            val active = index == selectedIndex
            val segShape = RoundedCornerShape(Bone.RadiusFull)
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(segShape)
                    .then(
                        if (active) {
                            Modifier
                                .background(paper.raised, segShape)
                                .border(Bone.Hairline, paper.edgeStrong, segShape)
                        } else {
                            Modifier
                        },
                    )
                    .tap("Show $label", role = androidx.compose.ui.semantics.Role.Tab) { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = TextStyle(
                        fontFamily = Bone.Sans,
                        fontSize = 13.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        letterSpacing = 0.1.sp,
                    ),
                    color = if (active) paper.ink else paper.inkSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
public fun SelectableChip(
    label: String,
    selected: Boolean,
    paper: Paper,
    modifier: Modifier = Modifier,
    leading: Glyph? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val chipShape = RoundedCornerShape(Bone.RadiusFull)
    val bg = when {
        !enabled -> paper.sunk
        selected -> paper.blue
        else -> paper.raised
    }
    val border = when {
        !enabled -> paper.edge
        selected -> paper.blue
        else -> paper.edge
    }
    val fg = when {
        !enabled -> paper.inkFaint
        selected -> paper.onBlue
        else -> paper.inkMid
    }
    Row(
        modifier
            // A chip is a small printed tag; the control around it is a finger's
            // width. Density and reach are separate decisions (WCAG 2.5.5).
            .heightIn(min = 48.dp)
            .clip(chipShape)
            .background(bg, chipShape)
            .border(Bone.Hairline, border, chipShape)
            .tap(label, enabled = enabled) { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            Icon(leading, paper, size = 14.dp, color = fg)
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = TextStyle(
                fontFamily = Bone.Sans,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                letterSpacing = 0.1.sp,
            ),
            color = fg,
            maxLines = 1,
        )
        if (selected) {
            // The tick says "this is the one you chose": the same blue as the edge
            // around the chip, so the whole control is one colour and the mark reads as
            // part of it rather than as a second thing stuck on top.
            Spacer(Modifier.width(6.dp))
            Icon(Glyph.Done, paper, size = 12.dp, color = paper.blue)
        }
    }
}

/** A small pill: the one control a card may carry, and never a second one. */
@Composable
public fun PillButton(
    label: String,
    paper: Paper,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    /** Paper fill, hairline edge: the third state, for a control on a busy page. */
    solid: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(Bone.RadiusFull)
    // `solid` fills with paper rather than with a wash of blue: a small control that
    // has to be found on a page of type (the timeline's "Today") reads as a printed
    // button, not as another tag. Outlined stays the resting state.
    Box(
        modifier
            .tap(label) { onClick() }
            .clip(shape)
            .then(
                when {
                    filled -> Modifier.background(paper.blue)
                    solid -> Modifier.background(paper.raised)
                    else -> Modifier
                },
            )
            .border(
                Bone.Hairline,
                if (filled) paper.blue else if (solid) paper.edgeStrong else paper.blueEdge,
                shape,
            )
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = Bone.Sans,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.2.sp,
            ),
            color = if (filled) paper.onBlue else if (solid) paper.ink else paper.blue,
            maxLines = 1,
        )
    }
}

/**
 * Ariadne's thread mark: a fine continuous loop and strand, replacing the
 * generic four-point sparkle everywhere an editorial accent is needed.
 */
@Composable
public fun ThreadMark(color: Color, extent: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(extent)) {
        threadMark(Offset(size.width / 2f, size.height / 2f), size.width * 0.46f, color)
    }
}

internal fun androidx.compose.ui.graphics.drawscope.DrawScope.threadMark(
    centre: Offset,
    r: Float,
    colour: Color,
) {
    val stroke = (r * 0.14f).coerceAtLeast(1.dp.toPx())
    val path = Path().apply {
        moveTo(centre.x - r, centre.y + r * 0.45f)
        cubicTo(
            centre.x - r * 0.35f, centre.y - r * 0.85f,
            centre.x + r * 0.45f, centre.y + r * 0.75f,
            centre.x + r, centre.y - r * 0.40f,
        )
    }
    drawPath(path, colour, style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round))
    drawCircle(colour, radius = (r * 0.16f).coerceAtLeast(1.5.dp.toPx()), center = Offset(centre.x - r * 0.12f, centre.y - r * 0.04f))
}
