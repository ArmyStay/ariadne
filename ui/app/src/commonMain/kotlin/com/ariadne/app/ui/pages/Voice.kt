package com.ariadne.app.ui.pages

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

/** Platform dictation boundary. A null result is cancellation, permission denial, or no speech.
 * Implementations must not silently fall back to a network recognizer.
 */
public interface VoiceEntry {
    public val available: Boolean
    public fun listen(onHeard: (String?) -> Unit)
    public fun cancel() {}
}

/** Supplied at the root. Empty by default, which is the honest state on most targets. */
public val LocalVoiceEntry: ProvidableCompositionLocal<VoiceEntry?> =
    staticCompositionLocalOf { null }
