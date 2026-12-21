#!/usr/bin/env bash
# Compiles the Android-free Stage 11 document code (and the domain files it needs) with the Kotlin 2.0.21
# compiler that ships inside a Gradle 8.14 install, then optionally runs JUnit tests or a main class.
#   tools/compile_docs.sh <outdir> [extra .kt files...]
set -euo pipefail
L="${KOTLIN_LIBS:-/opt/gradle-8.14.3/lib}"
HERE="$(cd "$(dirname "$0")" && pwd)"
SRC="$HERE/../app/src/main/java/com/hisabbook/app"
OUT="$1"; shift
KCP="$L/kotlin-compiler-embeddable-2.0.21.jar:$L/kotlin-stdlib-2.0.21.jar:$L/kotlin-script-runtime-2.0.21.jar:$L/kotlin-reflect-2.0.21.jar:$L/trove4j-1.0.20200330.jar:$L/kotlin-daemon-embeddable-2.0.21.jar:$L/annotations-24.0.1.jar:$L/kotlinx-coroutines-core-jvm-1.6.4.jar"
rm -rf "$OUT/classes"; mkdir -p "$OUT"
java -cp "$KCP" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -cp "$L/kotlin-stdlib-2.0.21.jar:$L/junit-4.13.2.jar:$L/hamcrest-core-1.3.jar" -d "$OUT/classes" \
  "$SRC"/domain/docs/*.kt \
  "$SRC/data/db/ProductModels.kt" "$SRC/data/db/CustomerModels.kt" "$SRC/data/db/Entities.kt" \
  "$SRC/domain/Measurement.kt" "$SRC/domain/Quantity.kt" "$SRC/domain/Money.kt" "$SRC/domain/Currency.kt" \
  "$SRC/domain/AppLanguage.kt" "$SRC/domain/BillCalculator.kt" "$SRC/domain/Ledger.kt" \
  "$SRC/domain/ProductValidation.kt" "$@" 2>&1 | grep -v -E "^(Picked up|warning:)" || true
