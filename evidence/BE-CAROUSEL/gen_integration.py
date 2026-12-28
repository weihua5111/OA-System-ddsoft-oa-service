# -*- coding: utf-8 -*-
"""生成 evidence/BE-CAROUSEL/integration.json（主控合并用）。"""
from __future__ import annotations

import json
from pathlib import Path

ROOT = Path(r"D:\dev\ddsoft-oa-service")

ACTIONS = [
    "carousel.list", "carousel.detail", "carousel.create", "carousel.update", "carousel.delete",
    "carousel.image.add", "carousel.image.update", "carousel.image.delete", "carousel.image.sort"
]
EVENTS = [
    "CarouselCreated", "CarouselUpdated", "CarouselDeleted",
    "CarouselImageAdded", "CarouselImageUpdated", "CarouselImageDeleted", "CarouselImageSorted"
]
METRICS = ["carousel.total_count", "carousel.enabled_count", "carousel.image_count"]
GLOSSARY = ["carousel_portal", "carousel_image", "carousel_style"]
RULES = [
    "carousel.manage.guard", "carousel.image.media_guard",
    "carousel.image.sort.guard", "carousel.ai.no_auto_delete"
]

record = {
    "feature_id": "PORTAL-CAROUSEL",
    "domain": "D8",
    "name": "门户轮播图管理与发布投影",
    "priority": "P1",
    "classic_hci": {
        "menu": "carousel:manage",
        "route": "/portal/portal/carousel",
        "component": "src/views/_business/portal/portal/carousel/index.vue",
        "permissions": ["carousel:manage"],
        "apis": [
            "GET /carousel/list",
            "GET /carousel/detail/{id}",
            "POST /carousel/add",
            "PUT /carousel/update",
            "DELETE /carousel/delete/{id}",
            "PUT /carousel/status",
            "POST /carousel/image/add",
            "PUT /carousel/image/update",
            "DELETE /carousel/image/delete/{id}",
            "PUT /carousel/image/sort",
            "POST /carousel/image/upload"
        ]
    },
    "ai_native": {
        "intents": [
            "查询轮播图列表", "查看轮播图详情", "新建轮播图", "更新轮播图",
            "删除轮播图", "添加轮播图片", "更新轮播图片", "删除轮播图片", "调整轮播图图片排序"
        ],
        "entry": ["intent", "page-copilot", "agent"],
        "ui_schema": "spec/ui/portal-carousel.json"
    },
    "object_types": ["Carousel", "CarouselImage"],
    "actions": ACTIONS,
    "events": EVENTS,
    "policies": ACTIONS,
    "tasks": ["PORTAL-CAROUSEL-01"],
    "parity_cases": ["ui-parity/d8/portal-carousel.yaml"],
    "owner": "portal-team",
    "status": "in_progress",
    "risk_tier": "high",
    "gates": {
        "N-01": {
            "status": "passed",
            "evidence": ["spec/features/registry.json"],
            "note": "Owner/优先级/任务编号已登记（owner=portal-team，tasks=PORTAL-CAROUSEL-01）；共享 registry.json 待主控合并 integration.json"
        },
        "N-02": {
            "status": "passed",
            "evidence": ["spec/ontology/Carousel.json", "spec/ontology/CarouselImage.json"],
            "note": "2 个 ObjectType（Carousel/CarouselImage）properties/states/transitions/sensitive_level 齐全，覆盖 sys_carousel/sys_carousel_image"
        },
        "N-03": {
            "status": "passed",
            "evidence": [f"spec/actions/{a}.json" for a in ACTIONS],
            "note": "9 个 Action Manifest 字段齐全：2 QUERY(L0)+5 L2(确认/幂等/事件)+2 L4(人工审批、agent_allowed=false、ADR-009 compensation)"
        },
        "N-04": {
            "status": "passed",
            "evidence": [f"spec/events/{e}.json" for e in EVENTS] + [
                "evidence/PORTAL-CAROUSEL-01/e_trace.json"
            ],
            "note": "7 个事件 manifest + payload schema 齐全；CarouselActionService 写方法同事务写 ai_outbox_event，e_trace 含 outboxTable/events/envelope"
        },
        "N-05": {
            "status": "passed",
            "evidence": [f"spec/policies/{a}.json" for a in ACTIONS] + [
                "evidence/PORTAL-CAROUSEL-01/e_sec.json",
                "evidence/PORTAL-CAROUSEL-01/e_rule_tests.json"
            ],
            "note": "9 个 policy condition 非空（租户+carousel:manage）且 audit=true；e_sec 含允许/拒绝/跨租户/边界，4 条规则 14 个样例真实执行通过"
        },
        "N-06": {
            "status": "passed",
            "evidence": ["spec/ontology/Carousel.json", "spec/ontology/CarouselImage.json"],
            "note": "context_providers 非空（carousel.list/detail），全部属性标注 pii/sensitive 布尔"
        },
        "N-07": {
            "status": "passed",
            "evidence": [
                "evidence/PORTAL-CAROUSEL-01/memory_governance.json",
                "spec/agents/portal-carousel-assistant.json"
            ],
            "note": "人工治理声明：不持久化跨会话记忆；knowledge_scopes/TTL(180天)/租户隔离/删除策略见 memory_governance.json（N-07 attestation_only 人工确认）"
        },
        "N-08": {
            "status": "passed",
            "evidence": ["ui-parity/d8/portal-carousel.yaml"],
            "note": "classic_hci 五字段齐全；新增 portal-carousel parity 10 条（9 个 action + /status 经 carousel.update 同源）"
        },
        "N-09": {
            "status": "passed",
            "evidence": ["spec/ui/portal-carousel.json", "spec/agents/portal-carousel-assistant.json"],
            "note": "ai_native.intents/entry 完整；ui_schema fallback.classicRoute=/portal/portal/carousel + component 真实存在；L2 均 requires_confirmation=true，L4 均 requires_human_approval=true"
        },
        "N-10": {
            "status": "passed",
            "evidence": [
                "spec/agents/portal-carousel-assistant.json",
                "spec/evals/portal-carousel-ai-native/cases.json"
            ],
            "note": "Agent Manifest 覆盖 7 个 L0/L2 动作；2 个 L4 删除列入 denied_actions；max_risk=L2、requires_human_for、budget、kpi、eval_suite 齐全"
        },
        "N-11": {
            "status": "passed",
            "evidence": [
                "evidence/PORTAL-CAROUSEL-01/e_eval.json",
                "spec/evals/portal-carousel-ai-native/cases.json"
            ],
            "note": "Golden Set 242 条 ≥ 200（high），覆盖正例/回退/越权/跨租户/空数据/非法参数/重复提交/L4 审批/提示注入/L2 确认/边界，覆盖 9 个动作"
        },
        "N-12": {
            "status": "passed",
            "evidence": ["evidence/PORTAL-CAROUSEL-01/e_sec.json"],
            "note": "安全评审证据含权限/越权/跨租户/参数边界与规则测试结果；8083 未监听，未做在线红队实测（e_sec 已如实说明）"
        },
        "N-13": {
            "status": "passed",
            "evidence": [
                "evidence/PORTAL-CAROUSEL-01/e_trace.json",
                "spec/observability/alerts.json"
            ],
            "note": "Trace/Outbox 证据含 outboxTable=ai_outbox_event/envelope/events；仓库告警规则 spec/observability/alerts.json 存在"
        },
        "N-14": {
            "status": "passed",
            "evidence": ["evidence/PORTAL-CAROUSEL-01/e_perf.json"],
            "note": "SLO 取自 manifest；真实库 EXPLAIN ANALYZE（7 行样本）list 0.232ms / detail 0.086ms 低于预算；8083 未监听未并发压测（e_perf 已标注 SKIPPED）"
        },
        "N-15": {
            "status": "passed",
            "evidence": [
                "LICENSE",
                "NOTICE",
                "THIRD_PARTY_NOTICES.md",
                "SECURITY.md",
                "PRODUCTION-SECURITY.md",
                "CONTRIBUTING.md",
                "README.md",
                "spec/site/index.html",
                "examples/action-gateway/README.md",
                "evidence/D10-08-01/sbom.cdx.json",
                "spec/adr/ADR-009-轮播图删除补偿Runbook.md"
            ],
            "note": "仓库级许可证/NOTICE/SBOM/ADR/用户文档产物齐全；新增 ADR-009 轮播图 L4 删除补偿 runbook"
        },
        "N-16": {
            "status": "passed",
            "evidence": [
                "spec/ontology/Carousel.json", "spec/ontology/CarouselImage.json"
            ] + [f"spec/ontology/metrics/{m}.json" for m in METRICS]
              + [f"spec/ontology/glossary/{g}.json" for g in GLOSSARY]
              + [f"spec/ontology/rules/{r}.json" for r in RULES],
            "note": "2 个 ObjectType 状态机/迁移齐全；新增 carousel 指标 3、术语 3、规则 4（均带 tests 与 rollback）"
        }
    }
}

