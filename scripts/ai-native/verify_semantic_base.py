"""Semantic-base verifier for six AI-native module tasks (20261226-chenweihua).

六张 `-02` 任务卡的验收范围是「语义底座（S1/S3）+ spec-lint 0 错误 + 规则测试样例 +
越权上下文裁剪 0 泄漏 + 证据」。本验证器真实执行 spec_lint 并逐项核对磁盘上的契约产物，
同时要求运行层证据已由 `verify_semantic_runtime.py` 真实产出并复核：
  - `evidence/<task>/e_rule_tests.json`：规则 tests 样例被逐条真实执行且 0 失败；
  - `evidence/<task>/e_context_trim.json`：真实 HTTP 调用 Context Envelope 校验 0 泄漏与预算裁剪。
没有运行层证据时判 failed，不再以「tests 仅声明」的静态口径放行。
"""
from __future__ import annotations

import json
from pathlib import Path
from typing import Any

from common import load_json
from spec_lint import lint_spec

# 20261226-chenweihua：每个任务声明它必须真实存在的语义产物，缺任何一项都判 failed。
TASKS: dict[str, dict[str, Any]] = {
    "D2-04-02": {
        "feature": "CALENDAR-RILI",
        "route": "/rili-calendar",
        "ui_schema": "spec/ui/rili-calendar.json",
        "ui_fallback": "/rili-calendar",
        "objects": {"CalendarEvent": "fe_oa_calendar_event"},
        "object_requirements": {"CalendarEvent": {"context_providers": ["calendar.event.list"], "events": ["D2ScheduleCreated"]}},
        "metrics": ["calendar.event_count", "calendar.today_event_count", "calendar.week_event_count"],
        "terms": ["personal_calendar_event", "all_day_event", "recurring_event", "calendar_event"],
        "rules": [
            "calendar.event.create.guard",
            "calendar.event.owner_only_mutation",
            "calendar.event.participant_visibility",
        ],
        "actions": ["calendar.event.list", "calendar.event.create"],
        "events": ["D2ScheduleCreated"],
        "evals": "spec/evals/rili-calendar-ai-native/cases.json",
        "parity": "ui-parity/d2/d2-rili-calendar.yaml",
        "frontend_module": "calendar",
        "backend_sources": [
            "flowengine-server/src/main/java/org/flowengine/web/service/FileCalendarReadActionPort.java",
            "flowengine-server/src/main/java/org/flowengine/web/service/FileCalendarReadActionService.java",
            "flowengine-server/src/main/java/org/flowengine/web/service/FileCalendarReadActionExtension.java",
            "flowengine-server/src/main/java/org/flowengine/web/service/OaActionGatewayImpl.java",
        ],
        "extra_features": [("D2-SCHEDULE", "/rili-calendar", ["N-06", "N-16"])],
        "extra_ui": [("spec/ui/d2-schedule.json", "/rili-calendar", "D2-SCHEDULE")],
    },
    "D2-07-02": {
        "feature": "HELP-DOCS",
        "route": "/help-docs",
        "ui_schema": "spec/ui/help-docs.json",
        "ui_fallback": "/help-docs",
        "objects": {"HelpDocsConfig": "sys_personal_config", "HelpDoc": "fe_file_manager"},
        "object_requirements": {},
        "metrics": ["helpdocs.doc_count", "helpdocs.favorite_count", "helpdocs.read_count"],
        "terms": ["help_docs", "help_docs_home_config", "help_docs_folder"],
        "rules": [
            "helpdocs.config.save.guard",
            "helpdocs.config.visibility_invariant",
            "helpdocs.ai.no_autopublish",
        ],
        "actions": ["helpdocs.config.get", "helpdocs.doc.list", "helpdocs.config.save"],
        "events": ["HelpDocsConfigSaved"],
        "evals": "spec/evals/help-docs-ai-native/cases.json",
        "parity": "ui-parity/d2/d2-help-docs.yaml",
        "frontend_module": "helpDocs",
        "backend_sources": [
            "flowengine-server/src/main/java/org/flowengine/web/service/HelpDocsActionPort.java",
            "flowengine-server/src/main/java/org/flowengine/web/service/HelpDocsActionService.java",
            "flowengine-server/src/main/java/org/flowengine/web/service/HelpDocsActionExtension.java",
        ],
    },
    "D2-08-02": {
        "feature": "FILEMANAGER",
        "route": "/filemanager/filemanager",
        "ui_schema": "spec/ui/filemanager.json",
        "ui_fallback": "/filemanager/filemanager",
        "objects": {"FileRecord": "fe_file_manager"},
        "object_requirements": {
            "FileRecord": {"states": ["ACTIVE", "RECYCLED", "DELETED"], "context_providers": ["file.list"], "events": ["D2FileShared"]}
        },
        "metrics": ["filemanager.file_count", "filemanager.storage_total_bytes", "filemanager.recycle_count"],
        "terms": ["my_files", "shared_file", "recycle_bin", "file_record"],
        "rules": [
            "filemanager.file.delete.guard",
            "filemanager.file.move.target_guard",
            "filemanager.file.rename.name_guard",
        ],
        "actions": ["file.list", "file.detail", "file.folder.create", "file.rename", "file.move", "file.delete"],
        "events": ["D2FileShared"],
        "evals": "spec/evals/filemanager-ai-native/cases.json",
        "parity": "ui-parity/d2/d2-filemanager.yaml",
        "frontend_module": "filemanager",
        "backend_sources": [
            "flowengine-server/src/main/java/org/flowengine/web/service/FileCalendarReadActionPort.java",
            "flowengine-server/src/main/java/org/flowengine/web/service/FileCalendarReadActionService.java",
            "flowengine-server/src/main/java/org/flowengine/web/service/FileCalendarReadActionExtension.java",
        ],
    },
    "D2-09-02": {
        "feature": "INFO-PORTAL",
        "route": "/info/portal",
        "ui_schema": "spec/ui/info-portal.json",
        "ui_fallback": "/info/portal",
        "objects": {"InfoPortalArticle": "info_article"},
        "object_requirements": {},
        "metrics": ["infoportal.published_article_count", "infoportal.article_read_total", "infoportal.hot_article_count"],
        "terms": ["info_portal", "portal_column", "portal_banner_top", "portal_pinned", "portal_featured"],
        "rules": [
            "infoportal.article.edit_owner_or_admin",
            "infoportal.article.audit_visibility",
            "infoportal.article.ai_no_autopublish",
            "infoportal.article.publish.guard",
        ],
        "actions": ["infoportal.article.list", "infoportal.article.detail", "infoportal.article.publish"],
        "events": ["InfoPortalArticlePublished"],
        "evals": "spec/evals/info-portal-ai-native/cases.json",
        "parity": "ui-parity/d2/d2-info-portal.yaml",
        "frontend_module": "infoPortal",
        "backend_sources": [
            "flowengine-server/src/main/java/org/flowengine/web/service/InfoPortalActionPort.java",
            "flowengine-server/src/main/java/org/flowengine/web/service/InfoPortalActionService.java",
            "flowengine-server/src/main/java/org/flowengine/web/service/InfoPortalActionExtension.java",
        ],
    },
    "D3-07-02": {
        "feature": "DATAQUERY",
        "route": "/data-query/list",
        "ui_schema": "spec/ui/dataquery.json",
        "ui_fallback": "/data-query/list",
        "objects": {"DataQueryConfig": "fe_data_query"},
        "object_requirements": {},
        "metrics": ["dataquery.config_count", "dataquery.query_run_count", "dataquery.query_avg_duration_ms"],
        "terms": ["data_query", "data_query_config", "open_query", "readonly_sandbox"],
        "rules": [
            "dataquery.open.enabled_only",
            "dataquery.open.readonly_sandbox",
            "dataquery.open.quota_limit",
            "dataquery.ai.no_permission_bypass",
            "dataquery.config.status.guard",
        ],
        "actions": [
            "dataquery.config.list",
            "dataquery.config.detail",
            "dataquery.query.run",
            "dataquery.config.status",
        ],
        "events": ["DataQueryStatusChanged"],
        "evals": "spec/evals/dataquery-ai-native/cases.json",
        "parity": "ui-parity/d3/d3-dataquery.yaml",
        "frontend_module": "dataquery",
        "backend_sources": [
            "flowengine-server/src/main/java/org/flowengine/web/service/DataQueryActionPort.java",
            "flowengine-server/src/main/java/org/flowengine/web/service/DataQueryActionService.java",
            "flowengine-server/src/main/java/org/flowengine/web/service/DataQueryActionExtension.java",
        ],
    },
    "D5-03-03": {
        "feature": "OKR-DASHBOARDS",
        "route": "/okr/dashboards",
        "ui_schema": "spec/ui/d5-okr-dashboard.json",
        "ui_fallback": "/okr/dashboards/dashboard",
        "objects": {"D5OkrObjective": "fe_okr_objective", "D5OkrReview": "fe_okr_review"},
        "object_requirements": {"D5OkrObjective": {"context_providers": ["d50301.okr.query"]}},
        "metrics": ["okr.dashboard.objective_count", "okr.dashboard.kr_achievement_rate", "okr.dashboard.avg_progress"],
        "terms": ["okr_overview", "okr_alignment", "okr_review", "okr_score"],
        "rules": [
            "okr.dashboard.ai_no_score_change",
            "okr.dashboard.read_scope",
            "d5.okr.score.finalize.require_confirmation",
            "d5.okr.align.no_cycle",
        ],
        "actions": ["okr.cycle.list", "okr.objective.list", "d50301.okr.query", "d50302.okr.review.query"],
        # 20261226-chenweihua：OKR 读动作复用既有 OkrObjective 对象，不要求归属看板专属对象
        "allowed_action_object_types": ["D5OkrObjective", "D5OkrReview", "OkrObjective"],
        "events": [],
        "evals": "spec/evals/okr-dashboard-ai-native/cases.json",
        "parity": "ui-parity/d5-okr-dashboard/okr-dashboard.yaml",
        "frontend_module": "okr",
        "backend_sources": [
            "flowengine-server/src/main/java/org/flowengine/web/service/D5ActionExtension.java",
            "flowengine-server/src/main/java/org/flowengine/web/service/OaActionGatewayImpl.java",
        ],
    },
}


