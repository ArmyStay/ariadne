package com.ariadne.android

import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.ariadne.design.Bone

/**
 * A small, one-tap doorway from the homescreen to the camera, printed in the shared
 * [Bone] Ink palette: cool off-white paper, deep ink headline, and a single navy accent.
 */
class AriadneWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ColorProvider(Bone.Paper))
                    .clickable(actionStartActivity<WidgetCameraActivity>())
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.Start,
            ) {
                Text(
                    "ARIADNE",
                    style = TextStyle(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = ColorProvider(Bone.Blue),
                    ),
                )
                Spacer(GlanceModifier.height(4.dp))
                Box(
                    modifier = GlanceModifier
                        .width(24.dp)
                        .height(1.dp)
                        .background(ColorProvider(Bone.EdgeStrong)),
                ) {}
                Spacer(GlanceModifier.height(6.dp))
                Text(
                    "Keep a receipt",
                    style = TextStyle(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = ColorProvider(Bone.Ink),
                    ),
                )
                Spacer(GlanceModifier.height(4.dp))
                Text(
                    "Tap to photograph →",
                    style = TextStyle(
                        fontSize = 12.sp,
                        color = ColorProvider(Bone.InkSoft),
                    ),
                )
            }
        }
    }
}

class AriadneWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AriadneWidget()
}
