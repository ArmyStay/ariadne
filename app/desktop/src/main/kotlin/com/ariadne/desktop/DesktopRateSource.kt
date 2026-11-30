package com.ariadne.desktop

import com.ariadne.fx.Frankfurter
import com.ariadne.fx.RateSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

/**
 * Opt-in exchange-rate fetch for Desktop.
 *
 * Uses the same strict Frankfurter allowlist, 5-second connect/read timeouts,
 * no-redirect rule, and 64 KB response cap as [com.ariadne.android.AndroidRateSource].
 */
internal class DesktopRateSource : RateSource {
    override suspend fun get(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            if (!Frankfurter.isAllowedUrl(url)) return@runCatching null
            val parsed = URL(url)
            val connection = (parsed.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MILLIS
                readTimeout = TIMEOUT_MILLIS
                useCaches = false
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/json")
            }
            try {
                if (connection.responseCode != HttpURLConnection.HTTP_OK) return@runCatching null
                if (connection.contentLengthLong > MAX_RESPONSE_BYTES) return@runCatching null
                if (connection.contentType?.substringBefore(';')?.trim()?.lowercase() !in setOf(null, "application/json")) {
                    return@runCatching null
                }
                val bytes = connection.inputStream.use { input ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    val output = ByteArrayOutputStream()
                    var total = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > MAX_RESPONSE_BYTES) return@runCatching null
                        output.write(buffer, 0, count)
                    }
                    output.toByteArray()
                }
                bytes.toString(StandardCharsets.UTF_8)
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 5_000
        const val MAX_RESPONSE_BYTES = 64L * 1024L
    }
}
