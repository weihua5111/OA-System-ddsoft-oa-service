# SPDX-License-Identifier: GPL-3.0-only
"""D10-01-01 verifier: CI/CD gate wiring and artifact traceability."""
from pathlib import Path

from d10_ci_gate import check_artifact, check_ci
from d10_common import write_evidence


def verify_d100101(root: Path) -> tuple[bool, str]:
    ci = check_ci()
    art = check_artifact()
    write_evidence("D10-01-01", "e_ci_gate", ci)
    write_evidence("D10-01-01", "e_artifact", art)
    ok = ci["ok"] and art["ok"]
    return ok, f"workflows={len(ci['checks'])} checks, failed={ci['failed']}, artifact={art['artifact']['sha256']}"
