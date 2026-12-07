package com.ariadne.intelligence

/**
 * Quantized INT8 model for Ariadne Sense.
 *
 * Pinned specification:
 * - 65,536 buckets
 * - 8 classes
 * - Symmetric per-class INT8 weights
 * - Int32 dot-product accumulation
 * - Float scaling and Softmax conversion
 */
public class QuantizedModel(
    public val version: String,
    public val featureSpecHash: String,
    public val numClasses: Int,
    public val numBuckets: Int,
    public val classes: List<String>,
    public val scales: FloatArray,
    public val zeroPoints: IntArray,
    public val biasInts: IntArray,
    public val strongThreshold: Float,
    public val confirmThreshold: Float,
    public val abstainThreshold: Float,
    private val weights: ByteArray,
) {

    init {
        require(version == VERSION) { "Model version mismatch: expected $VERSION, got $version" }
        require(featureSpecHash == FeatureExtractor.SPEC_HASH) {
            "Feature spec hash mismatch: expected ${FeatureExtractor.SPEC_HASH}, got $featureSpecHash"
        }
        require(numClasses == classes.size) { "Classes size mismatch" }
        require(weights.size == numClasses * numBuckets) {
            "Weights size mismatch: expected ${numClasses * numBuckets}, got ${weights.size}"
        }
    }

    /**
     * Compute exact integer score vector for the given feature buckets.
     * Formula: Score_int[c] = bias_int[c] + sum_i (weight_int8[c, b_i] - zp[c])
     */
    public fun scoreInt(buckets: IntArray): IntArray {
        val result = IntArray(numClasses)
        for (c in 0 until numClasses) {
            var acc = biasInts[c]
            val rowOffset = c * numBuckets
            val zp = zeroPoints[c]
            for (i in buckets.indices) {
                val b = buckets[i]
                val w = weights[rowOffset + b].toInt()
                acc += (w - zp)
            }
            result[c] = acc
        }
        return result
    }

    /**
     * Compute float probabilities using integer accumulation followed by float scaling and softmax.
     */
    public fun predictProbabilities(buckets: IntArray): FloatArray {
        val rawScores = scoreInt(buckets)
        val floatScores = FloatArray(numClasses)
        var maxScore = Float.NEGATIVE_INFINITY

        for (c in 0 until numClasses) {
            val score = rawScores[c] * scales[c]
            floatScores[c] = score
            if (score > maxScore) {
                maxScore = score
            }
        }

        // Softmax with numerical stability
        var sumExp = 0.0
        val exps = DoubleArray(numClasses)
        for (c in 0 until numClasses) {
            val e = kotlin.math.exp((floatScores[c] - maxScore).toDouble())
            exps[c] = e
            sumExp += e
        }

        val probs = FloatArray(numClasses)
        if (sumExp > 0.0) {
            for (c in 0 until numClasses) {
                probs[c] = (exps[c] / sumExp).toFloat()
            }
        }
        return probs
    }

    public companion object {
        public const val VERSION: String = "1.0.0"

        public fun fromBytes(weightsBytes: ByteArray, metaJson: String): QuantizedModel {
            val meta = parseMeta(metaJson)
            return QuantizedModel(
                version = meta.version,
                featureSpecHash = meta.featureSpecHash,
                numClasses = meta.numClasses,
                numBuckets = meta.numBuckets,
                classes = meta.classes,
                scales = meta.scales,
                zeroPoints = meta.zeroPoints,
                biasInts = meta.biasInts,
                strongThreshold = meta.strongThreshold,
                confirmThreshold = meta.confirmThreshold,
                abstainThreshold = meta.abstainThreshold,
                weights = weightsBytes,
            )
        }

        private fun parseMeta(json: String): ParsedMeta {
            val version = extractString(json, "version") ?: VERSION
            val specHash = extractString(json, "feature_spec_hash") ?: FeatureExtractor.SPEC_HASH
            val numClasses = extractInt(json, "num_classes") ?: 8
            val numBuckets = extractInt(json, "num_buckets") ?: 65536
            val classes = extractStringList(json, "classes")
            val scales = extractFloatList(json, "scales").toFloatArray()
            val zeroPoints = extractIntList(json, "zero_points").toIntArray()
            val biasInts = extractIntList(json, "bias_ints").toIntArray()

            val strongThreshold = extractNestedFloat(json, "thresholds", "strong") ?: 0.75f
            val confirmThreshold = extractNestedFloat(json, "thresholds", "confirm") ?: 0.50f
            val abstainThreshold = extractNestedFloat(json, "thresholds", "abstain") ?: 0.50f

            return ParsedMeta(
                version = version,
                featureSpecHash = specHash,
                numClasses = numClasses,
                numBuckets = numBuckets,
                classes = classes,
                scales = scales,
                zeroPoints = zeroPoints,
                biasInts = biasInts,
                strongThreshold = strongThreshold,
                confirmThreshold = confirmThreshold,
                abstainThreshold = abstainThreshold,
            )
        }

        private fun extractString(json: String, key: String): String? {
            val regex = Regex("\"$key\"\\s*:\\s*\"([^\"]+)\"")
            return regex.find(json)?.groupValues?.get(1)
        }

        private fun extractInt(json: String, key: String): Int? {
            val regex = Regex("\"$key\"\\s*:\\s*([0-9-]+)")
            return regex.find(json)?.groupValues?.get(1)?.toIntOrNull()
        }

        private fun extractNestedFloat(json: String, parentKey: String, key: String): Float? {
            val parentRegex = Regex("\"$parentKey\"\\s*:\\s*\\{([^}]+)\\}")
            val parent = parentRegex.find(json)?.groupValues?.get(1) ?: return null
            val regex = Regex("\"$key\"\\s*:\\s*([0-9.-]+)")
            return regex.find(parent)?.groupValues?.get(1)?.toFloatOrNull()
        }

        private fun extractStringList(json: String, key: String): List<String> {
            val regex = Regex("\"$key\"\\s*:\\s*\\[([^\\]]+)\\]")
            val arrayContent = regex.find(json)?.groupValues?.get(1) ?: return emptyList()
            return Regex("\"([^\"]+)\"").findAll(arrayContent).map { it.groupValues[1] }.toList()
        }

        private fun extractFloatList(json: String, key: String): List<Float> {
            val regex = Regex("\"$key\"\\s*:\\s*\\[([^\\]]+)\\]")
            val arrayContent = regex.find(json)?.groupValues?.get(1) ?: return emptyList()
            return arrayContent.split(",").mapNotNull { it.trim().toFloatOrNull() }
        }

        private fun extractIntList(json: String, key: String): List<Int> {
            val regex = Regex("\"$key\"\\s*:\\s*\\[([^\\]]+)\\]")
            val arrayContent = regex.find(json)?.groupValues?.get(1) ?: return emptyList()
            return arrayContent.split(",").mapNotNull { it.trim().toIntOrNull() }
        }
    }

    private data class ParsedMeta(
        val version: String,
        val featureSpecHash: String,
        val numClasses: Int,
        val numBuckets: Int,
        val classes: List<String>,
        val scales: FloatArray,
        val zeroPoints: IntArray,
        val biasInts: IntArray,
        val strongThreshold: Float,
        val confirmThreshold: Float,
        val abstainThreshold: Float,
    )
}
