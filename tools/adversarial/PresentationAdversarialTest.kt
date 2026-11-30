package com.ariadne.audit

import com.ariadne.app.*
import com.ariadne.model.Trip
import com.ariadne.model.CurrencyCode
import com.ariadne.model.LocalDay
import kotlin.test.*

class PresentationAdversarialTest {
    private val start = LocalDay.of(2026, 11, 28)
    @Test fun timeline_fills_by_calendar_not_by_closed_day_count() {
        val end = start.plusDays(6)
        assertEquals(JourneyProgress(0, 7), journeyProgress(start, end, start.plusDays(-1)))
        assertEquals(JourneyProgress(1, 7), journeyProgress(start, end, start))
        assertEquals(JourneyProgress(4, 7), journeyProgress(start, end, start.plusDays(3)))
        assertEquals(1f, journeyProgress(start, end, end.plusDays(100)).fraction)
        assertEquals(TimelinePhase.UPCOMING, timelinePhase(start.plusDays(1), start))
        assertEquals(TimelinePhase.TODAY, timelinePhase(start, start))
        assertEquals(TimelinePhase.PAST, timelinePhase(start.plusDays(-1), start))
    }
    @Test fun progress_handles_single_day_and_cross_year_trips() {
        assertEquals(JourneyProgress(1, 1), journeyProgress(start, start, start))
        val december = LocalDay.of(2026, 12, 30)
        assertEquals(JourneyProgress(3, 5), journeyProgress(december, december.plusDays(4), LocalDay.of(2027, 1, 1)))
        assertEquals(0f, journeyProgress(start, start.plusDays(-1), start).fraction)
    }
    @Test fun stats_default_is_seven_calendar_days_including_today() {
        assertEquals(StatsWindow.SEVEN_DAYS, StatsWindow.Default)
        val today = LocalDay.of(2028, 3, 1)
        assertEquals(LocalDay.of(2028, 2, 24), StatsWindow.Default.start(today, start))
        assertEquals(7, StatsWindow.Default.start(today, null).daysUntil(today) + 1)
        assertEquals(30, StatsWindow.THIRTY_DAYS.start(today, null).daysUntil(today) + 1)
        assertEquals(start, StatsWindow.ALL.start(today, start))
    }
    @Test fun legal_disclosures_keep_platform_limits_and_external_service_warnings() {
        val privacy = LegalContent.privacy("SESSION ONLY", "NO RATE FETCH").joinToString { it.text }
        assertTrue(privacy.contains("SESSION ONLY")); assertTrue(privacy.contains("NO RATE FETCH"))
        assertTrue(privacy.contains("not uploaded")); assertTrue(privacy.contains("no external speech service or cloud fallback")); assertTrue(privacy.contains("not encrypted"))
        assertTrue(privacy.contains("15 seconds")); assertTrue(privacy.contains("operator"))
        val terms = LegalContent.terms().joinToString { it.text }
        assertTrue(terms.contains("restoring an archive replaces the local record"))
        assertTrue(terms.contains("not a complete legal agreement"))
    }
    private fun trip(id: String, from: Int = 0, through: Int = 6, closed: Boolean = false) = Trip(
        id, "Journey $id", start.plusDays(from), start.plusDays(through),
        CurrencyCode.of("INR"), CurrencyCode.of("INR"), closedAt = if (closed) 1L else null,
    )

    @Test fun ten_stock_covers_cycle_without_filter_or_selection_changing_them() {
        val trips = (0..24).map { trip("id$it", from = it, through = it + 6) }
        val covers = tripCoverSlots(trips)
        assertEquals((0..9).toList(), trips.take(10).map { covers.getValue(it.id) })
        assertEquals(covers["id0"], covers["id10"])
        assertEquals(covers["id0"], covers["id20"])
        assertEquals(covers, tripCoverSlots(trips.reversed()))
        for (filter in TripsFilter.entries) {
            val visible = tripsForRegister(trips, filter, start.plusDays(12), "id15")
            visible.forEach { assertEquals(trips.indexOf(it) % 10, covers.getValue(it.id)) }
        }
    }

    @Test fun trips_filters_use_calendar_and_closed_state_without_mutating_trips() {
        val ongoing = trip("live")
        val future = trip("future", 10, 15)
        val elapsed = trip("elapsed", -8, -1)
        val closed = trip("closed", closed = true)
        val trips = listOf(ongoing, future, elapsed, closed)
        assertEquals(listOf(ongoing, future), tripsForRegister(trips, TripsFilter.ONGOING, start, "live"))
        assertEquals(setOf(elapsed, closed), tripsForRegister(trips, TripsFilter.PAST, start, "live").toSet())
        assertEquals(4, tripsForRegister(trips, TripsFilter.ALL, start, "live").size)
        assertEquals("Upcoming", future.registerStatus(start))
        assertEquals("Ongoing", ongoing.registerStatus(start.plusDays(6)))
        assertEquals("Past", ongoing.registerStatus(start.plusDays(7)))
        assertFalse(elapsed.isClosed, "Past does not automatically close a trip")
        assertTrue(tripsForRegister(emptyList(), TripsFilter.ALL, start, null).isEmpty())
    }

    @Test fun trip_dates_include_year_when_needed_without_long_iso_rows() {
        assertEquals("28 Nov – 4 Dec", trip("same").registerDates(start))
        val acrossYear = trip("cross", 33, 36)
        assertEquals("31 Dec 2026 – 3 Jan 2027", acrossYear.registerDates(start))
        assertEquals("28 Nov 2026 – 4 Dec 2026", trip("old").registerDates(start.plusDays(365)))
    }

}
