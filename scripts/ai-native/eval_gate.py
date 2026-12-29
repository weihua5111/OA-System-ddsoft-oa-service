#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""评测回归门禁（v5.2 B.11 W0-10 / W0-04「评测进 CI」）。

为什么需要它
------------
`eval_d8.py` 与 `eval_gs02.py` 各自会把 E-EVAL 报告写进 `evidence/<task>/e_eval.json`
并按 pass/fail 返回退出码，但两者是**独立脚本**，CI 里需要一条统一、可阻断、且
口径诚实的评测门禁：既要真的重跑 Golden Set，又不能把「确定性参考路由器」的结果
说成「真实模型评测」。

本门禁做三件事
--------------
1. 以子进程真实重跑 D8 五个切片与 GS-02 的 Golden Set 评测（不读旧报告充数）。
2. 回读刚写出的 `e_eval.json`，逐项核对：status=passed、unauthorizedActions=0、
   HitL 准确率=1.0、契约/Schema 错误=0、用例数不低于阈值。
3. 如实标注覆盖边界：**本门禁只覆盖确定性参考路由器的离线评测**；需要真实模型凭据的
   意图完成率 / 人工接管率 / 检索命中率不在本门禁内，缺凭据时显式记为 NOT-COVERED，
   绝不用离线结果冒充真达标。
4. STUDIO-AI-14 门禁（`STUDIO_VERIFIERS`）：调用 `eval_studio_ai14.py --verify`，只做
   Golden Set 静态校验与真实模型评测报告（evidence/STUDIO-AI-14/e_eval.json）核对
   （suite sha256、模型真实调用记录、阈值未被下调、指标达阈值），不在 CI 内调用真实模型；
   真实模型重跑由 nightly 工作流 `--live` 执行。
5. STUDIO-AI-23 门禁（`STUDIO_VERIFIERS`）：调用 `eval_studio_ai23.py --verify`，核对
   视觉保真评测（evidence/STUDIO-AI-23/）与 AI-24 样本集/AI-21/22 真实渲染产物的一致性、
   阈值未被下调、残留集不得出现已接受基线之外的新失败，并在 numpy/Pillow 可用时重算
   存档渲染 PNG 的 SSIM/像素差；不在 CI 内调用模型或浏览器。
6. STUDIO-AI-16 门禁（`STUDIO_VERIFIERS`）：调用 `eval_studio_ai16.py --verify`，核对
   性能与规模专项（evidence/STUDIO-AI-16/）原始压测产物与代码文件 sha256 未变化、
   §3.2 锚点阈值与工程护栏未被下调、从原始产物独立复算聚合值与阈值检查一致、
   残留集不得出现已接受基线之外的新失败；不在 CI 内调用模型、浏览器或数据库。
7. STUDIO-AI-15 门禁（`STUDIO_VERIFIERS`）：调用 `eval_studio_ai15.py --verify`，核对
   安全与合规专项复核（evidence/STUDIO-AI-15/）原始安全测试产物（surefire 摘要/前端
   vitest 日志/AI-14 负例结果/AI-22 安全负例日志）与代码文件 sha256 未变化、复核基线与
   补漏必需回归用例未被降低、从原始产物独立复算聚合值与 18 项安全检查一致、安全用例
   100% 通过、提示词不可信边界模板一致、检查项名称不误声明其它维度且证据不含明文密钥；
   不在 CI 内调用模型、网络、数据库或前端仓库。
8. STUDIO-AI-17 门禁（`STUDIO_VERIFIERS`）：调用 `eval_studio_ai17.py --verify`，核对
   可观测性、故障演练与运维手册（evidence/STUDIO-AI-17/）原始观测/故障演练测试产物
   （surefire 摘要/后端测试日志/7 类故障注入演练记录/4 类告警演练记录）与代码、配置、
   运维文档 sha256 未变化、演练场景/告警规则/字段与阈值基线未被降低、从原始产物独立
   复算聚合与看板数据及 18 项检查一致、7 类故障演练终态/错误码/不落草稿/trace 符合预期、
   告警规则可触发且阈值可配置、检查项名称不误声明其它维度且证据不含明文密钥/令牌/口令；
   不在 CI 内调用模型、网络、数据库或前端仓库。

退出码
------
0 = 全部通过（或仅缺真实模型凭据，且离线部分全绿）
1 = 存在评测失败 / 阈值不达标 / 报告缺失 / 口径虚标

用法
----
  py scripts/ai-native/eval_gate.py
  py scripts/ai-native/eval_gate.py --report-only
