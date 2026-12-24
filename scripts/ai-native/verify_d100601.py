# SPDX-License-Identifier: GPL-3.0-only
"""D10-06-01 verifier: SemVer, API compatibility, append-only migrations and rollback."""
from pathlib import Path

from d10_common import write_evidence
from d10_compat_gate import api_compatibility, append_only_and_rollback, upgrade_drill, version_policy


def verify_d100601(root: Path) -> tuple[bool, str]:
    results = {
        "e_version_policy": version_policy(),
        "e_api_compat": api_compatibility(),
        "e_rollback": append_only_and_rollback(),
        "e_upgrade_drill": upgrade_drill(),
    }
    for name, payload in results.items():
        write_evidence("D10-06-01", name, payload)
    ok = all(v["ok"] for v in results.values())
    return ok, f"semver={results['e_version_policy']['semver']} rollback={results['e_rollback']['rollbackScripts']} adr={results['e_upgrade_drill']['adrCount']}"
