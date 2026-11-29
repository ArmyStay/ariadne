package com.ariadne.app

/** In-memory draft while temporarily browsing the existing expenses list. Never saved as an expense. */
public data class ManualExpenseDraft(
    public val tripId: String?, public val amount: String, public val currency: String,
    public val date: String, public val merchant: String, public val note: String,
    public val category: String?,
)

public object ExpenseNotes {
    public const val Limit: Int = 2000
    public data class Append(val text: String, val overflow: Boolean)
    public fun append(existing: String, heard: String): Append {
        val combined = listOf(existing.trimEnd(), heard.trim()).filter { it.isNotEmpty() }.joinToString("\n")
        // Never silently discard dictated words: the editor can show an over-limit draft,
        // but Save refuses it until the person edits it down.
        return Append(combined, combined.length > Limit)
    }
}
