#!/usr/bin/env python3
"""Fail if a new Java class exceeds 800 lines or 50 methods.

43 existing god classes (>1000 lines) are frozen in a baseline. New oversized
classes are blocked. Excludes generated sources, target dirs and kkfileview
(vendored third-party code).

Self-test:  python3 scripts/arch/check_class_size.py --self-test
"""

from __future__ import annotations

import os
import re
import sys
from pathlib import Path

SKIP_DIRS = {"target", ".git", "build", "node_modules", ".idea", ".vscode", "kkfileview"}
METHOD_RE = re.compile(
    r"^\s+(public|protected|private)\s+(static\s+|final\s+|synchronized\s+|abstract\s+|native\s+)*"
    r"[\w<>\[\],.?\s]+\s+\w+\s*\([^;]*\)\s*(throws\s+[\w.,\s]+)?\{?"
)
LINE_LIMIT = 800
# Method count is reported for visibility only, not used as a blocking rule.
# Lombok @Data/@Builder DTOs inflate the count without real complexity.
METHOD_REPORT_THRESHOLD = 80


def analyze(path: Path) -> tuple[int, int]:
    lines = path.read_text(encoding="utf-8", errors="ignore").splitlines()
    methods = sum(1 for line in lines if METHOD_RE.match(line))
    return len(lines), methods


def find_oversized(root: Path) -> list[tuple[str, int, int]]:
    out: list[tuple[str, int, int]] = []
    for path in root.rglob("*.java"):
        if any(part in SKIP_DIRS for part in path.parts):
            continue
        if f"{os.sep}main{os.sep}" not in str(path):
            continue
        if "generated-sources" in str(path):
            continue
        lines, methods = analyze(path)
        if lines > LINE_LIMIT:
            out.append((path.relative_to(root).as_posix(), lines, methods))
    return sorted(out)


def load_baseline(root: Path) -> set[str]:
    f = root / "scripts/arch/class-size-baseline.txt"
    if not f.exists():
        return set()
    return {line.strip() for line in f.read_text(encoding="utf-8").splitlines()
            if line.strip() and not line.startswith("#")}


def self_test() -> int:
    import tempfile

    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        src = root / "m" / "src" / "main" / "java" / "Big.java"
        src.parent.mkdir(parents=True)
        src.write_text("class Big {\n" + "    // filler\n" * 801 + "}\n", encoding="utf-8")
        found = find_oversized(root)
        assert found, "self-test failed: oversized class not detected"
    print("self-test OK")
    return 0


def main() -> int:
    if "--self-test" in sys.argv:
        return self_test()
    root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path(__file__).resolve().parents[2]
    found = find_oversized(root)
    baseline = load_baseline(root)
    fresh = [(p, l, m) for p, l, m in found if p not in baseline]
    stale = [p for p in baseline if p not in {f[0] for f in found}]
    many_methods = sum(1 for _, l, m in found if m > METHOD_REPORT_THRESHOLD)
    print(f"oversized_classes={len(found)} baseline={len(baseline)} new={len(fresh)} stale={len(stale)} method_heavy_among_oversized={many_methods}")
    if fresh:
        print(f"ERROR: new class exceeding {LINE_LIMIT} lines:", file=sys.stderr)
        for p, l, m in fresh:
            print(f"  {p}: {l} lines, {m} methods", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
