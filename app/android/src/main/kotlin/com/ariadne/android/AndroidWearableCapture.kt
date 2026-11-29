package com.ariadne.android

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.ariadne.app.ui.pages.WearableCapture
import com.meta.wearable.dat.camera.Camera
import com.meta.wearable.dat.camera.addCamera
import com.meta.wearable.dat.camera.types.PhotoData
import com.meta.wearable.dat.camera.types.StreamState
import com.meta.wearable.dat.camera.types.StreamConfiguration
import com.meta.wearable.dat.camera.types.VideoQuality
import com.meta.wearable.dat.core.Wearables
import com.meta.wearable.dat.core.selectors.AutoDeviceSelector
import com.meta.wearable.dat.core.session.DeviceSession
import com.meta.wearable.dat.core.session.DeviceSessionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import com.meta.wearable.dat.core.types.Permission
import com.meta.wearable.dat.core.types.PermissionStatus
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.lang.ref.WeakReference
import java.nio.ByteBuffer

/**
 * The glasses, through Meta's Wearables Device Access Toolkit.
 *
 * The whole point of the app is that a photograph is the note. On glasses you do not
 * even take the phone out: press the shutter in the app (the glasses' own button is
 * not available to a DAT app) and the picture the glasses saw is the one that is
 * filed, on the day it was taken.
 *
 * The pairing is one tap and one trip to Meta AI, and it happens once: [connect] opens
 * Meta AI's registration, and then waits for the SDK to hand back a session. Nothing
 * here is invented — every call is the documented DAT call, in the documented order —
 * but it has not been run against a pair of glasses from this machine.
 *
 * Every call is wrapped, because a missing app registration, glasses that are asleep,
 * or a phone without the Meta AI app must be a sentence in the interface, never a
 * crash and never a shutter that hangs.
 */
