package com.ariadne.android

import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import com.ariadne.app.BusinessPdfEntry
import com.ariadne.model.Money
import java.io.ByteArrayOutputStream

private const val BUSINESS_PDF_RECEIPT_MAX_DIMENSION = 1_600

/** Reduce the PDF's working set and embed a bounded JPEG, independent of source format. */
internal fun compressBusinessPdfReceipt(bytes: ByteArray): ByteArray {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "A receipt image could not be decoded; PDF was not saved." }

    var sample = 1
    while (maxOf(bounds.outWidth / sample, bounds.outHeight / sample) > BUSINESS_PDF_RECEIPT_MAX_DIMENSION * 2) {
        sample *= 2
    }
    val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }) ?: error("A receipt image could not be decoded; PDF was not saved.")

    var scaled: Bitmap? = null
    var flattened: Bitmap? = null
    try {
        val factor = minOf(
            1f,
            BUSINESS_PDF_RECEIPT_MAX_DIMENSION.toFloat() / maxOf(decoded.width, decoded.height),
        )
        val width = (decoded.width * factor).toInt().coerceAtLeast(1)
        val height = (decoded.height * factor).toInt().coerceAtLeast(1)
        val resized = if (width == decoded.width && height == decoded.height) decoded
            else Bitmap.createScaledBitmap(decoded, width, height, true)
        scaled = resized

        val opaque = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        flattened = opaque
        Canvas(opaque).apply {
            drawColor(Color.WHITE)
            drawBitmap(resized, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
        }
        return ByteArrayOutputStream().use { output ->
            check(opaque.compress(Bitmap.CompressFormat.JPEG, 84, output)) {
                "A receipt image could not be prepared; PDF was not saved."
            }
            output.toByteArray()
        }
    } finally {
        flattened?.recycle()
        if (scaled !== decoded) scaled?.recycle()
        decoded.recycle()
    }
}

/** Android-native Unicode text and photo rendering; never silently skips an unreadable receipt. */
internal fun createBusinessReportPdf(tripName: String, entries: List<BusinessPdfEntry>): ByteArray {
    require(entries.size <= 200) { "PDF reports are limited to 200 expenses." }
    val pdf = PdfDocument()
    try {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 12f }
        val pages = if (entries.isEmpty()) listOf(null) else entries
        pages.forEachIndexed { index, entry ->
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, index + 1).create())
            val canvas = page.canvas
            var y = 48f
            fun text(value: String, size: Float = 12f) {
                paint.textSize = size
                val clean = value.replace('\n', ' ').replace('\r', ' ')
                var remaining = clean
                if (remaining.isEmpty()) remaining = " "
                while (remaining.isNotEmpty()) {
                    val count = paint.breakText(remaining, true, 500f, null).coerceAtLeast(1)
                    canvas.drawText(remaining.substring(0, count), 48f, y, paint)
                    remaining = remaining.substring(count)
                    y += size + 5f
                    require(y < 310f) { "Expense description is too long for the PDF page." }
                }
            }
            text("Expense report · $tripName", 17f)
            text("Actual recorded expenses · ${index + 1} / ${pages.size}", 10f)
            y += 8f
            if (entry == null) {
                text("No settled expenses to report.")
            } else {
                val row = entry.capture
                val currency = row.currency ?: error("An expense has no currency.")
                val amount = row.amountMinor ?: error("An expense has no amount.")
                text("Date: ${row.localDate.iso}")
                text("Merchant: ${row.merchant ?: "Not provided"}")
                text("Amount: ${Money.ofMinor(amount).format(currency, grouping = false)} ${currency.code}")
                text("Category: ${row.category?.label ?: "Not provided"}")
                text("Payment: ${row.paymentMethod?.label ?: "Not provided"} · Reimbursable: ${row.reimbursable?.toString() ?: "Not specified"}")
                val bytes = entry.receiptBytes
                if (bytes == null) {
                    text("Receipt: no photograph recorded")
                } else {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "A receipt image could not be decoded; PDF was not saved." }
                    var sample = 1
                    while (bounds.outWidth / sample > 1800 || bounds.outHeight / sample > 1800) sample *= 2
                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                        ?: error("A receipt image could not be decoded; PDF was not saved.")
                    try {
                        text("Receipt image:")
                        val availableHeight = 800f - y
                        val scale = minOf(499f / bitmap.width, availableHeight / bitmap.height)
                        require(scale > 0f) { "There is no room for the receipt image." }
                        val rect = RectF(48f, y, 48f + bitmap.width * scale, y + bitmap.height * scale)
                        canvas.drawBitmap(bitmap, null, rect, paint)
                    } finally { bitmap.recycle() }
                }
            }
            pdf.finishPage(page)
        }
        val out = ByteArrayOutputStream()
        pdf.writeTo(out)
        return out.toByteArray()
    } finally { pdf.close() }
}
