package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.datasource.pooled.PooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysActionDefinition;
import org.flowengine.system.domain.SysActionInvocation;
import org.flowengine.system.domain.SysD3WorkflowInstance;
import org.flowengine.system.mapper.D3AuditTrailMapper;
import org.flowengine.system.mapper.D3WfAiOrchestrationMapper;
import org.flowengine.system.mapper.SysActionDefinitionMapper;
import org.flowengine.system.mapper.SysActionHitlMapper;
import org.flowengine.system.mapper.SysActionInvocationMapper;
import org.flowengine.system.mapper.SysAgentOsDeadLetterMapper;
import org.flowengine.system.mapper.SysAgentOsStepMapper;
import org.flowengine.system.mapper.SysAgentOsTaskMapper;
import org.flowengine.system.mapper.SysD3WorkflowInstanceMapper;
import org.flowengine.system.mapper.SysEventConsumeLogMapper;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.flowengine.system.mapper.SysEventSchemaMapper;
import org.flowengine.system.service.ActionExecutorPort;
import org.flowengine.system.service.EventBackboneActionPort;
import org.flowengine.system.service.PolicyKernelActionPort;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.beans.factory.ObjectProvider;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

/**
 * B-06 验收阻断项补充证据：同一 request_key 复用不同参数必须返回
 * ACTION_IDEMPOTENCY_CONFLICT（HTTP 409），且不得产生第二次业务执行、业务表/调用单/Outbox 均不新增或改写。
 *
 * <p>真实 PostgreSQL + 真实 ActionGatewayActionService / EventBackboneActionService / D3AuditTrailService，
 * 密码只从环境变量 D3_IT_PASSWORD 读取，不硬编码、不回显。
 * 清理仅针对测试租户 000000 下本次测试的 request_key、独立定义版本及关联行，不删除他人数据。
 */
@Tag("integration")
@Tag("local")
class D3WorkflowIdempotencyConflictTest {

    private static final String JDBC = setting("d3.it.jdbc", "D3_IT_JDBC",
            "jdbc:postgresql://127.0.0.1:5432/postgres");
    private static final String USER = setting("d3.it.user", "D3_IT_USER", "postgres");
    private static final String PWD = setting("d3.it.password", "D3_IT_PASSWORD", null);
    private static final String TENANT = "000000";
    private static final String ACTION = "workflow.instance.start";
    private static final String MANIFEST_REF = "spec/actions/workflow.instance.start.json";
    private static final String REPORT_NAME = "D3-01-04-idempotency-conflict";
    private static final String ALLOW_DECISION_POLICY = "workflow-runtime@1.0.0";
    private static final ObjectMapper OM = new ObjectMapper().findAndRegisterModules();

    private static SqlSessionFactory factory;
    private static PooledDataSource ds;

    private static String setting(String property, String env, String fallback) {
        String value = System.getProperty(property);
        if (value == null || value.isBlank()) {
            value = System.getenv(env);
        }
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value;
    }

    @BeforeAll
    static void initDb() {
        if (PWD == null || PWD.isBlank()) {
            throw new IllegalStateException("D3WorkflowIdempotencyConflictTest requires D3_IT_PASSWORD (never hardcoded)");
        }
        ds = new PooledDataSource("org.postgresql.Driver", JDBC, USER, PWD);
        ds.setPoolMaximumActiveConnections(24);
        MybatisConfiguration cfg = new MybatisConfiguration();
        cfg.setEnvironment(new Environment("d3idem", new JdbcTransactionFactory(), ds));
        GlobalConfig gc = new GlobalConfig();
        gc.setDbConfig(new GlobalConfig.DbConfig());
        GlobalConfigUtils.setGlobalConfig(cfg, gc);
        for (Class<?> mapper : List.of(SysActionDefinitionMapper.class, SysActionInvocationMapper.class,
                SysActionHitlMapper.class, SysEventOutboxMapper.class, SysEventSchemaMapper.class,
                SysEventConsumeLogMapper.class, SysD3WorkflowInstanceMapper.class, SysAgentOsTaskMapper.class,
                SysAgentOsStepMapper.class, SysAgentOsDeadLetterMapper.class, D3AuditTrailMapper.class,
                D3WfAiOrchestrationMapper.class)) {
            cfg.addMapper(mapper);
        }
        factory = new MybatisSqlSessionFactoryBuilder().build(cfg);
    }

