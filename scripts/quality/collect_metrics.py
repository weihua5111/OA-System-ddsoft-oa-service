#!/usr/bin/env python3
"""Collect repository quality metrics as JSON for trend tracking.

Output: docs/metrics/history.jsonl (append-only, one JSON object per run)
Prints the current snapshot to stdout.

Usage:
  python3 scripts/quality/collect_metrics.py            # append a snapshot
  python3 scripts/quality/collect_metrics.py --report   # print last-two trend, read-only
  python3 scripts/quality/collect_metrics.py --self-test
"""

from __future__ import annotations

import json
import os
import re
import sys
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SKIP_DIRS = {"target", ".git", "build", "node_modules", ".idea", ".vscode", "kkfileview"}
OUT = ROOT / "docs/metrics/history.jsonl"

CTRL_RE = re.compile(r"@(RestController|Controller)\b")
AUTH_RE = re.compile(r"@Sa(Check\w+|Ignore)")
# 只统计真正的注解行。此前用 re.findall('@Disabled') 会把注释/字符串中的
# 元测试字面量也算进去，导致 KPI 虚高（外部审计实测 23 次命中中 17 次是元测试字符串）。
DISABLED_RE = re.compile(r"^\s*@Disabled\b")
TEST_RE = re.compile(r"@Test\b")
ASSERT_RE = re.compile(r"\bassert[A-Z]\w*|\bassertThat\b|\bverify\s*\(")

METRIC_FIELDS = [
    "main_files", "test_files", "main_lines", "test_lines",
    "test_to_main_line_ratio", "controllers", "unannotated_controllers",
    "disabled_arch_rules", "oversized_classes", "test_methods",
    "test_methods_with_assertions",
]
# 上升即为恶化的指标，用于报告中的提示标记。
HIGHER_IS_WORSE = {"unannotated_controllers", "disabled_arch_rules", "oversized_classes"}


def scan_sources() -> dict:
    main_files = test_files = 0
    main_lines = test_lines = 0
    controllers = unannotated_controllers = 0
    disabled_rules = 0
    test_methods = assertion_methods = 0
    oversized = 0

    for path in ROOT.rglob("*.java"):
        if any(p in SKIP_DIRS for p in path.parts):
            continue
        text = path.read_text(encoding="utf-8", errors="ignore")
        lines = text.splitlines()
        is_main = f"{os.sep}main{os.sep}" in str(path)
        is_test = f"{os.sep}test{os.sep}" in str(path)
        if is_main:
            main_files += 1
            main_lines += len(lines)
            if len(lines) > 800:
                oversized += 1
            if CTRL_RE.search(text) and not AUTH_RE.search(text):
                unannotated_controllers += 1
            if CTRL_RE.search(text):
                controllers += 1
            disabled_rules += sum(1 for line in lines if DISABLED_RE.match(line))
        elif is_test:
            test_files += 1
            test_lines += len(lines)
            starts = [i for i, l in enumerate(lines) if TEST_RE.search(l)]
            test_methods += len(starts)
            for idx, start in enumerate(starts):
                end = starts[idx + 1] if idx + 1 < len(starts) else len(lines)
                if any(ASSERT_RE.search(l) for l in lines[start:end]):
                    assertion_methods += 1

    return {
        "main_files": main_files,
        "test_files": test_files,
        "main_lines": main_lines,
        "test_lines": test_lines,
        "test_to_main_line_ratio": round(test_lines / main_lines, 4) if main_lines else 0,
        "controllers": controllers,
        "unannotated_controllers": unannotated_controllers,
        "disabled_arch_rules": disabled_rules,
        "oversized_classes": oversized,
        "test_methods": test_methods,
        "test_methods_with_assertions": assertion_methods,
    }


def read_history() -> list[dict]:
    if not OUT.exists():
        return []
    rows = []
    for line in OUT.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line:
            continue
        try:
            rows.append(json.loads(line))
        except json.JSONDecodeError:
            continue
    return rows


def report(history: list[dict]) -> int:
    """Print a read-only last-two-snapshot comparison; never appends."""
    if len(history) < 2:
        print(f"metrics report: need at least 2 snapshots in {OUT.relative_to(ROOT).as_posix()}, "
              f"found {len(history)}")
        return 0
    previous, current = history[-2], history[-1]
    print("| 指标 | 上次 | 本次 | 变化 |")
    print("| --- | ---: | ---: | ---: |")
    for field in METRIC_FIELDS:
        before, after = previous.get(field), current.get(field)
        if not isinstance(before, (int, float)) or not isinstance(after, (int, float)):
            continue
        delta = after - before
        marker = " !" if field in HIGHER_IS_WORSE and delta > 0 else ""
        print(f"| {field} | {before} | {after} | {delta:+g}{marker} |")
    print(f"\n窗口：{previous.get('ts', '?')} → {current.get('ts', '?')}")
    print("! 表示上升为恶化。比率/行数类指标需结合主代码体量变化解读。")
    return 0


def self_test() -> int:
    data = scan_sources()
    assert data["main_files"] > 0, "self-test failed: no main sources"
    assert 0 <= data["test_to_main_line_ratio"] <= 2, "self-test failed: bad ratio"
    assert DISABLED_RE.match('@Disabled("reason")'), "self-test failed: annotation not counted"
    assert DISABLED_RE.match("    @Disabled"), "self-test failed: indented annotation not counted"
    assert not DISABLED_RE.match('// @Disabled 是元测试字符串'), "self-test failed: comment counted"
    assert not DISABLED_RE.match('String s = "@Disabled";'), "self-test failed: string counted"
    empty = report([])
    assert empty == 0, "self-test failed: empty history should not break CI"
    print("self-test OK")
    return 0


def main() -> int:
    if "--self-test" in sys.argv:
        return self_test()
    if "--report" in sys.argv:
        return report(read_history())

    data = scan_sources()
    snapshot = {"ts": datetime.now(timezone.utc).isoformat(), **data}
    OUT.parent.mkdir(parents=True, exist_ok=True)
    with OUT.open("a", encoding="utf-8") as f:
        f.write(json.dumps(snapshot, ensure_ascii=False) + "\n")
    print(json.dumps(snapshot, ensure_ascii=False, indent=2))
    print(f"appended to {OUT.relative_to(ROOT).as_posix()}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
