package com.ariadne.app

import com.ariadne.model.CurrencyCatalog

/** Explicit supported setup translations, not a claim that every app screen is translated. */
public enum class SetupLanguage(public val tag: String, public val nativeName: String) {
    English("en", "English"), Tamil("ta", "தமிழ்"), Hindi("hi", "हिन्दी"),
    French("fr", "Français"), German("de", "Deutsch"), Polish("pl", "Polski"),
    Spanish("es", "Español"), Korean("ko", "한국어"), Japanese("ja", "日本語"),
    Chinese("zh-Hans", "简体中文"), Arabic("ar", "العربية"), Russian("ru", "Русский"),

    // ── spoken, and not yet written out ──────────────────────────────────────────
    //
    // A person scrolling for their own language in a list of eleven does not see their
    // own language *because the interface is in English*: the row they are looking for
    // says ภาษาไทย, not "Thai". So the list is drawn twice — a ready translation in its
    // own script, and below it every other language by its own name, saying plainly
    // that only the first-run pages are covered and the rest is on its way.
    //
    // These are not selectable and do not pretend to be: choosing one would be a
    // preference the app cannot keep, which is worse than a list that says so.
    Portuguese("pt", "Português"), Italian("it", "Italiano"), Dutch("nl", "Nederlands"),
    Ukrainian("uk", "Українська"), Turkish("tr", "Türkçe"),
    Vietnamese("vi", "Tiếng Việt"), Thai("th", "ไทย"), Indonesian("id", "Bahasa Indonesia"),
    Malay("ms", "Bahasa Melayu"), Filipino("fil", "Filipino"), Bengali("bn", "বাংলা"),
    Telugu("te", "తెలుగు"), Marathi("mr", "मराठी"), Gujarati("gu", "ગુજરાતી"),
    Kannada("kn", "ಕನ್ನಡ"), Malayalam("ml", "മലയാളം"), Punjabi("pa", "ਪੰਜਾਬੀ"),
    Urdu("ur", "اردو"), Persian("fa", "فارسی"), Hebrew("he", "עברית"),
    Swahili("sw", "Kiswahili"), Amharic("am", "አማርኛ"), Yoruba("yo", "Yorùbá"),
    Hausa("ha", "Hausa"), Zulu("zu", "isiZulu"), Afrikaans("af", "Afrikaans"),
    Romanian("ro", "Română"), Greek("el", "Ελληνικά"), Czech("cs", "Čeština"),
    Hungarian("hu", "Magyar"), Swedish("sv", "Svenska"), Norwegian("no", "Norsk"),
    Danish("da", "Dansk"), Finnish("fi", "Suomi"), Icelandic("is", "Íslenska"),
    Croatian("hr", "Hrvatski"), Serbian("sr", "Српски"), Bulgarian("bg", "Български"),
    Slovak("sk", "Slovenčina"), Slovenian("sl", "Slovenščina"), Lithuanian("lt", "Lietuvių"),
    Latvian("lv", "Latviešu"), Estonian("et", "Eesti"), Georgian("ka", "ქართული"),
    Armenian("hy", "Հայերեն"), Kazakh("kk", "Қазақша"), Mongolian("mn", "Монгол"),
    Nepali("ne", "नेपाली"), Sinhala("si", "සිංහල"), Burmese("my", "မြန်မာ"),
    Khmer("km", "ខ្មែរ"), Lao("lo", "ລາວ"), Catalan("ca", "Català"), Basque("eu", "Euskara"),
    Galician("gl", "Galego"), Irish("ga", "Gaeilge"), Welsh("cy", "Cymraeg"),
    Albanian("sq", "Shqip"), Macedonian("mk", "Македонски"), Bosnian("bs", "Bosanski"),
    Belarusian("be", "Беларуская"), Azerbaijani("az", "Azərbaycan"), Uzbek("uz", "Oʻzbekcha"),
    Kyrgyz("ky", "Кыргызча"), Tajik("tg", "Тоҷикӣ"), Turkmen("tk", "Türkmençe"),
    Pashto("ps", "پښتو"), Kurdish("ku", "Kurdî"), AzerbaijaniCyrillic("az-Cyrl", "Азәрбајҹан"),
    Tagalog("tl", "Tagalog"), Javanese("jv", "Jawa"), Sundanese("su", "Basa Sunda"),
    Cebuano("ceb", "Cebuano");
    public companion object {
        /**
         * The twelve languages the first-run pages are written out in.
         *
         * `onboardingCopy` has a catalogue per entry here, and [coverage] is asserted
         * against `SetupText.entries.size`; a language outside this set has no strings and
         * must not be offered as a choice the app can honour.
         *
         * Twelve, not eleven: the ask was the eleven most-spoken with Polish and Tamil
         * kept, and Russian — the eighth most-spoken language in the world and the one
         * this list was missing — makes twelve.
         */
        public val translated: List<SetupLanguage> = listOf(
            // The eleven, in rough order of how many people speak them: Mandarin,
            // Spanish, English, Hindi, Arabic, Portuguese... we stop at these because
            // these are the ones with copy. Polish and Tamil are smaller by number and
            // stay because this app is used in Poland and in Tamil Nadu, and a list
            // built only from world totals would drop the people actually holding it.
            English, Chinese, Spanish, Hindi, Arabic, Russian,
            French, German, Japanese, Korean, Polish, Tamil,
        )

        /** The entry for a stored tag, translated or not: an archive must survive a restore. */
        public fun of(tag: String): SetupLanguage? = entries.firstOrNull { it.tag == tag }

        /** True when the first-run pages are written out in this language. */
        public fun isTranslated(tag: String): Boolean = translated.any { it.tag == tag }

        /** Every language whose own name matches [query], translated or not. */
        public fun search(query: String): List<SetupLanguage> {
            val q = query.trim().lowercase()
            if (q.isEmpty()) return entries
            return entries.filter {
                it.nativeName.lowercase().contains(q) || it.tag.lowercase().startsWith(q)
            }
        }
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
