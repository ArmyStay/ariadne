"""Unknown-import gate: a symbol imported from a package that does not declare it.

`kotlin-syntax-check.sh` parses; it cannot see that `sp` was dropped from a file's
import list, because `12.sp` is a perfectly well-formed expression. The compiler sees
it, but only in CI, only after a full Gradle resolve, and only as one of a list.

This gate answers a narrower question cheaply: **for every import of a first-party
symbol, does the declaring package actually declare it?** It resolves
`com.ariadne.x.Y` against the sources in this repository, so a rename or a deletion
that leaves a stale import behind fails here instead of on a runner.

What it deliberately does not do:

  - It does not resolve platform symbols. `androidx.compose.*`, `kotlin.*`, `app.cash.*`
    and every other third-party package are skipped, because their declarations are in
    jars this sandbox may not have and the gate would be answering a question it cannot.
  - It does not check the standard Compose extensions. `androidx.compose.ui.unit.sp` is
    not a named symbol at all; it is an extension property on `Int`/`Float`. A missing
    import of it is exactly the bug this gate was written for, so imports whose target
    is a lowercase name (`sp`, `dp`, `height`) are reported when the file *uses* the
    symbol and no import supplies it — not when the import is missing from a list.
  - It does not type check. An import that resolves to the wrong overload is Gradle's.

Usage: python3 tools/imports.py [--verbose]
"""
from __future__ import annotations

import re
import subprocess
import sys
from pathlib import Path

# Names that are extension properties on Int/Float in Compose's unit package and are
# written as `12.sp`, `8.dp`, `0.5.em`. They are the ones that go missing silently.
UNIT_SUFFIXES = {"sp", "dp", "em", "px"}

IMPORT = re.compile(r"^import\s+([\w.]+)(?:\s+as\s+(\w+))?\s*$", re.M)
PACKAGE = re.compile(r"^package\s+([\w.]+)", re.M)
# A declaration this gate can see: top-level class/object/interface/fun/val/enum/typealias.
#
# `fun interface` was missing, and it is how the app declares the one type a page asks for
# its words through: the file that imported it was reported as importing something the
# package does not declare, which is the gate being wrong rather than the code.
DECL = re.compile(
    r"^(?:@\w+(?:\([^)]*\))?\s+)*"
    r"(?:(?:public|internal|private|protected|actual|expect|inline|data|sealed|abstract|open|value|annotation|enum|const|suspend|operator|infix|tailrec|external|override)\s+)*"
    r"(?:class|interface|object|fun(?:\s+interface)?|val|var|typealias|enum\s+class|annotation\s+class)\s+"
    r"(?:<[^>]*>\s*)?(?:[\w.]+\.)?(\w+)",
    re.M,
)


def tracked_kotlin(root: Path) -> list[Path]:
    out = subprocess.check_output(["git", "ls-files", "-z", "--", "*.kt"], cwd=root).decode()
    return [root / n for n in out.split("\0") if n]


def strip_noise(text: str) -> str:
    """Drop comments and string literals so declarations are not found inside them."""
    text = re.sub(r"/\*.*?\*/", "", text, flags=re.S)
    text = re.sub(r"//[^\n]*", "", text)
    text = re.sub(r'"""(?:[^"]|"(?!""))*"""', '""', text, flags=re.S)
    text = re.sub(r'"(?:[^"\\\n]|\\.)*"', '""', text)
    return text


def declarations(root: Path, files: list[Path]) -> tuple[dict[str, set[str]], set[str]]:
    """package -> declared top-level names, plus package suffixes that are packages."""
    table: dict[str, set[str]] = {}
    packages: set[str] = set()
    for path in files:
        if not path.is_file():
            continue
        text = strip_noise(path.read_text(encoding="utf-8", errors="replace"))
        match = PACKAGE.search(text)
        if not match:
            continue
        package = match.group(1)
        packages.add(package)
        parts = package.split(".")
        for i in range(1, len(parts)):
            packages.add(".".join(parts[:i]))
        names = table.setdefault(package, set())
        for decl in DECL.finditer(text):
            names.add(decl.group(1))
        # `enum class Foo` also matches `class Foo`; the name is the same either way.
    return table, packages


# The packages this repository owns. Everything else is a dependency whose declarations
# live in a jar (or in a stub written for the entry-check harness) and cannot be checked
# here without pretending to know its contents.
OWN_PACKAGE = re.compile(r"^com\.ariadne(?:\.[\w-]+)*$")


def first_party(imported: str, packages: set[str]) -> bool:
    """True when the import names a symbol in a package this repository declares."""
    parts = imported.split(".")
    for i in range(len(parts) - 1, 0, -1):
        candidate = ".".join(parts[:i])
        if candidate in packages and OWN_PACKAGE.match(candidate):
            return True
    return False


def main() -> int:
    root = Path(__file__).resolve().parents[1]
    verbose = "--verbose" in sys.argv
    files = tracked_kotlin(root)
    table, packages = declarations(root, files)

    problems: list[str] = []
    checked = 0
    for path in files:
        if not path.is_file():
            continue
        text = path.read_text(encoding="utf-8", errors="replace")
        body = strip_noise(text)
        rel = path.relative_to(root)
        imported_symbols: dict[str, str] = {}
        for match in IMPORT.finditer(text):
            target, alias = match.group(1), match.group(2)
            name = alias or target.rsplit(".", 1)[-1]
            # The alias is the local name; the symbol being imported is still the last
            # segment of the target. `import com.ariadne.model.Money as MoneyValue`
            # must be checked for `Money`, not for `MoneyValue`.
            imported_symbols[name] = target
            # An extension property import (`androidx.compose.ui.unit.sp`) has a
            # lowercase last segment and no declaration to find; harmless.
            if name[:1].islower():
                continue
            if not first_party(target, packages):
                continue
            checked += 1
            package = target.rsplit(".", 1)[0]
            symbol = target.rsplit(".", 1)[-1]
            declared = table.get(package)
            if declared is None:
                # The package is a prefix of a real one (e.g. `com.ariadne.model.Money`
                # where Money is nested): nothing to say about it.
                continue
            if symbol not in declared:
                problems.append(
                    f"{rel}: imports {target}, which {package} does not declare"
                )

        # The silent class: a unit suffix used with no import supplying it.
        for suffix in UNIT_SUFFIXES:
            if re.search(rf"\b\d+(?:\.\d+)?\.{suffix}\b", body) and suffix not in imported_symbols:
                has_wildcard = re.search(rf"^import\s+[\w.]+\.{suffix}\s*$", text, re.M)
                if not has_wildcard:
                    problems.append(
                        f"{rel}: uses `.{suffix}` but imports neither `androidx.compose.ui.unit.{suffix}` nor a package holding it"
                    )

    for problem in sorted(set(problems)):
        print(problem, file=sys.stderr)
    if verbose:
        print(f"imports: {checked} first-party imports resolved across {len(table)} packages")
    print(
        f"imports: {len(set(problems))} unknown or missing imports "
        f"({checked} first-party symbols resolved)"
    )
    return 1 if problems else 0


if __name__ == "__main__":
    raise SystemExit(main())
