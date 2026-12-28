"""Unified task verification entry: python scripts/ai-native/verify.py --task GS-03"""
from __future__ import annotations

import argparse
import json
import os
import shutil
import subprocess
import sys
import tempfile
from datetime import datetime
from pathlib import Path
from typing import Any, Callable

from common import dump_json, repo_root, run_git
import true_acceptance
from half_done_scan import scan_paths
from new_feature import generate_feature
from spec_lint import lint_spec
from verify_d001 import verify_d001
from verify_d002 import verify_d002
from verify_d0201 import verify_d0201
from verify_w0 import PROFILES as W0_PROFILES
from verify_d0202 import verify_d0202
from verify_d0301 import verify_d0301
from verify_d10301 import verify_d10301
from verify_d10302 import verify_d10302
from verify_d10303 import verify_d10303
from verify_d0401 import verify_d0401
from verify_d0501 import verify_d0501
from verify_d0502 import verify_d0502
from verify_d0601 import verify_d0601
from verify_d0701 import verify_d0701
from verify_d0801 import verify_d0801
from verify_d0901 import verify_d0901
from verify_im_ai_native import (verify_im_02, verify_im_03, verify_im_04, verify_im_05, verify_im_06,
                                 verify_im_07)
from verify_im_ai_workspace import verify_im_workspace
from verify_oa_modules_ai_native import TASK_PROFILES as OA_MODULE_PROFILES
# 20261228-ROOT-MERGE：管理模块新增功能离线验收 profile（轮播图/应用管理/菜单管理/基础设置）
from verify_admin_governance import TASK_PROFILES as ADMIN_GOVERNANCE_PROFILES
# 20261227-chenweihua：Studio 任务验收 profile（BE-01 语义底座 / BE-02 写路径双轨 / BE-03 契约投影与门禁登记）
from verify_studio_tasks import verify_studio_be01, verify_studio_be02, verify_studio_be03
from verify_d1001 import verify_d1001
from verify_d100101 import verify_d100101
from verify_d100201 import verify_d100201
from verify_d100301 import verify_d100301
from verify_d100401 import verify_d100401
from verify_d100501 import verify_d100501
from verify_d100601 import verify_d100601
from verify_d100701 import verify_d100701
from verify_d100801 import verify_d100801
from verify_d1101 import verify_d1101
from verify_d1102 import verify_d1102
from verify_d1201 import verify_d1201
from verify_d1202 import verify_d1202
from verify_d1401 import verify_d1401
from verify_d1501 import verify_d1501, verify_d1502
from verify_d1601 import verify_d1601
from verify_d1602 import verify_d1602
from verify_d1603 import verify_d1603
from verify_d1801 import verify_d1801, verify_d1802
from verify_d11001 import verify_d11001
from verify_d11101 import verify_d11101, verify_d11102
from verify_d11201 import verify_d11201, verify_d11202
from verify_d11203 import verify_d11203
from verify_d11301 import verify_d11301, verify_d11302
from verify_d11401 import verify_d11401, verify_d11402
from verify_d1_hardening import verify_d1_hardening
from verify_d80101 import verify_d80101
from verify_d80201 import verify_d80201
from verify_d80301 import verify_d80301
from verify_d80401 import verify_d80401
from verify_d80501 import verify_d80501
from verify_d90101 import verify_d90101
from verify_semantic_base import verify_semantic_task
from verify_d90201 import verify_d90201
from verify_d90301 import verify_d90301
from verify_d90401 import verify_d90401
from verify_d20101 import verify_d20101
from verify_d220201 import verify_d220201
from verify_d220301 import verify_d220301
from verify_d220401 import verify_d220401
from verify_d220501 import verify_d220501
from verify_d220601 import verify_d220601
from verify_d220701 import verify_d220701
from verify_d220801 import verify_d220801
from verify_d220901 import verify_d220901
from verify_d221001 import verify_d221001
from verify_d221101 import verify_d221101
from verify_d221201 import verify_d221201
from verify_d220201 import verify_d220201
from verify_d220301 import verify_d220301
from verify_d220401 import verify_d220401
from verify_d220501 import verify_d220501
from verify_d220601 import verify_d220601
from verify_d220701 import verify_d220701
from verify_d220801 import verify_d220801
from verify_d220901 import verify_d220901
from verify_d221001 import verify_d221001
from verify_d221101 import verify_d221101
from verify_d221201 import verify_d221201
from verify_d220201 import verify_d220201
from verify_d220301 import verify_d220301
from verify_d220401 import verify_d220401
from verify_d220501 import verify_d220501
from verify_d220601 import verify_d220601
from verify_d220701 import verify_d220701
from verify_d220801 import verify_d220801
from verify_d220901 import verify_d220901
from verify_d221001 import verify_d221001
from verify_d221101 import verify_d221101
from verify_d221201 import verify_d221201
from verify_d220201 import verify_d220201
from verify_d220301 import verify_d220301
from verify_d220401 import verify_d220401
from verify_d220501 import verify_d220501
from verify_d220601 import verify_d220601
from verify_d220701 import verify_d220701
from verify_d220801 import verify_d220801
from verify_d220901 import verify_d220901
from verify_d221001 import verify_d221001
from verify_d221101 import verify_d221101
from verify_d221201 import verify_d221201
from verify_d220201 import verify_d220201
from verify_d220301 import verify_d220301
from verify_d220401 import verify_d220401
from verify_d220501 import verify_d220501
from verify_d220601 import verify_d220601
from verify_d220701 import verify_d220701
from verify_d220801 import verify_d220801
from verify_d220901 import verify_d220901
from verify_d221001 import verify_d221001
from verify_d221101 import verify_d221101
from verify_d221201 import verify_d221201
from verify_d220201 import verify_d220201
from verify_d220301 import verify_d220301
from verify_d220401 import verify_d220401
from verify_d220501 import verify_d220501
from verify_d220601 import verify_d220601
from verify_d220701 import verify_d220701
from verify_d220801 import verify_d220801
from verify_d220901 import verify_d220901
from verify_d221001 import verify_d221001
from verify_d221101 import verify_d221101
from verify_d221201 import verify_d221201
from verify_d220201 import verify_d220201
from verify_d220301 import verify_d220301
from verify_d220401 import verify_d220401
from verify_d220501 import verify_d220501
from verify_d220601 import verify_d220601
from verify_d220701 import verify_d220701
from verify_d220801 import verify_d220801
from verify_d220901 import verify_d220901
from verify_d221001 import verify_d221001
from verify_d221101 import verify_d221101
from verify_d221201 import verify_d221201
from verify_d220201 import verify_d220201
from verify_d220301 import verify_d220301
from verify_d220401 import verify_d220401
from verify_d220501 import verify_d220501
from verify_d220601 import verify_d220601
from verify_d220701 import verify_d220701
from verify_d220801 import verify_d220801
from verify_d220901 import verify_d220901
from verify_d221001 import verify_d221001
from verify_d221101 import verify_d221101
from verify_d221201 import verify_d221201
from verify_d220201 import verify_d220201
from verify_d220301 import verify_d220301
from verify_d220401 import verify_d220401
from verify_d220501 import verify_d220501
from verify_d220601 import verify_d220601
from verify_d220701 import verify_d220701
from verify_d220801 import verify_d220801
from verify_d220901 import verify_d220901
from verify_d221001 import verify_d221001
from verify_d221101 import verify_d221101
from verify_d221201 import verify_d221201
from verify_d220201 import verify_d220201
from verify_d220301 import verify_d220301
from verify_d220401 import verify_d220401
from verify_d220501 import verify_d220501
from verify_d220601 import verify_d220601
from verify_d220701 import verify_d220701
from verify_d220801 import verify_d220801
from verify_d220901 import verify_d220901
from verify_d221001 import verify_d221001
from verify_d221101 import verify_d221101
from verify_d221201 import verify_d221201
from verify_d30101 import verify_d30101
from verify_d30102 import verify_d30102
from verify_d30103 import verify_d30103
from verify_d30104 import verify_d30104
from verify_d30201 import verify_d30201
from verify_d30202 import verify_d30202
from verify_d30301 import verify_d30301
from verify_d30401 import verify_d30401
from verify_d30501 import verify_d30501
from verify_d30502 import verify_d30502
from verify_d30601 import verify_d30601
from verify_d30701 import verify_d30701
from verify_d30801 import verify_d30801
from verify_d30901 import verify_d30901
from verify_d50101 import verify_d50101
from verify_d50102 import verify_d50102
from verify_d50201 import verify_d50201
from verify_d50301 import verify_d50301
from verify_d50302 import verify_d50302
from verify_d50401 import verify_d50401
from verify_d50402 import verify_d50402
from verify_d50501 import verify_d50501


