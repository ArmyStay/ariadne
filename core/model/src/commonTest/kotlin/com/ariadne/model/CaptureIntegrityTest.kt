package com.ariadne.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CaptureIntegrityTest {
    private val day = LocalDay.of(2026, 11, 24)
    private val usd = CurrencyCode.of("USD")
    private val trip = Trip("t", "Trip", day, day, usd, usd)
    private fun receipt(id: String, at: Long = 1, minor: Long = 4500) = Capture(
        id, "t", day, "$id.jpg", at, state = CaptureState.CONFIRMED, amountMinor = minor,
        currency = usd, merchant = "Blue Cafe", photoPresent = true, photoHash = 0x55AA55AA55AA55AAL,
    )

    @Test fun manual_duplicate_is_advisory_and_requires_matching_merchant_date_currency_and_amount() {
        val day = LocalDay.of(2026, 11, 24)
        val usd = CurrencyCode.of("USD")
        val item = Capture("existing", "trip", day, "", 1, CaptureState.CONFIRMED,
            amountMinor = 500, currency = usd, merchant = "Cafe")
        assertEquals(item, CaptureIntegrity.possibleManualDuplicate("trip", day, 500, usd, " cafe ", listOf(item)))
        assertNull(CaptureIntegrity.possibleManualDuplicate("trip", day, 500, usd, "cafe", listOf(item), excludeId = "existing"))
        assertEquals(item, CaptureIntegrity.possibleManualDuplicate("trip", day.plusDays(1), 500, usd, "Cafe", listOf(item)))
        assertEquals(item, CaptureIntegrity.possibleManualDuplicate("trip", day.minusDays(1), 500, usd, "Cafe", listOf(item)))
        assertNull(CaptureIntegrity.possibleManualDuplicate("trip", day.plusDays(2), 500, usd, "Cafe", listOf(item)))
        assertNull(CaptureIntegrity.possibleManualDuplicate("trip", day, 500, CurrencyCode.of("INR"), "Cafe", listOf(item)))
        assertNull(CaptureIntegrity.possibleManualDuplicate("trip", day, 500, usd, "", listOf(item)))
        assertNull(CaptureIntegrity.possibleManualDuplicate("another", day, 500, usd, "Cafe", listOf(item)))
    }

    @Test fun dhash_is_perceptual_not_a_path_or_compressed_byte_digest() {
        val pixels = IntArray(72) { (it % 9) * 25 }
        assertEquals(0L, ReceiptFingerprint.fromLuminance(pixels))
        assertEquals(-1L, ReceiptFingerprint.fromLuminance(IntArray(72) { 255 - pixels[it] }))
        assertEquals(ReceiptFingerprint.fromLuminance(pixels), ReceiptFingerprint.fromLuminance(pixels.map { it + 10 }.toIntArray()))
        assertEquals(1, ReceiptFingerprint.distance(Long.MIN_VALUE, 0))
        assertEquals(64, ReceiptFingerprint.distance(-1L, 0))
    }

    @Test fun invalid_and_blank_thumbnails_never_identify_a_frame() {
        assertNull(ReceiptFingerprint.fromLuminance(IntArray(71)))
        assertNull(ReceiptFingerprint.fromLuminance(IntArray(72) { -1 }))
        assertNull(ReceiptFingerprint.fromLuminance(IntArray(72) { 240 }))
        assertEquals(PhotoEvidence(false), ReceiptFingerprint.fromArgb(0, 8) { _, _ -> 0 })
        assertEquals(PhotoEvidence(true), ReceiptFingerprint.fromArgb(9, 8) { _, _ -> -1 })
    }

    @Test fun duplicate_requires_photo_amount_currency_merchant_trip_and_window() {
        val first = receipt("a")
        val next = receipt("b", 100).copy(merchant = " BLUE   CAFE ", photoPath = "another.jpg")
        assertEquals(first, CaptureIntegrity.duplicateOf(next, listOf(first), 99))
        for (different in listOf(next.copy(amountMinor = 4501), next.copy(currency = CurrencyCode.of("EUR")),
            next.copy(merchant = "Other Cafe"), next.copy(tripId = "other"), next.copy(photoHash = null),
            next.copy(photoPresent = false, photoHash = null), next.copy(markedNoAmount = true), next.copy(merchant = null))) {
            assertNull(CaptureIntegrity.duplicateOf(different, listOf(first), 100))
        }
        assertNotNull(CaptureIntegrity.duplicateOf(next, listOf(first.copy(photoPresent = false)), 100), "Last verified fingerprint survives lost bytes")
        assertNull(CaptureIntegrity.duplicateOf(next, listOf(first), 98))
        assertNull(CaptureIntegrity.duplicateOf(next, listOf(first), -1))
    }

    @Test fun duplicate_distance_boundary_and_timestamp_ties_are_deterministic() {
        val a = receipt("a", 100).copy(photoHash = 0)
        assertNotNull(CaptureIntegrity.duplicateOf(receipt("b", 100).copy(photoHash = 63), listOf(a), 0))
        assertNull(CaptureIntegrity.duplicateOf(receipt("b", 100).copy(photoHash = 127), listOf(a), 0))
        assertNull(CaptureIntegrity.duplicateOf(a, listOf(receipt("b", 100)), 100))
        assertNull(CaptureIntegrity.duplicateOf(receipt("b", Long.MAX_VALUE), listOf(receipt("a", -1)), Long.MAX_VALUE))
    }

    @Test fun magnitude_decimal_shift_fixtures_never_modify_the_amount() {
        val history = listOf(receipt("a", 1), receipt("b", 2, 4400), receipt("c", 3, 4600))
        for ((amount, factor) in listOf(450000L to 100, 45000L to 10, 495000L to 100, 405000L to 100)) {
            val row = receipt("new", 10, amount)
            assertEquals(IntegrityIssue.Magnitude(4500, factor), CaptureIntegrity.magnitude(row, history))
            assertEquals(amount, row.amountMinor)
        }
        assertNull(CaptureIntegrity.magnitude(receipt("new", 10, 495001), history))
        assertNull(CaptureIntegrity.magnitude(receipt("new", 10, 4500), history))
    }

    @Test fun magnitude_needs_three_prior_settled_same_currency_merchant_values() {
        val row = receipt("new", 10, 450000)
        val history = (1..3).map { receipt("$it", it.toLong()) }
        assertNull(CaptureIntegrity.magnitude(row, history.take(2)))
        for (bad in listOf(history.last().copy(state = CaptureState.NEEDS_CONFIRMATION), history.last().copy(currency = CurrencyCode.of("EUR")),
            history.last().copy(merchant = "Other Cafe"), history.last().copy(markedNoAmount = true),
            history.last().copy(integrityIssues = listOf(IntegrityIssue.Duplicate("1"))))) {
            assertNull(CaptureIntegrity.magnitude(row, history.take(2) + bad))
        }
        assertNull(CaptureIntegrity.magnitude(row, history.map { it.copy(amountMinor = Long.MAX_VALUE) }))
    }

    @Test fun receipt_policy_is_total_and_legacy_trips_are_opt_in() {
        assertTrue(trip.receiptRequiredCategories.isEmpty())
        assertEquals(setOf(Category.Lodging, Category.Tickets), ReceiptPolicy.newTripDefaults)
        for (category in Category.entries + listOf(null)) for (amount in listOf(false, true)) for (photo in listOf(false, true)) {
            assertEquals(!amount || photo || category !in ReceiptPolicy.newTripDefaults,
                ReceiptPolicy.allows(category, amount, photo, ReceiptPolicy.newTripDefaults))
        }
        val manual = receipt("a").copy(category = Category.Lodging, photoPresent = false)
        assertTrue(CaptureIntegrity.evaluate(trip, listOf(manual)).single().countsTowardTotal)
        assertFalse(CaptureIntegrity.evaluate(trip.copy(receiptRequiredCategories = ReceiptPolicy.newTripDefaults), listOf(manual)).single().countsTowardTotal)
    }

    @Test fun review_is_durable_but_edits_invalidate_it_and_it_cannot_waive_photo_policy() {
        val first = receipt("a")
        val next = receipt("b", 2)
        val reviewed = next.copy(integrityReview = CaptureIntegrity.reviewKey(next))
        assertTrue(CaptureIntegrity.evaluate(trip, listOf(first, reviewed)).last().countsTowardTotal)
        assertNotEquals(CaptureIntegrity.reviewKey(next), CaptureIntegrity.reviewKey(next.copy(amountMinor = 12)))
        assertNotEquals(CaptureIntegrity.reviewKey(next), CaptureIntegrity.reviewKey(next.copy(currency = CurrencyCode.of("EUR"))))
        assertNotEquals(CaptureIntegrity.reviewKey(next), CaptureIntegrity.reviewKey(next.copy(photoHash = 1)))
        val missing = reviewed.copy(category = Category.Tickets, photoPresent = false)
        val result = CaptureIntegrity.evaluate(trip.copy(receiptRequiredCategories = ReceiptPolicy.newTripDefaults),
            listOf(missing.copy(integrityReview = CaptureIntegrity.reviewKey(missing)))).single()
        assertEquals(listOf(IntegrityIssue.ReceiptRequired(Category.Tickets)), result.integrityIssues)
    }

    @Test fun held_duplicates_do_not_teach_magnitude_history_and_no_amount_clears_issues() {
        val rows = listOf(receipt("a", 1), receipt("b", 2), receipt("c", 3), receipt("d", 4, 450000))
        val checked = CaptureIntegrity.evaluate(trip, rows)
        assertTrue(checked.last().integrityIssues.isEmpty(), "Only one settled nonduplicate observation")
        val noAmount = checked[1].copy(markedNoAmount = true)
        assertTrue(CaptureIntegrity.evaluate(trip, listOf(noAmount)).single().integrityIssues.isEmpty())
        assertEquals(checked.associateBy { it.id }, CaptureIntegrity.evaluate(trip, rows.reversed()).associateBy { it.id })
    }

    @Test fun tickets_preserves_existing_category_wire_codes() {
        assertEquals(5, Category.Other.ordinal)
        assertEquals(6, Category.Tickets.ordinal)
        val ledger = ShareCodes.Ledger("me", listOf(ShareCodes.Entry(day, 4500, usd, Category.Tickets)))
        assertEquals(Category.Tickets, ShareCodes.decodeLedgerOrNull(ShareCodes.encodeLedger(ledger))?.entries?.single()?.category)
    }
}
