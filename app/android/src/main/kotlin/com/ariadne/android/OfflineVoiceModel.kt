package com.ariadne.android

import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/** Installs only the pinned, bundled model. No URL, remote download, or cloud fallback. */
public object OfflineVoiceModel {
    public const val Asset: String = "voice/vosk-model-small-en-us-0.15.zip"
    public const val Sha256: String = "30f26242c4eb449f948e42cb302dd7a686cb29a3423a8367f99ff41780942498"
    private const val Prefix = "vosk-model-small-en-us-0.15/"
    private val lock = Any()

    public fun install(root: File, archive: () -> InputStream): File = synchronized(lock) {
        root.mkdirs()
        val destination = File(root, "vosk-en-0.15")
        if (File(destination, ".ready").takeIf { it.isFile }?.readText() == Sha256 &&
            File(destination, "am/final.mdl").length() == 15962575L &&
            File(destination, "graph/Gr.fst").isFile) return@synchronized destination
        val digest = MessageDigest.getInstance("SHA-256")
        archive().use { input ->
            val buffer = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val count = input.read(buffer)
                if (count == -1) break
                total += count
                require(total <= 42_000_000) { "Unexpected voice model size" }
                digest.update(buffer, 0, count)
            }
        }
        require(digest.digest().joinToString("") { "%02x".format(it) } == Sha256) { "Voice model integrity check failed" }
        val staging = File(root, "vosk-en-0.15.installing")
        staging.deleteRecursively(); check(staging.mkdirs())
        try {
            extract(archive(), staging)
            check(File(staging, "am/final.mdl").isFile && File(staging, "conf/model.conf").isFile)
            File(staging, ".ready").writeText(Sha256)
            if (destination.exists()) check(destination.deleteRecursively())
            check(staging.renameTo(destination)) { "Could not install the local voice model" }
            destination
        } catch (failure: Throwable) {
            staging.deleteRecursively()
            throw failure
        }
    }

    /** Kept independently testable for traversal, expansion and interrupted-install cases. */
    internal fun extract(input: InputStream, target: File) {
        val safeRoot = target.canonicalFile.path + File.separator
        var bytes = 0L
        var entries = 0
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                require(++entries <= 64 && entry.name.startsWith(Prefix)) { "Unexpected voice archive entry" }
                val relative = entry.name.removePrefix(Prefix)
                if (relative.isEmpty()) continue
                require(!relative.split('/').contains("..") && !relative.contains('\\')) { "Unsafe voice archive path" }
                val output = File(target, relative).canonicalFile
                require(output.path.startsWith(safeRoot)) { "Unsafe voice archive path" }
                if (entry.isDirectory) output.mkdirs() else {
                    output.parentFile!!.mkdirs()
                    output.outputStream().use { stream ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val count = zip.read(buffer)
                            if (count == -1) break
                            bytes += count
                            require(bytes <= 80_000_000) { "Voice model expands beyond budget" }
                            stream.write(buffer, 0, count)
                        }
                    }
                }
                zip.closeEntry()
            }
        }
    }
}
