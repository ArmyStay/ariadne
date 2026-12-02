package com.ariadne.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextAlign
import com.ariadne.design.TravelGlobeArtwork
import com.ariadne.design.TripStockPhoto
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.AppModel
import com.ariadne.app.AppUiState
import com.ariadne.app.displayTitle
import com.ariadne.app.humanShort
import com.ariadne.design.Action
import com.ariadne.design.Bone
import com.ariadne.design.Body
import com.ariadne.design.Glyph
import com.ariadne.design.Icon
import com.ariadne.design.Label
import com.ariadne.design.LocalTextTranslation
import com.ariadne.design.NightBackdrop
import com.ariadne.design.Paper
import com.ariadne.design.QuietAction
import com.ariadne.design.Rule
import com.ariadne.design.Title
import com.ariadne.design.nestedCornerRadius
import com.ariadne.model.LocalDay
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import com.ariadne.design.tap

/**
 * The camera, open over the page you were on.
 *
 * This is the change that makes the shutter feel like a shutter. Before, tapping it
 * navigated to a viewfinder *page*, and the photograph arrived on a second page after
 * that — three screens to keep one receipt, two of which were the same nothing, and
 * the screen you actually wanted back had to be rebuilt when you returned.
 *
 * Now nothing navigates. The camera rises over Today (or Days, or the day's record),
 * the frame becomes the sheet over that same page, and putting the amount in drops
 * you back exactly where you stood: same tab, same day, same scroll, with the day's
 * figure already moved.
 *
 * The page itself is a plate in a book: paper with a wash of blue and a route drawn
 * across it ([ScannerBackdrop]), a dark frame with crop marks at its corners
 * ([PlateMarks]), the hint beneath it between two hairlines, and the shutter in the
 * middle of the library and the day's open figure.
 *
 * The glasses are one small mark in the corner, not a banner. Pairing is a thing you
 * do once, so it is behind a mark that shows the state it is in; the shutter then
 * takes the picture the glasses see, and the phone stays in the pocket.
 */
