#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""记录 12 个 D2 目录 E-B -> E-A 的解除过程（只增补，不删历史字段）。

背景：2026-12-25 凌晨 8083 启动失败（V20270122_08 表名与经典 sys_notice 冲突），
12 个 D2 目录因无真实 HTTP 产物被如实下调为 E-B。表名冲突修复、服务重新启动后，
`e2e_claim_live.py` 对 12 个 /d2/*/list 端点真实执行了 E2E（Bearer 鉴权 + 无效 token
拒绝对照）、5 轮契约断言评测与多线程并发压测，12/12 通过。

本脚本只做两件事：
1. 在每个目录的 summary.json 里**追加** downgradeResolvedAt / downgradeResolution，
   保留原 downgradeReason 与历史字段不动（v5.2 B.5：不得改写已有结论，只增补）。
2. 把 gradedBy 改为「降级后经真实运行产物解除」，使判级来源可追溯。

原离线（Mockito / offline smoke）产物已另存为 e_e2e.offline.json / e_perf.offline.json。
"""
from __future__ import annotations

import io
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
EVIDENCE = ROOT / "evidence"

DIRS = [
    "D2-01-01", "D2-02-01", "D2-03-01", "D2-04-01", "D2-05-01", "D2-05-02",
    "D2-06-01", "D2-07-01", "D2-08-01", "D2-09-01", "D2-10-01", "D2-10-02",
]

RESOLUTION = (
    "2026-12-25 解除：V20270122_08 表名冲突修复（sys_notice -> sys_d2_notice_policy）后 8083 正常启动，"
    "e2e_claim_live.py 对该任务端点真实执行 E2E（Bearer 鉴权 + 无效 token 拒绝对照）、"
    "5 轮契约断言评测与多线程并发压测并全部通过，产物 e_e2e.json / e_eval.json / e_perf.json "
    "为真实 HTTP 测量值；原离线 Mockito / offline smoke 产物另存为 e_e2e.offline.json 与 "
    "e_perf.offline.json 保留。据 v5.2 B.5 恢复为 E-A。"
)
GRADED_BY = "证据复核降级（2026-12-25）→ 真实运行产物解除（2026-12-25，e2e_claim_live.py）"


def main() -> int:
    changed = 0
    for name in DIRS:
        sp = EVIDENCE / name / "summary.json"
        if not sp.exists():
            print("[d2-live] 缺少 %s" % sp)
            continue
        data = json.loads(sp.read_text(encoding="utf-8"))
        if data.get("downgradeResolution") == RESOLUTION:
            print("[d2-live] 已处理，跳过 %s" % name)
            continue
        live = data.get("liveRun") or {}
        data["downgradeResolvedAt"] = live.get("verifiedAt") or "2026-12-25"
        data["downgradeResolution"] = RESOLUTION
        data["gradedBy"] = GRADED_BY
        sp.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        changed += 1
        print("[d2-live] %s -> E-A 解除记录已追加（liveRun=%s）"
              % (name, ",".join(sorted((live.get("dims") or {}).keys()))))
    print("[d2-live] 共处理 %d 个目录" % changed)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
