# SPDX-License-Identifier: GPL-3.0-only
"""D10-02-01：测试金字塔、UI Parity Harness 与代码质量可执行门禁。"""
from __future__ import annotations

import argparse
import ast
import json
import os
import re
import sys
import xml.etree.ElementTree as ET
from collections import Counter
from pathlib import Path
from typing import Any

from d10_common import run_cmd, run_py, save_gate_evidence

TASK = "D10-02-01"
ROOT = Path(__file__).resolve().parents[2]
CORE_GLOB = ("d10_*.py", "verify_d100?01.py")


def core_scripts() -> list[Path]:
    base = ROOT / "scripts/ai-native"
    return sorted({p for pattern in CORE_GLOB for p in base.glob(pattern)})


def _read_surefire_once() -> dict[str, int]:
    reports = sorted((ROOT / "flowengine-*").glob("*/target/surefire-reports/TEST-*.xml"))
    reports += sorted((ROOT / "flowengine-modules").glob("*/target/surefire-reports/TEST-*.xml"))
    counts = {"surefireReports": 0, "tests": 0, "failures": 0, "errors": 0, "skipped": 0}
    for path in reports:
        try:
            root = ET.parse(path).getroot()
        except ET.ParseError:
            continue
        counts["surefireReports"] += 1
        for key in ("tests", "failures", "errors", "skipped"):
            counts[key] += int(root.get(key) or 0)
    return counts


def _surefire_counts() -> dict[str, int]:
    # 并行开发线可能正在重写 surefire XML；发现失败时复读一次，避免把半写入状态误判为门禁失败。
    first = _read_surefire_once()
    if first["failures"] or first["errors"]:
        import time
        time.sleep(2)
        second = _read_surefire_once()
        second["readAttempts"] = 2
        return second
    first["readAttempts"] = 1
    return first


def _gate_self_tests() -> dict[str, Any]:
    rc, out, err = run_py("-m", "unittest", "discover", "-s", "scripts/ai-native/tests", "-p", "test_*.py")
    match = re.search(r"Ran (\d+) tests", out + err)
    return {"rc": rc, "tests": int(match.group(1)) if match else 0}


def _contract_eval_counts() -> dict[str, Any]:
    rc = 0
    for task in ("D8-01-01", "D8-02-01", "D8-03-01", "D8-04-01", "D8-05-01"):
        code, _, _ = run_py("scripts/ai-native/eval_d8.py", "--task", task)
        rc = rc or code
    files = sorted((ROOT / "evidence").glob("D8-*/e_eval.json"))
    metrics = [json.loads(p.read_text(encoding="utf-8")).get("metrics", {}) for p in files]
    return {"rc": rc, "suites": len(files),
            "cases": sum(int(m.get("total") or 0) for m in metrics),
            "failed": sum(int(m.get("failed") or 0) for m in metrics)}


def surefire_pyramid() -> dict[str, Any]:
    unit = _surefire_counts()
    gates = _gate_self_tests()
    evals = _contract_eval_counts()
    ok = (unit["tests"] > 0 and unit["failures"] == 0 and unit["errors"] == 0
          and gates["rc"] == 0 and gates["tests"] > 0
          and evals["rc"] == 0 and evals["cases"] >= 300 and evals["failed"] == 0)
    return {"ok": ok, "unit": unit, "gateSelfTests": gates, "contractEval": evals}


def _live_browser_run() -> dict[str, Any]:
    env = {**os.environ, "E2E_BASE_URL": "http://localhost:9527", "E2E_API_PORT": "8083"}
    rc, out, err = run_cmd(["node", "scripts/ai-native/e2e_d8_browser.mjs"], env=env, timeout=180)
    return {"rc": rc, "ok": rc == 0, "outputTail": (out + err)[-500:]}


def _recorded_parity_ok(recorded: dict[str, Any]) -> bool:
    routes = recorded.get("routes", [])
    apis = recorded.get("apiChecks", [])
    if recorded.get("status") != "passed" or len(routes) < 5 or len(apis) < 5:
        return False
    if not all(r.get("ok") for r in routes) or not all(r.get("ok") for r in apis):
        return False
    return not recorded.get("pageErrors") and not recorded.get("httpErrors")


