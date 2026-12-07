package com.ariadne.desktop

import com.ariadne.app.PhotoFiles
import com.ariadne.app.PhotoNaming
import com.ariadne.app.RecoverablePhoto
import com.ariadne.model.LocalDay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files

/** Receipt photographs stored beside the desktop database in Ariadne's private folder. */
internal class DesktopFiles(private val root: File) : PhotoFiles {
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
        if (file == null || !file.isFile || file.length() > MAX_COMPRESSED_IMAGE_BYTES || !file.hasSafeImageBounds())
            return@withContext com.ariadne.model.PhotoEvidence(false)
        runCatching {
            javax.imageio.ImageIO.createImageInputStream(file).use { input ->
                val reader = javax.imageio.ImageIO.getImageReaders(input).next()
                try {
                    reader.input = input
                    val step = (maxOf(reader.getWidth(0), reader.getHeight(0)) / 1600).coerceAtLeast(1)
                    val params = reader.defaultReadParam.apply { setSourceSubsampling(step, step, 0, 0) }
                    val image = reader.read(0, params)
                    com.ariadne.model.ReceiptFingerprint.fromArgb(image.width, image.height, image::getRGB)
                } finally { reader.dispose() }
            }
        }.getOrDefault(com.ariadne.model.PhotoEvidence(false))
    }

    override suspend fun delete(path: String): Unit = withContext(Dispatchers.IO) {
        val file = requireNotNull(safeFile(path)) { "Photo path escapes private storage" }
        // Unlike File.exists()/delete(), this distinguishes absence from permission/I/O failure.
        Files.deleteIfExists(file.toPath())
        Unit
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
        Unit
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
        if (!root.exists()) 0L else root.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
