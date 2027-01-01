#!/usr/bin/env python3
"""Render PerformanceBenchmarkGameTest JSONL results as a Markdown table.

Usage:
    python scripts/performance_benchmarks_report.py docs/benchmarks/performance-benchmarks.jsonl

Each JSONL line is one feature with an `off` and an `on` object written by
`PerformanceBenchmarkGameTest.record`: `avg_ms` and `fps_avg` are required, `p95_ms`
and `max_ms` are optional (the numbers transcribed from an older roadmap run only
carry the average). A malformed line fails with its file and line number instead of
being skipped, so a report can never be built from a partial or corrupted file.
"""

from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path


def fmt(value, digits=3):
    if value is None:
        return "-"
    if isinstance(value, (int, float)):
        return f"{value:.{digits}f}"
    return str(value)


def fps_of(phase):
    if phase.get("fps_avg") is not None:
        return float(phase["fps_avg"])
    avg = phase.get("avg_ms")
    return 1000.0 / float(avg) if avg else None


def parse(path):
    rows = []
    seen = {}
    with open(path, encoding="utf-8") as handle:
        for lineno, line in enumerate(handle, 1):
            line = line.strip()
            if not line:
                continue
            where = f"{path}:{lineno}"
            try:
                entry = json.loads(line)
            except json.JSONDecodeError as error:
                raise SystemExit(f"{where}: invalid JSON: {error}")
            if not isinstance(entry, dict):
                raise SystemExit(f"{where}: expected a JSON object")
            feature = entry.get("feature")
            scene = entry.get("scene")
            off = entry.get("off")
            on = entry.get("on")
            if not feature or not scene or not isinstance(off, dict) or not isinstance(on, dict):
                raise SystemExit(f"{where}: needs feature, scene, off and on")
            if off.get("avg_ms") is None or on.get("avg_ms") is None:
                raise SystemExit(f"{where}: off.avg_ms and on.avg_ms are required")
            key = (feature, scene)
            if key in seen:
                raise SystemExit(f"{where}: duplicate feature/scene (first at line {seen[key]})")
            seen[key] = lineno
            rows.append(entry)
    if not rows:
        raise SystemExit(f"{path}: no benchmark lines found")
    return rows


def render(rows):
    lines = [
        "| Feature | Scene | OFF avg (ms) | ON avg (ms) | OFF fps | ON fps | Delta fps | Delta % | OFF p95 (ms) | ON p95 (ms) |",
        "| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |",
    ]
    for entry in rows:
        off = entry["off"]
        on = entry["on"]
        off_fps = fps_of(off)
        on_fps = fps_of(on)
        delta_fps = on_fps - off_fps if off_fps and on_fps else None
        delta_pct = (delta_fps / off_fps * 100.0) if delta_fps is not None and off_fps else None
        lines.append(
            "| {feature} | {scene} | {off_avg} | {on_avg} | {off_fps} | {on_fps} | {delta_fps} | {delta_pct} | {off_p95} | {on_p95} |".format(
                feature=entry["feature"],
                scene=entry["scene"],
                off_avg=fmt(off.get("avg_ms")),
                on_avg=fmt(on.get("avg_ms")),
                off_fps=fmt(off_fps, 1),
                on_fps=fmt(on_fps, 1),
                delta_fps=fmt(delta_fps, 1),
                delta_pct=fmt(delta_pct, 1),
                off_p95=fmt(off.get("p95_ms")),
                on_p95=fmt(on.get("p95_ms")),
            )
        )
    return "\n".join(lines) + "\n"


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("paths", nargs="+", type=Path, help="benchmark JSONL file(s)")
    parser.add_argument("--output", type=Path, help="write the table here instead of stdout")
    args = parser.parse_args()

    rows = []
    for path in args.paths:
        rows.extend(parse(path))
    table = render(rows)
    if args.output:
        args.output.write_text(table, encoding="utf-8")
    else:
        sys.stdout.write(table)


if __name__ == "__main__":
    main()