def parity_harness(execute_browser: bool = False) -> dict[str, Any]:
    base = ROOT / "evidence" / "D8-UI" / "e_parity_browser.json"
    recorded = json.loads(base.read_text(encoding="utf-8")) if base.is_file() else {}
    routes = recorded.get("routes", [])
    apis = recorded.get("apiChecks", [])
    browser_run = _live_browser_run() if execute_browser else None
    wiring_rc, wiring_out, _ = run_py("scripts/ai-native/ui_parity_check.py")
    ok = _recorded_parity_ok(recorded) and wiring_rc == 0
    if browser_run is not None:
        ok = ok and browser_run["ok"]
    return {
        "ok": ok,
        "recorded": {"status": recorded.get("status"),
                     "routesPassed": sum(1 for r in routes if r.get("ok")), "routesTotal": len(routes),
                     "apiPassed": sum(1 for r in apis if r.get("ok")), "apiTotal": len(apis),
                     "pageErrors": len(recorded.get("pageErrors", [])),
                     "httpErrors": len(recorded.get("httpErrors", [])),
                     "screenshots": len(list((ROOT / "evidence/D8-UI").glob("*.png")))},
        "wiringCheck": {"rc": wiring_rc, "output": wiring_out[-200:]},
        "liveBrowserRun": browser_run,
    }


def _complexity(tree: ast.AST) -> int:
    score = 1
    for node in ast.walk(tree):
        if isinstance(node, (ast.If, ast.For, ast.AsyncFor, ast.While, ast.ExceptHandler, ast.IfExp, ast.With)):
            score += 1
        elif isinstance(node, ast.BoolOp):
            score += len(node.values) - 1
        elif isinstance(node, ast.comprehension):
            score += 1 + len(node.ifs)
    return score


def _duplication_stats(scripts: list[Path]) -> dict[str, Any]:
    shingles: Counter[str] = Counter()
    per_file: list[set[str]] = []
    for path in scripts:
        # 许可证头与 import 属于合规/依赖声明，不计入代码重复率
        lines = [re.sub(r"\s+", " ", ln.strip()) for ln in path.read_text(encoding="utf-8").splitlines()
                 if ln.strip() and not ln.strip().startswith(("#", "import ", "from "))]
        tokens = [tok for ln in lines for tok in re.findall(r"[A-Za-z_]\w*|\d+", ln)]
        found = {" ".join(tokens[i:i + 6]) for i in range(max(0, len(tokens) - 5))}
        for sh in found:
            shingles[sh] += 1
        per_file.append(found)
    total = sum(len(s) for s in per_file)
    dup = sum(1 for c in shingles.values() if c > 1)
    return {"shingleSize": 6, "totalShingles": total, "duplicatedShingles": dup,
            "rate": round(dup / total, 4) if total else 0.0, "budget": 0.03}


def _complexity_stats(scripts: list[Path]) -> dict[str, Any]:
    functions: list[tuple[str, str, int]] = []
    for path in scripts:
        tree = ast.parse(path.read_text(encoding="utf-8"), filename=str(path))
        for node in ast.walk(tree):
            if isinstance(node, (ast.FunctionDef, ast.AsyncFunctionDef)):
                functions.append((path.name, node.name, _complexity(node)))
    return {"functions": len(functions), "maxCyclomatic": max((c for _, _, c in functions), default=0),
            "budget": 15, "top5": sorted(functions, key=lambda x: -x[2])[:5]}


def code_quality() -> dict[str, Any]:
    scripts = core_scripts()
    dup = _duplication_stats(scripts)
    complexity = _complexity_stats(scripts)
    py_compile = run_cmd([sys.executable, "-m", "py_compile", *[str(p) for p in scripts]])
    ok = (len(scripts) >= 8 and dup["rate"] <= dup["budget"]
          and complexity["maxCyclomatic"] <= complexity["budget"]
          and py_compile[0] == 0 and complexity["functions"] > 0)
    return {
        "ok": ok,
        "scope": {"files": len(scripts), "glob": list(CORE_GLOB)},
        "duplication": dup,
        "complexity": complexity,
        "lint": {"pyCompileRc": py_compile[0], "errors": py_compile[2][-300:]},
    }


def main() -> int:
    write = "--write" in sys.argv
    pyramid = surefire_pyramid()
    parity = parity_harness(execute_browser="--live-browser" in sys.argv)
    quality = code_quality()
    rc = save_gate_evidence(TASK, {"e_test_pyramid": pyramid, "e_parity_harness": parity,
                                   "e_code_quality": quality}, write)
    print(json.dumps({"pyramid": pyramid["ok"], "parity": parity["ok"], "quality": quality["ok"],
                      "duplicationRate": quality["duplication"]["rate"],
                      "maxComplexity": quality["complexity"]["maxCyclomatic"]},
                     ensure_ascii=False, indent=2))
    return rc


if __name__ == "__main__":
    sys.exit(main())
