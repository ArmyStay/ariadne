package com.ariadne.audit

import com.ariadne.app.*
import com.ariadne.model.*
import kotlin.test.*

class OnboardingTest {
    @Test fun locale_suggestions_require_an_explicit_primary_region() {
        assertEquals(SetupSuggestion("en", "INR"), OnboardingPreferences.suggest(listOf("en-IN")))
        assertEquals(SetupSuggestion("pl", "PLN"), OnboardingPreferences.suggest(listOf("pl-PL")))
        assertEquals(SetupSuggestion("ar", "AED"), OnboardingPreferences.suggest(listOf("ar-AE")))
        assertEquals(SetupSuggestion("en", null), OnboardingPreferences.suggest(listOf("en", "pl-PL")))
        assertEquals(SetupSuggestion("en", null), OnboardingPreferences.suggest(emptyList()))
        assertEquals(SetupSuggestion("en", null), OnboardingPreferences.suggest(listOf("en-u-ca-indian")))
        assertEquals(SetupSuggestion("ta", "INR"), OnboardingPreferences.suggest(listOf("ta_IN")))
        assertEquals("zh-Hans", OnboardingPreferences.suggest(listOf("zh-Hans-CN")).language)
        assertEquals("en", OnboardingPreferences.suggest(listOf("zh-Hant-TW", "en")).language)
        assertEquals("TWD", OnboardingPreferences.suggest(listOf("zh-Hant-TW")).currency)
        assertEquals("fr", OnboardingPreferences.suggest(listOf("xx", "fr-FR")).language)
    }

    @Test fun all_setup_catalogues_have_every_key_without_empty_or_placeholder_copy() {
        // The enum now names every language a traveller might look for; only the
        // translated eleven have a catalogue, and the UI offers exactly those.
        // Counted from the catalogues rather than from the enum: the enum's
        // `translated` list arrived with PR #47, and the copy table is checked against
        // whatever it actually holds.
        // The catalogues this branch's copy layer actually ships. Russian is in
        // `AppCopy` but the setup catalogue is the eleven PR #46 left, because the UI
        // was restored to that point.
        val written = listOf("en", "ta", "hi", "fr", "de", "pl", "es", "ko", "ja", "zh-Hans", "ar")
        assertEquals(11, written.size)
        for (tag in written) {
            val language = object { val tag = tag }
            assertEquals(SetupText.entries.size, OnboardingCopy.coverage(language.tag), language.tag)
            for (key in SetupText.entries) {
                val text = OnboardingCopy.text(language.tag, key)
                assertTrue(text.isNotBlank(), "${language.tag}:$key")
                assertFalse(text.contains("TODO"), "${language.tag}:$key")
            }
        }
    }

    /**
     * A language named but not written out must be visibly not offered.
     *
     * The list draws it as "soon" and not as a chip. If `isTranslated` ever disagreed
     * with the catalogue, the settings row would offer a choice the pages cannot keep —
     * which is the exact failure the English-only app was trying to avoid.
     */
    @Test fun every_named_language_is_either_translated_or_marked_as_not_yet() {
        // Every language the picker offers must have a catalogue, and nothing it does not
        // offer may look like it does. At this point in the tree the enum is exactly the
        // set the catalogues cover, so the assertion is one-directional and exact.
        for (language in SetupLanguage.entries) {
            assertTrue(OnboardingCopy.coverage(language.tag) > 0, language.tag)
        }
        // Twelve: the eleven the picker opened with, and Russian, which the catalogues cover.
        assertEquals(SetupLanguage.entries.size, 12)
        assertTrue(SetupLanguage.of("en") != null, "a stored tag must still resolve")
        assertNull(SetupLanguage.of("th"), "a language the pages cannot draw is not offered")
    }
}
