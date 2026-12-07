package com.ariadne.intelligence

import com.ariadne.model.Category
import com.ariadne.model.CurrencyCode
import com.ariadne.model.LocalDay

public data class CategorySuggestion(
    public val category: String?,
    public val confidence: Float,
    public val alternatives: List<String> = emptyList(),
    public val requiresConfirmation: Boolean = true,
    public val source: SuggestionSource = SuggestionSource.MODEL,
)

public enum class SuggestionSource {
    PERSONAL_CORRECTION,
    MERCHANT_MEMORY,
    MODEL,
    NONE,
}

public val CategorySuggestion.modelCategory: Category?
    get() = when (category?.lowercase()?.trim()) {
        "food" -> Category.Food
        "transport" -> Category.Transport
        "lodging", "accommodation" -> Category.Lodging
        "shopping" -> Category.Shopping
        "groceries" -> Category.Food
        "activities", "tickets", "entertainment" -> Category.Tickets
        "health" -> Category.Other
        "other" -> Category.Other
        else -> null
    }

public data class ExpenseQuery(
    public val rawQuery: String,
    public val intent: QueryIntent,
    public val category: Category? = null,
    public val dateRange: Pair<LocalDay?, LocalDay?>? = null,
    public val location: String? = null,
    public val aggregation: QueryAggregation = QueryAggregation.LIST,
    public val sortBy: QuerySort = QuerySort.DATE_DESC,
)

public enum class QueryIntent {
    TOTAL_SPENT,
    LIST_EXPENSES,
    BIGGEST_PURCHASE,
    COMPARE_DAYS,
    CATEGORY_BREAKDOWN,
    LOCATION_EXPENSES,
    UNKNOWN,
}

public enum class QueryAggregation {
    SUM,
    MAX,
    COUNT,
    LIST,
    AVERAGE,
}

public enum class QuerySort {
    AMOUNT_DESC,
    AMOUNT_ASC,
    DATE_DESC,
    DATE_ASC,
}

public data class ExpenseInsight(
    public val id: String,
    public val title: String,
    public val detail: String,
    public val kind: InsightKind,
    public val metricMinor: Long? = null,
    public val currency: CurrencyCode? = null,
)

public enum class InsightKind {
    TOP_CATEGORY,
    DAILY_PACE,
    LARGEST_EXPENSE,
    UNUSUAL_SPENDING,
    TRIP_PACING,
}

public interface AriadneIntelligence {
    public suspend fun categorize(
        receiptText: String,
        merchant: String? = null,
    ): CategorySuggestion

    public suspend fun interpretQuery(
        query: String,
    ): ExpenseQuery

    public suspend fun generateInsights(
        tripId: String,
    ): List<ExpenseInsight>

    public suspend fun recordCorrection(
        merchant: String,
        correctedCategory: String,
    )
}
