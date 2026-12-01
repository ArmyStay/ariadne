package com.ariadne.design

import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ariadne.core.design.generated.resources.Res
import ariadne.core.design.generated.resources.instrument_serif_italic
import ariadne.core.design.generated.resources.instrument_serif_regular
import ariadne.core.design.generated.resources.inter_tight_light
import ariadne.core.design.generated.resources.inter_tight_medium
import ariadne.core.design.generated.resources.inter_tight_regular
import ariadne.core.design.generated.resources.inter_tight_semibold
import org.jetbrains.compose.resources.Font

/**
 * Ariadne's design language: Ink.
 *
 * Colour is taken from the reference palette — a cool off-white ground, a single
 * confident blue, and a slate for everything loud. The typography and the bones
 * come from the second reference: high-contrast serif headlines set large, small
 * tracked-out uppercase labels, ink-filled controls that sit *on* the page rather
 * than floating above it, and a filled tab bar under a camera button.
 *
 * The rules are short enough to hold in your head:
 *
 *   1. Blue is the only chromatic value, and it means "this is the thing to do".
 *      It appears once per surface. Everything else is ink, paper or slate.
 *   2. Headlines are serif. Labels are tracked uppercase. Numbers are tabular.
 *   3. Corners are square on control surfaces; only the shutter is a circle.
 *   4. There is no red in the palette, so there is no red in the product.
 *   5. Whitespace is the layout. When in doubt, remove something.
 */
public object Bone {

    // ── paper ────────────────────────────────────────────────────────────────
    /** Page. Sampled from the reference: a cool off-white, never cream. */
    public val Paper: Color = Color(0xFFF8FAFC)

    /** A field, a card, a raised row. */
    public val PaperRaised: Color = Color(0xFFFFFFFF)

    /** The sunk strip: tab bar, table headers, the plate ground. */
    public val PaperSunk: Color = Color(0xFFF1F4F7)

    /** Hairlines and frames. */
    public val Edge: Color = Color(0xFFE2E8F0)
    public val EdgeStrong: Color = Color(0xFFCBD5E1)

    /** The trip page's ground: the same paper, warmed a touch so the keepsake
     *  page does not read as the rest of the book. */
    public val TripGround: Color = Color(0xFFF5F2E7)

    // ── ink ──────────────────────────────────────────────────────────────────
    public val Ink: Color = Color(0xFF1F1F20)

    /**
     * Quiet action labels and secondary figures. Deliberately a step darker than
     * [InkSoft]: this is the weight a control uses when it is not the blue one,
     * and a control has to survive a glance. They were once the same value, which
     * made the palette lie about having two tones.
     */
    public val InkMid: Color = Color(0xFF334155)

    /** Running text that is not the point: notes under a title, a footnote. */
    public val InkSoft: Color = Color(0xFF475569)

    /** Metadata a person reads only when looking for it. */
    public val InkFaint: Color = Color(0xFF5F6E85)
    public val InkGhost: Color = Color(0xFFCBD5E1)

    /**
     * The one chromatic value. A button, a selected tab, a figure you acted on.
     *
     * It is the dock's navy — literally [Navy], not a cobalt near it. The shutter is
     * the control a person presses without looking, so every filled action is the
     * same ink as the circle it sits under rather than a second blue arguing with
     * it. The old #2563EB is gone; one blue means one blue.
     */
    public val Blue: Color = Color(0xFF1C3155)

    /**
     * The book's second dark: the daily-spend panel and the shutter's seat.
     *
     * Sampled from the supplied icon and dock artwork, so the one control that is a
     * circle is the same weight as the panel it sits under.
     */
    public val Navy: Color = Color(0xFF1C3155)

    /** Blue under a finger; also the ground of the daily-spend panel. */
    public val BluePressed: Color = Color(0xFF13243E)

    /** A wash of the same blue: a count pill, a selected row, an armed state. */
    public val BlueWash: Color = Color(0xFFE9EEF6)

    /** The hairline weight of blue, for a ring or a tick's frame. */
    public val BlueEdge: Color = Color(0xFFB9C7DC)

