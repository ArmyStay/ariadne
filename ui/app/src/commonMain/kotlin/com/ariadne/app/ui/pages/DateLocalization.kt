package com.ariadne.app.ui.pages

import androidx.compose.runtime.Composable
import com.ariadne.app.AppTextKey
import com.ariadne.app.language
import com.ariadne.app.monthKey
import com.ariadne.app.weekdayKey
import com.ariadne.design.LocalTextTranslation
import com.ariadne.model.LocalDay
import com.ariadne.model.Trip
import com.ariadne.model.isoWeekday

/** "Jan" … "Dec" in the drawing language. The one definition for the whole package. */
@Composable
internal fun monthAbbrev(month: Int): String = language().text(monthKey(month))

/** "Mon" … "Sun" in the drawing language. The one definition for the whole package. */
@Composable
internal fun weekdayAbbrev(isoWeekday: Int): String = language().text(weekdayKey(isoWeekday))

@Composable
internal fun LocalDay.localizedDate(includeYear: Boolean = true): String {
    val month = monthAbbrev(month)
    val englishPattern = if (includeYear) "$day $month $year" else "$day $month"
    return LocalTextTranslation.current(englishPattern)
}

@Composable
internal fun LocalDay.localizedWeekday(): String = weekdayAbbrev(isoWeekday())

/** "20 Nov" — the day and the month, for a sentence rather than a column. */
@Composable
internal fun LocalDay.localizedShortDate(): String =
    language().text(AppTextKey.DateShortPattern, "day" to day, "month" to monthAbbrev(month))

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

