package com.ariadne.design

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import ariadne.core.design.generated.resources.Res
import ariadne.core.design.generated.resources.demo_receipt_cafe
import ariadne.core.design.generated.resources.demo_receipt_kiosk
import ariadne.core.design.generated.resources.demo_receipt_museum
import ariadne.core.design.generated.resources.demo_receipt_pierogi
import ariadne.core.design.generated.resources.demo_receipt_shoe
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

public enum class DemoReceipt {
    CAFE,
    SHOE,
    KIOSK,
    PIEROGI,
    MUSEUM,
    ;

    public val photoPath: String get() = "demo:photo:$name"

    public companion object {
        public fun fromPhotoPath(path: String): DemoReceipt? =
            entries.firstOrNull { it.photoPath == path }
    }
}

@Composable
public fun DemoReceiptPhoto(receipt: DemoReceipt, caption: String, modifier: Modifier = Modifier) {
    val resource: DrawableResource = when (receipt) {
        DemoReceipt.CAFE -> Res.drawable.demo_receipt_cafe
        DemoReceipt.SHOE -> Res.drawable.demo_receipt_shoe
        DemoReceipt.KIOSK -> Res.drawable.demo_receipt_kiosk
        DemoReceipt.PIEROGI -> Res.drawable.demo_receipt_pierogi
        DemoReceipt.MUSEUM -> Res.drawable.demo_receipt_museum
    }
    Image(
        painter = painterResource(resource),
        contentDescription = "$caption, synthetic demo receipt",
        modifier = modifier,
        contentScale = ContentScale.Crop,
    )
}
