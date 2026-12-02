# Interface copy

`keys.txt` and the focused catalogue modules hold interface strings and their twelve
translations. `catalogues.py` contains the original core copy; Settings, navigation,
More, date labels and platform disclosures live in `settings.py`, `navigation.py`,
`more.py`, `more_extra.py`, `dates.py` and `platform_copy.py`.

    py tools/i18n/build.py          # rewrite ui/app/.../AppCopy.kt
    py tools/i18n/build.py --check  # fail if the committed file is stale

Edit the appropriate source catalogue, never the generated Kotlin.
