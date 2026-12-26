#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D5-01-01 门禁：复用共用 E-A 真跑器，避免八卡各写一套伪证据。"""
from __future__ import annotations

from pathlib import Path

from verify_d5_common import verify_d5_task


def verify_d50101(root: Path) -> tuple[bool, str]:
    # 为什么统一委托：本卡声明 E2E/EVAL/PERF，必须由真实领域服务+DB+8083 HTTP 产出 E-A，不能靠静态 token 核对
    return verify_d5_task(root, "D5-01-01")
