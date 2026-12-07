package com.ariadne.intelligence

import com.ariadne.model.Category
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ClassifierTest {

    private fun loadTestClassifier(): LocalClassifier {
        val weights = File("core/intelligence/src/commonMain/resources/sense/weights.bin").readBytes()
        val meta = File("core/intelligence/src/commonMain/resources/sense/meta.json").readText()
        val model = QuantizedModel.fromBytes(weights, meta)
        return LocalClassifier(model)
    }

    @Test
    fun classifiesFoodReceipt() {
        val classifier = loadTestClassifier()
        val text = "Blue Bottle Coffee\nEspresso 4.50\nCroissant 3.75\nTotal 8.25 USD"
        val suggestion = classifier.classify(text, merchant = "Blue Bottle Coffee")
        assertEquals("Food", suggestion.category)
        assertEquals(Category.Food, suggestion.modelCategory)
        assertTrue(suggestion.confidence >= 0.70f)
    }

    @Test
    fun classifiesTransportReceipt() {
        val classifier = loadTestClassifier()
        val text = "Uber Trip Fare\nAirport to Central Hotel\nDistance: 18 km\nTotal EUR 32.50"
        val suggestion = classifier.classify(text, merchant = "Uber")
        assertEquals("Transport", suggestion.category)
        assertEquals(Category.Transport, suggestion.modelCategory)
        assertTrue(suggestion.confidence >= 0.70f)
    }

    @Test
    fun classifiesAccommodationReceipt() {
        val classifier = loadTestClassifier()
        val text = "Marriott Hotel & Resorts\nRoom 408 2 Nights\nTourist Lodging Tax 12.00\nTotal 280.00 EUR"
        val suggestion = classifier.classify(text, merchant = "Marriott Hotel")
        assertEquals("Accommodation", suggestion.category)
        assertEquals(Category.Lodging, suggestion.modelCategory)
        assertTrue(suggestion.confidence >= 0.70f)
    }

    @Test
    fun classifiesShoppingReceipt() {
        val classifier = loadTestClassifier()
        val text = "Zara Flagship Store\nSlim Fit Jeans 49.95\nCotton T-Shirt 19.95\nTotal 69.90 EUR"
        val suggestion = classifier.classify(text, merchant = "Zara")
        assertEquals("Shopping", suggestion.category)
        assertEquals(Category.Shopping, suggestion.modelCategory)
        assertTrue(suggestion.confidence >= 0.70f)
    }

    @Test
    fun classifiesGroceriesReceipt() {
        val classifier = loadTestClassifier()
        val text = "Carrefour Express\nMineral Water 1.5L 0.85\nBaguette 1.10\nYoghurt 1.20\nTotal 3.15 EUR"
        val suggestion = classifier.classify(text, merchant = "Carrefour Express")
        assertEquals("Groceries", suggestion.category)
        assertNotNull(suggestion.modelCategory)
    }

    @Test
    fun classifiesActivitiesReceipt() {
        val classifier = loadTestClassifier()
        val text = "Musée du Louvre\nBillet d'entrée Adulte Exposition\nTotal 17.00 EUR"
        val suggestion = classifier.classify(text, merchant = "Musée du Louvre")
        assertEquals("Activities", suggestion.category)
        assertEquals(Category.Tickets, suggestion.modelCategory)
    }

    @Test
    fun classifiesHealthReceipt() {
        val classifier = loadTestClassifier()
        val text = "Boots Pharmacy\nParacetamol 500mg 2.49\nBandages sterile 4.50\nTotal 6.99 GBP"
        val suggestion = classifier.classify(text, merchant = "Boots Pharmacy")
        assertEquals("Health", suggestion.category)
    }

    @Test
    fun classifiesOtherReceipt() {
        val classifier = loadTestClassifier()
        val text = "Currency Exchange Global FX\nCommission Fee 5.00 EUR\nTotal 5.00 EUR"
        val suggestion = classifier.classify(text, merchant = "Currency Exchange Global FX")
        assertEquals("Other", suggestion.category)
        assertEquals(Category.Other, suggestion.modelCategory)
    }
}
