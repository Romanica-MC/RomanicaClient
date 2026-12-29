#!/usr/bin/env bash
# Usage: check-gametest-count.sh <fabric.mod.json entrypoint file> <gametests-executed.txt>
# Fails unless the count file exists, has at least one line, and its line count
# is >= the number of registered fabric-client-gametest entrypoints. A zero-test
# run (lost entrypoint, broken filter) must never pass (#15/#24).
set -euo pipefail

if [ "$#" -ne 2 ]; then
	echo "usage: $0 <fabric.mod.json> <gametests-executed.txt>" >&2
	exit 2
fi

ENTRYPOINTS="$1"
COUNT_FILE="$2"
python=$(command -v python3 || command -v python)

expected=$($python -c 'import json,sys; print(len(json.load(open(sys.argv[1]))["entrypoints"]["fabric-client-gametest"]))' "$ENTRYPOINTS")

if [ -f "$COUNT_FILE" ]; then
  executed=$(grep -c . "$COUNT_FILE") || executed=0
else
  executed=0
  echo "gametest count file missing: the suite never recorded a single test" >&2
fi

echo "executed=$executed expected=$expected"
if [ "$executed" -lt 1 ]; then
  echo "ZERO client gametests executed - failing (#24)" >&2
  exit 1
fi
if [ "$executed" -lt "$expected" ]; then
  echo "Only $executed of $expected expected client gametests executed" >&2
  exit 1
fi
exit 0
