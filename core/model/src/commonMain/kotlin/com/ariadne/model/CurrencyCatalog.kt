package com.ariadne.model

/**
 * A currency as a person would choose it: the code they see on a receipt, the
 * name they know it by, and the sign that is printed next to it.
 *
 * The catalogue is for *choosing*, never for validating. A receipt can carry any
 * ISO code in the world and the record must accept it — see [CurrencyCode.of] —
 * but a list of sixty-six names is far more usable than a three-letter box that
 * silently accepts `ABC`.
 */
public data class CurrencyOption(
    public val code: String,
    public val name: String,
    public val symbol: String,
)

/**
 * The currencies this build offers by name.
 *
 * A hundred and fifty-three codes, each with a name, a scale and a symbol, so the list
 * and the arithmetic share one vocabulary. It is not the limit of what can be *used*:
 * the picker offers any three-letter code as a row of its own, and a receipt decides
 * what a receipt is in. This is the list of names, not the list of money. The order is the order a
 * traveller is likely to need them in — the home currencies first, then the
 * places people go — because a list sorted alphabetically would start in
 * Albania and put the baht on page three.
 */
public object CurrencyCatalog {

    private val order: List<String> = listOf(
        "INR", "USD", "EUR", "GBP", "THB", "JPY", "AED", "SGD", "VND", "IDR",
        "MYR", "PHP", "KRW", "TWD", "HKD", "CNY", "LKR", "NPR", "BDT", "PKR",
        "MMK", "KHR", "LAK", "MNT", "KZT", "UZS", "GEL", "AMD",
        "AUD", "NZD", "CAD", "CHF", "SEK", "NOK", "DKK", "ISK", "PLN", "CZK",
        "HUF", "TRY", "ILS", "EGP", "MAD", "TND", "DZD", "ZAR", "KES", "TZS",
        "UGX", "RWF", "GHS", "NGN",
        "BRL", "MXN", "ARS", "CLP", "COP", "PEN",
        "SAR", "QAR", "KWD", "BHD", "OMR", "JOD",
        "PYG", "XOF", "XAF",
        // Countries the first sixty-six left out, and the reason a trip there had no
        // currency to choose. Search reaches them; the order still starts with the
        // places people go.
        "RON", "BGN", "HRK", "RSD", "MKD", "ALL", "BAM", "MDL", "BYN", "UAH",
        "AZN", "KGS", "TJS", "TMT", "AFN", "IRR", "IQD", "LBP", "SYP", "YER",
        "AOA", "BWP", "BIF", "CDF", "CVE", "DJF", "ERN", "ETB", "GMD", "GNF",
        "LSL", "LRD", "LYD", "MGA", "MWK", "MUR", "MZN", "NAD", "SLL", "SOS",
        "SSP", "SDG", "SZL", "ZMW", "ZWL", "XPF", "BBD", "BSD", "BZD", "BMD",
        "KYD", "XCD", "CRC", "CUP", "DOP", "GTQ", "HTG", "HNL", "JMD", "NIO",
        "PAB", "TTD", "UYU", "VES", "BOB", "GYD", "SRD", "AWG", "ANG", "FJD",
        "PGK", "SBD", "TOP", "VUV", "WST", "XDR", "MRU", "STN", "BND", "MOP",
        "BTN", "MVR", "KPW", "SLE", "KMF", "SCR",
    )

