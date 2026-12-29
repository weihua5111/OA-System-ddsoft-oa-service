"""D3-01-04 verifier: workflow runtime AI-native capability layer (WORKFLOW-RUNTIME).

Covers the 10 registered `workflow.*` actions:
  read  : workflow.todo.list / done.list / initiated.list / inst.detail
  write : workflow.instance.start / withdraw, workflow.task.approve / reject / transfer
  ai    : workflow.ai.step (L1 delegation -> AgentOsTask)

The verifier itself does NOT fabricate runtime measurements. It checks:
  * registry + completed.json registration, spec-lint, D3 bypass scan;
  * handler source tokens for the 4 read + 5 write capabilities;
  * real-runtime evidence exists and every evidence file is `status=passed`
    (produced by collect_d3_runtime_evidence.py from raw PostgreSQL / surefire outputs);
  * required surefire reports (real PostgreSQL capability test, Action Mesh outbox test,
    concurrency perf smoke) are clean;
  * e_binding.json (action_binding_check.py) passed;
  * WORKFLOW-RUNTIME declared gates satisfy the high-risk matrix (validate_record_gates).

Parallel development lines share this worktree; global bypass_scan drift is recorded
under externalGateDrift without suppressing violations owned by D3.
"""
from __future__ import annotations

import xml.etree.ElementTree as ET
from pathlib import Path

from bypass_scan import build_scan
from common import dump_json, load_json
from spec_lint import GateEvaluator, lint_spec, load_gates_config, validate_record_gates
from verify_d3_common import (PRESERVED_KEYS, describe_method, tests_log_errors,
                              write_lint_evidence)

FEATURE_ID = "WORKFLOW-RUNTIME"
TASK = "D3-01-04"
HANDLERS = "flowengine-workai-infrastructure/src/main/java/org/flowengine/workai/infrastructure/capability/handlers"
SYSTEM_SUREFIRE = "flowengine-modules/flowengine-system/target/surefire-reports"
WORKAI_SUREFIRE = "flowengine-workai-infrastructure/target/surefire-reports"
REQUIRED_SUREFIRE = {
    "flowengine-workai-infrastructure/target/surefire-reports/TEST-org.flowengine.workai.infrastructure.capability.handlers.WorkflowRuntimeRealDbCapabilityTest.xml": 2,
    "flowengine-modules/flowengine-system/target/surefire-reports/TEST-org.flowengine.system.service.impl.D3WorkflowActionMeshOutboxTest.xml": 2,
    "flowengine-workai-infrastructure/target/surefire-reports/TEST-org.flowengine.workai.infrastructure.capability.handlers.WorkflowRuntimePerfSmokeTest.xml": 1,
}
REQUIRED_RAW = [
    "D3-01-04-read-capabilities.json",
    "D3-01-04-write-capabilities.json",
    "D3-01-04-capability-branches.json",
    "D3-01-04-action-mesh-outbox.json",
    "D3-01-04-action-mesh-outbox-actions.json",
    "D3-01-04-compensation-drill.json",
    "D3-01-04-write-cross-tenant.json",
    "D3-01-04-http-security.json",
    "D3-01-04-security.json",
    "D3-01-04-concurrency-same-key.json",
    "D3-01-04-dry-run.json",
    "D3-01-04-fault-injection.json",
    "D3-01-04-audit-trace.json",
    "D3-01-04-ai-step-outbox.json",
    "D3-01-04-perf-smoke.json",
    "D3-01-04-http-perf.json",
    "D3-01-04-idempotency-conflict.json",
    "D3-01-04-parity.json",
    "D3-01-04-audit-security.json",
]
PARITY_ACTION = "workflow.instance.start"
REQUIRED_EVIDENCE = {
    "e_unit.json", "e_contract.json", "e_sec.json", "e_trace.json",
    "e_perf.json", "e_parity.json", "e_binding.json", "e_eval.json",
    "e_lint.json",
}
HANDLER_TOKENS = {
    "OaWorkflowCapabilities.java": [
        "workflow.initiated.list", "workflow.inst.detail", "starter = :uidText",
        # 实例维度任务计数：实现已重构为租户隔离 + 参与人判定（t.proc_inst_id = :inst），
        # 故按语义片段校验（对旧实现 `WHERE proc_inst_id = :inst` 同样命中）。
        "proc_inst_id = :inst", "无权查看该流程实例",
    ],
    "WorkflowTodoCapability.java": ["workflow.todo.list", "assignee = :uid", "status IN (0, 1)"],
    "WorkflowDoneCapability.java": ["workflow.done.list", "assignee = :uid", "status IN (2, 3)"],
    "OaWorkflowWriteCapabilities.java": [
        "workflow.instance.start", "workflow.task.approve", "workflow.task.reject",
        "workflow.instance.withdraw", "workflow.task.transfer",
        "流程写操作网关未装配", "targetUserId 必须是数字员工ID",
    ],
}


