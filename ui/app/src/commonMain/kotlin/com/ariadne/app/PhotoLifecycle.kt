package com.ariadne.app

import com.ariadne.model.Capture
import com.ariadne.model.LocalDay
import com.ariadne.queue.Outbox
import com.ariadne.store.Store
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Bridges the file/SQLite boundary without pretending it is one transaction.
 * A complete photo is a recovery record; a .delete marker is a deletion intent.
 * Both are idempotent across process stops. Never collect an orphan by deleting it.
 */
public class PhotoLifecycle(private val store: Store, private val files: PhotoFiles?, private val outbox: Outbox) {
    // Also spans graph recreation in the same process, so recovery cannot collect a live .part write.
    private companion object { val filesMutex = Mutex() }

    public suspend fun persist(tripId: String, day: LocalDay, id: String, at: Long, bytes: ByteArray): Capture =
        filesMutex.withLock {
            outbox.exclusive {
                check(store.trip(tripId) != null) { "The trip no longer exists" }
                val path = if (bytes.isEmpty()) "demo:$id" else
                    checkNotNull(files) { "Photo storage is unavailable" }.write(tripId, day, id, bytes)
                val row = Capture(id, tripId, day, path, at)
                try { store.insert(row) }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (failure: Exception) {
                    // A completed photo must remain for restart recovery, not be thrown away.
                    throw PendingPhotoException(failure)
                }
                row
            }
        }

    public suspend fun deleteCapture(capture: Capture): Unit = filesMutex.withLock {
        outbox.exclusive { deleteLocked(capture) }
    }

    public suspend fun deleteTrip(tripId: String): Unit = filesMutex.withLock {
        outbox.exclusive {
            // A partial trip deletion keeps the trip and remaining rows retryable.
            // Every successfully deleted row has already lost its bytes. Never cascade
            // all rows after a failed filesystem operation.
            store.capturesForTrip(tripId).forEach { deleteLocked(it) }
            store.deleteTrip(tripId)
        }
    }

    private suspend fun deleteLocked(capture: Capture) {
        val hasPhoto = capture.photoPath.isNotBlank() && !capture.photoPath.startsWith("demo:")
        if (hasPhoto) {
            val disk = checkNotNull(files) { "Photo storage is unavailable; deletion was not completed" }
            disk.markForDeletion(capture.photoPath)
            disk.delete(capture.photoPath) // Failure leaves both intent and row for retry.
        }
        store.delete(capture.id)
        if (hasPhoto) files?.finishDeletion(capture.photoPath)
    }

    /** Before extraction resumes. Repeated calls do not duplicate rows or undo deliberate deletion. */
    public suspend fun recover(): Int = filesMutex.withLock {
        outbox.exclusive {
            var recovered = 0
            for (photo in files?.recoverablePhotos().orEmpty()) {
                val existing = store.findById(photo.id)
                // A colliding id or a tampered tree is not authority to delete another row.
                check(existing == null || (existing.tripId == photo.tripId && existing.photoPath == photo.path)) {
                    "Photo recovery found a conflicting capture id"
                }
                if (photo.deleting) {
                    files?.delete(photo.path)
                    if (existing != null) store.delete(existing.id)
                    files?.finishDeletion(photo.path)
                } else if (existing == null && store.trip(photo.tripId) != null) {
                    store.insert(Capture(photo.id, photo.tripId, photo.day, photo.path, photo.createdAt))
                    recovered++
                }
                // Unknown-trip files are preserved, not silently destroyed or attached to another trip.
            }
            recovered
        }
    }
}

public class PendingPhotoException(cause: Exception) : Exception("Photo saved; record needs restart recovery", cause)
