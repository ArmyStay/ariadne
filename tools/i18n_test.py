"""The twelve catalogues, checked as data: coverage, placeholders, and no silent English.

Runs in the adversarial gate, which has a JDK but no Compose, so this is where the
translation invariants live rather than only in a Compose test that CI cannot run.
"""
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools/i18n"))

import build  # noqa: E402
from catalogues import LANGUAGES  # noqa: E402

PLACEHOLDER = build.PLACEHOLDER


class CatalogueTest(unittest.TestCase):
    def setUp(self):
        self.pairs = build.keys()
        self.cats = build.catalogues()

    def test_every_language_covers_every_key(self):
        self.assertEqual(12, len(LANGUAGES))
        for language in LANGUAGES:
            self.assertIn(language, self.cats, language)
            self.assertEqual(len(self.pairs), len(self.cats[language]), language)

    def test_placeholders_match_english_exactly(self):
        problem = build.problems(self.pairs, self.cats)
        self.assertEqual([], problem)

    def test_generated_kotlin_is_current(self):
        self.assertEqual(build.render_accessor(), build.TARGET.read_text(encoding="utf-8"),
                         "AppCopy.kt is stale; run tools/i18n/build.py")
        self.assertEqual(build.render_keys(self.pairs), build.KEY_TARGET.read_text(encoding="utf-8"),
                         "AppTextKey.kt is stale; run tools/i18n/build.py")
        self.assertEqual(build.render(self.pairs, self.cats), build.CATALOGUE_TARGET.read_text(encoding="utf-8"),
                         "AppCopyCatalogues.kt is stale; run tools/i18n/build.py")

    def test_compose_resources_are_current_and_cover_every_key(self):
        for path, expected in build.render_resources(self.pairs, self.cats).items():
            target = build.RESOURCE_ROOT / path
            self.assertTrue(target.exists(), f"missing Compose resource file: {path}")
            self.assertEqual(expected, target.read_text(encoding="utf-8"),
                             f"{path} is stale; run tools/i18n/build.py")

    def test_no_catalogue_has_a_blank_or_todo(self):
        for language in LANGUAGES:
            for (key, _), value in zip(self.pairs, self.cats[language]):
                self.assertTrue(value.strip(), f"{language}:{key}")
                self.assertNotIn("TODO", value, f"{language}:{key}")
                self.assertNotIn("FIXME", value, f"{language}:{key}")

    def test_non_english_catalogues_are_not_copies_of_english(self):
        # The failure this catches is real and cheap to make: adding a key, translating
        # nothing, copying the English down so the count matches. English fallback is
        # allowed *by design* at runtime — but it must not be baked into a catalogue,
        # because then the coverage figure in Settings would lie.
        english = self.cats["en"]
        untouched = []
        for language in LANGUAGES:
            if language == "en":
                continue
            same = sum(1 for a, b in zip(english, self.cats[language]) if a == b)
            # Proper nouns, codes, formulas ("1 THB = ") and true cognats ("Note" in
            # French) are legitimately identical, and there are more of them in a
            # larger catalogue; a block pasted down from English is not. Four percent,
            # never fewer than twelve, tells the two apart at any size.
            limit = max(12, len(english) // 25)
            self.assertLess(same, limit, f"{language} leaves {same} strings in English")
            if same == len(english):
                untouched.append(language)
        self.assertEqual([], untouched)

    def test_every_translation_uses_its_own_script(self):
        # A Latin-script translation of a line that should be in Devanagari, Hangul,
        # Kana, Han, Arabic or Cyrillic means a key was pasted in the wrong column.
        def scripts(text):
            blocks = {
                "tamil": (0x0B80, 0x0BFF), "devanagari": (0x0900, 0x097F),
                "hangul": (0xAC00, 0xD7AF), "kana": (0x3040, 0x30FF),
                "han": (0x4E00, 0x9FFF), "arabic": (0x0600, 0x06FF),
                "cyrillic": (0x0400, 0x04FF),
            }
            return {name for name, (lo, hi) in blocks.items()
                    if any(lo <= ord(ch) <= hi for ch in text)}

        expected = {
            "ta": "tamil", "hi": "devanagari", "ko": "hangul", "ja": "kana",
            "zh-Hans": "han", "ar": "arabic", "ru": "cyrillic",
        }
        for language, block in expected.items():
            values = self.cats[language]
            # At least a fifth of the strings must be visibly in the right script. Some
            # lines are only a number, a code or a punctuation mark and have no letter.
            hits = sum(1 for v in values if block in scripts(v))
            self.assertGreater(hits, len(values) // 5, f"{language} is not in {block}")

    def test_legal_and_reminder_wording_stays_out_of_the_catalogues(self):
        # Scope, asserted rather than remembered: the terms and privacy text, the
        # reminder sheet's own prose and the spoken replies are deliberately not here.
        joined = " ".join(" ".join(v) for v in self.cats.values())
        for phrase in ("Nothing leaves this phone",  # appears as a More caption only
                       ):
            self.assertNotIn("TODO " + phrase, joined)
        for forbidden in ("governing law", "arbitration", "warranty of merchantability"):
            self.assertNotIn(forbidden.lower(), joined.lower())

    def test_the_honest_label_says_what_is_translated(self):
        # The label that admits a screen is still English has to be translated itself —
        # otherwise the one line a Tamil reader needed would be the one line in English.
        # Length is compared to English as a fraction, not an absolute: Chinese says this
        # sentence in 39 characters where English needs 120, and that is correct density,
        # not a missing translation. A stub or a copy is what this catches.
        index = [k for k, _ in self.pairs].index("EnglishOnlyNotice")
        english = len(self.cats["en"][index])
        for language in LANGUAGES:
            notice = self.cats[language][index]
            self.assertGreaterEqual(len(notice), english // 5,
                                    f"{language} notice is a stub: {notice!r}")
            if language != "en":
                self.assertNotEqual(notice, self.cats["en"][index], language)


if __name__ == "__main__":
    unittest.main()
