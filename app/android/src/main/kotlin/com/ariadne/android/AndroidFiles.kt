package com.ariadne.android

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import com.ariadne.app.Clipboard
import com.ariadne.app.PhotoFiles
import com.ariadne.app.PhotoNaming
import com.ariadne.app.RecoverablePhoto
import com.ariadne.model.LocalDay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files

/**
 * Photographs in the app's private folder.
 *
 * `filesDir/photographs/<tripId>/<day>/<captureId>.jpg` — never the shared
 * gallery, never external storage, so no other app can read them without root and
 * an uninstall takes them with it. That is a deliberate cost: the photographs are
 * not backed up by the phone's photo backup, because backing them up is exactly
 * the thing this app promises not to do.
 */
public class AndroidFiles(private val context: Context,
    private val inspectPhoto: (ByteArray) -> com.ariadne.model.PhotoEvidence = { com.ariadne.model.PhotoEvidence(false) },
) : PhotoFiles {

    private val root: File get() = File(context.filesDir, "photographs").apply { mkdirs() }

    override suspend fun write(
        tripId: String,
        day: LocalDay,
        id: String,
        bytes: ByteArray,
    ): String = withContext(Dispatchers.IO) {
        val file = requireNotNull(safeFile(File(root, PhotoNaming.relative(tripId, day, id)).path)) {
            "Photo path escapes private storage"
        }
        check(!file.exists()) { "A photograph with this id already exists" }
        val parent = checkNotNull(file.parentFile) { "Parent directory must not be null" }
        check(parent.isDirectory || parent.mkdirs()) { "Cannot create photo directory" }
        val temp = requireNotNull(safeFile(file.path + ".part"))
        // fsync the bytes before publishing the final name. Rename failure is failure,
        // never a fallback direct write that could expose a half-JPEG to recovery.
        FileOutputStream(temp).use { stream -> stream.write(bytes); stream.fd.sync() }
        check(temp.renameTo(file)) { "Cannot publish photograph" }
        file.canonicalPath
    }

    override suspend fun read(path: String): ByteArray? = withContext(Dispatchers.IO) {
        val file = safeFile(path) ?: return@withContext null
        if (file.isFile) file.readBytes() else null
    }

    override suspend fun evidence(path: String): com.ariadne.model.PhotoEvidence = withContext(Dispatchers.IO) {
        val file = safeFile(path)
        if (file == null || !file.isFile || file.length() > 20L * 1024 * 1024) com.ariadne.model.PhotoEvidence(false)
        else inspectPhoto(file.readBytes())
    }

    override suspend fun delete(path: String): Unit = withContext(Dispatchers.IO) {
        val file = requireNotNull(safeFile(path)) { "Photo path escapes private storage" }
        // Unlike File.exists()/delete(), this distinguishes absence from permission/I/O failure.
        Files.deleteIfExists(file.toPath())
    }

    override suspend fun markForDeletion(path: String): Unit = withContext(Dispatchers.IO) {
        val file = requireNotNull(safeFile(path)) { "Photo path escapes private storage" }
        val marker = requireNotNull(safeFile(file.path + ".delete"))
        val markerParent = checkNotNull(marker.parentFile) { "Parent directory must not be null" }
        check(markerParent.isDirectory || markerParent.mkdirs()) { "Cannot record deletion" }
        FileOutputStream(marker).use { it.fd.sync() }
    }

    override suspend fun finishDeletion(path: String): Unit = withContext(Dispatchers.IO) {
        val marker = requireNotNull(safeFile(path + ".delete"))
        Files.deleteIfExists(marker.toPath())
    }

    override suspend fun recoverablePhotos(): List<RecoverablePhoto> = withContext(Dispatchers.IO) {
        if (!root.exists()) return@withContext emptyList()
        val found = linkedMapOf<String, RecoverablePhoto>()
        root.walkTopDown().onEnter { dir ->
            dir == root || (safeFile(dir.path) != null && !Files.isSymbolicLink(dir.toPath()))
        }.filter { it.isFile && !Files.isSymbolicLink(it.toPath()) }.forEach { entry ->
            val file = safeFile(entry.path) ?: return@forEach
            if (file.name.endsWith(".part")) {
                Files.delete(file.toPath())
                return@forEach
            }
            val deleting = file.name.endsWith(".jpg.delete")
            if (!deleting && !file.name.endsWith(".jpg")) return@forEach
            val photo = if (deleting) File(file.path.removeSuffix(".delete")) else file
            val parts = photo.relativeTo(root.canonicalFile).invariantSeparatorsPath.split('/')
            if (parts.size != 3) return@forEach
            val day = LocalDay.parseOrNull(parts[1]) ?: return@forEach
            val id = parts[2].removeSuffix(".jpg")
            if (runCatching { PhotoNaming.relative(parts[0], day, id) }.isFailure) return@forEach
            val key = photo.canonicalPath
            val candidate = RecoverablePhoto(parts[0], day, id, key, file.lastModified(), deleting)
            if (deleting || found[key]?.deleting != true) found[key] = candidate
        }
        found.values.toList()
    }

    private fun safeFile(path: String): File? = runCatching {
        val rootPath = root.canonicalFile.path + File.separator
        File(path).canonicalFile.takeIf { it.path.startsWith(rootPath) }
    }.getOrNull()

    override suspend fun footprintBytes(): Long = withContext(Dispatchers.IO) {
        root.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}

/** The system clipboard, used only by the trip card's share action. */
public class AndroidClipboard(private val context: Context) : Clipboard {
    override fun copy(text: String): Boolean = try {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        manager.setPrimaryClip(ClipData.newPlainText("Ariadne trip card", text))
        true
    } catch (e: Exception) {
        false
    }
}
