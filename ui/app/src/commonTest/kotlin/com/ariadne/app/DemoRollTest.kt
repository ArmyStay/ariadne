package com.ariadne.app

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DemoRollTest {
    @Test
    fun seeded_receipts_have_photos_and_span_three_days() {
        val entries = DemoRoll.entries

        assertEquals(5, entries.size)
        assertTrue(entries.all { it.receiptPhoto != null })
        assertEquals(setOf(0, 1, 2), entries.map { it.dayOffset }.toSet())
        assertEquals(4, entries.count { it.confirmed })
        assertNotNull(entries.single { it.merchant == "City Museum" }.receiptPhoto)
    }
}
