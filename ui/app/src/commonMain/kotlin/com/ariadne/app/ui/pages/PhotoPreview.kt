package com.ariadne.app.ui.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.design.Body
import com.ariadne.design.Glyph
import com.ariadne.design.Icon
import com.ariadne.design.OutlineAction
import com.ariadne.design.Paper
import com.ariadne.design.Plate
import com.ariadne.design.Subject

/**
 * The platform's way of turning a stored path into pixels.
 *
 * A renderer says nothing about whether the file is there: it draws when it can and
 * draws nothing when it cannot. That was fine while every photograph was a demo plate
 * and became a problem on a real device, where a restore from a backup or a cleaned
 * cache leaves a row pointing at a file that no longer exists — and the page showed a
 * ruled rectangle with no explanation. [onMissing] is how it says so once it knows.
 */
public interface PhotoImageRenderer {
    @Composable
    public fun Render(photoPath: String, modifier: Modifier, onMissing: () -> Unit = {})
}

public val LocalPhotoImageRenderer = staticCompositionLocalOf<PhotoImageRenderer?> { null }

/**
 * A photograph, or an honest statement that there is not one here.
 *
 * Three cases, and they used to be two:
 *
 *  - a demo plate, for the stills and the sample trip;
 *  - a real file, drawn by the platform renderer over the ruled plate, so the plate
 *    shows for the frame it takes to decode rather than a blank;
 *  - a path that resolves to nothing on this device — the restore-from-backup case.
 *    That is not an empty square: the paper stays, a small camera-off mark sits in
 *    it with the words *Photograph not on this device* underneath, and there is one
 *    quiet retry, because a file can arrive a moment later (a pending import, a slow
 *    cloud folder) and asking again is cheaper than leaving the page.
 *
 * A manual expense has no photograph at all, which is a different fact again: nothing
 * is missing, because nothing was ever taken.
 */
@Composable
public fun PhotoPreview(
    photoPath: String,
    caption: String,
    paper: Paper,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    val renderer = LocalPhotoImageRenderer.current
    // Keyed on the path so a retry, or a different photograph in the same slot, starts
    // from "we do not know yet" rather than inheriting the last answer.
    var missing by remember(photoPath) { mutableStateOf(false) }
    when {
        photoPath.isEmpty() -> PhotographPlaceholder(paper, "Manual expense · no photograph", modifier)
        photoPath.startsWith("demo:") -> Plate(
            subject = Subject.forMerchant(caption),
            paper = paper,
            modifier = modifier,
            caption = photoPath.removePrefix("demo:"),
        )
        renderer == null -> PhotographPlaceholder(paper, caption, modifier)
        missing -> MissingPhotograph(paper, modifier, onRetry)
        else -> {
            PhotographPlaceholder(paper, caption, modifier)
            renderer.Render(photoPath, modifier) { missing = true }
        }
    }
}

/**
 * The tile a photograph leaves behind when the file is not on this device.
 *
 * Paper ground, a camera with its lens struck through, one sentence, one quiet retry.
 * It is drawn inside whatever frame the caller gave the picture — the same size, the
 * same corner radius — so the page does not reflow around a missing file, and so the
 * person can see at a glance that a picture belongs here.
 */
@Composable
private fun MissingPhotograph(paper: Paper, modifier: Modifier, onRetry: (() -> Unit)?) {
    Box(
        modifier
            .padding(2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(max = 260.dp).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(Glyph.Camera, paper, size = 30.dp, color = paper.inkGhost)
            Spacer(Modifier.height(12.dp))
            Body(
                "Photograph not on this device",
                paper,
                color = paper.inkMid,
                size = 14.sp,
                lineHeight = 20.sp,
                align = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Body(
                "The figures on this page are still in the record.",
                paper,
                color = paper.inkFaint,
                size = 12.sp,
                lineHeight = 17.sp,
                align = TextAlign.Center,
            )
            if (onRetry != null) {
                Spacer(Modifier.height(14.dp))
                OutlineAction("Look again", paper, onRetry)
            }
        }
    }
}
