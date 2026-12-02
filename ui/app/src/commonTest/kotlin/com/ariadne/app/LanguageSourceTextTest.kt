package com.ariadne.app

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * `Language.text(source)` translates an English sentence it has no key for by matching
 * it against the catalogue's `{placeholder}` templates, so a figure inside it survives.
 *
 * The match used to take the first template that fit, and `{day} {month} {year}` fits
 * any line with two spaces in it. A share code's failure reason — "A trip code is
 * sixteen characters after AR1 — this one has 12." — came out as a mangled date. These
 * tests hold the line: a template must bring words of its own, a count must be a
 * number, and prose that merely ends in a template's last word is left alone.
 */
class LanguageSourceTextTest {

    private val french = Language.of("fr")

    @Test
    fun a_sentence_with_a_key_is_translated() {
        assertEquals("Le code est trop long.", french.text("The code is too long."))
    }

    @Test
    fun a_figured_sentence_keeps_its_figure() {
        assertEquals(
            "Un code de voyage compte seize caractères après AR1 — celui-ci en a 12.",
            french.text("A trip code is sixteen characters after AR1 — this one has 12."),
        )
        assertEquals(
            "La ligne 3 du registre est endommagée.",
            french.text("Line 3 of the ledger is damaged."),
        )
    }

    @Test
    fun a_template_of_holes_alone_never_claims_a_sentence() {
        val merchant = "Nilgiri Provisions and Sons"
        assertEquals(merchant, french.text(merchant))
    }

    @Test
    fun prose_that_ends_in_a_counted_word_is_not_a_count() {
        assertEquals("I walked for days", french.text("I walked for days"))
    }

    @Test
    fun a_familiar_counted_phrase_still_translates() {
        assertEquals("5 jours", french.text("5 days"))
        assertEquals("3 en attente", french.text("3 waiting"))
    }

    @Test
    fun the_most_specific_template_wins() {
        assertEquals("Étude de lunch", french.text("Plate study of lunch"))
    }

    @Test
    fun english_passes_everything_through_unchanged() {
        val source = "A trip code is sixteen characters after AR1 — this one has 12."
        assertEquals(source, Language.English.text(source))
        assertTrue(Language.English.text("The code is too long.") == "The code is too long.")
    }
}
