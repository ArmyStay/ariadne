package com.ariadne.store

import com.ariadne.model.CaptureState
import com.ariadne.model.LocalDay
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * The two places where a photograph can be lost or a path can escape its folder.
 *
 * `PhotoPaths` is the only thing standing between a trip id read from an archive file and
 * a write outside the app's directory, and `CaptureCommitter` is where "photo first, then
 * row" is either true or is just a comment. Both are cheap to test and expensive to get
 * wrong.
 */
class PhotoPathsAndCommitTest {

    @Test
    fun aCapturePathIsStableAcrossPlatformsSoAPhotoSurvivesAMove() {
        assertEquals(
            "trip-1/2026-11-02/cap_9.jpg",
            PhotoPaths.capturePath("trip-1", LocalDay.of(2026, 11, 2), "cap_9"),
        )
    }

    @Test
    fun anIdThatCouldEscapeItsFolderIsRefusedWhereItEnters() {
        val hostile = listOf("../etc", "a/b", "..", "", "x".repeat(129), "cap 1", "cap.1", "café")

        hostile.forEach { id ->
            assertFailsWith<IllegalArgumentException>("$id must be refused") { PhotoPaths.requireSafeId(id) }
        }
    }

    @Test
    fun thePathIsBuiltFromSafePartsOrNotAtAll() {
        assertFailsWith<IllegalArgumentException> {
            PhotoPaths.capturePath("trip/../..", LocalDay.of(2026, 11, 2), "cap")
        }
        assertFailsWith<IllegalArgumentException> {
            PhotoPaths.capturePath("trip-1", LocalDay.of(2026, 11, 2), "../../secret")
        }
    }

    @Test
    fun theShutterReturnsOnlyAfterThePhotoIsOnDiskAndTheRowExists() = runTest {
        val photos = RecordingPhotoStore()
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok())
        val committer = CaptureCommitter(photos, store, kotlinx.coroutines.Dispatchers.Unconfined)

        val path = committer.commit("trip-1", LocalDay.of(2026, 11, 1), "cap-1", 1_000, byteArrayOf(1, 2, 3))

        assertEquals("trip-1/2026-11-01/cap-1.jpg", path)
        assertTrue(photos.written.containsKey(path), "the bytes are on disk when commit returns")
        val row = store.findById("cap-1")!!
        assertEquals(path, row.photoPath)
        assertEquals(CaptureState.QUEUED, row.state, "nothing is claimed about a frame the shutter just took")
        assertEquals(1_000L, row.createdAt)
        assertTrue(photos.events.first() == "write $path" && photos.events.size == 1, "photo first, always")
    }

    @Test
    fun whenTheRowCannotBeWrittenTheCallerHearsAboutIt() = runTest {
        // A trip that cannot take frames: the photo is already on disk and the row is
        // refused. The exception has to reach the caller, because only the caller knows
        // whether the shutter may return; the file it left behind is exactly the orphan a
        // launch sweep expects to find.
        val photos = RecordingPhotoStore()
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok("trip-1"))
        store.closeTrip("trip-1", 9_000)
        val committer = CaptureCommitter(photos, store, kotlinx.coroutines.Dispatchers.Unconfined)

        assertFailsWith<IllegalStateException> {
            committer.commit("trip-1", LocalDay.of(2026, 11, 1), "cap-1", 1_000, byteArrayOf(9))
        }
        assertEquals(1, photos.written.size, "the photo is kept, not rolled back: a file is cheaper than a lost receipt")
        assertTrue(store.capturesForTrip("trip-1").isEmpty())
    }

    /** Remembers what was written, in order, without touching a filesystem. */
    private class RecordingPhotoStore : PhotoStore {
        val written = mutableMapOf<String, ByteArray>()
        val events = mutableListOf<String>()

        override suspend fun writeCapturePhoto(tripId: String, day: LocalDay, id: String, bytes: ByteArray): String {
            val path = PhotoPaths.capturePath(tripId, day, id)
            written[path] = bytes
            events += "write $path"
            return path
        }

        override suspend fun read(path: String): ByteArray? = written[path]
        override suspend fun delete(path: String) { written.remove(path) }
        override suspend fun footprintBytes(): Long = written.values.sumOf { it.size.toLong() }
        override suspend fun collectOrphans(knownPaths: Set<String>): Int {
            val orphans = written.keys - knownPaths
            orphans.forEach(written::remove)
            return orphans.size
        }
    }
}
