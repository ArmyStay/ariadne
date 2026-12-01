package com.ariadne.model

import kotlin.jvm.JvmInline

/**
 * ISO-4217 currency, carried as a value class so a raw [String] can never be
 * mistaken for a currency at a call site.
 *
 * Only the alphabetic code is stored; scale comes from the currency itself so
 * that JPY (0 minor digits) and KWD (3 minor digits) round correctly without a
 * per-call argument.
 */
@JvmInline
public value class CurrencyCode private constructor(public val code: String) {

    public val scale: Int get() = scaleOf(code)

    override fun toString(): String = code

    public companion object {
        /**
         * Every code this build has met, in the order a traveller is likely to meet it.
         *
         * Membership is what [isKnown] answers, and [isKnown] gates the currency list in
         * settings, the shortlist on the entry row, and the money parser's guess at an
         * unlabelled figure. It is not a limit on arithmetic: [scaleOf] has a default,
         * and any three letters can be stored on a record.
         */
        private val known: Set<String> = setOf(
            "INR", "USD", "EUR", "GBP", "JPY", "CNY", "THB", "VND", "IDR", "MYR", "SGD", "HKD",
            "KRW", "TWD", "PHP", "AUD", "NZD", "CAD", "CHF", "SEK", "NOK", "DKK", "PLN", "CZK",
            "HUF", "TRY", "ZAR", "BRL", "MXN", "ARS", "CLP", "COP", "PEN", "AED", "SAR", "QAR",
            "ILS", "EGP", "MAD", "KES", "TZS", "UGX", "RWF", "GHS", "NGN", "LKR", "NPR", "BDT",
            "PKR", "MMK", "KHR", "LAK", "MNT", "KZT", "UZS", "GEL", "AMD", "ISK", "KWD", "BHD",
            "OMR", "JOD", "TND", "DZD", "PYG", "XOF", "XAF", "RON", "BGN", "HRK", "RSD", "MKD",
            "ALL", "BAM", "MDL", "BYN", "UAH", "AZN", "KGS", "TJS", "TMT", "AFN", "IRR", "IQD",
            "LBP", "SYP", "YER", "AOA", "BWP", "BIF", "CDF", "CVE", "DJF", "ERN", "ETB", "GMD",
            "GNF", "LSL", "LRD", "LYD", "MGA", "MWK", "MUR", "MZN", "NAD", "SLL", "SOS", "SSP",
            "SDG", "SZL", "ZMW", "ZWL", "XPF", "BBD", "BSD", "BZD", "BMD", "KYD", "XCD", "CRC",
            "CUP", "DOP", "GTQ", "HTG", "HNL", "JMD", "NIO", "PAB", "TTD", "UYU", "VES", "BOB",
            "GYD", "SRD", "AWG", "ANG", "FJD", "PGK", "SBD", "TOP", "VUV", "WST", "XDR", "MRU",
            "STN", "BND", "MOP", "BTN", "MVR", "KPW", "SLE",
        )

        /** Three-decimal currencies. Everything else is two, except [zeroScale]. */
        private val threeScale: Set<String> = setOf("KWD", "BHD", "OMR", "JOD", "TND", "DZD")

        /** Currencies with no minor unit at all. */
        private val zeroScale: Set<String> = setOf(
            "JPY", "KRW", "VND", "IDR", "CLP", "ISK", "UGX", "RWF", "PYG", "XOF", "XAF",
            // A franc, a shilling or a kip has no hundreds digit in use. These were
            // falling through to two decimals, which put ",00" on a price that is never
            // written with one.
            "BIF", "DJF", "GNF", "KMF", "XPF", "VUV", "KHR", "LAK", "MMK", "MGA", "MRO", "MRU",
        )

        public fun of(raw: String): CurrencyCode {
            val normalized = raw.trim().uppercase()
            require(normalized.length == 3 && normalized.all { it in 'A'..'Z' }) {
                "currency code must be three letters, was '$raw'"
            }
            return CurrencyCode(normalized)
        }

        /** Lenient parse used on OCR text and user input: returns null instead of throwing. */
        public fun parseOrNull(raw: String?): CurrencyCode? {
            if (raw == null) return null
            val normalized = raw.trim().uppercase()
            if (normalized.length != 3 || normalized.any { it !in 'A'..'Z' }) return null
            return CurrencyCode(normalized)
        }

        public fun isKnown(raw: String): Boolean = raw.trim().uppercase() in known

        private fun scaleOf(code: String): Int = when {
            code in threeScale -> 3
            code in zeroScale -> 0
            else -> 2
        }
    }
}

