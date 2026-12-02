package com.ariadne.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import ariadne.core.design.generated.resources.Res
import ariadne.core.design.generated.resources.home_globe
import ariadne.core.design.generated.resources.home_globe_night
import org.jetbrains.compose.resources.painterResource

/**
 * The globe washing in at the edge of a page.
 *
 * The artwork is a painting, and a painting that stops at a bitmap's edge is a
 * photograph of a painting taped to the page. [edgeFade] dissolves the picture into
 * the stock instead: the caller says which way the page opens (vertically, from the
 * top of a journey page; horizontally, off the side of a wide one) and the alpha mask
 * does the rest. No rectangle of paper is laid over the art, so there is no seam where
 * a gradient would show as a band on a dark screen.
 *
 * [grain] lays the 3% paper grain over the same block — the tooth of the stock, which
 * every screen has been missing: flat #F8FAFC at 6 inches reads as glass, and paper
 * with a fibre reads as paper. It is drawn, not imported: a 3% noise field is a few
 * hundred hairlines and costs nothing, whereas a tiled texture is a request and a
 * second asset to keep in step with a palette that already moved twice.
 */
@Composable
public fun TravelGlobeArtwork(
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center,
    opacity: Float = 1f,
    edgeFade: Fade = Fade.None,
    paper: Paper? = null,
    grain: Boolean = false,
    /**
     * Override for which artwork to print. Null asks the palette: a page that has
     * been handed a night [Paper] gets the night painting, and one that has not gets
     * the day one. Passing this explicitly is for the places that deliberately print
     * against the other ground — the navy balance panel, which is dark paper inside a
     * light page and wants the day painting on it.
     */
    night: Boolean? = null,
) {
    // A dark-mode page with the daylight painting on it is the mismatch this fixes:
    // the art is the page's largest object, so it stays at the brightness it was
    // painted for and everything drawn on top of it goes unreadable. Two paintings,
    // chosen by the same fact that chose the paper.
    val dark = night ?: paper?.isNight ?: isSystemInDarkTheme()
    Box(modifier) {
        Image(
            painter = painterResource(if (dark) Res.drawable.home_globe_night else Res.drawable.home_globe),
            contentDescription = null,
            modifier = Modifier.fillMaxSize().then(
                if (edgeFade == Fade.None) {
                    Modifier.alphaLayer(opacity)
                } else {
                    Modifier.alphaLayer(opacity).drawWithContent {
                        drawContent()
                        // DstOut removes whatever the gradient covers, so the picture's
                        // own edge is dissolved rather than covered up.
                        val stock = paper?.bg ?: Color.Transparent
                        when (edgeFade) {
                            Fade.Vertical -> drawRect(
                                brush = Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    0.62f to Color.Transparent,
                                    1f to stock,
                                ),
                                blendMode = BlendMode.DstOut,
                            )
                            Fade.Horizontal -> drawRect(
                                brush = Brush.horizontalGradient(
                                    0f to stock,
                                    0.22f to Color.Transparent,
                                    0.78f to Color.Transparent,
                                    1f to stock,
                                ),
                                blendMode = BlendMode.DstOut,
                            )
                            Fade.None -> Unit
                        }
                    }
                }
            ),
            contentScale = contentScale,
            alignment = alignment,
        )
        if (grain) GrainOverlay()
    }
}

/** Which way a background picture is allowed to end. */
public enum class Fade { None, Vertical, Horizontal }

private fun Modifier.alphaLayer(opacity: Float): Modifier = alpha(opacity)

/**
 * The tooth of the paper: 3%, drawn.
 *
 * A fixed lattice of hairlines rather than random noise, because random noise on every
 * frame is a different image on every frame and the eye reads that as shimmer. One
 * line every 7dp at a third of a pixel, offset by a prime-ish step each row so the
 * field never forms stripes.
 */
@Composable
public fun GrainOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val tooth = Color.Black.copy(alpha = 0.03f)
        val step = 7.dp.toPx()
        var y = 0f
        var row = 0
        while (y < size.height) {
            // A short dash per cell, so the field reads as fibre rather than as ruling.
            var x = ((row * 3) % 7) * step / 7f
            while (x < size.width) {
                drawLine(
                    color = tooth,
                    start = Offset(x, y),
                    end = Offset(x + step * 0.45f, y),
                    strokeWidth = 0.8f,
                )
                x += step
            }
            y += step
            row++
        }
    }
}
