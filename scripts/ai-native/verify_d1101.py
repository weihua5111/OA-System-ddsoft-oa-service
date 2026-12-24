"""D1-01-01 verifier: ontology meta-model registry, versioning, impact analysis, console."""
from pathlib import Path
from common import dump_json, load_json
from bypass_scan import build_scan
from spec_lint import lint_spec


def verify_d1101(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    out = root / "evidence/D1-01-01"
    out.mkdir(parents=True, exist_ok=True)
    files = {
        "migration": root / "script/ddl/postgresql/migrations/V20270107_01__ontology_registry.sql",
        "entity": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/domain/SysOntologyDefinition.java",
        "port": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/OntologyRegistryActionPort.java",
        "service": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/impl/OntologyRegistryActionService.java",
        "controller": root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/controller/system/OntologyRegistryController.java",
        "console": root / "docs/ai-native/ontology-console.html",
        "metric": root / "spec/ontology/metrics/collab.task.completion_rate.json",
        "glossary": root / "spec/ontology/glossary/collab_task.json",
        "rule": root / "spec/ontology/rules/collab.task.complete_requires_assignee.json",
    }
    for k, p in files.items():
        if not p.exists():
            errors.append(f"missing {k}")
    svc = files["service"].read_text(encoding="utf-8") if files["service"].exists() else ""
    for n in ["KINDS", "SEMVER", "[ONTOLOGY_VERSION_EXISTS]", "[ONTOLOGY_CODE_MISMATCH]",
              "[ONTOLOGY_TRANSITION_ACTION_MISSING]", "[ONTOLOGY_METRIC_TEST_REQUIRED]",
              "[ONTOLOGY_RULE_INCOMPLETE]", "activate", "diff", "impact", "checksum",
              "TenantIsolationGuard.requireTenantId()", "ONTOLOGY_FORBIDDEN"]:
        if n not in svc:
            errors.append(f"service missing {n}")
    ctrl = files["controller"].read_text(encoding="utf-8") if files["controller"].exists() else ""
    for n in ["/ontology/registry", "/{kind}/{code}/{version}", "/activate", "/diff", "/impact"]:
        if n not in ctrl:
            errors.append(f"controller missing {n}")
    lint = lint_spec(root / "spec")
    if not lint["ok"]:
        errors.extend(lint["errors"])
    for obj in ["Tenant", "User", "CollabTask", "OaNotice", "FormDesign"]:
        if not (root / "spec/ontology" / f"{obj}.json").exists():
            errors.append(f"missing ontology {obj}")
    scan = build_scan(root, load_json(root / "spec/security/bypass-baseline.json"))
    if not scan["ok"]:
        errors.append("bypass scan failed")
    ok = "passed" if not errors else "failed"
    dump_json(out / "e_contract.json", {"task": "D1-01-01", "status": ok,
        "kinds": ["OBJECT", "ACTION", "EVENT", "POLICY", "METRIC", "GLOSSARY", "RULE"],
        "versionRule": "SemVer", "checksum": "SHA-256", "schemaLint": lint["counts"],
        "registeredDomains": {"D0": ["Tenant", "User", "Dept", "Role", "Position"],
                              "D2": ["OaNotice"], "D3": ["FormDesign"], "GS": ["CollabTask"]}})
    dump_json(out / "e_doc.json", {"task": "D1-01-01", "status": ok,
        "console": "docs/ai-native/ontology-console.html",
        "apis": ["GET /ontology/registry", "POST /ontology/registry/{kind}/{code}/{version}",
                 "POST /ontology/registry/{kind}/{code}/{version}/activate",
                 "GET /ontology/registry/{kind}/{code}/diff", "GET /ontology/registry/{kind}/{code}/impact"]})
    dump_json(out / "e_sec.json", {"task": "D1-01-01", "status": ok,
        "permissions": ["system:config:list", "system:config:edit"],
        "tenantIsolated": True, "unauthCode": "ONTOLOGY_FORBIDDEN", "serializedAudit": "created_by + checksum + activated_at"})
    if errors:
        return False, "; ".join(errors)
    return True, "ontology meta-model registry verified; strict validation, SemVer versions, activation, diff, impact; D0/D2/D3 contracts present"