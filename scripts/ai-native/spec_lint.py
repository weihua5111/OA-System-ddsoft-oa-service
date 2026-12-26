"""Validate the machine-readable AI-native contract pack.

Exit code 0 only when every contract matches its schema and cross-references resolve.
FeatureRecords are also checked against the v5.2 §8.1 16 new-feature gates
(risk-tiered applicability matrix in spec/constitution/new-feature-gates.json).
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

GATE_IDS = [f"N-{i:02d}" for i in range(1, 17)]
GATES_CONFIG_REL = Path("constitution") / "new-feature-gates.json"
_EVIDENCE_META = {
    "task", "check", "status", "verifiedAt", "checkedAt", "method", "scope", "timestamp",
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


def load_gates_config(spec_root: Path) -> dict[str, Any]:
    """Load the gate definitions; temp fixtures without the file fall back to the repo copy."""
    path = spec_root / GATES_CONFIG_REL
    if not path.exists():
        path = repo_root() / "spec" / GATES_CONFIG_REL
    return load_json(path)


def _load_entities(spec_root: Path) -> dict[str, dict[str, Any]]:
    entities: dict[str, dict[str, Any]] = {
        "ontology": {}, "actions": {}, "events": {}, "policies": {}, "agents": {}, "ui": {},
    }
    keys = {
        "ontology": "object_type", "actions": "action", "events": "event",
        "policies": "policy", "agents": "agent", "ui": "uiSchemaId",
    }
    for folder, key in keys.items():
        directory = spec_root / folder
        if not directory.exists():
            continue
        for file in sorted(directory.glob("*.json")):
            try:
                data = load_json(file)
            except Exception:  # noqa: BLE001
                continue
            if isinstance(data, dict) and key in data:
                entities[folder][str(data[key])] = data
    return entities


def _rel(path: Path, root: Path) -> str:
    try:
        return path.relative_to(root).as_posix()
    except ValueError:
        return str(path)


def _passed_json(path: Path) -> dict[str, Any] | None:
    if not path.is_file():
        return None
    try:
        data = load_json(path)
    except Exception:  # noqa: BLE001
        return None
    if isinstance(data, dict) and data.get("status") == "passed":
        return data
    return None


def _has_substance(data: dict[str, Any]) -> bool:
    for key, value in data.items():
        if key in _EVIDENCE_META:
            continue
        if isinstance(value, bool):
            if value:
                return True
        elif isinstance(value, (int, float)):
            if value != 0:
                return True
        elif value not in (None, "", [], {}):
            return True
    return False


def release_artifact_issues(root: Path, gates_cfg: dict[str, Any]) -> list[str]:
    gate = next((g for g in gates_cfg.get("gates", []) if g.get("id") == "N-15"), {})
    missing: list[str] = []
    for rel in gate.get("requiredArtifacts", []):
        if not (root / rel).is_file():
            missing.append(rel)
    for pattern in gate.get("requiredGlobs", []):
        if not list(root.glob(pattern)):
            missing.append(pattern)
    return missing


def check_gate_evidence(entry: dict[str, Any], root: Path) -> list[str]:
    """Validate the evidence references declared for a passed gate."""
    evidence = entry.get("evidence")
    if not isinstance(evidence, list) or not evidence:
        return ["passed 门禁必须提供非空 evidence 文件路径列表"]
    errors: list[str] = []
    for rel in evidence:
        if not isinstance(rel, str) or not rel.strip():
            errors.append("evidence 含空路径")
            continue
        path = Path(rel)
        target = path if path.is_absolute() else root / path
        if not target.is_file():
            errors.append(f"evidence 文件不存在: {rel}")
            continue
        if target.suffix.lower() == ".json":
            try:
                data = load_json(target)
            except Exception:  # noqa: BLE001
                errors.append(f"evidence JSON 无法解析: {rel}")
                continue
            if isinstance(data, dict) and "status" in data and data.get("status") != "passed":
                errors.append(f"evidence {rel} status={data.get('status')!r}，必须为 'passed'")
    return errors


def check_adr_ref(adr: Any, root: Path) -> list[str]:
    if not isinstance(adr, str) or not adr.strip():
        return ["缺少 adr 字段"]
    rel = adr.strip()
    if not rel.startswith("spec/adr/"):
        return [f"ADR 引用必须位于 spec/adr/ 下: {rel}"]
    if not (root / rel).is_file():
        return [f"ADR 文件不存在: {rel}"]
    return []


class GateEvaluator:
    """Derive each N-01..N-16 gate status from spec contracts and task evidence."""

    def __init__(
        self,
        spec_root: Path,
        gates_cfg: dict[str, Any],
        entities: dict[str, dict[str, Any]] | None = None,
        semantic_ok: bool = True,
    ) -> None:
        self.spec_root = spec_root
        self.root = spec_root.parent
        self.cfg = gates_cfg
        self.tiers = gates_cfg.get("riskTiers", {})
        self.gates = {str(g["id"]): g for g in gates_cfg.get("gates", [])}
        self.entities = entities if entities is not None else _load_entities(spec_root)
        self.semantic_ok = semantic_ok

    # -- helpers ---------------------------------------------------------
    def _objects(self, record: dict[str, Any]) -> list[tuple[str, dict[str, Any]]]:
        return [(str(o), self.entities["ontology"].get(str(o), {})) for o in record.get("object_types", [])]

    def _actions(self, record: dict[str, Any]) -> list[tuple[str, dict[str, Any]]]:
        return [(str(a), self.entities["actions"].get(str(a), {})) for a in record.get("actions", [])]

    def _evidence(self, record: dict[str, Any], names: list[str]) -> list[tuple[Path, dict[str, Any]]]:
        found: list[tuple[Path, dict[str, Any]]] = []
        for task in record.get("tasks", []):
            task_dir = self.root / "evidence" / str(task)
            for name in names:
                path = task_dir / name
                data = _passed_json(path)
                if data is not None:
                    found.append((path, data))
        return found

    def _eval_count(self, record: dict[str, Any]) -> tuple[int, list[str]]:
        best = 0
        sources: list[str] = []
        for task in record.get("tasks", []):
            path = self.root / "evidence" / str(task) / "e_eval.json"
            data = _passed_json(path)
            if data is None:
                continue
            count = data.get("cases")
            if not isinstance(count, int):
                metrics = data.get("metrics")
                if isinstance(metrics, dict) and isinstance(metrics.get("total"), int):
                    count = metrics["total"]
            if not isinstance(count, int):
                suite = data.get("suite")
                if isinstance(suite, dict) and isinstance(suite.get("path"), str):
                    suite_path = self.root / suite["path"]
                    if suite_path.is_file():
                        try:
                            raw = load_json(suite_path)
                            if isinstance(raw, dict) and isinstance(raw.get("cases"), list):
                                count = len(raw["cases"])
                        except Exception:  # noqa: BLE001
                            pass
            if isinstance(count, int):
                best = max(best, count)
                sources.append(_rel(path, self.root))
        return best, sources

    # -- per gate --------------------------------------------------------
    def _eval_gate(self, gid: str, record: dict[str, Any], tier_name: str) -> tuple[str, list[str], str]:
        return getattr(self, f"_gate_{gid.replace('-', '').lower()}")(record, tier_name)

    def evaluate(self, record: dict[str, Any], tier_name: str) -> dict[str, dict[str, Any]]:
        tier = self.tiers.get(tier_name, {})
        results: dict[str, dict[str, Any]] = {}
        for gid in GATE_IDS:
            status, evidence, detail = self._eval_gate(gid, record, tier_name)
            hint = self.gates.get(gid, {}).get("fixHint", "")
            results[gid] = {
                "status": status, "evidence": evidence, "detail": detail,
                "hint": hint, "tier": tier_name,
            }
        return results

    def _gate_n01(self, record: dict[str, Any], tier_name: str) -> tuple[str, list[str], str]:
        missing = [k for k in ("feature_id", "domain", "name", "priority", "owner", "tasks") if not record.get(k)]
        if missing:
            return "pending", [], f"缺少登记字段: {', '.join(missing)}"
        return "passed", ["spec/features/registry.json"], "Owner/优先级/任务编号已登记"

    def _gate_n02(self, record: dict[str, Any], tier_name: str) -> tuple[str, list[str], str]:
        issues: list[str] = []
        evidence: list[str] = []
        objs = self._objects(record)
        if not objs:
            issues.append("未声明 object_types")
        for name, obj in objs:
            if not obj:
                issues.append(f"{name} 未注册 ObjectType")
                continue
            evidence.append(f"spec/ontology/{name}.json")
            for field in ("properties", "states", "sensitive_level", "transitions"):
                if field not in obj:
                    issues.append(f"{name} 缺少 {field}")
            if not obj.get("properties"):
                issues.append(f"{name} properties 为空")
            if not obj.get("states"):
                issues.append(f"{name} states 为空")
        if issues:
            return "pending", evidence, "; ".join(issues)
        return "passed", evidence, "ObjectType manifest 齐全"

    def _gate_n03(self, record: dict[str, Any], tier_name: str) -> tuple[str, list[str], str]:
        issues: list[str] = []
        evidence: list[str] = []
        actions = self._actions(record)
        if not actions:
            issues.append("未声明 actions")
        required_fields = (
            "business_definition", "capability_type", "risk", "preconditions", "effects",
            "permissions", "idempotency", "slo", "audit", "input_schema", "output_schema",
        )
        for name, manifest in actions:
            if not manifest:
                issues.append(f"{name} 未注册 Action Manifest")
                continue
            evidence.append(f"spec/actions/{name}.json")
            for field in required_fields:
                value = manifest.get(field)
                if field == "effects" and manifest.get("capability_type") == "QUERY":
                    if value is None or not isinstance(value, list):
                        issues.append(f"{name} 缺少 effects")
                    continue
                if value in (None, "", [], {}):
                    issues.append(f"{name} 缺少 {field}")
            if "dry_run" not in manifest or not isinstance(manifest.get("dry_run"), bool):
                issues.append(f"{name} 缺少 dry_run 布尔值")
            risk = manifest.get("risk")
            if risk in ("L3", "L4") and not manifest.get("compensation"):
                issues.append(f"{name} 风险 {risk} 缺少 compensation")
            if tier_name == "low" and manifest.get("capability_type") != "QUERY":
                issues.append(f"{name} 低风险层只允许 QUERY 类动作（当前 {manifest.get('capability_type')}）")
        if issues:
            return "pending", evidence, _brief(issues)
        return "passed", evidence, "Action Manifest 字段齐全（含 L3/L4 补偿与低风险 QUERY 约束）"

    def _gate_n04(self, record: dict[str, Any], tier_name: str) -> tuple[str, list[str], str]:
        issues: list[str] = []
        evidence: list[str] = []
        events = [str(e) for e in record.get("events", [])]
        if not events:
            issues.append("未登记 events")
        for name in events:
            manifest = self.entities["events"].get(name)
            if not manifest:
                issues.append(f"event {name} 未注册")
                continue
            evidence.append(f"spec/events/{name}.json")
            for field in ("producer", "aggregate", "tenant_field", "delivery"):
                if not manifest.get(field):
                    issues.append(f"event {name} 缺少 {field}")
            schema_ref = manifest.get("schema")
            if not schema_ref or not (self.root / schema_ref).is_file():
                issues.append(f"event {name} payload schema 不存在: {schema_ref}")
        trace = self._evidence(record, ["e_trace.json", "e_trace_cost.json"])
        outbox_ok = False
        for path, data in trace:
            if path.name == "e_trace.json":
                if any(data.get(key) for key in ("outboxTable", "events", "envelope")):
                    outbox_ok = True
                    evidence.append(_rel(path, self.root))
            elif _has_substance(data):
                outbox_ok = True
                evidence.append(_rel(path, self.root))
        if not trace:
            issues.append("缺少 Outbox/Trace 证据 evidence/<task>/e_trace.json")
        elif not outbox_ok:
            issues.append("e_trace 证据缺少 outboxTable/events/envelope 内容")
        if issues:
            return "pending", evidence, _brief(issues)
        return "passed", evidence, "Event Envelope 已定义且有 Outbox 证据"

    def _gate_n05(self, record: dict[str, Any], tier_name: str) -> tuple[str, list[str], str]:
        issues: list[str] = []
        evidence: list[str] = []
        policies = [str(p) for p in record.get("policies", [])]
        if not policies:
            issues.append("未登记 policies")
        for name in record.get("actions", []):
            action = str(name)
            if action not in policies:
                issues.append(f"{action} 未列入 FeatureRecord.policies")
            manifest = self.entities["policies"].get(action)
            if not manifest:
                issues.append(f"policy {action} 未注册")
                continue
            evidence.append(f"spec/policies/{action}.json")
            if not manifest.get("condition"):
                issues.append(f"policy {action} condition 为空")
            if manifest.get("audit") is not True:
                issues.append(f"policy {action} audit 必须为 true")
        sec = self._evidence(record, ["e_sec.json"])
        sec_ok = any(_has_substance(data) for _path, data in sec)
        for path, _data in sec:
            evidence.append(_rel(path, self.root))
        if not sec:
            issues.append("缺少允许/拒绝/边界测试证据 evidence/<task>/e_sec.json")
        elif not sec_ok:
            issues.append("e_sec.json 缺少权限/越权测试内容")
        if issues:
            return "pending", evidence, _brief(issues)
        return "passed", evidence, "Policy 规则与权限边界测试证据齐全"

    def _gate_n06(self, record: dict[str, Any], tier_name: str) -> tuple[str, list[str], str]:
        issues: list[str] = []
        evidence: list[str] = []
        for name, obj in self._objects(record):
            if not obj:
                issues.append(f"{name} 未注册 ObjectType")
                continue
            evidence.append(f"spec/ontology/{name}.json")
            if not obj.get("context_providers"):
                issues.append(f"{name} 缺少 context_providers")
            for prop in obj.get("properties", []):
                if not isinstance(prop, dict):
                    continue
                if not isinstance(prop.get("pii"), bool) and not isinstance(prop.get("sensitive"), bool):
                    issues.append(f"{name}.{prop.get('name')} 缺少 pii/sensitive 标记")
        if issues:
            return "pending", evidence, _brief(issues)
        return "passed", evidence, "ContextProvider 与敏感字段标记齐全"

    def _gate_n07(self, record: dict[str, Any], tier_name: str) -> tuple[str, list[str], str]:
        return (
            "pending", [],
            "没有从 spec 自动推导 Memory/Knowledge 范围、TTL、隔离与删除策略的来源，需人工声明证据",
        )

    def _gate_n08(self, record: dict[str, Any], tier_name: str) -> tuple[str, list[str], str]:
        issues: list[str] = []
        evidence: list[str] = []
        classic = record.get("classic_hci") if isinstance(record.get("classic_hci"), dict) else {}
        for field in ("menu", "route", "component", "permissions", "apis"):
            if not classic.get(field):
                issues.append(f"classic_hci.{field} 为空")
        parity_cases = record.get("parity_cases", [])
        if not parity_cases:
            issues.append("未登记 parity_cases")
        for rel in parity_cases:
            if not (self.root / str(rel)).is_file():
                issues.append(f"parity 文件不存在: {rel}")
            else:
                evidence.append(str(rel))
        if issues:
            return "pending", evidence, _brief(issues)
        return "passed", evidence, "传统工作台契约与 UI Parity 文件齐全"

    def _gate_n09(self, record: dict[str, Any], tier_name: str) -> tuple[str, list[str], str]:
        issues: list[str] = []
        evidence: list[str] = []
        ai = record.get("ai_native") if isinstance(record.get("ai_native"), dict) else {}
        if not ai.get("intents"):
            issues.append("ai_native.intents 为空")
        if not ai.get("entry"):
            issues.append("ai_native.entry 为空")
        ui_ref = ai.get("ui_schema")
        if not ui_ref or not (self.root / str(ui_ref)).is_file():
            issues.append(f"ui_schema 文件不存在: {ui_ref}")
        else:
            evidence.append(str(ui_ref))
            try:
                ui = load_json(self.root / str(ui_ref))
            except Exception:  # noqa: BLE001
                ui = {}
            fallback = ui.get("fallback") if isinstance(ui, dict) else None
            if not isinstance(fallback, dict) or not fallback.get("classicRoute") or not fallback.get("component"):
                issues.append("ui_schema 缺少 fallback.classicRoute/component 兜底路径")
        for name, manifest in self._actions(record):
            if not manifest:
                continue
            risk = manifest.get("risk")
            if risk in ("L2", "L3"):
                if not (manifest.get("requires_confirmation") or manifest.get("requires_human_approval")):
                    issues.append(f"{name} 风险 {risk} 未要求确认")
            if risk == "L4" and not manifest.get("requires_human_approval"):
                issues.append(f"{name} 风险 L4 未要求人工审批")
        if issues:
            return "pending", evidence, _brief(issues)
        return "passed", evidence, "AI 入口、UI 兜底与确认策略齐全"

    def _gate_n10(self, record: dict[str, Any], tier_name: str) -> tuple[str, list[str], str]:
        ai = record.get("ai_native") if isinstance(record.get("ai_native"), dict) else {}
        entry = ai.get("entry", [])
        if "agent" not in entry:
            return "not_applicable", [], "ai_native.entry 未包含 agent，不涉及 Agent Manifest"
        actions = {str(a) for a in record.get("actions", [])}
        matched: list[tuple[str, dict[str, Any], list[str]]] = []
        for agent_id, manifest in self.entities["agents"].items():
            allowed = {str(a) for a in manifest.get("allowed_actions", [])}
            if not (allowed & actions):
                continue
            issues: list[str] = []
            for field in ("max_risk", "requires_human_for", "budget", "kpi", "eval_suite"):
                if not manifest.get(field):
                    issues.append(f"agent {agent_id} 缺少 {field}")
            suite = manifest.get("eval_suite")
            if isinstance(suite, str) and suite and not (self.root / suite).is_file():
                issues.append(f"agent {agent_id} eval_suite 不存在: {suite}")
            matched.append((agent_id, manifest, issues))
        if not matched:
            return "pending", [], "ai_native.entry 含 agent，但没有覆盖本功能 actions 的 Agent Manifest"
        for agent_id, _manifest, issues in matched:
            if not issues:
                return "passed", [f"spec/agents/{agent_id}.json"], "Agent Manifest 覆盖本功能动作"
        detail = "; ".join(f"{agent_id}: {', '.join(issues)}" for agent_id, _m, issues in matched if issues)
        return "pending", [f"spec/agents/{agent_id}.json" for agent_id, _m, _i in matched], detail

    def _gate_n11(self, record: dict[str, Any], tier_name: str) -> tuple[str, list[str], str]:
        threshold = int(self.tiers.get(tier_name, {}).get("thresholds", {}).get("goldenSetMinCases", 50))
        count, sources = self._eval_count(record)
        if count >= threshold:
            return "passed", sources, f"Golden Set {count} 条 ≥ {threshold}"
        return "pending", sources, f"Golden Set 样例 {count} 条 < {threshold} 条（{tier_name}）"

    def _gate_n12(self, record: dict[str, Any], tier_name: str) -> tuple[str, list[str], str]:
        sec = self._evidence(record, ["e_sec.json"])
        evidence = [_rel(path, self.root) for path, _data in sec]
        if not sec:
            return "pending", [], "缺少安全评审证据 evidence/<task>/e_sec.json"
        if not any(_has_substance(data) for _path, data in sec):
            return "pending", evidence, "e_sec.json 缺少安全测试内容"
        return "passed", evidence, "安全评审证据齐全"

    def _gate_n13(self, record: dict[str, Any], tier_name: str) -> tuple[str, list[str], str]:
        trace = self._evidence(record, ["e_trace.json", "e_trace_cost.json"])
        evidence = [_rel(path, self.root) for path, _data in trace]
        alerts = self.root / "spec" / "observability" / "alerts.json"
        issues: list[str] = []
        if not trace:
            issues.append("缺少 Trace/指标/成本证据 evidence/<task>/e_trace.json")
        elif not any(_has_substance(data) for _path, data in trace):
            issues.append("e_trace 证据缺少可观测内容")
        if alerts.is_file():
            evidence.append("spec/observability/alerts.json")
        else:
            issues.append("缺少 spec/observability/alerts.json")
        if issues:
            return "pending", evidence, _brief(issues)
        return "passed", evidence, "Trace/成本证据与告警规则齐全"

    def _gate_n14(self, record: dict[str, Any], tier_name: str) -> tuple[str, list[str], str]:
        perf = self._evidence(record, ["e_perf.json"])
        evidence = [_rel(path, self.root) for path, _data in perf]
        if not perf:
            return "pending", [], "缺少性能预算/压测冒烟证据 evidence/<task>/e_perf.json"
        if not any(_has_substance(data) for _path, data in perf):
            return "pending", evidence, "e_perf.json 缺少性能测量内容"
        return "passed", evidence, "压测冒烟证据齐全"

    def _gate_n15(self, record: dict[str, Any], tier_name: str) -> tuple[str, list[str], str]:
        missing = release_artifact_issues(self.root, self.cfg)
        gate = self.gates.get("N-15", {})
        evidence = list(gate.get("requiredArtifacts", []))
        if missing:
            return "pending", evidence, "缺少发布/合规产物: " + ", ".join(missing)
        return "passed", evidence, "仓库级许可证/NOTICE/SBOM/ADR/用户文档产物齐全"

    def _gate_n16(self, record: dict[str, Any], tier_name: str) -> tuple[str, list[str], str]:
        if not self.semantic_ok:
            return "pending", [], "语义契约全局校验未通过（见 metrics/glossary/rules 错误）"
        issues: list[str] = []
        evidence: list[str] = []
        for name, obj in self._objects(record):
            if not obj:
                issues.append(f"{name} 未注册 ObjectType")
                continue
            evidence.append(f"spec/ontology/{name}.json")
            states = obj.get("states", [])
            transitions = obj.get("transitions", [])
            if not states:
                issues.append(f"{name} 未登记状态机 states")
            elif len(states) > 1 and not transitions:
                issues.append(f"{name} 有 {len(states)} 个状态但 transitions 为空")
        evidence.extend([
            "spec/ontology/metrics", "spec/ontology/glossary", "spec/ontology/rules",
        ])
        if issues:
            return "pending", evidence, _brief(issues)
        return "passed", evidence, "语义登记与状态机齐全"


def _brief(issues: list[str], limit: int = 4) -> str:
    if len(issues) <= limit:
        return "; ".join(issues)
    return "; ".join(issues[:limit]) + f" 等共 {len(issues)} 项"


def validate_record_gates(
    record: dict[str, Any],
    tier_name: str,
    gate_results: dict[str, dict[str, Any]],
    gates_cfg: dict[str, Any],
    root: Path,
    *,
    strict: bool,
) -> tuple[list[str], list[dict[str, Any]], list[str]]:
    """Validate one FeatureRecord's declared gates against its risk tier."""
    fid = str(record.get("feature_id", ""))
    tier = gates_cfg.get("riskTiers", {}).get(tier_name, {})
    gate_defs = {str(g["id"]): g for g in gates_cfg.get("gates", [])}
    required = [str(g) for g in tier.get("required", [])]
    optional = [str(g) for g in tier.get("optional", [])]
    not_applicable_allowed = {str(g) for g in tier.get("notApplicable", [])}
    always = {str(g) for g in gates_cfg.get("alwaysRequired", [])}
    declared = record.get("gates") if isinstance(record.get("gates"), dict) else {}
    errors: list[str] = []
    pending: list[dict[str, Any]] = []
    waived: list[str] = []

    for gid in declared:
        if gid not in GATE_IDS:
            errors.append(f"{fid}: gates 含未知门禁编号 {gid}；有效编号为 N-01～N-16")

    for gid in required:
        if gid not in declared:
            gate = gate_defs.get(gid, {})
            errors.append(
                f"{fid}: 缺少适用门禁 {gid} {gate.get('name', '')}（risk_tier={tier_name}）；"
                f"修复：{gate.get('fixHint', '在 gates 中登记该门禁状态/证据')}"
            )

    applicable = required + optional + sorted(not_applicable_allowed)
    seen: set[str] = set()
    for gid in applicable:
        if gid in seen or gid not in declared:
            continue
        seen.add(gid)
        entry = declared.get(gid)
        if not isinstance(entry, dict):
            continue  # schema validation reports the type error
        status = entry.get("status")
        auto = gate_results.get(gid, {})
        auto_status = auto.get("status")
        auto_detail = str(auto.get("detail", ""))
        hint = str(auto.get("hint", ""))
        if status == "not_applicable":
            if gid in always:
                errors.append(f"{fid}: {gid} 为任何层级都不得省略的门禁，不允许 not_applicable")
            elif gid not in not_applicable_allowed and not (gid == "N-10" and auto_status == "not_applicable"):
                errors.append(
                    f"{fid}: {gid} 在 risk_tier={tier_name} 下不适用判定无效；"
                    f"修复：只有分层矩阵允许或条件不涉及（N-10 无 agent 入口）才可写 not_applicable"
                )
        elif status == "waived":
            if gid in always:
                errors.append(f"{fid}: {gid} 为任何层级都不得省略的门禁，不允许 waived")
            adr_errors = check_adr_ref(entry.get("adr"), root)
            if adr_errors:
                errors.append(
                    f"{fid}: {gid} waived 缺少有效 ADR 引用（{'; '.join(adr_errors)}）；"
                    f"修复：在 spec/adr/ 新增 ADR 并在 gates.{gid}.adr 填路径"
                )
            else:
                waived.append(f"{fid}: {gid} 以 ADR 豁免（{entry.get('adr')}）")
        elif status == "pending":
            if strict:
                errors.append(
                    f"{fid}: {gid} 未通过（pending）: {auto_detail or '等待证据'}；修复：{hint}"
                )
            elif auto_status == "passed":
                waived.append(f"{fid}: {gid} 声明 pending，但自动校验已通过（{auto_detail}）；可更新为 passed")
            else:
                pending.append({
                    "gate": gid, "feature": fid,
                    "detail": auto_detail or "尚未提供证据",
                    "hint": hint,
                })
        elif status == "passed":
            if auto_status == "passed":
                continue
            if auto_status == "not_applicable":
                errors.append(
                    f"{fid}: {gid} 自动判定为不适用（{auto_detail}），不应声明 passed"
                )
                continue
            ev_errors = check_gate_evidence(entry, root)
            if ev_errors:
                errors.append(
                    f"{fid}: {gid} 声明 passed 但证据无效（{'; '.join(ev_errors)}）；修复：{hint}"
                )
    return errors, pending, waived


