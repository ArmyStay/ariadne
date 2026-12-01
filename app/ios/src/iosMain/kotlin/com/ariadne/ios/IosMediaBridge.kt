@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.ariadne.ios

import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.decodeToImageBitmap

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitView
import com.ariadne.app.PhotoFiles
import com.ariadne.app.PhotoNaming
import com.ariadne.app.RecoverablePhoto
import com.ariadne.app.ui.pages.*
import com.ariadne.design.Paper
import com.ariadne.model.LocalDay
import kotlinx.cinterop.*
import kotlinx.coroutines.*
import platform.Foundation.NSData
import platform.Foundation.create
import platform.UIKit.UIView
import platform.posix.memcpy
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Explicit boundary to the Swift iPhone host. UIKit/AVFoundation/PhotosUI and DAT
 * stay in Swift; navigation, filing dates, review, manual entry and persistence
 * transactions remain in the shared app. No platform action is a preview-only hook.
 * Swift installs callbacks before MainViewController is constructed.
 */
public class IosMediaBridge {
    public var makeCameraView: (() -> UIView)? = null
    public var startCamera: (() -> Unit)? = null
    public var stopCamera: (() -> Unit)? = null
    public var takePhoto: (() -> Unit)? = null
    public var requestCameraAccess: (() -> Unit)? = null
    public var openSettings: (() -> Unit)? = null
    public var pickPhotos: ((Int) -> Unit)? = null
    public var cancelPicker: (() -> Unit)? = null
    public var makePhotoView: ((String) -> UIView)? = null
    public var connectGlasses: (() -> Unit)? = null
    public var disconnectGlasses: (() -> Unit)? = null
    public var takeGlassesPhoto: (() -> Unit)? = null
    /** Opt-in GET for exchange rates: Swift fetches and delivers the body through [ratesFetched]. */
    public var fetchRates: ((String) -> Unit)? = null
    /** Opens UIDocumentPickerViewController for a ZIP archive and delivers bytes through [archivePicked]. */
    public var pickArchive: (() -> Unit)? = null
    // File operations return an error string on failure, never cross-language exceptions.
    public var writeFile: ((String, NSData) -> String)? = null
    public var readFile: ((String) -> NSData?)? = null
    public var removeFile: ((String) -> String)? = null
    public var deletionMarker: ((String, String) -> String)? = null
    /** Absolute path, milliseconds, byte count (tab separated); includes deletion markers. */
    public var inventory: (() -> List<String>)? = null

    internal var cameraStatus by mutableStateOf("Camera access needed")
    internal var cameraReady by mutableStateOf(false)
    internal var cameraBusy by mutableStateOf(false)
    internal var glassesStatus by mutableStateOf("Not paired")
    internal var glassesReady by mutableStateOf(false)
    internal var glassesConnecting by mutableStateOf(false)
    internal var frame: ((ByteArray) -> Unit)? = null
    internal var pickerResult: CancellableContinuation<List<ByteArray>>? = null
    internal var glassesResult: CancellableContinuation<ByteArray?>? = null
    internal var ratesResult: CancellableContinuation<String?>? = null
    internal var archiveResult: CancellableContinuation<ByteArray?>? = null

    /** All notifications are delivered by the Swift host on the main thread. */
    public fun cameraChanged(state: String, message: String) {
        cameraReady = state == "ready"
        cameraBusy = state == "capturing"
        cameraStatus = message
    }
    public fun cameraPhoto(data: NSData) { frame?.invoke(data.toBytes()) }
    public fun photosSelected(photos: List<NSData>, error: String?) {
        val waiting = pickerResult
        pickerResult = null
        if (waiting?.isActive != true) return
        if (error != null) waiting.resumeWithException(IllegalStateException(error))
        else waiting.resume(photos.map { it.toBytes() })
    }
    public fun glassesChanged(state: String, message: String) {
        glassesReady = state == "ready"
        glassesConnecting = state == "connecting"
        glassesStatus = message
    }
    public fun glassesPhoto(data: NSData?) {
        val waiting = glassesResult
        glassesResult = null
        if (waiting?.isActive == true) waiting.resume(data?.toBytes())
    }
    public fun ratesFetched(body: String?) {
        val waiting = ratesResult
        ratesResult = null
        if (waiting?.isActive == true) waiting.resume(body?.takeIf { it.isNotEmpty() })
    }
    public fun archivePicked(data: NSData?, error: String?) {
        val waiting = archiveResult
        archiveResult = null
        if (waiting?.isActive != true) return
        if (error != null) waiting.resumeWithException(IllegalStateException(error))
        else waiting.resume(data?.toBytes())
    }
}