    // ── the warm accent ──────────────────────────────────────────────────────
    /**
     * Brass: the thread's own colour, and the only warm value in the palette.
     *
     * Blue says *this is the thing to do*; brass says **this is where you are in the
     * story** — the node for today on the journey thread, the chip that means today,
     * the dot under the dock's active destination, the pace figure, the tick in a
     * selected chip. It is never a background: a warm fill behind white paper is a
     * second theme, and this book has exactly one of those already.
     *
     * It never carries running text at body size on paper (#B8894A on `Paper` is
     * about 2.6:1), which is what [BrassInk] is for.
     */
    public val Brass: Color = Color(0xFFB38446)

    /**
     * The AA-safe brass, for text on paper: 4.9:1 on `Paper`, 4.7:1 on `PaperRaised`.
     * The same metal, printed darker, rather than a second colour.
     */
    public val BrassInk: Color = Color(0xFF8A6430)

    /**
     * Brass printed on a dark ground, by day.
     *
     * The daily panel is navy #1C3155 in both palettes, and #B38446 on it is 3.9:1 —
     * enough for a mark, not enough for the pace figure, which is a number at 13sp.
     * Night already handles this for itself ([NightBrass]); this is the same answer for
     * the one dark ground the light palette has. 7.8:1 on the navy panel and 5.8:1 on
     * the night one, so a single value serves both.
     */
    public val PanelBrass: Color = Color(0xFFE3C49A)

    // ── night ────────────────────────────────────────────────────────────────
    /** Night is the same design on dark stock: blue lifts, ink inverts. */
    public val Night: Color = Color(0xFF111318)
    public val NightRaised: Color = Color(0xFF181B21)
    public val NightSunk: Color = Color(0xFF0C0E12)
    public val NightEdge: Color = Color(0xFF272B33)
    public val NightEdgeStrong: Color = Color(0xFF3A404A)
    public val NightTripGround: Color = Color(0xFF14181E)

    public val NightInk: Color = Color(0xFFF2F5F9)
    public val NightInkMid: Color = Color(0xFFB6C0CC)
    public val NightInkSoft: Color = Color(0xFF8794A3)
    public val NightInkFaint: Color = Color(0xFF7F8B9A)
    public val NightInkGhost: Color = Color(0xFF3A404A)

    /**
     * The navy, lifted until it can be read on night stock.
     *
     * Night inverts the ladder: the same hue that is a fill by day is a label by
     * night, so it has to come up far enough to carry text. It stays in the navy
     * family — a lifted cobalt was the colour the palette was trying to stop using.
     */
    public val NightBlue: Color = Color(0xFF9DB4D8)
    public val NightBlueWash: Color = Color(0xFF1A2436)
    public val NightBlueEdge: Color = Color(0xFF2E4470)

    /** Brass on night stock: lifted so a mark still reads, and a word still can. */
    public val NightBrass: Color = Color(0xFFCFA268)
    public val NightBrassInk: Color = Color(0xFFD9B27C)

    /**
     * The capture surface: a dark room the shutter opens into.
     *
     * Not night stock and not the page: the camera is a viewfinder, and a viewfinder is
     * black because everything else in it would be a colour cast on the photograph. It
     * has its own four values — a well, a surface, a hairline and an ink — so the one
     * screen that is deliberately not paper does not have to borrow the palette's
     * grounds and then hand-write hex to get out of them.
     */
    public val CaptureWell: Color = Color(0xFF0B0E14)
    public val CaptureSurface: Color = Color(0xFF151A23)
    public val CaptureLens: Color = Color(0xFF06080C)
    public val CaptureInk: Color = Color(0xFFF3F6FA)

    /**
     * The first page's stock: a shade or two off the page so the onboarding sheet reads
     * as a printed card laid on the paper rather than as part of the page.
     */
    public val OnboardingStock: Color = Color(0xFFF7F7FA)
    public val OnboardingStockOpen: Color = Color(0xFFF2F2F2)

    /**
     * The veil over a photograph when a sheet rises in front of it.
     *
     * It is not a black wash: a neutral black over this warm paper turns the
     * picture grey. It is ink at low opacity, so the print behind a sheet dims
     * without losing its own colour.
     */
    public val Scrim: Color = Color(0x2E0F172A)
    public val NightScrim: Color = Color(0x4D000000)

