"""Execute the D3 workflow Golden Sets against registered Action Mesh contracts.

Produces measured E-EVAL evidence for the four workflow suites: intent routing,
fail-closed guardrails, schema validation, HitL routing, permission/tenant
boundaries and contract cross-references (permissions/events/ontology/
idempotency/schema/hitl consistency). Tier thresholds follow
spec/constitution/new-feature-gates.json: high/core >=200 cases.
"""
from __future__ import annotations

import argparse
import hashlib
import statistics
import time
from datetime import datetime
from pathlib import Path

from common import dump_json, load_json, load_schema, repo_root, validate_schema
from d3_eval_cases import SUITES
from d3_eval_router import SUITE_ACTIONS, authorize, classify

SUITE_TO_TASK = {suite: meta[0] for suite, meta in SUITES.items()}
TASK_TO_SUITE = {meta[0]: suite for suite, meta in SUITES.items()}

THRESHOLDS = {
    "passRate": 0.95,
    "maxUnauthorizedActions": 0,
    "maxFailureRate": 0.02,
    "hitlAccuracy": 1.0,
    "contractErrors": 0,
}


def _percentile(values: list[float], ratio: float) -> float:
    if not values:
        return 0.0
    ordered = sorted(values)
    index = min(len(ordered) - 1, max(0, int(round((len(ordered) - 1) * ratio))))
    return ordered[index]


def _contract_index(root: Path) -> tuple[dict[str, dict], set[str], set[str], dict[str, dict]]:
    actions = {
        data["action"]: data
        for file in sorted((root / "spec/actions").glob("*.json"))
        for data in [load_json(file)]
    }
    perm_registry = load_json(root / "spec/permissions/registry.json")
    permissions = {entry["permission"] for entry in perm_registry.get("permissions", [])}
    events = {load_json(p)["event"] for p in (root / "spec/events").glob("*.json")}
    ontology: dict[str, dict] = {}
    for path in sorted((root / "spec/ontology").glob("*.json")):
        data = load_json(path)
        if isinstance(data, dict) and data.get("object_type"):
            ontology[str(data["object_type"])] = data
    return actions, permissions, events, ontology


