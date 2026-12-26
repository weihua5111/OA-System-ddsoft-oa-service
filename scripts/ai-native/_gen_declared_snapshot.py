#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""从 v5.2 文档重新生成 spec/tasks/declared-evidence.json（声明快照）。

快照必须与文档用**同一个解析器**生成，否则 CI（拿不到 doc/03-指南，該目录已脱离 git）
会与本地判定漂移。这里直接复用 evidence_claim_check.parse_task_cards。

用法：
  py scripts/ai-native/_gen_declared_snapshot.py            # 写盘
  py scripts/ai-native/_gen_declared_snapshot.py --check    # 只比对，不写盘
"""
from __future__ import annotations

import argparse
import datetime as dt
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "scripts" / "ai-native"))

import evidence_claim_check as ecc  # noqa: E402

SNAPSHOT = ROOT / "spec" / "tasks" / "declared-evidence.json"


def build() -> dict:
    doc = ecc.find_v52_doc()
    if doc is None or not doc.exists():
        raise SystemExit("找不到 v5.2 文档，无法生成声明快照")
    cards = ecc.parse_task_cards(doc)
    if not cards:
        raise SystemExit("从 %s 未解析出任何任务卡声明" % doc)
    tasks = {name: {"declared": sorted(entry["declared"]), "checked": bool(entry["checked"])}
             for name, entry in sorted(cards.items())}
    return {
        "schemaVersion": 1,
        "generatedBy": "scripts/ai-native/_gen_declared_snapshot.py",
        "generatedAt": dt.datetime.now().astimezone().isoformat(timespec="seconds"),
        "source": str(doc.relative_to(ROOT)).replace("\\", "/"),
        "note": "由 evidence_claim_check.parse_task_cards 同一解析器生成；CI 只读本快照。",
        "tasks": tasks,
    }


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true", help="只比对快照与文档，不写盘")
    args = ap.parse_args()

    fresh = build()
    if args.check:
        if not SNAPSHOT.exists():
            print("[declared-snapshot] 快照不存在")
            return 1
        old = json.loads(SNAPSHOT.read_text(encoding="utf-8"))
        diff = []
        for name in sorted(set(old.get("tasks", {})) | set(fresh["tasks"])):
            a = old.get("tasks", {}).get(name)
            b = fresh["tasks"].get(name)
            if a != b:
                diff.append((name, a, b))
        print("[declared-snapshot] tasks=%d diff=%d" % (len(fresh["tasks"]), len(diff)))
        for name, a, b in diff[:20]:
            print("  %-14s 快照=%s 文档=%s" % (name, a, b))
        return 1 if diff else 0

    SNAPSHOT.parent.mkdir(parents=True, exist_ok=True)
    SNAPSHOT.write_text(json.dumps(fresh, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print("[declared-snapshot] 已写入 %s（tasks=%d）"
          % (SNAPSHOT.relative_to(ROOT), len(fresh["tasks"])))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
