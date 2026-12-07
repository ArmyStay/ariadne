package com.ariadne.model

public enum class PaymentMethod(
    public val label: String,
) {
    CASH("Cash"),
    CARD("Card"),
}

/** Decoding happens on the platform; comparison and hash arithmetic do not. */
public data class PhotoEvidence(
    public val present: Boolean,
    public val hash: Long? = null,
)

/** 64-bit difference hash from a 9×8 luminance thumbnail. Not a cryptographic identity. */
public object ReceiptFingerprint {
    /** Sample sixteen points per thumbnail cell, using only decoded pixels supplied by an adapter. */
    public fun fromArgb(
        width: Int,
        height: Int,
        pixel: (Int, Int) -> Int,
    ): PhotoEvidence {
        if (width < 1 || height < 1) return PhotoEvidence(false)
        val gray =
            IntArray(72) { index ->
                var sum = 0
                for (dy in 0..3) {
                    for (dx in 0..3) {
                        val x = (((index % 9 * 4 + dx) * 2 + 1).toLong() * width / 72).toInt().coerceAtMost(width - 1)
                        val y = (((index / 9 * 4 + dy) * 2 + 1).toLong() * height / 64).toInt().coerceAtMost(height - 1)
                        val argb = pixel(x, y)
                        val alpha = (argb ushr 24) and 255
                        val luma = (77 * ((argb ushr 16) and 255) + 150 * ((argb ushr 8) and 255) + 29 * (argb and 255)) / 256
                        sum += (luma * alpha + 255 * (255 - alpha)) / 255
                    }
                }
                sum / 16
            }
        return PhotoEvidence(true, fromLuminance(gray))
    }

    public fun fromLuminance(samples: IntArray): Long? {
        if (samples.size != 72 || samples.any { it !in 0..255 }) return null
        // A blank/near-blank frame is not identifying evidence.
        val max = samples.maxOrNull() ?: return null
        val min = samples.minOrNull() ?: return null
        if (max - min < 12) return null
        var bits = 0L
        for (y in 0..7) {
            for (x in 0..7) {
                if (samples[y * 9 + x] > samples[y * 9 + x + 1]) bits = bits or (1L shl (y * 8 + x))
            }
        }
        return bits
    }

    public fun distance(
        a: Long,
        b: Long,
    ): Int = (a xor b).countOneBits()
}

public sealed interface IntegrityIssue {
    public data class Duplicate(
        public val earlierId: String,
    ) : IntegrityIssue

    public data class Magnitude(
        public val usualMinor: Long,
        public val factor: Int,
    ) : IntegrityIssue

    public data class ReceiptRequired(
        public val category: Category,
    ) : IntegrityIssue
}

/** Total policy function. A no-amount memory always remains a valid record. */
public object ReceiptPolicy {
    public val newTripDefaults: Set<Category> = setOf(Category.Lodging, Category.Tickets)

    public fun allows(
        category: Category?,
        hasAmount: Boolean,
        hasPhoto: Boolean,
        required: Set<Category>,
    ): Boolean = !hasAmount || category !in required || hasPhoto
}

public object CaptureIntegrity {
    public const val DEFAULT_WINDOW_MILLIS: Long = 10 * 60 * 1000L
    public const val MAX_HASH_DISTANCE: Int = 6

    /** An explicit review is tied to these exact facts. Editing them requires another review. */
    public fun reviewKey(capture: Capture): String {
        val merchant = MerchantMemory.key(capture.merchant).orEmpty()
        return "v1|${capture.id.length}:${capture.id}|${capture.amountMinor}|" +
            "${capture.currency?.code}|${merchant.length}:$merchant|" +
            "${capture.photoHash}|${capture.createdAt}|${capture.category?.name}"
    }

    public fun duplicateOf(
        capture: Capture,
        history: Iterable<Capture>,
        windowMillis: Long,
    ): Capture? {
        val hash = capture.photoHash ?: return null
        val merchant = MerchantMemory.key(capture.merchant) ?: return null
        if (!capture.hasAmount || capture.markedNoAmount || windowMillis < 0) return null
        return history
            .asSequence()
            .filter { other ->
                other.id != capture.id && other.tripId == capture.tripId && !other.markedNoAmount &&
                    (other.createdAt < capture.createdAt || (other.createdAt == capture.createdAt && other.id < capture.id)) &&
                    // Subtraction only after checking order, guarding signed overflow.
                    other.createdAt >= 0 && capture.createdAt >= other.createdAt && capture.createdAt - other.createdAt <= windowMillis &&
                    other.amountMinor == capture.amountMinor && other.currency == capture.currency &&
                    MerchantMemory.key(other.merchant) == merchant &&
                    other.photoHash?.let { ReceiptFingerprint.distance(hash, it) <= MAX_HASH_DISTANCE } == true
            }.minWithOrNull(compareBy<Capture> { it.createdAt }.thenBy { it.id })
    }

