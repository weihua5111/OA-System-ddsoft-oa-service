#!/usr/bin/env python3
"""核心域 JaCoCo 门禁：总量 50%（指令级）+ 增量 70%（行级）。

实现说明
--------
* 总量：以 `scripts/quality/jacoco-gates.json` 的策略运行。当前为 `baseline`
  ——冻结实测基线，任何模块或聚合值下降即失败，并持续报告距 50% 目标的差距；
  达到目标后把 policy 改为 `absolute` 即切换为绝对 50% 硬门禁。
  之所以不直接开 absolute：核心域存量覆盖率极低（实测 workflow-domain 仅 1.86%
  指令覆盖），直接切换会让 CI 立即失败且无法在单个 PR 内补齐。
* 增量：diff coverage。本次提交变更的可执行行中，被测试覆盖的行数占比必须 >= 70%。
  无可执行变更行（仅改注释/文档/测试）时记为 N/A 并通过。
* 数据来源：`mvn verify -Pci` 生成的各模块 target/site/jacoco/jacoco.xml。
* 增量来源：`git diff --unified=0 <base> -- '*.java'`。

Usage:
  python3 scripts/quality/check_jacoco_gates.py --base origin/main
  python3 scripts/quality/check_jacoco_gates.py --update-baseline
  python3 scripts/quality/check_jacoco_gates.py --self-test
"""

from __future__ import annotations

import argparse
import json
import re
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CONFIG_PATH = ROOT / "scripts/quality/jacoco-gates.json"
REPORT_REL = Path("target/site/jacoco/jacoco.xml")

HUNK_RE = re.compile(r"^@@ -\d+(?:,\d+)? \+(\d+)(?:,\d+)? @@")
NEW_FILE_RE = re.compile(r"^\+\+\+ b/(.+)$")


def judge_ratio(actual: float, minimum: float) -> bool:
    """Small epsilon keeps float noise from turning an exact threshold into a failure."""
    return actual + 1e-9 >= minimum


def parse_report(path: Path) -> dict[str, dict[int, tuple[int, int]]]:
    """Return {source_path: {line_nr: (missed_instructions, covered_instructions)}}."""
    result: dict[str, dict[int, tuple[int, int]]] = {}
    root = ET.parse(path).getroot()
    for package in root.iter("package"):
        package_name = package.get("name", "")
        for source in package.findall("sourcefile"):
            name = source.get("name", "")
            key = f"{package_name}/{name}" if package_name else name
            lines: dict[int, tuple[int, int]] = {}
            for line in source.findall("line"):
                nr = int(line.get("nr", 0))
                mi = int(line.get("mi", 0))
                ci = int(line.get("ci", 0))
                lines[nr] = (mi, ci)
            result[key] = lines
    return result


def parse_diff(text: str) -> dict[str, set[int]]:
    """Parse `git diff --unified=0` into {repo_relative_path: added_line_numbers}."""
    out: dict[str, set[int]] = {}
    path = ""
    new_line = 0
    for raw in text.splitlines():
        if raw.startswith("diff --git "):
            path, new_line = "", 0
            continue
        match = NEW_FILE_RE.match(raw)
        if match:
            path = match.group(1).strip()
            continue
        match = HUNK_RE.match(raw)
        if match:
            new_line = int(match.group(1))
            continue
        if not path:
            continue
        if raw.startswith("+++"):
            continue
        if raw.startswith("+"):
            out.setdefault(path, set()).add(new_line)
            new_line += 1
        elif raw.startswith("-") or raw.startswith("\\"):
            continue
        else:
            new_line += 1
    return {key: value for key, value in out.items() if key}


def git_changed_lines(base: str) -> dict[str, set[int]]:
    """Resolve base (with HEAD~1 fallback) and collect added Java line numbers."""
    def run(args: list[str]) -> subprocess.CompletedProcess[str]:
        return subprocess.run(args, cwd=ROOT, capture_output=True, text=True, errors="ignore")

    def exists(ref: str) -> bool:
        return run(["git", "rev-parse", "--verify", f"{ref}^{{commit}}"]).returncode == 0

    if not exists(base):
        fallback = "HEAD~1"
        if not exists(fallback):
            raise RuntimeError("no usable git base; pass --base <ref>")
        print(f"[warn] base '{base}' not found, falling back to {fallback}")
        base = fallback

    result = run(["git", "diff", "--unified=0", base, "--", "*.java"])
    if result.returncode != 0:
        raise RuntimeError(f"git diff failed: {result.stderr.strip()}")
    return parse_diff(result.stdout)


def discover_modules(config: dict) -> list[str]:
    prefixes = tuple(config["core_prefixes"])
    return sorted(
        path.name for path in ROOT.iterdir()
        if path.is_dir() and path.name.startswith(prefixes) and (path / "pom.xml").exists()
    )


