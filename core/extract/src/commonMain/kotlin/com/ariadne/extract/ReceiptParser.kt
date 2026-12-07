package com.ariadne.extract

import com.ariadne.model.CurrencyCode
import com.ariadne.model.LocalDay
import com.ariadne.model.MerchantName

/**
 * Pure-Kotlin receipt reader: OCR lines in, [ExtractionOutcome] out.
 *
 * No platform types, no clocks, no I/O. The 30 fixtures in `commonTest` are the
 * specification; when a new market teaches the parser something, a fixture is
 * added first.
 *
 * Difficulty being solved: a receipt shows a dozen numbers (quantities, tax
 * lines, timestamps, phone numbers, loyalty balances) and exactly one of them is
 * the total. The parser scores candidates instead of picking the first match.
 */
public class ReceiptParser(
    private val fallbackCurrency: CurrencyCode,
    private val confidenceFloor: Double = DEFAULT_FLOOR,
) {

    public fun parse(lines: List<String>): ExtractionOutcome {
        if (lines.isEmpty()) return ExtractionOutcome.Nothing(text = "")
        // Reject, never truncate: a total beyond a cutoff must not turn a subtotal into the total.
        if (lines.size > MAX_LINES) return ExtractionOutcome.Failed("OCR text has too many lines")
        var size = 0
        for (line in lines) {
            if (line.length > MAX_LINE_CHARS || line.length + 1 > MAX_TEXT_CHARS - size) {
                return ExtractionOutcome.Failed("OCR text is too large")
            }
            if (line.any { it == '\u0000' || it in '\u202a'..'\u202e' || it in '\u2066'..'\u2069' }) {
                return ExtractionOutcome.Failed("OCR text contains hidden controls")
            }
            size += line.length + 1
        }
        val text = lines.joinToString("\n")
        val normalized = lines.map { it.trim() }.filter { it.isNotEmpty() }
        if (normalized.isEmpty()) return ExtractionOutcome.Nothing(text = text)

        val detectedCurrency = detectCurrency(normalized)
        val currency = detectedCurrency ?: fallbackCurrency
        val candidates = com.ariadne.model.AmountCandidates.rank(normalized, currency)
        val amount = candidates.firstOrNull()
        val merchant = detectMerchant(normalized)
        val date = detectDate(normalized)
        val tax = detectTax(normalized, currency)

        if (amount == null) {
            return ExtractionOutcome.Nothing(confidence = 0.0, text = text, merchant = merchant, taxHint = tax)
        }

        val confidence = amount.confidence *
            (if (detectedCurrency != null) 1.0 else CURRENCY_PENALTY) *
            (if (merchant != null) 1.0 else MERCHANT_PENALTY)

        if (amount.confidence < confidenceFloor) {
            // Below the floor this is not a reliable total. Retain candidates so the
            // caller can show an explicitly unconfirmed, non-batchable suggestion.
            return ExtractionOutcome.Nothing(confidence = confidence, text = text, merchant = merchant, candidates = candidates, taxHint = tax)
        }

        val currencyExplicit = detectedCurrency != null
        val minor = amount.amountMinor

        // Money and a merchant: the merchant is a bonus, not a precondition. The
        // parser only reports one when it cleared detection, and the UI shows it
        // in the same field either way.
        return if (merchant != null) {
            ExtractionOutcome.AmountAndMerchant(
                amountMinor = minor,
                currency = amount.currency,
                merchant = merchant,
                confidence = confidence,
                date = date,
                candidates = candidates,
                taxHint = tax,
                text = text,
            )
        } else {
            ExtractionOutcome.AmountOnly(
                amountMinor = minor,
                currency = amount.currency,
                confidence = if (currencyExplicit) confidence else confidence * FALLBACK_MARK,
                date = date,
                candidates = candidates,
                taxHint = tax,
                text = text,
            )
        }
    }

    /** Only a single unambiguous labelled tax amount; percentages and multiple tax lines need human review. */
    private fun detectTax(lines: List<String>, currency: CurrencyCode): TaxHint? {
        val codes = Regex("\\b[A-Za-z]{3}\\b").findAll(lines.joinToString(" "))
            .map { it.value.uppercase() }.filter(CurrencyCode::isKnown).distinct().toList()
        if (codes.size > 1) return null
        val pattern = Regex("""(?i)^\s*(?:tax|vat|gst)\s*:?\s*(?:(₹|\$|€|£|[A-Z]{3})\s*)?((?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)(?:\.[0-9]{1,3})?)\s*$""")
        val matches = lines.mapNotNull { pattern.matchEntire(it) }
        if (matches.size != 1) return null
        val match = matches.single()
        val marker = match.groupValues[1].uppercase()
        val explicit = when (marker) {
            "" -> currency
            "₹" -> CurrencyCode.of("INR")
            "$" -> CurrencyCode.of("USD")
            "€" -> CurrencyCode.of("EUR")
            "£" -> CurrencyCode.of("GBP")
            else -> CurrencyCode.parseOrNull(marker) ?: return null
        }
        if (explicit != currency) return null
        val amount = com.ariadne.model.Money.parseOrNull(match.groupValues[2], currency) ?: return null
        return TaxHint(amount.minorUnits, currency)
    }

    // -- currency ----------------------------------------------------------

    private fun detectCurrency(lines: List<String>): CurrencyCode? {
        val joined = lines.joinToString(" ")
        // ¥ is shared by JPY and CNY; only the surrounding words disambiguate.
        val lowerJoined = joined.lowercase()
        if (lowerJoined.contains("元") || lowerJoined.contains("rmb") || lowerJoined.contains("cny")) {
            return CurrencyCode.of("CNY")
        }
        if (joined.contains("¥")) return CurrencyCode.of("JPY")
        for ((token, code) in SYMBOL_TO_CODE) {
            if (joined.contains(token)) return CurrencyCode.of(code)
        }
        for (match in CODE_TOKEN.findAll(joined)) {
            val candidate = match.value.uppercase()
            if (candidate in ISO_CODES) return CurrencyCode.of(candidate)
        }
        // Spelled-out currencies, the way kiosk receipts print them.
        val lower = joined.lowercase()
        for ((word, code) in WORD_TO_CODE) {
            if (lower.contains(word)) return CurrencyCode.of(code)
        }
        return null
    }

    // -- merchant ----------------------------------------------------------

    /**
     * The merchant is almost never labelled: it is the first line that reads
     * like a name rather than like a number, a date or a legal footer.
     */
    private fun detectMerchant(lines: List<String>): String? {
        val candidates = lines.take(MERCHANT_SCAN_DEPTH)
        for (raw in candidates) {
            val line = raw.trim()
            if (line.length < 3 || line.length > 48) continue
            if (line.none { it.isLetter() }) continue
            if (MERCHANT_BLOCKLIST.any { line.lowercase().contains(it) }) continue
            if (NUMBER.findAll(line).count() > 2) continue
            // A line that is mostly digits is a receipt number, not a shopfront.
            val digits = line.count { it.isDigit() }
            if (digits > line.length / 3) continue
            // A line that reads like a menu bar is a photographed screen, not a
            // shop. "ction View Go Run Terminal Help" was accepted here before this
            // check existed, and the record carried it as a title. The vocabulary
            // lives in `:core:model` so the UI applies the same rule to a name a
            // person typed, and so both can be tested without OCR.
            // `continue`, not `return null`: the first line of a photographed
            // screen is chrome, and the shop's name may be the line below it.
            MerchantName.clean(line)?.let { return it }
        }
        return null
    }

    // -- date --------------------------------------------------------------

    private val isoDate = Regex("""(\d{4})[-/.](\d{1,2})[-/.](\d{1,2})""")
    private val numericDate = Regex("""(\d{1,2})[-/.](\d{1,2})[-/.](\d{4})""")
    private val namedDate = Regex(
        """(\d{1,2})\s+(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\.?,?\s+(\d{4})""",
        RegexOption.IGNORE_CASE,
    )

    private fun detectDate(lines: List<String>): LocalDay? {
        val joined = lines.joinToString(" ")
        // ISO first, it is unambiguous.
        for (match in isoDate.findAll(joined)) {
            val m = match.groupValues[2].padStart(2, '0')
            val d = match.groupValues[3].padStart(2, '0')
            LocalDay.parseOrNull("${match.groupValues[1]}-$m-$d")?.let { return it }
        }
        // Day-first is the norm everywhere this app is used on holiday, but the
        // result is only ever a suggestion layered over the capture timestamp.
        for (match in numericDate.findAll(joined)) {
            val a = match.groupValues[1].toIntOrNull() ?: continue
            val b = match.groupValues[2].toIntOrNull() ?: continue
            val y = match.groupValues[3].toIntOrNull() ?: continue
            val (day, month) = if (a > 12) a to b else if (b > 12) b to a else a to b
            if (month !in 1..12 || day !in 1..31) continue
            return runCatching { LocalDay.of(y, month, day) }.getOrNull()
        }
        for (match in namedDate.findAll(joined)) {
            val d = match.groupValues[1].toIntOrNull() ?: continue
            val monthName = match.groupValues[2].lowercase()
            val y = match.groupValues[3].toIntOrNull() ?: continue
            val month = MONTHS.indexOf(monthName) + 1
            if (month !in 1..12) continue
            return runCatching { LocalDay.of(y, month, d) }.getOrNull()
        }
        return null
    }

    public companion object {
        public const val MAX_LINES: Int = 512
        public const val MAX_LINE_CHARS: Int = 4096
        public const val MAX_TEXT_CHARS: Int = 65_536

        public const val DEFAULT_FLOOR: Double = 0.35
        public const val MERCHANT_MIN_CONFIDENCE: Double = 0.45

        private const val CURRENCY_PENALTY = 0.90
        private const val MERCHANT_PENALTY = 0.95
        private const val FALLBACK_MARK = 0.95
        private const val MERCHANT_SCAN_DEPTH = 4
        private val NUMBER = Regex("""[0-9][0-9.,]*""")

        // ¥ is deliberately absent: detectCurrency resolves it before this table
        // is consulted, because the same glyph is JPY and CNY.
        private val SYMBOL_TO_CODE = listOf(
            "₹" to "INR",
            "฿" to "THB",
            "₫" to "VND",
            "₩" to "KRW",
            "₺" to "TRY",
            "₪" to "ILS",
            "€" to "EUR",
            "£" to "GBP",
            "$" to "USD",
        )

        private val WORD_TO_CODE = listOf(
            "rupiah" to "IDR",
            "ringgit" to "MYR",
            "baht" to "THB",
            "rupee" to "INR",
            "rupees" to "INR",
            "dollar" to "USD",
            "euro" to "EUR",
            "dirham" to "AED",
        )

        private val CODE_TOKEN = Regex("""\b[A-Z]{3}\b""")

        private val ISO_CODES = setOf(
            "INR", "USD", "EUR", "GBP", "JPY", "CNY", "THB", "VND", "IDR", "MYR",
            "SGD", "HKD", "KRW", "TWD", "PHP", "AUD", "NZD", "CAD", "CHF", "SEK",
            "NOK", "DKK", "PLN", "CZK", "HUF", "TRY", "ZAR", "BRL", "MXN", "AED",
            "SAR", "QAR", "ILS", "EGP", "MAD", "KES", "TZS", "LKR", "NPR", "BDT",
            "PKR", "KHR", "LAK", "KZT", "UZS", "GEL", "ISK", "KWD", "BHD", "OMR",
        )

        private val MERCHANT_BLOCKLIST = listOf(
            "tax invoice", "invoice", "receipt", "gstin", "thank you", "welcome",
            "www.", "http", "tel:", "phone", "date:", "time:", "bill no", "order no",
            "cashier", "server", "table", "customer copy", "duplicate", "original",
        )

        private val MONTHS = listOf(
            "jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec",
        )
    }
}
