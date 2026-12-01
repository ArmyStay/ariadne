package com.ariadne.ios

import androidx.compose.ui.window.ComposeUIViewController
import androidx.compose.runtime.CompositionLocalProvider
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import com.ariadne.app.AppGraph
import com.ariadne.app.AppReviewManager
import com.ariadne.app.DataArchiveExporter
import com.ariadne.app.PlatformServices
import com.ariadne.app.ui.AriadneApp
import com.ariadne.app.ui.pages.LocalTripCardImageExporter
import com.ariadne.app.ui.pages.LocalDataArchiveExporter
import com.ariadne.app.ui.pages.TripCardImageExporter
import com.ariadne.core.time.SystemClock
import com.ariadne.extract.OcrResult
import com.ariadne.extract.TextRecognizer
import kotlinx.coroutines.IO
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.usePinned
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.StoreKit.SKStoreReviewController
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIPasteboard
import platform.UIKit.popoverPresentationController
import platform.UIKit.UIViewController
import platform.CoreGraphics.CGRectGetMidX
import platform.CoreGraphics.CGRectGetMidY
import platform.CoreGraphics.CGRectMake
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fwrite
import platform.Vision.VNImageRequestHandler
import platform.Vision.VNRecognizeTextRequest
import platform.Vision.VNRecognizedTextObservation
import platform.Vision.VNRecognizedText
import platform.Vision.VNRequestTextRecognitionLevelAccurate
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine
import com.ariadne.store.tuneForLocalRecord

/** Swift installs the native bridges before constructing the shared UI. */
fun MainViewController(): UIViewController = MainViewController(IosMediaBridge())

fun MainViewController(media: IosMediaBridge): UIViewController {
    val graph = AppGraph(IosServices(media), SystemClock())
    val camera = IosCamera(media)
    val picker = IosPhotoPicker(media)
    val wearable = IosWearable(media)
    val photos = IosPhotoRenderer(media)
    lateinit var host: UIViewController
    host = ComposeUIViewController {
        androidx.compose.runtime.DisposableEffect(graph) {
            onDispose { media.stopCamera?.invoke(); wearable.disconnect(); graph.close() }
        }
        CompositionLocalProvider(
            com.ariadne.app.ui.pages.LocalCamera provides camera.takeIf { media.makeCameraView != null },
            com.ariadne.app.ui.pages.LocalPhotoPicker provides picker.takeIf { media.pickPhotos != null },
            com.ariadne.app.ui.pages.LocalWearableCapture provides wearable.takeIf { it.available },
            com.ariadne.app.ui.pages.LocalPhotoImageRenderer provides photos,
            LocalTripCardImageExporter provides IosTripCardImageExporter { host },
            LocalDataArchiveExporter provides IosDataArchiveExporter(media) { host },
        ) {
            AriadneApp(model = graph.model, wide = false)
        }
    }
    return host
}

private class IosServices(private val media: IosMediaBridge) : PlatformServices {
    override fun files(): com.ariadne.app.PhotoFiles = IosPhotoFiles(media)
    // Preserve main's Kotlin/Native compatibility fix: this SDK does not expose
    // NSLocale.preferredLanguages. Saved preferences and explicit choice still work.
    override fun preferredLocales(): List<String> = emptyList()

    override val storageDisclosure: String =
        "Trip records stay in this app's local database. Receipt photos are stored in private Application Support, excluded from iCloud backup. Nothing is synced by Ariadne. " +
            "Uninstalling Ariadne removes this local data; export a ZIP archive first if you want to restore your record later."


    override val rateDisclosure: String =
        "Only when you choose Fetch exchange rates now, Ariadne requests rates from frankfurter.app. The provider receives currency pairs and your IP address; the pairs can reveal currencies used on your trip. Saved rates remain available offline."

    override fun rateSource(): com.ariadne.fx.RateSource? =
        IosRateSource(media).takeIf { media.fetchRates != null }

