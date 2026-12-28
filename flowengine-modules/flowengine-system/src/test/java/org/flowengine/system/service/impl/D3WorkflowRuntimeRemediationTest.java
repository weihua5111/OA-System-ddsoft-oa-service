package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.datasource.pooled.PooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.D3WfAiOrchestration;
import org.flowengine.system.domain.SysActionDefinition;
import org.flowengine.system.domain.SysActionHitl;
import org.flowengine.system.domain.SysActionInvocation;
import org.flowengine.system.domain.SysAgentOsDeadLetter;
import org.flowengine.system.domain.SysAgentOsStep;
import org.flowengine.system.domain.SysAgentOsTask;
import org.flowengine.system.domain.SysD3WorkflowInstance;
import org.flowengine.system.domain.SysEventOutbox;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

/**
 * WORKFLOW-REM-01 真实 PostgreSQL 运行层整改证据：
 * B-06 并发同 request_key 仅执行一次、B-07 dry-run 零业务变更与 422 拒绝、
 * B-09 业务写后异常/Outbox 失败/审计写失败全部回滚且成功时业务+Outbox+审计一致、
 * B-15 返回 traceId/auditId 且 workflow.ai.step 纳入网关实测、D-03 审计账本 §9.3 与 traceId 串联。
 * 密码只从环境变量读取，不硬编码、不回显。
 */
@Tag("integration")
@Tag("local")
class D3WorkflowRuntimeRemediationTest {

