package com.ariadne.app.ui.pages

import androidx.compose.runtime.Composable
import com.ariadne.design.LocalTextTranslation
import com.ariadne.model.LocalDay
import com.ariadne.model.Trip
import com.ariadne.model.isoWeekday

private val monthKeys = listOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
)
private val weekdayKeys = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

@Composable
internal fun LocalDay.localizedDate(includeYear: Boolean = true): String {
    val translate = LocalTextTranslation.current
    val month = translate(monthKeys[(month - 1).coerceIn(0, 11)])
    val englishPattern = if (includeYear) "$day $month $year" else "$day $month"
    return translate(englishPattern)
}

@Composable
internal fun LocalDay.localizedWeekday(): String =
    LocalTextTranslation.current(weekdayKeys[(isoWeekday() - 1).coerceIn(0, 6)])

@Composable
internal fun localizedDateRange(start: LocalDay, end: LocalDay): String {
    val startLabel = start.localizedDate(includeYear = start.year != end.year)
    val endLabel = end.localizedDate()
    if (start == end) return endLabel
    return LocalTextTranslation.current("$startLabel – $endLabel")
}

@Composable
internal fun Trip.localizedRegisterDates(today: LocalDay): String {
    val includeYear = startDate.year != endDate.year || startDate.year != today.year
    val start = startDate.localizedDate(includeYear)
    val end = endDate.localizedDate(includeYear)
    return LocalTextTranslation.current("$start – $end")
}

