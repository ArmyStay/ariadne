package com.ariadne.android

import android.content.Context
import androidx.glance.GlanceId
import androidx.compose.ui.graphics.Color
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.action.clickable

/** A small, one-tap doorway from the homescreen to the camera. */
class AriadneWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ColorProvider(Color(0xFFF6F2E8)))
                    .clickable(actionStartActivity<WidgetCameraActivity>())
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.Start,
            ) {
                Text("ARIADNE", style = TextStyle(fontSize = 10.sp, color = ColorProvider(Color(0xFF71654E))))
                Text("Keep a receipt", style = TextStyle(fontSize = 18.sp, color = ColorProvider(Color(0xFF28251F))))
                Text("Tap to photograph →", style = TextStyle(fontSize = 12.sp, color = ColorProvider(Color(0xFF71654E))))
            }
        }
    }
}

class AriadneWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AriadneWidget()
}
