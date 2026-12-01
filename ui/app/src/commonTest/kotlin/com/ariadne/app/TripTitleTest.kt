package com.ariadne.app

import com.ariadne.model.Trip
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The heading is where a place name is most exposed, so the spacing is fixed here
 * rather than trusted to whoever typed it.
 *
 * The report was specific: a trip whose destination had been pasted out of a booking
 * page printed "Tokyo,  Japan" at 40sp in the display serif, where the double space
 * after the comma is a hole in the middle of the page. Nothing about the trip was
 * wrong; the typesetting was.
 */
class TripTitleTest {

    private fun trip(name: String, place: String?) = Trip(
        id = "trip",
        name = name,
        place = place,
        startDate = com.ariadne.model.LocalDay.of(2026, 11, 27),
        endDate = com.ariadne.model.LocalDay.of(2026, 12, 3),
        baseCurrency = com.ariadne.model.CurrencyCode.of("JPY"),
        homeCurrency = com.ariadne.model.CurrencyCode.of("INR"),
    )

    @Test
    fun a_double_space_after_a_comma_becomes_one() {
        assertEquals("Tokyo, Japan", normalisePlaceSpacing("Tokyo,  Japan"))
    }

    @Test
    fun a_pasted_destination_loses_its_leading_and_trailing_space() {
        assertEquals("Kyoto, Japan", normalisePlaceSpacing("  Kyoto, Japan "))
    }

    @Test
    fun a_space_before_a_comma_is_taken_away() {
        assertEquals("Osaka, Japan", normalisePlaceSpacing("Osaka , Japan"))
    }

    @Test
    fun a_missing_space_after_a_comma_is_put_back() {
        // "Tokyo,Japan" pasted out of a booking page is the same defect from the other
        // side: a comma printed against the next word. One space is restored, because a
        // comma is followed by a space in every language this app is read in.
        assertEquals("Tokyo, Japan", normalisePlaceSpacing("Tokyo,Japan"))
    }

    @Test
    fun a_name_typed_in_capitals_keeps_its_spacing_fix() {
        // The old title-case pass returned the raw string whenever it found a capital,
        // so a proper noun kept whatever spacing it arrived with.
        assertEquals("Tokyo, Japan", formatTripDisplayTitle("Tokyo,  Japan"))
    }

    @Test
    fun an_all_lowercase_name_is_still_title_cased() {
        // ...and the minor word loses its capital, which is the one cosmetic licence
        // the title case takes: "Weekend in Tokyo", never "Weekend In Tokyo".
        assertEquals("Weekend in Tokyo", formatTripDisplayTitle("weekend  in tokyo"))
    }

    @Test
    fun non_latin_destinations_are_left_alone() {
        assertEquals("東京, 日本", normalisePlaceSpacing("東京,  日本"))
    }

    @Test
    fun a_trip_without_a_destination_prints_none() {
        assertNull(trip("Weekend", null).displayPlace())
        assertNull(trip("Weekend", "   ").displayPlace())
        assertEquals("Tokyo, Japan", trip("Weekend", " Tokyo,  Japan").displayPlace())
    }
}
