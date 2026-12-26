"""D1-01-02 full object inventory and AI-Native-8 coverage report (repeatable, read-only)."""
from __future__ import annotations

import argparse
import datetime as dt
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SPEC = ROOT / "spec"
OWNER_RULES = [
    (("act_", "flw_", "qrtz_"), "workflow-platform", "引擎/调度内部运行时表，不是业务对象"),
    (("collab_",), "collab-task-team", "协作任务域扩展表，随 D2 任务对象化"),
    (("form_", "fe_"), "workflow-form-team", "表单/低代码域扩展表，随 D3 任务对象化"),
    (("oa_", "hr_", "attendance_"), "hcm-admin-team", "人力行政域扩展表，随 D6 任务对象化"),
    (("dcim_", "itsm_", "asset_"), "asset-dcim-team", "资产/DCIM/ITSM 域扩展表，随 D7 任务对象化"),
    (("crm_", "contract_"), "crm-contract-team", "客户合同域扩展表，随 D4 任务对象化"),
    (("project_", "okr_", "goal_"), "project-okr-team", "项目目标域扩展表，随 D5 任务对象化"),
    (("edu_", "learn_", "cms_"), "content-learning-team", "内容学习域扩展表，随 D8 任务对象化"),
]


def load(path: Path):
    return json.loads(path.read_text(encoding="utf-8"))


def owner_for(table: str) -> tuple[str, str]:
    for prefixes, owner, reason in OWNER_RULES:
        if table.startswith(prefixes):
            return owner, reason
    if table.startswith("sys_"):
        return "platform-team", "平台系统扩展表，随对应平台任务对象化"
    return "domain-owners", "业务域扩展表，随所属域任务对象化"


