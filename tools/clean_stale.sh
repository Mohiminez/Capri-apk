#!/bin/bash
# GitSync uploads new files but never deletes old ones. When a source file moves into a folder, its old copy at the top
# level would be compiled too ("Redeclaration"). Delete any top-level .kt whose name also exists in a sub-folder.
D=app/src/main/java/app/capri/mobile
cd "$(dirname "$0")/.." || exit 1
n=0
for f in "$D"/*.kt; do
  [ -e "$f" ] || continue
  b=$(basename "$f")
  if [ -n "$(find "$D" -mindepth 2 -name "$b" -print -quit)" ]; then rm -f "$f"; n=$((n+1)); echo "removed stale $f"; fi
done
echo "stale copies removed: $n"
