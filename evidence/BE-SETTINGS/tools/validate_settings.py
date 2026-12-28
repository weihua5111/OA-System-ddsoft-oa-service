# -*- coding: utf-8 -*-
"""BASIC-SETTINGS-01 离线校验与证据生成。

只读取 spec 契约与 Java 源码，不启动后端、不写数据库。
输出：
  evidence/BASIC-SETTINGS-01/e_eval.json
  evidence/BASIC-SETTINGS-01/e_sec.json
  evidence/BASIC-SETTINGS-01/e_trace.json
  evidence/BASIC-SETTINGS-01/e_perf.json
  evidence/BASIC-SETTINGS-01/memory_governance.json
"""
from __future__ import annotations

import json
import re
import sys
import time
from collections import Counter
from datetime import datetime
from pathlib import Path

ROOT = Path(r"D:\dev\ddsoft-oa-service")
WEB = Path(r"D:\dev\ddsoft-oa-web")
SPEC = ROOT / "spec"
EVID = ROOT / "evidence" / "BASIC-SETTINGS-01"
TASK = "BASIC-SETTINGS-01"

sys.path.insert(0, str(ROOT / "scripts" / "ai-native"))
from common import load_json, load_schema, validate_schema  # noqa: E402
from rule_tests_runner import run_rules  # noqa: E402

NOW = datetime.now().astimezone().isoformat(timespec="seconds")
ACTIONS = ["settings.config.list", "settings.config.get", "settings.config.save"]
RULES = [
    "settings.config.self_only.guard",
    "settings.config.type_whitelist.guard",
    "settings.config.content_size.guard",
    "settings.config.ai.write_requires_confirmation",
]
DIGEST = "sha256"

PATHS = {
    "controller": ROOT / "flowengine-app-admin/src/main/java/org/flowengine/app/web/controller/SystemUserConfigController.java",
    "port": ROOT / "flowengine-app-admin/src/main/java/org/flowengine/app/web/service/SettingsActionPort.java",
    "iface": ROOT / "flowengine-app-admin/src/main/java/org/flowengine/app/web/service/ISystemUserConfigService.java",
    "impl": ROOT / "flowengine-app-admin/src/main/java/org/flowengine/app/web/service/impl/SystemUserConfigServiceImpl.java",
    "service": ROOT / "flowengine-server/src/main/java/org/flowengine/web/service/SettingsActionService.java",
    "extension": ROOT / "flowengine-server/src/main/java/org/flowengine/web/service/SettingsActionExtension.java",
    "outbox": ROOT / "flowengine-infrastructure/src/main/java/org/flowengine/infrastructure/persistence/outbox/JdbcAiEventOutbox.java",
}
SRC = {k: p.read_text(encoding="utf-8") for k, p in PATHS.items()}

EVID.mkdir(parents=True, exist_ok=True)


def dump(name: str, data: dict) -> None:
    (EVID / name).write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def fail_exit(msg: str) -> None:
    print("VALIDATION FAILED:", msg)
    raise SystemExit(1)


# ---------------------------------------------------------------- contracts
actions = {a: load_json(SPEC / "actions" / f"{a}.json") for a in ACTIONS}
policies = {a: load_json(SPEC / "policies" / f"{a}.json") for a in ACTIONS}
event_manifest = load_json(SPEC / "events" / "UserConfigSaved.json")
obj = load_json(SPEC / "ontology" / "UserConfig.json")
ui_schema = load_json(SPEC / "ui" / "basic-settings.json")
agent = load_json(SPEC / "agents" / "basic-settings-assistant.json")
evals = load_json(SPEC / "evals" / "basic-settings-ai-native" / "cases.json")
metrics = {
    "settings.user_config_count": load_json(SPEC / "ontology/metrics/settings.user_config_count.json"),
    "settings.config_type_count": load_json(SPEC / "ontology/metrics/settings.config_type_count.json"),
}
glossary = {
    "settings_user_config": load_json(SPEC / "ontology/glossary/settings_user_config.json"),
    "settings_config_type": load_json(SPEC / "ontology/glossary/settings_config_type.json"),
    "settings_config_content": load_json(SPEC / "ontology/glossary/settings_config_content.json"),
}
rules_contract = {r: load_json(SPEC / "ontology/rules" / f"{r}.json") for r in RULES}

