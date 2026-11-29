package com.ariadne.model

import kotlin.test.*

class LocalIntelligenceTest {
    private val day = LocalDay.of(2026, 11, 24)
    private val inr = CurrencyCode.of("INR")
    private val trip = Trip("t", "Trip", day, day.plusDays(4), inr, inr, budgetMinor = 10000)
    private fun receipt(id: String, at: Long, category: Category?, state: CaptureState = CaptureState.CONFIRMED,
                        merchant: String = "Blue Cafe") =
        Capture(id, "t", day, "$id.jpg", at, state, merchant = merchant, category = category)

    @Test fun merchant_matches_case_and_spacing_but_not_similar_names() {
        val history = listOf(receipt("one", 1, Category.Food))
        assertEquals(Category.Food, MerchantMemory.categoryFor("  BLUE   CAFE  ", history))
        assertNull(MerchantMemory.categoryFor("Blue Cafe Airport", history))
        assertNull(MerchantMemory.categoryFor("", history))
        assertNull(MerchantMemory.categoryFor("Receipt", history))
    }

    @Test fun merchant_ignores_unsettled_predictions_and_uses_archived_history() {
        val history = listOf(receipt("one", 1, Category.Food, CaptureState.ARCHIVED),
            receipt("two", 9, Category.Shopping, CaptureState.NEEDS_CONFIRMATION))
        assertEquals(Category.Food, MerchantMemory.categoryFor("Blue Cafe", history))
    }

    @Test fun merchant_latest_settled_correction_wins_and_clear_is_respected() {
        val first = receipt("one", 1, Category.Food)
        val second = receipt("two", 2, Category.Shopping)
        assertEquals(Category.Shopping, MerchantMemory.categoryFor("Blue Cafe", listOf(second, first)))
        assertNull(MerchantMemory.categoryFor("Blue Cafe", listOf(first, second.copy(category = null))))
        assertEquals(Category.Food, MerchantMemory.categoryFor("Blue Cafe", listOf(first)))
    }

    @Test fun merchant_order_is_deterministic_and_can_cross_local_trips() {
        val a = receipt("a", 1, Category.Food)
        val b = receipt("b", 1, Category.Shopping).copy(tripId = "old-trip")
        assertEquals(MerchantMemory.categoryFor("Blue Cafe", listOf(a,b)), MerchantMemory.categoryFor("Blue Cafe", listOf(b,a)))
        assertEquals(Category.Shopping, MerchantMemory.categoryFor("Blue Cafe", listOf(a,b)))
    }

    @Test fun ranked_amounts_prefer_total_and_deduplicate_repeated_values() {
        val result = AmountCandidates.rank(listOf("Coffee INR 20.00", "TOTAL INR 25.00", "Paid INR 25.00"), inr)
        assertEquals(listOf(2500L, 2000L), result.map { it.amountMinor })
        assertEquals("Total line", result.first().reason)
        assertTrue(result.first().confidence > result.last().confidence)
    }

    @Test fun ranked_amounts_exclude_tax_subtotal_ids_dates_and_refunds() {
        val lines = listOf("Subtotal 100.00", "Tax 5.00", "Phone 9876543210", "Invoice 100123",
            "Date 2026/11/24", "Time 12:30", "Refund -40.00", "Change 50.00", "TOTAL INR 105.00",
            "Sub total 999.00", "REFUND TOTAL 600.00")
        assertEquals(listOf(10500L), AmountCandidates.rank(lines, inr).map { it.amountMinor })
    }

    @Test fun ranked_amounts_respect_european_indian_and_zero_scale_formats() {
        assertEquals(123450L, AmountCandidates.rank(listOf("TOTAL EUR 1.234,50"), CurrencyCode.of("EUR")).first().amountMinor)
        assertEquals(12345600L, AmountCandidates.rank(listOf("TOTAL INR 1,23,456.00"), inr).first().amountMinor)
        assertEquals(1200L, AmountCandidates.rank(listOf("TOTAL JPY 1,200"), CurrencyCode.of("JPY")).first().amountMinor)
        assertTrue(AmountCandidates.rank(listOf("TOTAL 1,2,3.45"), inr).isEmpty())
    }

