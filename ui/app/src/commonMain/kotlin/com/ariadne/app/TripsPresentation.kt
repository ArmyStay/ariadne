package com.ariadne.app

import com.ariadne.model.LocalDay
import com.ariadne.model.Trip

public enum class TripsFilter(public val label: String) {
    ALL("All Trips"), ONGOING("Ongoing"), PAST("Past")
}

public data class TripRegisterMetrics(public val days: Int, public val openDays: Int)

public fun Trip.isPast(today: LocalDay): Boolean = isClosed || endDate < today

public fun Trip.registerStatus(today: LocalDay): String = when {
    isClosed -> "Closed"
    phase == com.ariadne.model.TripPhase.CLOSING -> "Closing"
    isPast(today) -> "Past"
    startDate > today -> "Upcoming"
    else -> "Ongoing"
}

/** Assign before filtering/highlighting, so choosing a tab or another active trip cannot change covers. */
public fun tripCoverSlots(trips: List<Trip>): Map<String, Int> = trips
    .sortedWith(compareBy<Trip> { it.startDate.iso }.thenBy { it.id })
    .mapIndexed { index, trip -> trip.id to index % 10 }.toMap()

public fun tripsForRegister(trips: List<Trip>, filter: TripsFilter, today: LocalDay, activeId: String?): List<Trip> =
    trips.filter {
        when (filter) {
            TripsFilter.ALL -> true
            TripsFilter.ONGOING -> !it.isPast(today)
            TripsFilter.PAST -> it.isPast(today)
        }
    }.sortedWith(compareByDescending<Trip> { it.id == activeId && !it.isPast(today) }
        .thenByDescending { it.startDate.iso }.thenBy { it.id })

private val RegisterMonths = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
public fun Trip.registerDates(today: LocalDay): String {
    val includeYear = startDate.year != endDate.year || startDate.year != today.year
    val start = "${startDate.day} ${RegisterMonths[startDate.month - 1]}" + if (includeYear) " ${startDate.year}" else ""
    val end = "${endDate.day} ${RegisterMonths[endDate.month - 1]}" + if (includeYear) " ${endDate.year}" else ""
    return "$start – $end"
}
