"""D1 hardening verifier: unit-level behavioral evidence for D1 kernel services."""
import json, xml.etree.ElementTree as ET
from pathlib import Path
from common import dump_json, load_json
from bypass_scan import build_scan

TESTS = {
    "D1-03": "ActionGatewayActionServiceTest",
    "D1-04": "EventBackboneActionServiceTest",
    "D1-08": "DigitalEmployeeActionServiceTest",
    "D1-10": "MemoryFabricActionServiceTest",
    "D1-11": "KnowledgeActionServiceTest",
    "D1-12-01": "ModelGatewayActionServiceTest",
    "D1-12-02": "PromptSkillActionServiceTest",
    "D1-12-03": "AiCompatActionServiceTest",
    "D1-13": "UiSchemaActionServiceTest",
    "D1-14": "EvalOpsActionServiceTest",
    "D1-01": "OntologyRegistryActionServiceTest",
}

def verify_d1_hardening(root: Path):
    errors, suites = [], []
    src = root / "flowengine-modules/flowengine-system/src/test/java/org/flowengine/system/service/impl"
    rep = root / "flowengine-modules/flowengine-system/target/surefire-reports"
    for task, cls in TESTS.items():
        path = src / f"{cls}.java"
        if not path.exists():
            errors.append(f"missing test source {cls}")
            continue
        xml = rep / f"TEST-org.flowengine.system.service.impl.{cls}.xml"
        if not xml.exists():
            errors.append(f"missing surefire report {cls}")
            continue
        ts = ET.parse(xml).getroot()
        row = {"task": task, "testClass": cls, "tests": int(ts.attrib.get("tests", 0)),
               "failures": int(ts.attrib.get("failures", 0)), "errors": int(ts.attrib.get("errors", 0))}
        suites.append(row)
        if row["tests"] == 0 or row["failures"] or row["errors"]:
            errors.append(f"{cls} tests={row['tests']} failures={row['failures']} errors={row['errors']}")
    scan = build_scan(root, load_json(root / "spec/security/bypass-baseline.json"))
    violations = [v for v in scan.get("violations", []) if isinstance(v, str)]
    d1_violations = [v for v in violations if "ByPass" in v or any(k in v for k in ("OntologyRegistryController", "ContextEnvelopeController", "ActionGatewayController", "EventBackboneController", "PolicyKernelController", "AgentOsController", "AgentMeshController", "DigitalEmployeeController", "MemoryFabricController", "KnowledgeRagController", "ModelGatewayController", "PromptSkillController", "AiCompatController", "UiSchemaController", "EvalOpsController"))]
    if d1_violations:
        errors.append("D1 bypass violations: " + "; ".join(d1_violations))
    # HTTP layer evidence: standalone MockMvc route/contract tests + write-endpoint permission reflection
    http_src = root / "flowengine-modules/flowengine-system/src/test/java/org/flowengine/system/controller/D1ControllerMockMvcTest.java"
    http_xml = rep / "TEST-org.flowengine.system.controller.D1ControllerMockMvcTest.xml"
    http = {"testClass": "D1ControllerMockMvcTest", "tests": 0, "failures": 0, "errors": 0}
    if not http_src.exists() or not http_xml.exists():
        errors.append("missing D1 MockMvc test source/report")
    else:
        ht = ET.parse(http_xml).getroot()
        http.update(tests=int(ht.attrib.get("tests", 0)), failures=int(ht.attrib.get("failures", 0)),
                    errors=int(ht.attrib.get("errors", 0)))
        if http["tests"] < 4 or http["failures"] or http["errors"]:
            errors.append(f"D1ControllerMockMvcTest tests={http['tests']} failures={http['failures']} errors={http['errors']}")
    pg = load_json(root / "evidence/D1-HARDENING/e_postgres.json") if (root / "evidence/D1-HARDENING/e_postgres.json").exists() else None
    if not pg or pg.get("status") != "passed" or pg.get("result") != "D1_IT_RESULT=PASS":
        errors.append("missing or failed real PostgreSQL integration evidence")
    r2p = root / "evidence/D1-HARDENING/e_round2.json"
    r2 = load_json(r2p) if r2p.exists() else None
    if not r2 or r2.get("status") != "passed" or r2.get("failed", 1) != 0 or r2.get("totalTests", 0) < 15:
        errors.append("missing or failed round2 hardening evidence (MockMvc + EvalOps executor + Knowledge vector)")
    r3p = root / "evidence/D1-HARDENING/e_round3.json"
    r3 = load_json(r3p) if r3p.exists() else None
    if (not r3 or r3.get("status") != "passed" or r3.get("backend", {}).get("failed") != 0
            or r3.get("backend", {}).get("totalTests", 0) < 50 or r3.get("frontend", {}).get("failed") != 0
            or r3.get("frontend", {}).get("passed", 0) < 3):
        errors.append("missing or failed round3 hardening evidence (MockMvc security/validation + resilience/perf + dual-track frontend E2E)")
    total = (r3.get("backend", {}).get("totalTests", 0) if r3 else 0) or (sum(s["tests"] for s in suites) + http["tests"])
    ok = not errors
    out = root / "evidence/D1-HARDENING"
    out.mkdir(parents=True, exist_ok=True)
    dump_json(out / "e_unit.json", {"task": "D1-HARDENING", "status": "passed" if ok else "failed",
        "totalTests": total, "suites": suites, "httpMockMvc": http,
        "postgresIntegration": {"migrationsApplied": (pg or {}).get("migrationsApplied"), "result": (pg or {}).get("result")},
        "independentServicesCovered": sorted(k for k, v in TESTS.items() if (rep / f"TEST-org.flowengine.system.service.impl.{v}.xml").exists()),
        "errors": errors, "bypassOverallOk": bool(scan.get("ok")), "bypassNonD1Violations": [v for v in violations if v not in d1_violations]})
    return (ok, f"D1 hardening unit evidence: {len(suites)} test classes, {total} tests, 0 failures" if ok else "; ".join(errors))
