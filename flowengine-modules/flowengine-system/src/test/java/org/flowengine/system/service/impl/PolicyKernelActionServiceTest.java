package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysPolicyDecisionLog;
import org.flowengine.system.domain.SysPolicyDefinition;
import org.flowengine.system.mapper.SysPolicyDecisionLogMapper;
import org.flowengine.system.mapper.SysPolicyDefinitionMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * D1-05-01 / D1-05-02：Policy Kernel 单元测试。
 *
 * <p>覆盖：DSL 运算符（EQ/NE/EXISTS/IN/NOT_IN/CONTAINS/GTE/LTE 与 AND 组合）、
 * 双人审批（创建人自审/同一审批人重复审批拒绝、两个不同审批人激活）、
 * 策略冲突（同优先级相反 effect 且 action 重叠）、回滚（旧版本重新激活并把当前 ACTIVE 置 DEPRECATED）、
 * legacy RBAC 兼容回退（allow/deny 与 dataScope）、红队越权（非配置管理员调用管理面拒绝、
 * 非超管敏感字段脱敏、伪造 resource 不改变数据范围）。</p>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@Tag("dev")
@Tag("local")
class PolicyKernelActionServiceTest {

    @Mock SysPolicyDefinitionMapper policyMapper;
    @Mock SysPolicyDecisionLogMapper logMapper;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AtomicReference<LoginUser> currentUser = new AtomicReference<>();
    private final AtomicLong superAdminId = new AtomicLong(-1L);
    private MockedStatic<LoginHelper> login;
    private MockedStatic<TenantHelper> tenant;

    private PolicyKernelActionService service() {
        return new PolicyKernelActionService(policyMapper, logMapper, objectMapper);
    }

    @BeforeEach
    void setUp() {
        login = mockStatic(LoginHelper.class);
        tenant = mockStatic(TenantHelper.class);
        login.when(LoginHelper::getLoginUser).thenAnswer(inv -> currentUser.get());
        login.when(LoginHelper::getUserId).thenAnswer(inv -> {
            LoginUser u = currentUser.get();
            return u == null ? null : u.getUserId();
        });
        tenant.when(TenantHelper::getTenantId).thenReturn("000000");
    }

    @AfterEach
    void tearDown() {
        if (login != null) {
            login.close();
        }
        if (tenant != null) {
            tenant.close();
        }
    }

    private void setUser(long userId, boolean superAdmin, String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(userId);
        u.setTenantId("000000");
        u.setDeptId(103L);
        u.setMenuPermission(Set.of(perms));
        u.setRolePermission(Set.of());
        currentUser.set(u);
        superAdminId.set(superAdmin ? userId : -1L);
        login.when(() -> LoginHelper.isSuperAdmin(userId)).thenReturn(superAdmin);
    }

    private static SysPolicyDefinition policy(long policyId, String code, String version, String status,
                                              String effect, int priority, String dslJson,
                                              Long createdBy, Long approvedBy1, Long approvedBy2) {
        SysPolicyDefinition p = new SysPolicyDefinition();
        p.setPolicyId(policyId);
        p.setTenantId("000000");
        p.setCode(code);
        p.setVersion(version);
        p.setStatus(status);
        p.setEffect(effect);
        p.setPriority(priority);
        p.setDslJson(dslJson);
        p.setCreatedBy(createdBy);
        p.setApprovedBy1(approvedBy1);
        p.setApprovedBy2(approvedBy2);
        return p;
    }

    // ---------------------------------------------------------------- DSL 运算符

    private boolean evaluate(String dslJson, Map<String, Object> facts) {
        setUser(1L, true);
        SysPolicyDefinition p = policy(1L, "dsl.probe", "1.0.0", "ACTIVE", "ALLOW", 100, dslJson, 1L, null, null);
        when(policyMapper.selectOne(any())).thenReturn(p);
        Map<String, Object> out = service().test("dsl.probe", "1.0.0", facts);
        assertEquals("ALLOW", out.get("effect"));
        return Boolean.TRUE.equals(out.get("matched"));
    }

