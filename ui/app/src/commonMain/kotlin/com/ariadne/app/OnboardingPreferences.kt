package com.ariadne.app

import com.ariadne.model.CurrencyCatalog

/** Explicit supported setup translations, not a claim that every app screen is translated. */
public enum class SetupLanguage(public val tag: String, public val nativeName: String) {
    English("en", "English"), Tamil("ta", "தமிழ்"), Hindi("hi", "हिन्दी"),
    French("fr", "Français"), German("de", "Deutsch"), Polish("pl", "Polski"),
    Spanish("es", "Español"), Korean("ko", "한국어"), Japanese("ja", "日本語"),
    Chinese("zh-Hans", "简体中文"), Arabic("ar", "العربية"), Russian("ru", "Русский");
    public companion object {
        public fun of(tag: String): SetupLanguage? = entries.firstOrNull { it.tag == tag }
        public fun match(tag: String): SetupLanguage? {
            val parts = tag.replace('_', '-').lowercase().split('-')
            if (parts.first() == "zh") {
                if ("hant" in parts || "tw" in parts || "hk" in parts || "mo" in parts) return null
                return Chinese
            }
            return entries.firstOrNull { it.tag == parts.first() }
        }
    }
}

public data class SetupSuggestion(public val language: String, public val currency: String?)

public object OnboardingPreferences {
    // Use only an explicit region, never inferred likely-subtags, GPS, timezone or IP.
    private val currencies = mapOf(
        "IN" to "INR", "US" to "USD", "GB" to "GBP", "PL" to "PLN", "FR" to "EUR",
        "DE" to "EUR", "ES" to "EUR", "IT" to "EUR", "PT" to "EUR", "NL" to "EUR",
        "BE" to "EUR", "AT" to "EUR", "IE" to "EUR", "FI" to "EUR", "GR" to "EUR",
        "SK" to "EUR", "SI" to "EUR", "EE" to "EUR", "LV" to "EUR", "LT" to "EUR",
        "HR" to "EUR", "CY" to "EUR", "MT" to "EUR", "LU" to "EUR", "JP" to "JPY",
        "KR" to "KRW", "CN" to "CNY", "TW" to "TWD", "HK" to "HKD", "SG" to "SGD",
        "AU" to "AUD", "NZ" to "NZD", "CA" to "CAD", "CH" to "CHF", "SE" to "SEK",
        "NO" to "NOK", "DK" to "DKK", "CZ" to "CZK", "HU" to "HUF", "RO" to "RON",
        "AE" to "AED", "SA" to "SAR", "QA" to "QAR", "KW" to "KWD", "BH" to "BHD",
        "OM" to "OMR", "EG" to "EGP", "MA" to "MAD", "ZA" to "ZAR", "TR" to "TRY",
        "TH" to "THB", "VN" to "VND", "ID" to "IDR", "MY" to "MYR", "PH" to "PHP",
        "LK" to "LKR", "NP" to "NPR", "BD" to "BDT", "PK" to "PKR", "BR" to "BRL",
        "MX" to "MXN", "CL" to "CLP", "CO" to "COP", "AR" to "ARS", "IL" to "ILS",
    )
    public fun suggest(tags: List<String>): SetupSuggestion {
        val language = tags.firstNotNullOfOrNull { SetupLanguage.match(it) } ?: SetupLanguage.English
        // Currency follows the primary locale only; secondary languages aren't locations.
        val parts = tags.firstOrNull().orEmpty().replace('_', '-').split('-').drop(1)
            .takeWhile { it.length != 1 } // don't interpret Unicode/private extensions as regions
        val region = parts.firstOrNull { it.length == 2 && it.all(Char::isLetter) }?.uppercase()
        val currency = currencies[region]?.takeIf { CurrencyCatalog.of(it) != null }
        return SetupSuggestion(language.tag, currency)
    }
}