    /** Advisory only: a one-day window catches late filing; repeated purchases may be legitimate. */
    public fun possibleManualDuplicate(
        tripId: String,
        day: LocalDay,
        amountMinor: Long,
        currency: CurrencyCode,
        merchant: String,
        history: Iterable<Capture>,
        excludeId: String? = null,
    ): Capture? {
        val key = MerchantMemory.key(merchant) ?: return null
        if (amountMinor <= 0L) return null
        return history.firstOrNull {
            it.id != excludeId && it.tripId == tripId && it.state.isFinished && !it.markedNoAmount &&
                kotlin.math.abs(LocalDay.toEpochDay(it.localDate) - LocalDay.toEpochDay(day)) <= 1L &&
                it.amountMinor == amountMinor && it.currency == currency &&
                MerchantMemory.key(it.merchant) == key
        }
    }

    /** Median of at least three prior settled same-currency merchant receipts; never mix FX units. */
    public fun magnitude(
        capture: Capture,
        history: Iterable<Capture>,
    ): IntegrityIssue.Magnitude? {
        val amount = capture.amountMinor?.takeIf { it > 0 } ?: return null
        val merchant = MerchantMemory.key(capture.merchant) ?: return null
        val amounts =
            history
                .asSequence()
                .filter {
                    it.id != capture.id && it.createdAt < capture.createdAt && it.countsTowardTotal &&
                        !it.markedNoAmount && it.integrityIssues.isEmpty() && it.currency == capture.currency &&
                        MerchantMemory.key(it.merchant) == merchant && (it.amountMinor ?: 0) > 0
                }.sortedWith(compareByDescending<Capture> { it.createdAt }.thenBy { it.id })
                .take(20)
                .mapNotNull { it.amountMinor }
                .sorted()
                .toList()
        if (amounts.size < 3) return null
        // Upper median avoids both overflow and inventing a half-minor-unit observation.
        val usual = amounts[amounts.size / 2]
        for (factor in listOf(100, 10)) {
            if (usual > Long.MAX_VALUE / factor) continue
            val target = usual * factor
            val tolerance = target / 10 // ±10%; never silently fix a decimal point.
            val delta = if (amount >= target) amount - target else target - amount
            if (delta <= tolerance) return IntegrityIssue.Magnitude(usual, factor)
        }
        return null
    }

    /** Evaluate in capture order so held duplicates/outliers cannot teach later receipts a false norm. */
    public fun evaluate(
        trip: Trip,
        captures: List<Capture>,
    ): List<Capture> {
        // Rows without a figure cannot raise an issue; exclude them from history work.
        val withAmounts = captures.filter { it.hasAmount && !it.markedNoAmount }
        if (withAmounts.isEmpty()) return captures.map { if (it.integrityIssues.isEmpty()) it else it.copy(integrityIssues = emptyList()) }
        val checked = mutableListOf<Capture>()
        for (capture in withAmounts.sortedWith(compareBy<Capture> { it.createdAt }.thenBy { it.id })) {
            val issues = mutableListOf<IntegrityIssue>()
            if (capture.hasAmount && !capture.markedNoAmount) {
                if (!ReceiptPolicy.allows(capture.category, true, capture.photoPresent, trip.receiptRequiredCategories)) {
                    capture.category?.let { issues += IntegrityIssue.ReceiptRequired(it) }
                }
                if (capture.integrityReview != reviewKey(capture)) {
                    duplicateOf(capture, checked, trip.duplicateWindowMillis)?.let { issues += IntegrityIssue.Duplicate(it.id) }
                    magnitude(capture, checked)?.let { issues += it }
                }
            }
            checked += capture.copy(integrityIssues = issues)
        }
        val byId = checked.associateBy { it.id }
        return captures.map { byId[it.id] ?: if (it.integrityIssues.isEmpty()) it else it.copy(integrityIssues = emptyList()) }
    }
}
