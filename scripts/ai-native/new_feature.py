"""Generate a complete, schema-valid AI-native feature skeleton.

One command creates ontology, Action, event, policy, UI schema, parity case,
input/output payload schemas and the FeatureRecord registry entry.
"""
from __future__ import annotations

import argparse
import json
import re
from pathlib import Path
from typing import Any

from common import dump_json, load_json, repo_root, write_text


def slugify(value: str) -> str:
    return re.sub(r"[^a-z0-9]+", "-", value.lower()).strip("-")


def _add_unique(items: list[str], value: str) -> None:
    if value not in items:
        items.append(value)


def generate_feature(
    *,
    feature_id: str,
    domain: str,
    name: str,
    object_type: str,
    route: str,
    component: str,
    permissions: list[str],
    owner: str,
    spec_root: Path,
    parity_root: Path,
    tasks: list[str],
    dry_run: bool = False,
) -> list[str]:
    if not re.fullmatch(r"D([0-9]|10)", domain):
        raise ValueError("domain 必须为 D0～D10")
    if not re.fullmatch(r"[A-Z][A-Za-z0-9]+", object_type):
        raise ValueError("object-type 必须为 PascalCase")
    if not re.fullmatch(r"[A-Z][A-Z0-9_-]+", feature_id):
        raise ValueError("feature-id 必须为大写字母/数字/连字符")
    if not permissions:
        raise ValueError("至少提供一个权限码")

    slug = slugify(feature_id)
    action = f"{slug}.create"
    event = f"{object_type}Created"
    policy = f"{slug}.create"
    ui_id = f"{slug}-workbench"
    written: list[str] = []

    def emit(path: Path, payload: Any) -> None:
        written.append(str(path))
        if not dry_run:
            if isinstance(payload, str):
                write_text(path, payload)
            else:
                dump_json(path, payload)

    # 1. ontology (merge with existing object if present)
    ontology_path = spec_root / "ontology" / f"{object_type}.json"
    if ontology_path.exists():
        obj = load_json(ontology_path)
        _add_unique(obj.setdefault("actions", []), action)
        _add_unique(obj.setdefault("events", []), event)
    else:
        obj = {
            "object_type": object_type,
            "version": "1.0.0",
            "display_name": name,
            "module": slug,
            "primary_key": "id",
            "tenant_scoped": True,
            "sensitive_level": "INTERNAL",
            "properties": [
                {"name": "id", "type": "uuid", "required": True, "pii": False},
                {"name": "title", "type": "string", "required": True, "pii": False},
                {"name": "status", "type": "enum", "required": True, "values": ["ACTIVE", "ARCHIVED"]},
                {"name": "tenantId", "type": "string", "required": True, "pii": False},
            ],
            "states": ["ACTIVE", "ARCHIVED"],
            "transitions": [{"from": "ACTIVE", "to": "ARCHIVED", "action": action}],
            "actions": [action],
            "events": [event],
            "context_providers": [f"{slug}.context.standard"],
            "owner": owner,
        }
    emit(ontology_path, obj)

    # 2. Action + payload schemas
    input_ref = f"spec/schema/action/{action}.input.json"
    output_ref = f"spec/schema/action/{action}.output.json"
    emit(spec_root / "schema" / "action" / f"{action}.input.json", {
        "$schema": "https://json-schema.org/draft/2020-12/schema",
        "type": "object",
        "required": ["title"],
        "properties": {"title": {"type": "string", "minLength": 1, "maxLength": 300}},
        "additionalProperties": False,
    })
    emit(spec_root / "schema" / "action" / f"{action}.output.json", {
        "$schema": "https://json-schema.org/draft/2020-12/schema",
        "type": "object",
        "required": ["success", "id"],
        "properties": {"success": {"type": "boolean"}, "id": {"type": "string"}},
        "additionalProperties": True,
    })
    emit(spec_root / "actions" / f"{slug}.create.json", {
        "action": action,
        "version": "1.0.0",
        "object_type": object_type,
        "display_name": f"创建{name}",
        "risk": "L2",
        "requires_confirmation": False,
        "requires_human_approval": False,
        "permissions": permissions,
        "data_scope": "tenant",
        "input_schema": input_ref,
        "output_schema": output_ref,
        "idempotency": {"strategy": "request_key", "ttl_seconds": 86400},
        "slo": {"p95_ms": 500, "p99_ms": 1500, "availability": "99.99%"},
        "events": [event],
        "audit": {"required": True, "include_diff": True, "pii_fields": []},
        "agent_allowed": True,
    })

    # 3. Event + payload schema
    event_ref = f"spec/schema/event/{slug}.created.json"
    emit(spec_root / "schema" / "event" / f"{slug}.created.json", {
        "$schema": "https://json-schema.org/draft/2020-12/schema",
        "type": "object",
        "required": ["eventId", "event", "occurredAt", "tenantId", "aggregateId", "correlationId"],
        "properties": {
            "eventId": {"type": "string"}, "event": {"type": "string", "const": event},
            "occurredAt": {"type": "string"}, "tenantId": {"type": "string"},
            "aggregateId": {"type": "string"}, "correlationId": {"type": "string"},
        },
        "additionalProperties": True,
    })
    emit(spec_root / "events" / f"{event}.json", {
        "event": event,
        "version": "1.0.0",
        "producer": slug,
        "aggregate": object_type,
        "aggregate_id_field": "aggregateId",
        "tenant_field": "tenantId",
        "partition_key": "aggregate_id",
        "schema": event_ref,
        "delivery": "at-least-once",
        "ordering": "per-aggregate",
        "consumers": ["audit", "notification"],
        "retention_days": 180,
    })

    # 4. Policy
    emit(spec_root / "policies" / f"{slug}.create.json", {
        "policy": policy,
        "version": "1.0.0",
        "effect": "allow",
        "subjects": ["role:authenticated"],
        "resources": [object_type],
        "condition": f"resource.tenantId == subject.tenantId && subject.permissions contains '{permissions[0]}'",
        "require": [],
        "deny_message": f"当前用户无{name}操作权限",
        "audit": True,
    })

    # 5. UI schema + parity case
    ui_ref = f"spec/ui/{slug}.json"
    emit(spec_root / "ui" / f"{slug}.json", {
        "uiSchemaId": ui_id,
        "version": "1.0.0",
        "featureId": feature_id,
        "mode": "hybrid",
        "fallback": {"classicRoute": route, "component": component},
        "components": [
            {"type": "Table", "source": action.replace(".create", ".query"), "columns": ["title", "status"]},
            {"type": "ActionBar", "actions": [action]},
        ],
        "bindings": {"create": action},
    })
    parity_rel = f"ui-parity/{slug}/{slug}.yaml"
    parity_text = (
        "suite: " + slug + "-parity\n"
        "version: \"1.0.0\"\n"
        "cases:\n"
        "  - id: parity-create\n"
        f"    classic: \"{route}\"\n"
        f"    agentAction: {action}\n"
        "    assert: [object_fields_equal, audit_present, event_present]\n"
    )
    emit(parity_root / slug / f"{slug}.yaml", parity_text)

    # 6. FeatureRecord registry entry
    feature = {
        "feature_id": feature_id,
        "domain": domain,
        "name": name,
        "priority": "P1",
        "classic_hci": {
            "menu": f"{slug}:list",
            "route": route,
            "component": component,
            "permissions": permissions,
            "apis": [f"POST {route.rstrip('/')}/create"],
        },
        "ai_native": {
            "intents": [f"创建{name}"],
            "entry": ["intent", "page-copilot"],
            "ui_schema": ui_ref,
        },
        "object_types": [object_type],
        "actions": [action],
        "events": [event],
        "policies": [policy],
        "tasks": tasks,
        "parity_cases": [parity_rel],
        "owner": owner,
        "status": "todo",
    }
    registry_path = spec_root / "features" / "registry.json"
    registry: list[dict[str, Any]] = load_json(registry_path) if registry_path.exists() else []
    replaced = False
    for idx, existing in enumerate(registry):
        if existing.get("feature_id") == feature_id:
            registry[idx] = feature
            replaced = True
            break
    if not replaced:
        registry.append(feature)
    emit(registry_path, registry)
    return written


