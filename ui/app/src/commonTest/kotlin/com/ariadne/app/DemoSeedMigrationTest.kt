package com.ariadne.app

import com.ariadne.model.Capture
import com.ariadne.model.CaptureState
import com.ariadne.model.Category
import com.ariadne.model.CurrencyCode
import com.ariadne.model.LocalDay
import com.ariadne.model.ReceiptPolicy
import com.ariadne.model.Trip
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DemoSeedMigrationTest {
    private val start = LocalDay.parseOrNull("2026-12-06")!!
    private val legacyTrip = Trip(
        id = "legacy-demo",
        name = "Bangkok & Home",
        place = "Bangkok",
        startDate = start,
        endDate = start.plusDays(6),
        baseCurrency = CurrencyCode.of("INR"),
        homeCurrency = CurrencyCode.of("INR"),
        budgetMinor = 2_500_000L,
        receiptRequiredCategories = ReceiptPolicy.newTripDefaults,
    )
    private val captures = listOf(
        capture("demo:CHAI_GLASS", "Shree Ganesh Chai", 4_000, "INR", Category.Food, 0.92),
        capture("demo:SHOE", "Bata Footwear", 120_000, "INR", Category.Shopping, 0.88),
        capture("demo:KIOSK_BAG", "Chatuchak Kiosk", 8_000, "THB", Category.Shopping, 0.41, "price read, merchant unsure"),
        capture("demo:STALL_BOWL", "Night Market Stall", 2_500, "THB", Category.Food, 0.0, "extraction failed — type it"),
        capture("demo:MUSEUM_TICKET", "City Museum", 35_000, "INR", Category.Entertainment, 0.94),
    )

    @Test
    fun untouched_legacy_sample_is_eligible_for_refresh() {
        assertTrue(isLegacyDemoSeed(legacyTrip, captures))
    }

    @Test
    fun edited_or_extended_trip_is_never_replaced() {
        val editedCapture = captures.toMutableList().also {
            it[0] = it[0].copy(merchant = "My cafe")
        }
        val extraCapture = captures + capture("local-photo", "My receipt", 500, "INR", Category.Other, 0.0)

        assertFalse(isLegacyDemoSeed(legacyTrip.copy(name = "My trip"), captures))
        assertFalse(isLegacyDemoSeed(legacyTrip.copy(homeCurrency = CurrencyCode.of("EUR")), captures))
        assertFalse(isLegacyDemoSeed(legacyTrip, editedCapture))
        assertFalse(isLegacyDemoSeed(legacyTrip, extraCapture))
    }

    private fun capture(
        path: String,
        merchant: String,
        amountMinor: Long,
        currency: String,
        category: Category,
        confidence: Double,
        note: String? = null,
    ) = Capture(
        id = path,
        tripId = legacyTrip.id,
        localDate = start,
        photoPath = path,
        createdAt = start.hashCode().toLong(),
        state = CaptureState.NEEDS_AMOUNT,
        amountMinor = amountMinor,
        currency = CurrencyCode.of(currency),
        merchant = merchant,
        extractionConfidence = confidence,
        category = category,
        note = note,
    )
}