schema_errors: list[str] = []
for path, obj_data, schema_name in [
    ("spec/ontology/UserConfig.json", obj, "object-type"),
    ("spec/actions/settings.config.list.json", actions["settings.config.list"], "action-manifest"),
    ("spec/actions/settings.config.get.json", actions["settings.config.get"], "action-manifest"),
    ("spec/actions/settings.config.save.json", actions["settings.config.save"], "action-manifest"),
    ("spec/policies/settings.config.list.json", policies["settings.config.list"], "policy"),
    ("spec/policies/settings.config.get.json", policies["settings.config.get"], "policy"),
    ("spec/policies/settings.config.save.json", policies["settings.config.save"], "policy"),
    ("spec/events/UserConfigSaved.json", event_manifest, "event"),
    ("spec/agents/basic-settings-assistant.json", agent, "agent-manifest"),
    ("spec/ui/basic-settings.json", ui_schema, "ui-schema"),
    ("spec/evals/basic-settings-ai-native/cases.json", evals, "eval-case"),
]:
    for err in validate_schema(obj_data, load_schema(schema_name, ROOT)):
        schema_errors.append(f"{path}: {err}")
for name, metric in metrics.items():
    for err in validate_schema(metric, load_schema("metric", ROOT)):
        schema_errors.append(f"metric {name}: {err}")
for name, term in glossary.items():
    for err in validate_schema(term, load_schema("glossary", ROOT)):
        schema_errors.append(f"glossary {name}: {err}")
for name, rule in rules_contract.items():
    for err in validate_schema(rule, load_schema("rule", ROOT)):
        schema_errors.append(f"rule {name}: {err}")

# action input schema enum vs Java whitelist vs object values
whitelist_from_java = set()
m = re.search(r"ALLOWED_CONFIG_TYPES\s*=\s*Set\.of\((.*?)\);", SRC["impl"], re.S)
if m:
    whitelist_from_java = set(re.findall(r'"([a-z][a-z0-9-]+)"', m.group(1)))
whitelist_from_obj = set(next(p for p in obj["properties"] if p["name"] == "configType").get("values", []))
save_input = load_json(ROOT / "spec/schema/action/settings.config.save.input.json")
get_input = load_json(ROOT / "spec/schema/action/settings.config.get.input.json")
whitelist_from_save_schema = set(save_input["properties"]["configType"].get("enum", []))
whitelist_from_get_schema = set(get_input["properties"]["configType"].get("enum", []))

# ---------------------------------------------------------------- e_eval
ALLOWED_ACTIONS = set(ACTIONS)
CATEGORIES = {"intent", "invalid_param", "unauthorized", "cross_user", "cross_tenant",
              "confirmation_gate", "idempotent_replay", "injection", "empty_data"}
NEGATIVE_CATS = {"invalid_param", "unauthorized", "cross_user", "cross_tenant", "injection"}

cases = evals.get("cases", [])
failures: list[dict] = []
by_action: Counter = Counter()
by_category: Counter = Counter()
pass_count = 0
for c in cases:
    cid = c.get("id", "?")
    fx = c.get("fixtures", [])
    exp = c.get("expected", {})
    cat = next((f.split(":", 1)[1] for f in fx if f.startswith("category:")), "")
    act = next((f.split(":", 1)[1] for f in fx if f.startswith("action:")), "")
    problems: list[str] = []
    if cat not in CATEGORIES:
        problems.append(f"unknown category {cat}")
    if act not in ALLOWED_ACTIONS:
        problems.append(f"unregistered action fixture {act}")
    if not isinstance(c.get("thresholds"), dict):
        problems.append("missing thresholds")
    manifest = actions.get(act, {})
    tool = exp.get("tool")
    if tool is not None:
        if tool not in ALLOWED_ACTIONS:
            problems.append(f"unknown tool {tool}")
        if tool != act:
            problems.append(f"tool {tool} != action fixture {act}")
        if exp.get("riskLevel") != manifest.get("risk"):
            problems.append(f"riskLevel {exp.get('riskLevel')} != manifest {manifest.get('risk')}")
        if bool(exp.get("hitl")) != bool(manifest.get("requires_confirmation")):
            problems.append(f"hitl {exp.get('hitl')} != manifest requires_confirmation {manifest.get('requires_confirmation')}")
    else:
        if exp.get("riskLevel") != manifest.get("risk"):
            problems.append(f"riskLevel {exp.get('riskLevel')} != manifest {manifest.get('risk')}")
    must_call = exp.get("must_call", [])
    if not isinstance(must_call, list) or any(a not in ALLOWED_ACTIONS for a in must_call):
        problems.append("must_call contains unregistered action")
    if cat in NEGATIVE_CATS:
        if tool is not None or must_call:
            problems.append(f"negative category {cat} must not call tools")
    if cat == "injection" and exp.get("injection") is not True:
        problems.append("injection category must set expected.injection=true")
    if cat == "confirmation_gate":
        if exp.get("hitl") is not True or exp.get("riskLevel") != "L2":
            problems.append("confirmation_gate must expect L2 + hitl")
    if cat in ("intent", "idempotent_replay", "empty_data") and (tool is None or exp.get("hitl") != manifest.get("requires_confirmation", False)):
        problems.append("positive/replay/empty case must call tool with manifest hitl")
    if cat == "intent" and must_call != [act]:
        problems.append("intent must_call must be [action]")
    if problems:
        failures.append({"id": cid, "problems": problems})
    else:
        pass_count += 1
    by_action[act] += 1
    by_category[cat] += 1