def collect(config: dict, changed: dict[str, set[int]]) -> dict:
    """Aggregate total instruction coverage and changed-line coverage across core modules."""
    rows: list[dict] = []
    total_covered = total_instructions = 0
    inc_covered = inc_executable = 0
    uncovered: list[str] = []
    missing_instrumentation: list[str] = []

    for module in discover_modules(config):
        report = ROOT / module / REPORT_REL
        if not report.exists():
            main_dir = ROOT / module / "src" / "main" / "java"
            has_main = main_dir.exists() and any(main_dir.rglob("*.java"))
            rows.append({
                "module": module,
                "status": "no-report" if has_main else "empty-module",
                "coverage": None,
            })
            continue
        data = parse_report(report)
        if not data:
            rows.append({"module": module, "status": "empty-report", "coverage": None})
            continue

        covered = sum(ci for lines in data.values() for _, ci in lines.values())
        instructions = sum(mi + ci for lines in data.values() for mi, ci in lines.values())
        total_covered += covered
        total_instructions += instructions
        row = {
            "module": module,
            "status": "ok",
            "covered": covered,
            "instructions": instructions,
            "coverage": covered / instructions if instructions else 0.0,
        }
        rows.append(row)

        prefix = f"{module}/src/main/java/"
        for full_path, added in changed.items():
            if not full_path.startswith(prefix):
                continue
            source = full_path[len(prefix):]
            lines = data.get(source)
            if lines is None:
                missing_instrumentation.append(f"{module}:{source}")
                continue
            for nr in added:
                pair = lines.get(nr)
                if not pair:
                    continue  # non-executable line (blank / comment / declaration)
                missed, hit = pair
                if missed + hit == 0:
                    continue
                inc_executable += 1
                if hit > 0:
                    inc_covered += 1
                else:
                    uncovered.append(f"{module}/{source}:{nr}")

    return {
        "rows": rows,
        "total_covered": total_covered,
        "total_instructions": total_instructions,
        "total_coverage": total_covered / total_instructions if total_instructions else 0.0,
        "inc_covered": inc_covered,
        "inc_executable": inc_executable,
        "inc_coverage": inc_covered / inc_executable if inc_executable else None,
        "uncovered": uncovered,
        "missing_instrumentation": missing_instrumentation,
    }


def coverage_dropped(current: tuple[int, int], baseline: dict) -> bool:
    """Exact integer comparison: current/baseline ratios without float rounding noise.

    Baseline stores raw (covered, instructions) counters rather than a rounded
    float; cross multiplication avoids a 0.5454545 vs 0.545455 false regression.
    """
    current_covered, current_instructions = current
    base_covered = baseline["covered"]
    base_instructions = baseline["instructions"]
    if not current_instructions or not base_instructions:
        return False
    return current_covered * base_instructions < base_covered * current_instructions


def baseline_failures(config: dict, data: dict) -> list[str]:
    baseline = config.get("baseline", {})
    failures: list[str] = []
    aggregate = baseline.get("aggregate")
    if isinstance(aggregate, dict) and coverage_dropped(
        (data["total_covered"], data["total_instructions"]), aggregate
    ):
        failures.append(
            f"聚合覆盖率下降：{data['total_coverage']:.4f} < "
            f"基线 {aggregate['covered'] / aggregate['instructions']:.4f}"
        )
    modules = baseline.get("modules", {})
    for row in data["rows"]:
        if row["status"] != "ok" or row["module"] not in modules:
            continue
        expected = modules[row["module"]]
        if coverage_dropped((row["covered"], row["instructions"]), expected):
            failures.append(
                f"{row['module']} 覆盖率下降：{row['coverage']:.4f} < "
                f"基线 {expected['covered'] / expected['instructions']:.4f}"
            )
    return failures


