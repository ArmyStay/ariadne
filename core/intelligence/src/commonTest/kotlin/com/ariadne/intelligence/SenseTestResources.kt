package com.ariadne.intelligence

import java.io.File

internal fun resolveFile(path: String): File {
    val candidates = listOf(
        File(path),
        File(path.removePrefix("core/intelligence/")),
        File("core/intelligence", path),
        File("..", path),
        File("../..", path),
    )
    return candidates.firstOrNull { it.exists() } ?: File(path)
}

internal fun loadSenseResources(): Pair<ByteArray, String> {
    val cl = SenseModelProvider::class.java.classLoader
    val weightsStream = cl?.getResourceAsStream("sense/weights.bin")
    val metaStream = cl?.getResourceAsStream("sense/meta.json")
    if (weightsStream != null && metaStream != null) {
        val weights = weightsStream.use { it.readBytes() }
        val meta = metaStream.use { it.reader().readText() }
        return Pair(weights, meta)
    }
    val weightsFile = resolveFile("core/intelligence/src/commonMain/resources/sense/weights.bin")
    val metaFile = resolveFile("core/intelligence/src/commonMain/resources/sense/meta.json")
    return Pair(weightsFile.readBytes(), metaFile.readText())
}