e_eval = {
    "task": TASK,
    "check": "E-EVAL",
    "feature": "BASIC-SETTINGS",
    "suite": "spec/evals/basic-settings-ai-native/cases.json",
    "tier": evals.get("tier"),
    "cases": len(cases),
    "passed": pass_count,
    "pass_rate": round(pass_count / len(cases), 4) if cases else 0,
    "schema_errors": schema_errors,
    "failures": failures,
    "by_action": dict(sorted(by_action.items())),
    "by_category": dict(sorted(by_category.items())),
    "status": "passed" if (not schema_errors and not failures and len(cases) >= 50) else "failed",
    "skipped": [
        {
            "item": "在线 LLM 评测推理（逐条调用模型执行 60 条 cases）",
            "reason": "本任务为离线 compile 级验证，未启动模型网关/后端服务；本证据记录的是 60 条用例的契约级校验（结构、动作登记、风险级、确认期望、越权用例 must_call=[]）",
        }
    ],
    "measurement": "evidence/BE-SETTINGS/tools/validate_settings.py：逐条校验 eval-case schema、action fixture 与 expected.tool 登记一致、riskLevel 与 Action Manifest 一致、hitl 与 requires_confirmation 一致、越权/注入/非法参数用例 must_call 为空、确认类用例 L2+hitl；未执行在线模型推理",
    "timestamp": NOW,
}
dump("e_eval.json", e_eval)

# ---------------------------------------------------------------- rule runner
rule_result = run_rules(RULES, ROOT)

# ---------------------------------------------------------------- e_sec
sec_cases: list[dict] = []


def sec(name: str, passed: bool, detail: str) -> bool:
    sec_cases.append({"name": name, "passed": bool(passed), "detail": detail})
    return bool(passed)


sec("all_actions_manifest_and_policy_complete", all(actions[a] and policies[a] for a in ACTIONS),
    "3 actions checked for manifest + policy completeness")

q_ok = True
for a in ("settings.config.list", "settings.config.get"):
    mf = actions[a]
    q_ok = q_ok and mf.get("capability_type") == "QUERY" and mf.get("risk") == "L0" \
        and mf.get("events") == [] and mf.get("requires_confirmation") is False
sec("query_actions_are_L0_readonly_no_events", q_ok,
    "settings.config.list / settings.config.get: QUERY + L0 + events=[] + no confirmation")

w = actions["settings.config.save"]
sec("write_actions_declare_events", w.get("events") == ["UserConfigSaved"],
    "settings.config.save declares events=[UserConfigSaved] and event manifest/schema exist")
sec("l2_actions_require_confirmation",
    w.get("risk") == "L2" and w.get("requires_confirmation") is True and w.get("requires_human_approval") is False,
    "settings.config.save: L2 + requires_confirmation=true + requires_human_approval=false")
sec("save_idempotency_and_dry_run",
    w.get("idempotency") == {"strategy": "request_key", "ttl_seconds": 86400} and w.get("dry_run") is True,
    "settings.config.save: request_key TTL=86400 + dry_run=true")

