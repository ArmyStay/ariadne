package com.ariadne.desktop

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.ariadne.app.ui.pages.PhotoImageRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Renders captured or imported receipt photographs stored in Ariadne's private desktop folder.
 *
 * Decoding and downscaling run off the UI thread with the same path-canonicalization and
 * dimension bounds as [DesktopFiles] and [ImageSecurity]. Any missing, untrusted, or
 * unreadable file yields null so the shared [com.ariadne.app.ui.pages.PhotoPreview]
 * keeps its ruled plate underneath.
 */
internal class DesktopPhotoImageRenderer(
    private val photosRoot: File = File(System.getProperty("user.home"), ".ariadne/photographs"),
) : PhotoImageRenderer {

    @Composable
    override fun Render(photoPath: String, modifier: Modifier, onMissing: () -> Unit) {
        var bitmap by remember(photoPath) { mutableStateOf<ImageBitmap?>(null) }

        LaunchedEffect(photoPath) {
            bitmap = withContext(Dispatchers.IO) {
                loadDesktopPhotoImage(photosRoot, photoPath)?.toComposeImageBitmap()
            }
            // A missing or unreadable file is reported once, after the read, so the
            // page can say the photograph is not on this device rather than show an
            // empty plate.
            if (bitmap == null) onMissing()
        }

        bitmap?.let {
            Image(
                bitmap = it,
                contentDescription = "Captured receipt",
                contentScale = ContentScale.Crop,
                modifier = modifier,
            )
        }
    }
}