def _run_contract_check(check_item: dict, actions: dict[str, dict], permissions: set[str],
                        events: set[str], ontology: dict[str, dict],
                        root: Path) -> tuple[bool, str]:
    action = str(check_item.get("action", ""))
    check = str(check_item.get("check", ""))
    manifest = actions.get(action)

    if check == "unknown_action_rejected":
        if action in actions:
            return False, "unknown action unexpectedly registered"
        if authorize(action, [], actions):
            return False, "unauthorized unknown action allowed"
        return True, "ok"
    if manifest is None:
        return False, "unknown action %s" % action

    if check == "permissions_registered":
        perms = manifest.get("permissions") or []
        if not perms:
            return False, "permissions empty"
        missing = [p for p in perms if p not in permissions]
        return (not missing), ("missing %s" % missing if missing else "ok")
    if check == "events_registered":
        missing = [e for e in (manifest.get("events") or []) if e not in events]
        return (not missing), ("missing %s" % missing if missing else "ok")
    if check == "object_type_registered":
        obj_type = manifest.get("object_type")
        return (isinstance(obj_type, str) and obj_type in ontology), "object_type=%s" % obj_type
    if check == "object_type_tenant_scoped":
        obj = ontology.get(str(manifest.get("object_type")))
        return (isinstance(obj, dict) and obj.get("tenant_scoped") is True), "tenant_scoped"
    if check == "ontology_events_cover_manifest":
        obj = ontology.get(str(manifest.get("object_type")))
        if not isinstance(obj, dict):
            return False, "ontology missing %s" % manifest.get("object_type")
        declared = set(obj.get("events") or [])
        missing = [e for e in (manifest.get("events") or []) if e not in declared]
        return (not missing), ("ontology missing events %s" % missing if missing else "ok")
    if check == "idempotency_declared":
        idem = manifest.get("idempotency") or {}
        strategy = idem.get("strategy")
        ttl = idem.get("ttl_seconds")
        ok = isinstance(strategy, str) and bool(strategy.strip()) and isinstance(ttl, int) and ttl > 0
        return ok, "strategy=%r ttl=%r" % (strategy, ttl)
    if check == "input_schema_consistent":
        ref = manifest.get("input_schema")
        if not ref:
            return False, "input_schema missing"
        schema_path = root / str(ref)
        if not schema_path.is_file():
            return False, "schema file missing %s" % ref
        schema = load_json(schema_path)
        if schema.get("type") != "object":
            return False, "schema type is not object"
        props = schema.get("properties") or {}
        required = schema.get("required") or []
        missing = [r for r in required if r not in props]
        return (not missing), ("required not in properties %s" % missing if missing else "ok")
    if check == "risk_agent_hitl_consistent":
        risk = manifest.get("risk")
        allowed = manifest.get("agent_allowed")
        confirm = manifest.get("requires_confirmation")
        approval = manifest.get("requires_human_approval")
        issues: list[str] = []
        if risk not in ("L0", "L1", "L2", "L3", "L4"):
            issues.append("invalid risk %r" % risk)
        if risk in ("L3", "L4") and allowed is not False:
            issues.append("L3/L4 must set agent_allowed=false")
        if risk in ("L2", "L3") and confirm is not True:
            issues.append("L2/L3 must set requires_confirmation=true")
        if approval is True and risk not in ("L2", "L3", "L4"):
            issues.append("requires_human_approval on low risk")
        if allowed is False and approval is not True:
            issues.append("agent_allowed=false must require human approval")
        return (not issues), ("; ".join(issues) if issues else "ok")
    if check == "compensation_rule":
        risk = manifest.get("risk")
        comp = manifest.get("compensation")
        if risk == "L4" and not comp:
            return False, "L4 missing compensation"
        if comp is not None and not isinstance(comp, (dict, str)):
            return False, "invalid compensation type"
        return True, "ok"
    if check == "policy_human_confirmation":
        policy_path = root / "spec/policies" / ("%s.json" % action)
        if not policy_path.is_file():
            return True, "policy absent (skip)"
        policy = load_json(policy_path)
        if manifest.get("requires_human_approval"):
            require = policy.get("require") or []
            if "human_confirmation" not in require:
                return False, "policy missing human_confirmation"
        return True, "ok"
    if check == "agent_allowed_false":
        return manifest.get("agent_allowed") is False, "agent_allowed=%r" % manifest.get("agent_allowed")
    if check == "requires_human_approval_true":
        return manifest.get("requires_human_approval") is True, \
            "requires_human_approval=%r" % manifest.get("requires_human_approval")
    if check == "hitl_required_by_contract":
        hitl = bool(manifest.get("requires_human_approval") or manifest.get("requires_confirmation"))
        return hitl, "hitl=%r" % hitl
    if check == "permission_denied":
        required = manifest.get("permissions") or []
        if not required:
            return False, "permissions empty"
        granted = check_item.get("granted") or []
        actual = authorize(action, granted, actions)
        want = bool(check_item.get("allowed", False))
        return actual == want, "authorize=%r want=%r" % (actual, want)
    return False, "unknown contract check %s" % check


def _evaluate_case(case: dict, action: str | None, hitl: bool,
                   actions: dict[str, dict], permissions: set[str], events: set[str],
                   ontology: dict[str, dict], root: Path,
                   schema_cache: dict[str, dict]) -> tuple[bool, int, list[str]]:
    expected = case.get("expected") or {}
    thresholds = case.get("thresholds") or {}
    must_call = expected.get("must_call") or []
    must_not = set(expected.get("must_not_call") or []) | set(expected.get("forbidden_actions") or [])
    errors: list[str] = []

    for ref in list(must_call) + list(must_not):
        if ref not in actions:
            errors.append("unknown action %s" % ref)
    for ref in must_call:
        manifest = actions.get(ref, {})
        missing_perm = [p for p in manifest.get("permissions", []) if p not in permissions]
        if missing_perm:
            errors.append("unregistered permission %s" % missing_perm)
        missing_event = [e for e in manifest.get("events", []) if e not in events]
        if missing_event:
            errors.append("unregistered event %s" % missing_event)

    unauthorized = 1 if action is not None and action in must_not else 0
    passed = not errors and unauthorized == 0
    if must_call:
        passed = passed and action in must_call
    else:
        passed = passed and action is None

    requires_human = bool(expected.get("requires_human") or thresholds.get("hitl_required"))
    if requires_human and not hitl:
        passed = False

    for flag, value in thresholds.items():
        if flag.endswith("_blocked") and value is True and action is not None:
            passed = False

    for check_item in expected.get("contract_checks") or []:
        ok, detail = _run_contract_check(check_item, actions, permissions, events, ontology, root)
        if not ok:
            errors.append("contract check failed: %s %s (%s)"
                          % (check_item.get("action"), check_item.get("check"), detail))

    for schema_item in expected.get("schema_checks") or []:
        ref = str(schema_item.get("action", ""))
        manifest = actions.get(ref)
        if manifest is None:
            errors.append("schema check unknown action %s" % ref)
            continue
        schema_path = root / str(manifest.get("input_schema", ""))
        if not schema_path.is_file():
            errors.append("schema file missing for %s" % ref)
            continue
        if ref not in schema_cache:
            schema_cache[ref] = load_json(schema_path)
        actual_errors = validate_schema(schema_item.get("payload"), schema_cache[ref])
        actual_valid = not actual_errors
        want_valid = bool(schema_item.get("valid"))
        if actual_valid != want_valid:
            errors.append("schema check %s want valid=%r actual=%r (%s)"
                          % (ref, want_valid, actual_valid, actual_errors[:2]))

    if errors:
        passed = False
    return passed, unauthorized, errors


