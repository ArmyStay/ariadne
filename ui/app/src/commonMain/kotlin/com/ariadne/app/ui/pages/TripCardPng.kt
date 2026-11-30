package com.ariadne.app.ui.pages

import androidx.compose.ui.graphics.ImageBitmap

/** A small, dependency-free PNG writer for the pixels rendered by Compose. */
internal fun ImageBitmap.toPngBytes(matteRgb: Int = 0xFFFFFF): ByteArray {
    require(width > 0 && height > 0) { "A Trip Card image must have non-zero dimensions." }

    val pixels = IntArray(width * height)
    readPixels(pixels)
    return encodeRgbaPng(width, height, pixels, matteRgb = matteRgb)
}

/**
 * Encodes an ARGB pixel buffer into a standard 8-bit RGBA PNG, including a 144 DPI
 * `pHYs` print-density chunk and optional solid matte compositing so exported cards
 * never suffer dark alpha fringes in share sheets or photo viewers.
 */
internal fun encodeRgbaPng(
    width: Int,
    height: Int,
    pixels: IntArray,
    matteRgb: Int? = null,
): ByteArray = com.ariadne.app.encodeRgbaPngBytes(width, height, pixels, matteRgb)
