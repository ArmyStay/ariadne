package com.ariadne.intelligence

import com.ariadne.model.LocalDay
import com.ariadne.store.Store

/**
 * Main implementation of [AriadneIntelligence] orchestrating offline ML classification,
 * local user personalization, natural language query parsing, and spending insights.
 */
public class SenseIntelligenceEngine(
    private val classifier: LocalClassifier? = null,
    private val personalizer: ExpensePersonalizer? = null,
    private val store: Store? = null,
    private val todayProvider: () -> LocalDay? = { null },
) : AriadneIntelligence {

    override suspend fun categorize(
        receiptText: String,
        merchant: String?,
    ): CategorySuggestion {
        if (!Feature.Sense) {
            return CategorySuggestion(
                category = null,
                confidence = 0f,
                alternatives = emptyList(),
                requiresConfirmation = true,
                source = SuggestionSource.NONE,
            )
        }

        // 1. Check local human corrections (highest priority)
        val correction = personalizer?.findCorrection(merchant)
        if (correction != null) {
            return CategorySuggestion(
                category = correction.category,
                confidence = 1.0f,
                alternatives = emptyList(),
                requiresConfirmation = false,
                source = SuggestionSource.PERSONAL_CORRECTION,
            )
        }

        // 2. Run on-device ML classifier
        if (classifier != null) {
            val suggestion = classifier.classify(receiptText, merchant)
            if (suggestion.category != null) {
                return suggestion
            }
        }

        return CategorySuggestion(
            category = null,
            confidence = 0f,
            alternatives = emptyList(),
            requiresConfirmation = true,
            source = SuggestionSource.NONE,
        )
    }

    override suspend fun interpretQuery(query: String): ExpenseQuery {
        if (!Feature.Sense) {
            return ExpenseQuery(
                rawQuery = query,
                intent = QueryIntent.UNKNOWN,
            )
        }
        return ExpenseQueryParser.parse(query, todayProvider())
    }

    override suspend fun generateInsights(tripId: String): List<ExpenseInsight> {
        if (!Feature.Sense || store == null) {
            return emptyList()
        }
        return ExpenseInsights.generate(tripId, store)
    }

    override suspend fun recordCorrection(merchant: String, correctedCategory: String) {
        if (!Feature.Sense || personalizer == null) return
        personalizer.recordCorrection(merchant, correctedCategory)
    }
}