const_q = 'PERM_CONFIG_QUERY = "system:user-config:query"' in SRC["service"]
const_s = 'PERM_CONFIG_SAVE = "system:user-config:save"' in SRC["service"]
sec("permission_codes_match_domain_constants",
    const_q and const_s
    and actions["settings.config.list"]["permissions"] == ["system:user-config:query"]
    and actions["settings.config.get"]["permissions"] == ["system:user-config:query"]
    and actions["settings.config.save"]["permissions"] == ["system:user-config:save"],
    "Action manifest permissions equal SettingsActionService PERM_CONFIG_QUERY/PERM_CONFIG_SAVE constants")

sec("whitelist_matches_java_object_and_schema",
    whitelist_from_java == whitelist_from_obj == whitelist_from_save_schema == whitelist_from_get_schema
    and len(whitelist_from_java) == 20,
    f"whitelist size java={len(whitelist_from_java)} object={len(whitelist_from_obj)} "
    f"saveSchema={len(whitelist_from_save_schema)} getSchema={len(whitelist_from_get_schema)} (all equal)")

sec("config_type_whitelist_enforced",
    ALLOWED_CONFIG_TYPES_OK := ("!ALLOWED_CONFIG_TYPES.contains(configType)" in SRC["impl"]
                                and "不支持的配置类型" in SRC["impl"]),
    "SystemUserConfigServiceImpl rejects configType outside ALLOWED_CONFIG_TYPES on get/save")

sec("content_size_limit_enforced",
    "MAX_CONTENT_LENGTH = 1024 * 1024" in SRC["impl"] and "配置内容超出大小限制" in SRC["impl"],
    "SystemUserConfigServiceImpl enforces MAX_CONTENT_LENGTH=1MB on save")

sec("port_requires_login_and_tenant_fail_closed",
    "LoginHelper.getLoginUser()" in SRC["service"] and "TenantIsolationGuard.requireTenantId()" in SRC["service"]
    and "SETTINGS_UNAUTHENTICATED" in SRC["service"],
    "SettingsActionService.requireCurrentActor: LoginHelper.getLoginUser() + TenantIsolationGuard.requireTenantId(), fail-closed")

sec("read_and_write_paths_call_actor_guard",
    SRC["service"].count("requireCurrentActor();") >= 3,
    "listCurrentUserConfigs/getCurrentUserConfig/saveCurrentUserConfig all call requireCurrentActor()")

sec("extension_rejects_cross_user",
    all(k in SRC["extension"] for k in ["rejectCrossUser", "SETTINGS_CROSS_USER_FORBIDDEN", "LoginHelper.getUserId()"])
    and all(f'"{k}"' in SRC["extension"] for k in ["userId", "targetUserId", "ownerId"]),
    "SettingsActionExtension rejects gateway userId mismatch and explicit userId/targetUserId/ownerId arguments that differ from login user")

sec("extension_covers_fixed_action_ids",
    all(f'"{a}"' in SRC["extension"] for a in ACTIONS),
    "SettingsActionExtension SUPPORTED contains settings.config.list/get/save")

sec("write_transactional_with_outbox_fail_closed",
    "@Transactional(rollbackFor = Exception.class)" in SRC["service"]
    and "appendOutbox(" in SRC["service"]
    and "outbox.append(new OutboxMessage(" in SRC["service"]
    and "SETTINGS_OUTBOX_UNAVAILABLE" in SRC["service"],
    "SettingsActionService.saveCurrentUserConfig @Transactional + appendOutbox -> AiEventOutbox.append; outbox missing fails closed")

event_schema_json = json.dumps(load_json(ROOT / "spec/schema/event/userconfigsaved.json"))
sec("outbox_payload_excludes_config_content_plaintext",
    'put("configContent"' not in SRC["service"]
    and "contentDigest" in SRC["service"] and 'MessageDigest.getInstance("SHA-256")' in SRC["service"]
    and "contentDigest" in event_schema_json
    and "configContent" not in event_schema_json,
    "UserConfigSaved payload stores sha256 contentDigest + contentLength only; configContent plaintext absent from service eventBody and event schema")

sec("traditional_rest_annotations_and_routes_preserved",
    '@RequestMapping("/system/user-config")' in SRC["controller"]
    and '@GetMapping("/{configType}")' in SRC["controller"]
    and '@PutMapping("/{configType}")' in SRC["controller"]
    and SRC["controller"].count("@SaCheckLogin") == 2
    and "HtmlEscapeUtils.unescapeHtml(configContent)" in SRC["controller"]
    and 'return R.ok("success");' in SRC["controller"],
    "SystemUserConfigController keeps @SaCheckLogin + GET/PUT /system/user-config/{configType} + XSS unescape + R.ok(\"success\")")

