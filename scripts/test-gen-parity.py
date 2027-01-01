#!/usr/bin/env python3
"""Verify docs/alpine-parity.md stays in sync with the module registry.

Stdlib only. Three checks, any failure exits non-zero so the gate catches drift
before merge (issue #12 housekeeping):

1. in-sync: running scripts/gen-parity.py must leave docs/alpine-parity.md
   byte-identical — idempotent regeneration. Fails when a status cell was
   hand-edited or the module registry moved without regenerating the doc.
2. coverage: every module id collected by the generator's walk_registry() must
   appear in at least one table row of the doc — no shipped module missing
   from parity.
3. no phantom rows: every shipped/partial row must resolve to the registry or
   the code via the generator's own resolve(); a green row naming an
   equivalent that exists nowhere is a phantom ('?' and open rows are allowed
   to be unresolved).

The generator runs on the real tree; the committed file is restored
afterwards, so the working tree is left exactly as it was either way.
"""

from __future__ import annotations

import importlib.util
import re
import subprocess
import sys
import tempfile
from pathlib import Path

sys.dont_write_bytecode = True  # never leave a scripts/__pycache__ behind

ROOT = Path(__file__).resolve().parent.parent
DOC = ROOT / "docs" / "alpine-parity.md"
GEN = ROOT / "scripts" / "gen-parity.py"


def load_generator():
    spec = importlib.util.spec_from_file_location("gen_parity", GEN)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)  # main() is under if __name__ == "__main__"
    return module


def run_generator() -> None:
    result = subprocess.run(
        [sys.executable, str(GEN)],
        cwd=ROOT,
        capture_output=True,
        text=True,
    )
    if result.returncode != 0:
        print("gen-parity.py failed:", file=sys.stderr)
        print(result.stdout, file=sys.stderr)
        print(result.stderr, file=sys.stderr)
        raise SystemExit(1)


def check_in_sync(before: bytes) -> None:
    if DOC.read_bytes() != before:
        import difflib

        a = before.decode("utf-8").splitlines(keepends=True)
        b = DOC.read_text(encoding="utf-8").splitlines(keepends=True)
        diff = "".join(difflib.unified_diff(a, b, fromfile="committed", tofile="generated", n=2))
        print(
            "FAIL: docs/alpine-parity.md is out of sync with the module registry.\n"
            "Run `python scripts/gen-parity.py` and commit the result. Diff:",
            file=sys.stderr,
        )
        print(diff, file=sys.stderr)
        raise SystemExit(1)
    print("ok: doc is byte-identical to generator output (idempotent run)")


def table_row_lines(doc: str) -> list[str]:
    return [line for line in doc.splitlines() if line.startswith("|")]


def check_coverage(gen, registry: set[str], doc: str) -> None:
    rows = "\n".join(table_row_lines(doc))
    missing = []
    for rid in sorted(registry):
        if not re.search(r"(?<![A-Za-z0-9_])" + re.escape(rid) + r"(?![A-Za-z0-9_])", rows):
            missing.append(rid)
    if missing:
        print(
            "FAIL: registered modules missing from docs/alpine-parity.md rows:\n  "
            + "\n  ".join(missing)
            + "\nAdd each one to a module-map row (or extend an existing row's equivalent).",
            file=sys.stderr,
        )
        raise SystemExit(1)
    print(f"ok: all {len(registry)} registry ids appear in doc rows")


def check_no_phantoms(gen, registry: set[str], doc: str) -> None:
    code_words = gen.source_word_index()
    rows, _header, _end = gen.parse_rows(doc)
    phantoms = []
    for row in rows:
        # '?' rows are explicitly unverifiable and ❌ open rows have no equivalent yet;
        # every green/partial row must name something that really exists.
        if row.status in (gen.STATUS_UNKNOWN, gen.STATUS_OPEN):
            continue
        registered, in_code, _missing = gen.resolve(row, registry, code_words)
        if not registered and not in_code and row.equiv.strip() not in {"—", "-", ""}:
            phantoms.append(f"line {row.line_no + 1}: {row.alpine} -> {row.equiv}")
    if phantoms:
        print(
            "FAIL: doc rows with an equivalent that is neither registered nor in the code:\n  "
            + "\n  ".join(phantoms),
            file=sys.stderr,
        )
        raise SystemExit(1)
    print(f"ok: no phantom equivalents among the {len(rows)} doc rows")


def main() -> int:
    if not DOC.is_file():
        print(f"missing {DOC}", file=sys.stderr)
        return 1
    if not GEN.is_file():
        print(f"missing {GEN}", file=sys.stderr)
        return 1

    gen = load_generator()
    registry = gen.walk_registry()

    with tempfile.TemporaryDirectory() as td:
        backup = Path(td) / "alpine-parity.md.before"
        before = DOC.read_bytes()
        backup.write_bytes(before)
        try:
            run_generator()
            check_in_sync(before)
        finally:
            # Restore the committed file so the working tree stays clean whether the
            # check passed or failed; the generator's only job here is to be compared.
            DOC.write_bytes(backup.read_bytes())

    doc = DOC.read_text(encoding="utf-8")
    check_coverage(gen, registry, doc)
    check_no_phantoms(gen, registry, doc)
    print("gen-parity: docs/alpine-parity.md matches the module registry")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