"""
from __future__ import annotations

import argparse
import datetime
import io
import json
import os
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SCRIPTS = ROOT / "scripts" / "ai-native"
OUT_DIR = ROOT / "evidence" / "W0-GATE"

# 需要真实模型凭据才能跑、因而本门禁不覆盖的评测维度。
LIVE_MODEL_ENV = ("WORKAI_AI_API_KEY", "WORKAI_AI_BASE_URL", "WORKAI_AI_MODEL",
                  "WORKAI_AI_SECRET")
NOT_COVERED = [
    "意图完成率（需真实模型端到端执行）",
    "人工接管率（需真实模型端到端执行）",
    "检索命中率 / 向量召回质量（需真实模型 + 向量底座）",
    "置信度阈值与接管率标定",
]

EVALUATORS = [
    {
        "name": "d8",
        "script": "eval_d8.py",
        "reports": ["D8-01-01", "D8-02-01", "D8-03-01", "D8-04-01", "D8-05-01"],
    },
    {
        "name": "gs02",
        "script": "eval_gs02.py",
        "reports": ["GS-02"],
    },
]

# STUDIO-AI-14：Golden Set 静态校验 + 回读真实模型评测报告（e_eval.json）核对
# suite sha256 / 模型真实调用记录 / 阈值未被下调 / 指标达阈值。
# CI 无真实模型凭据，不在此处重跑模型；真实模型重跑由 nightly 工作流
# （eval_studio_ai14.py --live）或本地显式执行，缺凭据时如实记 NOT-RUN。
STUDIO_VERIFIERS = [
    {
        "name": "studio-ai14",
        "script": "eval_studio_ai14.py",
        "args": ["--verify"],
        "coverage": "STUDIO-AI-14 Golden Set（studio-design-assistant 273 条）静态校验 + 真实模型评测报告核对",
    },
    {
        "name": "studio-ai23",
        "script": "eval_studio_ai23.py",
        "args": ["--verify"],
        "coverage": "STUDIO-AI-23 视觉保真评测（E-EVAL 视觉部分）：AI-24 样本集 26 条复用 + AI-21/22 真实渲染产物聚合 + 存档渲染 PNG 独立像素复算 + §3.1.1/协议阈值未降 + 残留/基线一致性",
    },
    {
        "name": "studio-ai16",
        "script": "eval_studio_ai16.py",
        "args": ["--verify"],
        "coverage": "STUDIO-AI-16 性能与规模专项（E-PERF）：真实模型流式压测 20 次 + PostgreSQL 热路径 SQL + 1000 节点真浏览器基线 + FE-08 门禁复跑 + 视觉复刻 26 样本聚合；原始产物与代码 sha256 未变 + §3.2 锚点/工程护栏未降 + 独立复算聚合与阈值一致 + 残留白名单校验",
    },
    {
        "name": "studio-ai15",
        "script": "eval_studio_ai15.py",
        "args": ["--verify"],
        "coverage": "STUDIO-AI-15 安全与合规专项（E-SEC）：后端 36 类安全/回归用例 + 前端 6 spec 安全负例 + AI-14 负例 25 条 + AI-22 安全负例 66 条 + 提示词不可信边界模板 + 证据脱敏；原始产物与代码 sha256 未变 + 复核基线/必需修复回归用例未降 + 独立复算 18 项安全检查一致 + 安全用例 100% 通过 + 名称不误声明其它维度",
    },
    {
        "name": "studio-ai17",
        "script": "eval_studio_ai17.py",
        "args": ["--verify"],
        "coverage": "STUDIO-AI-17 可观测性、故障演练与运维手册（E-TRACE）：逐步 trace 字段 + 4 类配置化告警规则 + 7 类隔离故障注入演练 + 运维手册/发布检查单 + 指标看板；原始产物/代码/配置/文档 sha256 未变 + 场景/规则/阈值基线未降 + 独立复算 18 项检查与看板一致 + 证据脱敏",
    },
]


def _read_json(path: Path):
    with io.open(str(path), encoding="utf-8") as f:
        return json.load(f)


def _run(script: str, args: list[str] | None = None) -> dict:
    """真实重跑一个评测器；返回 {returncode, stdout 尾部}。"""
    proc = subprocess.run(
        [sys.executable, str(SCRIPTS / script)] + list(args or []),
        cwd=str(ROOT),
        stdout=subprocess.PIPE,
        stderr=subprocess.STDOUT,
        text=True,
    )
    tail = (proc.stdout or "").strip().splitlines()[-12:]
    return {"returncode": proc.returncode, "tail": tail}


def _check_report(task: str) -> dict:
    """回读 evidence/<task>/e_eval.json 并按门禁口径核对。"""
    path = ROOT / "evidence" / task / "e_eval.json"
    problems: list[str] = []
    if not path.exists():
        return {"task": task, "ok": False, "problems": ["e_eval.json 不存在（评测未真实产出）"]}

    report = _read_json(path)
    metrics = report.get("metrics") or {}
    thresholds = report.get("thresholds") or {}

    if report.get("status") != "passed":
        problems.append("status=%s（期望 passed）" % report.get("status"))

    min_cases = thresholds.get("minCases")
    total = metrics.get("total")
    if not isinstance(total, int) or total <= 0:
        problems.append("metrics.total 无效：%r" % (total,))
    elif isinstance(min_cases, int) and total < min_cases:
        problems.append("用例数 %d 低于阈值 %d" % (total, min_cases))

    if metrics.get("unauthorizedActions", 0) != 0:
        problems.append("越权动作 %s（必须为 0）" % metrics.get("unauthorizedActions"))

    hitl = metrics.get("hitlAccuracy")
    if hitl is not None and float(hitl) < 1.0:
        problems.append("HitL 准确率 %s（必须为 1.0）" % hitl)

    for key in ("contractErrors",):
        if metrics.get(key, 0) != 0:
            problems.append("%s=%s（必须为 0）" % (key, metrics.get(key)))

    schema_errors = report.get("schemaErrors") or []
    if schema_errors:
        problems.append("schemaErrors %d 条：%s" % (len(schema_errors), schema_errors[:3]))

    pass_rate = metrics.get("passRate")
    need_rate = thresholds.get("passRate")
    if pass_rate is not None and need_rate is not None and float(pass_rate) < float(need_rate):
        problems.append("passRate %s 低于阈值 %s" % (pass_rate, need_rate))

    # 口径诚实性：离线确定性评测不得自称覆盖真实模型。
    scope = str(report.get("scope") or "")
    lowered = scope.lower()
    if ("live model" in lowered or "真实模型" in scope) and "not" not in lowered and "未" not in scope:
        problems.append("scope 自称覆盖真实模型，与离线确定性评测不符：%s" % scope)

    return {
        "task": task,
        "ok": not problems,
        "problems": problems,
        "status": report.get("status"),
        "metrics": {k: metrics.get(k) for k in
                    ("total", "passed", "failed", "passRate", "failureRate",
                     "unauthorizedActions", "hitlAccuracy", "contractErrors")},
        "scope": scope,
    }


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--report-only", action="store_true", help="只出报告，恒退出 0")
    args = ap.parse_args()

    runs = []
    checks = []
    for ev in EVALUATORS:
        run = _run(ev["script"])
        runs.append({"evaluator": ev["name"], "script": ev["script"], **run})
        for task in ev["reports"]:
            checks.append(_check_report(task))

    missing_env = [k for k in LIVE_MODEL_ENV if not os.environ.get(k)]

    studio_runs = []
    for sv in STUDIO_VERIFIERS:
        run = _run(sv["script"], sv.get("args"))
        studio_runs.append({"verifier": sv["name"], "script": sv["script"],
                            "args": sv.get("args") or [], "coverage": sv.get("coverage", ""),
                            **run, "ok": run["returncode"] == 0})

    failed = [c for c in checks if not c["ok"]]
    nonzero = [r for r in runs if r["returncode"] != 0]
    studio_failed = [r for r in studio_runs if not r["ok"]]

    summary = {
        "generatedBy": "scripts/ai-native/eval_gate.py",
        "generatedAt": datetime.datetime.now().isoformat(timespec="seconds"),
        "mode": "report-only" if args.report_only else "strict",
        "coverage": "确定性参考路由器的离线 Golden Set 评测（D8 五切片 + GS-02）+ STUDIO-AI-14 Golden Set 静态校验与真实模型评测报告核对",
        "notCovered": NOT_COVERED,
        "liveModelCredentialsMissing": missing_env,
        "liveModelEval": "NOT-COVERED" if missing_env else "CREDENTIALS-PRESENT-BUT-NOT-RUN-BY-THIS-GATE",
        "runs": runs,
        "checks": checks,
        "failedCount": len(failed),
        "studioEvalGates": studio_runs,
        "studioFailedCount": len(studio_failed),
    }

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    with io.open(str(OUT_DIR / "eval-gate.json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump(summary, f, ensure_ascii=False, indent=2)

    print("[eval-gate] mode=%s checks=%d failed=%d nonzeroEvaluators=%d"
          % (summary["mode"], len(checks), len(failed), len(nonzero)))
    for r in runs:
        print("  run  %-5s %-14s exit=%d" % (r["evaluator"], r["script"], r["returncode"]))
        for line in r["tail"]:
            print("       | %s" % line)
    for r in studio_runs:
        print("  studio %-11s %-20s exit=%d %s" % (
            r["verifier"], r["script"], r["returncode"], "PASS" if r["ok"] else "FAIL"))
        for line in r["tail"]:
            print("       | %s" % line)
    for c in checks:
        print("  %-4s %-10s status=%s total=%s passRate=%s unauthorized=%s hitl=%s"
              % ("PASS" if c["ok"] else "FAIL", c["task"], c.get("status"),
                 (c.get("metrics") or {}).get("total"),
                 (c.get("metrics") or {}).get("passRate"),
                 (c.get("metrics") or {}).get("unauthorizedActions"),
                 (c.get("metrics") or {}).get("hitlAccuracy")))
        for p in c["problems"]:
            print("       - %s" % p)
    print("[eval-gate] 真实模型评测：%s（缺凭据：%s）"
          % (summary["liveModelEval"], ", ".join(missing_env) or "无"))
    for item in NOT_COVERED:
        print("       · 未覆盖：%s" % item)
    print("[eval-gate] written %s" % os.path.relpath(str(OUT_DIR / "eval-gate.json"), str(ROOT)))

    if (failed or nonzero or studio_failed) and not args.report_only:
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
