package com.ariadne.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * One pace, two pages.
 *
 * The bug this suite exists for: Home said `₹282.33 / day` and Stats said
 * `₹121.00 over 7 days` about the same ₹847, because one divided by the days lived
 * and the other by the width of its window. A person reading both concludes the
 * record is wrong. These assertions are the contract that stops that happening
 * again: the divisor is the days lived inside the period, and it is the same
 * divisor whichever page asks.
 */
class TripPaceTest {

    private val tripStart = LocalDay.of(2026, 11, 27)
    private val tripEnd = LocalDay.of(2026, 12, 3)
    private val trip = PaceScope.Trip(tripStart, tripEnd)

    @Test
    fun a_three_day_old_trip_divides_by_three_not_by_the_whole_week() {
        // 27, 28 and 29 November have happened; 84700 minor over three of them.
        val today = LocalDay.of(2026, 11, 29)
        assertEquals(3, elapsedDays(trip, today))
        assertEquals(28_233L, dailyPace(84_700L, trip, today))
    }

    @Test
    fun a_window_and_a_trip_agree_when_they_cover_the_same_days() {
        // Stats' report window over the same three days must not quote 121.00.
        val today = LocalDay.of(2026, 11, 29)
        val window = PaceScope.Window(tripStart, LocalDay.of(2026, 12, 29))
        assertEquals(28_233L, dailyPace(84_700L, window, today))
        assertEquals(dailyPace(84_700L, trip, today), dailyPace(84_700L, window, today))
    }

    @Test
    fun a_finished_trip_divides_by_its_own_length_and_stops_growing() {
        val trip = PaceScope.Trip(LocalDay.of(2026, 11, 1), LocalDay.of(2026, 11, 7))
        assertEquals(7, elapsedDays(trip, LocalDay.of(2026, 11, 7)))
        assertEquals(7, elapsedDays(trip, LocalDay.of(2027, 3, 1)))
        assertEquals(1_000L, dailyPace(7_000L, trip, LocalDay.of(2027, 3, 1)))
    }

    @Test
    fun a_trip_that_has_not_begun_is_quoted_over_one_day_rather_than_by_zero() {
        val today = LocalDay.of(2026, 11, 20)
        assertEquals(1, elapsedDays(trip, today), "never a division by nothing")
        assertEquals(84_700L, dailyPace(84_700L, trip, today))
    }

    @Test
    fun the_first_day_of_the_trip_is_day_one() {
        val today = LocalDay.of(2026, 11, 27)
        assertEquals(1, elapsedDays(trip, today))
        assertEquals(84_700L, dailyPace(84_700L, trip, today))
    }

    @Test
    fun the_divisor_never_exceeds_the_period_it_divides() {
        val single = PaceScope.Trip(LocalDay.of(2026, 11, 5), LocalDay.of(2026, 11, 5))
        assertEquals(1, elapsedDays(single, LocalDay.of(2026, 11, 9)))
        assertEquals(2, elapsedDays(trip, LocalDay.of(2026, 11, 28)))
        assertTrue(elapsedDays(trip, LocalDay.of(2026, 12, 2)) <= 7)
    }

    @Test
    fun rounding_is_half_up_and_needs_no_float() {
        // 10 minor units over 3 days is 3.33: three days of a small amount.
        assertEquals(3L, divideRounded(10L, 3))
        // 11 over 4 is 2.75 and rounds up to 3.
        assertEquals(3L, divideRounded(11L, 4))
        // 84700 / 3 = 28233.33; a pace is quoted to the paisa, rounded down here.
        assertEquals(28_233L, divideRounded(84_700L, 3))
        // Money owed back rounds away from zero so a refund is not understated.
        assertEquals(-3L, divideRounded(-11L, 4))
        // A zero divisor is guarded rather than thrown.
        assertEquals(5L, divideRounded(5L, 0))
    }

    @Test
    fun the_quoted_sentence_names_the_divisor_it_used() {
        val today = LocalDay.of(2026, 11, 29)
        val label = paceLabel(84_700L, CurrencyCode.of("INR"), trip, today)
        assertTrue(label.contains("3 days"), "the sentence says which days it divided by: $label")
        assertTrue(label.contains("282.33"), "and the figure the arithmetic produced: $label")
    }
}