    @Test
    void dslOperatorsEvaluateCorrectlyAcrossAllSupportedOps() {
        // EQ / NE
        String eq = "{\"actions\":[\"x\"],\"conditions\":[{\"fact\":\"deptId\",\"op\":\"EQ\",\"value\":103}]}";
        assertTrue(evaluate(eq, Map.of("deptId", 103)));
        assertFalse(evaluate(eq, Map.of("deptId", 104)));

        String ne = "{\"actions\":[\"x\"],\"conditions\":[{\"fact\":\"deptId\",\"op\":\"NE\",\"value\":103}]}";
        assertTrue(evaluate(ne, Map.of("deptId", 104)));
        assertFalse(evaluate(ne, Map.of("deptId", 103)));

        // EXISTS
        String exists = "{\"actions\":[\"x\"],\"conditions\":[{\"fact\":\"approver\",\"op\":\"EXISTS\"}]}";
        assertTrue(evaluate(exists, Map.of("approver", "alice")));
        assertFalse(evaluate(exists, Map.of()));

        // IN / NOT_IN
        String in = "{\"actions\":[\"x\"],\"conditions\":[{\"fact\":\"deptId\",\"op\":\"IN\",\"value\":[101,103]}]}";
        assertTrue(evaluate(in, Map.of("deptId", 103)));
        assertFalse(evaluate(in, Map.of("deptId", 105)));

        String notIn = "{\"actions\":[\"x\"],\"conditions\":[{\"fact\":\"deptId\",\"op\":\"NOT_IN\",\"value\":[101,103]}]}";
        assertTrue(evaluate(notIn, Map.of("deptId", 105)));
        assertFalse(evaluate(notIn, Map.of("deptId", 103)));

        // CONTAINS
        String contains = "{\"actions\":[\"x\"],\"conditions\":[{\"fact\":\"title\",\"op\":\"CONTAINS\",\"value\":\"采购\"}]}";
        assertTrue(evaluate(contains, Map.of("title", "季度采购复盘")));
        assertFalse(evaluate(contains, Map.of("title", "季度复盘")));

        // GTE / LTE（含非数字时的 fail-closed）
        String gte = "{\"actions\":[\"x\"],\"conditions\":[{\"fact\":\"amount\",\"op\":\"GTE\",\"value\":1000}]}";
        assertTrue(evaluate(gte, Map.of("amount", 1000)));
        assertFalse(evaluate(gte, Map.of("amount", 999)));
        assertFalse(evaluate(gte, Map.of("amount", "not-a-number")));

        String lte = "{\"actions\":[\"x\"],\"conditions\":[{\"fact\":\"amount\",\"op\":\"LTE\",\"value\":1000}]}";
        assertTrue(evaluate(lte, Map.of("amount", 500)));
        assertFalse(evaluate(lte, Map.of("amount", 1001)));

        // 未知运算符 fail-closed；缺省 op 按 EQ 处理
        String unknown = "{\"actions\":[\"x\"],\"conditions\":[{\"fact\":\"deptId\",\"op\":\"REGEX\",\"value\":\"103\"}]}";
        assertFalse(evaluate(unknown, Map.of("deptId", 103)));
        String defaultEq = "{\"actions\":[\"x\"],\"conditions\":[{\"fact\":\"deptId\",\"value\":103}]}";
        assertTrue(evaluate(defaultEq, Map.of("deptId", 103)));

        // 多条件 AND：任一不满足即不匹配
        String and = "{\"actions\":[\"x\"],\"conditions\":["
            + "{\"fact\":\"deptId\",\"op\":\"IN\",\"value\":[101,103]},"
            + "{\"fact\":\"amount\",\"op\":\"GTE\",\"value\":100}]}";
        assertTrue(evaluate(and, Map.of("deptId", 103, "amount", 100)));
        assertFalse(evaluate(and, Map.of("deptId", 103, "amount", 99)));
        assertFalse(evaluate(and, Map.of("deptId", 105, "amount", 100)));
    }

    // ---------------------------------------------------------------- 双人审批

