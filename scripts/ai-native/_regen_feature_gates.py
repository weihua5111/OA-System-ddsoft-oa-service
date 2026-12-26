#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""按当前真实产物与证据重算 33 条 FeatureRecord 的 N-01～N-16 门禁状态。

背景：8.1 门禁落地时按当时（部分为静态字面量）的 evidence 回填了 `gates`；随后
D3 证据被改为如实标注 `not-executed`，导致 spec_lint 判红——FeatureRecord 仍声明
`passed` 但支撑证据已不是 passed。这不是门禁误报，而是声明过期。

本脚本用 spec_lint.GateEvaluator（与 lint 同一套判定）重算每条记录的门禁状态并写回
registry.json，只改 `gates` 字段，不动 risk_tier 与其他字段；`adr` 字段（如有）保留。
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "scripts" / "ai-native"))

import spec_lint as sl  # noqa: E402

SPEC = ROOT / "spec"
REGISTRY = SPEC / "features" / "registry.json"


def main() -> int:
    gates_cfg = sl.load_gates_config(SPEC)
    entities = sl._load_entities(SPEC)
    evaluator = sl.GateEvaluator(SPEC, gates_cfg, entities, True)

    data = json.loads(REGISTRY.read_text(encoding="utf-8"))
    records = data if isinstance(data, list) else data.get("features", [])
    changed = 0
    for record in records:
        tier = record.get("risk_tier")
        if tier not in gates_cfg.get("riskTiers", {}):
            continue
        results = evaluator.evaluate(record, str(tier))
        old = record.get("gates") or {}
        new_gates = {}
        for gid, res in results.items():
            entry = {"status": res["status"]}
            if res.get("evidence"):
                entry["evidence"] = res["evidence"]
            if res.get("detail"):
                entry["note"] = res["detail"]
            prev = old.get(gid) or {}
            if prev.get("adr"):
                entry["adr"] = prev["adr"]
            new_gates[gid] = entry
        if new_gates != old:
            record["gates"] = new_gates
            changed += 1

    REGISTRY.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print("[regen-gates] 重算 %d 条 FeatureRecord 的门禁状态（改动 %d 条）" % (len(records), changed))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
