#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D5-02-01 门禁：复用共用 E-A 真跑器，避免八卡各写一套伪证据。"""
from __future__ import annotations

from pathlib import Path

from verify_d5_common import verify_d5_task


def verify_d50201(root: Path) -> tuple[bool, str]:
    # 为什么统一委托：L3 任务验收写 collab_task_acceptance 且需幂等/权限/Outbox 真跑证据
    return verify_d5_task(root, "D5-02-01")
