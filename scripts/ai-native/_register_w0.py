#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""登记已完成的 W0 卡：补判级字段 + 写入 spec/tasks/completed.json。

W0-02 / W0-06 / W0-10 的 verify profile 已真实跑通（evidence/W0-*/summary.json + e_verify.json）。
按 v5.2 B.5 判级：
  W0-02 —— 真实执行全量证据目录判级核查 + claim-check 违规 0 → E-A
  W0-06 —— 文档回写命中数与 ADR 存在性核对（静态核对）→ E-B
  W0-10 —— CI 配置与门禁源码 Token 核对（静态核对）→ E-B
"""
from __future__ import annotations

import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
EVIDENCE = ROOT / "evidence"
COMPLETED = ROOT / "spec" / "tasks" / "completed.json"

CARDS = {
    "W0-02": ("E-A",
              "verify_w0.verify_w002 真实遍历 86 个证据目录核对 evidenceGrade+method、"
              "GS-02 基线标注与 claim-check 违规数；运行记录 e_verify.json"),
    "W0-06": ("E-B",
              "verify_w0.verify_w006 静态核对：D1 卡复用判定回写命中数 >= 25、B.3.1 判定表在位、"
              "ADR-006 记录 W0-06 结论；未做运行时验证，故判 E-B"),
    "W0-10": ("E-B",
              "verify_w0.verify_w010 静态核对：CI workflow 含 wave0_gate/evidence_claim_check/eval_gate、"
              "G5 含 E-A 硬校验与 overclaim 阻断、ADR-006 记录 E-C 复核；未在远端 CI 实跑，故判 E-B"),
}


def main() -> int:
    for task, (grade, method) in CARDS.items():
        sp = EVIDENCE / task / "summary.json"
        data = json.loads(sp.read_text(encoding="utf-8"))
        data["evidenceGrade"] = grade
        data["method"] = method
        data["evidenceConfidence"] = "high"
        data["gradedBy"] = "W0 profile 首次落证据（2026-12-25）"
        sp.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        print("[w0-register] %s -> %s" % (task, grade))

    completed = json.loads(COMPLETED.read_text(encoding="utf-8"))
    if not isinstance(completed, list):
        raise SystemExit("completed.json 不是数组，放弃修改")
    added = []
    for task in CARDS:
        if task not in completed:
            completed.append(task)
            added.append(task)
    if added:
        COMPLETED.write_text(json.dumps(completed, ensure_ascii=False, indent=2) + "\n",
                             encoding="utf-8")
    print("[w0-register] completed.json 新增 %d 项：%s（现共 %d 项）"
          % (len(added), ", ".join(added) or "无", len(completed)))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