    @Test
    void dualApprovalRejectsSelfApprovalAndSameApproverThenActivatesOnSecondDistinctApprover() {
        SysPolicyDefinition p = policy(1L, "dual.probe", "1.0.0", "DRAFT", "ALLOW", 100,
            "{\"actions\":[\"dual.action\"]}", 1L, null, null);
        when(policyMapper.selectOne(any())).thenReturn(p);
        when(policyMapper.selectList(any())).thenReturn(List.of());
        when(policyMapper.updateById(any(SysPolicyDefinition.class))).thenReturn(1);
        when(logMapper.insert(any(SysPolicyDecisionLog.class))).thenReturn(1);

        // 创建人提交
        setUser(1L, false, "system:config:edit");
        Map<String, Object> submitted = service().submit("dual.probe", "1.0.0");
        assertEquals("PENDING_APPROVAL", submitted.get("status"));

        // 创建人自审必须拒绝
        ServiceException self = assertThrows(ServiceException.class,
            () -> service().approve("dual.probe", "1.0.0"));
        assertTrue(self.getMessage().contains("POLICY_DUAL_APPROVAL_REQUIRED"));

        // 审批人 A：第一票
        setUser(2L, false, "system:config:edit");
        Map<String, Object> first = service().approve("dual.probe", "1.0.0");
        assertEquals(1, first.get("pendingApprovals"));
        assertEquals("PENDING_APPROVAL", first.get("status"));
        assertEquals(2L, first.get("approvedBy1"));

        // 同一审批人重复审批必须拒绝
        ServiceException same = assertThrows(ServiceException.class,
            () -> service().approve("dual.probe", "1.0.0"));
        assertTrue(same.getMessage().contains("POLICY_DUAL_APPROVAL_REQUIRED"));

        // 审批人 B：第二票，激活
        setUser(3L, false, "system:config:edit");
        Map<String, Object> second = service().approve("dual.probe", "1.0.0");
        assertEquals(0, second.get("pendingApprovals"));
        assertEquals("ACTIVE", second.get("status"));
        assertEquals(3L, second.get("approvedBy2"));
        assertNotNull(second.get("activatedAt"));
    }

    @Test
    void createDraftValidatesVersionEffectAndDslThenPersistsDraft() {
        setUser(1L, false, "system:config:edit");
        when(policyMapper.selectCount(any())).thenReturn(0L);
        when(policyMapper.insert(any(SysPolicyDefinition.class))).thenReturn(1);

        assertThrows(ServiceException.class, () -> service().createDraft("p", "1.0", 100, "ALLOW",
            Map.of("actions", List.of("x"))));
        assertThrows(ServiceException.class, () -> service().createDraft("p", "1.0.0", 100, "MAYBE",
            Map.of("actions", List.of("x"))));
        assertThrows(ServiceException.class, () -> service().createDraft("p", "1.0.0", 100, "ALLOW",
            Map.of()));

        Map<String, Object> created = service().createDraft("p", "1.0.0", null, "DENY",
            Map.of("actions", List.of("x"), "conditions", List.of()));
        assertEquals("DRAFT", created.get("status"));
        assertEquals(100, created.get("priority"));
        assertEquals("DENY", created.get("effect"));
        assertNotNull(created.get("checksum"));
        verify(policyMapper).insert(any(SysPolicyDefinition.class));
    }

    // ---------------------------------------------------------------- 策略冲突

    @Test
    void conflictDetectionReportsOnlyOverlappingSamePriorityOppositeEffects() {
        setUser(1L, true);
        SysPolicyDefinition allow = policy(1L, "allow.x", "1.0.0", "ACTIVE", "ALLOW", 100,
            "{\"actions\":[\"x\"]}", 1L, 2L, 3L);
        SysPolicyDefinition denySamePriority = policy(2L, "deny.x", "1.0.0", "ACTIVE", "DENY", 100,
            "{\"actions\":[\"x\",\"y\"]}", 1L, 2L, 3L);
        SysPolicyDefinition denyLowerPriority = policy(3L, "deny.x.low", "1.0.0", "ACTIVE", "DENY", 50,
            "{\"actions\":[\"x\"]}", 1L, 2L, 3L);
        when(policyMapper.selectList(any())).thenReturn(List.of(allow, denySamePriority, denyLowerPriority));

        List<Map<String, Object>> conflicts = service().conflicts();
        assertEquals(1, conflicts.size());
        Map<String, Object> c = conflicts.get(0);
        assertEquals("EFFECT_CONFLICT", c.get("type"));
        assertEquals(100, c.get("priority"));
        assertEquals(Set.of("x"), c.get("action"));
        assertEquals("allow.x@1.0.0:ALLOW", c.get("left"));
        assertEquals("deny.x@1.0.0:DENY", c.get("right"));
    }