def lint_spec(spec_root: Path | None = None, *, strict_gates: bool = False) -> dict[str, Any]:
    spec_root = (spec_root or repo_root() / "spec").resolve()
    errors: list[str] = []
    warnings: list[str] = []
    entities: dict[str, dict[str, Any]] = {"ontology": {}, "actions": {}, "events": {}, "policies": {}, "agents": {}, "ui": {}}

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
    semantic_ok = True
    authoritative: dict[str, list[str]] = {}
    for code, metric in semantic["metrics"].items():
        if metric.get("authoritative") is True:
            authoritative.setdefault(code, []).append(str(metric.get("version")))
        src = metric.get("source") or {}
        for obj in src.get("object_types", []):
            if obj not in entities["ontology"]:
                errors.append(f"metric {code} references unknown object_type {obj}")
                semantic_ok = False
    for code, versions in authoritative.items():
        if len(versions) > 1:
            errors.append(f"metric {code} has multiple authoritative versions: {versions}")
            semantic_ok = False
    for term, g in semantic["glossary"].items():
        for ref in g.get("metric_refs", []):
            if ref not in semantic["metrics"]:
                errors.append(f"glossary {term} references unknown metric {ref}")
                semantic_ok = False
    for rule_code, rule in semantic["rules"].items():
        if not rule.get("tests"):
            errors.append(f"rule {rule_code} requires at least one test case")
            semantic_ok = False

    # 2. feature registry + v5.2 §8.1 risk-tiered gates
    registry_path = spec_root / "features" / "registry.json"
    completed_path = spec_root / "tasks" / "completed.json"
    completed_tasks = set(load_json(completed_path)) if completed_path.exists() else set()
    features: list[dict[str, Any]] = []
    gates_cfg: dict[str, Any] | None = None
    try:
        gates_cfg = load_gates_config(spec_root)
    except Exception as exc:  # noqa: BLE001
        errors.append(f"缺少或无法解析门禁定义 spec/constitution/new-feature-gates.json: {exc}")
    evaluator = (
        GateEvaluator(spec_root, gates_cfg, entities, semantic_ok)
        if gates_cfg is not None else None
    )
    gate_pending: dict[str, list[dict[str, Any]]] = {}
    gate_waived: list[str] = []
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
                tier_name = record.get("risk_tier")
                if tier_name == "unclassified":
                    errors.append(
                        f"{fid}: risk_tier=unclassified；修复：按 §2.2 由 Owner 申请、架构评审确认后"
                        f"改为 high|medium|low 并同步 gates"
                    )
                elif evaluator is not None and tier_name in gates_cfg.get("riskTiers", {}):
                    gate_results = evaluator.evaluate(record, str(tier_name))
                    gate_errors, pending, waived = validate_record_gates(
                        record, str(tier_name), gate_results, gates_cfg,
                        spec_root.parent, strict=strict_gates,
                    )
                    errors.extend(gate_errors)
                    gate_waived.extend(waived)
                    for item in pending:
                        gate_pending.setdefault(str(item["gate"]), []).append(item)

    gate_defs = {str(g["id"]): g for g in (gates_cfg or {}).get("gates", [])}
    for gid in GATE_IDS:
        items = gate_pending.get(gid, [])
        if not items:
            continue
        features_text = ", ".join(str(i["feature"]) for i in items)
        hint = str(gate_defs.get(gid, {}).get("fixHint", ""))
        warnings.append(
            f"{gid} {gate_defs.get(gid, {}).get('name', '')}: {len(items)} 个功能 pending"
            f"（{features_text}）；修复：{hint}"
        )
    warnings.extend(gate_waived)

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
        "gatePending": {
            gid: [{"feature": i["feature"], "detail": i["detail"]} for i in items]
            for gid, items in gate_pending.items()
        },
        "errors": errors,
        "warnings": warnings,
    }


