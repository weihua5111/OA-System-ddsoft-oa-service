#!/usr/bin/env python3
"""Fail on newly added tests that contain no assertions (report-only for legacy).

A test with zero assert* / verify* / assertThat calls gives no signal — it is
worse than no test because it turns green on broken behavior. New tests with
zero assertions are blocked; existing ones are frozen in a baseline.

Usage:
  python3 scripts/arch/check_test_quality.py
  python3 scripts/arch/check_test_quality.py --self-test
"""

from __future__ import annotations

import os
import re
import sys
from pathlib import Path

SKIP_DIRS = {"target", ".git", "build", "node_modules", ".idea", ".vscode", "kkfileview"}
TEST_RE = re.compile(r"@Test\b")
ASSERT_RE = re.compile(
    r"\bassert[A-Z]\w*|\bassertThat\b|\bverify\s*\(|\bverifyNoInteractions\b|"
    r"\bverifyNoMoreInteractions\b|\bfail\s*\("
)
IGNORE_ASSERT_RE = re.compile(r"^\s*//")


def scan(root: Path) -> list[str]:
    out: list[str] = []
    for path in root.rglob("*Test.java"):
        if any(part in SKIP_DIRS for part in path.parts):
            continue
        if f"{os.sep}test{os.sep}" not in str(path):
            continue
        lines = path.read_text(encoding="utf-8", errors="ignore").splitlines()
        # Split file into test-method blocks by @Test ... next @Test or class end.
        starts = [i for i, l in enumerate(lines) if TEST_RE.search(l)]
        for idx, start in enumerate(starts):
            end = starts[idx + 1] if idx + 1 < len(starts) else len(lines)
            block = lines[start:end]
            method = next((l.strip() for l in block if "void " in l), "<unknown>")
            if any(ASSERT_RE.search(l) and not IGNORE_ASSERT_RE.match(l) for l in block):
                continue
            out.append(f"{path.relative_to(root).as_posix()}::{method}")
    return sorted(out)


def load_baseline(root: Path) -> set[str]:
    f = root / "scripts/arch/test-quality-baseline.txt"
    if not f.exists():
        return set()
    return {line.strip() for line in f.read_text(encoding="utf-8").splitlines()
            if line.strip() and not line.startswith("#")}


def self_test() -> int:
    import tempfile

    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        src = root / "m" / "src" / "test" / "java" / "ATest.java"
        src.parent.mkdir(parents=True)
        src.write_text(
            "class A {\n @Test void noAssert() { int x = 1; }\n"
            " @Test void hasAssert() { assertEquals(1, 1); }\n}\n", encoding="utf-8"
        )
        found = scan(root)
        assert any("noAssert" in f for f in found), f"self-test failed: {found}"
        assert not any("hasAssert" in f for f in found), f"self-test failed: {found}"
    print("self-test OK")
    return 0


def main() -> int:
    if "--self-test" in sys.argv:
        return self_test()
    root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path(__file__).resolve().parents[2]
    found = scan(root)
    baseline = load_baseline(root)
    fresh = [f for f in found if f not in baseline]
    stale = [b for b in baseline if b not in found]
    print(f"zero_assertion_tests={len(found)} baseline={len(baseline)} new={len(fresh)} stale={len(stale)}")
    if fresh:
        print("ERROR: new tests without assertions:", file=sys.stderr)
        for item in fresh[:50]:
            print(f"  {item}", file=sys.stderr)
        if len(fresh) > 50:
            print(f"  ... and {len(fresh) - 50} more", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
