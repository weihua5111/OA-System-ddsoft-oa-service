#!/usr/bin/env python3
"""历史 R 迁移安全分析（只读）：把 215 个 legacy R 文件按迁移风险分类。

分类规则：
  SIGNATURE   R 出现在 public/protected 方法签名或字段类型，替换 import 会改变对外类型。
  DEFAULT    依赖历史默认文案/warn 码（R.ok()/R.fail() 无参、R.warn、常量、实例 isSuccess）。
  SAFE       上述两类均未命中，可作为按模块迁移的优先候选（仍需该模块行为测试）。

本脚本只输出分析清单，不改任何 Java 源码。

Usage:
  python3 scripts/arch/analyze_legacy_r_migration.py
  python3 scripts/arch/analyze_legacy_r_migration.py --self-test
"""

from __future__ import annotations

import argparse
import re
import sys
import tempfile
from collections import Counter, defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
BASELINE = ROOT / "scripts/arch/legacy-r-baseline.txt"
SKIP_DIRS = {
    "target", ".git", "build", "node_modules", ".idea", ".vscode", "kkfileview",
    ".legacy-r-backup",  # 迁移回滚备份，不参与分析
}

LEGACY_IMPORT = re.compile(r"^\s*import\s+org\.flowengine\.common\.result\.R\s*;", re.M)
VISIBLE_R = re.compile(
    r"\b(?:public|protected)\s+(?:static\s+)?(?:final\s+)?[\w$<>\[\],.?\s]*\bR\b[\w$<>\[\],.?\s]*\s*\("
    r"|\b(?:public|protected)\s+(?:static\s+)?(?:final\s+)?[\w$<>\[\],.?\s]*\bR\b[\w$<>\[\],.?\s]*\s*[=;]"
)
NOARG_OK = re.compile(r"\bR\s*\.\s*ok\s*\(\s*\)")
NOARG_FAIL = re.compile(r"\bR\s*\.\s*fail\s*\(\s*\)")
WARN_CALL = re.compile(r"\bR\s*\.\s*warn\s*\(")
LEGACY_CONST = re.compile(r"\bR\s*\.\s*(?:SUCCESS_CODE|FAIL_CODE)\b")
INSTANCE_SUCCESS = re.compile(r"\.isSuccess\s*\(\s*\)")


def classify(text: str) -> tuple[str, list[str]]:
    reasons: list[str] = []
    if VISIBLE_R.search(text):
        reasons.append("SIGNATURE")
    if NOARG_OK.search(text):
        reasons.append("DEFAULT:ok()")
    if NOARG_FAIL.search(text):
        reasons.append("DEFAULT:fail()")
    if WARN_CALL.search(text):
        reasons.append("DEFAULT:warn()")
    if LEGACY_CONST.search(text):
        reasons.append("DEFAULT:constant")
    if INSTANCE_SUCCESS.search(text):
        reasons.append("DEFAULT:isSuccess()")
    category = "SIGNATURE" if "SIGNATURE" in reasons else ("DEFAULT" if reasons else "SAFE")
    return category, reasons


def analyze(root: Path, baseline_path: Path) -> list[dict]:
    baseline = [
        line.strip()
        for line in baseline_path.read_text(encoding="utf-8").splitlines()
        if line.strip() and not line.startswith("#")
    ]
    results: list[dict] = []
    for relative in baseline:
        path = root / relative
        if not path.exists():
            results.append({"file": relative, "category": "MISSING", "reasons": []})
            continue
        text = path.read_text(encoding="utf-8", errors="ignore")
        if not LEGACY_IMPORT.search(text):
            results.append({"file": relative, "category": "MIGRATED", "reasons": []})
            continue
        category, reasons = classify(text)
        results.append({"file": relative, "category": category, "reasons": reasons})
    return results


def self_test() -> int:
    safe = (
        "package x;\nimport org.flowengine.common.result.R;\n"
        "class A { private void x() { R.ok(\"m\"); } }\n"
    )
    assert classify(safe)[0] == "SAFE", classify(safe)

    signature = (
        "package x;\nimport org.flowengine.common.result.R;\n"
        "class A { public R<String> x() { return null; } }\n"
    )
    assert classify(signature)[0] == "SIGNATURE", classify(signature)

    default = (
        "package x;\nimport org.flowengine.common.result.R;\n"
        "class A { private void x() { R.ok(); R.warn(\"w\"); } }\n"
    )
    assert classify(default)[0] == "DEFAULT", classify(default)

    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        baseline = root / "baseline.txt"
        baseline.write_text("A.java\n", encoding="utf-8")
        (root / "A.java").write_text(safe, encoding="utf-8")
        result = analyze(root, baseline)
        assert result[0]["category"] == "SAFE", result
    print("self-test ok")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--self-test", action="store_true")
    parser.add_argument("--json", action="store_true", help="输出 JSON 清单")
    args = parser.parse_args()

    if args.self_test:
        return self_test()

    results = analyze(ROOT, BASELINE)
    counts = Counter(item["category"] for item in results)
    by_module: dict[str, Counter] = defaultdict(Counter)
    for item in results:
        module = item["file"].split("/")[0]
        by_module[module][item["category"]] += 1

    if args.json:
        import json

        print(json.dumps(results, ensure_ascii=False, indent=2, sort_keys=True))
        return 0

    print("total", len(results), dict(sorted(counts.items())))
    print("\nby module (SAFE / SIGNATURE / DEFAULT / MIGRATED / MISSING):")
    for module in sorted(by_module):
        counter = by_module[module]
        print(
            f"  {module:42s} {counter['SAFE']:4d} / {counter['SIGNATURE']:4d} / "
            f"{counter['DEFAULT']:4d} / {counter['MIGRATED']:3d} / {counter['MISSING']:3d}"
        )

    safe_files = [item["file"] for item in results if item["category"] == "SAFE"]
    out = ROOT / "scripts/arch/legacy-r-safe-candidates.txt"
    out.write_text("\n".join(safe_files) + "\n", encoding="utf-8")
    print(f"\nSAFE candidates written to {out.relative_to(ROOT).as_posix()} ({len(safe_files)} files)")
    print("NOTE: SAFE 仅表示静态签名/默认值无差异，仍需对应模块行为测试后再迁移。")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
