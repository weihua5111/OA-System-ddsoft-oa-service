# SPDX-License-Identifier: GPL-3.0-only
"""D10-05-01 verifier: doc site, SDK, examples and open-source community gates."""
from pathlib import Path

from d10_common import write_evidence
from d10_docs_gate import community, doc_site, sdk_and_examples


def verify_d100501(root: Path) -> tuple[bool, str]:
    site = doc_site()
    sdk = sdk_and_examples()
    comm = community()
    write_evidence("D10-05-01", "e_doc_site", site)
    write_evidence("D10-05-01", "e_sdk", sdk)
    write_evidence("D10-05-01", "e_community", comm)
    ok = site["ok"] and sdk["ok"] and comm["ok"]
    return ok, f"links={site['links']} broken={len(site['brokenLinks'])} sdk={sdk['ok']} communityDrill={comm['contributionDrillFiles']}"
