# Interface copy

`keys.txt` is the list of interface strings the app draws, in the order they are keyed.
`catalogues.py` holds the twelve translations and renders `AppCopy.kt`.

    python3 tools/i18n/build.py          # rewrite ui/app/.../AppCopy.kt
    python3 tools/i18n/build.py --check  # fail if the committed file is stale

Edit the translations in `catalogues.py`, never in the generated Kotlin.
