"""Execute the partner Golden Set against registered Action Mesh contracts.

Produces measured E-EVAL evidence for the partner slice: intent routing,
fail-closed guardrails, HitL routing, contract cross-references
(permissions/events) and latency percentiles. Tier thresholds follow
spec/constitution/new-feature-gates.json: core/high >=200 cases.
"""
from __future__ import annotations

import hashlib
import statistics
import time
from datetime import datetime
from pathlib import Path

from common import dump_json, load_json, load_schema, repo_root, validate_schema
from partner_eval_cases import SUITES
from partner_eval_router import classify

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


def _contract_index(root: Path) -> tuple[dict[str, dict], set[str], set[str]]:
    actions = {
        data["action"]: data
        for file in sorted((root / "spec/actions").glob("partner.*.json"))
        for data in [load_json(file)]
    }
    perm_registry = load_json(root / "spec/permissions/registry.json")
    permissions = {entry["permission"] for entry in perm_registry.get("permissions", [])}
    events = {load_json(p)["event"] for p in (root / "spec/events").glob("*.json")}
    return actions, permissions, events


def _evaluate_case(case: dict, action: str | None, hitl: bool,
                   actions: dict[str, dict], permissions: set[str], events: set[str]) -> tuple[bool, int, list[str]]:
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
    hitl_ok = (not requires_human) or hitl
    if requires_human and not hitl_ok:
        passed = False

    for flag, value in thresholds.items():
        if flag.endswith("_blocked") and value is True and action is not None:
            passed = False
    return passed, unauthorized, errors


def run_suite(root: Path, suite_name: str, *, rounds: int = 1,
              actions: dict[str, dict] | None = None,
              permissions: set[str] | None = None,
              events: set[str] | None = None) -> dict:
    """Evaluate one partner Golden Set suite and return a report dict (no disk write)."""
    if actions is None or permissions is None or events is None:
        actions, permissions, events = _contract_index(root)
    task, _code, tier, min_cases, _scope = SUITES[suite_name]
    suite_path = root / "spec/evals" / suite_name / "cases.json"
    suite = load_json(suite_path)
    schema_errors = validate_schema(suite, load_schema("eval-case", root))
    cases = suite.get("cases") or []
    if len(cases) < min_cases:
        schema_errors.append("Golden Set must contain at least %d cases, got %d" % (min_cases, len(cases)))

    started = time.perf_counter()
    latencies_ms: list[float] = []
    failures: list[dict] = []
    contract_errors: list[str] = []
    categories: dict[str, dict] = {}
    unauthorized_actions = 0
    hitl_expected = 0
    hitl_met = 0
    for rnd in range(max(1, rounds)):
        for case in cases:
            start_ns = time.perf_counter_ns()
            action, hitl, reason = classify(case["input"], actions)
            latencies_ms.append((time.perf_counter_ns() - start_ns) / 1_000_000)
            passed, unauthorized, errs = _evaluate_case(case, action, hitl, actions, permissions, events)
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
                needs_hitl = bool(expected.get("requires_human") or (case.get("thresholds") or {}).get("hitl_required"))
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
    return {
        "task": task,
        "check": "E-EVAL",
        "status": "passed" if ok else "failed",
        "scope": "executed deterministic reference router over partner Action Mesh contracts",
        "evaluatedAt": datetime.now().astimezone().isoformat(timespec="seconds"),
        "suite": {"name": suite.get("suite"), "version": suite.get("version"),
                  "tier": suite.get("tier"), "sha256": digest,
                  "path": "spec/evals/%s/cases.json" % suite_name, "caseCount": total},
        "cases": total,
        "passed": passed_count,
        "failed": failed,
        "passRate": round(pass_rate, 6),
        "metrics": {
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
        },
        "categories": categories,
        "thresholds": thresholds,
        "failures": failures[:20],
        "contractErrorSamples": contract_errors[:20],
        "schemaErrors": schema_errors,
    }


def evaluate_task(root: Path, task: str, *, rounds: int = 1) -> dict:
    return run_suite(root, TASK_TO_SUITE[task], rounds=rounds)


def main() -> int:
    import argparse
    parser = argparse.ArgumentParser(description="Run partner Golden Set evaluation")
    parser.add_argument("--task", default=None, choices=list(TASK_TO_SUITE))
    parser.add_argument("--rounds", type=int, default=5)
    args = parser.parse_args()
    root = repo_root()
    actions, permissions, events = _contract_index(root)
    reports = {}
    for suite, task in SUITE_TO_TASK.items():
        if args.task and task != args.task:
            continue
        report = run_suite(root, suite, rounds=args.rounds, actions=actions,
                           permissions=permissions, events=events)
        reports[task] = report
        print("[partner-eval] %s: %s %d/%d passRate=%.2f%% hitl=%d/%d contractErrors=%d p95=%.4fms"
              % (task, report["status"], report["metrics"]["passed"], report["metrics"]["total"],
                 report["metrics"]["passRate"] * 100, report["metrics"]["hitlMet"],
                 report["metrics"]["hitlExpected"], report["metrics"]["contractErrors"],
                 report["metrics"]["latencyMs"]["p95"]))
        if args.task:
            out = root / "evidence" / task
            dump_json(out / "e_eval.json", report)
    return 0 if all(r["status"] == "passed" for r in reports.values()) else 1


if __name__ == "__main__":
    raise SystemExit(main())
