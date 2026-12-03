#!/usr/bin/env python3
"""Architecture debt ledger guard.

Rules:
  - Every @Disabled architecture test in flowengine-archtest must be registered
    in scripts/arch/arch-debt.json (by method name).
  - Every registered entry must still have a matching @Disabled test;
    a stale entry means the rule was silently dropped.
  - Entries past their due date fail the build (explicit延期 required: update due
    with a reason in git history).

Usage:
  python3 scripts/arch/check_arch_debt.py          # CI gate
  python3 scripts/arch/check_arch_debt.py --report # print markdown table
  python3 scripts/arch/check_arch_debt.py --self-test
"""

from __future__ import annotations

import json
import re
import sys
from datetime import date
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
LEDGER = ROOT / "scripts/arch/arch-debt.json"
ARCHTEST_DIR = ROOT / "flowengine-archtest/src/test/java/org/flowengine/arch"

METHOD_RE = re.compile(r"\bvoid\s+(\w+)\s*\(")


def load_ledger() -> list[dict]:
    return json.loads(LEDGER.read_text(encoding="utf-8"))["entries"]


def find_disabled_methods() -> set[str]:
    out: set[str] = set()
    if not ARCHTEST_DIR.exists():
        return out
    for path in ARCHTEST_DIR.glob("*.java"):
        lines = path.read_text(encoding="utf-8", errors="ignore").splitlines()
        for i, line in enumerate(lines):
            if not line.strip().startswith("@Disabled"):
                continue
            # Look ahead up to 8 lines for the test method name.
            window = "\n".join(lines[i : i + 8])
            m = METHOD_RE.search(window)
            if m:
                out.add(m.group(1))
    return out


def check(entries: list[dict], disabled: set[str], today: date) -> tuple[list[str], list[str], list[str]]:
    registered = {e["method"] for e in entries}
    unregistered = sorted(disabled - registered)
    # trend=cleared 的条目是已解除债务：规则已恢复启用，但保留条目与 0 基线，
    # 供 G7 增量门禁继续监控这两个模块，避免"解除后失去防反弹基线"。
    released = {e["method"] for e in entries if e.get("trend") == "cleared"}
    stale = sorted((registered - disabled) - released)
    overdue = []
    for e in entries:
        if e["method"] not in disabled:
            continue
        try:
            due = date.fromisoformat(e["due"])
        except ValueError:
            overdue.append(f"{e['id']} invalid due date: {e['due']}")
            continue
        if due < today:
            overdue.append(f"{e['id']} ({e['method']}) due {e['due']}, today {today.isoformat()}")
    return unregistered, stale, overdue


def violations_of(entry: dict) -> tuple[int | str, int | str]:
    """Return (registered count, remeasured count). New v2 schema uses explicit
    registered_violations / remeasured_imports; v1 had a single observed_violations."""
    registered = entry.get("registered_violations", entry.get("observed_violations", "n/a"))
    remeasured = entry.get("remeasured_imports", "—")
    return registered, remeasured


