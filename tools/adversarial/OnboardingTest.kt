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
        assertEquals(11, SetupLanguage.entries.size)
        for (language in SetupLanguage.entries) {
            assertEquals(SetupText.entries.size, OnboardingCopy.coverage(language.tag), language.tag)
            for (key in SetupText.entries) {
                val text = OnboardingCopy.text(language.tag, key)
                assertTrue(text.isNotBlank(), "${language.tag}:$key")
                assertFalse(text.contains("TODO"), "${language.tag}:$key")
            }
        }
    }
}