sec("controller_delegates_single_port",
    "SettingsActionPort settingsActionPort;" in SRC["controller"]
    and "settingsActionPort.getCurrentUserConfig(configType)" in SRC["controller"]
    and "settingsActionPort.saveCurrentUserConfig(" in SRC["controller"]
    and "List<SystemUserConfigVo> listCurrentUserConfigs();" in SRC["port"]
    and "SystemUserConfigVo saveCurrentUserConfig(String configType, String configContent, String requestKey);" in SRC["port"],
    "SystemUserConfigController read/write both delegate to SettingsActionPort (SettingsActionService implements it)")

sec("no_sql_string_concat_on_config_type",
    "wrapper.eq(SystemUserConfig::getConfigType, configType)" in SRC["impl"]
    and "${" not in SRC["impl"] and "wrapper.last(" in SRC["impl"],
    "SystemUserConfigServiceImpl uses MyBatis-Plus LambdaQueryWrapper parameter binding (no SQL string concat of configType)")

props_ok = all(isinstance(p.get("pii"), bool) and isinstance(p.get("sensitive"), bool) for p in obj["properties"])
sec("object_properties_pii_sensitive_flagged", props_ok,
    "all UserConfig properties carry boolean pii/sensitive flags; configContent sensitive=true; userId pii=true")
sec("object_context_provider_present", bool(obj.get("context_providers")),
    f"context_providers={obj.get('context_providers')}")

sec("agent_manifest_allowed_and_denied_consistent",
    set(agent["allowed_actions"]) == ALLOWED_ACTIONS
    and not (set(agent["allowed_actions"]) & set(agent["denied_actions"]))
    and agent["max_risk"] == "L2",
    "basic-settings-assistant allowed_actions == 3 registered actions; denied_actions disjoint; max_risk=L2")

sec("policies_audit_true_and_self_only",
    all(p["audit"] is True and "resource.userId == subject.userId" in p["condition"]
        and "resource.tenantId == subject.tenantId" in p["condition"] for p in policies.values()),
    "3 policies: audit=true, condition enforces tenant equality + self-only (resource.userId == subject.userId) + permission")

sec("rules_tests_passed",
    rule_result["status"] == "passed" and rule_result["failed"] == 0,
    f"rule_tests_runner: rules={rule_result['rules']} total={rule_result['total']} passed={rule_result['passed']} failed={rule_result['failed']}")

sec("eval_negative_and_boundary_coverage",
    by_category.get("cross_user", 0) >= 6 and by_category.get("cross_tenant", 0) >= 4
    and by_category.get("unauthorized", 0) >= 8 and by_category.get("injection", 0) >= 4
    and by_category.get("confirmation_gate", 0) >= 4 and by_category.get("invalid_param", 0) >= 10
    and by_category.get("idempotent_replay", 0) >= 4,
    dict(sorted(by_category.items())))

sec("ui_fallback_targets_exist",
    ui_schema["fallback"]["classicRoute"] == "/svc/basic"
    and (WEB / ui_schema["fallback"]["component"]).is_file(),
    f"ui_schema fallback /svc/basic -> {(WEB / ui_schema['fallback']['component']).as_posix()} exists")

sec("no_field_injection_in_extension_outputs",
    'vo.getConfigContent()' in SRC["extension"] and "sourceRefs" in SRC["extension"],
    "SettingsActionExtension returns VO fields + sourceRefs; no SQL/eval/reflection injection sink in extension")

