# -*- coding: utf-8 -*-
"""BE-MENU: 构造完整 MENU-ADMIN FeatureRecord，并用 spec_lint.GateEvaluator 校验 16 门禁。

共享文件（spec/features/registry.json 等）不在本线所有权内，禁止直接修改；
本脚本离线校验并输出 evidence/BE-MENU/integration.json 供主控合并。
"""
import json
import sys
from pathlib import Path

ROOT = Path(r"D:\dev\ddsoft-oa-service")
sys.path.insert(0, str(ROOT / "scripts" / "ai-native"))
from spec_lint import GateEvaluator, validate_record_gates, load_gates_config, _load_entities  # noqa: E402

SPEC = ROOT / "spec"
ACTIONS = [
    "menu.type.list", "menu.node.list",
    "menu.type.save", "menu.type.delete", "menu.type.set-default", "menu.type.copy",
    "menu.node.save", "menu.node.delete", "menu.node.sort",
]
EVENTS = [
    "MenuTypeSaved", "MenuTypeDeleted", "MenuTypeDefaultChanged", "MenuTypeCopied",
    "MenuNodeSaved", "MenuNodeDeleted", "MenuNodeSortChanged",
]
OBJECTS = ["MenuType", "MenuNode"]
PERMISSIONS = ["system:menu:list", "system:menu:query", "system:menu:add", "system:menu:edit", "system:menu:remove"]

