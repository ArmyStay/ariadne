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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.AppModel
import com.ariadne.app.AppTextKey
import com.ariadne.app.AppUiState
import com.ariadne.app.language
import com.ariadne.design.Action
import com.ariadne.design.Body
import com.ariadne.design.Bone
import com.ariadne.design.Label
import com.ariadne.design.Numeral
import com.ariadne.design.OutlineAction
import com.ariadne.design.Paper
import com.ariadne.design.QuietAction
import com.ariadne.design.Rule
import com.ariadne.design.Title
import com.ariadne.design.tap
import com.ariadne.model.CurrencyCode
import com.ariadne.model.Money
import com.ariadne.model.SpokenExpense
import kotlinx.coroutines.delay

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
    val t = language()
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
            t.text(if (phase == VoiceEntryPhase.PREPARING) AppTextKey.VoicePreparing else AppTextKey.VoiceListeningLocally),
            paper,
            color = paper.inkSoft,
            size = 11.sp,
        )
    }
}

/**
 * Tactile 9-bar cadence strip for the full recording sheet.
 *
 * Moves faster and taller while live words are arriving (`speaking = true`) and
 * settles to a calm breath between phrases so the speaker gets immediate visual
 * confirmation that the microphone is hearing them.
 */
@Composable
private fun VoiceWaveformStrip(
    listening: Boolean,
    speaking: Boolean,
    paper: Paper,
) {
    val transition = rememberInfiniteTransition(label = "voice-waveform")
    val heights = listOf(0.42f, 0.68f, 0.92f, 0.56f, 1.0f, 0.62f, 0.88f, 0.64f, 0.44f)
    Row(
        Modifier.height(28.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        heights.forEachIndexed { index, weight ->
            val pulse by transition.animateFloat(
                initialValue = 0.22f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = if (speaking) 300 else 640,
                        delayMillis = index * 65,
                    ),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "voice-wave-$index",
            )
            val amplitude = when {
                !listening -> 4f + pulse * 5f
                speaking -> 6f + pulse * weight * 20f
                else -> 4f + pulse * weight * 9f
            }
            Box(
                Modifier
                    .width(3.dp)
                    .height(amplitude.dp)
                    .background(
                        color = when {
                            !listening -> paper.edgeStrong
                            speaking -> paper.blue
                            else -> paper.blue.copy(alpha = 0.55f)
                        },
                        shape = RoundedCornerShape(1.5.dp),
                    ),
            )
        }
    }
}

/**
 * Centrepiece recording button with concentric breathing rings.
 *
 * When listening, tapping the disc itself finishes and inserts the recording — the
 * gesture people naturally expect from a voice recorder.
 */
