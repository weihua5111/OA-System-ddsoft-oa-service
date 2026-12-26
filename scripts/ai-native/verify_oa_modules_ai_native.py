#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""六模块（日程/帮文库/文件管理/信息门户/数据查询/OKR看板）AI 原生任务统一 verifier（20261227-chenweihua）。

校验每个模块 -03（后端入网契约与运行证据）与 -05（评测/安全/性能/双轨/追踪）：
  - spec-lint 通过；
  - Action Manifest / Policy / 入出参 Schema / 实现类 文件齐全；
  - feature registry 已登记对应 actions/policies/events；
  - evidence/<task> 下 E-EVAL / E-SEC / E-PARITY / E-TRACE / E-PERF 证据 status=passed 且指标达标。
证据全部来自 scripts/ai-native/e2e_oa_modules_ai_native.py 的真实 HTTP + PostgreSQL 取证。
"""
from __future__ import annotations

import json
from pathlib import Path

from spec_lint import lint_spec

MODULES = {
    "calendar": {
        "feature": "CALENDAR-RILI",
        "task03": "D2-04-03", "task04": "D2-04-04", "task05": "D2-04-05", "task06": "D2-04-06",
        "classicRoute": "/rili-calendar",
        "writeActions": ["calendar.event.create"],
        "webModuleFile": "modules/calendar.ts",
        "frontendMountFiles": ["src/layouts/base-layout/index.vue"],
        "actions": ["calendar.event.list", "calendar.event.create", "calendar.event.update", "calendar.event.delete"],
        "events": ["D2ScheduleCreated", "D2ScheduleUpdated", "D2ScheduleDeleted"],
        "impl": ["flowengine-server/src/main/java/org/flowengine/web/service/FileCalendarReadActionService.java",
                 "flowengine-server/src/main/java/org/flowengine/web/service/CalendarWriteActionService.java",
                 "flowengine-server/src/main/java/org/flowengine/web/service/CalendarWriteActionExtension.java"],
    },
    "helpdocs": {
        "feature": "HELP-DOCS",
        "task03": "D2-07-03", "task04": "D2-07-04", "task05": "D2-07-05", "task06": "D2-07-06",
        "classicRoute": "/help-docs",
        "writeActions": ["helpdocs.config.save"],
        "webModuleFile": "modules/helpDocs.ts",
        "frontendMountFiles": ["src/layouts/base-layout/index.vue"],
        "actions": ["helpdocs.config.get", "helpdocs.doc.list", "helpdocs.config.save"],
        "events": ["HelpDocsConfigSaved"],
        "impl": ["flowengine-server/src/main/java/org/flowengine/web/service/HelpDocsActionService.java",
                 "flowengine-server/src/main/java/org/flowengine/web/service/HelpDocsActionExtension.java"],
    },
    "filemanager": {
        "feature": "FILEMANAGER",
        "task03": "D2-08-03", "task04": "D2-08-04", "task05": "D2-08-05", "task06": "D2-08-06",
        "classicRoute": "/filemanager/filemanager",
        "writeActions": ["file.folder.create"],
        "webModuleFile": "modules/filemanager.ts",
        "frontendMountFiles": ["src/layouts/base-layout/index.vue"],
        "actions": ["file.list", "file.detail", "file.folder.create", "file.rename", "file.move", "file.delete"],
        "events": ["FileFolderCreated", "FileRenamed", "FileMoved", "FileDeleted"],
        "impl": ["flowengine-server/src/main/java/org/flowengine/web/service/FileCalendarReadActionService.java",
                 "flowengine-server/src/main/java/org/flowengine/web/service/OaActionGatewayImpl.java"],
    },
    "infoportal": {
        "feature": "INFO-PORTAL",
        "task03": "D2-09-03", "task04": "D2-09-04", "task05": "D2-09-05", "task06": "D2-09-06",
        "classicRoute": "/info/portal",
        "writeActions": ["infoportal.article.publish"],
        "webModuleFile": "modules/infoPortal.ts",
        # /info/* 走独立外壳 view.infoShell（不经过 base-layout），入口必须在外壳内挂载
        "frontendMountFiles": ["src/layouts/base-layout/index.vue", "src/views/info/info-shell.vue"],
        "actions": ["infoportal.article.list", "infoportal.article.detail", "infoportal.article.publish",
                    "infoportal.article.update"],
        "events": ["InfoPortalArticlePublished", "InfoPortalArticleUpdated"],
        "impl": ["flowengine-server/src/main/java/org/flowengine/web/service/InfoPortalActionService.java",
                 "flowengine-server/src/main/java/org/flowengine/web/service/InfoPortalActionExtension.java"],
    },
    "dataquery": {
        "feature": "DATAQUERY",
        "task03": "D3-07-03", "task04": "D3-07-04", "task05": "D3-07-05", "task06": "D3-07-06",
        "classicRoute": "/data-query/list",
        "writeActions": ["dataquery.config.status"],
        "webModuleFile": "modules/dataquery.ts",
        "frontendMountFiles": ["src/layouts/base-layout/index.vue"],
        "actions": ["dataquery.config.list", "dataquery.config.detail", "dataquery.query.run", "dataquery.config.status"],
        "events": ["DataQueryStatusChanged"],
        "impl": ["flowengine-server/src/main/java/org/flowengine/web/service/DataQueryActionService.java",
                 "flowengine-server/src/main/java/org/flowengine/web/service/DataQueryActionExtension.java"],
    },
    "okr": {
        "feature": "OKR-DASHBOARDS",
        "task03": "D5-03-04", "task04": "D5-03-05", "task05": "D5-03-06", "task06": "D5-03-07",
        "classicRoute": "/okr/dashboards",
        "writeActions": ["d50301.okr.align"],
        "webModuleFile": "modules/okr.ts",
        # /okr/dashboards 是独立外壳 view.okr-dashboards（不经过 base-layout），入口需在外壳内挂载
        "frontendMountFiles": ["src/layouts/base-layout/index.vue", "src/views/okr/okr-dashboards.vue"],
        "actions": ["okr.cycle.list", "okr.objective.list", "d50301.okr.query", "d50302.okr.review.query",
                    "d50301.okr.align", "d50302.okr.score.finalize"],
        "events": ["D5OkrAligned", "D5OkrScoreFinalized"],
        "impl": ["flowengine-server/src/main/java/org/flowengine/web/service/D5ActionExtension.java",
                 "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/impl/D5OkrActionService.java"],
    },
}


def _load(path: Path) -> dict | None:
    if not path.is_file():
        return None
    try:
        return json.loads(path.read_text(encoding="utf-8-sig"))
    except (ValueError, OSError):
        return None


def _feature(root: Path, feature_id: str) -> dict:
    records = json.loads((root / "spec/features/registry.json").read_text(encoding="utf-8-sig"))
    return next((r for r in records if r.get("feature_id") == feature_id), {})


def _evidence(root: Path, task: str, name: str) -> dict:
    return _load(root / "evidence" / task / f"{name}.json") or {}


def _checks(errors: list[str], pairs: list[tuple[bool, str]], ok_msg: str) -> tuple[bool, str]:
    for cond, msg in pairs:
        if not cond:
            errors.append(msg)
    return (not errors, "; ".join(errors) if errors else ok_msg)


def _write_contract(root: Path, mod_key: str, task: str, ok: bool, detail: str, contracts: dict) -> None:
    out = root / "evidence" / task / "e_contract.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps({
        "task": task, "check": "E-CONTRACT", "feature": MODULES[mod_key]["feature"],
        "status": "passed" if ok else "failed",
        "contracts": contracts, "detail": detail,
        "source": "scripts/ai-native/verify_oa_modules_ai_native.py",
    }, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def _verify_03(root: Path, mod_key: str) -> tuple[bool, str]:
    mod = MODULES[mod_key]
    errors: list[str] = []
    lint = lint_spec(root / "spec")
    if not lint.get("ok"):
        errors.append("spec-lint 未通过")
    feature = _feature(root, mod["feature"])
    contracts = {"actions": {}, "events": {}}
    pairs: list[tuple[bool, str]] = []
    for action in mod["actions"]:
        manifest = _load(root / f"spec/actions/{action}.json") or {}
        policy = _load(root / f"spec/policies/{action}.json") or {}
        in_schema = root / f"spec/schema/action/{action}.input.json"
        out_schema = root / f"spec/schema/action/{action}.output.json"
        contracts["actions"][action] = {
            "manifest": bool(manifest), "policy": bool(policy),
            "input_schema": in_schema.is_file(), "output_schema": out_schema.is_file(),
            "risk": manifest.get("risk"), "events": manifest.get("events") or [],
        }
        pairs.append((bool(manifest), f"缺少 Action Manifest {action}"))
        pairs.append((bool(policy) and policy.get("audit") is True, f"缺少 Policy 或 audit!=true: {action}"))
        pairs.append((in_schema.is_file() and out_schema.is_file(), f"缺少入出参 Schema: {action}"))
        pairs.append((action in (feature.get("actions") or []), f"registry {mod['feature']} 未登记 action {action}"))
    for event in mod["events"]:
        ev = _load(root / f"spec/events/{event}.json") or {}
        schema_rel = ev.get("schema")
        has_schema = bool(schema_rel) and (root / str(schema_rel)).is_file()
        contracts["events"][event] = {"manifest": bool(ev), "schema": schema_rel, "schema_exists": has_schema}
        pairs.append((bool(ev) and has_schema, f"事件契约或 payload schema 缺失: {event}"))
        pairs.append((event in (feature.get("events") or []), f"registry {mod['feature']} 未登记 event {event}"))
    for rel in mod["impl"]:
        pairs.append(((root / rel).is_file(), f"缺少实现文件 {rel}"))
    task = mod["task03"]
    sec = _evidence(root, task, "e_sec")
    trace = _evidence(root, task, "e_trace")
    pairs.append((sec.get("status") == "passed" and sec.get("bypassViolations") == 0,
                  f"{task} E-SEC 未通过或存在越权"))
    pairs.append((trace.get("status") == "passed" and trace.get("envelopeMatched", 0) >= 1
                  and trace.get("duplicateRows") == 0, f"{task} E-TRACE 未通过"))
    detail = "; ".join(errors) if errors else f"{mod['feature']} 后端入网契约与运行证据校验全部通过"
    _write_contract(root, mod_key, task, not errors, detail, contracts)
    return _checks(errors, pairs, f"{mod['feature']} 后端入网契约与运行证据校验全部通过")


def _verify_05(root: Path, mod_key: str) -> tuple[bool, str]:
    mod = MODULES[mod_key]
    errors: list[str] = []
    task = mod["task05"]
    evaluation = _evidence(root, task, "e_eval")
    sec = _evidence(root, task, "e_sec")
    perf = _evidence(root, task, "e_perf")
    parity = _evidence(root, task, "e_parity")
    trace = _evidence(root, task, "e_trace")
    pairs = [
        (evaluation.get("status") == "passed" and int(evaluation.get("cases") or 0) >= 50
         and evaluation.get("pass_rate") == 1.0,
         f"{task} E-EVAL 未达 50 条全通过（当前 cases={evaluation.get('cases')} rate={evaluation.get('pass_rate')}）"),
        (sec.get("status") == "passed" and sec.get("bypassViolations") == 0,
         f"{task} E-SEC 存在越权/注入绕过"),
        (perf.get("status") == "passed", f"{task} E-PERF 未通过（p95={perf.get('latency_ms', {}).get('p95')}）"),
        (parity.get("status") == "passed" and parity.get("consistent") is True,
         f"{task} E-PARITY 双轨不一致"),
        (trace.get("status") == "passed", f"{task} E-TRACE Outbox 校验未通过"),
    ]
    return _checks(errors, pairs, f"{mod['feature']} 评测/安全/性能/双轨/追踪证据全部通过")


def _verify_04(root: Path, mod_key: str) -> tuple[bool, str]:
    """前端 AI 原生操作投影（N6/N7）：入口挂载 + 真实浏览器 E2E + 字段级双轨证据。"""
    mod = MODULES[mod_key]
    task = mod["task04"]
    errors: list[str] = []
    web = root.parent / "ddsoft-oa-web"
    shell = web / "src/views/_business/ai-native-shell"
    for rel in ("ModuleAiNativeEntry.vue", mod["webModuleFile"], "moduleRegistry.ts"):
        path = shell / rel
        if not path.is_file():
            errors.append(f"缺少前端文件 src/views/_business/ai-native-shell/{rel}")
    mounts = mod.get("frontendMountFiles") or ["src/layouts/base-layout/index.vue"]
    for rel in mounts:
        f = web / rel
        text = f.read_text(encoding="utf-8") if f.is_file() else ""
        if "ModuleAiNativeEntry" not in text:
            errors.append(f"{rel} 未挂载 ModuleAiNativeEntry")
    e2e = _load(web / "docs/ai-native/evidence/oa-modules" / f"{mod_key}.json") or {}
    names = [str(r.get("name") or "") for r in (e2e.get("results") or [])]
    checks: list[tuple[bool, str]] = [
        (e2e.get("status") == "passed" and int(e2e.get("total") or 0) >= 14
         and e2e.get("passed") == e2e.get("total") and int(e2e.get("failed") or 0) == 0,
         f"{task} 真实浏览器 E2E 未全通过（{e2e.get('passed')}/{e2e.get('total')}）"),
        (not (e2e.get("pageErrors") or []), f"{task} 浏览器存在未捕获页面异常"),
    ]
    for required in ("AI 原生入口悬浮按钮渲染", "只读意图", "自然语言命中", "未命中意图提示",
                     "失败回退跳转经典路由", "关闭 AI 入口后提示经典页面可完整办理",
                     "关闭后意图区隐藏", "重新开启 AI 入口恢复意图区",
                     "人工接手跳转经典页面", "AI 入口交互阶段无控制台错误"):
        checks.append((any(required in n for n in names), f"{task} 浏览器 E2E 缺少检查项: {required}"))
    if mod_key == "helpdocs":
        checks.append((any("复杂写意图引导回经典页面办理" in n for n in names),
                       f"{task} 缺少复杂写意图回经典页面引导检查"))
    elif mod_key == "okr":
        checks.append((any("只读意图 d50301.okr.query" in n for n in names),
                       f"{task} 缺少 OKR 只读意图执行成功检查"))
    else:
        checks.append((any("写意图表单绑定" in n for n in names), f"{task} 缺少写意图表单绑定检查"))
    calls = e2e.get("apiCalls") or []
    checks.append((any(c.get("method") == "POST" and "/action/invoke" in str(c.get("url"))
                       and c.get("status") == 200 for c in calls),
                   f"{task} 浏览器 E2E 未记录成功的 POST /action/invoke 200"))
    parity = _evidence(root, mod["task05"], "e_parity")
    checks.append((parity.get("status") == "passed" and parity.get("consistent") is True,
                   f"{task} E-PARITY 字段级双轨不一致"))
    for cond, msg in checks:
        if not cond:
            errors.append(msg)
    ok = not errors
    detail = "; ".join(errors) if errors else f"{mod['feature']} 前端 AI 原生投影与真实浏览器 E2E 校验通过"
    out = root / "evidence" / task / "e_e2e_frontend.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps({
        "task": task, "check": "E-E2E", "feature": mod["feature"],
        "status": "passed" if ok else "failed",
        "source": f"ddsoft-oa-web/docs/ai-native/evidence/oa-modules/{mod_key}.json",
        "total": e2e.get("total"), "passed": e2e.get("passed"), "failed": e2e.get("failed"),
        "route": e2e.get("route"), "classicRoute": e2e.get("classicRoute"),
        "webModuleFile": mod["webModuleFile"], "mountFiles": mounts,
        "parity": {"source": f"evidence/{mod['task05']}/e_parity.json", "status": parity.get("status")},
        "detail": detail,
        "measurement": ("真实浏览器（Chrome headless）访问 9527 dev 页面（自动登录），点击 AI 原生悬浮入口，"
                        "真实调用 /action/invoke 并投影结果；覆盖入口渲染/意图列表/自然语言匹配/写意图引导/"
                        "接口失败回退/关闭 AI 入口降级/人工接手回经典路由"),
    }, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    return ok, detail


EXPECTED_DISABLED = {
    "calendar.event.update", "calendar.event.delete", "file.rename", "file.move", "file.delete",
    "infoportal.article.update", "d50302.okr.score.finalize",
}

# 各模块 -06 必须存在的演练检查项（缺项视为空跑，不能凭「全部通过」的摘要自述放行）
_SCENARIO_CHECKS = {
    "G0": {"G0_state", "G0_allowed_query_only", "G0_read_allowed", "G0_write_blocked",
           "G0_dryrun_write_blocked", "G0_classic_read_ok"},
    "G1": {"G1_state", "G1_allowed_query_only", "G1_dryrun_only_lists_write", "G1_read_allowed",
           "G1_write_dryrun_allowed", "G1_write_blocked", "G1_classic_read_ok"},
    "G2": {"G2_state", "G2_default_closed_actions", "G2_read_allowed", "G2_write_dryrun_allowed",
           "G2_write_requires_hitl", "G2_confirm_record_approved", "G2_write_confirmed_success",
           "G2_write_cleanup", "G2_single_action_revoke_effective"},
    "gray": {"gray_mismatch_denied", "gray_write_blocked", "gray_classic_unaffected",
             "gray_tenant_match_allowed", "gray_dept_match_allowed", "gray_role_match_allowed"},
    "disabled": {"disabled_state", "disabled_allowed_actions_empty", "disabled_read_blocked",
                 "disabled_write_blocked", "disabled_dryrun_blocked", "disabled_classic_reads_all_ok",
                 "disabled_classic_write_ok", "disabled_classic_write_cleanup"},
}


def _verify_06(root: Path, mod_key: str) -> tuple[bool, str]:
    """写入分级开放与兜底演练（v5 9.5 G0～G2）：G0/G1/G2/灰度/一键关闭真实切换 + 影子对比 + 人工接手上下文。"""
    mod = MODULES[mod_key]
    task = mod["task06"]
    errors: list[str] = []
    drill = _evidence(root, task, "gate-drill")
    shadow = _evidence(root, task, "shadow-compare")
    gate = _evidence(root, task, "gate-state")
    scenarios = drill.get("scenarios") or []
    by_name = {s.get("scenario"): s for s in scenarios}
    gov = gate.get("governance") or {}
    sh = shadow.get("shadow") or {}
    handoff = drill.get("handoff") or {}
    goal = (root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/impl/"
                    "ActionGatewayActionService.java")
    gateway_text = goal.read_text(encoding="utf-8") if goal.is_file() else ""
    service = (root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/impl/"
                      "OaAiNativeGovernanceService.java")
    service_text = service.read_text(encoding="utf-8") if service.is_file() else ""
    cfg_path = root / "flowengine-server/src/main/resources/application-dev.yml"
    cfg = cfg_path.read_text(encoding="utf-8").replace("\r\n", "\n") if cfg_path.is_file() else ""
    web = root.parent / "ddsoft-oa-web"
    fe = _load(web / "docs/ai-native/evidence/oa-modules" / f"{mod_key}.json") or {}
    fe_names = {str(r.get("name")): bool(r.get("pass")) for r in (fe.get("results") or [])}
    required_fe = ("失败回退跳转经典路由", "人工接手跳转经典页面",
                   "失败转人工携带上下文与经典路由", "人工接手携带上下文回经典页面")
    allowed = gov.get("allowedActions") or []
    disabled_actions = set(gov.get("disabledActions") or [])
    checks: list[tuple[bool, str]] = [
        (drill.get("status") == "passed" and len(scenarios) == 5
         and all(n in by_name for n in _SCENARIO_CHECKS)
         and all(by_name[n].get("passed") for n in _SCENARIO_CHECKS),
         f"{task} G0/G1/G2/灰度/一键关闭演练未全部通过"),
        (drill.get("rolledBackWithinWindow") is True
         and int(drill.get("rollbackWindowSeconds") or 0) <= 300
         and float(drill.get("drillDurationSeconds") or 0) < 300,
         f"{task} 5 分钟回退窗口未满足（duration={drill.get('drillDurationSeconds')}）"),
        (shadow.get("status") == "passed" and shadow.get("consistent") is True
         and sh.get("consistent") is True and not (sh.get("diffs") or [])
         and bool(sh.get("cleanup")) and all(sh.get("cleanup", {}).values()),
         f"{task} 影子对比不一致或测试数据未清理（diffs={sh.get('diffs')}）"),
        (gate.get("status") == "passed" and gov.get("enabled") is True and gov.get("stage") == "G2"
         and disabled_actions == EXPECTED_DISABLED
         and all(a in allowed for a in mod["writeActions"])
         and not any(a in allowed for a in EXPECTED_DISABLED),
         f"{task} 当前门控状态不符合预期（stage={gov.get('stage')} closed={sorted(disabled_actions)}）"),
        (gov.get("runtimeOverride") is False
         and (gov.get("fallbackClassicRoutes") or {}).get(mod_key) == mod["classicRoute"]
         and gov.get("carryContextOnHandoff") is True,
         f"{task} 治理默认状态或经典回退路由缺失"),
        (handoff.get("carryContextOnHandoff") is True
         and handoff.get("fallbackClassicRouteInGovernance") == mod["classicRoute"]
         and {"ACTION_AI_STAGE_BLOCKED", "ACTION_AI_GRAY_BLOCKED", "ACTION_AI_DISABLED"}
         <= set(handoff.get("denyCodesObserved") or []),
         f"{task} 失败转人工上下文/拒绝码证据不完整"),
        ("oa:\n  ai-native:" in cfg and "OA_AI_NATIVE_ENABLED" in cfg
         and "OA_AI_NATIVE_STAGE" in cfg and "disabled-actions:" in cfg,
         f"{task} application-dev.yml 缺少 oa.ai-native 分级开关配置"),
        ((root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/impl/"
                  "OaAiNativeGovernanceProperties.java").is_file()
         and ((root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/controller/system/"
                       "OaAiNativeGovernanceController.java").is_file())
         and "oaAiNativeGovernance.check(" in gateway_text,
         f"{task} 缺少治理实现或网关未接入"),
        (all(code in service_text for code in (
            "ACTION_AI_DISABLED", "ACTION_AI_ACTION_DISABLED", "ACTION_AI_GRAY_BLOCKED", "ACTION_AI_STAGE_BLOCKED")),
         f"{task} 治理服务拒绝码实现不完整"),
        (fe.get("status") == "passed"
         and all(fe_names.get(name) is True for name in required_fe),
         f"{task} 前端失败转人工携带上下文 E2E 证据缺失或未通过"),
        (any(c.get("name") == "G2_under_gate_action_closed"
             for c in ((by_name.get("G2") or {}).get("checks") or []))
         if mod_key in ("calendar", "filemanager", "infoportal", "okr") else True,
         f"{task} 未验证未过门写动作保持关闭态"),
        (any(c.get("name") == "G2_agent_forbidden_kept"
             for c in ((by_name.get("G2") or {}).get("checks") or []))
         if mod_key in ("filemanager", "okr") else True,
         f"{task} 未验证 L4/agent_allowed=false 的 Agent 禁止规则保留"),
        (any(c.get("name") == "G2_l1_write_direct" and c.get("passed") is True
             for c in ((by_name.get("G2") or {}).get("checks") or []))
         if mod_key == "filemanager" else True,
         f"{task} 未验证 file.folder.create（L1/无需确认）直接执行路径"),
    ]
    for sc_name, required in _SCENARIO_CHECKS.items():
        names = {str(c.get("name")) for c in ((by_name.get(sc_name) or {}).get("checks") or [])}
        checks.append((required <= names, f"{task} {sc_name} 场景缺少检查项: {sorted(required - names)}"))
    for cond, msg in checks:
        if not cond:
            errors.append(msg)
    return _checks(errors, checks, f"{mod['feature']} 写入分级开放与兜底演练校验通过")


def _make(verifier, mod_key):
    return lambda root: verifier(root, mod_key)


def verify_calendar_03(root: Path) -> tuple[bool, str]:
    return _verify_03(root, "calendar")


def verify_calendar_04(root: Path) -> tuple[bool, str]:
    return _verify_04(root, "calendar")


def verify_calendar_05(root: Path) -> tuple[bool, str]:
    return _verify_05(root, "calendar")


def verify_helpdocs_03(root: Path) -> tuple[bool, str]:
    return _verify_03(root, "helpdocs")


def verify_helpdocs_04(root: Path) -> tuple[bool, str]:
    return _verify_04(root, "helpdocs")


def verify_helpdocs_05(root: Path) -> tuple[bool, str]:
    return _verify_05(root, "helpdocs")


def verify_filemanager_03(root: Path) -> tuple[bool, str]:
    return _verify_03(root, "filemanager")


def verify_filemanager_04(root: Path) -> tuple[bool, str]:
    return _verify_04(root, "filemanager")


def verify_filemanager_05(root: Path) -> tuple[bool, str]:
    return _verify_05(root, "filemanager")


def verify_infoportal_03(root: Path) -> tuple[bool, str]:
    return _verify_03(root, "infoportal")


def verify_infoportal_04(root: Path) -> tuple[bool, str]:
    return _verify_04(root, "infoportal")


def verify_infoportal_05(root: Path) -> tuple[bool, str]:
    return _verify_05(root, "infoportal")


def verify_dataquery_03(root: Path) -> tuple[bool, str]:
    return _verify_03(root, "dataquery")


def verify_dataquery_04(root: Path) -> tuple[bool, str]:
    return _verify_04(root, "dataquery")


def verify_dataquery_05(root: Path) -> tuple[bool, str]:
    return _verify_05(root, "dataquery")


def verify_okr_03(root: Path) -> tuple[bool, str]:
    return _verify_03(root, "okr")


def verify_okr_04(root: Path) -> tuple[bool, str]:
    return _verify_04(root, "okr")


def verify_okr_05(root: Path) -> tuple[bool, str]:
    return _verify_05(root, "okr")


def verify_calendar_06(root: Path) -> tuple[bool, str]:
    return _verify_06(root, "calendar")


def verify_helpdocs_06(root: Path) -> tuple[bool, str]:
    return _verify_06(root, "helpdocs")


def verify_filemanager_06(root: Path) -> tuple[bool, str]:
    return _verify_06(root, "filemanager")


def verify_infoportal_06(root: Path) -> tuple[bool, str]:
    return _verify_06(root, "infoportal")


def verify_dataquery_06(root: Path) -> tuple[bool, str]:
    return _verify_06(root, "dataquery")


def verify_okr_06(root: Path) -> tuple[bool, str]:
    return _verify_06(root, "okr")


TASK_PROFILES = {
    "D2-04-03": [("calendar-backend-onboarding", verify_calendar_03)],
    "D2-04-04": [("calendar-frontend-projection", verify_calendar_04)],
    "D2-04-05": [("calendar-eval-sec-perf", verify_calendar_05)],
    "D2-04-06": [("calendar-gate-drill", verify_calendar_06)],
    "D2-07-03": [("helpdocs-backend-onboarding", verify_helpdocs_03)],
    "D2-07-04": [("helpdocs-frontend-projection", verify_helpdocs_04)],
    "D2-07-05": [("helpdocs-eval-sec-perf", verify_helpdocs_05)],
    "D2-07-06": [("helpdocs-gate-drill", verify_helpdocs_06)],
    "D2-08-03": [("filemanager-backend-onboarding", verify_filemanager_03)],
    "D2-08-04": [("filemanager-frontend-projection", verify_filemanager_04)],
    "D2-08-05": [("filemanager-eval-sec-perf", verify_filemanager_05)],
    "D2-08-06": [("filemanager-gate-drill", verify_filemanager_06)],
    "D2-09-03": [("infoportal-backend-onboarding", verify_infoportal_03)],
    "D2-09-04": [("infoportal-frontend-projection", verify_infoportal_04)],
    "D2-09-05": [("infoportal-eval-sec-perf", verify_infoportal_05)],
    "D2-09-06": [("infoportal-gate-drill", verify_infoportal_06)],
    "D3-07-03": [("dataquery-backend-onboarding", verify_dataquery_03)],
    "D3-07-04": [("dataquery-frontend-projection", verify_dataquery_04)],
    "D3-07-05": [("dataquery-eval-sec-perf", verify_dataquery_05)],
    "D3-07-06": [("dataquery-gate-drill", verify_dataquery_06)],
    "D5-03-04": [("okr-backend-onboarding", verify_okr_03)],
    "D5-03-05": [("okr-frontend-projection", verify_okr_04)],
    "D5-03-06": [("okr-eval-sec-perf", verify_okr_05)],
    "D5-03-07": [("okr-gate-drill", verify_okr_06)],
}