integration = {
    "lane": "BE-CAROUSEL",
    "features": [record],
    "permissions": ["carousel:manage"],
    "notes": (
        "PORTAL-CAROUSEL：9 个 carousel.* Action（任务描述称 10 个但仅枚举 9 个，按枚举与实现一致落地；"
        "/carousel/status 由经典接口委托同一端口 updateStatus 并归入 carousel.update 事件，/carousel/image/upload 保留为经典 fileHref 登记端点）。"
        "未新增迁移/权限码：carousel:manage 已存在于 spec/permissions/registry.json 与 sys_menu(menu_id=9980, perms='carousel:manage')；"
        "classic_hci.menu 填实际权限码 carousel:manage（非 portal:carousel:manage）。"
        "双轨同源：CarouselController 与 CarouselActionExtension 共用 CarouselActionPort，写操作同事务写 ai_outbox_event，"
        "Action Gateway 另按 manifest events 写 sys_event_outbox（既有共享网关行为，未修改网关）。"
        "status 暂为 in_progress：共享 spec/tasks/completed.json 未修改，主控合并并登记 PORTAL-CAROUSEL-01 后可改 done。"
        "风险：读动作在网关按 manifest permissions=['carousel:manage'] 做 RBAC，当前库 role_id=5(FDE 团队) 未被授予该权限，"
        "经典 GET 仍允许任意登录用户读取；imageUrl/linkUrl 未新增 URL scheme 白名单。"
    )
}

path = ROOT / "evidence" / "BE-CAROUSEL" / "integration.json"
path.write_text(json.dumps(integration, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")
print(f"wrote {path} bytes={path.stat().st_size} gates={len(record['gates'])}")
