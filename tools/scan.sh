#!/bin/bash
# Compile-checks app/src/main with kotlinc against android.jar plus tiny stand-ins for the Maven libraries (tools/scan/*.kt.txt) and R.
# Usage: KOTLINC=/path/to/kotlinc ANDROID_JAR=/path/to/android.jar tools/scan.sh   -> prints errors; no output = 0 errors.
cd "$(dirname "$0")/.." || exit 1
T=$(mktemp -d); for f in tools/scan/*.kt.txt; do cp "$f" "$T/$(basename "${f%.txt}")"; done
${KOTLINC:-kotlinc} -nowarn -jvm-target 17 $(find app/src/main -name '*.kt') $T/*.kt -cp "${ANDROID_JAR:?set ANDROID_JAR}" -d "$T/out" 2>&1 | grep "error:"
echo "scan done"