    @AfterAll
    static void closeDb() {
        if (ds != null) {
            ds.forceCloseAll();
        }
    }

    private static <T> ObjectProvider<T> provider(T bean) {
        return new ObjectProvider<>() {
            @Override
            public T getObject() {
                if (bean == null) {
                    throw new IllegalStateException("no bean");
                }
                return bean;
            }

            @Override
            public T getIfAvailable() {
                return bean;
            }
        };
    }

    private static LoginUser loginUser(String tenant, long userId, String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(userId);
        u.setTenantId(tenant);
        u.setMenuPermission(new HashSet<>(List.of(perms)));
        return u;
    }

    private static Path resolveRepoFile(String ref) {
        for (String base : List.of("", "../", "../../", "../../../")) {
            Path p = Paths.get(base + ref);
            if (Files.isRegularFile(p)) {
                return p;
            }
        }
        throw new IllegalStateException("repo file not found from cwd " + Paths.get("").toAbsolutePath() + ": " + ref);
    }

    private static String sha256Hex(String input) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static PolicyKernelActionPort allowKernel() {
        PolicyKernelActionPort kernel = mock(PolicyKernelActionPort.class);
        Map<String, Object> decision = new LinkedHashMap<>();
        decision.put("decisionId", 901L);
        decision.put("decision", "ALLOW");
        decision.put("reason", "policy matched");
        decision.put("policy", ALLOW_DECISION_POLICY);
        decision.put("obligations", Map.of());
        lenient().when(kernel.decideRuntime(any(), any())).thenReturn(decision);
        lenient().when(kernel.rbacCheckRuntime(any(), any(), any())).thenReturn(Map.of("allowed", true));
        return kernel;
    }

    /**
     * 直接写入测试专用定义版本（如 1.0.0-it-xxxxxxxx）：既不覆盖租户 000000 既有定义，
     * 也确保 resolveManifest 精确命中本测试契约、confirm 解析 ACTIVE 定义时命中本次最新插入行。
     */
    private static void registerAction(SqlSession s, String manifestRef, String definitionVersion) throws Exception {
        String manifestJson = Files.readString(resolveRepoFile(manifestRef), StandardCharsets.UTF_8);
        Map<String, Object> manifest = OM.readValue(manifestJson, LinkedHashMap.class);
        String actionCode = String.valueOf(manifest.get("action"));
        SysActionDefinition def = new SysActionDefinition();
        def.setTenantId(TENANT);
        def.setActionCode(actionCode);
        def.setVersion(definitionVersion);
        def.setObjectType(String.valueOf(manifest.get("object_type")));
        def.setDisplayName(String.valueOf(manifest.get("display_name")));
        def.setRisk(String.valueOf(manifest.get("risk")));
        def.setManifestJson(manifestJson);
        def.setChecksum(sha256Hex(manifestJson));
        def.setStatus("ACTIVE");
        def.setCreatedBy(101L);
        def.setCreatedAt(LocalDateTime.now());
        def.setActivatedAt(LocalDateTime.now());
        s.getMapper(SysActionDefinitionMapper.class).insert(def);
    }

