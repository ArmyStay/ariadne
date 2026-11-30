package com.ariadne.app.ui.pages

import com.ariadne.app.encodeRgbaPngBytes
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class TripCardPngTest {
    @Test
    fun encodesValidPngWithExpectedColorAndDimensions() {
        val decoded = ImageIO.read(
            ByteArrayInputStream(encodeRgbaPngBytes(1, 1, intArrayOf(0xFFFF0000.toInt()))),
        )

        assertNotNull(decoded)
        assertEquals(1, decoded.width)
        assertEquals(1, decoded.height)
        assertEquals(0xFFFF0000.toInt(), decoded.getRGB(0, 0))
    }

    @Test
    fun compositesTranslucentPixelsAgainstPaperMatte() {
        val decoded = ImageIO.read(
            ByteArrayInputStream(
                encodeRgbaPngBytes(1, 1, intArrayOf(0x00000000), matteRgb = 0xF8FAFC),
            ),
        )
        assertNotNull(decoded)
        assertEquals(0xFFF8FAFC.toInt(), decoded.getRGB(0, 0))
    }
}
