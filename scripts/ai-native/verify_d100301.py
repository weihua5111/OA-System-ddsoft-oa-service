# SPDX-License-Identifier: GPL-3.0-only
"""D10-03-01 verifier: 5000/10000 concurrency, chaos drill and regression budget."""
from pathlib import Path

from d10_common import write_evidence
from d10_perf_gate import check_slo, regression_check


def verify_d100301(root: Path) -> tuple[bool, str]:
    reg = regression_check()
    slo = check_slo()
    write_evidence("D10-03-01", "e_regression", reg)
    write_evidence("D10-03-01", "e_slo", slo)
    ok = reg["ok"] and slo["ok"]
    return ok, f"5000p95={reg.get('baseline5000', {}).get('p95Ms')} 10000p95={reg.get('current10000', {}).get('p95Ms')} chaos={slo['slo']['chaosRecovery']['status']}"
