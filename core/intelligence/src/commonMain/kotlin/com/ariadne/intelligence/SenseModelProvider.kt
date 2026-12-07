package com.ariadne.intelligence

import com.ariadne.store.Store

/**
 * Factory and provider for Ariadne Sense intelligence engine.
 */
public object SenseModelProvider {

    private var cachedModel: QuantizedModel? = null

    public fun loadModel(weights: ByteArray? = null, metaJson: String? = null): QuantizedModel? {
        if (weights != null && metaJson != null) {
            return QuantizedModel.fromBytes(weights, metaJson).also { cachedModel = it }
        }
        cachedModel?.let { return it }

        return runCatching {
            val weightsBytes = QuantizedModel::class.java.getResourceAsStream("/sense/weights.bin")?.readBytes()
            val metaStr = QuantizedModel::class.java.getResourceAsStream("/sense/meta.json")?.bufferedReader()?.readText()
            if (weightsBytes != null && metaStr != null) {
                QuantizedModel.fromBytes(weightsBytes, metaStr).also { cachedModel = it }
            } else null
        }.getOrNull()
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
