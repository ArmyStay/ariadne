package com.ariadne.intelligence

import com.ariadne.model.Category
import com.ariadne.model.LocalDay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class ExpenseQueryParserTest {

    private val today = LocalDay.of(2026, 12, 7)

    @Test
    fun parsesTotalSpentOnFood() {
        val query = ExpenseQueryParser.parse("How much did I spend on food?", today)
        assertEquals(QueryIntent.TOTAL_SPENT, query.intent)
        assertEquals(Category.Food, query.category)
        assertEquals(QueryAggregation.SUM, query.aggregation)
    }

    @Test
    fun parsesLocationQuery() {
        val query = ExpenseQueryParser.parse("Show my expenses in Seoul.", today)
        assertEquals(QueryIntent.LOCATION_EXPENSES, query.intent)
        assertEquals("Seoul", query.location)
        assertEquals(QueryAggregation.LIST, query.aggregation)
    }

    @Test
    fun parsesBiggestPurchaseYesterday() {
        val query = ExpenseQueryParser.parse("What was my biggest purchase yesterday?", today)
        assertEquals(QueryIntent.BIGGEST_PURCHASE, query.intent)
        assertEquals(QueryAggregation.MAX, query.aggregation)
        assertEquals(QuerySort.AMOUNT_DESC, query.sortBy)
        assertNotNull(query.dateRange)
        assertEquals(today.minusDays(1), query.dateRange.first)
        assertEquals(today.minusDays(1), query.dateRange.second)
    }

    @Test
    fun parsesComparisonQuery() {
        val query = ExpenseQueryParser.parse("Compare today's spending with yesterday.", today)
        assertEquals(QueryIntent.COMPARE_DAYS, query.intent)
    }

    @Test
    fun parsesCategoryTransportExpenses() {
        val query = ExpenseQueryParser.parse("Show my transport expenses.", today)
        assertEquals(QueryIntent.LIST_EXPENSES, query.intent)
        assertEquals(Category.Transport, query.category)
    }
}
