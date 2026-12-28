package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysActionDefinition;
import org.flowengine.system.domain.SysActionHitl;
import org.flowengine.system.domain.SysActionInvocation;
import org.flowengine.system.mapper.SysActionDefinitionMapper;
import org.flowengine.system.mapper.SysActionHitlMapper;
import org.flowengine.system.mapper.SysActionInvocationMapper;
import org.flowengine.system.service.ActionExecutorPort;
import org.flowengine.system.service.EventBackboneActionPort;
import org.flowengine.system.service.PolicyKernelActionPort;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * ActionGatewayActionService / ActionGatewayExecutionScope 覆盖率补测（D-11）：
 * 覆盖注册/激活/发现/清单解析、输入 Schema 关键字、治理门禁、幂等冲突与并发占位、
 * 捕获事件（B-15 防双写）单次发布与未声明/无骨干错误分支、确认单状态机、补偿错误分支与审计查询。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ActionGatewayActionServiceCoverageTest {

    @Mock SysActionDefinitionMapper definitionMapper;
    @Mock SysActionInvocationMapper invocationMapper;
    @Mock SysActionHitlMapper hitlMapper;
    @Mock ObjectProvider<ActionExecutorPort> executorProvider;
    @Mock ObjectProvider<PolicyKernelActionPort> policyKernelProvider;
    @Mock ObjectProvider<EventBackboneActionPort> eventBackboneProvider;
    @Mock PolicyKernelActionPort policyKernel;
    @Mock EventBackboneActionPort eventBackbone;
    @Mock ActionExecutorPort executor;
    @Mock OaAiNativeGovernanceService governance;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeAll
    static void initTableInfo() {
        org.apache.ibatis.builder.MapperBuilderAssistant assistant =
            new org.apache.ibatis.builder.MapperBuilderAssistant(
                new com.baomidou.mybatisplus.core.MybatisConfiguration(), "");
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(assistant, SysActionInvocation.class);
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(assistant, SysActionHitl.class);
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(assistant, SysActionDefinition.class);
    }

    private ActionGatewayActionService service() {
        return new ActionGatewayActionService(definitionMapper, invocationMapper, hitlMapper,
            objectMapper, executorProvider, policyKernelProvider, eventBackboneProvider);
    }

    private void allowPolicy() {
        lenient().when(policyKernelProvider.getIfAvailable()).thenReturn(policyKernel);
        lenient().when(eventBackboneProvider.getIfAvailable()).thenReturn(eventBackbone);
        lenient().when(policyKernel.decideRuntime(any(), any())).thenReturn(policyDecision("ALLOW", Map.of()));
        lenient().when(policyKernel.rbacCheckRuntime(any(), any(), any())).thenReturn(Map.of("allowed", true));
    }

    private static Map<String, Object> policyDecision(String decision, Map<String, Object> obligations) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("decisionId", 88L);
        out.put("decision", decision);
        out.put("reason", "policy matched");
        out.put("policy", "collab.policy@1.0.0");
        out.put("obligations", obligations);
        return out;
    }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(Set.of(perms));
        return u;
    }

    private void authorize(MockedStatic<LoginHelper> login, MockedStatic<TenantHelper> tenant, String... perms) {
        login.when(LoginHelper::getLoginUser).thenReturn(user(perms));
        login.when(LoginHelper::getUserId).thenReturn(1L);
        login.when(() -> LoginHelper.isSuperAdmin(anyLong())).thenReturn(false);
        tenant.when(TenantHelper::getTenantId).thenReturn("000000");
    }

    private Map<String, Object> manifest(String code, String risk, boolean confirm, boolean approval, boolean agent) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("action", code);
        m.put("version", "1.0.0");
        m.put("object_type", "CollabTask");
        m.put("display_name", "测试动作");
        m.put("business_definition", "以本人身份执行测试动作并留痕");
        m.put("capability_type", "COMMAND");
        m.put("risk", risk);
        m.put("requires_confirmation", confirm);
        m.put("requires_human_approval", approval);
        m.put("permissions", List.of("system:action:invoke"));
        m.put("preconditions", List.of("tenant context present"));
        m.put("effects", List.of("CollabTask state mutated"));
        m.put("dry_run", true);
        m.put("input_schema", "spec/schema/action/collab.task.create.input.json");
        m.put("output_schema", "spec/schema/action/collab.task.create.output.json");
        m.put("idempotency", Map.of("strategy", "request_key", "ttl_seconds", 86400));
        m.put("compensation", "collab.task.unfinish");
        m.put("events", List.of("CollabTaskCreated"));
        m.put("audit", Map.of("required", true, "include_diff", true));
        m.put("agent_allowed", agent);
        return m;
    }

    private void activeDefinition(String code, Map<String, Object> m) throws Exception {
        SysActionDefinition d = new SysActionDefinition();
        d.setTenantId("000000");
        d.setActionCode(code);
        d.setVersion("1.0.0");
        d.setRisk(String.valueOf(m.get("risk")));
        d.setStatus("ACTIVE");
        d.setManifestJson(objectMapper.writeValueAsString(m));
        when(definitionMapper.selectOne(any())).thenReturn(d);
    }

    private static void seedSpecManifest(ActionGatewayActionService svc, Map<String, Object> spec) throws Exception {
        java.lang.reflect.Field manifests = ActionGatewayActionService.class.getDeclaredField("specManifests");
        manifests.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<String, Map<String, Object>> map = (Map<String, Map<String, Object>>) manifests.get(svc);
        map.put(String.valueOf(spec.get("action")), spec);
        java.lang.reflect.Field loadedAt = ActionGatewayActionService.class.getDeclaredField("specLoadedAt");
        loadedAt.setAccessible(true);
        loadedAt.setLong(svc, System.currentTimeMillis());
    }

    private static String sha256(String input) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
            .digest(input.getBytes(StandardCharsets.UTF_8)));
    }

    private SysActionInvocation invocation(long id, String key, String status, Map<String, Object> args) throws Exception {
        SysActionInvocation inv = new SysActionInvocation();
        inv.setInvocationId(id);
        inv.setTenantId("000000");
        inv.setRequestKey(key);
        inv.setActionCode("collab.task.complete");
        inv.setVersion("1.0.0");
        inv.setRisk("L2");
        inv.setStatus(status);
        inv.setParamsDigest(sha256(objectMapper.writeValueAsString(args)));
        return inv;
    }

    private SysActionHitl newHitl(long id, String action, String risk, String state, String confirmCode) {
        SysActionHitl h = new SysActionHitl();
        h.setHitlId(id);
        h.setTenantId("000000");
        h.setActionCode(action);
        h.setRisk(risk);
        h.setState(state);
        h.setConfirmCode(confirmCode);
        h.setInvocationId(55L);
        h.setExpireTime(LocalDateTime.now().plusHours(1));
        return h;
    }

    // ==================== 注册 / 激活 / 发现 / 清单 ====================

    @Test
    void registerPersistsNewVersionAndDeactivatesPreviousActive() throws Exception {
        Path in = Path.of("target/d3-cover-in.json");
        Path out = Path.of("target/d3-cover-out.json");
        Files.writeString(in, "{}", StandardCharsets.UTF_8);
        Files.writeString(out, "{}", StandardCharsets.UTF_8);
        try {
            Map<String, Object> m = manifest("collab.task.create", "L1", false, false, true);
            m.put("input_schema", "target/d3-cover-in.json");
            m.put("output_schema", "target/d3-cover-out.json");
            SysActionDefinition old = new SysActionDefinition();
            old.setDefinitionId(1L);
            old.setStatus("ACTIVE");
            when(definitionMapper.selectCount(any())).thenReturn(0L);
            when(definitionMapper.selectList(any())).thenReturn(List.of(old));
            when(definitionMapper.insert(any(SysActionDefinition.class))).thenReturn(1);
            try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
                 MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
                authorize(login, tenant, "system:config:edit");
                Map<String, Object> outMap = service().register("collab.task.create", "1.0.0", m);
                assertEquals("collab.task.create", outMap.get("action"));
                assertEquals("ACTIVE", outMap.get("status"));
                assertNotNull(outMap.get("checksum"));
                ArgumentCaptor<SysActionDefinition> cap = ArgumentCaptor.forClass(SysActionDefinition.class);
                verify(definitionMapper).insert(cap.capture());
                assertEquals("INACTIVE", old.getStatus());
                verify(definitionMapper).updateById(old);
                assertEquals("collab.task.create", cap.getValue().getActionCode());
            }
        } finally {
            Files.deleteIfExists(in);
            Files.deleteIfExists(out);
        }
    }

    @Test
    void registerRejectsDuplicateVersionAndInvalidInputs() throws Exception {
        Map<String, Object> m = manifest("collab.task.create", "L1", false, false, true);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:config:edit");
            ActionGatewayActionService svc = service();
            ServiceException badCode = assertThrows(ServiceException.class,
                () -> svc.register("Bad Code", "1.0.0", m));
            assertTrue(badCode.getMessage().contains("ACTION_CODE_INVALID"));
            ServiceException badVer = assertThrows(ServiceException.class,
                () -> svc.register("collab.task.create", "1.0", m));
            assertTrue(badVer.getMessage().contains("ACTION_VERSION_INVALID"));
            ServiceException emptyManifest = assertThrows(ServiceException.class,
                () -> svc.register("collab.task.create", "1.0.0", Map.of()));
            assertTrue(emptyManifest.getMessage().contains("ACTION_MANIFEST_REQUIRED"));

            when(definitionMapper.selectCount(any())).thenReturn(1L);
            Path in = Path.of("target/d3-cover-in2.json");
            Path out = Path.of("target/d3-cover-out2.json");
            Files.writeString(in, "{}", StandardCharsets.UTF_8);
            Files.writeString(out, "{}", StandardCharsets.UTF_8);
            try {
                m.put("input_schema", "target/d3-cover-in2.json");
                m.put("output_schema", "target/d3-cover-out2.json");
                ServiceException dup = assertThrows(ServiceException.class,
                    () -> svc.register("collab.task.create", "1.0.0", m));
                assertTrue(dup.getMessage().contains("ACTION_VERSION_EXISTS"));
            } finally {
                Files.deleteIfExists(in);
                Files.deleteIfExists(out);
            }
        }
    }

    @Test
    void activateSwitchesActiveVersionAndRejectsUnknownVersion() throws Exception {
        SysActionDefinition target = new SysActionDefinition();
        target.setDefinitionId(3L);
        target.setTenantId("000000");
        target.setActionCode("collab.task.create");
        target.setVersion("1.0.0");
        target.setStatus("INACTIVE");
        target.setManifestJson(objectMapper.writeValueAsString(manifest("collab.task.create", "L1", false, false, true)));
        SysActionDefinition old = new SysActionDefinition();
        old.setDefinitionId(2L);
        old.setStatus("ACTIVE");
        when(definitionMapper.selectOne(any())).thenReturn(target);
        when(definitionMapper.selectList(any())).thenReturn(List.of(old));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:config:edit");
            ActionGatewayActionService svc = service();
            Map<String, Object> activated = svc.activate("collab.task.create", "1.0.0");
            assertEquals("ACTIVE", activated.get("status"));
            assertEquals("INACTIVE", old.getStatus());
            verify(definitionMapper).updateById(old);
            verify(definitionMapper).updateById(target);
        }
        when(definitionMapper.selectOne(any())).thenReturn(null);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:config:edit");
            ServiceException ex = assertThrows(ServiceException.class,
                () -> service().activate("collab.task.create", "9.9.9"));
            assertTrue(ex.getMessage().contains("ACTION_NOT_FOUND"));
        }
    }

    @Test
    void discoverFiltersByAgentRiskCapabilityAndRejectsInvalidRisk() throws Exception {
        Map<String, Object> spec = manifest("collab.task.create", "L1", false, false, false);
        Map<String, Object> dbManifest = manifest("collab.task.complete", "L2", true, false, true);
        SysActionDefinition def = new SysActionDefinition();
        def.setActionCode("collab.task.complete");
        def.setStatus("ACTIVE");
        def.setManifestJson(objectMapper.writeValueAsString(dbManifest));
        when(definitionMapper.selectList(any())).thenReturn(List.of(def));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant);
            ActionGatewayActionService svc = service();
            seedSpecManifest(svc, spec);

            Map<String, Object> all = svc.discover(null, null, null);
            assertEquals(2, all.get("total"));
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> actions = (List<Map<String, Object>>) all.get("actions");
            assertEquals("collab.task.complete", actions.get(0).get("action"));

            Map<String, Object> agentTrue = svc.discover("true", "L2", "COMMAND");
            assertEquals(1, agentTrue.get("total"));
            Map<String, Object> agentFalse = svc.discover("false", "L1", "COMMAND");
            assertEquals(1, agentFalse.get("total"));
            Map<String, Object> empty = svc.discover(null, null, "QUERY");
            assertEquals(0, empty.get("total"));

            ServiceException badRisk = assertThrows(ServiceException.class,
                () -> svc.discover(null, "L9", null));
            assertTrue(badRisk.getMessage().contains("ACTION_RISK_INVALID"));
        }
    }

    @Test
    void manifestUnknownActionThrows() throws Exception {
        when(definitionMapper.selectOne(any())).thenReturn(null);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant);
            ServiceException ex = assertThrows(ServiceException.class,
                () -> service().manifest("unknown.zzz", null));
            assertTrue(ex.getMessage().contains("ACTION_NOT_FOUND"));
        }
    }

    // ==================== Schema / Manifest 校验 ====================

    @Test
    void validateInputCoversSchemaKeywords() throws Exception {
        Path schemaFile = Path.of("target/d3-cover-schema.json");
        String schema = """
            {
              "required": ["name"],
              "additionalProperties": false,
              "properties": {
                "name": {"type": "string", "minLength": 2, "maxLength": 5, "pattern": "^[a-z]+$"},
                "age": {"type": ["integer", "null"], "minimum": 1, "maximum": 120},
                "status": {"type": "string", "enum": ["A", "B"]},
                "tags": {"type": "array", "items": {"type": "string", "minLength": 1}},
                "nested": {"type": "object", "required": ["x"], "additionalProperties": false,
                           "properties": {"x": {"type": "integer"}}}
              }
            }
            """;
        Files.writeString(schemaFile, schema, StandardCharsets.UTF_8);
        try {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("input_schema", "target/d3-cover-schema.json");
            ActionGatewayActionService svc = service();
            assertNull(svc.validateInput(m, Map.of("name", "abc")));
            assertTrue(svc.validateInput(m, Map.of()).contains("缺少必填参数"));
            assertTrue(svc.validateInput(m, Map.of("name", "abc", "evil", 1)).contains("包含未声明参数"));
            assertTrue(svc.validateInput(m, Map.of("name", "a")).contains("参数长度不足"));
            assertTrue(svc.validateInput(m, Map.of("name", "abcdef")).contains("参数长度超限"));
            assertTrue(svc.validateInput(m, Map.of("name", "AB")).contains("参数格式不合法"));
            assertTrue(svc.validateInput(m, Map.of("name", "abc", "age", "x")).contains("参数类型错误"));
            assertTrue(svc.validateInput(m, Map.of("name", "abc", "age", 0)).contains("参数低于最小值"));
            assertTrue(svc.validateInput(m, Map.of("name", "abc", "age", 121)).contains("参数高于最大值"));
            assertTrue(svc.validateInput(m, Map.of("name", "abc", "status", "C")).contains("参数取值不在允许集合"));
            assertTrue(svc.validateInput(m, Map.of("name", "abc", "tags", List.of("ok", ""))).contains("参数长度不足"));
            assertTrue(svc.validateInput(m, Map.of("name", "abc", "nested", Map.of("x", "s"))).contains("参数类型错误"));
            assertNull(svc.validateInput(m, Map.of("name", "abc", "nested", Map.of("x", 1))));
            Map<String, Object> noSchema = new LinkedHashMap<>();
            assertTrue(svc.validateInput(noSchema, Map.of()).contains("缺少 input_schema 声明"));
            Map<String, Object> missingFile = new LinkedHashMap<>();
            missingFile.put("input_schema", "target/not-exists-zzz.json");
            assertTrue(svc.validateInput(missingFile, Map.of()).contains("无法加载 input_schema"));
        } finally {
            Files.deleteIfExists(schemaFile);
        }
    }

    @Test
    void validateManifestRejectsAllInvalidShapes() throws Exception {
        Path in = Path.of("target/d3-cover-m-in.json");
        Path out = Path.of("target/d3-cover-m-out.json");
        Files.writeString(in, "{}", StandardCharsets.UTF_8);
        Files.writeString(out, "{}", StandardCharsets.UTF_8);
        try {
            ActionGatewayActionService svc = service();
            Map<String, Object> base = manifest("collab.task.create", "L1", false, false, true);
            base.put("input_schema", "target/d3-cover-m-in.json");
            base.put("output_schema", "target/d3-cover-m-out.json");
            svc.validateManifest("collab.task.create", "1.0.0", base);

            Map<String, Object> mismatch = new LinkedHashMap<>(base);
            mismatch.put("action", "other.action");
            assertTrue(assertThrows(ServiceException.class,
                () -> svc.validateManifest("collab.task.create", "1.0.0", mismatch)).getMessage()
                .contains("ACTION_CODE_MISMATCH"));
            Map<String, Object> badRisk = new LinkedHashMap<>(base);
            badRisk.put("risk", "L9");
            assertTrue(assertThrows(ServiceException.class,
                () -> svc.validateManifest("collab.task.create", "1.0.0", badRisk)).getMessage()
                .contains("ACTION_RISK_INVALID"));
            Map<String, Object> badCap = new LinkedHashMap<>(base);
            badCap.put("capability_type", "UNKNOWN");
            assertTrue(assertThrows(ServiceException.class,
                () -> svc.validateManifest("collab.task.create", "1.0.0", badCap)).getMessage()
                .contains("ACTION_CAPABILITY_INVALID"));
            Map<String, Object> noBusiness = new LinkedHashMap<>(base);
            noBusiness.put("business_definition", " ");
            assertTrue(assertThrows(ServiceException.class,
                () -> svc.validateManifest("collab.task.create", "1.0.0", noBusiness)).getMessage()
                .contains("ACTION_BUSINESS_DEFINITION_REQUIRED"));
            Map<String, Object> l3NoConfirm = new LinkedHashMap<>(base);
            l3NoConfirm.put("risk", "L3");
            l3NoConfirm.put("requires_confirmation", false);
            assertTrue(assertThrows(ServiceException.class,
                () -> svc.validateManifest("collab.task.create", "1.0.0", l3NoConfirm)).getMessage()
                .contains("ACTION_CONFIRM_REQUIRED"));
            Map<String, Object> noIdem = new LinkedHashMap<>(base);
            noIdem.remove("idempotency");
            assertTrue(assertThrows(ServiceException.class,
                () -> svc.validateManifest("collab.task.create", "1.0.0", noIdem)).getMessage()
                .contains("ACTION_IDEMPOTENCY_REQUIRED"));
            Map<String, Object> noPreconditions = new LinkedHashMap<>(base);
            noPreconditions.remove("preconditions");
            assertTrue(assertThrows(ServiceException.class,
                () -> svc.validateManifest("collab.task.create", "1.0.0", noPreconditions)).getMessage()
                .contains("ACTION_CONTRACT_INCOMPLETE"));
            Map<String, Object> noSchema = new LinkedHashMap<>(base);
            noSchema.put("input_schema", "target/not-exists-zzz.json");
            assertTrue(assertThrows(ServiceException.class,
                () -> svc.validateManifest("collab.task.create", "1.0.0", noSchema)).getMessage()
                .contains("ACTION_SCHEMA_MISSING"));
        } finally {
            Files.deleteIfExists(in);
            Files.deleteIfExists(out);
        }
    }

    // ==================== invoke 分支 ====================

    @Test
    void invokeRejectsUnknownAction() throws Exception {
        when(definitionMapper.selectOne(any())).thenReturn(null);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:action:invoke");
            Map<String, Object> out = service().invoke("unknown.zzz", null,
                Map.of(), "req-unknown", "classic", false, null, false);
            assertEquals("FAILED", out.get("status"));
            assertEquals("ACTION_NOT_FOUND", out.get("code"));
        }
    }

    @Test
    void invokeRejectsInvalidInputAndUnsupportedDryRun() throws Exception {
        Map<String, Object> m = manifest("collab.task.create", "L1", false, false, true);
        activeDefinition("collab.task.create", m);
        allowPolicy();
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:action:invoke");
            ActionGatewayActionService svc = service();
            Map<String, Object> invalid = svc.invoke("collab.task.create", "1.0.0",
                Map.of(), "req-invalid", "classic", false, null, false);
            assertEquals("ACTION_INPUT_INVALID", invalid.get("code"));

            m.put("dry_run", false);
            activeDefinition("collab.task.create", m);
            // 重新构造服务，避免命中旧 manifest 缓存
            Map<String, Object> dry = service().invoke("collab.task.create", "1.0.0",
                Map.of("title", "季度复盘"), "req-dry", "classic", false, null, true);
            assertEquals("ACTION_DRY_RUN_UNSUPPORTED", dry.get("code"));
            verify(executorProvider, never()).getIfAvailable();
        }
    }

    @Test
    void invokeGovernanceDenialShortCircuitsExecution() throws Exception {
        Map<String, Object> m = manifest("collab.task.create", "L1", false, false, true);
        activeDefinition("collab.task.create", m);
        allowPolicy();
        when(governance.check(any(), any(), any(), anyBoolean(), anyBoolean(), any(), any()))
            .thenReturn(new OaAiNativeGovernanceService.Decision(false, "OA_AI_DISABLED", "写入已关闭"));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:action:invoke");
            ActionGatewayActionService svc = service();
            ReflectionTestUtils.setField(svc, "oaAiNativeGovernance", governance);
            Map<String, Object> out = svc.invoke("collab.task.create", "1.0.0",
                Map.of("title", "季度复盘"), "req-gov", "agent", true, null, false);
            assertEquals("FAILED", out.get("status"));
            assertEquals("OA_AI_DISABLED", out.get("code"));
            verify(executorProvider, never()).getIfAvailable();
        }
    }

    @Test
    void invokePolicyKernelExceptionFailsClosed() throws Exception {
        Map<String, Object> m = manifest("collab.task.complete", "L0", false, false, true);
        activeDefinition("collab.task.complete", m);
        allowPolicy();
        when(policyKernel.decideRuntime(any(), any())).thenThrow(new RuntimeException("kernel down"));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:action:invoke");
            Map<String, Object> out = service().invoke("collab.task.complete", "1.0.0",
                Map.of("title", "季度复盘"), "req-policy-err", "classic", false, null, false);
            assertEquals("FAILED", out.get("status"));
            assertEquals("ACTION_POLICY_ERROR", out.get("code"));
        }
    }

    @Test
    void invokeWithoutExecutorIsRejected() throws Exception {
        Map<String, Object> m = manifest("collab.task.create", "L1", false, false, true);
        activeDefinition("collab.task.create", m);
        allowPolicy();
        when(executorProvider.getIfAvailable()).thenReturn(null);
        when(invocationMapper.selectOne(any())).thenReturn(null);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:action:invoke");
            Map<String, Object> out = service().invoke("collab.task.create", "1.0.0",
                Map.of("title", "季度复盘"), "req-no-exec", "classic", false, null, false);
            assertEquals("FAILED", out.get("status"));
            assertEquals("ACTION_EXECUTOR_UNAVAILABLE", out.get("code"));
        }
    }

    @Test
    void invokeExistingNonSuccessNonExecutingStatusReportsInProgress() throws Exception {
        Map<String, Object> m = manifest("collab.task.complete", "L0", false, false, true);
        activeDefinition("collab.task.complete", m);
        allowPolicy();
        Map<String, Object> args = Map.of("title", "季度复盘");
        when(invocationMapper.selectOne(any())).thenReturn(invocation(70L, "req-failed-row", "FAILED", args));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:action:invoke");
            Map<String, Object> out = service().invoke("collab.task.complete", "1.0.0",
                args, "req-failed-row", "classic", false, null, false);
            assertEquals("ACTION_IN_PROGRESS", out.get("code"));
        }
    }

    @Test
    void invokeExistingExecutingWaitsAndReplaysOrReportsInProgress() throws Exception {
        Map<String, Object> m = manifest("collab.task.complete", "L0", false, false, true);
        activeDefinition("collab.task.complete", m);
        allowPolicy();
        Map<String, Object> args = Map.of("title", "季度复盘");
        SysActionInvocation executing = invocation(71L, "req-exec-row", "EXECUTING", args);
        SysActionInvocation settled = invocation(71L, "req-exec-row", "SUCCESS", args);
        when(invocationMapper.selectOne(any())).thenReturn(executing, settled);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:action:invoke");
            Map<String, Object> replayed = service().invoke("collab.task.complete", "1.0.0",
                args, "req-exec-row", "classic", false, null, false);
            assertEquals("SUCCESS", replayed.get("status"));
            assertEquals(true, replayed.get("idempotentReplay"));

            when(invocationMapper.selectOne(any())).thenReturn(executing, (SysActionInvocation) null);
            Map<String, Object> busy = service().invoke("collab.task.complete", "1.0.0",
                args, "req-exec-row", "classic", false, null, false);
            assertEquals("ACTION_IN_PROGRESS", busy.get("code"));
        }
    }

    @Test
    void invokeDuplicateKeyRaceResolvesConflictReplayOrInProgress() throws Exception {
        Map<String, Object> m = manifest("collab.task.complete", "L0", false, false, true);
        activeDefinition("collab.task.complete", m);
        allowPolicy();
        Map<String, Object> args = Map.of("title", "季度复盘");
        when(invocationMapper.insert(any(SysActionInvocation.class)))
            .thenThrow(new RuntimeException("duplicate key value violates unique constraint"));
        when(executorProvider.getIfAvailable()).thenReturn(executor);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:action:invoke");

            SysActionInvocation conflict = invocation(72L, "req-dup-race", "SUCCESS", args);
            conflict.setParamsDigest("different-digest");
            when(invocationMapper.selectOne(any())).thenReturn(null, conflict);
            Map<String, Object> out1 = service().invoke("collab.task.complete", "1.0.0",
                args, "req-dup-race", "classic", false, null, false);
            assertEquals("ACTION_IDEMPOTENCY_CONFLICT", out1.get("code"),
                "unexpected: " + out1);

            SysActionInvocation replayed = invocation(72L, "req-dup-race", "SUCCESS", args);
            when(invocationMapper.selectOne(any())).thenReturn(null, replayed);
            Map<String, Object> out2 = service().invoke("collab.task.complete", "1.0.0",
                args, "req-dup-race", "classic", false, null, false);
            assertEquals("SUCCESS", out2.get("status"), "unexpected: " + out2);
            assertEquals(true, out2.get("idempotentReplay"));

            when(invocationMapper.selectOne(any())).thenReturn(null, (SysActionInvocation) null);
            Map<String, Object> out3 = service().invoke("collab.task.complete", "1.0.0",
                args, "req-dup-race", "classic", false, null, false);
            assertEquals("ACTION_IN_PROGRESS", out3.get("code"), "unexpected: " + out3);

            when(invocationMapper.insert(any(SysActionInvocation.class)))
                .thenThrow(new IllegalStateException("db down"));
            when(invocationMapper.selectOne(any())).thenReturn(null);
            assertThrows(IllegalStateException.class, () -> service().invoke("collab.task.complete", "1.0.0",
                args, "req-dup-race", "classic", false, null, false));
        }
    }

    @Test
    void invokePendingConfirmationReusesRowAndClaimsExecution() throws Exception {
        Map<String, Object> m = manifest("collab.task.complete", "L3", true, false, true);
        activeDefinition("collab.task.complete", m);
        allowPolicy();
        Map<String, Object> args = Map.of("title", "季度复盘");
        SysActionInvocation pending = invocation(55L, "req-pending-ok", "PENDING_CONFIRMATION", args);
        when(invocationMapper.selectOne(any())).thenReturn(pending);
        when(invocationMapper.update(any(), any())).thenReturn(1);
        SysActionHitl approved = newHitl(55L, "collab.task.complete", "L3", "APPROVED", "HITL-ok");
        when(hitlMapper.selectOne(any())).thenReturn(approved);
        when(executorProvider.getIfAvailable()).thenReturn(executor);
        when(executor.execute(any(), any(), any(), any())).thenReturn(Map.of("id", "101", "success", true, "taskId", 101));
        when(eventBackbone.publishRuntime(any(), any(), any(), any(), any(), any()))
            .thenReturn(Map.of("eventId", "evt-1"));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:action:invoke");
            Map<String, Object> out = service().invoke("collab.task.complete", "1.0.0",
                args, "req-pending-ok", "classic", false, "HITL-ok", false);
            assertEquals("SUCCESS", out.get("status"));
            verify(invocationMapper).update(any(), any());
            verify(invocationMapper).updateById(pending);
            verify(invocationMapper, never()).insert(any(SysActionInvocation.class));
        }
    }

    @Test
    void invokePendingClaimLostReplaysOrReportsInProgress() throws Exception {
        Map<String, Object> m = manifest("collab.task.complete", "L3", true, false, true);
        activeDefinition("collab.task.complete", m);
        allowPolicy();
        Map<String, Object> args = Map.of("title", "季度复盘");
        SysActionInvocation pending = invocation(56L, "req-pending-lost", "PENDING_CONFIRMATION", args);
        SysActionInvocation settled = invocation(56L, "req-pending-lost", "SUCCESS", args);
        when(invocationMapper.update(any(), any())).thenReturn(0);
        when(executorProvider.getIfAvailable()).thenReturn(executor);
        when(hitlMapper.selectOne(any())).thenReturn(newHitl(56L, "collab.task.complete", "L3", "APPROVED", "HITL-ok"));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:action:invoke");
            when(invocationMapper.selectOne(any())).thenReturn(pending, settled);
            Map<String, Object> out1 = service().invoke("collab.task.complete", "1.0.0",
                args, "req-pending-lost", "classic", false, "HITL-ok", false);
            assertEquals("SUCCESS", out1.get("status"), "unexpected: " + out1);
            assertEquals(true, out1.get("idempotentReplay"));

            SysActionInvocation failed = invocation(56L, "req-pending-lost", "FAILED", args);
            when(invocationMapper.selectOne(any())).thenReturn(pending, failed);
            Map<String, Object> out2 = service().invoke("collab.task.complete", "1.0.0",
                args, "req-pending-lost", "classic", false, "HITL-ok", false);
            assertEquals("ACTION_IN_PROGRESS", out2.get("code"));
        }
    }

    @Test
    void invokeConfirmCodeInvalidOrRejectedDenies() throws Exception {
        Map<String, Object> m = manifest("collab.task.complete", "L3", true, false, true);
        activeDefinition("collab.task.complete", m);
        allowPolicy();
        when(invocationMapper.selectOne(any())).thenReturn(null);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:action:invoke");
            when(hitlMapper.selectOne(any())).thenReturn(null);
            Map<String, Object> invalid = service().invoke("collab.task.complete", "1.0.0",
                Map.of("title", "季度复盘"), "req-conf-invalid", "classic", false, "HITL-bad", false);
            assertEquals("CONFIRM_INVALID", invalid.get("code"));

            when(hitlMapper.selectOne(any()))
                .thenReturn(newHitl(57L, "collab.task.complete", "L3", "REJECTED", "HITL-rej"));
            Map<String, Object> rejected = service().invoke("collab.task.complete", "1.0.0",
                Map.of("title", "季度复盘"), "req-conf-rej", "classic", false, "HITL-rej", false);
            assertEquals("CONFIRM_REJECTED", rejected.get("code"));
            verify(executorProvider, never()).getIfAvailable();
        }
    }

    @Test
    void invokeConfirmCodeWaitingCreatesPendingInvocationAndHitl() throws Exception {
        Map<String, Object> m = manifest("collab.task.complete", "L3", true, false, true);
        activeDefinition("collab.task.complete", m);
        allowPolicy();
        when(invocationMapper.selectOne(any())).thenReturn(null);
        SysActionHitl waiting = newHitl(58L, "collab.task.complete", "L3", "WAIT_CONFIRM", "HITL-wait");
        when(hitlMapper.selectOne(any())).thenReturn(waiting);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:action:invoke");
            Map<String, Object> out = service().invoke("collab.task.complete", "1.0.0",
                Map.of("title", "季度复盘"), "req-conf-wait", "classic", false, "HITL-wait", false);
            assertEquals("PENDING_CONFIRMATION", out.get("status"));
            assertNotNull(out.get("confirmCard"));
            verify(hitlMapper).insert(any(SysActionHitl.class));
            verify(executorProvider, never()).getIfAvailable();
        }
    }

    @Test
    void invokePendingConfirmationWithoutCodeReturnsExistingPendingHitl() throws Exception {
        Map<String, Object> m = manifest("collab.task.complete", "L3", true, false, true);
        activeDefinition("collab.task.complete", m);
        allowPolicy();
        Map<String, Object> args = Map.of("title", "季度复盘");
        SysActionInvocation pending = invocation(59L, "req-pending-again", "PENDING_CONFIRMATION", args);
        when(invocationMapper.selectOne(any())).thenReturn(pending);
        SysActionHitl old = newHitl(59L, "collab.task.complete", "L3", "WAIT_CONFIRM", "HITL-old");
        when(hitlMapper.selectOne(any())).thenReturn(old);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:action:invoke");
            Map<String, Object> out = service().invoke("collab.task.complete", "1.0.0",
                args, "req-pending-again", "classic", false, null, false);
            assertEquals("PENDING_CONFIRMATION", out.get("status"));
            assertEquals(59L, out.get("hitlId"));
            verify(hitlMapper, never()).insert(any(SysActionHitl.class));
        }
    }

    // ==================== B-15 捕获事件分支 ====================

    @Test
    void invokeCapturedUndeclaredEventFailsInvocation() throws Exception {
        Map<String, Object> m = manifest("collab.task.create", "L1", false, false, true);
        activeDefinition("collab.task.create", m);
        allowPolicy();
        when(executorProvider.getIfAvailable()).thenReturn(executor);
        when(executor.execute(any(), any(), any(), any())).thenAnswer(inv -> {
            ActionGatewayExecutionScope.capture("UndeclaredEvent", "CollabTask", "101", "000000", Map.of("k", "v"));
            return Map.of("id", "101", "success", true, "taskId", 101);
        });
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:action:invoke");
            ServiceException ex = assertThrows(ServiceException.class, () -> service().invoke(
                "collab.task.create", "1.0.0", Map.of("title", "季度复盘"), "req-undeclared",
                "classic", false, null, false));
            assertTrue(ex.getMessage().contains("ACTION_EVENT_UNDECLARED"));
            verify(eventBackbone, never()).publishRuntime(any(), any(), any(), any(), any(), any());
        }
    }

    @Test
    void invokeCapturedEventWithoutBackboneFailsInvocation() throws Exception {
        Map<String, Object> m = manifest("collab.task.create", "L0", false, false, true);
        m.put("capability_type", "QUERY");
        activeDefinition("collab.task.create", m);
        allowPolicy();
        when(eventBackboneProvider.getIfAvailable()).thenReturn(null);
        when(executorProvider.getIfAvailable()).thenReturn(executor);
        when(executor.execute(any(), any(), any(), any())).thenAnswer(inv -> {
            ActionGatewayExecutionScope.capture("CollabTaskCreated", "CollabTask", "101", "000000", null);
            return Map.of("id", "101", "success", true, "taskId", 101);
        });
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:action:invoke");
            ServiceException ex = assertThrows(ServiceException.class, () -> service().invoke(
                "collab.task.create", "1.0.0", Map.of("title", "季度复盘"), "req-no-backbone-capture",
                "classic", false, null, false));
            assertTrue(ex.getMessage().contains("ACTION_EVENT_BACKBONE_UNAVAILABLE"));
        }
    }

    @Test
    void invokeCapturedEventsPublishedOnceEachWithDomainBody() throws Exception {
        Map<String, Object> m = manifest("collab.task.create", "L1", false, false, true);
        m.put("object_type", "");
        m.put("events", List.of("CollabTaskCreated", "CollabTaskNotified"));
        activeDefinition("collab.task.create", m);
        allowPolicy();
        when(executorProvider.getIfAvailable()).thenReturn(executor);
        when(executor.execute(any(), any(), any(), any())).thenAnswer(inv -> {
            ActionGatewayExecutionScope.capture("CollabTaskCreated", "CollabTask", "101", "000000",
                Map.of("title", "季度复盘", "nested", Map.of("a", List.of(1, 2))));
            ActionGatewayExecutionScope.capture("CollabTaskNotified", "", "", "000000", null);
            return Map.of("id", "101", "success", true, "taskId", 101);
        });
        when(eventBackbone.publishRuntime(any(), any(), any(), any(), any(), any()))
            .thenReturn(Map.of("eventId", "evt-1"), Map.of("eventId", "evt-2"));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:action:invoke");
            Map<String, Object> out = service().invoke("collab.task.create", "1.0.0",
                Map.of("title", "季度复盘"), "req-captured", "agent", true, null, false);
            assertEquals("SUCCESS", out.get("status"));
            assertEquals(List.of("CollabTaskCreated", "CollabTaskNotified"), out.get("eventsPublished"));
            ArgumentCaptor<String> types = ArgumentCaptor.forClass(String.class);
            ArgumentCaptor<String> aggTypes = ArgumentCaptor.forClass(String.class);
            ArgumentCaptor<String> aggIds = ArgumentCaptor.forClass(String.class);
            @SuppressWarnings("unchecked")
            ArgumentCaptor<Map<String, Object>> payloads = ArgumentCaptor.forClass(Map.class);
            verify(eventBackbone, times(2)).publishRuntime(types.capture(), eq("1.0.0"), aggTypes.capture(),
                aggIds.capture(), payloads.capture(), eq("req-captured"));
            assertEquals(List.of("CollabTaskCreated", "CollabTaskNotified"), types.getAllValues());
            assertEquals("Action", aggTypes.getAllValues().get(1));
            assertEquals("101", aggIds.getAllValues().get(1));
            @SuppressWarnings("unchecked")
            Map<String, Object> body = (Map<String, Object>) payloads.getAllValues().get(0).get("body");
            assertEquals("季度复盘", body.get("title"));
            assertFalse(payloads.getAllValues().get(1).containsKey("body"));
        }
    }

    @Test
    void invokePublishFallbackWithEmptyObjectTypeAndNoEventId() throws Exception {
        Map<String, Object> m = manifest("collab.task.create", "L1", false, false, true);
        m.put("object_type", "");
        activeDefinition("collab.task.create", m);
        allowPolicy();
        when(executorProvider.getIfAvailable()).thenReturn(executor);
        when(executor.execute(any(), any(), any(), any())).thenReturn(Map.of("id", "101", "success", true, "taskId", 101));
        when(eventBackbone.publishRuntime(any(), any(), any(), any(), any(), any())).thenReturn(Map.of());
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:action:invoke");
            ActionGatewayActionService svc = service();
            Map<String, Object> out = svc.invoke("collab.task.create", "1.0.0",
                Map.of("title", "季度复盘"), "req-fallback", null, false, null, false);
            assertEquals("SUCCESS", out.get("status"));
            verify(eventBackbone).publishRuntime(eq("CollabTaskCreated"), eq("1.0.0"), eq("Action"),
                eq("101"), any(), eq("req-fallback"));
        }
    }

    @Test
    void invokeMasksListValuesAndReportsMaskedFields() throws Exception {
        Map<String, Object> m = manifest("collab.task.complete", "L0", false, false, true);
        activeDefinition("collab.task.complete", m);
        allowPolicy();
        Map<String, Object> obligations = new LinkedHashMap<>();
        obligations.put("maskFields", List.of("secret"));
        when(policyKernel.decideRuntime(any(), any())).thenReturn(policyDecision("ALLOW", obligations));
        when(policyKernel.fieldMaskRuntime(anyList())).thenReturn(Map.of("maskedFields", List.of("secret")));
        Map<String, Object> business = new LinkedHashMap<>();
        business.put("id", "101");
        business.put("success", true);
        business.put("taskId", 101);
        business.put("items", new ArrayList<>(List.of(Map.of("secret", "x"), Map.of("keep", "y"))));
        when(executorProvider.getIfAvailable()).thenReturn(executor);
        when(executor.execute(any(), any(), any(), any())).thenReturn(business);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:action:invoke");
            Map<String, Object> out = service().invoke("collab.task.complete", "1.0.0",
                Map.of("title", "季度复盘"), "req-mask-list", "classic", false, null, false);
            assertEquals("SUCCESS", out.get("status"));
            assertEquals(List.of("secret"), out.get("maskedFields"));
            @SuppressWarnings("unchecked")
            Map<String, Object> result = (Map<String, Object>) out.get("result");
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> items = (List<Map<String, Object>>) result.get("items");
            assertEquals("***", items.get(0).get("secret"));
            assertEquals("y", items.get(1).get("keep"));
        }
    }

    // ==================== 确认单 confirm ====================

    @Test
    void confirmRejectsMissingPermissionAndInvalidInputs() throws Exception {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant);
            ServiceException forbidden = assertThrows(ServiceException.class,
                () -> service().confirm(10L, "APPROVE", 2L, false));
            assertTrue(forbidden.getMessage().contains("ACTION_FORBIDDEN"));
        }
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:config:edit");
            ActionGatewayActionService svc = service();
            assertTrue(assertThrows(ServiceException.class, () -> svc.confirm(null, "APPROVE", 1L, false))
                .getMessage().contains("ACTION_HITL_REQUIRED"));
            assertTrue(assertThrows(ServiceException.class, () -> svc.confirm(10L, "MAYBE", 1L, false))
                .getMessage().contains("ACTION_DECISION_INVALID"));
            when(hitlMapper.selectById(10L)).thenReturn(null);
            assertTrue(assertThrows(ServiceException.class, () -> svc.confirm(10L, "APPROVE", 1L, false))
                .getMessage().contains("ACTION_HITL_NOT_FOUND"));
        }
    }

    @Test
    void confirmRejectAndEscalateTransitions() throws Exception {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:config:edit");
            SysActionHitl h1 = newHitl(64L, "collab.task.complete", "L2", "WAIT_CONFIRM", "HITL-64");
            when(hitlMapper.selectById(64L)).thenReturn(h1);
            Map<String, Object> rejected = service().confirm(64L, "REJECT", 100L, false);
            assertEquals("REJECTED", rejected.get("state"));

            SysActionHitl h2 = newHitl(65L, "collab.task.complete", "L2", "WAIT_CONFIRM", "HITL-65");
            when(hitlMapper.selectById(65L)).thenReturn(h2);
            Map<String, Object> escalated = service().confirm(65L, "ESCALATE", 100L, false);
            assertEquals("ESCALATED", escalated.get("state"));
            verify(hitlMapper).updateById(h1);
            verify(hitlMapper).updateById(h2);
        }
    }

    // ==================== 补偿错误分支 ====================

    private SysActionInvocation successInvocation(Map<String, Object> args) throws Exception {
        SysActionInvocation inv = new SysActionInvocation();
        inv.setInvocationId(9L);
        inv.setTenantId("000000");
        inv.setRequestKey("req-comp-1");
        inv.setActionCode("collab.task.complete");
        inv.setVersion("1.0.0");
        inv.setStatus("SUCCESS");
        inv.setParamsDigest(sha256(objectMapper.writeValueAsString(args)));
        return inv;
    }

    @Test
    void compensateRejectsMissingInvocationOrInvalidStatus() throws Exception {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:config:edit");
            ActionGatewayActionService svc = service();
            assertTrue(assertThrows(ServiceException.class, () -> svc.compensate(null, Map.of("taskId", 40)))
                .getMessage().contains("ACTION_INVOCATION_REQUIRED"));
            when(invocationMapper.selectOne(any())).thenReturn(null);
            assertTrue(assertThrows(ServiceException.class, () -> svc.compensate(9L, Map.of("taskId", 40)))
                .getMessage().contains("ACTION_INVOCATION_NOT_FOUND"));
            SysActionInvocation running = successInvocation(Map.of("taskId", 40));
            running.setStatus("EXECUTING");
            when(invocationMapper.selectOne(any())).thenReturn(running);
            assertTrue(assertThrows(ServiceException.class, () -> svc.compensate(9L, Map.of("taskId", 40)))
                .getMessage().contains("ACTION_COMPENSATE_INVALID"));
        }
    }

    @Test
    void compensateRejectsMissingManifestOrCompensation() throws Exception {
        Map<String, Object> args = Map.of("taskId", 40);
        SysActionInvocation inv = successInvocation(args);
        when(invocationMapper.selectOne(any())).thenReturn(inv);
        when(definitionMapper.selectOne(any())).thenReturn(null);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:config:edit");
            assertTrue(assertThrows(ServiceException.class, () -> service().compensate(9L, args))
                .getMessage().contains("ACTION_MANIFEST_NOT_FOUND"));
        }
        Map<String, Object> m = manifest("collab.task.complete", "L1", false, false, true);
        m.put("compensation", "");
        activeDefinition("collab.task.complete", m);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:config:edit");
            assertTrue(assertThrows(ServiceException.class, () -> service().compensate(9L, args))
                .getMessage().contains("ACTION_COMPENSATION_MISSING"));
        }
    }

    @Test
    void compensateWithoutExecutorFails() throws Exception {
        Map<String, Object> args = Map.of("taskId", 40);
        SysActionInvocation inv = successInvocation(args);
        when(invocationMapper.selectOne(any())).thenReturn(inv);
        activeDefinition("collab.task.complete", manifest("collab.task.complete", "L1", false, false, true));
        when(executorProvider.getIfAvailable()).thenReturn(null);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:config:edit");
            assertTrue(assertThrows(ServiceException.class, () -> service().compensate(9L, args))
                .getMessage().contains("ACTION_EXECUTOR_UNAVAILABLE"));
        }
    }

    // ==================== 审计 / 统计 ====================

    @Test
    void auditListsInvocationsAndStatsReportsTotals() throws Exception {
        SysActionInvocation row = invocation(91L, "req-audit-1", "SUCCESS", Map.of("taskId", 40));
        row.setCaller("classic");
        row.setAgentAllowed(false);
        row.setDurationMs(12);
        row.setTraceId("req-audit-1");
        row.setCreatedAt(LocalDateTime.now());
        when(invocationMapper.selectList(any())).thenReturn(List.of(row));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            authorize(login, tenant, "system:config:list");
            ActionGatewayActionService svc = service();
            Map<String, Object> audit = svc.audit("collab.task.complete", 500);
            assertEquals(1, audit.get("total"));
            assertEquals(false, audit.get("piiStored"));
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> items = (List<Map<String, Object>>) audit.get("items");
            assertEquals(91L, items.get(0).get("invocationId"));
            assertEquals("req-audit-1", items.get(0).get("traceId"));

            Map<String, Object> auditDefault = svc.audit(null, null);
            assertEquals(1, auditDefault.get("total"));

            Map<String, Object> stats = svc.stats();
            assertNotNull(stats.get("calls"));
            assertNotNull(stats.get("avgGatewayOverheadMs"));
            assertEquals(0.10, stats.get("budgetOverheadRatio"));
        }
    }

    // ==================== ActionGatewayExecutionScope ====================

    @Test
    void executionScopeCapturesNestedEventsAndNonMapBody() {
        assertFalse(ActionGatewayExecutionScope.capture("Outside", "A", "1", "000000", Map.of()));
        ActionGatewayExecutionScope.Scope outer = ActionGatewayExecutionScope.open();
        assertTrue(ActionGatewayExecutionScope.capture("OuterOne", "A", "1", "000000", Map.of("k", "v")));
        assertTrue(ActionGatewayExecutionScope.capture("OuterTwo", "A", "1", "000000", "raw-body"));
        ActionGatewayExecutionScope.Scope inner = ActionGatewayExecutionScope.open();
        assertTrue(ActionGatewayExecutionScope.capture("InnerOne", "B", "2", "000000", null));
        assertEquals(1, inner.events().size());
        inner.close();
        assertTrue(ActionGatewayExecutionScope.capture("OuterThree", "A", "1", "000000", "raw-2"));
        assertEquals(3, outer.events().size());
        ActionGatewayExecutionScope.CapturedEvent second = outer.events().get(1);
        assertEquals("raw-body", second.body().get("value"));
        assertTrue(outer.events().get(0).body().containsKey("k"));
        assertTrue(inner.events().get(0).body().isEmpty());
        outer.close();
        // 栈已清空后再 close 走空栈保护分支
        outer.close();
        assertFalse(ActionGatewayExecutionScope.capture("AfterClose", "A", "1", "000000", Map.of()));
    }
}
