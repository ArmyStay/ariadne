package com.ariadne.wasm

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.decodeToImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.ContentScale
import com.ariadne.app.PhotoFiles
import com.ariadne.app.PhotoNaming
import com.ariadne.app.RecoverablePhoto
import com.ariadne.app.ui.pages.PhotoImageRenderer
import com.ariadne.model.LocalDay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Photographs in a browser, backed by IndexedDB (`ariadne-browser-v1` / `photos`) with
 * an in-memory cache so composition and duplicate detection remain fast.
 *
 * When IndexedDB is available, receipt photos survive reloads and offline launches;
 * when blocked, the in-memory map keeps the session working without crashing.
 */
internal object BrowserPhotoFiles : PhotoFiles {

    private val kept = mutableMapOf<String, ByteArray>()
    private val hydrateMutex = Mutex()
    private var hydrated = false
    internal var revision by mutableIntStateOf(0)
        private set

    private suspend fun ensureHydrated() {
        if (hydrated) return
        hydrateMutex.withLock {
            if (hydrated) return
            val keys = idbListKeys("photos")
            for (path in keys) {
                if (!kept.containsKey(path)) {
                    val encoded = idbGetText("photos", path)
                    decodeBase64Bytes(encoded)?.takeIf { it.isNotEmpty() }?.let { bytes ->
                        kept[path] = bytes
                    }
                }
            }
            hydrated = true
            if (kept.isNotEmpty()) revision++
        }
    }

    override suspend fun write(
        tripId: String,
        day: LocalDay,
        id: String,
        bytes: ByteArray,
    ): String {
        ensureHydrated()
        val path = PhotoNaming.relative(tripId, day, id)
        kept[path] = bytes
        idbPutText("photos", path, encodeBase64Bytes(bytes))
        revision++
        return path
    }

    override suspend fun read(path: String): ByteArray? {
        ensureHydrated()
        kept[path]?.let { return it }
        val encoded = idbGetText("photos", path)
        val decoded = decodeBase64Bytes(encoded)?.takeIf { it.isNotEmpty() } ?: return null
        kept[path] = decoded
        revision++
        return decoded
    }

    override suspend fun evidence(path: String): com.ariadne.model.PhotoEvidence {
        val bytes = read(path) ?: return com.ariadne.model.PhotoEvidence(false)
        if (bytes.size > 20 * 1024 * 1024) return com.ariadne.model.PhotoEvidence(false)
        return runCatching {
            val bitmap = bytes.decodeToImageBitmap()
            if (bitmap.width.toLong() * bitmap.height > 4_000_000) return@runCatching com.ariadne.model.PhotoEvidence(false)
            val pixels = bitmap.toPixelMap()
            com.ariadne.model.ReceiptFingerprint.fromArgb(bitmap.width, bitmap.height) { x, y -> pixels[x, y].toArgb() }
        }.getOrDefault(com.ariadne.model.PhotoEvidence(false))
    }

    override suspend fun delete(path: String) {
        ensureHydrated()
        kept.remove(path)
        idbDeleteKey("photos", path)
        revision++
    }

    override suspend fun recoverablePhotos(): List<RecoverablePhoto> {
        ensureHydrated()
        return kept.keys.mapNotNull { path ->
            val parts = path.split('/')
            if (parts.size != 3 || !parts[2].endsWith(".jpg")) return@mapNotNull null
            val tripId = parts[0]
            val day = LocalDay.parseOrNull(parts[1]) ?: return@mapNotNull null
            val id = parts[2].removeSuffix(".jpg")
            RecoverablePhoto(
                tripId = tripId,
                day = day,
                id = id,
                path = path,
                createdAt = 0L,
                deleting = false,
            )
        }
    }

    override suspend fun footprintBytes(): Long {
        ensureHydrated()
        return kept.values.sumOf { it.size.toLong() }
    }

    /** Fast lookup for Compose rendering; [read] hydrates asynchronously on cache miss. */
    fun bytes(path: String): ByteArray? = kept[path]
}

/**
 * The photograph itself, decoded for Compose.
 *
 * Uses the in-memory cache immediately when warm, and falls back to reading from
 * IndexedDB on cold reload so persisted receipt photos draw cleanly across refreshes.
 */
internal object BrowserPhotoImageRenderer : PhotoImageRenderer {

    @Composable
    override fun Render(photoPath: String, modifier: Modifier, onMissing: () -> Unit) {
        val rev = BrowserPhotoFiles.revision
        var loadedBytes by remember(photoPath, rev) { mutableStateOf(BrowserPhotoFiles.bytes(photoPath)) }
        LaunchedEffect(photoPath, rev) {
            if (loadedBytes == null) {
                loadedBytes = BrowserPhotoFiles.read(photoPath)
            }
        }
        val bitmap = remember(photoPath, loadedBytes) {
            loadedBytes?.let { bytes ->
                runCatching { bytes.decodeToImageBitmap() }.getOrNull()
            }
        }
        // IndexedDB can lose a stored photograph (a cleared site, a refused persist()) long
        // after its row was written. An empty frame would look like a bug in the app; the
        // callback is what lets the page say "the photograph is missing" instead.
        LaunchedEffect(photoPath, bitmap) { if (bitmap == null) onMissing() }
        bitmap?.let {
            Image(
                bitmap = it,
                contentDescription = "Captured receipt",
                contentScale = ContentScale.Crop,
                modifier = modifier,
            )
        }
    }
}

internal fun encodeBase64Bytes(bytes: ByteArray): String {
    val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    return buildString(((bytes.size + 2) / 3) * 4) {
        var index = 0
        while (index < bytes.size) {
            val first = bytes[index].toInt() and 0xFF
            val hasSecond = index + 1 < bytes.size
            val hasThird = index + 2 < bytes.size
            val second = if (hasSecond) bytes[index + 1].toInt() and 0xFF else 0
            val third = if (hasThird) bytes[index + 2].toInt() and 0xFF else 0
            append(alphabet[first ushr 2])
            append(alphabet[((first and 3) shl 4) or (second ushr 4)])
            append(if (hasSecond) alphabet[((second and 15) shl 2) or (third ushr 6)] else '=')
            append(if (hasThird) alphabet[third and 63] else '=')
            index += 3
        }
    }
}

internal fun decodeBase64Bytes(text: String): ByteArray? {
    if (text.isEmpty()) return null
    val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    val out = ArrayList<Byte>(text.length * 3 / 4 + 3)
    var buffer = 0
    var bits = 0
    for (character in text) {
        if (character == '=') break
        if (character == '\n' || character == '\r' || character == ' ') continue
        val value = alphabet.indexOf(character)
        if (value < 0) return null
        buffer = (buffer shl 6) or value
        bits += 6
        if (bits >= 8) {
            bits -= 8
            out.add(((buffer shr bits) and 0xFF).toByte())
            buffer = buffer and ((1 shl bits) - 1)
        }
    }
    return if (out.isEmpty()) null else out.toByteArray()
}
