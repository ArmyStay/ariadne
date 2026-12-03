"""Render Compose resources and the synchronous catalogue bridge from i18n sources.

    python3 tools/i18n/build.py            # write the Kotlin
    python3 tools/i18n/build.py --check    # fail if the committed Kotlin is stale

The Kotlin file is generated so that "the app's copy" and "the copy the checks run over"
can never be two different things.
"""
import re
import sys
from html import escape as xml_escape
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
KEY_FILE = ROOT / "tools/i18n/keys.txt"
TARGET = ROOT / "ui/app/src/commonMain/kotlin/com/ariadne/app/AppCopy.kt"
KEY_TARGET = ROOT / "ui/app/src/commonMain/kotlin/com/ariadne/app/AppTextKey.kt"
CATALOGUE_TARGET = ROOT / "ui/app/src/commonMain/kotlin/com/ariadne/app/AppCopyCatalogues.kt"
RESOURCE_ROOT = ROOT / "ui/app/src/commonMain/composeResources"

sys.path.insert(0, str(ROOT / "tools/i18n"))
from catalogues import CATALOGUES, LANGUAGES, MORE  # noqa: E402
from settings import SETTINGS_KEYS, LANGUAGES as SETTINGS_COPY  # noqa: E402
from navigation import NAVIGATION_KEYS, CATALOGUES as NAVIGATION_COPY  # noqa: E402
from more import MORE_KEYS as MORE_FLOW_KEYS, CATALOGUES as MORE_FLOW_COPY  # noqa: E402
from more_extra import MORE_EXTRA_KEYS, CATALOGUES as MORE_EXTRA_COPY  # noqa: E402
from dates import DATE_KEYS, CATALOGUES as DATE_COPY  # noqa: E402
from platform_copy import PLATFORM_KEYS, CATALOGUES as PLATFORM_COPY  # noqa: E402
from feedback import FEEDBACK_KEYS, CATALOGUES as FEEDBACK_COPY  # noqa: E402
from screens import SCREEN_KEYS, CATALOGUES as SCREEN_COPY  # noqa: E402
from stats_extra import STATS_EXTRA_KEYS, CATALOGUES as STATS_EXTRA_COPY  # noqa: E402

PLACEHOLDER = re.compile(r"\{([A-Za-z][A-Za-z0-9]*)\}")


def keys():
    """(key, English source) in file order, without the comment lines."""
    out = []
    for line in KEY_FILE.read_text(encoding="utf-8").splitlines():
        if not line.strip() or line.startswith("#"):
            continue
        key, _, source = line.partition("\t")
        out.append((key.strip(), source))
    return out + SETTINGS_KEYS + NAVIGATION_KEYS + MORE_FLOW_KEYS + MORE_EXTRA_KEYS + DATE_KEYS + PLATFORM_KEYS + FEEDBACK_KEYS + SCREEN_KEYS + STATS_EXTRA_KEYS


def catalogues():
    merged = dict(CATALOGUES)
    merged.update(MORE)
    for language in LANGUAGES:
        merged[language] = merged[language] + SETTINGS_COPY[language]
        merged[language] = merged[language] + NAVIGATION_COPY[language]
        merged[language] = merged[language] + MORE_FLOW_COPY[language]
        merged[language] = merged[language] + MORE_EXTRA_COPY[language]
        merged[language] = merged[language] + DATE_COPY[language]
        merged[language] = merged[language] + PLATFORM_COPY[language]
        merged[language] = merged[language] + FEEDBACK_COPY[language]
        merged[language] = merged[language] + SCREEN_COPY[language]
        merged[language] = merged[language] + STATS_EXTRA_COPY[language]
    return merged