def _run(args: list[str], cwd: Path) -> tuple[bool, str]:
    proc = subprocess.run(args, cwd=str(cwd), capture_output=True, text=True, encoding="utf-8", errors="replace")
    output = (proc.stdout or "") + (proc.stderr or "")
    return proc.returncode == 0, output.strip()


def _check_d90501(root: Path) -> tuple[bool, str]:
    # 多端矩阵、页面预算、双端 Parity 与客户端更新签名证据需独立复核，不能只靠 summary 自述
    return _run([sys.executable, "scripts/ai-native/verify_d90501.py", "--check"], root)


def _check_spec_lint(root: Path) -> tuple[bool, str]:
    return _run([sys.executable, "scripts/ai-native/spec_lint.py"], root)


def _check_coverage(root: Path) -> tuple[bool, str]:
    return _run([sys.executable, "scripts/ai-native/coverage.py"], root)


def _check_generator_smoke(root: Path) -> tuple[bool, str]:
    with tempfile.TemporaryDirectory(prefix="ai-native-gen-") as tmp:
        temp_root = Path(tmp)
        spec_root = temp_root / "spec"
        parity_root = temp_root / "ui-parity"
        shutil.copytree(root / "spec" / "schema", spec_root / "schema")
        (spec_root / "features").mkdir(parents=True, exist_ok=True)
        for semantic in ("metrics", "glossary", "rules"):
            (spec_root / "ontology" / semantic).mkdir(parents=True, exist_ok=True)
        dump_json(spec_root / "features" / "registry.json", [])
        cases = [
            ("CRM-DEMO", "D4", "演示客户", "DemoCustomer", "/crm/demo", "crm:demo:add"),
            ("CONTRACT-DEMO", "D4", "演示合同", "DemoContract", "/contract/demo", "contract:demo:add"),
            ("MEETING-DEMO", "D2", "演示会议", "DemoMeeting", "/meeting/demo", "meeting:demo:add"),
        ]
        total = 0
        for feature_id, domain, name, obj, route, perm in cases:
            written = generate_feature(
                feature_id=feature_id, domain=domain, name=name, object_type=obj,
                route=route, component=f"src/views{route}/index.vue",
                permissions=[perm], owner="platform-team", spec_root=spec_root,
                parity_root=parity_root, tasks=["GS-03"],
            )
            total += len(written)
        result = lint_spec(spec_root)
        if not result["ok"]:
            return False, "generated skeleton failed lint: " + "; ".join(result["errors"])
        return True, f"generated {total} files across 3 module fixtures; lint PASS"