def main() -> int:
    parser = argparse.ArgumentParser(description="Validate AI-native contract pack")
    parser.add_argument("--spec-root", default=None, help="spec directory; defaults to repository spec/")
    parser.add_argument("--json", action="store_true", help="print machine-readable JSON result")
    parser.add_argument("--strict-gates", action="store_true",
                        help="treat pending applicable new-feature gates as errors")
    args = parser.parse_args()
    spec_root = Path(args.spec_root).resolve() if args.spec_root else None
    try:
        result = lint_spec(spec_root, strict_gates=args.strict_gates)
    except Exception as exc:  # noqa: BLE001
        print(f"[spec-lint] ERROR: {exc}", file=sys.stderr)
        return 1
    if args.json:
        print(json.dumps(result, ensure_ascii=False, indent=2))
    else:
        c = result["counts"]
        print(f"[spec-lint] objects={c['ontology']} actions={c['actions']} events={c['events']} "
              f"policies={c['policies']} agents={c['agents']} ui={c['ui']} features={c['features']}")
        for warning in result["warnings"]:
            print(f"[spec-lint] WARN: {warning}")
        for err in result["errors"]:
            print(f"[spec-lint] ERROR: {err}")
        print("[spec-lint] PASS" if result["ok"] else f"[spec-lint] FAIL ({len(result['errors'])} errors)")
    return 0 if result["ok"] else 1


if __name__ == "__main__":
    raise SystemExit(main())
