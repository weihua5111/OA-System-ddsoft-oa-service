"""D1-01-02 verifier: full object inventory & AI-Native-8 coverage report + exemption ADR."""
from pathlib import Path
from common import dump_json
from object_coverage import build_report


def verify_d1102(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    out = root / "evidence/D1-01-02"
    out.mkdir(parents=True, exist_ok=True)
    report = build_report(write_exemptions=False)
    if not report["ok"]:
        errors.append("object coverage not ok")
    if report["coreCoverage"] != 1.0:
        errors.append("core coverage not 100%")
    if report["gaps"]:
        errors.append("object gaps present")
    exemptions = root / "spec/ontology/exemptions/tables.json"
    if not exemptions.exists():
        errors.append("missing exemptions.json")
    else:
        import json
        ex = json.loads(exemptions.read_text(encoding="utf-8"))
        missing_owner = [t for t, v in ex.get("tables", {}).items() if not v.get("owner") or not v.get("adr")]
        if missing_owner:
            errors.append(f"exemptions missing owner/adr: {len(missing_owner)}")
    adr = root / "docs/adr/ADR-ONT-001-object-exemption.md"
    if not adr.exists():
        errors.append("missing ADR-ONT-001")
    if not (root / "scripts/ai-native/object_coverage.py").exists():
        errors.append("missing object_coverage.py")
    dump_json(out / "e_coverage.json", {"task": "D1-01-02", "status": "passed" if not errors else "failed",
        "coreCoverage": report["coreCoverage"], "tables": report["tables"],
        "surfaces": report["surfaces"], "exemptionSummary": report["exemptionSummary"],
        "gaps": report["gaps"], "reportPath": "spec/inventory/object-coverage.json"})
    dump_json(out / "e_adr.json", {"task": "D1-01-02", "status": "passed" if not errors else "failed",
        "adr": "docs/adr/ADR-ONT-001-object-exemption.md",
        "exemptionCount": report["tables"]["exempted"], "allHaveOwner": not any(
            not v.get("owner") for v in __import__("json").loads(exemptions.read_text(encoding="utf-8")).get("tables", {}).values())
        if exemptions.exists() else False})
    if errors:
        return False, "; ".join(errors)
    return True, f"object coverage core=100%; tables={report['tables']['total']} registered={report['tables']['registered']} exempted={report['tables']['exempted']} gaps=0; ADR present"
