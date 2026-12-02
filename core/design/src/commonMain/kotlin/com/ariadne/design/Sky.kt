package com.ariadne.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import ariadne.core.design.generated.resources.Res
import ariadne.core.design.generated.resources.globe_hero
import org.jetbrains.compose.resources.painterResource

/**
 * The globe a journey page opens on: a watercolour of the earth's limb with a
 * photograph of a plane crossing it, drawn by hand rather than by the app.
 *
 * It is the one picture in the book that is not a plate study, and it is allowed
 * here for a reason: a trip is a place before it is a list of days, and a page
 * that opens on paper alone has to say that in a sentence. A wash at the top of
 * the page says it before the headline is read.
 *
 * Three rules keep it from becoming decoration:
 *
 *  - it never carries information, so it is `contentDescription = null` and a
 *    screen reader steps straight over it;
 *  - it is the *ground* of the masthead, not a tile: it bleeds off the page edge
 *    and the type is set over it;
 *  - it is drawn once, behind everything, and does not scroll. A watermark that
 *    slides under the text is a background image; one that stays put is paper.
 *
 * The artwork is already keyed to transparency around the globe, so it sits on
 * [Paper.bg] with no edge and works on both printings — faintly, at a fifth of
 * its weight, on night stock.
 */
@Composable
public fun GlobeSky(paper: Paper, modifier: Modifier = Modifier, opacity: Float = 1f) {
    Image(
        painter = painterResource(Res.drawable.globe_hero),
        contentDescription = null,
        modifier = modifier,
        contentScale = ContentScale.FillBounds,
        // Night has nothing for a white wash to sit on: the same drawing at a
        // fifth of the ink reads as a ghost of the same page rather than as a
        // light rectangle in a dark room.
        alpha = (if (paper.isNight) 0.18f else 0.92f) * opacity,
    )
}

/**
 * The sky a page of places opens on: three arcs off the top-right corner, a paper
 * plane crossing them, and a dashed flight thread trailing behind it.
 *
 * Drawn rather than imported, for the same reason the glyphs are: an illustration
 * that ships as a bitmap has to be redrawn for night stock, scaled for a tablet and
 * re-exported when the palette moves. This is four paths and a stroke, it sits on
 * either printing, and it costs no request.
 *
 * It is decoration and says so — nothing here is a control and nothing is announced
 * to a screen reader. It is also quiet: the arcs are a 7% wash, so the type above
 * them stays the loudest thing on the page.
 */
@Composable
public fun FlightSky(paper: Paper, modifier: Modifier = Modifier) {
    val ink = paper.blue
    val weight = if (paper.isNight) 0.6f else 1f
    Canvas(modifier) {
        val w = size.width
        // Three arcs, centred just outside the page: the curve of a globe seen from
        // above, not a ring behind the text.
        for (ring in 1..3) {
            drawCircle(
                color = ink.copy(alpha = 0.09f * weight),
                radius = w * (0.46f + 0.22f * ring),
                center = Offset(w * 1.06f, -w * 0.06f),
                style = Stroke(width = 1.dp.toPx()),
            )
        }
        plane(
            colour = ink.copy(alpha = 0.9f * weight),
            centre = Offset(w - 46.dp.toPx(), 52.dp.toPx()),
            span = 16.dp.toPx(),
        )
        val thread = Path().apply {
            moveTo(20.dp.toPx(), 138.dp.toPx())
            cubicTo(
                w * 0.34f, 118.dp.toPx(),
                w * 0.62f, 96.dp.toPx(),
                w - 58.dp.toPx(), 60.dp.toPx(),
            )
        }
        drawPath(
            path = thread,
            color = ink.copy(alpha = 0.34f * weight),
            style = Stroke(
                width = 1.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())),
            ),
        )
        drawCircle(
            color = ink.copy(alpha = 0.45f * weight),
            radius = 2.dp.toPx(),
            center = Offset(20.dp.toPx(), 138.dp.toPx()),
        )
    }
}

/** A paper plane, two triangles about a fold: nose up and to the right. */
private fun DrawScope.plane(colour: Color, centre: Offset, span: Float) {
    val x = centre.x
    val y = centre.y
    val nose = Offset(x + span, y - span * 0.86f)
    val tail = Offset(x - span, y + span * 0.10f)
    val fold = Offset(x - span * 0.04f, y + span * 0.10f)
    val foot = Offset(x - span * 0.02f, y + span * 1.02f)
    val upper = Path().apply {
        moveTo(nose.x, nose.y); lineTo(tail.x, tail.y); lineTo(fold.x, fold.y); close()
    }
    val lower = Path().apply {
        moveTo(nose.x, nose.y); lineTo(fold.x, fold.y); lineTo(foot.x, foot.y); close()
    }
    drawPath(upper, colour)
    drawPath(lower, colour.copy(alpha = colour.alpha * 0.72f))
}

