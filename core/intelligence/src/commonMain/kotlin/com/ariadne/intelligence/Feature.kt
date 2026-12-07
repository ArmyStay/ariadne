package com.ariadne.intelligence

/**
 * Feature flag controlling the Ariadne Sense intelligence layer.
 *
 * When [Sense] is true, Ariadne Sense runs on-device inference, local personalization,
 * deterministic query parsing, and spending insights.
 * When false, Ariadne runs in pure traditional mode with zero intelligence overhead.
 */
public object Feature {
    public var Sense: Boolean = true
}
