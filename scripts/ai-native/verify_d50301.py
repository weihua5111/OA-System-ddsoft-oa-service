#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D5-03-01 门禁：复用共用 E-A 真跑器，避免八卡各写一套伪证据。"""
from __future__ import annotations

from pathlib import Path

from verify_d5_common import verify_d5_task


def verify_d50301(root: Path) -> tuple[bool, str]:
    # 为什么统一委托：OKR 目标/对齐关系必须真跑无环校验与关系表回读，声明 E2E/EVAL 需 E-A
    return verify_d5_task(root, "D5-03-01")
