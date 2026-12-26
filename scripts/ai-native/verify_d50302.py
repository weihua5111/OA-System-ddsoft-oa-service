#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D5-03-02 门禁：复用共用 E-A 真跑器，避免八卡各写一套伪证据。"""
from __future__ import annotations

from pathlib import Path

from verify_d5_common import verify_d5_task


def verify_d50302(root: Path) -> tuple[bool, str]:
    # 为什么统一委托：L3 评分定稿必须验证人工确认口径、幂等与真实 fe_okr_score 回读
    return verify_d5_task(root, "D5-03-02")