@Composable
private fun RecordingDisc(
    listening: Boolean,
    speaking: Boolean,
    finishing: Boolean,
    paper: Paper,
    onFinish: () -> Unit,
) {
    val t = language()
    val transition = rememberInfiniteTransition(label = "voice-disc-ring")
    val outerScale by transition.animateFloat(
        initialValue = 0.86f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (speaking) 620 else 1150),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "voice-disc-outer",
    )
    Box(
        Modifier.size(108.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (listening && !finishing) {
            Box(
                Modifier
                    .size((106f * outerScale).dp)
                    .clip(CircleShape)
                    .background(paper.blue.copy(alpha = if (speaking) 0.14f else 0.07f)),
            )
            Box(
                Modifier
                    .size((88f * (0.92f + (outerScale - 0.86f) * 0.5f)).dp)
                    .clip(CircleShape)
                    .border(Bone.Hairline, paper.blue.copy(alpha = if (speaking) 0.45f else 0.24f), CircleShape),
            )
        } else {
            Box(
                Modifier
                    .size(86.dp)
                    .clip(CircleShape)
                    .border(Bone.Hairline, paper.edgeStrong, CircleShape),
            )
        }
        val canTapDisc = listening && !finishing
        Box(
            Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(if (listening) paper.blue else paper.sunk)
                .border(
                    Bone.Hairline,
                    if (listening) paper.blue else paper.edgeStrong,
                    CircleShape,
                )
                .then(
                    if (canTapDisc) {
                        Modifier.tap(t.text(AppTextKey.VoiceStopAndInsert)) { onFinish() }
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (listening && !finishing) {
                // Classic recorder stop square beside the mic identity: unmistakable "tap to stop".
                MicMark(color = paper.onBlue, extent = 26.dp)
            } else {
                MicMark(color = paper.inkSoft, extent = 24.dp)
            }
        }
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
    val t = language()
    Box(
        Modifier
            .size(extent)
            .clip(CircleShape)
            .background(if (listening) paper.blueWash else paper.raised)
            .border(Bone.Hairline, if (listening) paper.blue.copy(alpha = 0.55f) else paper.edgeStrong, CircleShape)
            .semantics { contentDescription = description }
            .tap(t.text(AppTextKey.VoiceSayAmount), enabled = enabled) { onClick() },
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
    corner: Dp = com.ariadne.design.LocalContainerInnerRadius.current ?: 14.dp,
    onClick: () -> Unit,
) {
    val t = language()
    val shape = RoundedCornerShape(corner)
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
                    !enabled -> t.text(AppTextKey.VoiceSayAmountUnavailable)
                    listening -> t.text(AppTextKey.VoiceListeningForAmount)
                    else -> t.text(AppTextKey.VoiceSayAmount)
                }
            }
            .tap(t.text(AppTextKey.VoiceSayAmount), enabled = enabled) { onClick() }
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
                !enabled -> t.text(AppTextKey.VoiceNoMicrophone)
                listening -> t.text(AppTextKey.VoiceListening)
                else -> t.text(AppTextKey.VoiceSayAmount)
            },
            paper,
            color = tint,
            size = 13.sp,
        )
    }
}

private fun formatClockSeconds(seconds: Int): String {
    val clamped = seconds.coerceAtLeast(0)
    val mins = (clamped / 60).toString().padStart(2, '0')
    val secs = (clamped % 60).toString().padStart(2, '0')
    return "$mins:$secs"
}

/**
 * Editorial Ink recording sheet for bundled offline dictation.
 *
 * Gives tactile recording feedback: a pulsing centrepiece microphone disc that stops
 * and inserts on tap, an elapsed/limit tabular timer, a live speech cadence strip,
 * an always-mounted transcript sheet with live SpokenExpense price/place detection,
 * and a quick Clear control to start over without reopening the model.
 */
