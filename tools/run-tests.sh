#!/usr/bin/env bash
# Uji logika game (dunia, pertarungan, kerajinan, mob baru, aturan respawn, peta, simpan data) di JVM biasa, tanpa Android.
# Butuh: kotlinc (https://github.com/JetBrains/kotlin/releases) dan JDK 17+.
#   Pemakaian:  tools/run-tests.sh /path/ke/kotlinc
set -e
KC="${1:-kotlinc}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT="$(mktemp -d)"
"$KC" "$ROOT"/app/src/main/java/com/feynjf/daxia/game/*.kt "$ROOT"/tools/jvm-tests/*.kt -d "$OUT/t.jar"
STD="$(dirname "$(dirname "$(command -v "$KC")")")/lib/kotlin-stdlib.jar"
java -cp "$OUT/t.jar:$STD" Test35Kt
