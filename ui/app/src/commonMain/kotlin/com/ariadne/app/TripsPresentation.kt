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
private val RegisterWeekdays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

public fun LocalDay.humanShort(): String = "${day} ${RegisterMonths[(month - 1).coerceIn(0, 11)]}"

public fun LocalDay.humanDate(): String = "${day} ${RegisterMonths[(month - 1).coerceIn(0, 11)]} $year"

public fun LocalDay.humanWeekdayShort(isoWeekdayValue: Int): String =
    "${RegisterWeekdays[(isoWeekdayValue - 1).coerceIn(0, 6)]}, ${humanShort()}"

public fun formatHumanRange(start: LocalDay, end: LocalDay): String = when {
    start == end -> start.humanDate()
    start.year == end.year -> "${start.humanShort()} – ${end.humanDate()}"
    else -> "${start.humanDate()} – ${end.humanDate()}"
}

public fun Trip.registerDates(today: LocalDay): String {
    val includeYear = startDate.year != endDate.year || startDate.year != today.year
    val start = "${startDate.day} ${RegisterMonths[startDate.month - 1]}" + if (includeYear) " ${startDate.year}" else ""
    val end = "${endDate.day} ${RegisterMonths[endDate.month - 1]}" + if (includeYear) " ${endDate.year}" else ""
    return "$start – $end"
}

private val MinorTitleWords = setOf("a", "an", "and", "at", "by", "for", "from", "in", "into", "of", "on", "or", "the", "to", "with")

/**
 * The spacing a place name should have had.
 *
 * A destination is typed, pasted and dictated: "Tokyo,Japan" arrives from a receipt,
 * "Kyoto  Japan" from a keyboard with a sticky space, " Kyoto , Japan " copied out of a
 * booking confirmation. Rendered in a heading — where the name is 40sp and set in the
 * display serif — every one of those flaws is the first thing a person sees, and it is
 * not a problem with their trip but with our typesetting.
 *
 * So: runs of whitespace collapse to one, there is never a space before a comma and
 * always one after it, and leading and trailing space goes. Nothing else is touched —
 * hyphens, apostrophes, accents, non-Latin scripts and deliberate capitals all stay
 * exactly as they were typed, because those are the name and this function is only
 * allowed to fix the gaps between its words.
 */
public fun normalisePlaceSpacing(raw: String): String {
    val out = StringBuilder(raw.length)
    var pendingSpace = false
    for (ch in raw.trim()) {
        if (ch.isWhitespace()) {
            pendingSpace = true
            continue
        }
        if (pendingSpace) {
            // A comma takes no space in front of it; everything else gets one.
            if (ch != ',' && out.isNotEmpty()) out.append(' ')
            pendingSpace = false
        }
        if (ch == ',') {
            if (out.endsWith(" ")) out.deleteAt(out.length - 1)
            out.append(',')
            pendingSpace = true
        } else {
            out.append(ch)
        }
    }
    return out.toString()
}

/**
 * Display-only title case for trip headings when the stored value is all-lowercase.
 * Preserves deliberate mixed-case or acronym spellings untouched, and never alters stored data.
 *
 * The spacing pass runs first and runs in both branches: a name the person typed in
 * their own capitalisation used to be returned verbatim, so a pasted "Tokyo,  Japan"
 * kept its double space in every heading in the app while "tokyo,  japan" did not.
 * Capitalisation is a preference; spacing is not.
 */
public fun formatTripDisplayTitle(raw: String): String {
    val spaced = normalisePlaceSpacing(raw)
    if (spaced.isEmpty()) return spaced
    val hasLetter = spaced.any { it.isLetter() }
    val hasUpper = spaced.any { it.isUpperCase() }
    if (!hasLetter || hasUpper) return spaced
    val tokens = spaced.split(Regex("\\s+"))
    return tokens.mapIndexed { index, word ->
        val lower = word.lowercase()
        if (index > 0 && index < tokens.lastIndex && lower in MinorTitleWords) {
            lower
        } else {
            word.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase() else ch.toString() }
        }
    }.joinToString(" ")
}

public fun Trip.displayTitle(): String = formatTripDisplayTitle(name)

/** The destination as it should be printed, or null when the trip has none. */
public fun Trip.displayPlace(): String? =
    place?.let(::normalisePlaceSpacing)?.takeIf { it.isNotBlank() }