    // ---------------------------------------------------------------- 回滚

    @Test
    void rollbackReactivatesApprovedVersionAndDeprecatesCurrentActive() {
        SysPolicyDefinition v1 = policy(10L, "rb.probe", "1.0.0", "DEPRECATED", "ALLOW", 100,
            "{\"actions\":[\"rb.action\"]}", 1L, 2L, 3L);
        SysPolicyDefinition v2 = policy(11L, "rb.probe", "2.0.0", "ACTIVE", "DENY", 100,
            "{\"actions\":[\"rb.action\"]}", 1L, 2L, 3L);
        when(policyMapper.selectOne(any())).thenReturn(v1);
        when(policyMapper.selectList(any())).thenReturn(List.of(v2));
        when(policyMapper.updateById(any(SysPolicyDefinition.class))).thenReturn(1);
        setUser(1L, false, "system:config:edit");

        Map<String, Object> out = service().rollback("rb.probe", "1.0.0");
        assertEquals("ACTIVE", out.get("status"));
        assertEquals("DEPRECATED", v2.getStatus());
        assertNotNull(v1.getActivatedAt());
        verify(policyMapper, org.mockito.Mockito.atLeastOnce()).updateById(v2);
        verify(policyMapper, org.mockito.Mockito.atLeastOnce()).updateById(v1);

        // DRAFT / PENDING_APPROVAL 未审批版本不可回滚
        SysPolicyDefinition draft = policy(12L, "rb.probe", "3.0.0", "DRAFT", "ALLOW", 100,
            "{\"actions\":[\"rb.action\"]}", 1L, null, null);
        when(policyMapper.selectOne(any())).thenReturn(draft);
        ServiceException ex = assertThrows(ServiceException.class,
            () -> service().rollback("rb.probe", "3.0.0"));
        assertTrue(ex.getMessage().contains("POLICY_ROLLBACK_FORBIDDEN"));
    }

    // ---------------------------------------------------------------- 决策与决策日志

    @Test
    void decideDenyOverridesLowerPriorityAllowAndWritesDecisionLog() {
        SysPolicyDefinition allow = policy(1L, "allow.action", "1.0.0", "ACTIVE", "ALLOW", 50,
            "{\"actions\":[\"decide.probe\"]}", 1L, 2L, 3L);
        SysPolicyDefinition deny = policy(2L, "deny.action", "1.0.0", "ACTIVE", "DENY", 100,
            "{\"actions\":[\"decide.probe\"]}", 1L, 2L, 3L);
        when(policyMapper.selectList(any())).thenReturn(List.of(allow, deny));
        when(logMapper.insert(any(SysPolicyDecisionLog.class))).thenReturn(1);
        setUser(1L, true);

        Map<String, Object> out = service().decide(new LinkedHashMap<>(Map.of(
            "action", "decide.probe", "permission", "system:config:list",
            "resourceType", "Probe", "resourceId", "res-1", "correlationId", "corr-deny-1")));
        assertEquals("DENY", out.get("decision"));
        assertEquals("policy denied", out.get("reason"));
        assertEquals("deny.action@1.0.0", out.get("policy"));
        assertEquals("corr-deny-1", out.get("correlationId"));
        ArgumentCaptor<SysPolicyDecisionLog> cap = ArgumentCaptor.forClass(SysPolicyDecisionLog.class);
        verify(logMapper).insert(cap.capture());
        SysPolicyDecisionLog log = cap.getValue();
        assertEquals("DENY", log.getDecision());
        assertEquals("deny.action", log.getPolicyCode());
        assertEquals("decide.probe", log.getAction());
        assertEquals(1L, log.getSubjectId());
        assertNotNull(log.getLatencyUs());
        assertEquals("corr-deny-1", log.getCorrelationId());
    }

