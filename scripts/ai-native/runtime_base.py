#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""被测运行实例地址解析（20261227-chenweihua）。

约定：验证脚本禁止在源码中写死 IP 与端口；被测后端地址只从命令行 --base
或环境变量 OA_AI_BASE 读取，未提供时直接失败并给出提示。
写入 evidence 的 base 字段只记录占位符，不落具体地址。
"""
from __future__ import annotations

import os
from urllib.parse import urlparse

ENV_NAME = "OA_AI_BASE"
EVIDENCE_BASE_LABEL = "<OA_AI_BASE>"


def resolve_base(cli_base: str | None = None) -> str:
    """按 --base > 环境变量 OA_AI_BASE 的顺序解析被测后端地址（去掉末尾斜杠）。"""
    raw = (cli_base or os.environ.get(ENV_NAME) or "").strip().rstrip("/")
    if not raw:
        raise SystemExit(
            f"未指定被测后端地址：请设置环境变量 {ENV_NAME} 或传 --base（形如 http://<host>:<port>）。"
        )
    parsed = urlparse(raw)
    if parsed.scheme not in ("http", "https") or not parsed.netloc:
        raise SystemExit(f"{ENV_NAME} 需为 http(s)://<host>[:<port>] 形式，当前值：{raw!r}")
    return raw