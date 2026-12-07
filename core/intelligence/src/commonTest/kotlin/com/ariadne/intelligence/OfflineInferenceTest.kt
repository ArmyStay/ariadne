package com.ariadne.intelligence

import com.ariadne.model.Capture
import com.ariadne.model.CaptureIntegrity
import com.ariadne.model.CaptureState
import com.ariadne.model.Category
import com.ariadne.model.CurrencyCode
import com.ariadne.model.LocalDay
import com.ariadne.model.Trip
import com.ariadne.model.TripPhase
import com.ariadne.store.InMemoryStore
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.system.measureNanoTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OfflineInferenceTest {

    private fun loadTestModel(): QuantizedModel {
        val weights = File("core/intelligence/src/commonMain/resources/sense/weights.bin").readBytes()
        val meta = File("core/intelligence/src/commonMain/resources/sense/meta.json").readText()
        return QuantizedModel.fromBytes(weights, meta)
    }

    @Test
    fun warmInferenceRunsUnder50Milliseconds() {
        val model = loadTestModel()
        val classifier = LocalClassifier(model)
        val text = "Tokyo Metro Shinjuku Ticket\n1-Day Pass 800 JPY\nTotal 800 JPY"

        // Warmup
        repeat(5) {
            classifier.classify(text, "Tokyo Metro")
        }

        // Measure warm inference over 20 runs
        val runs = 20
        val totalNanos = measureNanoTime {
            repeat(runs) {
                val res = classifier.classify(text, "Tokyo Metro")
                assertEquals("Transport", res.category)
            }
        }

        val avgMillis = (totalNanos / runs) / 1_000_000.0
        println("Warm inference average latency: $avgMillis ms")
        assertTrue(avgMillis < 50.0, "Warm inference latency ($avgMillis ms) must be under 50 ms")
    }

    @Test
    fun featureFlagDisablesIntelligenceCompletely() = runBlocking {
        val model = loadTestModel()
        val classifier = LocalClassifier(model)
        val store = InMemoryStore()
        val engine = SenseIntelligenceEngine(classifier, ExpensePersonalizer(store), store)

        // Turn Feature.Sense off
        Feature.Sense = false
        try {
            val suggestion = engine.categorize("Starbucks Coffee 5.00", "Starbucks")
            assertNull(suggestion.category)
            assertEquals(SuggestionSource.NONE, suggestion.source)

            val query = engine.interpretQuery("How much did I spend on food?")
            assertEquals(QueryIntent.UNKNOWN, query.intent)

            val insights = engine.generateInsights("any-trip")
            assertTrue(insights.isEmpty())
        } finally {
            Feature.Sense = true // Reset
        }
    }

    @Test
    fun insightsAdhereStrictlyToSufficiencyPredicate() = runBlocking {
        val store = InMemoryStore()
        val trip = Trip(
            id = "trip-test",
            name = "Japan Trip",
            startDate = LocalDay.of(2026, 12, 1),
            endDate = LocalDay.of(2026, 12, 10),
            baseCurrency = CurrencyCode.of("JPY"),
            homeCurrency = CurrencyCode.of("USD"),
            phase = TripPhase.ACTIVE,
        )
        store.createTrip(trip)

        // With 0 captures: empty
        var insights = ExpenseInsights.generate(trip.id, store)
        assertTrue(insights.isEmpty(), "Must be empty with no captures")

        // Insert only 3 captures across 2 days (< 5 captures, < 3 days)
        val cap1 = Capture("c1", trip.id, LocalDay.of(2026, 12, 1), "p1", 1000L, CaptureState.CONFIRMED, 1000L, CurrencyCode.of("JPY"), "Cafe", category = Category.Food)
        val cap2 = Capture("c2", trip.id, LocalDay.of(2026, 12, 1), "p2", 2000L, CaptureState.CONFIRMED, 2000L, CurrencyCode.of("JPY"), "Metro", category = Category.Transport)
        val cap3 = Capture("c3", trip.id, LocalDay.of(2026, 12, 2), "p3", 3000L, CaptureState.CONFIRMED, 5000L, CurrencyCode.of("JPY"), "Hotel", category = Category.Lodging)
        store.insert(cap1)
        store.insert(cap2)
        store.insert(cap3)

        insights = ExpenseInsights.generate(trip.id, store)
        assertTrue(insights.isEmpty(), "Must be empty when sufficiency predicate is not met (< 5 captures)")

        // Add 2 more captures across day 3 (now 5 captures across 3 distinct days)
        val cap4 = Capture("c4", trip.id, LocalDay.of(2026, 12, 3), "p4", 4000L, CaptureState.CONFIRMED, 1500L, CurrencyCode.of("JPY"), "Museum", category = Category.Tickets)
        val cap5 = Capture("c5", trip.id, LocalDay.of(2026, 12, 3), "p5", 5000L, CaptureState.CONFIRMED, 3000L, CurrencyCode.of("JPY"), "Dinner", category = Category.Food)
        store.insert(cap4)
        store.insert(cap5)

        insights = ExpenseInsights.generate(trip.id, store)
        assertFalse(insights.isEmpty(), "Insights must be emitted once sufficiency predicate (>= 5 captures, >= 3 days) is met")
        assertTrue(insights.any { it.kind == InsightKind.TOP_CATEGORY })
        assertTrue(insights.any { it.kind == InsightKind.LARGEST_EXPENSE })
        assertTrue(insights.any { it.kind == InsightKind.DAILY_PACE })
    }
}
