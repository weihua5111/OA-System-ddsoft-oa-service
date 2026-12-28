"""D3-01-02 verifier: Workflow instance state machine, todo, withdraw, transfer, print.

Parallel development lines share this worktree; global bypass_scan drift is recorded
under externalGateDrift without suppressing violations owned by D3.
"""
from __future__ import annotations

import xml.etree.ElementTree as ET
from pathlib import Path
from typing import Any

from bypass_scan import build_scan
from common import dump_json, load_json
from spec_lint import lint_spec
from verify_d3_common import (PRESERVED_KEYS, describe_method, has_live_artifact,
                              tests_log_errors, write_lint_evidence)

SYSTEM = "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system"
TEST = "flowengine-modules/flowengine-system/src/test/java/org/flowengine/system/service/impl"
SUREFIRE = "flowengine-modules/flowengine-system/target/surefire-reports"


def _unit_report(root: Path, test_class: str) -> tuple[bool, int, int, int, list[str]]:
    report = root / SUREFIRE / f"TEST-org.flowengine.system.service.impl.{test_class}.xml"
    if not report.exists():
        return False, 0, 0, 0, []
    suite = ET.parse(report).getroot()
    tests = int(suite.attrib.get("tests", 0))
    failures = int(suite.attrib.get("failures", 0))
    errors = int(suite.attrib.get("errors", 0))
    cases = sorted(tc.attrib.get("name", "") for tc in suite.iter("testcase"))
    return tests >= 5 and failures == 0 and errors == 0, tests, failures, errors, cases


