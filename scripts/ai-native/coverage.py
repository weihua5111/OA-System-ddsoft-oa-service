"""Compute feature and AI-native coverage from contracts + discovered inventory."""
from __future__ import annotations

import argparse
import json
from pathlib import Path
from typing import Any

from common import dump_json, load_json, repo_root
from inventory import build_inventory
from spec_lint import lint_spec


def _load_registry(spec_root: Path) -> list[dict[str, Any]]:
    return load_json(spec_root / "features" / "registry.json")


def _norm_api(value: str) -> str:
    return " ".join(value.strip().split())


def compute_coverage(root: Path | None = None, web_root: Path | None = None,
                     inventory: dict[str, Any] | None = None) -> dict[str, Any]:
    root = (root or repo_root()).resolve()
    spec_root = root / "spec"
    features = _load_registry(spec_root)
    inv = inventory or build_inventory(root, web_root)

    endpoints = set(inv.get("endpoints", []))
    permissions = set(inv.get("permissions", []))
    tables = set(inv.get("tables", []))

    mapped_endpoints: set[str] = set()
    mapped_permissions: set[str] = set()
    for f in features:
        mapped_permissions.update(f.get("classic_hci", {}).get("permissions", []))
        mapped_endpoints.update(_norm_api(a) for a in f.get("classic_hci", {}).get("apis", []))

    permission_registry_path = spec_root / "permissions" / "registry.json"
    permission_registry = load_json(permission_registry_path) if permission_registry_path.exists() else {}
    registry_permissions = permission_registry.get("permissions", [])
    registry_ok = bool(registry_permissions)
    policy_bound = 0
    data_scope_bound = 0
    feature_bound = 0
    for entry in registry_permissions:
        code = entry.get("permission")
        if not code:
            registry_ok = False
            continue
        mapped_permissions.add(code)
        pol = entry.get("policy") or {}
        if pol.get("policy") and pol.get("conditions"):
            policy_bound += 1
        else:
            registry_ok = False
        ds = entry.get("data_scope") or {}
        if ds.get("scope") and ds.get("enforced_by"):
            data_scope_bound += 1
        else:
            registry_ok = False
        if entry.get("feature_id"):
            feature_bound += 1
        else:
            registry_ok = False

    objects = {}
    for file in sorted((spec_root / "ontology").glob("*.json")):
        data = load_json(file)
        objects[data["object_type"]] = data
    mapped_tables = {str(o.get("table", "")).lower() for o in objects.values() if o.get("table")}

    actions = {}
    for file in sorted((spec_root / "actions").glob("*.json")):
        data = load_json(file)
        actions[data["action"]] = data

    core_features = [f for f in features if f.get("priority") == "P0"]
    core_actions = sorted({a for f in core_features for a in f.get("actions", [])})
    core_objects = sorted({o for f in core_features for o in f.get("object_types", [])})
    core_policies = sorted({p for f in core_features for p in f.get("policies", [])})
    core_events = sorted({e for f in core_features for e in f.get("events", [])})
    core_parity = sorted({p for f in core_features for p in f.get("parity_cases", [])})

    def ratio(numerator: int, denominator: int) -> float:
        return 1.0 if denominator == 0 else round(numerator / denominator, 4)

    action_in_mesh = sum(1 for a in core_actions if a in actions and actions[a].get("input_schema"))
    policy_files = {p.stem for p in (spec_root / "policies").glob("*.json")}
    event_files = {p.stem for p in (spec_root / "events").glob("*.json")}
    # policy/event identifiers are recorded in their JSON document; load them for exact matching
    policy_ids = {load_json(p)["policy"] for p in (spec_root / "policies").glob("*.json")}
    event_ids = {load_json(p)["event"] for p in (spec_root / "events").glob("*.json")}

    object_coverage = ratio(sum(1 for o in core_objects if o in objects), len(core_objects))
    action_coverage = ratio(action_in_mesh, len(core_actions))
    policy_coverage = ratio(sum(1 for p in core_policies if p in policy_ids), len(core_policies))
    event_coverage = ratio(sum(1 for e in core_events if e in event_ids), len(core_events))
    parity_coverage = ratio(sum(1 for p in core_parity if (root / p).exists()), len(core_parity))
    ai_entry_coverage = ratio(
        sum(1 for f in core_features if f.get("ai_native", {}).get("intents")
            and (root / f["ai_native"].get("ui_schema", "")).exists()),
        len(core_features),
    )
    score = round(100 * (
        0.25 * action_coverage + 0.15 * object_coverage + 0.15 * policy_coverage
        + 0.15 * event_coverage + 0.15 * parity_coverage + 0.15 * ai_entry_coverage
    ), 2)

    endpoint_gaps = sorted(endpoints - mapped_endpoints)
    permission_gaps = sorted(permissions - mapped_permissions)
    table_gaps = sorted(tables - mapped_tables)
    lint = lint_spec(spec_root)

    return {
        "ok": lint["ok"] and len(core_features) > 0 and registry_ok and not (
            set(inv.get("permissions", [])) - mapped_permissions),
        "generatedAt": __import__("datetime").datetime.now().astimezone().isoformat(timespec="seconds"),
        "inventory": inv.get("counts", {}),
        "permissionRegistry": {
            "total": len(registry_permissions),
            "featureBound": feature_bound,
            "policyBound": policy_bound,
            "dataScopeBound": data_scope_bound,
            "unmapped": len(set(inv.get("permissions", [])) - mapped_permissions),
            "unknown": len(mapped_permissions & {e.get("permission") for e in registry_permissions} - set(inv.get("permissions", []))),
        },
        "features": {
            "total": len(features),
            "core": len(core_features),
            "registered": len(features),
            "mappedEndpoints": len(mapped_endpoints & endpoints),
            "mappedPermissions": len(mapped_permissions & permissions),
            "mappedTables": len(mapped_tables & tables),
            "scopeNote": "Wave 0 records the golden slice; full inventory mapping is tracked as Wave 1 debt.",
        },
        "aiNative": {
            "coreActionCoverage": action_coverage,
            "objectCoverage": object_coverage,
            "policyCoverage": policy_coverage,
            "eventCoverage": event_coverage,
            "uiParityCoverage": parity_coverage,
            "aiEntryEvalCoverage": ai_entry_coverage,
            "score": score,
        },
        "gaps": {
            "endpoints": endpoint_gaps,
            "permissions": permission_gaps,
            "tables": table_gaps,
        },
        "lintErrors": lint["errors"],
    }


