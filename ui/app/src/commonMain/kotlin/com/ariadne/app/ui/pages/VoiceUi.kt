package com.ariadne.app.ui.pages

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.AppModel
import com.ariadne.app.AppUiState
import com.ariadne.design.Body
import com.ariadne.design.Bone
import com.ariadne.design.Label
import com.ariadne.design.Paper
import com.ariadne.design.QuietAction
import com.ariadne.design.Rule
import com.ariadne.design.Title
import com.ariadne.design.tap

/**
 * The microphone, drawn.
 *
 * A capsule, the cradle it sits in, a stem and the line it stands on — the shape
 * everyone already knows, at one weight, in ink. Nothing animates: a mark that moves
 * on its own is a mark you stop trusting.
 */
@Composable
internal fun MicMark(color: Color, extent: Dp = 16.dp) {
    Canvas(Modifier.size(extent)) {
        val w = size.width
        val h = size.height
        val stroke = 1.5.dp.toPx()
        // The capsule.
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.36f, h * 0.07f),
            size = Size(w * 0.28f, h * 0.44f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
            style = Stroke(stroke),
        )
        // The cradle, from three o'clock round the bottom to nine.
        drawArc(
            color = color,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.23f, h * 0.32f),
            size = Size(w * 0.54f, h * 0.42f),
            style = Stroke(stroke),
        )
        // The stem and the line it stands on.
        drawLine(color, Offset(w * 0.5f, h * 0.74f), Offset(w * 0.5f, h * 0.89f), stroke)
        drawLine(color, Offset(w * 0.33f, h * 0.89f), Offset(w * 0.67f, h * 0.89f), stroke)
    }
}

/** Small, slow-moving buffer mark: visible progress without inventing a percentage. */
@Composable
internal fun VoiceActivity(phase: VoiceEntryPhase, paper: Paper) {
    val transition = rememberInfiniteTransition(label = "voice-buffer")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(3) { index ->
            val level by transition.animateFloat(
                initialValue = 0.28f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 520, delayMillis = index * 140),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "voice-buffer-$index",
            )
            Box(
                Modifier.width(3.dp).height((5f + level * 9f).dp)
                    .background(paper.blue, RoundedCornerShape(2.dp)),
            )
        }
        Spacer(Modifier.width(8.dp))
        Body(
            if (phase == VoiceEntryPhase.PREPARING) "Preparing offline voice…" else "Listening locally…",
            paper,
            color = paper.inkSoft,
            size = 11.sp,
        )
    }
}

/**
 * The microphone as a round button.
 *
 * A disc with a hairline rim, the same weight as every other round mark in the app.
 * While it is listening the disc takes the wash and the mark takes the blue, so the
 * only thing that changes on screen is the thing that is happening.
 */
@Composable
internal fun MicDisc(
    paper: Paper,
    listening: Boolean,
    description: String,
    extent: Dp = 52.dp,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(extent)
            .clip(CircleShape)
            .background(if (listening) paper.blueWash else paper.raised)
            .border(Bone.Hairline, if (listening) paper.blue.copy(alpha = 0.55f) else paper.edgeStrong, CircleShape)
            .semantics { contentDescription = description }
            .tap("Say the amount", enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        MicMark(
            color = when {
                !enabled -> paper.inkGhost
                listening -> paper.blue
                else -> paper.inkMid
            },
            extent = extent * 0.36f,
        )
    }
}

/**
 * The microphone as one line of the sheet: a whisper, not a third button.
 *
 * The kept photograph offers two actions and then this, quieter than both, because
 * saying the amount is optional — the entry can wait for Close Day.
 */
@Composable
internal fun MicAction(
    paper: Paper,
    listening: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .clip(shape)
            .background(if (listening) paper.blueWash else Color.Transparent)
            .border(
                Bone.Hairline,
                if (listening) paper.blue.copy(alpha = 0.45f) else paper.edgeStrong,
                shape,
            )
            .semantics {
                contentDescription = when {
                    !enabled -> "Say the amount, not available in this build"
                    listening -> "Listening for the amount"
                    else -> "Say the amount"
                }
            }
            .tap("Say the amount", enabled = enabled) { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        val tint = when {
            !enabled -> paper.inkGhost
            listening -> paper.blue
            else -> paper.inkMid
        }
        MicMark(tint, 16.dp)
        Spacer(Modifier.width(10.dp))
        Body(
            when {
                !enabled -> "No microphone in this build"
                listening -> "Listening…"
                else -> "Say the amount"
            },
            paper,
            color = tint,
            size = 13.sp,
        )
    }
}

/** Compatibility entry point: all Home dictation now opens the shared, review-before-save manual form. */
@Composable
internal fun HomeVoicePanel(
    state: AppUiState,
    model: AppModel,
    paper: Paper,
    onClose: () -> Unit,
) {
    LaunchedEffect(Unit) {
        onClose()
        model.openManualEntryWithVoice()
    }
}
