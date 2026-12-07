package com.ariadne.intelligence

/**
 * On-device classifier for receipt text and merchant categorization.
 */
public class LocalClassifier(
    private val model: QuantizedModel,
) {

    public fun classify(receiptText: String, merchant: String? = null): CategorySuggestion {
        val buckets = FeatureExtractor.textToBuckets(receiptText, merchant, model.numBuckets)
        if (buckets.isEmpty()) {
            return CategorySuggestion(
                category = null,
                confidence = 0f,
                alternatives = emptyList(),
                requiresConfirmation = true,
                source = SuggestionSource.NONE,
            )
        }

        val probabilities = model.predictProbabilities(buckets)
        return ConfidenceEvaluator.evaluate(
            classes = model.classes,
            probabilities = probabilities,
            strongThreshold = model.strongThreshold,
            confirmThreshold = model.confirmThreshold,
            abstainThreshold = model.abstainThreshold,
        )
    }

    public fun scoreInt(receiptText: String, merchant: String? = null): IntArray {
        val buckets = FeatureExtractor.textToBuckets(receiptText, merchant, model.numBuckets)
        return model.scoreInt(buckets)
    }

    public fun predictProbabilities(receiptText: String, merchant: String? = null): FloatArray {
        val buckets = FeatureExtractor.textToBuckets(receiptText, merchant, model.numBuckets)
        return model.predictProbabilities(buckets)
    }
}