public class AndroidWearableCapture(
    private val context: android.content.Context,
    startMockServer: Boolean = false,
) : WearableCapture {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var activity: WeakReference<Activity>? = null
    private var session: DeviceSession? = null
    private var camera: Camera? = null

    private var _mockConnected by mutableStateOf(false)

    /** What the connect panel prints. One word at a time, in the app's voice. */
    public var connectionState: String by mutableStateOf("Not set up")
        private set

    override val status: String get() = connectionState

    override val available: Boolean = true

<<<<<<< HEAD
    override val connected: Boolean get() = _mockConnected || (session != null && camera != null)
=======
    override var connected: Boolean by mutableStateOf(false)
        private set
    override var connecting: Boolean by mutableStateOf(false)
        private set
    public var requestBluetoothPermission: (() -> Unit)? = null
    public var requestCameraPermission: (suspend () -> Boolean)? = null
    private var connectJob: Job? = null
    private var sessionJob: Job? = null
    private var streamJob: Job? = null
    private var generation = 0
>>>>>>> b37c6f76d3849427c761a65ef33dd20c2cfbb197

    init {
        // The mock device (debug builds) needs the same entry point as a real pair.
        if (startMockServer) runCatching { enableMock() }
    }

    /** MainActivity hands itself over so registration has an activity to deep-link into. */
    public fun attach(host: Activity) {
        activity = WeakReference(host)
    }

    private fun host(): Activity? = activity?.get()

    public fun onBluetoothPermissionResult(granted: Boolean) {
        if (!connecting) return // cancelled while the system dialog was open
        connecting = false
        if (granted) connect() else connectionState = "Bluetooth access declined. You can still use the phone camera."
    }

    override fun connect() {
        if (connecting || connected) return
        val host = host() ?: run { connectionState = "Open Ariadne on the phone"; return }
        if (android.os.Build.VERSION.SDK_INT >= 31 &&
            ContextCompat.checkSelfPermission(host, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            connectionState = "Bluetooth permission needed"
            connecting = requestBluetoothPermission != null
            try { requestBluetoothPermission?.invoke() } catch (_: Exception) {
                connecting = false
                connectionState = "Could not request Bluetooth access. Open Ariadne and try again."
            }
            return
        }
        disconnect()
        val attempt = generation
        connecting = true
        connectionState = "Pairing in Meta AI"
        try {
            val initialized = Wearables.initialize(context.applicationContext)
                .fold(onSuccess = { true }, onFailure = { _, _ -> false })
            if (!initialized) {
                connecting = false
                connectionState = "Meta could not initialize. Check Bluetooth access and try again."
                return
            }
            Wearables.startRegistration(host)
        } catch (_: Exception) {
            connecting = false
            connectionState = "Could not open Meta AI. Check its installation and app registration."
            return
        }
        connectJob = scope.launch {
            try {
                repeat(45) {
                    val created = Wearables.createSession(AutoDeviceSelector())
                        .fold(onSuccess = { it }, onFailure = { _, _ -> null })
                    if (created != null) {
                        if (attempt != generation) { runCatching { created.stop() }; return@launch }
                        startSession(created, attempt)
                        return@launch
                    }
                    delay(2000)
                }
                connecting = false
                connectionState = "No glasses answered. Check Meta AI and try again."
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) {
                connecting = false
                connectionState = "Connection failed. Check Meta AI and try again."
            }
        }
    }

    override fun disconnect() {
<<<<<<< HEAD
        runCatching {
            val cam = camera
            if (cam != null) {
                val streamObj = (cam as Any).javaClass.getMethod("getStream").invoke(cam)
                streamObj?.let { (it as Any).javaClass.getMethod("stop").invoke(it) }
            }
        }
        runCatching { session?.stop() }
        camera = null
        session = null
        _mockConnected = false
=======
        generation++
        connectJob?.cancel()
        sessionJob?.cancel()
        streamJob?.cancel()
        runCatching { camera?.stream?.stop() }
        runCatching { session?.stop() }
        camera = null
        session = null
        connected = false
        connecting = false
>>>>>>> b37c6f76d3849427c761a65ef33dd20c2cfbb197
        connectionState = "Not paired"
    }

    public fun close() {
        disconnect()
        scope.cancel()
        activity = null
        requestBluetoothPermission = null
        requestCameraPermission = null
    }

    /**
     * One photograph, from the glasses.
     *
     * Returns null when there is no stream or the glasses refused — the caller treats
     * a null as *nothing was taken* and leaves the day alone.
     */
    override suspend fun capture(): ByteArray? = withContext(Dispatchers.IO) {
<<<<<<< HEAD
        val bytesFromCamera = runCatching {
            val cam = camera ?: return@runCatching null
            val streamObj = (cam as Any).javaClass.getMethod("getStream").invoke(cam) ?: return@runCatching null
            val captureMethod = (streamObj as Any).javaClass.getMethod("capturePhoto")
            val photoResult = captureMethod.invoke(streamObj)
=======
        val stream = camera?.stream ?: return@withContext null
        try {
>>>>>>> b37c6f76d3849427c761a65ef33dd20c2cfbb197
            var bytes: ByteArray? = null
            if (photoResult != null) {
                when (photoResult) {
                    is PhotoData.Bitmap -> bytes = photoResult.bitmap.toJpeg()
                    is PhotoData.HEIC -> bytes = photoResult.data.asBytes()
                }
            }
            bytes
<<<<<<< HEAD
        }.getOrNull()

        if (bytesFromCamera != null && bytesFromCamera.isNotEmpty()) {
            return@withContext bytesFromCamera
        }

        if (_mockConnected && BuildConfig.DEBUG) {
            return@withContext generateMockPhotoBytes()
        }

        null
=======
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { null }
>>>>>>> b37c6f76d3849427c761a65ef33dd20c2cfbb197
    }

    // ── the session ────────────────────────────────────────────────────────────

    private fun startSession(created: DeviceSession, attempt: Int) {
        session = created
        connectionState = "Connecting"
        sessionJob = scope.launch {
            try {
                val started = withTimeoutOrNull(90_000) {
                    created.state.first { it == DeviceSessionState.STARTED }
                }
                if (started == null) {
                    disconnect()
                    connectionState = "Glasses did not start. Try connecting again."
                    return@launch
                }
                val permitted = Wearables.checkPermissionStatus(Permission.CAMERA)
                    .getOrDefault(PermissionStatus.Denied) == PermissionStatus.Granted
                if (!permitted) {
                    connectionState = "Allow glasses camera access in Meta AI"
                    val granted = withTimeoutOrNull(90_000) { requestCameraPermission?.invoke() == true } == true
                    if (!granted) {
                        disconnect()
                        connectionState = "Glasses camera access was not granted. You can still use the phone."
                        return@launch
                    }
                }
                if (attempt != generation) return@launch
                attachCamera(created)
                created.state.collect { state ->
                    if (state == DeviceSessionState.STOPPED && attempt == generation) disconnect()
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) {
                disconnect()
                connectionState = "Glasses connection failed. Try again."
            }
        }
        try { created.start() } catch (_: Exception) {
            disconnect()
            connectionState = "Glasses could not start. Try again."
        }
    }

    private suspend fun attachCamera(active: DeviceSession) {
        val attached = active.addCamera(StreamConfiguration(videoQuality = VideoQuality.MEDIUM, frameRate = 24))
            .fold(onSuccess = { it }, onFailure = { _, _ -> null })
        if (attached == null) {
            disconnect()
            connectionState = "Glasses camera refused. Try connecting again."
            return
        }
        camera = attached
        val accepted = attached.stream.start().fold(onSuccess = { true }, onFailure = { _, _ -> false })
        if (!accepted) {
            disconnect()
            connectionState = "Stream refused. Try connecting again."
            return
        }
        val live = withTimeoutOrNull(30_000) {
            attached.stream.state.first { it == StreamState.STREAMING }
        }
        if (live == null) {
            disconnect()
            connectionState = "Glasses stream did not start. Try again."
            return
        }
        streamJob = scope.launch {
            attached.stream.state.collect { state ->
                connected = state == StreamState.STREAMING
                when (state) {
                    StreamState.STREAMING -> { connecting = false; connectionState = "Connected" }
                    StreamState.STOPPED, StreamState.CLOSED -> {
                        disconnect()
                        connectionState = "Glasses stream stopped. Connect again or use the phone."
                    }
                    else -> { connecting = true; connectionState = "Glasses stream paused or starting" }
                }
            }
        }
    }

    /** Kept for the `mock_glasses` intent extra: a debug build can start the mock server. */
    public fun enableMockServer() {
        enableMock()
    }

    private fun enableMock() {
        if (!BuildConfig.DEBUG) return
        runCatching {
            val mockClass = runCatching { Class.forName("com.meta.wearable.dat.mockdevice.MockDevice") }.getOrNull()
            val startMethod = mockClass?.methods?.firstOrNull { it.name == "startTestServer" || it.name == "startServer" }
            startMethod?.invoke(null, context)
        }
        _mockConnected = true
        connectionState = "Connected"
    }

    private fun generateMockPhotoBytes(): ByteArray? = runCatching {
        val bitmap = Bitmap.createBitmap(1600, 1600, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.WHITE)

        val paint = android.graphics.Paint().apply {
            color = android.graphics.Color.BLACK
            textSize = 64f
            isAntiAlias = true
        }
        canvas.drawText("META AI GLASSES PHOTO", 250f, 800f, paint)

        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
        bitmap.recycle()
        out.toByteArray()
    }.getOrNull()

    private fun Bitmap.toJpeg(): ByteArray? = runCatching {
        val out = ByteArrayOutputStream()
        compress(Bitmap.CompressFormat.JPEG, 88, out)
        out.toByteArray()
    }.getOrNull()

    private fun ByteBuffer.asBytes(): ByteArray {
        val copy = duplicate()
        val bytes = ByteArray(copy.remaining())
        copy.get(bytes)
        return bytes
    }
}
