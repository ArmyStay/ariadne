package com.ariadne.app

import com.ariadne.model.LocalDay

/**
 * Where a photograph goes.
 *
 * The record stores a path; the bytes live in the app's own private folder, never
 * in the database and never on a server. One photo, one file, named by trip, day
 * and capture id so a backup, a restore or a move to another target can put the
 * record back together from the folder alone.
 *
 * Durable targets also enumerate completed files and deletion markers for startup
 * recovery. In-memory previews need no recovery after process death.
 */
public interface PhotoFiles {
    /** Writes [bytes] and returns the durable path to store in the capture row. */
    public suspend fun write(tripId: String, day: LocalDay, id: String, bytes: ByteArray): String

    /** Null when the file is gone: a missing photograph is a state, not a crash. */
    public suspend fun read(path: String): ByteArray?

    /** Best-effort bounded image decode; unsupported/missing data never fabricates evidence. */
    public suspend fun evidence(path: String): com.ariadne.model.PhotoEvidence = com.ariadne.model.PhotoEvidence(false)

    public suspend fun delete(path: String)

    /** Persist deletion intent before removing bytes; retained until the row is removed. */
    public suspend fun markForDeletion(path: String) {}
    public suspend fun finishDeletion(path: String) {}

    /** Complete files/markers only. Partial writes are discarded, never promoted to photos. */
    public suspend fun recoverablePhotos(): List<RecoverablePhoto> = emptyList()

    /** For the settings footprint line. */
    public suspend fun footprintBytes(): Long
}

/** Metadata reconstructed from the private trip/day/id path; no photo bytes are read. */
public data class RecoverablePhoto(
    public val tripId: String,
    public val day: LocalDay,
    public val id: String,
    public val path: String,
    public val createdAt: Long,
    public val deleting: Boolean,
)

/** Shared arithmetic so every target reports the same number. */
public object PhotoNaming {
    public fun relative(tripId: String, day: LocalDay, id: String): String =
        com.ariadne.store.PhotoPaths.capturePath(tripId, day, id)
}

/**
 * The system clipboard, where there is one.
 *
 * Optional for the same reason as everything else at this edge: a desktop preview
 * and a headless render have no clipboard, and the card page must still draw.
 */
public interface Clipboard {
    /** Returns true only when the text actually reached the clipboard. */
    public fun copy(text: String): Boolean
}
