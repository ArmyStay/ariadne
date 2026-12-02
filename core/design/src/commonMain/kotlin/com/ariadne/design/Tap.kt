package com.ariadne.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role

/**
 * A press that a screen reader can make as well, with tactile scale (`0.97`) and
 * light haptic feedback so every interactive control responds immediately.
 *
 * Pass the words the tap performs, not its name: "Close today" is an instruction a
 * person can follow without seeing the block; "Tap" is not.
 */
@Composable
public fun Modifier.tap(
    label: String,
    enabled: Boolean = true,
    role: Role = Role.Button,
    onClick: () -> Unit,
): Modifier {
    val translatedLabel = LocalTextTranslation.current(label)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val reduced = LocalMotionPreference.current.reduced
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reduced) 0.97f else 1f,
        animationSpec = tween(durationMillis = if (reduced) 0 else 90, easing = Motion.Ease),
        label = "tapScale",
    )
    val haptics = LocalHapticFeedback.current
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }.clickable(
        interactionSource = source,
        indication = null,
        enabled = enabled,
        role = role,
        onClickLabel = translatedLabel,
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
    )
}

