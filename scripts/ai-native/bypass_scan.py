"""CI bypass scanner: every core write Controller must use Action Mesh + SaCheckPermission.

Legacy Controllers are tracked in spec/security/bypass-baseline.json with migration waves;
new unregistered write Controllers or missing permission annotations fail the scan.
"""
from __future__ import annotations

import argparse
import json
import re
from pathlib import Path
from typing import Any

from common import dump_json, load_json, repo_root

CLASS_MAPPING = re.compile(r'@RequestMapping\(\s*(?:value\s*=\s*)?(?:\{\s*)?"([^"]*)"')
WRITE_MAPPING = re.compile(r'@(Post|Put|Delete|Patch)Mapping(?:\s*\(([^)]*)\))?')
PERM = re.compile(r'@SaCheckPermission')
MESH = re.compile(r'ActionPort|ActionGateway|ActionMesh|ActionService|\w*ActionService\b|actionGateway')
PUBLIC_CONTROLLERS = {"AuthController.java", "SsoAuthController.java", "SsoTicketController.java"}
SELF_SERVICE = {"SysProfileController.java"}


def _controllers(root: Path) -> list[Path]:
    out: list[Path] = []
    for d in root.glob("flowengine-*"):
        if not d.is_dir():
            continue
        for f in d.rglob("*Controller.java"):
            if "target" not in f.parts and "test" not in f.parts:
                out.append(f)
    return sorted(out)


def scan_controller(root: Path, file: Path) -> dict[str, Any]:
    text = file.read_text(encoding="utf-8", errors="ignore")
    base_m = CLASS_MAPPING.search(text)
    base = base_m.group(1) if base_m else ""
    matches = list(WRITE_MAPPING.finditer(text))
    writes: list[dict[str, Any]] = []
    prev = 0
    for idx, m in enumerate(matches):
        next_start = matches[idx + 1].start() if idx + 1 < len(matches) else len(text)
        between = text[prev:m.start()] + text[m.end():min(next_start, m.end() + 700)]
        path = ""
        if m.group(2):
            pm = re.search(r'"?([^"\s,]+)"?', m.group(2).strip())
            path = pm.group(1) if pm else ""
        writes.append({
            "method": m.group(1).upper(),
            "path": "/" + "/".join(p.strip("/") for p in (base, path) if p),
            "hasPermission": bool(PERM.search(between)),
        })
        prev = m.end()
    rel = file.relative_to(root).as_posix()
    name = file.name
    exempt = "public_endpoint" if name in PUBLIC_CONTROLLERS else "self_service_login" if name in SELF_SERVICE else None
    mesh = bool(MESH.search(text))
    return {
        "file": rel,
        "name": name,
        "mesh": mesh,
        "exempt": exempt,
        "writes": writes,
        "writeCount": len(writes),
        "missingPermission": 0 if exempt else sum(1 for w in writes if not w["hasPermission"]),
    }