internal class IosRateSource(private val media: IosMediaBridge) : com.ariadne.fx.RateSource {
    override suspend fun get(url: String): String? {
        if (!com.ariadne.fx.Frankfurter.isAllowedUrl(url)) return null
        val fetch = media.fetchRates ?: return null
        if (media.ratesResult != null) return null
        return withTimeoutOrNull(6_000L) {
            suspendCancellableCoroutine { continuation ->
                media.ratesResult = continuation
                continuation.invokeOnCancellation {
                    if (media.ratesResult === continuation) media.ratesResult = null
                }
                fetch(url)
            }
        }
    }
}

internal class IosCamera(private val media: IosMediaBridge) : CameraBinding {
    override val available get() = media.cameraReady
    override val capturing get() = media.cameraBusy
    override val status get() = media.cameraStatus
    override fun capture() { media.takePhoto?.invoke() }

    @Composable
    override fun Preview(paper: Paper, modifier: Modifier, onFrame: (ByteArray) -> Unit) {
        val latest by rememberUpdatedState(onFrame)
        DisposableEffect(media) {
            media.frame = { latest(it) }
            media.startCamera?.invoke()
            onDispose {
                media.frame = null
                media.stopCamera?.invoke()
            }
        }
        androidx.compose.foundation.layout.Box(modifier) {
            UIKitView(factory = { media.makeCameraView?.invoke() ?: UIView() }, modifier = Modifier.matchParentSize())
            val waitingForSystemOrStartup = media.cameraStatus == "Starting camera…" ||
                media.cameraStatus.startsWith("Allow camera access")
            if (!media.cameraReady && !media.cameraBusy && !waitingForSystemOrStartup) {
                val onDark = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.88f)
                val mutedOnDark = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.68f)
                androidx.compose.foundation.layout.Column(
                    Modifier
                        .align(androidx.compose.ui.Alignment.Center)
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                ) {
                    com.ariadne.design.Label(media.cameraStatus, paper, color = mutedOnDark)
                    com.ariadne.design.QuietAction("Allow / retry camera", paper, { media.requestCameraAccess?.invoke() }, color = onDark)
                    com.ariadne.design.QuietAction("Permission settings", paper, { media.openSettings?.invoke() }, color = mutedOnDark)
                }
            }
        }
    }
}

internal class IosPhotoPicker(private val media: IosMediaBridge) : PhotoPicker {
    override suspend fun pick(): ByteArray? = pickMany(1).firstOrNull()
    override suspend fun pickMany(limit: Int): List<ByteArray> {
        check(media.pickPhotos != null) { "The iPhone photo picker is not installed" }
        if (media.pickerResult != null) return emptyList()
        return withTimeoutOrNull(10 * 60 * 1000L) {
            suspendCancellableCoroutine { answer ->
                media.pickerResult = answer
                answer.invokeOnCancellation {
                    if (media.pickerResult === answer) {
                        media.pickerResult = null
                        media.cancelPicker?.invoke()
                    }
                }
                media.pickPhotos?.invoke(limit.coerceIn(1, 12))
            }
        }.orEmpty()
    }
}

