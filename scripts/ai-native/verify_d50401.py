#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D5-04-01 门禁：复用共用 E-A 真跑器，避免八卡各写一套伪证据。"""
from __future__ import annotations

from pathlib import Path

from verify_d5_common import verify_d5_task


def verify_d50401(root: Path) -> tuple[bool, str]:
    # 为什么统一委托：指标口径治理声明 E2E/PERF，需要真实 DB 延迟采样与 8083 经典指标端点并发压测
    return verify_d5_task(root, "D5-04-01")
