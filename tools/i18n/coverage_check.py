"""No interface copy in the UI is a bare English literal, and every key a page names exists.

Why this gate exists
--------------------
The catalogue, the generated Kotlin and the ``Language`` lookup were finished and green
while every heading on screen stayed English, because nothing drew from them: ``Title``,
``Body``, ``Label``, ``Eyebrow`` and ``Masthead`` print what they are given, and the pages
gave them literals. The catalogue gate could not see that — it checks the catalogue
against itself. So this is the other half: it reads the pages.

Two rules, both mechanical:

1. **A key a page names is a key the enum has.** ``AppTextKey.TripsTitel`` is a typo the
   Compose typecheck would catch, on a runner, after a full Gradle resolve; here it is one
   line, in a second, with the file and the line.

2. **A string literal in the UI with an English word in it is a translation somebody
   forgot**, unless it is on the allow list below with a reason. "A word" is three or
   more Latin letters in a row, which skips numerals, roman section numbers, ``—``, ``›``,
   currency codes (``INR`` is three capitals) and the ``{placeholder}`` names a page
   passes beside a value. What it does catch is ``Title("Your Trips")`` — the exact
   failure this repo had, in thirty-six files.

The allow list is deliberately per file and per literal. Adding a line to it is a
decision someone has to write down; leaving a heading in English is not.

The baseline
------------
The pass over the pages is being done screen by screen, and the gate has to hold
the line while it does: ``english_baseline.txt`` lists every literal still English,
one per line as ``file:literal``. A literal in the baseline passes; a literal not in
it fails, so no screen can grow a new English string; a baseline line whose literal
no longer appears fails as stale, so the baseline only ever shrinks. When the last
line goes, delete the file and the gate is absolute.

    python3 tools/i18n/coverage_check.py           # exit 1 and list every offender
    python3 tools/i18n/coverage_check.py --write-baseline   # after wiring a screen, drop
                                                           # the literals it no longer has
"""

import pathlib
import re
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
BASELINE = pathlib.Path(__file__).parent / "english_baseline.txt"
sys.path.insert(0, str(ROOT / "tools/i18n"))
import build  # noqa: E402

UI_ROOT = ROOT / "ui/app/src/commonMain/kotlin/com/ariadne/app/ui"
DESIGN_ROOT = ROOT / "core/design/src/commonMain/kotlin/com/ariadne/design"
KEY_SOURCES = [ROOT / "ui/app/src", ROOT / "core", ROOT / "app", ROOT / "tools/adversarial"]

ESCAPES = {"n": "\n", "t": "\t", "r": "\r", "b": "\b", "f": "\f", "0": "\0"}


def string_literals(code):
    """Every string literal's span and body, as Kotlin sees them.

    A template may hold another literal inside its braces — `"${t.text(Key, "count" to n)}"`
    is ordinary Kotlin — so the scan walks `${…}` blocks to their matching brace, quotes
    and nested braces included, instead of stopping at the first `"` it meets.
    """
    spans = []
    i = 0
    n = len(code)
    while i < n:
        if code.startswith('"""', i):
            j = code.find('"""', i + 3)
            i = n if j < 0 else j + 3
            continue
        if code[i] != '"':
            i += 1
            continue
        start = i
        i += 1
        body = []
        while i < n and code[i] != '"':
            if code[i] == "\\":
                # Keep the escape so the body is what Kotlin builds: `\"` is a quote
                # character, `\\` a backslash. The allow list and the catalogue both
                # compare against that value, never against the source spelling.
                body.append(ESCAPES.get(code[i + 1], code[i + 1]))
                i += 2
            elif code.startswith("${", i):
                depth = 0
                j = i
                while j < n:
                    if code[j] == "{":
                        depth += 1
                    elif code[j] == "}":
                        depth -= 1
                        if depth == 0:
                            break
                    elif code[j] == '"':
                        # A nested literal: skip it whole.
                        k = j + 1
                        while k < n and code[k] != '"':
                            k += 2 if code[k] == "\\" else 1
                        j = k
                    j += 1
                body.append(code[i:j + 1])
                i = j + 1
            else:
                body.append(code[i])
                i += 1
        i += 1
        spans.append((start, "".join(body)))
    return spans
# What a template fills in at run time is a value, not a word: `${trip.name}` and `$count`
# are removed before the literal is examined, so `"{count} on this day"` is checked as
# " on this day" and `"${dayRange(a, b).size}"` as "".
INTERPOLATION_BLOCK = re.compile(r"\$\{[^{}]*(?:\{[^{}]*\}[^{}]*)*\}")
INTERPOLATION_SIMPLE = re.compile(r"\$[A-Za-z_]\w*")
KEY_REF = re.compile(r"\bAppTextKey\.([A-Za-z_]\w*)")
WORD = re.compile(r"[A-Za-z]{3,}")
CURRENCY_CODE = re.compile(r"^[A-Z]{3}$")
PLACEHOLDER_NAME = re.compile(r'^\s*to\s')