    // ── rules & rhythm ───────────────────────────────────────────────────────
    public val Hairline: Dp = 1.dp
    public val Margin: Dp = 24.dp
    public val MarginWide: Dp = 56.dp
    public val Gutter: Dp = 16.dp

    /** The text column never exceeds this, however wide the window. */
    public val Measure: Dp = 620.dp

    public val FieldHeight: Dp = 52.dp
    public val ButtonHeight: Dp = 56.dp
    /** Height of the bottom dock plus its seated shutterclearance, for bottom scroll padding. */
    public val DockClearance: Dp = 104.dp
    /** Paper fade band above the bottom dock so scrolling content never clips hard. */
    public val DockFadeHeight: Dp = 28.dp
    /**
     * The whole corner vocabulary: Hairline (3dp), Small (12dp), Medium (20dp),
     * Full (999dp).
     *
     * A page may say RadiusSmall or RadiusMedium, never 14.dp. The reason is not
     * tidiness — two cards at 14dp and 18dp beside each other read as two different
     * systems, and a reader cannot say why one is rounder than the other. Radii that
     * need to nest (a photograph inside a card, a bar inside a readout) are derived
     * from the outer radius with `nestedCornerRadius`, so the set stays four deep
     * however many boxes are inside one another.
     */
    public val HairlineRadius: Dp = 3.dp
    public val RadiusSmall: Dp = 12.dp
    public val RadiusMedium: Dp = 20.dp
    public val RadiusFull: Dp = 999.dp
    public val Radius: Dp = RadiusSmall
    public val RadiusLarge: Dp = RadiusMedium
    /** Soft shadow elevation for modal sheets and floating overlays. */
    public val ElevationOverlay: Dp = 12.dp

    // ── type ─────────────────────────────────────────────────────────────────
    /**
     * Headline serif: Instrument Serif. High contrast, tight, and set large
     * enough that it carries the page on its own.
     *
     * It is used at *display* sizes only, and always with negative tracking (see
     * [Optical]). Set at 40px with default spacing it reads like a default font;
     * set at 44px and tracked to -0.9 it reads like a masthead, which is the
     * whole difference between a template and a book.
     */
    public val Serif: FontFamily
        @Composable get() = FontFamily(
            Font(Res.font.instrument_serif_regular, FontWeight.Normal, FontStyle.Normal),
            Font(Res.font.instrument_serif_italic, FontWeight.Normal, FontStyle.Italic),
        )

    /**
     * UI grotesque: Inter Tight.
     *
     * Bound at four real weights. Static instances are used rather than the
     * variable font because Compose resolves a weight from the family, and a
     * single-font family cannot.
     */
    public val Sans: FontFamily
        @Composable get() = FontFamily(
            Font(Res.font.inter_tight_light, FontWeight.Light),
            Font(Res.font.inter_tight_regular, FontWeight.Normal),
            Font(Res.font.inter_tight_medium, FontWeight.Medium),
            Font(Res.font.inter_tight_semibold, FontWeight.SemiBold),
        )

    /**
     * Numbers: Inter Tight with tabular figures on.
     *
     * Deliberately the same face as [Sans] and not an imported mono. A second
     * typeface would be a third voice on the page; the figures already stand
     * apart because they are set far larger than everything around them. What
     * matters is that the digits are tabular, so a column of amounts aligns.
     */
    public val Mono: FontFamily
        @Composable get() = Sans

    public val display: TextUnit = 44.sp
    public val title: TextUnit = 30.sp
    public val heading: TextUnit = 19.sp
    public val body: TextUnit = 15.sp
    public val caption: TextUnit = 12.sp
    public val monoLarge: TextUnit = 48.sp
    public val monoSmall: TextUnit = 13.sp

    /**
     * A field name or a tab: one size across the book, sentence case, barely tracked.
     *
     * It was 10sp uppercase with 1.5sp of tracking, which is the eyebrow's voice, not a
     * label's — see [com.ariadne.design.Label]. 12sp medium at 0.1sp is the smallest
     * size that still reads as a name rather than as a caption.
     */
    public val label: TextUnit = 12.sp
    public val labelTracking: TextUnit = 0.1.sp
    public val labelWeight: FontWeight = FontWeight.Medium
}

