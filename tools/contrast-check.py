#!/usr/bin/env python3
"""Contrast, measured rather than assumed.

`docs/DESIGN.md` says body text is at least 4.5:1. That is a claim about arithmetic,
and arithmetic can be checked: this reads the palette out of `Bone.kt`, pairs it with
the grounds it is printed on, and fails on any pair a person has to read.

Two directions:

  * every pair in PAIRS, computed from the tokens themselves, so a colour changed in
    one place cannot quietly stop being legible somewhere else;
  * every `Color(0x...)` literal used outside the theme package, so a hand-written hex
    does not skip the check by not being a token.

Run: python3 tools/contrast-check.py
"""
from __future__ import annotations

import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
BONE = ROOT / "core/design/src/commonMain/kotlin/com/ariadne/design/Bone.kt"

BODY_MIN = 4.5   # running text
LARGE_MIN = 3.0  # >= 24sp, or >= 19sp semibold


def channel(value: int) -> float:
    c = value / 255
    return c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4


def luminance(hex_code: str) -> float:
    value = hex_code.lstrip("#")
    r, g, b = (int(value[i:i + 2], 16) for i in (0, 2, 4))
    return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)


def ratio(a: str, b: str) -> float:
    la, lb = luminance(a), luminance(b)
    hi, lo = max(la, lb), min(la, lb)
    return (hi + 0.05) / (lo + 0.05)


def palette() -> dict[str, str]:
    text = BONE.read_text()
    found = re.findall(r"public val (\w+): Color = Color\(0xFF([0-9A-Fa-f]{6})\)", text)
    return {name: "#" + value.upper() for name, value in found}


# (foreground token, ground token, minimum, what it is)
PAIRS = [
    ("Ink", "Paper", BODY_MIN, "body ink on page"),
    ("InkMid", "Paper", BODY_MIN, "secondary ink on page"),
    ("InkSoft", "Paper", BODY_MIN, "running text on page"),
    ("InkFaint", "Paper", BODY_MIN, "metadata on page"),
    ("InkSoft", "PaperRaised", BODY_MIN, "running text on a card"),
    ("InkFaint", "PaperRaised", BODY_MIN, "metadata on a card"),
    ("InkFaint", "PaperSunk", BODY_MIN, "metadata on the sunk strip"),
    ("Blue", "Paper", BODY_MIN, "the one action, as a label"),
    ("Blue", "BlueWash", BODY_MIN, "action on its own wash"),
    ("Blue", "PaperRaised", BODY_MIN, "action on a card"),
    ("PaperRaised", "Blue", BODY_MIN, "filled action label"),
    ("PaperRaised", "Navy", BODY_MIN, "white on the daily panel"),
    ("Navy", "PaperRaised", BODY_MIN, "the label on the filled close-day pill"),
    ("BrassInk", "Paper", BODY_MIN, "brass as text"),
    ("BrassInk", "PaperRaised", BODY_MIN, "brass as text on a card"),
    ("Brass", "Paper", LARGE_MIN, "brass as a mark, never small text"),
    ("Ink", "Brass", BODY_MIN, "the word on today's brass chip"),
    ("PanelBrass", "Navy", BODY_MIN, "the pace figure on the daily panel"),
    ("PanelBrass", "NightBlueEdge", BODY_MIN, "the pace figure on the night panel"),
    ("NightInk", "Night", BODY_MIN, "night body ink"),
    ("NightInkMid", "Night", BODY_MIN, "night secondary ink"),
    ("NightInkSoft", "Night", BODY_MIN, "night running text"),
    ("NightInkFaint", "Night", BODY_MIN, "night metadata"),
    ("NightBlue", "Night", BODY_MIN, "night action label"),
    ("NightBlue", "NightRaised", BODY_MIN, "night action on a card"),
    ("Night", "NightBlue", BODY_MIN, "label on a lifted night action"),
    ("NightBrassInk", "Night", BODY_MIN, "brass as text at night"),
    ("NightBrass", "Night", LARGE_MIN, "brass as a mark at night"),
]


def report_pairs(colours: dict[str, str]) -> list[str]:
    errors = []
    for fg, bg, minimum, what in PAIRS:
        if fg not in colours or bg not in colours:
            errors.append(f"contrast-check: {fg} or {bg} is missing from Bone.kt ({what})")
            continue
        measured = ratio(colours[fg], colours[bg])
        if measured + 1e-9 < minimum:
            errors.append(
                f"contrast-check: {what}: {fg} on {bg} is {measured:.2f}:1, below {minimum}:1"
            )
    return errors


THEME = "core/design/src/commonMain/kotlin/com/ariadne/design/"
LITERAL = re.compile(r"Color\(0x[0-9A-Fa-f]{8}\)")


def report_literals() -> list[str]:
    """A hex outside the theme package is a colour that skipped the palette."""
    files = subprocess.check_output(
        ["git", "ls-files", "-z", "--", "*.kt"], cwd=ROOT
    ).decode().split("\0")
    errors = []
    for name in filter(None, files):
        if name.startswith(THEME):
            continue
        path = ROOT / name
        if not path.is_file():
            continue
        text = path.read_text(encoding="utf-8", errors="ignore")
        for match in LITERAL.finditer(text):
            line = text[: match.start()].count("\n") + 1
            errors.append(f"contrast-check: {name}:{line}: {match.group(0)} outside the theme package")
    return errors


def main() -> int:
    colours = palette()
    if not colours:
        print("contrast-check: no palette found in Bone.kt", file=sys.stderr)
        return 1
    errors = report_pairs(colours) + report_literals()
    for error in errors:
        print(error, file=sys.stderr)
    if errors:
        print(f"contrast-check: {len(errors)} problem(s)", file=sys.stderr)
        return 1
    worst = min(ratio(colours[fg], colours[bg]) for fg, bg, _, _ in PAIRS)
    print(f"contrast-check: {len(PAIRS)} pairs at or above their minimum; lowest is {worst:.2f}:1")
    return 0


if __name__ == "__main__":
    sys.exit(main())