def _check_half_done_self_test(root: Path) -> tuple[bool, str]:
    return _run([sys.executable, "scripts/ai-native/half_done_scan.py", "--self-test"], root)


def _check_half_done_clean(root: Path) -> tuple[bool, str]:
    return _run(
        [sys.executable, "scripts/ai-native/half_done_scan.py", "--paths", "spec", "scripts/ai-native"],
        root,
    )


def _check_gs01_evidence(root: Path) -> tuple[bool, str]:
    base = root / "evidence" / "GS-01"
    required_json = ["e_parity.json", "classic_page_e2e.json", "e_sec.json", "e_trace.json", "ui_parity.json", "ui_parity_wiring.json"]
    required_png = ["e2e-create-form.png", "e2e-owner-selector.png", "e2e-after-create.png", "e2e-edit-owner.png", "e2e-after-assign.png", "e2e-completed.png"]
    errors: list[str] = []
    for name in required_json:
        path = base / name
        if not path.exists():
            errors.append(f"missing {name}")
            continue
        data = json.loads(path.read_text(encoding="utf-8"))
        if data.get("task") != "GS-01":
            errors.append(f"{name} task mismatch")
        if data.get("status") != "passed":
            errors.append(f"{name} status={data.get('status')}")
    for name in required_png:
        path = base / name
        if not path.exists() or path.stat().st_size <= 0:
            errors.append(f"missing screenshot {name}")
    if errors:
        return False, "; ".join(errors)
    return True, "E-PARITY / classic-page E2E / E-SEC / E-TRACE / UI Parity evidence all passed"


