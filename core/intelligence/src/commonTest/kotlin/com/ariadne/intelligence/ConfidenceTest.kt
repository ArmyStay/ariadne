package com.ariadne.intelligence

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ConfidenceTest {

    private fun loadTestClassifier(): LocalClassifier {
        val weights = File("core/intelligence/src/commonMain/resources/sense/weights.bin").readBytes()
        val meta = File("core/intelligence/src/commonMain/resources/sense/meta.json").readText()
        val model = QuantizedModel.fromBytes(weights, meta)
        return LocalClassifier(model)
    }

    @Test
    fun strongConfidenceDoesNotRequireConfirmation() {
        val classifier = loadTestClassifier()
        val text = "McDonald's Fast Food\nBig Mac Meal 8.99\nLarge Fries 2.99\nDiet Coke 1.99\nTotal 13.97"
        val suggestion = classifier.classify(text, merchant = "McDonald's")
        assertEquals("Food", suggestion.category)
        assertTrue(suggestion.confidence >= 0.75f)
        assertFalse(suggestion.requiresConfirmation)
    }

    @Test
    fun emptyReceiptAbstainsSafely() {
        val classifier = loadTestClassifier()
        val suggestion = classifier.classify("", merchant = null)
        assertNull(suggestion.category)
        assertEquals(0f, suggestion.confidence)
        assertTrue(suggestion.requiresConfirmation)
    }

    @Test
    fun whitespaceOnlyAbstainsSafely() {
        val classifier = loadTestClassifier()
        val suggestion = classifier.classify("   \n\t   ", merchant = "   ")
        assertNull(suggestion.category)
        assertEquals(0f, suggestion.confidence)
        assertTrue(suggestion.requiresConfirmation)
    }

    @Test
    fun randomNoiseYieldsLowConfidenceOrAbstain() {
        val classifier = loadTestClassifier()
        val suggestion = classifier.classify("xyz 12345 67890 !@#", merchant = null)
        assertTrue(suggestion.confidence < 0.75f)
        assertTrue(suggestion.requiresConfirmation)
    }
}