internal class IosWearable(private val media: IosMediaBridge) : WearableCapture {
    override val available get() = media.connectGlasses != null
    override val connected get() = media.glassesReady
    override val connecting get() = media.glassesConnecting
    override val status get() = media.glassesStatus
    override fun connect() { media.connectGlasses?.invoke() }
    override fun disconnect() { media.disconnectGlasses?.invoke() }
    override suspend fun capture(): ByteArray? {
        if (!connected || media.glassesResult != null) return null
        return withTimeoutOrNull(30_000) {
            suspendCancellableCoroutine { answer ->
                media.glassesResult = answer
                answer.invokeOnCancellation {
                    if (media.glassesResult === answer) media.glassesResult = null
                }
                media.takeGlassesPhoto?.invoke()
            }
        }
    }
}

internal class IosPhotoRenderer(private val media: IosMediaBridge) : PhotoImageRenderer {
    @Composable
    override fun Render(photoPath: String, modifier: Modifier, onMissing: () -> Unit) {
        // The bridge hands back null when the file is not there any more — a photo the
        // person deleted, or an archive restored without its images. Saying so is the
        // caller's job, so the callback is reported once rather than showing an empty box.
        val view = remember(photoPath) { media.makePhotoView?.invoke(photoPath) }
        LaunchedEffect(photoPath, view) { if (view == null) onMissing() }
        if (view != null) key(photoPath) { UIKitView(factory = { view }, modifier = modifier) }
    }
}

internal class IosPhotoFiles(private val media: IosMediaBridge) : PhotoFiles {
    override suspend fun write(tripId: String, day: LocalDay, id: String, bytes: ByteArray): String = withContext(Dispatchers.IO) {
        val relative = PhotoNaming.relative(tripId, day, id)
        val path = media.writeFile?.invoke(relative, bytes.toData()).orEmpty()
        check(path.startsWith("/")) { "The photograph could not be written to private iPhone storage" }
        path
    }
    override suspend fun read(path: String): ByteArray? = withContext(Dispatchers.IO) { media.readFile?.invoke(path)?.toBytes() }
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

    override suspend fun delete(path: String) = withContext(Dispatchers.IO) {
        check(media.removeFile?.invoke(path) == "") { "The photograph could not be deleted" }
    }
    override suspend fun markForDeletion(path: String) = marker(path, "mark")
    override suspend fun finishDeletion(path: String) = marker(path, "finish")
    private suspend fun marker(path: String, action: String) = withContext(Dispatchers.IO) {
        check(media.deletionMarker?.invoke(path, action) == "") { "The photograph deletion could not be recorded" }
    }
    override suspend fun recoverablePhotos(): List<RecoverablePhoto> = withContext(Dispatchers.IO) {
        media.inventory?.invoke().orEmpty().mapNotNull { row ->
            val fields = row.split('\t')
            val path = fields.firstOrNull() ?: return@mapNotNull null
            val deleting = path.endsWith(".jpg.delete")
            val photo = if (deleting) path.removeSuffix(".delete") else path
            if (!photo.endsWith(".jpg")) return@mapNotNull null
            val parts = photo.split('/').takeLast(3)
            if (parts.size != 3) return@mapNotNull null
            val day = LocalDay.parseOrNull(parts[1]) ?: return@mapNotNull null
            val id = parts[2].removeSuffix(".jpg")
            if (runCatching { PhotoNaming.relative(parts[0], day, id) }.isFailure) return@mapNotNull null
            RecoverablePhoto(parts[0], day, id, photo, fields.getOrNull(1)?.toLongOrNull() ?: 0, deleting)
        }.groupBy { it.path }.values.map { entries -> entries.firstOrNull { it.deleting } ?: entries.first() }
    }
    override suspend fun footprintBytes(): Long = withContext(Dispatchers.IO) {
        media.inventory?.invoke().orEmpty().sumOf { it.substringAfterLast('\t').toLongOrNull() ?: 0 }
    }
}

private fun NSData.toBytes(): ByteArray {
    require(length <= 25uL * 1024uL * 1024uL) { "Photograph is too large" }
    return ByteArray(length.toInt()).also { result ->
        if (result.isNotEmpty()) result.usePinned { memcpy(it.addressOf(0), bytes, length) }
    }
}
private fun ByteArray.toData(): NSData = usePinned {
    NSData.create(bytes = if (isEmpty()) null else it.addressOf(0), length = size.toULong())
}