    /** 真实 REQUIRES_NEW 语义模拟：占位/失败更新在独立自动提交连接执行，主连接负责业务事务。 */
    private static ActionGatewayActionService gateway(SqlSession main, ActionExecutorPort executor,
                                                      PolicyKernelActionPort kernel,
                                                      EventBackboneActionPort backbone,
                                                      D3AuditTrailService audit) {
        ActionGatewayActionService gw = new ActionGatewayActionService(
                main.getMapper(SysActionDefinitionMapper.class),
                main.getMapper(SysActionInvocationMapper.class),
                main.getMapper(SysActionHitlMapper.class),
                OM, provider(executor), provider(kernel), provider(backbone)) {
            @Override
            public SysActionInvocation claimNewInvocationInNewTransaction(String tenantId, String key, String code,
                                                                          String version, String risk, String caller,
                                                                          boolean agent, String paramsDigest,
                                                                          String traceId) {
                try (SqlSession s = factory.openSession(true)) {
                    SysActionInvocation inv = new SysActionInvocation();
                    inv.setTenantId(tenantId);
                    inv.setRequestKey(key);
                    inv.setActionCode(code);
                    inv.setVersion(version);
                    inv.setRisk(risk);
                    inv.setCaller(caller == null ? "classic" : caller);
                    inv.setAgentAllowed(agent);
                    inv.setStatus("EXECUTING");
                    inv.setParamsDigest(paramsDigest);
                    inv.setResultDigest("");
                    inv.setDurationMs(0);
                    inv.setTraceId(traceId == null ? key : traceId);
                    inv.setCreatedAt(LocalDateTime.now());
                    s.getMapper(SysActionInvocationMapper.class).insert(inv);
                    return inv;
                }
            }

            @Override
            public boolean claimPendingInvocationInNewTransaction(String tenantId, Long invocationId, String traceId) {
                try (SqlSession s = factory.openSession(true)) {
                    int updated = s.getMapper(SysActionInvocationMapper.class).update(null,
                            new LambdaUpdateWrapper<SysActionInvocation>()
                                    .eq(SysActionInvocation::getTenantId, tenantId)
                                    .eq(SysActionInvocation::getInvocationId, invocationId)
                                    .eq(SysActionInvocation::getStatus, "PENDING_CONFIRMATION")
                                    .set(SysActionInvocation::getStatus, "EXECUTING")
                                    .set(SysActionInvocation::getTraceId, traceId));
                    return updated == 1;
                }
            }

            @Override
            public void recordFailedInvocationInNewTransaction(String tenantId, String key, String code,
                                                               String version, String risk, String caller,
                                                               boolean agent, String paramsDigest, String error,
                                                               long durationMs, SysActionInvocation existing,
                                                               String traceId) {
                try (SqlSession s = factory.openSession(true)) {
                    SysActionInvocationMapper m = s.getMapper(SysActionInvocationMapper.class);
                    SysActionInvocation row = existing == null ? new SysActionInvocation() : existing;
                    row.setTenantId(tenantId);
                    row.setRequestKey(key);
                    row.setActionCode(code);
                    row.setVersion(version);
                    row.setRisk(risk);
                    row.setCaller(caller == null ? "classic" : caller);
                    row.setAgentAllowed(agent);
                    row.setStatus("FAILED");
                    row.setParamsDigest(paramsDigest);
                    row.setResultDigest("");
                    row.setDurationMs((int) Math.min(Integer.MAX_VALUE, durationMs));
                    row.setErrorMessage(error);
                    row.setTraceId(traceId == null ? key : traceId);
                    if (existing == null) {
                        row.setCreatedAt(LocalDateTime.now());
                        m.insert(row);
                    } else {
                        m.updateById(row);
                    }
                }
            }
        };
        gw.setAuditTrail(audit);
        return gw;
    }

    /** 真实业务写入 executor：向 sys_d3_workflow_instance 插入真实行，实例键由固定前缀 + 参数 businessType 决定。 */
    private static final class BusinessWriteExecutor implements ActionExecutorPort {
        private final SqlSession session;
        private final AtomicInteger calls;
        private final String instanceKeyPrefix;

        BusinessWriteExecutor(SqlSession session, AtomicInteger calls, String instanceKeyPrefix) {
            this.session = session;
            this.calls = calls;
            this.instanceKeyPrefix = instanceKeyPrefix;
        }

