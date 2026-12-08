#!/usr/bin/env python3
"""冻结历史 org.flowengine.common.result.R 的引用，防止契约迁移期反弹。

历史 R 已改为继承统一 R，但 215 个存量调用点的默认文案/警告码必须保持不变。
新代码一律使用 org.flowengine.common.core.domain.R；本门禁只放行基线内文件。

Usage:
  python3 scripts/arch/check_legacy_r_usage.py
  python3 scripts/arch/check_legacy_r_usage.py --self-test
"""

from __future__ import annotations

import argparse
import re
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
BASELINE = ROOT / "scripts/arch/legacy-r-baseline.txt"
SKIP_DIRS = {
    "target", ".git", "build", "node_modules", ".idea", ".vscode", "kkfileview",
    ".legacy-r-backup",  # 迁移回滚备份，不能当作新增 import
}

LEGACY_IMPORT = re.compile(r"^\s*import\s+org\.flowengine\.common\.result\.R\s*;", re.M)
UNIFIED_IMPORT = re.compile(r"^\s*import\s+org\.flowengine\.common\.core\.domain\.R\s*;", re.M)


def collect(root: Path) -> tuple[set[str], set[str]]:
    legacy: set[str] = set()
    both: set[str] = set()
    for path in root.rglob("*.java"):
        if any(part in SKIP_DIRS for part in path.parts):
            continue
        text = path.read_text(encoding="utf-8", errors="ignore")
        relative = path.relative_to(root).as_posix()
        has_legacy = bool(LEGACY_IMPORT.search(text))
        has_unified = bool(UNIFIED_IMPORT.search(text))
        if has_legacy:
            legacy.add(relative)
        if has_legacy and has_unified:
            both.add(relative)
    return legacy, both


def evaluate(root: Path, baseline_path: Path) -> tuple[set[str], set[str], set[str]]:
    baseline = {
        line.strip()
        for line in baseline_path.read_text(encoding="utf-8").splitlines()
        if line.strip() and not line.startswith("#")
    }
    legacy, both = collect(root)
    return legacy - baseline, baseline - legacy, both


def self_test() -> int:
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        baseline = root / "baseline.txt"
        baseline.write_text("", encoding="utf-8")
        src = root / "src"
        src.mkdir()
        (src / "Allowed.java").write_text(
            "package x;\nimport org.flowengine.common.result.R;\nclass Allowed {}\n",
            encoding="utf-8",
        )
        new, stale, both = evaluate(root, baseline)
        assert len(new) == 1 and "src/Allowed.java" in new, new
        assert stale == set() and both == set()

        baseline.write_text("src/Allowed.java\n", encoding="utf-8")
        new, stale, both = evaluate(root, baseline)
        assert new == set() and stale == set() and both == set()

        (src / "Mixed.java").write_text(
            "package x;\nimport org.flowengine.common.result.R;\n"
            "import org.flowengine.common.core.domain.R;\nclass Mixed {}\n",
            encoding="utf-8",
        )
        new, stale, both = evaluate(root, baseline)
        assert new == {"src/Mixed.java"}, new
        assert "src/Mixed.java" in both, both
    print("self-test ok")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("root", nargs="?", default=None)
    parser.add_argument("--self-test", action="store_true")
    args = parser.parse_args()

    if args.self_test:
        return self_test()

    root = Path(args.root).resolve() if args.root else ROOT
    baseline_path = BASELINE if root == ROOT else root / BASELINE.name
    new, stale, both = evaluate(root, baseline_path)

    legacy, _ = collect(root)
    print(
        f"legacy_r_imports={len(legacy)} baseline_stale={len(stale)} "
        f"new_imports={len(new)} mixed_import_files={len(both)}"
    )

    errors: list[str] = []
    if new:
        errors.append("新增历史 R import（请改用 org.flowengine.common.core.domain.R）:")
        errors.extend(f"  NEW {item}" for item in sorted(new))
    if both:
        errors.append("同一文件混用两套 R:")
        errors.extend(f"  MIX {item}" for item in sorted(both))
    if errors:
        for line in errors:
            print(line, file=sys.stderr)
        return 1
    if stale:
        print("提示：基线中已无历史 R import 的文件（迁移成功后可清理基线）:", file=sys.stderr)
        for item in sorted(stale):
            print(f"  STALE {item}", file=sys.stderr)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
