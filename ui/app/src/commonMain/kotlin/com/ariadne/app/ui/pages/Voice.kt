package com.ariadne.app.ui.pages

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

/** Platform dictation boundary. A null result is cancellation, permission denial, or no speech.
 * Implementations must not silently fall back to a network recognizer.
 */
public enum class VoiceEntryPhase { PREPARING, LISTENING }

/**
 * Observable dictation overlay state so platforms with bundled offline speech
 * (Android Vosk) render in Ariadne's own Ink typography and palette rather than
 * falling back to stock system alert dialogs.
 */
public sealed interface VoiceOverlayState {
    public data object Idle : VoiceOverlayState
    public data class Active(
        public val phase: VoiceEntryPhase,
        public val transcript: String = "",
        public val partialText: String = "",
        public val finishing: Boolean = false,
        public val startedAtMillis: Long = 0L,
        public val maxDurationSeconds: Int = 60,
    ) : VoiceOverlayState
    public data class Unavailable(
        public val message: String,
    ) : VoiceOverlayState
}

public interface VoiceEntry {
    public val available: Boolean
    /** Current overlay state for [VoiceOverlay] in the app shell. */
    public val overlayState: VoiceOverlayState get() = VoiceOverlayState.Idle
    public fun listen(onHeard: (String?) -> Unit)

    /** Platforms may expose model warm-up and live listening separately for UI feedback. */
    public fun listen(onPhaseChanged: (VoiceEntryPhase) -> Unit, onHeard: (String?) -> Unit) {
        onPhaseChanged(VoiceEntryPhase.PREPARING)
        listen(onHeard)
    }

    /** Stops live dictation and delivers the words heard so far. */
    public fun finishListening() {}

    /** Clears words heard so far while keeping the microphone open. */
    public fun clearTranscript() {}

    /** Dismisses an [VoiceOverlayState.Unavailable] notice. */
    public fun dismissNotice() {}

    public fun cancel() {}
}

/** Supplied at the root. Empty by default, which is the honest state on most targets. */
public val LocalVoiceEntry: ProvidableCompositionLocal<VoiceEntry?> =
    staticCompositionLocalOf { null }
