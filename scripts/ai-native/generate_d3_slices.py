#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D3 剩余任务的声明式生成器（单一事实来源）。

每个任务 = 一张表 + 实体/Mapper + ActionPort/Service + Controller + JUnit + 契约 + verifier。
统一骨架由本脚本生成；每个任务的唯一核心不变量集中在 guardSave / guardAct 两段 Java 中。
"""
from __future__ import annotations

import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SYS = "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system"
TEST = "flowengine-modules/flowengine-system/src/test/java/org/flowengine/system/service/impl"


def w(rel: str, text: str) -> None:
    p = ROOT / rel
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(text, encoding="utf-8", newline="\n")


def wj(rel: str, obj: object) -> None:
    w(rel, json.dumps(obj, ensure_ascii=False, indent=2) + "\n")


# ---------------------------------------------------------------------------
# 实体与 Mapper 模板
# ---------------------------------------------------------------------------
def entity_java(cls: str, table: str, doc: str) -> str:
    return f"""package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** {doc} */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("{table}")
public class {cls} extends D3SliceEntity {{
}}
"""


def mapper_java(cls: str) -> str:
    return f"""package org.flowengine.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.system.domain.{cls};

public interface {cls}Mapper extends BaseMapper<{cls}> {{
}}
"""


def port_java(cls: str, doc: str) -> str:
    return f"""package org.flowengine.system.service;

import org.flowengine.system.domain.{cls};

import java.util.List;
import java.util.Map;

/** {doc} 能力端口。 */
public interface {cls}ActionPort {{

    List<{cls}> query(String status, String bizKey);

    Map<String, Object> save(String bizKey, String payloadJson, String requestKey, boolean aiOriginated);

    Map<String, Object> act(Long id, String action, String payloadJson);
}}
"""


def migration_sql(table: str, idx: str, doc: str) -> str:
    return f"""-- {doc}
