"""Scan source paths for half-done / temporary / simplified implementation signals."""
from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path
from typing import Any

from common import repo_root


PATTERNS: list[tuple[str, re.Pattern[str]]] = [
    ("TODO/FIXME", re.compile(r"(?://|#|/\*|^\s*\*)\s*(TODO|FIXME|XXX)\b", re.IGNORECASE)),
    ("mock/placeholder", re.compile(r"\b(mockData|mock_data|fakeData|placeholderData|placeholder)\b", re.IGNORECASE)),
    ("临时实现", re.compile(r"临时实现|临时方案|先这样|后续补|暂不支持|暂不实现")),
    ("空实现", re.compile(r"UnsupportedOperationException|not implemented", re.IGNORECASE)),
]
CODE_SUFFIXES = {".java", ".vue", ".ts", ".tsx", ".js", ".jsx", ".py", ".sql"}
IGNORED_NAMES = {"half_done_scan.py"}
SKIP_DIRS = {"target", "node_modules", "dist", ".git", "__pycache__"}


def _is_test_path(path: Path) -> bool:
    parts = {p.lower() for p in path.parts}
    return "tests" in parts or "test" in parts


def _iter_source_files(paths: list[Path], include_tests: bool) -> list[Path]:
    result: list[Path] = []
    for base in paths:
        if base.is_file():
            candidates = [base]
        elif base.is_dir():
            candidates = [p for p in base.rglob("*") if p.is_file()]
        else:
            candidates = []
        for file in candidates:
            if file.suffix.lower() not in CODE_SUFFIXES:
                continue
            if file.name in IGNORED_NAMES:
                continue
            if any(part in SKIP_DIRS for part in file.parts):
                continue
            if not include_tests and _is_test_path(file):
                continue
            result.append(file)
    return sorted(set(result))


def scan_paths(root: Path, paths: list[Path], include_tests: bool = False) -> list[dict[str, Any]]:
    violations: list[dict[str, Any]] = []
    for file in _iter_source_files(paths, include_tests):
        try:
            lines = file.read_text(encoding="utf-8", errors="ignore").splitlines()
        except OSError:
            continue
        for line_no, line in enumerate(lines, 1):
            for label, pattern in PATTERNS:
                if pattern.search(line):
                    try:
                        rel = file.resolve().relative_to(root.resolve()).as_posix()
                    except ValueError:
                        rel = str(file)
                    violations.append({"file": rel, "line": line_no, "type": label, "text": line.strip()[:200]})
    return violations


def self_test() -> int:
    import tempfile

    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        bad = root / "BadService.java"
        good = root / "GoodService.java"
        bad.write_text("class BadService { // TODO: finish it\nObject mockData = null;\n", encoding="utf-8")
        good.write_text("class GoodService { int add(int a, int b) { return a + b; } }\n", encoding="utf-8")
        bad_hits = scan_paths(root, [bad])
        good_hits = scan_paths(root, [good])
        if not bad_hits or good_hits:
            print("[half-done] SELF-TEST FAIL")
            return 1
    print("[half-done] SELF-TEST PASS")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description="Scan for half-done implementation signals")
    parser.add_argument("--root", default=None, help="repository root")
    parser.add_argument("--paths", nargs="*", default=None, help="files/directories to scan, relative to root")
    parser.add_argument("--changed", action="store_true", help="scan git changed/untracked files (excluding tests)")
    parser.add_argument("--include-tests", action="store_true")
    parser.add_argument("--self-test", action="store_true")
    args = parser.parse_args()
    if args.self_test:
        return self_test()
    root = Path(args.root).resolve() if args.root else repo_root()
    if args.paths:
        paths = [Path(p) if Path(p).is_absolute() else root / p for p in args.paths]
    elif args.changed:
        from common import run_git
        names = run_git(["status", "--porcelain"], root)
        paths = []
        for line in names.splitlines():
            if len(line) < 4:
                continue
            name = line[3:].strip().split(" -> ")[-1].strip('"')
            if name:
                paths.append(root / name)
    else:
        paths = [root / "spec", root / "scripts" / "ai-native"]
    violations = scan_paths(root, paths, args.include_tests)
    for v in violations:
        print(f"[half-done] {v['file']}:{v['line']} {v['type']}: {v['text']}")
    print(f"[half-done] violations={len(violations)}")
    return 1 if violations else 0


if __name__ == "__main__":
    raise SystemExit(main())