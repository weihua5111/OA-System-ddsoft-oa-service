# -*- coding: utf-8 -*-
"""D3 workflow task real test/log/lint evidence runner (F-01).

Runs the real Maven test suites (with JaCoCo agent + report) for the workflow-related
modules and writes the following evidence files from actual captured output:

  evidence/<TASK>/e_tests.log   real Maven stdout/stderr with "$ cmd" / "exit=" headers
  evidence/<TASK>/e_lint.json   real spec_lint.lint_spec(spec/) result
  evidence/D3-RUNTIME/raw/d3-test-run.json  phase/exit summary

Credentials are read from environment variables only (D3_IT_PASSWORD required,
D3_IT_SIGNING_SECRET optional) and are never written to logs.
"""
from __future__ import annotations

import os
import shutil
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from datetime import datetime
from pathlib import Path
from typing import Any

SCRIPT_DIR = Path(__file__).resolve().parent
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

from common import dump_json, load_json, repo_root  # noqa: E402
from spec_lint import lint_spec  # noqa: E402

TASKS = ["D3-01-01", "D3-01-02", "D3-01-03", "D3-01-04"]

SYSTEM_TESTS = [
    "D3SliceAGatewayRemediationTest",
    "D3RealDbIntegrationTest",
    "D3WorkflowRuntimeRemediationTest",
    "D3WorkflowRealDbIntegrationTest",
    "D3WorkflowActionMeshOutboxTest",
    "D3WorkflowModelActionServiceTest",
    "D3WorkflowInstanceActionServiceTest",
    "D3WfAiOrchestrationActionServiceTest",
    "D3ControllerMockMvcTest",
    "D3WorkflowHttpSecurityTest",
    "ActionGatewayActionServiceTest",
    "ActionGatewayActionServiceCoverageTest",
    "ActionGatewayControllerTest",
    "EventBackboneActionServiceTest",
    "EventBackboneActionServiceCoverageTest",
    "D3ActionSupportTest",
    "D3ClassicRestAuditTest",
    "D3SecuritySupportTest",
    "AbstractD3SliceServiceCoverageTest",
    "D3WorkflowIdempotencyConflictTest",
    "ActionGatewayIdempotencyHttpTest",
    "D3WorkflowParityRealDbTest",
    "AiNativeAuditControllerTest",
    "ActionGatewayRunConfirmedTest",
]
WORKAI_TESTS = [
    "AiKernelCapabilitiesTest",
    "WorkflowCompensationDrillTest",
    "WorkflowRuntimeRealDbCapabilityTest",
    "WorkflowRuntimePerfSmokeTest",
    "OaD3WorkflowSliceACapabilitiesTest",
    "OaCapabilitySupportTest",
    "WorkflowFormPrefillCapabilityTest",
    "WorkflowPrecheckCapabilityTest",
    "WorkflowPrecheckRulesTest",
    "WorkflowTaskBriefCapabilityTest",
    "WorkflowRouteEvaluateCapabilityTest",
    "WorkflowRiskRoutingEngineTest",
    "WorkflowAutoApproveCapabilityTest",
    "WorkflowAutoApproveRollbackCapabilityTest",
    "WorkflowPostDispatchCapabilityTest",
    "WorkflowPostStatusCapabilityTest",
    "WorkflowPostApprovalServiceTest",
    "WorkflowCapabilityCoverageGapTest",
]
WORKFLOW_API_TESTS = ["ProcessInstanceControllerStartAuditTest"]
SERVER_TESTS = [
    "WorkflowReadActionExtensionTest",
    "OaActionGatewayImplCoverageExtensionTest",
    "WorkflowWriteCrossTenantRealDbTest",
    "WorkflowRuntimeParityRealDbTest",
    "D3WorkflowSliceAActionExtensionTest",
    "StudioActionGatewayTest",
    "OaActionGatewayImplExecuteTest",
    "OaActionGatewayRunAsTest",
    "WorkflowFormPrefillActionExtensionTest",
    "WorkflowPrecheckActionExtensionTest",
    "WorkflowTaskBriefActionExtensionTest",
    "WorkflowRiskActionExtensionTest",
    "WorkflowPostActionExtensionTest",
]

