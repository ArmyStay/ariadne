package com.ariadne.app

/**
 * The five receipt sketches from a week in Poland.
 *
 * A fresh install with no camera permission, no network and no photos of its
 * own still has to reach the payoff inside thirty seconds — acceptance
 * criterion 7 and the judge's whole demo. Each entry is a drawn sketch rather
 * than a bundled bitmap: it compiles into every target, keeps the Wasm payload
 * small, and cannot be mistaken for a real receipt.
 */
public data class DemoEntry(
    val merchant: String,
    val amountMinor: Long,
    val currency: String,
    val sketch: Sketch,
    val confidence: Double,
    val note: String? = null,
    /**
     * What it was, for the demo only. In the real app nothing is categorised for
     * you: a category is a claim the traveller makes, so the seed says so out loud
     * here rather than letting the OCR appear to know.
     */
    val category: com.ariadne.model.Category? = null,
)

public enum class Sketch {
    COFFEE_CUP,
    SHOE,
    MARKET_BAG,
    PIEROGI_PLATE,
    MUSEUM_TICKET,
}

public object DemoRoll {
    public val entries: List<DemoEntry> = listOf(
        DemoEntry("Old Town Cafe", 1_800, "PLN", Sketch.COFFEE_CUP, 0.92, category = com.ariadne.model.Category.Food),
        DemoEntry("Market Shoe Shop", 26_900, "PLN", Sketch.SHOE, 0.88, category = com.ariadne.model.Category.Shopping),
        DemoEntry(
            "Market Kiosk", 2_500, "PLN", Sketch.MARKET_BAG, 0.41,
            note = "price read, merchant unsure",
            category = com.ariadne.model.Category.Shopping,
        ),
        DemoEntry(
            "Pierogi Stand", 4_500, "PLN", Sketch.PIEROGI_PLATE, 0.0,
            note = "extraction failed — type it",
            category = com.ariadne.model.Category.Food,
        ),
        DemoEntry("City Museum", 6_000, "PLN", Sketch.MUSEUM_TICKET, 0.94, category = com.ariadne.model.Category.Entertainment),
    )
}