    @Test
    void decideAllowIssuesCapabilityTokenBoundToActionAndResource() {
        SysPolicyDefinition allow = policy(1L, "allow.cap", "1.0.0", "ACTIVE", "ALLOW", 100,
            "{\"actions\":[\"cap.probe\"],\"obligations\":{\"maskFields\":[\"phone\"],\"dataScope\":\"DEPT\"}}",
            1L, 2L, 3L);
        when(policyMapper.selectList(any())).thenReturn(List.of(allow));
        when(logMapper.insert(any(SysPolicyDecisionLog.class))).thenReturn(1);
        setUser(1L, true);

        Map<String, Object> out = service().decide(new LinkedHashMap<>(Map.of(
            "action", "cap.probe", "permission", "system:config:list",
            "resourceId", "res-9")));
        assertEquals("ALLOW", out.get("decision"));
        String token = String.valueOf(out.get("capabilityToken"));
        assertTrue(token.startsWith("cap_"));
        @SuppressWarnings("unchecked")
        Map<String, Object> obligations = (Map<String, Object>) out.get("obligations");
        assertEquals(List.of("phone"), obligations.get("maskFields"));

        ArgumentCaptor<SysPolicyDecisionLog> cap = ArgumentCaptor.forClass(SysPolicyDecisionLog.class);
        verify(logMapper).insert(cap.capture());
        SysPolicyDecisionLog row = cap.getValue();
        row.setDecisionId(321L);
        row.setCapabilityToken(token);
        row.setDecision("ALLOW");
        row.setResourceId("res-9");
        row.setTokenExpiresAt(java.time.LocalDateTime.now().plusMinutes(5));
        when(logMapper.selectOne(any())).thenReturn(row);

        assertTrue((Boolean) service().verifyToken(token, "cap.probe", "res-9").get("valid"));
        assertFalse((Boolean) service().verifyToken(token, "other.action", "res-9").get("valid"));
        assertFalse((Boolean) service().verifyToken(token, "cap.probe", "other-res").get("valid"));
        // 伪造 token 在库里查不到记录（mock 查询返回 null）
        when(logMapper.selectOne(any())).thenReturn(null);
        assertFalse((Boolean) service().verifyToken("cap_forged", "cap.probe", "res-9").get("valid"));

        row.setTokenExpiresAt(java.time.LocalDateTime.now().minusMinutes(1));
        when(logMapper.selectOne(any())).thenReturn(row);
        assertFalse((Boolean) service().verifyToken(token, "cap.probe", "res-9").get("valid"));
    }

    // ---------------------------------------------------------------- legacy RBAC parity 与红队越权

    @Test
    void legacyRbacParityFallsBackToMenuPermissionsAndWritesDecisionLog() {
        when(policyMapper.selectList(any())).thenReturn(List.of());
        when(logMapper.insert(any(SysPolicyDecisionLog.class))).thenReturn(1);

        // 非超管，仅持有 system:action:invoke
        setUser(2L, false, "system:action:invoke");
        Map<String, Object> allow = service().decideRuntime(new LinkedHashMap<>(Map.of(
            "action", "collab.task.complete", "permission", "system:action:invoke", "correlationId", "req-1")));
        assertEquals("ALLOW", allow.get("decision"));
        assertEquals("legacy_rbac_allow", allow.get("reason"));
        assertEquals("legacy.rbac@1.0.0", allow.get("policy"));
        @SuppressWarnings("unchecked")
        Map<String, Object> obligations = (Map<String, Object>) allow.get("obligations");
        assertEquals("DEPT", obligations.get("dataScope"));
        assertTrue(String.valueOf(allow.get("capabilityToken")).startsWith("cap_"));

        Map<String, Object> deny = service().decideRuntime(new LinkedHashMap<>(Map.of(
            "action", "collab.task.delete", "permission", "system:user:remove")));
        assertEquals("DENY", deny.get("decision"));
        assertEquals("legacy_rbac_deny", deny.get("reason"));

        // 运行时 rbacCheck 与 legacy 一致；伪造 resource 不能改变数据范围
        Map<String, Object> rbac = service().rbacCheckRuntime("system:action:invoke", Map.of(
            "deptId", 1L, "dataScope", "ALL", "ownerId", 1L));
        assertEquals(Boolean.TRUE, rbac.get("allowed"));
        assertEquals("DEPT", rbac.get("dataScope"));
        assertEquals(103L, rbac.get("deptId"));
        assertEquals(Boolean.TRUE, rbac.get("frontendHiddenNotBoundary"));

        // 超管：无菜单权限也放行且 dataScope=ALL
        setUser(1L, true);
        Map<String, Object> adminRbac = service().rbacCheckRuntime("anything:at:all", Map.of());
        assertEquals(Boolean.TRUE, adminRbac.get("allowed"));
        assertEquals("ALL", adminRbac.get("dataScope"));
    }