def problems(pairs, cats):
    """Everything a catalogue can get wrong, as a list of sentences.

    Runs in the gate, not just at generation time: the file can be regenerated from a
    catalogue with a dropped placeholder and still compile. A key declared in two
    sources is the same kind of wrong: the enum would carry it twice.
    """
    found = []
    seen = set()
    for key, _ in pairs:
        if key in seen:
            found.append(f"{key}: declared twice; the second declaration would duplicate the enum entry")
        seen.add(key)
    for language in LANGUAGES:
        values = cats.get(language)
        if values is None:
            found.append(f"{language}: no catalogue")
            continue
        if len(values) != len(pairs):
            found.append(f"{language}: {len(values)} strings for {len(pairs)} keys")
            continue
        for (key, source), value in zip(pairs, values):
            if not value.strip():
                found.append(f"{language}:{key}: empty")
                continue
            if "TODO" in value or "FIXME" in value:
                found.append(f"{language}:{key}: placeholder left in")
            want = sorted(PLACEHOLDER.findall(source))
            got = sorted(PLACEHOLDER.findall(value))
            if want != got:
                found.append(f"{language}:{key}: placeholders {got} where English has {want}")
    # A key nobody translated into English is a key nobody translated at all.
    en = cats.get("en", [])
    for (key, source), value in zip(pairs, en):
        if source.strip() != value.strip():
            found.append(f"en:{key}: catalogue says {value!r}, keys.txt says {source!r}")
    return found


def render_keys(pairs):
    members = "\n".join(f"    {key}," for key, _ in pairs)
    return f'''package com.ariadne.app

/** Generated catalogue keys. Keep their order in sync with the checked i18n sources. */
public enum class AppTextKey {{
{members}
}}
'''


def render(pairs, cats):
    # One `by lazy` block per language. A single property initialiser would put every
    # string of every language into `<clinit>`, and the JVM caps a method's bytecode at
    # 64 KiB — a catalogue of this size does not fit (kotlinc: "Method too large").
    # Each lazy block compiles to its own class, so the initialiser only builds twelve
    # delegates.
    body = []
    for language in LANGUAGES:
        body.append(f'    private val {identifier(language)}: List<String> by lazy {{ listOf(')
        for value in cats[language]:
            body.append(f'        "{escape(value)}",')
        body.append("    ) }")
        body.append("")
    lists = "\n".join(body)
    entries = ",\n".join(f'        "{language}" to {identifier(language)}' for language in LANGUAGES)
    return f'''package com.ariadne.app

/**
 * Catalogued interface copy in twelve languages.
 *
 * Generated by `py tools/i18n/build.py` from the checked-in i18n catalogues. Do not edit
 * this file: an edit here is erased by the next generation, and `tools/i18n_test.py`
 * fails if the committed copy is stale.
 *
 * Catalogued copy covers setup, Settings, platform storage disclosures, dates, Home,
 * Trips, Timeline, Stats and More. Common manual-expense actions are also catalogued;
 * some secondary screens still have English copy while translation continues. A
 * person's data — trip names, merchants, notes, receipt text and currency codes — is
 * never translated.
 *
 * An unknown language falls back to English on purpose — a person whose device is set to
 * a language this app has not written out gets English, not a blank screen — and the
 * fallback is visible in Settings, which shows what each language covers.
 */
internal object AppCopyCatalogues {{
{lists}
    private val catalogues: Map<String, List<String>> by lazy {{ mapOf(
{entries},
    ) }}

    /** The stored tag, reduced to the twelve this app writes out. */
    fun language(tag: String): String {{
        val bare = tag.replace('_', '-')
        val known = catalogues.keys.firstOrNull {{ it == bare }}
        if (known != null) return known
        val base = bare.substringBefore('-').lowercase()
        if (base == "zh") return if ("hant" in bare.lowercase()) "zh-Hans" else "zh-Hans"
        return catalogues.keys.firstOrNull {{ it.lowercase() == base }} ?: "en"
    }}

    /** The translation, or English when the key is missing. Never blank. */
    fun text(language: String, key: AppTextKey): String =
        catalogues[language(language)]?.getOrNull(key.ordinal)
            ?: catalogues.getValue("en")[key.ordinal]

    /** How many keys each language covers, for the Settings list. */
    fun coverage(language: String): Int = catalogues[language(language)]?.size ?: 0
}}
'''


