package com.ariadne.intelligence

import com.ariadne.model.Category
import com.ariadne.model.LocalDay

/**
 * Deterministic offline intent parser for natural-language expense queries.
 */
public object ExpenseQueryParser {

    private val LOCATION_PATTERN = Regex("""\bin\s+([A-Za-z\u00C0-\u024F]+)\b""", RegexOption.IGNORE_CASE)

    public fun parse(query: String, today: LocalDay? = null): ExpenseQuery {
        val lower = query.lowercase().trim()

        // 1. Category extraction
        val category = detectCategory(lower)

        // 2. Location extraction
        val location = LOCATION_PATTERN.find(lower)?.groupValues?.get(1)?.replaceFirstChar { it.uppercaseChar() }

        // 3. Date range extraction
        val dateRange = detectDateRange(lower, today)

        // 4. Intent & Aggregation extraction
        val (intent, aggregation, sort) = detectIntent(lower)

        return ExpenseQuery(
            rawQuery = query,
            intent = intent,
            category = category,
            dateRange = dateRange,
            location = location,
            aggregation = aggregation,
            sortBy = sort,
        )
    }

    private fun detectCategory(lower: String): Category? = when {
        containsAny(lower, "food", "dining", "restaurant", "cafe", "coffee", "lunch", "dinner", "breakfast", "meal", "eat") ->
            Category.Food
        containsAny(lower, "transport", "transit", "taxi", "uber", "lyft", "grab", "train", "metro", "subway", "bus", "flight", "fare") ->
            Category.Transport
        containsAny(lower, "hotel", "lodging", "accommodation", "hostel", "airbnb", "resort", "room") ->
            Category.Lodging
        containsAny(lower, "shopping", "clothes", "shoes", "souvenir", "mall", "store", "bought") ->
            Category.Shopping
        containsAny(lower, "groceries", "supermarket", "grocery", "produce", "market") ->
            Category.Food
        containsAny(lower, "activities", "activity", "museum", "ticket", "tickets", "tour", "admission", "concert", "entertainment") ->
            Category.Tickets
        containsAny(lower, "pharmacy", "medicine", "doctor", "health", "clinic") ->
            Category.Other
        else -> null
    }

    private fun detectDateRange(lower: String, today: LocalDay?): Pair<LocalDay?, LocalDay?>? {
        if (today == null) return null
        return when {
            containsAny(lower, "today") -> Pair(today, today)
            containsAny(lower, "yesterday") -> Pair(today.minusDays(1), today.minusDays(1))
            containsAny(lower, "last 3 days", "past 3 days") -> Pair(today.minusDays(2), today)
            containsAny(lower, "this week", "past 7 days") -> Pair(today.minusDays(6), today)
            else -> null
        }
    }

    private fun detectIntent(lower: String): Triple<QueryIntent, QueryAggregation, QuerySort> = when {
        containsAny(lower, "biggest", "highest", "most expensive", "largest", "maximum", "max") ->
            Triple(QueryIntent.BIGGEST_PURCHASE, QueryAggregation.MAX, QuerySort.AMOUNT_DESC)

        containsAny(lower, "how much", "total", "spent", "sum of", "total spent") ->
            Triple(QueryIntent.TOTAL_SPENT, QueryAggregation.SUM, QuerySort.DATE_DESC)

        containsAny(lower, "compare", "vs", "versus", "comparison") ->
            Triple(QueryIntent.COMPARE_DAYS, QueryAggregation.LIST, QuerySort.DATE_DESC)

        containsAny(lower, "breakdown", "distribution", "by category", "categories") ->
            Triple(QueryIntent.CATEGORY_BREAKDOWN, QueryAggregation.LIST, QuerySort.AMOUNT_DESC)

        containsAny(lower, "in ") && !containsAny(lower, "how much", "total") ->
            Triple(QueryIntent.LOCATION_EXPENSES, QueryAggregation.LIST, QuerySort.DATE_DESC)

        containsAny(lower, "show", "list", "find", "all", "what", "expenses") ->
            Triple(QueryIntent.LIST_EXPENSES, QueryAggregation.LIST, QuerySort.DATE_DESC)

        else ->
            Triple(QueryIntent.UNKNOWN, QueryAggregation.LIST, QuerySort.DATE_DESC)
    }

    private fun containsAny(text: String, vararg targets: String): Boolean {
        for (target in targets) {
            if (text.contains(target)) return true
        }
        return false
    }
}
