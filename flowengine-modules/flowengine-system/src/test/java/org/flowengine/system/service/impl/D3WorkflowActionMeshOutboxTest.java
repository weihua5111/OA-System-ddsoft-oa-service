package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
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
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.SysActionDefinitionMapper;
import org.flowengine.system.mapper.SysActionHitlMapper;
import org.flowengine.system.mapper.SysActionInvocationMapper;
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
import java.sql.PreparedStatement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

/**
 * 流程运行层（WORKFLOW-RUNTIME / D3-01-04）Action Mesh 真实 PostgreSQL 集成验收：
 * 以 {@code workflow.instance.start} 为例，经 {@link ActionGatewayActionService} 走
 * Policy/RBAC → 入参 Schema → 幂等 → HITL 确认单 → 审批确认 → 执行 → 声明事件发布 的完整链路，
 * 真实写入并回读 {@code sys_action_invocation} / {@code sys_action_hitl} / {@code sys_event_outbox}，
 * 校验 Outbox 事件名（D3WorkflowInstanceStarted）、聚合类型/聚合 ID、correlationId 与 EventEnvelope 字段。
 * 执行委托用返回固定单据号的确定性桩（真实 OaActionGatewayImpl 在 server 模块，无法进入本模块测试类路径）；
 * 全部写操作在单事务内执行并在结束时回滚，事务外由独立连接核对前后行数证明零污染。
 * 凭据仅从环境变量/系统属性读取，缺失时整类跳过（不硬编码）。
 */
@Tag("integration")
@Tag("local")
class D3WorkflowActionMeshOutboxTest {

