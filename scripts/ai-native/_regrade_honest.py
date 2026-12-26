#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""按 v5.2 B.5 收敛「声明高于证据」的判级（只增补历史，不删字段）。

背景：25 个证据目录的 summary.json 写 `evidenceGrade=E-A`，同时又带 `overclaim` 字段
自述「无单测/无 surefire/无运行产物/评测为离线确定性路由」。按 B.5：
  E-A = 真实运行产生证据；E-B = 静态核对（未真实执行）；E-C = 编译 + 自述。
这些目录的产物是脚本写出的静态字面量，个别只有通用 GET 探活（真跑但不是该卡的验收
E2E/E-EVAL），因此不构成 E-A。

处置：统一降为 E-B（保留 overclaim 原文与历史字段，追加 regrade 记录说明依据与时间）。
不采用 E-C：这批目录确有静态核对与（部分）真实探活产物，高于「编译 + 自述」。

同时给 12 个 D2 目录追加 `baselineDims: ["EVAL"]`——它们的评测是真实 HTTP 契约断言，
按 W0-02 的 E-EVAL 真达标定义（真实模型 + 真实工具链路 + traceId 可回放）属基线，
不得作为 F-04 / F-06 / F-07 的通过依据。
"""
from __future__ import annotations

import datetime as dt
import io
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "scripts" / "ai-native"))

import evidence_grade as eg  # noqa: E402

EVIDENCE = ROOT / "evidence"

REASON = (
    "按 v5.2 B.5 复核：summary 自带 overclaim 记录，产物为脚本写出的静态字面量"
    "（部分仅有通用 GET 探活，真跑但不是该卡验收要求的 E2E/E-EVAL），"
    "不构成 E-A「真实运行产生证据」；降为 E-B「静态核对」。历史字段与 overclaim 原文保留。"
)
NEW_METHOD = (
    "静态核对（端点清单 / 委托关系 / 源码 Token）+ 真实 surefire 单测（若存在）+ "
    "通用 HTTP 探活；未执行该卡验收要求的真实 E2E / 真实模型 E-EVAL，故判 E-B"
)
D2_BASELINE_NOTE = (
    "e_eval.json 是对真实 HTTP 响应执行的 5 轮确定性契约/脱敏/稳定性断言，"
    "不是 W0-02 真达标定义的 E-EVAL（真实模型 + 真实工具链路 + traceId 可回放），"
    "按 GS-02 同等口径标为基线，不得作为 F-04 / F-06 / F-07 的通过依据。"
)
D2_DIRS = [
    "D2-01-01", "D2-02-01", "D2-03-01", "D2-04-01", "D2-05-01", "D2-05-02",
    "D2-06-01", "D2-07-01", "D2-08-01", "D2-09-01", "D2-10-01", "D2-10-02",
]


def regrade_overclaim() -> int:
    changed = 0
    now = dt.datetime.now().astimezone().isoformat(timespec="seconds")
    for task in sorted(eg.OVERCLAIM):
        sp = EVIDENCE / task / "summary.json"
        if not sp.exists():
            print("[regrade] 缺少 %s" % sp)
            continue
        data = json.loads(sp.read_text(encoding="utf-8"))
        prev_grade = data.get("evidenceGrade")
        if prev_grade == "E-B" and data.get("regrade"):
            continue
        data["regrade"] = {
            "at": now,
            "previousGrade": prev_grade,
            "newGrade": "E-B",
            "previousMethod": data.get("method"),
            "reason": REASON,
            "overclaimRetained": data.get("overclaim"),
        }
        data["evidenceGrade"] = "E-B"
        data["method"] = NEW_METHOD
        data["gradedBy"] = "证据复核（2026-12-25）：按 v5.2 B.5 由 E-A 收敛为 E-B"
        sp.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        changed += 1
        print("[regrade] %s %s -> E-B" % (task, prev_grade))
    return changed


def annotate_d2_baseline() -> int:
    changed = 0
    for task in D2_DIRS:
        sp = EVIDENCE / task / "summary.json"
        if not sp.exists():
            continue
        data = json.loads(sp.read_text(encoding="utf-8"))
        if data.get("baselineDims") == ["EVAL"]:
            continue
        data["baselineDims"] = ["EVAL"]
        data["baselineNote"] = D2_BASELINE_NOTE
        sp.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        changed += 1
    print("[regrade] D2 baselineDims 标注 %d 个目录" % changed)
    return changed


def main() -> int:
    n1 = regrade_overclaim()
    n2 = annotate_d2_baseline()
    print("[regrade] overclaim 降级 %d 个，D2 基线标注 %d 个" % (n1, n2))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