/**
 * Symbol shown inside the amount field; never used for arithmetic.
 *
 * The fallback is the code itself, which is why a wide catalogue is cheap here: a
 * currency without a mark reads `GEL 20`, which is how it is written on a signboard in
 * Tbilisi. Nothing is invented for a currency whose symbol is not certain.
 */
public fun CurrencyCode.symbol(): String = when (code) {
    "INR", "NPR", "LKR", "PKR" -> "₹"
    "USD", "AUD", "NZD", "CAD", "SGD", "HKD", "MXN", "ARS", "CLP", "COP",
    "BBD", "BSD", "BZD", "BMD", "KYD", "XCD", "CRC", "CUP", "DOP", "GTQ",
    "HNL", "JMD", "NIO", "PAB", "TTD", "UYU", "GYD", "SRD" -> "$"
    "EUR" -> "€"
    "GBP" -> "£"
    "JPY", "CNY" -> "¥"
    "KRW" -> "₩"
    "THB" -> "฿"
    "VND" -> "₫"
    "TRY" -> "₺"
    "ILS" -> "₪"
    "AED", "SAR", "QAR" -> "د.إ"
    "BGN" -> "лв"
    "CZK" -> "Kč"
    "PLN" -> "zł"
    "HUF" -> "Ft"
    "RON" -> "lei"
    "ISK", "SEK", "NOK", "DKK" -> "kr"
    "UAH" -> "₴"
    "KZT" -> "₸"
    "GEL" -> "₾"
    "AMD" -> "֏"
    "AZN" -> "₼"
    "RSD" -> "дин"
    "BDT" -> "৳"
    "PHP" -> "₱"
    "NGN" -> "₦"
    "ZAR" -> "R"
    "BRL" -> "R$"
    "PEN" -> "S/"
    "KHR" -> "៛"
    "LAK" -> "₭"
    "MNT" -> "₮"
    "XPF" -> "₣"
    "MOP" -> "MOP$"
    "BTN" -> "Nu."
    "ETB" -> "Br"
    "GHS" -> "₵"
    "KES", "TZS", "UGX" -> "KSh"
    "MAD", "TND", "DZD", "LYD" -> "د.ج"
    "EGP" -> "ج.م"
    "KWD" -> "د.ك"
    "BHD" -> "د.ب"
    "OMR" -> "ر.ع."
    "JOD" -> "د.أ"
    "IQD" -> "ع.د"
    "LBP" -> "ل.ل"
    "SYP" -> "ل.س"
    "YER" -> "﷼"
    "AFN" -> "؋"
    "IRR" -> "﷼"
    "MYR" -> "RM"
    "IDR" -> "Rp"
    "TWD" -> "NT$"
    "MKD" -> "ден"
    "ALL" -> "L"
    "BAM" -> "КМ"
    "MDL" -> "L"
    "BYN" -> "Br"
    "KGS" -> "с"
    "TJS" -> "SM"
    "TMT" -> "m"
    "MMK" -> "K"
    "FJD" -> "FJ$"
    "PGK" -> "K"
    "SBD" -> "SI$"
    "TOP" -> "T$"
    "VUV" -> "VT"
    "WST" -> "WS$"
    "XOF", "XAF" -> "CFA"
    "XDR" -> "SDR"
    "MRU" -> "UM"
    "BND" -> "B$"
    "SLE" -> "Le"
    "ZMW" -> "ZK"
    "MWK" -> "MK"
    "MZN" -> "MT"
    "AOA" -> "Kz"
    "NAD" -> "N$"
    "BWP" -> "P"
    "SZL" -> "E"
    "LSL" -> "L"
    "GMD" -> "D"
    "SLL" -> "Le"
    "GNF" -> "FG"
    "LRD" -> "L$"
    "CVE" -> "Esc"
    "DJF" -> "Fdj"
    "ERN" -> "Nfk"
    "SOS" -> "Sh"
    "SSP" -> "£"
    "SDG" -> "ج.س"
    "RWF" -> "FRw"
    "BIF" -> "FBu"
    "CDF" -> "FC"
    "MGA" -> "Ar"
    "MUR" -> "₨"
    "SCR" -> "₨"
    "MVR" -> "Rf"
    else -> code
}
