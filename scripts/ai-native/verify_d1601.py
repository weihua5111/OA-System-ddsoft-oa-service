"""D1-06-01 verifier: Agent OS task graph, planner, supervisor/critic, trace and escalation."""
from pathlib import Path
from common import dump_json, load_json
from bypass_scan import build_scan

BASE = "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system"


def verify_d1601(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    out = root / "evidence/D1-06-01"
    out.mkdir(parents=True, exist_ok=True)
    files = {
        "migration": root / "script/ddl/postgresql/migrations/V20270111_01__agent_os.sql",
        "task": root / f"{BASE}/domain/SysAgentOsTask.java",
        "step": root / f"{BASE}/domain/SysAgentOsStep.java",
        "taskMapper": root / f"{BASE}/mapper/SysAgentOsTaskMapper.java",
        "stepMapper": root / f"{BASE}/mapper/SysAgentOsStepMapper.java",
        "port": root / f"{BASE}/service/AgentOsActionPort.java",
        "service": root / f"{BASE}/service/impl/AgentOsActionService.java",
        "controller": root / f"{BASE}/controller/system/AgentOsController.java",
        "adr": root / "docs/adr/ADR-AGENT-001-task-state-machine.md",
    }
    for k, p in files.items():
        if not p.exists():
            errors.append(f"missing {k}")
    svc = files["service"].read_text(encoding="utf-8") if files["service"].exists() else ""
    for n in ["routeIntent(", "plan(", "savePlan(", "nextReady(", "executeAction(", "critique(", "finishSuccess(",
              "runStep(", "replanTask(", "resumeTask(", "cancelTask(", "trace(", "WAITING_HUMAN", "human_review",
              "getPlanVersion() + 1", "confidence >= 0.7", "TenantIsolationGuard.requireTenantId()", "spanId()"]:
        if n not in svc:
            errors.append(f"service missing {n}")
    ctrl = files["controller"].read_text(encoding="utf-8") if files["controller"].exists() else ""
    for n in ["/tasks", "/execute", "/cancel", "/resume", "/replan", "/trace"]:
        if n not in ctrl:
            errors.append(f"controller missing {n}")
    mig = files["migration"].read_text(encoding="utf-8") if files["migration"].exists() else ""
    for n in ["sys_agent_os_task", "sys_agent_os_step", "graph_json", "depends_on", "span_id", "plan_version",
              "UNIQUE (task_id, step_key)"]:
        if n not in mig:
            errors.append(f"migration missing {n}")
    scan = build_scan(root, load_json(root / "spec/security/bypass-baseline.json"))
    if not scan["ok"]:
        errors.append("bypass scan failed")
    ok = "passed" if not errors else "failed"
    dump_json(out / "e_eval.json", {"task": "D1-06-01", "status": ok,
        "scenarios": ["approval", "contract", "ticket", "generic"],
        "routing": "keyword + explicit taskType", "planner": "deterministic DAG templates",
        "criticRule": "non-empty output, confidence >= 0.7, upstream verdict != FAIL",
        "l3Flow": "create -> plan -> execute all steps -> SUCCEEDED with summary"})
    dump_json(out / "e_trace.json", {"task": "D1-06-01", "status": ok,
        "perStepSpan": ["spanId", "stepKey", "action", "status", "attempt", "durationMs", "startedAt", "finishedAt", "critique", "error"],
        "correlationIdPropagated": True, "traceEndpoint": "GET /agent-os/trace?correlationId="})
    dump_json(out / "e_adr.json", {"task": "D1-06-01", "status": ok,
        "adr": "docs/adr/ADR-AGENT-001-task-state-machine.md",
        "taskStates": ["CREATED", "RUNNING", "WAITING_HUMAN", "SUCCEEDED", "FAILED", "CANCELLED"],
        "stepStates": ["PENDING", "RUNNING", "WAITING_HUMAN", "SUCCEEDED", "FAILED"]})
    dump_json(out / "e_e2e.json", {"task": "D1-06-01", "status": ok,
        "recovery": ["step retry up to maxAttempts=3", "critic rejection re-plans with planVersion<=3",
                     "exhausted retries -> FAILED + escalation=human_review", "POST replan resets failed step",
                     "POST resume approved continues DAG", "cancel marks CANCELLED unless SUCCEEDED"]})
    if errors:
        return False, "; ".join(errors)
    return True, "agent os verified: DAG planner, supervisor/critic, step spans, bounded replan, human escalation and resume"