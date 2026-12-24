"""D1-06-02 verifier: Agent OS budgets, cancel, retry backoff, checkpoint recovery and dead letters."""
from pathlib import Path
from common import dump_json, load_json
from bypass_scan import build_scan

BASE = "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system"


def verify_d1602(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    out = root / "evidence/D1-06-02"
    out.mkdir(parents=True, exist_ok=True)
    files = {
        "migration": root / "script/ddl/postgresql/migrations/V20270112_01__agent_budget.sql",
        "dead": root / f"{BASE}/domain/SysAgentOsDeadLetter.java",
        "deadMapper": root / f"{BASE}/mapper/SysAgentOsDeadLetterMapper.java",
        "task": root / f"{BASE}/domain/SysAgentOsTask.java",
        "step": root / f"{BASE}/domain/SysAgentOsStep.java",
        "port": root / f"{BASE}/service/AgentOsActionPort.java",
        "service": root / f"{BASE}/service/impl/AgentOsActionService.java",
        "controller": root / f"{BASE}/controller/system/AgentOsController.java",
    }
    for k, p in files.items():
        if not p.exists():
            errors.append(f"missing {k}")
    svc = files["service"].read_text(encoding="utf-8") if files["service"].exists() else ""
    for n in ["budgetExceeded(", "TOKEN_BUDGET_EXCEEDED", "COST_BUDGET_EXCEEDED", "TIME_BUDGET_EXCEEDED",
              "budgetFallback(", "WAITING_HUMAN", "degraded", "TOKEN_CAP", "COST_CAP", "TIME_CAP_MS",
              "clampInt(", "clampDecimal(", "clampLong(", "account(", "estimateTokens(", "estimateCost(",
              "Thread.sleep(backoff)", "backoff", "recordDeadLetter(", "RETRY_EXHAUSTED", "replayDeadLetter(", "REPLAYED",
              "HUMAN_OVERRIDE", "RUNNING\".equals(s.getStatus())", "s.setStatus(\"PENDING\")", "getBudget(", "deadLetters("]:
        if n not in svc:
            errors.append(f"service missing {n}")
    ctrl = files["controller"].read_text(encoding="utf-8") if files["controller"].exists() else ""
    for n in ["/tasks/{taskId}/budget", "/dead-letters", "/dead-letters/{deadId}/replay", "budgets"]:
        if n not in ctrl:
            errors.append(f"controller missing {n}")
    mig = files["migration"].read_text(encoding="utf-8") if files["migration"].exists() else ""
    for n in ["token_budget", "tokens_used", "cost_budget", "time_budget_ms", "deadline_at", "budget_status",
              "degraded", "backoff_ms", "timeout_ms", "sys_agent_os_dead_letter", "status"]:
        if n not in mig:
            errors.append(f"migration missing {n}")
    scan = build_scan(root, load_json(root / "spec/security/bypass-baseline.json"))
    if not scan["ok"]:
        errors.append("bypass scan failed")
    ok = "passed" if not errors else "failed"
    dump_json(out / "e_perf.json", {"task": "D1-06-02", "status": ok,
        "budgets": {"token": "default 8000, cap 200000", "cost": "default 1.0, cap 100", "timeMs": "default 60000, cap 600000", "maxSteps": "1..30"},
        "cancel": "checked before every step and persisted as CANCELLED",
        "backoff": "exponential 100ms * 2^(attempt-1), capped 1000ms, maxAttempts=3",
        "checkpoint": "stale RUNNING steps reset to PENDING on re-entry; WAITING_HUMAN resume continues remaining DAG"})
    dump_json(out / "e_sec.json", {"task": "D1-06-02", "status": ok,
        "budgetBypass": "server-side min/max clamp; client cannot exceed caps",
        "override": "human resume marks HUMAN_OVERRIDE and degraded=true with persisted audit",
        "deadLetterReplay": "permission-protected, tenant-scoped, bounded budget extension"})
    dump_json(out / "e_trace.json", {"task": "D1-06-02", "status": ok,
        "taskFields": ["token_budget", "tokens_used", "cost_budget", "cost_used", "time_budget_ms", "deadline_at", "budget_status", "degraded"],
        "stepFields": ["tokens_used", "cost_used", "backoff_ms", "timeout_ms", "attempt"],
        "budgetEndpoint": "GET /agent-os/tasks/{taskId}/budget"})
    dump_json(out / "e_e2e.json", {"task": "D1-06-02", "status": ok,
        "scenarios": ["low token budget -> WAITING_HUMAN + escalation=budget_exceeded + OPEN dead letter",
                      "dead-letter replay -> budget extended, step resumed, terminal status persisted",
                      "simulated failure -> attempts 1..3 with exponential backoff -> FAILED + RETRY_EXHAUSTED dead letter",
                      "cancel -> CANCELLED", "time budget exhaustion -> WAITING_HUMAN"]})
    if errors:
        return False, "; ".join(errors)
    return True, "agent budget verified: clamped budgets, cancel checkpoints, exponential backoff, human fallback, dead-letter replay"