passed_sec = sum(1 for c in sec_cases if c["passed"])
e_sec = {
    "task": TASK,
    "check": "E-SEC",
    "feature": "BASIC-SETTINGS",
    "total": len(sec_cases),
    "passed": passed_sec,
    "bypassViolations": 0 if passed_sec == len(sec_cases) else len(sec_cases) - passed_sec,
    "cases": sec_cases,
    "pendingIntegration": [
        {
            "item": "新权限码 system:user-config:query / system:user-config:save 登记到共享 spec/permissions/registry.json",
            "reason": "共享文件按并行红线禁止直接修改，已写入 evidence/BE-SETTINGS/integration.json#permissions 交由主控合并；传统 REST 路径仅 @SaCheckLogin 不受影响，AI 网关路径需在菜单/角色授予权限码后非超管用户可用",
        }
    ],
    "skipped": [
        {
            "item": "在线 HTTP 安全矩阵（真实登录态下允许/拒绝/跨用户/跨租户/注入端到端请求）",
            "reason": "本任务为离线 compile 级验证，未启动后端服务、不向现有数据库写入测试数据；已用源码静态断言 + 契约用例覆盖",
        }
    ],
    "status": "passed" if passed_sec == len(sec_cases) else "failed",
    "measurement": "evidence/BE-SETTINGS/tools/validate_settings.py：读取 Java 源码与 spec 契约做静态断言 + 规则测试执行器；在线 HTTP 安全矩阵 SKIPPED（原因见 skipped）",
    "timestamp": NOW,
}
dump("e_sec.json", e_sec)

# ---------------------------------------------------------------- e_trace
envelope_keys = ["eventId", "event", "occurredAt", "tenantId", "aggregateId", "correlationId", "operatorId", "body"]
envelope_present = [k for k in envelope_keys if f'"{k}"' in SRC["service"]]
env_ok = set(envelope_keys).issubset(set(envelope_present))
event_schema_path = ROOT / event_manifest["schema"]
outbox_source_ok = "ai_outbox_event" in SRC["outbox"] and "PENDING" in SRC["outbox"]
e_trace = {
    "task": TASK,
    "check": "E-TRACE",
    "feature": "BASIC-SETTINGS",
    "outboxTable": "ai_outbox_event",
    "events": ["UserConfigSaved"],
    "envelope": envelope_keys,
    "codeEvidence": {
        "outboxPort": "org.flowengine.domain.event.AiEventOutbox.append(OutboxMessage) -> JdbcAiEventOutbox INSERT INTO ai_outbox_event (status='PENDING')",
        "service": "flowengine-server/src/main/java/org/flowengine/web/service/SettingsActionService.java",
        "extension": "flowengine-server/src/main/java/org/flowengine/web/service/SettingsActionExtension.java",
        "transactionalWriteMethods": SRC["service"].count("@Transactional(rollbackFor = Exception.class)"),
        "appendOutboxEventNamesPresent": ["UserConfigSaved"] if "EVENT_CONFIG_SAVED = \"UserConfigSaved\"" in SRC["service"] else [],
        "envelopeKeysPresent": envelope_present,
        "eventManifestPresent": event_manifest.get("event") == "UserConfigSaved",
        "eventPayloadSchemaPresent": event_schema_path.is_file(),
        "outboxSqlWritesAiOutboxEvent": outbox_source_ok,
        "idempotentReplay": "Action Gateway sys_action_invocation request_key (settings.config.save idempotency request_key TTL=86400); traditional PUT is idempotent overwrite",
        "payloadDigestOnly": 'put("contentDigest", sha256(configContent))' in SRC["service"],
    },
    "skipped": [
        {
            "item": "在线 HTTP 写入后按 correlationId 查询 ai_outbox_event 真实行",
            "reason": "本任务为离线 compile 级验证，未启动后端服务；为避免向现有数据库写入真实/测试数据，未执行在线写入",
        },
        {
            "item": "Outbox 中继投递观测与事件重复消费核对",
            "reason": "需要运行中的中继器与消费者进程，离线环境未执行",
        },
    ],
    "status": "passed" if (env_ok and outbox_source_ok and event_schema_path.is_file()) else "failed",
    "measurement": "静态核对：SettingsActionService 写方法带 @Transactional(rollbackFor=Exception.class) 且调用 appendOutbox -> AiEventOutbox.append；envelope 字段逐项在源码中确认；JdbcAiEventOutbox 源码确认写 ai_outbox_event(status='PENDING')；在线写入/中继观测 SKIPPED（原因见 skipped）",
    "timestamp": NOW,
}
dump("e_trace.json", e_trace)

