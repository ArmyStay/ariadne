"""The remaining screens, after the core flow: Capture, Record, Detail, Trip, Trips,
Search, Close day, Budget, New trip, the Trip card, Handoff, Join, Import, the voice
chrome and the reminder sheet.

One row per key, in ``screens/*.tsv``: ``Key``, English, then the eleven translations in
the order of ``LANG_ORDER`` below. A row keeps a key's twelve renderings side by side,
which is the layout a reviewer can read across; the per-language lists ``build.py``
concatenates are derived from the rows here, so nothing can drift between them.

The rules in ``catalogues.py`` apply unchanged: every row has thirteen cells, the
``{placeholders}`` are the same in every cell, and no cell is blank or a stub.
"""

import pathlib

LANG_ORDER = ("en", "ta", "hi", "fr", "de", "pl", "es", "ko", "ja", "zh-Hans", "ar", "ru")

ROWS = []
_seen_keys = set()
for _path in sorted((pathlib.Path(__file__).parent / "screens").glob("*.tsv")):
    for _number, _line in enumerate(_path.read_text(encoding="utf-8").splitlines(), 1):
        if not _line.strip() or _line.startswith("#"):
            continue
        _cells = _line.split("\t")
        if len(_cells) != len(LANG_ORDER) + 1:
            raise SystemExit(
                f"{_path.name}:{_number}: expected {len(LANG_ORDER) + 1} columns (key + {len(LANG_ORDER)} languages), found {len(_cells)}"
            )
        if _cells[0] in _seen_keys:
            raise SystemExit(f"{_path.name}:{_number}: duplicate key {_cells[0]}")
        _seen_keys.add(_cells[0])
        ROWS.append(tuple(cell.strip() for cell in _cells))

SCREEN_KEYS = [(cells[0], cells[1]) for cells in ROWS]

# Column 0 is the key; the languages follow in LANG_ORDER.
CATALOGUES = {language: [cells[index + 1] for cells in ROWS] for index, language in enumerate(LANG_ORDER)}
