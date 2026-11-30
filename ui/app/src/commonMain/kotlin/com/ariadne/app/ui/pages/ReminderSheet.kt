package com.ariadne.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.AppModel
import com.ariadne.app.AppUiState
import com.ariadne.design.Action
import com.ariadne.design.Body
import com.ariadne.design.Bone
import com.ariadne.design.Eyebrow
import com.ariadne.design.Label
import com.ariadne.design.OutlineAction
import com.ariadne.design.Paper
import com.ariadne.design.QuietAction
import com.ariadne.design.SelectableChip
import com.ariadne.design.Title
import com.ariadne.design.tap

/**
 * The evening reminder bottom sheet, asked for once and adjustable anytime.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
public fun ReminderOverlay(
    state: AppUiState,
    model: AppModel,
    paper: Paper,
    wide: Boolean,
) {
    if (!state.reminderSheetOpen) return
    val sheetShape = if (wide) {
        RoundedCornerShape(Bone.RadiusMedium)
    } else {
        RoundedCornerShape(topStart = Bone.RadiusMedium, topEnd = Bone.RadiusMedium)
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(paper.ink.copy(alpha = 0.42f))
            .pointerInput(Unit) { detectTapGestures { model.closeReminderSheet() } }
            .semantics { contentDescription = "Evening reminder" },
        contentAlignment = if (wide) Alignment.Center else Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .padding(horizontal = if (wide) 24.dp else 0.dp)
                .shadow(Bone.ElevationOverlay, sheetShape)
                .clip(sheetShape)
                .background(paper.raised, sheetShape)
                .border(Bone.Hairline, paper.edge, sheetShape)
                .pointerInput(Unit) { detectTapGestures { } }
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(paper.edgeStrong, CircleShape),
                )
            }

            Spacer(Modifier.height(16.dp))
            Eyebrow("Evening Reminder", paper)
            Spacer(Modifier.height(8.dp))
            Title(
                if (state.reminderIsOffer) "Settle today's receipts tonight?" else "Evening reminder",
                paper,
                size = if (wide) 32.sp else 28.sp,
                lineHeight = if (wide) 36.sp else 32.sp,
                italic = true,
            )
            Spacer(Modifier.height(10.dp))
            Body(
                "One quiet local nudge a day if you have receipts waiting to review — never sent to a server.",
                paper,
                color = paper.inkSoft,
                size = 14.sp,
                lineHeight = 20.sp,
            )

            Spacer(Modifier.height(18.dp))
            val timeCardShape = RoundedCornerShape(Bone.RadiusSmall)
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(timeCardShape)
                    .background(paper.sunk, timeCardShape)
                    .border(Bone.Hairline, paper.edge, timeCardShape)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(paper.raised, CircleShape)
                            .border(Bone.Hairline, paper.edge, CircleShape)
                            .tap("One hour earlier") { model.setReminderHour(state.reminder.hour - 1) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Title("−", paper, size = 22.sp)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Title(
                            state.reminder.clock,
                            paper,
                            size = if (wide) 40.sp else 36.sp,
                            tnum = true,
                        )
                        Label(
                            "Every day ${state.reminder.spoken}",
                            paper,
                            color = paper.inkSoft,
                        )
                    }
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(paper.raised, CircleShape)
                            .border(Bone.Hairline, paper.edge, CircleShape)
                            .tap("One hour later") { model.setReminderHour(state.reminder.hour + 1) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Title("+", paper, size = 22.sp)
                    }
                }

                Spacer(Modifier.height(14.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(19 to "19:00", 20 to "20:00", 21 to "21:00").forEach { (hour, label) ->
                        SelectableChip(
                            label = label,
                            selected = state.reminder.hour == hour && state.reminder.minute == 0,
                            paper = paper,
                        ) { model.setReminderHour(hour) }
                    }
                }
            }

            val note = state.reminderNote
            if (note != null) {
                Spacer(Modifier.height(12.dp))
                Body(note, paper, color = paper.inkFaint, size = 12.sp, lineHeight = 17.sp)
            }

            Spacer(Modifier.height(20.dp))
            Action(
                text = "Remind me at ${state.reminder.clock}",
                paper = paper,
                onClick = { model.enableReminder() },
                accent = true,
                corner = Bone.RadiusFull,
            )
            Spacer(Modifier.height(10.dp))
            if (state.reminder.enabled) {
                OutlineAction(
                    text = "Turn reminder off",
                    paper = paper,
                    onClick = { model.disableReminder() },
                    corner = Bone.RadiusFull,
                )
            } else {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    QuietAction(
                        text = "Not now",
                        paper = paper,
                        onClick = { model.closeReminderSheet() },
                        color = paper.inkSoft,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
