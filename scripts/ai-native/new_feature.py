"""Generate a complete, schema-valid AI-native feature skeleton.

One command creates ontology, Action, event, policy, UI schema, parity case,
input/output payload schemas and the FeatureRecord registry entry.

v5.2 §8.1: the generated FeatureRecord carries `risk_tier` and the applicable
N-01..N-16 gate declarations. The CLI validates every applicable gate and
exits non-zero when required gate evidence is missing (pass `--gate-evidence`).
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path
from typing import Any

from common import dump_json, load_json, repo_root, write_text
from spec_lint import (
    GATE_IDS,
    check_adr_ref,
    check_gate_evidence,
    load_gates_config,
    release_artifact_issues,
)

AUTO_SATISFIED_GATES = {"N-01", "N-02", "N-03", "N-06", "N-08", "N-09", "N-16"}
TIER_RANK = {"low": 0, "medium": 1, "high": 2}


def slugify(value: str) -> str:
    return re.sub(r"[^a-z0-9]+", "-", value.lower()).strip("-")


def _add_unique(items: list[str], value: str) -> None:
    if value not in items:
        items.append(value)


def _normalize_gate_evidence(gate_evidence: dict[str, Any] | None) -> dict[str, dict[str, Any]]:
    normalized: dict[str, dict[str, Any]] = {}
    for gid, raw in (gate_evidence or {}).items():
        if gid not in GATE_IDS:
            raise ValueError(f"gate-evidence 含未知门禁编号 {gid}；有效编号为 N-01～N-16")
        if isinstance(raw, list):
            entry: dict[str, Any] = {"status": "passed", "evidence": raw}
        elif isinstance(raw, str):
            entry = {"status": "passed", "evidence": [raw]}
        elif isinstance(raw, dict):
            entry = dict(raw)
            if "status" not in entry and "evidence" in entry:
                entry["status"] = "passed"
        else:
            raise ValueError(f"gate-evidence.{gid} 必须为对象、路径或路径数组")
        if entry.get("status") not in ("passed", "pending", "waived", "not_applicable"):
            raise ValueError(f"gate-evidence.{gid}.status 非法: {entry.get('status')!r}")
        normalized[gid] = entry
    return normalized


def _build_gates(
    *,
    risk_tier: str,
    gates_cfg: dict[str, Any],
    spec_root: Path,
    entry: list[str],
    gate_evidence: dict[str, Any] | None,
) -> dict[str, dict[str, Any]]:
    root = spec_root.parent
    tier = gates_cfg.get("riskTiers", {}).get(risk_tier, {})
    required = [str(g) for g in tier.get("required", [])]
    optional = [str(g) for g in tier.get("optional", [])]
    not_applicable_allowed = {str(g) for g in tier.get("notApplicable", [])}
    always = {str(g) for g in gates_cfg.get("alwaysRequired", [])}
    gate_defs = {str(g["id"]): g for g in gates_cfg.get("gates", [])}

    gates: dict[str, dict[str, Any]] = {}
    for gid in GATE_IDS:
        if gid in AUTO_SATISFIED_GATES:
            gates[gid] = {"status": "passed"}
        elif gid == "N-10" and "agent" not in entry:
            gates[gid] = {"status": "not_applicable"}
        elif gid == "N-15":
            gates[gid] = {"status": "passed" if not release_artifact_issues(root, gates_cfg) else "pending"}
        else:
            gates[gid] = {"status": "pending"}

    supplied = _normalize_gate_evidence(gate_evidence)
    applicable = set(required) | set(optional) | not_applicable_allowed
    for gid, entry_data in supplied.items():
        if gid not in applicable and gid != "N-10":
            raise ValueError(f"门禁 {gid} 不适用于 risk_tier={risk_tier}（适用: {', '.join(sorted(applicable))}）")
        gates[gid] = entry_data

    issues: list[str] = []
    for gid in required:
        entry_data = gates.get(gid, {})
        status = entry_data.get("status")
        hint = str(gate_defs.get(gid, {}).get("fixHint", ""))
        name = str(gate_defs.get(gid, {}).get("name", ""))
        if status == "passed":
            auto_ok = gid in AUTO_SATISFIED_GATES or (
                gid == "N-15" and not release_artifact_issues(root, gates_cfg)
            )
            if not auto_ok:
                ev_errors = check_gate_evidence(entry_data, root)
                if ev_errors:
                    issues.append(f"{gid} {name}: {'; '.join(ev_errors)}；修复：{hint}")
        elif status == "waived":
            if gid in always:
                issues.append(f"{gid} {name}: 任何层级都不得省略的门禁，不允许 waived")
            else:
                adr_errors = check_adr_ref(entry_data.get("adr"), root)
                if adr_errors:
                    issues.append(f"{gid} {name}: {'; '.join(adr_errors)}；修复：在 spec/adr/ 新增 ADR 并在 gate-evidence 填 adr")
        elif status == "not_applicable":
            allowed = gid in not_applicable_allowed or (gid == "N-10" and "agent" not in entry)
            if gid in always or not allowed:
                issues.append(f"{gid} {name}: 在 risk_tier={risk_tier} 下不允许 not_applicable")
        else:  # pending
            issues.append(f"{gid} {name}: 尚未提供 passed 证据；修复：{hint}")
    return {"gates": gates, "issues": issues}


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
    risk_tier: str | None = None,
    action_risk: str = "L2",
    gate_evidence: dict[str, Any] | None = None,
    strict_gates: bool = False,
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
    if action_risk not in ("L0", "L1", "L2", "L3", "L4"):
        raise ValueError("action-risk 必须为 L0～L4")

    implied_tier = "low" if action_risk == "L0" else "high" if action_risk in ("L3", "L4") else "medium"
    if risk_tier is None:
        risk_tier = implied_tier
    if risk_tier not in TIER_RANK:
        raise ValueError("risk-tier 必须为 high|medium|low（无法判定请按 §2.2 人工评审后填写）")
    if TIER_RANK[risk_tier] < TIER_RANK[implied_tier]:
        raise ValueError(
            f"risk_tier={risk_tier} 低于 action_risk={action_risk} 隐含的层级 {implied_tier}；"
            f"高风险动作不能降级为低风险层"
        )
    if risk_tier == "low" and action_risk != "L0":
        raise ValueError("risk_tier=low（只读）只允许 L0 动作")

    query_only = risk_tier == "low"
    slug = slugify(feature_id)
    verb = "query" if query_only else "create"
    action = f"{slug}.{verb}"
    event = f"{object_type}Queried" if query_only else f"{object_type}Created"
    policy = f"{slug}.{verb}"
    ui_id = f"{slug}-workbench"
    entry = ["intent", "page-copilot"]
    gates_cfg = load_gates_config(spec_root)
    gate_result = _build_gates(
        risk_tier=risk_tier, gates_cfg=gates_cfg, spec_root=spec_root,
        entry=entry, gate_evidence=gate_evidence,
    )
    if strict_gates and gate_result["issues"]:
        tier_cfg = gates_cfg["riskTiers"][risk_tier]
        raise ValueError(
            f"risk_tier={risk_tier} 缺少 {len(gate_result['issues'])} 项适用门禁证据（{tier_cfg.get('label', risk_tier)}，"
            f"必需门禁: {', '.join(tier_cfg.get('required', []))}）:\n  - "
            + "\n  - ".join(gate_result["issues"])
            + "\n修复：用 --gate-evidence <json> 为上述门禁提供 {status, evidence:[仓库相对路径]}（或 waived+adr）"
        )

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
        if not query_only:
            _add_unique(obj.setdefault("events", []), event)
    elif query_only:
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
                {"name": "status", "type": "enum", "required": True, "values": ["ACTIVE"], "pii": False},
                {"name": "tenantId", "type": "string", "required": True, "pii": False},
            ],
            "states": ["ACTIVE"],
            "transitions": [],
            "actions": [action],
            "events": [],
            "context_providers": [f"{slug}.context.standard"],
            "owner": owner,
        }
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
                {"name": "status", "type": "enum", "required": True, "values": ["ACTIVE", "ARCHIVED"], "pii": False},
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
    action_manifest: dict[str, Any] = {
        "action": action,
        "version": "1.0.0",
        "object_type": object_type,
        "display_name": f"{'查询' if query_only else '创建'}{name}",
        "business_definition": f"以当前用户身份{'查询' if query_only else '创建'}{name}（{'只读 QUERY' if query_only else '写操作'}）",
        "capability_type": "QUERY" if query_only else "COMMAND",
        "risk": action_risk,
        "requires_confirmation": (not query_only) and action_risk in ("L2", "L3", "L4"),
        "requires_human_approval": (not query_only) and action_risk == "L4",
        "preconditions": [
            "tenant context present",
            "subject authenticated",
            f"permission: {permissions[0]}",
        ],
        "effects": [] if query_only else [
            f"{object_type} state mutated by {action}",
            f"emit {event}",
        ],
        "dry_run": True,
        "permissions": permissions,
        "data_scope": "tenant",
        "input_schema": input_ref,
        "output_schema": output_ref,
        "idempotency": {"strategy": "request_key", "ttl_seconds": 86400},
        "slo": {"p95_ms": 500, "p99_ms": 1500, "availability": "99.99%"},
        "events": [] if query_only else [event],
        "audit": {"required": True, "include_diff": not query_only, "pii_fields": []},
        "agent_allowed": True,
    }
    if not query_only and action_risk in ("L3", "L4"):
        action_manifest["compensation"] = f"撤销本次 {action} 产生的变更并写入审计"
    emit(spec_root / "actions" / f"{slug}.{verb}.json", action_manifest)

    # 3. Event + payload schema (read-only QUERY actions do not emit events)
    if not query_only:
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
    emit(spec_root / "policies" / f"{slug}.{verb}.json", {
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
            {"type": "Table", "source": action if query_only else action.replace(".create", ".query"), "columns": ["title", "status"]},
            {"type": "ActionBar", "actions": [action]},
        ],
        "bindings": {"query": action} if query_only else {"create": action},
    })
    parity_rel = f"ui-parity/{slug}/{slug}.yaml"
    parity_assert = "[object_fields_equal, audit_present]" if query_only else "[object_fields_equal, audit_present, event_present]"
    parity_text = (
        "suite: " + slug + "-parity\n"
        "version: \"1.0.0\"\n"
        "cases:\n"
        "  - id: parity-" + verb + "\n"
        f"    classic: \"{route}\"\n"
        f"    agentAction: {action}\n"
        f"    assert: {parity_assert}\n"
    )
    emit(parity_root / slug / f"{slug}.yaml", parity_text)

    # 6. FeatureRecord registry entry (with risk_tier and gate declarations)
    feature = {
        "feature_id": feature_id,
        "domain": domain,
        "name": name,
        "priority": "P1",
        "risk_tier": risk_tier,
        "classic_hci": {
            "menu": f"{slug}:list",
            "route": route,
            "component": component,
            "permissions": permissions,
            "apis": [f"{'GET' if query_only else 'POST'} {route.rstrip('/')}/{verb}"],
        },
        "ai_native": {
            "intents": [f"{'查询' if query_only else '创建'}{name}"],
            "entry": entry,
            "ui_schema": ui_ref,
        },
        "object_types": [object_type],
        "actions": [action],
        "events": [] if query_only else [event],
        "policies": [policy],
        "tasks": tasks,
        "parity_cases": [parity_rel],
        "owner": owner,
        "status": "todo",
        "gates": gate_result["gates"],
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
    parser.add_argument("--action-risk", default="L2", choices=["L0", "L1", "L2", "L3", "L4"],
                        help="风险等级 L0-L4（默认 L2 → risk_tier=medium）")
    parser.add_argument("--risk-tier", default=None, choices=["high", "medium", "low"],
                        help="risk_tier；省略时由 --action-risk 推导，显式值只能高于或等于推导层级")
    parser.add_argument("--gate-evidence", default=None,
                        help="JSON file mapping N-xx -> {status, evidence:[repo-relative paths], adr, note}")
    parser.add_argument("--spec-root", default=None)
    parser.add_argument("--parity-root", default=None)
    parser.add_argument("--dry-run", action="store_true")
    args = parser.parse_args()
    root = repo_root()
    spec_root = Path(args.spec_root).resolve() if args.spec_root else root / "spec"
    parity_root = Path(args.parity_root).resolve() if args.parity_root else root / "ui-parity"
    gate_evidence = None
    if args.gate_evidence:
        try:
            raw = json.loads(Path(args.gate_evidence).read_text(encoding="utf-8"))
        except Exception as exc:  # noqa: BLE001
            print(f"[new-feature] ERROR: 无法读取 --gate-evidence {args.gate_evidence}: {exc}", file=sys.stderr)
            return 1
        if not isinstance(raw, dict):
            print("[new-feature] ERROR: --gate-evidence 必须是 JSON 对象（N-xx -> {status,evidence}）", file=sys.stderr)
            return 1
        gate_evidence = raw
    try:
        written = generate_feature(
            feature_id=args.feature_id, domain=args.domain, name=args.name,
            object_type=args.object_type, route=args.route, component=args.component,
            permissions=[p.strip() for p in args.permissions.split(",") if p.strip()],
            owner=args.owner, spec_root=spec_root, parity_root=parity_root,
            tasks=[t.strip() for t in args.tasks.split(",") if t.strip()],
            risk_tier=args.risk_tier, action_risk=args.action_risk,
            gate_evidence=gate_evidence, strict_gates=True,
            dry_run=args.dry_run,
        )
    except Exception as exc:  # noqa: BLE001
        print(f"[new-feature] ERROR: {exc}", file=sys.stderr)
        return 1
    for path in written:
        print(f"[new-feature] {'would write' if args.dry_run else 'wrote'} {path}")
    print(f"[new-feature] PASS ({len(written)} files)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
