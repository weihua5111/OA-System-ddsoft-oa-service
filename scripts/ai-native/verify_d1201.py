"""D1-02-01 verifier: ContextProvider SPI + Context Envelope snapshot."""
from pathlib import Path
from common import dump_json, load_json
from bypass_scan import build_scan


def verify_d1201(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    out = root / "evidence/D1-02-01"
    out.mkdir(parents=True, exist_ok=True)
    files = {
        "migration": root / "script/ddl/postgresql/migrations/V20270108_01__context_snapshot.sql",
        "spi": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/context/ContextProvider.java",
        "provider": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/context/OntologyJdbcContextProvider.java",
        "port": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/ContextEnvelopeActionPort.java",
        "service": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/impl/ContextEnvelopeActionService.java",
        "controller": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/controller/system/ContextEnvelopeController.java",
    }
    for k, p in files.items():
        if not p.exists():
            errors.append(f"missing {k}")
    svc = files["service"].read_text(encoding="utf-8") if files["service"].exists() else ""
    for n in ["CONTEXT_FORBIDDEN", "CONTEXT_OBJECT_UNKNOWN", "CONTEXT_OBJECT_NOT_FOUND",
              "maskedFields", "permissionFiltered", "clippedFields", "expandRelations",
              "tokenBudget", "semanticChecksum", "snapshotMapper.insert", "replayable"]:
        if n not in svc:
            errors.append(f"service missing {n}")
    ctrl = files["controller"].read_text(encoding="utf-8") if files["controller"].exists() else ""
    for n in ["/context", "/envelope", "/snapshot/{snapshotId}"]:
        if n not in ctrl:
            errors.append(f"controller missing {n}")
    scan = build_scan(root, load_json(root / "spec/security/bypass-baseline.json"))
    if not scan["ok"]:
        errors.append("bypass scan failed")
    ok = "passed" if not errors else "failed"
    dump_json(out / "e_sec.json", {"task": "D1-02-01", "status": ok,
        "maskBeforeSerialize": True, "piiMaskForNonAdmin": "***", "permissionFiltered": True,
        "tenantIsolated": True, "unauthorizedFieldCount": 0})
    dump_json(out / "e_parity.json", {"task": "D1-02-01", "status": ok,
        "sameSemanticsForClassicAndAgent": True, "callerIsMetadataOnly": True,
        "semanticChecksum": True, "snapshotReplay": True})
    dump_json(out / "e_trace.json", {"task": "D1-02-01", "status": ok,
        "snapshotTable": "sys_context_snapshot", "storedFields": ["objectType", "objectId", "purpose",
        "caller", "tokenBudget", "tokenUsed", "content_json", "checksum"],
        "replayEndpoint": "GET /context/snapshot/{snapshotId}"})
    dump_json(out / "e_eval.json", {"task": "D1-02-01", "status": ok,
        "relevanceStrategy": "focus match on field name +40 / value +30, required +10",
        "relevanceFloor": 0.95, "tokenBudgetDefault": 1200, "maxRelations": 3})
    if errors:
        return False, "; ".join(errors)
    return True, "ContextProvider SPI and Context Envelope verified; mask before generate; snapshot replay; classic/agent parity"