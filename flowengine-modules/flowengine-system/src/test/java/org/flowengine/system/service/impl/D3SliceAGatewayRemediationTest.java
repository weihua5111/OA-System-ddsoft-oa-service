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
import org.flowengine.common.web.handler.GlobalExceptionHandler;
import org.flowengine.system.controller.system.D3WfAiOrchestrationGovernanceController;
import org.flowengine.system.controller.system.D3WorkflowInstanceGovernanceController;
import org.flowengine.system.controller.system.D3WorkflowModelGovernanceController;
import org.flowengine.system.domain.D3WfAiOrchestration;
import org.flowengine.system.domain.SysActionDefinition;
import org.flowengine.system.domain.SysActionHitl;
import org.flowengine.system.domain.SysActionInvocation;
import org.flowengine.system.domain.SysD3Confirmation;
import org.flowengine.system.domain.SysD3WorkflowInstance;
import org.flowengine.system.domain.SysD3WorkflowModel;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.D3AuditTrailMapper;
import org.flowengine.system.mapper.D3WfAiOrchestrationMapper;
import org.flowengine.system.mapper.SysActionDefinitionMapper;
import org.flowengine.system.mapper.SysActionHitlMapper;
import org.flowengine.system.mapper.SysActionInvocationMapper;
import org.flowengine.system.mapper.SysD3ConfirmationMapper;
import org.flowengine.system.mapper.SysD3WorkflowInstanceMapper;
import org.flowengine.system.mapper.SysD3WorkflowModelMapper;
import org.flowengine.system.mapper.SysEventConsumeLogMapper;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.flowengine.system.mapper.SysEventSchemaMapper;
import org.flowengine.system.service.ActionExecutorPort;
import org.flowengine.system.service.D3WfAiOrchestrationActionPort;
import org.flowengine.system.service.D3WorkflowInstanceActionPort;
import org.flowengine.system.service.D3WorkflowModelActionPort;
import org.flowengine.system.service.EventBackboneActionPort;
import org.flowengine.system.service.PolicyKernelActionPort;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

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
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiFunction;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * D3 流程域切片 A（D3-01-01 模型 / D3-01-02 实例 / D3-01-03 AI 编排）ActionGateway 真实 PG 整改证据：
 * B-06 并发同 request_key、B-07 dryRun 语义、B-15 traceId/auditId、D-03 审计账本按 traceId 串联、租户 dataScope。
 * 同时补齐 D3 治理 Controller MockMvc 与 D3WorkflowModelActionService 校验收支的覆盖率缺口。
 * 密码/签名密钥只从进程环境变量读取，不硬编码、不回显。
 */
@Tag("integration")
@Tag("local")
class D3SliceAGatewayRemediationTest {

    private static final String JDBC = setting("d3.it.jdbc", "D3_IT_JDBC",
            "jdbc:postgresql://127.0.0.1:5432/postgres");
    private static final String USER = setting("d3.it.user", "D3_IT_USER", "postgres");
    private static final String PWD = setting("d3.it.password", "D3_IT_PASSWORD", null);
    private static final String SECRET = setting("d3.it.signingSecret", "D3_IT_SIGNING_SECRET", null);
    private static final String TENANT = "D3WFGW";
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

    /** 懒初始化：真实 PG 用例缺失环境变量时 fail-fast 抛错，不 assumeTrue 跳过。 */
    private static synchronized void ensureDb() {
        if (factory != null) {
            return;
        }
        if (PWD == null || PWD.isBlank()) {
            throw new IllegalStateException("D3SliceAGatewayRemediationTest requires D3_IT_PASSWORD (never hardcoded)");
        }
        if (SECRET == null || SECRET.isBlank()) {
            throw new IllegalStateException("D3SliceAGatewayRemediationTest requires D3_IT_SIGNING_SECRET (never hardcoded)");
        }
        ds = new PooledDataSource("org.postgresql.Driver", JDBC, USER, PWD);
        ds.setPoolMaximumActiveConnections(24);
        MybatisConfiguration cfg = new MybatisConfiguration();
        cfg.setEnvironment(new Environment("d3wfgw", new JdbcTransactionFactory(), ds));
        GlobalConfig gc = new GlobalConfig();
        gc.setDbConfig(new GlobalConfig.DbConfig());
        GlobalConfigUtils.setGlobalConfig(cfg, gc);
        for (Class<?> mapper : List.of(SysActionDefinitionMapper.class, SysActionInvocationMapper.class,
                SysActionHitlMapper.class, SysEventOutboxMapper.class, SysEventSchemaMapper.class,
                SysEventConsumeLogMapper.class, SysD3WorkflowModelMapper.class, SysD3WorkflowInstanceMapper.class,
                D3WfAiOrchestrationMapper.class, SysD3ConfirmationMapper.class, D3AuditTrailMapper.class)) {
            cfg.addMapper(mapper);
        }
        factory = new MybatisSqlSessionFactoryBuilder().build(cfg);
    }

    @AfterAll
    static void closeDb() {
        if (factory == null) {
            return;
        }
        cleanupTenantArtifacts();
        if (ds != null) {
            ds.forceCloseAll();
        }
    }

    @BeforeEach
    void cleanBeforeEach() {
        if (factory != null) {
            cleanupTenantArtifacts();
        }
    }

    @AfterEach
    void cleanAfterEach() {
        if (factory != null) {
            cleanupTenantArtifacts();
        }
    }