    /**
     * The pragmas are applied here rather than through `openOrMigrate`, because on this
     * platform the driver does its own create/migrate at construction (it is handed the
     * schema) and has already decided the shape of the file before a caller can see it.
     * That difference is worth knowing: on Android and desktop the open-or-migrate
     * decision is this repo's (see `Open.kt`), on iOS it is the driver's.
     */
    override fun store(): com.ariadne.store.Store = com.ariadne.store.AriadneStore(
        io = kotlinx.coroutines.Dispatchers.IO,
        driver = NativeSqliteDriver(
            schema = com.ariadne.store.db.AriadneDb.Schema,
            name = "ariadne.db",
        ).also { it.tuneForLocalRecord() },
    )

    override fun recognizer(): TextRecognizer = VisionTextRecognizer()

    /**
     * The system pasteboard.
     *
     * Read back after writing rather than trusting the setter: iOS will refuse the
     * write in some contexts, and "copied" must mean copied.
     */
    override fun clipboard(): com.ariadne.app.Clipboard = object : com.ariadne.app.Clipboard {
        override fun copy(text: String): Boolean {
            val pasteboard = UIPasteboard.generalPasteboard
            pasteboard.string = text
            return pasteboard.string == text
        }
    }

    override fun reviewManager(): AppReviewManager = object : AppReviewManager {
        override fun requestReview() = SKStoreReviewController.requestReview()
    }

    override fun close() = Unit
}

/**
 * Write [bytes] where [path] says.
 *
 * POSIX rather than `NSData` + `writeToFile`: the Foundation factory names do not
 * resolve in this module's interop, and a file is a file. Two calls, no bridging.
 */
@OptIn(ExperimentalForeignApi::class)
private fun writeBytes(path: String, bytes: ByteArray): Boolean = memScoped {
    val file = fopen(path, "wb") ?: return@memScoped false
    try {
        if (bytes.isEmpty()) return@memScoped true
        bytes.usePinned { pinned ->
            fwrite(pinned.addressOf(0), 1u, bytes.size.toULong(), file) == bytes.size.toULong()
        }
    } finally {
        fclose(file)
    }
}