    private val names: Map<String, String> = mapOf(
        "INR" to "Indian rupee",
        "USD" to "US dollar",
        "EUR" to "Euro",
        "GBP" to "Pound sterling",
        "THB" to "Thai baht",
        "JPY" to "Japanese yen",
        "AED" to "UAE dirham",
        "SGD" to "Singapore dollar",
        "VND" to "Vietnamese dong",
        "IDR" to "Indonesian rupiah",
        "MYR" to "Malaysian ringgit",
        "PHP" to "Philippine peso",
        "KRW" to "South Korean won",
        "TWD" to "New Taiwan dollar",
        "HKD" to "Hong Kong dollar",
        "CNY" to "Chinese yuan",
        "LKR" to "Sri Lankan rupee",
        "NPR" to "Nepalese rupee",
        "BDT" to "Bangladeshi taka",
        "PKR" to "Pakistani rupee",
        "MMK" to "Myanmar kyat",
        "KHR" to "Cambodian riel",
        "LAK" to "Lao kip",
        "MNT" to "Mongolian tugrik",
        "KZT" to "Kazakhstani tenge",
        "UZS" to "Uzbekistani som",
        "GEL" to "Georgian lari",
        "AMD" to "Armenian dram",
        "AUD" to "Australian dollar",
        "NZD" to "New Zealand dollar",
        "CAD" to "Canadian dollar",
        "CHF" to "Swiss franc",
        "SEK" to "Swedish krona",
        "NOK" to "Norwegian krone",
        "DKK" to "Danish krone",
        "ISK" to "Icelandic króna",
        "PLN" to "Polish złoty",
        "CZK" to "Czech koruna",
        "HUF" to "Hungarian forint",
        "TRY" to "Turkish lira",
        "ILS" to "Israeli shekel",
        "EGP" to "Egyptian pound",
        "MAD" to "Moroccan dirham",
        "TND" to "Tunisian dinar",
        "DZD" to "Algerian dinar",
        "ZAR" to "South African rand",
        "KES" to "Kenyan shilling",
        "TZS" to "Tanzanian shilling",
        "UGX" to "Ugandan shilling",
        "RWF" to "Rwandan franc",
        "GHS" to "Ghanaian cedi",
        "NGN" to "Nigerian naira",
        "BRL" to "Brazilian real",
        "MXN" to "Mexican peso",
        "ARS" to "Argentine peso",
        "CLP" to "Chilean peso",
        "COP" to "Colombian peso",
        "PEN" to "Peruvian sol",
        "SAR" to "Saudi riyal",
        "QAR" to "Qatari riyal",
        "KWD" to "Kuwaiti dinar",
        "BHD" to "Bahraini dinar",
        "OMR" to "Omani rial",
        "JOD" to "Jordanian dinar",
        "PYG" to "Paraguayan guaraní",
        "XOF" to "West African CFA franc",
        "XAF" to "Central African CFA franc",
        "RON" to "Romanian leu",
        "BGN" to "Bulgarian lev",
        "HRK" to "Croatian kuna",
        "RSD" to "Serbian dinar",
        "MKD" to "Macedonian denar",
        "ALL" to "Albanian lek",
        "BAM" to "Bosnian convertible mark",
        "MDL" to "Moldovan leu",
        "BYN" to "Belarusian ruble",
        "UAH" to "Ukrainian hryvnia",
        "AZN" to "Azerbaijani manat",
        "KGS" to "Kyrgyzstani som",
        "TJS" to "Tajikistani somoni",
        "TMT" to "Turkmenistani manat",
        "AFN" to "Afghan afghani",
        "IRR" to "Iranian rial",
        "IQD" to "Iraqi dinar",
        "LBP" to "Lebanese pound",
        "SYP" to "Syrian pound",
        "YER" to "Yemeni rial",
        "AOA" to "Angolan kwanza",
        "BWP" to "Botswana pula",
        "BIF" to "Burundian franc",
        "CDF" to "Congolese franc",
        "CVE" to "Cape Verdean escudo",
        "DJF" to "Djiboutian franc",
        "ERN" to "Eritrean nakfa",
        "ETB" to "Ethiopian birr",
        "GMD" to "Gambian dalasi",
        "GNF" to "Guinean franc",
        "LSL" to "Lesotho loti",
        "LRD" to "Liberian dollar",
        "LYD" to "Libyan dinar",
        "MGA" to "Malagasy ariary",
        "MWK" to "Malawian kwacha",
        "MUR" to "Mauritian rupee",
        "MZN" to "Mozambican metical",
        "NAD" to "Namibian dollar",
        "SLL" to "Sierra Leonean leone",
        "SOS" to "Somali shilling",
        "SSP" to "South Sudanese pound",
        "SDG" to "Sudanese pound",
        "SZL" to "Swazi lilangeni",
        "ZMW" to "Zambian kwacha",
        "ZWL" to "Zimbabwean dollar",
        "XPF" to "CFP franc",
        "BBD" to "Barbadian dollar",
        "BSD" to "Bahamian dollar",
        "BZD" to "Belize dollar",
        "BMD" to "Bermudian dollar",
        "KYD" to "Cayman Islands dollar",
        "XCD" to "East Caribbean dollar",
        "CRC" to "Costa Rican colón",
        "CUP" to "Cuban peso",
        "DOP" to "Dominican peso",
        "GTQ" to "Guatemalan quetzal",
        "HTG" to "Haitian gourde",
        "HNL" to "Honduran lempira",
        "JMD" to "Jamaican dollar",
        "NIO" to "Nicaraguan córdoba",
        "PAB" to "Panamanian balboa",
        "TTD" to "Trinidad and Tobago dollar",
        "UYU" to "Uruguayan peso",
        "VES" to "Venezuelan bolívar",
        "BOB" to "Bolivian boliviano",
        "GYD" to "Guyanese dollar",
        "SRD" to "Surinamese dollar",
        "AWG" to "Aruban florin",
        "ANG" to "Netherlands Antillean guilder",
        "FJD" to "Fijian dollar",
        "PGK" to "Papua New Guinean kina",
        "SBD" to "Solomon Islands dollar",
        "TOP" to "Tongan paʻanga",
        "VUV" to "Vanuatu vatu",
        "WST" to "Samoan tālā",
        "XDR" to "IMF special drawing rights",
        "MRU" to "Mauritanian ouguiya",
        "STN" to "São Tomé and Príncipe dobra",
        "BND" to "Brunei dollar",
        "MOP" to "Macanese pataca",
        "BTN" to "Bhutanese ngultrum",
        "MVR" to "Maldivian rufiyaa",
        "KPW" to "North Korean won",
        "SLE" to "Sierra Leonean leone (new)",
        "KMF" to "Comorian franc",
        "SCR" to "Seychellois rupee",
    )