@Composable
public fun CaptureOverlay(
    state: AppUiState,
    model: AppModel,
    paper: Paper,
    wide: Boolean,
    onFrame: (ByteArray) -> Unit,
    onClose: () -> Unit = { model.closeShutter() },
) {
    val shoot = shutterAction()
    val scope = rememberCoroutineScope()
    val glasses = LocalWearableCapture.current

    val camera = LocalCamera.current
    var glassesCapturing by remember { mutableStateOf(false) }
    val glassesReady = glasses?.connected == true
    val fire: () -> Unit = {
        when {
            glassesCapturing || camera?.capturing == true -> Unit
            glassesReady -> {
                glassesCapturing = true
                scope.launch {
                    try {
                        val frame = withTimeoutOrNull(30_000) { glasses.capture() }
                        if (frame != null && frame.isNotEmpty()) model.capturePhoto(frame)
                        else model.photoCaptureUnavailable("No photo arrived from the glasses. Try again, use Library, or enter manually.")
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        model.photoCaptureUnavailable("The glasses could not take a photo. Try again or disconnect them to use the phone.")
                    } finally { glassesCapturing = false }
                }
            }
            camera?.available == true -> shoot()
            else -> model.photoCaptureUnavailable("Camera not ready. Allow camera access, use Library, or enter manually.")
        }
    }

    // The library, on the same overlay: a receipt you already have is the same
    // intent as one in front of you.
    val import = rememberPhotoImportMany(
        onBytes = { model.importPhotos(it) },
        onUnavailable = {},
        onFailure = model::photoImportFailed,
    )

    val hint = when {
        glassesCapturing || camera?.capturing == true -> "Taking photo…"
        glassesReady -> "Take a photo with your glasses"
        camera?.available == true -> camera.status.takeUnless { it == "Camera ready" } ?: "Tap the frame to keep it"
        else -> camera?.status ?: "Use Library or enter manually"
    }
    val waiting = if (state.tripPending.isEmpty()) {
        "Nothing waiting"
    } else {
        "${state.tripPending.size} waiting"
    }
    val onWaiting: () -> Unit = { model.closeShutter(); model.openCloseDay(state.today) }

    var showGlasses by remember { mutableStateOf(false) }
    var showDays by remember { mutableStateOf(false) }

    // The camera is a page like any other: white paper in the day, dark stock at
    // night. It used to be pinned to a near-black palette, so switching the theme
    // changed everything behind it and left the camera itself dark.
    val camBg = if (paper.isNight) Color(0xFF0B0E14) else paper.bg
    val camSurface = if (paper.isNight) Color(0xFF151A23) else paper.raised
    val camEdge = if (paper.isNight) Color.White.copy(alpha = 0.16f) else paper.edge
    val camInk = if (paper.isNight) Color(0xFFF3F6FA) else paper.ink
    val camSoft = if (paper.isNight) Color.White.copy(alpha = 0.70f) else paper.inkSoft

    BoxWithConstraints(Modifier.fillMaxSize().background(camBg)) {
        // The same weather as the rest of the book: the drawn scanner wash by
        // day, the dark folded stock by night. The camera is a page, not a
        // permanently black room.
        if (paper.isNight) {
            NightBackdrop(paper, Modifier.fillMaxSize())
        } else {
            ScannerBackdrop(paper, Modifier.fillMaxSize())
        }
        val across = wide || maxWidth > maxHeight
        val portraitFrameHeight = (maxHeight - 310.dp).coerceIn(220.dp, 560.dp)

        Column(
            Modifier
                .fillMaxSize()
                .then(if (!across) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(horizontal = if (wide) 48.dp else 20.dp, vertical = 14.dp),
        ) {
            OverlayHead(
                tripName = state.trip?.displayTitle() ?: "Ariadne",
                paper = paper,
                glasses = glasses,
                camSurface = camSurface,
                camEdge = camEdge,
                camInk = camInk,
                onOpenGlasses = { showGlasses = true },
                onClose = onClose,
            )
            Spacer(Modifier.height(12.dp))

            if (across) {
                Row(
                    Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FrameBox(paper, hint, Modifier.weight(1.35f).fillMaxHeight(), fire, onFrame)
                    Column(
                        Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        DayLine(
                            day = state.shutterDay,
                            today = state.calendarToday ?: state.today,
                            paper = paper,
                            camSurface = camSurface,
                            camEdge = camEdge,
                            camInk = camInk,
                        ) {
                            if (!glassesCapturing && camera?.capturing != true) showDays = true
                        }
                        Spacer(Modifier.height(22.dp))
                        ShutterRow(
                            paper = paper,
                            camSurface = camSurface,
                            camEdge = camEdge,
                            camInk = camInk,
                            fire = fire,
                            onImport = import,
                            onManual = model::skipPhotoAndEnterManually,
                        )
                        if (state.tripPending.isNotEmpty()) {
                            Spacer(Modifier.height(14.dp))
                            WaitingReviewPill(
                                waiting = waiting,
                                paper = paper,
                                camSurface = camSurface,
                                camEdge = camEdge,
                                camInk = camInk,
                                onClick = onWaiting,
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        ImportPhotoCard(paper, camSurface, camEdge, camInk, camSoft, import)
                        FigureNote(paper, camSoft, state.captureError)
                    }
                }
            } else {
                FrameBox(paper, hint, Modifier.fillMaxWidth().height(portraitFrameHeight), fire, onFrame)
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DayLine(
                        day = state.shutterDay,
                        today = state.calendarToday ?: state.today,
                        paper = paper,
                        camSurface = camSurface,
                        camEdge = camEdge,
                        camInk = camInk,
                    ) {
                        if (!glassesCapturing && camera?.capturing != true) showDays = true
                    }
                    if (state.tripPending.isNotEmpty()) {
                        WaitingReviewPill(
                            waiting = waiting,
                            paper = paper,
                            camSurface = camSurface,
                            camEdge = camEdge,
                            camInk = camInk,
                            onClick = onWaiting,
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                ShutterRow(
                    paper = paper,
                    camSurface = camSurface,
                    camEdge = camEdge,
                    camInk = camInk,
                    fire = fire,
                    onImport = import,
                    onManual = model::skipPhotoAndEnterManually,
                )
                FigureNote(paper, camSoft, state.captureError)
                Spacer(Modifier.height(8.dp))
            }
        }

        if (showGlasses) {
            GlassesPanel(paper = paper, wearable = glasses, onClose = { showGlasses = false })
        }
        if (showDays) {
            DaySheet(
                days = model.daysOpenForFiling(),
                selected = state.shutterDay,
                today = state.calendarToday ?: state.today,
                paper = paper,
                onChoose = { day ->
                    model.chooseShutterDay(day)
                    showDays = false
                },
                onClose = { showDays = false },
            )
        }
    }
}

/**
 * The head of the overlay: the way out on the left, the journey this photograph
 * belongs to on the right, and — when the platform has them — one small mark for the
 * glasses, showing whether they are paired.
 *
 * Closing is the same gesture as `Back`: `closeShutter()` puts the camera away and
 * leaves you on the page underneath, with nothing to undo.
 */
@Composable
private fun OverlayHead(
    tripName: String,
    paper: Paper,
    glasses: WearableCapture?,
    camSurface: Color,
    camEdge: Color,
    camInk: Color,
    onOpenGlasses: () -> Unit,
    onClose: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(camSurface, CircleShape)
                .border(Bone.Hairline, camEdge, CircleShape)
                .tap("Close camera") { onClose() },
            contentAlignment = Alignment.Center,
        ) {
            Body("✕", paper, color = camInk, size = 16.sp, lineHeight = 18.sp)
        }
        Box(
            Modifier
                .weight(1f, fill = false)
                .padding(horizontal = 10.dp)
                .clip(CircleShape)
                .background(camSurface, CircleShape)
                .border(Bone.Hairline, camEdge, CircleShape)
                .padding(horizontal = 16.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Body(tripName, paper, color = camInk, size = 13.sp, lineHeight = 17.sp)
        }
        if (glasses?.available == true) {
            GlassesButton(glasses, paper, camSurface, camEdge, camInk, onOpenGlasses)
        } else {
            Spacer(Modifier.size(44.dp))
        }
    }
}

@Composable
private fun GlassesButton(
    wearable: WearableCapture,
    paper: Paper,
    camSurface: Color,
    camEdge: Color,
    camInk: Color,
    onClick: () -> Unit,
) {
    val active = wearable.connected
    Row(
        Modifier
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .background(if (active) paper.blue else camSurface, CircleShape)
            .border(Bone.Hairline, if (active) paper.blue else camEdge, CircleShape)
            .semantics { contentDescription = "AI Glasses: ${wearable.status}" }
            .tap("Open AI Glasses status") { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassesMark(if (active) paper.onBlue else camInk, 16.dp)
        Spacer(Modifier.width(6.dp))
        Body("AI Glasses", paper, color = if (active) paper.onBlue else camInk, size = 12.sp)
    }
}

/**
 * The one setup that is needed: what the glasses are, what state they are in, and the
 * single thing to press. Pairing happens in Meta AI, so the panel says that plainly
 * rather than pretending to own the flow.
 */
@Composable
private fun GlassesPanel(paper: Paper, wearable: WearableCapture?, onClose: () -> Unit) {
    val connected = wearable?.connected == true
    val state = wearable?.status ?: "Not on this device"
    val sheetRadius = 24.dp
    val sheetInset = 18.dp
    val actionRadius = nestedCornerRadius(sheetRadius, sheetInset)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier
                .fillMaxSize()
                .background(paper.scrim.copy(alpha = 0.45f))
                .tap("Close the glasses panel") { onClose() },
        )
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 22.dp)
                .clip(RoundedCornerShape(sheetRadius))
                .background(paper.raised)
                .border(Bone.Hairline, paper.edge, RoundedCornerShape(sheetRadius))
                .padding(sheetInset),
        ) {
            Label("meta ai glasses", paper, color = paper.inkGhost, size = 8.sp, tracking = 1.4.sp)
            Spacer(Modifier.height(10.dp))
            Title(
                if (connected) "They are paired." else "Not paired yet.",
                paper,
                size = 24.sp,
                lineHeight = 30.sp,
            )
            Spacer(Modifier.height(8.dp))
            Body(
                when {
                    wearable == null -> "This device has no glasses to reach."
                    connected -> "The shutter takes the picture the glasses see, so the phone can stay in your pocket."
                    else -> "Pair once in Meta AI. After that the shutter uses the glasses, and this panel is only a status."
                },
                paper,
                serif = true,
                color = paper.inkSoft,
                size = 15.sp,
                lineHeight = 21.sp,
            )
            Spacer(Modifier.height(14.dp))
            Rule(paper, color = paper.edgeStrong)
            Spacer(Modifier.height(12.dp))
            Label(state, paper, color = paper.inkFaint, size = 9.sp, tracking = 1.2.sp)
            Spacer(Modifier.height(16.dp))
            if (wearable?.available == true) {
                if (connected || wearable.connecting) {
                    Action(
                        if (connected) "Disconnect" else "Cancel connection",
                        paper,
                        { wearable.disconnect() },
                        fill = false,
                        corner = actionRadius,
                    )
                } else {
                    Action(
                        "Connect",
                        paper,
                        { wearable.connect() },
                        fill = false,
                        corner = actionRadius,
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
            QuietAction("Done", paper, onClose, color = paper.inkSoft)
        }
    }
}

/**
 * The frame: the camera's own picture, dark by design, with crop marks over it.
 *
 * The ground is ink rather than blank paper so the frame is a photograph the moment
 * the page opens — before the sensor has delivered its first frame, and on a device
 * with no sensor at all, where the shutter keeps a ruled plate instead.
 */
@Composable
private fun FrameBox(
    paper: Paper,
    hint: String,
    modifier: Modifier,
    onFire: () -> Unit,
    onFrame: (ByteArray) -> Unit,
) {
    val frameShape = RoundedCornerShape(Bone.RadiusMedium)
    Box(
        modifier
            .clip(frameShape)
            .background(Color(0xFF06080C))
            .border(Bone.Hairline, Color.White.copy(alpha = 0.14f), frameShape)
            .semantics { contentDescription = "Viewfinder. Tap to keep the photograph." }
            .tap("Keep the photograph") { onFire() },
    ) {
        CameraPlate(paper, Modifier.fillMaxSize(), live = true, onFrame = onFrame)
        PlateMarks(Color.White.copy(alpha = 0.88f), Modifier.fillMaxSize(), inset = 18.dp, arm = 24.dp, thickness = 2.dp)
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.56f), CircleShape)
                .border(Bone.Hairline, Color.White.copy(alpha = 0.18f), CircleShape)
                .padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            Body(
                hint,
                paper,
                color = Color.White.copy(alpha = 0.90f),
                size = 12.sp,
                lineHeight = 16.sp,
                align = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun DayLine(
    day: LocalDay?,
    today: LocalDay?,
    paper: Paper,
    camSurface: Color,
    camEdge: Color,
    camInk: Color,
    onChange: () -> Unit,
) {
    val text = when {
        day == null -> "Filing on: Select day"
        today != null && day == today -> LocalTextTranslation.current("Filing on: Today, ${day.localizedDate(includeYear = false)}")
        else -> LocalTextTranslation.current("Filing on: ${day.localizedDate(includeYear = false)}")
    }
    Row(
        Modifier
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .background(camSurface, CircleShape)
            .border(Bone.Hairline, camEdge, CircleShape)
            .tap("Change filing day") { onChange() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Glyph.Date, paper, size = 14.dp, color = camInk.copy(alpha = 0.8f))
        Spacer(Modifier.width(7.dp))
        Body(text, paper, color = camInk, size = 12.sp, lineHeight = 16.sp)
        Spacer(Modifier.width(6.dp))
        Icon(Glyph.Chevron, paper, size = 12.dp, color = camInk.copy(alpha = 0.7f))
    }
}

@Composable
private fun WaitingReviewPill(
    waiting: String,
    paper: Paper,
    camSurface: Color,
    camEdge: Color,
    camInk: Color,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .background(camSurface, CircleShape)
            .border(Bone.Hairline, camEdge, CircleShape)
            .tap("Review $waiting") { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Glyph.Waiting, paper, size = 14.dp, color = camInk.copy(alpha = 0.85f))
        Spacer(Modifier.width(6.dp))
        Body(waiting, paper, color = camInk, size = 12.sp, lineHeight = 16.sp, tnum = true)
    }
}

/**
 * The choice of day, as a page of the calendar rather than a wheel.
 *
 * Only days that have happened are here — not disabled, absent — so the rule is
 * something you can see rather than something you are told after trying. The sheet
 * says the rule once, in a sentence, and then gets out of the way.
 */
@Composable
private fun DaySheet(
    days: List<LocalDay>,
    selected: LocalDay?,
    today: LocalDay?,
    paper: Paper,
    onChoose: (LocalDay) -> Unit,
    onClose: () -> Unit,
) {
    val sheetRadius = 24.dp
    val sheetInset = 18.dp
    val pipRadius = nestedCornerRadius(sheetRadius, sheetInset)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier
                .fillMaxSize()
                .background(paper.scrim.copy(alpha = 0.45f))
                .tap("Close the day sheet") { onClose() },
        )
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 22.dp)
                .clip(RoundedCornerShape(sheetRadius))
                .background(paper.raised)
                .border(Bone.Hairline, paper.edge, RoundedCornerShape(sheetRadius))
                .padding(sheetInset),
        ) {
            Label("the day", paper, color = paper.inkGhost, size = 8.sp, tracking = 1.4.sp)
            Spacer(Modifier.height(10.dp))
            Title("Which day is this for?", paper, size = 24.sp, lineHeight = 30.sp)
            Spacer(Modifier.height(8.dp))
            Body(
                "A photograph belongs to a day that has happened. Yesterday's receipt " +
                    "can be filed on yesterday; tomorrow's cannot be filed at all.",
                paper,
                serif = true,
                color = paper.inkSoft,
                size = 15.sp,
                lineHeight = 21.sp,
            )
            Spacer(Modifier.height(16.dp))
            if (days.isEmpty()) {
                Body(
                    "None of this journey's days has happened yet, so there is nothing here to file into.",
                    paper,
                    color = paper.inkFaint,
                    size = 13.sp,
                    lineHeight = 19.sp,
                )
            } else {
                Column(Modifier.heightIn(max = 232.dp).verticalScroll(rememberScrollState())) {
                    days.chunked(4).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { day ->
                                DayPip(
                                    day = day,
                                    selected = day == selected,
                                    isToday = today != null && day == today,
                                    paper = paper,
                                    corner = pipRadius,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onChoose(day) },
                                )
                            }
                            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Rule(paper, color = paper.edgeStrong)
            Spacer(Modifier.height(12.dp))
            QuietAction("Done", paper, onClose, color = paper.inkSoft)
        }
    }
}

/** One day in the sheet: the weekday in small caps, the date under it. */
@Composable
private fun DayPip(
    day: LocalDay,
    selected: Boolean,
    isToday: Boolean,
    paper: Paper,
    corner: androidx.compose.ui.unit.Dp = 6.dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val ink = if (selected) paper.onBlue else paper.inkMid
    val pipShape = RoundedCornerShape(corner)
    Column(
        modifier
            .clip(pipShape)
            .background(if (selected) paper.blue else Color.Transparent)
            .border(
                Bone.Hairline,
                if (selected) paper.blueEdge else paper.edge,
                pipShape,
            )
            .semantics { contentDescription = "File on ${spokenDay(day.iso)}" }
            .tap("File this photograph on that day") { onClick() }
            .padding(vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Label(
            if (isToday) LocalTextTranslation.current("today") else day.localizedWeekday(),
            paper,
            color = if (selected) ink else paper.inkFaint,
            size = 7.sp,
            tracking = 1.sp,
        )
        Spacer(Modifier.height(3.dp))
        Label(spokenDay(day.iso), paper, color = ink, size = 10.sp, tracking = 0.6.sp)
    }
}

@Composable
private fun ShutterRow(
    paper: Paper,
    camSurface: Color,
    camEdge: Color,
    camInk: Color,
    fire: () -> Unit,
    onImport: () -> Unit,
    onManual: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.weight(1f)) {
            if (pickerAvailable()) {
                CaptureSidePill("Library", Glyph.Photograph, paper, camSurface, camEdge, camInk, onImport)
            }
        }
        Shutter(paper, fire)
        Box(Modifier.weight(1f)) {
            CaptureSidePill("Manual", Glyph.Edit, paper, camSurface, camEdge, camInk, onManual)
        }
    }
}

