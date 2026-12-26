#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""切片定义校验（v5.2 B.11 W0-07）。

为什么需要：切片卡是「哪些能力以什么风险等级、开到哪一级门」的唯一声明。如果里面写了
运行时不存在的能力码，或者某个能力漏了风险分级，后续 W0-08 端到端交付就会踩空。
本脚本把切片卡当作契约校验，而不是靠人读一遍。

校验项：
  1. 切片里列出的每个能力码，必须真实存在于运行时能力清单（capability_inventory）。
  2. 每个能力码必须有 riskMapping，且取值必须是 L0～L4。
  3. riskMapping 里不得出现切片未声明的能力码（防止幽灵映射）。
  4. 每个切片必须声明 targetGate（G0～G3）、evalSetSize、fallback、owner、dependsOn。
  5. L4 能力不得出现在 targetGate=G3 的切片里（L4 永久禁止 Agent 自动执行）。
  6. excludedSlices 里的能力码不得同时出现在任何切片中（本轮排除域不得被偷偷打开）。

退出码：0 = 全部通过；1 = 存在违规；--report-only 时恒 0。
"""
from __future__ import annotations

import argparse
import io
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "scripts" / "ai-native"))

import capability_inventory as ci  # noqa: E402

SLICES = ROOT / "spec" / "slices" / "slices.json"
VALID_RISK = {"L0", "L1", "L2", "L3", "L4"}
VALID_GATE = {"G0", "G1", "G2", "G3"}
REQUIRED_FIELDS = ("id", "name", "intents", "capabilities", "riskMapping",
                   "targetGate", "evalSetSize", "fallback", "dependsOn", "owner")


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--report-only", action="store_true")
    args = ap.parse_args()

    data = json.loads(io.open(str(SLICES), encoding="utf-8").read())
    caps, _ = ci.collect()
    known = {c["code"] for c in caps}

    problems: list[str] = []
    used: set[str] = set()

    for sl in data.get("slices", []):
        sid = sl.get("id") or "<无 id>"
        for field in REQUIRED_FIELDS:
            if field not in sl or sl[field] in (None, "", [], {}):
                problems.append("%s 缺少必填字段 %s" % (sid, field))

        declared = list(sl.get("capabilities") or [])
        mapping = sl.get("riskMapping") or {}
        gate = sl.get("targetGate")

        if gate not in VALID_GATE:
            problems.append("%s targetGate 非法：%r" % (sid, gate))

        for code in declared:
            used.add(code)
            if code not in known:
                problems.append("%s 声明了运行时不存在的能力码：%s" % (sid, code))
            risk = mapping.get(code)
            if risk is None:
                problems.append("%s 能力 %s 缺少风险分级" % (sid, code))
            elif risk not in VALID_RISK:
                problems.append("%s 能力 %s 风险分级非法：%r" % (sid, code, risk))
            elif risk == "L4" and gate == "G3":
                problems.append("%s 含 L4 能力 %s 却把 targetGate 定为 G3（L4 禁止 Agent 自动执行）"
                                % (sid, code))

        for code in mapping:
            if code not in declared:
                problems.append("%s riskMapping 出现未声明的能力码：%s" % (sid, code))

    for ex in data.get("excludedSlices", []):
        for code in ex.get("capabilities") or []:
            if code in used:
                problems.append("排除切片「%s」的能力 %s 同时出现在已定义切片中" % (ex.get("name"), code))

    # 切片能力是否已有动作契约映射（W0-01 合轨缺口）。
    # 只告警不判红：映射覆盖率的验收依赖 W0-05 冒烟，本轮无模型凭据。
    warnings: list[str] = []
    mapping_path = ROOT / "spec" / "mapping" / "action-capability.json"
    if mapping_path.exists():
        mapping = json.loads(io.open(str(mapping_path), encoding="utf-8").read())
        mapped_caps = {row.get("capability_code") for row in mapping.get("mappings", [])}
        declared_unmapped = {row.get("code") for row in mapping.get("unmapped_capabilities", [])}
        for code in sorted(used):
            if code in mapped_caps:
                continue
            if code in declared_unmapped:
                warnings.append("切片能力 %s 已声明为未映射（原因见 spec/mapping/action-capability.json "
                                "与 spec/reports/contract-mappability.md），切片端到端交付前需补契约"
                                % code)
            else:
                warnings.append("切片能力 %s 既无动作契约映射、也未在 unmapped_capabilities 中声明" % code)

    print("[slice-check] slices=%d runtimeCapabilities=%d problems=%d warnings=%d"
          % (len(data.get("slices", [])), len(known), len(problems), len(warnings)))
    for p in problems:
        print("  - %s" % p)
    for w in warnings:
        print("  WARN %s" % w)
    if not problems:
        for sl in data.get("slices", []):
            risks = sl.get("riskMapping") or {}
            dist = {}
            for r in risks.values():
                dist[r] = dist.get(r, 0) + 1
            print("  PASS %-3s %-12s gate=%s caps=%d risk=%s eval=%s"
                  % (sl.get("id"), sl.get("name"), sl.get("targetGate"),
                     len(sl.get("capabilities") or []),
                     ",".join("%s:%d" % (k, dist[k]) for k in sorted(dist)),
                     sl.get("evalSetSize")))

    if problems and not args.report_only:
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