# 注意：改动涉及的模块必须放进同一个 -pl reactor，否则 Maven 会解析 ~/.m2 里旧版本的
# 兄弟模块 jar（例如 flowengine-system 依赖 flowengine-workai-domain 的 WaRunConfirmationPort，
# 单列 system 时会取到旧 jar 报 cannot find symbol）。这里把本轮改动过的 workai 模块一并纳入。
PHASES = [
    {
        "name": "system-workflow-tests",
        "reactor": [
            "flowengine-common/flowengine-common-satoken",
            "flowengine-workai-domain", "flowengine-modules/flowengine-system",
        ],
        "report_module": "flowengine-modules/flowengine-system",
        "tests": ",".join(SYSTEM_TESTS),
        "surefire_report_dirs": ["flowengine-modules/flowengine-system/target/surefire-reports"],
    },
    {
        "name": "workai-capability-tests",
        "reactor": [
            "flowengine-common/flowengine-common-satoken",
            "flowengine-workai-domain", "flowengine-workai-infrastructure",
        ],
        "report_module": "flowengine-workai-infrastructure",
        "tests": ",".join(WORKAI_TESTS),
        "surefire_report_dirs": ["flowengine-workai-infrastructure/target/surefire-reports"],
    },
    {
        "name": "workflow-api-controller-tests",
        "reactor": [
            "flowengine-common/flowengine-common-satoken",
            "flowengine-workai-domain", "flowengine-modules/flowengine-system",
            "flowengine-workflow-api",
        ],
        # workflow-api 仅依赖 system/domain；未改动的 workai 兄弟模块不必进入本阶段 reactor
        "report_module": "flowengine-workflow-api",
        "tests": ",".join(WORKFLOW_API_TESTS),
        "surefire_report_dirs": ["flowengine-workflow-api/target/surefire-reports"],
    },
    {
        "name": "server-gateway-workflow-tests",
        "reactor": [
            "flowengine-common/flowengine-common-satoken",
            "flowengine-workai-domain", "flowengine-workai-infrastructure",
            "flowengine-workai-application", "flowengine-workai-api",
            "flowengine-modules/flowengine-system", "flowengine-workflow-api",
            "flowengine-server",
        ],
        "report_module": "flowengine-server",
        "tests": ",".join(SERVER_TESTS),
        "surefire_report_dirs": ["flowengine-server/target/surefire-reports"],
    },
]


def _now() -> str:
    return datetime.now().astimezone().isoformat(timespec="seconds")


def _mvn() -> str:
    explicit = os.environ.get("D3_MVN") or os.environ.get("MAVEN_CMD")
    if explicit and Path(explicit).exists():
        return explicit
    for name in ("mvn.cmd", "mvn.bat", "mvn"):
        found = shutil.which(name)
        if found:
            return found
    raise SystemExit("mvn not found; set D3_MVN to maven executable")


def _run(cmd: list[str], cwd: Path, env: dict[str, str], timeout: int = 2400) -> tuple[int, str, str]:
    started = _now()
    try:
        p = subprocess.run(cmd, cwd=str(cwd), env=env, capture_output=True, text=True,
                           encoding="utf-8", errors="replace", timeout=timeout)
        rc, out, err = p.returncode, p.stdout or "", p.stderr or ""
    except subprocess.TimeoutExpired as exc:
        rc = 124
        out = (exc.stdout or "") if isinstance(exc.stdout, str) else ""
        err = f"TIMEOUT after {timeout}s"
    finished = _now()
    block = (
        f"$ {' '.join(cmd)}\n"
        f"startedAt={started} finishedAt={finished} exit={rc}\n"
        f"--- stdout ---\n{out}\n--- stderr ---\n{err}\n"
    )
    return rc, block, finished


def _surefire_summary(root: Path, dirs: list[str], selected: list[str], not_before: float) -> dict[str, Any]:
    """Collect surefire reports only for the test classes selected in this phase and
    written after the phase started (stale reports from earlier runs are ignored)."""
    summary: dict[str, Any] = {}
    wanted = {s.strip() for s in selected if s.strip()}
    for rel_dir in dirs:
        directory = root / rel_dir
        if not directory.is_dir():
            continue
        for xml_path in sorted(directory.glob("TEST-*.xml")):
            try:
                if xml_path.stat().st_mtime < not_before:
                    continue
                suite = ET.parse(xml_path).getroot()
            except (ET.ParseError, OSError):
                continue
            name = xml_path.stem[len("TEST-"):]
            simple = name.rsplit(".", 1)[-1]
            if simple not in wanted:
                continue
            summary[name] = {
                "tests": int(suite.attrib.get("tests", 0) or 0),
                "failures": int(suite.attrib.get("failures", 0) or 0),
                "errors": int(suite.attrib.get("errors", 0) or 0),
                "skipped": int(suite.attrib.get("skipped", 0) or 0),
                "report": str(xml_path.relative_to(root)).replace("\\", "/"),
            }
    return summary