/**
 * The night printing of the paper.
 *
 * Day is a flat sheet of cool white. Night is not the same sheet with the ink
 * inverted: it is dark stock with a little light moving across it, the way a
 * photograph of black silk has a fold in it. The reference is a near-black navy
 * field with one soft diagonal wave — brighter at the top-right, falling away
 * through the middle, and gathering again at the lower right.
 *
 * Everything here is drawn in fractions of the canvas, so the same fold lands on
 * a phone, a tablet and a desktop window without a bitmap or a crop. It is quiet
 * by design: the brightest value stays well below the ink, so type and hairlines
 * keep their contrast and the page still reads as paper rather than as a scene.
 *
 * It is painted once, behind the page's content and behind any page-specific
 * backdrop, and never scrolls. A background that moves is an image; this is the
 * stock the page is printed on.
 */
@Composable
public fun NightBackdrop(paper: Paper, modifier: Modifier = Modifier) {
    val base = paper.bg
    Canvas(modifier.fillMaxSize()) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val w = size.width
        val h = size.height

        // The stock itself. A flat fill first, so nothing behind the page can
        // show through at the edges.
        drawRect(base)

        // Light from the upper right, the way the reference opens.
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF1A2738).copy(alpha = 0.62f),
                    Color(0xFF121C29).copy(alpha = 0.30f),
                    Color.Transparent,
                ),
                center = Offset(w * 0.96f, -h * 0.04f),
                radius = w * 1.05f,
            ),
        )

        // The fold: a diagonal wash running from the lit corner down to the
        // opposite edge. The stops are close together so it reads as one soft
        // band rather than a stripe.
        drawRect(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color.Transparent,
                    0.24f to Color(0xFF162233).copy(alpha = 0.10f),
                    0.44f to Color(0xFF2A3A4E).copy(alpha = 0.26f),
                    0.58f to Color(0xFF1E2C3D).copy(alpha = 0.20f),
                    0.78f to Color(0xFF101A28).copy(alpha = 0.10f),
                    1.00f to Color.Transparent,
                ),
                start = Offset(w * 1.02f, 0f),
                end = Offset(0f, h * 0.92f),
            ),
        )

        // Two long curves give the fold its body. They are laid down as a row of
        // soft radial fields rather than a hard path, so the ribbon has no edge
        // to see: it is an airbrushed fold, not a stripe.
        softRibbon(
            start = Offset(w * 1.04f, h * 0.12f),
            control1 = Offset(w * 0.56f, h * 0.30f),
            control2 = Offset(w * 0.30f, h * 0.62f),
            end = Offset(-w * 0.06f, h * 0.84f),
            radius = h * 0.17f,
            colour = Color(0xFF2A3B50),
            alpha = 0.13f,
        )
        softRibbon(
            start = Offset(w * 1.02f, h * 0.46f),
            control1 = Offset(w * 0.66f, h * 0.52f),
            control2 = Offset(w * 0.42f, h * 0.78f),
            end = Offset(w * 0.04f, h * 1.04f),
            radius = h * 0.13f,
            colour = Color(0xFF38506B),
            alpha = 0.08f,
        )

        // A last low glow at the foot, opposite the lit corner, so the page does
        // not end in a hard black edge.
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF203047).copy(alpha = 0.34f),
                    Color.Transparent,
                ),
                center = Offset(w * 0.88f, h * 1.02f),
                radius = w * 0.92f,
            ),
        )
    }
}

/**
 * One soft ribbon along a cubic spine.
 *
 * Each sample is a radial gradient from the ribbon's colour to transparent, so
 * the middle carries the light and the edge dissolves into the stock. Overlapping
 * samples make the falloff continuous without a platform blur.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.softRibbon(
    start: Offset,
    control1: Offset,
    control2: Offset,
    end: Offset,
    radius: Float,
    colour: Color,
    alpha: Float,
) {
    if (radius <= 0f || alpha <= 0f) return
    val steps = 32
    for (i in 0..steps) {
        val t = i / steps.toFloat()
        val centre = cubic(start, control1, control2, end, t)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    colour.copy(alpha = alpha),
                    colour.copy(alpha = alpha * 0.55f),
                    Color.Transparent,
                ),
                center = centre,
                radius = radius,
            ),
            radius = radius,
            center = centre,
        )
    }
}

/** A point on a cubic Bézier, for placing the soft fields along the fold. */
private fun cubic(start: Offset, control1: Offset, control2: Offset, end: Offset, t: Float): Offset {
    val u = 1f - t
    val a = u * u * u
    val b = 3f * u * u * t
    val c = 3f * u * t * t
    val d = t * t * t
    return Offset(
        x = a * start.x + b * control1.x + c * control2.x + d * end.x,
        y = a * start.y + b * control1.y + c * control2.y + d * end.y,
    )
}
