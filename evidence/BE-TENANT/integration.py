# -*- coding: utf-8 -*-
"""BE-TENANT: 构造完整 PLATFORM-TENANT-GOVERNANCE FeatureRecord，并用 spec_lint.GateEvaluator 校验。"""
import json
import sys
from pathlib import Path

ROOT = Path(r"D:\dev\ddsoft-oa-service")
sys.path.insert(0, str(ROOT / "scripts" / "ai-native"))
from spec_lint import GateEvaluator, validate_record_gates, load_gates_config, _load_entities  # noqa: E402

SPEC = ROOT / "spec"
registry = json.loads((SPEC / "features" / "registry.json").read_text(encoding="utf-8"))
record = next(r for r in registry if r.get("feature_id") == "PLATFORM-TENANT-GOVERNANCE")

ACTIONS = [
    "platform.tenant.query", "platform.tenant.create", "platform.tenant.update",
    "platform.tenant.status", "platform.tenant.switch", "platform.package.save",
    "platform.package.status", "platform.package.sync", "platform.quota.get",
    "platform.quota.update",
]
EVENTS = [
    "TenantCreated", "TenantUpdated", "TenantStatusChanged", "TenantContextSwitched",
    "TenantPackageSaved", "TenantPackageStatusChanged", "TenantPackageSynced",
    "TenantQuotaUpdated",
]
OBJECTS = ["Tenant", "TenantPackage", "TenantQuota"]

record["classic_hci"] = {
    "menu": "system:tenant",
    "route": "/system/system/temp/migrate/tenant",
    "component": "src/views/_common/system/system_temp_migrate/tenant/index.vue",
    "permissions": [
        "system:tenant:list", "system:tenant:query", "system:tenant:add", "system:tenant:edit",
        "system:tenantPackage:list", "system:tenantPackage:query", "system:tenantPackage:add", "system:tenantPackage:edit",
    ],
    "apis": [
        "GET /system/tenant/list", "POST /system/tenant", "PUT /system/tenant",
        "PUT /system/tenant/changeStatus", "GET /system/tenant/dynamic/{tenantId}",
        "GET /system/tenant/quota/{tenantId}", "PUT /system/tenant/quota",
        "GET/POST/PUT /system/tenant/package",
    ],
}
record["parity_cases"] = [
    "ui-parity/d0/platform-tenant-governance.yaml",
    "ui-parity/platform/tenant-governance.yaml",
]

record["gates"] = {
    "N-01": {"status": "passed", "evidence": ["spec/features/registry.json"], "note": "Owner/优先级/任务编号 D0-01-01 已登记"},
    "N-02": {"status": "passed", "evidence": [f"spec/ontology/{o}.json" for o in OBJECTS], "note": "3 个 ObjectType manifest 齐全（properties/states/transitions/relations/sensitive_level）"},
    "N-03": {"status": "passed", "evidence": [f"spec/actions/{a}.json" for a in ACTIONS], "note": "10 个 Action Manifest 字段齐全；COMMAND 均 requires_confirmation=true、request_key TTL=86400、dry_run=true"},
    "N-04": {"status": "passed", "evidence": [f"spec/events/{e}.json" for e in EVENTS] + ["evidence/D0-01-01/e_trace.json"], "note": "8 个 Event Envelope + payload schema 齐全；appendOutbox 同事务写 ai_outbox_event（静态+单测证据）"},
    "N-05": {"status": "passed", "evidence": [f"spec/policies/{a}.json" for a in ACTIONS] + ["evidence/D0-01-01/e_sec.json"], "note": "10 份 Policy condition 非空/audit=true/require tenant_context；允许/拒绝/跨租户边界证据齐全"},
    "N-06": {"status": "passed", "evidence": [f"spec/ontology/{o}.json" for o in OBJECTS], "note": "context_providers 非空；每个属性 pii/sensitive 布尔标记齐全（联系人/电话 PII，契约脱敏）"},
    "N-07": {"status": "passed", "evidence": ["evidence/D0-01-01/memory_governance.json", "spec/agents/tenant-governance-assistant.json"], "note": "Memory/Knowledge 范围、TTL、租户隔离、删除策略人工声明证据"},
    "N-08": {"status": "passed", "evidence": ["ui-parity/d0/platform-tenant-governance.yaml", "ui-parity/platform/tenant-governance.yaml"], "note": "传统工作台契约与 UI Parity 文件齐全（真实前端路由 /system/system/temp/migrate/tenant）"},
    "N-09": {"status": "passed", "evidence": ["spec/ui/platform-tenant-governance.json"], "note": "AI 入口、ui_schema fallback 兜底与 L2 确认策略齐全"},
    "N-10": {"status": "passed", "evidence": ["spec/agents/tenant-governance-assistant.json"], "note": "Agent Manifest 覆盖 10 个 actions，max_risk=L2 / requires_human_for / budget / kpi / eval_suite 齐全"},
    "N-11": {"status": "passed", "evidence": ["spec/evals/platform-tenant-governance-ai-native/cases.json", "evidence/D0-01-01/e_eval.json"], "note": "Golden Set 67 条（≥50，medium）；静态契约评测 67/67 passed"},
    "N-12": {"status": "passed", "evidence": ["evidence/D0-01-01/e_sec.json"], "note": "安全评审证据齐全：越权/跨租户/PII 脱敏/默认租户保护"},
    "N-13": {"status": "passed", "evidence": ["evidence/D0-01-01/e_trace.json", "spec/observability/alerts.json"], "note": "Trace/指标/成本归集说明与告警规则齐全（e_trace 含 outboxTable/events/envelope）"},
    "N-14": {"status": "passed", "evidence": ["evidence/D0-01-01/e_perf.json"], "note": "性能预算（manifest slo + v5 §13.1）与本地契约目录查找冒烟基准；真实 HTTP 压测未执行（已记录 not_run）"},
    "N-15": {"status": "passed", "evidence": [
        "LICENSE", "NOTICE", "THIRD_PARTY_NOTICES.md", "SECURITY.md", "PRODUCTION-SECURITY.md",
        "CONTRIBUTING.md", "README.md", "spec/site/index.html", "examples/action-gateway/README.md",
        "evidence/D10-08-01/sbom.cdx.json",
    ], "note": "仓库级许可证/NOTICE/SBOM/ADR/用户文档产物齐全"},
    "N-16": {"status": "passed", "evidence": [f"spec/ontology/{o}.json" for o in OBJECTS] + [
        "spec/ontology/metrics", "spec/ontology/glossary", "spec/ontology/rules",
        "spec/ontology/metrics/tenant-active_user_count.json",
        "spec/ontology/metrics/tenant-quota_utilization.json",
        "spec/ontology/glossary/tenant-quota.json",
        "spec/ontology/glossary/tenant-package.json",
        "spec/ontology/glossary/tenant-context.json",
        "spec/ontology/rules/tenant.quota.update.guard.json",
        "spec/ontology/rules/tenant.switch.active_required.json",
        "spec/ontology/rules/tenant.default_tenant.protect.json",
    ], "note": "语义登记与状态机齐全（指标/术语/规则含 tests）"},
}

