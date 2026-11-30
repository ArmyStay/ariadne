package com.ariadne.android

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.core.Preview as CameraXPreview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ariadne.app.ui.pages.CameraBinding
import com.ariadne.app.ui.pages.ViewfinderPlate
import com.ariadne.design.Label
import com.ariadne.design.Paper
import com.ariadne.design.QuietAction
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executor

/**
 * The Android camera: CameraX, bound to the activity's lifecycle.
 *
 * Three things this has to get right, in order of how badly they break:
 *
 * 1. **Permission.** Asked on first entry to the shutter, not at launch. If it is
 *    refused, the page keeps drawing the ruled plate and the caption says so —
 *    the app remains completely usable, which is the whole product's stance.
 *
 * 2. **The lifecycle.** A camera held open when the page leaves is a battery
 *    drain and, on some devices, a sensor that stays warm. The binding unbinds on
 *    dispose, not on process death.
 *
 * 3. **The bytes.** CameraX hands over a JPEG in a `ImageProxy` whose rotation
 *    depends on the sensor, not the screen. It is decoded, rotated to match what
 *    the person saw, and re-encoded at a bounded size — a 12MP frame is 4MB, and
 *    a receipt does not need 12MP to be legible.
 */
public class AndroidCamera(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner,
) : CameraBinding {
    private var permission by mutableStateOf(hasPermission())
    private var ready by mutableStateOf(false)
    override var capturing: Boolean by mutableStateOf(false)
        private set
    override var status: String by mutableStateOf("Camera access needed")
        private set
    override val available: Boolean get() = permission && ready

    private var imageCapture: ImageCapture? = null
    private var provider: ProcessCameraProvider? = null
    private var deliver: ((ByteArray) -> Unit)? = null
    private class PreviewSession(var active: Boolean = true)
    private var boundSession: PreviewSession? = null
    private val preferences = context.getSharedPreferences("camera-permission", Context.MODE_PRIVATE)

    private fun hasPermission(): Boolean = ContextCompat.checkSelfPermission(
        context, Manifest.permission.CAMERA,
    ) == PackageManager.PERMISSION_GRANTED
    private fun hasHardware(): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)

    public fun permissionGranted() { permission = hasPermission() }

    @Composable
    override fun Preview(paper: Paper, modifier: Modifier, onFrame: (ByteArray) -> Unit) {
        val owner = LocalLifecycleOwner.current
        var retry by remember { mutableStateOf(0) }
        var promptPending by remember { mutableStateOf(false) }
        val frame = androidx.compose.runtime.rememberUpdatedState(onFrame)
        val session = remember(permission, retry) { PreviewSession() }
        val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            promptPending = false
            permission = granted
            status = if (granted) "Starting camera…" else "Camera access declined"
        }
        fun requestAccess() {
            promptPending = true
            preferences.edit().putBoolean("asked", true).apply()
            ask.launch(Manifest.permission.CAMERA)
        }
        // First entry only, never at app launch. After denial the person chooses
        // Retry or Settings; Library and manual entry remain available throughout.
        LaunchedEffect(Unit) {
            permission = hasPermission()
            status = when {
                !hasHardware() -> "No camera on this device"
                permission -> "Starting camera…"
                else -> "Camera access needed"
            }
            if (hasHardware() && !permission && !preferences.getBoolean("asked", false)) requestAccess()
        }
        DisposableEffect(owner) {
            val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                    permission = hasPermission()
                    if (permission) status = if (ready) "Camera ready" else "Starting camera…"
                }
            }
            owner.lifecycle.addObserver(observer)
            onDispose { owner.lifecycle.removeObserver(observer) }
        }
        DisposableEffect(session) {
            onDispose {
                session.active = false
                if (boundSession === session) {
                    provider?.unbindAll()
                    imageCapture = null
                    deliver = null
                    ready = false
                    capturing = false
                    boundSession = null
                }
            }
        }
        Box(modifier) {
            if (!available) {
                ViewfinderPlate(paper, Modifier.fillMaxSize(), marks = false)
            }
            if (permission && hasHardware()) {
                androidx.compose.runtime.key(session) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            PreviewView(ctx).apply {
                                scaleType = PreviewView.ScaleType.FILL_CENTER
                                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                bind(ctx, this, session) { bytes -> if (session.active) frame.value(bytes) }
                            }
                        },
                    )
                }
            }
            // Keep the viewfinder quiet while the OS permission dialog or CameraX startup
            // is in flight — never draw a white paper card over the dark viewfinder.
            if (!available && !promptPending && !(permission && status == "Starting camera…")) {
                val onDark = Color.White.copy(alpha = 0.88f)
                val mutedOnDark = Color.White.copy(alpha = 0.68f)
                Column(
                    Modifier.align(Alignment.Center).padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Label(status, paper, color = mutedOnDark)
                    Spacer(Modifier.height(8.dp))
                    if (hasHardware() && !permission) {
                        QuietAction("Allow camera", paper, { requestAccess() }, color = onDark)
                        QuietAction("Permission settings", paper, {
                            context.startActivity(android.content.Intent(
                                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                android.net.Uri.parse("package:${context.packageName}"),
                            ))
                        }, color = mutedOnDark)
                    } else if (hasHardware()) {
                        QuietAction("Retry camera", paper, { retry++ }, color = onDark)
                    }
                }
            }
        }
    }

    private fun bind(context: Context, view: PreviewView, session: PreviewSession, sink: (ByteArray) -> Unit) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            // Permission, skip, close, rotation, or leaving for manual entry can
            // dispose this preview before CameraX finishes obtaining its provider.
            if (!session.active) return@addListener
            try {
                val cameraProvider = future.get()
                val preview = CameraXPreview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
                val capture = ImageCapture.Builder()
                    .setResolutionSelector(
                        ResolutionSelector.Builder().setResolutionStrategy(
                            ResolutionStrategy(android.util.Size(1600, 1600),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
                        ).build(),
                    )
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
                val selector = if (cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA))
                    CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                provider = cameraProvider
                boundSession = session
                imageCapture = capture
                deliver = sink
                ready = true
                status = "Camera ready"
            } catch (_: Exception) {
                ready = false
                imageCapture = null
                status = "Camera unavailable — retry or use Library"
            }
        }, mainExecutor(context))
    }

    override fun capture() {
        if (capturing) return
        val capture = imageCapture ?: return
        val session = boundSession ?: return
        val sink = deliver ?: return
        capturing = true
        status = "Taking photo…"
        try {
            capture.takePicture(mainExecutor(context), object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    if (!session.active) { image.close(); return }
                    // Decoding/rotation stays off the UI thread; only delivery and
                    // observable camera state are changed on the main executor.
                    Thread {
                        val bytes = try {
                            image.toJpeg(image.imageInfo.rotationDegrees)
                        } catch (_: Exception) { null }
                        finally { image.close() }
                        mainExecutor(context).execute {
                            if (session.active) {
                                capturing = false
                                if (bytes != null && bytes.isNotEmpty()) {
                                    status = "Camera ready"
                                    sink(bytes)
                                } else status = "Photo could not be read — try again"
                            }
                        }
                    }.start()
                }
                override fun onError(exception: ImageCaptureException) {
                    if (session.active) {
                        capturing = false
                        status = "Photo failed — try again"
                    }
                }
            })
        } catch (_: Exception) {
            capturing = false
            status = "Photo failed — try again"
        }
    }
}

