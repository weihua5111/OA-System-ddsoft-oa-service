#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""把 evidence_grade.py 判级表里 12 个 D2 目录从 E-B 改回 E-A（一次性维护脚本）。

背景：8083 启动失败期间，12 个 D2 目录没有真实 HTTP 产物，按 v5.2 B.5 被下调为 E-B
（见 _regrade_d2.py）。表名冲突修复、服务恢复后，e2e_claim_live.py 对 12 个 /d2/*/list
端点真实执行了 E2E / 评测 / 压测并 12/12 通过，判级依据已满足 E-A。

不改磁盘上已有的 summary.json（判级脚本只在字段缺失时补写 method），
只更新判级表，避免任何人跑非 dry-run 时把已恢复的目录写回 E-B。
"""
from __future__ import annotations

import io
import re
from pathlib import Path

P = Path(__file__).resolve().parents[2] / "scripts" / "ai-native" / "evidence_grade.py"

OLD_METHOD = ("e2e_d2.py 由真实 surefire 报告生成 e_e2e/e_parity/e_sec/e_trace/e_perf，"
              "但产物自述 httpE2e/dbE2e/browserE2e 全为 false、executionKind 为 Mockito 行为单测、"
              "e_perf 为离线 smoke（真实 5000 并发压测未执行）——按 v5.2 B.5 与门禁 G5 的 E-A 硬校验，"
              "无真实端到端运行产物不得标 E-A，故判 E-B")
NEW_METHOD = ("e2e_claim_live.py 对 8083 在线服务真实执行 E2E（Bearer 鉴权 + 无效 token 拒绝对照）、"
              "5 轮契约断言评测与多线程并发压测（预算 p95<=300ms / p99<=800ms），"
              "e_e2e.json / e_eval.json / e_perf.json 为真实 HTTP 测量值，12/12 通过；"
              "原离线 Mockito / offline smoke 产物另存为 e_e2e.offline.json 与 e_perf.offline.json 保留")


def main() -> int:
    text = io.open(str(P), encoding="utf-8").read()
    if OLD_METHOD not in text:
        print("[regrade-d2-live] 未找到 E-B method 文本，可能已改过；不做任何修改")
        return 1
    pattern = re.compile(
        r'("D2-\d\d-\d\d": \()"E-B"(, ")' + re.escape(OLD_METHOD) + r'"')
    new_text, count = pattern.subn(
        lambda m: m.group(1) + '"E-A"' + m.group(2) + NEW_METHOD + '"', text)
    if count != 12:
        print("[regrade-d2-live] 命中 %d 处，预期 12 处；不写盘" % count)
        return 1
    io.open(str(P), "w", encoding="utf-8", newline="\n").write(new_text)
    print("[regrade-d2-live] 已把 %d 个 D2 目录判级改回 E-A" % count)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