def build_scan(root: Path, baseline: dict[str, Any]) -> dict[str, Any]:
    baseline_files = {str(e["file"]): e for e in baseline.get("controllers", [])}
    core_ports = {
        "SysDeptController.java": "OrgGovernanceActionPort",
        "SysPostController.java": "OrgGovernanceActionPort",
        "SysUserController.java": "OrgGovernanceActionPort",
        "SysRoleController.java": "OrgGovernanceActionPort",
        "SysTenantController.java": "TenantGovernanceActionPort",
        "SysTenantPackageController.java": "TenantGovernanceActionPort",
        "OaTaskController.java": "CollabTaskActionService",
        "SysConfigController.java": "ConfigGovernanceActionPort",
        "OpsGovernanceController.java": "OpsGovernanceActionPort",
        "ClientReleaseController.java": "ClientReleaseActionPort",
        "SearchGovernanceController.java": "SearchGovernanceActionPort",
        "OpenApiGovernanceController.java": "OpenApiGovernanceActionPort",
        "OntologyRegistryController.java": "OntologyRegistryActionPort",
        "ContextEnvelopeController.java": "ContextEnvelopeActionPort",
        "ActionGatewayController.java": "ActionGatewayActionPort",
        "EventBackboneController.java": "EventBackboneActionPort",
        "PolicyKernelController.java": "PolicyKernelActionPort",
        "AgentOsController.java": "AgentOsActionPort",
        "AgentMeshController.java": "AgentMeshActionPort",
        "DigitalEmployeeController.java": "DigitalEmployeeActionPort",
        "MemoryFabricController.java": "MemoryFabricActionPort",
        "KnowledgeRagController.java": "KnowledgeActionPort",
        "ModelGatewayController.java": "ModelGatewayActionPort",
        "PromptSkillController.java": "PromptSkillActionPort",
        "AiCompatController.java": "AiCompatActionPort",
        "UiSchemaController.java": "UiSchemaActionPort",
        "EvalOpsController.java": "EvalOpsActionPort",
        "D8ContentGovernanceController.java": "D8ContentActionPort",
        "D8CommunityGovernanceController.java": "D8CommunityActionPort",
        "D8QaGovernanceController.java": "D8QaActionPort",
        "D8ExamGovernanceController.java": "D8ExamActionPort",
        "D8KnowledgeGovernanceController.java": "D8KnowledgeActionPort",
        "D9MobileWorkbenchController.java": "D9MobileActionPort",
        "D9IdentityController.java": "D9IdentityActionPort",
        "D9PaymentController.java": "D9PaymentActionPort",
        "D9OpenPlatformController.java": "D9OpenPlatformActionPort",
        "D2WorkbenchGovernanceController.java": "D2WorkbenchActionPort",
        "D2CollabTaskLifecycleGovernanceController.java": "D2CollabTaskLifecycleActionPort",
        "D2PersonalSpaceGovernanceController.java": "D2PersonalSpaceActionPort",
        "D2ScheduleGovernanceController.java": "D2ScheduleActionPort",
        "D2MeetingGovernanceController.java": "D2MeetingActionPort",
        "D2RoomBookingGovernanceController.java": "D2RoomBookingActionPort",
        "D2ImGovernanceController.java": "D2ImActionPort",
        "ImAiWorkspaceController.java": "ImAiWorkspaceActionPort",
        "ImAiNativeGovernanceController.java": "ImAiNativeActionPort",
        "D2NoticeGovernanceController.java": "D2NoticeActionPort",
        "D2FileAssetGovernanceController.java": "D2FileAssetActionPort",
        "D2InfoContentGovernanceController.java": "D2InfoContentActionPort",
        "D2QaCommunityGovernanceController.java": "D2QaCommunityActionPort",
        "D2ExamLearningGovernanceController.java": "D2ExamLearningActionPort",
        "D3WorkflowModelGovernanceController.java": "D3WorkflowModelActionPort",
        "D3WorkflowInstanceGovernanceController.java": "D3WorkflowInstanceActionPort",
        "D3WfAiOrchestrationGovernanceController.java": "D3WfAiOrchestrationActionPort",
        "D3FormDesignGovernanceController.java": "D3FormDesignActionPort",
        "D3FormFieldPermGovernanceController.java": "D3FormFieldPermActionPort",
        "D3SuperFormInstanceGovernanceController.java": "D3SuperFormInstanceActionPort",
        "D3AvueConfigGovernanceController.java": "D3AvueConfigActionPort",
        "D3StudioProjectGovernanceController.java": "D3StudioProjectActionPort",
        "D3StudioAiGenGovernanceController.java": "D3StudioAiGenActionPort",
        "D3TeableAppGovernanceController.java": "D3TeableAppActionPort",
        "D3QueryDefinitionGovernanceController.java": "D3QueryDefinitionActionPort",
        "D3OfficeDocumentGovernanceController.java": "D3OfficeDocumentActionPort",
        "D3DesktopSyncGovernanceController.java": "D3DesktopSyncActionPort",
    }
    controllers = [scan_controller(root, f) for f in _controllers(root)]
    core: list[dict[str, Any]] = []
    legacy_baseline: list[dict[str, Any]] = []
    new_bypass: list[dict[str, Any]] = []
    violations: list[str] = []
    for c in controllers:
        if c["exempt"] or c["writeCount"] == 0:
            continue
        if c["name"] in core_ports:
            c["requiredPort"] = core_ports[c["name"]]
            core.append(c)
            if not c["mesh"]:
                violations.append(f"core controller without Action Mesh delegation: {c['file']}")
            if c["missingPermission"]:
                violations.append(f"core controller write missing @SaCheckPermission: {c['file']} ({c['missingPermission']})")
            continue
        if c["writeCount"] == 0 and c["mesh"]:
            continue
        if c["missingPermission"]:
            # legacy controller not in baseline must also not miss permission
            pass
        if c["file"] in baseline_files:
            b = dict(c)
            b["category"] = baseline_files[c["file"]]["category"]
            b["target_wave"] = baseline_files[c["file"]]["target_wave"]
            legacy_baseline.append(b)
        else:
            new_bypass.append(c)
            violations.append(f"unregistered write controller bypass: {c['file']} ({c['writeCount']} writes)")
    # baseline entries whose controller disappeared
    for rel, b in baseline_files.items():
        if not any(c["file"] == rel for c in controllers):
            violations.append(f"stale baseline entry: {rel}")
    return {
        "schema": "ai-native-bypass-scan/v1",
        "ok": not violations,
        "summary": {
            "controllersScanned": len(controllers),
            "coreControllers": len(core),
            "coreWriteEndpoints": sum(c["writeCount"] for c in core),
            "coreMeshControllers": sum(1 for c in core if c["mesh"]),
            "coreMissingPermission": sum(c["missingPermission"] for c in core),
            "legacyBaselineControllers": len(legacy_baseline),
            "newBypassControllers": len(new_bypass),
            "violations": len(violations),
        },
        "core": core,
        "legacyBaseline": legacy_baseline,
        "newBypass": new_bypass,
        "violations": violations,
    }