def main() -> int:
    root = repo_root()
    mvn = _mvn()
    if not os.environ.get("D3_IT_PASSWORD"):
        print("ERROR: D3_IT_PASSWORD env var is required (never written to logs)", file=sys.stderr)
        return 2
    env = os.environ.copy()
    env["D3_IT_SIGNING_SECRET"] = env.get("D3_IT_SIGNING_SECRET") or "d3-it-signing-secret-local-2026"
    env["D3_WF_REPORT_DIR"] = str(root / "evidence" / "D3-RUNTIME" / "raw")

    started_at = _now()
    log_blocks: list[str] = [
        f"D3 workflow real test run generatedAt={started_at}",
        f"root={root}",
        "credentials: D3_IT_PASSWORD / D3_IT_SIGNING_SECRET 仅由环境变量注入（值未记录）",
        "maven: -o (offline); 未执行 mvn clean；未重启/未停止任何运行中进程",
        "",
    ]
    phases_out: list[dict[str, Any]] = []
    overall_rc = 0

    for phase in PHASES:
        reactor = ",".join(phase["reactor"])
        test_cmd = [
            mvn, "-f", str(root / "pom.xml"), "-o", "-q",
            "-pl", reactor,
            "test-compile", "jacoco:prepare-agent", "surefire:test",
            "-Dtest=" + phase["tests"],
            "-DfailIfNoTests=false", "-Dsurefire.failIfNoSpecifiedTests=false",
        ]
        report_cmd = [
            mvn, "-f", str(root / "pom.xml"), "-o", "-q",
            "-pl", phase["report_module"], "jacoco:report",
        ]
        print(f"[run] {phase['name']} ...", flush=True)
        # 重置该模块的 jacoco.exec：prepare-agent 默认 append=true，不清空会把历次运行（含其它会话）
        # 的执行数据累计进来，导致覆盖率口径不可复现。仅清理构建产物，不影响源码/运行中进程。
        exec_file = root / phase["report_module"] / "target" / "jacoco.exec"
        if exec_file.is_file():
            exec_file.unlink()
            log_blocks.append(f"jacoco.exec reset before phase {phase['name']}: {exec_file.relative_to(root)}")
        phase_start = time.time() - 2.0
        rc_test, block_test, finished_test = _run(test_cmd, root, env)
        log_blocks.append(f"==== phase: {phase['name']} (test) ====\n{block_test}\n")
        rc_report, block_report, finished_report = _run(report_cmd, root, env)
        log_blocks.append(f"==== phase: {phase['name']} (jacoco-report) ====\n{block_report}\n")
        surefire = _surefire_summary(root, phase["surefire_report_dirs"], phase["tests"].split(","), phase_start)
        phases_out.append({
            "name": phase["name"],
            "testCommand": " ".join(test_cmd),
            "testExit": rc_test,
            "reportCommand": " ".join(report_cmd),
            "reportExit": rc_report,
            "finishedAt": finished_report,
            "surefire": surefire,
        })
        print(f"[run] {phase['name']} test_rc={rc_test} report_rc={rc_report}", flush=True)
        if rc_test != 0:
            overall_rc = rc_test
            log_blocks.append(f"RUN ABORTED after phase {phase['name']} exit={rc_test}\n")
            break
        if rc_report != 0:
            overall_rc = rc_report
            break

    # e_lint.json from real spec_lint execution
    lint = lint_spec(root / "spec")
    lint_body_common = {
        "check": "E_LINT",
        "status": "passed" if lint.get("ok") else "failed",
        "executed": True,
        "executionKind": "static-lint",
        "generatedAt": _now(),
        "ok": bool(lint.get("ok")),
        "counts": lint.get("counts"),
        "errors": lint.get("errors", []),
        "warnings": lint.get("warnings", []),
        "method": "scripts/ai-native/run_d3_workflow_tests.py 内实时执行 spec_lint.lint_spec(spec/)（与 spec_lint.py 同一实现）",
    }
    log_text = "\n".join(log_blocks) + f"\n==== overall exit={overall_rc} finishedAt={_now()} ====\n"
    for task in TASKS:
        out = root / "evidence" / task
        out.mkdir(parents=True, exist_ok=True)
        dump_json(out / "e_lint.json", {"task": task, **lint_body_common})
        (out / "e_tests.log").write_text(log_text, encoding="utf-8", newline="\n")

    raw_dir = root / "evidence" / "D3-RUNTIME" / "raw"
    raw_dir.mkdir(parents=True, exist_ok=True)
    dump_json(raw_dir / "d3-test-run.json", {
        "test": "D3-workflow-real-test-run",
        "startedAt": started_at,
        "finishedAt": _now(),
        "overallExit": overall_rc,
        "phases": phases_out,
        "eLintOk": bool(lint.get("ok")),
        "eLintCounts": lint.get("counts"),
        "eTestsLogTasks": TASKS,
        "credentialsRecorded": False,
    })
    print(f"[run] overall_rc={overall_rc} lint_ok={lint.get('ok')}", flush=True)
    return overall_rc


if __name__ == "__main__":
    raise SystemExit(main())
