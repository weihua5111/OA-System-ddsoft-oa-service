#!/usr/bin/env python3
"""G7 反向依赖增量门禁：application 层 import infrastructure 的行数不得增长。

基线取自 scripts/arch/arch-debt.json 的 remeasured_imports，统计口径固定为：

    ^import <pkg>.infrastructure.<Type>;

每条登记项通过 growth_check_module 指定扫描模块（多个模块用英文逗号分隔，
用于覆盖 application 包物理分布在多个 Maven 模块的情况，如 *-application 与 *-api）；
可选 growth_check_package 把统计收窄到模块内的某个子包（相对 src/main/java 的路径前缀），
用于一条规则只覆盖部分包的情况（如 AD-003 只管 converter 包）。
两者都为 null 时跳过并显式披露。

Usage:
  python3 scripts/arch/check_arch_violation_growth.py
  python3 scripts/arch/check_arch_violation_growth.py --self-test
"""

from __future__ import annotations

import argparse
import json
import re
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
LEDGER = ROOT / "scripts/arch/arch-debt.json"
# 与登记基线当时的 grep 口径保持一致：^import .*\.infrastructure\.
# 不要求行尾分号或具体类型名，避免把通配 / 静态 import 排除掉造成虚假改善。
IMPORT_RE = re.compile(r"^import\s+.*\.infrastructure\.")
# 与 ArchUnit R4 规则 .that().resideInAPackage("..application..") 对齐：
# 只统计 application 包下的类，web 包（即使物理位于 *-api 模块）不属于 R4 范围。
APPLICATION_PACKAGE_RE = re.compile(r"^package\s+[\w.]*\.application(\.[\w.]+)?\s*;", re.M)


def count_imports(module_src: Path, package: str | None = None) -> int:
    """Count application-package -> infrastructure imports in one module's main sources.

    package narrows the scan to a subpath under src/main/java, so a rule scoped to one
    package (converter) does not inherit unrelated imports from the rest of the module.
    """
    if not module_src.exists():
        raise FileNotFoundError(f"module source directory missing: {module_src}")
    scan_root = module_src / package if package else module_src
    if not scan_root.exists():
        raise FileNotFoundError(f"package directory missing: {scan_root}")
    total = 0
    for path in scan_root.rglob("*.java"):
        if "target" in path.parts:
            continue
        text = path.read_text(encoding="utf-8", errors="ignore")
        if not APPLICATION_PACKAGE_RE.search(text):
            continue
        total += sum(1 for line in text.splitlines() if IMPORT_RE.match(line))
    return total


def evaluate(entries: list[dict], root: Path) -> tuple[list[str], list[str], list[str], list[str]]:
    over: list[str] = []
    improved: list[str] = []
    skipped: list[str] = []
    missing: list[str] = []
    for entry in entries:
        module = entry.get("growth_check_module")
        if module is None:
            skipped.append(f"{entry['id']}: {entry.get('growth_check_note', '口径不可复现')}")
            continue
        baseline = entry.get("remeasured_imports")
        if not isinstance(baseline, int):
            skipped.append(f"{entry['id']}: no integer remeasured baseline")
            continue
        # 一个域的 application 包可能物理分布在多个 Maven 模块（如 *-application 与 *-api），
        # 只扫前者会漏掉放在 api 模块里的 application 包类（ArchUnit 按 package 扫描能发现）。
        modules = [m.strip() for m in module.split(',') if m.strip()]
        package = entry.get("growth_check_package")
        current = 0
        absent = []
        for m in modules:
            src = root / m / "src" / "main" / "java"
            if not src.exists():
                absent.append(src.relative_to(root).as_posix())
                continue
            if package and not (src / package).exists():
                absent.append((src / package).relative_to(root).as_posix())
                continue
            current += count_imports(src, package)
        if absent:
            missing.append(f"{entry['id']}: {', '.join(absent)} not found")
            continue
        label = f"{entry['id']} {module} current={current} baseline={baseline}"
        if current > baseline:
            over.append(f"{label} (+{current - baseline})")
        elif current < baseline:
            improved.append(f"{label} ({current - baseline})")
    return over, improved, skipped, missing


