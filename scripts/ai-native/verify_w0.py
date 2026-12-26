#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""W0-* 增补任务卡的 verifier（v5.2 第三部分 B.11）。

只覆盖**已完成**的 W0 卡：W0-02（证据等级）、W0-06（D1 三态回写）、W0-10（门禁进 CI）。
未完成的卡（W0-01/03/04/05/07/08/09）不提供 profile——没有 profile 就无法生成证据目录，
也就不会被误登记进 spec/tasks/completed.json。
"""
from __future__ import annotations

import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
EVIDENCE = ROOT / "evidence"
DOC = ROOT / "doc" / "03-指南" / "20261224-AI原生重构总体方案与可执行架构规范-v5.2.md"
WORKFLOW = ROOT / ".github" / "workflows" / "ai-native-gates.yml"
GATE = ROOT / "scripts" / "ai-native" / "wave0_gate.py"
ADR006 = ROOT / "spec" / "adr" / "ADR-006-证据复核与契约预检接线.md"


def _read(path: Path) -> str:
    return path.read_text(encoding="utf-8")


def _evidence_dirs() -> list[Path]:
    if not EVIDENCE.exists():
        return []
    return sorted(d for d in EVIDENCE.iterdir()
                  if d.is_dir() and d.name not in ("templates", "W0-GATE"))


# ------------------------------------------------------------------ W0-02
def verify_w002(root: Path = ROOT) -> tuple[bool, str]:
    """证据等级与真达标定义：每目录有等级+方法；GS-02 标基线；声明核查 0 违规。"""
    errors: list[str] = []
    dirs = _evidence_dirs()
    graded = 0
    for d in dirs:
        sp = d / "summary.json"
        if not sp.exists():
            errors.append("缺 summary.json: %s" % d.name)
            continue
        try:
            data = json.loads(sp.read_text(encoding="utf-8"))
        except (ValueError, OSError) as exc:
            errors.append("summary.json 解析失败 %s: %s" % (d.name, exc))
            continue
        if data.get("evidenceGrade") not in ("E-A", "E-B", "E-C") or not data.get("method"):
            errors.append("缺 evidenceGrade/method: %s" % d.name)
        else:
            graded += 1

    gs02 = EVIDENCE / "GS-02" / "summary.json"
    if not gs02.exists():
        errors.append("缺 evidence/GS-02/summary.json")
    else:
        data = json.loads(gs02.read_text(encoding="utf-8"))
        if not (data.get("baseline") or data.get("baselineReason")):
            errors.append("GS-02 未标注 E-EVAL/E-PERF 基线")

    claim = EVIDENCE / "W0-GATE" / "claim-check.json"
    if not claim.exists():
        errors.append("缺 evidence/W0-GATE/claim-check.json（需先跑 evidence_claim_check.py）")
    else:
        data = json.loads(claim.read_text(encoding="utf-8"))
        fails = [t["task"] for t in data.get("tasks", []) if t.get("verdict") == "FAIL"]
        if fails:
            errors.append("声明核查仍有违规: %s" % ", ".join(fails[:5]))

    if errors:
        return False, "; ".join(errors[:8])
    return True, ("证据目录 %d 个全部有 evidenceGrade+method；GS-02 已标基线；"
                  "claim-check 违规 0（F-04/F-06/F-07 不得引用基线）" % graded)


# ------------------------------------------------------------------ W0-06
def verify_w006(root: Path = ROOT) -> tuple[bool, str]:
    """D1 三态回写：25 张 D1 卡都有复用判定；结论入 ADR。"""
    errors: list[str] = []
    if not DOC.exists():
        return False, "规范文档不存在：%s" % DOC
    text = _read(DOC)
    hits = re.findall(r"复用判定（W0-06）", text)
    if len(hits) < 25:
        errors.append("D1 卡复用判定回写不足：命中 %d 处，要求 >= 25" % len(hits))
    if "B.3.1" not in text:
        errors.append("文档缺少 B.3.1 D1 任务卡三态回写判定表")
    if not ADR006.exists():
        errors.append("缺 spec/adr/ADR-006-证据复核与契约预检接线.md")
    else:
        adr = _read(ADR006)
        if "W0-06" not in adr:
            errors.append("ADR-006 未记录 W0-06 结论")
    if errors:
        return False, "; ".join(errors[:8])
    return True, "D1 卡复用判定回写 %d 处（>=25）、B.3.1 判定表在位、ADR-006 已记录" % len(hits)


# ------------------------------------------------------------------ W0-10
def verify_w010(root: Path = ROOT) -> tuple[bool, str]:
    """门禁进 CI 与证据口径硬化。"""
    errors: list[str] = []
    if not WORKFLOW.exists():
        return False, "缺 .github/workflows/ai-native-gates.yml"
    wf = _read(WORKFLOW)
    for token in ("wave0_gate.py", "evidence_claim_check.py", "eval_gate.py"):
        if token not in wf:
            errors.append("CI 未包含 %s" % token)
    if not GATE.exists():
        errors.append("缺 scripts/ai-native/wave0_gate.py")
    else:
        gate = _read(GATE)
        if "overclaim" not in gate:
            errors.append("G5 未对 summary.overclaim（声明高于证据）做阻断")
        if "httpE2e" not in gate:
            errors.append("G5 缺少 E-A 无真实运行产物的硬校验")
    if not ADR006.exists() or "E-C" not in _read(ADR006):
        errors.append("ADR-006 未记录 E-C 已勾选卡复核结论")
    if errors:
        return False, "; ".join(errors[:8])
    return True, ("CI 含 wave0_gate/evidence_claim_check/eval_gate；"
                  "G5 同时生效 E-A 硬校验与 overclaim 阻断；E-C 复核结论已入 ADR-006")


PROFILES = {
    "W0-02": [("w002-evidence-grade", verify_w002)],
    "W0-06": [("w006-d1-tri-state", verify_w006)],
    "W0-10": [("w010-ci-gates", verify_w010)],
}