def render_accessor():
    """Keep the established AppCopy API as a small bridge to the generated catalogue."""
    return '''package com.ariadne.app

/** Synchronous compatibility accessor for the catalogue-backed interface copy. */
public object AppCopy {
    public fun language(tag: String): String = AppCopyCatalogues.language(tag)
    public fun text(language: String, key: AppTextKey): String = AppCopyCatalogues.text(language, key)
    public fun coverage(language: String): Int = AppCopyCatalogues.coverage(language)
}
'''


def resource_name(key: str) -> str:
    """Compose resources use Android-compatible lowercase underscore names."""
    return re.sub(r"(?<!^)(?=[A-Z])", "_", key).lower()


def render_resources(pairs, cats):
    """Render the same checked catalogues as Compose Multiplatform string resources."""
    files = {}
    for language in LANGUAGES:
        # Compose resources use standard Android locale qualifiers. Simplified Chinese
        # is the only catalogue whose language tag includes a script subtag.
        folder = "values" if language == "en" else (
            "values-zh-rCN" if language == "zh-Hans" else f"values-{language}"
        )
        rows = ['<?xml version="1.0" encoding="UTF-8"?>', '<resources>']
        for (key, _), value in zip(pairs, cats[language]):
            # Keep the named {placeholder} contract intact. `formatted=false` prevents
            # Android/Compose's positional formatter from interpreting percent signs
            # in ordinary copy; Language still applies named placeholder values.
            rows.append(
                f'    <string name="{resource_name(key)}" formatted="false">'
                f'{xml_escape(value, quote=False)}</string>'
            )
        rows.append('</resources>')
        files[f"{folder}/strings.xml"] = "\n".join(rows) + "\n"
    return files


def identifier(language: str) -> str:
    """A Kotlin identifier for a language tag: `zh-Hans` -> `zhHans`, `en` -> `en`."""
    first, *rest = language.replace("_", "-").split("-")
    return first.lower() + "".join(part.capitalize() for part in rest)


def escape(value: str) -> str:
    return value.replace("\\", "\\\\").replace('"', '\\"').replace("$", "\\$")


def main(argv):
    pairs, cats = keys(), catalogues()
    found = problems(pairs, cats)
    if found:
        print("\n".join(found[:40]))
        print(f"{len(found)} problems; nothing written")
        return 1
    rendered_keys = render_keys(pairs)
    rendered_catalogues = render(pairs, cats)
    rendered_accessor = render_accessor()
    resources = render_resources(pairs, cats)
    if "--check" in argv:
        expected = {
            KEY_TARGET: rendered_keys,
            CATALOGUE_TARGET: rendered_catalogues,
            TARGET: rendered_accessor,
        }
        stale_kotlin = [path.relative_to(ROOT) for path, content in expected.items()
                        if not path.exists() or path.read_text(encoding="utf-8") != content]
        if stale_kotlin:
            print(f"Generated Kotlin is stale ({', '.join(map(str, stale_kotlin))}); run tools/i18n/build.py")
            return 1
        stale = [path for path, content in resources.items()
                 if not (RESOURCE_ROOT / path).exists()
                 or (RESOURCE_ROOT / path).read_text(encoding="utf-8") != content]
        if stale:
            print(f"Compose resources are stale ({', '.join(stale[:3])}); run tools/i18n/build.py")
            return 1
        print(f"i18n: {len(pairs)} keys × {len(LANGUAGES)} languages, generated file current")
        return 0
    TARGET.parent.mkdir(parents=True, exist_ok=True)
    KEY_TARGET.write_text(rendered_keys, encoding="utf-8")
    CATALOGUE_TARGET.write_text(rendered_catalogues, encoding="utf-8")
    TARGET.write_text(rendered_accessor, encoding="utf-8")
    for path, content in resources.items():
        target = RESOURCE_ROOT / path
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(content, encoding="utf-8")
    print(f"wrote AppCopy accessors, catalogue table, keys, and {len(resources)} Compose resource files: {len(pairs)} keys × {len(LANGUAGES)} languages")
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv[1:]))
