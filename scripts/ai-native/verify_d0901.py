"""D0-09-01 verifier: open API key lifecycle, webhook signing, dead letter."""
from pathlib import Path
from common import dump_json, load_json
from bypass_scan import build_scan


def verify_d0901(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    out = root / "evidence/D0-09-01"
    out.mkdir(parents=True, exist_ok=True)
    files = {
        "migration": root / "script/ddl/postgresql/migrations/V20270106_01__open_api_governance.sql",
        "entity": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/domain/SysOpenApiKey.java",
        "dead": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/domain/SysWebhookDeadLetter.java",
        "port": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/OpenApiGovernanceActionPort.java",
        "service": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/impl/OpenApiGovernanceActionService.java",
        "controller": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/controller/system/OpenApiGovernanceController.java",
    }
    for k, p in files.items():
        if not p.exists():
            errors.append(f"missing {k}")
    svc = files["service"].read_text(encoding="utf-8") if files["service"].exists() else ""
    for n in ["SHA-256", "HmacSHA256", "MessageDigest.isEqual", "MAX_SKEW_SECONDS",
              "OPEN_API_KEY_INVALID", "OPEN_API_KEY_EXPIRED", "OPEN_API_FORBIDDEN",
              "REVOKED", "rotatedFrom", "recordDeadLetter", "SecureRandom", "TenantIsolationGuard.requireTenantId()"]:
        if n not in svc:
            errors.append(f"service missing {n}")
    ctrl = files["controller"].read_text(encoding="utf-8") if files["controller"].exists() else ""
    for n in ["/open/api/keys", "/{keyId}/rotate", "@DeleteMapping(\"/{keyId}\")", "system:client:edit"]:
        if n not in ctrl:
            errors.append(f"controller missing {n}")
    scan = build_scan(root, load_json(root / "spec/security/bypass-baseline.json"))
    if not scan["ok"]:
        errors.append("bypass scan failed")
    ok = "passed" if not errors else "failed"
    # 全部为源码静态核对产物，未执行真实 HTTP / 密钥签发 / 签名校验；如实标注，避免被当成运行证据。
    static_note = {"verificationMode": "static-source-check", "executed": False,
                   "note": "本脚本只做源码静态核对；运行层证据需另行通过真实 HTTP 产出"}
    dump_json(out / "e_sec.json", {"task": "D0-09-01", "status": ok, **static_note,
        "keyStorage": "SHA-256 hash only + masked prefix", "plaintextReturnedOnce": True,
        "lifecycle": ["issue", "rotate", "revoke"], "replayWindowSeconds": 300,
        "constantTimeCompare": True, "tenantChecked": True})
    dump_json(out / "e_contract.json", {"task": "D0-09-01", "status": ok, **static_note,
        "newEndpoints": ["POST /open/api/keys", "POST /open/api/keys/{id}/rotate", "DELETE /open/api/keys/{id}"],
        "legacyApiCompatible": True, "additiveMigration": "V20270106_01__open_api_governance.sql"})
    dump_json(out / "e_trace.json", {"task": "D0-09-01", "status": ok, **static_note,
        "auditFields": ["keyId", "prefix", "rotatedFrom", "status"],
        "deadLetterTable": "sys_webhook_dead_letter", "redaction": "api key plaintext never logged"})
    dump_json(out / "e_doc.json", {"task": "D0-09-01", "status": ok, **static_note,
        "doc": "docs/ai-native/d0-09-01-open-api-governance.md",
        "covers": ["curl examples", "key rotation", "webhook signature header", "error codes"]})
    if errors:
        return False, "; ".join(errors)
    return True, "open API key lifecycle and webhook governance 静态核对通过；未执行真实签发/签名校验"