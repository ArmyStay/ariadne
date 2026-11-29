package com.ariadne.app

import com.ariadne.model.LocalDay

/** Presentation only: advancing the calendar never confirms expenses or closes a day. */
public enum class TimelinePhase { PAST, TODAY, UPCOMING }

public fun timelinePhase(day: LocalDay, today: LocalDay): TimelinePhase = when {
    day < today -> TimelinePhase.PAST
    day == today -> TimelinePhase.TODAY
    else -> TimelinePhase.UPCOMING
}

public data class JourneyProgress(val reached: Int, val total: Int) {
    public val fraction: Float get() = if (total == 0) 0f else reached.toFloat() / total
}

public fun journeyProgress(start: LocalDay, end: LocalDay, today: LocalDay): JourneyProgress {
    val total = (start.daysUntil(end) + 1).coerceAtLeast(0)
    return JourneyProgress((start.daysUntil(today) + 1).coerceIn(0, total), total)
}

public enum class StatsWindow(public val optionLabel: String) {
    SEVEN_DAYS("7 days"), THIRTY_DAYS("30 days"), ALL("All time");
    public fun start(today: LocalDay, first: LocalDay?): LocalDay = when (this) {
        SEVEN_DAYS -> today.plusDays(-6)
        THIRTY_DAYS -> today.plusDays(-29)
        ALL -> first ?: today
    }
    public companion object { public val Default: StatsWindow = SEVEN_DAYS }
}
