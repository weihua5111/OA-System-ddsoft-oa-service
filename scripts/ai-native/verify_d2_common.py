"""Shared verifier for D2 true dual-track vertical slices.

Contracts/implementation are verified against the shared dual-track infrastructure
(D2BusinessDelegate + D2ActionDelegateImpl + SysD2AiProjection + D2ActionSupport),
and executable evidence is produced by e2e_d2.py from real surefire reports.
"""
from __future__ import annotations

from pathlib import Path
from typing import Any

import e2e_d2
from bypass_scan import build_scan
from common import dump_json, load_json
from spec_lint import lint_spec

SYSTEM = "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system"
TEST = "flowengine-modules/flowengine-system/src/test/java/org/flowengine/system/service/impl"
SUREFIRE = "flowengine-modules/flowengine-system/target/surefire-reports"

SHARED_FILES = [
    "service/D2BusinessDelegate.java",
    "service/impl/D2ActionSupport.java",
    "domain/SysD2AiProjection.java",
    "mapper/SysD2AiProjectionMapper.java",
]
SERVER_FILES = ["flowengine-server/src/main/java/org/flowengine/web/service/D2ActionDelegateImpl.java"]


def verify_d2_task(root: Path, *, task: str, feature_id: str, **_: Any) -> tuple[bool, str]:
    errors: list[str] = []
    out = root / "evidence" / task
    out.mkdir(parents=True, exist_ok=True)
    cfg = e2e_d2.TASKS[task]
    cap = cfg["cap"]

    required = {
        "migration": root / e2e_d2.PROJECTION_MIGRATION,
        "port": root / SYSTEM / "service" / f"D2{cap}ActionPort.java",
        "service": root / SYSTEM / "service/impl" / f"D2{cap}ActionService.java",
        "controller": root / SYSTEM / "controller/system" / f"D2{cap}GovernanceController.java",
        "test": root / TEST / f"D2{cap}ActionServiceTest.java",
        "delegate": root / SERVER_FILES[0],
    }
    for i, rel in enumerate(SHARED_FILES):
        required[f"shared{i}"] = root / SYSTEM / rel
    for label, path in required.items():
        if not path.exists():
            errors.append(f"missing {label}: {path}")

    lint = lint_spec(root / "spec")
    if not lint["ok"]:
        errors.append("spec-lint failed: " + "; ".join(lint["errors"][:5]))
    registry = load_json(root / "spec/features/registry.json")
    if not any(f.get("feature_id") == feature_id and task in f.get("tasks", []) for f in registry):
        errors.append(f"feature registry missing {feature_id} for {task}")
    completed = load_json(root / "spec/tasks/completed.json")
    if task not in completed:
        errors.append(f"task {task} not in completed.json")
    scan = build_scan(root, load_json(root / "spec/security/bypass-baseline.json"))
    if not scan["ok"]:
        errors.append("bypass scan failed: " + "; ".join(scan["violations"][:5]))

    results = e2e_d2.run_task(root, task, unit_ready=True)
    for name, payload in results.items():
        if payload["status"] != "passed":
            errors.append(f"{name} failed: {payload.get('errors') or payload.get('status')}")

    suite = e2e_d2._parse_suite(root, f"D2{cap}ActionServiceTest")
    unit_ok = suite["exists"] and suite["tests"] >= 6 and suite["failures"] == 0 and suite["errors"] == 0
    if not unit_ok:
        errors.append(f"unit not clean: tests={suite['tests']} failures={suite['failures']} errors={suite['errors']}")
    dump_json(out / "e_unit.json", {
        "task": task,
        "status": "passed" if unit_ok else "failed",
        "executionKind": "JUnit5 behavioral unit test (Mockito)",
        "tests": suite["tests"], "failures": suite["failures"], "errors": suite["errors"],
        "cases": suite["methods"],
    })

    status = "passed" if not errors else "failed"
    if errors:
        return False, "; ".join(errors[:8])
    return True, (f"{task} verified: dual-track surefire {suite['tests']}/{suite['tests']} PASS; "
                  "delegate wired; permissions registered; spec-lint PASS; bypass violations=0; "
                  "executable evidence e_e2e/e_parity/e_sec/e_trace/e_perf PASS")