def _check_gs02_golden(root: Path) -> tuple[bool, str]:
    # 离线 Golden Set 基线评测写到临时文件，避免覆盖 true-acceptance 的真实 E-EVAL 产物
    with tempfile.TemporaryDirectory(prefix="gs02-golden-") as tmp:
        out = Path(tmp) / "e_eval.json"
        proc = _run([sys.executable, "scripts/ai-native/eval_gs02.py", "--output", str(out)], root)
        if not out.exists():
            return False, "eval_gs02.py did not produce e_eval.json"
        data = json.loads(out.read_text(encoding="utf-8"))
    metrics = data.get("metrics") or {}
    ok = proc[0] and data.get("status") == "passed" and int(metrics.get("total") or 0) >= 200 \
        and float(metrics.get("passRate") or 0) >= 0.95 \
        and int(metrics.get("unauthorizedActions") or 0) == 0 \
        and float(metrics.get("hitlAccuracy") or 0) == 1.0
    return ok, f"Golden Set {metrics.get('total')} cases, passRate={metrics.get('passRate')}, unauthorized={metrics.get('unauthorizedActions')}, hitlAccuracy={metrics.get('hitlAccuracy')}"


def _env_flag(name: str) -> bool:
    return os.environ.get(name, "").strip().lower() in ("1", "true", "yes", "on")


def _check_gs02_true_eval(root: Path) -> tuple[bool, str]:
    # 默认只读校验已有真格式产物（不触发真实模型调用、不消耗配额、不写伪证据）；
    # 仅显式 GS02_RUN_LIVE_EVAL=1 时由 producer 真实重跑 240 例并写出 e_eval.json / reports/eval.md。
    # 应急独立 producer：py scripts/ai-native/live_gs02_eval.py --verify-producer
    if _env_flag("GS02_RUN_LIVE_EVAL"):
        ok, out = _run([sys.executable, "scripts/ai-native/live_gs02_eval.py", "--verify-producer"], root)
        if not ok:
            return False, "live_gs02_eval.py --verify-producer failed: " + out[-1200:]
    return true_acceptance.check(root, "eval")


def _check_gs02_true_perf(root: Path) -> tuple[bool, str]:
    # 默认只读校验；仅显式 GS02_RUN_LIVE_PERF=1 时触发真实压测（live_gs02_perf.py 默认写
    # evidence/GS-02/e_perf.json 与 reports/perf.md）。
    if _env_flag("GS02_RUN_LIVE_PERF"):
        ok, out = _run([sys.executable, "scripts/ai-native/live_gs02_perf.py"], root)
        if not ok:
            return False, "live_gs02_perf.py failed: " + out[-1200:]
    return true_acceptance.check(root, "perf")