    /** Every currency in the catalogue, in the order above. */
    public val all: List<CurrencyOption> = order.map { code ->
        CurrencyOption(code = code, name = names[code] ?: code, symbol = CurrencyCode.of(code).symbol())
    }

    private val byCode: Map<String, CurrencyOption> = all.associateBy { it.code }

    /** The catalogue entry for a code, or null if it is outside the catalogue. */
    public fun of(code: String): CurrencyOption? = byCode[code.trim().uppercase()]

    /**
     * Search by code, name or symbol.
     *
     * A code that starts with the query comes first ("th" → THB before "South
     * African rand"), then a name that starts with it, then anything that merely
     * contains it. With an empty query the list is the catalogue order, which is
     * a usable list rather than a wall.
     */
    public fun search(query: String, limit: Int = 40): List<CurrencyOption> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return all.take(limit)
        val exact = mutableListOf<CurrencyOption>()
        val starts = mutableListOf<CurrencyOption>()
        val contains = mutableListOf<CurrencyOption>()
        for (option in all) {
            val code = option.code.lowercase()
            val name = option.name.lowercase()
            when {
                code == q -> exact += option
                code.startsWith(q) || name.startsWith(q) -> starts += option
                code.contains(q) || name.contains(q) || option.symbol.lowercase() == q -> contains += option
            }
        }
        return (exact + starts + contains).take(limit)
    }

    /**
     * A code as a row, whether or not this build wrote its name down.
     *
     * The picker is not a whitelist and must not behave like one: somebody who types
     * `GEL` has told us the currency, and a list that answers "no match" is the list
     * refusing a fact. What the catalogue adds is the name; what it must never do is
     * decide whether a currency exists.
     */
    public fun describe(raw: String): CurrencyOption? {
        val code = raw.trim().uppercase()
        if (code.length != 3 || code.any { it !in 'A'..'Z' }) return null
        return byCode[code] ?: CurrencyOption(code = code, name = "Three-letter code", symbol = CurrencyCode.of(code).symbol())
    }

    /** True when this build knows a name for [code], as opposed to only its shape. */
    public fun isNamed(code: String): Boolean = byCode.containsKey(code.trim().uppercase())

    /**
     * Four codes worth showing as chips: the ones the trip actually uses, then
     * the three most common travel currencies, in catalogue order.
     *
     * The current code comes first so a chip can never disappear from under the
     * finger that chose it — the old implementation offered a fixed list and a
     * trip in JPY could not be switched back to JPY from the detail page.
     */
    public fun shortlist(vararg preferred: String?): List<String> {
        val out = LinkedHashSet<String>()
        for (code in preferred) {
            val normalized = code?.trim()?.uppercase() ?: continue
            if (normalized.length == 3) out += normalized
        }
        out += listOf("THB", "USD", "EUR")
        // Always four chips: top up from the catalogue's own order so the row
        // never changes width between one capture and the next.
        for (option in all) {
            if (out.size >= 4) break
            out += option.code
        }
        return out.take(4)
    }
}
