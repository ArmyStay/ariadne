package com.ariadne.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.Route
import com.ariadne.design.Bone
import com.ariadne.design.Label
import com.ariadne.design.Paper

/**
 * The bottom dock: four primary destinations with the shutter in its own seat.
 *
 * This replaces a bar that was drawn from scratch as a filled path with a notch cut
 * out of it for a circular shutter. It was the most distinctive thing on the
 * screen and the least useful: the notch cut the bar's own labels in half on a
 * 440dp phone, the disc overlapped the middle two destinations, and at 200% text
 * the words under the icons were clipped by the curve.
 *
 * So it is a Material 3 `NavigationBar` now — the platform's own control, which
 * already handles large text, RTL, insets and the accessibility tree — with the
 * shutter as a docked FAB in the middle slot. The slot is a real empty item, so the
 * FAB sits in space the bar reserved for it and no label is ever underneath it.
 */
public enum class Tab(public val label: String) {
    Home("Home"),
    Timeline("Timeline"),
    Stats("Stats"),
    More("More"),
}

/** Read-only geometry for browser pointer checks; never exposes a model action. */
public val LocalCaptureBoundsObserver = androidx.compose.runtime.staticCompositionLocalOf<
    ((androidx.compose.ui.geometry.Rect) -> Unit)?
> { null }

@Composable
public fun AriadneBar(
    paper: Paper,
    /** The destination being shown, or null on a page stacked over all of them. */
    selected: Tab?,
    onSelect: (Tab) -> Unit,
    onCapture: () -> Unit,
    modifier: Modifier = Modifier,
    waiting: Int = 0,
    barDescription: String? = null,
    /** False on a closed trip: a finished record takes no photographs. */
    captureEnabled: Boolean = true,
) {
    val described = barDescription
    val observeCaptureBounds = LocalCaptureBoundsObserver.current
    Box(
        modifier
            .fillMaxWidth()
            .then(
                if (described != null) Modifier.semantics { contentDescription = described } else Modifier,
            ),
    ) {
        NavigationBar(
            containerColor = paper.raised,
            tonalElevation = 0.dp,
        ) {
            BarItem(Tab.Home, selected, paper, 0) { onSelect(Tab.Home) }
            BarItem(Tab.Timeline, selected, paper, waiting) { onSelect(Tab.Timeline) }
            // The shutter's seat. An empty item rather than a notch: the bar keeps
            // its rhythm, the FAB sits in reserved space, and nothing overlaps.
            Box(Modifier.weight(1f)) {}
            BarItem(Tab.Stats, selected, paper, 0) { onSelect(Tab.Stats) }
            BarItem(Tab.More, selected, paper, 0) { onSelect(Tab.More) }
        }

        // The one control that is always one tap away, docked rather than floating
        // loose: it sits on the bar's top edge, in the middle slot, and the bar's
        // labels are below it where they cannot collide.
        FloatingActionButton(
            onClick = { if (captureEnabled) onCapture() },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-20).dp)
                .size(56.dp)
                .onGloballyPositioned { observeCaptureBounds?.invoke(it.boundsInWindow()) }
                // Not `clearAndSetSemantics`: the FAB's role and click action are
                // what make it usable with a screen reader. Only the words change.
                .semantics {
                    contentDescription = when {
                        !captureEnabled -> "A closed trip takes no photographs"
                        waiting > 0 -> "Take a photograph. $waiting waiting across this trip"
                        else -> "Take a photograph"
                    }
                },
            shape = CircleShape,
            containerColor = if (captureEnabled) paper.navy else paper.edge,
            // White in both stocks: the seat is navy at night too, so the night
            // palette's dark-on-blue pairing would put a near-black glyph on a navy
            // circle. The one control pressed without looking has to be legible
            // without the theme's help.
            contentColor = if (captureEnabled) Bone.PaperRaised else paper.inkFaint,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 0.dp),
        ) {
            SparkGlyph(
                ink = if (captureEnabled) Bone.PaperRaised else paper.inkFaint,
                hole = if (captureEnabled) paper.navy else paper.edge,
            )
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.BarItem(
    tab: Tab,
    selected: Tab?,
    paper: Paper,
    waiting: Int,
    onClick: () -> Unit,
) {
    val active = tab == selected
    NavigationBarItem(
        selected = active,
        onClick = onClick,
        icon = {
            Box {
                TabGlyph(tab, if (active) paper.ink else paper.inkSoft)
                if (tab == Tab.Timeline && waiting > 0) {
                    // A numeral, not a dot: six photographs waiting is information,
                    // and "something is happening" is not.
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 8.dp, y = (-6).dp)
                            .background(paper.blue, CircleShape)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    ) {
                        Box(Modifier.semantics {
                            contentDescription = "$waiting waiting across this trip"
                        }) {
                            Label("$waiting", paper, color = paper.onBlue, size = 9.sp)
                        }
                    }
                }
            }
        },
        label = {
            Label(
                tab.label,
                paper,
                color = if (active) paper.ink else paper.inkSoft,
                size = 11.sp,
                // Sentence case, no tracking: the brief's rule, and Material's own.
                tracking = 0.2.sp,
            )
        },
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = paper.ink,
            selectedTextColor = paper.ink,
            unselectedIconColor = paper.inkSoft,
            unselectedTextColor = paper.inkSoft,
            indicatorColor = paper.sunk,
        ),
    )
}

