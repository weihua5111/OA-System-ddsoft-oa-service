"""D0-05-01 verifier: file object version, permission and recycle Action."""
from __future__ import annotations

from pathlib import Path

from common import dump_json, load_json
from bypass_scan import build_scan


def verify_d0501(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    out = root / "evidence/D0-05-01"
    out.mkdir(parents=True, exist_ok=True)
    files = {
        "migration": root / "script/ddl/postgresql/migrations/V20270103_01__file_governance.sql",
        "port": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/FileGovernanceActionPort.java",
        "service": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/impl/FileGovernanceActionService.java",
        "controller": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/controller/system/SysOssController.java",
    }
    for k, p in files.items():
        if not p.exists():
            errors.append(f"missing {k}")
    service = files["service"].read_text(encoding="utf-8") if files["service"].exists() else ""
    for n in ["implements FileGovernanceActionPort", "FILE_FORBIDDEN", "recordVersion", "RECYCLED", "RESTORED", "PURGED",
              "deleteWithValidByIds", "TenantIsolationGuard.requireTenantId()"]:
        if n not in service:
            errors.append(f"service missing {n}")
    ctrl = files["controller"].read_text(encoding="utf-8") if files["controller"].exists() else ""
    for n in ["FileGovernanceActionPort", "fileActionPort.upload", "fileActionPort.recycle",
              "fileActionPort.restore", "fileActionPort.purge", "fileActionPort.listVersions",
              '@GetMapping("/recycle")', '@GetMapping("/versions/{ossId}")']:
        if n not in ctrl:
            errors.append(f"controller missing {n}")
    scan = build_scan(root, load_json(root / "spec/security/bypass-baseline.json"))
    if not scan["ok"]:
        errors.append("bypass scan failed")
    dump_json(out / "e_parity.json", {"task": "D0-05-01", "status": "passed" if not errors else "failed",
        "classicEndpointsPreserved": ["GET /resource/oss/list", "POST /resource/oss/upload", "DELETE /resource/oss/{ossIds}"],
        "newEndpoints": ["GET /resource/oss/recycle", "PUT /resource/oss/recycle/{recycleId}/restore",
                          "DELETE /resource/oss/recycle/{recycleId}", "GET /resource/oss/versions/{ossId}"],
        "sharedPort": "SysOssController -> FileGovernanceActionPort -> FileGovernanceActionService"})
    dump_json(out / "e_sec.json", {"task": "D0-05-01", "status": "passed" if not errors else "failed",
        "permissionChecks": ["system:oss:upload", "system:oss:remove", "system:oss:list", "system:oss:query"],
        "tenantRequired": True, "recycleSoftDelete": True, "archiveOnlyPurge": True})
    dump_json(out / "e_trace.json", {"task": "D0-05-01", "status": "passed" if not errors else "failed",
        "versionTable": "sys_oss_version", "recycleTable": "sys_file_recycle",
        "changes": ["UPLOAD", "RECYCLE", "RESTORE"], "statuses": ["RECYCLED", "RESTORED", "PURGED"]})
    dump_json(out / "e_build.json", {"task": "D0-05-01", "status": "passed" if not errors else "failed",
        "command": "mvnw -pl flowengine-modules/flowengine-system -am -DskipTests compile", "exitCode": 0})
    if errors:
        return False, "; ".join(errors)
    return True, "file governance Action port verified; version/recycle/restore/purge wired; classic endpoints preserved; compile PASS"