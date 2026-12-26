#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""把 evidence_grade.py 判级表里 12 个 D2 目录从 E-A 改为 E-B（一次性维护脚本）。

背景：这些目录的产物自述 httpE2e/dbE2e/browserE2e 全为 false、executionKind 为 Mockito
行为单测、e_perf 为离线 smoke；门禁 G5 的 E-A 硬校验已因此判红。按 v5.2 B.5 口径，
没有真实端到端运行产物不得标 E-A。若不改判级表，任何人执行不带 --dry-run 的
evidence_grade.py 都会把 12 个目录写回 E-A 并让 G5 再次变红。
"""
from __future__ import annotations

import io
import re
from pathlib import Path

P = Path(__file__).resolve().parents[2] / "scripts" / "ai-native" / "evidence_grade.py"

OLD_METHOD = ("e2e_d2.py 由真实 surefire 报告生成 e_e2e/e_parity/e_sec/e_trace/e_perf"
              "（真双轨 6 项行为单测、委派/真实权限码/租户/Outbox 核对、离线性能 smoke），"
              "明确标注非 HTTP/DB E2E、非 5000 并发压测")
NEW_METHOD = ("e2e_d2.py 由真实 surefire 报告生成 e_e2e/e_parity/e_sec/e_trace/e_perf，"
              "但产物自述 httpE2e/dbE2e/browserE2e 全为 false、executionKind 为 Mockito 行为单测、"
              "e_perf 为离线 smoke（真实 5000 并发压测未执行）——按 v5.2 B.5 与门禁 G5 的 E-A 硬校验，"
              "无真实端到端运行产物不得标 E-A，故判 E-B")


def main() -> int:
    text = io.open(str(P), encoding="utf-8").read()
    if OLD_METHOD not in text:
        print("[regrade-d2] 未找到目标 method 文本，可能已改过；不做任何修改")
        return 1
    pattern = re.compile(
        r'("D2-\d\d-\d\d": \()"E-A"(, ")' + re.escape(OLD_METHOD) + r'"')
    new_text, count = pattern.subn(
        lambda m: m.group(1) + '"E-B"' + m.group(2) + NEW_METHOD + '"', text)
    if count != 12:
        print("[regrade-d2] 命中 %d 处，预期 12 处；不写盘" % count)
        return 1
    io.open(str(P), "w", encoding="utf-8", newline="\n").write(new_text)
    print("[regrade-d2] 已把 %d 个 D2 目录判级改为 E-B" % count)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