@Composable
public fun VoiceOverlay(
    state: AppUiState,
    paper: Paper,
    wide: Boolean,
) {
    val t = language()
    val voice = LocalVoiceEntry.current ?: return
    val defaultCurrency: CurrencyCode = state.manualDraft?.currency?.let(CurrencyCode::parseOrNull)
        ?: state.trip?.baseCurrency
        ?: CurrencyCode.parseOrNull(state.homeCurrency)
        ?: CurrencyCode.of("INR")

    when (val current = voice.overlayState) {
        VoiceOverlayState.Idle -> Unit
        is VoiceOverlayState.Active -> {
            val isListening = current.phase == VoiceEntryPhase.LISTENING
            val isSpeaking = isListening && current.partialText.isNotBlank()
            val hasTranscript = current.transcript.isNotBlank()
            var elapsedSeconds by remember(current.phase, current.startedAtMillis) { mutableIntStateOf(0) }
            LaunchedEffect(isListening, current.startedAtMillis) {
                elapsedSeconds = 0
                if (isListening) {
                    while (elapsedSeconds < current.maxDurationSeconds) {
                        delay(1_000L)
                        elapsedSeconds++
                    }
                }
            }
            val parsedPreview = remember(current.transcript, defaultCurrency) {
                if (hasTranscript) SpokenExpense.parse(current.transcript, defaultCurrency) else null
            }

            Box(
                Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = t.text(AppTextKey.VoiceOfflineDictation) },
                contentAlignment = if (wide) Alignment.Center else Alignment.BottomCenter,
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(paper.ink.copy(alpha = 0.44f))
                        .tap(t.text(AppTextKey.VoiceCancelDictation)) { voice.cancel() },
                )
                Column(
                    Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (wide) 0.dp else 14.dp,
                            vertical = if (wide) 0.dp else 14.dp,
                        )
                        .background(paper.raised)
                        .border(Bone.Hairline, paper.edgeStrong)
                        .padding(horizontal = 24.dp, vertical = 22.dp),
                ) {
                    // Header: eyebrow + live tabular timer
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isListening) paper.blue else paper.edgeStrong),
                            )
                            Label(
                                t.text(if (isListening) AppTextKey.VoiceOnDeviceRecording else AppTextKey.VoiceWarmingModel),
                                paper,
                                color = if (isListening) paper.blue else paper.inkSoft,
                                size = 9.sp,
                                tracking = 1.7.sp,
                            )
                        }
                        Numeral(
                            if (isListening) {
                                "${formatClockSeconds(elapsedSeconds)} / ${formatClockSeconds(current.maxDurationSeconds)}"
                            } else {
                                "00:00"
                            },
                            paper,
                            size = 12.sp,
                            weight = FontWeight.Medium,
                            color = if (isListening) paper.inkMid else paper.inkFaint,
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    Title(
                        when {
                            current.finishing -> t.text(AppTextKey.VoiceFinishingNote)
                            isListening && hasTranscript -> t.text(AppTextKey.VoiceKeepSpeaking)
                            isListening -> t.text(AppTextKey.VoiceSpeakExpense)
                            else -> t.text(AppTextKey.VoicePreparingShort)
                        },
                        paper,
                        size = if (wide) 30.sp else 26.sp,
                        italic = true,
                    )
                    Spacer(Modifier.height(4.dp))
                    Body(
                        if (isListening) {
                            t.text(AppTextKey.VoiceAudioStays)
                        } else {
                            t.text(AppTextKey.VoiceLoadingEnglishModel)
                        },
                        paper,
                        color = paper.inkSoft,
                        size = 12.sp,
                        lineHeight = 18.sp,
                    )

                    Spacer(Modifier.height(18.dp))

                    // Centrepiece tactile recorder stage
                    Column(
                        Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        RecordingDisc(
                            listening = isListening,
                            speaking = isSpeaking,
                            finishing = current.finishing,
                            paper = paper,
                            onFinish = { voice.finishListening() },
                        )
                        Spacer(Modifier.height(10.dp))
                        VoiceWaveformStrip(
                            listening = isListening,
                            speaking = isSpeaking,
                            paper = paper,
                        )
                        Spacer(Modifier.height(6.dp))
                        Label(
                            when {
                                current.finishing -> t.text(AppTextKey.VoiceClosingMic)
                                isListening -> t.text(AppTextKey.VoiceTapMicWhenDone)
                                else -> t.text(AppTextKey.VoiceLoadingModel)
                            },
                            paper,
                            color = paper.inkFaint,
                            size = 8.5.sp,
                            tracking = 1.5.sp,
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    // Always-present transcript plate so layout never jumps mid-sentence
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 84.dp)
                            .background(paper.sunk)
                            .border(Bone.Hairline, if (hasTranscript) paper.blueEdge else paper.edge)
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Label(
                                t.text(if (hasTranscript) AppTextKey.VoiceWordsHeard else AppTextKey.VoiceExamplePhrases),
                                paper,
                                color = if (hasTranscript) paper.blue else paper.inkFaint,
                                size = 8.5.sp,
                                tracking = 1.5.sp,
                            )
                            if (hasTranscript && isListening && !current.finishing) {
                                Box(
                                    Modifier
                                        .tap(t.text(AppTextKey.VoiceClearSpoken)) { voice.clearTranscript() }
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                ) {
                                    Label(t.text(AppTextKey.VoiceClear), paper, color = paper.inkMid, size = 8.5.sp, tracking = 1.4.sp)
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        if (hasTranscript) {
                            Body(
                                "“${current.transcript}”",
                                paper,
                                serif = true,
                                italic = true,
                                color = paper.ink,
                                size = 18.sp,
                                lineHeight = 25.sp,
                            )
                        } else {
                            Body(
                                if (isListening) {
                                    t.text(AppTextKey.VoiceTryPhrases)
                                } else {
                                    t.text(AppTextKey.VoiceReadyMoment)
                                },
                                paper,
                                serif = true,
                                italic = true,
                                color = paper.inkFaint,
                                size = 14.sp,
                                lineHeight = 21.sp,
                            )
                        }

                        if (parsedPreview != null) {
                            val code = parsedPreview.currency ?: defaultCurrency
                            val formatted = Money.ofMinor(parsedPreview.minor).formatWithSymbol(code)
                            val remainder = parsedPreview.remainder.trim()
                                .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                            Spacer(Modifier.height(10.dp))
                            Rule(paper, color = paper.edge)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Label(t.text(AppTextKey.VoiceDetected), paper, color = paper.blue, size = 8.5.sp, tracking = 1.4.sp)
                                Body(
                                    if (remainder.isNotBlank()) "$formatted · $remainder" else formatted,
                                    paper,
                                    color = paper.ink,
                                    size = 13.sp,
                                    align = TextAlign.End,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))
                    val primaryText = when {
                        current.finishing -> t.text(AppTextKey.VoiceFinishing)
                        parsedPreview != null -> {
                            val code = parsedPreview.currency ?: defaultCurrency
                            t.text(AppTextKey.VoiceReview, "amount" to Money.ofMinor(parsedPreview.minor).formatWithSymbol(code))
                        }
                        hasTranscript -> t.text(AppTextKey.VoiceInsertNote)
                        else -> t.text(AppTextKey.VoiceDoneSpeaking)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Action(
                            primaryText,
                            paper,
                            { voice.finishListening() },
                            modifier = Modifier.weight(1.35f),
                            fill = true,
                            enabled = isListening && !current.finishing,
                        )
                        OutlineAction(
                            t.text(AppTextKey.LabelCancel),
                            paper,
                            { voice.cancel() },
                            modifier = Modifier.weight(0.85f),
                        )
                    }
                }
            }
        }
        is VoiceOverlayState.Unavailable -> {
            val unavailable = t.text(AppTextKey.VoiceNoteUnavailable)
            Box(
                Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = unavailable },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(paper.ink.copy(alpha = 0.44f))
                        .tap(t.text(AppTextKey.VoiceDismissNotice)) { voice.dismissNotice() },
                )
                Column(
                    Modifier
                        .widthIn(max = 440.dp)
                        .fillMaxWidth()
                        .padding(horizontal = if (wide) 0.dp else 22.dp)
                        .background(paper.raised)
                        .border(Bone.Hairline, paper.edgeStrong)
                        .padding(horizontal = 26.dp, vertical = 24.dp),
                ) {
                    Label(t.text(AppTextKey.VoiceOfflineVoice), paper, color = paper.inkSoft, size = 9.sp, tracking = 1.8.sp)
                    Spacer(Modifier.height(10.dp))
                    Title(unavailable, paper, size = 24.sp, italic = true)
                    Spacer(Modifier.height(12.dp))
                    Body(current.message, paper, color = paper.inkMid, size = 14.sp, lineHeight = 21.sp)
                    Spacer(Modifier.height(18.dp))
                    OutlineAction(t.text(AppTextKey.VoiceOk), paper, { voice.dismissNotice() })
                }
            }
        }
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
