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
    # placeholder 后面紧跟 = / : 多为模板输入框属性（placeholder="..."），不算半成品信号
    ("mock/placeholder", re.compile(
        r"\b(mockData|mock_data|fakeData|placeholderData)\b|(?<![-\w])placeholder(?!\s*[:=])",
        re.IGNORECASE)),
    ("临时实现", re.compile(r"临时实现|临时方案|先这样|后续补|暂不支持|暂不实现")),
    ("占位/临时硬编码", re.compile(r"占位(?:实现|数据|接口|逻辑|返回)|临时硬编码|硬编码(?:返回|结果|结论|数据)|hardcoded\s*(?:result|response|value|data)", re.IGNORECASE)),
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


def default_scan_paths(root: Path) -> list[Path]:
    """默认扫描范围：spec/脚本 + 全部 Java 模块源码/测试 + 同级前端源码（若存在）。"""
    paths = [root / "spec", root / "scripts" / "ai-native"]
    patterns = (
        "flowengine-*/src/main/java",
        "flowengine-*/src/test/java",
        "flowengine-*/*/src/main/java",
        "flowengine-*/*/src/test/java",
    )
    seen: set[Path] = set()
    for pattern in patterns:
        for candidate in sorted(root.glob(pattern)):
            resolved = candidate.resolve()
            if candidate.is_dir() and resolved not in seen:
                seen.add(resolved)
                paths.append(candidate)
    web_src = root.parent / "ddsoft-oa-web" / "src"
    if web_src.is_dir():
        paths.append(web_src)
    return paths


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
    default_mode = False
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
        default_mode = True
        paths = default_scan_paths(root)
    # 默认全景扫描同时覆盖 Java 测试目录；显式 --paths 仍保持原有 --include-tests 语义
    violations = scan_paths(root, paths, args.include_tests or default_mode)
    for v in violations:
        print(f"[half-done] {v['file']}:{v['line']} {v['type']}: {v['text']}")
    print(f"[half-done] violations={len(violations)}")
    return 1 if violations else 0


if __name__ == "__main__":
    raise SystemExit(main())