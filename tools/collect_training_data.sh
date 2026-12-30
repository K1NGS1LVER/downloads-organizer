#!/bin/sh
set -eu

OUT="${1:-tools/data/things-filenames.tsv}"
mkdir -p "$(dirname "$OUT")"
adb shell 'find /sdcard/Download/Things -type f -printf "%p\t%s\n" 2>/dev/null' > "$OUT"
printf 'Wrote %s filename records to %s\n' "$(wc -l < "$OUT" | tr -d ' ')" "$OUT"