    private static void cleanupTenantArtifacts() {
        if (factory == null) {
            return;
        }
        try (SqlSession s = factory.openSession(true)) {
            Connection c = s.getConnection();
            for (String sql : List.of(
                    "DELETE FROM sys_action_hitl WHERE tenant_id = ?",
                    "DELETE FROM sys_action_invocation WHERE tenant_id = ?",
                    "DELETE FROM sys_action_definition WHERE tenant_id = ?",
                    "DELETE FROM sys_event_outbox WHERE tenant_id = ?",
                    "DELETE FROM sys_d3_workflow_model WHERE tenant_id = ?",
                    "DELETE FROM sys_d3_workflow_instance WHERE tenant_id = ?",
                    "DELETE FROM sys_d3_wf_ai_orch WHERE tenant_id = ?",
                    "DELETE FROM sys_d3_confirmation WHERE tenant_id = ?",
                    "DELETE FROM audit_operation_log WHERE tenant_id = ?",
                    "DELETE FROM fe_ai_audit_log WHERE tenant_id = ?",
                    "DELETE FROM fe_ai_run_step WHERE tenant_id = ?",
                    "DELETE FROM fe_ai_approval WHERE tenant_id = ?",
                    "DELETE FROM fe_ai_run WHERE tenant_id = ?")) {
                try (PreparedStatement ps = c.prepareStatement(sql)) {
                    ps.setString(1, TENANT);
                    ps.executeUpdate();
                } catch (Exception ignored) {
                    // 表不存在或并发清理冲突不影响后续清理
                }
            }
        } catch (Exception ignored) {
            // ignore cleanup errors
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

    private static void auth(MockedStatic<LoginHelper> login, MockedStatic<TenantHelper> tenant, List<String> perms) {
        LoginUser user = loginUser(TENANT, 101L, perms.toArray(new String[0]));
        login.when(LoginHelper::getLoginUser).thenReturn(user);
        login.when(() -> LoginHelper.isSuperAdmin(101L)).thenReturn(false);
        login.when(LoginHelper::getUserId).thenReturn(101L);
        tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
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

    private static String readRawField(String ref, String field) {
        try {
            Path p = resolveRepoFile(ref);
            Map<String, Object> raw = OM.readValue(Files.readString(p, StandardCharsets.UTF_8), LinkedHashMap.class);
            Object v = raw.get(field);
            return v == null ? null : String.valueOf(v);
        } catch (Exception e) {
            return null;
        }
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

    private static void registerAction(SqlSession s, String manifestRef) throws Exception {
        String manifestJson = Files.readString(resolveRepoFile(manifestRef), StandardCharsets.UTF_8);
        Map<String, Object> manifest = OM.readValue(manifestJson, LinkedHashMap.class);
        String actionCode = String.valueOf(manifest.get("action"));
        String actionVersion = String.valueOf(manifest.get("version"));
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

    private static EventBackboneActionPort backbone(SqlSession s) {
        return new EventBackboneActionService(
                s.getMapper(SysEventOutboxMapper.class),
                s.getMapper(SysEventSchemaMapper.class),
                s.getMapper(SysEventConsumeLogMapper.class), OM);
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

    private static D3AuditTrailService audit(SqlSession session) {
        return new D3AuditTrailService(session.getMapper(D3AuditTrailMapper.class), OM);
    }

    private static long countTenant(String table) throws Exception {
        try (SqlSession s = factory.openSession(true);
             PreparedStatement ps = s.getConnection().prepareStatement(
                     "SELECT count(*) FROM " + table + " WHERE tenant_id = ?")) {
            ps.setString(1, TENANT);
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

    private static String validModelJson(String modelKey) {
        return "{\"modelKey\":\"" + modelKey + "\",\"modelName\":\"网关整改流程\",\"formKey\":\"leaveForm\","
                + "\"steps\":[{\"key\":\"start\",\"type\":\"START\"},{\"key\":\"approve\",\"type\":\"APPROVAL\"},"
                + "{\"key\":\"end\",\"type\":\"END\"}],"
                + "\"variables\":[{\"key\":\"days\",\"type\":\"NUMBER\"}],"
                + "\"conditions\":[{\"stepKey\":\"approve\",\"variableKey\":\"days\"}],"
                + "\"modelEditorJson\":\"{\\\"legacy\\\":true}\",\"modelSvgXml\":\"<svg><g/></svg>\","
                + "\"formJson\":{\"fields\":[{\"name\":\"days\"}]}}";
    }

    /**
     * 真实业务写入执行器：按 Action 码委派到真实 D3 领域服务（同一 SqlSession 事务），
     * 仅做参数归一化（与 flowengine-server 的 D3WorkflowSliceAActionExtension 映射规则一致）。
     */
    private static final class D3SliceAExecutor implements ActionExecutorPort {
        private final SqlSession session;
        private final AtomicInteger calls;

        D3SliceAExecutor(SqlSession session, AtomicInteger calls) {
            this.session = session;
            this.calls = calls;
        }

        @Override
        public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
            calls.incrementAndGet();
            Map<String, Object> a = args == null ? Map.of() : args;
            D3ActionSupport support = new D3ActionSupport(session.getMapper(SysEventOutboxMapper.class), OM);
            D3SecuritySupport security = new D3SecuritySupport(SECRET);
            D3ConfirmationStore confirmations = new D3ConfirmationStore(
                    session.getMapper(SysD3ConfirmationMapper.class), security);
            return switch (actionCode) {
                case "d30101.save" -> new D3WorkflowModelActionService(
                        session.getMapper(SysD3WorkflowModelMapper.class), support, OM)
                        .save(stringArg(a, "modelJson"), stringArg(a, "requestKey"), boolArg(a, "aiOriginated"));
                case "d30101.publish" -> new D3WorkflowModelActionService(
                        session.getMapper(SysD3WorkflowModelMapper.class), support, OM)
                        .publish(longArg(a, "id"), boolArg(a, "aiOriginated"));
                case "d30102.start" -> {
                    Map<String, Object> spec = new LinkedHashMap<>();
                    for (String key : List.of("instanceKey", "modelKey", "title", "nodesJson", "flowSvgXml",
                            "printJson")) {
                        if (a.get(key) != null) {
                            spec.put(key, a.get(key));
                        }
                    }
                    if (a.get("assignee") != null) {
                        spec.put("assignee", longArg(a, "assignee"));
                    }
                    yield new D3WorkflowInstanceActionService(
                            session.getMapper(SysD3WorkflowInstanceMapper.class), support)
                            .start(spec, stringArg(a, "requestKey"));
                }
                case "d30103.save" -> new D3WfAiOrchestrationActionService(
                        session.getMapper(D3WfAiOrchestrationMapper.class), support, security, confirmations)
                        .save(stringArg(a, "bizKey"), payloadJson(a), stringArg(a, "requestKey"),
                                boolArg(a, "aiOriginated"));
                default -> throw new IllegalArgumentException("[" + actionCode + "] 测试执行器未支持");
            };
        }

        @Override
        public Map<String, Object> compensate(String compensationCode, Map<String, Object> args,
                                              String tenantId, Long userId) {
            return Map.of();
        }

        private static String stringArg(Map<String, Object> a, String key) {
            Object v = a.get(key);
            return v == null ? null : String.valueOf(v);
        }

        private static boolean boolArg(Map<String, Object> a, String key) {
            Object v = a.get(key);
            return v instanceof Boolean b ? b
                    : v != null && "true".equalsIgnoreCase(String.valueOf(v).trim());
        }

        private static Long longArg(Map<String, Object> a, String key) {
            Object v = a.get(key);
            if (v == null || (v instanceof String s && s.isBlank())) {
                return null;
            }
            return Long.valueOf(String.valueOf(v).trim());
        }

        private static String payloadJson(Map<String, Object> a) {
            Object v = a.get("payloadJson");
            if (v == null) {
                return "{}";
            }
            if (v instanceof String s) {
                return s.isBlank() ? "{}" : s;
            }
            try {
                return OM.writeValueAsString(v);
            } catch (Exception e) {
                throw new IllegalArgumentException("[d30103.save] payloadJson 序列化失败", e);
            }
        }
    }

    private record Scenario(
            String reportName,
            String action,
            String manifestRef,
            String unsupportedAction,
            String unsupportedManifestRef,
            boolean supportsDryRun,
            String declaredEvent,
            String risk,
            String capabilityType,
            List<String> permissions,
            String businessTable,
            String serviceName,
            BiFunction<String, String, Map<String, Object>> argsFactory,
            String crossTenantEvidenceFile,
            String crossTenantEvidenceField) {
    }

    private static Scenario d30101Scenario() {
        return new Scenario("D3-01-01-gateway-remediation", "d30101.save", "spec/actions/d30101.save.json",
                "d30101.publish", "spec/actions/d30101.publish.json", true, "D3WorkflowModelSaved",
                "L1", "COMMAND", List.of("workflow:step:edit"), "sys_d3_workflow_model",
                "D3WorkflowModelActionService",
                (tag, requestKey) -> {
                    Map<String, Object> args = new LinkedHashMap<>();
                    args.put("modelJson", validModelJson("gw-model-" + tag));
                    args.put("requestKey", requestKey);
                    args.put("aiOriginated", false);
                    return args;
                },
                "evidence/D3-RUNTIME/raw/D3-01-01-security-failclosed.json", "crossTenantRejected");
    }

    private static Scenario d30102Scenario() {
        return new Scenario("D3-01-02-gateway-remediation", "d30102.start", "spec/actions/d30102.start.json",
                "d30102.start", "spec/actions/d30102.start.json", false, "D3WorkflowInstanceStarted",
                "L1", "COMMAND", List.of("workflow:step:edit"), "sys_d3_workflow_instance",
                "D3WorkflowInstanceActionService",
                (tag, requestKey) -> {
                    Map<String, Object> args = new LinkedHashMap<>();
                    args.put("instanceKey", "gw-inst-" + tag);
                    args.put("modelKey", "gw-leave");
                    args.put("title", "网关整改实例");
                    args.put("assignee", 101L);
                    args.put("requestKey", requestKey);
                    return args;
                },
                "evidence/D3-RUNTIME/raw/D3-01-02-security-tenant.json", "crossTenantRejected");
    }

    private static Scenario d30103Scenario() {
        return new Scenario("D3-01-03-gateway-remediation", "d30103.save", "spec/actions/d30103.save.json",
                "d30103.save", "spec/actions/d30103.save.json", false, "D3WfAiDrafted",
                "L1", "COMMAND", List.of("ai:workflow:add"), "sys_d3_wf_ai_orch",
                "D3WfAiOrchestrationActionService",
                (tag, requestKey) -> {
                    Map<String, Object> args = new LinkedHashMap<>();
                    args.put("bizKey", "gw-ai-" + tag);
                    args.put("payloadJson", "{\"nodes\":[\"start\",\"approve\",\"end\"]}");
                    args.put("requestKey", requestKey);
                    args.put("aiOriginated", true);
                    return args;
                },
                "evidence/D3-RUNTIME/raw/D3-01-03-security-tenant.json", "crossTenantRejected");
    }

    // ---------------- 三个 Feature 的 ActionGateway 真实 PG 整改验证 ----------------

    @Test
    void d30101SaveGatewayRemediation() throws Exception {
        ensureDb();
        runGatewayScenario(d30101Scenario());
    }

    @Test
    void d30102StartGatewayRemediation() throws Exception {
        ensureDb();
        runGatewayScenario(d30102Scenario());
    }

    @Test
    void d30103SaveGatewayRemediation() throws Exception {
        ensureDb();
        runGatewayScenario(d30103Scenario());
    }

    private static void runGatewayScenario(Scenario sc) throws Exception {
        String tag = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        Map<String, Object> manifest = OM.readValue(
                Files.readString(resolveRepoFile(sc.manifestRef()), StandardCharsets.UTF_8), LinkedHashMap.class);
        String manifestScope = String.valueOf(manifest.get("data_scope"));
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("action", sc.action());
        report.put("version", "1.0.0");
        report.put("risk", sc.risk());
        report.put("capabilityType", sc.capabilityType());
        report.put("manifest", sc.manifestRef());
        report.put("declaredEvents", List.of(sc.declaredEvent()));
        report.put("manifestDataScope", manifestScope);
        report.put("dataScope", manifestScope);
        report.put("executor", "real " + sc.serviceName()
                + " via in-test ActionExecutorPort delegation (no business stub)");
        report.put("stubs", List.of(
                "PolicyKernelActionPort ALLOW/DECISION stub (Mockito)",
                "LoginHelper/TenantHelper static identity context (Mockito static, test fixture)"));
        report.put("realComponents", List.of(
                "ActionGatewayActionService (real gateway code)",
                sc.serviceName() + " (real domain service + real MyBatis mappers)",
                "PostgreSQL real tables/transactions",
                "EventBackboneActionService (real Outbox writes)",
                "D3AuditTrailService (real audit_operation_log + fe_ai_audit_log writes)"));

        Map<String, Object> execution;
        try {
            execution = runNormalExecution(sc, tag);
        } finally {
            cleanupTenantArtifacts();
        }
        report.put("traceId", execution.get("traceId"));
        report.put("auditId", execution.get("auditId"));
        report.put("auditRows", execution.get("auditRowsForTrace"));
        report.put("feAiAuditLogRows", execution.get("feAiAuditLogRows"));
        report.put("execution", execution);

        Map<String, Object> concurrent;
        try {
            concurrent = runConcurrent(sc, tag + "c");
        } finally {
            cleanupTenantArtifacts();
        }
        report.put("concurrentSameKey", concurrent);

        Map<String, Object> dry;
        try {
            dry = runDryRun(sc, tag + "d");
        } finally {
            cleanupTenantArtifacts();
        }
        report.put("dryRun", dry);

        Map<String, Object> dataScope = new LinkedHashMap<>();
        dataScope.put("dataScope", manifestScope);
        dataScope.put("manifestDataScope", manifestScope);
        dataScope.put("enforcedBy", "TenantIsolationGuard.requireTenantId() + gateway tenant scope + D3 domain "
                + "service tenant_id predicate / requireRow cross-tenant rejection");
        String cited = readRawField(sc.crossTenantEvidenceFile(), sc.crossTenantEvidenceField());
        if (cited != null) {
            dataScope.put("crossTenantRejected", cited);
            dataScope.put("crossTenantEvidenceSource", sc.crossTenantEvidenceFile());
        }
        report.put("dataScopeEvidence", dataScope);

        long residual = countTenant(sc.businessTable());
        assertEquals(0L, residual, "清理后业务表不得残留租户数据");
        report.put("businessRowsAfterCleanup", residual);
        report.put("note", "每段场景（执行/并发/dryRun）结束后均清理租户数据；执行结果由真实网关 + 真实 D3 领域服务 + "
                + "真实 PostgreSQL + 真实 D3AuditTrailService 产生；Policy Kernel 决策与登录/租户上下文为测试夹具桩。");
        writeReport(sc.reportName(), report);
    }

    private static Map<String, Object> runNormalExecution(Scenario sc, String tag) throws Exception {
        String reqKey = "gw-" + sc.action().replace(".", "") + "-" + tag;
        Map<String, Object> args = sc.argsFactory().apply(tag, reqKey);
        long businessBefore = countTenant(sc.businessTable());
        try (SqlSession setup = factory.openSession(false)) {
            registerAction(setup, sc.manifestRef());
            setup.commit();
        }
        Map<String, Object> out;
        long calls;
        try (SqlSession s = factory.openSession(false);
             MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            auth(login, tenant, sc.permissions());
            AtomicInteger execCalls = new AtomicInteger();
            ActionGatewayActionService gw = gateway(s, new D3SliceAExecutor(s, execCalls), allowKernel(),
                    backbone(s), audit(s));
            MDC.put("traceId", reqKey);
            try {
                out = gw.invoke(sc.action(), "1.0.0", args, reqKey, "classic", false, null, false);
            } finally {
                MDC.remove("traceId");
            }
            assertEquals("SUCCESS", out.get("status"), "normal execution result=" + out);
            s.commit();
            calls = execCalls.get();
        }
        assertEquals(1L, calls, "正常执行应调用真实领域执行器一次");
        assertEquals(reqKey, out.get("traceId"));
        assertNotNull(out.get("auditId"), "网关必须返回 auditId");
        assertNotNull(out.get("invocationId"), "网关必须返回 invocationId");

        // B-06：同 request_key 复用但参数摘要不一致 → 必须拒绝 ACTION_IDEMPOTENCY_CONFLICT（HTTP 语义 409），零副作用。
        Map<String, Object> conflict = runIdempotencyConflict(sc, tag, reqKey);

        long businessRows = countWhere("SELECT count(*) FROM " + sc.businessTable()
                + " WHERE tenant_id = ? AND request_key = ?", TENANT, reqKey);
        long invocationRows = countWhere("SELECT count(*) FROM sys_action_invocation WHERE tenant_id = ? "
                + "AND request_key = ? AND status = 'SUCCESS' AND trace_id = ?", TENANT, reqKey, reqKey);
        assertEquals(1L, businessRows, "业务表应按 request_key 真实落库一条");
        assertEquals(1L, invocationRows, "调用单应按 request_key+trace_id 落 SUCCESS 一条");

        Map<String, Object> trace = auditFromDb(reqKey);
        long auditHits = ((Number) trace.get("count")).longValue();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> auditLogs = (List<Map<String, Object>>) trace.get("auditLogs");
        Map<String, Object> successDetail = null;
        long successAuditRows = 0;
        for (Map<String, Object> a : auditLogs) {
            @SuppressWarnings("unchecked")
            Map<String, Object> d = (Map<String, Object>) a.get("detail");
            if (d != null && "SUCCESS".equals(d.get("outcome"))) {
                successDetail = d;
                successAuditRows++;
            }
        }
        assertNotNull(successDetail, "audit_operation_log 必须可按 traceId 查到 SUCCESS 审计");
        assertEquals(1L, successAuditRows, "成功路径恰一条 SUCCESS 审计");
        assertEquals(out.get("auditId"), successDetail.get("auditId"), "返回 auditId 必须与落库审计一致");
        assertEquals("SUCCESS", successDetail.get("outcome"));
        assertEquals(reqKey, successDetail.get("traceId"));
        assertEquals(sc.action(), successDetail.get("action"));
        Object feId = successDetail.get("feAiAuditLogId");
        assertNotNull(feId, "审计详情必须含 feAiAuditLogId");
        long feRows = countWhere("SELECT count(*) FROM fe_ai_audit_log WHERE tenant_id = ? AND id = ? "
                + "AND tool_code = ? AND success = '1'", TENANT, ((Number) feId).longValue(), sc.action());
        assertEquals(1L, feRows, "fe_ai_audit_log 必须写入对应基线审计行");

        List<SysEventOutbox> outboxRows = selectOutbox(reqKey);
        List<String> outboxEventTypes = outboxRows.stream().map(SysEventOutbox::getEventType).toList();
        // B-15：声明的事件全部发出且无多余——单事件契约必须恰 1 条同名 Outbox，不得领域层直写 + 网关重发双写。
        assertEquals(1, outboxRows.size(), "成功执行必须恰产生 1 条声明事件 Outbox，实际=" + outboxEventTypes);
        assertEquals(sc.declaredEvent(), outboxEventTypes.get(0),
                "Outbox 事件必须为声明事件 " + sc.declaredEvent() + "，实际=" + outboxEventTypes);
        SysEventOutbox outboxRow = outboxRows.get(0);
        assertNotNull(outboxRow.getAggregateType(), "Outbox aggregateType 不能为空");
        assertNotNull(outboxRow.getAggregateId(), "Outbox aggregateId 不能为空");
        assertEquals(reqKey, outboxRow.getCorrelationId(), "Outbox correlationId 必须为 requestKey/traceId");
        var outboxEnvelope = OM.readTree(outboxRow.getPayload());
        assertTrue(outboxEnvelope.hasNonNull("eventId") && outboxEnvelope.hasNonNull("event")
                        && outboxEnvelope.hasNonNull("occurredAt") && outboxEnvelope.hasNonNull("tenantId")
                        && outboxEnvelope.hasNonNull("aggregateId") && outboxEnvelope.hasNonNull("correlationId"),
                "Outbox payload 必须含完整 EventEnvelope: " + outboxEnvelope);
        assertEquals(sc.declaredEvent(), outboxEnvelope.path("event").asText());
        assertEquals(reqKey, outboxEnvelope.path("traceId").asText(), "Outbox envelope 必须携带 traceId");
        assertEquals(sc.action(), outboxEnvelope.path("action").asText(), "Outbox 必须携带网关审计元数据 action");

        Map<String, Object> exec = new LinkedHashMap<>();
        exec.put("requestKey", reqKey);
        exec.put("status", out.get("status"));
        exec.put("traceId", out.get("traceId"));
        exec.put("auditId", out.get("auditId"));
        exec.put("invocationId", out.get("invocationId"));
        exec.put("idempotentReplay", out.get("idempotentReplay"));
        exec.put("confirmation", out.get("confirmation"));
        exec.put("risk", out.get("risk"));
        exec.put("eventsPublished", out.get("eventsPublished"));
        exec.put("result", out.get("result"));
        exec.put("executorCalls", calls);
        exec.put("businessRowsBefore", businessBefore);
        exec.put("businessRowsForRequestKey", businessRows);
        exec.put("invocationRowsForTrace", invocationRows);
        exec.put("auditRowsForTrace", auditHits);
        exec.put("successAuditRows", successAuditRows);
        exec.put("auditDetailAuditId", successDetail.get("auditId"));
        exec.put("auditDetailOutcome", successDetail.get("outcome"));
        exec.put("feAiAuditLogId", feId);
        exec.put("feAiAuditLogRows", feRows);
        exec.put("outboxRowsForTrace", outboxRows.size());
        exec.put("outboxEventTypes", outboxEventTypes);
        exec.put("idempotencyConflict", conflict);
        exec.put("auditTraceQuery", "D3AuditTrailService.trace(tenant, traceId)");
        return exec;
    }

    /** 同 request_key 不同参数：网关必须在幂等闸门拒绝，且不二次执行、不新增业务/调用单/Outbox 行。 */
    private static Map<String, Object> runIdempotencyConflict(Scenario sc, String tag, String reqKey) throws Exception {
        Map<String, Object> args = sc.argsFactory().apply(tag, reqKey);
        Map<String, Object> changed = new LinkedHashMap<>(args);
        switch (sc.action()) {
            case "d30101.save" -> changed.put("modelJson", validModelJson("gw-conflict-" + tag));
            case "d30102.start" -> changed.put("title", "参数已变更-同key冲突验证");
            case "d30103.save" -> changed.put("payloadJson", "{\"nodes\":[\"changed\"]}");
            default -> changed.put("_changed", true);
        }
        Map<String, Object> out;
        long conflictExecCalls;
        try (SqlSession s = factory.openSession(false);
             MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            auth(login, tenant, sc.permissions());
            AtomicInteger calls = new AtomicInteger();
            ActionGatewayActionService gw = gateway(s, new D3SliceAExecutor(s, calls), allowKernel(),
                    backbone(s), audit(s));
            MDC.put("traceId", reqKey);
            try {
                out = gw.invoke(sc.action(), "1.0.0", changed, reqKey, "classic", false, null, false);
            } finally {
                MDC.remove("traceId");
            }
            conflictExecCalls = calls.get();
        }
        long businessRows = countWhere("SELECT count(*) FROM " + sc.businessTable()
                + " WHERE tenant_id = ? AND request_key = ?", TENANT, reqKey);
        long invocationRows = countWhere("SELECT count(*) FROM sys_action_invocation WHERE tenant_id = ? "
                + "AND request_key = ?", TENANT, reqKey);
        long outboxRows = countWhere("SELECT count(*) FROM sys_event_outbox WHERE tenant_id = ? "
                + "AND correlation_id = ?", TENANT, reqKey);
        assertEquals("FAILED", out.get("status"), "同 key 不同参数必须拒绝: " + out);
        assertEquals("ACTION_IDEMPOTENCY_CONFLICT", out.get("code"), "同 key 不同参数错误码: " + out);
        assertEquals(0L, conflictExecCalls, "幂等冲突不得再次执行领域服务");
        assertEquals(1L, businessRows, "幂等冲突不得新增业务行");
        assertEquals(1L, invocationRows, "幂等冲突不得新增调用单");
        assertEquals(1L, outboxRows, "幂等冲突不得新增 Outbox");
        Map<String, Object> conflict = new LinkedHashMap<>();
        conflict.put("requestKey", reqKey);
        conflict.put("status", out.get("status"));
        conflict.put("code", out.get("code"));
        conflict.put("expectedHttpStatus", 409);
        conflict.put("httpMappingTest", "ActionGatewayIdempotencyHttpTest");
        conflict.put("executorCallsOnConflict", conflictExecCalls);
        conflict.put("businessRowsAfterConflict", businessRows);
        conflict.put("invocationRowsAfterConflict", invocationRows);
        conflict.put("outboxRowsAfterConflict", outboxRows);
        conflict.put("sameKeyDifferentParamsConflict", true);
        return conflict;
    }

    private static Map<String, Object> runConcurrent(Scenario sc, String tag) throws Exception {
        String reqKey = "gw-conc-" + sc.action().replace(".", "") + "-" + tag;
        Map<String, Object> baseArgs = sc.argsFactory().apply(tag, reqKey);
        int threads = 6;
        try (SqlSession setup = factory.openSession(false)) {
            registerAction(setup, sc.manifestRef());
            setup.commit();
        }
        AtomicInteger executions = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Map<String, Object>>> futures = new ArrayList<>();
        Map<String, Object> report = new LinkedHashMap<>();
        try {
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    try (SqlSession s = factory.openSession(false);
                         MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
                         MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
                        auth(login, tenant, sc.permissions());
                        ActionGatewayActionService gw = gateway(s, new D3SliceAExecutor(s, executions),
                                allowKernel(), backbone(s), audit(s));
                        ready.countDown();
                        go.await(10, TimeUnit.SECONDS);
                        MDC.put("traceId", reqKey);
                        Map<String, Object> out;
                        try {
                            out = gw.invoke(sc.action(), "1.0.0", new LinkedHashMap<>(baseArgs), reqKey,
                                    "classic", false, null, false);
                        } finally {
                            MDC.remove("traceId");
                        }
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
            long invocations = countWhere(
                    "SELECT count(*) FROM sys_action_invocation WHERE tenant_id = ? AND request_key = ?",
                    TENANT, reqKey);
            long businessRows = countWhere("SELECT count(*) FROM " + sc.businessTable()
                    + " WHERE tenant_id = ? AND request_key = ?", TENANT, reqKey);
            List<Map<String, Object>> resultSummary = new ArrayList<>();
            for (Map<String, Object> r : results) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("status", r.get("status"));
                m.put("code", r.get("code"));
                m.put("idempotentReplay", r.get("idempotentReplay"));
                m.put("traceId", r.get("traceId"));
                m.put("auditId", r.get("auditId"));
                resultSummary.add(m);
            }
            report.put("requestKey", reqKey);
            report.put("threads", threads);
            report.put("executions", executions.get());
            report.put("firstSuccessCount", firstSuccess);
            report.put("replayCount", replays);
            report.put("inProgressCount", inProgress);
            report.put("invocationRowsForRequestKey", invocations);
            report.put("businessRowsForRequestKey", businessRows);
            report.put("results", resultSummary);
            assertEquals(1, executions.get(), "并发同 request_key 仅执行业务一次");
            assertEquals(1L, invocations, "同 request_key 仅一条调用单");
            assertEquals(1L, firstSuccess, "恰有一个首次成功结果");
            assertEquals(1L, businessRows, "业务表仅一条");
            assertEquals(threads - 1, replays + inProgress,
                    "其余请求必须返回幂等重放或 ACTION_IN_PROGRESS，actual=" + resultSummary);
            return report;
        } finally {
            pool.shutdownNow();
        }
    }

    private static Map<String, Object> runDryRun(Scenario sc, String tag) throws Exception {
        String mainKey = "gw-dry-" + sc.action().replace(".", "") + "-" + tag;
        String unsupportedKey = sc.unsupportedAction().equals(sc.action())
                ? mainKey : "gw-dry-unsup-" + sc.unsupportedAction().replace(".", "") + "-" + tag;
        try (SqlSession setup = factory.openSession(false)) {
            registerAction(setup, sc.manifestRef());
            if (!sc.unsupportedManifestRef().equals(sc.manifestRef())) {
                registerAction(setup, sc.unsupportedManifestRef());
            }
            setup.commit();
        }
        Map<String, Object> mainOut;
        Map<String, Object> rejectedOut;
        long calls;
        long businessBefore;
        long businessAfter;
        long invForKeys;
        long outboxForKeys;
        long auditForKeys;
        try (SqlSession s = factory.openSession(false);
             MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            auth(login, tenant, sc.permissions());
            AtomicInteger dryCalls = new AtomicInteger();
            ActionGatewayActionService gw = gateway(s, new D3SliceAExecutor(s, dryCalls), allowKernel(),
                    backbone(s), audit(s));
            businessBefore = countTenant(sc.businessTable());
            Map<String, Object> args = sc.argsFactory().apply(tag, mainKey);
            mainOut = gw.invoke(sc.action(), "1.0.0", args, mainKey, "classic", false, null, true);
            if (sc.unsupportedAction().equals(sc.action())) {
                rejectedOut = mainOut;
            } else {
                Map<String, Object> unsupportedArgs = new LinkedHashMap<>();
                unsupportedArgs.put("id", 12345);
                rejectedOut = gw.invoke(sc.unsupportedAction(), "1.0.0", unsupportedArgs, unsupportedKey,
                        "classic", false, null, true);
            }
            // 提交本事务：dry-run 仅允许写入可观测审计记录，业务/幂等/Outbox 必须零新增
            s.commit();
            calls = dryCalls.get();
            businessAfter = countTenant(sc.businessTable());
            invForKeys = sc.unsupportedAction().equals(sc.action())
                    ? countWhere("SELECT count(*) FROM sys_action_invocation WHERE tenant_id = ? AND request_key = ?",
                    TENANT, mainKey)
                    : countWhere("SELECT count(*) FROM sys_action_invocation WHERE tenant_id = ? "
                    + "AND request_key IN (?,?)", TENANT, mainKey, unsupportedKey);
            outboxForKeys = sc.unsupportedAction().equals(sc.action())
                    ? countWhere("SELECT count(*) FROM sys_event_outbox WHERE tenant_id = ? AND correlation_id = ?",
                    TENANT, mainKey)
                    : countWhere("SELECT count(*) FROM sys_event_outbox WHERE tenant_id = ? "
                    + "AND correlation_id IN (?,?)", TENANT, mainKey, unsupportedKey);
            auditForKeys = sc.unsupportedAction().equals(sc.action())
                    ? countWhere("SELECT count(*) FROM audit_operation_log WHERE tenant_id = ? AND biz_code = ?",
                    TENANT, mainKey)
                    : countWhere("SELECT count(*) FROM audit_operation_log WHERE tenant_id = ? "
                    + "AND biz_code IN (?,?)", TENANT, mainKey, unsupportedKey);
        }
        if (sc.supportsDryRun()) {
            assertEquals("DRY_RUN", mainOut.get("status"), "dry_run=true Action 应返回 DRY_RUN: " + mainOut);
            assertEquals(false, mainOut.get("sideEffects"));
            assertEquals(false, mainOut.get("idempotencyRecorded"));
        } else {
            assertEquals("FAILED", mainOut.get("status"), "dry_run=false Action 调 dryRun=true 应被拒: " + mainOut);
            assertEquals("ACTION_DRY_RUN_UNSUPPORTED", mainOut.get("code"));
        }
        assertNotNull(mainOut.get("traceId"), "dryRun 响应应返回 traceId");
        assertNotNull(mainOut.get("auditId"), "dryRun 响应应返回 auditId");
        assertEquals("FAILED", rejectedOut.get("status"), "dry_run=false 动作调 dryRun=true 必须拒绝: " + rejectedOut);
        assertEquals("ACTION_DRY_RUN_UNSUPPORTED", rejectedOut.get("code"));
        assertNotNull(rejectedOut.get("traceId"));
        assertNotNull(rejectedOut.get("auditId"));
        assertEquals(0L, calls, "dryRun 不得调用业务执行器");
        assertEquals(0L, businessAfter - businessBefore, "dryRun 后业务表零变更");
        assertEquals(0L, invForKeys, "dryRun 不得写幂等调用单");
        assertEquals(0L, outboxForKeys, "dryRun 不得写 Outbox");
        assertTrue(auditForKeys >= 1, "dryRun 审计应可按 traceId 查询");

        Map<String, Object> main = new LinkedHashMap<>();
        main.put("action", sc.action());
        main.put("requestedDryRun", true);
        main.put("status", mainOut.get("status"));
        main.put("code", mainOut.get("code"));
        main.put("sideEffects", mainOut.get("sideEffects"));
        main.put("idempotencyRecorded", mainOut.get("idempotencyRecorded"));
        main.put("traceId", mainOut.get("traceId"));
        main.put("auditId", mainOut.get("auditId"));
        Map<String, Object> rejected = new LinkedHashMap<>();
        rejected.put("action", sc.unsupportedAction());
        rejected.put("requestedDryRun", true);
        rejected.put("status", rejectedOut.get("status"));
        rejected.put("code", rejectedOut.get("code"));
        rejected.put("traceId", rejectedOut.get("traceId"));
        rejected.put("auditId", rejectedOut.get("auditId"));

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("supportedDryRun", sc.supportsDryRun());
        report.put("mainActionResult", main);
        report.put("dryRunFalseActionRejected", rejected);
        // 兼容验收检索的扁平字段
        report.put("status", mainOut.get("status"));
        report.put("sideEffects", mainOut.get("sideEffects"));
        report.put("idempotencyRecorded", mainOut.get("idempotencyRecorded"));
        report.put("code", mainOut.get("code"));
        report.put("traceId", mainOut.get("traceId"));
        report.put("auditId", mainOut.get("auditId"));
        report.put("unsupportedAction", sc.unsupportedAction());
        report.put("unsupportedStatus", rejectedOut.get("status"));
        report.put("unsupportedCode", rejectedOut.get("code"));
        report.put("unsupportedTraceId", rejectedOut.get("traceId"));
        report.put("unsupportedAuditId", rejectedOut.get("auditId"));
        report.put("executorCalls", calls);
        report.put("businessRowsBefore", businessBefore);
        report.put("businessRowsAfter", businessAfter);
        report.put("businessRowsDelta", businessAfter - businessBefore);
        report.put("invocationRowsForKeys", invForKeys);
        report.put("outboxRowsForKeys", outboxForKeys);
        report.put("auditRowsForKeys", auditForKeys);
        report.put("zeroMutation", calls == 0 && businessAfter == businessBefore
                && invForKeys == 0 && outboxForKeys == 0);
        return report;
    }

    private static List<SysEventOutbox> selectOutbox(String correlationId) {
        try (SqlSession s = factory.openSession(true)) {
            return s.getMapper(SysEventOutboxMapper.class).selectList(new QueryWrapper<SysEventOutbox>()
                    .eq("tenant_id", TENANT).eq("correlation_id", correlationId).orderByAsc("outbox_id"));
        }
    }

    private static Map<String, Object> auditFromDb(String traceId) {
        try (SqlSession s = factory.openSession(true)) {
            return new D3AuditTrailService(s.getMapper(D3AuditTrailMapper.class), OM).trace(TENANT, traceId);
        }
    }

    // ---------------- 覆盖率补齐：三个 D3 流程治理 Controller（真实 MockMvc） ----------------

    @Test
    void d3WorkflowGovernanceControllersMockMvcCoverage() throws Exception {
        d3WorkflowModelControllerMockMvc();
        d3WorkflowInstanceControllerMockMvc();
        d3WfAiOrchestrationControllerMockMvc();
    }

    private static void d3WorkflowModelControllerMockMvc() throws Exception {
        D3WorkflowModelActionPort port = mock(D3WorkflowModelActionPort.class);
        when(port.query(any(), any())).thenReturn(List.of());
        D3WorkflowModelGovernanceController ctrl = new D3WorkflowModelGovernanceController(port);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(ctrl)
                .setControllerAdvice(new GlobalExceptionHandler()).build();

        mvc.perform(get("/d3/workflow-model/list").param("status", "DRAFT").param("modelKey", "mk"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(port).query("DRAFT", "mk");
        mvc.perform(get("/d3/workflow-model/list"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(port).query(isNull(), isNull());

        mvc.perform(post("/d3/workflow-model/validate").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"modelJson\":\"{}\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(port).validate("{}");
        mvc.perform(post("/d3/workflow-model/validate").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(port).validate(isNull());

        mvc.perform(post("/d3/workflow-model/save").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"modelJson\":\"{}\",\"requestKey\":\"rk\",\"aiOriginated\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(port).save("{}", "rk", true);
        mvc.perform(post("/d3/workflow-model/save").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"modelJson\":\"{}\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(port).save("{}", null, false);

        mvc.perform(post("/d3/workflow-model/publish").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"42\",\"aiOriginated\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(port).publish(42L, true);
        mvc.perform(post("/d3/workflow-model/publish").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(port).publish(isNull(), eq(false));

        mvc.perform(get("/d3/workflow-model/registry"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(port).registry();
        mvc.perform(get("/d3/workflow-model/render").param("id", "7"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(port).render(7L);
    }

    private static void d3WorkflowInstanceControllerMockMvc() throws Exception {
        D3WorkflowInstanceActionPort port = mock(D3WorkflowInstanceActionPort.class);
        when(port.query(any(), any())).thenReturn(List.of());
        D3WorkflowInstanceGovernanceController ctrl = new D3WorkflowInstanceGovernanceController(port);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(ctrl)
                .setControllerAdvice(new GlobalExceptionHandler()).build();

        mvc.perform(post("/d3/workflow-instance/start").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"instanceKey\":\"i1\",\"modelKey\":\"m1\",\"assignee\":101,\"requestKey\":\"rk\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(port).start(any(), eq("rk"));
        mvc.perform(post("/d3/workflow-instance/start").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"instanceKey\":\"i2\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(port).start(any(), isNull());

        mvc.perform(get("/d3/workflow-instance/list").param("status", "RUNNING").param("modelKey", "m1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(port).query("RUNNING", "m1");
        mvc.perform(get("/d3/workflow-instance/todo"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(port).todo();

        mvc.perform(post("/d3/workflow-instance/approve").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"5\",\"comment\":\"ok\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(port).approve(5L, "ok");
        mvc.perform(post("/d3/workflow-instance/approve").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(port).approve(isNull(), isNull());
        mvc.perform(post("/d3/workflow-instance/reject").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":6,\"comment\":\"no\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(port).reject(6L, "no");
        mvc.perform(post("/d3/workflow-instance/transfer").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"7\",\"toUserId\":\"8\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(port).transfer(7L, 8L);
        mvc.perform(post("/d3/workflow-instance/withdraw").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"9\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(port).withdraw(9L);
        mvc.perform(post("/d3/workflow-instance/urge").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"10\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(port).urge(10L);
        mvc.perform(get("/d3/workflow-instance/flow-chart").param("id", "11"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(port).flowChart(11L);
        mvc.perform(get("/d3/workflow-instance/print").param("id", "12"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(port).print(12L);
    }

    private static void d3WfAiOrchestrationControllerMockMvc() throws Exception {
        D3WfAiOrchestrationActionPort port = mock(D3WfAiOrchestrationActionPort.class);
        D3ActionSupport support = mock(D3ActionSupport.class);
        D3SecuritySupport security = mock(D3SecuritySupport.class);
        D3ConfirmationStore confirmations = mock(D3ConfirmationStore.class);
        lenient().when(support.requirePermission(any())).thenReturn(TENANT);
        lenient().when(support.actorId()).thenReturn(101L);
        lenient().when(security.confirmDigest(any(), any(), any(), any())).thenReturn("digest");
        lenient().when(confirmations.issue(any(), any(), any(), any(), any(), any(), any())).thenAnswer(inv -> {
            SysD3Confirmation c = new SysD3Confirmation();
            c.setToken("tok-confirm");
            c.setExpiresAt(LocalDateTime.now().plusMinutes(5));
            return c;
        });
        when(port.query(any(), any())).thenReturn(List.of());
        D3WfAiOrchestrationGovernanceController ctrl =
                new D3WfAiOrchestrationGovernanceController(port, support, security, confirmations);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(ctrl)
                .setControllerAdvice(new GlobalExceptionHandler()).build();

        mvc.perform(get("/d3/wf-ai-orch/list").param("status", "DRAFT").param("bizKey", "b1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(port).query("DRAFT", "b1");
        mvc.perform(get("/d3/wf-ai-orch/list"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(port).query(isNull(), isNull());

        mvc.perform(post("/d3/wf-ai-orch/save").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(jsonPath("$.msg", containsString("D3_PARAM_INVALID")));
        mvc.perform(post("/d3/wf-ai-orch/save").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bizKey\":\"\"}"))
                .andExpect(jsonPath("$.msg", containsString("D3_PARAM_INVALID")));
        mvc.perform(post("/d3/wf-ai-orch/save").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bizKey\":\"b2\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(port).save("b2", null, null, false);
        mvc.perform(post("/d3/wf-ai-orch/save").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bizKey\":\"b3\",\"payloadJson\":\"{}\",\"requestKey\":\"rk\","
                                + "\"aiOriginated\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(port).save("b3", "{}", "rk", true);
        mvc.perform(post("/d3/wf-ai-orch/save").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bizKey\":\"" + "x".repeat(129) + "\"}"))
                .andExpect(jsonPath("$.msg", containsString("D3_PARAM_TOO_LONG")));

        mvc.perform(post("/d3/wf-ai-orch/confirm").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"publish\",\"id\":\"1\",\"payloadJson\":\"{}\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.confirmToken").value("tok-confirm"));
        mvc.perform(post("/d3/wf-ai-orch/confirm").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"1\"}"))
                .andExpect(jsonPath("$.msg", containsString("D3_PARAM_INVALID")));
        mvc.perform(post("/d3/wf-ai-orch/confirm").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(jsonPath("$.msg", containsString("D3_PARAM_INVALID")));
        mvc.perform(post("/d3/wf-ai-orch/confirm").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"publish\",\"id\":\"1\",\"payloadJson\":\"" + "p".repeat(65537) + "\"}"))
                .andExpect(jsonPath("$.msg", containsString("D3_PARAM_TOO_LONG")));

        mvc.perform(post("/d3/wf-ai-orch/act").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"not-a-number\",\"action\":\"simulate\"}"))
                .andExpect(jsonPath("$.msg", containsString("D3_PARAM_INVALID")));
        mvc.perform(post("/d3/wf-ai-orch/act").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(jsonPath("$.msg", containsString("D3_PARAM_INVALID")));
        mvc.perform(post("/d3/wf-ai-orch/act").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"simulate\"}"))
                .andExpect(jsonPath("$.msg", containsString("D3_PARAM_INVALID")));
        mvc.perform(post("/d3/wf-ai-orch/act").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":5}"))
                .andExpect(jsonPath("$.msg", containsString("D3_PARAM_INVALID")));
        mvc.perform(post("/d3/wf-ai-orch/act").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"5\",\"action\":\"simulate\",\"payloadJson\":\"{}\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(port).act(5L, "simulate", "{}");
    }

    // ---------------- 覆盖率补齐：D3WorkflowModelActionService 查询/校验/发布异常分支 ----------------

    @Test
    void d3WorkflowModelActionServiceCoverageBranches() {
        SysD3WorkflowModelMapper mapper = mock(SysD3WorkflowModelMapper.class);
        SysEventOutboxMapper outbox = mock(SysEventOutboxMapper.class);
        LoginUser user = loginUser(TENANT, 101L, "workflow:step:query", "workflow:step:edit");
        D3ActionSupport support = new D3ActionSupport(outbox, OM, () -> user, () -> TENANT, id -> false);
        D3WorkflowModelActionService svc = new D3WorkflowModelActionService(mapper, support, OM);

        // query 分支
        when(mapper.selectList(any())).thenReturn(List.of());
        assertTrue(svc.query("DRAFT", "mk").isEmpty());
        assertTrue(svc.query(null, null).isEmpty());

        // validate：合法 / 非法结构 / 非法 JSON
        assertTrue(Boolean.TRUE.equals(svc.validate(validModelJson("mk-validate")).get("valid")));
        assertTrue(Boolean.FALSE.equals(svc.validate("{}").get("valid")));
        ServiceException badJson = assertThrows(ServiceException.class, () -> svc.validate("{not-json"));
        assertTrue(badJson.getMessage().contains("D3_WORKFLOW_MODEL_JSON_INVALID"));

        // 覆盖 modelKey/modelName/step/重复变量/condition 类型/表单绑定等校验分支
        Map<String, Object> r1 = svc.validate("{\"modelKey\":\"坏 key\",\"modelName\":\"\","
                + "\"steps\":[{\"type\":\"\"}],\"variables\":[{\"key\":\"\",\"type\":\"\"},{\"key\":\"\",\"type\":\"\"}],"
                + "\"conditions\":{}}");
        assertEquals(false, r1.get("valid"));
        assertTrue(((List<?>) r1.get("errors")).size() >= 4);
        Map<String, Object> r2 = svc.validate("{\"modelKey\":\"mk\",\"modelName\":\"n\",\"formKey\":\"f\","
                + "\"steps\":[{\"key\":\"s\",\"type\":\"START\"},{\"key\":\"e\",\"type\":\"END\"}],"
                + "\"variables\":\"oops\"}");
        assertEquals(false, r2.get("valid"));
        Map<String, Object> r3 = svc.validate("{\"modelKey\":\"mk\",\"modelName\":\"n\",\"formKey\":\"f\","
                + "\"steps\":[{\"key\":\"s\",\"type\":\"START\"},{\"key\":\"e\",\"type\":\"END\"}],"
                + "\"variables\":[{\"key\":\"v1\",\"type\":\"NUMBER\"}],"
                + "\"conditions\":[{\"stepKey\":\"nope\",\"variableKey\":\"v2\"},"
                + "{\"stepKey\":\"s\",\"variableKey\":\"v1\"}]}");
        assertEquals(false, r3.get("valid"));
        Map<String, Object> r4 = svc.validate("{\"modelKey\":\"mk\",\"modelName\":\"n\",\"formJson\":{\"f\":1},"
                + "\"steps\":[]}");
        assertEquals(false, r4.get("valid"));

        // save：非法 JSON / 空 requestKey 早退分支
        ServiceException saveBadJson = assertThrows(ServiceException.class,
                () -> svc.save("{bad", "req-bad", false));
        assertTrue(saveBadJson.getMessage().contains("D3_WORKFLOW_MODEL_JSON_INVALID"));
        Map<String, Object> saved = svc.save(validModelJson("mk-save"), "   ", false);
        assertEquals(false, saved.get("idempotent"));

        // publish：id 空 / AI 发布禁止 / 状态非法 / 模型 schema 非法 / 跨租户
        ServiceException noId = assertThrows(ServiceException.class, () -> svc.publish(null, false));
        assertTrue(noId.getMessage().contains("D3_WORKFLOW_MODEL_ID_REQUIRED"));
        SysD3WorkflowModel active = new SysD3WorkflowModel();
        active.setId(11L);
        active.setTenantId(TENANT);
        active.setModelKey("mk");
        active.setStatus("ACTIVE");
        active.setOrigin("HUMAN");
        active.setModelJson(validModelJson("mk"));
        when(mapper.selectById(11L)).thenReturn(active);
        ServiceException badState = assertThrows(ServiceException.class, () -> svc.publish(11L, false));
        assertTrue(badState.getMessage().contains("D3_WORKFLOW_MODEL_STATE_INVALID"));

        SysD3WorkflowModel draftBad = new SysD3WorkflowModel();
        draftBad.setId(12L);
        draftBad.setTenantId(TENANT);
        draftBad.setModelKey("mk");
        draftBad.setStatus("DRAFT");
        draftBad.setOrigin("HUMAN");
        draftBad.setModelJson("{}");
        when(mapper.selectById(12L)).thenReturn(draftBad);
        ServiceException badSchema = assertThrows(ServiceException.class, () -> svc.publish(12L, false));
        assertTrue(badSchema.getMessage().contains("D3_WORKFLOW_MODEL_SCHEMA_INVALID"));

        SysD3WorkflowModel crossTenant = new SysD3WorkflowModel();
        crossTenant.setId(13L);
        crossTenant.setTenantId("OTHER_TENANT");
        crossTenant.setStatus("DRAFT");
        crossTenant.setOrigin("HUMAN");
        when(mapper.selectById(13L)).thenReturn(crossTenant);
        ServiceException cross = assertThrows(ServiceException.class, () -> svc.publish(13L, false));
        assertTrue(cross.getMessage().contains("D3_WORKFLOW_MODEL_NOT_FOUND"));

        // registry：非法 stepsJson 走 readArray 异常兜底、空变量、重复/空 key 与缺字段
        SysD3WorkflowModel badSteps = new SysD3WorkflowModel();
        badSteps.setId(21L);
        badSteps.setTenantId(TENANT);
        badSteps.setModelKey("mk-bad");
        badSteps.setStatus("ACTIVE");
        badSteps.setStepsJson("{not-json");
        badSteps.setVariablesJson(null);
        SysD3WorkflowModel dupSteps = new SysD3WorkflowModel();
        dupSteps.setId(22L);
        dupSteps.setTenantId(TENANT);
        dupSteps.setModelKey("mk-dup");
        dupSteps.setStatus("ACTIVE");
        dupSteps.setStepsJson("[{\"key\":\"s1\",\"type\":\"STEP\"},{\"key\":\"s1\",\"type\":\"STEP\"},"
                + "{\"type\":\"NO_KEY\"}]");
        dupSteps.setVariablesJson("[{\"key\":\"v1\",\"type\":\"NUMBER\"},{\"key\":\"v1\",\"type\":\"NUMBER\"}]");
        when(mapper.selectList(any())).thenReturn(List.of(badSteps, dupSteps));
        Map<String, Object> registry = svc.registry();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> steps = (List<Map<String, Object>>) registry.get("steps");
        assertTrue(steps.stream().anyMatch(x -> "mk-dup".equals(x.get("modelKey")) && "s1".equals(x.get("stepKey"))));
        assertNotNull(registry.get("variables"));
    }
}