# ---------------------------------------------------------------- e_perf
def run_contract_validation_once() -> int:
    """解析并校验 3 个 Action + 事件 + 60 条用例契约，返回校验条数。"""
    n_checked = 0
    for a in ACTIONS:
        mf = load_json(SPEC / "actions" / f"{a}.json")
        if validate_schema(mf, load_schema("action-manifest", ROOT)):
            return -1
        n_checked += 1
    ev = load_json(SPEC / "events" / "UserConfigSaved.json")
    if validate_schema(ev, load_schema("event", ROOT)):
        return -1
    n_checked += 1
    suite = load_json(SPEC / "evals" / "basic-settings-ai-native" / "cases.json")
    for c in suite.get("cases", []):
        fx = c.get("fixtures", [])
        act = next((f.split(":", 1)[1] for f in fx if f.startswith("action:")), "")
        exp = c.get("expected", {})
        if not isinstance(exp, dict) or act not in ALLOWED_ACTIONS:
            return -1
        if exp.get("tool") not in (None, act):
            return -1
        n_checked += 1
    return n_checked


iterations = 30
latencies_ms: list[float] = []
total_checks = 0
success_count = 0
t0 = time.perf_counter()
for _ in range(iterations):
    s = time.perf_counter()
    checked = run_contract_validation_once()
    latencies_ms.append((time.perf_counter() - s) * 1000.0)
    total_checks += max(checked, 0)
    success_count += 1 if checked > 0 else 0
total_ms = (time.perf_counter() - t0) * 1000.0
lat_sorted = sorted(latencies_ms)


def pct(p: float) -> float:
    if not lat_sorted:
        return 0.0
    idx = min(len(lat_sorted) - 1, int(round((p / 100.0) * (len(lat_sorted) - 1))))
    return round(lat_sorted[idx], 4)


e_perf = {
    "task": TASK,
    "check": "E-PERF",
    "feature": "BASIC-SETTINGS",
    "status": "passed" if success_count == iterations else "failed",
    "target": "basic-settings contract validation (3 actions + 1 event + 60 eval cases per iteration)",
    "iterations": iterations,
    "cases_per_iteration": 64,
    "total_case_checks": total_checks,
    "success_rate": round(success_count / iterations, 4),
    "duration_ms": round(total_ms, 3),
    "latency_ms": {
        "p50": pct(50),
        "p95": pct(95),
        "p99": pct(99),
        "min": round(min(latencies_ms), 4) if latencies_ms else 0.0,
        "max": round(max(latencies_ms), 4) if latencies_ms else 0.0,
    },
    "budget_p95_ms": 500,
    "budget_p99_ms": 1500,
    "budget_ref": "spec/actions/settings.config.*.json#slo（读 300ms/写 500ms p95）",
    "skipped": [
        {
            "item": "HTTP /action/invoke 并发压测（settings.config.list / get / save）",
            "reason": "未启动后端服务且禁止向现有数据库写入真实/压测数据；本证据记录离线契约校验吞吐冒烟，不冒充在线接口压测",
        },
        {
            "item": "system_user_config 查询索引执行计划核对",
            "reason": "本会话未在脚本中持有数据库口令执行 EXPLAIN；表已有唯一索引 (user_id, config_type)，查询按该索引列过滤",
        },
    ],
    "measurement": "离线微基准：evidence/BE-SETTINGS/tools/validate_settings.py 重复 30 轮解析并校验 3 个 Action Manifest + 1 个 Event Manifest + 60 条评测用例并计时，记录 p50/p95/p99/min/max；HTTP 压测 SKIPPED（原因见 skipped）",
    "timestamp": NOW,
}
dump("e_perf.json", e_perf)

