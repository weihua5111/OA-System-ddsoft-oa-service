# SPDX-License-Identifier: GPL-3.0-only
"""D10-04-01 verifier: security matrix, LLM red team, audit chain and supply chain."""
from pathlib import Path

from d10_common import write_evidence
from d10_sec_gate import audit_chain, sec_summary, supply_chain


def verify_d100401(root: Path) -> tuple[bool, str]:
    summary = sec_summary()
    audit = audit_chain()
    supply = supply_chain()
    write_evidence("D10-04-01", "e_sec_summary", summary)
    write_evidence("D10-04-01", "e_audit", audit)
    write_evidence("D10-04-01", "e_supply_chain", supply)
    ok = summary["ok"] and audit["ok"] and supply["ok"]
    return ok, f"matrix={summary['permissionMatrix']['status']} llm={summary['llmRedTeam']['status']} audit={audit['ok']} supply={supply['ok']}"
