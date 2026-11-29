package com.ariadne.model

/** Derived from local settled receipts, so edits/deletions take effect without a second database. */
public object MerchantMemory {
    /** Conservative identity: case/spacing only, not fuzzy matching or brand guessing. */
    public fun key(raw: String?): String? = MerchantName.clean(raw)?.lowercase()

    public fun categoryFor(merchant: String?, history: Iterable<Capture>): Category? {
        val merchantKey = key(merchant) ?: return null
        // Include a null category: clearing the latest receipt must not resurrect an older label.
        return history.asSequence()
            .filter { it.countsTowardTotal && key(it.merchant) == merchantKey }
            .maxWithOrNull(compareBy<Capture> { it.confirmedAt ?: it.createdAt }
                .thenBy { it.createdAt }.thenBy { it.id })?.category
    }
}
