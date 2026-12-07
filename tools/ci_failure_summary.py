#!/usr/bin/env python3
"""Keep actual Gradle/test failures visible when full CI logs cannot be downloaded."""
import re
import sys
from pathlib import Path

# Gradle prints the reason *indented under* "* What went wrong:". Matching only the
# header produced the useless annotation this tool exists to prevent — the whole message
# read "* What went wrong:" and nothing else, so a red job named no failing task.
FAILURE = re.compile(
    r'^e: |^w: .*error|error:|FAILED|What went wrong|Execution failed|Caused by:|'
    r'AssertionError|tests? failed|Unresolved reference|does not implement|overrides nothing'
)
# `> ` lines are how Gradle indents a cause, but they are also how it prints progress
# (`> Task :x FROM-CACHE`). Only the cause forms are kept: a failure, a sub-reason, or
# an indented sentence that is not a task line. The existing migration test pins this
# distinction, and dropping progress is the whole point of the summariser.
ACTIONABLE = re.compile(
    r'^\s*> (?!Run with )(?!Configure project )(?!Task )|'
    r'^\s*> Task .*FAILED'
)

# Test frameworks report the cause several lines after the header; without these the
# annotation says "there were failing tests" and names none of them.
TEST_LINE = re.compile(r'^\s*(?:\S+Test|Test\w*)\.\w+|expected:|Expected|AssertionError|at .*\(.*\.kt:\d+\)')


def summary(text):
    lines = text.splitlines()
    selected: list[str] = []
    for line in lines:
        if 'KotlinNativeBundleArtifactsTypes' in line or 'org.jetbrains.kotlin.gradle.targets.native' in line:
            continue
        if FAILURE.search(line) or ACTIONABLE.search(line) or TEST_LINE.search(line):
            selected.append(line.rstrip())
    if not selected:
        selected = lines[-20:]
    return '\n'.join(dict.fromkeys(selected))[:12000]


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