    private static final String JDBC = setting("d3.it.jdbc", "D3_IT_JDBC",
            "jdbc:postgresql://127.0.0.1:5432/postgres");
    private static final String USER = setting("d3.it.user", "D3_IT_USER", "postgres");
    private static final String PWD = setting("d3.it.password", "D3_IT_PASSWORD", null);
    private static final String TENANT = "D3WFRM";
    private static final ObjectMapper OM = new ObjectMapper().findAndRegisterModules();
    private static final String ALLOW_DECISION_POLICY = "workflow-runtime@1.0.0";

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
            throw new IllegalStateException("D3WorkflowRuntimeRemediationTest requires D3_IT_PASSWORD (never hardcoded)");
        }
        ds = new PooledDataSource("org.postgresql.Driver", JDBC, USER, PWD);
        ds.setPoolMaximumActiveConnections(24);
        MybatisConfiguration cfg = new MybatisConfiguration();
        cfg.setEnvironment(new Environment("d3wfrm", new JdbcTransactionFactory(), ds));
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
        if (factory == null) {
            return;
        }
        try (SqlSession s = factory.openSession(true)) {
            Connection conn = s.getConnection();
            for (String table : List.of("sys_action_definition", "sys_action_invocation", "sys_action_hitl",
                    "sys_event_outbox", "sys_d3_workflow_instance", "sys_agent_os_task", "sys_agent_os_step",
                    "audit_operation_log", "fe_ai_audit_log")) {
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM " + table + " WHERE tenant_id = ?")) {
                    ps.setString(1, TENANT);
                    ps.executeUpdate();
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM fe_ai_run_step WHERE tenant_id = ?")) {
                ps.setString(1, TENANT);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM fe_ai_approval WHERE tenant_id = ?")) {
                ps.setString(1, TENANT);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM fe_ai_run WHERE tenant_id = ?")) {
                ps.setString(1, TENANT);
                ps.executeUpdate();
            }
        } catch (Exception ignored) {
            // 清理失败不影响断言（测试事务已回滚）
        } finally {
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

    private static PolicyKernelActionPort denyKernel() {
        PolicyKernelActionPort kernel = mock(PolicyKernelActionPort.class);
        Map<String, Object> decision = new LinkedHashMap<>();
        decision.put("decisionId", 902L);
        decision.put("decision", "DENY");
        decision.put("reason", "no permission");
        decision.put("policy", ALLOW_DECISION_POLICY);
        decision.put("obligations", Map.of());
        lenient().when(kernel.decideRuntime(any(), any())).thenReturn(decision);
        lenient().when(kernel.rbacCheckRuntime(any(), any(), any())).thenReturn(Map.of("allowed", false));
        return kernel;
    }

    @BeforeEach
    void cleanTenantBeforeEach() {
        cleanupTenantActionArtifacts();
    }

    @AfterEach
    void cleanTenantAfterEach() {
        cleanupTenantActionArtifacts();
    }

    private static void registerAction(SqlSession s, String manifestRef) throws Exception {
        String manifestJson = Files.readString(resolveRepoFile(manifestRef), StandardCharsets.UTF_8);
        Map<String, Object> manifest = OM.readValue(manifestJson, LinkedHashMap.class);
        String actionCode = String.valueOf(manifest.get("action"));
        String actionVersion = String.valueOf(manifest.get("version"));
        // 幂等注册：清理残留同版本定义，避免跨用例/跨轮次重复键冲突
        try (PreparedStatement del = s.getConnection().prepareStatement(
                "DELETE FROM sys_action_definition WHERE tenant_id = ? AND action_code = ? AND version = ?")) {
            del.setString(1, TENANT);
            del.setString(2, actionCode);
            del.setString(3, actionVersion);
            del.executeUpdate();
        }
        SysActionDefinition def = new SysActionDefinition();
        def.setTenantId(TENANT);
        def.setActionCode(actionCode);
        def.setVersion(actionVersion);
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

    /** 真实 REQUIRES_NEW 语义模拟：占位/失败审计在独立自动提交连接执行，主连接负责业务事务。 */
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

    private static ActionExecutorPort noopExecutor(AtomicInteger calls) {
        return new ActionExecutorPort() {
            @Override
            public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
                calls.incrementAndGet();
                // 对齐 workflow.instance.start output_schema（required: success/instId/sn/status）
                return Map.of("id", "NOOP-" + actionCode, "status", "DONE", "success", true,
                        "instId", "NOOP-INST-" + actionCode, "sn", "NOOP-SN-" + actionCode);
            }

            @Override
            public Map<String, Object> compensate(String compensationCode, Map<String, Object> args,
                                                  String tenantId, Long userId) {
                return Map.of();
            }
        };
    }

    /** 真实业务写入 executor：向 sys_d3_workflow_instance 插入真实行，可按模式在写后抛异常。 */
    private static final class BusinessWriteExecutor implements ActionExecutorPort {
        private final SqlSession session;
        private final AtomicInteger calls;
        private final String mode;
        private final String fixedInstanceKey;

        BusinessWriteExecutor(SqlSession session, AtomicInteger calls, String mode) {
            this(session, calls, mode, null);
        }

        BusinessWriteExecutor(SqlSession session, AtomicInteger calls, String mode, String fixedInstanceKey) {
            this.session = session;
            this.calls = calls;
            this.mode = mode;
            this.fixedInstanceKey = fixedInstanceKey;
        }

        @Override
        public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
            calls.incrementAndGet();
            SysD3WorkflowInstance row = new SysD3WorkflowInstance();
            row.setTenantId(tenantId);
            row.setInstanceKey(fixedInstanceKey != null ? fixedInstanceKey
                    : "RM-" + String.valueOf(args.get("instanceKey")));
            row.setModelKey("rm-leave");
            row.setTitle("整改注入用例");
            row.setStatus("RUNNING");
            row.setStarterId(userId);
            row.setCurrentAssignee(userId);
            row.setNodesJson("[]");
            row.setCreatedAt(LocalDateTime.now());
            row.setUpdatedAt(LocalDateTime.now());
            session.getMapper(SysD3WorkflowInstanceMapper.class).insert(row);
            if ("THROW_AFTER_WRITE".equals(mode)) {
                throw new ServiceException("[BIZ_AFTER_WRITE_BOOM] 业务写后异常注入");
            }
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

    private static D3AuditTrailService audit(SqlSession session) {
        return new D3AuditTrailService(session.getMapper(D3AuditTrailMapper.class), OM);
    }

    private static long countTenant(String table, String tenant) throws Exception {
        try (SqlSession s = factory.openSession(true);
             PreparedStatement ps = s.getConnection().prepareStatement(
                     "SELECT count(*) FROM " + table + " WHERE tenant_id = ?")) {
            ps.setString(1, tenant);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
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

    // ---------------- B-06 并发同 request_key 仅执行一次 ----------------

    @Test
    void b06ConcurrentSameRequestKeyExecutesOnce() throws Exception {
        long beforeInstances = countTenant("sys_d3_workflow_instance", TENANT);
        long beforeInvocations = countTenant("sys_action_invocation", TENANT);
        String tag = UUID.randomUUID().toString().substring(0, 8);
        String reqKey = "rm-concurrent-" + tag;
        AtomicInteger executions = new AtomicInteger();
        int threads = 6;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Map<String, Object>>> futures = new ArrayList<>();
        try (SqlSession setup = factory.openSession(false)) {
            registerAction(setup, "spec/actions/workflow.ai.step.json");
            setup.commit();
        }
        try {
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    // 每个线程独立连接 + 独立静态身份上下文（Mockito 静态 mock 线程隔离）
                    try (SqlSession s = factory.openSession(false);
                         MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
                         MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
                        LoginUser applicant = loginUser(TENANT, 101L, "system:config:edit");
                        login.when(LoginHelper::getLoginUser).thenReturn(applicant);
                        login.when(() -> LoginHelper.isSuperAdmin(101L)).thenReturn(false);
                        login.when(LoginHelper::getUserId).thenReturn(101L);
                        tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
                        SysEventOutboxMapper outbox = s.getMapper(SysEventOutboxMapper.class);
                        EventBackboneActionPort backbone = new EventBackboneActionService(
                                outbox, s.getMapper(SysEventSchemaMapper.class),
                                s.getMapper(SysEventConsumeLogMapper.class), OM);
                        ActionExecutorPort executor = new BusinessWriteExecutor(s, executions, "OK");
                        PolicyKernelActionPort kernel = allowKernel();
                        D3AuditTrailService audit = audit(s);
                        ActionGatewayActionService gw = gateway(s, executor, kernel, backbone, audit);
                        ready.countDown();
                        go.await(10, TimeUnit.SECONDS);
                        Map<String, Object> args = new LinkedHashMap<>();
                        args.put("goal", "并发同 key 仅执行一次");
                        args.put("instanceKey", "conc-" + tag);
                        Map<String, Object> out = gw.invoke("workflow.ai.step", "1.0.0", args,
                                reqKey, "classic", false, null, false);
                        s.commit();
                        return out;
                    }
                }));
            }
            assertTrue(ready.await(15, TimeUnit.SECONDS), "并发线程未就绪");
            go.countDown();
            List<Map<String, Object>> results = new ArrayList<>();
            for (Future<Map<String, Object>> f : futures) {
                results.add(f.get(30, TimeUnit.SECONDS));
            }
            long firstSuccess = results.stream().filter(r -> "SUCCESS".equals(r.get("status"))
                    && Boolean.FALSE.equals(r.get("idempotentReplay"))).count();
            long replays = results.stream().filter(r -> Boolean.TRUE.equals(r.get("idempotentReplay"))).count();
            long inProgress = results.stream().filter(r -> "FAILED".equals(r.get("status"))
                    && "ACTION_IN_PROGRESS".equals(r.get("code"))).count();
            long invocations = countWhere("SELECT count(*) FROM sys_action_invocation WHERE tenant_id = ? AND request_key = ?",
                    TENANT, reqKey);
            long instances = countWhere("SELECT count(*) FROM sys_d3_workflow_instance WHERE tenant_id = ? AND instance_key = ?",
                    TENANT, "RM-conc-" + tag);
            long afterInvocations = countTenant("sys_action_invocation", TENANT);
            long afterInstances = countTenant("sys_d3_workflow_instance", TENANT);
            Map<String, Object> report = new LinkedHashMap<>();
            report.put("requestKey", reqKey);
            report.put("threads", threads);
            report.put("executions", executions.get());
            report.put("firstSuccessCount", firstSuccess);
            report.put("replayCount", replays);
            report.put("inProgressCount", inProgress);
            report.put("invocationRowsForRequestKey", invocations);
            report.put("businessRowsForInstanceKey", instances);
            report.put("countsBefore", Map.of("sys_action_invocation", beforeInvocations,
                    "sys_d3_workflow_instance", beforeInstances));
            report.put("countsAfter", Map.of("sys_action_invocation", afterInvocations,
                    "sys_d3_workflow_instance", afterInstances));
            report.put("results", results.stream().map(r -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("status", r.get("status"));
                m.put("code", r.get("code"));
                m.put("idempotentReplay", r.get("idempotentReplay"));
                m.put("traceId", r.get("traceId"));
                m.put("auditId", r.get("auditId"));
                return m;
            }).toList());
            assertEquals(1L, invocations, "同 request_key 只能有一条调用单");
            assertEquals(1, executions.get(), "同 request_key 多线程并发仅执行业务一次");
            assertEquals(1L, firstSuccess, "恰有一个首次成功结果");
            assertEquals(1L, instances, "业务表仅写入一条");
            assertEquals(threads - 1, replays + inProgress, "其余请求返回幂等重放或 ACTION_IN_PROGRESS");
            writeReport("D3-01-04-concurrency-same-key", report);
        } finally {
            pool.shutdownNow();
            cleanupTenantActionArtifacts();
        }
    }

    private static void cleanupTenantActionArtifacts() {
        try (SqlSession s = factory.openSession(true)) {
            Connection c = s.getConnection();
            for (String sql : List.of(
                    "DELETE FROM sys_action_hitl WHERE tenant_id = ?",
                    "DELETE FROM sys_action_invocation WHERE tenant_id = ?",
                    "DELETE FROM sys_action_definition WHERE tenant_id = ?",
                    "DELETE FROM sys_event_outbox WHERE tenant_id = ?",
                    "DELETE FROM sys_d3_workflow_instance WHERE tenant_id = ?",
                    "DELETE FROM sys_agent_os_step WHERE tenant_id = ?",
                    "DELETE FROM sys_agent_os_task WHERE tenant_id = ?",
                    "DELETE FROM audit_operation_log WHERE tenant_id = ?",
                    "DELETE FROM fe_ai_audit_log WHERE tenant_id = ?",
                    "DELETE FROM fe_ai_run_step WHERE tenant_id = ?",
                    "DELETE FROM fe_ai_approval WHERE tenant_id = ?",
                    "DELETE FROM fe_ai_run WHERE tenant_id = ?")) {
                try (PreparedStatement ps = c.prepareStatement(sql)) {
                    ps.setString(1, TENANT);
                    ps.executeUpdate();
                }
            }
        } catch (Exception ignored) {
            // ignore cleanup errors
        }
    }

    // ---------------- B-07 dry-run 零业务变更 + dry_run=false 拒绝 ----------------

    @Test
    void b07DryRunZeroBusinessChangeAndUnsupportedRejected() throws Exception {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        Map<String, Object> report = new LinkedHashMap<>();
        try (SqlSession s = factory.openSession(false);
             MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            LoginUser user = loginUser(TENANT, 101L, "workflow:step:edit", "workflow:task:reject");
            login.when(LoginHelper::getLoginUser).thenReturn(user);
            login.when(() -> LoginHelper.isSuperAdmin(101L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(101L);
            tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
            registerAction(s, "spec/actions/workflow.instance.start.json");
            registerAction(s, "spec/actions/d30102.decide.json");
            SysEventOutboxMapper outbox = s.getMapper(SysEventOutboxMapper.class);
            EventBackboneActionPort backbone = new EventBackboneActionService(
                    outbox, s.getMapper(SysEventSchemaMapper.class),
                    s.getMapper(SysEventConsumeLogMapper.class), OM);
            AtomicInteger execCalls = new AtomicInteger();
            ActionGatewayActionService gw = gateway(s, noopExecutor(execCalls), allowKernel(), backbone, audit(s));

            long invBefore = countTenant("sys_action_invocation", TENANT);
            long bizBefore = countTenant("sys_d3_workflow_instance", TENANT);
            long outboxBefore = countTenant("sys_event_outbox", TENANT);

            Map<String, Object> args = new LinkedHashMap<>();
            args.put("procKey", "leave");
            args.put("title", "dry-run 预览");
            String supportedKey = "rm-dry-ok-" + tag;
            Map<String, Object> dryOut = gw.invoke("workflow.instance.start", "1.0.0", args,
                    supportedKey, "classic", false, null, true);
            assertEquals("DRY_RUN", dryOut.get("status"));
            assertEquals(false, dryOut.get("sideEffects"));
            assertEquals(false, dryOut.get("idempotencyRecorded"));
            assertNotNull(dryOut.get("traceId"));
            assertNotNull(dryOut.get("auditId"));
            assertEquals(0, execCalls.get(), "dry-run 不得调用业务执行器");

            Map<String, Object> unsupportedArgs = new LinkedHashMap<>();
            unsupportedArgs.put("id", 12345);
            String unsupportedKey = "rm-dry-unsupported-" + tag;
            Map<String, Object> rejected = gw.invoke("d30102.decide", "1.0.0", unsupportedArgs,
                    unsupportedKey, "classic", false, null, true);
            assertEquals("FAILED", rejected.get("status"));
            assertEquals("ACTION_DRY_RUN_UNSUPPORTED", rejected.get("code"));
            assertNotNull(rejected.get("traceId"));
            assertNotNull(rejected.get("auditId"));

            // 提交本事务以免回滚影响计数：dry-run 写入的只有审计记录（用于可观测），业务/幂等/Outbox 必须 0 新增
            s.commit();
            long invAfter = countTenant("sys_action_invocation", TENANT);
            long bizAfter = countTenant("sys_d3_workflow_instance", TENANT);
            long outboxAfter = countTenant("sys_event_outbox", TENANT);
            long invForKeys = countWhere("SELECT count(*) FROM sys_action_invocation WHERE tenant_id = ? AND request_key IN (?,?)",
                    TENANT, supportedKey, unsupportedKey);
            long outboxForKeys = countWhere("SELECT count(*) FROM sys_event_outbox WHERE tenant_id = ? AND correlation_id IN (?,?)",
                    TENANT, supportedKey, unsupportedKey);
            long auditForTrace = countWhere("SELECT count(*) FROM audit_operation_log WHERE tenant_id = ? AND biz_code IN (?,?)",
                    TENANT, supportedKey, unsupportedKey);
            assertEquals(0L, invForKeys, "dry-run / 拒绝均不得落幂等调用单");
            assertEquals(0L, outboxForKeys, "dry-run / 拒绝均不得写 Outbox");
            assertEquals(0L, bizAfter - bizBefore, "dry-run 后业务表零变更");
            assertEquals(0, execCalls.get(), "dry_run=false 调用 dryRun=true 也不得执行业务");
            report.put("supportedDryRunStatus", dryOut.get("status"));
            report.put("supportedDryRunSideEffects", dryOut.get("sideEffects"));
            report.put("supportedDryRunTraceId", dryOut.get("traceId"));
            report.put("supportedDryRunAuditId", dryOut.get("auditId"));
            report.put("unsupportedStatus", rejected.get("status"));
            report.put("unsupportedCode", rejected.get("code"));
            report.put("unsupportedHttpSemantics", 422);
            report.put("unsupportedTraceId", rejected.get("traceId"));
            report.put("unsupportedAuditId", rejected.get("auditId"));
            report.put("executorCalls", execCalls.get());
            report.put("invocationRowsBefore", invBefore);
            report.put("invocationRowsAfter", invAfter);
            report.put("invocationRowsForKeys", invForKeys);
            report.put("businessRowsBefore", bizBefore);
            report.put("businessRowsAfter", bizAfter);
            report.put("outboxRowsBefore", outboxBefore);
            report.put("outboxRowsAfter", outboxAfter);
            report.put("outboxRowsForKeys", outboxForKeys);
            report.put("auditRowsForTrace", auditForTrace);
            writeReport("D3-01-04-dry-run", report);
        } finally {
            cleanupTenantActionArtifacts();
        }
    }

    // ---------------- B-09 故障注入：业务写后异常 / Outbox 失败 / 审计失败 → 回滚；成功一致 ----------------

    private static final class FailingBackbone implements EventBackboneActionPort {
        private final EventBackboneActionPort delegate;
        FailingBackbone(EventBackboneActionPort delegate) {
            this.delegate = delegate;
        }
        @Override
        public Map<String, Object> publish(String eventType, String version, String aggregateType,
                                           String aggregateId, Map<String, Object> payload, String correlationId) {
            return delegate.publish(eventType, version, aggregateType, aggregateId, payload, correlationId);
        }
        @Override
        public Map<String, Object> publishRuntime(String eventType, String version, String aggregateType,
                                                  String aggregateId, Map<String, Object> payload,
                                                  String correlationId) {
            // 先真实写一条 Outbox，再注入失败：验证事务回滚能把已写 Outbox 一并回滚
            delegate.publishRuntime(eventType, version, aggregateType, aggregateId, payload, correlationId);
            throw new ServiceException("[OUTBOX_WRITE_FAILED] 注入 Outbox 写失败");
        }
        @Override
        public Map<String, Object> registerSchema(String eventType, String version, Map<String, Object> schema) {
            return delegate.registerSchema(eventType, version, schema);
        }
        @Override
        public Map<String, Object> checkCompatibility(String eventType, String fromVersion, String toVersion) {
            return delegate.checkCompatibility(eventType, fromVersion, toVersion);
        }
        @Override
        public Map<String, Object> dispatchPending(int limit) {
            return delegate.dispatchPending(limit);
        }
        @Override
        public List<Map<String, Object>> listByCorrelation(String correlationId) {
            return delegate.listByCorrelation(correlationId);
        }
        @Override
        public List<Map<String, Object>> deadLetters() {
            return delegate.deadLetters();
        }
        @Override
        public Map<String, Object> replay(String eventId) {
            return delegate.replay(eventId);
        }
        @Override
        public Map<String, Object> consumeOnce(String consumer, String eventId) {
            return delegate.consumeOnce(consumer, eventId);
        }
    }

    private static final class FailingAuditService extends D3AuditTrailService {
        FailingAuditService(SqlSession session, ObjectMapper om) {
            super(session.getMapper(D3AuditTrailMapper.class), om);
        }
        @Override
        public String record(String tenantId, String action, String traceId, Long userId, String channel,
                             String caller, Long invocationId, Long runId, Long agentId, String paramsDigest,
                             String resultDigest, boolean success, int durationMs, String errorCode,
                             String errorMessage, boolean idempotentReplay, Map<String, Object> extraDetail) {
            String auditId = super.record(tenantId, action, traceId, userId, channel, caller, invocationId, runId,
                    agentId, paramsDigest, resultDigest, success, durationMs, errorCode, errorMessage,
                    idempotentReplay, extraDetail);
            // 仅成功审计注入写失败（此时业务与 Outbox 已写，主事务尚未提交）：
            // 业务/Outbox/已写审计必须整体回滚；首次待确认审计不属于故障注入点。
            if (extraDetail != null && "SUCCESS".equals(extraDetail.get("outcome"))) {
                throw new ServiceException("[AUDIT_WRITE_FAILED] 注入审计写失败");
            }
            return auditId;
        }
    }

    private static String createConfirmedAction(ActionGatewayActionService gw, SqlSession session,
                                                MockedStatic<LoginHelper> login,
                                                MockedStatic<TenantHelper> tenant, String requestKey, String instanceKey)
            throws Exception {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("procKey", "leave");
        args.put("title", "故障注入-" + requestKey);
        LoginUser applicant = loginUser(TENANT, 101L, "workflow:step:edit");
        LoginUser approver = loginUser(TENANT, 202L, "system:config:edit");
        login.when(LoginHelper::getLoginUser).thenReturn(applicant);
        login.when(() -> LoginHelper.isSuperAdmin(101L)).thenReturn(false);
        login.when(() -> LoginHelper.isSuperAdmin(202L)).thenReturn(false);
        login.when(LoginHelper::getUserId).thenReturn(101L);
        tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
        Map<String, Object> pending = gw.invoke("workflow.instance.start", "1.0.0", args,
                requestKey, "classic", false, null, false);
        assertEquals("PENDING_CONFIRMATION", pending.get("status"), "pending result=" + pending);
        // 模拟生产：首次 invoke 事务提交后再进入审批确认
        session.commit();
        Long hitlId = ((Number) pending.get("hitlId")).longValue();
        String confirmCode = String.valueOf(pending.get("confirmCode"));
        login.when(LoginHelper::getLoginUser).thenReturn(approver);
        login.when(LoginHelper::getUserId).thenReturn(202L);
        Map<String, Object> confirmed = gw.confirm(hitlId, "APPROVE", 202L, false);
        assertEquals("APPROVED", confirmed.get("state"));
        // 模拟生产：确认事务提交后再次凭确认码驱动
        session.commit();
        login.when(LoginHelper::getLoginUser).thenReturn(applicant);
        login.when(LoginHelper::getUserId).thenReturn(101L);
        return confirmCode;
    }

    @Test
    void b09FaultInjectionRollsBackBusinessOutboxAuditAndSuccessIsConsistent() throws Exception {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        Map<String, Object> report = new LinkedHashMap<>();
        // ---- 成功基线：业务表 + Outbox + 审计同事务一致 ----
        String okKey = "rm-b09-ok-" + tag;
        String okInst = "OK-" + tag;
        Map<String, Object> okResult;
        long okBusiness, okOutbox, okAudit, okFeAudit;
        String okOutboxId, okEventId, okAuditId;
        try (SqlSession s = factory.openSession(false);
             MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            registerAction(s, "spec/actions/workflow.instance.start.json");
            s.commit();
            SysEventOutboxMapper outbox = s.getMapper(SysEventOutboxMapper.class);
            EventBackboneActionPort backbone = new EventBackboneActionService(
                    outbox, s.getMapper(SysEventSchemaMapper.class), s.getMapper(SysEventConsumeLogMapper.class), OM);
            AtomicInteger calls = new AtomicInteger();
            ActionGatewayActionService gw = gateway(s, new BusinessWriteExecutor(s, calls, "OK", "RM-" + okInst),
                    allowKernel(), backbone, audit(s));
            String confirmCode = createConfirmedAction(gw, s, login, tenant, okKey, okInst);
            Map<String, Object> args = new LinkedHashMap<>();
            args.put("procKey", "leave");
            args.put("title", "故障注入-" + okKey);
            okResult = gw.invoke("workflow.instance.start", "1.0.0", args, okKey, "classic", false, confirmCode, false);
            assertEquals("SUCCESS", okResult.get("status"));
            assertNotNull(okResult.get("traceId"));
            assertNotNull(okResult.get("auditId"));
            okAuditId = String.valueOf(okResult.get("auditId"));
            s.commit();
        }
        okBusiness = countWhere("SELECT count(*) FROM sys_d3_workflow_instance WHERE tenant_id = ? AND instance_key = ?",
                TENANT, "RM-" + okInst);
        List<SysEventOutbox> okOutRows = selectOutbox(okKey);
        okOutbox = okOutRows.size();
        assertEquals(1L, okBusiness);
        assertEquals(1L, okOutbox);
        SysEventOutbox okRow = okOutRows.get(0);
        okOutboxId = String.valueOf(okRow.getOutboxId());
        okEventId = okRow.getEventId();
        assertEquals("D3WorkflowInstance", okRow.getAggregateType());
        var env = OM.readTree(okRow.getPayload());
        assertEquals(okKey, env.path("correlationId").asText());
        assertEquals(okKey, env.path("traceId").asText());
        Map<String, Object> trace = auditFromDb(okKey);
        okAudit = ((Number) trace.get("count")).longValue();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> auditLogs = (List<Map<String, Object>>) trace.get("auditLogs");
        Map<String, Object> detail = null;
        List<String> auditOutcomes = new ArrayList<>();
        long successAuditRows = 0;
        for (Map<String, Object> a : auditLogs) {
            @SuppressWarnings("unchecked")
            Map<String, Object> d = (Map<String, Object>) a.get("detail");
            auditOutcomes.add(String.valueOf(d.get("outcome")));
            if ("SUCCESS".equals(d.get("outcome"))) {
                detail = d;
                successAuditRows++;
            }
        }
        assertEquals(1L, successAuditRows, "成功路径必须恰有一条 SUCCESS 审计: " + auditOutcomes);
        assertTrue(okAudit >= 2, "待确认 + 成功审计均应留痕: " + auditOutcomes);
        assertNotNull(detail, "成功审计记录必须存在");
        assertEquals(okAuditId, detail.get("auditId"));
        assertEquals("SUCCESS", detail.get("outcome"));
        assertTrue(((List<?>) detail.get("eventIds")).contains(okEventId));
        assertTrue(str(detail.get("inputHash")).startsWith("sha256:"));
        Object feId = detail.get("feAiAuditLogId");
        assertNotNull(feId);
        okFeAudit = countWhere("SELECT count(*) FROM fe_ai_audit_log WHERE tenant_id = ? AND id = ?",
                TENANT, ((Number) feId).longValue());
        assertEquals(1L, okFeAudit, "fe_ai_audit_log 必须写入对应基线审计行");
        assertTrue(okAuditId.equals(String.valueOf(detail.get("auditId"))));
        // 清理成功样例，避免影响后续故障计数
        cleanupTenantActionArtifacts();

        // ---- 故障1：业务写后异常 ----
        Map<String, Object> fail1 = runFaultCase("BIZ_AFTER_WRITE_BOOM", "rm-b09-bizfail-" + tag, "BIZFAIL-" + tag, tag);
        // ---- 故障2：Outbox 写失败 ----
        Map<String, Object> fail2 = runFaultCase("OUTBOX_FAIL", "rm-b09-outboxfail-" + tag, "OUTBOIXFAIL-" + tag, tag);
        // ---- 故障3：审计写失败 ----
        Map<String, Object> fail3 = runFaultCase("AUDIT_FAIL", "rm-b09-auditfail-" + tag, "AUDITFAIL-" + tag, tag);

        Map<String, Object> successReport = new LinkedHashMap<>();
        successReport.put("requestKey", okKey);
        successReport.put("businessRows", okBusiness);
        successReport.put("outboxRows", okOutbox);
        successReport.put("outboxId", okOutboxId);
        successReport.put("eventId", okEventId);
        successReport.put("auditRows", okAudit);
        successReport.put("successAuditRows", 1L);
        successReport.put("feAiAuditLogRows", okFeAudit);
        successReport.put("traceId", okResult.get("traceId"));
        successReport.put("auditId", okAuditId);
        successReport.put("outboxEnvelopeHasTraceId", true);
        report.put("success", successReport);
        report.put("businessAfterWriteException", fail1);
        report.put("outboxWriteFailure", fail2);
        report.put("auditWriteFailure", fail3);
        writeReport("D3-01-04-fault-injection", report);
    }

    private static Map<String, Object> runFaultCase(String mode, String requestKey, String instanceKey, String tag)
            throws Exception {
        String confirmCode;
        ServiceException thrown;
        int calls;
        try (SqlSession s = factory.openSession(false);
             MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            registerAction(s, "spec/actions/workflow.instance.start.json");
            s.commit();
            String manifestJson = Files.readString(
                    resolveRepoFile("spec/actions/workflow.instance.start.json"), StandardCharsets.UTF_8);
            SysEventOutboxMapper outboxMapper = s.getMapper(SysEventOutboxMapper.class);
            EventBackboneActionPort baseBackbone = new EventBackboneActionService(
                    outboxMapper, s.getMapper(SysEventSchemaMapper.class),
                    s.getMapper(SysEventConsumeLogMapper.class), OM);
            EventBackboneActionPort backbone = "OUTBOX_FAIL".equals(mode) ? new FailingBackbone(baseBackbone) : baseBackbone;
            AtomicInteger callsRef = new AtomicInteger();
            ActionExecutorPort executor = new BusinessWriteExecutor(s, callsRef, "BIZ_AFTER_WRITE_BOOM".equals(mode)
                    ? "THROW_AFTER_WRITE" : "OK", "RM-" + instanceKey);
            D3AuditTrailService auditService = "AUDIT_FAIL".equals(mode)
                    ? new FailingAuditService(s, OM) : audit(s);
            ActionGatewayActionService gw = gateway(s, executor, allowKernel(), backbone, auditService);
            // 先让 redefine（REQUIRES_NEW 内部使用独立连接，必须提交）提交 definition 后再创建确认单
            try {
                confirmCode = createConfirmedAction(gw, s, login, tenant, requestKey, instanceKey);
            } catch (Exception e) {
                throw new IllegalStateException("setup confirm failed for mode " + mode, e);
            }
            Map<String, Object> args = new LinkedHashMap<>();
            args.put("procKey", "leave");
            args.put("title", "故障注入-" + requestKey);
            try {
                gw.invoke("workflow.instance.start", "1.0.0", args, requestKey, "classic", false, confirmCode, false);
                throw new AssertionError("注入 " + mode + " 必须抛异常并使事务回滚");
            } catch (ServiceException e) {
                thrown = e;
            } finally {
                // 模拟 Spring @Transactional 回滚主事务
                s.rollback();
            }
            calls = callsRef.get();
        }
        long business = countWhere("SELECT count(*) FROM sys_d3_workflow_instance WHERE tenant_id = ? AND instance_key = ?",
                TENANT, "RM-" + instanceKey);
        long outbox = countWhere("SELECT count(*) FROM sys_event_outbox WHERE tenant_id = ? AND correlation_id = ?",
                TENANT, requestKey);
        long successAudit = countWhere("SELECT count(*) FROM audit_operation_log WHERE tenant_id = ? AND biz_code = ? "
                + "AND detail_json LIKE '%\"outcome\":\"SUCCESS\"%'", TENANT, requestKey);
        List<SysActionInvocation> invs = selectInvocations(requestKey);
        long failedInvocations = invs.stream().filter(i -> "FAILED".equals(i.getStatus())).count();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("mode", mode);
        out.put("exception", thrown.getMessage());
        out.put("executorCalls", calls);
        out.put("businessRowsAfterRollback", business);
        out.put("outboxRowsAfterRollback", outbox);
        out.put("successAuditRowsAfterRollback", successAudit);
        out.put("invocationStatuses", invs.stream().map(SysActionInvocation::getStatus).toList());
        out.put("failedInvocationRows", failedInvocations);
        assertEquals(0L, business, mode + " 必须回滚业务表");
        assertEquals(0L, outbox, mode + " 必须回滚 Outbox");
        assertEquals(0L, successAudit, mode + " 必须回滚成功审计");
        assertEquals(1L, failedInvocations, mode + " 失败调用单应落 FAILED 审计");
        return out;
    }

    private static List<SysEventOutbox> selectOutbox(String correlationId) {
        try (SqlSession s = factory.openSession(true)) {
            return s.getMapper(SysEventOutboxMapper.class).selectList(new QueryWrapper<SysEventOutbox>()
                    .eq("tenant_id", TENANT).eq("correlation_id", correlationId).orderByAsc("outbox_id"));
        }
    }

    private static List<SysActionInvocation> selectInvocations(String requestKey) {
        try (SqlSession s = factory.openSession(true)) {
            return s.getMapper(SysActionInvocationMapper.class).selectList(new QueryWrapper<SysActionInvocation>()
                    .eq("tenant_id", TENANT).eq("request_key", requestKey).orderByAsc("invocation_id"));
        }
    }

    private static Map<String, Object> auditFromDb(String traceId) throws Exception {
        try (SqlSession s = factory.openSession(true)) {
            return new D3AuditTrailService(s.getMapper(D3AuditTrailMapper.class), OM).trace(TENANT, traceId);
        }
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }

    private static long listSize(Object o) {
        return o instanceof java.util.Collection<?> c ? c.size() : 0L;
    }

    // ---------------- B-15 workflow.ai.step 网关 + Outbox 实测 ----------------

    @Test
    void b15WorkflowAiStepThroughGatewayWithRealAgentOsExecutorAndOutboxGate() throws Exception {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        String reqKey = "rm-aistep-" + tag;
        Map<String, Object> report = new LinkedHashMap<>();
        long taskBefore = countTenant("sys_agent_os_task", TENANT);
        try (SqlSession s = factory.openSession(false);
             MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            LoginUser user = loginUser(TENANT, 101L, "system:config:edit", "system:config:list");
            login.when(LoginHelper::getLoginUser).thenReturn(user);
            login.when(() -> LoginHelper.isSuperAdmin(101L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(101L);
            tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
            registerAction(s, "spec/actions/workflow.ai.step.json");
            SysEventOutboxMapper outbox = s.getMapper(SysEventOutboxMapper.class);
            EventBackboneActionPort backbone = new EventBackboneActionService(
                    outbox, s.getMapper(SysEventSchemaMapper.class), s.getMapper(SysEventConsumeLogMapper.class), OM);
            AgentOsActionService agentOs = new AgentOsActionService(
                    s.getMapper(SysAgentOsTaskMapper.class), s.getMapper(SysAgentOsStepMapper.class),
                    OM, s.getMapper(SysAgentOsDeadLetterMapper.class), null);
            ActionExecutorPort executor = new ActionExecutorPort() {
                @Override
                public Map<String, Object> execute(String actionCode, Map<String, Object> args,
                                                   String tenantId, Long userId) {
                    String goal = String.valueOf(args.getOrDefault("goal", ""));
                    String type = String.valueOf(args.getOrDefault("taskType", "workflow"));
                    return agentOs.createTask(type, type, goal, args, 6, Map.of());
                }
                @Override
                public Map<String, Object> compensate(String c, Map<String, Object> a, String t, Long u) {
                    return Map.of();
                }
            };
            ActionGatewayActionService gw = gateway(s, executor, allowKernel(), backbone, audit(s));
            Map<String, Object> args = new LinkedHashMap<>();
            args.put("goal", "AI 步骤真实建任务 Outbox 实测");
            args.put("taskType", "workflow");
            Map<String, Object> out = gw.invoke("workflow.ai.step", "1.0.0", args, reqKey, "agent", true, null, false);
            assertEquals("SUCCESS", out.get("status"));
            assertNotNull(out.get("traceId"));
            assertNotNull(out.get("auditId"));
            @SuppressWarnings("unchecked")
            Map<String, Object> result = (Map<String, Object>) out.get("result");
            Object taskId = result.get("taskId");
            assertNotNull(taskId, "真实 AgentOsActionService 应创建任务行");
            List<SysEventOutbox> outboxRows = outbox.selectList(new QueryWrapper<SysEventOutbox>()
                    .eq("tenant_id", TENANT).eq("correlation_id", reqKey));
            List<SysAgentOsTask> tasks = s.getMapper(SysAgentOsTaskMapper.class).selectList(
                    new QueryWrapper<SysAgentOsTask>().eq("tenant_id", TENANT));
            Map<String, Object> trace = new D3AuditTrailService(s.getMapper(D3AuditTrailMapper.class), OM)
                    .trace(TENANT, reqKey);
            assertEquals(0, outboxRows.size(), "workflow.ai.step 声明 events=[]，不得产生多余 Outbox 事件");
            assertEquals(1, tasks.size(), "应真实写入一条 sys_agent_os_task");
            assertEquals(1, ((Number) trace.get("count")).intValue(), "应写入一条审计记录");
            report.put("requestKey", reqKey);
            report.put("action", "workflow.ai.step");
            report.put("declaredEvents", List.of());
            report.put("outboxRowsForRequestKey", outboxRows.size());
            report.put("extraOutboxEvents", 0);
            report.put("taskId", taskId);
            report.put("taskCountInTx", tasks.size());
            report.put("taskCountBefore", taskBefore);
            report.put("status", out.get("status"));
            report.put("traceId", out.get("traceId"));
            report.put("auditId", out.get("auditId"));
            report.put("auditRows", trace.get("count"));
            s.rollback();
        }
        assertEquals(taskBefore, countTenant("sys_agent_os_task", TENANT), "事务回滚后任务表应零污染");
        writeReport("D3-01-04-ai-step-outbox", report);
    }

    // ---------------- D-03 审计账本 §9.3 + traceId 串联 run→step→action→approval→outbox ----------------

    @Test
    void d03AuditTrailFieldsAndTraceIdChainAcrossRunStepApprovalActionOutbox() throws Exception {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        String traceId = "TRACE-D3-" + tag; // 同时作为 request_key / traceId / correlationId
        long runId = 900_000L + Math.abs(tag.hashCode() % 10_000);
        long stepId = runId + 1;
        long approvalId = runId + 2;
        Map<String, Object> report = new LinkedHashMap<>();
        Map<String, Object> chainView = null;
        try (SqlSession s = factory.openSession(false);
             MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            LoginUser applicant = loginUser(TENANT, 101L, "workflow:step:edit");
            login.when(LoginHelper::getLoginUser).thenReturn(applicant);
            login.when(() -> LoginHelper.isSuperAdmin(101L)).thenReturn(false);
            login.when(() -> LoginHelper.isSuperAdmin(202L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(101L);
            tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
            registerAction(s, "spec/actions/workflow.instance.start.json");
            s.commit();
            // AI 运行时（workai 模块）的 run/step/approval 记录：现有表无 trace_id 列，traceId 落 JSON/文本字段
            Connection conn = s.getConnection();
            LocalDateTime now = LocalDateTime.now();
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO fe_ai_run (id, user_id, trigger_type, status, input_text, state_json, tenant_id, create_time) "
                            + "VALUES (?, ?, 'CHAT', 'RUNNING', ?, ?, ?, ?)")) {
                ps.setLong(1, runId);
                ps.setLong(2, 101L);
                ps.setString(3, "{\"goal\":\"流程整改\"}");
                ps.setString(4, "{\"traceId\":\"" + traceId + "\"}");
                ps.setString(5, TENANT);
                ps.setObject(6, now);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO fe_ai_run_step (id, run_id, seq, step_type, name, status, input_text, output_text, "
                            + "duration_ms, tenant_id, create_time) VALUES (?, ?, 1, 'ACTION', 'workflow.instance.start', "
                            + "'RUNNING', ?, ?, 0, ?, ?)")) {
                ps.setLong(1, stepId);
                ps.setLong(2, runId);
                ps.setString(3, "{\"traceId\":\"" + traceId + "\"}");
                ps.setString(4, "{\"stepKey\":\"s1\"}");
                ps.setString(5, TENANT);
                ps.setObject(6, now);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO fe_ai_approval (id, run_id, user_id, tool_code, tool_name, params_json, params_digest, "
                            + "summary, status, approver_id, approve_time, expire_time, tenant_id, create_time) "
                            + "VALUES (?, ?, 101, 'workflow.instance.start', '发起流程', ?, ?, '人工确认', 'APPROVED', "
                            + "202, ?, ?, ?, ?)")) {
                ps.setLong(1, approvalId);
                ps.setLong(2, runId);
                ps.setString(3, "{\"traceId\":\"" + traceId + "\",\"procKey\":\"leave\"}");
                ps.setString(4, sha256Hex(traceId));
                ps.setObject(5, now);
                ps.setObject(6, now.plusHours(1));
                ps.setString(7, TENANT);
                ps.setObject(8, now);
                ps.executeUpdate();
            }
            SysEventOutboxMapper outbox = s.getMapper(SysEventOutboxMapper.class);
            EventBackboneActionPort backbone = new EventBackboneActionService(
                    outbox, s.getMapper(SysEventSchemaMapper.class), s.getMapper(SysEventConsumeLogMapper.class), OM);
            AtomicInteger calls = new AtomicInteger();
            D3AuditTrailService audit = audit(s);
            ActionGatewayActionService gw = gateway(s, new BusinessWriteExecutor(s, calls, "OK"),
                    allowKernel(), backbone, audit);
            Map<String, Object> args = new LinkedHashMap<>();
            args.put("procKey", "leave");
            args.put("title", "审计链路");
            Map<String, Object> pending = gw.invoke("workflow.instance.start", "1.0.0", args,
                    traceId, "classic", false, null, false);
            assertEquals("PENDING_CONFIRMATION", pending.get("status"), "pending result=" + pending);
            Long hitlId = ((Number) pending.get("hitlId")).longValue();
            String confirmCode = String.valueOf(pending.get("confirmCode"));
            s.commit();
            login.when(LoginHelper::getLoginUser).thenReturn(loginUser(TENANT, 202L, "system:config:edit"));
            login.when(LoginHelper::getUserId).thenReturn(202L);
            gw.confirm(hitlId, "APPROVE", 202L, false);
            s.commit();
            login.when(LoginHelper::getLoginUser).thenReturn(applicant);
            login.when(LoginHelper::getUserId).thenReturn(101L);
            Map<String, Object> done = gw.invoke("workflow.instance.start", "1.0.0", args,
                    traceId, "classic", false, confirmCode, false);
            assertEquals("SUCCESS", done.get("status"));
            String auditId = String.valueOf(done.get("auditId"));
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE fe_ai_run SET status='SUCCEEDED', output_text=? WHERE id=?")) {
                ps.setString(1, "{\"traceId\":\"" + traceId + "\",\"actionId\":\"" + auditId + "\"}");
                ps.setLong(2, runId);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE fe_ai_run_step SET status='SUCCESS', output_text=? WHERE id=?")) {
                ps.setString(1, "{\"traceId\":\"" + traceId + "\",\"outcome\":\"SUCCESS\"}");
                ps.setLong(2, stepId);
                ps.executeUpdate();
            }
            s.commit();
            chainView = new D3AuditTrailService(s.getMapper(D3AuditTrailMapper.class), OM).traceChain(traceId);
        }
        long runHits = countWhere("SELECT count(*) FROM fe_ai_run WHERE tenant_id = ? AND id = ? AND state_json LIKE ?",
                TENANT, runId, "%" + traceId + "%");
        long stepHits = countWhere("SELECT count(*) FROM fe_ai_run_step WHERE tenant_id = ? AND id = ? AND input_text LIKE ?",
                TENANT, stepId, "%" + traceId + "%");
        long approvalHits = countWhere("SELECT count(*) FROM fe_ai_approval WHERE tenant_id = ? AND id = ? AND params_json LIKE ?",
                TENANT, approvalId, "%" + traceId + "%");
        long invocationHits = countWhere("SELECT count(*) FROM sys_action_invocation WHERE tenant_id = ? AND trace_id = ? AND status = 'SUCCESS'",
                TENANT, traceId);
        long outboxHits = countWhere("SELECT count(*) FROM sys_event_outbox WHERE tenant_id = ? AND correlation_id = ? AND event_type = 'D3WorkflowInstanceStarted'",
                TENANT, traceId);
        Map<String, Object> trace = auditFromDb(traceId);
        long auditHits = ((Number) trace.get("count")).longValue();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> auditLogs = (List<Map<String, Object>>) trace.get("auditLogs");
        Map<String, Object> successDetail = null;
        for (Map<String, Object> a : auditLogs) {
            @SuppressWarnings("unchecked")
            Map<String, Object> d = (Map<String, Object>) a.get("detail");
            if ("SUCCESS".equals(d.get("outcome"))) {
                successDetail = d;
            }
        }
        assertNotNull(successDetail, "成功审计记录必须存在");
        final Map<String, Object> successDetailFinal = successDetail;
        Set<String> requiredFields = new LinkedHashSet<>(List.of("auditId", "traceId", "tenantId", "runId", "stepId",
                "action", "actionVersion", "capabilityType", "risk", "channel", "actorUserId", "actorRole",
                "onBehalfOfUserId", "applicantUserId", "approverUserIds", "idempotencyKey", "idempotentReplay",
                "inputHash", "input", "preconditionsResult", "confirmation", "approval", "before", "after", "diff",
                "eventIds", "outcome", "errorCode", "durationMs", "createdAt", "feAiAuditLogId"));
        List<String> missing = requiredFields.stream().filter(k -> !successDetailFinal.containsKey(k)).toList();
        long feHits = countWhere("SELECT count(*) FROM fe_ai_audit_log WHERE tenant_id = ? AND id = ? AND success = '1' "
                + "AND tool_code = ?", TENANT, ((Number) successDetail.get("feAiAuditLogId")).longValue(),
                "workflow.instance.start");
        assertEquals(1L, runHits, "run 可按 traceId 串到");
        assertEquals(1L, stepHits, "step 可按 traceId 串到");
        assertEquals(1L, approvalHits, "approval 可按 traceId 串到");
        assertEquals(1L, invocationHits, "action 调用单 trace_id 可按 traceId 串到");
        assertEquals(1L, outboxHits, "outbox correlation_id 可按 traceId 串到");
        assertTrue(auditHits >= 1, "audit_operation_log 可按 traceId 串到");
        assertEquals(1L, feHits, "fe_ai_audit_log 可按 detail.feAiAuditLogId 串到");
        assertTrue(missing.isEmpty(), "审计 §9.3 字段缺失: " + missing);
        assertEquals(traceId, successDetail.get("traceId"));
        assertEquals("SUCCESS", successDetail.get("outcome"));
        assertNotNull(chainView, "traceChain 应返回串联结果");
        @SuppressWarnings("unchecked")
        Map<String, Object> chain = (Map<String, Object>) chainView.get("chain");
        long runsInChain = listSize(chain.get("runs"));
        long stepsInChain = listSize(chain.get("steps"));
        long approvalsInChain = listSize(chain.get("approvals"));
        long invocationsInChain = listSize(chain.get("actionInvocations"));
        long outboxInChain = listSize(chain.get("outboxEvents"));
        long feAuditInChain = listSize(chain.get("feAiAuditLogs"));
        assertEquals(1L, runsInChain, "traceChain 应串到 run");
        assertEquals(1L, stepsInChain, "traceChain 应串到 step");
        assertEquals(1L, approvalsInChain, "traceChain 应串到 approval");
        assertTrue(invocationsInChain >= 1L, "traceChain 应串到 action 调用单");
        assertEquals(1L, outboxInChain, "traceChain 应串到 outbox 事件");
        assertTrue(feAuditInChain >= 1L, "traceChain 应串到 fe_ai_audit_log");
        report.put("traceId", traceId);
        report.put("auditId", successDetail.get("auditId"));
        report.put("feAiAuditLogId", successDetail.get("feAiAuditLogId"));
        report.put("chain", Map.of(
                "runHits", runHits,
                "stepHits", stepHits,
                "approvalHits", approvalHits,
                "actionInvocationHits", invocationHits,
                "outboxHits", outboxHits,
                "auditOperationLogHits", auditHits,
                "feAiAuditLogHits", feHits));
        report.put("chainView", Map.of(
                "runs", runsInChain,
                "steps", stepsInChain,
                "approvals", approvalsInChain,
                "actionInvocations", invocationsInChain,
                "outboxEvents", outboxInChain,
                "feAiAuditLogs", feAuditInChain));
        report.put("chainQuery", "D3AuditTrailService.traceChain(traceId) / GET /workai/admin/ai-native/audit/{traceId}");
        report.put("requiredFieldsMissing", missing);
        report.put("auditDetailSample", successDetail);
        report.put("note", "run/step/approval 行由测试通过真实 PG 插入（AI 运行时位于 workai 模块，不在本 Worker 可改范围）；"
                + "action/invocation/outbox/audit 由真实 Action 网关 + EventBackbone + D3AuditTrailService 写入。"
                + "现有表无 trace_id 列，run/step/approval 将 traceId 写入 state_json/input_text/params_json，"
                + "action/outbox 使用 trace_id/correlation_id，审计以 audit_operation_log.biz_code=traceId 串联；"
                + "可查性由 D3AuditTrailService.traceChain(traceId) 实测（chainView 各表命中数），并由 "
                + "GET /workai/admin/ai-native/audit/{traceId}（AiNativeAuditController）对外暴露同一查询。");
        writeReport("D3-01-04-audit-trace", report);
        cleanupTenantActionArtifacts();
    }

    // ---------------- D3-01-04 e_sec 匿名 / 无权限断言 ----------------

    @Test
    void d30104SecurityAnonymousAndUnauthorizedRejected() throws Exception {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        Map<String, Object> report = new LinkedHashMap<>();
        long invBefore = countTenant("sys_action_invocation", TENANT);
        long bizBefore = countTenant("sys_d3_workflow_instance", TENANT);
        try (SqlSession s = factory.openSession(false);
             MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            registerAction(s, "spec/actions/workflow.instance.start.json");
            s.commit();
            SysEventOutboxMapper outbox = s.getMapper(SysEventOutboxMapper.class);
            EventBackboneActionPort backbone = new EventBackboneActionService(
                    outbox, s.getMapper(SysEventSchemaMapper.class), s.getMapper(SysEventConsumeLogMapper.class), OM);
            AtomicInteger calls = new AtomicInteger();
            ActionGatewayActionService gw = gateway(s, new BusinessWriteExecutor(s, calls, "OK"),
                    allowKernel(), backbone, audit(s));
            Map<String, Object> args = new LinkedHashMap<>();
            args.put("procKey", "leave");
            args.put("title", "匿名拒绝");
            // 匿名
            login.when(LoginHelper::getLoginUser).thenReturn(null);
            tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
            ServiceException anon = assertThrows(ServiceException.class,
                    () -> gw.invoke("workflow.instance.start", "1.0.0", args, "rm-sec-anon-" + tag,
                            "classic", false, null, false));
            assertTrue(anon.getMessage().contains("ACTION_FORBIDDEN") || anon.getMessage().contains("ACTIVE")
                    || anon.getMessage().contains("未登录"), anon.getMessage());
            // 已登录但无权限 + Policy DENY
            LoginUser noPerm = loginUser(TENANT, 303L, "workflow:task:query");
            login.when(LoginHelper::getLoginUser).thenReturn(noPerm);
            login.when(() -> LoginHelper.isSuperAdmin(303L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(303L);
            ActionGatewayActionService denyGw = gateway(s, new BusinessWriteExecutor(s, calls, "OK"),
                    denyKernel(), backbone, audit(s));
            Map<String, Object> denied = denyGw.invoke("workflow.instance.start", "1.0.0", args,
                    "rm-sec-noperm-" + tag, "classic", false, null, false);
            assertEquals("FAILED", denied.get("status"));
            assertTrue("ACTION_FORBIDDEN".equals(denied.get("code"))
                    || "ACTION_POLICY_RBAC_MISMATCH".equals(denied.get("code")), String.valueOf(denied));
            s.commit();
            long invAfter = countTenant("sys_action_invocation", TENANT);
            long bizAfter = countTenant("sys_d3_workflow_instance", TENANT);
            assertEquals(0L, countWhere("SELECT count(*) FROM sys_action_invocation WHERE tenant_id = ? AND request_key IN (?,?)",
                    TENANT, "rm-sec-anon-" + tag, "rm-sec-noperm-" + tag));
            assertEquals(0, calls.get(), "匿名/无权限不得执行业务");
            assertEquals(invBefore, invAfter);
            assertEquals(bizBefore, bizAfter);
            report.put("anonymousRejected", anon.getMessage());
            report.put("missingPermissionStatus", denied.get("status"));
            report.put("missingPermissionCode", denied.get("code"));
            report.put("missingPermissionMessage", denied.get("message"));
            report.put("executorCalls", calls.get());
            report.put("businessRowsBefore", bizBefore);
            report.put("businessRowsAfter", bizAfter);
            report.put("invocationRowsBefore", invBefore);
            report.put("invocationRowsAfter", invAfter);
            writeReport("D3-01-04-security", report);
        } finally {
            cleanupTenantActionArtifacts();
        }
    }
}