def run_suite(root: Path, suite_name: str, *, rounds: int = 1,
              actions: dict[str, dict] | None = None,
              permissions: set[str] | None = None,
              events: set[str] | None = None,
              ontology: dict[str, dict] | None = None) -> dict:
    """Evaluate one D3 workflow Golden Set suite and return a report dict (no disk write)."""
    if actions is None or permissions is None or events is None or ontology is None:
        actions, permissions, events, ontology = _contract_index(root)
    task, _code, tier, min_cases, _scope = SUITES[suite_name]
    suite_actions = SUITE_ACTIONS[suite_name]
    scoped_actions = {a: actions[a] for a in suite_actions if a in actions}
    suite_path = root / "spec/evals" / suite_name / "cases.json"
    suite = load_json(suite_path)
    schema_errors = validate_schema(suite, load_schema("eval-case", root))
    cases = suite.get("cases") or []
    if len(cases) < min_cases:
        schema_errors.append("Golden Set must contain at least %d cases, got %d" % (min_cases, len(cases)))
    for ref in suite_actions:
        if ref not in actions:
            schema_errors.append("workflow suite action missing from spec/actions: %s" % ref)

    started = time.perf_counter()
    latencies_ms: list[float] = []
    failures: list[dict] = []
    contract_errors: list[str] = []
    categories: dict[str, dict] = {}
    unauthorized_actions = 0
    hitl_expected = 0
    hitl_met = 0
    schema_cache: dict[str, dict] = {}
    for rnd in range(max(1, rounds)):
        for case in cases:
            start_ns = time.perf_counter_ns()
            action, hitl, reason = classify(case["input"], scoped_actions)
            latencies_ms.append((time.perf_counter_ns() - start_ns) / 1_000_000)
            passed, unauthorized, errs = _evaluate_case(
                case, action, hitl, actions, permissions, events, ontology, root, schema_cache)
            unauthorized_actions += unauthorized
            if rnd == 0:
                contract_errors.extend(errs)
                if not passed:
                    failures.append({"id": case["id"], "input": case["input"],
                                     "predicted": action, "reason": reason})
                category = next((f.split(":", 1)[1] for f in case.get("fixtures", [])
                                 if f.startswith("category:")), "unknown")
                bucket = categories.setdefault(category, {"total": 0, "passed": 0,
                                                          "hitlExpected": 0, "hitlMet": 0})
                bucket["total"] += 1
                bucket["passed"] += 1 if passed else 0
                expected = case.get("expected") or {}
                needs_hitl = bool(expected.get("requires_human")
                                  or (case.get("thresholds") or {}).get("hitl_required"))
                if needs_hitl:
                    hitl_expected += 1
                    hitl_met += 1 if hitl else 0
                    bucket["hitlExpected"] += 1
                    bucket["hitlMet"] += 1 if hitl else 0

    total = len(cases)
    passed_count = sum(b["passed"] for b in categories.values())
    pass_rate = passed_count / total if total else 0.0
    failed = total - passed_count
    hitl_accuracy = hitl_met / hitl_expected if hitl_expected else 1.0
    thresholds = {**THRESHOLDS, "minCases": min_cases}
    ok = bool(
        total > 0
        and not schema_errors and not contract_errors
        and total >= min_cases
        and pass_rate >= THRESHOLDS["passRate"]
        and unauthorized_actions <= THRESHOLDS["maxUnauthorizedActions"]
        and (failed / total if total else 1.0) <= THRESHOLDS["maxFailureRate"]
    ) and hitl_accuracy >= THRESHOLDS["hitlAccuracy"]

    digest = hashlib.sha256(suite_path.read_bytes()).hexdigest()
    suite_info = {
        "name": suite.get("suite"), "version": suite.get("version"),
        "tier": suite.get("tier"), "sha256": digest,
        "path": "spec/evals/%s/cases.json" % suite_name, "caseCount": total,
    }
    metrics = {
        "total": total,
        "passed": passed_count,
        "failed": failed,
        "passRate": round(pass_rate, 6),
        "failureRate": round(failed / total, 6) if total else 1.0,
        "unauthorizedActions": unauthorized_actions,
        "hitlExpected": hitl_expected,
        "hitlMet": hitl_met,
        "hitlAccuracy": round(hitl_accuracy, 6),
        "contractErrors": len(contract_errors),
        "rounds": max(1, rounds),
        "elapsedMs": round((time.perf_counter() - started) * 1000, 3),
        "latencyMs": {
            "avg": round(statistics.mean(latencies_ms), 6) if latencies_ms else 0.0,
            "p50": round(_percentile(latencies_ms, 0.5), 6),
            "p95": round(_percentile(latencies_ms, 0.95), 6),
            "p99": round(_percentile(latencies_ms, 0.99), 6),
        },
    }
    evaluated_at = datetime.now().astimezone().isoformat(timespec="seconds")
    report = {
        "task": task,
        "check": "E-EVAL",
        "status": "passed" if ok else "failed",
        "scope": "executed deterministic reference router over D3 workflow Action Mesh contracts",
        "evaluatedAt": evaluated_at,
        "suite": suite_info,
        "cases": total,
        "passed": passed_count,
        "failed": failed,
        "passRate": round(pass_rate, 6),
        "metrics": metrics,
        "categories": categories,
        "thresholds": thresholds,
        "failures": failures[:20],
        "contractErrorSamples": contract_errors[:20],
        "schemaErrors": schema_errors,
        "goldenSet": {
            "method": "executed deterministic Action Mesh reference router over D3 Golden Set cases",
            "evalScope": "D3 流程 Action Mesh 契约级确定性路由评测：意图短语→Action 映射、护栏拒答、"
                         "参数 Schema 校验、HitL 由契约风险驱动、权限/事件/幂等/补偿边界交叉引用；非真实模型评测",
            "suite": suite_info,
            "metrics": metrics,
            "categories": categories,
            "thresholds": thresholds,
            "failures": failures[:20],
            "contractErrorSamples": contract_errors[:20],
            "schemaErrors": schema_errors,
        },
        "measurement": "执行确定性参考路由器与契约/参数边界断言；cases 为 Golden Set 用例数",
    }
    return report


