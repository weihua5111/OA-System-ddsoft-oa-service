# SPDX-License-Identifier: GPL-3.0-only
"""D10-07-01 verifier: observability, alerts, cost attribution and overhead."""
from pathlib import Path

from d10_common import write_evidence
from d10_observability_gate import alert_drill, render_dashboard, trace_and_cost, _measure_overhead


def verify_d100701(root: Path) -> tuple[bool, str]:
    trace = trace_and_cost()
    alert = alert_drill()
    overhead = _measure_overhead()
    render_dashboard(trace, alert, overhead)
    write_evidence("D10-07-01", "e_trace_cost", trace)
    write_evidence("D10-07-01", "e_alert_drill", alert)
    write_evidence("D10-07-01", "e_overhead", overhead)
    ok = trace["ok"] and alert["ok"] and overhead["ok"]
    return ok, f"outbox={trace['outboxTotal']} alerts={len(alert['evaluations'])} overhead={overhead.get('overheadRatio')}"