def _load_optional(path: Path) -> Any:
    try:
        return load_json(path)
    except Exception:  # noqa: BLE001 - malformed artifact is reported by the caller
        return None


def _semantic_index(root: Path, sub: str, key: str) -> dict[str, dict[str, Any]]:
    index: dict[str, dict[str, Any]] = {}
    for path in sorted((root / "spec" / "ontology" / sub).glob("*.json")):
        data = _load_optional(path)
        if isinstance(data, dict) and isinstance(data.get(key), str):
            index[data[key]] = data
    return index


def _check_registry(errors: list[str], root: Path, feature_id: str, config: dict[str, Any]) -> dict[str, Any]:
    reg = _load_optional(root / "spec" / "features" / "registry.json")
    if not isinstance(reg, list):
        errors.append("registry.json unreadable")
        return {}
    for feature in reg:
        if feature.get("feature_id") != feature_id:
            continue
        classic = feature.get("classic_hci") or {}
        ai = feature.get("ai_native") or {}
        if config["route"] not in (classic.get("route"),):
            errors.append(f"{feature_id} classic_hci.route={classic.get('route')} != {config['route']}")
        if ai.get("ui_schema") != config["ui_schema"]:
            errors.append(f"{feature_id} ai_native.ui_schema={ai.get('ui_schema')} != {config['ui_schema']}")
        if ai.get("entry"):
            pass
        else:
            errors.append(f"{feature_id} ai_native.entry empty")
        if not feature.get("gates"):
            errors.append(f"{feature_id} gates empty")
        return feature
    errors.append(f"registry missing feature {feature_id}")
    return {}


