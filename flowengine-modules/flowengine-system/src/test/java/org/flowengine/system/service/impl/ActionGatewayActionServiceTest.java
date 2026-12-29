package org.flowengine.system.service.impl;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.StdSerializer;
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
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** D1-03 Action Manifest / D1-05 Policy Kernel 决策门禁 / D1-04 Event Backbone 接线契约测试。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ActionGatewayActionServiceTest {

    @Mock SysActionDefinitionMapper definitionMapper;
    @Mock SysActionInvocationMapper invocationMapper;
    @Mock SysActionHitlMapper hitlMapper;
    @Mock ObjectProvider<ActionExecutorPort> executorProvider;
    @Mock ObjectProvider<PolicyKernelActionPort> policyKernelProvider;
    @Mock ObjectProvider<EventBackboneActionPort> eventBackboneProvider;
    @Mock PolicyKernelActionPort policyKernel;
    @Mock EventBackboneActionPort eventBackbone;
    @Mock ActionExecutorPort executor;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private ActionGatewayActionService service() {
        return new ActionGatewayActionService(definitionMapper, invocationMapper, hitlMapper,
            objectMapper, executorProvider, policyKernelProvider, eventBackboneProvider);
    }

    private void allowPolicy() {
        lenient().when(policyKernelProvider.getIfAvailable()).thenReturn(policyKernel);
        lenient().when(eventBackboneProvider.getIfAvailable()).thenReturn(eventBackbone);
        // 网关热路径复用已解析的登录用户，走带 LoginUser 的重载（Mockito mock 不会执行接口默认方法，必须显式打桩）
        lenient().when(policyKernel.decideRuntime(any(), any())).thenReturn(policyDecision("ALLOW", Map.of()));
        lenient().when(policyKernel.rbacCheckRuntime(any(), any(), any())).thenReturn(Map.of("allowed", true));
    }

    private static Map<String, Object> policyDecision(String decision, Map<String, Object> obligations) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("decisionId", 77L);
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
        m.put("permissions", new String[] {"system:action:invoke"});
        m.put("preconditions", new String[] {"tenant context present"});
        m.put("effects", new String[] {"CollabTask state mutated"});
        m.put("dry_run", true);
        m.put("input_schema", "spec/schema/action/collab.task.create.input.json");
        m.put("output_schema", "spec/schema/action/collab.task.create.output.json");
        m.put("idempotency", Map.of("strategy", "request_key", "ttl_seconds", 86400));
        m.put("compensation", "collab.task.unfinish");
        m.put("events", new String[] {"CollabTaskCreated"});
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

    @Test
    void l4WithoutHumanApprovalOrWithAgentMustFailManifestValidation() {
        ActionGatewayActionService svc = service();
        assertThrows(ServiceException.class, () -> svc.validateManifest("org.dept.delete", "1.0.0",
            manifest("org.dept.delete", "L4", true, false, false)));
        assertThrows(ServiceException.class, () -> svc.validateManifest("org.dept.delete", "1.0.0",
            manifest("org.dept.delete", "L4", true, true, true)));
        assertThrows(ServiceException.class, () -> svc.validateManifest("org.dept.delete", "1.0.0",
            manifest("org.dept.delete", "L3", false, false, true)));
    }

    @Test
    void schemaValidationEnforcesRequiredTypesAndAdditionalProperties() {
        Map<String, Object> m = manifest("collab.task.create", "L2", true, false, true);
        assertFalse(service().validateInput(m, Map.of()) == null);
        assertTrue(service().validateInput(m, Map.of("title", "季度复盘")) == null);
        assertFalse(service().validateInput(m, Map.of("title", "季度复盘", "evil", "x")) == null);
        assertFalse(service().validateInput(m, Map.of("title", 123)) == null);
    }

    @Test
    void l3WithoutConfirmationCreatesHitlAndNeverExecutes() throws Exception {
        Map<String, Object> m = manifest("org.dept.delete", "L4", true, true, false);
        activeDefinition("org.dept.delete", m);
        allowPolicy();
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:action:invoke"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> out = service().invoke("org.dept.delete", "1.0.0",
                Map.of("title", "删除部门"), "req-l4-1", "classic", false, null, false);
            assertEquals("PENDING_CONFIRMATION", out.get("status"));
            assertEquals("L4", out.get("risk"));
            assertEquals(true, out.get("dualReviewRequired"));
            assertTrue(String.valueOf(out.get("confirmCode")).startsWith("HITL-"));
            verify(hitlMapper).insert(any(SysActionHitl.class));
            verify(executorProvider, never()).getIfAvailable();
            verify(policyKernel).decideRuntime(any(), any());
        }
    }

    @Test
    void l4AgentAutoExecutionIsForbidden() throws Exception {
        Map<String, Object> m = manifest("org.dept.delete", "L4", true, true, false);
        activeDefinition("org.dept.delete", m);
        allowPolicy();
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:action:invoke"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> out = service().invoke("org.dept.delete", "1.0.0",
                Map.of("title", "删除部门"), "req-l4-agent", "agent", true, null, false);
            assertEquals("FAILED", out.get("status"));
            assertEquals("ACTION_AGENT_FORBIDDEN", out.get("code"));
        }
    }

    @Test
    void idempotentReplayDoesNotReExecuteBusiness() throws Exception {
        Map<String, Object> m = manifest("collab.task.complete", "L0", false, false, true);
        activeDefinition("collab.task.complete", m);
        allowPolicy();
        SysActionInvocation done = new SysActionInvocation();
        done.setTenantId("000000");
        done.setRequestKey("req-dup-1");
        done.setActionCode("collab.task.complete");
        done.setStatus("SUCCESS");
        done.setParamsDigest(sha256("{\"title\":\"季度复盘\"}"));
        when(invocationMapper.selectOne(any())).thenReturn(done);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:action:invoke"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> out = service().invoke("collab.task.complete", "1.0.0",
                Map.of("title", "季度复盘"), "req-dup-1", "classic", false, null, false);
            assertEquals("SUCCESS", out.get("status"));
            assertEquals(true, out.get("idempotentReplay"));
            verify(invocationMapper, never()).insert(any(SysActionInvocation.class));
        }
    }

    @Test
    void dryRunHasNoSideEffectsAndNoIdempotencyRecord() throws Exception {
        Map<String, Object> m = manifest("collab.task.complete", "L3", true, false, true);
        activeDefinition("collab.task.complete", m);
        allowPolicy();
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:action:invoke"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> out = service().invoke("collab.task.complete", "1.0.0",
                Map.of("title", "季度复盘"), "req-dry-1", "agent", true, null, true);
            assertEquals("DRY_RUN", out.get("status"));
            assertEquals(false, out.get("sideEffects"));
            assertEquals(false, out.get("idempotencyRecorded"));
            verify(hitlMapper, never()).insert(any(SysActionHitl.class));
            verify(invocationMapper, never()).insert(any(SysActionInvocation.class));
            verify(eventBackbone, never()).publishRuntime(any(), any(), any(), any(), any(), any());
        }
    }

    @Test
    void hitlConfirmAdvancesDualReviewAndRejectsExpired() throws Exception {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysActionHitl h = new SysActionHitl();
            h.setHitlId(10L);
            h.setTenantId("000000");
            h.setActionCode("org.dept.delete");
            h.setRisk("L4");
            h.setState("WAIT_CONFIRM");
            h.setExpireTime(LocalDateTime.now().plusHours(1));
            when(hitlMapper.selectById(10L)).thenReturn(h);
            Map<String, Object> step1 = service().confirm(10L, "APPROVE", 100L, true);
            assertEquals("WAIT_DUAL_REVIEW", step1.get("state"));
            assertThrows(ServiceException.class, () -> service().confirm(10L, "APPROVE", 100L, true));
            h.setState("WAIT_DUAL_REVIEW");
            Map<String, Object> step2 = service().confirm(10L, "APPROVE", 101L, true);
            assertEquals("APPROVED", step2.get("state"));
        }
    }

    /**
     * P0-1 安全回归：L4 双人复核必须由服务端按风险等级强制，不得被客户端 dualReview=false 降级。
     * 同一审批人二次批准仍拒绝，不同审批人二次批准才 APPROVED。
     */
    @Test
    void l4ConfirmCannotBeDowngradedByClientDualReviewFalse() throws Exception {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(LoginHelper::getUserId).thenReturn(100L);
            login.when(() -> LoginHelper.isSuperAdmin(anyLong())).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysActionHitl h = new SysActionHitl();
            h.setHitlId(12L);
            h.setTenantId("000000");
            h.setActionCode("org.dept.delete");
            h.setRisk("L4");
            h.setState("WAIT_CONFIRM");
            h.setExpireTime(LocalDateTime.now().plusHours(1));
            when(hitlMapper.selectById(12L)).thenReturn(h);

            Map<String, Object> step1 = service().confirm(12L, "APPROVE", 100L, false);
            assertEquals("WAIT_DUAL_REVIEW", step1.get("state"), "L4 首次批准必须进入双人复核");
            assertEquals(100L, h.getFirstApproverId());

            ServiceException same = assertThrows(ServiceException.class,
                () -> service().confirm(12L, "APPROVE", 100L, false));
            assertTrue(same.getMessage().contains("[ACTION_DUAL_REVIEW_REQUIRED]"));
            assertEquals("WAIT_DUAL_REVIEW", h.getState(), "同一审批人二次批准不得推进状态");

            Map<String, Object> step2 = service().confirm(12L, "APPROVE", 101L, false);
            assertEquals("APPROVED", step2.get("state"));
            assertEquals(101L, h.getSecondApproverId());
            assertNotNull(h.getApprove2At());
        }
    }

    /** P0-1 回归：非高风险（L2 且契约未要求人工审批）仍单人一次 APPROVED。 */
    @Test
    void nonHighRiskConfirmStillSingleApproval() throws Exception {
        activeDefinition("studio.page.patch", manifest("studio.page.patch", "L2", true, false, false));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(LoginHelper::getUserId).thenReturn(100L);
            login.when(() -> LoginHelper.isSuperAdmin(anyLong())).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysActionHitl h = new SysActionHitl();
            h.setHitlId(13L);
            h.setTenantId("000000");
            h.setActionCode("studio.page.patch");
            h.setRisk("L2");
            h.setState("WAIT_CONFIRM");
            h.setExpireTime(LocalDateTime.now().plusHours(1));
            when(hitlMapper.selectById(13L)).thenReturn(h);

            Map<String, Object> out = service().confirm(13L, "APPROVE", 100L, false);
            assertEquals("APPROVED", out.get("state"));
            assertEquals(100L, h.getFirstApproverId());
        }
    }

    /**
     * 回归（D1-03-02）：confirm 过期分支置 ESCALATED 后立即抛 ACTION_CONFIRM_EXPIRED，
     * 类级 @Transactional 会把同一事务内的 updateById 一起回滚，导致库里升级状态丢失。
     * 修复：ESCALATED 经 REQUIRES_NEW 的 escalateHitlInNewTransaction（self 代理）独立落库。
     */
    @Test
    void expiredConfirmEscalatesHitlThroughIndependentTransaction() throws Exception {
        java.lang.reflect.Method m = ActionGatewayActionService.class.getMethod(
            "escalateHitlInNewTransaction", Long.class, LocalDateTime.class);
        Transactional tx = AnnotatedElementUtils.findMergedAnnotation(m, Transactional.class);
        assertNotNull(tx, "escalateHitlInNewTransaction 必须声明事务边界");
        assertEquals(Propagation.REQUIRES_NEW, tx.propagation(), "ESCALATED 必须在独立事务落库");
        assertTrue(tx.rollbackFor().length > 0, "独立事务必须声明 rollbackFor");

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysActionHitl h = new SysActionHitl();
            h.setHitlId(20L);
            h.setTenantId("000000");
            h.setActionCode("org.dept.delete");
            h.setRisk("L4");
            h.setState("WAIT_CONFIRM");
            h.setExpireTime(LocalDateTime.now().minusMinutes(5));
            when(hitlMapper.selectById(20L)).thenReturn(h);
            ActionGatewayActionService svc = service();
            ActionGatewayActionService selfProxy = spy(svc);
            ReflectionTestUtils.setField(svc, "self", selfProxy);

            ServiceException ex = assertThrows(ServiceException.class,
                () -> svc.confirm(20L, "APPROVE", 100L, true));
            assertTrue(ex.getMessage().contains("ACTION_CONFIRM_EXPIRED"));
            // 必须走代理入口（独立事务）写 ESCALATED，而不是同类内直写本事务
            verify(selfProxy).escalateHitlInNewTransaction(eq(20L), any(LocalDateTime.class));
            ArgumentCaptor<SysActionHitl> cap = ArgumentCaptor.forClass(SysActionHitl.class);
            verify(hitlMapper).updateById(cap.capture());
            assertEquals("ESCALATED", cap.getValue().getState());
        }
    }

    /** 回归（D1-03-02）：携过期确认码 invoke 被拒（CONFIRM_EXPIRED），且确认单升级为 ESCALATED。 */
    @Test
    void expiredConfirmCodeInvokeDeniesAndEscalatesHitl() throws Exception {
        Map<String, Object> m = manifest("collab.task.complete", "L3", true, false, true);
        activeDefinition("collab.task.complete", m);
        allowPolicy();
        SysActionHitl expired = new SysActionHitl();
        expired.setHitlId(30L);
        expired.setTenantId("000000");
        expired.setActionCode("collab.task.complete");
        expired.setRisk("L3");
        expired.setConfirmCode("HITL-expired");
        expired.setState("WAIT_CONFIRM");
        expired.setExpireTime(LocalDateTime.now().minusMinutes(5));
        when(hitlMapper.selectOne(any())).thenReturn(expired);
        when(hitlMapper.selectById(30L)).thenReturn(expired);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:action:invoke"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ActionGatewayActionService svc = service();
            ActionGatewayActionService selfProxy = spy(svc);
            ReflectionTestUtils.setField(svc, "self", selfProxy);

            Map<String, Object> out = svc.invoke("collab.task.complete", "1.0.0",
                Map.of("title", "季度复盘"), "req-expired-confirm", "classic", false, "HITL-expired", false);
            assertEquals("FAILED", out.get("status"));
            assertEquals("CONFIRM_EXPIRED", out.get("code"));
            verify(selfProxy).escalateHitlInNewTransaction(eq(30L), any(LocalDateTime.class));
            ArgumentCaptor<SysActionHitl> cap = ArgumentCaptor.forClass(SysActionHitl.class);
            verify(hitlMapper).updateById(cap.capture());
            assertEquals("ESCALATED", cap.getValue().getState());
            verify(executorProvider, never()).getIfAvailable();
        }
    }

    /**
     * 回归：sys_action_definition 无该版本行、契约来自 spec/actions 时，显式 version 应回退到
     * spec 契约（仅当 spec 声明的 version 与请求版本一致才返回），不再误抛 ACTION_VERSION_NOT_FOUND。
     */
    @Test
    void explicitVersionFallsBackToSpecContractWhenDefinitionTableHasNoRow() throws Exception {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(definitionMapper.selectOne(any())).thenReturn(null);
            ActionGatewayActionService svc = service();
            seedSpecManifest(svc, manifest("collab.task.create", "L1", false, false, true));

            Map<String, Object> out = svc.manifest("collab.task.create", "1.0.0");
            assertEquals("collab.task.create", out.get("action"));
            assertEquals("1.0.0", out.get("version"));

            // 版本不一致仍必须按版本不存在拒绝，不得悄悄落到别的版本
            ServiceException ex = assertThrows(ServiceException.class,
                () -> svc.manifest("collab.task.create", "2.0.0"));
            assertTrue(ex.getMessage().contains("ACTION_NOT_FOUND"));
        }
    }

    /** 把 spec 契约放入 specManifests 并刷新加载时间戳，避免单测工作目录下读不到 spec/actions 目录。 */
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

    // ---------------- D1-05-01 Policy Kernel 决策门禁接线 ----------------

    @Test
    void policyDenialIsRejectedEvenWhenTraditionalRbacAllows() throws Exception {
        Map<String, Object> m = manifest("collab.task.complete", "L0", false, false, true);
        activeDefinition("collab.task.complete", m);
        allowPolicy();
        when(policyKernel.decideRuntime(any(), any())).thenReturn(policyDecision("DENY", Map.of()));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:action:invoke"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> out = service().invoke("collab.task.complete", "1.0.0",
                Map.of("title", "季度复盘"), "req-policy-deny", "classic", false, null, false);
            assertEquals("FAILED", out.get("status"));
            assertEquals("ACTION_POLICY_RBAC_MISMATCH", out.get("code"));
            verify(policyKernel).decideRuntime(any(), any());
            verify(executorProvider, never()).getIfAvailable();
        }
    }

    @Test
    void policyAllowWithRbacDenyIsExplicitlyRejected() throws Exception {
        Map<String, Object> m = manifest("collab.task.complete", "L0", false, false, true);
        activeDefinition("collab.task.complete", m);
        allowPolicy();
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user());
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> out = service().invoke("collab.task.complete", "1.0.0",
                Map.of("title", "季度复盘"), "req-rbac-deny", "classic", false, null, false);
            assertEquals("FAILED", out.get("status"));
            assertEquals("ACTION_POLICY_RBAC_MISMATCH", out.get("code"));
            verify(executorProvider, never()).getIfAvailable();
        }
    }

    @Test
    void kernelRbacCheckDisagreementIsExplicitlyRejected() throws Exception {
        Map<String, Object> m = manifest("collab.task.complete", "L0", false, false, true);
        activeDefinition("collab.task.complete", m);
        allowPolicy();
        when(policyKernel.rbacCheckRuntime(any(), any(), any())).thenReturn(Map.of("allowed", false));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:action:invoke"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> out = service().invoke("collab.task.complete", "1.0.0",
                Map.of("title", "季度复盘"), "req-kernel-rbac-deny", "classic", false, null, false);
            assertEquals("FAILED", out.get("status"));
            assertEquals("ACTION_POLICY_RBAC_MISMATCH", out.get("code"));
            verify(executorProvider, never()).getIfAvailable();
        }
    }

    @Test
    void missingPolicyKernelFailsClosed() throws Exception {
        Map<String, Object> m = manifest("collab.task.complete", "L0", false, false, true);
        activeDefinition("collab.task.complete", m);
        when(policyKernelProvider.getIfAvailable()).thenReturn(null);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:action:invoke"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> out = service().invoke("collab.task.complete", "1.0.0",
                Map.of("title", "季度复盘"), "req-policy-missing", "classic", false, null, false);
            assertEquals("FAILED", out.get("status"));
            assertEquals("ACTION_POLICY_UNAVAILABLE", out.get("code"));
            verify(executorProvider, never()).getIfAvailable();
        }
    }

    /**
     * P1-3 回归：manifest 声明多个权限码时，传统 hasAnyPermission 为 any-of；
     * 非超管用户仅拥有第 2 个权限码时，Policy Kernel 的 rbacCheck / 决策与 legacy 回退也必须一致放行，
     * 不得因只取首个权限码误报 ACTION_POLICY_RBAC_MISMATCH。
     */
    @Test
    void multiPermissionManifestAllowsUserOwningSecondPermission() throws Exception {
        Map<String, Object> m = manifest("collab.task.create", "L1", false, false, true);
        m.put("permissions", List.of("a:add", "a:edit"));
        activeDefinition("collab.task.create", m);
        lenient().when(policyKernelProvider.getIfAvailable()).thenReturn(policyKernel);
        lenient().when(eventBackboneProvider.getIfAvailable()).thenReturn(eventBackbone);
        when(policyKernel.rbacCheckRuntime(eq("a:add"), any(), any())).thenReturn(Map.of("allowed", false));
        when(policyKernel.rbacCheckRuntime(eq("a:edit"), any(), any())).thenReturn(Map.of("allowed", true));
        AtomicReference<String> requestedPermission = new AtomicReference<>();
        when(policyKernel.decideRuntime(any(), any())).thenAnswer(inv -> {
            @SuppressWarnings("unchecked")
            Map<String, Object> request = (Map<String, Object>) inv.getArgument(0);
            String perm = request == null ? null : String.valueOf(request.get("permission"));
            requestedPermission.set(perm);
            // 模拟 kernel legacy RBAC 回退：只对用户实际拥有的权限码放行
            return policyDecision("a:edit".equals(perm) ? "ALLOW" : "DENY", Map.of());
        });
        Map<String, Object> business = new LinkedHashMap<>();
        business.put("id", "101");
        business.put("title", "季度复盘");
        // 输出需满足 collab.task.create.output.json（B-03 运行态出参校验）
        business.put("success", true);
        business.put("taskId", 101);
        when(executorProvider.getIfAvailable()).thenReturn(executor);
        when(executor.execute(any(), any(), any(), any())).thenReturn(business);
        when(eventBackbone.publishRuntime(any(), any(), any(), any(), any(), any()))
            .thenReturn(Map.of("outboxId", 9L, "eventId", "evt-1", "status", "NEW"));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("a:edit"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> out = service().invoke("collab.task.create", "1.0.0",
                Map.of("title", "季度复盘"), "req-multi-perm-allow", "agent", true, null, false);
            assertEquals("SUCCESS", out.get("status"), "拥有第 2 个权限码不得被误拒: " + out);
            assertEquals("a:edit", requestedPermission.get(), "kernel 决策应使用用户实际命中的权限码");
            verify(policyKernel).decideRuntime(any(), any());
            verify(policyKernel).rbacCheckRuntime(eq("a:add"), any(), any());
            verify(policyKernel).rbacCheckRuntime(eq("a:edit"), any(), any());
        }
    }

    /** P1-3 回归：多权限 manifest 下非超管用户一个权限码都没有时仍必须拒绝。 */
    @Test
    void multiPermissionManifestStillDeniesUserOwningNone() throws Exception {
        Map<String, Object> m = manifest("collab.task.create", "L1", false, false, true);
        m.put("permissions", List.of("a:add", "a:edit"));
        activeDefinition("collab.task.create", m);
        lenient().when(policyKernelProvider.getIfAvailable()).thenReturn(policyKernel);
        lenient().when(eventBackboneProvider.getIfAvailable()).thenReturn(eventBackbone);
        when(policyKernel.rbacCheckRuntime(any(), any(), any())).thenReturn(Map.of("allowed", false));
        AtomicReference<String> requestedPermission = new AtomicReference<>();
        when(policyKernel.decideRuntime(any(), any())).thenAnswer(inv -> {
            @SuppressWarnings("unchecked")
            Map<String, Object> request = (Map<String, Object>) inv.getArgument(0);
            requestedPermission.set(request == null ? null : String.valueOf(request.get("permission")));
            return policyDecision("DENY", Map.of());
        });
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user());
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> out = service().invoke("collab.task.create", "1.0.0",
                Map.of("title", "季度复盘"), "req-multi-perm-deny", "agent", true, null, false);
            assertEquals("FAILED", out.get("status"));
            assertEquals("ACTION_FORBIDDEN", out.get("code"));
            assertEquals("a:add", requestedPermission.get(), "均未命中时回退首个权限码，保持旧行为");
            verify(policyKernel).decideRuntime(any(), any());
            verify(policyKernel).rbacCheckRuntime(eq("a:add"), any(), any());
            verify(policyKernel).rbacCheckRuntime(eq("a:edit"), any(), any());
            verify(executorProvider, never()).getIfAvailable();
        }
    }

    /** P1-3 回归：单权限 manifest 的既有核对与请求字段口径不变。 */
    @Test
    void singlePermissionManifestKeepsExistingRbacSemantics() throws Exception {
        Map<String, Object> m = manifest("collab.task.create", "L1", false, false, true);
        activeDefinition("collab.task.create", m);
        lenient().when(policyKernelProvider.getIfAvailable()).thenReturn(policyKernel);
        lenient().when(eventBackboneProvider.getIfAvailable()).thenReturn(eventBackbone);
        when(policyKernel.rbacCheckRuntime(eq("system:action:invoke"), any(), any()))
            .thenReturn(Map.of("allowed", true));
        AtomicReference<String> requestedPermission = new AtomicReference<>();
        when(policyKernel.decideRuntime(any(), any())).thenAnswer(inv -> {
            @SuppressWarnings("unchecked")
            Map<String, Object> request = (Map<String, Object>) inv.getArgument(0);
            requestedPermission.set(request == null ? null : String.valueOf(request.get("permission")));
            return policyDecision("ALLOW", Map.of());
        });
        Map<String, Object> business = new LinkedHashMap<>();
        business.put("id", "101");
        business.put("title", "季度复盘");
        // 输出需满足 collab.task.create.output.json（B-03 运行态出参校验）
        business.put("success", true);
        business.put("taskId", 101);
        when(executorProvider.getIfAvailable()).thenReturn(executor);
        when(executor.execute(any(), any(), any(), any())).thenReturn(business);
        when(eventBackbone.publishRuntime(any(), any(), any(), any(), any(), any()))
            .thenReturn(Map.of("outboxId", 9L, "eventId", "evt-1", "status", "NEW"));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:action:invoke"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> out = service().invoke("collab.task.create", "1.0.0",
                Map.of("title", "季度复盘"), "req-single-perm", "agent", true, null, false);
            assertEquals("SUCCESS", out.get("status"));
            assertEquals("system:action:invoke", requestedPermission.get());
            verify(policyKernel).decideRuntime(any(), any());
            verify(policyKernel).rbacCheckRuntime(eq("system:action:invoke"), any(), any());
        }
    }

    // ---------------- D1-04-01 Event Backbone 接线 ----------------

    @Test
    void allowedWriteActionMasksFieldsAndPublishesManifestEvents() throws Exception {
        Map<String, Object> m = manifest("collab.task.create", "L1", false, false, true);
        activeDefinition("collab.task.create", m);
        allowPolicy();
        Map<String, Object> obligations = new LinkedHashMap<>();
        obligations.put("maskFields", List.of("phone", "idCard"));
        obligations.put("dataScope", "DEPT");
        when(policyKernel.decideRuntime(any(), any())).thenReturn(policyDecision("ALLOW", obligations));
        when(policyKernel.fieldMaskRuntime(anyList())).thenReturn(Map.of(
            "maskedFields", List.of("phone"), "masked", true));
        Map<String, Object> business = new LinkedHashMap<>();
        business.put("id", "101");
        business.put("title", "季度复盘");
        // 输出需满足 collab.task.create.output.json（B-03 运行态出参校验）
        business.put("success", true);
        business.put("taskId", 101);
        business.put("phone", "13800000000");
        when(executorProvider.getIfAvailable()).thenReturn(executor);
        when(executor.execute(any(), any(), any(), any())).thenReturn(business);
        when(eventBackbone.publishRuntime(any(), any(), any(), any(), any(), any()))
            .thenReturn(Map.of("outboxId", 9L, "eventId", "evt-1", "status", "NEW"));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:action:invoke"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> out = service().invoke("collab.task.create", "1.0.0",
                Map.of("title", "季度复盘"), "req-evt-1", "agent", true, null, false);
            assertEquals("SUCCESS", out.get("status"));
            assertEquals("77", out.get("policyDecisionId"));
            assertEquals("collab.policy@1.0.0", out.get("policy"));
            assertEquals(List.of("phone"), out.get("maskedFields"));
            @SuppressWarnings("unchecked")
            Map<String, Object> result = (Map<String, Object>) out.get("result");
            assertEquals("***", result.get("phone"));
            assertEquals("季度复盘", result.get("title"));
            assertEquals(List.of("CollabTaskCreated"), out.get("eventsPublished"));
            verify(policyKernel).decideRuntime(any(), any());
            verify(policyKernel).rbacCheckRuntime(eq("system:action:invoke"), any(), any());
            verify(policyKernel).fieldMaskRuntime(eq(List.of("phone", "idCard")));
            verify(eventBackbone).publishRuntime(eq("CollabTaskCreated"), eq("1.0.0"), eq("CollabTask"),
                eq("101"), any(), eq("req-evt-1"));
            verify(invocationMapper).insert(any(SysActionInvocation.class));
        }
    }

    @Test
    void eventPublishFailureFailsInvocationInsteadOfSilentlySucceeding() throws Exception {
        Map<String, Object> m = manifest("collab.task.create", "L1", false, false, true);
        activeDefinition("collab.task.create", m);
        allowPolicy();
        when(policyKernel.decideRuntime(any(), any())).thenReturn(policyDecision("ALLOW", Map.of()));
        when(executorProvider.getIfAvailable()).thenReturn(executor);
        when(executor.execute(any(), any(), any(), any()))
            .thenReturn(Map.of("id", "101", "success", true, "taskId", 101));
        when(eventBackbone.publishRuntime(any(), any(), any(), any(), any(), any()))
            .thenThrow(new ServiceException("[EVENT_FORBIDDEN] boom"));
        List<String> statusAtInsert = new ArrayList<>();
        when(invocationMapper.insert(any(SysActionInvocation.class))).thenAnswer(inv -> {
            statusAtInsert.add(((SysActionInvocation) inv.getArgument(0)).getStatus());
            return 1;
        });
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:action:invoke"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class, () -> service().invoke(
                "collab.task.create", "1.0.0", Map.of("title", "季度复盘"), "req-evt-fail",
                "agent", true, null, false));
            assertTrue(ex.getMessage().contains("ACTION_EVENT_PUBLISH_FAILED"));
            verify(eventBackbone).publishRuntime(eq("CollabTaskCreated"), any(), any(), any(), any(), any());
            // 并发占位：先落 EXECUTING 占位，发布失败后同一行更新为 FAILED（不遗留 EXECUTING）
            verify(invocationMapper).insert(any(SysActionInvocation.class));
            assertEquals(List.of("EXECUTING"), statusAtInsert);
            org.mockito.ArgumentCaptor<SysActionInvocation> failedCap =
                org.mockito.ArgumentCaptor.forClass(SysActionInvocation.class);
            verify(invocationMapper).updateById(failedCap.capture());
            assertEquals("FAILED", failedCap.getValue().getStatus());
            assertTrue(String.valueOf(failedCap.getValue().getErrorMessage()).contains("ACTION_EVENT_PUBLISH_FAILED"));
        }
    }

    /**
     * 规范 §6.3 / §7.2 步骤 12 / B-03：运行态按 output_schema 强校验领域输出。
     * 领域执行器返回缺必填字段时必须抛 ACTION_OUTPUT_INVALID、落 FAILED 调用单（独立事务），且不发布任何事件。
     */
    @Test
    void outputViolatingSchemaFailsInvocationWithActionOutputInvalid() throws Exception {
        Map<String, Object> m = manifest("collab.task.create", "L1", false, false, true);
        activeDefinition("collab.task.create", m);
        allowPolicy();
        when(policyKernel.decideRuntime(any(), any())).thenReturn(policyDecision("ALLOW", Map.of()));
        when(executorProvider.getIfAvailable()).thenReturn(executor);
        // collab.task.create.output.json required: success(boolean), taskId(integer)；此处缺两字段
        when(executor.execute(any(), any(), any(), any())).thenReturn(Map.of("id", "101"));
        List<String> statusAtInsert = new ArrayList<>();
        when(invocationMapper.insert(any(SysActionInvocation.class))).thenAnswer(inv -> {
            statusAtInsert.add(((SysActionInvocation) inv.getArgument(0)).getStatus());
            return 1;
        });
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:action:invoke"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class, () -> service().invoke(
                "collab.task.create", "1.0.0", Map.of("title", "季度复盘"), "req-out-invalid",
                "agent", true, null, false));
            assertTrue(ex.getMessage().startsWith("[ACTION_OUTPUT_INVALID]"));
            assertTrue(ex.getMessage().contains("输出不符合 Schema"));
            assertTrue(ex.getMessage().contains("success"));
            // 输出校验在掩码/事件发布/成功审计/幂等成功之前：不得发布任何事件，也不得落 SUCCESS
            verify(eventBackbone, never()).publishRuntime(any(), any(), any(), any(), any(), any());
            verify(invocationMapper).insert(any(SysActionInvocation.class));
            assertEquals(List.of("EXECUTING"), statusAtInsert);
            ArgumentCaptor<SysActionInvocation> failedCap = ArgumentCaptor.forClass(SysActionInvocation.class);
            verify(invocationMapper).updateById(failedCap.capture());
            assertEquals("FAILED", failedCap.getValue().getStatus());
            assertTrue(String.valueOf(failedCap.getValue().getErrorMessage()).contains("ACTION_OUTPUT_INVALID"));
        }
    }

    /** 实体/VO 输出样例：模拟领域侧直接返回 POJO 列表而非 Map。 */
    public static class PojoOutputItem {
        private String id;
        private String name;

        public String getId() {
            return id;
        }

        public String getName() {
            return name;
        }
    }

    /**
     * 回归（2026-12-28 R3）：领域侧返回 POJO（实体/VO）列表时，validateOutput 必须先按 JSON 树归一化再校验，
     * 否则 matchesJsonType("object") 仅认 Map 会把对象数组误判为 ACTION_OUTPUT_INVALID。
     */
    @Test
    void outputValidationNormalizesPojoValuesToJsonTree() {
        Map<String, Object> m = manifest("app.classify.list", "L0", false, false, true);
        m.put("output_schema", "spec/schema/action/app.classify.list.output.json");
        PojoOutputItem item = new PojoOutputItem();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("success", true);
        data.put("items", List.of(item));
        data.put("count", 1);
        assertEquals(null, service().validateOutput(m, data));

        Map<String, Object> m2 = manifest("carousel.detail", "L0", false, false, true);
        m2.put("output_schema", "spec/schema/action/carousel.detail.output.json");
        Map<String, Object> data2 = new LinkedHashMap<>();
        data2.put("item", item);
        data2.put("dataReady", true);
        data2.put("sourceRefs", List.of("carousel#1"));
        assertEquals(null, service().validateOutput(m2, data2));

        // 归一化后仍必须拦截真正缺失的必填字段
        Map<String, Object> bad = new LinkedHashMap<>();
        bad.put("success", true);
        bad.put("items", List.of(item));
        assertTrue(service().validateOutput(m, bad) != null);
    }

    /**
     * 回归（2026-12-28 R3）：项目全局 Jackson 2 ObjectMapper 会把所有 Number 序列化为 String
     * （JacksonConfig 的 Number→String 模块）。validateOutput 必须使用纯 JSON 树 Mapper 归一化，
     * 否则 integer 字段（如 count）会被误判为 string。
     */
    @Test
    void outputValidationKeepsNumbersAsNumbersEvenWithNumberAsStringMapper() {
        ObjectMapper numberAsString = new ObjectMapper();
        SimpleModule module = new SimpleModule("TestNumberAsString");
        module.addSerializer(new StdSerializer<Number>(Number.class) {
            @Override
            public void serialize(Number value, JsonGenerator gen, SerializerProvider provider) throws IOException {
                gen.writeString(value.toString());
            }
        });
        numberAsString.registerModule(module);
        ActionGatewayActionService svc = new ActionGatewayActionService(definitionMapper, invocationMapper, hitlMapper,
            numberAsString, executorProvider, policyKernelProvider, eventBackboneProvider);
        Map<String, Object> m = manifest("app.classify.list", "L0", false, false, true);
        m.put("output_schema", "spec/schema/action/app.classify.list.output.json");
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("success", true);
        data.put("items", List.of(new PojoOutputItem()));
        data.put("count", 1);
        assertEquals(null, svc.validateOutput(m, data));
    }

    /**
     * 回归：内核执行失败时，网关不得「吞掉异常后返回 deny 再提交事务」。
     * 内核领域服务与网关同处一个事务，失败会把共享事务标记 rollback-only；
     * 若网关仍正常返回，提交阶段会抛 UnexpectedRollbackException，真实拒绝原因与失败审计双双丢失
     * （2026-12-25 实测：open.api.call 对不存在事件返回 AI_COMPAT_DELEGATE_FAILED）。
     * 正确行为：失败审计在独立事务落库，随后抛出带 ACTION_EXECUTION_FAILED 的异常让业务事务整体回滚。
     */
    @Test
    void kernelExecutionFailureMustThrowAfterAuditingInIndependentTransaction() throws Exception {
        Map<String, Object> m = manifest("collab.task.create", "L1", false, false, true);
        activeDefinition("collab.task.create", m);
        allowPolicy();
        when(policyKernel.decideRuntime(any(), any())).thenReturn(policyDecision("ALLOW", Map.of()));
        when(executorProvider.getIfAvailable()).thenReturn(executor);
        when(executor.execute(any(), any(), any(), any()))
            .thenThrow(new ServiceException("[EVENT_NOT_FOUND] 事件不存在: ghost"));
        List<String> statusAtInsert = new ArrayList<>();
        when(invocationMapper.insert(any(SysActionInvocation.class))).thenAnswer(inv -> {
            statusAtInsert.add(((SysActionInvocation) inv.getArgument(0)).getStatus());
            return 1;
        });
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:action:invoke"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class, () -> service().invoke(
                "collab.task.create", "1.0.0", Map.of("title", "季度复盘"), "req-exec-fail",
                "agent", true, null, false));
            assertTrue(ex.getMessage().contains("ACTION_EXECUTION_FAILED"));
            // 真实拒绝原因必须保留，不得被事务异常掩盖
            assertTrue(ex.getMessage().contains("EVENT_NOT_FOUND"));
            // 并发占位先落 EXECUTING，失败审计在同一条调用单上更新为 FAILED（不随业务事务回滚）
            verify(invocationMapper).insert(any(SysActionInvocation.class));
            assertEquals(List.of("EXECUTING"), statusAtInsert);
            org.mockito.ArgumentCaptor<SysActionInvocation> cap =
                org.mockito.ArgumentCaptor.forClass(SysActionInvocation.class);
            verify(invocationMapper).updateById(cap.capture());
            assertEquals("FAILED", cap.getValue().getStatus());
            assertTrue(String.valueOf(cap.getValue().getErrorMessage()).contains("EVENT_NOT_FOUND"));
            // 业务失败后不得继续发布事件
            verify(eventBackbone, never()).publishRuntime(any(), any(), any(), any(), any(), any());
        }
    }

    @Test
    void forbiddenDomainFailureIsWrappedAsActionForbiddenNotExecutionFailed() throws Exception {
        // G-03：领域守卫抛 [WORKFLOW_FORBIDDEN]（权限不足/越权）时，网关必须保留 403 语义，
        // 由控制器映射 HTTP 403，而不是统一包成 [ACTION_EXECUTION_FAILED]→422。
        Map<String, Object> m = manifest("collab.task.create", "L1", false, false, true);
        activeDefinition("collab.task.create", m);
        allowPolicy();
        when(policyKernel.decideRuntime(any(), any())).thenReturn(policyDecision("ALLOW", Map.of()));
        when(executorProvider.getIfAvailable()).thenReturn(executor);
        when(executor.execute(any(), any(), any(), any()))
            .thenThrow(new ServiceException("[WORKFLOW_FORBIDDEN] 无权操作该流程任务或任务不属于当前租户: T1"));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:action:invoke"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class, () -> service().invoke(
                "collab.task.create", "1.0.0", Map.of("title", "季度复盘"), "req-forbidden",
                "agent", true, null, false));
            assertTrue(ex.getMessage().contains("ACTION_FORBIDDEN"), ex.getMessage());
            assertTrue(ex.getMessage().contains("WORKFLOW_FORBIDDEN"), ex.getMessage());
            assertFalse(ex.getMessage().contains("ACTION_EXECUTION_FAILED"), ex.getMessage());
        }
    }

    @Test
    void ordinaryDomainFailureStillWrappedAsActionExecutionFailed() throws Exception {
        // 回归：非权限类执行失败仍为 [ACTION_EXECUTION_FAILED]（422），分类不得扩大化。
        Map<String, Object> m = manifest("collab.task.create", "L1", false, false, true);
        activeDefinition("collab.task.create", m);
        allowPolicy();
        when(policyKernel.decideRuntime(any(), any())).thenReturn(policyDecision("ALLOW", Map.of()));
        when(executorProvider.getIfAvailable()).thenReturn(executor);
        when(executor.execute(any(), any(), any(), any()))
            .thenThrow(new ServiceException("[EVENT_NOT_FOUND] 事件不存在: ghost"));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:action:invoke"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class, () -> service().invoke(
                "collab.task.create", "1.0.0", Map.of("title", "季度复盘"), "req-exec-fail-2",
                "agent", true, null, false));
            assertTrue(ex.getMessage().contains("ACTION_EXECUTION_FAILED"), ex.getMessage());
            assertTrue(ex.getMessage().contains("EVENT_NOT_FOUND"), ex.getMessage());
        }
    }

    @Test
    void writeActionWithoutEventBackboneIsRejectedBeforeExecution() throws Exception {
        Map<String, Object> m = manifest("collab.task.create", "L1", false, false, true);
        activeDefinition("collab.task.create", m);
        allowPolicy();
        when(policyKernel.decideRuntime(any(), any())).thenReturn(policyDecision("ALLOW", Map.of()));
        when(eventBackboneProvider.getIfAvailable()).thenReturn(null);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:action:invoke"));
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> out = service().invoke("collab.task.create", "1.0.0",
                Map.of("title", "季度复盘"), "req-no-backbone", "agent", true, null, false);
            assertEquals("FAILED", out.get("status"));
            assertEquals("ACTION_EVENT_BACKBONE_UNAVAILABLE", out.get("code"));
            verify(executorProvider, never()).getIfAvailable();
            verify(eventBackbone, never()).publishRuntime(any(), any(), any(), any(), any(), any());
        }
    }

    // ==================== 补偿契约（调用单只存摘要，不落 PII） ====================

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

    private void stubCompensateAuth(MockedStatic<LoginHelper> login, MockedStatic<TenantHelper> tenant) {
        login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
        login.when(LoginHelper::getUserId).thenReturn(1L);
        login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
        tenant.when(TenantHelper::getTenantId).thenReturn("000000");
    }

    @Test
    void compensateWithoutOriginalArgsMustBeRejected() throws Exception {
        Map<String, Object> args = Map.of("taskId", 40);
        when(invocationMapper.selectOne(any())).thenReturn(successInvocation(args));
        activeDefinition("collab.task.complete", manifest("collab.task.complete", "L1", false, false, true));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubCompensateAuth(login, tenant);
            ServiceException ex = assertThrows(ServiceException.class, () -> service().compensate(9L, Map.of()));
            assertTrue(ex.getMessage().contains("ACTION_COMPENSATION_ARGS_REQUIRED"));
            verify(executorProvider, never()).getIfAvailable();
        }
    }

    @Test
    void compensateWithMismatchedArgsMustBeRejected() throws Exception {
        Map<String, Object> args = Map.of("taskId", 40);
        when(invocationMapper.selectOne(any())).thenReturn(successInvocation(args));
        activeDefinition("collab.task.complete", manifest("collab.task.complete", "L1", false, false, true));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubCompensateAuth(login, tenant);
            ServiceException ex = assertThrows(ServiceException.class,
                () -> service().compensate(9L, Map.of("taskId", 41)));
            assertTrue(ex.getMessage().contains("ACTION_COMPENSATION_ARGS_MISMATCH"));
            verify(executorProvider, never()).getIfAvailable();
        }
    }

    @Test
    void compensateExecutesDeclaredCompensationAndFallsBackWhenVersionRowMissing() throws Exception {
        Map<String, Object> args = Map.of("taskId", 40);
        SysActionInvocation inv = successInvocation(args);
        when(invocationMapper.selectOne(any())).thenReturn(inv);
        // 精确版本行缺失（契约来自 spec/actions）→ 回退到 ACTIVE 定义，而不是抛 ACTION_VERSION_NOT_FOUND
        SysActionDefinition active = new SysActionDefinition();
        active.setTenantId("000000");
        active.setActionCode("collab.task.complete");
        active.setVersion("1.0.0");
        active.setStatus("ACTIVE");
        active.setManifestJson(objectMapper.writeValueAsString(
            manifest("collab.task.complete", "L1", false, false, true)));
        when(definitionMapper.selectOne(any())).thenReturn(null, active);
        when(executorProvider.getIfAvailable()).thenReturn(executor);
        when(executor.compensate(any(), any(), any(), any())).thenReturn(Map.of("success", true, "status", 3));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubCompensateAuth(login, tenant);
            Map<String, Object> out = service().compensate(9L, args);
            assertEquals("COMPENSATED", out.get("status"));
            assertEquals("collab.task.unfinish", out.get("compensation"));
            assertEquals(Boolean.TRUE, out.get("argsDigestVerified"));
            assertEquals("COMPENSATED", inv.getStatus());
            verify(executor).compensate(eq("collab.task.unfinish"), any(), eq("000000"), any());
            verify(invocationMapper).updateById(any(SysActionInvocation.class));
        }
    }

    // ==================== 20261227-chenweihua：经典 REST 本人受限自确认（R1-A） ====================

    private SysActionHitl pendingHitl(long hitlId, long invocationId, String risk) {
        SysActionHitl h = new SysActionHitl();
        h.setHitlId(hitlId);
        h.setTenantId("000000");
        h.setInvocationId(invocationId);
        h.setActionCode("studio.page.patch");
        h.setRisk(risk);
        h.setState("WAIT_CONFIRM");
        h.setExpireTime(LocalDateTime.now().plusHours(1));
        return h;
    }

    private SysActionInvocation pendingInvocation(long invocationId, String requestKey, String caller,
                                                   boolean agentAllowed, String status) {
        SysActionInvocation inv = new SysActionInvocation();
        inv.setInvocationId(invocationId);
        inv.setTenantId("000000");
        inv.setRequestKey(requestKey);
        inv.setCaller(caller);
        inv.setAgentAllowed(agentAllowed);
        inv.setStatus(status);
        return inv;
    }

    private void stubSelfConfirmLogin(MockedStatic<LoginHelper> login, MockedStatic<TenantHelper> tenant,
                                      String... perms) {
        login.when(LoginHelper::getLoginUser).thenReturn(user(perms));
        login.when(LoginHelper::getUserId).thenReturn(1L);
        login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
        tenant.when(TenantHelper::getTenantId).thenReturn("000000");
    }

    @Test
    void classicRestSelfConfirmAllowedForSameUserNonL4PendingInvocation() throws Exception {
        activeDefinition("studio.page.patch", manifest("studio.page.patch", "L2", true, false, false));
        when(hitlMapper.selectById(10L)).thenReturn(pendingHitl(10L, 900L, "L2"));
        when(invocationMapper.selectOne(any())).thenReturn(pendingInvocation(900L,
            "studio-rest:1:req-self", "studio-rest", false, "PENDING_CONFIRMATION"));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubSelfConfirmLogin(login, tenant, "studio:template:save");
            Map<String, Object> out = service().confirm(10L, "APPROVE", 1L, false);
            assertEquals("APPROVED", out.get("state"));
            assertEquals(10L, out.get("hitlId"));
            ArgumentCaptor<SysActionHitl> cap = ArgumentCaptor.forClass(SysActionHitl.class);
            verify(hitlMapper).updateById(cap.capture());
            assertEquals("APPROVED", cap.getValue().getState());
            assertEquals(1L, cap.getValue().getFirstApproverId());
        }
    }

    @Test
    void classicRestSelfConfirmRejectedWhenInvocationBelongsToAnotherUser() throws Exception {
        when(hitlMapper.selectById(10L)).thenReturn(pendingHitl(10L, 901L, "L2"));
        when(invocationMapper.selectOne(any())).thenReturn(pendingInvocation(901L,
            "studio-rest:2:req-other", "studio-rest", false, "PENDING_CONFIRMATION"));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubSelfConfirmLogin(login, tenant, "studio:template:save");
            ServiceException ex = assertThrows(ServiceException.class,
                () -> service().confirm(10L, "APPROVE", 1L, false));
            assertTrue(ex.getMessage().contains("ACTION_FORBIDDEN"));
            assertTrue(ex.getMessage().contains("缺少权限: system:config:edit"));
            verify(hitlMapper, never()).updateById(any(SysActionHitl.class));
        }
    }

    @Test
    void classicRestSelfConfirmRejectedForNonStudioRestCallerOrAgentInvocation() throws Exception {
        when(hitlMapper.selectById(10L)).thenReturn(pendingHitl(10L, 902L, "L2"));
        when(invocationMapper.selectOne(any())).thenReturn(
            pendingInvocation(902L, "studio-rest:1:req-ai", "ai-assistant", false, "PENDING_CONFIRMATION"),
            pendingInvocation(902L, "studio-rest:1:req-agent", "studio-rest", true, "PENDING_CONFIRMATION"),
            pendingInvocation(902L, "studio-rest:1:req-done", "studio-rest", false, "SUCCESS"));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubSelfConfirmLogin(login, tenant, "studio:template:save");
            for (int i = 0; i < 3; i++) {
                ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().confirm(10L, "APPROVE", 1L, false));
                assertTrue(ex.getMessage().contains("缺少权限: system:config:edit"));
            }
            verify(hitlMapper, never()).updateById(any(SysActionHitl.class));
        }
    }

    @Test
    void classicRestSelfConfirmStillRejectedForL4AndHumanApprovalManifest() throws Exception {
        ServiceException l4 = assertRejectedConfirm(pendingHitl(10L, 903L, "L4"),
            pendingInvocation(903L, "studio-rest:1:req-l4", "studio-rest", false, "PENDING_CONFIRMATION"),
            null);
        assertTrue(l4.getMessage().contains("缺少权限: system:config:edit"));

        ServiceException approval = assertRejectedConfirm(pendingHitl(11L, 904L, "L2"),
            pendingInvocation(904L, "studio-rest:1:req-approval", "studio-rest", false, "PENDING_CONFIRMATION"),
            manifest("studio.page.patch", "L2", true, true, false));
        assertTrue(approval.getMessage().contains("缺少权限: system:config:edit"));
    }

    private ServiceException assertRejectedConfirm(SysActionHitl h, SysActionInvocation inv,
                                                   Map<String, Object> activeManifest) throws Exception {
        when(hitlMapper.selectById(h.getHitlId())).thenReturn(h);
        lenient().when(invocationMapper.selectOne(any())).thenReturn(inv);
        if (activeManifest != null) {
            activeDefinition("studio.page.patch", activeManifest);
        }
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            stubSelfConfirmLogin(login, tenant, "studio:template:save");
            ServiceException ex = assertThrows(ServiceException.class,
                () -> service().confirm(h.getHitlId(), "APPROVE", 1L, false));
            verify(hitlMapper, never()).updateById(any(SysActionHitl.class));
            return ex;
        }
    }

    private static String sha256(String s) throws Exception {
        java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
        return java.util.HexFormat.of().formatHex(md.digest(s.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }
}
