package com.ariadne.app.ui.pages

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.OnboardingCopy
import com.ariadne.app.SetupText
import com.ariadne.design.*

/** An explicitly illustrative trip, drawn as Compose UI; never stored or treated as real totals. */
@Composable
internal fun ReferenceExpenseIllustration(language: String, paper: Paper) {
    val copy: (SetupText) -> String = { OnboardingCopy.text(language, it) }
    Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 13.dp)
        .clearAndSetSemantics { contentDescription = copy(SetupText.Sample) + ". " + copy(SetupText.TripExpenses) }) {
        Column(Modifier.fillMaxWidth()
            .background(paper.raised, RoundedCornerShape(23.dp)).padding(17.dp)) {
            Body(copy(SetupText.Sample), paper, size = 12.sp, color = paper.inkSoft)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Glyph.Trip, paper, size = 17.dp, color = paper.blue)
                Spacer(Modifier.width(8.dp))
                Body(copy(SetupText.TripExpenses), paper, size = 14.sp, color = paper.blue)
            }
            Spacer(Modifier.height(11.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("—", color = paper.blue, fontFamily = Bone.Sans, fontSize = 25.sp)
                    Body(copy(SetupText.TotalSpent), paper, size = 12.sp, color = paper.inkSoft)
                }
                Box(Modifier.background(paper.blue.copy(alpha = .055f), CircleShape).padding(horizontal = 10.dp, vertical = 7.dp)) {
                    Body(copy(SetupText.ThisTrip), paper, size = 11.sp, color = paper.blue)
                }
            }
            Spacer(Modifier.height(17.dp))
            listOf(Triple(SetupText.Coffee, "", "—"),
                Triple(SetupText.Train, "", "—"),
                Triple(SetupText.Dinner, "", "—")).forEachIndexed { i, (label, date, amount) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(38.dp).background(paper.blue.copy(alpha = .05f), CircleShape), contentAlignment = Alignment.Center) {
                        ExpenseDrawing(i, paper, Modifier.size(24.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Body(copy(label), paper, color = paper.ink, size = 13.sp)
                    }
                    Text(amount, color = paper.blue, fontFamily = Bone.Sans, fontSize = 15.sp)
                }
            }
        }

    }
}

@Composable
private fun ExpenseDrawing(kind: Int, paper: Paper, modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width; val h = size.height; val stroke = Stroke(1.2.dp.toPx()); val color = paper.blue
        fun line(x1: Float,y1: Float,x2: Float,y2: Float) = drawLine(color,Offset(w*x1,h*y1),Offset(w*x2,h*y2),stroke.width)
        when(kind) {
            0 -> {
                drawRoundRect(color, Offset(w*.16f,h*.38f), Size(w*.55f,h*.43f), CornerRadius(w*.08f), style=stroke)
                drawArc(color,-90f,180f,false,Offset(w*.65f,h*.4f),Size(w*.25f,h*.27f),style=stroke)
                line(.08f,.9f,.85f,.9f)
                for(x in listOf(.3f,.5f)) drawPath(Path().apply {
                    moveTo(w*x,h*.3f);cubicTo(w*(x-.13f),h*.18f,w*(x+.12f),h*.15f,w*x,h*.04f)
                },color,style=stroke)
            }
            1 -> {
                drawRoundRect(color,Offset(w*.19f,h*.06f),Size(w*.62f,h*.72f),CornerRadius(w*.12f),style=stroke)
                drawRoundRect(color,Offset(w*.26f,h*.25f),Size(w*.48f,h*.25f),CornerRadius(w*.03f),style=stroke)
                line(.36f,.16f,.64f,.16f)
                drawCircle(color,w*.045f,Offset(w*.33f,h*.64f),style=stroke)
                drawCircle(color,w*.045f,Offset(w*.67f,h*.64f),style=stroke)
                line(.32f,.79f,.19f,.96f);line(.68f,.79f,.81f,.96f);line(.27f,.87f,.73f,.87f)
            }
            else -> {
                for(x in listOf(.18f,.29f,.4f)) line(x,.05f,x,.37f)
                line(.18f,.37f,.4f,.37f);line(.29f,.37f,.29f,.94f)
                drawPath(Path().apply { moveTo(w*.76f,h*.06f);quadraticTo(w*.47f,h*.2f,w*.57f,h*.52f);lineTo(w*.76f,h*.52f);lineTo(w*.76f,h*.06f) },color,style=stroke)
                line(.76f,.5f,.76f,.94f)
            }
        }
    }
}
