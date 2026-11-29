package com.ariadne.model

/** Pure local text. Traveller rows are deliberately a different export, never spliced into yours. */
public object LedgerExport {
    public fun csv(captures: List<Capture>): String = buildString {
        append("date,amount_minor,currency,category,merchant,cash_or_card,reimbursable,has_photo,settled\r\n")
        for (row in captures.sortedWith(compareBy<Capture> { it.localDate.iso }.thenBy { it.createdAt }.thenBy { it.id })) {
            append(listOf(row.localDate.iso, row.amountMinor?.toString().orEmpty(), row.currency?.code.orEmpty(),
                row.category?.name.orEmpty(), spreadsheetText(row.merchant.orEmpty()), row.paymentMethod?.name?.lowercase().orEmpty(),
                row.reimbursable?.toString().orEmpty(), row.photoPresent.toString(), (!DayReconciliation.pending(row)).toString())
                .joinToString(",", transform = ::escape)).append("\r\n")
        }
    }
    private fun spreadsheetText(value: String): String = if (value.firstOrNull() in listOf('\t', '\r', '\n') ||
        value.trimStart().firstOrNull() in listOf('=', '+', '-', '@')) "'$value" else value

    /** RFC 4180 quoting; do not coerce values or silently change a merchant name. */
    public fun escape(value: String): String = if (value.any { it == ',' || it == '"' || it == '\r' || it == '\n' })
        "\"${value.replace("\"", "\"\"")}\"" else value

    public fun text(trip: Trip, captures: List<Capture>, travellers: List<Traveller>, lines: List<RecordLine>): String = buildString {
        appendLine(trip.name)
        appendLine("${trip.startDate.iso} — ${trip.endDate.iso} · ${trip.phase.name.lowercase()}")
        appendLine("YOURS")
        captures.sortedWith(compareBy<Capture> { it.localDate.iso }.thenBy { it.createdAt }).forEach { row ->
            val amount = row.amountMinor?.let { minor -> row.currency?.let { Money.ofMinor(minor).format(it, false) + " " + it.code } } ?: "no amount"
            appendLine("${row.localDate.iso} | ${row.merchant ?: row.id} | $amount | ${row.category?.label ?: "uncategorised"} | ${row.paymentMethod?.label ?: "payment unspecified"} | ${if (DayReconciliation.pending(row)) "unsettled" else "settled"}")
        }
        appendLine("THEIRS — quoted, not included in yours")
        travellers.forEach { traveller ->
            appendLine(traveller.name)
            traveller.entries.forEach { row -> appendLine("${row.day.iso} | ${Money.ofMinor(row.amountMinor).format(row.currency, false)} ${row.currency.code} | ${row.merchantInitials.orEmpty()}") }
        }
        appendLine("RECORD")
        lines.forEach { appendLine("${it.at} UTC epoch ms | ${it.kind} | ${it.reason}") }
    }
}
