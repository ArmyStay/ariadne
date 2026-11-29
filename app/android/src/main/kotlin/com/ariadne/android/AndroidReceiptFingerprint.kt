package com.ariadne.android

import android.graphics.BitmapFactory
import com.ariadne.model.PhotoEvidence
import com.ariadne.model.ReceiptFingerprint

/** Decode a bounded thumbnail; no bytes, paths or merchant names leave the device. */
internal fun inspectAndroidReceipt(bytes: ByteArray): PhotoEvidence = runCatching {
    if (bytes.size > MAX_COMPRESSED_IMAGE_BYTES || !bytes.hasSafeImageBounds()) return@runCatching PhotoEvidence(false)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1600) sample *= 2
    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size,
        BitmapFactory.Options().apply { inSampleSize = sample }) ?: return@runCatching PhotoEvidence(false)
    try { ReceiptFingerprint.fromArgb(bitmap.width, bitmap.height, bitmap::getPixel) }
    finally { bitmap.recycle() }
}.getOrDefault(PhotoEvidence(false))
