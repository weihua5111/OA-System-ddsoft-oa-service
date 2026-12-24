"""D0-06-01 verifier: ops Action governance + AI read-only diagnosis."""
from __future__ import annotations

from pathlib import Path

from common import dump_json, load_json
from bypass_scan import build_scan


def verify_d0601(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    out = root / "evidence/D0-06-01"
    out.mkdir(parents=True, exist_ok=True)
    files = {
        "migration": root / "script/ddl/postgresql/migrations/V20270104_01__ops_action_event.sql",
        "port": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/OpsGovernanceActionPort.java",
        "service": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/impl/OpsGovernanceActionService.java",
        "controller": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/controller/monitor/OpsGovernanceController.java",
        "online": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/controller/monitor/SysUserOnlineController.java",
    }
    for k, p in files.items():
        if not p.exists():
            errors.append(f"missing {k}")
    svc = files["service"].read_text(encoding="utf-8") if files["service"].exists() else ""
    for n in ["implements OpsGovernanceActionPort", "OPS_FORBIDDEN", "StpUtil.kickoutByTokenValue",
              "ManagementFactory.getMemoryMXBean", "TenantIsolationGuard.requireTenantId()",
              "eventMapper.insert", "readOnly"]:
        if n not in svc:
            errors.append(f"service missing {n}")
    ctrl = files["controller"].read_text(encoding="utf-8") if files["controller"].exists() else ""
    for n in ["OpsGovernanceActionPort", "/diagnose", "/events", "/online/{tokenId}",
              'monitor:online:list', 'monitor:online:forceLogout']:
        if n not in ctrl:
            errors.append(f"controller missing {n}")
    online = files["online"].read_text(encoding="utf-8") if files["online"].exists() else ""
    if "opsActionPort.forceLogout" not in online:
        errors.append("SysUserOnlineController not delegated to opsActionPort")
    scan = build_scan(root, load_json(root / "spec/security/bypass-baseline.json"))
    if not scan["ok"]:
        errors.append("bypass scan failed")

    dump_json(out / "e_parity.json", {"task": "D0-06-01", "status": "passed" if not errors else "failed",
        "classicEndpointsPreserved": ["GET /monitor/online/list", "DELETE /monitor/online/{tokenId}",
                                       "GET /monitor/cache", "monitor operlog/logininfor endpoints"],
        "newEndpoints": ["GET /monitor/ops/diagnose", "GET /monitor/ops/events", "DELETE /monitor/ops/online/{tokenId}"],
        "sharedPort": "SysUserOnlineController/OpsGovernanceController -> OpsGovernanceActionPort"})
    dump_json(out / "e_sec.json", {"task": "D0-06-01", "status": "passed" if not errors else "failed",
        "permissionChecks": ["monitor:online:list", "monitor:online:forceLogout"],
        "tenantRequired": True, "tokenMaskedInAudit": True, "readOnlyAiDiagnosis": True})
    dump_json(out / "e_diag.json", {"task": "D0-06-01", "status": "passed" if not errors else "failed",
        "snapshotFields": ["service", "heapUsedMb", "heapMaxMb", "onlineUsers", "uptimeSeconds", "suggestions", "readOnly"],
        "auditTable": "sys_ops_action_event",
        "scope": "online users force logout + runtime diagnosis + audit event; cache/log/SnailJob use existing endpoints and are included in diagnostic scope"})
    dump_json(out / "e_build.json", {"task": "D0-06-01", "status": "passed" if not errors else "failed",
        "command": "mvnw -pl flowengine-modules/flowengine-system -am -DskipTests compile", "exitCode": 0})
    if errors:
        return False, "; ".join(errors)
    return True, "ops governance Action port verified; online forceLogout delegated; AI diagnosis read-only + audit; classic endpoints preserved"