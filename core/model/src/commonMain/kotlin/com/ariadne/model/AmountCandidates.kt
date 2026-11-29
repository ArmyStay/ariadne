package com.ariadne.model

/** A deterministic rule score, not a calibrated probability. Selecting it still needs human confirmation. */
public data class AmountCandidate(
    public val amountMinor: Long,
    public val currency: CurrencyCode,
    public val confidence: Double,
    public val reason: String,
    public val lineIndex: Int,
) {
    public val confidenceLabel: String get() = when {
        confidence >= 0.65 -> "strong"
        confidence >= 0.35 -> "possible"
        else -> "weak"
    }
}

/** Bounded, local OCR token ranking. No I/O, no platform numeric types, no model service. */
public object AmountCandidates {
    /**
     * A tiny decimal holder so the parser stays free of platform number types.
     * Values are stored as minor-unit longs once the currency is known.
     */
    private data class BigDecimalish(val whole: Long, val fraction: Long, val scale: Int) {
        fun toMinor(currency: CurrencyCode): Long {
            val target = currency.scale
            var value = whole * POWERS[target]
            value += when {
                this.scale == target -> fraction
                this.scale < target -> fraction * POWERS[target - this.scale]
                else -> fraction / POWERS[this.scale - target]
            }
            return value
        }

        companion object {
            val POWERS = longArrayOf(1, 10, 100, 1000)
        }
    }

    public fun rank(lines: List<String>, currency: CurrencyCode): List<AmountCandidate> {
        if (lines.size > 512 || lines.any { it.length > 4096 } || lines.sumOf { it.length.toLong() + 1 } > 65_536) return emptyList()
        if (lines.any { line -> line.any { it == '\u0000' || it in '\u202a'..'\u202e' || it in '\u2066'..'\u2069' } }) return emptyList()
        val candidates = mutableListOf<AmountCandidate>()

        lines.forEachIndexed { index, raw ->
            val line = raw.lowercase()
            val explicitCodes = Regex("\\b[A-Za-z]{3}\\b").findAll(raw).map { it.value.uppercase() }
                .filter(CurrencyCode::isKnown).distinct().toList()
            // Several labelled currencies on one line need a human, not a guessed pairing.
            if (explicitCodes.size > 1) return@forEachIndexed
            val symbols = SYMBOL_CURRENCIES.filter { (symbol, _) -> raw.contains(symbol) }
            if (explicitCodes.isEmpty() && symbols.size > 1) return@forEachIndexed
            val symbolCurrency = symbols.singleOrNull()?.let { (symbol, code) ->
                if (currency.symbol() == symbol) currency else CurrencyCode.of(code)
            }
            val lineCurrency = explicitCodes.singleOrNull()?.let(CurrencyCode::of) ?: symbolCurrency ?: currency
            if (Regex("\\b(sub\\s*total|refund|change|cashback|discount)\\b").containsMatchIn(line)) return@forEachIndexed
            val isTotalLine = TOTAL_WORDS.any { Regex("(?<![a-z])" + Regex.escape(it) + "(?![a-z])").containsMatchIn(line) }
            val isNegativeContext = NEGATIVE_CONTEXT.any { line.contains(it) }
            val isNoisy = NOISY_CONTEXT.any { line.contains(it) }
            // "Grand total incl. tax" is still a total; a bare tax line is not.
            if ((isNegativeContext || isNoisy) && !isTotalLine) return@forEachIndexed

            for (match in NUMBER.findAll(raw)) {
                // OCR is not an accounting grammar: leave signed/parenthesized values
                // for manual entry rather than silently turning a refund into spending.
                val before = raw.substring(0, match.range.first).takeLast(12)
                val after = raw.substring(match.range.last + 1).trimStart()
                if (before.any { it in "-−+(" } || after.firstOrNull() in listOf('-', '−', ')')) continue
                if (before.trimEnd().lastOrNull() in listOf(':', '/') || after.firstOrNull() in listOf(':', '/', '%')) continue
                val value = parseNumber(match.value, lineCurrency.scale) ?: continue
                if (value.scale > lineCurrency.scale && value.fraction % BigDecimalish.POWERS[value.scale - lineCurrency.scale] != 0L) continue
                if (value.whole == 0L && value.fraction == 0L) continue
                if (value.whole > MAX_PLAUSIBLE_WHOLE) continue

                var score = BASE_SCORE
                if (isTotalLine) score += TOTAL_BONUS
                if (isNegativeContext) score -= 0.10
                if (isNoisy) score -= NOISY_PENALTY
                // Later lines win ties: totals sit at the bottom of a receipt.
                score += (index.toDouble() / lines.size) * POSITION_BONUS
                // A number with a decimal part is far more likely to be money.
                if (value.scale > 0) score += DECIMAL_BONUS
                // Currency symbol or code adjacent to the digits is decisive.
                if (hasCurrencyAdjacency(raw, match.range)) score += ADJACENCY_BONUS
                // Long digit runs with no separator are usually phone numbers,
                // barcodes or loyalty ids, not prices.
                if (match.value.replace(",", "").length >= 7 && value.scale == 0) score -= LONG_RUN_PENALTY

                if (score > 0.0) {
                    candidates += AmountCandidate(value.toMinor(lineCurrency), lineCurrency, score.coerceIn(0.0, 1.0),
                        if (isTotalLine) "Total line" else if (hasCurrencyAdjacency(raw, match.range)) "Currency beside amount" else "Receipt number",
                        index)
                }
            }
        }
        return candidates.sortedWith(compareByDescending<AmountCandidate> { it.confidence }.thenByDescending { it.lineIndex })
            .filter { it.amountMinor > 0 }.distinctBy { it.currency to it.amountMinor }.take(5)
    }

