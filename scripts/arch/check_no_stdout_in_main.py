#!/usr/bin/env python3
"""Fail if System.out/err.print reappears in main-source Java code.

Baseline freezes the 13 existing non-comment occurrences (startup banners and
devtools-only tracing). New occurrences are blocked.

Baseline key format: ``<relative-path>::<code>``.

The key deliberately does NOT contain the line number. A previous version keyed
on ``path:line: code``, so any insertion above a frozen call site made the gate
report a false "new" occurrence plus an equally false "stale" baseline entry —
the gate went red on a pure line shift (2026-12-04: DevToolsRequestTraceFilter
moved from :130/:143/:154 to :132/:145/:156 after two lines were inserted).
Matching is multiset-based, so two identical print statements in one file stay
two entries.

Self-test:  python3 scripts/arch/check_no_stdout_in_main.py --self-test
"""

from __future__ import annotations

import os
import re
import sys
from collections import Counter
from pathlib import Path

SKIP_DIRS = {"target", ".git", "build", "node_modules", ".idea", ".vscode", "kkfileview"}
PRINT_RE = re.compile(r"\bSystem\.(out|err)\.print(ln|f)?\s*\(")
WS_RE = re.compile(r"\s+")


def is_comment(line: str) -> bool:
    s = line.strip()
    return s.startswith(("//", "/*", "*", "*/"))


def normalize(code: str) -> str:
    """Whitespace-insensitive key part: reformatting a line must not re-trigger the gate."""
    return WS_RE.sub("", code)


def scan(root: Path) -> list[str]:
    hits: list[str] = []
    for path in root.rglob("*.java"):
        if any(part in SKIP_DIRS for part in path.parts):
            continue
        if f"{os.sep}main{os.sep}" not in str(path):
            continue
        for line in path.read_text(encoding="utf-8", errors="ignore").splitlines():
            if is_comment(line):
                continue
            match = PRINT_RE.search(line)
            if not match:
                continue
            # Key on the print statement itself, not on the whole line: unrelated
            # code on the same line must not change the identity of the entry.
            fragment = line[match.start():].strip().rstrip(";").strip()
            hits.append(f"{path.relative_to(root).as_posix()}::{fragment}")
    return sorted(hits)


def load_baseline(root: Path) -> Counter:
    f = root / "scripts/arch/stdout-baseline.txt"
    if not f.exists():
        return Counter()
    counter: Counter = Counter()
    for line in f.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if line and not line.startswith("#"):
            counter[line] += 1
    return counter


def key(entry: str) -> str:
    path, _, code = entry.partition("::")
    return f"{path}::{normalize(code)}"


def diff(hits: list[str], baseline: Counter) -> tuple[list[str], list[str]]:
    current = Counter(key(h) for h in hits)
    base = Counter(key(b) for b, _ in baseline.items())
    fresh = list((current - base).elements())
    stale = list((base - current).elements())
    return fresh, stale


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
        fresh, stale = diff(hits, base)
        assert not fresh, f"self-test failed: fresh not empty -> {fresh}"
        assert not stale, f"self-test failed: stale not empty -> {stale}"

        # A line-number shift alone must NOT be reported as a new occurrence.
        src.write_text(
            'class A {\n  // shifted by two lines\n  void g(){}\n  void f(){ System.out.println("x"); } }\n',
            encoding="utf-8",
        )
        shifted = scan(root)
        fresh2, stale2 = diff(shifted, base)
        assert not fresh2, f"self-test failed: line shift reported as new -> {fresh2}"
        assert not stale2, f"self-test failed: line shift reported as stale -> {stale2}"

        # A genuinely new print statement must still be reported.
        src.write_text(
            'class A { void f(){ System.out.println("x"); } void h(){ System.out.println("y"); } }\n',
            encoding="utf-8",
        )
        fresh3, _ = diff(scan(root), base)
        assert len(fresh3) == 1, f"self-test failed: new print not detected -> {fresh3}"
    print("self-test OK")
    return 0


def main() -> int:
    if "--self-test" in sys.argv:
        return self_test()
    root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path(__file__).resolve().parents[2]
    hits = scan(root)
    baseline = load_baseline(root)
    fresh, stale = diff(hits, baseline)
    print(f"stdout_calls={len(hits)} baseline={sum(baseline.values())} new={len(fresh)} stale={len(stale)}")
    if fresh:
        print("ERROR: new System.out/err.print in main sources:", file=sys.stderr)
        for item in fresh:
            print(f"  {item}", file=sys.stderr)
        print("  Use slf4j with parameterized logging instead.", file=sys.stderr)
        return 1
    if stale:
        print(
            f"WARNING: {len(stale)} baseline entr"
            f"{'y is' if len(stale) == 1 else 'ies are'} stale "
            "(occurrence already removed); please prune the baseline."
        )
        for item in stale:
            print(f"  {item}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
