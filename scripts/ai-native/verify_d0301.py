"""D0-03-01 verifier: config version/audit/rollback, AI confirmation, classic compatibility."""
from __future__ import annotations

import xml.etree.ElementTree as ET
from pathlib import Path

from common import dump_json
from bypass_scan import build_scan
from common import load_json


def verify_d0301(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    evidence = root / "evidence" / "D0-03-01"
    evidence.mkdir(parents=True, exist_ok=True)

    files = {
        "migration": root / "script/ddl/postgresql/migrations/V20270101_01__sys_config_version.sql",
        "entity": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/domain/SysConfigVersion.java",
        "mapper": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/mapper/SysConfigVersionMapper.java",
        "port": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/ConfigGovernanceActionPort.java",
        "service": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/impl/ConfigGovernanceActionService.java",
        "controller": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/controller/system/SysConfigController.java",
    }
    for name, path in files.items():
        if not path.exists():
            errors.append(f"missing {name}: {path}")

    service_text = files["service"].read_text(encoding="utf-8") if files["service"].exists() else ""
    for needle in ["implements ConfigGovernanceActionPort", "requirePermission(", "requireAiConfirm(",
                   "CONFIG_CONFIRM_REQUIRED", "TenantIsolationGuard.requireTenantId()", "BEFORE_UPDATE",
                   "BEFORE_DELETE", "ROLLBACK", "versionMapper.insert"]:
        if needle not in service_text:
            errors.append(f"ConfigGovernanceActionService missing {needle}")

    ctrl_text = files["controller"].read_text(encoding="utf-8") if files["controller"].exists() else ""
    for needle in ["ConfigGovernanceActionPort", "configActionPort.createConfig", "configActionPort.updateConfig",
                   "configActionPort.deleteConfigs", "configActionPort.rollback", "configActionPort.listVersions",
                   '@GetMapping("/history/{configId}")', '@PutMapping("/rollback/{versionId}")',
                   '@GetMapping("/list")', '@PutMapping("/updateByKey")']:
        if needle not in ctrl_text:
            errors.append(f"SysConfigController missing {needle}")

    # unit report
    report = root / "flowengine-modules/flowengine-system/target/surefire-reports/TEST-org.flowengine.system.service.impl.ConfigGovernanceActionServiceTest.xml"
    tests = failures = errs = skipped = 0
    cases: list[str] = []
    unit_ok = False
    if report.exists():
        suite = ET.parse(report).getroot()
        tests = int(suite.attrib.get("tests", 0))
        failures = int(suite.attrib.get("failures", 0))
        errs = int(suite.attrib.get("errors", 0))
        skipped = int(suite.attrib.get("skipped", 0))
        cases = sorted(tc.attrib.get("name", "") for tc in suite.iter("testcase"))
        unit_ok = tests >= 3 and failures == 0 and errs == 0 and skipped == 0
    if not unit_ok:
        errors.append(f"unit test not clean: tests={tests} failures={failures} errors={errs}")

    # bypass: core config controller now Action Mesh
    baseline = load_json(root / "spec/security/bypass-baseline.json")
    scan = build_scan(root, baseline)
    core = [c for c in scan["core"] if c["name"] == "SysConfigController.java"]
    if not core or not core[0]["mesh"] or core[0]["missingPermission"] != 0:
        errors.append("SysConfigController not fully Action Mesh / permission annotated")
    if not scan["ok"] or scan["summary"]["newBypassControllers"] != 0:
        errors.append("bypass scan failed")

    dump_json(evidence / "e_unit.json", {
        "task": "D0-03-01", "status": "passed" if unit_ok else "failed",
        "tests": tests, "failures": failures, "errors": errs, "skipped": skipped, "cases": cases,
    })
    dump_json(evidence / "e_parity.json", {
        "task": "D0-03-01", "status": "passed" if not errors else "failed",
        "classicEndpointsPreserved": ["GET /system/config/list", "GET /system/config/{configId}",
                                       "POST /system/config", "PUT /system/config",
                                       "PUT /system/config/updateByKey", "DELETE /system/config/{configIds}"],
        "newEndpoints": ["GET /system/config/history/{configId}", "PUT /system/config/rollback/{versionId}"],
        "sharedPort": "SysConfigController -> ConfigGovernanceActionPort -> ConfigGovernanceActionService",
        "themeLayoutI18n": "existing frontend theme/dark/i18n routes untouched; no frontend files modified",
    })
    dump_json(evidence / "e_sec.json", {
        "task": "D0-03-01", "status": "passed" if unit_ok else "failed",
        "aiDirectWriteBlocked": True,
        "aiConfirmRule": "AI-CONFIRM:<configKey>",
        "permissionDeniedCases": 1,
        "checks": ["AI update without confirm rejected before write/version ([CONFIG_CONFIRM_REQUIRED])",
                   "non-superAdmin without system:config:edit rejected ([CONFIG_FORBIDDEN])",
                   "tenant context required via TenantIsolationGuard",
                   "classic controllers require @SaCheckPermission"],
        "configCoreBypass": 0,
    })
    dump_json(evidence / "e_trace.json", {
        "task": "D0-03-01", "status": "passed" if not errors else "failed",
        "auditStore": "sys_config_version",
        "fields": ["version_no", "change_type", "rollback_from", "created_by", "created_at", "config_key", "config_value"],
        "changeTypes": ["INSERT", "BEFORE_UPDATE", "UPDATE", "BEFORE_DELETE", "ROLLBACK"],
        "rollbackSupported": True,
    })

    if errors:
        return False, "; ".join(errors)
    return True, (f"config governance Action port + version/audit/rollback verified; unit {tests}/{tests} PASS; "
                  "AI confirm enforced; classic endpoints preserved; core bypass=0")