def update_baseline(config: dict, data: dict) -> None:
    config["baseline"] = {
        "measured_on": data.get("measured_on", ""),
        # 保存原始计数器而非四舍五入的比率，保证后续比较无浮点误报。
        "aggregate": {
            "covered": data["total_covered"],
            "instructions": data["total_instructions"],
        },
        "modules": {
            row["module"]: {"covered": row["covered"], "instructions": row["instructions"]}
            for row in data["rows"] if row["status"] == "ok"
        },
    }
    CONFIG_PATH.write_text(
        json.dumps(config, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )


def print_report(config: dict, data: dict, failures: list[str]) -> None:
    total_cfg = config["total"]
    inc_cfg = config["increment"]
    print("核心域 JaCoCo 门禁（总量 50% / 增量 70%）")
    print(f"总量策略：{total_cfg['policy']}（目标 {total_cfg['minimum']:.0%}）")
    print("| 模块 | 指令覆盖 | 状态 |")
    print("| --- | ---: | --- |")
    for row in data["rows"]:
        value = f"{row['coverage']:.2%}" if row["coverage"] is not None else "—"
        print(f"| {row['module']} | {value} | {row['status']} |")
    aggregate = data["total_coverage"]
    gap = max(0.0, total_cfg["minimum"] - aggregate)
    print(
        f"\n聚合指令覆盖：{data['total_covered']}/{data['total_instructions']} = {aggregate:.4f}"
        f"，距目标差 {gap:.2%}（{gap * 100:.2f} pp）"
    )
    uninstrumented = [row["module"] for row in data["rows"] if row["status"] == "no-report"]
    if uninstrumented:
        print(f"未插桩模块（零测试，未计入聚合）：{', '.join(uninstrumented)}")
        print("  这些模块有主代码但无 execution data，真实覆盖率低于上方聚合值；"
              "作为存量债务登记，一旦被修改即触发增量门禁。")
    if data["inc_coverage"] is None:
        print(f"增量行覆盖：N/A（本次无可执行代码变更，阈值 {inc_cfg['minimum']:.0%}）")
    else:
        print(
            f"增量行覆盖：{data['inc_covered']}/{data['inc_executable']} = "
            f"{data['inc_coverage']:.4f}（阈值 {inc_cfg['minimum']:.0%}）"
        )
        for item in data["uncovered"][:30]:
            print(f"  未覆盖：{item}")
        if len(data["uncovered"]) > 30:
            print(f"  ... 另有 {len(data['uncovered']) - 30} 行")
    for item in data["missing_instrumentation"]:
        print(f"  未插桩变更文件：{item}")
    for failure in failures:
        print(f"FAIL: {failure}", file=sys.stderr)


def self_test() -> int:
    diff = """diff --git a/m/src/main/java/org/A.java b/m/src/main/java/org/A.java
--- a/m/src/main/java/org/A.java
+++ b/m/src/main/java/org/A.java
@@ -10,1 +10,2 @@
-old
+new1
+new2
"""
    changed = parse_diff(diff)
    assert changed == {"m/src/main/java/org/A.java": {10, 11}}, changed
    assert judge_ratio(0.70, 0.70) and not judge_ratio(0.6999, 0.70)

    xml = """<report><package name="org"><sourcefile name="A.java">
<line nr="10" mi="1" ci="0"/><line nr="11" mi="0" ci="2"/><line nr="12" mi="0" ci="0"/>
</sourcefile></package></report>"""
    with tempfile.TemporaryDirectory() as tmp:
        path = Path(tmp) / "jacoco.xml"
        path.write_text(xml, encoding="utf-8")
        data = parse_report(path)
        assert data["org/A.java"][10] == (1, 0), data
        assert data["org/A.java"][12] == (0, 0), data

    config = {"baseline": {
        "aggregate": {"covered": 49, "instructions": 100},
        "modules": {"m": {"covered": 49, "instructions": 100}},
    }}
    sample = {
        "total_covered": 48, "total_instructions": 100, "total_coverage": 0.48,
        "rows": [{"module": "m", "status": "ok", "coverage": 0.48,
                  "covered": 48, "instructions": 100}],
    }
    assert len(baseline_failures(config, sample)) == 2, "self-test failed: baseline drop not detected"
    # 同一比值用不同计数规模表示时不应误报（旧版 round 到 6 位会误判）。
    equal = {"total_covered": 5454545, "total_instructions": 10000000,
             "rows": [{"module": "m", "status": "ok", "covered": 5454545, "instructions": 10000000}]}
    exact = {"baseline": {
        "aggregate": {"covered": 1090909, "instructions": 2000000},
        "modules": {"m": {"covered": 1090909, "instructions": 2000000}},
    }}
    assert baseline_failures(exact, equal) == [], "self-test failed: false baseline regression"
    print("self-test OK")
    return 0


def main() -> int:
    if "--self-test" in sys.argv:
        return self_test()
    parser = argparse.ArgumentParser()
    parser.add_argument("--base", default="HEAD~1", help="git ref used as diff base")
    parser.add_argument("--update-baseline", action="store_true",
                        help="rewrite baseline from current reports (opt-in)")
    args = parser.parse_args()

    config = json.loads(CONFIG_PATH.read_text(encoding="utf-8"))
    # 更新基线只需要总量数据，不依赖 git 历史，避免本地浅克隆时无法操作。
    changed = {} if args.update_baseline else git_changed_lines(args.base)
    data = collect(config, changed)

    if args.update_baseline:
        from datetime import datetime, timezone
        data["measured_on"] = datetime.now(timezone.utc).isoformat()
        update_baseline(config, data)
        print(f"baseline updated: {CONFIG_PATH.relative_to(ROOT).as_posix()}")
        print_report(config, data, [])
        return 0

    failures: list[str] = []
    policy = config["total"]["policy"]
    minimum = config["total"]["minimum"]
    if policy == "absolute":
        if not judge_ratio(data["total_coverage"], minimum):
            failures.append(
                f"总量覆盖率 {data['total_coverage']:.4f} < 绝对阈值 {minimum:.4f}"
            )
    elif policy == "baseline":
        failures.extend(baseline_failures(config, data))
    else:
        failures.append(f"unknown total policy: {policy}")

    inc_minimum = config["increment"]["minimum"]
    if data["inc_coverage"] is not None and not judge_ratio(data["inc_coverage"], inc_minimum):
        failures.append(
            f"增量覆盖率 {data['inc_coverage']:.4f} < 阈值 {inc_minimum:.4f}"
        )
    if data["missing_instrumentation"]:
        failures.append(
            f"{len(data['missing_instrumentation'])} 个变更文件未出现在 JaCoCo 报告中"
        )

    print_report(config, data, failures)
    return 1 if failures else 0


if __name__ == "__main__":
    raise SystemExit(main())
