package com.ariadne.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.AppModel
import com.ariadne.app.AppUiState
import com.ariadne.design.Body
import com.ariadne.design.Bone
import com.ariadne.design.EmptyState
import com.ariadne.design.Glyph
import com.ariadne.design.Icon
import com.ariadne.design.Masthead
import com.ariadne.design.OutlineAction
import com.ariadne.design.Page
import com.ariadne.design.Paper
import com.ariadne.design.Rule
import com.ariadne.design.ScrollRail
import com.ariadne.design.Title
import com.ariadne.design.tap
import com.ariadne.model.Money
import com.ariadne.model.Trip

/** A readable register: the trip leads, its budget is a secondary fact, not a second headline. */
@Composable
public fun TripsPage(state: AppUiState, model: AppModel, paper: Paper, wide: Boolean) {
    Page(paper = paper, wide = wide) {
        val scroll = rememberScrollState()
        Row(Modifier.fillMaxSize()) {
            // One scroller for the whole page: a tall heading cannot trap the list
            // below the fold on a short window or at larger system text sizes.
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(scroll).padding(bottom = 44.dp)) {
                Masthead(
                    number = "",
                    eyebrow = "Your journeys",
                    title = "Trips",
                    paper = paper,
                    italic = true,
                    wide = wide,
                    compact = true,
                    titleSize = if (wide) 46.sp else 36.sp,
                    lede = "Every journey, kept on this device.",
                )
                if (state.trips.isEmpty()) {
                    Spacer(Modifier.height(24.dp))
                    EmptyState("Your first journey starts here.",
                        "Give it a name and dates. Its photographs and expenses will stay together.", paper)
                } else {
                    val closed = state.trips.count { it.isClosed }
                    Spacer(Modifier.height(16.dp))
                    Body("${state.trips.size} ${if (state.trips.size == 1) "journey" else "journeys"} · " +
                        "${state.trips.size - closed} open · $closed closed",
                        paper, color = paper.inkSoft, size = 12.sp, lineHeight = 18.sp)
                    Spacer(Modifier.height(8.dp))
                    state.trips.forEach { trip ->
                        TripEntry(trip, trip.id == state.activeTripId, paper) { model.switchTrip(trip.id) }
                        Rule(paper)
                    }
                }
                Spacer(Modifier.height(24.dp))
                OutlineAction("Begin a new trip", paper, { model.startNewTrip() })
                Spacer(Modifier.height(16.dp))
                Body("Open a journey to see its record. New photographs belong to the current trip.",
                    paper, color = paper.inkFaint, size = 12.sp, lineHeight = 18.sp)
            }
            // Desktop retains a draggable gutter. No heavy full-height rail on phones.
            if (wide) {
                Spacer(Modifier.width(16.dp))
                ScrollRail(scroll, paper, Modifier.fillMaxHeight(), showTrack = false)
            }
        }
    }
}

private val Months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

private fun Trip.dates(): String {
    val start = "${startDate.day} ${Months[startDate.month - 1]}" +
        if (startDate.year != endDate.year) " ${startDate.year}" else ""
    return "$start — ${endDate.day} ${Months[endDate.month - 1]} ${endDate.year}"
}

@Composable
private fun TripEntry(trip: Trip, active: Boolean, paper: Paper, onOpen: () -> Unit) {
    val status = when {
        trip.isClosed -> "Closed"
        active -> "Current trip"
        else -> "Open"
    }
    Column(Modifier.fillMaxWidth().tap("Open ${trip.name}", onClick = onOpen)
        .semantics(mergeDescendants = true) {
            contentDescription = "${trip.name}, ${trip.dates()}, $status"
        }.padding(vertical = 22.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Title(trip.name, paper, size = 26.sp, lineHeight = 30.sp, modifier = Modifier.weight(1f))
            Icon(Glyph.Chevron, paper, size = 16.dp, color = paper.inkSoft)
        }
        val place = trip.place?.trim()?.takeIf { it.isNotEmpty() && !it.equals(trip.name.trim(), ignoreCase = true) }
        if (place != null) {
            Spacer(Modifier.height(6.dp))
            Body(place, paper, color = paper.inkSoft, size = 13.sp, lineHeight = 19.sp)
        }
        Spacer(Modifier.height(6.dp))
        Body(trip.dates(), paper, color = paper.inkSoft, size = 12.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(12.dp))
        Box(Modifier.background(if (active && !trip.isClosed) paper.blueWash else paper.sunk)
            .border(Bone.Hairline, paper.edge).padding(horizontal = 10.dp, vertical = 5.dp)) {
            Body(status, paper, color = paper.inkMid, size = 11.sp, lineHeight = 16.sp)
        }
        trip.budgetMinor?.let { budget ->
            Spacer(Modifier.height(14.dp))
            // Stacked deliberately: even a long amount at 200% text cannot squeeze the trip name.
            Body("Budget · ${trip.baseCurrency.code}", paper, color = paper.inkFaint, size = 11.sp, lineHeight = 16.sp)
            Spacer(Modifier.height(3.dp))
            Body(Money.ofMinor(budget).formatWithSymbol(trip.baseCurrency), paper,
                color = paper.inkMid, size = 16.sp, lineHeight = 22.sp)
        }
    }
}
