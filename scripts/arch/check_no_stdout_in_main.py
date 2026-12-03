#!/usr/bin/env python3
"""Fail if System.out/err.print reappears in main-source Java code.

Baseline freezes the 22 existing non-comment occurrences (startup banners and
devtools-only tracing). New occurrences are blocked.

Self-test:  python3 scripts/arch/check_no_stdout_in_main.py --self-test
"""

from __future__ import annotations

import os
import re
import sys
from pathlib import Path

SKIP_DIRS = {"target", ".git", "build", "node_modules", ".idea", ".vscode", "kkfileview"}
PRINT_RE = re.compile(r"\bSystem\.(out|err)\.print(ln|f)?\s*\(")


def is_comment(line: str) -> bool:
    s = line.strip()
    return s.startswith(("//", "/*", "*", "*/"))


def scan(root: Path) -> list[str]:
    hits: list[str] = []
    for path in root.rglob("*.java"):
        if any(part in SKIP_DIRS for part in path.parts):
            continue
        if f"{os.sep}main{os.sep}" not in str(path):
            continue
        for number, line in enumerate(
            path.read_text(encoding="utf-8", errors="ignore").splitlines(), 1
        ):
            if not is_comment(line) and PRINT_RE.search(line):
                hits.append(f"{path.relative_to(root).as_posix()}:{number}: {line.strip()}")
    return sorted(hits)


def load_baseline(root: Path) -> set[str]:
    f = root / "scripts/arch/stdout-baseline.txt"
    if not f.exists():
        return set()
    return {line.strip() for line in f.read_text(encoding="utf-8").splitlines()
            if line.strip() and not line.startswith("#")}


def self_test() -> int:
    import tempfile

    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        src = root / "mod" / "src" / "main" / "java" / "A.java"
        src.parent.mkdir(parents=True)
        src.write_text('class A { void f(){ System.out.println("x"); } }\n', encoding="utf-8")
        hits = scan(root)
        assert len(hits) == 1, f"self-test failed: expected 1 hit, got {hits}"
        (root / "scripts/arch").mkdir(parents=True)
        (root / "scripts/arch/stdout-baseline.txt").write_text(
            "# test\n" + hits[0] + "\n", encoding="utf-8"
        )
        base = load_baseline(root)
        assert hits[0] in base, "self-test failed: baseline not loaded"
    print("self-test OK")
    return 0


def main() -> int:
    if "--self-test" in sys.argv:
        return self_test()
    root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path(__file__).resolve().parents[2]
    hits = scan(root)
    baseline = load_baseline(root)
    fresh = [h for h in hits if h not in baseline]
    stale = [b for b in baseline if b not in hits]
    print(f"stdout_calls={len(hits)} baseline={len(baseline)} new={len(fresh)} stale={len(stale)}")
    if fresh:
        print("ERROR: new System.out/err.print in main sources:", file=sys.stderr)
        for item in fresh:
            print(f"  {item}", file=sys.stderr)
        print("  Use slf4j with parameterized logging instead.", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
