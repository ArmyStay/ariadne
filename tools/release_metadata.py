#!/usr/bin/env python3
"""Validate a planned release without touching credentials, tags or GitHub."""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


def validate(root, tag):
    if not re.fullmatch(r'v(?:0|[1-9]\d*)\.(?:0|[1-9]\d*)\.(?:0|[1-9]\d*)(?:-[0-9A-Za-z]+(?:[.-][0-9A-Za-z]+)*)?', tag):
        raise ValueError('An explicit semver tag is required')
    properties = dict(line.strip().split('=', 1) for line in (root / 'version.properties').read_text().splitlines()
                      if line.strip() and not line.startswith('#'))
    if properties['versionName'] != tag[1:] or int(properties['versionCode']) < 2:
        raise ValueError('Tag and APK version must match; versionCode must exceed the legacy debug build (1)')
    notes = root / 'docs/releases' / (tag + '.md')
    text = notes.read_text()
    for heading in ('## What changed', '## Install', '## Screenshots', '## Known limitations'):
        if heading not in text:
            raise ValueError('Missing release-note section: ' + heading)
    return notes


if __name__ == '__main__':
    try:
        print(validate(ROOT, sys.argv[1]))
    except (ValueError, KeyError, OSError, IndexError) as error:
        raise SystemExit('release-metadata: ' + str(error))
