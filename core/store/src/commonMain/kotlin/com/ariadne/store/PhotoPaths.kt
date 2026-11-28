package com.ariadne.store

import com.ariadne.model.LocalDay

/** Path layout shared by every target so a photo survives a platform move. */
public object PhotoPaths {
    public fun capturePath(tripId: String, day: LocalDay, id: String): String {
        requireSafeId(tripId)
        requireSafeId(id)
        return "$tripId/${day.iso}/$id.jpg"
    }

    public fun requireSafeId(id: String) {
        require(id.length in 1..128 && id.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '-' || it == '_' }) {
            "A storage id must be a single safe path component"
        }
    }
}

