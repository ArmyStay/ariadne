package com.ariadne.fx

import com.ariadne.model.*
import kotlin.test.*

class TripSummaryTest {
    private val day = LocalDay.of(2026, 11, 24)
    private val usd = CurrencyCode.of("USD")
    private val eur = CurrencyCode.of("EUR")
    private val trip = Trip("t", "Trip", day, day.plusDays(1), usd, usd)
    private fun row(id: String, minor: Long) = Capture(id, "t", day, "", 1, CaptureState.CONFIRMED,
        amountMinor = minor, currency = usd, category = Category.Food, paymentMethod = PaymentMethod.CASH)

    @Test fun summary_total_is_sum_of_settled_base_entries_and_never_traveller_rows() {
        val rows = listOf(row("a", 100), row("b", 250).copy(localDate = day.plusDays(1)),
            row("pending", 99999).copy(state = CaptureState.NEEDS_AMOUNT), row("unsettled", 88888).copy(unsettled = true),
            row("flagged", 77777).copy(integrityIssues = listOf(IntegrityIssue.Duplicate("a"))))
        val traveller = Traveller("friend", "t", "Friend", 1, "code", listOf(TravellerEntry(day, 90000, usd, null, "AB", 1)))
        val result = TripSummary.of(trip, rows, emptyList(), emptyList(), listOf(traveller), FxTable(emptyList()))
        assertEquals(350L, result.total)
        assertEquals(result.total, result.days.values.sum())
        assertEquals(result.total, result.categories.sumOf { it.baseMinor })
        assertEquals(result.total, result.payments.values.sum())
        assertEquals(3, result.unsettled.size)
        assertEquals(5, result.frames)
        assertEquals(listOf(traveller), result.travellers)
    }
    @Test fun unconvertible_rows_are_named_and_never_summed_as_base() {
        val foreign = row("foreign", 4500).copy(currency = eur, merchant = "Foreign Cafe", rateFrozen = true)
        val result = TripSummary.of(trip, listOf(row("base", 100), foreign), emptyList(), emptyList(), emptyList(),
            FxTable(listOf(Rate(eur, usd, day, 2_000_000))))
        assertEquals(100L, result.total)
        assertEquals(listOf(foreign), result.unconverted, "A rate added after closure cannot rewrite the closed total")
        assertEquals(100L, result.categories.single().baseMinor)
    }
    @Test fun snapshot_conversion_and_deleted_count_survive_restore() {
        val row = row("r", 100).copy(currency = eur, rateScaled = 2_000_000, rateFrozen = true)
        val audit = listOf(RecordLine("1", "t", 1, "DELETED", "r", "r"), RecordLine("2", "t", 2, "DELETED", "gone", "gone"))
        val result = TripSummary.of(trip, listOf(row), listOf(DayCard("empty", "t", day.plusDays(1))), audit, emptyList(), FxTable(emptyList()))
        assertEquals(200L, result.total)
        assertEquals(0L, result.days[day.plusDays(1)])
        assertEquals(1, result.deleted, "A restored frame is not still deleted")
    }
    @Test fun frankfurter_allowlist_accepts_only_https_rate_queries_without_fragments_or_credentials() {
        val url = requireNotNull(Frankfurter.url(usd, listOf(eur, CurrencyCode.of("JPY"))))
        val dayUrl = requireNotNull(Frankfurter.urlForDay(usd, listOf(eur), day))
        assertTrue(Frankfurter.isAllowedUrl(url))
        assertTrue(Frankfurter.isAllowedUrl(dayUrl))
        assertTrue(Frankfurter.isAllowedUrl("https://api.frankfurter.dev:443/v2/rates?base=USD&quotes=EUR,JPY"))
        assertTrue(Frankfurter.isAllowedUrl("https://api.frankfurter.dev/v2/rates?base=USD&quotes=EUR&date=2026-11-20"))
        assertFalse(Frankfurter.isAllowedUrl("http://api.frankfurter.dev/v2/rates?base=USD&quotes=EUR"))
        assertFalse(Frankfurter.isAllowedUrl("https://evil.example/v2/rates?base=USD&quotes=EUR"))
        assertFalse(Frankfurter.isAllowedUrl("https://user@api.frankfurter.dev/v2/rates?base=USD&quotes=EUR"))
        assertFalse(Frankfurter.isAllowedUrl("https://api.frankfurter.dev/v2/rates?base=USD&quotes=EUR#frag"))
        assertFalse(Frankfurter.isAllowedUrl("https://api.frankfurter.dev/v2/rates?base=USD&quotes=EUR&extra=1"))
        // The v1 host stays off the allowlist on purpose: it prices only thirty
        // currencies and answers a request for the rest with a 200 that omits them.
        assertFalse(Frankfurter.isAllowedUrl("https://api.frankfurter.app/latest?from=USD&to=EUR,JPY"))
    }
}
