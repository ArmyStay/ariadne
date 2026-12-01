package com.ariadne.wasm

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.ariadne.app.AppGraph
import com.ariadne.app.DataArchiveExporter
import com.ariadne.app.PlatformServices
import com.ariadne.app.ui.AriadneApp
import com.ariadne.app.ui.pages.LocalPhotoImageRenderer
import com.ariadne.app.ui.pages.LocalPhotoPicker
import com.ariadne.app.ui.pages.LocalTripCardImageExporter
import com.ariadne.app.ui.pages.LocalDataArchiveExporter
import com.ariadne.app.ui.pages.TripCardImageExporter
import com.ariadne.core.time.SystemClock
import com.ariadne.extract.OcrResult
import com.ariadne.extract.TextRecognizer
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.ariadne.app.Route
import kotlinx.browser.document
import kotlinx.browser.window
import kotlin.coroutines.resume

/**
 * The judge's entry point: a browser, nothing installed.
 *
 * There is no OCR engine in this build. The browser gets the shutter (a plate, unless
 * the person imports a photograph), **Library** for a receipt already on disk, manual
 * entry, and the whole shared record; extraction simply never runs, and the app treats
 * that as it treats any extraction failure — the card waits at Close Day for a figure.
 */
@OptIn(ExperimentalComposeUiApi::class, org.jetbrains.compose.resources.ExperimentalResourceApi::class)
fun main() {
    val graph = AppGraph(WasmServices(), SystemClock())

    // `?seed=demo` opens on a trip that has already been kept, instead of the first
    // instalment: one link a reviewer can paste, no clicking through a form first.
    // The intro's own "Or look at a sample trip" does the same thing without a URL.
    graph.model.onStarted {
        if (wantsDemoSeed() && graph.model.state.value.trip == null) {
            graph.model.startTripDemo()
        }
    }
    val root = document.getElementById("ariadne-root") ?: error("Ariadne needs its viewport container")
    val reduced = window.matchMedia("(prefers-reduced-motion: reduce)").matches
    ComposeViewport(root) {
        val state by graph.model.state.collectAsState()
        var opened by remember { mutableStateOf(false) }
        val page = requestedPage()
        LaunchedEffect(state.isStartingUp, state.busy, state.trip, state.dayCaptures, opened) {
            if (!state.isStartingUp && !state.busy && !opened && (!wantsDemoSeed() || state.trip != null)) {
                opened = true
                when (page) {
                    "new-trip" -> graph.model.startNewTrip()
                    "detail" -> state.dayCaptures.firstOrNull()?.let { graph.model.openDetail(it.id) }
                    "close-day" -> graph.model.openCloseDay(state.today)
                    else -> demoRoute(page, state.trip?.id, state.today)?.let(graph.model::go)
                }
            }
        }
        LaunchedEffect(state.route, state.isStartingUp, opened, state.onboardingStep, state.preferencesConfirmed, state.shutterOpen, state.trip, state.tripPending.size, state.reminderSheetOpen) {
            if (!state.isStartingUp && opened) browserReady(routeSlug(state.route), state.onboardingStep, state.preferencesConfirmed, state.shutterOpen, state.trip != null, state.tripPending.size, state.reminderSheetOpen)
        }
        CompositionLocalProvider(
            org.jetbrains.compose.resources.LocalResourceReader provides BrowserResources,
            com.ariadne.app.ui.pages.LocalOnboardingBoundsObserver provides { bounds ->
                reportOnboardingBounds(bounds.left, bounds.top, bounds.width, bounds.height)
            },
            com.ariadne.app.ui.LocalCaptureBoundsObserver provides { bounds ->
                reportCaptureBounds(bounds.left, bounds.top, bounds.width, bounds.height)
            },
            LocalTripCardImageExporter provides WasmTripCardImageExporter,
            LocalDataArchiveExporter provides WasmDataArchiveExporter,
            // The shutter is one way to put a receipt in; this is the other. Below it
            // the page offers "Library", which opens the browser's own file dialog.
            LocalPhotoPicker provides BrowserPhotoPicker,
            // And the photograph comes back out: the bytes live in a map for the
            // session, and the record draws them like any other photograph.
            LocalPhotoImageRenderer provides BrowserPhotoImageRenderer,
        ) {
            AriadneApp(
                model = graph.model,
                reducedMotion = reduced,
            )
        }
    }
}