def write_baseline(root: Path, output: Path) -> dict[str, Any]:
    entries: list[dict[str, Any]] = []
    core_names = {"SysDeptController.java", "SysPostController.java", "SysUserController.java",
                  "SysRoleController.java", "SysTenantController.java", "SysTenantPackageController.java",
                  "OaTaskController.java", "SysConfigController.java", "OpsGovernanceController.java", "ClientReleaseController.java", "SearchGovernanceController.java", "OpenApiGovernanceController.java", "OntologyRegistryController.java", "ContextEnvelopeController.java", "ActionGatewayController.java", "EventBackboneController.java", "PolicyKernelController.java", "AgentOsController.java",
                  "D8ContentGovernanceController.java", "D8CommunityGovernanceController.java", "D8QaGovernanceController.java",
                  "D8ExamGovernanceController.java", "D8KnowledgeGovernanceController.java",
                  "D3WorkflowModelGovernanceController.java", "D3WorkflowInstanceGovernanceController.java"}
    for f in _controllers(root):
        c = scan_controller(root, f)
        if c["exempt"] or c["name"] in core_names or c["writeCount"] == 0:
            continue
        category = "compat_or_ops_wave1"
        wave = "D0-03..D0-07"
        if "Compat" in c["name"] or "Selector" in c["name"] or "Trace" in c["name"]:
            category = "compatibility_adapter"
        entries.append({
            "file": c["file"],
            "controller": c["name"],
            "writeCount": c["writeCount"],
            "category": category,
            "target_wave": wave,
            "status": "accepted_legacy_debt",
        })
    data = {
        "schema": "ai-native-bypass-baseline/v1",
        "policy": "Core write controllers must be 100% Action Mesh; legacy entries are frozen debt and must not grow.",
        "controllers": sorted(entries, key=lambda x: x["file"]),
    }
    dump_json(output, data)
    return data


def main() -> int:
    parser = argparse.ArgumentParser(description="Scan Controller Action Mesh / permission bypass")
    parser.add_argument("--repo-root", default=None)
    parser.add_argument("--baseline", default="spec/security/bypass-baseline.json")
    parser.add_argument("--write-baseline", action="store_true")
    parser.add_argument("--output", default="spec/security/bypass-scan.json")
    args = parser.parse_args()
    root = Path(args.repo_root).resolve() if args.repo_root else repo_root()
    baseline_path = root / args.baseline
    if args.write_baseline:
        write_baseline(root, baseline_path)
        print(f"[bypass-scan] baseline written -> {baseline_path}")
        return 0
    baseline = load_json(baseline_path) if baseline_path.exists() else {"controllers": []}
    report = build_scan(root, baseline)
    dump_json(root / args.output, report)
    s = report["summary"]
    print(f"[bypass-scan] controllers={s['controllersScanned']} core={s['coreControllers']} "
          f"coreMesh={s['coreMeshControllers']} coreMissingPerm={s['coreMissingPermission']} "
          f"legacyBaseline={s['legacyBaselineControllers']} newBypass={s['newBypassControllers']} "
          f"violations={s['violations']}")
    for v in report["violations"]:
        print(f"[bypass-scan] ERROR: {v}")
    print("[bypass-scan] PASS" if report["ok"] else "[bypass-scan] FAIL")
    return 0 if report["ok"] else 1


if __name__ == "__main__":
    raise SystemExit(main())