def _raw_content_errors(name: str, data: dict) -> list[str]:
    """对关键 raw 做内容级校验（存在性 ≠ 通过）。"""
    errors: list[str] = []
    if name == "D3-01-04-idempotency-conflict.json":
        if data.get("action") != PARITY_ACTION:
            errors.append(f"{name}: action={data.get('action')!r}, expected {PARITY_ACTION!r}")
        if data.get("conflictCode") != "ACTION_IDEMPOTENCY_CONFLICT":
            errors.append(f"{name}: conflictCode={data.get('conflictCode')!r}, expected 'ACTION_IDEMPOTENCY_CONFLICT'")
        if data.get("expectedHttpStatus") != 409:
            errors.append(f"{name}: expectedHttpStatus={data.get('expectedHttpStatus')!r}, expected 409")
        if data.get("sameKeyDifferentParamsConflict") is not True:
            errors.append(f"{name}: sameKeyDifferentParamsConflict={data.get('sameKeyDifferentParamsConflict')!r}, expected True")
        if data.get("executorCalls") != 1:
            errors.append(f"{name}: executorCalls={data.get('executorCalls')!r}, expected 1 (second call must not execute)")
        if data.get("businessRowsBefore") != data.get("businessRowsAfter"):
            errors.append(f"{name}: businessRowsBefore={data.get('businessRowsBefore')!r} != businessRowsAfter={data.get('businessRowsAfter')!r}")
        if data.get("outboxRowsBefore") != data.get("outboxRowsAfter"):
            errors.append(f"{name}: outboxRowsBefore={data.get('outboxRowsBefore')!r} != outboxRowsAfter={data.get('outboxRowsAfter')!r}")
    elif name == "D3-01-04-audit-security.json":
        if data.get("unauthorizedHttpStatus") != 401:
            errors.append(f"{name}: unauthorizedHttpStatus={data.get('unauthorizedHttpStatus')!r}, expected 401")
        if data.get("forbiddenHttpStatus") != 403 or data.get("forbiddenWithoutPermission") is not True:
            errors.append(
                f"{name}: forbiddenHttpStatus={data.get('forbiddenHttpStatus')!r}, "
                f"forbiddenWithoutPermission={data.get('forbiddenWithoutPermission')!r}, expected 403/True"
            )
        if data.get("authorizedHttpStatus") != 200:
            errors.append(f"{name}: authorizedHttpStatus={data.get('authorizedHttpStatus')!r}, expected 200")
        if data.get("maskedResponse") is not True:
            errors.append(f"{name}: maskedResponse={data.get('maskedResponse')!r}, expected True")
        if data.get("sensitivePlaintextAbsent") is not True:
            errors.append(f"{name}: sensitivePlaintextAbsent={data.get('sensitivePlaintextAbsent')!r}, expected True")
        if data.get("permissionAnnotation") != "system:config:list":
            errors.append(f"{name}: permissionAnnotation={data.get('permissionAnnotation')!r}, expected 'system:config:list'")
    elif name == "D3-01-04-parity.json":
        if data.get("allParity") is not True:
            errors.append(f"{name}: allParity={data.get('allParity')!r}, expected True")
        actions = data.get("actions") if isinstance(data.get("actions"), list) else []
        entry = next((a for a in actions if isinstance(a, dict) and a.get("action") == PARITY_ACTION), None)
        if entry is None:
            errors.append(f"{name}: missing parity entry for action={PARITY_ACTION}")
        else:
            if entry.get("parity") is not True:
                errors.append(f"{name}: {PARITY_ACTION} parity={entry.get('parity')!r}, expected True")
            comparisons = entry.get("comparisons") if isinstance(entry.get("comparisons"), dict) else {}
            for table in ("businessTable", "eventTable", "auditTable"):
                block = comparisons.get(table)
                if not (isinstance(block, dict) and block.get("equal") is True):
                    errors.append(f"{name}: {PARITY_ACTION} comparisons.{table}.equal != True")
            classic = entry.get("classic") if isinstance(entry.get("classic"), dict) else {}
            gateway = entry.get("gateway") if isinstance(entry.get("gateway"), dict) else {}
            classic_channel = classic.get("channel")
            gateway_channel = gateway.get("channel")
            if not classic_channel or not gateway_channel:
                errors.append(f"{name}: {PARITY_ACTION} channel missing classic={classic_channel!r} gateway={gateway_channel!r}")
            elif classic_channel == gateway_channel:
                errors.append(f"{name}: {PARITY_ACTION} classic and gateway channels are identical ({classic_channel!r})")
    return errors


