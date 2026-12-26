#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""W0-06 / W0-10 真实执行取证：真实运行校验命令并落盘实际输出（不手写结论）。

用法：
  py scripts/ai-native/live_w0_verify.py            # 运行 W0-06 与（若允许）W0-10 的本地校验命令
  py scripts/ai-native/live_w0_verify.py --task W0-06
"""
from __future__ import annotations

import argparse
import datetime
import hashlib
import io
import json
import pathlib
import re
import subprocess
import sys
import time

ROOT = pathlib.Path(__file__).resolve().parents[2]
EVID = ROOT / "evidence"
V52 = ROOT / "doc" / "03-指南" / "20261224-AI原生重构总体方案与可执行架构规范-v5.2.md"
ADR006 = ROOT / "spec" / "adr" / "ADR-006-证据复核与契约预检接线.md"
WORKFLOW = ROOT / ".github" / "workflows" / "ai-native-gates.yml"


def now() -> str:
    return datetime.datetime.now().astimezone().isoformat(timespec="seconds")


def sha256_file(p: pathlib.Path) -> str:
    h = hashlib.sha256()
    with open(p, "rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def run_cmd(args: list[str], timeout: int = 600) -> dict:
    t0 = time.time()
    p = subprocess.run(args, cwd=str(ROOT), capture_output=True, text=True,
                       encoding="utf-8", errors="replace", timeout=timeout)
    return {
        "command": " ".join(args),
        "exitCode": p.returncode,
        "durationMs": int((time.time() - t0) * 1000),
        "stdoutTail": p.stdout[-1500:],
        "stderrTail": p.stderr[-600:],
    }


def independent_w006_checks() -> tuple[dict, dict]:
    text = V52.read_text(encoding="utf-8", errors="replace")
    hits = re.findall(r"复用判定（W0-06）", text)
    adr = ADR006.read_text(encoding="utf-8", errors="replace") if ADR006.exists() else ""
    checks = {
        "docExists": V52.exists(),
        "docSha256": sha256_file(V52) if V52.exists() else None,
        "reuseWritebackHits": len(hits),
        "b331SectionPresent": "B.3.1" in text,
        "adr006Exists": ADR006.exists(),
        "adr006Sha256": sha256_file(ADR006) if ADR006.exists() else None,
        "adr006MentionsW006": "W0-06" in adr,
    }
    assertions = {
        "reuse_writeback_at_least_25": len(hits) >= 25,
        "b331_section_present": checks["b331SectionPresent"],
        "adr006_records_w006": checks["adr006Exists"] and checks["adr006MentionsW006"],
    }
    return checks, assertions


def independent_w010_checks() -> tuple[dict, dict]:
    wf = WORKFLOW.read_text(encoding="utf-8", errors="replace") if WORKFLOW.exists() else ""
    gate_path = ROOT / "scripts" / "ai-native" / "wave0_gate.py"
    gate = gate_path.read_text(encoding="utf-8", errors="replace") if gate_path.exists() else ""
    adr = ADR006.read_text(encoding="utf-8", errors="replace") if ADR006.exists() else ""
    # 解析 workflow 里每个 run 步骤中引用的脚本，确认对应文件存在（真实可执行代理）
    scripts_ref = sorted(set(re.findall(r"scripts/ai-native/([A-Za-z0-9_\-]+\.py)", wf)))
    missing = [s for s in scripts_ref if not (ROOT / "scripts" / "ai-native" / s).exists()]
    checks = {
        "workflowSha256": sha256_file(WORKFLOW) if WORKFLOW.exists() else None,
        "workflowTokens": {t: (t in wf) for t in ("wave0_gate.py", "evidence_claim_check.py", "eval_gate.py")},
        "gateSha256": sha256_file(gate_path) if gate_path.exists() else None,
        "g5OverclaimGuard": "overclaim" in gate,
        "g5HttpE2eGuard": "httpE2e" in gate,
        "adr006MentionsEC": "E-C" in adr,
        "workflowReferencedScripts": scripts_ref,
        "workflowMissingScripts": missing,
    }
    assertions = {
        "ci_has_all_three_gates": all(checks["workflowTokens"].values()),
        "g5_has_overclaim_and_real_e_guards": checks["g5OverclaimGuard"] and checks["g5HttpE2eGuard"],
        "adr006_records_ec_review": checks["adr006MentionsEC"],
        "all_workflow_referenced_scripts_exist": not missing,
    }
    return checks, assertions


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--task", choices=["W0-06", "W0-10"], action="append")
    ap.add_argument("--with-eval-gate", action="store_true", help="W0-10 额外真实运行 eval_gate.py（会重写 D8/GS-02 e_eval）")
    args = ap.parse_args()
    tasks = args.task or (["W0-06", "W0-10"] if args.with_eval_gate is False else ["W0-06", "W0-10"])
    rc = 0

    if "W0-06" in tasks:
        cmds = [
            run_cmd([sys.executable, "scripts/ai-native/verify.py", "--task", "W0-06"]),
            run_cmd([sys.executable, "-c",
                     "import importlib.util,pathlib; p=pathlib.Path('scripts/ai-native/verify_w0.py'); "
                     "s=importlib.util.spec_from_file_location('vw0', p); m=importlib.util.module_from_spec(s); "
                     "s.loader.exec_module(m); print(m.verify_w006())"]),
        ]
        checks, assertions = independent_w006_checks()
        commands_ok = all(c["exitCode"] == 0 for c in cmds)
        assertions["verification_commands_exit_zero"] = commands_ok
        out = {
            "task": "W0-06",
            "check": "E-VERIFY(real-run)",
            "status": "passed" if all(assertions.values()) else "failed",
            "executedAt": now(),
            "executionKind": "live_command_execution",
            "commands": cmds,
            "independentChecks": checks,
            "assertions": assertions,
            "measurement": "真实执行 verify.py 与 verify_w006()，并以独立脚本复算文档复用判定命中数、B.3.1 与 ADR-006 记录",
            "note": "证据等级说明：本卡为文档/流程一致性卡，E-A 指校验命令真实执行并记录实际 stdout/exitCode/文件哈希，而非仅阅读文本自述。",
        }
        p = EVID / "W0-06" / "e_verify.json"
        p.write_text(json.dumps(out, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        print("[w0-06] assertions=" + json.dumps(assertions, ensure_ascii=False))
        if not all(assertions.values()):
            rc = 1

    if "W0-10" in tasks and args.with_eval_gate:
        cmds = [
            run_cmd([sys.executable, "scripts/ai-native/verify.py", "--task", "W0-10"]),
            run_cmd([sys.executable, "scripts/ai-native/eval_gate.py"], timeout=900),
            run_cmd([sys.executable, "-m", "unittest", "discover", "-s", "scripts/ai-native/tests",
                     "-p", "test_*.py"]),
        ]
        checks, assertions = independent_w010_checks()
        assertions["verification_commands_exit_zero"] = all(c["exitCode"] == 0 for c in cmds)
        out = {
            "task": "W0-10",
            "check": "E-EVAL(real-run)",
            "status": "passed" if all(assertions.values()) else "failed",
            "executedAt": now(),
            "executionKind": "live_command_execution",
            "commands": cmds,
            "independentChecks": checks,
            "assertions": assertions,
            "measurement": "真实执行 verify.py --task W0-10、eval_gate.py（真实重跑 Golden Set 评测并核对报告）、ai-native python 单测；并解析 CI workflow 引用的全部脚本存在性",
            "note": "E-EVAL 来自 eval_gate.py 真实执行输出（离线 Golden Set 口径，未含需真实模型凭据的维度，eval_gate 自身已在输出中标注 NOT-COVERED）。",
        }
        p = EVID / "W0-10" / "e_eval.json"
        p.write_text(json.dumps(out, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        print("[w0-10] assertions=" + json.dumps(assertions, ensure_ascii=False))
        if not all(assertions.values()):
            rc = 1

    return rc


if __name__ == "__main__":
    raise SystemExit(main())
