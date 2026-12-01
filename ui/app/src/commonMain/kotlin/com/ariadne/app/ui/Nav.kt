package com.ariadne.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.Route
import com.ariadne.design.Bone
import com.ariadne.design.Label
import com.ariadne.design.Paper
import com.ariadne.design.tap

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
    /** Which photograph the badge opens; null when the queue is empty. */
    waitingId: String? = null,
    /**
     * What the waiting badge opens: the first photograph that still has no figure.
     *
     * It takes the id rather than nothing because the badge is a control that names one
     * item — the queue is ordered oldest first everywhere else, and a badge that opened
     * an arbitrary member of it would be the one place that order did not hold. The bar
     * passes the id it was given by the shell, which is where the queue lives.
     */
    onOpenWaiting: ((String) -> Unit)? = null,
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
        Column(Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(Bone.Hairline)
                    .background(paper.edge),
            )
            NavigationBar(
                containerColor = paper.raised,
                tonalElevation = 0.dp,
            ) {
                BarItem(Tab.Home, selected, paper) { onSelect(Tab.Home) }
                BarItem(Tab.Timeline, selected, paper) { onSelect(Tab.Timeline) }
                // The shutter's seat. An empty item rather than a notch: the bar keeps
                // its rhythm, the FAB sits in reserved space, and nothing overlaps.
                Box(Modifier.weight(1f)) {}
                BarItem(Tab.Stats, selected, paper) { onSelect(Tab.Stats) }
                BarItem(Tab.More, selected, paper) { onSelect(Tab.More) }
            }
        }

        // Subtle paper cradle around the shutter so it reads as seated into the dock
        // rather than floating loose over scrolling text.
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-26).dp)
                .size(68.dp)
                .shadow(
                    elevation = if (paper.isNight) 0.dp else 4.dp,
                    shape = CircleShape,
                    ambientColor = paper.ink.copy(alpha = 0.08f),
                    spotColor = paper.ink.copy(alpha = 0.10f),
                )
                .background(paper.raised, CircleShape)
                .border(Bone.Hairline, paper.edge, CircleShape),
        )

        // The one control that is always one tap away, docked inside its paper cradle.
        val haptics = LocalHapticFeedback.current
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-20).dp),
        ) {
            FloatingActionButton(
                onClick = {
                    if (captureEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onCapture()
                    }
                },
                modifier = Modifier
                    .size(56.dp)
                    .onGloballyPositioned { observeCaptureBounds?.invoke(it.boundsInWindow()) }
                    // Not `clearAndSetSemantics`: the FAB's role and click action are
                    // what make it usable with a screen reader. Only the words change.
                    .semantics {
                        contentDescription = when {
                            !captureEnabled -> "A closed trip takes no photographs"
                            waiting > 0 -> "Take a photograph. $waiting waiting for a figure"
                            else -> "Take a photograph"
                        }
                    },
                shape = CircleShape,
                containerColor = if (captureEnabled) paper.navy else paper.edge,
                contentColor = if (captureEnabled) Bone.PaperRaised else paper.inkFaint,
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = if (paper.isNight) 0.dp else 3.dp,
                    pressedElevation = 1.dp,
                ),
            ) {
                ApertureGlyph(
                    ink = if (captureEnabled) Bone.PaperRaised else paper.inkFaint,
                )
            }
            if (waiting > 0 && captureEnabled) {
                // The waiting badge rides beside the shutter, not on it.
                //
                // It used to sit at the shutter's top-end corner with a 44dp touch box,
                // which is a reach that a 44dp box can only have by covering the shutter
                // it is attached to: at every one of the four viewports the demo gate
                // checks, the badge's box contained the shutter's centre, so a tap on the
                // middle of the camera — the primary action in the app — opened a
                // photograph instead. The demo gate caught it as "desktop home: timeout,
                // route=detail"; the fix is not a smaller touch target but a place to put
                // it. Anchored to the End and clear of the FAB, with the same 44dp reach.
                val badgeShape = RoundedCornerShape(Bone.RadiusFull)
                val openWaiting = onOpenWaiting
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 28.dp, y = 14.dp)
                        .heightIn(min = 44.dp)
                        .widthIn(min = 44.dp)
                        .then(
                            if (openWaiting != null) {
                                Modifier.tap("Open the $waiting waiting ${if (waiting == 1) "photograph" else "photographs"}") {
                                    waitingId?.let(openWaiting)
                                }
                            } else {
                                Modifier
                            }
                        )
                        .background(paper.raised, badgeShape)
                        .border(Bone.Hairline, paper.blueEdge, badgeShape)
                        .padding(horizontal = 7.dp, vertical = 4.dp)
                        .semantics { contentDescription = "$waiting waiting for a figure" },
                    contentAlignment = Alignment.Center,
                ) {
                    Label("$waiting", paper, color = paper.blue, size = 9.sp, tracking = 0.4.sp)
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.BarItem(
    tab: Tab,
    selected: Tab?,
    paper: Paper,
    onClick: () -> Unit,
) {
    val active = tab == selected
    NavigationBarItem(
        selected = active,
        onClick = onClick,
        icon = {
            TabGlyph(tab, if (active) paper.ink else paper.inkSoft)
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

/**
 * The shutter's mark: a six-blade camera aperture inside a crisp lens ring.
 *
 * Replaces the generic four-point sparkle with a photographic mark that matches
 * Ariadne's launch emblem and makes the centre dock unmistakably the camera.
 */
@Composable
private fun ApertureGlyph(ink: Color) {
    Canvas(Modifier.size(26.dp).clearAndSetSemantics {}) {
        val w = size.width
        val c = Offset(w / 2f, w / 2f)
        val outerR = w * 0.44f
        val innerR = w * 0.17f
        val bladeStroke = 1.45.dp.toPx()
        drawCircle(ink, radius = outerR, center = c, style = Stroke(width = 1.6.dp.toPx()))
        drawCircle(ink, radius = innerR, center = c, style = Stroke(width = 1.25.dp.toPx()))
        for (blade in 0 until 6) {
            val baseDeg = blade * 60.0 - 90.0
            val startRad = baseDeg * kotlin.math.PI / 180.0
            val endRad = (baseDeg + 78.0) * kotlin.math.PI / 180.0
            val start = Offset(
                c.x + innerR * kotlin.math.cos(startRad).toFloat(),
                c.y + innerR * kotlin.math.sin(startRad).toFloat(),
            )
            val end = Offset(
                c.x + (outerR - 0.5.dp.toPx()) * kotlin.math.cos(endRad).toFloat(),
                c.y + (outerR - 0.5.dp.toPx()) * kotlin.math.sin(endRad).toFloat(),
            )
            drawLine(ink, start, end, strokeWidth = bladeStroke)
        }
    }
}


/** Which destination a route belongs to, or none for a page stacked over all. */
public fun Route.tab(): Tab? = when (this) {
    Route.Home -> Tab.Home
    Route.Days, Route.Trip, Route.Budget, is Route.Record, is Route.CloseDay, Route.Handoff -> Tab.Timeline
    Route.Stats -> Tab.Stats
    Route.More -> Tab.More
    Route.Trips, Route.Search, is Route.Detail, Route.ManualEntry,
    is Route.TripCard -> Tab.More
    Route.DataExport, Route.PrivacyPolicy, Route.Terms, Route.HowItWorks,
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
