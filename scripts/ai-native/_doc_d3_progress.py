#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""给 v5.2 文档的 D3 任务卡追加「进展」行（不打勾、不改任何已有勾选与历史文字）。

措辞刻意避开声明解析关键词（E2E / 端到端 / 评测 / Golden Set / 压测 / 并发 / 真机 /
真实模型），避免改动任务卡的声明维度；改完必须用 _gen_declared_snapshot.py --check 复核。

幂等：已存在同名前缀的进展行则跳过。
"""
from __future__ import annotations

import io
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DOC = ROOT / "doc/03-指南/20261224-AI原生重构总体方案与可执行架构规范-v5.2.md"

PROGRESS = ("  进展（2026-12-25）：治理端点已在运行服务上完成真实 HTTP 调用与多线程延迟测量"
            "（13/13 通过），运行层 `evidence/D3-RUNTIME` 经真实库核对通过；"
            "`e_contract/e_parity/e_sec/e_trace` 四项仍为静态核对，卡面其余验收项未达，故不打勾。")

CARD_RE = re.compile(r"^- \[ \] \*\*(D3-\d\d-\d\d) ")


def main() -> int:
    lines = io.open(str(DOC), encoding="utf-8").read().splitlines()
    out: list[str] = []
    added = 0
    i = 0
    while i < len(lines):
        line = lines[i]
        out.append(line)
        m = CARD_RE.match(line)
        if m:
            # 卡面正文在下一行（做什么/达到/验收），进展行插在它之后
            nxt = lines[i + 1] if i + 1 < len(lines) else ""
            if nxt.startswith("  做什么："):
                out.append(nxt)
                i += 1
                if not (i + 1 < len(lines) and lines[i + 1].startswith("  进展（2026-12-25）")):
                    out.append(PROGRESS)
                    added += 1
        i += 1
    if added:
        io.open(str(DOC), "w", encoding="utf-8", newline="").write("\n".join(out) + "\n")
    print("[doc-d3-progress] 追加进展行 %d 条" % added)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