@Composable
private fun CaptureSidePill(
    text: String,
    glyph: Glyph,
    paper: Paper,
    camSurface: Color,
    camEdge: Color,
    camInk: Color,
    onClick: () -> Unit,
) {
    val pillShape = RoundedCornerShape(Bone.RadiusFull)
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(pillShape)
            .background(camSurface, pillShape)
            .border(Bone.Hairline, camEdge, pillShape)
            .tap(text, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(glyph, paper, size = 18.dp, color = camInk)
        Spacer(Modifier.height(4.dp))
        Body(
            text,
            paper,
            color = camInk,
            size = 12.sp,
            lineHeight = 15.sp,
            align = TextAlign.Center,
        )
    }
}

/** A second visual entry to the same receipt picker on wide layouts. */
@Composable
private fun ImportPhotoCard(
    paper: Paper,
    camSurface: Color,
    camEdge: Color,
    camInk: Color,
    camSoft: Color,
    onImport: () -> Unit,
) {
    if (!pickerAvailable()) return
    val cardRadius = Bone.RadiusMedium
    val cardInset = 14.dp
    val thumbRadius = nestedCornerRadius(cardRadius, cardInset)
    val thumbInset = 3.dp
    val photoRadius = nestedCornerRadius(thumbRadius, thumbInset)
    val shape = RoundedCornerShape(cardRadius)
    val thumbShape = RoundedCornerShape(thumbRadius)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(camSurface)
            .border(Bone.Hairline, camEdge, shape)
            .tap("Import receipt photos", onClick = onImport)
            .padding(cardInset),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(thumbShape)
                .background(if (paper.isNight) Color.White.copy(alpha = 0.08f) else paper.sunk)
                .padding(thumbInset),
            contentAlignment = Alignment.Center,
        ) {
            TripStockPhoto(7, Modifier.fillMaxSize().clip(RoundedCornerShape(photoRadius)).alpha(0.85f))
        }
        Column(Modifier.weight(1f)) {
            Body("Import from Library", paper, color = camInk, size = 14.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(2.dp))
            Body("Add existing receipt photos", paper, color = camSoft, size = 12.sp, lineHeight = 16.sp)
        }
        Icon(Glyph.Chevron, paper, size = 15.dp, color = camSoft)
    }
}

