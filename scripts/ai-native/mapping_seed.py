#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""生成/刷新 spec/mapping/action-capability.json（契约动作 ⇄ 运行时能力码）。

设计原则：
- mappings 是**人工确认**的对应关系，脚本不会覆盖已有文件里的 mappings（除非 --force）。
- unimplemented_actions / unmapped_capabilities 是**机械声明**，随契约与运行时变化刷新。
- 规划态契约必须写明原因，否则 wave0_gate.py 的 G4 会判红。

用法：
  py scripts/ai-native/mapping_seed.py            # 保留已有 mappings，刷新声明列表
  py scripts/ai-native/mapping_seed.py --force    # 用脚本内置的初始映射覆盖
"""
from __future__ import annotations

import argparse
import glob
import io
import json
import os
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
CAPS = os.path.join(ROOT, "spec", "inventory", "capabilities.json")
OUT = os.path.join(ROOT, "spec", "mapping", "action-capability.json")

# 2026-12-24 人工确认：契约用 domain.object.verb，运行时用 domain.verb
INITIAL_MAPPINGS = {
    "collab.task.create": "task.create",
    "collab.task.assign": "task.assign",
    "collab.task.complete": "task.complete",
    "form.design.publish": "form.design.publish",
}

REASON_ORG_PLATFORM = ("规划态：运行时无对应能力（组织域仅 4 个只读能力、平台域无任何能力），"
                       "按 W0-01 增量补实现")
REASON_NOTICE = ("规划态：运行时 notice.send 语义为向指定员工发送站内通知(fe_oa_notice)，"
                 "与系统公告(system:notice:edit)不同，不可映射")
REASON_UNMAPPED = "运行时能力尚未纳入契约；按高频意图切片补契约（W0-01 / W0-07）"

NOTES = [
    "mappings 为人工确认的契约动作与运行时能力码对应关系；命名不同源：契约用 domain.object.verb，运行时用 domain.verb。",
    "unimplemented_actions 为已声明的规划态契约，不计入门禁红项，但必须写明原因。",
    "unmapped_capabilities 为已声明暂未纳入契约的运行时能力。",
    "task.create 保留 OaActionGateway 版本（OaTaskOkrCapabilities），OaBizCapabilities 的直写版本已删除。",
    "form.template.list 已拆为 org.form.template.list（form_design）与 project.form.template.list（fe_form_template）。",
]

SENTINELS = [
    {
        "code": "workflow.confirm",
        "note": "AI 工作流人工确认节点的哨兵 tool_code，不是能力码；AiApprovalAppService 特判，不走能力执行",
    }
]


def load_json(path):
    with io.open(path, "r", encoding="utf-8") as f:
        return json.load(f)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--force", action="store_true", help="用内置初始映射覆盖已有 mappings")
    args = ap.parse_args()

    caps = load_json(CAPS)["capabilities"]
    by_code = {}
    for c in caps:
        by_code.setdefault(c["code"], c)

    actions = [load_json(p)["action"] for p in sorted(glob.glob(os.path.join(ROOT, "spec", "actions", "*.json")))]

    mappings = dict(INITIAL_MAPPINGS)
    if os.path.exists(OUT) and not args.force:
        existing = load_json(OUT).get("mappings", [])
        if existing:
            mappings = {m["action"]: m["capability_code"] for m in existing}

    for action, code in mappings.items():
        if action not in actions:
            print("[mapping-seed] 映射指向不存在的契约动作：%s" % action)
            return 1
        if code not in by_code:
            print("[mapping-seed] 映射指向不存在的运行时能力码：%s -> %s" % (action, code))
            return 1

    unimplemented = []
    for action in actions:
        if action in mappings:
            continue
        reason = REASON_NOTICE if action == "notice.publish" else REASON_ORG_PLATFORM
        unimplemented.append({"action": action, "status": "planned", "reason": reason})

    used = set(mappings.values())
    unmapped = []
    for code in sorted(by_code):
        if code in used:
            continue
        c = by_code[code]
        unmapped.append({
            "code": code,
            "domain": c["domain"],
            "sideEffect": c["sideEffect"],
            "reason": REASON_UNMAPPED,
        })

    payload = {
        "generatedBy": "scripts/ai-native/mapping_seed.py",
        "decidedAt": "2026-12-24",
        "notes": NOTES,
        "sentinelToolCodes": SENTINELS,
        "mappings": [{"action": a, "capability_code": c} for a, c in sorted(mappings.items())],
        "unimplemented_actions": unimplemented,
        "unmapped_capabilities": unmapped,
    }

    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with io.open(OUT, "w", encoding="utf-8", newline="\n") as f:
        json.dump(payload, f, ensure_ascii=False, indent=2)
        f.write("\n")

    print("[mapping-seed] mappings=%d unimplemented=%d unmapped=%d -> %s"
          % (len(payload["mappings"]), len(unimplemented), len(unmapped),
             os.path.relpath(OUT, ROOT)))
    return 0


if __name__ == "__main__":
    sys.exit(main())
