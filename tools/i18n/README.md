# Interface copy

`keys.txt` and the focused catalogue modules hold interface strings and their twelve
translations. `catalogues.py` contains the original core copy; Settings, navigation,
More, date labels and platform disclosures live in `settings.py`, `navigation.py`,
`more.py`, `more_extra.py`, `dates.py` and `platform_copy.py`. The screens translated
after the core flow — Trips, Home, Settings, More, the manual entry form, the legal
pages, the design module's accessibility labels — are rows in `screens/*.tsv`, one
row per key with all twelve renderings side by side, read by `screens.py`. Add a new
key as a new TSV row (key, then English, Tamil, Hindi, French, German, Polish, Spanish,
Korean, Japanese, Simplified Chinese, Arabic, Russian, tab-separated).

    py tools/i18n/build.py          # rewrite AppCopy, key/table Kotlin, and Compose resources
    py tools/i18n/build.py --check  # fail if any generated output is stale

Edit the appropriate source catalogue, never the generated Kotlin or XML. The XML files
under `ui/app/src/commonMain/composeResources/values*/strings.xml` are generated from the
same keys and translations. `AppCopy.kt` stays as a small synchronous compatibility
accessor for the existing UI and non-composable code; the generated catalogue data and
key enum live in `AppCopyCatalogues.kt` and `AppTextKey.kt`. Named `{placeholder}` values
are preserved in both representations.

## What draws a translation

Buttons, fields, chips, nav rows and `Modifier.tap` translate the label they are given.
Text components — `Title`, `Display`, `Body`, `Label`, `Eyebrow`, `Masthead`,
`SectionHead`, `MarkHead`, `Note`, `Pill`, `StatusTag`, `IndexCard` — print exactly
what they are given, so a page passes `t.text(AppTextKey.X)` (with `val t = language()`
at the top of the composable) or `t.count(n, OneKey, ManyKey)` for plurals. In
`core/design`, which cannot import `AppTextKey`, pass the English source through
`LocalTextTranslation.current(...)`; it resolves against the catalogue by English.

## Gates

    py tools/i18n/scope_check.py      # t.text() is only called where a language exists
    py tools/i18n/coverage_check.py   # every key a page names exists; no English literal
                                      # is drawn as interface copy unless allow-listed
                                      # with a reason

`coverage_check.py` is the gate that catches `Title("Your Trips")`: the catalogue can
be complete and every catalogue test green while every heading on screen is English,
because nothing drew from it.