/**
 * ImageProxy to JPEG bytes, rotated and bounded.
 *
 * CameraX's `imageProxy.planes[0].buffer` is a JPEG only when the format is
 * JPEG; anything else is converted here, because binding a format the sensor
 * chose not to give is a crash on the first device that disagrees.
 */
private fun ImageProxy.toJpeg(rotation: Int, maxEdge: Int = 1600): ByteArray? {
    // ImageCapture hands back JPEG by default; anything else is a binding the
    // sensor disagreed with, and decoding it as JPEG would produce noise.
    if (format != android.graphics.ImageFormat.JPEG) return null
    val buffer = planes[0].buffer
    if (buffer.remaining().toLong() > MAX_COMPRESSED_IMAGE_BYTES) return null
    val raw = ByteArray(buffer.remaining()).also { buffer.get(it) }
    if (!raw.hasSafeImageBounds()) return null
    val decoded = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return null

    val scaled = scaleDown(decoded, maxEdge)
    val rotated = if (rotation == 0) scaled else Bitmap.createBitmap(
        scaled,
        0,
        0,
        scaled.width,
        scaled.height,
        Matrix().apply { postRotate(rotation.toFloat()) },
        true,
    )

    val out = ByteArrayOutputStream()
    rotated.compress(Bitmap.CompressFormat.JPEG, 88, out)
    if (rotated !== decoded) rotated.recycle()
    if (scaled !== decoded && scaled !== rotated) scaled.recycle()
    decoded.recycle()
    return out.toByteArray()
}

internal fun scaleDown(bitmap: Bitmap, maxEdge: Int): Bitmap {
    val longEdge = maxOf(bitmap.width, bitmap.height)
    if (longEdge <= maxEdge) return bitmap
    val ratio = maxEdge.toFloat() / longEdge
    return Bitmap.createScaledBitmap(
        bitmap,
        (bitmap.width * ratio).toInt().coerceAtLeast(1),
        (bitmap.height * ratio).toInt().coerceAtLeast(1),
        true,
    )
}

private fun mainExecutor(context: Context): Executor =
    ContextCompat.getMainExecutor(context)