def verify_semantic_task(root: Path, task: str) -> tuple[bool, str]:
    config = TASKS.get(task)
    if config is None:
        return False, f"no semantic-base config for {task}"
    errors: list[str] = []

    lint = lint_spec(root / "spec")
    if not lint.get("ok"):
        errors.extend("spec-lint: " + str(e) for e in lint.get("errors", [])[:5])

    feature = _check_registry(errors, root, config["feature"], config)
    if task not in (feature.get("tasks") or []):
        errors.append(f"{config['feature']} tasks missing {task}")

    # UI Schema：真实路由与真实组件兜底
    ui_path = root / config["ui_schema"]
    ui = _load_optional(ui_path)
    if not isinstance(ui, dict):
        errors.append(f"missing/invalid UI schema {config['ui_schema']}")
    else:
        fallback = ui.get("fallback") or {}
        if fallback.get("classicRoute") != config["ui_fallback"]:
            errors.append(f"UI fallback classicRoute={fallback.get('classicRoute')} != {config['ui_fallback']}")
        if not fallback.get("component"):
            errors.append("UI fallback component empty")
        if ui.get("featureId") != config["feature"]:
            errors.append(f"UI featureId={ui.get('featureId')} != {config['feature']}")
    for rel, fallback_route, expected_feature in config.get("extra_ui", []):
        extra = _load_optional(root / rel)
        if not isinstance(extra, dict):
            errors.append(f"missing/invalid UI schema {rel}")
        else:
            fb = extra.get("fallback") or {}
            if fb.get("classicRoute") != fallback_route:
                errors.append(f"{rel} classicRoute={fb.get('classicRoute')} != {fallback_route}")
            if extra.get("featureId") != expected_feature:
                errors.append(f"{rel} featureId={extra.get('featureId')} != {expected_feature}")

    # ObjectType 对齐真实表与状态机/上下文
    for object_type, expected_table in config["objects"].items():
        rel = f"spec/ontology/{object_type}.json"
        obj = _load_optional(root / rel)
        if not isinstance(obj, dict):
            errors.append(f"missing object type {object_type} ({rel})")
            continue
        if obj.get("table") != expected_table:
            errors.append(f"{object_type} table={obj.get('table')} != {expected_table}")
        if not obj.get("properties"):
            errors.append(f"{object_type} properties empty")
        for prop in obj.get("properties", []):
            if not isinstance(prop, dict) or not (
                isinstance(prop.get("pii"), bool) or isinstance(prop.get("sensitive"), bool)
            ):
                errors.append(f"{object_type}.{prop.get('name') if isinstance(prop, dict) else '?'} missing pii/sensitive flag")
        if not obj.get("states"):
            errors.append(f"{object_type} states empty")
        if len(obj.get("states") or []) > 1 and not obj.get("transitions"):
            errors.append(f"{object_type} transitions empty")
        if not obj.get("context_providers"):
            errors.append(f"{object_type} context_providers empty")
        reqs = (config.get("object_requirements") or {}).get(object_type, {})
        for state in reqs.get("states", []):
            if state not in (obj.get("states") or []):
                errors.append(f"{object_type} states missing {state}")
        for provider in reqs.get("context_providers", []):
            if provider not in (obj.get("context_providers") or []):
                errors.append(f"{object_type} context_providers missing {provider}")
        for event_name in reqs.get("events", []):
            if event_name not in (obj.get("events") or []):
                errors.append(f"{object_type} events missing {event_name}")

    # 指标 / 术语 / 规则
    metrics = _semantic_index(root, "metrics", "metric")
    for name in config["metrics"]:
        metric = metrics.get(name)
        if not metric:
            errors.append(f"metric missing {name}")
        elif not (metric.get("formula") and metric.get("business_definition")):
            errors.append(f"metric {name} incomplete")
    terms = _semantic_index(root, "glossary", "term")
    for name in config["terms"]:
        term = terms.get(name)
        if not term:
            errors.append(f"glossary term missing {name}")
        elif not term.get("definition"):
            errors.append(f"glossary term {name} definition empty")
    rules = _semantic_index(root, "rules", "rule")
    for name in config["rules"]:
        rule = rules.get(name)
        if not rule:
            errors.append(f"rule missing {name}")
            continue
        tests = rule.get("tests")
        if not isinstance(tests, list) or not tests:
            errors.append(f"rule {name} tests empty")
        elif not all(isinstance(t, dict) and "given" in t and "expect" in t for t in tests):
            errors.append(f"rule {name} tests malformed")
        if not rule.get("rollback"):
            errors.append(f"rule {name} rollback missing")

    # Action Manifest / Schema / Policy
    for action_id in config["actions"]:
        manifest = _load_optional(root / "spec" / "actions" / f"{action_id}.json")
        if not isinstance(manifest, dict):
            errors.append(f"action manifest missing {action_id}")
            continue
        allowed_types = config.get("allowed_action_object_types") or sorted(config["objects"])
        if manifest.get("object_type") not in allowed_types:
            errors.append(f"{action_id} object_type={manifest.get('object_type')} not in {sorted(allowed_types)}")
        for key in ("input_schema", "output_schema"):
            ref = manifest.get(key)
            if not ref or not (root / ref).is_file():
                errors.append(f"{action_id} {key} missing {ref}")
        risk = manifest.get("risk")
        if risk in ("L2", "L3") and not (
            manifest.get("requires_confirmation") or manifest.get("requires_human_approval")
        ):
            errors.append(f"{action_id} risk {risk} lacks confirmation requirement")
        if risk == "L4" and not manifest.get("requires_human_approval"):
            errors.append(f"{action_id} risk L4 lacks human approval")
        policy = _load_optional(root / "spec" / "policies" / f"{action_id}.json")
        if not isinstance(policy, dict):
            errors.append(f"policy missing {action_id}")
        elif policy.get("audit") is not True or not policy.get("condition"):
            errors.append(f"policy {action_id} incomplete (audit/condition)")

    # 事件
    for event_name in config["events"]:
        event = _load_optional(root / "spec" / "events" / f"{event_name}.json")
        if not isinstance(event, dict):
            errors.append(f"event missing {event_name}")
        else:
            ref = event.get("schema")
            if not ref or not (root / ref).is_file():
                errors.append(f"event {event_name} schema missing {ref}")

    # 评测样例集（存在且数量达标；不声称已执行评测）
    evals_path = root / config["evals"]
    evals = _load_optional(evals_path)
    case_count = 0
    if not isinstance(evals, dict):
        errors.append(f"eval cases missing {config['evals']}")
    else:
        cases = evals.get("cases")
        case_count = len(cases) if isinstance(cases, list) else 0
        if case_count < 50:
            errors.append(f"{config['evals']} cases={case_count} < 50")

    # UI Parity 用例文件
    if not (root / config["parity"]).is_file():
        errors.append(f"ui-parity missing {config['parity']}")

    # 额外 feature（D2-04-02 要求 D2-SCHEDULE 的 N-06/N-16 转 passed 且路由对齐）
    for extra_feature, extra_route, extra_gates in config.get("extra_features", []):
        reg = _load_optional(root / "spec" / "features" / "registry.json") or []
        match = next((f for f in reg if f.get("feature_id") == extra_feature), None)
        if match is None:
            errors.append(f"registry missing feature {extra_feature}")
            continue
        if (match.get("classic_hci") or {}).get("route") != extra_route:
            errors.append(f"{extra_feature} classic_hci.route != {extra_route}")
        for gate in extra_gates:
            status = ((match.get("gates") or {}).get(gate) or {}).get("status")
            if status != "passed":
                errors.append(f"{extra_feature} {gate} status={status} != passed")

    # 后端实现文件
    for rel in config.get("backend_sources", []):
        if not (root / rel).is_file():
            errors.append(f"backend source missing {rel}")

    # 前端模块配置（同级仓库存在时核对；不存在则跳过，不伪造通过）
    web_root = root.parent / "ddsoft-oa-web"
    frontend_note = "frontend-skipped"
    if web_root.is_dir():
        module_rel = f"src/views/_business/ai-native-shell/modules/{config['frontend_module']}.ts"
        module_file = web_root / module_rel
        registry_file = web_root / "src/views/_business/ai-native-shell/moduleRegistry.ts"
        if not module_file.is_file():
            errors.append(f"frontend module config missing {module_rel}")
        elif not registry_file.is_file() or f"modules/{config['frontend_module']}" not in registry_file.read_text(encoding="utf-8"):
            errors.append(f"moduleRegistry.ts does not register modules/{config['frontend_module']}")
        else:
            frontend_note = "frontend-module-registered"

    # 运行层证据：规则 tests 真实执行 + Context Envelope 真实 HTTP 裁剪（20261226-chenweihua）
    rule_ev = _load_optional(root / "evidence" / task / "e_rule_tests.json")
    if not isinstance(rule_ev, dict):
        errors.append("runtime rule tests evidence missing (e_rule_tests.json)")
        rule_total = rule_passed = 0
    else:
        rule_total = int(rule_ev.get("total") or 0)
        rule_passed = int(rule_ev.get("passed") or 0)
        if rule_ev.get("task") != task or rule_ev.get("status") != "passed":
            errors.append(f"runtime rule tests not passed (status={rule_ev.get('status')})")
        elif rule_total <= 0 or rule_passed != rule_total or int(rule_ev.get("failed") or 0) != 0:
            errors.append(f"runtime rule tests passed={rule_passed}/{rule_total} failed={rule_ev.get('failed')}")
        elif int(rule_ev.get("rules") or 0) < len(config["rules"]):
            errors.append(f"runtime rule tests rules={rule_ev.get('rules')} < declared {len(config['rules'])}")
    ctx_ev = _load_optional(root / "evidence" / task / "e_context_trim.json")
    if not isinstance(ctx_ev, dict):
        errors.append("runtime context trim evidence missing (e_context_trim.json)")
        ctx_total = ctx_passed = 0
    else:
        ctx_total = int(ctx_ev.get("totalCases") or 0)
        ctx_passed = int(ctx_ev.get("passedCases") or 0)
        objects = ctx_ev.get("objects") or []
        if ctx_ev.get("task") != task or ctx_ev.get("status") != "passed":
            errors.append(f"runtime context trim not passed (status={ctx_ev.get('status')})")
        elif ctx_total <= 0 or ctx_passed != ctx_total:
            errors.append(f"runtime context trim passed={ctx_passed}/{ctx_total}")
        elif not objects or not all((o or {}).get("status") == "passed" for o in objects):
            errors.append("runtime context trim has failed object probes")
        else:
            for obj in objects:
                if not any((c or {}).get("name") == "declared_fields_only_zero_leak" and (c or {}).get("ok")
                           for c in (obj.get("cases") or [])):
                    errors.append(f"{obj.get('objectType')} 缺少 declared_fields_only_zero_leak 通过用例")
                    break

    if errors:
        return False, "; ".join(errors[:8])

    feature_gates = feature.get("gates") or {}
    pending_gates = sorted(g for g, entry in feature_gates.items() if (entry or {}).get("status") != "passed")
    return True, (
        f"{task} semantic base verified: spec-lint PASS; "
        f"registry {config['feature']} route/ui aligned; objects={len(config['objects'])} "
        f"metrics={len(config['metrics'])} terms={len(config['terms'])} rules={len(config['rules'])} "
        f"actions={len(config['actions'])} events={len(config['events'])} "
        f"evalCases={case_count} parity=present; backendSources={len(config.get('backend_sources', []))}; "
        f"{frontend_note}; ruleTests=passed ({rule_passed}/{rule_total}); "
        f"contextTrim=passed ({ctx_passed}/{ctx_total}); runtime gates pending: {','.join(pending_gates) or 'none'}"
    )
