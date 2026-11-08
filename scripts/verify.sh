#!/usr/bin/env bash
# Builds the app and runs the full unit test suite. Prints a short summary;
# on failure prints only the failing lines. Exit code 0 = all good.
# Usage: scripts/verify.sh   (run from anywhere)
cd "$(dirname "$0")/.." || exit 1
LOG="$(mktemp)"
if ./gradlew testDebugUnitTest assembleDebug --console=plain -q >"$LOG" 2>&1; then
  echo "VERIFY OK: build and all unit tests passed"
  rm -f "$LOG"
else
  echo "VERIFY FAILED. Relevant output:"
  grep -E "FAILED|error:|^e: |What went wrong|Caused by|Execution failed|AssertionError|Exception" "$LOG" | head -60
  echo "(full log: $LOG)"
  exit 1
fi
