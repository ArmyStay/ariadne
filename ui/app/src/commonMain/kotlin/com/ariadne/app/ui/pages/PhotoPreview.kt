package com.ariadne.app.ui.pages

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.ariadne.app.AppTextKey
import com.ariadne.app.language
import com.ariadne.design.DemoReceipt
import com.ariadne.design.DemoReceiptPhoto
import com.ariadne.design.Paper
import com.ariadne.design.Plate
import com.ariadne.design.Subject

public interface PhotoImageRenderer {
    @Composable
    public fun Render(photoPath: String, modifier: Modifier)
}

public val LocalPhotoImageRenderer = staticCompositionLocalOf<PhotoImageRenderer?> { null }

@Composable
public fun PhotoPreview(
    photoPath: String,
    caption: String,
    paper: Paper,
    modifier: Modifier = Modifier,
) {
    val renderer = LocalPhotoImageRenderer.current
    val t = language()
    when {
        photoPath.isEmpty() -> PhotographPlaceholder(paper, t.text(AppTextKey.PhotoManualNoPhotograph), modifier)
        photoPath.startsWith("demo:photo:") -> {
            val receipt = checkNotNull(DemoReceipt.fromPhotoPath(photoPath)) { "Unknown demo photo: $photoPath" }
            DemoReceiptPhoto(receipt, caption, modifier)
        }
        photoPath.startsWith("demo:") -> Plate(
            subject = Subject.forMerchant(caption),
            paper = paper,
            modifier = modifier,
            caption = photoPath.removePrefix("demo:"),
        )
        renderer == null -> PhotographPlaceholder(paper, caption, modifier)
        else -> {
            PhotographPlaceholder(paper, caption, modifier)
            renderer.Render(photoPath, modifier)
        }
    }
}
