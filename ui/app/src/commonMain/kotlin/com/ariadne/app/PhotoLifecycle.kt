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
public class PhotoLifecycle(private val store: Store, private val files: PhotoFiles?, private val outbox: Outbox, private val now: () -> Long = { 0L }) {
    // Also spans graph recreation in the same process, so recovery cannot collect a live .part write.
    private companion object { val filesMutex = Mutex() }

    public suspend fun persist(tripId: String, day: LocalDay, id: String, at: Long, bytes: ByteArray): Capture =
        filesMutex.withLock {
            outbox.exclusive {
                check(store.trip(tripId)?.acceptsCaptures == true) { "The trip is closing or closed; no new frames can be filed." }
                val path = if (bytes.isEmpty()) "demo:$id" else
                    checkNotNull(files) { "Photo storage is unavailable" }.write(tripId, day, id, bytes)
                val evidence = inspect(path)
                val row = Capture(id, tripId, day, path, at, photoPresent = evidence.present, photoHash = evidence.hash,
                    paymentMethod = store.trip(tripId)?.lastPaymentMethod)
                try { store.insert(row) }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (failure: Exception) {
                    // A completed photo must remain for restart recovery, not be thrown away.
                    throw PendingPhotoException(failure)
                }
                row
            }
        }

    private suspend fun inspect(path: String): com.ariadne.model.PhotoEvidence {
        if (path.isBlank() || path.startsWith("demo:")) return com.ariadne.model.PhotoEvidence(false)
        return try { files?.evidence(path) ?: com.ariadne.model.PhotoEvidence(false) }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { com.ariadne.model.PhotoEvidence(false) }
    }

    /** Attach without changing identity/amount or overwriting any existing photo. */
    public suspend fun attach(id: String, bytes: ByteArray): Unit = filesMutex.withLock {
        outbox.exclusive {
            val capture = checkNotNull(store.findById(id))
            check(store.trip(capture.tripId)?.isClosed == false)
            check(capture.photoPath.isBlank()) { "This entry already has a photograph" }
            check(bytes.isNotEmpty())
            val path = checkNotNull(files).write(capture.tripId, capture.localDate, capture.id, bytes)
            store.savePhotoEvidence(id, path, inspect(path))
        }
    }

    public suspend fun deleteCapture(capture: Capture): Unit = filesMutex.withLock {
        outbox.exclusive { deleteLocked(capture) }
    }

    /** One short-lived undo slot; never persist a second copy of private photo bytes. */
    public suspend fun deleteForRestore(id: String): DeletedPhoto = filesMutex.withLock {
        outbox.exclusive {
            val capture = checkNotNull(store.findById(id)) { "Photograph no longer exists" }
            check(store.trip(capture.tripId)?.isClosed == false) { "This trip is closed or missing" }
            val bytes = if (capture.photoPath.startsWith("demo:") || capture.photoPath.isBlank()) null
                else checkNotNull(files?.read(capture.photoPath)) { "Cannot keep a restore copy of this photograph" }
            try {
                deleteLocked(capture)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                // If the row is gone, deletion committed and only final intent cleanup
                // may remain. Do not lose the undo snapshot or report a false failure.
                if (store.findById(id) != null) throw failure
            }
            DeletedPhoto(capture, bytes)
        }
    }

