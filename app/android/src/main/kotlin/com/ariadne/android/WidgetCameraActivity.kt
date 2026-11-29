package com.ariadne.android

import android.content.Intent
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import java.io.File

/**
 * A tiny trampoline because a Glance widget cannot host CameraX's live preview.
 * The platform camera writes its full-resolution image to a temporary app-owned
 * file; we hand the bytes to the normal photo pipeline, which files it in the
 * waiting list without opening a sheet.
 */
class WidgetCameraActivity : ComponentActivity() {
    private var cameraOpened = false
    private var photoFile: File? = null
    private val cameraLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        handleCameraResult(result.resultCode)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cameraOpened = savedInstanceState?.getBoolean(STATE_CAMERA_OPENED) == true
        photoFile = savedInstanceState?.getString(STATE_PHOTO_PATH)?.let(::File)
        if (!cameraOpened) launchCamera()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(STATE_CAMERA_OPENED, cameraOpened)
        outState.putString(STATE_PHOTO_PATH, photoFile?.absolutePath)
        super.onSaveInstanceState(outState)
    }

    private fun launchCamera() {
        if (cameraOpened) return
        cameraOpened = true
        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        if (intent.resolveActivity(packageManager) == null) {
            finish()
            return
        }
        val output = File(cacheDir, "widget-${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", output)
        photoFile = output
        intent.putExtra(MediaStore.EXTRA_OUTPUT, uri)
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        cameraLauncher.launch(intent)
    }

    private fun handleCameraResult(resultCode: Int) {
        var handedOff = false
        if (resultCode == RESULT_OK) {
            val output = photoFile?.takeIf { it.isFile && it.length() > 0L }
            if (output != null) {
                handedOff = true
                startActivity(
                    Intent(this, MainActivity::class.java)
                        .putExtra(MainActivity.EXTRA_CAPTURE_FILE, output.absolutePath)
                        .putExtra(MainActivity.EXTRA_WAITING_LIST_CAPTURE, true)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                )
            }
        }
        if (!handedOff) photoFile?.delete()
        finish()
    }

    companion object {
        private const val STATE_CAMERA_OPENED = "camera_opened"
        private const val STATE_PHOTO_PATH = "photo_path"
    }
}
