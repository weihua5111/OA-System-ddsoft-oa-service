#!/usr/bin/env python3
"""Fail when a per-row database read appears inside a Java for-loop.

A read such as mapper.selectById(x) executed once per loop iteration is the
classic N+1 pattern. This gate freezes the existing occurrences in a baseline
and fails on any NEW one. Batch pre-fetch (selectBatchIds) is the approved fix.

Baseline entries are "relative/path.java:line" and are checked for staleness:
an entry that no longer matches a real hit is reported so the baseline can be
tightened. Use --write-baseline to refresh after a deliberate fix.
"""

from __future__ import annotations

import re
import sys
from pathlib import Path

SKIP_DIRS = {"target", ".git", "build", "node_modules", ".idea", ".vscode"}
FOR_RE = re.compile(r"^\s*for\s*\(")
# per-row read calls that indicate an N+1 when placed inside a loop
READ_RE = re.compile(
    r"\.\s*(selectById|getById|selectOne|findById|getOne|findBy\w*|selectBy\w*)\s*\("
)
# initializer/instance names that are not databases
IGNORE_RECEIVER = re.compile(r"\b(log|logger|objectMapper|jsonMapper)\b")
BASELINE_NAME = "n1-reads-baseline.txt"


def scan(root: Path) -> tuple[list[str], int]:
    hits: list[str] = []
    scanned = 0
    for path in root.rglob("*.java"):
        if any(part in SKIP_DIRS for part in path.parts):
            continue
        scanned += 1
        lines = path.read_text(encoding="utf-8", errors="ignore").splitlines()
        i = 0
        while i < len(lines):
            if FOR_RE.match(lines[i]):
                depth = 0
                started = False
                j = i
                while j < len(lines) and j < i + 40:
                    line = lines[j]
                    stripped = line.strip()
                    is_comment = stripped.startswith(("//", "/*", "*", "*/"))
                    depth += line.count("{") - line.count("}")
                    if "{" in line:
                        started = True
                    if not is_comment and READ_RE.search(line) and not IGNORE_RECEIVER.search(line):
                        relative = path.relative_to(root).as_posix()
                        hits.append(f"{relative}:{j + 1}")
                    if started and depth <= 0:
                        break
                    j += 1
                i = j + 1
            else:
                i += 1
    return hits, scanned


def self_test() -> int:
    import tempfile
    with tempfile.TemporaryDirectory() as tmp:
        sample = Path(tmp) / "Bad.java"
        sample.write_text(
            "class Bad {\n"
            "  void f(java.util.List<String> ids) {\n"
            "    for (String id : ids) {\n"
            "      someMapper.selectById(id);\n"
            "    }\n"
            "  }\n"
            "}\n",
            encoding="utf-8",
        )
        hits, _ = scan(Path(tmp))
        if not any(h.endswith("Bad.java:4") for h in hits):
            print("ERROR: self-test failed to detect a loop-internal selectById", file=sys.stderr)
            return 1
    print("self-test: N+1 guard detected injected violation")
    return 0


def main() -> int:
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    root = Path(args[0]).resolve() if args else Path(__file__).resolve().parents[2]
    script_dir = Path(__file__).resolve().parent
    baseline_path = script_dir / BASELINE_NAME

    if "--self-test" in sys.argv:
        return self_test()

    hits, scanned = scan(root)
    hit_set = set(hits)

    if "--write-baseline" in sys.argv:
        baseline_path.write_text("\n".join(sorted(hit_set)) + "\n", encoding="utf-8")
        print(f"wrote {len(hit_set)} entries to {baseline_path.name}")
        return 0

    baseline = {
        line.strip()
        for line in baseline_path.read_text(encoding="utf-8").splitlines()
        if line.strip() and not line.startswith("#")
    }
    new_hits = sorted(hit_set - baseline)
    stale = sorted(baseline - hit_set)

    print(
        f"scanned_java_files={scanned} n1_reads={len(hit_set)} "
        f"baseline={len(baseline)} new={len(new_hits)} stale={len(stale)}"
    )
    if new_hits:
        print("ERROR: new per-row reads inside loops detected:", file=sys.stderr)
        for item in new_hits:
            print(f"  {item}", file=sys.stderr)
    if stale:
        print("WARN: baseline entries no longer match (refresh with --write-baseline):", file=sys.stderr)
        for item in stale:
            print(f"  {item}", file=sys.stderr)
    return 1 if new_hits else 0


if __name__ == "__main__":
    raise SystemExit(main())