    /** Restore the same identity and figures, not a new capture with an OCR guess. */
    public suspend fun restore(deleted: DeletedPhoto): Capture = filesMutex.withLock {
        outbox.exclusive {
            val saved = deleted.capture
            check(store.trip(saved.tripId)?.acceptsCaptures == true) { "Reopen the trip or cancel closing before restoring a frame." }
            check(store.findById(saved.id) == null) { "This photograph is already in the record" }
            val path = if (deleted.bytes == null) saved.photoPath else {
                val disk = checkNotNull(files)
                // A failed final cleanup can leave an intent after successful deletion.
                // Cancel it before publishing restored bytes, or recovery could erase them.
                disk.finishDeletion(saved.photoPath)
                val existing = disk.read(saved.photoPath)
                if (existing != null) {
                    // A failed row insert can leave a completed photo for retry/recovery.
                    check(existing.contentEquals(deleted.bytes)) { "A different photograph uses this id" }
                    saved.photoPath
                } else disk.write(saved.tripId, saved.localDate, saved.id, deleted.bytes)
            }
            // An old recognizer may still finish; never restore its EXTRACTING claim.
            val evidence = inspect(path)
            val restored = saved.copy(photoPath = path, photoPresent = evidence.present, photoHash = evidence.hash, state =
                if (saved.state == com.ariadne.model.CaptureState.EXTRACTING)
                    com.ariadne.model.CaptureState.NEEDS_AMOUNT else saved.state)
            store.insert(restored)
            restored
        }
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

    /** Atomically validates and replaces local trips, rates, settings, and receipt photographs from a decoded archive. */
    public suspend fun replaceFromArchive(decoded: DecodedDataArchive): Unit = filesMutex.withLock {
        outbox.exclusive {
            val disk = files
            if (decoded.photos.isNotEmpty()) {
                checkNotNull(disk) { "Photo storage is unavailable in this build; cannot restore archive photos." }
            }
            // Remove existing photo files before writing restored ones so colliding IDs or
            // stale files cannot trigger PhotoRecovery conflicts on the next launch.
            if (disk != null) {
                store.trips().flatMap { store.capturesForTrip(it.id) }.forEach { existing ->
                    if (existing.photoPath.isNotBlank() && !existing.photoPath.startsWith("demo:")) {
                        disk.markForDeletion(existing.photoPath)
                        disk.delete(existing.photoPath)
                        disk.finishDeletion(existing.photoPath)
                    }
                }
                disk.recoverablePhotos().forEach { orphan ->
                    disk.delete(orphan.path)
                    disk.finishDeletion(orphan.path)
                }
            }
            val writtenPaths = mutableListOf<String>()
            val restoredCaptures = try {
                decoded.snapshot.captures.map { capture ->
                    val entryName = decoded.photoEntries[capture.id]
                    if (entryName != null && disk != null) {
                        val photoBytes = checkNotNull(decoded.photos[entryName]) {
                            "Missing photo bytes for $entryName"
                        }
                        val written = disk.write(capture.tripId, capture.localDate, capture.id, photoBytes)
                        writtenPaths += written
                        val observed = inspect(written)
                        capture.copy(
                            photoPath = written,
                            photoPresent = observed.present || photoBytes.isNotEmpty(),
                            photoHash = observed.hash ?: capture.photoHash,
                        )
                    } else {
                        capture
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (disk != null) {
                    writtenPaths.forEach { runCatching { disk.delete(it); disk.finishDeletion(it) } }
                }
                throw failure
            }
            store.replaceWithSnapshot(decoded.snapshot.copy(captures = restoredCaptures))
        }
    }

    private suspend fun deleteLocked(capture: Capture) {
        val hasPhoto = capture.photoPath.isNotBlank() && !capture.photoPath.startsWith("demo:")
        if (hasPhoto) {
            val disk = checkNotNull(files) { "Photo storage is unavailable; deletion was not completed" }
            disk.markForDeletion(capture.photoPath)
            disk.delete(capture.photoPath) // Failure leaves both intent and row for retry.
        }
        store.deleteRecorded(capture.id, now())
        if (hasPhoto) files?.finishDeletion(capture.photoPath)
    }

    /** Before extraction resumes. Repeated calls do not duplicate rows or undo deliberate deletion. */
    public suspend fun recover(): Int = filesMutex.withLock {
        outbox.exclusive {
            var recovered = 0
            for (photo in files?.recoverablePhotos().orEmpty()) {
                if (store.trip(photo.tripId)?.isClosed == true) continue
                val existing = store.findById(photo.id)
                // A colliding id or a tampered tree is not authority to delete another row.
                check(existing == null || (existing.tripId == photo.tripId && (existing.photoPath == photo.path || existing.photoPath.isBlank()))) {
                    "Photo recovery found a conflicting capture id"
                }
                if (photo.deleting) {
                    files?.delete(photo.path)
                    if (existing != null) store.deleteRecorded(existing.id, now())
                    files?.finishDeletion(photo.path)
                } else if (existing == null && store.trip(photo.tripId)?.acceptsCaptures == true) {
                    val evidence = inspect(photo.path)
                    store.insert(Capture(photo.id, photo.tripId, photo.day, photo.path, photo.createdAt,
                        photoPresent = evidence.present, photoHash = evidence.hash))
                    recovered++
                }
                if (!photo.deleting && existing != null && existing.photoPath.isBlank())
                    store.savePhotoEvidence(existing.id, photo.path, inspect(photo.path))
                // Unknown-trip files are preserved, not silently destroyed or attached to another trip.
            }
            // Revalidate legacy/missing files too; a path alone is never proof of a receipt.
            if (files != null) for (trip in store.trips().filterNot { it.isClosed }) for (capture in store.capturesForTrip(trip.id)) {
                val observed = inspect(capture.photoPath)
                // Loss of bytes must not silently release a known duplicate. Keep the last
                // decoded fingerprint, but never use it as proof that a photo is present now.
                val evidence = if (observed.present) observed else observed.copy(hash = capture.photoHash)
                if (capture.photoPresent != evidence.present || capture.photoHash != evidence.hash)
                    store.savePhotoEvidence(capture.id, capture.photoPath, evidence)
            }
            recovered
        }
    }
}

public class PendingPhotoException(cause: Exception) : Exception("Photo saved; record needs restart recovery", cause)

/** Only retained while the deletion notice offers Restore; not a persistent trash bin. */
public data class DeletedPhoto(val capture: Capture, val bytes: ByteArray?)