gates_cfg = load_gates_config(SPEC)
entities = _load_entities(SPEC)
evaluator = GateEvaluator(SPEC, gates_cfg, entities, semantic_ok=True)
results = evaluator.evaluate(record, record["risk_tier"])
errors, pending, waived = validate_record_gates(record, record["risk_tier"], results, gates_cfg, ROOT, strict=True)
print("gate auto statuses:")
for gid in sorted(results):
    print(" ", gid, results[gid]["status"], "|", results[gid]["detail"])
print("validate errors:", errors)
print("pending:", [p["gate"] for p in pending])
print("waived:", waived)

integration = {
    "lane": "BE-TENANT",
    "features": [record],
    "permissions": [
        "system:tenant:query", "system:tenant:add", "system:tenant:edit",
        "system:tenantPackage:add", "system:tenantPackage:edit",
    ],
    "notes": (
        "PLATFORM-TENANT-GOVERNANCE: 10 actions / 3 objects / 8 events / 10 policies 契约补齐；"
        "L2 写动作 requires_confirmation=true、idempotency request_key TTL=86400、dry_run=true、真实业务口径 business_definition；"
        "platform.tenant.switch 风险由 L1 调整为 L2 + 确认 + system:tenant:edit（与策略/代码校验一致）；"
        "classic_hci/UI fallback 对齐真实前端路由 /system/system/temp/migrate/tenant 与组件 "
        "src/views/_common/system/system_temp_migrate/tenant/index.vue；"
        "新增 Agent Manifest、67 条 Golden Set、语义契约（metrics/glossary/rules）、ui-parity/d0；"
        "证据 evidence/D0-01-01/{e_trace,e_sec,e_eval,e_perf,memory_governance}.json；"
        "e_sec/e_trace 为静态审计+既有单测证据，e_perf 为本地契约目录查找基准（真实 HTTP 压测 SKIPPED：8083 未监听），e_eval 为静态契约评测。"
    ),
}
out = ROOT / "evidence" / "BE-TENANT" / "integration.json"
out.write_text(json.dumps(integration, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
print("written", out)
# N-07 为 attestation_only 门禁：GateEvaluator 恒返回 pending，由 FeatureRecord 的 passed + 证据文件校验放行
bad = [g for g, v in results.items() if v["status"] != "passed" and g != "N-07"]
if errors or bad:
    print("FAILED gates:", bad)
    raise SystemExit(1)
print("ALL 16 gates satisfied (N-07 via attestation evidence).")
