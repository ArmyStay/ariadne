package com.ariadne.app

/** Window-space policy, not a device detector; explicit mobile overrides remain supported. */
public object ViewportPolicy {
    public fun useWide(widthDp: Float): Boolean = widthDp > 900f
}
