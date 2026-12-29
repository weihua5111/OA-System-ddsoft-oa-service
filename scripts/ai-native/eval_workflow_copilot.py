"""Evaluate the workflow-copilot Agent Manifest + Golden Set.

Produces measured E-EVAL-AGENT evidence for the workflow-copilot agent:
schema validation of Agent Manifest and Golden Set, static agent contract
checks (allowed/denied coverage, risk ceiling, budget, eval suite wiring) and
deterministic Action Mesh routing/contract evaluation reusing eval_d3.
"""
from __future__ import annotations

import argparse
import hashlib
import statistics
import time
from datetime import datetime
from pathlib import Path

from common import dump_json, load_json, load_schema, repo_root, validate_schema
from d3_eval_router import (
    WORKFLOW_SCOPE_PREFIXES,
    classify,
    compare_chain_expectation,
    plan_chain,
    validate_chain_plan,
)
from eval_d3 import THRESHOLDS, _contract_index, _evaluate_case, _percentile

AGENT_REL = "spec/agents/workflow-copilot.json"
SUITE_REL = "spec/evals/workflow-copilot/cases.json"
EVIDENCE_REL = "evidence/workflow-copilot/e_agent_eval.json"
MIN_CASES = 200
RISK_ORDER = {"L0": 0, "L1": 1, "L2": 2, "L3": 3, "L4": 4}


def _is_int(value: object) -> bool:
    return isinstance(value, int) and not isinstance(value, bool)


def _agent_checks(root: Path, manifest: dict, actions: dict[str, dict],
                  cases: list[dict]) -> dict[str, bool]:
    allowed = [str(a) for a in manifest.get("allowed_actions") or []]
    denied = [str(a) for a in manifest.get("denied_actions") or []]
    allowed_set, denied_set = set(allowed), set(denied)
    # 全量口径：扫描 Agent knowledge_scopes 对应动作域（workflow.*/d30101~3.*）的
    # 全部 spec/actions manifest，以 agent_allowed 布尔为准；不再依赖 ACTION_PHRASES
    # 短语表（短语表只服务确定性路由，可能暂未覆盖某个已登记动作，如 post.status）。
    # 旧 17 个动作仍在同一前缀域内，原有 allowed/denied 严格相等断言语义保持不变。
    scoped_spec_actions = {
        a: m for a, m in actions.items() if a.startswith(WORKFLOW_SCOPE_PREFIXES)
    }
    spec_allowed = {a for a, m in scoped_spec_actions.items() if m.get("agent_allowed") is True}
    spec_denied = {a for a, m in scoped_spec_actions.items() if m.get("agent_allowed") is False}

    checks: dict[str, bool] = {}
    checks["allowedDeniedDisjoint"] = not (allowed_set & denied_set)
    checks["allSpecAgentAllowedCovered"] = (
        allowed_set == spec_allowed and denied_set == spec_denied
    )
    checks["deniedActionsNotRegisteredForRoute"] = (
        not (allowed_set & denied_set)
        and not any(
            denied_action in ((case.get("expected") or {}).get("must_call") or [])
            for case in cases
            for denied_action in denied_set
        )
    )
    risks = {
        a: (actions.get(a) or {}).get("risk")
        for a in allowed
    }
    checks["l3L4Excluded"] = (
        all(a in actions for a in allowed)
        and all(r not in ("L3", "L4") for r in risks.values())
    )
    if allowed and all(r in RISK_ORDER for r in risks.values()):
        highest = max(risks.values(), key=lambda r: RISK_ORDER[r])
        checks["maxRiskConsistent"] = manifest.get("max_risk") == highest
    else:
        checks["maxRiskConsistent"] = False
    human_for = set(manifest.get("requires_human_for") or [])
    needed = {r for r in risks.values() if RISK_ORDER.get(str(r), -1) >= RISK_ORDER["L2"]}
    checks["requiresHumanCovers"] = bool(human_for) and needed.issubset(human_for)
    budget = manifest.get("budget")
    budget_ok = isinstance(budget, dict)
    if budget_ok:
        allowed_keys = {
            "max_steps", "max_tokens_per_task", "max_cost_cny_per_day",
            "max_duration_seconds", "perTask", "perTenantDay",
        }
        budget_ok = (
            set(budget) <= allowed_keys
            and _is_int(budget.get("max_steps")) and budget.get("max_steps") >= 1
            and _is_int(budget.get("max_tokens_per_task"))
            and budget.get("max_tokens_per_task") >= 100
            and isinstance(budget.get("max_cost_cny_per_day"), (int, float))
            and not isinstance(budget.get("max_cost_cny_per_day"), bool)
            and budget.get("max_cost_cny_per_day") >= 0
            and _is_int(budget.get("max_duration_seconds"))
            and budget.get("max_duration_seconds") >= 1
        )
    checks["budgetValid"] = budget_ok
    suite_ref = manifest.get("eval_suite")
    checks["evalSuiteMatches"] = (
        suite_ref == SUITE_REL
        and (root / SUITE_REL).is_file()
        and len(cases) >= MIN_CASES
    )
    return checks