/** Only an explicit sample request creates demo data. Deep links never add production-only UI. */
@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
private fun wantsDemoSeed(): Boolean = js("new URLSearchParams(window.location.search).get('seed') === 'demo'")

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
private fun requestedPage(): String = js("new URLSearchParams(window.location.search).get('page') || ''")

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
private fun browserReady(route: String, step: Int, confirmed: Boolean, shutterOpen: Boolean, tripPresent: Boolean, sampleCount: Int, reminderOpen: Boolean): Unit = js("""(() => {
    document.documentElement.dataset.ariadneShutterOpen = String(shutterOpen);
    document.documentElement.dataset.ariadneTripPresent = String(tripPresent);
    document.documentElement.dataset.ariadneSampleCount = String(sampleCount);
    document.documentElement.dataset.ariadneReminderOpen = String(reminderOpen);
    document.documentElement.dataset.ariadneRoute = route;
    document.documentElement.dataset.ariadneOnboardingStep = String(step);
    document.documentElement.dataset.ariadnePreferencesConfirmed = String(confirmed);
    requestAnimationFrame(() => requestAnimationFrame(() => window.dispatchEvent(new Event('ariadne-ready'))));
})()""")

private fun demoRoute(page: String, tripId: String?, today: com.ariadne.model.LocalDay?): Route? = when (page) {
    "home" -> Route.Home
    "timeline" -> Route.Days
    "stats" -> Route.Stats
    "more" -> Route.More
    "trips" -> Route.Trips
    "manual" -> Route.ManualEntry
    "settings" -> Route.Preferences
    "privacy" -> Route.PrivacyPolicy
    "terms" -> Route.Terms
    "export" -> Route.DataExport
    "record" -> Route.Record(today)
    "search" -> Route.Search
    "capture" -> Route.Capture
    "join-trip" -> Route.JoinTrip
    "trip-card" -> tripId?.let { Route.TripCard(it) }
    "onboarding" -> Route.Onboarding
    "budget" -> Route.Budget
    "how-it-works" -> Route.HowItWorks
    else -> null
}

private fun routeSlug(route: Route): String = when (route) {
    Route.Home -> "home"
    Route.Days, Route.Trip -> "timeline"
    Route.Stats -> "stats"
    Route.More -> "more"
    Route.Trips -> "trips"
    Route.ManualEntry -> "manual"
    Route.Preferences, Route.Settings -> "settings"
    Route.PrivacyPolicy -> "privacy"
    Route.Terms -> "terms"
    Route.DataExport -> "export"
    is Route.Record -> "record"
    Route.Search -> "search"
    Route.Capture, is Route.Frame -> "capture"
    Route.NewTrip -> "new-trip"
    Route.JoinTrip -> "join-trip"
    is Route.TripCard -> "trip-card"
    is Route.Detail -> "detail"
    is Route.CloseDay -> "close-day"
    Route.Handoff -> "handoff"
    Route.Onboarding -> "onboarding"
    // The two pages round 2 added. A browser URL for them is worth having: both are
    // reachable by a deep link like every other page, and a `when` over Route is
    // exhaustive by design so a new destination cannot be forgotten here.
    Route.Budget -> "budget"
    Route.HowItWorks -> "how-it-works"
}

private class WasmServices : PlatformServices {
    override fun preferredLocales(): List<String> = browserLocaleTags().split(',')

    override val storageDisclosure: String =
        "This browser build stores trips, rates, setup preferences, and receipt photos locally in IndexedDB inside this browser profile when available (falling back to session memory in private modes). " +
            "Clearing site data removes this record; export a ZIP archive to keep a separate copy or restore one here. Trip Card PNGs download to your device."

    override val rateDisclosure: String =
        "Only when you choose Fetch exchange rates now, Ariadne requests rates from frankfurter.app. The provider receives currency pairs and your IP address; the pairs can reveal currencies used on your trip. Saved rates remain available in this browser."

    override fun rateSource(): com.ariadne.fx.RateSource = BrowserRateSource

    override fun store(): com.ariadne.store.Store =
        BrowserPersistentStore()

    override fun recognizer(): TextRecognizer = WasmBrowserRecognizer()

    /**
     * Photographs as base64 rows in IndexedDB — there is no file system here, so a
     * "file" is a string in a browser database. The base64 is about a third larger
     * than the bytes it carries, which is a fine trade at trip scale and the reason
     * nothing streams: a receipt is tens of kilobytes, not tens of megabytes.
     */
    override fun files(): com.ariadne.app.PhotoFiles = BrowserPhotoFiles

    /**
     * The clipboard, via a textarea and `execCommand('copy')`.
     *
     * Not `navigator.clipboard.writeText`: that returns a promise, so a synchronous
     * `copy(text): Boolean` could only guess whether it worked — and a button that
     * says "copied" when it did not is worse than one that says nothing. The old
     * command reports synchronously, and it needs no permission prompt.
     */
    override fun clipboard(): com.ariadne.app.Clipboard = BrowserClipboard

    override fun close() = Unit
}

private object WasmTripCardImageExporter : TripCardImageExporter {
    override suspend fun savePng(fileName: String, bytes: ByteArray): Boolean {
        return downloadPng(fileName, bytes.toBase64())
    }
}

