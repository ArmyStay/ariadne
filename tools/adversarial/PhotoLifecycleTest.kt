package com.ariadne.audit

import com.ariadne.app.*
import com.ariadne.desktop.DesktopFiles
import com.ariadne.model.*
import com.ariadne.queue.Outbox
import com.ariadne.store.*
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlin.test.*

class PhotoLifecycleTest {
    private val day = LocalDay.of(2026, 11, 28)
    private suspend fun store(): InMemoryStore = InMemoryStore().also {
        it.createTrip(Trip("trip", "Offline", day, day, CurrencyCode.of("INR"), CurrencyCode.of("INR")))
    }

    @Test fun restore_cancels_a_leftover_deletion_intent_before_republishing() = runBlocking {
        val root = Files.createTempDirectory("ariadne-restore-marker-").toFile()
        try {
            val store = store(); val disk = DesktopFiles(root); val outbox = Outbox(store) { 0 }
            val original = Capture("one", "trip", day, disk.write("trip", day, "one", byteArrayOf(9)),
                1, CaptureState.ARCHIVED, note = "Retain metadata")
            store.insert(original)
            var failCleanup = true
            val files = object : PhotoFiles by disk {
                override suspend fun finishDeletion(path: String) {
                    if (failCleanup) error("cleanup denied")
                    disk.finishDeletion(path)
                }
            }
            val lifecycle = PhotoLifecycle(store, files, outbox)
            val deleted = lifecycle.deleteForRestore("one")
            assertNull(store.findById("one"))
            assertTrue(File(original.photoPath + ".delete").isFile)
            assertTrue(runCatching { lifecycle.restore(deleted) }.isFailure)
            failCleanup = false
            assertEquals(original, lifecycle.restore(deleted))
            assertEquals(0, lifecycle.recover())
            assertEquals(original, store.findById("one"))
            assertContentEquals(byteArrayOf(9), disk.read(original.photoPath))
        } finally { root.deleteRecursively() }
    }

    @Test fun restore_can_retry_a_row_failure_without_overwriting_or_losing_bytes() = runBlocking {
        val root = Files.createTempDirectory("ariadne-restore-retry-").toFile()
        try {
            val actual = store(); val files = DesktopFiles(root)
            val original = Capture("one", "trip", day, files.write("trip", day, "one", byteArrayOf(7)),
                1, CaptureState.CONFIRMED, amountMinor = 700, currency = CurrencyCode.of("INR"),
                note = "original", rateScaled = 1_000_000, rateDate = day)
            actual.insert(original)
            var failInsert = false
            val store = object : Store by actual {
                override suspend fun insert(capture: Capture) {
                    if (failInsert) error("storage busy")
                    actual.insert(capture)
                }
            }
            val lifecycle = PhotoLifecycle(store, files, Outbox(store) { 0 })
            val deleted = lifecycle.deleteForRestore("one")
            failInsert = true
            assertTrue(runCatching { lifecycle.restore(deleted) }.isFailure)
            assertNull(store.findById("one"))
            assertContentEquals(byteArrayOf(7), files.read(original.photoPath))
            failInsert = false
            assertEquals(original, lifecycle.restore(deleted))
            assertEquals(original, store.findById("one"))
            assertTrue(runCatching { lifecycle.restore(deleted) }.isFailure)
            assertEquals(1, store.capturesForTrip("trip").size)
        } finally { root.deleteRecursively() }
    }

    @Test fun undo_never_reinstates_an_old_ocr_claim_or_a_deleted_trip() = runBlocking {
        val store = store(); val outbox = Outbox(store) { 0 }
        val lifecycle = PhotoLifecycle(store, null, outbox)
        store.insert(Capture("one", "trip", day, "demo:one", 1, CaptureState.EXTRACTING))
        val deleted = lifecycle.deleteForRestore("one")
        assertEquals(CaptureState.NEEDS_AMOUNT, lifecycle.restore(deleted).state)
        assertFalse(outbox.completeExtraction("one", com.ariadne.queue.QueueEvent.ExtractionFoundAmount(true)) {
            fail("stale OCR must not write")
        })
        val again = lifecycle.deleteForRestore("one")
        lifecycle.deleteTrip("trip")
        assertTrue(runCatching { lifecycle.restore(again) }.isFailure)
        assertNull(store.findById("one"))
    }

    @Test fun deletion_without_a_readable_restore_copy_is_refused() = runBlocking {
        val store = store()
        val row = Capture("one", "trip", day, "/missing.jpg", 1, CaptureState.CONFIRMED)
        store.insert(row)
        assertTrue(runCatching { PhotoLifecycle(store, null, Outbox(store) { 0 }).deleteForRestore("one") }.isFailure)
        assertEquals(row, store.findById("one"))
    }

    @Test fun orphan_is_recovered_once_and_partial_writes_are_not_photos() = runBlocking {
        val root = Files.createTempDirectory("ariadne-recovery-").toFile()
        try {
            val files = DesktopFiles(root)
            val saved = files.write("trip", day, "complete", byteArrayOf(1, 2, 3))
            File(root, "trip/${day.iso}/incomplete.jpg.part").writeBytes(byteArrayOf(1))
            val store = store()
            val lifecycle = PhotoLifecycle(store, files, Outbox(store) { 0 })
            assertEquals(1, lifecycle.recover())
            assertEquals(0, lifecycle.recover())
            assertEquals(saved, store.findById("complete")?.photoPath)
            assertNull(store.findById("incomplete"))
            assertTrue(root.walk().none { it.name.endsWith(".part") })
        } finally { root.deleteRecursively() }
    }