# Literals that are interface copy on purpose, each with the reason it is not translated.
# Everything else with an English word in it is a failure.
ALLOWED = {
    # The brand. A proper noun is the same word in every language.
    "*": {
        "Ariadne": "the brand name",
        "unused": "compiler suppression annotation argument, not interface copy",
    },
    "design/Components.kt": {
        "tnum": "a font feature tag, not words",
    },
    "design/TypeScale.kt": {
        "tnum": "a font feature tag, not words",
    },
    "design/Tap.kt": {
        "tapScale": "an animation label",
    },
    "design/Budget.kt": {
        "budget": "an animation label",
    },
    "design/Page.kt": {
        "rail": "an animation label",
        "railGutter": "an animation label",
        "scrollThumbAlpha": "an animation label",
    },
    "design/Accent.kt": {
        '$route: "$first" then "$second"': "a debug log line, never drawn",
    },
    "design/DemoReceipt.kt": {
        "demo:photo:$name": "an internal URI prefix and enum name identifying a demo asset, not words",
    },
    "design/DemoReceiptPhoto.kt": {
        "$caption, synthetic demo receipt": "accessibility content description for synthetic demo receipt",
    },
    "design/OnboardingTypeface.kt": {
        "zh-Hans": "a language tag, matched against the stored setting",
    },
    "design/Plate.kt": {
        # Merchant words a receipt sketch is chosen by; matched against a person's data,
        # never drawn.
        "chai": "a merchant-matching word", "coffee": "a merchant-matching word",
        "cafe": "a merchant-matching word", "shoe": "a merchant-matching word",
        "bata": "a merchant-matching word", "foot": "a merchant-matching word",
        "kiosk": "a merchant-matching word", "market": "a merchant-matching word",
        "night": "a merchant-matching word", "stall": "a merchant-matching word",
        "food": "a merchant-matching word", "warung": "a merchant-matching word",
        "museum": "a merchant-matching word", "ticket": "a merchant-matching word",
        "gallery": "a merchant-matching word",
    },
    "app/ui/pages/ReferenceExpenseIllustration.kt": {
        "tnum": "a font feature tag, not words",
    },
    "app/ui/pages/OnboardingPage.kt": {
        "English": "the English language's own name, shown as a native name in the language picker",
        "zh-Hans": "a BCP-47 tag compared against the chosen language, never drawn",
    },
    "app/ui/pages/PhotoPreview.kt": {
        "demo:": "a prefix marking an illustrative demo plate, not words",
        "demo:photo:": "a prefix marking an internal demo asset, not words",
        "Unknown demo photo: $photoPath": "an internal checkNotNull error message, never drawn",
    },
    "app/ui/pages/TravelReferenceStyle.kt": {
        "ARIADNE": "the brand wordmark",
    },
    "app/ui/pages/TripCardPng.kt": {
        "A Trip Card image must have non-zero dimensions.": "a require() message, never drawn",
    },
    "app/ui/pages/Camera.kt": {
        "Camera ready": "the platform camera's status sentinel: compared in the overlay, translated at render time",
        "Camera unavailable": "the platform camera's default status, translated at render time",
    },
    "app/ui/pages/BudgetPage.kt": {
        "tnum": "a font feature tag, not words",
    },
    "app/ui/AriadneApp.kt": {
        "route": "an animation label", "startup": "an animation label", "phase": "an animation label",
        "Key(": "the prefix stripped from an enum constant's name, never drawn",
    },
    "app/ui/pages/FramePage.kt": {
        "I couldn't find a price in that. Try saying the amount, such as ‘twelve fifty’.":
            "a voice reply: the speech model is English-only, so its answers stay English",
    },
    "app/ui/pages/TripCardPage.kt": {
        "BEGIN_CLOSE": "an audit kind as the store writes it, mapped to a key before drawing",
        "FINISH_SETTLED": "an audit kind as the store writes it, mapped to a key before drawing",
        "FINISH_UNSETTLED": "an audit kind as the store writes it, mapped to a key before drawing",
        "CANCEL_CLOSE": "an audit kind as the store writes it, mapped to a key before drawing",
        "REOPEN": "an audit kind as the store writes it, mapped to a key before drawing",
        "DELETED": "an audit kind as the store writes it, mapped to a key before drawing",
        "closed-trip": "a filename slug fallback, not words",
        "Ariadne-$safeSlug-card.png": "a filename built from the brand and the trip's name",
        " UTC · ": "the time-zone label, the same abbreviation everywhere",
        "ARIADNE · ": "the brand wordmark",
    },
    "app/ui/pages/JoinPage.kt": {
        "AR1-K7QM-2X9B-4HDR-8TQP": "an example share code, not words",
    },
    "app/ui/pages/VoiceUi.kt": {
        "voice-buffer": "an animation label", "voice-buffer-$index": "an animation label",
        "voice-waveform": "an animation label", "voice-wave-$index": "an animation label",
        "voice-disc-ring": "an animation label", "voice-disc-outer": "an animation label",
    },
    "app/ui/pages/CaptureOverlay.kt": {
        "Camera ready": "the platform camera's status sentinel, compared not drawn; the translated hint replaces it",
        "AI Glasses": "the product name of the wearable",
        "AI Glasses: ${wearable.status}": "the product name, then the platform's own status text",
        "meta ai glasses": "the product name, as the maker writes it",
    },
    "app/ui/pages/NewTripPage.kt": {
        "start": "an internal state key naming which date field is being picked, never drawn",
        "end": "an internal state key naming which date field is being picked, never drawn",
        "tnum": "a font feature tag, not words",
    },
    "app/ui/pages/DetailPage.kt": {
        "Suggested by Ariadne Sense": "Ariadne Sense on-device suggestion indicator",
    },
    "app/ui/pages/StatsPage.kt": {
        "AI Sense": "product feature badge tag, not words",
    },
    "app/ui/pages/SecondaryPages.kt": {
        "tnum": "a font feature tag, not words",
        "YYYY-MM-DD": "the date format the field parses",
        "Keep your own copy. Check suggested figures. Choose what you share.":
            "legal wording: stays English until a translation is signed off",
        "Your record is local. Optional services can connect outside the app. You control exports and sharing.":
            "legal wording: stays English until a translation is signed off",
        "Operator and contact details are still required before public release. These pages do not claim that legal review is complete.":
            "legal wording: stays English until a translation is signed off",
    },
}


