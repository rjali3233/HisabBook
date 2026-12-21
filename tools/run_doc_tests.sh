#!/usr/bin/env bash
# Compiles the Stage 11 document code + its JUnit tests with kotlinc and runs them on the JVM (no Android needed).
set -euo pipefail
L="${KOTLIN_LIBS:-/opt/gradle-8.14.3/lib}"
HERE="$(cd "$(dirname "$0")" && pwd)"
OUT="${1:-$(mktemp -d)}"
TESTS="$HERE/../app/src/test/java/com/hisabbook/app/domain/docs"
"$HERE/compile_docs.sh" "$OUT" "$TESTS"/*.kt
CLASSES=$(cd "$OUT/classes" && find . -name '*Test.class' | sed 's#^\./##; s#\.class$##; s#/#.#g' | sort | tr '\n' ' ')
java -cp "$OUT/classes:$L/kotlin-stdlib-2.0.21.jar:$L/junit-4.13.2.jar:$L/hamcrest-core-1.3.jar" org.junit.runner.JUnitCore $CLASSES 2>&1 | grep -v -E "^(Picked up|\s+at (org\.junit|java\.base|jdk\.internal|kotlin))"