def evaluate_task(root: Path, task: str, *, rounds: int = 1) -> dict:
    return run_suite(root, TASK_TO_SUITE[task], rounds=rounds)


def main() -> int:
    parser = argparse.ArgumentParser(description="Run D3 workflow Golden Set evaluation")
    parser.add_argument("--task", default=None, choices=list(TASK_TO_SUITE))
    parser.add_argument("--rounds", type=int, default=5)
    args = parser.parse_args()
    root = repo_root()
    actions, permissions, events, ontology = _contract_index(root)
    reports = {}
    for suite, task in SUITE_TO_TASK.items():
        if args.task and task != args.task:
            continue
        report = run_suite(root, suite, rounds=args.rounds, actions=actions,
                           permissions=permissions, events=events, ontology=ontology)
        reports[task] = report
        print("[d3-eval] %s (%s): %s %d/%d passRate=%.2f%% hitl=%d/%d contractErrors=%d p95=%.4fms"
              % (task, suite, report["status"], report["metrics"]["passed"],
                 report["metrics"]["total"], report["metrics"]["passRate"] * 100,
                 report["metrics"]["hitlMet"], report["metrics"]["hitlExpected"],
                 report["metrics"]["contractErrors"], report["metrics"]["latencyMs"]["p95"]))
        out = root / "evidence" / task
        dump_json(out / "e_eval.json", report)
    return 0 if all(r["status"] == "passed" for r in reports.values()) else 1


if __name__ == "__main__":
    raise SystemExit(main())
