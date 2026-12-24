# SPDX-License-Identifier: GPL-3.0-only
"""D10-02-01 verifier: test pyramid, UI parity harness and code quality."""
from pathlib import Path

from d10_common import write_evidence
from d10_quality_gate import code_quality, parity_harness, surefire_pyramid


def verify_d100201(root: Path) -> tuple[bool, str]:
    pyramid = surefire_pyramid()
    parity = parity_harness(execute_browser=False)
    quality = code_quality()
    write_evidence("D10-02-01", "e_test_pyramid", pyramid)
    write_evidence("D10-02-01", "e_parity_harness", parity)
    write_evidence("D10-02-01", "e_code_quality", quality)
    ok = pyramid["ok"] and parity["ok"] and quality["ok"]
    return ok, (f"unit={pyramid['unit']['tests']} gate={pyramid['gateSelfTests']['tests']} "
                f"eval={pyramid['contractEval']['cases']} parity={parity['recorded']['routesPassed']}/"
                f"{parity['recorded']['routesTotal']} dup={quality['duplication']['rate']} "
                f"maxCC={quality['complexity']['maxCyclomatic']}")
