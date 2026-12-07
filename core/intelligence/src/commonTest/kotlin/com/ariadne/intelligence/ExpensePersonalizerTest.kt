package com.ariadne.intelligence

import com.ariadne.store.InMemoryStore
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ExpensePersonalizerTest {

    @Test
    fun personalCorrectionOverridesModel() = runBlocking {
        val weights = File("core/intelligence/src/commonMain/resources/sense/weights.bin").readBytes()
        val meta = File("core/intelligence/src/commonMain/resources/sense/meta.json").readText()
        val model = QuantizedModel.fromBytes(weights, meta)
        val classifier = LocalClassifier(model)

        val store = InMemoryStore()
        val personalizer = ExpensePersonalizer(store) { 1_000_000L }
        val engine = SenseIntelligenceEngine(classifier, personalizer, store)

        val receiptText = "Cafe Coffee Day\nCappuccino 3.50\nTotal 3.50 EUR"
        val merchant = "Cafe Coffee Day"

        // Before correction: model predicts Food
        val before = engine.categorize(receiptText, merchant)
        assertEquals("Food", before.category)
        assertEquals(SuggestionSource.MODEL, before.source)

        // User records a correction: Shopping
        engine.recordCorrection(merchant, "Shopping")

        // After correction: personalizer overrides model with Shopping
        val after = engine.categorize(receiptText, merchant)
        assertEquals("Shopping", after.category)
        assertEquals(1.0f, after.confidence)
        assertFalse(after.requiresConfirmation)
        assertEquals(SuggestionSource.PERSONAL_CORRECTION, after.source)

        // Different merchant is untouched and uses model
        val other = engine.categorize("Starbucks\nLatte 4.00", "Starbucks")
        assertEquals("Food", other.category)
        assertEquals(SuggestionSource.MODEL, other.source)
    }

    @Test
    fun deletionOfCorrectionRestoresModel() = runBlocking {
        val weights = File("core/intelligence/src/commonMain/resources/sense/weights.bin").readBytes()
        val meta = File("core/intelligence/src/commonMain/resources/sense/meta.json").readText()
        val model = QuantizedModel.fromBytes(weights, meta)
        val classifier = LocalClassifier(model)

        val store = InMemoryStore()
        val personalizer = ExpensePersonalizer(store)
        val engine = SenseIntelligenceEngine(classifier, personalizer, store)

        personalizer.recordCorrection("Uber", "Other")
        assertNotNull(personalizer.findCorrection("Uber"))

        personalizer.deleteCorrection("Uber")
        assertNull(personalizer.findCorrection("Uber"))

        val suggestion = engine.categorize("Uber Ride Fare 25.00", "Uber")
        assertEquals("Transport", suggestion.category)
        assertEquals(SuggestionSource.MODEL, suggestion.source)
    }
}