@Composable
private fun FigureNote(paper: Paper, camSoft: Color, error: String?) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        error?.let {
            Body(it, paper, color = paper.ink, size = 12.sp, lineHeight = 17.sp, align = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
        }
        Body(
            "Photograph now · settle the amount later",
            paper,
            color = camSoft,
            size = 11.sp,
            lineHeight = 16.sp,
            align = TextAlign.Center,
        )
    }
}

/**
 * The empty case: a camera with no trip to file into.
 *
 * Kept as a real screen rather than an overlay, because there is nothing to overlay:
 * the person has not started a journey, and the honest answer is a page that says so
 * with the two ways forward.
 */
@Composable
public fun NoTripForCamera(model: AppModel, paper: Paper, closed: Boolean) {
    Column(Modifier.fillMaxSize().background(paper.bg).padding(Bone.Margin)) {
        Spacer(Modifier.height(30.dp))
        Title(
            if (closed) "This trip is closed." else "No trip is open.",
            paper,
            size = 30.sp,
            italic = true,
        )
        Spacer(Modifier.height(12.dp))
        Label(
            if (closed) {
                "Its photographs are still here, and its card is still yours."
            } else {
                "A photograph needs a journey to belong to."
            },
            paper,
            color = paper.inkSoft,
            size = 11.sp,
            tracking = 0.4.sp,
        )
        Spacer(Modifier.height(20.dp))
        com.ariadne.design.PillButton("Open Your Trips", paper) { model.go(com.ariadne.app.Route.Trips) }
    }
}