/** Four destination glyphs cut from the same plate. */
@Composable
private fun TabGlyph(tab: Tab, color: Color) {
    Canvas(Modifier.size(22.dp).clearAndSetSemantics {}) {
        val w = size.width
        val h = size.height
        val s = Stroke(width = 1.4.dp.toPx())
        when (tab) {
            Tab.Home -> {
                // A sun over a horizon: the day you are in.
                drawCircle(color, radius = w * 0.20f, center = Offset(w * 0.5f, h * 0.36f), style = s)
                drawLine(color, Offset(w * 0.12f, h * 0.74f), Offset(w * 0.88f, h * 0.74f), s.width)
                drawLine(color, Offset(w * 0.26f, h * 0.88f), Offset(w * 0.74f, h * 0.88f), s.width)
            }

            Tab.Timeline -> {
                val p = Path().apply {
                    moveTo(w * 0.08f, h * 0.28f)
                    lineTo(w * 0.92f, h * 0.28f)
                    lineTo(w * 0.92f, h * 0.88f)
                    lineTo(w * 0.08f, h * 0.88f)
                    close()
                }
                drawPath(p, color, style = s)
                drawLine(color, Offset(w * 0.08f, h * 0.44f), Offset(w * 0.92f, h * 0.44f), s.width)
                drawLine(color, Offset(w * 0.30f, h * 0.16f), Offset(w * 0.30f, h * 0.34f), s.width)
                drawLine(color, Offset(w * 0.70f, h * 0.16f), Offset(w * 0.70f, h * 0.34f), s.width)
            }

            Tab.Stats -> {
                drawLine(color, Offset(w * 0.16f, h * 0.86f), Offset(w * 0.16f, h * 0.58f), s.width)
                drawLine(color, Offset(w * 0.5f, h * 0.86f), Offset(w * 0.5f, h * 0.24f), s.width)
                drawLine(color, Offset(w * 0.84f, h * 0.86f), Offset(w * 0.84f, h * 0.46f), s.width)
            }

            Tab.More -> {
                drawCircle(color, w * 0.08f, Offset(w * 0.18f, h * 0.50f))
                drawCircle(color, w * 0.08f, Offset(w * 0.50f, h * 0.50f))
                drawCircle(color, w * 0.08f, Offset(w * 0.82f, h * 0.50f))
            }
        }
    }
}

/** A camera aperture, drawn: circle, inner ring, six blades. */
/**
 * The shutter's mark: a four-point spark, drawn rather than lettered.
 *
 * Four points on the axes with concave sides, and the small hole the reference keeps at
 * its centre — the hole is the circle's own colour, so the mark is a cut in the navy
 * rather than a shape laid on top of it.
 */
@Composable
private fun SparkGlyph(ink: Color, hole: Color) {
    Canvas(Modifier.size(26.dp)) {
        val w = size.width
        val c = Offset(w / 2f, w / 2f)
        // The canvas is 26dp inside a 56dp circle, so the tips reach 42 % of the
        // circle's radius. `a` is what makes the arms needle-thin: both of each arm's
        // control points sit at a tenth of the tip radius, so the sides bow almost to
        // the centre and the four arms meet at a small waist — the supplied dock's
        // shape, rather than the fat diamond a shallower curve gives.
        val r = w * 0.45f
        val a = r * 0.10f
        val spark = Path().apply {
            moveTo(c.x, c.y - r)
            cubicTo(c.x + a, c.y - a, c.x + a, c.y - a, c.x + r, c.y)
            cubicTo(c.x + a, c.y + a, c.x + a, c.y + a, c.x, c.y + r)
            cubicTo(c.x - a, c.y + a, c.x - a, c.y + a, c.x - r, c.y)
            cubicTo(c.x - a, c.y - a, c.x - a, c.y - a, c.x, c.y - r)
            close()
        }
        drawPath(spark, ink)
        val h = r * 0.17f
        val cut = Path().apply {
            moveTo(c.x, c.y - h)
            lineTo(c.x + h, c.y)
            lineTo(c.x, c.y + h)
            lineTo(c.x - h, c.y)
            close()
        }
        drawPath(cut, hole)
    }
}


/** Which destination a route belongs to, or none for a page stacked over all. */
public fun Route.tab(): Tab? = when (this) {
    Route.Home -> Tab.Home
    Route.Days, Route.Trip, is Route.Record, is Route.CloseDay, Route.Handoff -> Tab.Timeline
    Route.Stats -> Tab.Stats
    Route.More -> Tab.More
    Route.Trips, Route.Search, is Route.Detail, Route.ManualEntry,
    is Route.TripCard -> Tab.More
    Route.DataExport, Route.PrivacyPolicy, Route.Terms,
    Route.Onboarding, Route.NewTrip, Route.JoinTrip, Route.Capture, is Route.Frame -> null
    Route.Preferences, Route.Settings -> Tab.More
}

/** Where a destination leads. */
public fun Tab.route(): Route = when (this) {
    Tab.Home -> Route.Home
    Tab.Timeline -> Route.Days
    Tab.Stats -> Route.Stats
    Tab.More -> Route.More
}