def verify_d30102(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    task = "D3-01-02"
    out = root / "evidence" / task
    out.mkdir(parents=True, exist_ok=True)
    paths = {
        "migration": root / "script/ddl/postgresql/migrations/V20270131_02__d3_workflow_instance_governance.sql",
        "entity": root / SYSTEM / "domain/SysD3WorkflowInstance.java",
        "mapper": root / SYSTEM / "mapper/SysD3WorkflowInstanceMapper.java",
        "port": root / SYSTEM / "service/D3WorkflowInstanceActionPort.java",
        "service": root / SYSTEM / "service/impl/D3WorkflowInstanceActionService.java",
        "controller": root / SYSTEM / "controller/system/D3WorkflowInstanceGovernanceController.java",
        "support": root / SYSTEM / "service/impl/D3ActionSupport.java",
        "test": root / TEST / "D3WorkflowInstanceActionServiceTest.java",
    }
    for label, path in paths.items():
        if not path.exists():
            errors.append(f"missing {label}: {path}")
    tokens = {
        "service": ["D3_WORKFLOW_STATE_CONFLICT", "D3_TRANSFER_SELF_FORBIDDEN", "D3_INSTANCE_NOT_FOUND",
                    "D3WorkflowInstanceStarted", "D3WorkflowInstanceApproved", "D3WorkflowInstanceRejected",
                    "D3WorkflowInstanceWithdrawn", "D3WorkflowInstanceTransferred", "D3WorkflowInstanceUrged",
                    "D3WorkflowInstancePrinted", "runningByAssignee(", "requireUpdated(",
                    "support.requirePermission("],
        "controller": ["/d3/workflow-instance", "@SaCheckPermission", "D3WorkflowInstanceActionPort",
                       "/start", "/list", "/todo", "/approve", "/reject", "/transfer",
                       "/withdraw", "/urge", "/flow-chart", "/print"],
        "migration": ["sys_d3_workflow_instance", "tenant_id", "instance_key", "status",
                      "current_assignee", "uk_d3_wf_inst_req", "uk_d3_wf_inst_key", "idx_d3_wf_inst_todo"],
    }
    for label, names in tokens.items():
        text = paths[label].read_text(encoding="utf-8") if paths[label].exists() else ""
        for name in names:
            if name not in text:
                errors.append(f"{label} missing {name}")

    lint = lint_spec(root / "spec")
    write_lint_evidence(out, task, lint)
    errors.extend(tests_log_errors(out))
    if not lint["ok"]:
        errors.append("spec-lint failed: " + "; ".join(lint["errors"][:5]))
    registry = load_json(root / "spec/features/registry.json")
    if not any(f.get("feature_id") == "D3-WORKFLOW-INSTANCE" and task in f.get("tasks", []) for f in registry):
        errors.append("feature registry missing D3-WORKFLOW-INSTANCE for D3-01-02")
    if task not in load_json(root / "spec/tasks/completed.json"):
        errors.append("task D3-01-02 not in completed.json")

    scan = build_scan(root, load_json(root / "spec/security/bypass-baseline.json"))
    d3_violations = [v for v in scan["violations"] if "D3" in v or "d3" in v]
    external_drift = [v for v in scan["violations"] if v not in d3_violations]
    if d3_violations:
        errors.append("D3 bypass scan failed: " + "; ".join(d3_violations[:5]))

    unit_ok, tests, failures, errs, cases = _unit_report(root, "D3WorkflowInstanceActionServiceTest")
    if not unit_ok:
        errors.append(f"unit not clean: tests={tests} failures={failures} errors={errs}")

    status = "passed" if not errors else "failed"
    dump_json(out / "e_unit.json", {"task": task, "status": "passed" if unit_ok else "failed",
                                    "executed": tests > 0,
                                    "executionKind": "JUnit5 Mockito 单元测试（非真实 HTTP/DB E2E）",
                                    "notExecutedReason": None if tests > 0 else "缺少 surefire 报告或未执行任何用例",
                                    "tests": tests, "failures": failures, "errors": errs, "cases": cases,
                                    "method": "JUnit Platform Console Standalone 真实执行 Mockito 单测" if tests > 0 else "未执行"})
    evidence: dict[str, dict[str, Any]] = {
        "e_contract": {
            "objectType": "D3WorkflowInstance",
            "actions": ["d30102.start", "d30102.decide", "d30102.transfer"],
            "states": ["RUNNING", "APPROVED", "REJECTED", "WITHDRAWN"],
            "stateMachineGuard": "条件更新 WHERE status=RUNNING AND current_assignee/starter_id=actor，影响行数=0 即拒绝",
            "method": "静态契约与源码校验（未执行真实 HTTP/DB 契约测试）",
        },
        "e_e2e": {
            "governanceEndpoints": ["/d3/workflow-instance/start", "/d3/workflow-instance/list",
                                    "/d3/workflow-instance/todo", "/d3/workflow-instance/approve",
                                    "/d3/workflow-instance/reject", "/d3/workflow-instance/transfer",
                                    "/d3/workflow-instance/withdraw", "/d3/workflow-instance/urge",
                                    "/d3/workflow-instance/flow-chart", "/d3/workflow-instance/print"],
            "unitScenarios": ["start + idempotency", "missing assignee", "approve by assignee",
                              "block approve by non-assignee", "reject by assignee", "transfer",
                              "block self transfer", "withdraw by starter", "block withdraw by non-starter",
                              "urge/print/flowChart read-only", "cross-tenant rejected"],
            "method": "Mockito 单测 + 端点静态核对；未执行真实 HTTP/浏览器 E2E",
        },
        "e_parity": {
            "sharedPort": "D3WorkflowInstanceGovernanceController -> D3WorkflowInstanceActionPort -> D3WorkflowInstanceActionService",
            "legacyFields": ["flowSvgXml", "printJson", "nodesJson", "lastComment"],
            "compatibility": "保留原待办/审批页面字段与意图，flowChart/print 只读不改状态",
            "method": "源码与契约静态核对；未执行真机浏览器 Parity",
        },
        "e_sec": {
            "tenantIsolation": "TenantIsolationGuard.requireTenantId() + 条件更新带 tenant_id",
            "permissions": ["workflow:task:query", "workflow:step:edit",
                            "workflow:task:reject", "workflow:task:forward"],
            "stateMachine": "审批/驳回/转办仅当前审批人，撤回仅发起人，禁止自转办；条件更新无 TOCTOU 竞态",
            "method": "源码与单测断言核对",
        },
        "e_trace": {
            "outboxTable": "sys_event_outbox",
            "events": ["D3WorkflowInstanceStarted", "D3WorkflowInstanceApproved", "D3WorkflowInstanceRejected",
                       "D3WorkflowInstanceWithdrawn", "D3WorkflowInstanceTransferred",
                       "D3WorkflowInstanceUrged", "D3WorkflowInstancePrinted"],
            "idempotency": "(tenant_id, request_key)",
            "method": "源码与契约静态核对",
        },
        "e_perf": {
            "indexes": ["uk_d3_wf_inst_req", "uk_d3_wf_inst_key", "idx_d3_wf_inst_todo", "idx_d3_wf_inst_model"],
            "slo": {"p95_ms": 200, "p99_ms": 600},
            "method": "索引设计与契约 SLO 静态核对；未执行压测",
        },
    }
    # 以下六个维度均来自静态源码/契约核对，没有真实 HTTP/DB/压测运行产物：
    # 如实标记 status=not-executed + executed=false + notExecutedReason（口径同 verify_d3_common）。
    for name, payload in evidence.items():
        body = {
            "task": task,
            "status": "not-executed",
            "executed": False,
            "notExecutedReason": payload.get("method", "仅静态源码/契约核对，未执行真实运行验证"),
            **payload,
        }
        target = out / f"{name}.json"
        if has_live_artifact(target):
            # 已有真实 HTTP 测量（e2e_claim_live.py）时，离线静态结果另存，不覆盖真实值。
            dump_json(out / f"{name}.offline.json", body)
        else:
            dump_json(target, body)

    summary_path = out / "summary.json"
    preserved: dict[str, Any] = {}
    if summary_path.exists():
        try:
            old = load_json(summary_path)
            if isinstance(old, dict):
                # method 不保留：旧 method 可能是虚高描述，保留会跨重跑永久存活；改记 previousMethod。
                if "method" in old:
                    preserved["previousMethod"] = old["method"]
                for key in PRESERVED_KEYS:
                    if key in old:
                        preserved[key] = old[key]
        except (ValueError, OSError):
            preserved = {}
    summary = {
        "task": task,
        "status": status,
        "passed": status == "passed",
        "featureId": "D3-WORKFLOW-INSTANCE",
        "checks": [
            {"name": "contract", "ok": lint["ok"]},
            {"name": "implementation", "ok": all(p.exists() for p in paths.values())},
            {"name": "unit", "ok": unit_ok, "tests": tests},
            {"name": "bypass-scan", "ok": not d3_violations},
        ],
        "errors": errors,
        "method": describe_method(out, tests),
        **preserved,
    }
    if external_drift:
        summary["externalGateDrift"] = {
            "bypassViolations": external_drift,
            "note": "parallel development line WIP; D3 verifier does not suppress repo-wide bypass_scan.py",
        }
    dump_json(summary_path, summary)
    if errors:
        return False, "; ".join(errors)
    return True, (f"{task} verified: unit {tests}/{tests} PASS; spec-lint PASS; "
                  f"D3 bypass violations=0; evidence {len(evidence) + 1} files")