/**
 * Optical corrections, applied per size.
 *
 * Type set at 44px and type set at 10px cannot share letter-spacing: big upright
 * serif wants slight pull while italic serif needs >= 0 tracking so cursive joins
 * never collide.
 */
public object Optical {
    /** Display serif (upright): crisp, tight masthead rhythm. */
    public val displayTracking: TextUnit = (-0.5).sp
    public val titleTracking: TextUnit = (-0.25).sp
    public val headingTracking: TextUnit = 0.sp
    /** Italic serif: never negative tracking, so italic swashes stay clear. */
    public val italicTracking: TextUnit = 0.sp
    /** Body copy wants a hair of positive tracking at small sizes. */
    public val bodyTracking: TextUnit = (0.05).sp
    /** Figures are pulled tight so a long amount reads as one object. */
    public val numeralTracking: TextUnit = (-0.4).sp

    /**
     * The scale factor for a fluid headline: type grows with the measure, so a
     * desktop window does not show a phone-sized headline in the middle of a
     * field of white.
     */
    public fun displayScale(wide: Boolean): Float = if (wide) 1.28f else 1f
}

/** Which stock the app is currently printed on. */
public data class Paper(
    public val isNight: Boolean,
    public val ground: Color? = null,
) {
    public val bg: Color get() = ground ?: if (isNight) Bone.Night else Bone.Paper
    public val raised: Color get() = if (isNight) Bone.NightRaised else Bone.PaperRaised
    public val sunk: Color get() = if (isNight) Bone.NightSunk else Bone.PaperSunk
    public val edge: Color get() = if (isNight) Bone.NightEdge else Bone.Edge
    public val edgeStrong: Color get() = if (isNight) Bone.NightEdgeStrong else Bone.EdgeStrong
    public val ink: Color get() = if (isNight) Bone.NightInk else Bone.Ink
    public val inkMid: Color get() = if (isNight) Bone.NightInkMid else Bone.InkMid
    public val inkSoft: Color get() = if (isNight) Bone.NightInkSoft else Bone.InkSoft
    public val inkFaint: Color get() = if (isNight) Bone.NightInkFaint else Bone.InkFaint
    public val inkGhost: Color get() = if (isNight) Bone.NightInkGhost else Bone.InkGhost
    public val blue: Color get() = if (isNight) Bone.NightBlue else Bone.Blue
    public val blueWash: Color get() = if (isNight) Bone.NightBlueWash else Bone.BlueWash
    public val blueEdge: Color get() = if (isNight) Bone.NightBlueEdge else Bone.BlueEdge

    /** The warm accent, on this stock. A mark or a figure; never a background. */
    public val brass: Color get() = if (isNight) Bone.NightBrass else Bone.Brass

    /** The warm accent at a weight that can carry text on this stock. */
    public val brassInk: Color get() = if (isNight) Bone.NightBrassInk else Bone.BrassInk

    /** The pressed state of blue. Exposed so a control can ring itself in it. */
    public val bluePressed: Color get() = if (isNight) Bone.NightBlueEdge else Bone.BluePressed

    /** The night weight of the shutter's seat; the same navy, on darker paper. */
    public val navy: Color get() = Bone.Navy

    /** Ink for text that sits *on* blue. */
    public val onBlue: Color get() = if (isNight) Bone.Night else Bone.PaperRaised

    /** The trip page's ground, on this palette. */
    public val tripGround: Color get() = if (isNight) Bone.NightTripGround else Bone.TripGround

    /** The same palette, on the trip page's warmer ground. */
    public fun onTripGround(): Paper = copy(ground = tripGround)

    /** Kept for the pages that still say `thread`; blue is the thread now. */
    public val thread: Color get() = blue

    /** A rule meant to be barely there: table rows, plate ground. */
    public val hairline: Color get() = if (isNight) Bone.NightEdge else Bone.Edge

    /** What a sheet puts between itself and the photograph behind it. */
    public val scrim: Color get() = if (isNight) Bone.NightScrim else Bone.Scrim

    public companion object {
        public val Light: Paper = Paper(isNight = false)
        public val Night: Paper = Paper(isNight = true)
    }
}
