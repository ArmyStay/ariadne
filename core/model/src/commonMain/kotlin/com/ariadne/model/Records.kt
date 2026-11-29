package com.ariadne.model

/** Lifecycle of a single capture, from shutter to archive. */
public enum class CaptureState {
    /** Committed to disk, nothing else known. The only state the shutter guarantees. */
    QUEUED,

    /** Extraction is in flight in the background. Still editable. */
    EXTRACTING,

    /** Extraction finished but the amount is missing or below the confidence floor. */
    NEEDS_AMOUNT,

    /** An amount is known; the human has not confirmed it yet. */
    NEEDS_CONFIRMATION,

    /** The human confirmed it at Nightfall. Immutable except by explicit edit. */
    CONFIRMED,

    /** Day closed. Reads only, and the state a trip card is drawn from. */
    ARCHIVED,

    /** Something failed, but the capture and its photo are intact. */
    FAILED,
    ;

    public val isOpen: Boolean
        get() = this == QUEUED || this == EXTRACTING || this == NEEDS_AMOUNT ||
            this == NEEDS_CONFIRMATION || this == FAILED

    /** States a capture can be discarded from without leaving a hole. */
    public val isDiscardable: Boolean get() = this != ARCHIVED

    /**
     * Finished lifecycle state. Counting also requires Capture.countsTowardTotal:
     * unresolved integrity issues can hold even a previously settled figure.
     */
    public val isFinished: Boolean
        get() = this == CONFIRMED || this == ARCHIVED
}

/**
 * An optional label on a capture.
 *
 * Deliberately small and closed. The product's wager is that "the photograph is
 * the record", so a category is something you may add in five seconds, not
 * something the app demands before it will keep your receipt. [Other] exists so
 * that a record never has to be forced into a bucket that does not fit.
 */
public enum class Category(public val label: String) {
    Food("Food"),
    Transport("Transport"),
    Lodging("Lodging"),
    Shopping("Shopping"),
    Entertainment("Entertainment"),
    Other("Other"),
    Tickets("Tickets"), // Append only: existing handoff category ordinals must not change.
    ;

    public companion object {
        public fun ofOrNull(name: String?): Category? =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }
}

/** One row of the spending breakdown: how much a category took, in base currency. */
public data class CategoryTotal(
    public val category: Category?,
    public val captures: Int,
    public val baseMinor: Long,
)

/** A trip is the container the whole record is scoped to. */
public data class Trip(
    public val id: String,
    public val name: String,
    public val startDate: LocalDay,
    public val endDate: LocalDay,
    public val baseCurrency: CurrencyCode,
    public val homeCurrency: CurrencyCode,
    public val closedAt: Long? = null,
    /** Where the traveller says they are. Free text: a city, a coast, a train. */
    public val place: String? = null,
    /**
     * What they meant to spend, in [baseCurrency], as minor units.
     *
     * Optional, because a trip without a budget is still a trip. When it is set it
     * is a fence, not a target: the record compares the finished total to it and
     * says how much room is left, and never calls an overspend a failure.
     */
    public val budgetMinor: Long? = null,
    /** Empty for legacy trips. New-trip UI explicitly installs ReceiptPolicy.newTripDefaults. */
    public val receiptRequiredCategories: Set<Category> = emptySet(),
    public val lastPaymentMethod: PaymentMethod? = null,
    public val duplicateWindowMillis: Long = CaptureIntegrity.DEFAULT_WINDOW_MILLIS,
    public val phase: TripPhase = if (closedAt == null) TripPhase.ACTIVE else TripPhase.CLOSED,
) {
    public val isClosed: Boolean get() = closedAt != null || phase == TripPhase.CLOSED
    public val acceptsCaptures: Boolean get() = !isClosed && phase == TripPhase.ACTIVE

    public fun budget(): Money? = budgetMinor?.let(Money::ofMinor)

    /** Negative means over budget. Null when no budget was set. */
    public fun remainingAgainstBudget(spentMinor: Long): Long? =
        budgetMinor?.let { it - spentMinor }
}

/**
 * One photograph and whatever is known about it.
 *
 * Everything except [id], [tripId], [localDate], [photoPath] and [createdAt] is
 * optional by design: a capture with no amount is a valid record, not a hole.
 */
