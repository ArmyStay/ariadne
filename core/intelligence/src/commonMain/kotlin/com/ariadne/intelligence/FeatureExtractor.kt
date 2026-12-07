package com.ariadne.intelligence

/**
 * Feature extractor implementing single-source-of-truth parity specification for Ariadne Sense:
 * - Word tokens matching [a-z0-9]+
 * - Character 3-, 4-, and 5-grams over '_'-joined tokens
 * - 32-bit unsigned FNV-1a hash modulo 65,536 buckets
 */
public object FeatureExtractor {

    public const val NUM_BUCKETS: Int = 65536
    public const val CHAR_NGRAM_MIN: Int = 3
    public const val CHAR_NGRAM_MAX: Int = 5
    public const val SPEC_HASH: String = "e0a4f38b33d184a9"

    private val TOKEN_REGEX: Regex = Regex("[a-z0-9]+")

    public fun tokenize(text: String): List<String> {
        val normalized = TextNormalizer.normalize(text)
        if (normalized.isEmpty()) return emptyList()
        return TOKEN_REGEX.findAll(normalized).map { it.value }.toList()
    }

    public fun extractFeatures(text: String, merchant: String? = null): List<String> {
        val combined = if (merchant != null && merchant.isNotBlank()) "$merchant\n$text" else text
        val tokens = tokenize(combined)
        if (tokens.isEmpty()) return emptyList()

        val features = ArrayList<String>(tokens.size * 5)
        for (i in tokens.indices) {
            features.add("w:${tokens[i]}")
        }

        val joined = tokens.joinToString("_")
        val len = joined.length
        for (n in CHAR_NGRAM_MIN..CHAR_NGRAM_MAX) {
            if (len >= n) {
                for (i in 0..(len - n)) {
                    features.add("c:${joined.substring(i, i + n)}")
                }
            }
        }
        return features
    }

    public fun fnv1a32(bytes: ByteArray): Long {
        var h = 0x811C9DC5L
        for (b in bytes) {
            val byteVal = b.toLong() and 0xFFL
            h = (h xor byteVal) and 0xFFFFFFFFL
            h = (h * 0x01000193L) and 0xFFFFFFFFL
        }
        return h
    }

    public fun hashFeature(feature: String, numBuckets: Int = NUM_BUCKETS): Int {
        val h = fnv1a32(feature.encodeToByteArray())
        return (h % numBuckets).toInt()
    }

    public fun textToBuckets(text: String, merchant: String? = null, numBuckets: Int = NUM_BUCKETS): IntArray {
        val features = extractFeatures(text, merchant)
        val buckets = IntArray(features.size)
        for (i in features.indices) {
            buckets[i] = hashFeature(features[i], numBuckets)
        }
        return buckets
    }
}
