# SPDX-License-Identifier: GPL-3.0-only
"""D10-01-01：CI 门禁完整性与制品版本化/可追溯性实测校验。"""
from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path
from typing import Any

from common import dump_json, repo_root
from d10_common import gate_main, git_head, now_iso, parse_yaml_steps, sha256_file

TASK = "D10-01-01"
ROOT = repo_root()


def _workflow(name: str) -> str:
    return (ROOT / ".github" / "workflows" / name).read_text(encoding="utf-8")


def _steps_are_well_formed(text: str) -> tuple[bool, list[str]]:
    problems: list[str] = []
    steps = parse_yaml_steps(text)
    if len(steps) != len(set(steps)):
        dup = sorted({s for s in steps if steps.count(s) > 1})
        problems.append(f"duplicate step names: {dup}")
    run_lines = [i for i, line in enumerate(text.splitlines()) if re.match(r"^        run:\s*\|?\s*$", line)]
    name_lines = [i for i, line in enumerate(text.splitlines()) if line.startswith("      - name:")]
    if len(run_lines) > len(name_lines):
        problems.append(f"orphan run blocks: run={len(run_lines)} name={len(name_lines)}")
    return not problems, problems


REQUIRED_CI_GATES = [
    "verify -Pci", "check_duplicate_fqns.py", "check_controller_auth.py",
    "check_flyway_integrity.py", "check_prod_secret_defaults.py", "check_anonymous_endpoints.py",
    "check_contract_compat.py", "check_jacoco_gates.py", "gitleaks", "trivy-action",
]
REQUIRED_NATIVE_GATES = [
    "spec_lint.py", "coverage.py", "half_done_scan.py", "unittest discover",
] + [f"verify.py --task D10-{i:02d}-01" for i in range(1, 10)]


def _token_check(text: str, tokens: list[str]) -> dict[str, Any]:
    missing = [t for t in tokens if t not in text]
    return {"ok": not missing, "missing": missing}


def check_ci() -> dict[str, Any]:
    ci = _workflow("ci.yml")
    native = _workflow("ai-native-gates.yml")
    release = _workflow("release.yml")
    makefile = (ROOT / "Makefile").read_text(encoding="utf-8")

    checks: dict[str, Any] = {}
    for name, text in (("ci.yml", ci), ("ai-native-gates.yml", native), ("release.yml", release)):
        ok, problems = _steps_are_well_formed(text)
        checks[f"{name}-well-formed"] = {"ok": ok, "steps": len(parse_yaml_steps(text)), "problems": problems}

    checks["pr-and-push-trigger"] = {
        "ok": all(k in native and k in ci for k in ("pull_request:", "push:", "branches: [main]")),
    }
    checks["ci-required-gates"] = _token_check(ci, REQUIRED_CI_GATES)
    checks["ai-native-required-gates"] = _token_check(native, REQUIRED_NATIVE_GATES)
    checks["release-artifact-integrity"] = _token_check(
        release, ["tags:", "SHA256SUMS.txt", "sha256sum", "flowengine-server.jar", "migrations.zip"])
    checks["make-verify-entry"] = _token_check(
        makefile, ["spec-lint:", "inventory:", "coverage:", "verify:", "ai-native-tests:"])
    ok = all(v.get("ok") for v in checks.values())
    return {
        "ok": ok,
        "scope": "GitHub Actions workflows + Makefile gate wiring",
        "checks": checks,
        "failed": [k for k, v in checks.items() if not v.get("ok")],
    }


def check_artifact() -> dict[str, Any]:
    jar = ROOT / "flowengine-server" / "target" / "flowengine-server.jar"
    pom = (ROOT / "pom.xml").read_text(encoding="utf-8")
    m = re.search(r"<version>(\d+\.\d+\.\d+(?:-[A-Za-z0-9.]+)?)</version>", pom)
    version = m.group(1) if m else "unknown"
    migrations = sorted((ROOT / "script/ddl/postgresql/migrations").glob("V*__*.sql"))
    artifact = {
        "exists": jar.is_file(),
        "path": "flowengine-server/target/flowengine-server.jar",
        "sizeBytes": jar.stat().st_size if jar.is_file() else 0,
        "sha256": sha256_file(jar) if jar.is_file() else None,
        "semver": version,
        "commit": git_head(ROOT),
        "generatedAt": now_iso(),
        "migrationCount": len(migrations),
        "migrationChecksums": {p.name: sha256_file(p) for p in migrations[-10:]},
    }
    release = _workflow("release.yml")
    ok = (artifact["exists"] and artifact["sizeBytes"] > 0 and version != "unknown"
          and "sha256sum * > SHA256SUMS.txt" in release and artifact["commit"] != "")
    return {
        "ok": ok,
        "status": "passed" if ok else "failed",
        "scope": "Reproducible release artifact identity and digest traceability",
        "artifact": artifact,
    }


def main() -> int:
    ci = check_ci()
    art = check_artifact()
    return gate_main(TASK, {"e_ci_gate": ci, "e_artifact": art},
                     {"version": art["artifact"]["semver"], "sha256": art["artifact"]["sha256"]})


if __name__ == "__main__":
    sys.exit(main())
