#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""W0-03：校验 Makefile 每个目标都有 Windows 等价 .cmd，且调用同一脚本、同一参数口径。

背景：本机没有 GNU make（`make` 不在 PATH），无法直接执行 `make <target>` 来证明
「make 与 .cmd 结果一致」。本脚本用两条独立证据把这件事收敛到可判定：

1. 静态对账（--report-only 也跑）：解析 Makefile 的目标与配方，提取
   `$(PYTHON) <script> <args>`；再解析 scripts/ai-native/<target>.cmd 实际调用的
   脚本与参数，逐目标比对脚本名、参数转发方式与「必填参数守卫」。
2. 运行对账（--run）：真实执行每个 .cmd 并记录退出码，把结果写入
   evidence/W0-03/。`make` 侧无法执行的事实如实记录在 blocked 字段里。

判定口径：
- 缺 .cmd、脚本不一致、参数不转发、守卫缺失 => RED
- 全部一致且（--run 时）运行退出码符合预期 => PASS
"""
from __future__ import annotations

import argparse
import datetime as dt
import json
import re
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SCRIPTS = ROOT / "scripts" / "ai-native"
MAKEFILE = ROOT / "Makefile"
EVIDENCE = ROOT / "evidence" / "W0-03"
REPORT_DIR = ROOT / "spec" / "reports"

TARGET_RE = re.compile(r"^([A-Za-z0-9_][A-Za-z0-9_.-]*):(?!=)")
PY_CALL_RE = re.compile(r"\$\(PYTHON\)\s+(?:-m\s+(\S+))?(\S+)?(.*)$")
PY_FILE_RE = re.compile(r'([A-Za-z0-9_.-]+\.py)')

# 运行对账时给需要参数的 .cmd 提供的实参；new-feature 只验证守卫（无参应退出 1）
RUN_ARGS = {
    "verify": ["D2-07-01"],
    "new-feature": [],
}
EXPECT_NONZERO_GUARD = {"new-feature"}


def parse_makefile() -> dict[str, dict]:
    targets: dict[str, dict] = {}
    current = None
    for raw in MAKEFILE.read_text(encoding="utf-8").splitlines():
        m = TARGET_RE.match(raw)
        if m:
            current = m.group(1)
            targets[current] = {"recipe": [], "guards": []}
            continue
        if current is None:
            continue
        if raw.startswith("\t"):
            line = raw.strip()
            targets[current]["recipe"].append(line)
            if line.startswith("@test -n") or "is required" in line:
                targets[current]["guards"].append(line)
        elif raw.strip() == "":
            current = None
    out: dict[str, dict] = {}
    for name, info in targets.items():
        module, script, args = None, None, ""
        for line in info["recipe"]:
            pm = PY_CALL_RE.search(line)
            if pm:
                module = pm.group(1)
                script = pm.group(2)
                args = (pm.group(3) or "").strip()
                break
        out[name] = {
            "module": module,
            "script": script,
            "args": args,
            "guards": info["guards"],
            "recipe": info["recipe"],
        }
    return out


def parse_cmd(target: str) -> dict:
    path = SCRIPTS / f"{target}.cmd"
    if not path.exists():
        return {"exists": False}
    text = path.read_text(encoding="utf-8", errors="ignore")
    # 去掉 %~dp0 / !SCRIPT_DIR! 前缀后再取脚本名，否则会把 dp0coverage.py 误当成脚本
    cleaned = text.replace("%~dp0", "").replace("!SCRIPT_DIR!", "").replace('"', " ")
    py_files = PY_FILE_RE.findall(cleaned)
    script = py_files[0] if py_files else None
    module = "unittest" if "-m unittest" in text else None
    return {
        "exists": True,
        "path": str(path.relative_to(ROOT)).replace("\\", "/"),
        "script": script,
        "module": module,
        "forwardsArgs": "%*" in text,
        "hasTaskArg": "--task" in text,
        "hasGuard": 'if "%~1"==""' in text,
        "text": text,
    }


def compare(target: str, mk: dict, cmd: dict) -> list[str]:
    problems: list[str] = []
    if not cmd.get("exists"):
        return ["缺少 Windows 等价入口 scripts/ai-native/%s.cmd" % target]
    text = cmd.get("text") or ""
    if mk.get("module"):
        if cmd.get("module") != mk["module"]:
            problems.append("模块调用不一致：Makefile=-m %s，cmd=%s" % (mk["module"], cmd.get("module")))
    elif mk.get("script"):
        mk_script = mk["script"].split("/")[-1]
        if cmd.get("script") != mk_script:
            problems.append("脚本不一致：Makefile=%s，cmd=%s" % (mk_script, cmd.get("script")))
    else:
        problems.append("Makefile 目标未解析出 $(PYTHON) 调用")

    mk_args = mk.get("args") or ""
    if "$(" in mk_args:
        # Makefile 侧用变量传参（$(TASK) / $(ARGS)），.cmd 必须能转发或显式带 --task
        if not (cmd.get("forwardsArgs") or cmd.get("hasTaskArg")):
            problems.append("Makefile 传参 %r，但 .cmd 未转发参数" % mk_args)
    elif mk_args:
        # 固定参数：要求关键 token 都出现在 .cmd 里（路径前缀写法允许不同）
        raw_tokens = [t for t in re.split(r"\s+", mk_args) if t]
        tokens: list[str] = []
        skip_next = False
        for tok in raw_tokens:
            if skip_next:
                skip_next = False
                continue
            if tok == "-s":          # -s 的取值是目录，.cmd 允许用 %~dp0tests 等价写法
                skip_next = True
                continue
            tokens.append(tok)
        missing = [t for t in tokens if t.strip('"') not in text]
        if missing:
            problems.append("Makefile 固定参数未在 .cmd 中出现：%s" % " ".join(missing))
    if mk.get("guards") and not cmd.get("hasGuard"):
        problems.append("Makefile 有必填参数守卫，.cmd 缺失等价守卫")
    return problems


def run_cmd(target: str) -> dict:
    path = SCRIPTS / f"{target}.cmd"
    args = RUN_ARGS.get(target, [])
    cmd = ["cmd", "/c", str(path)] + args
    proc = subprocess.run(cmd, cwd=str(ROOT), capture_output=True, text=True,
                          encoding="utf-8", errors="replace")
    expect_nonzero = target in EXPECT_NONZERO_GUARD
    ok = (proc.returncode != 0) if expect_nonzero else (proc.returncode == 0)
    tail = (proc.stdout or "").strip().splitlines()[-5:]
    return {
        "target": target,
        "command": " ".join(["cmd", "/c", str(path.relative_to(ROOT)).replace("\\", "/")] + args),
        "exitCode": proc.returncode,
        "expectedNonZeroGuard": expect_nonzero,
        "ok": ok,
        "stdoutTail": tail,
        "stderrTail": (proc.stderr or "").strip().splitlines()[-3:],
    }


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--run", action="store_true", help="真实执行每个 .cmd 并记录退出码")
    ap.add_argument("--report-only", action="store_true", help="只出报告，恒退出 0")
    args = ap.parse_args()

    targets = parse_makefile()
    rows, red = [], False
    for name in sorted(targets):
        mk = targets[name]
        cmd = parse_cmd(name)
        problems = compare(name, mk, cmd)
        row = {
            "target": name,
            "makefileModule": mk.get("module"),
            "makefileScript": mk.get("script"),
            "makefileArgs": mk.get("args"),
            "makefileGuards": mk.get("guards"),
            "cmd": {k: v for k, v in cmd.items() if k != "text"},
            "problems": problems,
        }
        if args.run and cmd.get("exists"):
            row["run"] = run_cmd(name)
            if not row["run"]["ok"]:
                problems.append("运行退出码不符合预期：%s" % row["run"]["exitCode"])
        if problems:
            red = True
        rows.append(row)

    report = {
        "generatedAt": dt.datetime.now().astimezone().isoformat(timespec="seconds"),
        "makefile": str(MAKEFILE.relative_to(ROOT)).replace("\\", "/"),
        "makeAvailable": shutil.which("make") is not None,
        "blocked": ([] if shutil.which("make") else
                    ["本机未安装 GNU make（make 不在 PATH），无法执行 make 侧做运行级对账；"
                     "本报告的 make 侧结论来自 Makefile 静态解析"]),
        "targets": rows,
        "red": red,
    }
    # 报告放 spec/reports 而不是 evidence/：W0-03 卡尚未完成（make 侧无法运行对账），
    # 放进 evidence/ 会被 G5/G6 当成任务证据目录而误判红/误登记。
    REPORT_DIR.mkdir(parents=True, exist_ok=True)
    (REPORT_DIR / "make-cmd-parity.json").write_text(
        json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print("[make-cmd-parity] targets=%d red=%s make=%s -> %s"
          % (len(rows), red, report["makeAvailable"],
             str((REPORT_DIR / "make-cmd-parity.json").relative_to(ROOT)).replace("\\", "/")))
    for row in rows:
        if row["problems"]:
            print("  %-16s %s" % (row["target"], "; ".join(row["problems"])))
    if args.report_only:
        return 0
    return 1 if red else 0


if __name__ == "__main__":
    raise SystemExit(main())