def main() -> int:
    parser = argparse.ArgumentParser(description="Compute AI-native coverage")
    parser.add_argument("--repo-root", default=None)
    parser.add_argument("--web-root", default=None)
    parser.add_argument("--output", default=None)
    parser.add_argument("--strict", action="store_true", help="fail on any unregistered discovered endpoint/permission/table")
    parser.add_argument("--json", action="store_true")
    args = parser.parse_args()
    root = Path(args.repo_root).resolve() if args.repo_root else repo_root()
    report = compute_coverage(root, Path(args.web_root).resolve() if args.web_root else None)
    if args.output:
        out = Path(args.output)
        dump_json(out if out.is_absolute() else root / out, report)
    if args.json:
        print(json.dumps(report, ensure_ascii=False, indent=2))
    else:
        f, ar = report["features"], report["aiNative"]
        print(f"[coverage] features={f['registered']} core={f['core']} "
              f"endpoints={f['mappedEndpoints']}/{report['inventory'].get('endpoints', 0)} "
              f"permissions={f['mappedPermissions']}/{report['inventory'].get('permissions', 0)} "
              f"tables={f['mappedTables']}/{report['inventory'].get('tables', 0)}")
        print(f"[coverage] AI-Native score={ar['score']} action={ar['coreActionCoverage']} "
              f"object={ar['objectCoverage']} policy={ar['policyCoverage']} event={ar['eventCoverage']} "
              f"parity={ar['uiParityCoverage']} aiEntry={ar['aiEntryEvalCoverage']}")
        pr = report["permissionRegistry"]
        print(f"[coverage] permissionRegistry total={pr['total']} featureBound={pr['featureBound']} "
              f"policyBound={pr['policyBound']} dataScopeBound={pr['dataScopeBound']} "
              f"unmapped={pr['unmapped']} unknown={pr['unknown']}")
        for err in report["lintErrors"]:
            print(f"[coverage] ERROR: {err}")
        if args.strict:
            for kind, gaps in report["gaps"].items():
                if gaps:
                    print(f"[coverage] STRICT GAP {kind}: {len(gaps)} unmapped (first 10: {gaps[:10]})")
    failed = not report["ok"] or (args.strict and any(report["gaps"].values()))
    print("[coverage] PASS" if not failed else "[coverage] FAIL")
    return 1 if failed else 0


if __name__ == "__main__":
    raise SystemExit(main())