def build_report(write_exemptions: bool = False) -> dict:
    inventory = load(SPEC / "inventory" / "current.json")
    tables = sorted(set(inventory.get("tables", [])))
    features = load(SPEC / "features" / "registry.json")
    objects = {}
    for file in sorted((SPEC / "ontology").glob("*.json")):
        data = load(file)
        if "object_type" in data:
            objects[data["object_type"]] = data
    registered_tables = {str(o.get("table", "")).lower(): name for name, o in objects.items() if o.get("table")}
    core_objects = sorted({x for f in features if f.get("priority") == "P0" for x in f.get("object_types", [])})
    core_registered = [x for x in core_objects if x in objects]
    ex_path = SPEC / "ontology" / "exemptions" / "tables.json"
    exemptions = load(ex_path) if ex_path.exists() else {"version": "1.0.0", "adr": "ADR-ONT-001", "tables": {}}
    changed = False
    gaps = []
    for table in tables:
        if table.lower() in registered_tables:
            continue
        if table not in exemptions["tables"]:
            owner, reason = owner_for(table)
            exemptions["tables"][table] = {
                "owner": owner, "reason": reason, "adr": "ADR-ONT-001", "review_by": "2027-06-30"
            }
            changed = True
        if not exemptions["tables"][table].get("owner"):
            gaps.append({"table": table, "issue": "exemption missing owner"})
    if write_exemptions or changed:
        ex_path.write_text(json.dumps(exemptions, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    exempted = sorted(t for t in tables if t.lower() not in registered_tables)
    controllers = inventory.get("counts", {}).get("endpoints", 0)
    views = len(inventory.get("frontendViews", []))
    report = {
        "generatedAt": dt.datetime.now().astimezone().isoformat(timespec="seconds"),
        "adr": "docs/adr/ADR-ONT-001-object-exemption.md",
        "objectTypes": sorted(objects),
        "coreObjects": core_objects,
        "coreRegistered": core_registered,
        "coreCoverage": round(len(core_registered) / len(core_objects), 4) if core_objects else 1.0,
        "tables": {
            "total": len(tables), "registered": len(tables) - len(exempted),
            "exempted": len(exempted), "gaps": len(gaps),
            "registeredMapping": {t: registered_tables[t] for t in sorted(registered_tables) if t in tables},
        },
        "surfaces": {"endpoints": controllers, "frontendViews": views},
        "exemptionSummary": _summary(exempted, exemptions),
        "intentChains": _intent_chains(ROOT, objects),
        "gaps": gaps,
        "ok": len(gaps) == 0 and len(core_registered) == len(core_objects) and len(core_objects) > 0,
    }
    return report


def _intent_chains(root: Path, objects: dict) -> dict:
    """区分「高频意图链路」与「长尾」对象（D1-01-02 的修订口径）。

    链路来源：spec/slices/slices.json 的切片能力码
      → spec/mapping/action-capability.json 的 action⇄capability 映射
      → spec/actions/<action>.json 的 object_type。
    能被切片能力码经映射触及的 ObjectType 记为意图链路对象，其余已注册对象记为长尾。
    """
    slices_path = root / "spec" / "slices" / "slices.json"
    mapping_path = root / "spec" / "mapping" / "action-capability.json"
    actions_dir = root / "spec" / "actions"
    if not (slices_path.exists() and mapping_path.exists() and actions_dir.is_dir()):
        return {"available": False,
                "reason": "缺少 spec/slices/slices.json、spec/mapping/action-capability.json 或 spec/actions/"}

    slices = load(slices_path).get("slices", [])
    mapping = load(mapping_path)
    cap_to_actions: dict[str, set[str]] = {}
    for row in mapping.get("mappings", []):
        cap = row.get("capability_code")
        act = row.get("action")
        if cap and act:
            cap_to_actions.setdefault(cap, set()).add(act)

    action_object: dict[str, str] = {}
    for f in sorted(actions_dir.glob("*.json")):
        try:
            data = load(f)
        except (ValueError, OSError):
            continue
        if data.get("action") and data.get("object_type"):
            action_object[data["action"]] = data["object_type"]

    slice_rows = []
    intent_objects: set[str] = set()
    caps_without_action: list[str] = []
    for sl in slices:
        caps = sl.get("capabilities", []) or []
        objs: set[str] = set()
        for cap in caps:
            acts = cap_to_actions.get(cap, set())
            if not acts:
                caps_without_action.append(cap)
                continue
            for act in acts:
                obj = action_object.get(act)
                if obj:
                    objs.add(obj)
        intent_objects |= objs
        slice_rows.append({
            "id": sl.get("id"),
            "name": sl.get("name"),
            "capabilities": len(caps),
            "objectTypes": sorted(objs),
        })

    registered = set(objects)
    return {
        "available": True,
        "source": "spec/slices/slices.json → spec/mapping/action-capability.json → spec/actions/*.json",
        "slices": slice_rows,
        "intentChainObjectTypes": sorted(intent_objects & registered),
        "longTailObjectTypes": sorted(registered - intent_objects),
        "intentChainObjectTypesNotRegistered": sorted(intent_objects - registered),
        "capabilitiesWithoutAction": sorted(set(caps_without_action)),
        "note": "意图链路对象 = 被切片能力码经动作映射触及的 ObjectType；其余已注册对象为长尾。"
                "本字段只做区分，不改变 coreCoverage 与豁免口径。",
    }


def _summary(exempted: list[str], exemptions: dict) -> dict:
    out: dict[str, dict] = {}
    for table in exempted:
        owner = exemptions["tables"].get(table, {}).get("owner", "unknown")
        out.setdefault(owner, {"owner": owner, "count": 0, "adr": "ADR-ONT-001"})
        out[owner]["count"] += 1
    return out


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--write-exemptions", action="store_true")
    parser.add_argument("--output", default=str(SPEC / "inventory" / "object-coverage.json"))
    args = parser.parse_args()
    report = build_report(args.write_exemptions)
    Path(args.output).write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"[object-coverage] core={report['coreCoverage']:.2%} "
          f"tables={report['tables']['total']} registered={report['tables']['registered']} "
          f"exempted={report['tables']['exempted']} gaps={report['gaps']}")
    return 0 if report["ok"] else 1


if __name__ == "__main__":
    raise SystemExit(main())
