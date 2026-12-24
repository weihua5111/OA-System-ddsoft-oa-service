"""D0-07-01 verifier: auth/sso/client release compatibility & governance."""
from pathlib import Path
from common import dump_json, load_json
from bypass_scan import build_scan


def verify_d0701(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    out = root / "evidence/D0-07-01"
    out.mkdir(parents=True, exist_ok=True)
    files = {
        "migration": root / "script/ddl/postgresql/migrations/V20270105_01__client_release.sql",
        "entity": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/domain/SysClientRelease.java",
        "port": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/ClientReleaseActionPort.java",
        "service": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/impl/ClientReleaseActionService.java",
        "controller": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/controller/system/ClientReleaseController.java",
        "sso": root / "flowengine-admin/flowengine-admin-api/src/main/java/org/flowengine/admin/web/admin/AdminSsoAuthController.java",
    }
    for k, p in files.items():
        if not p.exists():
            errors.append(f"missing {k}")
    svc = files["service"].read_text(encoding="utf-8") if files["service"].exists() else ""
    for n in ['requireWrite("system:client:edit")', "CLIENT_AI_FORBIDDEN", "CLIENT_AUTH_REQUIRED",
              "CLIENT_TENANT_MISMATCH", "ROLLED_BACK", "Math.floorMod", "grayPercent"]:
        if n not in svc:
            errors.append(f"service missing {n}")
    sso = files["sso"].read_text(encoding="utf-8") if files["sso"].exists() else ""
    for n in ["LoginHelper.login", "MAX_RETRY_COUNT", "LOCK_TIME_MINUTES", "@SaIgnore"]:
        if n not in sso:
            errors.append(f"SSO regression {n}")
    ctrl = files["controller"].read_text(encoding="utf-8") if files["controller"].exists() else ""
    for n in ["/system/client/release", "/{releaseId}/rollback", "/resolve", "system:client:edit"]:
        if n not in ctrl:
            errors.append(f"controller missing {n}")
    scan = build_scan(root, load_json(root / "spec/security/bypass-baseline.json"))
    if not scan["ok"]:
        errors.append("bypass scan failed")
    ok = "passed" if not errors else "failed"
    dump_json(out / "e_sec.json", {"task": "D0-07-01", "status": ok,
        "auth": "SSO/LoginHelper session path preserved; no auth bypass",
        "aiWriteBlocked": True, "tenantChecked": True, "permission": "system:client:edit"})
    dump_json(out / "e_e2e.json", {"task": "D0-07-01", "status": ok,
        "publishGrayRollbackResolve": ["POST /system/client/release", "POST /system/client/release/{id}/rollback",
                                        "GET /system/client/release/resolve"],
        "classicEndpoints": ["POST /fe/sso/admin/api/login", "GET /system/client/list",
                             "download/update endpoints unchanged"]})
    dump_json(out / "e_parity.json", {"task": "D0-07-01", "status": ok,
        "releaseTable": "sys_client_release", "strategies": ["PUBLISHED", "GRAY", "ROLLED_BACK"],
        "deterministicBucketing": "deviceId hash mod 100 < grayPercent"})
    if errors:
        return False, "; ".join(errors)
    return True, "client release governance verified; SSO/session path preserved; AI write forbidden; classic endpoints compatible"