LOOKUP_CALL = re.compile(r"(?:LocalTextTranslation\.current|translate)\(\s*$")


def template_regex(literal):
    """`"Show $translated"` and `"$day $month"` become regexes over their interpolations."""
    parts = []
    cursor = 0
    for match in re.finditer(r"\$\{[^{}]*\}|\$[A-Za-z_]\w*", literal):
        parts.append(re.escape(literal[cursor:match.start()]))
        parts.append("(.+?)")
        cursor = match.end()
    parts.append(re.escape(literal[cursor:]))
    return re.compile("^" + "".join(parts) + "$", re.S)


def resolves(literal, english):
    """Does a lookup literal have a catalogue entry, exactly or as a filled template?

    `Language.text(source)` first looks for a key whose English is the source, then
    matches the source against every template with `{placeholders}`. This is the same
    test, so a lookup that would silently draw English is caught here.
    """
    if "$" not in literal:
        wanted = literal.strip().lower()
        return any(value.strip().lower() == wanted for value in english)
    pattern = template_regex(literal)
    for value in english:
        if "{" not in value:
            continue
        filled = re.sub(r"\{([A-Za-z][A-Za-z0-9]*)\}", lambda m: m.group(1), value)
        if pattern.match(filled):
            return True
    return False


def strip_comments(text):
    """Comments are documentation: a KDoc example of ``Title("Your Trips")`` is not a call."""
    out = []
    i = 0
    n = len(text)
    while i < n:
        if text.startswith("//", i):
            j = text.find("\n", i)
            i = n if j < 0 else j
        elif text.startswith("/*", i):
            j = text.find("*/", i + 2)
            seg = text[i:(n if j < 0 else j + 2)]
            out.append("\n" * seg.count("\n"))
            i = n if j < 0 else j + 2
        else:
            out.append(text[i])
            i += 1
    return "".join(out)


def enum_members():
    """The keys the generated enum declares, in order."""
    text = build.KEY_TARGET.read_text(encoding="utf-8")
    body = re.search(r"public enum class AppTextKey \{(.*?)\n\}", text, re.S).group(1)
    return {name.strip() for name in body.split(",") if name.strip()}


def kotlin_files():
    out = subprocess.check_output(["git", "ls-files", "-z", "--", "*.kt"], cwd=ROOT).decode()
    return [ROOT / name for name in out.split("\0") if name]


