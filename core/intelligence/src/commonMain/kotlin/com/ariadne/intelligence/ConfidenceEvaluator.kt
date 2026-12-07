package com.ariadne.intelligence

/**
 * Evaluates prediction probabilities against calibrated cut points.
 */
public object ConfidenceEvaluator {

    public fun evaluate(
        classes: List<String>,
        probabilities: FloatArray,
        strongThreshold: Float = 0.75f,
        confirmThreshold: Float = 0.50f,
        abstainThreshold: Float = 0.50f,
    ): CategorySuggestion {
        if (classes.isEmpty() || probabilities.isEmpty() || classes.size != probabilities.size) {
            return CategorySuggestion(
                category = null,
                confidence = 0f,
                alternatives = emptyList(),
                requiresConfirmation = true,
                source = SuggestionSource.NONE,
            )
        }

        // Find top indices
        val indices = probabilities.indices.sortedByDescending { probabilities[it] }
        val topIdx = indices[0]
        val topConfidence = probabilities[topIdx]

        val alternatives = indices.drop(1).take(2).map { classes[it] }

        return when {
            topConfidence >= strongThreshold -> {
                CategorySuggestion(
                    category = classes[topIdx],
                    confidence = topConfidence,
                    alternatives = alternatives,
                    requiresConfirmation = false,
                    source = SuggestionSource.MODEL,
                )
            }
            topConfidence >= confirmThreshold -> {
                CategorySuggestion(
                    category = classes[topIdx],
                    confidence = topConfidence,
                    alternatives = alternatives,
                    requiresConfirmation = true,
                    source = SuggestionSource.MODEL,
                )
            }
            else -> {
                CategorySuggestion(
                    category = null,
                    confidence = topConfidence,
                    alternatives = alternatives,
                    requiresConfirmation = true,
                    source = SuggestionSource.MODEL,
                )
            }
        }
    }
}
