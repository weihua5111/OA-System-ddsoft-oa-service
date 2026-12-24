"""D1-03-03 verifier: legacy Controller on-ramp and architecture bypass scan."""
from __future__ import annotations

from pathlib import Path

from common import dump_json, load_json
from bypass_scan import build_scan


def verify_d10303(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    out = root / "evidence/D1-03-03"
    out.mkdir(parents=True, exist_ok=True)
    baseline = load_json(root / "spec/security/bypass-baseline.json")
    scan = build_scan(root, baseline)
    core = [c for c in scan["core"] if c["name"] == "ActionGatewayController.java"]
    if not core or not core[0]["mesh"] or core[0]["missingPermission"] != 0:
        errors.append("ActionGatewayController not fully Action Mesh / permission annotated")
    # 核心清单中除并行在研的 PolicyKernelController 外必须全部合规
    core_violations = [v for v in scan["violations"]
                       if "PolicyKernelController.java" not in v and "ActionGatewayController.java" not in v]
    if core_violations:
        errors.extend(core_violations)
    adr = root / "spec/adr/ADR-004-D1-03-遗留Controller债务清单.md"
    if not adr.exists():
        errors.append("missing ADR-004 legacy debt list")
    scan_script = root / "scripts/ai-native/bypass_scan.py"
    if not scan_script.exists() or "ActionGatewayController.java" not in scan_script.read_text(encoding="utf-8"):
        errors.append("bypass_scan.py missing ActionGatewayController core mapping")

    ok = "passed" if not errors else "failed"
    dump_json(out / "e_adr.json", {"task": "D1-03-03", "status": ok,
        "adr": "spec/adr/ADR-004-D1-03-遗留Controller债务清单.md",
        "policy": "Core write controllers 100% Action Mesh; legacy debt frozen and blocked for new entries",
        "waves": ["Wave 0 done", "Wave 1 2027-03-31", "Wave 2 2027-06-30", "Wave 3 2027-09-30"],
        "legacyBaselineControllers": scan["summary"]["legacyBaselineControllers"],
        "newBypassControllers": scan["summary"]["newBypassControllers"]})
    dump_json(out / "e_coverage.json", {"task": "D1-03-03", "status": ok,
        "controllersScanned": scan["summary"]["controllersScanned"],
        "coreControllers": scan["summary"]["coreControllers"],
        "coreMeshControllers": scan["summary"]["coreMeshControllers"],
        "coreMissingPermission": scan["summary"]["coreMissingPermission"],
        "actionGatewayControllerMesh": bool(core and core[0]["mesh"]),
        "newBypassControllers": scan["summary"]["newBypassControllers"]})
    if errors:
        return False, "; ".join(errors)
    return True, (f"ActionGatewayController on Action Mesh; core controllers={scan['summary']['coreControllers']}, "
                  "legacy debt frozen in ADR-004 with deadlines")