    private fun parseNumber(raw: String, currencyScale: Int): BigDecimalish? {
        // Grouping separators come in two flavours: 1,250.50 (western) and
        // 1.250,50 (much of Europe). Decide by the rightmost separator.
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return null
        val lastComma = cleaned.lastIndexOf(',')
        val lastDot = cleaned.lastIndexOf('.')
        val decimalSep: Char? = when {
            lastComma >= 0 && lastDot >= 0 -> if (lastComma > lastDot) ',' else '.'
            lastComma >= 0 -> if (cleaned.length - lastComma - 1 in 1..2) ',' else null
            lastDot >= 0 -> if (cleaned.length - lastDot - 1 in 1..maxOf(2, currencyScale)) '.' else null
            else -> null
        }
        val wholeText = if (decimalSep == null) cleaned else cleaned.substringBeforeLast(decimalSep)
        val fraction = if (decimalSep == null) "" else cleaned.substringAfterLast(decimalSep)
        val grouping = if (decimalSep == '.') ',' else if (decimalSep == ',') '.'
            else if (wholeText.contains(',')) ',' else '.'
        if (decimalSep != null && wholeText.contains(decimalSep)) return null
        val groups = wholeText.split(grouping)
        if (groups.any { it.isEmpty() || it.any { char -> char !in '0'..'9' } }) return null
        if (groups.size > 1) {
            val western = groups.first().length in 1..3 && groups.drop(1).all { it.length == 3 }
            val indian = groups.first().length in 1..2 && groups.last().length == 3 &&
                groups.drop(1).dropLast(1).all { it.length == 2 }
            if (!western && !indian) return null
        }
        val whole = groups.joinToString("").toLongOrNull() ?: return null
        if (fraction.isNotEmpty() && (fraction.length !in 1..maxOf(2, currencyScale) || fraction.any { it !in '0'..'9' })) return null
        return BigDecimalish(whole, if (fraction.isEmpty()) 0 else fraction.toLong(), fraction.length)
    }

    private fun hasCurrencyAdjacency(line: String, range: IntRange): Boolean {
        val before = line.substring(0, range.first.coerceAtLeast(0)).takeLast(3)
        val after = line.substring((range.last + 1).coerceAtMost(line.length)).take(3)
        val probe = before + after
        return CURRENCY_TOKENS.any { probe.lowercase().contains(it) }
    }


    private const val BASE_SCORE = 0.20
    private const val TOTAL_BONUS = 0.45
    private const val NOISY_PENALTY = 0.30
    private const val POSITION_BONUS = 0.12
    private const val DECIMAL_BONUS = 0.10
    private const val ADJACENCY_BONUS = 0.18
    private const val LONG_RUN_PENALTY = 0.40
    private const val MAX_PLAUSIBLE_WHOLE = 9_999_999L

    private val NUMBER = Regex("""[0-9][0-9.,]*""")

    private val TOTAL_WORDS = listOf(
        "total", "amount due", "grand total", "balance due", "net payable",
        "to pay", "payable", "сумма", "toplam", "total due", "jumlah",
    )

    private val NEGATIVE_CONTEXT = listOf(
        "discount", "change", "cash back", "cashback", "refund", "saving",
        "tax", "vat", "gst", "cgst", "sgst", "service charge", "tip", "round off",
        "subtotal", "sub total", "qty", "quantity", "rate", "unit price",
    )

    private val NOISY_CONTEXT = listOf(
        "invoice", "bill no", "phone", "tel", "mobile", "gstin", "vat no", "table",
        "order", "txn", "terminal", "card", "auth", "approval", "loyalty", "points",
    )

    private val SYMBOL_CURRENCIES = listOf(
        "₹" to "INR", "$" to "USD", "€" to "EUR", "£" to "GBP", "¥" to "JPY",
        "₩" to "KRW", "฿" to "THB", "₫" to "VND", "₺" to "TRY", "₪" to "ILS",
    )

    private val CURRENCY_TOKENS = listOf(
        "₹", "$", "€", "£", "¥", "₩", "฿", "₫", "₺", "₪", "rm", "rs", "inr", "usd",
        "eur", "gbp", "thb", "vnd", "idr", "myr", "sgd", "jpy",
    )

}