def main() -> int:
    parser = argparse.ArgumentParser(description="Generate a validated AI-native feature skeleton")
    parser.add_argument("--feature-id", required=True)
    parser.add_argument("--domain", required=True)
    parser.add_argument("--name", required=True)
    parser.add_argument("--object-type", required=True)
    parser.add_argument("--route", required=True)
    parser.add_argument("--component", required=True)
    parser.add_argument("--permissions", required=True, help="comma-separated permission codes")
    parser.add_argument("--owner", required=True)
    parser.add_argument("--tasks", default="D0-00-00")
    parser.add_argument("--spec-root", default=None)
    parser.add_argument("--parity-root", default=None)
    parser.add_argument("--dry-run", action="store_true")
    args = parser.parse_args()
    root = repo_root()
    spec_root = Path(args.spec_root).resolve() if args.spec_root else root / "spec"
    parity_root = Path(args.parity_root).resolve() if args.parity_root else root / "ui-parity"
    try:
        written = generate_feature(
            feature_id=args.feature_id, domain=args.domain, name=args.name,
            object_type=args.object_type, route=args.route, component=args.component,
            permissions=[p.strip() for p in args.permissions.split(",") if p.strip()],
            owner=args.owner, spec_root=spec_root, parity_root=parity_root,
            tasks=[t.strip() for t in args.tasks.split(",") if t.strip()],
            dry_run=args.dry_run,
        )
    except Exception as exc:  # noqa: BLE001
        print(f"[new-feature] ERROR: {exc}", file=__import__("sys").stderr)
        return 1
    for path in written:
        print(f"[new-feature] {'would write' if args.dry_run else 'wrote'} {path}")
    print(f"[new-feature] PASS ({len(written)} files)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())