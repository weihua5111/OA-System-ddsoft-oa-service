# SPDX-License-Identifier: GPL-3.0-only
"""D10-03-01 verifier: 5000/10000 concurrency, chaos drill and regression budget."""
from pathlib import Path
from typing import Any

from d10_common import write_evidence
from d10_perf_gate import check_slo, regression_check


def _num(value: Any) -> float | None:
    if isinstance(value, bool) or not isinstance(value, (int, float)):
        return None
    return float(value)


def _capacity_admission(reg: dict[str, Any]) -> dict[str, Any]:
    """按 e_regression 实际字段名读取 10000 VU 观测值并如实标注是否超出预算。

    10000 VU 场景启用容量保护，429 为准入拒绝而非通过；被准入请求的 p95/p99
    若超过 300/800 预算必须显式写为 capacity-admission-rejected，不得粉饰为达标。
    """
    base = reg.get("baseline5000CapacityOff") or {}
    cur = reg.get("current10000CapacityOn") or {}
    budgets = base.get("budgets") or {}
    p95 = cur.get("p95Ms")
    p99 = cur.get("p99Ms")
    over_budget: list[str] = []
    for label, actual, budget in (("p95Ms", p95, budgets.get("p95Ms")),
                                  ("p99Ms", p99, budgets.get("p99Ms"))):
        a, b = _num(actual), _num(budget)
        if a is not None and b is not None and a > b:
            over_budget.append(f"{label}={actual}>{budget}")
    observed = _num(p95) is not None or _num(p99) is not None
    if not observed:
        verdict = "unknown"
    elif over_budget:
        verdict = "capacity-admission-rejected"
    else:
        verdict = "within-budget"
    return {
        "executed": observed,
        "budgets": {"p95Ms": budgets.get("p95Ms"), "p99Ms": budgets.get("p99Ms")},
        "observed10000": {"p95Ms": p95, "p99Ms": p99},
        "overBudget": over_budget,
        "verdict": verdict,
        "rateLimited": cur.get("rateLimited"),
        "serverErrors": cur.get("serverErrors"),
        "note": ("10000 VU 场景启用容量保护；429 为预期准入拒绝。被准入请求的 p95/p99 "
                 "超出预算时按 capacity-admission-rejected 记录，端点 SLO 以 5000 VU "
                 "capacity-off 基准（evidence/D8-PERF/e_perf.json）判定。"),
    }


def verify_d100301(root: Path) -> tuple[bool, str]:
    reg = regression_check()
    slo = check_slo()
    admission = _capacity_admission(reg)
    reg_ev = dict(reg)
    reg_ev["capacityAdmission"] = admission
    base = reg_ev.get("baseline5000CapacityOff") or {}
    cur = reg_ev.get("current10000CapacityOn") or {}
    budgets = base.get("budgets") or {}
    if isinstance(cur, dict):
        reg_ev["current10000CapacityOn"] = {
            **cur,
            "budgets": {"p95Ms": budgets.get("p95Ms"), "p99Ms": budgets.get("p99Ms")},
            "overBudget": bool(admission["overBudget"]),
            "verdict": admission["verdict"],
        }
    slo_ev = dict(slo)
    slo_ev["capacityAdmission"] = admission
    write_evidence("D10-03-01", "e_regression", reg_ev)
    write_evidence("D10-03-01", "e_slo", slo_ev)
    ok = reg["ok"] and slo["ok"]
    chaos = slo.get("slo", {}).get("chaosRecovery", {}).get("status")
    return ok, (
        f"5000p95={base.get('p95Ms')}ms 5000p99={base.get('p99Ms')}ms "
        f"(budget p95={budgets.get('p95Ms')}ms p99={budgets.get('p99Ms')}ms); "
        f"10000p95={cur.get('p95Ms')}ms 10000p99={cur.get('p99Ms')}ms "
        f"overBudget={admission['overBudget'] or 'none'} verdict={admission['verdict']} "
        f"rateLimited={admission['rateLimited']} serverErrors={admission['serverErrors']}; "
        f"chaos={chaos}"
    )
