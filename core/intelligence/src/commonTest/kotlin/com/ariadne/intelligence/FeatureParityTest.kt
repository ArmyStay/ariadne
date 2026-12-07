package com.ariadne.intelligence

import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FeatureParityTest {

    @Test
    fun parityAcrossAll40Fixtures() {
        val root = File("core/intelligence/src/commonTest/resources/parity")
        val manifestFile = File(root, "parity_manifest.json")
        assertTrue(manifestFile.exists(), "parity_manifest.json must exist")

        val weightsBytes = File("core/intelligence/src/commonMain/resources/sense/weights.bin").readBytes()
        val metaJson = File("core/intelligence/src/commonMain/resources/sense/meta.json").readText()
        val model = QuantizedModel.fromBytes(weightsBytes, metaJson)

        val manifestText = manifestFile.readText()
        // Extract array of case objects
        val cases = parseManifestCases(manifestText)
        assertEquals(40, cases.size, "Must evaluate exactly 40 parity fixtures")

        for (c in cases) {
            val fixtureFile = File(root, c.fixture)
            assertTrue(fixtureFile.exists(), "Fixture ${c.fixture} must exist")
            val text = fixtureFile.readText()

            val buckets = FeatureExtractor.textToBuckets(text)
            assertEquals(c.bucketsCount, buckets.size, "Bucket count mismatch on ${c.fixture}")

            // 1. Exact Int32 score vector equality
            val kotlinScoreInt = model.scoreInt(buckets)
            assertEquals(c.scoreInt.size, kotlinScoreInt.size)
            for (i in c.scoreInt.indices) {
                assertEquals(
                    c.scoreInt[i],
                    kotlinScoreInt[i],
                    "Int32 score vector divergence on ${c.fixture} at class $i (${model.classes[i]})",
                )
            }

            // 2. Softmax probability equivalence within 1e-4
            val kotlinProbs = model.predictProbabilities(buckets)
            for (i in c.probabilities.indices) {
                val diff = abs(c.probabilities[i] - kotlinProbs[i])
                assertTrue(
                    diff < 1e-4,
                    "Softmax diff $diff >= 1e-4 on ${c.fixture} at class $i (${model.classes[i]})",
                )
            }
        }
    }

    private data class ManifestCase(
        val fixture: String,
        val bucketsCount: Int,
        val scoreInt: List<Int>,
        val probabilities: List<Float>,
        val predictedClass: String,
    )

    private fun parseManifestCases(json: String): List<ManifestCase> {
        val results = ArrayList<ManifestCase>()
        // Find each { ... } object in the array
        val blocks = json.split(Regex("""(?<=\}),\s*\{"""))
        for (rawBlock in blocks) {
            val block = rawBlock.trim().removePrefix("[").removeSuffix("]")
            val fixture = Regex(""""fixture":\s*"([^"]+)"""").find(block)?.groupValues?.get(1) ?: continue
            val count = Regex(""""buckets_count":\s*([0-9]+)""").find(block)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            val predicted = Regex(""""predicted_class":\s*"([^"]+)"""").find(block)?.groupValues?.get(1) ?: ""

            val scoreStr = Regex(""""score_int":\s*\[([^\]]+)\]""").find(block)?.groupValues?.get(1) ?: ""
            val scoreInt = scoreStr.split(",").mapNotNull { it.trim().toIntOrNull() }

            val probStr = Regex(""""probabilities":\s*\[([^\]]+)\]""").find(block)?.groupValues?.get(1) ?: ""
            val probs = probStr.split(",").mapNotNull { it.trim().toFloatOrNull() }

            results.add(
                ManifestCase(
                    fixture = fixture,
                    bucketsCount = count,
                    scoreInt = scoreInt,
                    probabilities = probs,
                    predictedClass = predicted,
                ),
            )
        }
        return results
    }
}
