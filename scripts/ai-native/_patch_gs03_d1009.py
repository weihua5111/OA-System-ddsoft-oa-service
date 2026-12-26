#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""GS-03 / D10-09-01：修正判级描述并记录卡片级未达成项（只增补，不删历史字段）。"""
from __future__ import annotations

import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
EV = ROOT / "evidence"

GS03_METHOD = ("verify.py 真实执行 spec-lint + coverage + generator-smoke（临时目录 3 个 fixture "
               "共 30 文件，lint 通过），运行记录见 e_verify.json；未在真实业务模块落地新特性生成")
GS03_GAPS = [
    "卡片验收要求「至少 3 个模块实际使用」，当前只有临时目录 fixture，无真实模块落地证据",
    "new_feature.py 未按 8.1 的 N-01～N-16 与风险分层校验（由 8.1 门禁任务处理）",
]

D1009_METHOD = ("verify.py 真实执行 spec-lint + half-done 自测与干净门禁（e_verify.json），"
                "并由 _probe_d1009_entry.py 对 8083 实测：已完成入口带 Bearer 200/code=200、"
                "匿名 401、未完成入口 404")


def patch(task: str, method: str, gaps: list[str] | None = None) -> None:
    sp = EV / task / "summary.json"
    data = json.loads(sp.read_text(encoding="utf-8"))
    data["method"] = method
    if gaps is not None:
        data["cardGaps"] = gaps
    sp.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print("[patch] %s method 已更新%s" % (task, "，cardGaps 已记录" if gaps else ""))


def main() -> int:
    patch("GS-03", GS03_METHOD, GS03_GAPS)
    patch("D10-09-01", D1009_METHOD)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
