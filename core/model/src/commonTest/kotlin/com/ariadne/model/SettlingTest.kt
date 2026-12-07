package com.ariadne.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class SettlingTest {
    private val day = LocalDay.of(2026, 11, 24)
    private val usd = CurrencyCode.of("USD")
    private fun row() = Capture("r", "t", day, "r.jpg", 1, CaptureState.NEEDS_CONFIRMATION,
        amountMinor = 4500, currency = usd, merchant = "Tea, cake and \"more\"\nSecond line", batchEligible = true)

    @Test fun business_review_is_advisory_and_ignores_memories_and_open_entries() {
        val complete = row().copy(state = CaptureState.CONFIRMED, category = Category.Food, photoPresent = true)
        val missing = complete.copy(id = "missing", amountMinor = null, category = null, photoPresent = false)
        val items = reviewBusinessExpenses(listOf(complete, missing, missing.copy(id = "memory", markedNoAmount = true), row()))
        assertEquals(1, items.size)
        assertEquals("missing", items.single().capture.id)
        assertTrue(items.single().issues.contains("Missing amount or currency"))
        assertTrue(items.single().issues.contains("Missing category"))
        assertTrue(items.single().issues.contains("No receipt photo recorded"))
        assertTrue(reviewBusinessExpenses(listOf(complete.copy(unsettled = true))).single().issues.contains("Not settled"))
    }

    @Test fun business_csv_only_contains_actual_settled_entries_and_escapes_formulas() {
        val actual = row().copy(state = CaptureState.CONFIRMED, merchant = "=SUM(A1)", category = Category.Food, photoPresent = true)
        val csv = LedgerExport.businessCsv(listOf(actual, row(), actual.copy(id = "held", unsettled = true)))
        assertEquals(2, csv.trim().lines().size)
        assertTrue(csv.contains("'=SUM(A1),45.00,USD,Food"))
        assertTrue(csv.trim().endsWith(",true"))
    }

    @Test fun close_refuses_a_trip_without_a_start_date() {
        assertTrue(TripLifecycle.next(TripPhase.ACTIVE, TripEvent.BEGIN_CLOSE, null, 0) is TripTransition.Refused)
    }
    @Test fun lifecycle_is_total_and_never_skips_the_closing_decision() {
        for (phase in TripPhase.entries) for (event in TripEvent.entries) {
            val result = TripLifecycle.next(phase, event, day, 1, "Correcting an omitted receipt")
            if (result is TripTransition.Accepted && result.phase == TripPhase.CLOSED) {
                assertEquals(TripPhase.CLOSING, phase)
                assertEquals(TripEvent.FINISH_UNSETTLED, event)
            }
        }
        assertEquals(TripTransition.Accepted(TripPhase.CLOSING), TripLifecycle.next(TripPhase.ACTIVE, TripEvent.BEGIN_CLOSE, day, 14))
        assertTrue(TripLifecycle.next(TripPhase.CLOSING, TripEvent.FINISH_SETTLED, day, 1) is TripTransition.Refused)
        assertEquals(TripTransition.Accepted(TripPhase.CLOSED), TripLifecycle.next(TripPhase.CLOSING, TripEvent.FINISH_SETTLED, day, 0))
        assertTrue(TripLifecycle.next(TripPhase.ACTIVE, TripEvent.BEGIN_CLOSE, day, -1) is TripTransition.Refused)
    }
    @Test fun reopening_requires_reason_and_cannot_be_repeated_from_active() {
        assertTrue(TripLifecycle.next(TripPhase.CLOSED, TripEvent.REOPEN, day, 0, "   ") is TripTransition.Refused)
        assertTrue(TripLifecycle.next(TripPhase.CLOSED, TripEvent.REOPEN, day, 0, "x".repeat(501)) is TripTransition.Refused)
        assertEquals(TripTransition.Accepted(TripPhase.ACTIVE), TripLifecycle.next(TripPhase.CLOSED, TripEvent.REOPEN, day, 0, "Missing receipt"))
        assertTrue(TripLifecycle.next(TripPhase.ACTIVE, TripEvent.REOPEN, day, 0, "Missing receipt") is TripTransition.Refused)
    }
    @Test fun csv_escapes_comma_quotes_newline_and_keeps_minor_units() {
        val csv = LedgerExport.csv(listOf(row()))
        assertTrue(csv.startsWith("date,amount_minor,currency,category,merchant,cash_or_card,reimbursable,has_photo,settled\r\n"))
        assertTrue(csv.contains("2026-11-24,4500,USD,,\"Tea, cake and \"\"more\"\"\nSecond line\",,,false,false\r\n"))
        assertTrue(LedgerExport.csv(listOf(row().copy(merchant = "=1+1"))).contains(",'=1+1,"))
        assertEquals("2026-11-24,4500,USD,Food,Cafe,cash,true,true,true", LedgerExport.csv(listOf(row().copy(
            state = CaptureState.CONFIRMED, category = Category.Food, merchant = "Cafe", paymentMethod = PaymentMethod.CASH,
            reimbursable = true, photoPresent = true))).trim().lines().last())
    }
    @Test fun batch_requires_clear_saved_facts_and_an_integrity_flag_always_wins() {
        val row = row()
        assertTrue(DayReconciliation.ready(row))
        assertFalse(DayReconciliation.ready(row.copy(batchEligible = false)))
        assertFalse(DayReconciliation.ready(row.copy(state = CaptureState.EXTRACTING)))
        assertFalse(DayReconciliation.ready(row.copy(integrityIssues = listOf(IntegrityIssue.Duplicate("old")))))
        assertNotEquals(DayReconciliation.key(row), DayReconciliation.key(row.copy(amountMinor = 4600)))
        assertNotEquals(DayReconciliation.key(row), DayReconciliation.key(row.copy(currency = CurrencyCode.of("EUR"))))
    }
    @Test fun explicitly_unsettled_finished_row_does_not_count() {
        val row = row().copy(state = CaptureState.ARCHIVED, unsettled = true)
        assertFalse(row.countsTowardTotal)
        assertTrue(DayReconciliation.pending(row))
        assertTrue(LedgerExport.csv(listOf(row)).trim().endsWith(",false"))
    }
}
