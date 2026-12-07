package com.ariadne.intelligence

import com.ariadne.store.Store

/**
 * Factory and provider for Ariadne Sense intelligence engine.
 */
public object SenseModelProvider {

    private var cachedModel: QuantizedModel? = null

    /**
     * Optional provider for platform-loaded bundled weights and metadata.
     */
    public var defaultLoader: (() -> Pair<ByteArray, String>?)? = null

    public fun loadModel(weights: ByteArray? = null, metaJson: String? = null): QuantizedModel? {
        if (weights != null && metaJson != null) {
            return QuantizedModel.fromBytes(weights, metaJson).also { cachedModel = it }
        }
        cachedModel?.let { return it }

        val loaded = defaultLoader?.invoke()
        if (loaded != null) {
            return QuantizedModel.fromBytes(loaded.first, loaded.second).also { cachedModel = it }
        }
        return null
    }

    public fun createEngine(
        store: Store,
        weights: ByteArray? = null,
        metaJson: String? = null,
    ): AriadneIntelligence {
        val model = loadModel(weights, metaJson)
        val classifier = model?.let { LocalClassifier(it) }
        val personalizer = ExpensePersonalizer(store)
        return SenseIntelligenceEngine(
            classifier = classifier,
            personalizer = personalizer,
            store = store,
        )
    }
}
