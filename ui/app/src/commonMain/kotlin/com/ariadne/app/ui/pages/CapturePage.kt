package com.ariadne.app.ui.pages

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.AppModel
import com.ariadne.app.AppTextKey
import com.ariadne.app.AppUiState
import com.ariadne.app.language
import com.ariadne.app.displayTitle
import com.ariadne.app.Route
import com.ariadne.design.Action
import com.ariadne.design.Body
import com.ariadne.design.Bone
import com.ariadne.design.Glyph
import com.ariadne.design.Icon
import com.ariadne.design.Label
import com.ariadne.design.Motion
import kotlinx.coroutines.launch
import com.ariadne.design.OutlineAction
import com.ariadne.design.Paper
import com.ariadne.design.QuietAction
import com.ariadne.design.Rule
import com.ariadne.design.tap

/**
 * Page 4 — Capture.
 *
 * One frame, one control, no fields. The photograph is inset with a wide margin
 * so the page reads as a plate in a book rather than a camera app: everything
 * around it is quiet paper, and the only ink is the shutter.
 */
@Composable
public fun CapturePage(
    state: AppUiState,
    model: AppModel,
    paper: Paper,
    wide: Boolean,
    onShutter: () -> Unit,
    onImport: () -> Unit = {},
    onFrame: (ByteArray) -> Unit = {},
) {
    val t = language()
        val t = language()
    // Direct/keyboard entry uses the same surface as the centre dock, including
    // glasses, manual entry, Library and the filing date; no second capture flow.
    if (state.trip?.acceptsCaptures == true) {
        if (state.sheetCaptureId != null) return // release the sensor while reviewing a photo
        val filing = state.shutterDay ?: model.daysOpenForFiling().firstOrNull()
        if (filing != null) {
            androidx.compose.runtime.LaunchedEffect(state.trip.id) { model.chooseShutterDay(filing) }
            CaptureOverlay(
                state.copy(shutterDay = filing), model, paper, wide, onFrame,
                onClose = { model.closeShutter(); model.back() },
            )
        } else {
            Column(Modifier.fillMaxSize().padding(Bone.Margin)) {
                Body(t.text(AppTextKey.CapJourneyNotStarted), paper)
                QuietAction(t.text(AppTextKey.Back), paper, { model.back() })
            }
        }
        return
    }
    val shoot = shutterAction()
    val closedTrip = state.trip?.takeIf { !it.acceptsCaptures }

    // The picker is shared with the front page; see rememberPhotoImport. A target
    // with no picker falls through to the host's fallback rather than presenting
    // a control that silently does nothing.
    val import = rememberPhotoImportMany(
        onBytes = { model.importPhotos(it) },
        onUnavailable = onImport,
        onFailure = model::photoImportFailed,
    )
    // Three answers, in order of what a person means by pressing the frame:
    //
    //   a camera  -> fire it, and the bytes come back through onFrame;
    //   a picker  -> open it, because on a desktop or in a browser the photograph
    //                already exists and pretending a shutter fired is theatre;
    //   neither   -> the caller's plate, which is a drawing of a receipt and says so.
    //
    // The middle case is the one that was missing: the browser offered "No camera
    // here — tap for a plate", and tapping filed an empty plate into the record
    // while a perfectly good file input sat one row further down the page.
    val hasCamera = cameraAvailable()
    val hasPicker = pickerAvailable()
    val fire: () -> Unit = when {
        hasCamera -> ({ shoot() })
        hasPicker -> import
        else -> onShutter
    }
    Box(Modifier.fillMaxSize().background(paper.bg)) {
        ScannerBackdrop(paper, Modifier.fillMaxSize())
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = if (wide) 56.dp else Bone.Margin, vertical = 22.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QuietAction(t.text(AppTextKey.CapHome), paper, { model.go(Route.Home) })
            Label(state.trip?.displayTitle() ?: "Ariadne", paper, color = paper.inkFaint)
            QuietAction(t.text(AppTextKey.Today), paper, { model.openCloseDay(state.today) })
        }

        Spacer(Modifier.height(20.dp))
        Rule(paper)

        // A closed trip cannot receive photographs, and neither can nothing.
        // Say so, and give the ways out, rather than showing a shutter that would
        // silently do nothing.
        if (state.trip == null) {
            Spacer(Modifier.weight(1f))
            Body(
                t.text(AppTextKey.CapNoTripOpenBody),
                paper,
                serif = true,
                color = paper.inkSoft,
                size = 18.sp,
            )
            Spacer(Modifier.height(24.dp))
            OutlineAction(t.text(AppTextKey.HomeTheRegister), paper, { model.go(Route.Trips) })
            Spacer(Modifier.weight(1f))
            return@Column
        }
        if (closedTrip != null) {
            Spacer(Modifier.weight(1f))
            Body(
                t.text(AppTextKey.CapTripClosedBody),
                paper,
                serif = true,
                color = paper.inkSoft,
                size = 18.sp,
            )
            Spacer(Modifier.height(24.dp))
            Action(t.text(AppTextKey.HomeSeeCard), paper, { model.go(Route.TripCard(closedTrip.id)) }, accent = true)
            Spacer(Modifier.height(12.dp))
            OutlineAction(t.text(AppTextKey.HomeTheRegister), paper, { model.go(Route.Trips) })
            Spacer(Modifier.weight(1f))
            return@Column
        }

        Spacer(Modifier.weight(0.6f))

        // The plate. Square, inset, hairline-framed; the frame is the point.
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .tap(t.text(AppTextKey.CapKeepPhoto)) { fire() }
                .semantics { contentDescription = t.text(AppTextKey.CapViewfinder) },
        ) {
            // The live frame if the target has a camera, the ruled plate if not.
            // Same frame either way, so the shutter never lies about what it saw.
            CameraPlate(paper, Modifier.fillMaxSize(), live = true, onFrame = onFrame)
        }

        // The hint sits under the frame, not on it.
        //
        // It used to be drawn over the photograph as tracked capitals — "TAP
        // ANYWHERE TO KEEP" across the bottom of the live preview, which is the one
        // place a viewfinder must stay clear. It also said "anywhere" when only the
        // frame is tappable, so it was both in the way and wrong. Short, plain, and
        // outside the picture.
        Spacer(Modifier.height(10.dp))
        Label(
            when {
                hasCamera -> t.text(AppTextKey.CapTapFrame)
                hasPicker -> t.text(AppTextKey.CapNoCameraImport)
                else -> t.text(AppTextKey.CapNoCameraPlate)
            },
            paper,
            color = paper.inkFaint,
            size = 9.sp,
            tracking = 1.2.sp,
        )

        val wearable = LocalWearableCapture.current
        if (wearable != null && wearable.available) {
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Glyph.Camera, paper, size = 11.dp, color = paper.inkFaint)
                Spacer(Modifier.width(6.dp))
                QuietAction(
                    if (wearable.connected) t.text(AppTextKey.CapGlassesConnected) else t.text(AppTextKey.CapConnectGlasses),
                    paper,
                    { if (wearable.connected) wearable.disconnect() else wearable.connect() },
                    color = paper.inkFaint,
                )
            }
        }

        Spacer(Modifier.weight(0.5f))

        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Offered only where a picker exists: the shutter is one way in, the
            // library is the other, and a control that cannot work is not offered.
            // The shutter stays centred either way, because it is the page.
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (pickerAvailable()) {
                    QuietAction(t.text(AppTextKey.CapFromTheLibrary), paper, import)
                }
            }
            Shutter(paper, fire)
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                QuietAction(
                    if (state.tripSettled) t.text(AppTextKey.CapNothingWaiting) else t.text(AppTextKey.CapWaitingCount, "count" to state.tripPending.size),
                    paper,
                    { model.openCloseDay(state.today) },
                    color = if (state.tripSettled) paper.inkFaint else paper.inkMid,
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        Rule(paper)
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Glyph.Budget, paper, size = 12.dp, color = paper.inkFaint)
            Spacer(Modifier.width(7.dp))
            Label(t.text(AppTextKey.CapNoFigureYet), paper, color = paper.inkFaint, size = 9.sp, tracking = 1.3.sp)
        }
    }
    }
}

