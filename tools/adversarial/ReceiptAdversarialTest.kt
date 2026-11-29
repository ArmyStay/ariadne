package com.ariadne.audit

import com.ariadne.extract.*
import com.ariadne.model.CurrencyCode
import kotlin.test.*

class ReceiptAdversarialTest {
    private val parser = ReceiptParser(CurrencyCode.of("INR"))

    @Test fun permanent_bad_total_fixtures_stay_blank() {
        for (name in listOf("adversarial-malformed-total.txt", "adversarial-negative-total.txt", "adversarial-18-digit-total.txt")) {
            val lines = java.io.File("core/extract/src/commonTest/resources/fixtures/text/$name").readLines()
            assertNull(parser.parse(lines).amountMinorOrNull, name)
        }
    }

    @Test fun ambiguous_or_signed_amounts_are_not_invented() {
        for (raw in listOf("1.2.3", "-12.50", "−12.50", "(12.50)", "1,,250", "1..50", "12.50-", "12.50.00")) {
            assertNull(parser.parse(listOf("TOTAL $raw")).amountMinorOrNull, raw)
        }
    }

    @Test fun oversize_text_is_rejected_without_echoing_it() {
        for (lines in listOf(listOf("9".repeat(1024 * 1024)), List(10_000) { "TOTAL 100.00" })) {
            val start = System.nanoTime()
            val outcome = parser.parse(lines)
            assertTrue(outcome is ExtractionOutcome.Failed, "oversized OCR must fail closed")
            assertTrue(System.nanoTime() - start < 2_000_000_000L, "parser exceeded two seconds")
        }
    }

    @Test fun hostile_corpus_terminates_and_never_overflows() {
        val cases = listOf("", "TOTAL 0", "TOTAL 123456789012345678", "TOTAL ,,", "\u0000",
            "\u202eTOTAL 12.50\u202c", "🧾💰", "אוכל", "a".repeat(4000), "1,".repeat(2000))
        for (text in cases) {
            val start = System.nanoTime()
            val result = parser.parse(listOf(text))
            assertTrue(System.nanoTime() - start < 2_000_000_000L)
            result.amountMinorOrNull?.let { assertTrue(it in 0..999_999_999_999L) }
        }
    }
}
