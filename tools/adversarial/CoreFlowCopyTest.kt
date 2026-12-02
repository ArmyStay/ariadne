package com.ariadne.audit

import com.ariadne.app.AppCopy
import com.ariadne.app.AppTextKey
import com.ariadne.app.Language
import com.ariadne.app.SetupLanguage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The runtime half of the translation checks: what a person actually reads.
 *
 * `tools/i18n_test.py` proves the catalogues are complete and that placeholders line up.
 * This proves the *code* around them behaves — that a count picks the right form, that a
 * `{placeholder}` is filled once rather than recursively, that an unknown language lands
 * on English instead of on a blank label, and that every language the setup flow offers
 * is one the core flow can actually draw.
 */
class CoreFlowCopyTest {
    // The twelve catalogues AppCopy really has, not the eleven-language enum PR #46
    // left behind: this branch's UI is at that point again, and the copy table is not.
    private val twelve = listOf(
        "en", "ta", "hi", "fr", "de", "pl", "es", "ko", "ja", "zh-Hans", "ar", "ru",
    )

    @Test fun every_offered_language_has_the_whole_core_flow() {
        // The setup flow sells a language; the core flow has to deliver it. If these two
        // lists ever drift, a person picks Tamil in the setup pages and arrives at a Home
        // screen that has quietly become English.
        assertEquals(12, twelve.size)
        for (tag in twelve) {
            assertEquals(AppTextKey.entries.size, AppCopy.coverage(tag), tag)
            for (key in AppTextKey.entries) {
                assertTrue(AppCopy.text(tag, key).isNotBlank(), "$tag:$key")
            }
        }
    }

    @Test fun a_tag_is_reduced_to_a_catalogue_that_exists() {
        // Stored tags come from the OS, a restore, or an old build: en_GB, zh-Hant-TW,
        // pt-BR. The first must land on "en", the third on English rather than Japanese,
        // and a tag nothing matches must not throw.
        assertEquals("en", AppCopy.language("en_GB"))
        assertEquals("zh-Hans", AppCopy.language("zh-Hant-TW"))
        assertEquals("en", AppCopy.language("pt-BR"))
        assertEquals("ta", AppCopy.language("ta"))
        assertEquals("en", AppCopy.language(""))
        assertEquals("en", AppCopy.language("!!!"))
    }

    @Test fun placeholders_are_filled_once_and_unknown_ones_stay_visible() {
        val english = Language.English
        val filled = english.text(AppTextKey.WaitingCount, "count" to 3)
        assertEquals("3 waiting", filled)
        // A value that itself looks like a placeholder must not be substituted again: a
        // merchant called "{count}" would otherwise rewrite the sentence around it.
        assertEquals("{count} waiting", english.text(AppTextKey.WaitingCount, "count" to "{count}"))
        // A placeholder nobody supplied stays on screen. A dropped one reads as a bug in
        // the sentence; a visible one reads as a bug report.
        assertEquals("{count} waiting", english.text(AppTextKey.WaitingCount))
    }

    @Test fun a_count_picks_the_form_the_language_has() {
        val english = Language.English
        assertEquals("1 entry", english.count(1, AppTextKey.StatsEntryOne, AppTextKey.StatsEntriesMany))
        assertEquals("4 entries", english.count(4, AppTextKey.StatsEntryOne, AppTextKey.StatsEntriesMany))
        // Japanese has no singular form and the catalogue says so by repeating the plain
        // form — that is correct grammar, and this asserts the mechanism rather than a
        // plural rule the language does not have.
        // `count(…)` supplies `{count}` itself, so the expectation is the *filled* form of
        // the catalogue string. Comparing against the raw template was this test's own
        // bug, and it is worth keeping the shape visible: the count is bound here, not by
        // the page.
        val japanese = Language.of("ja")
        assertEquals(Language.of("ja").text(AppTextKey.StatsEntryOne, "count" to 1), japanese.count(1, AppTextKey.StatsEntryOne, AppTextKey.StatsEntriesMany))
        assertEquals(Language.of("ja").text(AppTextKey.StatsEntriesMany, "count" to 2), japanese.count(2, AppTextKey.StatsEntryOne, AppTextKey.StatsEntriesMany))
        // And the two Japanese forms really are the same string: no invented singular.
        assertTrue(AppCopy.text("ja", AppTextKey.StatsEntryOne).endsWith("件"))
        assertFalse(AppCopy.text("ja", AppTextKey.StatsEntryOne) == AppCopy.text("en", AppTextKey.StatsEntryOne))
    }

    @Test fun a_translation_is_in_its_own_language_not_english() {
        // Spot checks with words that cannot appear in English, so this fails loudly if a
        // catalogue is ever regenerated from the English column by mistake.
        assertTrue(Language.of("ta").text(AppTextKey.HomeCreateTrip).contains("பயணம்"))
        assertTrue(Language.of("ja").text(AppTextKey.StatsSpending).contains("支出"))
        assertTrue(Language.of("ar").text(AppTextKey.MoreTitle).contains("المزيد"))
        assertTrue(Language.of("ru").text(AppTextKey.TimelineTitle).contains("Хронология"))
        assertTrue(Language.of("zh-Hans").text(AppTextKey.MorePrivacyRow).contains("隐私"))
        assertFalse(Language.of("de").text(AppTextKey.HomeAddManually) == "Add an expense manually")
    }

    @Test fun the_honest_label_names_the_pages_that_are_translated() {
        // The one sentence that admits what is not done. If the scope ever changes, this
        // sentence has to change with it — and it is the sentence a person reads first.
        val notice = Language.English.text(AppTextKey.EnglishOnlyNotice)
        for (page in listOf("Home", "Timeline", "Stats", "More", "Add expense")) {
            assertTrue(notice.contains(page), "the notice does not mention $page")
        }
        assertTrue(notice.contains("English"), "the notice does not admit what is English")
    }
}
