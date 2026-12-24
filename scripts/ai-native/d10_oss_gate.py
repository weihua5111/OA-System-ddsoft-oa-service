# SPDX-License-Identifier: GPL-3.0-only
"""D10-08-01：SPDX 文件头、依赖许可证、CycloneDX SBOM 与发布合规检查。"""
from __future__ import annotations

import argparse
import hashlib
import json
import re
import sys
from pathlib import Path
from typing import Any

from common import dump_json
from d10_common import gate_main, run_py

TASK = "D10-08-01"
ROOT = Path(__file__).resolve().parents[2]
SPDX = "SPDX-License-Identifier: GPL-3.0-only"
BLOCKING_LICENSES = re.compile(r"\b(AGPL-3\.0|SSPL|Elastic License|Commons Clause)\b", re.I)


def _spdx_scope() -> list[Path]:
    base = ROOT / "scripts/ai-native"
    return (sorted(base.glob("d10_*.py")) + sorted(base.glob("verify_d100?01.py"))
            + [ROOT / "examples/action-gateway/call_d8_list.mjs",
               ROOT / "examples/action-gateway/sdk/ActionGatewayClient.java",
               ROOT / "examples/action-gateway/sdk/actionGateway.ts"])


def spdx_headers() -> dict[str, Any]:
    files = [p for p in _spdx_scope() if p.is_file()]
    missing = [str(p.relative_to(ROOT)) for p in files if SPDX not in p.read_text(encoding="utf-8")]
    return {"ok": bool(files) and not missing, "filesChecked": len(files), "missing": missing}


def _direct_dependencies() -> list[dict[str, str]]:
    pom = (ROOT / "pom.xml").read_text(encoding="utf-8")
    deps = []
    for block in re.findall(r"<dependency>(.*?)</dependency>", pom, re.S):
        g = re.search(r"<groupId>([^<]+)</groupId>", block)
        a = re.search(r"<artifactId>([^<]+)</artifactId>", block)
        v = re.search(r"<version>([^<]+)</version>", block)
        if g and a and v and "${" not in v.group(1):
            deps.append({"groupId": g.group(1), "artifactId": a.group(1), "version": v.group(1)})
    return deps


def generate_sbom() -> dict[str, Any]:
    deps = _direct_dependencies()
    notices = (ROOT / "THIRD_PARTY_NOTICES.md").read_text(encoding="utf-8")
    components = []
    for dep in deps:
        key = f"{dep['groupId']}:{dep['artifactId']}"
        declared = "UNKNOWN"
        for license_name in ("Apache License 2.0", "MIT", "Universal Permissive License 1.0", "GPL-3.0-only"):
            if license_name.lower() in notices.lower() and any(
                    token.lower() in notices.lower() for token in dep["artifactId"].split("-") if len(token) > 3):
                declared = license_name
                break
        components.append({
            "bom-ref": f"pkg:maven/{key}@{dep['version']}",
            "type": "library", "name": key, "version": dep["version"],
            "licenses": [{"license": {"id": declared}}] if declared != "UNKNOWN"
                        else [{"license": {"name": "UNKNOWN"}}],
        })
    sbom = {
        "bomFormat": "CycloneDX", "specVersion": "1.5", "version": 1,
        "metadata": {
            "component": {"type": "application", "name": "oa-service", "version": "6.0.0",
                          "licenses": [{"license": {"id": "GPL-3.0-only"}}]},
            "tools": [{"name": "d10_oss_gate.py"}],
        },
        "components": components,
    }
    out = ROOT / "evidence/D10-08-01/sbom.cdx.json"
    dump_json(out, sbom)
    return {"ok": len(components) >= 5, "path": "evidence/D10-08-01/sbom.cdx.json",
            "directDependencies": len(components), "sha256": hashlib.sha256(out.read_bytes()).hexdigest(),
            "scopeNote": "由根 pom.xml 声明依赖生成 CycloneDX 1.5 直接依赖 SBOM；传递依赖由 CI Trivy/SCA 覆盖"}


def license_compliance() -> dict[str, Any]:
    rc, out, err = run_py("scripts/license-brand-check.py")
    baseline = json.loads((ROOT / "license-brand-baseline.json").read_text(encoding="utf-8"))
    required = all((ROOT / p).is_file() for p in baseline.get("required_files", []))
    pom = (ROOT / "pom.xml").read_text(encoding="utf-8")
    license_text = (ROOT / "LICENSE").read_text(encoding="utf-8")
    notices = (ROOT / "THIRD_PARTY_NOTICES.md").read_text(encoding="utf-8")
    incompatible = BLOCKING_LICENSES.findall(notices)
    ok = (rc == 0 and required and baseline.get("license") == "GPL-3.0-only"
          and "GPL-3.0-only" in pom and "GNU GENERAL PUBLIC LICENSE" in license_text
          and not incompatible)
    return {"ok": ok, "license": baseline.get("license"), "baselineCheckRc": rc,
            "requiredFiles": required, "incompatibleLicenses": incompatible,
            "baselineOutputTail": (out + err)[-200:]}


def release_check() -> dict[str, Any]:
    release = (ROOT / ".github/workflows/release.yml").read_text(encoding="utf-8")
    ci = (ROOT / ".github/workflows/ci.yml").read_text(encoding="utf-8")
    checks = {
        "sha256sums": "SHA256SUMS.txt" in release,
        "artifactJar": "flowengine-server.jar" in release,
        "migrationsZip": "migrations.zip" in release,
        "secretScan": "gitleaks" in ci,
        "filesystemSca": "trivy-action" in ci,
    }
    return {"ok": all(checks.values()), "checks": checks}


def main() -> int:
    return gate_main(TASK, {
        "e_spdx": spdx_headers(),
        "e_sbom": generate_sbom(),
        "e_license": license_compliance(),
        "e_release_check": release_check(),
    })


if __name__ == "__main__":
    sys.exit(main())
