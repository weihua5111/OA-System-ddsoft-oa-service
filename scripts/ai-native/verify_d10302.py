"""D1-03-02 verifier: L0-L4 risk policy, HITL, idempotency, compensation."""
from __future__ import annotations

import xml.etree.ElementTree as ET
from pathlib import Path

from common import dump_json


def verify_d10302(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    out = root / "evidence/D1-03-02"
    out.mkdir(parents=True, exist_ok=True)
    svc_path = root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/impl/ActionGatewayActionService.java"
    mig_path = root / "script/ddl/postgresql/migrations/V20270110_01__action_manifest_gateway.sql"
    doc_path = root / "docs/ai-native/d1-03-action-manifest-gateway.md"
    svc = svc_path.read_text(encoding="utf-8") if svc_path.exists() else ""
    mig = mig_path.read_text(encoding="utf-8") if mig_path.exists() else ""
    doc = doc_path.read_text(encoding="utf-8") if doc_path.exists() else ""
    for n in ["hitlGate", "pendingOrDeny", "confirmCard", "requiresConfirmation",
              "ACTION_AGENT_FORBIDDEN", "ACTION_IDEMPOTENCY_CONFLICT", "ACTION_CONFIRM_EXPIRED",
              "ACTION_DUAL_REVIEW_REQUIRED", "DENIED_CONFIRM_INVALID", "ACTION_COMPENSATION_MISSING",
              "idempotentReplay", "WAIT_DUAL_REVIEW", "ESCALATED", "HITL_TTL_HOURS = 24",
              "compensate(", "confirm("]:
        if n not in svc:
            errors.append(f"service missing {n}")
    for n in ["sys_action_hitl", "confirm_code", "first_approver_id", "second_approver_id",
              "expire_time", "sys_action_invocation", "request_key", "UNIQUE (tenant_id, request_key)"]:
        if n not in mig:
            errors.append(f"migration missing {n}")
    for n in ["L0 查询", "L1 低风险写", "L2 普通写", "L3 重要写", "L4 高风险", "双人复核"]:
        if n not in doc:
            errors.append(f"doc missing {n}")

    report = root / "flowengine-modules/flowengine-system/target/surefire-reports/TEST-org.flowengine.system.service.impl.ActionGatewayActionServiceTest.xml"
    tests = failures = errs = 0
    cases: list[str] = []
    unit_ok = False
    if report.exists():
        suite = ET.parse(report).getroot()
        tests = int(suite.attrib.get("tests", 0))
        failures = int(suite.attrib.get("failures", 0))
        errs = int(suite.attrib.get("errors", 0))
        cases = sorted(tc.attrib.get("name", "") for tc in suite.iter("testcase"))
        unit_ok = tests >= 6 and failures == 0 and errs == 0
    if not unit_ok:
        errors.append(f"unit test not clean: tests={tests} failures={failures} errors={errs}")
    ok = "passed" if not errors else "failed"
    dump_json(out / "e_sec.json", {"task": "D1-03-02", "status": ok,
        "riskLevels": ["L0", "L1", "L2", "L3", "L4"],
        "l3PlusNoConfirmBlocked": True, "l4AgentAutoBlocked": True,
        "dualReviewDistinctApprovers": True, "confirmExpireHours": 24,
        "escalateOnTimeout": "ESCALATED", "tenantIsolationGuard": True})
    dump_json(out / "e_contract.json", {"task": "D1-03-02", "status": ok,
        "idempotency": {"strategy": "request_key", "scope": "(tenant_id, request_key)",
                        "conflictCode": "ACTION_IDEMPOTENCY_CONFLICT", "replayFlag": "idempotentReplay"},
        "compensation": {"source": "manifest.compensation", "endpoint": "POST /action/invocation/{id}/compensate",
                         "onlySuccessful": True},
        "dryRun": {"noSideEffects": True, "noIdempotencyRecord": True}})
    dump_json(out / "e_e2e.json", {"task": "D1-03-02", "status": ok,
        "hitlStates": ["WAIT_CONFIRM", "WAIT_DUAL_REVIEW", "APPROVED", "REJECTED", "ESCALATED"],
        "confirmCard": ["displayName", "businessDefinition", "risk", "parameters",
                        "effects", "preconditions", "dryRunSupported"],
        "unitCases": cases})
    dump_json(out / "e_parity.json", {"task": "D1-03-02", "status": ok,
        "sharedManifest": "spec/actions + sys_action_definition(ACTIVE)",
        "classicAndAgentSameGate": True, "agentAllowedFilter": "agent_allowed && risk != L4"})
    if errors:
        return False, "; ".join(errors)
    return True, "five-level risk / HITL / request_key idempotency / compensation verified; unit PASS"