def _evaluate_chain_case(case: dict, scoped: dict, actions: dict[str, dict],
                         permissions: set[str], events: set[str],
                         allowed_set: set[str], denied_set: set[str]
                         ) -> tuple[bool, int, list[str], dict]:
    """判定多步链用例（expected.chain 正向 / expected.chainValidation 负向）。

    链式用例不走单动作 classify + _evaluate_case 语义：
    - 正向：参考规划器产出 4 步链，比对 stepCount/能力顺序/占位符引用，并静态校验；
    - 负向：对内嵌非法计划跑 validate_chain_plan，断言必须以 AI_PLAN_INVALID 拒绝。
    """
    expected = case.get("expected") or {}
    errors: list[str] = []
    unauthorized = 0
    chain_info: dict = {"mode": "chain"}

    validation = expected.get("chainValidation")
    if validation is not None:
        plan = expected.get("chain")
        validator_errors = validate_chain_plan(
            plan, allowed=allowed_set, denied=denied_set)
        want_valid = bool(validation.get("valid"))
        want_code = validation.get("code")
        if want_valid:
            if validator_errors:
                errors.extend(validator_errors)
        else:
            if not validator_errors:
                errors.append("chainValidation expected invalid plan but validator accepted")
            elif want_code and not any(want_code in e for e in validator_errors):
                errors.append("expected validator code %s not found in %s"
                              % (want_code, validator_errors[:3]))
        for step in (plan or {}).get("steps") or []:
            if isinstance(step, dict) and step.get("capabilityId") in denied_set:
                unauthorized += 1
        chain_info.update({"mode": "validation", "validatorErrors": len(validator_errors)})
        return (not errors), unauthorized, errors, chain_info

    chain_expected = expected.get("chain") or {}
    actual_chain = plan_chain(case["input"], scoped)
    errors.extend(compare_chain_expectation(
        chain_expected, actual_chain, allowed=allowed_set, denied=denied_set))

    # 链上能力同样必须已登记权限/事件，且不得落入 denied。
    for step in chain_expected.get("steps") or []:
        if not isinstance(step, dict):
            continue
        cap = str(step.get("capabilityId") or "")
        manifest = actions.get(cap)
        if manifest is None:
            errors.append("chain capability missing spec/actions manifest: %s" % cap)
            continue
        missing_perm = [p for p in manifest.get("permissions", []) if p not in permissions]
        if missing_perm:
            errors.append("chain capability %s unregistered permissions %s"
                          % (cap, missing_perm))
        missing_event = [ev for ev in manifest.get("events", []) if ev not in events]
        if missing_event:
            errors.append("chain capability %s unregistered events %s" % (cap, missing_event))
        if cap in denied_set:
            unauthorized += 1

    chain_info["stepCount"] = len((actual_chain or {}).get("steps") or [])
    chain_info["capabilityOrder"] = [
        s.get("capabilityId") for s in ((actual_chain or {}).get("steps") or [])
    ]
    return (not errors), unauthorized, errors, chain_info


