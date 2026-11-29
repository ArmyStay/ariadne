package com.ariadne.android

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File

/**
 * A tiny trampoline because a Glance widget cannot host CameraX's live preview.
 * The platform camera writes its full-resolution image to a temporary app-owned
 * file; we hand the bytes to the normal photo pipeline, which files it in the
 * waiting list without opening a sheet.
 */
class WidgetCameraActivity : Activity() {
    private var cameraOpened = false
    private var photoFile: File? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        launchCamera()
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
        startActivityForResult(intent, REQUEST_CAPTURE)
    }

    @Deprecated("The platform camera intent uses the legacy activity result contract.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        var handedOff = false
        if (requestCode == REQUEST_CAPTURE && resultCode == RESULT_OK) {
            val output = photoFile?.takeIf { it.isFile && it.length() > 0L }
            if (output != null) {
                handedOff = true
                startActivity(
                    Intent(this, MainActivity::class.java)
                        .putExtra(MainActivity.EXTRA_CAPTURE_FILE, photoFile?.absolutePath)
                        .putExtra(MainActivity.EXTRA_WAITING_LIST_CAPTURE, true)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                )
            }
        }
        if (!handedOff) photoFile?.delete()
        finish()
    }

    companion object {
        private const val REQUEST_CAPTURE = 4201
    }
}