    @Test fun failed_insert_keeps_complete_photo_for_restart_recovery() = runBlocking {
        val root = Files.createTempDirectory("ariadne-insert-").toFile()
        try {
            val actual = store()
            val broken = object : Store by actual {
                override suspend fun insert(capture: Capture) { error("disk full during insert") }
            }
            val files = DesktopFiles(root)
            val lifecycle = PhotoLifecycle(broken, files, Outbox(broken) { 0 })
            assertTrue(runCatching { lifecycle.persist("trip", day, "one", 1, byteArrayOf(1)) }.exceptionOrNull() is PendingPhotoException)
            assertEquals(1, PhotoLifecycle(actual, files, Outbox(actual) { 0 }).recover())
            assertNotNull(actual.findById("one"))
        } finally { root.deleteRecursively() }
    }

    @Test fun failed_delete_retains_row_trip_bytes_and_retry_intent() = runBlocking {
        val root = Files.createTempDirectory("ariadne-delete-").toFile()
        try {
            val store = store()
            val files = DesktopFiles(root)
            val outbox = Outbox(store) { 0 }
            val normal = PhotoLifecycle(store, files, outbox)
            val row = normal.persist("trip", day, "one", 1, byteArrayOf(1))
            val broken = object : PhotoFiles by files {
                override suspend fun delete(path: String) { error("permission denied") }
            }
            assertTrue(runCatching { PhotoLifecycle(store, broken, outbox).deleteTrip("trip") }.isFailure)
            assertNotNull(store.trip("trip"))
            assertNotNull(store.findById(row.id))
            assertTrue(File(row.photoPath).isFile)
            assertTrue(File(row.photoPath + ".delete").isFile)
            normal.recover()
            assertNull(store.findById(row.id))
            assertFalse(File(row.photoPath).exists())
            assertFalse(File(row.photoPath + ".delete").exists())
            normal.deleteTrip("trip")
            assertNull(store.trip("trip"))
        } finally { root.deleteRecursively() }
    }

    @Test fun deletion_marker_prevents_resurrection_after_row_delete_crash() = runBlocking {
        val root = Files.createTempDirectory("ariadne-tombstone-").toFile()
        try {
            val files = DesktopFiles(root)
            val path = files.write("trip", day, "one", byteArrayOf(1))
            files.markForDeletion(path)
            // Simulate any stop after the durable intent, before bytes/row/marker completion.
            val store = store()
            val lifecycle = PhotoLifecycle(store, files, Outbox(store) { 0 })
            assertEquals(0, lifecycle.recover())
            assertNull(store.findById("one"))
            assertFalse(File(path).exists())
            assertEquals(0, lifecycle.recover())
        } finally { root.deleteRecursively() }
    }

    @Test fun traversal_and_symlink_escape_are_refused() = runBlocking {
        val root = Files.createTempDirectory("ariadne-paths-").toFile()
        val outside = Files.createTempDirectory("ariadne-outside-").toFile()
        try {
            val files = DesktopFiles(root)
            for (bad in listOf("../outside", "/tmp", "a/b", "a\\b", "..", "", "\u0000")) {
                assertTrue(runCatching { files.write(bad, day, "id", byteArrayOf(1)) }.isFailure)
                assertTrue(runCatching { files.write("trip", day, bad, byteArrayOf(1)) }.isFailure)
            }
            Files.createSymbolicLink(File(root, "trip").toPath(), outside.toPath())
            assertTrue(runCatching { files.write("trip", day, "id", byteArrayOf(1)) }.isFailure)
            assertTrue(files.recoverablePhotos().isEmpty())
            assertTrue(outside.listFiles().orEmpty().isEmpty())
            assertTrue(runCatching { files.delete(outside.path) }.isFailure)
        } finally { root.deleteRecursively(); outside.deleteRecursively() }
    }

    @Test fun hard_kill_at_file_boundaries_is_recoverable() = runBlocking {
        for (phase in listOf("partial", "published", "deleting")) {
            val root = Files.createTempDirectory("ariadne-kill-").toFile()
            val ready = File(root, "ready")
            val child = ProcessBuilder(File(System.getProperty("java.home"), "bin/java").path,
                "-cp", System.getProperty("java.class.path"), PhotoCrashChild::class.java.name,
                root.path, phase).inheritIO().start()
            try {
                withTimeout(10_000) { while (!ready.exists()) { check(child.isAlive); delay(10) } }
                child.destroyForcibly()
                assertTrue(child.waitFor(5, TimeUnit.SECONDS))
                val store = store()
                val lifecycle = PhotoLifecycle(store, DesktopFiles(root), Outbox(store) { 0 })
                assertEquals(if (phase == "published") 1 else 0, lifecycle.recover())
                assertEquals(0, lifecycle.recover())
                assertEquals(phase == "published", store.findById("one") != null)
                assertTrue(root.walk().none { it.name.endsWith(".part") || it.name.endsWith(".delete") })
            } finally { child.destroyForcibly(); root.deleteRecursively() }
        }
    }
}

object PhotoCrashChild {
    @JvmStatic fun main(args: Array<String>) = runBlocking {
        val root = File(args[0]); val day = LocalDay.of(2026, 11, 28)
        val files = DesktopFiles(root)
        when (args[1]) {
            "partial" -> File(root, "trip/${day.iso}/one.jpg.part").apply { parentFile.mkdirs(); writeBytes(byteArrayOf(1)) }
            else -> {
                val path = files.write("trip", day, "one", byteArrayOf(1, 2, 3))
                if (args[1] == "deleting") files.markForDeletion(path)
            }
        }
        File(root, "ready").writeText("ready")
        delay(60_000) // Parent kills without finally blocks; no row insert has occurred.
    }
}