/**
 * The shutter: an ink dot with a hairline ring. Nothing about it is a button in
 * the Material sense, which is exactly why it reads as a physical control.
 */
@Composable
internal fun Shutter(paper: Paper, onClick: () -> Unit) {
    val t = language()
    val shutterLabel = t.text(AppTextKey.CapShutter)
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val pulse = remember { Animatable(0f) }
    Box(contentAlignment = Alignment.Center) {
        if (pulse.value > 0.01f) {
            val scale = 1f + 0.34f * pulse.value
            Box(
                Modifier
                    .size(88.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        alpha = 1f - pulse.value
                    }
                    .border(2.dp, paper.raised, CircleShape),
            )
        }
        Box(
            Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(paper.raised.copy(alpha = if (paper.isNight) 0.16f else 1f))
                .border(2.dp, if (paper.isNight) paper.raised.copy(alpha = 0.85f) else paper.blueEdge, CircleShape)
                .semantics { contentDescription = shutterLabel }
                .tap(t.text(AppTextKey.NavTakePhoto)) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    scope.launch {
                        pulse.snapTo(0f)
                        pulse.animateTo(1f, tween(durationMillis = 220, easing = Motion.Ease))
                        pulse.snapTo(0f)
                    }
                    onClick()
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(70.dp).background(paper.blue, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Glyph.Camera, paper, size = 24.dp, color = paper.onBlue)
            }
        }
    }
}

