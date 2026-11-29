#!/usr/bin/env bash
# Uses the registry bootstrap compiler, not Gradle or an Android SDK.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
T="${ARIADNE_TOOLS:-$HOME/.cache/tools}"
export JAVA_HOME="$T/jdk21"
OUT="$ROOT/build/kotlin-syntax"
mkdir -p "$OUT"
cd "$ROOT"
"$T/kotlinc/bin/kotlinc" -jvm-target 17 -cp "$T/kotlinc/lib/kotlin-compiler.jar" \
  tools/kotlin-syntax/KotlinSyntaxCheck.kt -d "$OUT/parser.jar"
if [ "$#" -gt 0 ]; then
  sources=("$@")
else
  mapfile -d '' -t sources < <(git ls-files -z -- '*.kt' '*.kts')
fi
"$JAVA_HOME/bin/java" -cp "$OUT/parser.jar:$T/kotlinc/lib/*" KotlinSyntaxCheckKt "${sources[@]}"