    @Test fun ranked_amounts_keep_each_currency_and_never_truncate_fractional_minor_units() {
        val result = AmountCandidates.rank(listOf("Item EUR 10.00", "TOTAL USD 10.00"), inr)
        assertEquals(listOf("USD", "EUR"), result.map { it.currency.code })
        assertEquals(listOf("USD", "EUR"), AmountCandidates.rank(listOf("Item €10.00", "TOTAL $12.00"), inr).map { it.currency.code })
        assertEquals(1234L, AmountCandidates.rank(listOf("TOTAL KWD 1.234"), inr).first().amountMinor)
        assertTrue(AmountCandidates.rank(listOf("TOTAL JPY 12.50"), inr).isEmpty())
        assertTrue(AmountCandidates.rank(listOf("TOTAL USD 10.00 EUR 9.00"), inr).isEmpty())
    }

    @Test fun ranked_amounts_are_bounded_deterministic_and_reject_hostile_input() {
        val lines = (1..20).map { "Item INR $it.00" }
        val result = AmountCandidates.rank(lines, inr)
        assertEquals(5, result.size)
        assertEquals(result, AmountCandidates.rank(lines, inr))
        assertTrue(result.zipWithNext().all { (a,b) -> a.confidence >= b.confidence })
        assertTrue(result.all { it.confidence in 0.0..1.0 })
        assertTrue(AmountCandidates.rank(List(513) { "TOTAL 10.00" }, inr).isEmpty())
        assertTrue(AmountCandidates.rank(listOf("TOTAL \u202e10.00"), inr).isEmpty())
        assertTrue(AmountCandidates.rank(listOf("TOTAL 99999999999999999999.00"), inr).isEmpty())
        assertTrue(AmountCandidates.rank(emptyList(), inr).isEmpty())
    }

    @Test fun projection_uses_closed_zero_spend_days_and_keeps_actuals_separate() {
        val totals = mapOf(day to 1000L, day.plusDays(1) to 0L)
        val projection = TripProjection.estimate(trip, day.plusDays(2), totals, 1000)!!
        assertEquals(2500L, projection.estimatedMinor)
        assertEquals(2, projection.sampledDays)
        assertEquals(7500L, projection.remainingAgainstBudget)
        assertEquals(1000L, totals[day])
    }

    @Test fun projection_rounds_once_and_never_falls_below_known_spending() {
        assertEquals(3L, TripProjection.estimate(trip, day.plusDays(2), mapOf(day to 1L, day.plusDays(1) to 0L), 1)!!.estimatedMinor)
        assertEquals(9000L, TripProjection.estimate(trip, day.plusDays(2), mapOf(day to 100L), 9000)!!.estimatedMinor)
    }

    @Test fun projection_ignores_future_and_out_of_trip_samples() {
        val totals = mapOf(day to 100L, day.minusDays(1) to 9999L, day.plusDays(4) to 9999L)
        assertEquals(500L, TripProjection.estimate(trip, day.plusDays(1), totals, 100)!!.estimatedMinor)
    }

    @Test fun projection_has_no_claim_before_evidence_after_trip_or_without_rates() {
        assertNull(TripProjection.estimate(trip, day, emptyMap(), 0))
        assertNull(TripProjection.estimate(trip, day.minusDays(1), mapOf(day to 100L), 100))
        assertNull(TripProjection.estimate(trip, day.plusDays(5), mapOf(day to 100L), 100))
        assertNull(TripProjection.estimate(trip.copy(closedAt = 1), day, mapOf(day to 100L), 100))
        assertNull(TripProjection.estimate(trip, day, mapOf(day to 100L), 100, allAmountsConverted = false))
        assertNull(TripProjection.estimate(trip, day.plusDays(4), (0..4).associate { day.plusDays(it) to 0L }, 0))
    }

    @Test fun projection_handles_no_budget_overspend_and_overflow() {
        assertNull(TripProjection.estimate(trip.copy(budgetMinor = null), day, mapOf(day to 100L), 100)!!.remainingAgainstBudget)
        assertEquals(-5000L, TripProjection.estimate(trip, day, mapOf(day to 3000L), 3000)!!.remainingAgainstBudget)
        assertNull(TripProjection.estimate(trip, day, mapOf(day to Long.MAX_VALUE), Long.MAX_VALUE))
        assertNull(TripProjection.estimate(trip, day.plusDays(1), mapOf(day to Long.MAX_VALUE, day.plusDays(1) to 1L), 0))
        assertNull(TripProjection.estimate(trip, day, mapOf(day to -1L), 0))
    }
}
