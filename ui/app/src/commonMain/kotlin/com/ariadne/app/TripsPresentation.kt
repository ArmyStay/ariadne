package com.ariadne.app

import com.ariadne.model.LocalDay
import com.ariadne.model.Trip

/** A register tab. The label is a key, not a word: the page draws it in its own language. */
public enum class TripsFilter(public val key: AppTextKey) {
    ALL(AppTextKey.AllTrips), ONGOING(AppTextKey.TripsOngoing), PAST(AppTextKey.TripsPast)
}

/** The English a filter tab is named by, for the domain tests. */
public val TripsFilter.label: String get() = AppCopy.text("en", key)

public data class TripRegisterMetrics(public val days: Int, public val openDays: Int)

public fun Trip.isPast(today: LocalDay): Boolean = isClosed || endDate < today

/** The status a register card is badged with, as the key the page translates. */
public fun Trip.registerStatusKey(today: LocalDay): AppTextKey = when {
    isClosed -> AppTextKey.Closed
    phase == com.ariadne.model.TripPhase.CLOSING -> AppTextKey.TripsStatusClosing
    isPast(today) -> AppTextKey.TripsPast
    startDate > today -> AppTextKey.Upcoming
    else -> AppTextKey.TripsOngoing
}

/** The status in English, for the domain tests; the pages draw [registerStatusKey]. */
public fun Trip.registerStatus(today: LocalDay): String = AppCopy.text("en", registerStatusKey(today))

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
 * Display-only title case for trip headings when the stored value is all-lowercase.
 * Preserves deliberate mixed-case or acronym spellings untouched, and never alters stored data.
 */
public fun formatTripDisplayTitle(raw: String): String {
    val trimmed = normalisePlaceSpacing(raw)
    if (trimmed.isEmpty()) return raw
    val hasLetter = trimmed.any { it.isLetter() }
    val hasUpper = trimmed.any { it.isUpperCase() }
    if (!hasLetter || hasUpper) return trimmed
    val tokens = trimmed.split(Regex("\\s+"))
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

/** Normalize pasted destination spacing without changing its words or script. */
public fun normalisePlaceSpacing(raw: String): String =
    raw.trim().replace(Regex("\\s*,\\s*"), ", ").replace(Regex("\\s+"), " ")

/** A display-ready destination, or null when the trip has no destination. */
public fun Trip.displayPlace(): String? = place
    ?.let(::normalisePlaceSpacing)
    ?.takeIf(String::isNotBlank)
    ?.let(::formatPlaceName)

/** Capitalize the start of each word in a typed destination without changing its remaining letters. */
public fun formatPlaceName(raw: String): String {
    var capitalizeNext = true
    return buildString(raw.length) {
        raw.forEach { character ->
            if (character.isLetter()) {
                append(if (capitalizeNext) character.titlecase() else character.toString())
                capitalizeNext = false
            } else {
                append(character)
                capitalizeNext = character.isWhitespace() || character == ',' || character == '-' || character == '/' || character == '·'
            }
        }
    }
}