/**
 * Ruled field: what a blank photographic plate looks like in this language.
 *
 * Crop marks in the four corners and one register cross in the middle. It reads
 * as a plate waiting for an image rather than as an empty box — which matters,
 * because on a device with no camera bound the frame is exactly what it is.
 */
@Composable
private fun PlateField(paper: Paper) {
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val step = 26f
        var y = step
        while (y < size.height) {
            drawLine(
                color = paper.edge.copy(alpha = 0.45f),
                start = androidx.compose.ui.geometry.Offset(0f, y),
                end = androidx.compose.ui.geometry.Offset(size.width, y),
                strokeWidth = 0.5f,
            )
            y += step
        }

        // Crop marks: 10% in from each corner, the way a plate is trimmed.
        val inset = size.minDimension * 0.08f
        val arm = size.minDimension * 0.05f
        val ink = paper.edge
        fun mark(x: Float, y: Float, dx: Float, dy: Float) {
            drawLine(ink, androidx.compose.ui.geometry.Offset(x, y), androidx.compose.ui.geometry.Offset(x + dx, y), 1f)
            drawLine(ink, androidx.compose.ui.geometry.Offset(x, y), androidx.compose.ui.geometry.Offset(x, y + dy), 1f)
        }
        mark(inset, inset, arm, arm)
        mark(size.width - inset, inset, -arm, arm)
        mark(inset, size.height - inset, arm, -arm)
        mark(size.width - inset, size.height - inset, -arm, -arm)

        val cx = size.width / 2
        val cy = size.height / 2
        drawLine(ink, androidx.compose.ui.geometry.Offset(cx - 8f, cy), androidx.compose.ui.geometry.Offset(cx + 8f, cy), 1f)
        drawLine(ink, androidx.compose.ui.geometry.Offset(cx, cy - 8f), androidx.compose.ui.geometry.Offset(cx, cy + 8f), 1f)
    }
}

/** Used by other pages where a photograph would sit. */
@Composable
internal fun PhotographPlaceholder(paper: Paper, caption: String, modifier: Modifier = Modifier) {
    Box(modifier.border(Bone.Hairline, paper.edge)) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val step = 22f
            var y = step
            while (y < size.height) {
                drawLine(
                    color = paper.edge.copy(alpha = 0.4f),
                    start = androidx.compose.ui.geometry.Offset(0f, y),
                    end = androidx.compose.ui.geometry.Offset(size.width, y),
                    strokeWidth = 0.5f,
                )
                y += step
            }
        }
        Box(Modifier.fillMaxSize().padding(10.dp), contentAlignment = Alignment.BottomStart) {
            Label(caption, paper, color = paper.inkFaint)
        }
    }
}
