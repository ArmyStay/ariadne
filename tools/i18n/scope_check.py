"""Every `t.text(...)` must sit inside a function that declared `t`.

This exists because of a real bug this change introduced twice: an edit added a `t.`
call to a function whose `val t = language()` had been dropped by a partially-applied
script, and nothing caught it. `tools/kotlin-syntax-check.sh` parses and says 0 errors;
`tools/imports.py` resolves imports; and neither can see an unresolved *local*. Only the
Compose typecheck would, and that needs Gradle and a network.

The scan is deliberately conservative: it tracks function declarations by indentation and
a closing brace, and it treats a language as in scope when the enclosing function
either declares `val t = language()` (or `val t = LocalLanguage.current`, the same
thing where a `language` parameter shadows the function) or takes `t: Language` as a
parameter (the pattern the stats page uses to pass one language down to its leaves). If it cannot tell, it
reports — a false positive here costs one line of code, a false negative costs a red
CI run after a twelve-minute build.
"""
import pathlib
import re
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
FUN = re.compile(r'^(\s*)(?:@\w+(?:\([^)]*\))?\s*)*(?:public |private |internal |override )?fun\s+(\w+)')
USE = re.compile(r'\bt\.(text|count)\(')
# The line a (possibly multi-line) parameter list ends on: `) {`, `): Type =`, `) =`.
PARAMS_END = re.compile(r'\)\s*(\{|:|=|$)')
TAKES_LANGUAGE = re.compile(r'\bt\s*:\s*(?:Language|com\.ariadne\.app\.Language)\b')


def strip_comments(text):
    """Comments are documentation, not code: a KDoc example is not a call site."""
    out = []
    in_block = False
    for line in text.splitlines():
        stripped = line.lstrip()
        if in_block:
            if "*/" in stripped:
                in_block = False
            out.append("")
            continue
        if stripped.startswith("/*"):
            in_block = "*/" not in stripped
            out.append("")
            continue
        if stripped.startswith("//"):
            out.append("")
            continue
        out.append(line)
    return "\n".join(out)


def uses_outside_scope(text):
    stack = []
    problems = []
    params = None  # the parameter list of the function being declared, as text
    for number, line in enumerate(strip_comments(text).splitlines(), 1):
        if params is not None:
            params += "\n" + line
            if PARAMS_END.search(line):
                if stack and TAKES_LANGUAGE.search(params):
                    stack[-1]['t'] = True
                params = None
        m = FUN.match(line)
        if m:
            stack.append({'name': m.group(2), 'indent': len(m.group(1)), 't': False})
            params = line
            if PARAMS_END.search(line):
                if TAKES_LANGUAGE.search(line):
                    stack[-1]['t'] = True
                params = None
        if stack and ('val t = language()' in line or 'val t = LocalLanguage.current' in line):
            stack[-1]['t'] = True
        if USE.search(line) and not any(fn['t'] for fn in stack):
            problems.append((number, line.strip()[:90],
                             [fn['name'] for fn in stack] or ['<top level>']))
        close = re.match(r'^(\s*)\}\s*$', line)
        if close:
            indent = len(close.group(1))
            while stack and stack[-1]['indent'] >= indent:
                stack.pop()
    return problems


def main():
    out = subprocess.check_output(
        ["git", "ls-files", "-z", "--", "*.kt"], cwd=ROOT).decode()
    files = [ROOT / n for n in out.split("\0") if n]
    total = 0
    for path in files:
        for number, line, stack in uses_outside_scope(path.read_text()):
            total += 1
            where = " > ".join(stack)
            print(f"{path.relative_to(ROOT)}:{number}: `t.` used in {where}, "
                  f"which never declared `val t = language()`\n    {line}")
    if total:
        print(f"{total} translated strings drawn from a scope with no language")
        return 1
    print(f"i18n scope: every translated string is drawn where a language exists ({len(files)} files)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
