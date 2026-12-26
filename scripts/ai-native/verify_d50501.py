#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D5-05-01 门禁：复用共用 E-A 真跑器，避免八卡各写一套伪证据。"""
from __future__ import annotations

from pathlib import Path

from verify_d5_common import verify_d5_task


def verify_d50501(root: Path) -> tuple[bool, str]:
    # 为什么统一委托：经营日报/汇总/订阅必须回读真实 pm_daily_snapshot 与 ind_subscription，声明 E2E/EVAL 需 E-A
    return verify_d5_task(root, "D5-05-01")
