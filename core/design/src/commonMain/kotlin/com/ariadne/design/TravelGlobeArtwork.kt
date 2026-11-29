package com.ariadne.design

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp

/** Flat cartographic linework: no baked-in sparkles, cloud blur or halo. */
@Composable
public fun TravelGlobeArtwork(
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center,
    opacity: Float = 1f,
) {
    Canvas(modifier.alpha(opacity)) {
        val radius = size.minDimension * 0.46f
        if (radius <= 0f) return@Canvas
        val center = Offset(size.width * 0.74f, size.height * 0.52f)
        val ink = Bone.BlueEdge
        val stroke = Stroke(1.dp.toPx())
        drawCircle(ink, radius, center, style = stroke)
        for (fraction in listOf(0.35f, 0.7f)) {
            drawOval(ink, Offset(center.x - radius * fraction, center.y - radius),
                Size(radius * fraction * 2f, radius * 2f), style = stroke)
            drawOval(ink, Offset(center.x - radius, center.y - radius * fraction),
                Size(radius * 2f, radius * fraction * 2f), style = stroke)
        }
        drawLine(ink, Offset(center.x - radius, center.y), Offset(center.x + radius, center.y), 1.dp.toPx())
    }
}