    @Test
    void redTeamNonAdminCannotCallControlPlaneOrEscalatePermissionsAndSensitiveFieldsAreMasked() {
        setUser(2L, false, "system:action:invoke");

        // 非配置管理员不能调用管理面 decide / rbacCheck / fieldMask / createDraft / conflicts
        ServiceException decideDenied = assertThrows(ServiceException.class,
            () -> service().decide(new LinkedHashMap<>(Map.of("action", "collab.task.complete"))));
        assertTrue(decideDenied.getMessage().contains("POLICY_FORBIDDEN"));
        ServiceException rbacDenied = assertThrows(ServiceException.class,
            () -> service().rbacCheck("system:action:invoke", Map.of()));
        assertTrue(rbacDenied.getMessage().contains("POLICY_FORBIDDEN"));
        ServiceException maskDenied = assertThrows(ServiceException.class,
            () -> service().fieldMask(List.of("phone")));
        assertTrue(maskDenied.getMessage().contains("POLICY_FORBIDDEN"));
        ServiceException draftDenied = assertThrows(ServiceException.class,
            () -> service().createDraft("x", "1.0.0", 100, "ALLOW", Map.of("actions", List.of("x"))));
        assertTrue(draftDenied.getMessage().contains("POLICY_FORBIDDEN"));
        ServiceException conflictsDenied = assertThrows(ServiceException.class, () -> service().conflicts());
        assertTrue(conflictsDenied.getMessage().contains("POLICY_FORBIDDEN"));

        // 越权探针：请求未授权的 permission 时判定为拒绝
        Map<String, Object> unowned = service().rbacCheckRuntime("system:user:remove", Map.of());
        assertEquals(Boolean.FALSE, unowned.get("allowed"));

        // 字段级：普通用户敏感字段被脱敏，非敏感字段仅返回占位；超管不脱敏
        Map<String, Object> masked = service().fieldMaskRuntime(
            List.of("phone", "idCard", "bankCard", "salary", "email", "address", "title"));
        @SuppressWarnings("unchecked")
        Map<String, Object> maskedFields = (Map<String, Object>) masked.get("fields");
        assertEquals("***", maskedFields.get("phone"));
        assertEquals("***", maskedFields.get("idCard"));
        assertEquals("***", maskedFields.get("bankCard"));
        assertEquals("***", maskedFields.get("salary"));
        assertEquals("***", maskedFields.get("email"));
        assertEquals("***", maskedFields.get("address"));
        assertEquals("<authorized>", maskedFields.get("title"));
        assertEquals(Boolean.TRUE, masked.get("masked"));
        assertEquals(6, ((List<?>) masked.get("maskedFields")).size());

        setUser(1L, true);
        Map<String, Object> adminMask = service().fieldMaskRuntime(List.of("phone", "idCard"));
        assertEquals(Boolean.FALSE, adminMask.get("masked"));
        assertTrue(((List<?>) adminMask.get("maskedFields")).isEmpty());
        @SuppressWarnings("unchecked")
        Map<String, Object> adminFields = (Map<String, Object>) adminMask.get("fields");
        assertEquals("<authorized>", adminFields.get("phone"));
    }
}