def self_test() -> int:
    """Fixture asserts growth is detected, flat passes, improvement is reported."""
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        src = root / "flowengine-demo-application" / "src" / "main" / "java"
        src.mkdir(parents=True)
        (src / "Demo.java").write_text(
            "package org.demo.application.demo;\n"
            "import org.demo.infrastructure.Foo;\n"
            "import org.demo.infrastructure.Bar;\n"
            "import org.demo.domain.Normal;\n",
            encoding="utf-8",
        )
        # web 包不属于 R4 范围，即使有 infrastructure import 也应被忽略
        web = root / "flowengine-demo-application" / "src" / "main" / "java" / "org" / "demo" / "web"
        web.mkdir(parents=True)
        (web / "DemoController.java").write_text(
            "package org.demo.web;\nimport org.demo.infrastructure.Foo;\n", encoding="utf-8"
        )
        # 子包过滤：converter 子包里只有 1 行 import，模块其余部分有 2 行
        conv = src / "org" / "demo" / "application" / "converter"
        conv.mkdir(parents=True)
        (conv / "DemoConverter.java").write_text(
            "package org.demo.application.converter;\n"
            "import org.demo.infrastructure.Foo;\n",
            encoding="utf-8",
        )
        entries = [
            {"id": "T-1", "growth_check_module": "flowengine-demo-application", "remeasured_imports": 3},
            {"id": "T-2", "growth_check_module": "flowengine-demo-application", "remeasured_imports": 2},
            {"id": "T-3", "growth_check_module": "flowengine-demo-application", "remeasured_imports": 4},
            {"id": "T-4", "growth_check_module": None, "growth_check_note": "not reproducible"},
            {"id": "T-5", "growth_check_module": "flowengine-absent-application", "remeasured_imports": 1},
            {"id": "T-6", "growth_check_module": "flowengine-demo-application",
             "growth_check_package": "org/demo/application/converter", "remeasured_imports": 1},
            {"id": "T-7", "growth_check_module": "flowengine-demo-application",
             "growth_check_package": "org/demo/absent", "remeasured_imports": 0},
        ]
        over, improved, skipped, missing = evaluate(entries, root)
        assert len(over) == 1 and over[0].startswith("T-2"), over
        assert improved == ["T-3 flowengine-demo-application current=3 baseline=4 (-1)"], improved
        assert len(skipped) == 1 and skipped[0].startswith("T-4"), skipped
        assert len(missing) == 2 and any(line.startswith("T-5") for line in missing) \
            and any(line.startswith("T-7") for line in missing), missing
        assert not any(line.startswith("T-6") for line in over + improved), "T-6 should be flat"
        assert count_imports(src) == 3, "self-test failed: import counting is wrong"
        assert count_imports(src, "org/demo/application/converter") == 1, "subpackage filter failed"
    print("self-test OK")
    return 0


def main() -> int:
    if "--self-test" in sys.argv:
        return self_test()
    parser = argparse.ArgumentParser()
    parser.add_argument("--root", type=Path, default=ROOT, help=argparse.SUPPRESS)
    parser.add_argument("--ledger", type=Path, default=LEDGER, help=argparse.SUPPRESS)
    args = parser.parse_args()

    entries = json.loads(args.ledger.read_text(encoding="utf-8"))["entries"]
    over, improved, skipped, missing = evaluate(entries, args.root)
    checked = len(entries) - len(skipped)
    print(
        f"R4 growth: checked={checked} over={len(over)} improved={len(improved)} "
        f"skipped={len(skipped)} missing={len(missing)}"
    )
    for line in over:
        print(f"  GROWTH   {line}")
    for line in improved:
        print(f"  IMPROVED {line}")
    for line in skipped:
        print(f"  SKIPPED  {line}")
    for line in missing:
        print(f"  MISSING  {line}", file=sys.stderr)
    return 1 if over or missing else 0


if __name__ == "__main__":
    raise SystemExit(main())
