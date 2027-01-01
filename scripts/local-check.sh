#!/usr/bin/env bash
# Local replacement for .github/workflows/ci.yml (Actions permanently off, owner 2026-10-30).
# Windows host: the DPAPI token-storage job runs natively (no skip allowed).
set -euo pipefail
cd "$(dirname "$0")/.."
./gradlew :latest:build
./gradlew :latest:test --tests "*AccountsTokenStorageTest*" --tests "*AccountClientIdTest*"
f=versions/latest/build/test-results/test/TEST-io.github.axolotlclient.modules.auth.AccountsTokenStorageTest.xml
test -f "$f" || { echo "no test report"; exit 1; }
grep -o 'tests="[0-9]*" skipped="[0-9]*" failures="[0-9]*" errors="[0-9]*"' "$f"
grep -q 'testcase name="windowsFileHoldsNoReadableToken' "$f"
if grep -A1 'testcase name="windows' "$f" | grep -q '<skipped'; then echo "DPAPI tests were skipped"; exit 1; fi

# Parity-doc drift gate (issue #12 housekeeping): docs/alpine-parity.md must be the
# generator's byte-identical output and must cover every module in the registry.
# Cheap check — run it before the minutes-long gametest so drift fails fast.
find_python() {
  local candidate
  for candidate in python python3 py \
      "$LOCALAPPDATA/Programs/Python/Python313/python.exe" \
      "$LOCALAPPDATA/Programs/Python/Python312/python.exe" \
      "$LOCALAPPDATA/Programs/Python/Python311/python.exe"; do
    command -v "$candidate" >/dev/null 2>&1 && { printf '%s' "$candidate"; return 0; }
  done
  return 1
}
if ! PY="$(find_python)"; then
  echo "parity check requires Python (python/python3/py not found on PATH)" >&2
  exit 1
fi
"$PY" scripts/test-gen-parity.py

./gradlew :latest:runClientGameTest

# The fabric gametest framework logs nothing about how many tests ran: a suite that
# silently executes zero tests (lost entrypoint, broken filter) would otherwise
# finish green (#15/#24). Every gametest records itself into gametests-executed.txt
# (GametestBookkeeping); fail unless at least one test ran and all registered ones ran.
ENTRYPOINTS=versions/latest/src/test/resources/fabric.mod.json
COUNT_FILE=versions/latest/build/run/clientGameTest/gametests-executed.txt
bash scripts/check-gametest-count.sh "$ENTRYPOINTS" "$COUNT_FILE"

echo "LOCAL CHECK: ALL GREEN"