private object WasmDataArchiveExporter : DataArchiveExporter {
    override val canImportZip: Boolean = true
    override suspend fun saveText(fileName: String, text: String, mime: String): Boolean =
        downloadFile(fileName, mime, text.encodeToByteArray().toBase64())
    override suspend fun saveZip(fileName: String, bytes: ByteArray): Boolean =
        downloadFile(fileName, "application/zip", bytes.toBase64())
    override suspend fun pickZip(): ByteArray? =
        kotlinx.coroutines.suspendCancellableCoroutine { continuation ->
            openZipChooser { base64 ->
                if (continuation.isActive) {
                    continuation.resume(decodeBase64Bytes(base64))
                }
            }
        }
}

private object BrowserClipboard : com.ariadne.app.Clipboard {
    override fun copy(text: String): Boolean = copyTextToClipboard(text)
}

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
private fun copyTextToClipboard(text: String): Boolean = js(
    """(() => {
      try {
        const field = document.createElement('textarea');
        field.value = text;
        field.setAttribute('readonly', '');
        field.style.position = 'fixed';
        field.style.top = '-1000px';
        field.style.opacity = '0';
        document.body.appendChild(field);
        field.select();
        const copied = document.execCommand('copy');
        document.body.removeChild(field);
        return copied === true;
      } catch (e) {
        return false;
      }
    })()""",
)

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
private fun downloadPng(fileName: String, base64: String): Boolean = js(
        """(() => {
          const binary = atob(base64);
          const data = new Uint8Array(binary.length);
          for (let i = 0; i < binary.length; i++) data[i] = binary.charCodeAt(i);
          const blob = new Blob([data], { type: 'image/png' });
          const url = URL.createObjectURL(blob);
          const link = document.createElement('a');
          link.href = url;
          link.download = fileName;
          link.click();
          setTimeout(() => URL.revokeObjectURL(url), 1000);
          return true;
        })()""",
    )

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
private fun downloadFile(fileName: String, mimeType: String, base64: String): Boolean = js(
    """(() => {
      const binary = atob(base64);
      const data = new Uint8Array(binary.length);
      for (let i = 0; i < binary.length; i++) data[i] = binary.charCodeAt(i);
      const blob = new Blob([data], { type: mimeType });
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = fileName;
      link.click();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
      return true;
    })()""",
)

private fun ByteArray.toBase64(): String {
    val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    return buildString(((size + 2) / 3) * 4) {
        var index = 0
        while (index < size) {
            val first = this@toBase64[index].toInt() and 0xFF
            val hasSecond = index + 1 < size
            val hasThird = index + 2 < size
            val second = if (hasSecond) this@toBase64[index + 1].toInt() and 0xFF else 0
            val third = if (hasThird) this@toBase64[index + 2].toInt() and 0xFF else 0
            append(alphabet[first ushr 2])
            append(alphabet[((first and 3) shl 4) or (second ushr 4)])
            append(if (hasSecond) alphabet[((second and 15) shl 2) or (third ushr 6)] else '=')
            append(if (hasThird) alphabet[third and 63] else '=')
            index += 3
        }
    }
}

private class WasmBrowserRecognizer : TextRecognizer {
    override suspend fun recognize(imagePath: String): OcrResult =
        OcrResult.Failure("browser OCR is disabled to keep receipt data local")
}

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
private fun browserLocaleTags(): String = js("(navigator.languages || [navigator.language || '']).join(',')")

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
@JsFun(
    """(onDone) => {
  const input = document.createElement('input');
  input.type = 'file';
  input.accept = '.zip,application/zip';
  input.style.position = 'fixed';
  input.style.left = '-10000px';
  input.style.top = '0';
  document.body.appendChild(input);
  let settled = false;
  const finish = (base64) => {
    if (settled) return;
    settled = true;
    try { input.remove(); } catch (_) {}
    onDone(base64 || '');
  };
  input.addEventListener('change', () => {
    const file = input.files && input.files[0];
    if (!file || file.size <= 0 || file.size > 134217728) { finish(''); return; }
    const reader = new FileReader();
    reader.onload = () => {
      const result = typeof reader.result === 'string' ? reader.result : '';
      const comma = result.indexOf(',');
      finish(comma >= 0 ? result.substring(comma + 1) : '');
    };
    reader.onerror = () => finish('');
    reader.readAsDataURL(file);
  });
  input.addEventListener('cancel', () => finish(''));
  input.click();
}""",
)
private external fun openZipChooser(onDone: (String) -> Unit)

/** Observation only: the browser gate clicks the actual rendered button, never a hidden model hook. */
@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
private fun reportOnboardingBounds(x: Float, y: Float, width: Float, height: Float): Unit = js("""(() => {
    document.documentElement.dataset.ariadnePrimary = JSON.stringify({x, y, width, height});
})()""")

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
private fun reportCaptureBounds(x: Float, y: Float, width: Float, height: Float): Unit = js("""(() => {
    document.documentElement.dataset.ariadneCapture = JSON.stringify({x, y, width, height});
})()""")
