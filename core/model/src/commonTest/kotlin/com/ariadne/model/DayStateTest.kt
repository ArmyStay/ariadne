package com.ariadne.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * kept · with amount · waiting — the three counts, and the three day states.
 *
 * The bug these exist for: the timeline said "3 expenses", Stats said "1 entry", the
 * timeline card said "1 waiting" and the shutter badge said "1", all about the same
 * trip on the same afternoon. Four pages, four counts, because four pages each counted
 * a different thing and none of them said which. These assertions fix what each of the
 * three words means and make sure one day cannot be counted two ways.
 */
class DayStateTest {

    private val day = LocalDay.of(2026, 11, 29)

    private fun capture(
        id: String,
        amountMinor: Long? = null,
        state: CaptureState = CaptureState.NEEDS_AMOUNT,
        noAmount: Boolean = false,
        currency: String? = "INR",
        unsettled: Boolean = false,
    ) = Capture(
        id = id,
        tripId = "trip",
        localDate = day,
        photoPath = "photo/$id.jpg",
        createdAt = 1L,
        state = state,
        amountMinor = amountMinor,
        currency = amountMinor?.let { CurrencyCode.of(currency ?: "INR") },
        markedNoAmount = noAmount,
        unsettled = unsettled,
    )

    // ── the three counts ────────────────────────────────────────────────────

    @Test
    fun kept_is_the_number_of_photographs_and_waiting_is_the_number_without_a_figure() {
        // Three photographs, two with figures, one still blank: the sentence every
        // page now prints.
        val counts = DayCounts.of(
            listOf(
                capture("a", amountMinor = 4_000, state = CaptureState.CONFIRMED),
                capture("b", amountMinor = 120_000, state = CaptureState.CONFIRMED),
                capture("c"),
            ),
        )
        assertEquals(3, counts.kept)
        assertEquals(2, counts.withAmount)
        assertEquals(1, counts.waiting)
        assertEquals("3 kept · 1 waiting", counts.summary)
    }

    @Test
    fun a_photograph_without_a_figure_is_waiting_and_is_not_an_unconverted_amount() {
        // The Stats bug in one line: a photograph with no amount was being counted as
        // an amount needing an exchange rate. It has no amount, so it needs no rate.
        val counts = DayCounts.of(listOf(capture("only")))
        assertEquals(1, counts.kept)
        assertEquals(0, counts.withAmount)
        assertEquals(1, counts.waiting)
    }

    @Test
    fun a_deliberately_blank_entry_is_kept_and_is_not_waiting() {
        // "Keep without an amount" is an answer, so it must not sit in the queue for
        // ever asking for a figure the person already declined to give.
        val counts = DayCounts.of(
            listOf(
                capture("a", amountMinor = 35_000, state = CaptureState.CONFIRMED),
                capture("b", noAmount = true),
            ),
        )
        assertEquals(2, counts.kept)
        assertEquals(1, counts.withAmount)
        assertEquals(0, counts.waiting)
        assertEquals("2 kept", counts.summary)
    }

    @Test
    fun a_failed_reading_is_still_waiting_because_the_photograph_is_safe() {
        val counts = DayCounts.of(
            listOf(capture("a", amountMinor = 4_000, state = CaptureState.FAILED)),
        )
        assertEquals(1, counts.kept)
        assertEquals(1, counts.waiting)
    }

    @Test
    fun the_waiting_sentence_is_the_one_the_shutter_badge_uses() {
        assertEquals(
            "1 photograph waiting for a figure",
            DayCounts(kept = 3, withAmount = 2, waiting = 1).waitingSentence,
        )
        assertEquals(
            "2 photographs waiting for a figure",
            DayCounts(kept = 3, withAmount = 1, waiting = 2).waitingSentence,
        )
        assertEquals("Nothing waiting", DayCounts.Empty.waitingSentence)
    }

    @Test
    fun an_empty_day_says_nothing_was_kept_rather_than_zero_of_anything() {
        assertEquals("Nothing kept", DayCounts.Empty.summary)
        assertEquals(0, DayCounts.Empty.kept)
        assertEquals(0, DayCounts.Empty.waiting)
    }

    // ── the three states ────────────────────────────────────────────────────

    @Test
    fun only_the_person_closes_a_day() {
        val counted = DayCounts(kept = 3, withAmount = 3, waiting = 0)
        assertEquals(DayState.Counted, dayStateOf(closed = false, counts = counted))
        assertEquals(DayState.Closed, dayStateOf(closed = true, counts = counted))
    }

    @Test
    fun a_day_with_a_blank_photograph_is_open_even_when_it_is_counted() {
        assertEquals(DayState.Open, dayStateOf(closed = false, counts = DayCounts(kept = 2, withAmount = 1, waiting = 1)))
    }

    @Test
    fun an_empty_day_is_open_not_closed_and_not_counted() {
        // The Sunday that made Home say "Today settled" beside a Close Day button.
        assertEquals(DayState.Open, dayStateOf(closed = false, counts = DayCounts.Empty))
    }

    // ── the Home sentence ───────────────────────────────────────────────────

    @Test
    fun home_never_calls_an_empty_day_settled_or_closed() {
        val line = homeDayLine(DayState.Open, DayCounts.Empty, isToday = true)
        assertEquals("Nothing kept today", line)
        assertTrue(!line.contains("settled", ignoreCase = true))
        assertTrue(!line.contains("closed", ignoreCase = true))
    }

    @Test
    fun home_says_what_is_kept_and_what_is_still_waiting() {
        assertEquals(
            "2 kept · 1 waiting",
            homeDayLine(DayState.Open, DayCounts(kept = 3, withAmount = 2, waiting = 1)),
        )
        assertEquals(
            "3 kept · nothing waiting",
            homeDayLine(DayState.Counted, DayCounts(kept = 3, withAmount = 3, waiting = 0)),
        )
        assertEquals(
            "Day closed · 3 kept",
            homeDayLine(DayState.Closed, DayCounts(kept = 3, withAmount = 3, waiting = 0)),
        )
    }
}