def check_keys(members, files):
    problems = []
    for path in files:
        if not any(str(path).startswith(str(root)) for root in KEY_SOURCES):
            continue
        if path.name in ("AppCopy.kt", "AppCopyCatalogues.kt", "AppTextKey.kt"):
            continue
        code = strip_comments(path.read_text(encoding="utf-8"))
        for match in KEY_REF.finditer(code):
            if match.group(1) not in members and match.group(1) not in ("entries", "values", "valueOf"):
                line = code.count("\n", 0, match.start()) + 1
                problems.append(f"{path.relative_to(ROOT)}:{line}: AppTextKey.{match.group(1)} is not a key")
    return problems


def check_literals(files, english):
    problems = []
    english_literals = []
    allowed_hits = {key: set() for key in ALLOWED}
    for path in files:
        rel = path.relative_to(ROOT).as_posix()
        if not (rel.startswith("ui/app/src/commonMain/kotlin/com/ariadne/app/ui/")
                or rel.startswith("core/design/src/commonMain/kotlin/com/ariadne/design/")):
            continue
        short = rel.split("kotlin/com/ariadne/")[-1]
        allowed = dict(ALLOWED.get("*", {}))
        allowed.update(ALLOWED.get(short, {}))
        code = strip_comments(path.read_text(encoding="utf-8"))
        for start, literal in string_literals(code):
            prose = INTERPOLATION_SIMPLE.sub("", INTERPOLATION_BLOCK.sub("", literal))
            if not WORD.search(prose) or CURRENCY_CODE.match(literal):
                continue
            # `"name" to value` — a placeholder's name, which must stay the English one.
            if PLACEHOLDER_NAME.match(code[start + len(literal) + 2:start + len(literal) + 10]):
                continue
            # A literal handed straight to the lookup is a key, not copy: the design module
            # cannot import `AppTextKey`, so it asks by English. It must still resolve.
            if LOOKUP_CALL.search(code[max(0, start - 60):start]):
                if not resolves(literal, english):
                    problems.append(f"{rel}:{line_of(code, start)}: lookup literal matches no catalogue key: {literal!r}")
                continue
            if literal in allowed:
                allowed_hits_key = "*" if literal in ALLOWED.get("*", {}) else short
                allowed_hits[allowed_hits_key].add(literal)
                continue
            english_literals.append((rel, literal, line_of(code, start)))
    # An allow-list entry nothing matches any more is a lie about the code; drop it.
    for key, hits in allowed_hits.items():
        for literal in ALLOWED.get(key, {}):
            if literal not in hits and key != "*":
                problems.append(f"allow list: {key}: {literal!r} no longer appears in the file")
    return problems, english_literals


def against_baseline(english_literals, write):
    """The literals still English, checked against the baseline that may only shrink."""
    if not english_literals:
        if BASELINE.exists() and not write:
            return [f"{BASELINE.name}: no literal is English any more; delete the file"]
        return []
    # `!r` keeps a literal with a line break in it on one line of the baseline.
    lines = [f"{rel}:{literal!r}" for rel, literal, _ in english_literals]
    if write:
        BASELINE.write_text("\n".join(lines) + "\n", encoding="utf-8")
        print(f"wrote {BASELINE.name}: {len(lines)} literals still English")
        return []
    if not BASELINE.exists():
        return [f"{rel}:{line}: English literal drawn as interface copy: {literal!r}"
                for rel, literal, line in english_literals]
    known = set(BASELINE.read_text(encoding="utf-8").splitlines())
    problems = [f"{rel}:{line}: new English literal (not in {BASELINE.name}): {literal!r}"
                for rel, literal, line in english_literals if f"{rel}:{literal!r}" not in known]
    present = set(lines)
    problems += [f"{BASELINE.name}: stale, the literal is no longer in the code: {line}"
                 for line in sorted(known - present)]
    return problems


def line_of(code, position):
    return code.count("\n", 0, position) + 1


def main(argv=None):
    argv = sys.argv[1:] if argv is None else argv
    write = "--write-baseline" in argv
    members = enum_members()
    english = [source for _, source in build.keys()]
    files = kotlin_files()
    key_problems = check_keys(members, files)
    literal_problems, english_literals = check_literals(files, english)
    problems = key_problems + literal_problems + against_baseline(english_literals, write)
    for problem in problems:
        print(problem)
    if problems:
        print(f"i18n coverage: {len(problems)} problem(s)")
        return 1
    if english_literals:
        print(f"i18n coverage: {len(members)} keys exist and are named correctly; "
              f"{len(english_literals)} literals still English, all listed in {BASELINE.name}")
        return 0
    pages = sum(1 for p in files if "/com/ariadne/app/ui/" in str(p))
    print(f"i18n coverage: every interface string in {pages} UI files is drawn from the "
          f"{len(members)} catalogued keys, or is on the allow list with a reason")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
