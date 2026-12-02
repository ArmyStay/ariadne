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
    /** Spreadsheet-compatible actual expense lines only; never includes forecasts or other travellers. */
    public fun businessCsv(captures: List<Capture>): String = buildString {
        append("date,merchant,amount,currency,category,payment_method,reimbursable,receipt_recorded\r\n")
        captures.asSequence().filter { it.countsTowardTotal && it.hasAmount }
            .sortedWith(compareBy<Capture> { it.localDate.iso }.thenBy { it.createdAt }.thenBy { it.id })
            .forEach { row ->
                val currency = row.currency ?: return@forEach
                val amount = row.amountMinor ?: return@forEach
                val fields = listOf(row.localDate.iso, spreadsheetText(row.merchant.orEmpty()),
                    Money.ofMinor(amount).format(currency, grouping = false), currency.code,
                    row.category?.label.orEmpty(), row.paymentMethod?.label.orEmpty(),
                    row.reimbursable?.toString().orEmpty(), row.photoPresent.toString())
                append(fields.joinToString(",", transform = ::escape)).append("\r\n")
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

/** Informational checks only: company policies and reimbursement decisions remain with the user. */
public data class ExpenseReviewItem(public val capture: Capture, public val issues: List<String>)

public fun reviewBusinessExpenses(captures: List<Capture>): List<ExpenseReviewItem> =
    captures.asSequence().filter { it.state.isFinished && !it.markedNoAmount }
        .mapNotNull { capture ->
            val issues = buildList {
                if (!capture.hasAmount) add("Missing amount or currency")
                if (capture.category == null) add("Missing category")
                if (!capture.photoPresent) add("No receipt photo recorded")
                if (DayReconciliation.pending(capture)) add("Not settled")
            }
            if (issues.isEmpty()) null else ExpenseReviewItem(capture, issues)
        }.sortedWith(compareBy<ExpenseReviewItem> { it.capture.localDate.iso }.thenBy { it.capture.createdAt }.thenBy { it.capture.id })
        .toList()