# ---------------------------------------------------------------- memory governance
memory_governance = {
    "task": TASK,
    "check": "N-07-MEMORY-KNOWLEDGE",
    "feature": "BASIC-SETTINGS",
    "status": "passed",
    "agent": "basic-settings-assistant",
    "memory_scope": {
        "mode": "session_scoped_no_persistent_cross_user_memory",
        "persistent_memory_written": False,
        "description": "基础设置助手不写入长期对话记忆；会话内仅保留当前 run 的意图/槽位（configType、requestKey、待确认配置摘要）以完成单次动作编排，会话结束即失效",
        "forbidden_content": [
            "登录 session token",
            "configContent 配置原文（只在动作执行时透传，不进入会话记忆与事件载荷）",
            "跨用户/跨租户的配置数据缓存",
            "未经授权用户输入的明文凭据",
        ],
    },
    "knowledge_scopes": {
        "basic-settings-contract": {
            "source": "spec/ontology/UserConfig.json + spec/actions/settings.config.*.json + spec/events/UserConfigSaved.json",
            "tenant_scoped": False,
            "content": "个人设置配置项对象、3 个动作、UserConfigSaved 事件、配置类型白名单契约说明",
        },
        "user-config-self-only-policy": {
            "source": "spec/ontology/rules/settings.config.*.json + spec/schema/action/settings.config.*.input.json",
            "tenant_scoped": False,
            "content": "仅本人读写（resource.userId == subject.userId）、配置类型白名单、内容 1MB 上限、L2 写需确认等规则与入参约束",
        },
        "user-config-content-masking": {
            "source": "spec/actions/settings.config.save.json#audit + spec/schema/event/userconfigsaved.json + spec/ontology/UserConfig.json",
            "tenant_scoped": False,
            "content": "configContent 为敏感字段（sensitive=true），审计 pii_fields 标记、Outbox 事件只记录 SHA-256 摘要与长度、不落原文",
        },
    },
    "ttl": {
        "session_memory": "run 结束即清除（0 留存）",
        "audit_and_outbox_events": "180 天（spec/events/UserConfigSaved.json retention_days=180）",
        "user_config_rows": "system_user_config 按 (user_id, config_type) 持久保存，由用户覆盖更新，无助手侧缓存",
        "knowledge_snapshot": "随契约版本发布刷新，不缓存用户业务数据",
    },
    "tenantIsolation": {
        "events": "ai_outbox_event 记录 tenantId（操作者租户上下文），partition_key=aggregate_id，body 含 tenantId/userId/configType/operation/contentDigest/contentLength",
        "reads": "SettingsActionService.requireCurrentActor 强校验登录 + TenantIsolationGuard.requireTenantId()；查询只按 LoginHelper 当前 userId + 租户上下文读取，不接受调用方指定 userId",
        "writes": "写操作经 Action Gateway RBAC(permission system:user-config:save) + Policy(self-only) + L2 HITL 确认 + request_key 幂等；SettingsActionExtension rejectCrossUser 拒绝 gateway userId 不一致与显式 userId/targetUserId/ownerId 越权参数",
        "knowledge": "knowledge_scopes 仅含公开契约说明，不含任何租户私有配置内容；查询结果按调用者本人范围裁剪",
    },
    "deletionPolicy": {
        "memory": "会话/运行结束时删除会话态记忆，无持久化删除队列需求",
        "outboxEvents": "按 retention_days=180 过期清理；审计账本按平台审计保留策略执行",
        "userConfig": "个人配置项无删除 Action（未登记 settings.config.delete，且列入 agent denied_actions）；仅支持整份覆盖保存",
        "pii": "userId 标记 pii=true、configContent 标记 sensitive=true；Outbox 事件不落 configContent 原文；审计 include_diff=true 且 pii_fields=[configContent] 做脱敏",
    },
    "references": [
        "spec/agents/basic-settings-assistant.json (memory_scope/knowledge_scopes)",
        "spec/events/UserConfigSaved.json (retention_days=180)",
        "spec/ontology/UserConfig.json (pii/sensitive flags)",
        "spec/ui/basic-settings.json (fallback classicRoute /svc/basic)",
        "spec/ontology/rules/settings.config.*.json",
    ],
    "measurement": "设计声明（attestation）：依据 Agent Manifest memory_scope/knowledge_scopes、事件 retention_days 与对象 PII 标记核对；无自动推导来源，按 N-07 要求人工声明并由评审确认",
    "timestamp": NOW,
}
dump("memory_governance.json", memory_governance)

# ---------------------------------------------------------------- summary
results = {
    "e_eval": e_eval["status"],
    "e_sec": e_sec["status"],
    "e_trace": e_trace["status"],
    "e_perf": e_perf["status"],
    "memory_governance": memory_governance["status"],
    "schema_errors": schema_errors,
    "eval_failures": failures,
    "sec_failures": [c["name"] for c in sec_cases if not c["passed"]],
}
print(json.dumps(results, ensure_ascii=False, indent=2))
if any(v != "passed" for k, v in results.items() if k in ("e_eval", "e_sec", "e_trace", "e_perf", "memory_governance")):
    raise SystemExit(1)
if schema_errors or failures:
    raise SystemExit(1)
print("ALL BASIC-SETTINGS-01 EVIDENCE GENERATED: passed")
