package com.ariadne.audit

import android.content.Context
import com.ariadne.android.AndroidFiles
import com.ariadne.model.LocalDay
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import kotlin.test.*

/** Host test of the real AndroidFiles implementation; the Context is a file-root stub. */
class AndroidFileAlgorithmTest {
    @Test fun android_file_algorithm_recovers_and_propagates_real_filesystem_failures() = runBlocking {
        val root = Files.createTempDirectory("ariadne-android-files-").toFile()
        try {
            val files = AndroidFiles(Context(root))
            val day = LocalDay.of(2026, 11, 28)
            val path = files.write("trip", day, "one", byteArrayOf(1, 2))
            assertTrue(path.startsWith(File(root, "photographs").canonicalPath + File.separator))
            assertContentEquals(byteArrayOf(1, 2), files.read(path))
            assertEquals(1, files.recoverablePhotos().size)
            files.markForDeletion(path)
            assertTrue(files.recoverablePhotos().single().deleting)
            files.delete(path); files.finishDeletion(path)
            assertTrue(files.recoverablePhotos().isEmpty())
            assertTrue(runCatching { files.write("../outside", day, "x", byteArrayOf(1)) }.isFailure)
            val directory = File(root, "photographs/trip/${day.iso}/directory.jpg").apply { mkdirs() }
            File(directory, "keep").writeText("do not delete")
            assertTrue(runCatching { files.delete(directory.path) }.isFailure)
            assertTrue(File(directory, "keep").isFile)
        } finally { root.deleteRecursively() }
    }
}