public data class Capture(
    public val id: String,
    public val tripId: String,
    public val localDate: LocalDay,
    public val photoPath: String,
    public val createdAt: Long,
    public val state: CaptureState = CaptureState.QUEUED,
    public val amountMinor: Long? = null,
    public val currency: CurrencyCode? = null,
    public val merchant: String? = null,
    public val extractionConfidence: Double? = null,
    public val confirmedAt: Long? = null,
    /** Set when the human chose "no amount" — a souvenir, a gift, an ATM withdrawal. */
    public val markedNoAmount: Boolean = false,
    /**
     * What it was, when the human said. Never required. A blank category may inherit
     * the same merchant's latest settled local category; OCR keywords never invent one.
     */
    public val category: Category? = null,
    /** Anything the person wanted to remember about the photograph. */
    public val note: String? = null,
    /**
     * The exchange rate this amount was confirmed at, scaled by 1e6 against the
     * trip's base currency, or null when no conversion was needed (or the row
     * predates the snapshot).
     *
     * Kept on the row rather than looked up at render time, so the figure someone
     * confirmed in Bangkok in March is the same figure the trip total shows in
     * April. Without it the total moved whenever a rate was refreshed, and three
     * different pages each picked a different day to convert at.
     */
    public val rateScaled: Long? = null,
    /** The day [rateScaled] was true, for "≈ at 20 Nov" on screen. */
    public val rateDate: LocalDay? = null,
    /** Durable extraction retry state; already represented by columns in schema v1. */
    public val failedAttempts: Int = 0,
    public val retryNotBefore: Long? = null,
    public val photoHash: Long? = null,
    public val photoPresent: Boolean = false,
    public val integrityReview: String? = null,
    public val paymentMethod: PaymentMethod? = null,
    public val reimbursable: Boolean? = null,
    public val unsettled: Boolean = false,
    public val batchEligible: Boolean = false,
    public val rateFrozen: Boolean = false,
    /** Derived on store reads, never trusted from an import or an old saved flag. */
    public val integrityIssues: List<IntegrityIssue> = emptyList(),
) {
    public val countsTowardTotal: Boolean get() = state.isFinished && !unsettled && !markedNoAmount && integrityIssues.isEmpty()

    public val hasAmount: Boolean get() = amountMinor != null && currency != null

    public val hasUnconfirmedAmount: Boolean
        get() = amountMinor != null &&
            (state == CaptureState.NEEDS_AMOUNT || state == CaptureState.NEEDS_CONFIRMATION)

    public fun amount(): Money? = amountMinor?.let(Money::ofMinor)
}

/** One local calendar day inside a trip. Empty days exist from day one. */
public data class DayCard(
    public val id: String,
    public val tripId: String,
    public val localDate: LocalDay,
    public val closedAt: Long? = null,
) {
    public val isClosed: Boolean get() = closedAt != null
}

/** An FX rate snapshot: 1 [base] = [rateScaled] / 1e6 [quote]. */
public data class Rate(
    public val base: CurrencyCode,
    public val quote: CurrencyCode,
    public val date: LocalDay,
    public val rateScaled: Long,
)

/** Single-row settings table. */
public data class Settings(
    /** Empty means no explicit language choice has been saved yet. */
    public val appLanguage: String = "",
    public val preferencesConfirmed: Boolean = false,
    public val introCompleted: Boolean = false,
    public val baseCurrency: CurrencyCode = CurrencyCode.of("INR"),
    public val homeCurrency: CurrencyCode = CurrencyCode.of("INR"),
    public val theme: Theme = Theme.LIGHT,
    public val ocrProvider: OcrProvider = OcrProvider.ON_DEVICE,
    public val displayName: String = "",
    /** The evening reminder: off until somebody says otherwise. */
    public val reminder: Reminder = Reminder(),
    /**
     * Whether the one-time offer has been made.
     *
     * Set when the sheet is answered either way, so the app asks once and remembers
     * the answer — including "not for me".
     */
    public val reminderAsked: Boolean = false,
) {
    public enum class Theme { LIGHT, DARK, SYSTEM }
    public enum class OcrProvider { ON_DEVICE, CLOUD_BYOK, NONE }
}
