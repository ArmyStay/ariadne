"""Fast merge-marker gate over tracked files; no SDK, Gradle or third-party packages."""
from pathlib import Path
import re
import subprocess
import sys

MARKER = re.compile(r"^(?:<{7,}|>{7,}|\|{7,})(?:\s|$)|^={7,}\s*$")


def marker_lines(text):
    return [number for number, line in enumerate(text.splitlines(), 1) if MARKER.match(line)]


def check(root):
    paths = subprocess.check_output(["git", "ls-files", "-z"], cwd=root).decode().split("\0")
    errors = []
    for name in filter(None, paths):
        path = root / name
        if not path.is_file():
            continue  # Local deletions are not conflict markers.
        data = path.read_bytes()
        if b"\0" in data:
            continue
        try:
            text = data.decode("utf-8-sig")
        except UnicodeDecodeError:
            continue
        errors.extend(f"{name}:{number}: unresolved merge marker" for number in marker_lines(text))
    return errors


if __name__ == "__main__":
    errors = check(Path(__file__).resolve().parents[1])
    for error in errors:
        print(error, file=sys.stderr)
    print(f"source-check: {len(errors)} unresolved merge markers in tracked files")
    sys.exit(bool(errors))
