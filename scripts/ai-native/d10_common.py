# SPDX-License-Identifier: GPL-3.0-only
"""D10 工程门禁共用工具：证据落盘、命令执行与制品摘要。"""
from __future__ import annotations

import argparse
import hashlib
import json
import subprocess
import sys
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

from common import dump_json, repo_root, run_git


def now_iso() -> str:
    return datetime.now(timezone.utc).isoformat(timespec="seconds")


def write_evidence(task: str, check: str, payload: dict[str, Any], status: str | None = None) -> dict[str, Any]:
    derived = status or payload.get("status")
    if derived is None:
        derived = "passed" if payload.get("ok", True) else "failed"
    data = {
        "task": task,
        "check": check,
        "status": derived,
        "checkedAt": now_iso(),
        **payload,
    }
    dump_json(repo_root() / "evidence" / task / f"{check}.json", data)
    return data


def run_cmd(args: list[str], cwd: Path | None = None, timeout: int = 300,
            env: dict[str, str] | None = None) -> tuple[int, str, str]:
    proc = subprocess.run(
        args,
        cwd=str(cwd or repo_root()),
        env=env,
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        timeout=timeout,
    )
    return proc.returncode, (proc.stdout or "").strip(), (proc.stderr or "").strip()


def run_py(script: str, *args: str, timeout: int = 300) -> tuple[int, str, str]:
    return run_cmd([sys.executable, script, *args], timeout=timeout)


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as fh:
        for chunk in iter(lambda: fh.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()


def git_head(root: Path | None = None) -> str:
    return run_git(["rev-parse", "HEAD"], root or repo_root())


def save_gate_evidence(task: str, checks: dict[str, Any], write: bool = False) -> int:
    """统一落盘并汇总 D10 门禁结果，返回退出码。"""
    if write:
        for name, payload in checks.items():
            write_evidence(task, name, payload)
    return 0 if all(v.get("ok") for v in checks.values()) else 1


def gate_main(task: str, checks: dict[str, Any], extra: dict[str, Any] | None = None) -> int:
    """D10 门禁脚本统一 CLI 入口：落盘证据并输出各检查项的布尔结果。"""
    parser = argparse.ArgumentParser()
    parser.add_argument("--write", action="store_true")
    args = parser.parse_args()
    rc = save_gate_evidence(task, checks, args.write)
    output = {k: v["ok"] for k, v in checks.items()}
    output.update(extra or {})
    print(json.dumps(output, ensure_ascii=False))
    return rc


def parse_yaml_steps(text: str) -> list[str]:
    """提取工作流中的 step name（不依赖 PyYAML，CI 与本地环境一致）。"""
    return [line.strip()[len("- name:"):].strip()
            for line in text.splitlines()
            if line.startswith("      - name:")]