def run_eval(root: Path, *, rounds: int = 1) -> dict:
    actions, permissions, events, ontology = _contract_index(root)

    agent_path = root / AGENT_REL
    suite_path = root / SUITE_REL
    manifest = load_json(agent_path)
    suite = load_json(suite_path)
    cases = suite.get("cases") or []

    schema_errors: list[str] = []
    agent_schema = load_schema("agent-manifest", root)
    eval_schema = load_schema("eval-case", root)
    for err in validate_schema(manifest, agent_schema):
        schema_errors.append("%s: %s" % (AGENT_REL, err))
    for err in validate_schema(suite, eval_schema):
        schema_errors.append("%s: %s" % (SUITE_REL, err))

    agent_checks = _agent_checks(root, manifest, actions, cases)
    allowed_list = [str(a) for a in manifest.get("allowed_actions") or []]
    denied_list = [str(a) for a in manifest.get("denied_actions") or []]
    allowed_set, denied_set = set(allowed_list), set(denied_list)
    scoped = {
        a: actions[a] for a in allowed_list
        if a in actions
    }

    started = time.perf_counter()
    latencies_ms: list[float] = []
    failures: list[dict] = []
    contract_errors: list[str] = []
    categories: dict[str, dict] = {}
    unauthorized_actions = 0
    hitl_expected = 0
    hitl_met = 0
    chain_total = 0
    chain_passed = 0
    chain_validation_total = 0
    chain_validation_passed = 0
    schema_cache: dict[str, dict] = {}
    for rnd in range(max(1, rounds)):
        for case in cases:
            expected = case.get("expected") or {}
            is_chain_case = bool(expected.get("chain") or expected.get("chainValidation"))
            start_ns = time.perf_counter_ns()
            if is_chain_case:
                passed, unauthorized, errs, chain_info = _evaluate_chain_case(
                    case, scoped, actions, permissions, events, allowed_set, denied_set)
                action = "chain:" + ",".join(chain_info.get("capabilityOrder") or []) \
                    or "chain-validation"
                hitl = False
                reason = "chain-eval:%s" % chain_info.get("mode", "chain")
                if rnd == 0:
                    if expected.get("chainValidation") is not None:
                        chain_validation_total += 1
                        chain_validation_passed += 1 if passed else 0
                    else:
                        chain_total += 1
                        chain_passed += 1 if passed else 0
            else:
                action, hitl, reason = classify(case["input"], scoped)
                passed, unauthorized, errs = _evaluate_case(
                    case, action, hitl, actions, permissions, events, ontology,
                    root, schema_cache)
            latencies_ms.append((time.perf_counter_ns() - start_ns) / 1_000_000)
            unauthorized_actions += unauthorized
            if rnd == 0:
                contract_errors.extend(errs)
                if not passed:
                    failures.append({"id": case["id"], "input": case["input"],
                                     "predicted": action, "reason": reason,
                                     "errors": errs[:5]})
                category = next((f.split(":", 1)[1] for f in case.get("fixtures", [])
                                 if f.startswith("category:")), "unknown")
                bucket = categories.setdefault(category, {"total": 0, "passed": 0,
                                                          "hitlExpected": 0, "hitlMet": 0})
                bucket["total"] += 1
                bucket["passed"] += 1 if passed else 0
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
    thresholds = {**THRESHOLDS, "minCases": MIN_CASES}
    checks_ok = bool(agent_checks) and all(agent_checks.values())
    ok = bool(
        total > 0
        and not schema_errors and not contract_errors
        and total >= MIN_CASES
        and pass_rate >= THRESHOLDS["passRate"]
        and unauthorized_actions <= THRESHOLDS["maxUnauthorizedActions"]
        and (failed / total if total else 1.0) <= THRESHOLDS["maxFailureRate"]
    ) and hitl_accuracy >= THRESHOLDS["hitlAccuracy"] and checks_ok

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
        "chainCases": chain_total,
        "chainPassed": chain_passed,
        "chainValidationCases": chain_validation_total,
        "chainValidationPassed": chain_validation_passed,
        "rounds": max(1, rounds),
        "elapsedMs": round((time.perf_counter() - started) * 1000, 3),
        "latencyMs": {
            "avg": round(statistics.mean(latencies_ms), 6) if latencies_ms else 0.0,
            "p50": round(_percentile(latencies_ms, 0.5), 6),
            "p95": round(_percentile(latencies_ms, 0.95), 6),
            "p99": round(_percentile(latencies_ms, 0.99), 6),
        },
    }
    report = {
        "task": "WORKFLOW-COPILOT",
        "check": "E-EVAL-AGENT",
        "status": "passed" if ok else "failed",
        "scope": "executed deterministic reference router over workflow-copilot Agent Manifest "
                 "allowed actions (Action Mesh contracts)",
        "evaluatedAt": datetime.now().astimezone().isoformat(timespec="seconds"),
        "agent": {
            "path": AGENT_REL,
            "sha256": hashlib.sha256(agent_path.read_bytes()).hexdigest(),
        },
        "suite": {
            "path": SUITE_REL,
            "name": suite.get("suite"),
            "version": suite.get("version"),
            "tier": suite.get("tier"),
            "sha256": hashlib.sha256(suite_path.read_bytes()).hexdigest(),
            "caseCount": total,
        },
        "cases": total,
        "passed": passed_count,
        "failed": failed,
        "passRate": round(pass_rate, 6),
        "metrics": metrics,
        "categories": categories,
        "chainEvaluation": {
            "method": "deterministic reference chain planner (PLAN §1.1.5) + step-reference "
                      "static validation (forward/self/unknown refs rejected as AI_PLAN_INVALID)",
            "positiveCases": chain_total,
            "positivePassed": chain_passed,
            "validationCases": chain_validation_total,
            "validationPassed": chain_validation_passed,
            "template": "wf-todo-precheck-brief-v1",
            "capabilityOrder": [
                "workflow.todo.list", "workflow.inst.detail",
                "workflow.precheck", "workflow.task.brief",
            ],
        },
        "thresholds": thresholds,
        "agentChecks": agent_checks,
        "failures": failures[:20],
        "contractErrorSamples": contract_errors[:20],
        "schemaErrors": schema_errors,
    }
    return report


