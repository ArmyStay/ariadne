package com.ariadne.android

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowInsetsControllerCompat
import com.ariadne.app.AppGraph
import com.ariadne.app.AppLogger
import com.ariadne.app.AppReviewManager
import com.ariadne.app.PlatformServices
import com.ariadne.app.ui.AriadneApp
import com.ariadne.app.ui.pages.LocalCamera
import com.ariadne.app.ui.pages.LocalVoiceEntry
import com.ariadne.app.ui.pages.LocalWearableCapture
import com.ariadne.app.ui.pages.LocalPhotoImageRenderer
import com.ariadne.app.ui.pages.LocalPhotoPicker
import com.ariadne.app.ui.pages.LocalTripCardImageExporter
import com.ariadne.app.ui.pages.LocalDataArchiveExporter
import com.ariadne.core.time.SystemClock
import com.ariadne.design.Bone
import com.ariadne.extract.TextRecognizer
import com.ariadne.model.Settings as AppSettings
import com.meta.wearable.dat.core.Wearables
import com.google.android.play.core.review.ReviewManagerFactory
import java.io.File

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_CAPTURE_BYTES = "ariadne_capture_bytes"
        const val EXTRA_CAPTURE_FILE = "ariadne_capture_file"
        const val EXTRA_WAITING_LIST_CAPTURE = "ariadne_waiting_list_capture"
    }

    private lateinit var graph: AppGraph
    private lateinit var voice: AndroidVoiceEntry
    private lateinit var wearable: AndroidWearableCapture

    private var pendingGlassesPermission: kotlinx.coroutines.CompletableDeferred<Boolean>? = null
    private val glassesPermission = registerForActivityResult(Wearables.RequestPermissionContract()) { result ->
        pendingGlassesPermission?.complete(
            result.getOrDefault(com.meta.wearable.dat.core.types.PermissionStatus.Denied) ==
                com.meta.wearable.dat.core.types.PermissionStatus.Granted,
        )
        pendingGlassesPermission = null
    }
    private val bluetoothPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (::wearable.isInitialized) wearable.onBluetoothPermissionResult(granted)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Must be called before super.onCreate(); shows the system splash
        // (the activity theme is @style/Theme.App.Starting) until the app is up.
        installSplashScreen()
        AppLogger.initialize(BuildConfig.DEBUG)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.light(
                Bone.Paper.toArgb(),
                Bone.Edge.toArgb(),
            ),
        )
        val startMock = (intent.getBooleanExtra("mock_glasses", false) || intent.hasExtra("mock_glasses")
                || intent.getBooleanExtra("mwdat_ui_testing", false) || intent.hasExtra("mwdat_ui_testing"))
                && BuildConfig.DEBUG
        // DAT initialization is deferred to Connect, after Bluetooth permission.
        wearable = AndroidWearableCapture(this, startMockServer = startMock)
        wearable.attach(this)
        wearable.requestBluetoothPermission = { bluetoothPermission.launch(android.Manifest.permission.BLUETOOTH_CONNECT) }
        wearable.requestCameraPermission = {
            if (pendingGlassesPermission != null) false else {
                val answer = kotlinx.coroutines.CompletableDeferred<Boolean>()
                pendingGlassesPermission = answer
                try {
                    try {
                        glassesPermission.launch(com.meta.wearable.dat.core.types.Permission.CAMERA)
                    } catch (failure: Exception) {
                        pendingGlassesPermission = null
                        throw failure
                    }
                    answer.await()
                } finally {
                    // Keep the slot until the activity result returns: cancelling a
                    // connection must not let an old permission result grant a new one.
                    answer.cancel()
                }
            }
        }
        voice = AndroidVoiceEntry(this)
        val initialBytes = consumeCaptureBytes(intent)
            ?: intent.getByteArrayExtra("glasses_capture_bytes")
        val waitingListCapture = intent.getBooleanExtra(EXTRA_WAITING_LIST_CAPTURE, false)
        graph = AppGraph(
            AndroidServices(this),
            SystemClock(),
            initialCaptureBytes = initialBytes,
            initialCaptureOpenSheet = !waitingListCapture,
        )
        val camera = AndroidCamera(this, this)
        setContent {
            val state by graph.model.state.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val night = when (state.theme) {
                AppSettings.Theme.DARK -> true
                AppSettings.Theme.LIGHT -> false
                AppSettings.Theme.SYSTEM -> systemDark
            }
            val microphone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
                voice.onPermissionResult(it)
            }
            SideEffect {
                voice.requestPermission = { microphone.launch(android.Manifest.permission.RECORD_AUDIO) }
                enableEdgeToEdge(
                    statusBarStyle = if (night) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT,
                        )
                    },
                    navigationBarStyle = if (night) {
                        SystemBarStyle.dark(Bone.Night.toArgb())
                    } else {
                        SystemBarStyle.light(Bone.Paper.toArgb(), Bone.Edge.toArgb())
                    },
                )
                WindowInsetsControllerCompat(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !night
                    isAppearanceLightNavigationBars = !night
                }
            }

            // The one place a camera is attached to the shared UI. Every other
            // target leaves the local empty and gets the ruled plate.
            CompositionLocalProvider(
                LocalVoiceEntry provides voice,
                LocalCamera provides camera,
                LocalWearableCapture provides wearable,
                LocalPhotoImageRenderer provides AndroidPhotoImageRenderer,
                // The library, on the one target that has a system picker bound.
                // No storage permission is needed for it: the person hands over a
                // single image rather than opening their library to the app.
                LocalPhotoPicker provides rememberAndroidPhotoPicker(this@MainActivity),
                LocalTripCardImageExporter provides rememberAndroidTripCardImageExporter(this@MainActivity),
                LocalDataArchiveExporter provides rememberAndroidDataArchiveExporter(this@MainActivity),
            ) {
                AriadneApp(
                    model = graph.model,
                    wide = false,
                    reducedMotion = reducedMotion(),
                    // The system back gesture, wired to the app's own stack. When
                    // the stack is empty the handler is disabled and the platform
                    // closes the app, which is what Back at a root destination
                    // should do.
                    onBack = { enabled, onBack ->
                        androidx.activity.compose.BackHandler(enabled = enabled, onBack = onBack)
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val startMock = (intent.getBooleanExtra("mock_glasses", false) || intent.hasExtra("mock_glasses")
                || intent.getBooleanExtra("mwdat_ui_testing", false) || intent.hasExtra("mwdat_ui_testing"))
                && BuildConfig.DEBUG
        if (startMock && ::wearable.isInitialized) {
            wearable.enableMockServer()
        }
        val incomingBytes = consumeCaptureBytes(intent)
            ?: intent.getByteArrayExtra("glasses_capture_bytes")
        if (incomingBytes != null && incomingBytes.isNotEmpty() && ::graph.isInitialized) {
            graph.model.capturePhoto(
                incomingBytes,
                openSheet = !intent.getBooleanExtra(EXTRA_WAITING_LIST_CAPTURE, false),
            )
        }
    }

    /** Consume the widget camera's app-private file without putting image bytes in Binder. */
    private fun consumeCaptureBytes(source: Intent): ByteArray? {
        val path = source.getStringExtra(EXTRA_CAPTURE_FILE)
            ?: return source.getByteArrayExtra(EXTRA_CAPTURE_BYTES)
        val file = File(path)
        return try {
            file.takeIf { it.isFile }?.readBytes()
        } finally {
            file.delete()
        }
    }

    /** The platform's own answer: animator duration scale 0 means "don't". */
    private fun reducedMotion(): Boolean = try {
        Settings.Global.getFloat(
            contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    } catch (e: Settings.SettingNotFoundException) {
        false
    }

    override fun onStop() {
        if (::voice.isInitialized) voice.cancel()
        super.onStop()
    }

    override fun onDestroy() {
        if (::voice.isInitialized) voice.close()
        if (::wearable.isInitialized) wearable.close()
        pendingGlassesPermission?.cancel()
        graph.close()
        super.onDestroy()
    }
}

private class AndroidServices(
    private val activity: ComponentActivity,
) : PlatformServices {
    init {
        com.ariadne.intelligence.SenseModelProvider.defaultLoader = {
            runCatching {
                val w = AndroidServices::class.java.getResourceAsStream("/sense/weights.bin")?.readBytes()
                val m = AndroidServices::class.java.getResourceAsStream("/sense/meta.json")?.bufferedReader()?.readText()
                if (w != null && m != null) Pair(w, m) else null
            }.getOrNull()
        }
    }

    override fun preferredLocales(): List<String> =
        androidx.core.os.ConfigurationCompat.getLocales(activity.resources.configuration).toLanguageTags().split(',')

    override val storageDisclosure: String =
        "Trip records, photos, and notes stay in Ariadne's private app storage on this device. Nothing is synced. Uninstalling removes this data; export a ZIP archive first to keep a copy."

    override val rateDisclosure: String =
        "Ariadne uses fixed reference rates for this MVP. They are not updated online; manual rate corrections stay on this device."

    override fun store(): com.ariadne.store.Store = com.ariadne.store.AriadneStore(
        io = kotlinx.coroutines.Dispatchers.IO,
        driver = openAndroidDatabase(activity, "ariadne.db"),
    )

    override fun recognizer(): TextRecognizer = MlKitTextRecognizer(activity.applicationContext)

    override fun files(): com.ariadne.app.PhotoFiles = AndroidFiles(activity, ::inspectAndroidReceipt)

    override fun clipboard(): com.ariadne.app.Clipboard = AndroidClipboard(activity)

    /**
     * The evening reminder: an alarm the phone keeps after the app is closed.
     *
     * Lazy and single: [AndroidReminders] registers an activity-result launcher, and a
     * launcher may only be registered before the activity is started — and only once.
     */
    private val evening: AndroidReminders by lazy { AndroidReminders(activity) }

    override fun reminders(): com.ariadne.app.Reminders = evening

    override fun reviewManager(): AppReviewManager {
        val manager = ReviewManagerFactory.create(activity.applicationContext)
        return object : AppReviewManager {
            override fun requestReview() {
                manager.requestReviewFlow().addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        manager.launchReviewFlow(activity, task.result)
                            .addOnFailureListener { e -> AppLogger.e("InApp review launch failed", e, "AppReviewManager") }
                    } else {
                        AppLogger.e("InApp review request failed", task.exception, "AppReviewManager")
                    }
                }
            }
        }
    }

    override fun close() = Unit
}

// MlKitTextRecognizer extracted to MlKitTextRecognizer.kt for testability and to keep MainActivity focused on wiring.
