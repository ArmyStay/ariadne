package com.ariadne.app.ui.pages

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.AppTextKey
import com.ariadne.app.language
import com.ariadne.design.Bone
import com.ariadne.design.Glyph
import com.ariadne.design.Icon
import com.ariadne.design.LocalContainerInnerRadius
import com.ariadne.design.LocalReadingTypeface
import com.ariadne.design.OnboardingFormIcon
import com.ariadne.design.Paper
import com.ariadne.design.nestedCornerRadius
import com.ariadne.design.tap

/** Read-only geometry for browser interaction tests. No test-only navigation or state mutation. */
public val LocalOnboardingBoundsObserver = compositionLocalOf<((Rect) -> Unit)?> { null }

@Composable
internal fun TravelHeading(text: String, paper: Paper, modifier: Modifier = Modifier, size: TextUnit = 39.sp) {
    Text(text, modifier, color = paper.blue, fontFamily = LocalReadingTypeface.current ?: Bone.Serif,
        fontStyle = FontStyle.Italic, fontSize = size, lineHeight = size * 1.08f)
}

@Composable
internal fun TravelBrand(paper: Paper, page: Int? = null, onBack: (() -> Unit)? = null) {
    val t = language()
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) Box(Modifier.size(44.dp).tap(t.text(AppTextKey.Back), onClick = onBack), contentAlignment = Alignment.Center) {
            Icon(Glyph.Back, paper, size = 23.dp, color = paper.blue)
        } else {
            Icon(Glyph.Shutter, paper, size = 18.dp, color = paper.blue)
            Spacer(Modifier.width(9.dp))
            Text("ARIADNE", color = paper.blue, fontFamily = Bone.Serif, fontSize = 13.sp, letterSpacing = 2.4.sp)
        }
        Spacer(Modifier.weight(1f))
        if (page != null) Text("$page / 3", color = paper.blue, fontFamily = Bone.Sans, fontSize = 13.sp)
    }
}

@Composable
internal fun TravelButton(text: String, paper: Paper, enabled: Boolean = true, observe: Boolean = false, onClick: () -> Unit) {
    val observer = LocalOnboardingBoundsObserver.current
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .then(if (observe && observer != null) Modifier.onGloballyPositioned { observer(it.boundsInWindow()) } else Modifier)
        .shadow(8.dp, RoundedCornerShape(40.dp), ambientColor = paper.blue.copy(alpha = .12f), spotColor = paper.blue.copy(alpha = .1f))
        .background(if (enabled) paper.blue else paper.sunk, RoundedCornerShape(40.dp))
        .tap(text, enabled = enabled, onClick = onClick).padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Text(text, color = if (enabled) paper.onBlue else paper.inkFaint,
            fontFamily = LocalReadingTypeface.current ?: Bone.Serif, fontSize = 21.sp,
            textAlign = TextAlign.Center, modifier = Modifier.weight(1f, fill = false))
        Spacer(Modifier.width(14.dp))
        Text("→", color = if (enabled) paper.onBlue else paper.inkFaint, fontSize = 24.sp)
    }
}

@Composable
internal fun TravelPanel(paper: Paper, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val outer = 24.dp
    val inset = 18.dp
    androidx.compose.runtime.CompositionLocalProvider(LocalContainerInnerRadius provides nestedCornerRadius(outer, inset)) {
        Column(modifier.fillMaxWidth().shadow(8.dp, RoundedCornerShape(outer),
            ambientColor = paper.ink.copy(alpha = .035f), spotColor = paper.ink.copy(alpha = .06f))
            .background(paper.raised, RoundedCornerShape(outer))
            .padding(horizontal = inset, vertical = 6.dp), content = content)
    }
}

@Composable
internal fun TravelIcon(glyph: Glyph, paper: Paper, coins: Boolean = false) {
    OnboardingFormIcon(glyph, coins, Modifier.size(40.dp))
}

@Composable
internal fun TravelWaves(paper: Paper, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val sweep = Path().apply {
            moveTo(w, h * .18f); cubicTo(w*.85f,h*.48f,-w*.25f,h*.36f,w*.12f,h*.8f)
            cubicTo(w*.25f,h,w,h*.93f,w,h);close()
        }
        drawPath(sweep, paper.blue.copy(alpha = if (paper.isNight) .12f else .055f))
    }
}

@Composable
internal fun TravelFlight(paper: Paper, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val trail = Path().apply { moveTo(0f,h*.85f);cubicTo(w*.35f,-h*.4f,w*.55f,h*1.2f,w*.9f,h*.12f) }
        drawPath(trail, paper.blue.copy(alpha = .35f), style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(),3.dp.toPx()))))
        // Airline silhouette rather than the app's paper-plane ornament.
        val x=w*.9f; val y=h*.13f; val r=11.dp.toPx()
        val plane=Path().apply {
            moveTo(x+r,y-r);lineTo(x+r*.65f,y+r*.1f);lineTo(x+r*.9f,y+r*.8f)
            lineTo(x+r*.6f,y+r);lineTo(x+r*.1f,y+r*.45f);lineTo(x-r*.35f,y+r*.75f)
            lineTo(x-r*.35f,y+r*1.1f);lineTo(x-r*.55f,y+r*1.15f);lineTo(x-r*.65f,y+r*.65f)
            lineTo(x-r*1.1f,y+r*.45f);lineTo(x-r,y+r*.25f);lineTo(x-r*.55f,y+r*.3f)
            lineTo(x-r*.05f,y-r*.05f);lineTo(x-r*.8f,y-r*.5f);lineTo(x-r*.65f,y-r*.8f)
            lineTo(x+r*.2f,y-r*.45f);close()
        }
        drawPath(plane,paper.blue.copy(alpha=.65f))
    }
}

@Composable
internal fun TravelLink(text: String, paper: Paper, enabled: Boolean = true, underline: Boolean = false, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = 44.dp).tap(text, enabled = enabled, onClick = onClick).padding(vertical = 10.dp, horizontal = 8.dp), contentAlignment = Alignment.Center) {
        Text(text, color = paper.inkSoft, fontFamily = LocalReadingTypeface.current ?: if (underline) Bone.Sans else Bone.Serif,
            fontSize = if (underline) 14.sp else 17.sp,
            textDecoration = if (underline) androidx.compose.ui.text.style.TextDecoration.Underline else null)
    }
}
