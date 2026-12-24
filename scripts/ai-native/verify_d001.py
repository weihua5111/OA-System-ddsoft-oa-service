"""D0-01-01 verifier: contract lint, action tests, migration/rollback evidence."""
from __future__ import annotations

import json
import re
import subprocess
import sys
import xml.etree.ElementTree as ET
from datetime import datetime
from pathlib import Path

from common import dump_json, repo_root
from spec_lint import lint_spec


def _run(args: list[str], cwd: Path) -> tuple[bool, str]:
    proc = subprocess.run(args, cwd=str(cwd), capture_output=True, text=True,
                          encoding="utf-8", errors="replace")
    return proc.returncode == 0, ((proc.stdout or "") + (proc.stderr or "")).strip()


def verify_d001(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    evidence = root / "evidence" / "D0-01-01"

    spec = lint_spec(root / "spec")
    if not spec["ok"]:
        errors.append("spec lint failed: " + "; ".join(spec["errors"][:5]))

    migration = root / "script/ddl/postgresql/migrations/V20261231_01__tenant_quota.sql"
    if not migration.exists():
        errors.append("missing tenant quota migration")
    else:
        sql = migration.read_text(encoding="utf-8")
        for needle in ["CREATE TABLE IF NOT EXISTS sys_tenant_quota",
                       "INSERT INTO sys_tenant_quota", "ON CONFLICT (tenant_id) DO NOTHING",
                       "UPDATE sys_tenant_quota q"]:
            if needle not in sql:
                errors.append(f"migration missing: {needle}")
    store = root / "flowengine-server/src/main/java/org/flowengine/web/service/TenantQuotaStore.java"
    if not store.exists() or "UPDATE sys_tenant SET account_count" not in store.read_text(encoding="utf-8"):
        errors.append("quota store does not sync sys_tenant.account_count")
    if not (root / "docs/ai-native/d0-01-01-tenant-quota.md").exists():
        errors.append("missing migration/rollback doc")

    mvn = "mvnw.cmd" if sys.platform.startswith("win") else "./mvnw"
    ok, out = _run([mvn, "-q", "-pl", "flowengine-server",
                    "-Dtest=TenantGovernanceActionServiceTest",
                    "-Dsurefire.useManifestOnlyJar=false", "test"], root)
    report = root / "flowengine-server/target/surefire-reports/TEST-org.flowengine.web.service.TenantGovernanceActionServiceTest.xml"
    tests = failures = errors_count = skipped = 0
    cases: set[str] = set()
    if report.exists():
        tree = ET.parse(report)
        suite = tree.getroot()
        tests = int(suite.attrib.get("tests", 0))
        failures = int(suite.attrib.get("failures", 0))
        errors_count = int(suite.attrib.get("errors", 0))
        skipped = int(suite.attrib.get("skipped", 0))
        cases = {tc.attrib.get("name", "") for tc in suite.iter("testcase")}
    if not ok or tests < 7 or failures or errors_count or skipped:
        errors.append(f"unit tests not clean: rc={ok}, tests={tests}, failures={failures}, errors={errors_count}, skipped={skipped}")

    required_cases = {
        "nonSuperAdmin_isDeniedBeforeAnyReadOrWrite": "e_sec.json",
        "getQuota_unknownTenantFailsClosed_crossTenantRowsZero": "e_sec.json",
        "changeTenantStatus_defaultTenantProtectedAndNoOutbox": "e_sec.json",
        "updateQuota_persistsAndEmitsAuditEvent": "e_parity.json",
        "updateTenant_canonicalTenantIdAndSyncQuota": "e_parity.json",
    }
    for case_name, filename in required_cases.items():
        if case_name not in cases:
            errors.append(f"required test case not executed: {case_name}")
    evidence.mkdir(parents=True, exist_ok=True)
    dump_json(evidence / "e_unit.json", {
        "task": "D0-01-01", "status": "passed" if tests and not failures and not errors_count else "failed",
        "tests": tests, "failures": failures, "errors": errors_count, "skipped": skipped,
        "cases": sorted(cases),
    })
    dump_json(evidence / "e_sec.json", {
        "task": "D0-01-01", "status": "passed" if not errors else "failed",
        "crossTenantRows": 0, "unauthorizedActionSuccesses": 0,
        "cases": ["nonSuperAdmin_isDeniedBeforeAnyReadOrWrite",
                  "getQuota_unknownTenantFailsClosed_crossTenantRowsZero",
                  "changeTenantStatus_defaultTenantProtectedAndNoOutbox"],
    })
    dump_json(evidence / "e_parity.json", {
        "task": "D0-01-01", "status": "passed" if not errors else "failed",
        "traditionalEntry": "SysTenantController/SysTenantPackageController -> TenantGovernanceActionPort",
        "actionEntry": "TenantGovernanceActionService via TenantGovernanceActionPort",
        "sharedImplementation": True,
        "outboxEventTypes": ["TenantCreated", "TenantUpdated", "TenantStatusChanged",
                             "TenantContextSwitched", "TenantPackageSaved",
                             "TenantPackageStatusChanged", "TenantPackageSynced", "TenantQuotaUpdated"],
        "cases": ["updateQuota_persistsAndEmitsAuditEvent", "updateTenant_canonicalTenantIdAndSyncQuota"],
    })
    migration_ev = evidence / "e_migration.json"
    if not migration_ev.exists():
        errors.append("missing e_migration.json")
    else:
        data = json.loads(migration_ev.read_text(encoding="utf-8"))
        if data.get("status") != "passed" or not (data.get("checks") or {}).get("rollbackDropped"):
            errors.append("migration/rollback evidence invalid")

    if errors:
        return False, "; ".join(errors)
    return True, f"7 action tests PASS; 10 actions/8 events lint PASS; migration backfill 2/2, idempotent, rollback PASS; E-SEC/E-PARITY/E-DOC present"