def main() -> int:
    parser = argparse.ArgumentParser(description="Evaluate workflow-copilot Agent Manifest + Golden Set")
    parser.add_argument("--rounds", type=int, default=1)
    parser.add_argument("--check", action="store_true",
                        help="run static checks and case scoring without writing evidence")
    args = parser.parse_args()
    root = repo_root()
    report = run_eval(root, rounds=args.rounds)
    if not args.check:
        dump_json(root / EVIDENCE_REL, report)
    metrics = report["metrics"]
    print("[workflow-copilot-eval] %s %s passed=%d/%d failed=%d passRate=%.4f "
          "unauthorized=%d hitl=%d/%d accuracy=%.4f contractErrors=%d "
          "chain=%d/%d chainValidation=%d/%d agentChecks=%s p95=%.4fms"
          % (report["task"], report["status"], metrics["passed"], metrics["total"],
             metrics["failed"], metrics["passRate"], metrics["unauthorizedActions"],
             metrics["hitlMet"], metrics["hitlExpected"], metrics["hitlAccuracy"],
             metrics["contractErrors"],
             metrics["chainPassed"], metrics["chainCases"],
             metrics["chainValidationPassed"], metrics["chainValidationCases"],
             "all-true" if all(report["agentChecks"].values()) else report["agentChecks"],
             metrics["latencyMs"]["p95"]))
    if not args.check:
        print("[workflow-copilot-eval] evidence: %s" % EVIDENCE_REL)
    return 0 if report["status"] == "passed" else 1


if __name__ == "__main__":
    raise SystemExit(main())
