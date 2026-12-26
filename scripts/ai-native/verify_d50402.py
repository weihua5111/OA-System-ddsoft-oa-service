#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D5-04-02 门禁：复用共用 E-A 真跑器，避免八卡各写一套伪证据。"""
from __future__ import annotations

from pathlib import Path

from verify_d5_common import verify_d5_task


def verify_d50402(root: Path) -> tuple[bool, str]:
    # 为什么统一委托：异常归因须真实调用 IndAnomalyDetector 对 432 行 ind_series_value 做确定性判定
    return verify_d5_task(root, "D5-04-02")