        @Override
        public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
            calls.incrementAndGet();
            SysD3WorkflowInstance row = new SysD3WorkflowInstance();
            row.setTenantId(tenantId);
            row.setInstanceKey(instanceKeyPrefix + String.valueOf(args.get("businessType")));
            row.setModelKey("d3-idem-conflict-it");
            row.setTitle(String.valueOf(args.get("title")));
            row.setStatus("RUNNING");
            row.setStarterId(userId);
            row.setCurrentAssignee(userId);
            row.setNodesJson("[]");
            row.setCreatedAt(LocalDateTime.now());
            row.setUpdatedAt(LocalDateTime.now());
            session.getMapper(SysD3WorkflowInstanceMapper.class).insert(row);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("id", row.getId());
            out.put("instanceKey", row.getInstanceKey());
            out.put("status", row.getStatus());
            // 运行态出参校验：workflow.instance.start 输出必须满足 output_schema
            out.put("success", true);
            out.put("instId", String.valueOf(row.getId()));
            out.put("sn", "SN-" + row.getInstanceKey());
            return out;
        }

        @Override
        public Map<String, Object> compensate(String compensationCode, Map<String, Object> args,
                                              String tenantId, Long userId) {
            return Map.of();
        }
    }

    private record ConfirmedAction(String confirmCode, long hitlId) {
    }

    private static D3AuditTrailService audit(SqlSession session) {
        return new D3AuditTrailService(session.getMapper(D3AuditTrailMapper.class), OM);
    }

    private static long countWhere(String sql, Object... args) throws Exception {
        try (SqlSession s = factory.openSession(true);
             PreparedStatement ps = s.getConnection().prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) {
                ps.setObject(i + 1, args[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    private static void executeUpdate(Connection c, String sql, Object... args) throws Exception {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) {
                ps.setObject(i + 1, args[i]);
            }
            ps.executeUpdate();
        }
    }

    private static SysActionInvocation selectInvocation(String requestKey) {
        try (SqlSession s = factory.openSession(true)) {
            return s.getMapper(SysActionInvocationMapper.class).selectOne(
                    new LambdaQueryWrapper<SysActionInvocation>()
                            .eq(SysActionInvocation::getTenantId, TENANT)
                            .eq(SysActionInvocation::getRequestKey, requestKey));
        }
    }

    private static ConfirmedAction createConfirmedAction(ActionGatewayActionService gw, SqlSession session,
                                                         MockedStatic<LoginHelper> login,
                                                         MockedStatic<TenantHelper> tenant,
                                                         String definitionVersion, String requestKey,
                                                         Map<String, Object> args) {
        LoginUser applicant = loginUser(TENANT, 101L, "workflow:step:edit");
        LoginUser approver = loginUser(TENANT, 202L, "system:config:edit");
        login.when(LoginHelper::getLoginUser).thenReturn(applicant);
        login.when(() -> LoginHelper.isSuperAdmin(101L)).thenReturn(false);
        login.when(() -> LoginHelper.isSuperAdmin(202L)).thenReturn(false);
        login.when(LoginHelper::getUserId).thenReturn(101L);
        tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
        Map<String, Object> pending = gw.invoke(ACTION, definitionVersion, args,
                requestKey, "classic", false, null, false);
        assertEquals("PENDING_CONFIRMATION", pending.get("status"), "pending result=" + pending);
        // 模拟生产：首次 invoke 事务提交后再进入审批确认
        session.commit();
        long hitlId = ((Number) pending.get("hitlId")).longValue();
        String confirmCode = String.valueOf(pending.get("confirmCode"));
        login.when(LoginHelper::getLoginUser).thenReturn(approver);
        login.when(LoginHelper::getUserId).thenReturn(202L);
        Map<String, Object> confirmed = gw.confirm(hitlId, "APPROVE", 202L, false);
        assertEquals("APPROVED", confirmed.get("state"), "confirmed result=" + confirmed);
        // 模拟生产：确认事务提交后再次凭确认码驱动
        session.commit();
        login.when(LoginHelper::getLoginUser).thenReturn(applicant);
        login.when(LoginHelper::getUserId).thenReturn(101L);
        return new ConfirmedAction(confirmCode, hitlId);
    }

    /** 仅清理租户 000000 下本次测试 request_key、独立定义版本与实例键相关行；不触碰同租户其他数据。 */
    private static List<Long> cleanupTestArtifacts(String requestKey, String definitionVersion,
                                                   String instanceKeyA, String instanceKeyB) throws Exception {
        List<Long> feAuditIds = new ArrayList<>();
        try (SqlSession s = factory.openSession(true)) {
            Connection c = s.getConnection();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT detail_json FROM audit_operation_log WHERE tenant_id = ? AND biz_code = ?")) {
                ps.setString(1, TENANT);
                ps.setString(2, requestKey);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String json = rs.getString(1);
                        if (json != null && !json.isBlank()) {
                            JsonNode node = OM.readTree(json);
                            if (node.hasNonNull("feAiAuditLogId")) {
                                feAuditIds.add(node.get("feAiAuditLogId").asLong());
                            }
                        }
                    }
                }
            }
            executeUpdate(c, "DELETE FROM sys_action_hitl WHERE tenant_id = ? AND invocation_id IN "
                            + "(SELECT invocation_id FROM sys_action_invocation WHERE tenant_id = ? AND request_key = ?)",
                    TENANT, TENANT, requestKey);
            for (Long feId : feAuditIds) {
                executeUpdate(c, "DELETE FROM fe_ai_audit_log WHERE tenant_id = ? AND id = ?", TENANT, feId);
            }
            executeUpdate(c, "DELETE FROM audit_operation_log WHERE tenant_id = ? AND biz_code = ?",
                    TENANT, requestKey);
            executeUpdate(c, "DELETE FROM sys_event_outbox WHERE tenant_id = ? AND correlation_id = ?",
                    TENANT, requestKey);
            executeUpdate(c, "DELETE FROM sys_d3_workflow_instance WHERE tenant_id = ? AND instance_key IN (?, ?)",
                    TENANT, instanceKeyA, instanceKeyB);
            executeUpdate(c, "DELETE FROM sys_action_invocation WHERE tenant_id = ? AND request_key = ?",
                    TENANT, requestKey);
            executeUpdate(c, "DELETE FROM sys_action_definition WHERE tenant_id = ? AND action_code = ? AND version = ?",
                    TENANT, ACTION, definitionVersion);
        }
        return feAuditIds;
    }

    private static void assertNoResidual(String requestKey, String definitionVersion,
                                         String instanceKeyA, String instanceKeyB,
                                         Long hitlId, List<Long> feAuditIds) throws Exception {
        assertEquals(0L, countWhere("SELECT count(*) FROM sys_action_invocation WHERE tenant_id = ? AND request_key = ?",
                TENANT, requestKey), "本测试调用单应清理为 0 行");
        assertEquals(0L, countWhere("SELECT count(*) FROM sys_event_outbox WHERE tenant_id = ? AND correlation_id = ?",
                TENANT, requestKey), "本测试 Outbox 应清理为 0 行");
        assertEquals(0L, countWhere("SELECT count(*) FROM sys_d3_workflow_instance "
                        + "WHERE tenant_id = ? AND instance_key IN (?, ?)", TENANT, instanceKeyA, instanceKeyB),
                "本测试业务表应清理为 0 行");
        assertEquals(0L, countWhere("SELECT count(*) FROM audit_operation_log WHERE tenant_id = ? AND biz_code = ?",
                TENANT, requestKey), "本测试审计账本应清理为 0 行");
        assertEquals(0L, countWhere("SELECT count(*) FROM sys_action_definition "
                        + "WHERE tenant_id = ? AND action_code = ? AND version = ?", TENANT, ACTION, definitionVersion),
                "本测试独立定义版本应清理为 0 行");
        if (hitlId != null) {
            assertEquals(0L, countWhere("SELECT count(*) FROM sys_action_hitl WHERE tenant_id = ? AND hitl_id = ?",
                    TENANT, hitlId), "本测试 HITL 确认单应清理为 0 行");
        }
        for (Long feId : feAuditIds) {
            assertEquals(0L, countWhere("SELECT count(*) FROM fe_ai_audit_log WHERE tenant_id = ? AND id = ?",
                    TENANT, feId), "本测试 fe_ai_audit_log 应清理为 0 行");
        }
    }

    private static void writeReport(String name, Map<String, Object> data) {
        String dir = System.getenv("D3_WF_REPORT_DIR");
        if (dir == null || dir.isBlank()) {
            return;
        }
        try {
            Path target = Paths.get(dir);
            Files.createDirectories(target);
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("test", name);
            body.put("tenant", TENANT);
            body.put("recordedAt", LocalDateTime.now().toString());
            body.putAll(data);
            Files.writeString(target.resolve(name + ".json"),
                    OM.writerWithDefaultPrettyPrinter().writeValueAsString(body), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException("write report failed: " + e.getMessage(), e);
        }
    }

    @Test
    void sameRequestKeyDifferentParamsReturnsIdempotencyConflictWithoutSecondExecution() throws Exception {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        String requestKey = "idem-conflict-" + tag;
        String definitionVersion = "1.0.0-it-" + tag;
        String instanceKeyPrefix = "IDEM-" + tag + "-";
        String instanceKeyA = instanceKeyPrefix + "A";
        String instanceKeyB = instanceKeyPrefix + "B";

        Map<String, Object> argsA = new LinkedHashMap<>();
        argsA.put("procKey", "leave");
        argsA.put("title", "幂等冲突基线-" + tag);
        argsA.put("businessType", "A");
        Map<String, Object> argsB = new LinkedHashMap<>();
        argsB.put("procKey", "leave");
        argsB.put("title", "幂等冲突变更-" + tag);
        argsB.put("businessType", "B");

        AtomicInteger executorCalls = new AtomicInteger();
        ConfirmedAction confirmed = null;
        Map<String, Object> firstResult = null;
        Map<String, Object> conflictResult = null;
        long businessRowsBefore = -1L;
        long businessRowsAfter = -1L;
        long invocationRowsBefore = -1L;
        long invocationRowsAfter = -1L;
        long outboxRowsBefore = -1L;
        long outboxRowsAfter = -1L;
        String firstParamsDigest = null;
        String conflictParamsDigest = null;
        String resultDigestBefore = null;
        String resultDigestAfter = null;
        String statusAfter = null;
        String paramsDigestAfter = null;
        String traceIdAfter = null;
        String errorMessageAfter = null;
        Long hitlId = null;
        List<Long> feAuditIds = new ArrayList<>();

        try {
            try (SqlSession s = factory.openSession(false);
                 MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
                 MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
                LoginUser applicant = loginUser(TENANT, 101L, "workflow:step:edit");
                login.when(LoginHelper::getLoginUser).thenReturn(applicant);
                login.when(() -> LoginHelper.isSuperAdmin(101L)).thenReturn(false);
                login.when(() -> LoginHelper.isSuperAdmin(202L)).thenReturn(false);
                login.when(LoginHelper::getUserId).thenReturn(101L);
                tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);

                registerAction(s, MANIFEST_REF, definitionVersion);
                s.commit();
                SysEventOutboxMapper outbox = s.getMapper(SysEventOutboxMapper.class);
                EventBackboneActionPort backbone = new EventBackboneActionService(
                        outbox, s.getMapper(SysEventSchemaMapper.class),
                        s.getMapper(SysEventConsumeLogMapper.class), OM);
                ActionGatewayActionService gw = gateway(s,
                        new BusinessWriteExecutor(s, executorCalls, instanceKeyPrefix),
                        allowKernel(), backbone, audit(s));

                confirmed = createConfirmedAction(gw, s, login, tenant, definitionVersion, requestKey, argsA);
                firstResult = gw.invoke(ACTION, definitionVersion, argsA, requestKey, "classic", false,
                        confirmed.confirmCode(), false);
                assertEquals("SUCCESS", firstResult.get("status"), "first result=" + firstResult);
                assertEquals(Boolean.FALSE, firstResult.get("idempotentReplay"));
                s.commit();

                businessRowsBefore = countWhere("SELECT count(*) FROM sys_d3_workflow_instance "
                                + "WHERE tenant_id = ? AND instance_key IN (?, ?)",
                        TENANT, instanceKeyA, instanceKeyB);
                invocationRowsBefore = countWhere("SELECT count(*) FROM sys_action_invocation "
                        + "WHERE tenant_id = ? AND request_key = ?", TENANT, requestKey);
                outboxRowsBefore = countWhere("SELECT count(*) FROM sys_event_outbox "
                        + "WHERE tenant_id = ? AND correlation_id = ?", TENANT, requestKey);
                assertEquals(1L, businessRowsBefore, "首次成功后业务表应恰有 1 行");
                assertEquals(1L, invocationRowsBefore, "首次成功后调用单应恰有 1 行");
                assertEquals(1L, outboxRowsBefore, "首次成功后 Outbox 按 correlationId 应恰有 1 行");
                assertEquals(1, executorCalls.get(), "首次应仅执行 1 次业务执行器");

                SysActionInvocation before = selectInvocation(requestKey);
                assertNotNull(before);
                assertEquals("SUCCESS", before.getStatus());
                assertEquals(requestKey, before.getTraceId());
                assertNull(before.getErrorMessage());
                firstParamsDigest = before.getParamsDigest();
                resultDigestBefore = before.getResultDigest();
                assertEquals(sha256Hex(OM.writeValueAsString(argsA)), firstParamsDigest);

                // 同一 requestKey、不同参数 argsB：参数摘要不一致，必须幂等冲突拒绝
                conflictResult = gw.invoke(ACTION, definitionVersion, argsB, requestKey, "classic", false,
                        confirmed.confirmCode(), false);
                assertEquals("FAILED", conflictResult.get("status"), "conflict result=" + conflictResult);
                assertEquals("ACTION_IDEMPOTENCY_CONFLICT", conflictResult.get("code"),
                        "conflict result=" + conflictResult);
                assertTrue(String.valueOf(conflictResult.get("message")).contains("参数摘要不一致"));
                s.commit();

                assertEquals(1, executorCalls.get(), "冲突调用不得再次执行业务执行器");
                businessRowsAfter = countWhere("SELECT count(*) FROM sys_d3_workflow_instance "
                                + "WHERE tenant_id = ? AND instance_key IN (?, ?)",
                        TENANT, instanceKeyA, instanceKeyB);
                invocationRowsAfter = countWhere("SELECT count(*) FROM sys_action_invocation "
                        + "WHERE tenant_id = ? AND request_key = ?", TENANT, requestKey);
                outboxRowsAfter = countWhere("SELECT count(*) FROM sys_event_outbox "
                        + "WHERE tenant_id = ? AND correlation_id = ?", TENANT, requestKey);
                assertEquals(1L, businessRowsAfter, "冲突调用后业务表仍应恰有 1 行");
                assertEquals(1L, invocationRowsAfter, "冲突调用后调用单仍应恰有 1 行");
                assertEquals(1L, outboxRowsAfter, "冲突调用后 Outbox 行数不得增加");
                assertEquals(0L, countWhere("SELECT count(*) FROM sys_d3_workflow_instance "
                                + "WHERE tenant_id = ? AND instance_key = ?", TENANT, instanceKeyB),
                        "冲突参数不得产生业务写入");

                SysActionInvocation after = selectInvocation(requestKey);
                assertNotNull(after);
                assertEquals(before.getInvocationId(), after.getInvocationId(), "调用单行不得被替换");
                assertEquals("SUCCESS", after.getStatus(), "原调用单状态不得被改写");
                assertEquals(firstParamsDigest, after.getParamsDigest(), "原调用单参数摘要不得被改写");
                assertEquals(resultDigestBefore, after.getResultDigest(), "原调用单结果摘要不得被改写");
                assertEquals(requestKey, after.getTraceId());
                assertNull(after.getErrorMessage());
                statusAfter = after.getStatus();
                paramsDigestAfter = after.getParamsDigest();
                resultDigestAfter = after.getResultDigest();
                traceIdAfter = after.getTraceId();
                errorMessageAfter = after.getErrorMessage();
                conflictParamsDigest = sha256Hex(OM.writeValueAsString(argsB));
                assertNotEquals(firstParamsDigest, conflictParamsDigest, "两次调用参数摘要必须不同");
                hitlId = confirmed.hitlId();
            }
        } finally {
            if (confirmed != null) {
                hitlId = confirmed.hitlId();
            }
            feAuditIds = cleanupTestArtifacts(requestKey, definitionVersion, instanceKeyA, instanceKeyB);
        }

        assertNoResidual(requestKey, definitionVersion, instanceKeyA, instanceKeyB, hitlId, feAuditIds);

        boolean conflictMatched = "FAILED".equals(conflictResult.get("status"))
                && "ACTION_IDEMPOTENCY_CONFLICT".equals(conflictResult.get("code"));
        assertTrue(conflictMatched, "同 key 不同参数必须返回 ACTION_IDEMPOTENCY_CONFLICT");

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("action", ACTION);
        report.put("requestKey", requestKey);
        report.put("firstStatus", firstResult.get("status"));
        report.put("conflictStatus", conflictResult.get("status"));
        report.put("conflictCode", conflictResult.get("code"));
        report.put("expectedHttpStatus", 409);
        report.put("executorCalls", executorCalls.get());
        report.put("businessRowsBefore", businessRowsBefore);
        report.put("businessRowsAfter", businessRowsAfter);
        report.put("invocationRowsBefore", invocationRowsBefore);
        report.put("invocationRowsAfter", invocationRowsAfter);
        report.put("outboxRowsBefore", outboxRowsBefore);
        report.put("outboxRowsAfter", outboxRowsAfter);
        report.put("sameKeyDifferentParamsConflict", conflictMatched);
        report.put("firstParamsDigest", firstParamsDigest);
        report.put("conflictParamsDigest", conflictParamsDigest);
        report.put("invocationStatusAfter", statusAfter);
        report.put("invocationParamsDigestAfter", paramsDigestAfter);
        report.put("invocationParamsDigestUnchanged", firstParamsDigest.equals(paramsDigestAfter));
        report.put("invocationResultDigestUnchanged", resultDigestBefore.equals(resultDigestAfter));
        report.put("traceIdAfter", traceIdAfter);
        report.put("errorMessageAfter", errorMessageAfter);
        report.put("note", "顺序场景：首次以 requestKey=K 与 argsA 成功执行一次（SUCCESS，业务/调用单/Outbox 各 1 行）；"
                + "随后以同一 requestKey=K、不同参数 argsB 再次调用，命中 paramsDigest 不一致的幂等冲突分支，"
                + "返回 ACTION_IDEMPOTENCY_CONFLICT（控制器映射 HTTP 409），执行器未被第二次调用，"
                + "业务表/调用单/Outbox 行数不变且原调用单状态与参数摘要未被改写。"
                + "Before=首次成功后且冲突调用前；After=冲突调用后。清理限定租户 000000 下本次测试 key/定义版本/实例键关联行并断言残留 0。");
        writeReport(REPORT_NAME, report);
    }
}
