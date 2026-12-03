#!/usr/bin/env python3
"""Checks the download page before it is deployed.

No network, no dependencies: the page is a static folder and everything it
depends on is a string in one of two files.

    python3 download/verify.py
"""

from __future__ import annotations

import json
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent
ASSET = "https://github.com/ArmyStay/ariadne/releases/latest/download/ariadne.apk"
DEMO = "https://armystay.github.io/ariadne/?seed=demo"


def check(condition: bool, message: str, errors: list[str]) -> None:
    if not condition:
        errors.append(message)


def main() -> int:
    errors: list[str] = []
    html = (ROOT / "index.html").read_text(encoding="utf-8")
    config = json.loads((ROOT / "vercel.json").read_text(encoding="utf-8"))

    # The download target must be the always-latest release alias, never a
    # pinned tag (which goes stale) and never a copy of the APK in this folder.
    check(ASSET in html, "index.html must link the latest release asset", errors)
    check(not re.search(r"releases/download/v\d", html), "no pinned release tag in index.html", errors)
    check(DEMO in html, "index.html must link the browser demo", errors)
    check('name="viewport"' in html, "index.html must be mobile-sized", errors)
    check("http://" not in html, "no insecure http:// links", errors)
    check("localhost" not in html and "127.0.0.1" not in html, "no local addresses in the page", errors)

    # A page that starts a 120 MB download on load without being asked is a
    # hostile page; the auto-download path must stay opt-in.
    check("auto" in html and "URLSearchParams" in html, "auto-download must stay behind ?auto=1", errors)
    check(
        re.search(r"get\('auto'\)\s*===\s*'1'", html) is not None,
        "auto-download must require the literal value 1",
        errors,
    )

    redirects = {entry["source"]: entry for entry in config.get("redirects", [])}
    for source in ("/apk", "/ariadne.apk"):
        check(source in redirects, f"vercel.json must redirect {source}", errors)
        if source in redirects:
            check(redirects[source]["destination"] == ASSET, f"{source} must point at the release asset", errors)
            check(
                redirects[source].get("permanent") is False,
                f"{source} must stay a temporary redirect: 'latest' moves",
                errors,
            )

    header_keys = {
        header["key"]
        for block in config.get("headers", [])
        for header in block.get("headers", [])
    }
    check("X-Content-Type-Options" in header_keys, "vercel.json must send nosniff", errors)

    # The folder is deployed as-is; a stray binary would be uploaded to a host
    # whose free tier rejects files over 100 MB.
    for path in ROOT.rglob("*"):
        if not path.is_file() or path.name in {"verify.py", "README.md", "vercel.json"}:
            continue
        check(path.suffix != ".apk", f"{path.name}: never commit the APK here", errors)
        check(path.stat().st_size < 2_000_000, f"{path.name} is too large for a deploy folder", errors)

    if errors:
        for error in errors:
            print(f"download-page: {error}", file=sys.stderr)
        return 1
    print("download-page: the landing page points at the latest asset and hosts no binary")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
