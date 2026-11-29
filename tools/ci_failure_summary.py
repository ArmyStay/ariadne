#!/usr/bin/env python3
"""Keep actual Gradle/test failures visible when full CI logs cannot be downloaded."""
import re
import sys
from pathlib import Path

FAILURE = re.compile(r'^e: |error:|FAILED|What went wrong|Execution failed|^> (?!Task |Configure project)|Caused by:|AssertionError|tests? failed')


def summary(text):
    lines = text.splitlines()
    selected = list(dict.fromkeys(line for line in lines if FAILURE.search(line)))
    return '\n'.join(selected or lines[-20:])[:12000]


def annotations(text):
    value = summary(text)
    return ['::error::' + value[i:i + 3000].replace('%', '%25').replace('\r', '%0D').replace('\n', '%0A')
            for i in range(0, len(value), 3000)]


def main():
    log = Path(sys.argv[1])
    if not log.exists():
        print('::error::The emulator runner failed before writing migration-test.log.')
    else:
        print('\n'.join(annotations(log.read_text(errors='replace'))))


if __name__ == '__main__':
    main()