CREATE TABLE IF NOT EXISTS {table} (
    id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    biz_key varchar(128) NOT NULL,
    status varchar(24) NOT NULL DEFAULT 'DRAFT',
    origin varchar(24) NOT NULL DEFAULT 'HUMAN',
    payload_json text NOT NULL DEFAULT '{{}}',
    snapshot_json text NOT NULL DEFAULT '{{}}',
    version integer NOT NULL DEFAULT 1,
    request_key varchar(128),
    created_by bigint NOT NULL,
    created_at timestamp DEFAULT now(),
    updated_at timestamp DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_{idx}_req
    ON {table}(tenant_id, request_key) WHERE request_key IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_{idx}_tenant_status
    ON {table}(tenant_id, status, biz_key);
CREATE INDEX IF NOT EXISTS idx_{idx}_biz
    ON {table}(tenant_id, biz_key, status);
"""


def service_java(t: dict) -> str:
    cls = t["entity"]
    doc = t["name"]
    transitions = t.get("state_map", {"DRAFT": {"ACTIVE"}, "ACTIVE": {"ACTIVE"}})
    tr_java = "\n".join(
        f'            m.put("{k}", java.util.Set.of({", ".join(chr(34)+v+chr(34) for v in sorted(vs))}));'
        for k, vs in transitions.items())
    confirm_actions = t.get("confirm_actions", [])
    confirm_body = ("return java.util.Set.of(" + ", ".join(chr(34)+a+chr(34) for a in confirm_actions) + ").contains(action);"
                    if confirm_actions else "return false;")
    return f"""package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.{cls};
import org.flowengine.system.mapper.{cls}Mapper;
import org.flowengine.system.service.{cls}ActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** {doc}：单一核心不变量 + 统一并发/幂等/状态机/HITL/审计模板。 */
@Service
public class {cls}ActionService extends AbstractD3SliceService<{cls}> implements {cls}ActionPort {{

{t.get('extra_import', '')}    public {cls}ActionService({cls}Mapper mapper, D3ActionSupport support,
                              D3SecuritySupport security, D3ConfirmationStore confirmations) {{
        super(mapper, support, security, confirmations);
    }}

    @Override protected String permQuery() {{ return "{t['perm_query']}"; }}
    @Override protected String permWrite() {{ return "{t['perm_write']}"; }}
    @Override protected String permAct() {{ return "{t['perm_act']}"; }}
    @Override protected String aggregateType() {{ return "{t['aggregate']}"; }}
    @Override protected String saveEvent() {{ return "{t['save_event']}"; }}
    @Override protected {cls} newEmptyRow() {{ return new {cls}(); }}

    @Override
    protected Map<String, Set<String>> stateTransitions() {{
        Map<String, Set<String>> m = new java.util.HashMap<>();
{tr_java}
        return m;
    }}

    @Override
    protected boolean requiresConfirmation(String action) {{
        {confirm_body}
    }}

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> save(String bizKey, String payloadJson, String requestKey, boolean aiOriginated) {{
        return super.save(bizKey, payloadJson, requestKey, aiOriginated);
    }}

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> act(Long id, String action, String payloadJson) {{
        return super.act(id, action, payloadJson);
    }}

    /** 核心不变量：保存期校验（含 AI 草稿边界）。 */
    @Override
    protected void guardSave({cls} row, String bizKey, String payloadJson, boolean aiOriginated) {{
{t['guard_save']}
    }}

    /** 核心不变量：受控动作执行，返回事件明细。 */
    @Override
    protected Map<String, Object> guardAct({cls} row, String action, String payloadJson) {{
{t['guard_act']}
    }}
}}
"""
def controller_java(t: dict) -> str:
    cls = t["entity"]
    return f"""package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.{cls};
import org.flowengine.system.service.{cls}ActionPort;
import org.flowengine.system.service.impl.D3ActionSupport;
import org.flowengine.system.service.impl.D3ConfirmationStore;
import org.flowengine.system.service.impl.D3SecuritySupport;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** {t['name']} API：入参校验 + 服务端 HITL 确认签发。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("{t['route']}")
public class {cls}GovernanceController {{

    private static final int MAX_PAYLOAD = 65536;

    private final {cls}ActionPort port;
    private final D3ActionSupport support;
    private final D3SecuritySupport security;
    private final D3ConfirmationStore confirmations;

    @SaCheckPermission("{t['perm_query']}")
    @GetMapping("/list")
    public R<List<{cls}>> list(@RequestParam(required = false) String status,
                               @RequestParam(required = false) String bizKey) {{
        return R.ok(port.query(limit(status, 64), limit(bizKey, 128)));
    }}

    @SaCheckPermission("{t['perm_write']}")
    @PostMapping("/save")
    public R<Map<String, Object>> save(@RequestBody Map<String, Object> body) {{
        require(body);
        String bizKey = limit(str(body.get("bizKey")), 128);
        String payload = limit(str(body.get("payloadJson")), MAX_PAYLOAD);
        String requestKey = limit(str(body.get("requestKey")), 128);
        if (bizKey == null || bizKey.isBlank()) {{
            throw new ServiceException("[D3_PARAM_INVALID] bizKey 不能为空");
        }}
        return R.ok(port.save(bizKey, payload, requestKey, Boolean.TRUE.equals(body.get("aiOriginated"))));
    }}

    /** 人工签发一次性确认令牌；令牌与操作+资源+payload 摘要绑定，AI 不可代签。 */
    @SaCheckPermission("{t['perm_act']}")
    @PostMapping("/confirm")
    public R<Map<String, Object>> confirm(@RequestBody Map<String, Object> body) {{
        require(body);
        String tenantId = support.requirePermission("{t['perm_act']}");
        String action = limit(str(body.get("action")), 64);
        String id = limit(str(body.get("id")), 32);
        String payload = limit(str(body.get("payloadJson")), MAX_PAYLOAD);
        if (action == null || id == null) {{
            throw new ServiceException("[D3_PARAM_INVALID] action 与 id 不能为空");
        }}
        String digest = security.confirmDigest(action, "{t['aggregate']}", id, payload);
        org.flowengine.system.domain.SysD3Confirmation c = confirmations.issue(
                tenantId, action, "{t['aggregate']}", id, digest, support.actorId(), null);
        return R.ok(Map.of("confirmToken", c.getToken(), "expiresAt", String.valueOf(c.getExpiresAt()),
                "payloadDigest", digest));
    }}

    @SaCheckPermission("{t['perm_act']}")
    @PostMapping("/act")
    public R<Map<String, Object>> act(@RequestBody Map<String, Object> body) {{
        require(body);
        Object id = body.get("id");
        Long bizId = parseId(id);
        String action = limit(str(body.get("action")), 64);
        String payload = limit(str(body.get("payloadJson")), MAX_PAYLOAD);
        if (bizId == null || action == null || action.isBlank()) {{
            throw new ServiceException("[D3_PARAM_INVALID] id 与 action 不能为空");
        }}
        return R.ok(port.act(bizId, action, payload));
    }}

    private void require(Map<String, Object> body) {{
        if (body == null || body.isEmpty()) {{
            throw new ServiceException("[D3_PARAM_INVALID] 请求体不能为空");
        }}
    }}

    private Long parseId(Object id) {{
        if (id == null) return null;
        try {{
            return Long.valueOf(String.valueOf(id));
        }} catch (NumberFormatException e) {{
            throw new ServiceException("[D3_PARAM_INVALID] id 必须为数字");
        }}
    }}

    private String limit(String value, int max) {{
        if (value == null) return null;
        if (value.length() > max) throw new ServiceException("[D3_PARAM_TOO_LONG] 入参超过长度上限 " + max);
        return value;
    }}

    private String str(Object value) {{
        return value == null ? null : String.valueOf(value);
    }}
}}
"""
def _extract_act_sample(t: dict) -> tuple[str, str, str, str, str, str, bool]:
    """从已声明的 act_test 中提取真实合法 action/payload/row，用于并发冲突测试。"""
    lit = r'"(?:[^"\\]|\\.)*"'
    for case in t["test_cases"]:
        if "Map<String, Object> out = service().act(10L," not in case:
            continue
        m_act = re.search(r'service\(\)\.act\(10L, (' + lit + r'), (' + lit + r'|callbackPayload\(\)|__CALLBACK_PAYLOAD__)\)', case)
        m_row = re.search(r'row\(' + ', '.join([lit] * 4) + r'\)', case)
        if m_act and m_row:
            action, payload = m_act.group(1), ('callbackPayload()' if m_act.group(2) == '__CALLBACK_PAYLOAD__' else m_act.group(2))
            rargs = [m.group(0) for m in re.finditer(lit, m_row.group(0))]
            confirm = ("doNothing().when(confirmations)" in case)
            return action, payload, rargs[0], rargs[1], rargs[2], rargs[3], confirm
    return '"noop"', '"{}"', '"ACTIVE"', '"HUMAN"', '"{}"', '"{}"', False


def test_java(t: dict) -> str:
    cls = t["entity"]
    has_callback = "__CALLBACK_PAYLOAD__" in "\n".join(t["test_cases"])
    cases = ("\n\n".join(t["test_cases"])
             .replace("insert(any())", f"insert(any({cls}.class))")
             .replace("updateById(any())", f"updateById(any({cls}.class))")
             .replace("__CALLBACK_PAYLOAD__", "callbackPayload()"))
    confirm_actions = t.get("confirm_actions", [])
    act, payload, rstatus, rorigin, rpayload, rsnapshot, confirm = _extract_act_sample(t)
    conf_stub = ("            doNothing().when(confirmations).consume(any(), any(), any(), any(), any(), any(), any());\n"
                 if confirm else "")
    confirm_test = ""
    if confirm_actions:
        cact = confirm_actions[0]
        confirm_test = f"""

    @Test void shouldRejectHighRiskActionWithoutConfirmToken() {{
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {{
            auth(login, tenant, "{t['perm_query']}", "{t['perm_write']}", "{t['perm_act']}");
            when(mapper.selectById(10L)).thenReturn(row({rstatus}, {rorigin}, {rpayload}, {rsnapshot}));
            org.mockito.Mockito.doThrow(new ServiceException("[D3_CONFIRM_REQUIRED] 高风险操作需人工确认令牌"))
                    .when(confirmations).consume(any(), any(), any(), any(), any(), any(), any());
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().act(10L, "{cact}", {payload}));
            assertTrue(ex.getMessage().contains("D3_CONFIRM_REQUIRED"));
            verify(mapper, never()).update(any(), any());
        }}
    }}"""
    callback_helper = ""
    if has_callback:
        callback_helper = f"""

    private String callbackPayload() {{
        long ts = System.currentTimeMillis() / 1000;
        String sign = security.sign(security.callbackCanonical("000000", "{t['sample_biz_key']}", "10", "1", ts, "n-ok"));
        return "{{\\\"sign\\\":\\\"" + sign + "\\\",\\\"timestamp\\\":" + ts + ",\\\"nonce\\\":\\\"n-ok\\\"}}";
    }}"""
    return f"""package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.{cls};
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.{cls}Mapper;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** {t['name']} 核心不变量与安全门禁单测。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class {cls}ActionServiceTest {{

    @Mock {cls}Mapper mapper;
    @Mock SysEventOutboxMapper outboxMapper;
    @Mock D3ConfirmationStore confirmations;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final D3SecuritySupport security = new D3SecuritySupport("test-signing-secret-key-0123456789");

    private {cls}ActionService service() {{
        return new {cls}ActionService(mapper,
                new D3ActionSupport(outboxMapper, objectMapper), security, confirmations);
    }}

    private LoginUser user(String... perms) {{
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(new java.util.HashSet<>(java.util.Arrays.asList(perms)));
        return u;
    }}

    private {cls} row(String status, String origin, String payload, String snapshot) {{
        {cls} r = new {cls}();
        r.setId(10L);
        r.setTenantId("000000");
        r.setBizKey("{t['sample_biz_key']}");
        r.setStatus(status);
        r.setOrigin(origin);
        r.setPayloadJson(payload);
        r.setSnapshotJson(snapshot);
        r.setVersion(1);
        return r;
    }}

    private void auth(MockedStatic<LoginHelper> login, MockedStatic<TenantHelper> tenant, String... perms) {{
        login.when(LoginHelper::getLoginUser).thenReturn(user(perms));
        login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
        login.when(LoginHelper::getUserId).thenReturn(1L);
        tenant.when(TenantHelper::getTenantId).thenReturn("000000");
    }}

    @Test void shouldRejectVersionConflictOnConcurrentUpdate() {{
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {{
            auth(login, tenant, "{t['perm_query']}", "{t['perm_write']}", "{t['perm_act']}");
            when(mapper.selectById(10L)).thenReturn(row({rstatus}, {rorigin}, {rpayload}, {rsnapshot}));
            when(mapper.update(any(), any())).thenReturn(0);
{conf_stub}            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().act(10L, {act}, {payload}));
            assertTrue(ex.getMessage().contains("D3_VERSION_CONFLICT"));
        }}
    }}
{confirm_test}
{callback_helper}

{cases}
}}
"""
def write_contracts(t: dict) -> None:
    code = t["code"]
    num = code.replace("-", "").lower()
    cls = t["entity"]
    feature = t["feature"]
    acts = t["actions"]
    events = t["events"]
    perms = sorted({t["perm_query"], t["perm_write"], t["perm_act"]})
    wj(f"spec/ontology/{cls}.json", {
        "object_type": cls, "version": "1.0.0", "display_name": t["name"], "module": "flowengine-system",
        "table": t["table"], "sensitive_level": "INTERNAL", "primary_key": "id", "tenant_scoped": True,
        "properties": [
            {"name": "id", "type": "long", "required": True, "pii": False},
            {"name": "tenantId", "type": "string", "required": True, "pii": False},
            {"name": "bizKey", "type": "string", "required": True, "pii": False},
            {"name": "status", "type": "string", "required": True, "pii": False},
            {"name": "origin", "type": "string", "required": True, "pii": False},
            {"name": "version", "type": "int", "required": True, "pii": False},
            {"name": "requestKey", "type": "string", "required": False, "pii": False},
        ],
        "states": t["states"],
        "transitions": [{**tr, "action": f"{num}.act"} for tr in t["transitions"]],
        "actions": [f"{num}.{a}" for a in acts], "events": events,
        "context_providers": [], "relations": [], "owner": "d3-workflow-team",
    })
    for a, meta in acts.items():
        aname = f"{num}.{a}"
        wj(f"spec/actions/{aname}.json", {
            "action": aname, "version": "1.0.0", "object_type": cls,
            "display_name": meta["display"], "business_definition": meta["display"],
            "capability_type": "COMMAND", "risk": meta.get("risk", "L2"),
            "requires_confirmation": meta.get("confirm", True),
            "requires_human_approval": meta.get("approval", False),
            "preconditions": ["tenant context present", "subject authenticated", t["invariant_brief"]],
            "effects": [f"{cls} mutated", "emit Outbox event"], "dry_run": False,
            "audience": ["tenant_operator"], "permissions": meta["perms"], "data_scope": "tenant",
            "input_schema": f"spec/schema/action/{aname}.input.json",
            "output_schema": f"spec/schema/action/{aname}.output.json",
            "idempotency": {"strategy": "request_key", "ttl_seconds": 86400},
            "slo": {"p95_ms": 200, "p99_ms": 600, "availability": "99.99%"},
            "events": meta["events"], "audit": {"required": True, "include_diff": True, "pii_fields": []},
            "agent_allowed": meta.get("agent_allowed", False),
        })
        wj(f"spec/schema/action/{aname}.input.json", {
            "$schema": "https://json-schema.org/draft/2020-12/schema", "type": "object",
            "required": ["id"] if a == "act" else ["bizKey"],
            "properties": {"id": {"type": "integer"}, "bizKey": {"type": "string"},
                           "action": {"type": "string"}, "payloadJson": {"type": "string"},
                           "requestKey": {"type": "string"}, "aiOriginated": {"type": "boolean"}},
            "additionalProperties": True,
        })
        wj(f"spec/schema/action/{aname}.output.json", {
            "$schema": "https://json-schema.org/draft/2020-12/schema", "type": "object",
            "required": ["success"],
            "properties": {"success": {"type": "boolean"}, "status": {"type": "string"},
                           "idempotent": {"type": "boolean"}},
            "additionalProperties": True,
        })
        wj(f"spec/policies/{aname}.json", {
            "policy": aname, "version": "1.0.0", "effect": "allow",
            "subjects": ["role:authenticated"], "resources": [cls],
            "condition": "resource.tenantId == subject.tenantId && (subject.permissions contains '"
                         + meta["perms"][0] + "' || subject.isSuperAdmin)",
            "require": ["human_confirmation"] if meta.get("approval") else [],
            "deny_message": "当前用户无操作权限或违反核心不变量", "audit": True,
        })
    for ev in events:
        low = ev.lower()
        wj(f"spec/events/{ev}.json", {
            "event": ev, "version": "1.0.0", "producer": "flowengine-system",
            "aggregate": cls, "aggregate_id_field": "aggregateId", "tenant_field": "tenantId",
            "partition_key": "aggregate_id", "schema": f"spec/schema/event/{low}.json",
            "delivery": "at-least-once", "ordering": "per-aggregate",
            "consumers": ["audit"], "retention_days": 180,
        })
        wj(f"spec/schema/event/{low}.json", {
            "$schema": "https://json-schema.org/draft/2020-12/schema", "type": "object",
            "required": ["event", "tenantId", "aggregateId"],
            "properties": {"event": {"type": "string"}, "tenantId": {"type": "string"},
                           "aggregateId": {"type": "string"}, "body": {"type": "object"}},
            "additionalProperties": True,
        })
    wj(f"spec/ui/{t['slug']}.json", {
        "uiSchemaId": t["slug"], "version": "1.0.0", "featureId": feature, "mode": "hybrid",
        "fallback": {"classicRoute": t["route"], "component": "src/views/d3/index.vue"},
        "components": [{"type": "ActionBar", "actions": [f"{num}.{a}" for a in acts]}],
        "bindings": {"save": f"{num}.save", "act": f"{num}.act", "fallback": t["route"]},
    })
    w(f"ui-parity/d3/{t['slug']}.yaml",
      f"# Legacy UI / Agent parity for {code} {t['name']}.\n"
      f"suite: {t['slug']}\nversion: \"1.0.0\"\ncases:\n"
      f"  - id: parity-save\n    classic: \"POST {t['route']}/save\"\n"
      f"    agentAction: {num}.save\n    assert: [invariant_guarded, audit_present]\n"
      f"  - id: parity-act\n    classic: \"POST {t['route']}/act\"\n"
      f"    agentAction: {num}.act\n    assert: [state_machine_guarded, tenant_scoped]\n")


def verifier_py(t: dict) -> str:
    cls = t["entity"]
    num = t["code"].replace("-", "")
    slug = t["slug"]
    events = ", ".join(f'"{e}"' for e in t["events"])
    ctrl_tokens = [f'"{t["route"]}"', '"@SaCheckPermission"', f'"{cls}ActionPort"', '"/save"', '"/act"']
    svc_tokens = t.get("verifier_svc_tokens") or [
        f'"{t["error_code"]}"', f'"{t["save_event"]}"', '"extends AbstractD3SliceService"',
        '"permQuery()"', '"guardSave("', '"guardAct("', '"stateTransitions("']
    mig_tokens = [f'"{t["table"]}"', '"tenant_id"', '"biz_key"', f'"uk_{t["idx"]}_req"']
    return f'''"""{t["code"]} verifier: {t["name"]}."""
from pathlib import Path

from verify_d3_common import verify_d3_task


def verify_{num.lower()}(root: Path) -> tuple[bool, str]:
    return verify_d3_task(
        root,
        task="{t['code']}",
        feature_id="{t['feature']}",
        migration="{t['migration']}",
        entity="{cls}.java",
        mapper="{cls}Mapper.java",
        port="{cls}ActionPort.java",
        service="{cls}ActionService.java",
        controller="{cls}GovernanceController.java",
        test_class="{cls}ActionServiceTest",
        service_tokens=[{", ".join(svc_tokens)}],
        controller_tokens=[{", ".join(ctrl_tokens)}],
        migration_tokens=[{", ".join(mig_tokens)}],
        invariant="{t['invariant_brief']}",
        events=[{events}],
        route="{t['route']}",
    )
'''


def main() -> None:
    for t in TASKS:
        cls, table, idx = t["entity"], t["table"], t["idx"]
        w(f"script/ddl/postgresql/migrations/{t['migration']}", migration_sql(table, idx, f"{t['code']} {t['name']}"))
        w(f"{SYS}/domain/{cls}.java", entity_java(cls, table, f"{t['code']} {t['name']}"))
        w(f"{SYS}/mapper/{cls}Mapper.java", mapper_java(cls))
        w(f"{SYS}/service/{cls}ActionPort.java", port_java(cls, t["name"]))
        w(f"{SYS}/service/impl/{cls}ActionService.java", service_java(t))
        w(f"{SYS}/controller/system/{cls}GovernanceController.java", controller_java(t))
        w(f"{TEST}/{cls}ActionServiceTest.java", test_java(t))
        write_contracts(t)
        w(f"scripts/ai-native/verify_{t['code'].replace('-', '').lower()}.py", verifier_py(t))
    print(f"generated {len(TASKS)} D3 slices")


if __name__ == "__main__":
    from d3_slices_config import TASKS
    main()