    private static final String JDBC = setting("d3.it.jdbc", "D3_IT_JDBC",
            "jdbc:postgresql://127.0.0.1:5432/postgres");
    private static final String USER = setting("d3.it.user", "D3_IT_USER", "postgres");
    private static final String PWD = setting("d3.it.password", "D3_IT_PASSWORD", null);
    private static final String TENANT = "D3WFGW";
    private static final ObjectMapper OM = new ObjectMapper();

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
        assumeTrue(PWD != null, "workflow action-mesh outbox test skipped: set D3_IT_PASSWORD");
        ds = new PooledDataSource("org.postgresql.Driver", JDBC, USER, PWD);
        ds.setPoolMaximumActiveConnections(8);
        MybatisConfiguration cfg = new MybatisConfiguration();
        cfg.setEnvironment(new Environment("d3wfgw", new JdbcTransactionFactory(), ds));
        GlobalConfig gc = new GlobalConfig();
        gc.setDbConfig(new GlobalConfig.DbConfig());
        GlobalConfigUtils.setGlobalConfig(cfg, gc);
        for (Class<?> mapper : List.of(SysActionDefinitionMapper.class, SysActionInvocationMapper.class,
                SysActionHitlMapper.class, SysEventOutboxMapper.class, SysEventSchemaMapper.class,
                SysEventConsumeLogMapper.class)) {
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
            var conn = s.getConnection();
            for (String table : List.of("sys_action_definition", "sys_action_invocation", "sys_action_hitl",
                    "sys_event_outbox")) {
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM " + table + " WHERE tenant_id = ?")) {
                    ps.setString(1, TENANT);
                    ps.executeUpdate();
                }
            }
        } catch (Exception ignored) {
            // 清理失败不影响验收结论（测试内已回滚）
        } finally {
            ds.forceCloseAll();
        }
    }

    private static long count(String table) throws Exception {
        try (SqlSession s = factory.openSession(true)) {
            try (PreparedStatement ps = s.getConnection().prepareStatement(
                    "SELECT count(*) FROM " + table + " WHERE tenant_id = ?")) {
                ps.setString(1, TENANT);
                try (var rs = ps.executeQuery()) {
                    rs.next();
                    return rs.getLong(1);
                }
            }
        }
    }

    private static Map<String, Object> counts() throws Exception {
        Map<String, Object> out = new LinkedHashMap<>();
        for (String table : List.of("sys_action_definition", "sys_action_invocation", "sys_action_hitl",
                "sys_event_outbox")) {
            out.put(table, count(table));
        }
        return out;
    }

    private static String sha256Hex(String input) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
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

    private static LoginUser loginUser(long userId, String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(userId);
        u.setTenantId(TENANT);
        u.setMenuPermission(new HashSet<>(List.of(perms)));
        return u;
    }

    /** 与 ActionGatewayActionService.loadSchemaUncached 相同的候选根目录：兼容 surefire 以仓库根或模块目录为 cwd。 */
    private static Path resolveRepoFile(String ref) {
        for (String base : List.of("", "../", "../../", "../../../")) {
            Path p = Paths.get(base + ref);
            if (Files.isRegularFile(p)) {
                return p;
            }
        }
        throw new IllegalStateException("repo file not found from cwd " + Paths.get("").toAbsolutePath() + ": " + ref);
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
            body.put("method", "真实 PostgreSQL 事务内执行 ActionGatewayActionService 完整链路（确认单→审批→执行→事件发布）+ "
                    + "回滚后独立连接核对零污染；执行器为确定性桩（真实 OaActionGatewayImpl 位于 server 模块）");
            body.putAll(data);
            Files.writeString(target.resolve(name + ".json"),
                    OM.writerWithDefaultPrettyPrinter().writeValueAsString(body), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException("write report failed: " + e.getMessage(), e);
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void workflowInstanceStartConfirmAndPublishOutboxThroughActionGateway() throws Exception {
        Map<String, Object> before = counts();
        Map<String, Object> report = new LinkedHashMap<>();
        String tag = UUID.randomUUID().toString().substring(0, 8);
        String instId = "IT-WF-GW-" + tag;
        try (SqlSession s = factory.openSession(false)) {
            SysActionDefinitionMapper definitionMapper = s.getMapper(SysActionDefinitionMapper.class);
            SysActionInvocationMapper invocationMapper = s.getMapper(SysActionInvocationMapper.class);
            SysActionHitlMapper hitlMapper = s.getMapper(SysActionHitlMapper.class);
            SysEventOutboxMapper outboxMapper = s.getMapper(SysEventOutboxMapper.class);
            SysEventSchemaMapper schemaMapper = s.getMapper(SysEventSchemaMapper.class);
            SysEventConsumeLogMapper consumeMapper = s.getMapper(SysEventConsumeLogMapper.class);

            // 注册 workflow.instance.start 契约（与 spec/actions/workflow.instance.start.json 同一份内容）
            String manifestJson = Files.readString(
                    resolveRepoFile("spec/actions/workflow.instance.start.json"), StandardCharsets.UTF_8);
            SysActionDefinition def = new SysActionDefinition();
            def.setTenantId(TENANT);
            def.setActionCode("workflow.instance.start");
            def.setVersion("1.0.0");
            def.setObjectType("D3WorkflowInstance");
            def.setDisplayName("发起流程");
            def.setRisk("L2");
            def.setManifestJson(manifestJson);
            def.setChecksum(sha256Hex(manifestJson));
            def.setStatus("ACTIVE");
            def.setCreatedBy(101L);
            def.setCreatedAt(LocalDateTime.now());
            def.setActivatedAt(LocalDateTime.now());
            definitionMapper.insert(def);

            EventBackboneActionPort backbone = new EventBackboneActionService(
                    outboxMapper, schemaMapper, consumeMapper, OM);

            ActionExecutorPort executor = new ActionExecutorPort() {
                @Override
                public Map<String, Object> execute(String actionCode, Map<String, Object> args,
                                                   String tenantId, Long userId) {
                    Map<String, Object> out = new LinkedHashMap<>();
                    out.put("id", instId);
                    out.put("instId", instId);
                    out.put("status", "RUNNING");
                    out.put("executorAction", actionCode);
                    out.put("executorUser", String.valueOf(userId));
                    out.put("executorTenant", tenantId);
                    // 对齐 workflow.instance.start output_schema（required: success/instId/sn/status）
                    out.put("success", true);
                    out.put("sn", "SN-" + instId);
                    return out;
                }

                @Override
                public Map<String, Object> compensate(String compensationCode, Map<String, Object> args,
                                                      String tenantId, Long userId) {
                    return Map.of();
                }
            };

            PolicyKernelActionPort kernel = mock(PolicyKernelActionPort.class);
            Map<String, Object> decision = new LinkedHashMap<>();
            decision.put("decisionId", 77L);
            decision.put("decision", "ALLOW");
            decision.put("reason", "policy matched");
            decision.put("policy", "workflow.instance.start@1.0.0");
            decision.put("obligations", Map.of());
            lenient().when(kernel.decideRuntime(any(), any())).thenReturn(decision);
            lenient().when(kernel.rbacCheckRuntime(any(), any(), any())).thenReturn(Map.of("allowed", true));

            ActionGatewayActionService gateway = new ActionGatewayActionService(
                    definitionMapper, invocationMapper, hitlMapper, OM,
                    provider(executor), provider(kernel), provider(backbone));

            LoginUser applicant = loginUser(101L, "workflow:step:edit");
            LoginUser approver = loginUser(202L, "system:config:edit");

            try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
                 MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
                login.when(LoginHelper::getLoginUser).thenReturn(applicant);
                login.when(() -> LoginHelper.isSuperAdmin(101L)).thenReturn(false);
                login.when(() -> LoginHelper.isSuperAdmin(202L)).thenReturn(false);
                login.when(LoginHelper::getUserId).thenReturn(101L);
                tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);

                String requestKey = "it-wf-gw-" + tag;
                Map<String, Object> args = new LinkedHashMap<>();
                args.put("procKey", "leave");
                args.put("title", "请假申请");

                // 1) 首次调用：L2 需人工确认 → 创建确认单，不执行业务、不发事件
                Map<String, Object> first = gateway.invoke("workflow.instance.start", "1.0.0", args,
                        requestKey, "classic", false, null, false);
                assertEquals("PENDING_CONFIRMATION", first.get("status"));
                String confirmCode = String.valueOf(first.get("confirmCode"));
                Long hitlId = ((Number) first.get("hitlId")).longValue();
                Long invocationId = ((Number) first.get("invocationId")).longValue();
                assertTrue(confirmCode.startsWith("HITL-"));
                List<SysEventOutbox> beforeConfirm = outboxMapper.selectList(new QueryWrapper<SysEventOutbox>()
                        .eq("tenant_id", TENANT).eq("correlation_id", requestKey));
                assertTrue(beforeConfirm.isEmpty(), "确认前不得发布事件");
                SysActionInvocation pendingInv = invocationMapper.selectById(invocationId);
                assertNotNull(pendingInv);
                assertEquals("PENDING_CONFIRMATION", pendingInv.getStatus());

                // 2) 授权审批人（202）确认通过
                login.when(LoginHelper::getLoginUser).thenReturn(approver);
                login.when(LoginHelper::getUserId).thenReturn(202L);
                Map<String, Object> confirm = gateway.confirm(hitlId, "APPROVE", 202L, false);
                assertEquals("APPROVED", confirm.get("state"));

                // 3) 申请人持确认码重放同一 requestKey：放行执行并发布声明事件
                login.when(LoginHelper::getLoginUser).thenReturn(applicant);
                login.when(LoginHelper::getUserId).thenReturn(101L);
                Map<String, Object> second = gateway.invoke("workflow.instance.start", "1.0.0", args,
                        requestKey, "classic", false, confirmCode, false);
                assertEquals("SUCCESS", second.get("status"));
                assertEquals(false, second.get("idempotentReplay"));
                Map<String, Object> delivered = (Map<String, Object>) second.get("result");
                assertEquals(instId, delivered.get("id"));
                List<String> eventsPublished = (List<String>) second.get("eventsPublished");
                assertTrue(eventsPublished.contains("D3WorkflowInstanceStarted"));

                // 4) 回读真实 Outbox 行与 EventEnvelope
                List<SysEventOutbox> rows = outboxMapper.selectList(new QueryWrapper<SysEventOutbox>()
                        .eq("tenant_id", TENANT).eq("correlation_id", requestKey).orderByAsc("outbox_id"));
                assertEquals(1, rows.size(), "一次成功写调用应恰好发布一条声明事件");
                SysEventOutbox row = rows.get(0);
                assertEquals("D3WorkflowInstanceStarted", row.getEventType());
                assertEquals("D3WorkflowInstance", row.getAggregateType());
                assertEquals(instId, row.getAggregateId());
                assertEquals(requestKey, row.getCorrelationId());
                assertEquals("NEW", row.getStatus());
                var env = OM.readTree(row.getPayload());
                boolean envelopeComplete = env.hasNonNull("eventId") && env.hasNonNull("event")
                        && env.hasNonNull("occurredAt") && env.hasNonNull("tenantId")
                        && env.hasNonNull("aggregateId") && env.hasNonNull("correlationId");
                assertTrue(envelopeComplete, "Outbox payload 必须包含完整 EventEnvelope");
                assertEquals("D3WorkflowInstanceStarted", env.path("event").asText());
                assertEquals(TENANT, env.path("tenantId").asText());
                assertEquals("workflow.instance.start", env.path("action").asText());
                assertEquals("L2", env.path("risk").asText());
                assertEquals("classic", env.path("caller").asText());

                // 5) 调用单最终状态为 SUCCESS，幂等重放不重复发布事件
                SysActionInvocation doneInv = invocationMapper.selectById(invocationId);
                assertEquals("SUCCESS", doneInv.getStatus());
                Map<String, Object> replay = gateway.invoke("workflow.instance.start", "1.0.0", args,
                        requestKey, "classic", false, confirmCode, false);
                assertEquals(true, replay.get("idempotentReplay"));
                assertEquals(1, outboxMapper.selectList(new QueryWrapper<SysEventOutbox>()
                        .eq("tenant_id", TENANT).eq("correlation_id", requestKey)).size());

                Map<String, Object> outboxRow = new LinkedHashMap<>();
                outboxRow.put("outboxId", row.getOutboxId());
                outboxRow.put("eventId", row.getEventId());
                outboxRow.put("eventType", row.getEventType());
                outboxRow.put("aggregateType", row.getAggregateType());
                outboxRow.put("aggregateId", row.getAggregateId());
                outboxRow.put("correlationId", row.getCorrelationId());
                outboxRow.put("status", row.getStatus());
                outboxRow.put("envelopeComplete", envelopeComplete);

                report.put("instanceId", instId);
                report.put("requestKey", requestKey);
                report.put("hitlId", hitlId);
                report.put("firstCallStatus", first.get("status"));
                report.put("hitlState", confirm.get("state"));
                report.put("eventsBeforeConfirm", beforeConfirm.size());
                report.put("secondCallStatus", second.get("status"));
                report.put("eventsPublished", eventsPublished);
                report.put("outboxEvents", List.of(outboxRow));
                report.put("idempotentReplay", replay.get("idempotentReplay"));
                report.put("outboxRowsAfterReplay", 1);
            }
            s.rollback();
        }
        report.put("countsBefore", before);
        report.put("countsAfterRollback", counts());
        report.put("transactionRolledBack", before.equals(counts()));
        // report 内已含 tenant 字段，writeReport 会在首部写入基础元信息后用 body.putAll 覆盖同名字段之前的内容
        Map<String, Object> payload = new LinkedHashMap<>(report);
        payload.remove("tenant");
        writeReport("D3-01-04-action-mesh-outbox", payload);
    }

    @Test
    @SuppressWarnings("unchecked")
    void workflowApproveRejectTransferWithdrawPublishDeclaredOutboxEvents() throws Exception {
        Map<String, Object> before = counts();
        Map<String, Object> report = new LinkedHashMap<>();
        String tag = UUID.randomUUID().toString().substring(0, 8);
        // 动作 → 期望发布的声明事件（与 spec/actions/<action>.json 的 events 完全一致）
        Map<String, String> eventsByAction = new LinkedHashMap<>();
        eventsByAction.put("workflow.task.approve", "D3WorkflowInstanceApproved");
        eventsByAction.put("workflow.task.reject", "D3WorkflowInstanceRejected");
        eventsByAction.put("workflow.task.transfer", "D3WorkflowInstanceTransferred");
        eventsByAction.put("workflow.instance.withdraw", "D3WorkflowInstanceWithdrawn");

        List<Map<String, Object>> results = new ArrayList<>();
        try (SqlSession s = factory.openSession(false)) {
            SysActionDefinitionMapper definitionMapper = s.getMapper(SysActionDefinitionMapper.class);
            SysActionInvocationMapper invocationMapper = s.getMapper(SysActionInvocationMapper.class);
            SysActionHitlMapper hitlMapper = s.getMapper(SysActionHitlMapper.class);
            SysEventOutboxMapper outboxMapper = s.getMapper(SysEventOutboxMapper.class);
            SysEventSchemaMapper schemaMapper = s.getMapper(SysEventSchemaMapper.class);
            SysEventConsumeLogMapper consumeMapper = s.getMapper(SysEventConsumeLogMapper.class);

            EventBackboneActionPort backbone = new EventBackboneActionService(
                    outboxMapper, schemaMapper, consumeMapper, OM);
            ActionExecutorPort executor = new ActionExecutorPort() {
                @Override
                public Map<String, Object> execute(String actionCode, Map<String, Object> args,
                                                   String tenantId, Long userId) {
                    Map<String, Object> out = new LinkedHashMap<>();
                    out.put("id", "IT-WF-" + actionCode.replace('.', '-') + "-" + tag);
                    out.put("status", "DONE");
                    out.put("executorAction", actionCode);
                    // 对齐 workflow.task.approve/reject/transfer、workflow.instance.withdraw output_schema（required: success）
                    out.put("success", true);
                    return out;
                }

                @Override
                public Map<String, Object> compensate(String compensationCode, Map<String, Object> args,
                                                      String tenantId, Long userId) {
                    return Map.of();
                }
            };
            PolicyKernelActionPort kernel = mock(PolicyKernelActionPort.class);
            Map<String, Object> decision = new LinkedHashMap<>();
            decision.put("decisionId", 78L);
            decision.put("decision", "ALLOW");
            decision.put("reason", "policy matched");
            decision.put("policy", "workflow-runtime@1.0.0");
            decision.put("obligations", Map.of());
            lenient().when(kernel.decideRuntime(any(), any())).thenReturn(decision);
            lenient().when(kernel.rbacCheckRuntime(any(), any(), any())).thenReturn(Map.of("allowed", true));

            ActionGatewayActionService gateway = new ActionGatewayActionService(
                    definitionMapper, invocationMapper, hitlMapper, OM,
                    provider(executor), provider(kernel), provider(backbone));
            LoginUser applicant = loginUser(101L, "workflow:step:edit", "workflow:step:query",
                    "workflow:task:query", "workflow:task:reject", "workflow:task:forward");
            LoginUser approver = loginUser(202L, "system:config:edit");
            LoginUser secondApprover = loginUser(303L, "system:config:edit");

            try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
                 MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
                login.when(LoginHelper::getLoginUser).thenReturn(applicant);
                login.when(() -> LoginHelper.isSuperAdmin(101L)).thenReturn(false);
                login.when(() -> LoginHelper.isSuperAdmin(202L)).thenReturn(false);
                login.when(() -> LoginHelper.isSuperAdmin(303L)).thenReturn(false);
                login.when(LoginHelper::getUserId).thenReturn(101L);
                tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);

                for (Map.Entry<String, String> item : eventsByAction.entrySet()) {
                    String action = item.getKey();
                    String expectedEvent = item.getValue();
                    String manifestJson = Files.readString(
                            resolveRepoFile("spec/actions/" + action + ".json"), StandardCharsets.UTF_8);
                    Map<String, Object> manifest = OM.readValue(manifestJson, LinkedHashMap.class);

                    SysActionDefinition def = new SysActionDefinition();
                    def.setTenantId(TENANT);
                    def.setActionCode(action);
                    def.setVersion(String.valueOf(manifest.get("version")));
                    def.setObjectType(String.valueOf(manifest.get("object_type")));
                    def.setDisplayName(String.valueOf(manifest.get("display_name")));
                    def.setRisk(String.valueOf(manifest.get("risk")));
                    def.setManifestJson(manifestJson);
                    def.setChecksum(sha256Hex(manifestJson));
                    def.setStatus("ACTIVE");
                    def.setCreatedBy(101L);
                    def.setCreatedAt(LocalDateTime.now());
                    def.setActivatedAt(LocalDateTime.now());
                    definitionMapper.insert(def);

                    Map<String, Object> args = new LinkedHashMap<>();
                    if (action.startsWith("workflow.task.")) {
                        args.put("taskId", "IT-TASK-" + tag + "-" + action.substring("workflow.task.".length()));
                        if (action.endsWith("transfer")) {
                            args.put("targetUserId", "404");
                        } else {
                            args.put("opinion", "集成验收意见");
                        }
                    } else {
                        args.put("instId", "IT-INST-" + tag);
                        args.put("opinion", "撤回原因");
                    }
                    String requestKey = "it-wf-gw-" + tag + "-" + action;

                    login.when(LoginHelper::getLoginUser).thenReturn(applicant);
                    login.when(LoginHelper::getUserId).thenReturn(101L);
                    Map<String, Object> first = gateway.invoke(action, String.valueOf(manifest.get("version")),
                            args, requestKey, "classic", false, null, false);
                    assertEquals("PENDING_CONFIRMATION", first.get("status"), action + " 应先创建确认单");
                    Long hitlId = ((Number) first.get("hitlId")).longValue();
                    String confirmCode = String.valueOf(first.get("confirmCode"));

                    login.when(LoginHelper::getLoginUser).thenReturn(approver);
                    login.when(LoginHelper::getUserId).thenReturn(202L);
                    Map<String, Object> confirm = gateway.confirm(hitlId, "APPROVE", 202L, false);
                    boolean dualReview = "WAIT_DUAL_REVIEW".equals(confirm.get("state"));
                    if (dualReview) {
                        // requires_human_approval/L4 强制双人复核：第一位审批人后进入 WAIT_DUAL_REVIEW
                        login.when(LoginHelper::getLoginUser).thenReturn(secondApprover);
                        login.when(LoginHelper::getUserId).thenReturn(303L);
                        confirm = gateway.confirm(hitlId, "APPROVE", 303L, false);
                    }
                    assertEquals("APPROVED", confirm.get("state"), action + " 确认单应变为 APPROVED");

                    login.when(LoginHelper::getLoginUser).thenReturn(applicant);
                    login.when(LoginHelper::getUserId).thenReturn(101L);
                    Map<String, Object> second = gateway.invoke(action, String.valueOf(manifest.get("version")),
                            args, requestKey, "classic", false, confirmCode, false);
                    assertEquals("SUCCESS", second.get("status"), action + " 确认后应执行成功");

                    List<SysEventOutbox> rows = outboxMapper.selectList(new QueryWrapper<SysEventOutbox>()
                            .eq("tenant_id", TENANT).eq("correlation_id", requestKey).orderByAsc("outbox_id"));
                    assertEquals(1, rows.size(), action + " 应恰好发布一条声明事件");
                    SysEventOutbox row = rows.get(0);
                    assertEquals(expectedEvent, row.getEventType(), action + " 事件名应与契约一致");
                    assertEquals("D3WorkflowInstance", row.getAggregateType());
                    var env = OM.readTree(row.getPayload());
                    boolean envelopeComplete = env.hasNonNull("eventId") && env.hasNonNull("event")
                            && env.hasNonNull("occurredAt") && env.hasNonNull("tenantId")
                            && env.hasNonNull("aggregateId") && env.hasNonNull("correlationId");
                    assertTrue(envelopeComplete, action + " Outbox payload 必须包含完整 EventEnvelope");
                    assertEquals(action, env.path("action").asText());

                    Map<String, Object> entry = new LinkedHashMap<>();
                    entry.put("action", action);
                    entry.put("risk", manifest.get("risk"));
                    entry.put("dualReviewEnforced", dualReview);
                    entry.put("expectedEvent", expectedEvent);
                    entry.put("outboxEventType", row.getEventType());
                    entry.put("outboxId", row.getOutboxId());
                    entry.put("eventId", row.getEventId());
                    entry.put("aggregateId", row.getAggregateId());
                    entry.put("correlationId", row.getCorrelationId());
                    entry.put("envelopeComplete", envelopeComplete);
                    results.add(entry);
                }
            }
            s.rollback();
        }
        report.put("actions", results);
        report.put("countsBefore", before);
        report.put("countsAfterRollback", counts());
        report.put("transactionRolledBack", before.equals(counts()));
        Map<String, Object> payload = new LinkedHashMap<>(report);
        payload.remove("tenant");
        writeReport("D3-01-04-action-mesh-outbox-actions", payload);
    }
}
