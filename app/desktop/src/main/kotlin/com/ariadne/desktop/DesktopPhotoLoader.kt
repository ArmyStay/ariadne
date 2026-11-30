package com.ariadne.desktop

import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.max
import kotlin.math.roundToInt

internal fun safeDesktopPhotoFile(photosRoot: File, path: String): File? = runCatching {
    if (path.isBlank()) return@runCatching null
    val root = photosRoot.canonicalFile
    val rootPrefix = root.path + File.separator
    File(path).canonicalFile.takeIf { it.path.startsWith(rootPrefix) }
}.getOrNull()

internal fun loadDesktopPhotoImage(
    photosRoot: File,
    path: String,
    maxEdge: Int = 1600,
): BufferedImage? = runCatching {
    val file = safeDesktopPhotoFile(photosRoot, path) ?: return@runCatching null
    if (!file.isFile || file.length() <= 0L || file.length() > MAX_COMPRESSED_IMAGE_BYTES || !file.hasSafeImageBounds()) {
        return@runCatching null
    }
    ImageIO.createImageInputStream(file)?.use { input ->
        val readers = ImageIO.getImageReaders(input)
        if (!readers.hasNext()) return@use null
        val reader = readers.next()
        try {
            reader.input = input
            val width = reader.getWidth(0)
            val height = reader.getHeight(0)
            if (!safeImageBounds(width, height)) return@use null
            val step = (max(width, height) / maxEdge.coerceAtLeast(1)).coerceAtLeast(1)
            val params = reader.defaultReadParam.apply {
                if (step > 1) setSourceSubsampling(step, step, 0, 0)
            }
            val decoded = reader.read(0, params) ?: return@use null
            val longest = max(decoded.width, decoded.height)
            if (longest <= maxEdge) return@use decoded
            val scale = maxEdge.toDouble() / longest.toDouble()
            val targetWidth = (decoded.width * scale).roundToInt().coerceAtLeast(1)
            val targetHeight = (decoded.height * scale).roundToInt().coerceAtLeast(1)
            val scaled = BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_ARGB)
            val graphics = scaled.createGraphics()
            try {
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
                graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
                graphics.drawImage(decoded, 0, 0, targetWidth, targetHeight, null)
            } finally {
                graphics.dispose()
            }
            scaled
        } finally {
            reader.dispose()
        }
    }
}.getOrNull()