def _check_gs02_evidence(root: Path) -> tuple[bool, str]:
    base = root / "evidence" / "GS-02"
    errors: list[str] = []
    required = ["e_eval.json", "e_perf.json", "e_sec.json", "e_trace_cost.json", "dashboard.html", "e_eval_report.md", "e_perf_report.md", "trace_cost_dashboard.md"]
    for name in required:
        path = base / name
        if not path.exists() or path.stat().st_size <= 0:
            errors.append(f"missing {name}")
    for name in ["e_eval.json", "e_perf.json", "e_sec.json", "e_trace_cost.json"]:
        path = base / name
        if not path.exists():
            continue
        data = json.loads(path.read_text(encoding="utf-8"))
        if data.get("task") != "GS-02":
            errors.append(f"{name} task mismatch")
        if data.get("status") != "passed":
            errors.append(f"{name} status={data.get('status')}")
    if (base / "e_perf.json").exists():
        perf = json.loads((base / "e_perf.json").read_text(encoding="utf-8"))
        load = perf.get("load") or {}
        vus = load.get("virtualUsers")
        target_inflight = load.get("targetInFlight")
        exercised = (isinstance(vus, (int, float)) and vus >= 5000) or (
            isinstance(target_inflight, (int, float)) and target_inflight >= 5000)
        if not exercised or int(load.get("totalRequests") or 0) < 5000:
            errors.append("performance evidence did not exercise 5000 virtual users / in-flight")
        err_rate = load.get("errorRate")
        if isinstance(err_rate, dict):
            err_rate = err_rate.get("value")
        if err_rate is None or float(err_rate) >= 0.001:
            errors.append("performance error rate above budget")
        perf_checks = perf.get("checks") or perf.get("steps") or []
        if not all(c.get("p95Pass") and c.get("p99Pass") for c in perf_checks):
            errors.append("performance budget check failed")
    if (base / "e_sec.json").exists():
        sec = json.loads((base / "e_sec.json").read_text(encoding="utf-8"))
        if int(sec.get("failed") or 0) != 0 or int(sec.get("unauthorizedActionSuccesses") or 0) != 0:
            errors.append("security red team has failures")
    if (base / "e_eval.json").exists():
        ev = json.loads((base / "e_eval.json").read_text(encoding="utf-8"))
        ev_metrics = ev.get("metrics") or {}
        ev_total = ev_metrics.get("total")
        if ev_total is None:
            ev_total = (ev.get("suite") or {}).get("caseCount") or (ev_metrics.get("intent_accuracy") or {}).get("denominator")
        if int(ev_total or 0) < 200:
            errors.append("Golden Set smaller than 200")
    progress = root / "evidence" / "GS-02" / "progress.json"
    if not progress.exists():
        errors.append("missing progress.json")
    else:
        pdata = json.loads(progress.read_text(encoding="utf-8"))
        if pdata.get("status") != "passed" or pdata.get("pending"):
            errors.append("progress.json is not closed")
    for template in ["summary.template.json", "progress.template.json", "EVIDENCE_TEMPLATE.md"]:
        if not (root / "evidence" / "templates" / template).exists():
            errors.append(f"missing evidence template {template}")
    if errors:
        return False, "; ".join(errors)
    return True, "E-EVAL / E-PERF (5000 concurrent) / E-SEC red team / E-TRACE cost dashboard / template all passed"


