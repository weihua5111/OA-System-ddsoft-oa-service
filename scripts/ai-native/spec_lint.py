"""Validate the machine-readable AI-native contract pack.

Exit code 0 only when every contract matches its schema and cross-references resolve.
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path
from typing import Any

from common import load_json, load_schema, repo_root, validate_schema


DIR_SCHEMAS = {
    "ontology": "object-type",
    "actions": "action-manifest",
    "events": "event",
    "policies": "policy",
    "agents": "agent-manifest",
    "ui": "ui-schema",
    "evals": "eval-case",
    "perf": "perf-budget",
}


def _index(spec_root: Path, folder: str, key: str) -> dict[str, Any]:
    result: dict[str, Any] = {}
    for file in sorted((spec_root / folder).glob("*.json")):
        try:
            data = load_json(file)
        except Exception as exc:  # noqa: BLE001 - report malformed contract
            raise ValueError(f"{file}: invalid JSON: {exc}") from exc
        if isinstance(data, dict) and key in data:
            result[str(data[key])] = (file, data)
    return result


def lint_spec(spec_root: Path | None = None) -> dict[str, Any]:
    spec_root = (spec_root or repo_root() / "spec").resolve()
    errors: list[str] = []
    warnings: list[str] = []
    entities = {"ontology": {}, "actions": {}, "events": {}, "policies": {}, "agents": {}, "ui": {}}

    # 1. schema validation by directory
    required_dirs = {"ontology", "actions", "events", "policies"}
    for folder, schema_name in DIR_SCHEMAS.items():
        schema = load_schema(schema_name, spec_root.parent)
        directory = spec_root / folder
        if not directory.exists():
            if folder in required_dirs:
                errors.append(f"missing directory: {directory}")
            else:
                warnings.append(f"optional directory not present: {directory}")
            continue
        files = sorted(directory.rglob("*.json")) if folder == "evals" else sorted(directory.glob("*.json"))
        for file in files:
            try:
                data = load_json(file)
            except Exception as exc:  # noqa: BLE001
                errors.append(f"{file}: invalid JSON: {exc}")
                continue
            for err in validate_schema(data, schema):
                errors.append(f"{file.relative_to(spec_root)}: {err}")
            if folder in entities and isinstance(data, dict):
                key = {
                    "ontology": "object_type", "actions": "action", "events": "event",
                    "policies": "policy", "agents": "agent", "ui": "uiSchemaId",
                }[folder]
                if key in data:
                    value = str(data[key])
                    if value in entities[folder]:
                        errors.append(f"duplicate {folder} key: {value}")
                    entities[folder][value] = data

    # 1b. v5 semantic contracts: metrics / glossary / rules under spec/ontology
    semantic: dict[str, dict[str, Any]] = {"metrics": {}, "glossary": {}, "rules": {}}
    semantic_cfg = {"metrics": ("metric", "metric"), "glossary": ("glossary", "term"), "rules": ("rule", "rule")}
    for sub, (schema_name, key_name) in semantic_cfg.items():
        directory = spec_root / "ontology" / sub
        if not directory.exists():
            errors.append(f"missing semantic contract directory: ontology/{sub}")
            continue
        schema = load_schema(schema_name, spec_root.parent)
        for file in sorted(directory.glob("*.json")):
            try:
                data = load_json(file)
            except Exception as exc:  # noqa: BLE001
                errors.append(f"{file.relative_to(spec_root)}: invalid JSON: {exc}")
                continue
            for err in validate_schema(data, schema):
                errors.append(f"{file.relative_to(spec_root)}: {err}")
            if isinstance(data, dict) and key_name in data:
                key = str(data[key_name])
                if key in semantic[sub]:
                    errors.append(f"duplicate {sub} key: {key}")
                semantic[sub][key] = data
    authoritative: dict[str, list[str]] = {}
    for code, metric in semantic["metrics"].items():
        if metric.get("authoritative") is True:
            authoritative.setdefault(code, []).append(str(metric.get("version")))
        src = metric.get("source") or {}
        for obj in src.get("object_types", []):
            if obj not in entities["ontology"]:
                errors.append(f"metric {code} references unknown object_type {obj}")
    for code, versions in authoritative.items():
        if len(versions) > 1:
            errors.append(f"metric {code} has multiple authoritative versions: {versions}")
    for term, g in semantic["glossary"].items():
        for ref in g.get("metric_refs", []):
            if ref not in semantic["metrics"]:
                errors.append(f"glossary {term} references unknown metric {ref}")
    for rule_code, rule in semantic["rules"].items():
        if not rule.get("tests"):
            errors.append(f"rule {rule_code} requires at least one test case")

    # 2. feature registry
    registry_path = spec_root / "features" / "registry.json"
    completed_path = spec_root / "tasks" / "completed.json"
    completed_tasks = set(load_json(completed_path)) if completed_path.exists() else set()
    features: list[dict[str, Any]] = []
    if not registry_path.exists():
        errors.append(f"missing feature registry: {registry_path}")
    else:
        registry = load_json(registry_path)
        if not isinstance(registry, list):
            errors.append("spec/features/registry.json must be an array of FeatureRecord")
        else:
            features = registry
            feature_schema = load_schema("feature-record", spec_root.parent)
            seen: set[str] = set()
            for idx, record in enumerate(registry):
                for err in validate_schema(record, feature_schema, f"registry[{idx}]"):
                    errors.append(err)
                fid = str(record.get("feature_id", ""))
                if fid in seen:
                    errors.append(f"duplicate feature_id: {fid}")
                seen.add(fid)
                for obj in record.get("object_types", []):
                    if obj not in entities["ontology"]:
                        errors.append(f"{fid}: unknown object_type {obj}")
                for action in record.get("actions", []):
                    if action not in entities["actions"]:
                        errors.append(f"{fid}: unknown action {action}")
                for event in record.get("events", []):
                    if event not in entities["events"]:
                        errors.append(f"{fid}: unknown event {event}")
                for policy in record.get("policies", []):
                    if policy not in entities["policies"]:
                        errors.append(f"{fid}: unknown policy {policy}")
                ui_ref = (record.get("ai_native") or {}).get("ui_schema")
                if ui_ref and not (spec_root.parent / ui_ref).exists():
                    errors.append(f"{fid}: missing ui_schema file {ui_ref}")
                for parity in record.get("parity_cases", []):
                    if not (spec_root.parent / parity).exists():
                        errors.append(f"{fid}: missing parity case {parity}")
                if record.get("status") == "done":
                    for task_id in record.get("tasks", []):
                        if task_id not in completed_tasks:
                            errors.append(f"{fid}: status=done but task {task_id} is not in spec/tasks/completed.json")

    # 3. cross references inside object/action/event/agent contracts
    for obj in entities["ontology"].values():
        for action in obj.get("actions", []):
            if action not in entities["actions"]:
                errors.append(f"object {obj['object_type']} references unknown action {action}")
        for event in obj.get("events", []):
            if event not in entities["events"]:
                errors.append(f"object {obj['object_type']} references unknown event {event}")
        for transition in obj.get("transitions", []):
            if transition.get("action") not in entities["actions"]:
                errors.append(f"object {obj['object_type']} transition references unknown action {transition.get('action')}")
            if transition.get("from") not in obj.get("states", []) or transition.get("to") not in obj.get("states", []):
                errors.append(f"object {obj['object_type']} transition state is not declared")
    for action in entities["actions"].values():
        if action.get("object_type") not in entities["ontology"]:
            errors.append(f"action {action['action']} references unknown object_type {action.get('object_type')}")
        for event in action.get("events", []):
            if event not in entities["events"]:
                errors.append(f"action {action['action']} references unknown event {event}")
        for key in ("input_schema", "output_schema"):
            ref = action.get(key)
            if ref and not (spec_root.parent / ref).exists():
                errors.append(f"action {action['action']} missing {key} file {ref}")
    for event in entities["events"].values():
        ref = event.get("schema")
        if ref and not (spec_root.parent / ref).exists():
            errors.append(f"event {event['event']} missing schema file {ref}")
    for agent in entities["agents"].values():
        for action in agent.get("allowed_actions", []):
            if action not in entities["actions"]:
                errors.append(f"agent {agent['agent']} allowed action not registered: {action}")
        suite = agent.get("eval_suite")
        if suite and not (spec_root.parent / suite).exists():
            errors.append(f"agent {agent['agent']} missing eval_suite {suite}")

    return {
        "ok": not errors,
        "specRoot": str(spec_root),
        "counts": {
            "ontology": len(entities["ontology"]),
            "actions": len(entities["actions"]),
            "events": len(entities["events"]),
            "policies": len(entities["policies"]),
            "agents": len(entities["agents"]),
            "ui": len(entities["ui"]),
            "metrics": len(semantic["metrics"]),
            "glossary": len(semantic["glossary"]),
            "rules": len(semantic["rules"]),
            "features": len(features),
        },
        "errors": errors,
        "warnings": warnings,
    }


def main() -> int:
    parser = argparse.ArgumentParser(description="Validate AI-native contract pack")
    parser.add_argument("--spec-root", default=None, help="spec directory; defaults to repository spec/")
    parser.add_argument("--json", action="store_true", help="print machine-readable JSON result")
    args = parser.parse_args()
    spec_root = Path(args.spec_root).resolve() if args.spec_root else None
    try:
        result = lint_spec(spec_root)
    except Exception as exc:  # noqa: BLE001
        print(f"[spec-lint] ERROR: {exc}", file=sys.stderr)
        return 1
    if args.json:
        print(json.dumps(result, ensure_ascii=False, indent=2))
    else:
        c = result["counts"]
        print(f"[spec-lint] objects={c['ontology']} actions={c['actions']} events={c['events']} "
              f"policies={c['policies']} agents={c['agents']} ui={c['ui']} features={c['features']}")
        for err in result["errors"]:
            print(f"[spec-lint] ERROR: {err}")
        print("[spec-lint] PASS" if result["ok"] else f"[spec-lint] FAIL ({len(result['errors'])} errors)")
    return 0 if result["ok"] else 1


if __name__ == "__main__":
    raise SystemExit(main())