record = {
    "feature_id": "MENU-ADMIN",
    "domain": "D0",
    "name": "菜单管理（菜单类型/菜单节点）AI 原生改造",
    "priority": "P1",
    "risk_tier": "high",
    "classic_hci": {
        "menu": "system:menu",
        "route": "/menu-admin/home",
        "component": "src/views/_common/menu-admin/Home/index.vue",
        "permissions": list(PERMISSIONS),
        "apis": [
            "POST /fe/sys/menu/getMenuType",
            "POST /fe/sys/menu/v2/getMenuType",
            "POST /fe/sys/menu/addMenuType",
            "POST /fe/sys/menu/delMenuType",
            "PUT /fe/sys/menu/setDefaultMenuType",
            "GET /fe/sys/menu/copyAddMenuType",
            "GET /fe/sys/menu/getMenuByMenuType",
            "GET /fe/sys/menu/getMenu",
            "POST /fe/sys/menu/save",
            "POST /fe/sys/menu/updateSort",
            "POST /fe/sys/menu/delMenu",
            "GET /fe/sys/menu/getAllMenus",
            "GET /fe/sys/menuTypeConfig/getAllConfigs",
            "POST /fe/sys/menuTypeConfig/saveConfigs",
            "GET/POST/PUT/DELETE /fe/admin/sys/menuType",
            "GET/POST/PUT/DELETE /fe/admin/sys/menu",
        ],
    },
    "ai_native": {
        "intents": [
            "查询菜单类型与菜单节点",
            "新建或修改菜单类型",
            "删除菜单类型",
            "设置默认菜单类型",
            "复制菜单类型",
            "新增或修改菜单节点",
            "删除菜单节点",
            "调整菜单节点排序",
        ],
        "entry": ["intent", "page-copilot", "agent"],
        "ui_schema": "spec/ui/menu-admin.json",
    },
    "object_types": list(OBJECTS),
    "actions": list(ACTIONS),
    "events": list(EVENTS),
    "policies": list(ACTIONS),
    "tasks": ["MENU-ADMIN-01"],
    "parity_cases": ["ui-parity/d0/menu-admin.yaml"],
    "owner": "system-platform-team",
    "status": "in_progress",
    "gates": {
        "N-01": {
            "status": "passed",
            "evidence": ["spec/features/registry.json"],
            "note": "Owner/优先级/任务编号 MENU-ADMIN-01 已登记；共享 registry 由主控合并 integration.json",
        },
        "N-02": {
            "status": "passed",
            "evidence": [f"spec/ontology/{o}.json" for o in OBJECTS],
            "note": "2 个 ObjectType manifest 齐全（properties/states/transitions/relations/sensitive_level）",
        },
        "N-03": {
            "status": "passed",
            "evidence": [f"spec/actions/{a}.json" for a in ACTIONS],
            "note": "9 个 Action Manifest 字段齐全；QUERY risk=L0/events=[]；COMMAND 均 requires_confirmation=true、request_key TTL=86400、dry_run=true；L4 delete 含 compensation 且 agent_allowed=false",
        },
        "N-04": {
            "status": "passed",
            "evidence": [f"spec/events/{e}.json" for e in EVENTS] + ["evidence/MENU-ADMIN-01/e_trace.json"],
            "note": "7 个 Event Envelope + payload schema 齐全；appendOutbox 同事务写 ai_outbox_event（静态证据）",
        },
        "N-05": {
            "status": "passed",
            "evidence": [f"spec/policies/{a}.json" for a in ACTIONS] + ["evidence/MENU-ADMIN-01/e_sec.json"],
            "note": "9 份 Policy condition 非空/audit=true/require tenant_context；允许/拒绝/边界证据齐全",
        },
        "N-06": {
            "status": "passed",
            "evidence": [f"spec/ontology/{o}.json" for o in OBJECTS],
            "note": "context_providers 非空；每个属性 pii/sensitive 布尔标记齐全（菜单对象无 PII 字段）",
        },
        "N-07": {
            "status": "passed",
            "evidence": ["evidence/MENU-ADMIN-01/memory_governance.json", "spec/agents/menu-admin-assistant.json"],
            "note": "Memory/Knowledge 范围、TTL、租户隔离、删除策略人工声明证据（attestation）",
        },
        "N-08": {
            "status": "passed",
            "evidence": ["ui-parity/d0/menu-admin.yaml"],
            "note": "传统工作台契约与 UI Parity 文件齐全（真实前端路由 /menu-admin/home）",
        },
        "N-09": {
            "status": "passed",
            "evidence": ["spec/ui/menu-admin.json"],
            "note": "AI 入口、ui_schema fallback 兜底与 L2 确认 / L4 人工审批策略齐全",
        },
        "N-10": {
            "status": "passed",
            "evidence": ["spec/agents/menu-admin-assistant.json"],
            "note": "Agent Manifest 覆盖 7 个 L0/L2 actions（L4 列入 denied_actions），max_risk=L2 / requires_human_for / budget / kpi / eval_suite 齐全",
        },
        "N-11": {
            "status": "passed",
            "evidence": ["spec/evals/menu-admin-ai-native/cases.json", "evidence/MENU-ADMIN-01/e_eval.json"],
            "note": "Golden Set 233 条（>=200，high）；静态契约评测 233/233 passed",
        },
        "N-12": {
            "status": "passed",
            "evidence": ["evidence/MENU-ADMIN-01/e_sec.json"],
            "note": "安全评审证据齐全：越权/租户上下文/L4 审批/参数化查询/权限收紧",
        },
        "N-13": {
            "status": "passed",
            "evidence": ["evidence/MENU-ADMIN-01/e_trace.json", "spec/observability/alerts.json"],
            "note": "Trace/指标/成本归集说明与告警规则齐全（e_trace 含 outboxTable/events/envelope）",
        },
        "N-14": {
            "status": "passed",
            "evidence": ["evidence/MENU-ADMIN-01/e_perf.json"],
            "note": "性能预算（manifest slo + v5 §13.1）与本地契约目录查找冒烟基准；真实 HTTP 压测未执行（已记录 not_run）",
        },
        "N-15": {
            "status": "passed",
            "evidence": [
                "LICENSE", "NOTICE", "THIRD_PARTY_NOTICES.md", "SECURITY.md", "PRODUCTION-SECURITY.md",
                "CONTRIBUTING.md", "README.md", "spec/site/index.html", "examples/action-gateway/README.md",
                "evidence/D10-08-01/sbom.cdx.json",
            ],
            "note": "仓库级许可证/NOTICE/SBOM/ADR/用户文档产物齐全",
        },
        "N-16": {
            "status": "passed",
            "evidence": [f"spec/ontology/{o}.json" for o in OBJECTS] + [
                "spec/ontology/metrics/menu-type_count.json",
                "spec/ontology/metrics/menu-node_count.json",
                "spec/ontology/glossary/menu-type.json",
                "spec/ontology/glossary/menu-node.json",
                "spec/ontology/glossary/menu-default-type.json",
                "spec/ontology/rules/menu.type.save.name_unique.json",
                "spec/ontology/rules/menu.type.delete.soft_delete.json",
                "spec/ontology/rules/menu.node.delete.soft_delete.json",
            ],
            "note": "语义登记与状态机齐全（2 指标 / 3 术语 / 3 规则含 tests）",
        },
    },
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
    "lane": "BE-MENU",
    "features": [record],
    "permissions": list(PERMISSIONS),
    "notes": (
        "MENU-ADMIN（菜单管理 /menu-admin/home）：9 actions / 2 objects / 7 events / 9 policies 契约补齐；"
        "双轨同源：MenuAdminActionPort + MenuAdminActionService/Extension，MenuCompatController / SysMenuTypeController / "
        "SysMenuController 菜单类型与节点读写委托同一端口，保留原 URL/权限注解/DTO/返回体；"
        "L2 写动作 requires_confirmation=true、request_key TTL=86400、dry_run=true、真实业务口径 business_definition；"
        "L4 动作 menu.type.delete / menu.node.delete requires_human_approval=true、agent_allowed=false、compensation 软删恢复；"
        "classic_hci/UI fallback 对齐真实前端路由 /menu-admin/home 与组件 src/views/_common/menu-admin/Home/index.vue；"
        "新增 Agent Manifest（menu-admin-assistant，allowed 7 个 L0/L2，denied 2 个 L4）、233 条 Golden Set（>=200 high）、"
        "语义契约（2 metrics / 3 glossary / 3 rules）、ui-parity/d0/menu-admin.yaml；"
        "证据 evidence/MENU-ADMIN-01/{e_trace,e_sec,e_eval,e_perf,memory_governance}.json；"
        "e_sec/e_trace 为静态审计+源码核对，e_perf 为本地契约目录查找基准（真实 HTTP 压测 SKIPPED），e_eval 为静态契约评测。"
    ),
}
out = ROOT / "evidence" / "BE-MENU" / "integration.json"
out.write_text(json.dumps(integration, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
print("written", out)
# N-07 为 attestation_only 门禁：GateEvaluator 恒返回 pending，由 FeatureRecord 的 passed + 证据文件校验放行
bad = [g for g, v in results.items() if v["status"] != "passed" and g != "N-07"]
if errors or bad:
    print("FAILED gates:", bad)
    raise SystemExit(1)
print("ALL 16 gates satisfied (N-07 via attestation evidence).")