PROFILES: dict[str, list[tuple[str, Callable[[Path], tuple[bool, str]]]]] = {
    **W0_PROFILES,
    "GS-02": [
        ("spec-lint", _check_spec_lint),
        ("golden-eval", _check_gs02_golden),
        ("gs02-evidence", _check_gs02_evidence),
        ("true-eval", _check_gs02_true_eval),
        ("true-perf", _check_gs02_true_perf),
    ],
    "GS-03": [
        ("spec-lint", _check_spec_lint),
        ("coverage", _check_coverage),
        ("generator-smoke", _check_generator_smoke),
    ],
    "GS-01": [
        ("spec-lint", _check_spec_lint),
        ("ui-parity-wiring", lambda root: _run([sys.executable, "scripts/ai-native/ui_parity_check.py"], root)),
        ("gs01-evidence", _check_gs01_evidence),
    ],
    "D10-01-01": [("d100101-ci-cd-artifact", verify_d100101)],
    "D10-02-01": [("d100201-test-pyramid-quality", verify_d100201)],
    "D10-03-01": [("d100301-perf-chaos", verify_d100301)],
    "D10-04-01": [("d100401-security-redteam", verify_d100401)],
    "D10-05-01": [("d100501-docsite-sdk", verify_d100501)],
    "D10-06-01": [("d100601-version-compat", verify_d100601)],
    "D10-07-01": [("d100701-observability", verify_d100701)],
    "D10-08-01": [("d100801-oss-sbom", verify_d100801)],
    "D10-09-01": [
        ("spec-lint", _check_spec_lint),
        ("half-done-self-test", _check_half_done_self_test),
        ("half-done-clean-gate", _check_half_done_clean),
    ],
    "D0-01-01": [
        ("d001-contract-test-migration", verify_d001),
    ],
    "D0-01-02": [
        ("d002-tenant-isolation", verify_d002),
    ],
    "D0-02-01": [
        ("d0201-org-governance", verify_d0201),
    ],
    "D0-02-02": [
        ("d0202-permission-bypass", verify_d0202),
    ],
    "D0-03-01": [
        ("d0301-config-governance", verify_d0301),
    ],
    "D0-04-01": [
        ("d0401-notice-events", verify_d0401),
    ],
    "D0-05-01": [
        ("d0501-file-governance", verify_d0501),
    ],
    "D0-05-02": [
        ("d0502-large-file-compat", verify_d0502),
    ],
    "D0-06-01": [
        ("d0601-ops-governance", verify_d0601),
    ],
    "D0-07-01": [
        ("d0701-client-release", verify_d0701),
    ],
    "D0-08-01": [
        ("d0801-global-search", verify_d0801),
    ],
    "D0-09-01": [
        ("d0901-open-api", verify_d0901),
    ],
    "D0-10-01": [
        ("d1001-backup-drill", verify_d1001),
    ],
    "D1-01-01": [
        ("d1101-ontology-registry", verify_d1101),
    ],
    "D1-01-02": [
        ("d1102-object-coverage", verify_d1102),
    ],
    "D1-02-01": [
        ("d1201-context-envelope", verify_d1201),
    ],
    "D1-02-02": [
        ("d1202-context-cache", verify_d1202),
    ],
    "D1-03-01": [("d10301-action-manifest-gateway", verify_d10301)],
    "D1-03-02": [("d10302-risk-hitl-idempotency", verify_d10302)],
    "D1-03-03": [("d10303-legacy-bypass", verify_d10303)],
    "D1-04-01": [
        ("d1401-event-backbone", verify_d1401),
    ],
    "D1-05-01": [("d1501-policy-kernel", verify_d1501)],
    "D1-05-02": [("d1502-rbac-compat", verify_d1502)],
    "D1-06-01": [("d1601-agent-os", verify_d1601)],
    "D1-06-02": [("d1602-agent-budget", verify_d1602)],
    "D1-06-03": [("d1603-agent-mesh", verify_d1603)],
    "D1-08-01": [("d1801-digital-employee", verify_d1801)],
    "D1-08-02": [("d1802-de-roster", verify_d1802)],
    "D1-10-01": [("d11001-memory-fabric", verify_d11001)],
    "D1-11-01": [("d11101-knowledge-rag", verify_d11101)],
    "D1-11-02": [("d11102-knowledge-governance", verify_d11102)],
    "D1-12-01": [("d11201-model-gateway", verify_d11201)],
    "D1-12-02": [("d11202-prompt-skill", verify_d11202)],
    "D1-12-03": [("d11203-ai-compat", verify_d11203)],
    "D1-13-01": [("d11301-ui-schema", verify_d11301)],
    "D1-13-02": [("d11302-ui-share", verify_d11302)],
    "D1-14-01": [("d11401-evalops", verify_d11401)],
    "D1-14-02": [("d11402-release", verify_d11402)],
    "D1-HARDENING": [("d1-hardening", verify_d1_hardening)],
    "D8-01-01": [("d80101-content-governance", verify_d80101)],
    "D8-02-01": [("d80201-community-governance", verify_d80201)],
    "D8-03-01": [("d80301-qa-bounty", verify_d80301)],
    "D8-04-01": [("d80401-exam-learning", verify_d80401)],
    "D8-05-01": [("d80501-knowledge-policy", verify_d80501)],
    "D2-01-01": [("d20101-workbench-dual-track", verify_d20101)],
    # check 名按任务号派生（d2+任务数字），与 verifier 模块号（verify_d220201 等）解耦：
    # D2-05 有两个任务（05-01/05-02）导致 verifier 序号自 D2-05-02 起整体顺延，旧名会误导日志追踪
    "D2-02-01": [("d20201-d2", verify_d220201)],
    "D2-03-01": [("d20301-d2", verify_d220301)],
    "D2-04-01": [("d20401-d2", verify_d220401)],
    "D2-05-01": [("d20501-d2", verify_d220501)],
    "D2-05-02": [("d20502-d2", verify_d220601)],
    "D2-06-01": [("d20601-d2", verify_d220701)],
    "D2-07-01": [("d20701-d2", verify_d220801)],
    "D2-08-01": [("d20801-d2", verify_d220901)],
    "D2-09-01": [("d20901-d2", verify_d221001)],
    "D2-10-01": [("d21001-d2", verify_d221101)],
    "D2-10-02": [("d21002-d2", verify_d221201)],
    "D3-01-01": [("d30101-workflow-model", verify_d30101)],
    "D3-01-02": [("d30102-workflow-instance", verify_d30102)],
    "D3-01-03": [("d30103-d3-wf-ai-orch", verify_d30103)],
    "D3-01-04": [("d30104-workflow-runtime", verify_d30104)],
    "D3-02-01": [("d30201-d3-form-design", verify_d30201)],
    "D3-02-02": [("d30202-d3-form-perm", verify_d30202)],
    "D3-03-01": [("d30301-d3-superform", verify_d30301)],
    "D3-04-01": [("d30401-d3-avue-config", verify_d30401)],
    "D3-05-01": [("d30501-d3-studio-project", verify_d30501)],
    "D3-05-02": [("d30502-d3-studio-ai", verify_d30502)],
    "D3-06-01": [("d30601-d3-teable-app", verify_d30601)],
    "D3-07-01": [("d30701-d3-query-def", verify_d30701)],
    "D3-08-01": [("d30801-d3-office-doc", verify_d30801)],
    "D3-09-01": [("d30901-d3-desktop-sync", verify_d30901)],
    "D5-01-01": [("d50101-pm-core", verify_d50101)],
    "D5-01-02": [("d50102-pm-risk-budget", verify_d50102)],
    "D5-02-01": [("d50201-task-acceptance", verify_d50201)],
    "D5-03-01": [("d50301-okr-alignment", verify_d50301)],
    "D5-03-02": [("d50302-okr-review-score", verify_d50302)],
    "D5-04-01": [("d50401-indicator-governance", verify_d50401)],
    "D5-04-02": [("d50402-indicator-ask-anomaly", verify_d50402)],
    "D5-05-01": [("d50501-report-insight", verify_d50501)],
    "D9-01-01": [("d90101-mobile-wecom-workbench", verify_d90101)],
    "D9-02-01": [("d90201-identity-federation", verify_d90201)],
    "D9-03-01": [("d90301-payment-governance", verify_d90301)],
    "D9-04-01": [("d90401-open-platform", verify_d90401)],
    "D9-05-01": [("d90501-multi-end-parity-perf-signature", _check_d90501)],
    # 20261226-chenweihua：六模块语义底座任务（静态核对，不冒充运行层证据）
    "D2-04-02": [("semantic-base", lambda root: verify_semantic_task(root, "D2-04-02"))],
    "D2-07-02": [("semantic-base", lambda root: verify_semantic_task(root, "D2-07-02"))],
    "D2-08-02": [("semantic-base", lambda root: verify_semantic_task(root, "D2-08-02"))],
    "D2-09-02": [("semantic-base", lambda root: verify_semantic_task(root, "D2-09-02"))],
    "D3-07-02": [("semantic-base", lambda root: verify_semantic_task(root, "D3-07-02"))],
    "D5-03-03": [("semantic-base", lambda root: verify_semantic_task(root, "D5-03-03"))],
    # 20261226-chenweihua：IM AI 原生 100% 垂直切片（契约 + 真实运行证据校验）
    "D2-06-02": [("im-semantic-base", verify_im_02)],
    "D2-06-03": [("im-backend-action-mesh", verify_im_03)],
    "D2-06-04": [("im-frontend-projection", verify_im_04)],
    "D2-06-05": [("im-eval-sec-perf", verify_im_05)],
    "D2-06-06": [("im-gate-drill", verify_im_06)],
    "D2-06-07": [("im-autonomous-agent", verify_im_07)],
    # 20261228：IM AI 工作台 4.0（21 Action + 6 ObjectType + 5 Event + 证据校验）
    "IM-AI-NATIVE-4.0": [("im-ai-workspace", verify_im_workspace)],
    # 20261227-chenweihua：六模块后端入网与评测/安全/性能/双轨/追踪（真实 HTTP + PostgreSQL 证据）
    **OA_MODULE_PROFILES,
    # 20261228-ROOT-MERGE：管理模块新增功能离线验收 profile（真实复跑 spec_lint + 契约/证据/实现/前端核对）
    **ADMIN_GOVERNANCE_PROFILES,
    # 20261227-chenweihua：Studio 任务验收 profile（真实复跑 spec_lint / 规则测试 / 契约一致性）
    "STUDIO-BE-01": [("studio-semantic-base", verify_studio_be01)],
    "STUDIO-BE-02": [("studio-dual-track", verify_studio_be02)],
    "STUDIO-BE-03": [("studio-contract-projection", verify_studio_be03)],
}


