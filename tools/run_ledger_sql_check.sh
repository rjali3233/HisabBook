#!/usr/bin/env bash
# Compiles the Android-free schema files with kotlinc, dumps the DDL/SQL, and checks it in SQLite.
# Needs: java, python3 and the Kotlin 2.0.21 compiler jars (default: a Gradle 8.14 install).
set -euo pipefail
L="${KOTLIN_LIBS:-/opt/gradle-8.14.3/lib}"
HERE="$(cd "$(dirname "$0")" && pwd)"
SRC="$HERE/../app/src/main/java/com/hisabbook/app"
OUT="$(mktemp -d)"
KCP="$L/kotlin-compiler-embeddable-2.0.21.jar:$L/kotlin-stdlib-2.0.21.jar:$L/kotlin-script-runtime-2.0.21.jar:$L/kotlin-reflect-2.0.21.jar:$L/trove4j-1.0.20200330.jar:$L/kotlin-daemon-embeddable-2.0.21.jar:$L/annotations-24.0.1.jar:$L/kotlinx-coroutines-core-jvm-1.6.4.jar"
java -cp "$KCP" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -cp "$L/kotlin-stdlib-2.0.21.jar" \
  -d "$OUT/classes" "$HERE/LedgerSqlDump.kt" "$SRC/data/db/SalesSchema.kt" "$SRC/data/db/LedgerSchema.kt" \
  "$SRC/data/db/ProductModels.kt" "$SRC/data/db/CustomerModels.kt" "$SRC/data/db/Entities.kt" \
  "$SRC/domain/Measurement.kt" "$SRC/domain/Quantity.kt" "$SRC/domain/Money.kt" "$SRC/domain/Currency.kt" \
  "$SRC/domain/BillCalculator.kt" "$SRC/domain/Ledger.kt" "$SRC/domain/ProductValidation.kt" >/dev/null
java -cp "$OUT/classes:$L/kotlin-stdlib-2.0.21.jar" LedgerSqlDumpKt > "$OUT/dump.txt"
python3 -I "$HERE/ledger_sql_check.py" "$SRC/data/db/HisabDatabase.kt" "$OUT/dump.txt"