def report(entries: list[dict]) -> str:
    lines = [
        "# 架构债务登记册",
        "",
        "> 唯一事实来源：`scripts/arch/arch-debt.json`",
        "> 本文件由 `scripts/arch/check_arch_debt.py --report` 生成，勿手工编辑表格。",
        "",
        "## 说明",
        "",
        "每条被 `@Disabled` 的架构规则都必须在此登记，包含编号、实测违规数、解除条件、责任人与到期日。",
        "CI 在 verify 阶段执行到期检查：登记册中的条目若超过 due 仍未被移除，构建失败。",
        "",
        "**挂账不是免责。** 到期必须给出两种结果之一：规则恢复启用，或经显式审批延期（更新 due 并写明理由）。",
        "",
        "**复测口径**：登记违规是登记时架构测试统计的依赖边数（字节码级）；源码复测(import) 是 2026-12-03",
        "用 grep 统计的源码 import 行数。两者口径不同，不可直接相减；但 AD-005 / AD-006 的登记值与",
        "复测值使用同一口径（均为 import 行数）。",
        "",
        "**增量门禁**：G7 以 `remeasured_imports` 冻结源码 import 基线，新增即失败、下降只报告；",
        "统计口径不可复现的规则必须在登记册中显式标注 `growth_check_module: null`，不得静默跳过。",
        "已解除条目同样保留 0 基线，防止规则恢复后反向依赖反弹。",
        "",
    ]
    active = [e for e in entries if e.get("trend") != "cleared"]
    released = [e for e in entries if e.get("trend") == "cleared"]
    header = ("| ID | 规则方法 | 域 | 登记违规 | 源码复测(import) | 趋势 | 到期日 | 责任人 |",
              "| --- | --- | --- | --- | --- | --- | --- | --- |")
    lines.extend([f"## 当前挂账（{len(active)} 条）", "", *header])
    for e in active:
        registered, remeasured = violations_of(e)
        lines.append(
            f"| {e['id']} | `{e['method']}` | {e['domain']} | {registered} | {remeasured} "
            f"| {e.get('trend', '—')} | {e['due']} | {e['owner']} |"
        )
    released_header = ("| ID | 规则方法 | 域 | 登记违规 | 源码复测(import) | 趋势 | 解除日期 | 责任人 |",
                       "| --- | --- | --- | --- | --- | --- | --- | --- |")
    lines.extend(["", f"## 已解除并保留防反弹基线（{len(released)} 条）", "", *released_header])
    for e in released:
        registered, remeasured = violations_of(e)
        lines.append(
            f"| {e['id']} | `{e['method']}` | {e['domain']} | {registered} | {remeasured} "
            f"| {e.get('trend', '—')} | {e.get('released_on', '—')} | {e['owner']} |"
        )
    lines.extend([
        "",
        "## 治理原则",
        "",
        "1. **净增长为零**：整改期内违规数只减不增。AD-004 从 4919 升至 5574 属反例，必须纠正。",
        "2. **先易后难**：AD-005（28 → 18 → 0）、AD-006（25 → 15 → 0）已于 2026-12-03 经 P1→P2→P3 全部解除，ArchUnit 规则恢复启用。",
        "3. **到期不放水**：到期日只能显式延期并记录理由，不允许静默删除登记条目；解除条目保留 0 基线供 G7 监控。",
        "4. **新增即失败**：源码出现未登记的 `@Disabled` 架构规则，CI 立即失败。",
        "",
        "## 变更历史",
        "",
        "- 2026-12-03：建立登记册，从源码提取 6 条挂账规则（外部评价所称 14 条与实际不符，以源码为准）。",
        "- 2026-12-03：v2 增加源码复测字段。初次实测 AD-005 / AD-006 违规反弹；其余 4 条因统计口径不同不能直接比较。",
        "- 2026-12-03：P1（A 档 7 类）后 AD-005 28→18、AD-006 25→15；P2（B 档窄契约）+ P3（FeFileAuthShareService / CommunityService 专项）后两者均归零，ArchUnit 规则恢复启用，保留 0 基线进入 G7。",
    ])
    return "\n".join(lines)


def self_test() -> int:
    entries = [
        {"id": "T-1", "method": "rule_a", "domain": "x", "observed_violations": 1,
         "registered": "2026-01-01", "due": "2026-12-31", "owner": "t", "release_condition": "x"}
    ]
    unreg, stale, overdue = check(entries, {"rule_a", "rule_b"}, date(2026, 12, 3))
    assert unreg == ["rule_b"], unreg
    assert stale == [], stale
    assert overdue == [], overdue
    unreg, stale, overdue = check(entries, {"rule_a"}, date(2027, 1, 1))
    assert overdue, "self-test failed: overdue not detected"
    print("self-test OK")
    return 0


def main() -> int:
    if "--self-test" in sys.argv:
        return self_test()
    entries = load_ledger()
    if "--report" in sys.argv:
        print(report(entries))
        return 0
    disabled = find_disabled_methods()
    unregistered, stale, overdue = check(entries, disabled, date.today())
    print(
        f"disabled_rules={len(disabled)} registered={len(entries)} "
        f"unregistered={len(unregistered)} stale={len(stale)} overdue={len(overdue)}"
    )
    failed = False
    if unregistered:
        print("ERROR: @Disabled rules missing from ledger:", file=sys.stderr)
        for m in unregistered:
            print(f"  {m}", file=sys.stderr)
        failed = True
    if stale:
        print("ERROR: ledger entries no longer disabled (remove or re-enable rule):", file=sys.stderr)
        for m in stale:
            print(f"  {m}", file=sys.stderr)
        failed = True
    if overdue:
        print("ERROR: architecture debt past due:", file=sys.stderr)
        for item in overdue:
            print(f"  {item}", file=sys.stderr)
        failed = True
    return 1 if failed else 0


if __name__ == "__main__":
    raise SystemExit(main())