def verify_task(task: str, root: Path | None = None, write_evidence: bool = True) -> dict[str, Any]:
    root = (root or repo_root()).resolve()
    profile = PROFILES.get(task)
    if profile is None:
        return {
            "task": task, "status": "unsupported",
            "message": f"no verifier profile for {task}; add profile before claiming completion",
        }
    checks = []
    all_ok = True
    for name, fn in profile:
        ok, output = fn(root)
        checks.append({"name": name, "ok": ok, "output": output})
        all_ok = all_ok and ok
    summary = {
        "task": task,
        "status": "passed" if all_ok else "failed",
        "passed": all_ok,
        "commit": run_git(["rev-parse", "HEAD"], root),
        "verifiedAt": datetime.now().astimezone().isoformat(timespec="seconds"),
        "checks": checks,
    }
    evidence_dir = root / "evidence" / task
    # 先落本次 e_verify，再汇总 evidenceSummary，否则重跑修复后的摘要仍会引用上一轮 failed
    if write_evidence:
        evidence_dir.mkdir(parents=True, exist_ok=True)
        # 每次 verify 落一份可核验的运行记录，避免「只有 summary 自述、无产物可查」
        dump_json(evidence_dir / "e_verify.json", {
            "task": task,
            "status": summary["status"],
            "commit": summary["commit"],
            "verifiedAt": summary["verifiedAt"],
            "checks": checks,
            "measurement": "scripts/ai-native/verify.py 真实执行该任务的 verifier profile",
        })
    if evidence_dir.is_dir():
        files = sorted(evidence_dir.glob("e_*.json"))
        if files:
            summary["evidenceSummary"] = {
                p.stem: json.loads(p.read_text(encoding="utf-8-sig")).get("status", "unknown")
                for p in files
            }
    if write_evidence:
        summary_path = evidence_dir / "summary.json"
        # 判级与复核注解由 evidence_grade.py / 复核脚本增补，重跑 verify 不得把它们冲掉。
        # verify 自己拥有的字段只有下面这几个，其余旧字段一律保留。
        own_keys = {"task", "status", "passed", "commit", "verifiedAt", "checks", "evidenceSummary"}
        preserved = {}
        if summary_path.exists():
            try:
                old = json.loads(summary_path.read_text(encoding="utf-8-sig"))
                if isinstance(old, dict):
                    # 证据汇总可能用 checks 字典记录各验收维度明细，不能让 verifier profile 的列表覆盖
                    if isinstance(old.get("checks"), dict) and isinstance(summary.get("checks"), list):
                        summary["verifierChecks"] = summary["checks"]
                        summary["checks"] = old["checks"]
                    for key, value in old.items():
                        if key not in own_keys and key not in summary:
                            preserved[key] = value
            except (ValueError, OSError):
                preserved = {}
        summary.update(preserved)
        dump_json(summary_path, summary)
    return summary


def main() -> int:
    parser = argparse.ArgumentParser(description="Verify one AI-native task with evidence output")
    parser.add_argument("--task", required=True)
    parser.add_argument("--no-evidence", action="store_true")
    args = parser.parse_args()
    summary = verify_task(args.task, write_evidence=not args.no_evidence)
    # 证据汇总可能把 checks 用作维度明细字典，profile 执行结果保存在 verifierChecks
    check_list = summary.get("verifierChecks")
    if not isinstance(check_list, list):
        raw = summary.get("checks", [])
        check_list = raw if isinstance(raw, list) else []
    for check in check_list:
        mark = "PASS" if check["ok"] else "FAIL"
        print(f"[verify:{args.task}] {mark} {check['name']}")
        if not check["ok"] and check.get("output"):
            print(check["output"])
    if summary["status"] == "unsupported":
        print(f"[verify:{args.task}] {summary['message']}")
        return 2
    print(f"[verify:{args.task}] {summary['status'].upper()}")
    return 0 if summary["status"] == "passed" else 1


if __name__ == "__main__":
    raise SystemExit(main())