def _surefire_ok(path: Path, min_tests: int) -> tuple[bool, str]:
    if not path.is_file():
        return False, f"missing surefire report {path}"
    suite = ET.parse(path).getroot()
    tests = int(suite.attrib.get("tests", 0))
    failures = int(suite.attrib.get("failures", 0))
    errors = int(suite.attrib.get("errors", 0))
    skipped = int(suite.attrib.get("skipped", 0))
    ok = tests >= min_tests and failures == 0 and errors == 0 and skipped == 0
    return ok, f"tests={tests} failures={failures} errors={errors} skipped={skipped}"


def verify_d30104(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    out = root / "evidence" / TASK
    out.mkdir(parents=True, exist_ok=True)

    lint = lint_spec(root / "spec")
    write_lint_evidence(out, TASK, lint)
    errors.extend(tests_log_errors(out))
    if not lint["ok"]:
        errors.append("spec-lint failed: " + "; ".join(lint["errors"][:5]))

    registry = load_json(root / "spec/features/registry.json")
    record = next((f for f in registry if f.get("feature_id") == FEATURE_ID), None)
    if record is None:
        errors.append(f"feature registry missing {FEATURE_ID}")
    elif TASK not in record.get("tasks", []):
        errors.append(f"feature registry {FEATURE_ID} missing task {TASK}")
    if TASK not in load_json(root / "spec/tasks/completed.json"):
        errors.append(f"task {TASK} not in completed.json")

    # handler source tokens + action manifests
    for filename, tokens in HANDLER_TOKENS.items():
        path = root / HANDLERS / filename
        if not path.is_file():
            errors.append(f"missing handler source: {path}")
            continue
        text = path.read_text(encoding="utf-8")
        for token in tokens:
            if token not in text:
                errors.append(f"{filename} missing token {token!r}")
    actions = record.get("actions", []) if record else []
    if not actions:
        errors.append("WORKFLOW-RUNTIME has no registered actions")
    for action in actions:
        manifest = root / "spec/actions" / f"{action}.json"
        if not manifest.is_file():
            errors.append(f"missing action manifest spec/actions/{action}.json")
            continue
        data = load_json(manifest)
        if data.get("action") != action:
            errors.append(f"{action}.json action field mismatch: {data.get('action')!r}")

    # bypass scan (D3 owned violations only)
    scan = build_scan(root, load_json(root / "spec/security/bypass-baseline.json"))
    d3_violations = [v for v in scan["violations"] if "D3" in v or "d3" in v]
    external_drift = [v for v in scan["violations"] if v not in d3_violations]
    if d3_violations:
        errors.append("D3 bypass scan failed: " + "; ".join(d3_violations[:5]))

    # surefire reports (real PG capability + action mesh outbox + perf smoke)
    surefire_check: list[dict] = []
    for rel, min_tests in REQUIRED_SUREFIRE.items():
        ok, detail = _surefire_ok(root / rel, min_tests)
        surefire_check.append({"report": rel, "ok": ok, "detail": detail})
        if not ok:
            errors.append(f"surefire not clean: {rel} ({detail})")

    # raw measurements exist
    for name in REQUIRED_RAW:
        raw = root / "evidence/D3-RUNTIME/raw" / name
        if not raw.is_file():
            errors.append(f"missing raw measurement evidence/D3-RUNTIME/raw/{name}")
        else:
            try:
                data = load_json(raw)
            except (ValueError, OSError) as exc:
                errors.append(f"raw {name} unreadable: {exc}")
                continue
            if not isinstance(data, dict) or not data:
                errors.append(f"raw {name} is empty or not a JSON object")
                continue
            errors.extend(_raw_content_errors(name, data))

    # evidence files real-runtime + passed
    evidence_status: dict[str, str | None] = {}
    for name in sorted(REQUIRED_EVIDENCE):
        path = out / name
        if not path.is_file():
            errors.append(f"missing evidence evidence/{TASK}/{name}")
            evidence_status[name] = None
            continue
        try:
            data = load_json(path)
        except (ValueError, OSError) as exc:
            errors.append(f"evidence {name} unreadable: {exc}")
            evidence_status[name] = "unreadable"
            continue
        status = data.get("status") if isinstance(data, dict) else None
        evidence_status[name] = status
        if status != "passed":
            errors.append(f"evidence {name} status={status!r}, expected 'passed'")
        if name in ("e_binding.json", "e_eval.json", "e_lint.json"):
            continue  # 静态绑定检查 / 确定性 Golden Set 评测 / spec_lint，不来自运行层收集
        if name == "e_unit.json":
            if not isinstance(data, dict) or not (data.get("executed") or data.get("suites")):
                errors.append("evidence e_unit.json missing executed/suites (surefire report missing)")
            continue
        if not isinstance(data, dict) or not data.get("runtimeVerified"):
            errors.append(f"evidence {name} missing runtimeVerified=true (must come from real runtime collection)")
        if isinstance(data, dict) and data.get("executionKind") != "real-runtime-evidence":
            errors.append(f"evidence {name} executionKind={data.get('executionKind')!r}, expected 'real-runtime-evidence'")

    # declared gates vs high-risk matrix (strict for this feature only)
    gate_errors: list[str] = []
    gate_summary: dict[str, str] = {}
    if record is not None:
        cfg = load_gates_config(root / "spec")
        ge = GateEvaluator(root / "spec", cfg)
        tier = str(record.get("risk_tier", "high"))
        results = ge.evaluate(record, tier)
        gate_summary = {gid: res["status"] for gid, res in results.items()}
        gate_errors, pending, waived = validate_record_gates(
            record, tier, results, cfg, root, strict=True
        )
        for err in gate_errors:
            errors.append("gate: " + err)
        if record.get("status") != "done":
            errors.append(f"{FEATURE_ID} status={record.get('status')!r}, expected 'done'")

    status = "passed" if not errors else "failed"
    preserved: dict = {}
    summary_path = out / "summary.json"
    if summary_path.is_file():
        try:
            old = load_json(summary_path)
            if isinstance(old, dict):
                if "method" in old:
                    preserved["previousMethod"] = old["method"]
                for key in PRESERVED_KEYS:
                    if key in old:
                        preserved[key] = old[key]
        except (ValueError, OSError):
            preserved = {}
    registry_gates = {
        str(k): (v or {}).get("status")
        for k, v in ((record or {}).get("gates") or {}).items()
    } if record is not None else {}
    test_total = 0
    for rel, _min_tests in REQUIRED_SUREFIRE.items():
        rp = root / rel
        if rp.is_file():
            try:
                test_total += int(ET.parse(rp).getroot().attrib.get("tests", 0) or 0)
            except (ET.ParseError, OSError, ValueError):
                pass
    summary = {
        "task": TASK,
        "status": status,
        "passed": status == "passed",
        "featureId": FEATURE_ID,
        "checks": [
            {"name": "contract", "ok": lint["ok"]},
            {"name": "implementation", "ok": not any("missing handler source" in e for e in errors)},
            {"name": "action-binding", "ok": evidence_status.get("e_binding.json") == "passed"},
            {"name": "surefire", "ok": all(c["ok"] for c in surefire_check), "reports": surefire_check},
            {"name": "test-log", "ok": not tests_log_errors(out)},
            {"name": "runtime-evidence", "ok": all(v == "passed" for v in evidence_status.values())},
            {"name": "bypass-scan", "ok": not d3_violations},
        ],
        "evidenceStatus": evidence_status,
        "errors": errors,
        "method": (
            "verify_d30104：spec_lint + handler 源码 token + 真实 PostgreSQL surefire 报告 "
            "(WorkflowRuntimeRealDbCapabilityTest / D3WorkflowActionMeshOutboxTest / WorkflowRuntimePerfSmokeTest) "
            "+ evidence/D3-RUNTIME/raw 原始测量 + e_* 运行层证据状态 + action_binding_check 证据 + "
            "WORKFLOW-RUNTIME high 风险门禁矩阵；" + describe_method(out, test_total)
        ),
        **preserved,
        # summary.gateStatus 必须与 registry gates 一致（F-01 gateStatusConsistency）；
        # GateEvaluator 的实际评估结果另存 gateEvaluationStatus 供追溯，不隐藏。
        "gateStatus": registry_gates or gate_summary,
        "gateEvaluationStatus": gate_summary,
    }
    if external_drift:
        summary["externalGateDrift"] = {
            "bypassViolations": external_drift,
            "note": "parallel development line WIP; D3 verifier does not suppress repo-wide bypass_scan.py",
        }
    dump_json(summary_path, summary)
    if errors:
        return False, "; ".join(errors[:8])
    return True, (
        f"{TASK} verified: spec-lint PASS; handler tokens PASS; surefire 3/3 PASS; "
        f"raw {len(REQUIRED_RAW)}/{len(REQUIRED_RAW)}; "
        f"evidence {len(REQUIRED_EVIDENCE)}/{len(REQUIRED_EVIDENCE)} passed; "
        f"gates N-01..N-16 satisfied for WORKFLOW-RUNTIME; bypass D3 violations=0"
    )
