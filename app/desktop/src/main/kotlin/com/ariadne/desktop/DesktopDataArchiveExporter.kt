package com.ariadne.desktop

import com.ariadne.app.DataArchiveCodec
import com.ariadne.app.DataArchiveExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicReference
import javax.swing.JFileChooser
import javax.swing.SwingUtilities
import javax.swing.filechooser.FileNameExtensionFilter

internal object DesktopDataArchiveExporter : DataArchiveExporter {
    override val canImportZip: Boolean = true

    override suspend fun saveText(fileName: String, text: String, mime: String): Boolean = saveZip(fileName, text.encodeToByteArray())

    override suspend fun saveZip(fileName: String, bytes: ByteArray): Boolean {
        val extension = fileName.substringAfterLast('.', "zip")
        val selected = AtomicReference<File?>()
        withContext(Dispatchers.IO) {
            SwingUtilities.invokeAndWait {
                val chooser = JFileChooser().apply {
                    dialogTitle = "Save Ariadne export"
                    selectedFile = File(fileName)
                    fileFilter = FileNameExtensionFilter("Ariadne $extension", extension)
                }
                if (chooser.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) {
                    selected.set(chooser.selectedFile)
                }
            }
        }
        val picked = selected.get() ?: return false
        val target = picked.let {
            if (it.extension.equals(extension, ignoreCase = true)) it else File(it.parentFile, "${it.name}.$extension")
        }
        withContext(Dispatchers.IO) { target.writeBytes(bytes) }
        return true
    }

    override suspend fun pickZip(): ByteArray? {
        val selected = AtomicReference<File?>()
        withContext(Dispatchers.IO) {
            SwingUtilities.invokeAndWait {
                val chooser = JFileChooser().apply {
                    dialogTitle = "Restore Ariadne ZIP archive"
                    fileFilter = FileNameExtensionFilter("Ariadne ZIP archive (*.zip)", "zip")
                }
                if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                    selected.set(chooser.selectedFile)
                }
            }
        }
        val picked = selected.get() ?: return null
        return withContext(Dispatchers.IO) {
            require(picked.isFile && picked.length() in 22L..DataArchiveCodec.MAX_ARCHIVE_BYTES.toLong()) {
                "The selected file is not a valid Ariadne ZIP archive."
            }
            picked.readBytes()
        }
    }
}
