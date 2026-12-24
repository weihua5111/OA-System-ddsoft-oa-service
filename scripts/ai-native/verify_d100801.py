# SPDX-License-Identifier: GPL-3.0-only
"""D10-08-01 verifier: SPDX, SBOM, license compatibility and release check."""
from pathlib import Path

from d10_common import write_evidence
from d10_oss_gate import TASK, generate_sbom, license_compliance, release_check, spdx_headers


def verify_d100801(root: Path) -> tuple[bool, str]:
    results = {
        "e_spdx": spdx_headers(),
        "e_sbom": generate_sbom(),
        "e_license": license_compliance(),
        "e_release_check": release_check(),
    }
    for name, payload in results.items():
        write_evidence(TASK, name, payload)
    ok = all(v["ok"] for v in results.values())
    return ok, f"spdx={results['e_spdx']['filesChecked']} sbom={results['e_sbom']['directDependencies']} license={results['e_license']['license']}"