@OptIn(ExperimentalForeignApi::class)
private class IosTripCardImageExporter(
    private val hostController: () -> UIViewController,
) : TripCardImageExporter {
    override suspend fun savePng(fileName: String, bytes: ByteArray): Boolean {
        val path = NSTemporaryDirectory() + fileName
        check(writeBytes(path, bytes)) {
            "The Trip Card PNG could not be written to temporary storage."
        }
        val url = NSURL.fileURLWithPath(path)
        val activity = UIActivityViewController(activityItems = listOf(url), applicationActivities = null)
        val host = hostController()
        host.view?.let { view ->
            activity.popoverPresentationController?.apply {
                sourceView = view
                sourceRect = CGRectMake(
                    CGRectGetMidX(view.bounds),
                    CGRectGetMidY(view.bounds),
                    0.0,
                    0.0,
                )
            }
        }
        return suspendCoroutine { continuation ->
            activity.completionWithItemsHandler = { _, completed, _, error ->
                if (error != null) {
                    continuation.resumeWithException(
                        IllegalStateException(error.localizedDescription ?: "Trip Card sharing failed."),
                    )
                } else {
                    continuation.resume(completed)
                }
            }
            host.presentViewController(activity, animated = true, completion = null)
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private class IosDataArchiveExporter(
    private val media: IosMediaBridge,
    private val hostController: () -> UIViewController,
) : DataArchiveExporter {
    override val canImportZip: Boolean get() = media.pickArchive != null

    override suspend fun pickZip(): ByteArray? {
        val open = media.pickArchive ?: return null
        check(media.archiveResult == null) { "A data archive picker is already open." }
        return kotlinx.coroutines.suspendCancellableCoroutine { continuation ->
            media.archiveResult = continuation
            continuation.invokeOnCancellation {
                if (media.archiveResult === continuation) media.archiveResult = null
            }
            open()
        }
    }

    private var documentDelegate: platform.UIKit.UIDocumentPickerDelegateProtocol? = null
    override suspend fun saveText(fileName: String, text: String, mime: String): Boolean {
        val path = NSTemporaryDirectory() + fileName
        check(writeBytes(path, text.encodeToByteArray()))
        return suspendCoroutine { continuation ->
            val picker = platform.UIKit.UIDocumentPickerViewController(forExportingURLs = listOf(NSURL.fileURLWithPath(path)), asCopy = true)
            var completed = false
            fun finish(saved: Boolean) {
                if (!completed) { completed = true; documentDelegate = null; continuation.resume(saved) }
            }
            documentDelegate = object : platform.darwin.NSObject(), platform.UIKit.UIDocumentPickerDelegateProtocol {
                override fun documentPicker(controller: platform.UIKit.UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) { finish(true) }
                override fun documentPickerWasCancelled(controller: platform.UIKit.UIDocumentPickerViewController) { finish(false) }
            }
            picker.delegate = documentDelegate
            hostController().presentViewController(picker, animated = true, completion = null)
        }
    }
    override suspend fun saveZip(fileName: String, bytes: ByteArray): Boolean {
        val path = NSTemporaryDirectory() + fileName
        check(writeBytes(path, bytes)) {
            "The Ariadne archive could not be written to temporary storage."
        }
        val activity = UIActivityViewController(
            activityItems = listOf(NSURL.fileURLWithPath(path)),
            applicationActivities = null,
        )
        val host = hostController()
        host.view?.let { view ->
            activity.popoverPresentationController?.apply {
                sourceView = view
                sourceRect = CGRectMake(
                    CGRectGetMidX(view.bounds),
                    CGRectGetMidY(view.bounds),
                    0.0,
                    0.0,
                )
            }
        }
        return suspendCoroutine { continuation ->
            activity.completionWithItemsHandler = { _, completed, _, error ->
                if (error != null) {
                    continuation.resumeWithException(
                        IllegalStateException(error.localizedDescription ?: "Ariadne archive sharing failed."),
                    )
                } else {
                    continuation.resume(completed)
                }
            }
            host.presentViewController(activity, animated = true, completion = null)
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private class VisionTextRecognizer : TextRecognizer {
    override suspend fun recognize(imagePath: String): OcrResult = suspendCoroutine { cont ->
        try {
            val url = NSURL.fileURLWithPath(imagePath)
            val request = VNRecognizeTextRequest { request, error ->
                if (error != null) {
                    cont.resume(OcrResult.Failure(error.localizedDescription ?: "Vision recognition failed"))
                    return@VNRecognizeTextRequest
                }
                val observations = request?.results?.filterIsInstance<VNRecognizedTextObservation>().orEmpty()
                val lines = observations.mapNotNull { observation ->
                    // `topCandidates` is bridged as a list of `Any`, so the candidate
                    // has to be named before it can be read.
                    observation.topCandidates(1u)
                        .filterIsInstance<VNRecognizedText>()
                        .firstOrNull()
                        ?.string?.trim()?.takeIf { it.isNotEmpty() }
                }
                cont.resume(OcrResult.Text(lines))
            }.apply {
                recognitionLevel = VNRequestTextRecognitionLevelAccurate
                usesLanguageCorrection = false
                recognitionLanguages = listOf("en-US")
            }
            val handler = VNImageRequestHandler(url, options = emptyMap<Any?, Any?>())
            // If performRequests fails synchronously, report failure; otherwise the completion handler resumes.
            val started = runCatching { handler.performRequests(listOf(request), null) }.getOrDefault(false)
            if (!started) {
                cont.resume(OcrResult.Failure("Vision request could not be started"))
            }
        } catch (t: Throwable) {
            cont.resume(OcrResult.Failure(t.message ?: "Vision recognition failed"))
        }
    }
}
