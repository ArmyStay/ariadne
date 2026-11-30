package com.ariadne.desktop

import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopPhotoImageLoaderTest {
    @Test
    fun loads_and_downscales_private_photo_while_rejecting_path_traversal() {
        val root = Files.createTempDirectory("ariadne-desktop-photo-").toFile()
        val outside = Files.createTempDirectory("ariadne-desktop-outside-").toFile()
        try {
            val tripDir = File(root, "trip/2026-11-29").apply { mkdirs() }
            val insideFile = File(tripDir, "receipt.png")
            val large = BufferedImage(2400, 1200, BufferedImage.TYPE_INT_RGB).apply {
                val g = createGraphics()
                g.color = Color(0x1C, 0x31, 0x55)
                g.fillRect(0, 0, width, height)
                g.dispose()
            }
            ImageIO.write(large, "png", insideFile)

            val loaded = loadDesktopPhotoImage(root, insideFile.absolutePath, maxEdge = 800)
            assertNotNull(loaded)
            assertEquals(800, loaded.width)
            assertEquals(400, loaded.height)

            val outsideFile = File(outside, "escape.png")
            ImageIO.write(large, "png", outsideFile)
            assertNull(loadDesktopPhotoImage(root, outsideFile.absolutePath))
            assertNull(loadDesktopPhotoImage(root, File(tripDir, "../../../${outside.name}/escape.png").path))
            assertNull(loadDesktopPhotoImage(root, File(tripDir, "missing.png").path))
        } finally {
            root.deleteRecursively()
            outside.deleteRecursively()
        }
    }
}
