package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.datasource.pooled.PooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.controller.system.D3WfAiOrchestrationGovernanceController;
import org.flowengine.system.controller.system.D3WorkflowInstanceGovernanceController;
import org.flowengine.system.controller.system.D3WorkflowModelGovernanceController;
import org.flowengine.system.domain.SysActionDefinition;
import org.flowengine.system.domain.SysActionInvocation;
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
import org.flowengine.system.service.EventBackboneActionPort;
import org.flowengine.system.service.PolicyKernelActionPort;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAccessor;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

/**
 * B-12「传统 / Agent 双路径同源」真实 PostgreSQL 集成验收：
 * 同一动作（d30101.save / d30102.start / d30103.save）在清理后的同一前态、同一租户、同一逻辑对象标识与同一参数下，
 * 分别经经典 REST 渠道（真实 D3 治理 Controller → 真实领域服务）与 Action 网关 Agent 渠道
 * （真实 ActionGatewayActionService → 真实领域服务）执行，逐表硬断言：
 * 1) 业务表归一化后逐字段相等（忽略 id/tenant_id/request_key/created_at/updated_at）；
 * 2) sys_event_outbox 两渠道各恰 1 条（B-15 无双写），event_type/aggregate_type 相等，
 *    envelope 必需字段齐备，经典 envelope.body 领域字段在网关 envelope.body 中值相等；
 * 3) audit_operation_log + fe_ai_audit_log 两渠道各恰 1 条 SUCCESS 审计，
 *    action/actionVersion/capabilityType/risk/outcome/input（去 requestKey）/after（去 id）一致，
 *    仅 channel/caller/traceId/auditId/feAiAuditLogId/createdAt/durationMs/eventIds 等渠道元数据不同。
 * 密码只从环境变量 D3_IT_PASSWORD（或 -Dd3.it.password）读取，绝不硬编码/打印。
 */
@Tag("integration")
@Tag("local")
class D3WorkflowParityRealDbTest {

    private static final String JDBC = setting("d3.it.jdbc", "D3_IT_JDBC",
            "jdbc:postgresql://127.0.0.1:5432/postgres");
    private static final String USER = setting("d3.it.user", "D3_IT_USER", "postgres");
    private static final String PWD = setting("d3.it.password", "D3_IT_PASSWORD", null);
    private static final String SECRET = setting("d3.it.signingSecret", "D3_IT_SIGNING_SECRET", null);
    private static final String TENANT = "000000";
    private static final String TEST_PREFIX = "D3PARITY-";
    private static final long TEST_CREATED_BY = 909901L;
    private static final ObjectMapper OM = new ObjectMapper().findAndRegisterModules();
    private static final String ALLOW_DECISION_POLICY = "workflow-runtime@1.0.0";
    private static final Set<String> IGNORED_BUSINESS_FIELDS = Set.of(
            "id", "tenant_id", "request_key", "created_at", "updated_at");
    private static final Set<Long> TRACKED_FE_IDS = ConcurrentHashMap.newKeySet();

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

    private static String requireSecret() {
        if (SECRET == null || SECRET.isBlank()) {
            throw new IllegalStateException("D3WorkflowParityRealDbTest requires D3_IT_SIGNING_SECRET for d30103.save");
        }
        return SECRET;
    }

    @BeforeAll
    static void initDb() {
        if (PWD == null || PWD.isBlank()) {
            throw new IllegalStateException("D3WorkflowParityRealDbTest requires D3_IT_PASSWORD (never hardcoded)");
        }
        ds = new PooledDataSource("org.postgresql.Driver", JDBC, USER, PWD);
        ds.setPoolMaximumActiveConnections(24);
        MybatisConfiguration cfg = new MybatisConfiguration();
        cfg.setEnvironment(new Environment("d3wfparity", new JdbcTransactionFactory(), ds));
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
        try {
            cleanupTestArtifacts();
        } finally {
            if (ds != null) {
                ds.forceCloseAll();
            }
        }
    }

    @BeforeEach
    void cleanBeforeEach() {
        if (factory != null) {
            cleanupTestArtifacts();
        }
    }

    @AfterEach
    void cleanAfterEach() {
        if (factory != null) {
            cleanupTestArtifacts();
        }
    }

    /**
     * 只清理租户 000000 下本次测试标识前缀（D3PARITY-）与测试专属 created_by 标记的数据，
     * 不触碰其他租户或他人数据。
     */
    private static void cleanupTestArtifacts() {
        if (factory == null) {
            return;
        }
        String like = TEST_PREFIX + "%";
        try (SqlSession s = factory.openSession(true)) {
            Connection c = s.getConnection();
            Set<Long> feIds = new LinkedHashSet<>(TRACKED_FE_IDS);
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT detail_json FROM audit_operation_log WHERE tenant_id = ? AND biz_code LIKE ?")) {
                ps.setString(1, TENANT);
                ps.setString(2, like);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String detailJson = rs.getString(1);
                        if (detailJson == null) {
                            continue;
                        }
                        try {
                            JsonNode node = OM.readTree(detailJson);
                            JsonNode feId = node.get("feAiAuditLogId");
                            if (feId != null && !feId.isNull()) {
                                feIds.add(feId.asLong());
                            }
                        } catch (Exception ignored) {
                            // detail 异常不影响按前缀清理主审计表
                        }
                    }
                }
            }
            for (Long feId : feIds) {
                executeDelete(c, "DELETE FROM fe_ai_audit_log WHERE tenant_id = ? AND id = ?", TENANT, feId);
            }
            List<Long> invocationIds = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT invocation_id FROM sys_action_invocation WHERE tenant_id = ? AND request_key LIKE ?")) {
                ps.setString(1, TENANT);
                ps.setString(2, like);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        invocationIds.add(rs.getLong(1));
                    }
                }
            }
            for (Long invocationId : invocationIds) {
                executeDelete(c, "DELETE FROM sys_action_hitl WHERE tenant_id = ? AND invocation_id = ?",
                        TENANT, invocationId);
            }
            executeDelete(c, "DELETE FROM audit_operation_log WHERE tenant_id = ? AND biz_code LIKE ?", TENANT, like);
            executeDelete(c, "DELETE FROM sys_event_outbox WHERE tenant_id = ? AND correlation_id LIKE ?",
                    TENANT, like);
            executeDelete(c, "DELETE FROM sys_d3_workflow_model WHERE tenant_id = ? "
                    + "AND (request_key LIKE ? OR model_key LIKE ?)", TENANT, like, like);
            executeDelete(c, "DELETE FROM sys_d3_workflow_instance WHERE tenant_id = ? "
                    + "AND (request_key LIKE ? OR instance_key LIKE ?)", TENANT, like, like);
            executeDelete(c, "DELETE FROM sys_d3_wf_ai_orch WHERE tenant_id = ? "
                    + "AND (request_key LIKE ? OR biz_key LIKE ?)", TENANT, like, like);
            executeDelete(c, "DELETE FROM sys_action_invocation WHERE tenant_id = ? AND request_key LIKE ?",
                    TENANT, like);
            executeDelete(c, "DELETE FROM sys_action_definition WHERE tenant_id = ? AND created_by = ? "
                    + "AND action_code IN ('d30101.save','d30102.start','d30103.save')", TENANT, TEST_CREATED_BY);
        } catch (Exception e) {
            throw new IllegalStateException("cleanup parity test artifacts failed: " + e.getMessage(), e);
        }
    }

    private static void assertNoResidualTestRows() throws Exception {
        String like = TEST_PREFIX + "%";
        assertEquals(0L, countWhere("SELECT count(*) FROM sys_d3_workflow_model WHERE tenant_id = ? "
                + "AND (request_key LIKE ? OR model_key LIKE ?)", TENANT, like, like), "业务表 sys_d3_workflow_model 残留必须为 0");
        assertEquals(0L, countWhere("SELECT count(*) FROM sys_d3_workflow_instance WHERE tenant_id = ? "
                + "AND (request_key LIKE ? OR instance_key LIKE ?)", TENANT, like, like),
                "业务表 sys_d3_workflow_instance 残留必须为 0");
        assertEquals(0L, countWhere("SELECT count(*) FROM sys_d3_wf_ai_orch WHERE tenant_id = ? "
                + "AND (request_key LIKE ? OR biz_key LIKE ?)", TENANT, like, like),
                "业务表 sys_d3_wf_ai_orch 残留必须为 0");
        assertEquals(0L, countWhere("SELECT count(*) FROM sys_event_outbox WHERE tenant_id = ? "
                + "AND correlation_id LIKE ?", TENANT, like), "Outbox 残留必须为 0");
        assertEquals(0L, countWhere("SELECT count(*) FROM audit_operation_log WHERE tenant_id = ? "
                + "AND biz_code LIKE ?", TENANT, like), "audit_operation_log 残留必须为 0");
        assertEquals(0L, countWhere("SELECT count(*) FROM sys_action_invocation WHERE tenant_id = ? "
                + "AND request_key LIKE ?", TENANT, like), "sys_action_invocation 残留必须为 0");
        assertEquals(0L, countWhere("SELECT count(*) FROM sys_action_definition WHERE tenant_id = ? "
                + "AND created_by = ? AND action_code IN ('d30101.save','d30102.start','d30103.save')",
                TENANT, TEST_CREATED_BY), "测试 Action 定义残留必须为 0");
        long feResidual = 0L;
        for (Long feId : TRACKED_FE_IDS) {
            feResidual += countWhere("SELECT count(*) FROM fe_ai_audit_log WHERE tenant_id = ? AND id = ?",
                    TENANT, feId);
        }
        assertEquals(0L, feResidual, "fe_ai_audit_log 测试审计残留必须为 0");
    }

    private static int executeDelete(Connection c, String sql, Object... args) throws Exception {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) {
                ps.setObject(i + 1, args[i]);
            }
            return ps.executeUpdate();
        }
    }

    @Test
    void d30101SaveAndD30102StartClassicVsGatewayParity() throws Exception {
        String tag = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        List<Map<String, Object>> actionReports = new ArrayList<>();
        actionReports.add(runParity("d30101.save", "spec/actions/d30101.save.json", "L1", "COMMAND", tag));
        actionReports.add(runParity("d30102.start", "spec/actions/d30102.start.json", "L1", "COMMAND", tag));
        actionReports.add(runParity("d30103.save", "spec/actions/d30103.save.json", "L1", "COMMAND", tag));

        cleanupTestArtifacts();
        assertNoResidualTestRows();

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("actions", actionReports);
        report.put("allParity", true);
        report.put("note", "每个动作执行两轮（经典 REST 渠道 vs Action 网关 Agent 渠道），两轮之间彻底清理测试数据，"
                + "保证同租户、同逻辑对象标识、同参数、同前态；仅 requestKey 作为幂等元数据不同。"
                + "断言结果：业务表归一化逐字段相等；sys_event_outbox 两渠道各恰 1 条且领域字段一致；"
                + "audit_operation_log + fe_ai_audit_log 两渠道各恰 1 条 SUCCESS 审计，仅渠道/元数据字段不同。");
        writeParityReport(report);
    }

    private static Map<String, Object> runParity(String action, String manifestRef, String risk,
                                                 String capabilityType, String tag) throws Exception {
        ChannelRun classic = runClassic(action, tag);
        ChannelRun gateway = runGateway(action, manifestRef, tag);

        Map<String, Object> comparisons = new LinkedHashMap<>();

        assertFalse(classic.businessRow.isEmpty(), action + " 经典渠道业务行不能为空");
        assertFalse(gateway.businessRow.isEmpty(), action + " 网关渠道业务行不能为空");
        assertEquals(classic.businessRow, gateway.businessRow,
                action + " 业务表归一化后必须逐字段相等; classic=" + classic.businessRow
                        + " gateway=" + gateway.businessRow);
        Map<String, Object> businessComp = new LinkedHashMap<>();
        businessComp.put("equal", true);
        businessComp.put("ignoredFields", new ArrayList<>(IGNORED_BUSINESS_FIELDS));
        businessComp.put("classicRow", classic.businessRow);
        businessComp.put("gatewayRow", gateway.businessRow);
        comparisons.put("businessTable", businessComp);

        Map<String, Object> eventComp = compareEvents(action, classic, gateway);
        comparisons.put("eventTable", eventComp);

        Map<String, Object> auditComp = compareAudits(action, classic, gateway);
        comparisons.put("auditTable", auditComp);

        Map<String, Object> channelDiffs = new LinkedHashMap<>();
        channelDiffs.put("event", eventComp.get("eventMetadataDiffs"));
        channelDiffs.put("audit", auditComp.get("channelMetadataDiffs"));

        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("action", action);
        entry.put("risk", risk);
        entry.put("capabilityType", capabilityType);
        entry.put("classic", channelView(classic));
        entry.put("gateway", channelView(gateway));
        entry.put("comparisons", comparisons);
        entry.put("channelMetadataDiffs", channelDiffs);
        entry.put("parity", true);
        return entry;
    }

    // ---------------- 经典 REST 渠道 ----------------

    private static ChannelRun runClassic(String action, String tag) throws Exception {
        cleanupTestArtifacts();
        String requestKey = TEST_PREFIX + "classic-" + action.replace(".", "") + "-" + tag;
        Map<String, Object> input = buildInput(action, tag, requestKey);
        Map<String, Object> result = null;
        try (SqlSession session = factory.openSession(false);
             MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            auth(login, tenant);
            D3ActionSupport support = new D3ActionSupport(session.getMapper(SysEventOutboxMapper.class), OM);
            D3AuditTrailService audit = new D3AuditTrailService(session.getMapper(D3AuditTrailMapper.class), OM);
            MDC.put("traceId", requestKey);
            try {
                if ("d30101.save".equals(action)) {
                    D3WorkflowModelActionService service = new D3WorkflowModelActionService(
                            session.getMapper(SysD3WorkflowModelMapper.class), support, OM);
                    D3WorkflowModelGovernanceController controller =
                            new D3WorkflowModelGovernanceController(service);
                    controller.setAuditTrail(audit);
                    R<Map<String, Object>> resp = controller.save(input);
                    assertEquals(R.SUCCESS, resp.getCode(), "经典渠道 save 响应码必须为 200");
                    result = resp.getData();
                } else if ("d30102.start".equals(action)) {
                    D3WorkflowInstanceActionService service = new D3WorkflowInstanceActionService(
                            session.getMapper(SysD3WorkflowInstanceMapper.class), support);
                    D3WorkflowInstanceGovernanceController controller =
                            new D3WorkflowInstanceGovernanceController(service);
                    controller.setAuditTrail(audit);
                    R<Map<String, Object>> resp = controller.start(input);
                    assertEquals(R.SUCCESS, resp.getCode(), "经典渠道 start 响应码必须为 200");
                    result = resp.getData();
                } else if ("d30103.save".equals(action)) {
                    D3SecuritySupport security = new D3SecuritySupport(requireSecret());
                    D3ConfirmationStore confirmations = new D3ConfirmationStore(
                            session.getMapper(SysD3ConfirmationMapper.class), security);
                    D3WfAiOrchestrationActionService service = new D3WfAiOrchestrationActionService(
                            session.getMapper(D3WfAiOrchestrationMapper.class), support, security, confirmations);
                    D3WfAiOrchestrationGovernanceController controller = new D3WfAiOrchestrationGovernanceController(
                            service, support, security, confirmations);
                    controller.setAuditTrail(audit);
                    R<Map<String, Object>> resp = controller.save(input);
                    assertEquals(R.SUCCESS, resp.getCode(), "经典渠道 aiorch save 响应码必须为 200");
                    result = resp.getData();
                } else {
                    throw new IllegalArgumentException("unsupported parity action: " + action);
                }
            } finally {
                MDC.remove("traceId");
            }
            session.commit();
        }
        assertNotNull(result, "经典渠道返回 data 不能为空");
        ChannelRun run = collect("CLASSIC_REST", action, tag, requestKey, result, null);
        cleanupTestArtifacts();
        return run;
    }

    // ---------------- Action 网关（Agent）渠道 ----------------

    private static ChannelRun runGateway(String action, String manifestRef, String tag) throws Exception {
        cleanupTestArtifacts();
        String requestKey = TEST_PREFIX + "agent-" + action.replace(".", "") + "-" + tag;
        Map<String, Object> args = buildInput(action, tag, requestKey);
        try (SqlSession setup = factory.openSession(false)) {
            registerAction(setup, manifestRef);
            setup.commit();
        }
        Map<String, Object> out;
        try (SqlSession session = factory.openSession(false);
             MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            auth(login, tenant);
            D3ParityExecutor executor = new D3ParityExecutor(session);
            EventBackboneActionPort backbone = new EventBackboneActionService(
                    session.getMapper(SysEventOutboxMapper.class),
                    session.getMapper(SysEventSchemaMapper.class),
                    session.getMapper(SysEventConsumeLogMapper.class), OM);
            D3AuditTrailService audit = new D3AuditTrailService(
                    session.getMapper(D3AuditTrailMapper.class), OM);
            ActionGatewayActionService gateway = gateway(session, executor, allowKernel(), backbone, audit);
            out = gateway.invoke(action, "1.0.0", args, requestKey, "agent", true, null, false);
            assertEquals("SUCCESS", out.get("status"), "网关渠道必须执行成功: " + out);
            assertEquals(requestKey, out.get("traceId"), "网关 traceId 必须等于 requestKey");
            assertNotNull(out.get("auditId"), "网关必须返回 auditId");
            Object invocationId = out.get("invocationId");
            assertTrue(invocationId instanceof Number n && n.longValue() > 0L, "网关应返回有效 invocationId");
            session.commit();
        }
        Object resultObj = out.get("result");
        Map<String, Object> resultMap = resultObj instanceof Map<?, ?> ? asMap(resultObj) : new LinkedHashMap<>();
        assertFalse(resultMap.isEmpty(), "网关渠道返回 result 不能为空");
        ChannelRun run = collect("AGENT", action, tag, requestKey, resultMap, out);
        cleanupTestArtifacts();
        return run;
    }

    private static Map<String, Object> buildInput(String action, String tag, String requestKey) {
        Map<String, Object> input = new LinkedHashMap<>();
        if ("d30101.save".equals(action)) {
            input.put("modelJson", validModelJson(TEST_PREFIX + "model-" + tag));
            input.put("requestKey", requestKey);
            input.put("aiOriginated", false);
        } else if ("d30102.start".equals(action)) {
            input.put("instanceKey", TEST_PREFIX + "inst-" + tag);
            input.put("modelKey", "d3-parity-leave");
            input.put("title", "同源对比实例");
            input.put("assignee", 101L);
            input.put("requestKey", requestKey);
        } else if ("d30103.save".equals(action)) {
            input.put("bizKey", TEST_PREFIX + "aiorch-" + tag);
            input.put("payloadJson", "{\"nodes\":[\"start\",\"approve\",\"end\"]}");
            input.put("requestKey", requestKey);
            input.put("aiOriginated", false);
        } else {
            throw new IllegalArgumentException("unsupported parity action: " + action);
        }
        return input;
    }

    private static ChannelRun collect(String channel, String action, String tag, String requestKey,
                                      Map<String, Object> response, Map<String, Object> gatewayOut) throws Exception {
        String table;
        String keyColumn;
        String logicalKey;
        if ("d30101.save".equals(action)) {
            table = "sys_d3_workflow_model";
            keyColumn = "model_key";
            logicalKey = TEST_PREFIX + "model-" + tag;
        } else if ("d30102.start".equals(action)) {
            table = "sys_d3_workflow_instance";
            keyColumn = "instance_key";
            logicalKey = TEST_PREFIX + "inst-" + tag;
        } else if ("d30103.save".equals(action)) {
            table = "sys_d3_wf_ai_orch";
            keyColumn = "biz_key";
            logicalKey = TEST_PREFIX + "aiorch-" + tag;
        } else {
            throw new IllegalArgumentException("unsupported parity action: " + action);
        }
        long businessRows = countWhere("SELECT count(*) FROM " + table + " WHERE tenant_id = ? AND "
                + keyColumn + " = ?", TENANT, logicalKey);
        assertEquals(1L, businessRows, channel + " 业务表应恰 1 行: " + table + " " + keyColumn + "=" + logicalKey);

        ChannelRun run = new ChannelRun();
        run.channel = channel;
        run.requestKey = requestKey;
        run.logicalKey = logicalKey;
        run.response = response;
        run.gatewayOut = gatewayOut;
        run.businessRow = selectBusinessRow(table, keyColumn, logicalKey);
        run.outbox = selectOutbox(requestKey);
        run.audit = loadAudit(requestKey, action);
        return run;
    }

    // ---------------- 逐表比对 ----------------

    private static Map<String, Object> compareEvents(String action, ChannelRun classic, ChannelRun gateway) {
        assertEquals(1, classic.outbox.size(), action + " 经典渠道必须恰 1 条 Outbox（B-15 无双写）: " + classic.outbox);
        assertEquals(1, gateway.outbox.size(), action + " 网关渠道必须恰 1 条 Outbox（B-15 无双写）: " + gateway.outbox);
        Map<String, Object> cRow = classic.outbox.get(0);
        Map<String, Object> gRow = gateway.outbox.get(0);
        assertEquals(cRow.get("eventType"), gRow.get("eventType"), action + " event_type 必须相等");
        assertEquals(cRow.get("aggregateType"), gRow.get("aggregateType"), action + " aggregate_type 必须相等");

        Map<String, Object> cEnv = asMap(cRow.get("payload"));
        Map<String, Object> gEnv = asMap(gRow.get("payload"));
        List<String> envelopeRequired = List.of(
                "eventId", "event", "occurredAt", "tenantId", "aggregateId", "correlationId");
        for (String field : envelopeRequired) {
            assertNotNull(cEnv.get(field), action + " 经典 envelope 缺必需字段: " + field + " env=" + cEnv.keySet());
            assertNotNull(gEnv.get(field), action + " 网关 envelope 缺必需字段: " + field + " env=" + gEnv.keySet());
        }
        assertEquals(cRow.get("eventType"), cEnv.get("event"), action + " 经典 envelope.event 必须等于 event_type");
        assertEquals(gRow.get("eventType"), gEnv.get("event"), action + " 网关 envelope.event 必须等于 event_type");
        assertEquals(TENANT, cEnv.get("tenantId"), action + " 经典 envelope.tenantId 必须为测试租户");
        assertEquals(TENANT, gEnv.get("tenantId"), action + " 网关 envelope.tenantId 必须为测试租户");
        assertEquals(cRow.get("eventId"), cEnv.get("eventId"), action + " 经典 envelope.eventId 与列一致");
        assertEquals(gRow.get("eventId"), gEnv.get("eventId"), action + " 网关 envelope.eventId 与列一致");

        Map<String, Object> cBody = asMap(cEnv.get("body"));
        Map<String, Object> gBody = asMap(gEnv.get("body"));
        assertFalse(cBody.isEmpty(), action + " 经典 envelope.body 领域字段不能为空");
        List<String> comparedFields = new ArrayList<>();
        for (Map.Entry<String, Object> entry : cBody.entrySet()) {
            String field = entry.getKey();
            comparedFields.add(field);
            assertTrue(gBody.containsKey(field), action + " 网关 envelope.body 缺少经典领域字段: " + field
                    + " gatewayBody=" + gBody.keySet());
            assertEquals(entry.getValue(), gBody.get(field), action + " 事件领域字段不一致: " + field);
        }
        if ("d30101.save".equals(action)) {
            assertTrue(comparedFields.containsAll(List.of("modelKey", "status", "origin", "steps", "variables")),
                    "D3WorkflowModelSaved 经典领域字段不完整: " + comparedFields);
        } else if ("d30102.start".equals(action)) {
            assertTrue(comparedFields.containsAll(List.of("instanceKey", "modelKey", "assignee")),
                    "D3WorkflowInstanceStarted 经典领域字段不完整: " + comparedFields);
        } else if ("d30103.save".equals(action)) {
            assertTrue(comparedFields.containsAll(List.of("bizKey", "status", "origin")),
                    "D3WfAiDrafted 经典领域字段不完整: " + comparedFields);
        }
        List<String> gatewayOnlyBodyFields = new ArrayList<>();
        for (String key : gBody.keySet()) {
            if (!cBody.containsKey(key)) {
                gatewayOnlyBodyFields.add(key);
            }
        }

        Map<String, Object> fieldPairs = new LinkedHashMap<>();
        fieldPairs.put("eventId", pair(cEnv.get("eventId"), gEnv.get("eventId")));
        fieldPairs.put("occurredAt", pair(cEnv.get("occurredAt"), gEnv.get("occurredAt")));
        fieldPairs.put("aggregateId", pair(cEnv.get("aggregateId"), gEnv.get("aggregateId")));
        fieldPairs.put("correlationId", pair(cEnv.get("correlationId"), gEnv.get("correlationId")));
        fieldPairs.put("traceId", pair(cEnv.get("traceId"), gEnv.get("traceId")));
        for (String meta : List.of("action", "version", "risk", "actorId", "caller", "agent",
                "requestKey", "paramsDigest", "resultDigest")) {
            fieldPairs.put(meta, pair(cEnv.get(meta), gEnv.get(meta)));
        }
        Map<String, Object> metadataDiffs = new LinkedHashMap<>();
        metadataDiffs.put("gatewayOnlyEnvelopeBodyFields", gatewayOnlyBodyFields);
        metadataDiffs.put("fieldPairs", fieldPairs);

        Map<String, Object> comp = new LinkedHashMap<>();
        comp.put("equal", true);
        comp.put("eventType", cRow.get("eventType"));
        comp.put("aggregateType", cRow.get("aggregateType"));
        comp.put("classicOutboxRows", classic.outbox.size());
        comp.put("gatewayOutboxRows", gateway.outbox.size());
        comp.put("envelopeRequiredFields", envelopeRequired);
        comp.put("domainFieldsCompared", comparedFields);
        comp.put("classicEnvelopeBody", cBody);
        comp.put("gatewayEnvelopeBody", gBody);
        comp.put("eventMetadataDiffs", metadataDiffs);
        return comp;
    }

    private static Map<String, Object> compareAudits(String action, ChannelRun classic, ChannelRun gateway) {
        Map<String, Object> ca = classic.audit;
        Map<String, Object> ga = gateway.audit;
        assertEquals(1L, asLong(ca.get("operationLogRows")),
                action + " 经典渠道 audit_operation_log 必须恰 1 条: " + ca);
        assertEquals(1L, asLong(ca.get("successAuditRows")), action + " 经典渠道必须恰 1 条 SUCCESS 审计");
        assertEquals(1L, asLong(ca.get("feAiAuditLogRows")), action + " 经典渠道 fe_ai_audit_log 必须恰 1 条");
        assertEquals(1L, asLong(ga.get("operationLogRows")),
                action + " 网关渠道 audit_operation_log 必须恰 1 条: " + ga);
        assertEquals(1L, asLong(ga.get("successAuditRows")), action + " 网关渠道必须恰 1 条 SUCCESS 审计");
        assertEquals(1L, asLong(ga.get("feAiAuditLogRows")), action + " 网关渠道 fe_ai_audit_log 必须恰 1 条");

        Map<String, Object> cd = asMap(ca.get("successDetail"));
        Map<String, Object> gd = asMap(ga.get("successDetail"));
        assertFalse(cd.isEmpty(), action + " 经典渠道缺少 SUCCESS 审计 detail");
        assertFalse(gd.isEmpty(), action + " 网关渠道缺少 SUCCESS 审计 detail");

        List<String> comparedFields = List.of("action", "actionVersion", "capabilityType", "risk", "outcome");
        for (String field : comparedFields) {
            assertEquals(cd.get(field), gd.get(field), action + " 审计字段必须一致: " + field);
        }
        assertEquals(action, cd.get("action"), "经典渠道审计 action 必须等于动作码");
        assertEquals(action, gd.get("action"), "网关渠道审计 action 必须等于动作码");
        assertEquals("SUCCESS", cd.get("outcome"), "经典渠道审计 outcome 必须为 SUCCESS");
        assertEquals("CLASSIC_REST", cd.get("channel"), "经典渠道审计 channel 必须为 CLASSIC_REST");
        assertEquals("classic", cd.get("actorRole"), "经典渠道审计 actorRole 必须为 classic");
        assertEquals("AGENT", gd.get("channel"), "Agent 网关渠道审计 channel 必须为 AGENT");
        assertEquals("agent", gd.get("actorRole"), "Agent 网关渠道审计 actorRole 必须为 agent");

        Map<String, Object> cInput = new LinkedHashMap<>(asMap(cd.get("input")));
        Map<String, Object> gInput = new LinkedHashMap<>(asMap(gd.get("input")));
        assertTrue(cInput.containsKey("requestKey"), "经典渠道审计 input 应携带 requestKey");
        assertTrue(gInput.containsKey("requestKey"), "网关渠道审计 input 应携带 requestKey");
        cInput.remove("requestKey");
        gInput.remove("requestKey");
        assertEquals(cInput, gInput, action + " 审计 input 去除 requestKey 后必须相等");

        Map<String, Object> cAfter = new LinkedHashMap<>(asMap(cd.get("after")));
        Map<String, Object> gAfter = new LinkedHashMap<>(asMap(gd.get("after")));
        cAfter.remove("id");
        gAfter.remove("id");
        assertEquals(cAfter, gAfter, action + " 审计 after 去除 id 后必须相等");

        Set<String> allKeys = new LinkedHashSet<>(cd.keySet());
        allKeys.addAll(gd.keySet());
        List<String> diffFields = new ArrayList<>();
        for (String key : allKeys) {
            if (!Objects.equals(cd.get(key), gd.get(key))) {
                diffFields.add(key);
            }
        }
        for (String semanticField : comparedFields) {
            assertFalse(diffFields.contains(semanticField),
                    action + " 渠道元数据差异清单不得包含语义字段: " + semanticField);
        }

        Map<String, Object> cFe = asMap(ca.get("feAiAuditLogRow"));
        Map<String, Object> gFe = asMap(ga.get("feAiAuditLogRow"));
        assertFalse(cFe.isEmpty(), action + " 经典渠道缺少 fe_ai_audit_log 基线审计行");
        assertFalse(gFe.isEmpty(), action + " 网关渠道缺少 fe_ai_audit_log 基线审计行");
        assertEquals(action, cFe.get("tool_code"), "经典渠道 fe 审计 tool_code 必须等于动作码");
        assertEquals(action, gFe.get("tool_code"), "网关渠道 fe 审计 tool_code 必须等于动作码");
        assertEquals("1", cFe.get("success"), "经典渠道 fe 审计 success 必须为 1");
        assertEquals("1", gFe.get("success"), "网关渠道 fe 审计 success 必须为 1");
        assertEquals(TENANT, cFe.get("tenant_id"), "经典渠道 fe 审计 tenant_id 必须一致");
        assertEquals(TENANT, gFe.get("tenant_id"), "网关渠道 fe 审计 tenant_id 必须一致");

        Map<String, Object> comp = new LinkedHashMap<>();
        comp.put("equal", true);
        comp.put("classicOperationLogRows", ca.get("operationLogRows"));
        comp.put("classicSuccessAuditRows", ca.get("successAuditRows"));
        comp.put("classicFeAiAuditLogRows", ca.get("feAiAuditLogRows"));
        comp.put("gatewayOperationLogRows", ga.get("operationLogRows"));
        comp.put("gatewaySuccessAuditRows", ga.get("successAuditRows"));
        comp.put("gatewayFeAiAuditLogRows", ga.get("feAiAuditLogRows"));
        comp.put("comparedFields", comparedFields);
        comp.put("inputNormalizedEqual", true);
        comp.put("afterNormalizedEqual", true);
        comp.put("classicChannel", cd.get("channel"));
        comp.put("classicCaller", cd.get("actorRole"));
        comp.put("gatewayChannel", gd.get("channel"));
        comp.put("gatewayCaller", gd.get("actorRole"));
        comp.put("channelMetadataDiffs", diffFields);
        comp.put("classicFeAiAuditLogRow", jsonSafeValue(cFe));
        comp.put("gatewayFeAiAuditLogRow", jsonSafeValue(gFe));
        return comp;
    }

    private static Map<String, Object> pair(Object classic, Object gateway) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("classic", classic);
        m.put("gateway", gateway);
        return m;
    }

    private static Map<String, Object> channelView(ChannelRun run) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("channel", run.channel);
        view.put("requestKey", run.requestKey);
        view.put("logicalKey", run.logicalKey);
        view.put("response", jsonSafeValue(run.response));
        if (run.gatewayOut != null) {
            view.put("gatewayInvoke", jsonSafeValue(run.gatewayOut));
        }
        view.put("businessRow", jsonSafeValue(run.businessRow));
        view.put("outboxRows", jsonSafeValue(run.outbox));
        view.put("audit", jsonSafeValue(run.audit));
        return view;
    }

    // ---------------- 网关夹具（与现有真实 PG 集成测试同款） ----------------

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
        LoginUser user = new LoginUser();
        user.setUserId(userId);
        user.setTenantId(tenant);
        user.setMenuPermission(new HashSet<>(List.of(perms)));
        return user;
    }

    private static void auth(MockedStatic<LoginHelper> login, MockedStatic<TenantHelper> tenant) {
        LoginUser user = loginUser(TENANT, 101L, "workflow:step:query", "workflow:step:edit",
                "ai:workflow:list", "ai:workflow:add", "ai:workflow:publish");
        login.when(LoginHelper::getLoginUser).thenReturn(user);
        login.when(() -> LoginHelper.isSuperAdmin(101L)).thenReturn(false);
        login.when(LoginHelper::getUserId).thenReturn(101L);
        tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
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

    private static void registerAction(SqlSession session, String manifestRef) throws Exception {
        String manifestJson = Files.readString(resolveRepoFile(manifestRef), StandardCharsets.UTF_8);
        Map<String, Object> manifest = OM.readValue(manifestJson,
                new TypeReference<LinkedHashMap<String, Object>>() {
                });
        String actionCode = String.valueOf(manifest.get("action"));
        String actionVersion = String.valueOf(manifest.get("version"));
        SysActionDefinitionMapper mapper = session.getMapper(SysActionDefinitionMapper.class);
        SysActionDefinition existing = mapper.selectOne(new LambdaQueryWrapper<SysActionDefinition>()
                .eq(SysActionDefinition::getTenantId, TENANT)
                .eq(SysActionDefinition::getActionCode, actionCode)
                .eq(SysActionDefinition::getVersion, actionVersion));
        if (existing != null) {
            Map<String, Object> existingManifest = OM.readValue(existing.getManifestJson(),
                    new TypeReference<LinkedHashMap<String, Object>>() {
                    });
            if (manifest.equals(existingManifest)) {
                return;
            }
            throw new IllegalStateException("tenant " + TENANT + " 已存在不同内容的 Action 定义 "
                    + actionCode + "@" + actionVersion + "，拒绝覆盖他人数据");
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
        def.setCreatedBy(TEST_CREATED_BY);
        def.setCreatedAt(LocalDateTime.now());
        def.setActivatedAt(LocalDateTime.now());
        mapper.insert(def);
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

    /** 真实业务写入执行器：按 Action 码委派到真实 D3 领域服务（同一 SqlSession 事务），与生产扩展映射一致。 */
    private static final class D3ParityExecutor implements ActionExecutorPort {
        private final SqlSession session;

        D3ParityExecutor(SqlSession session) {
            this.session = session;
        }

        @Override
        public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
            Map<String, Object> a = args == null ? Map.of() : args;
            D3ActionSupport support = new D3ActionSupport(session.getMapper(SysEventOutboxMapper.class), OM);
            return switch (actionCode) {
                case "d30101.save" -> new D3WorkflowModelActionService(
                        session.getMapper(SysD3WorkflowModelMapper.class), support, OM)
                        .save(stringArg(a, "modelJson"), stringArg(a, "requestKey"), boolArg(a, "aiOriginated"));
                case "d30102.start" -> {
                    Map<String, Object> spec = new LinkedHashMap<>();
                    for (String key : List.of("instanceKey", "modelKey", "title", "nodesJson",
                            "flowSvgXml", "printJson")) {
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
                case "d30103.save" -> {
                    D3SecuritySupport security = new D3SecuritySupport(requireSecret());
                    D3ConfirmationStore confirmations = new D3ConfirmationStore(
                            session.getMapper(SysD3ConfirmationMapper.class), security);
                    yield new D3WfAiOrchestrationActionService(
                            session.getMapper(D3WfAiOrchestrationMapper.class), support, security, confirmations)
                            .save(stringArg(a, "bizKey"), stringArg(a, "payloadJson"),
                                    stringArg(a, "requestKey"), boolArg(a, "aiOriginated"));
                }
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
    }

    private static String validModelJson(String modelKey) {
        return "{\"modelKey\":\"" + modelKey + "\",\"modelName\":\"同源对比流程\",\"formKey\":\"leaveForm\","
                + "\"steps\":[{\"key\":\"start\",\"type\":\"START\"},{\"key\":\"approve\",\"type\":\"APPROVAL\"},"
                + "{\"key\":\"end\",\"type\":\"END\"}],"
                + "\"variables\":[{\"key\":\"days\",\"type\":\"NUMBER\"}],"
                + "\"conditions\":[{\"stepKey\":\"approve\",\"variableKey\":\"days\"}],"
                + "\"modelEditorJson\":\"{\\\"legacy\\\":true}\",\"modelSvgXml\":\"<svg><g/></svg>\","
                + "\"formJson\":{\"fields\":[{\"name\":\"days\"}]}}";
    }

    // ---------------- 数据库读取辅助 ----------------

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

    private static Map<String, Object> selectBusinessRow(String table, String keyColumn, String keyValue)
            throws Exception {
        String sql = "SELECT * FROM " + table + " WHERE tenant_id = ? AND " + keyColumn
                + " = ? ORDER BY id DESC LIMIT 1";
        try (SqlSession s = factory.openSession(true);
             PreparedStatement ps = s.getConnection().prepareStatement(sql)) {
            ps.setString(1, TENANT);
            ps.setString(2, keyValue);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return new LinkedHashMap<>();
                }
                Map<String, Object> row = new LinkedHashMap<>();
                ResultSetMetaData meta = rs.getMetaData();
                for (int i = 1; i <= meta.getColumnCount(); i++) {
                    String column = meta.getColumnLabel(i).toLowerCase();
                    if (IGNORED_BUSINESS_FIELDS.contains(column)) {
                        continue;
                    }
                    row.put(column, rs.getObject(i));
                }
                return row;
            }
        }
    }

    private static List<Map<String, Object>> selectOutbox(String correlationId) throws Exception {
        try (SqlSession s = factory.openSession(true)) {
            List<SysEventOutbox> rows = s.getMapper(SysEventOutboxMapper.class).selectList(
                    new QueryWrapper<SysEventOutbox>()
                            .eq("tenant_id", TENANT)
                            .eq("correlation_id", correlationId)
                            .orderByAsc("outbox_id"));
            List<Map<String, Object>> out = new ArrayList<>();
            for (SysEventOutbox row : rows) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("outboxId", row.getOutboxId());
                item.put("eventId", row.getEventId());
                item.put("eventType", row.getEventType());
                item.put("eventVersion", row.getEventVersion());
                item.put("aggregateType", row.getAggregateType());
                item.put("aggregateId", row.getAggregateId());
                item.put("correlationId", row.getCorrelationId());
                item.put("status", row.getStatus());
                Object payload = row.getPayload() == null ? null
                        : OM.readValue(row.getPayload(),
                        new TypeReference<LinkedHashMap<String, Object>>() {
                        });
                item.put("payload", payload);
                out.add(item);
            }
            return out;
        }
    }

    private static Map<String, Object> loadAudit(String traceId, String action) throws Exception {
        try (SqlSession s = factory.openSession(true)) {
            D3AuditTrailService auditService = new D3AuditTrailService(
                    s.getMapper(D3AuditTrailMapper.class), OM);
            Map<String, Object> trace = auditService.trace(TENANT, traceId);
            long operationRows = asLong(trace.get("count"));
            List<Map<String, Object>> logs = new ArrayList<>();
            Object rawLogs = trace.get("auditLogs");
            if (rawLogs instanceof List<?> list) {
                for (Object item : list) {
                    if (item instanceof Map<?, ?>) {
                        logs.add(asMap(item));
                    }
                }
            }
            Map<String, Object> successDetail = null;
            long successRows = 0;
            for (Map<String, Object> log : logs) {
                Map<String, Object> detail = asMap(log.get("detail"));
                if ("SUCCESS".equals(detail.get("outcome"))) {
                    successDetail = detail;
                    successRows++;
                }
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("traceId", traceId);
            out.put("operationLogRows", operationRows);
            out.put("successAuditRows", successRows);
            out.put("successDetail", successDetail);
            Object feIdObj = successDetail == null ? null : successDetail.get("feAiAuditLogId");
            if (feIdObj instanceof Number number) {
                long feId = number.longValue();
                TRACKED_FE_IDS.add(feId);
                Map<String, Object> feRow = selectFeRow(feId);
                out.put("feAiAuditLogId", feId);
                out.put("feAiAuditLogRow", feRow);
                out.put("feAiAuditLogRows", feRow == null ? 0L : 1L);
            } else {
                out.put("feAiAuditLogId", null);
                out.put("feAiAuditLogRow", null);
                out.put("feAiAuditLogRows", 0L);
            }
            return out;
        }
    }

    private static Map<String, Object> selectFeRow(long id) throws Exception {
        String sql = "SELECT id, user_id, agent_id, run_id, tool_code, params_digest, result_digest, "
                + "success, duration_ms, ip, error_message, tenant_id, create_time "
                + "FROM fe_ai_audit_log WHERE id = ? AND tenant_id = ?";
        try (SqlSession s = factory.openSession(true);
             PreparedStatement ps = s.getConnection().prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.setString(2, TENANT);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                Map<String, Object> row = new LinkedHashMap<>();
                ResultSetMetaData meta = rs.getMetaData();
                for (int i = 1; i <= meta.getColumnCount(); i++) {
                    String column = meta.getColumnLabel(i).toLowerCase();
                    row.put(column, jsonSafeValue(rs.getObject(i)));
                }
                return row;
            }
        }
    }

    private static long asLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value == null) {
            return 0L;
        }
        return Long.parseLong(String.valueOf(value));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object value) {
        if (value instanceof Map<?, ?> raw) {
            Map<String, Object> out = new LinkedHashMap<>();
            raw.forEach((k, v) -> out.put(String.valueOf(k), v));
            return out;
        }
        return new LinkedHashMap<>();
    }

    private static Object jsonSafeValue(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Map<?, ?> raw) {
            Map<String, Object> out = new LinkedHashMap<>();
            raw.forEach((k, v) -> out.put(String.valueOf(k), jsonSafeValue(v)));
            return out;
        }
        if (value instanceof List<?> list) {
            List<Object> out = new ArrayList<>();
            for (Object item : list) {
                out.add(jsonSafeValue(item));
            }
            return out;
        }
        if (value instanceof Timestamp ts) {
            return ts.toLocalDateTime().toString();
        }
        if (value instanceof TemporalAccessor temporal) {
            return temporal.toString();
        }
        if (value instanceof byte[] bytes) {
            return Base64.getEncoder().encodeToString(bytes);
        }
        return value;
    }

    private static void writeParityReport(Map<String, Object> data) {
        String dir = System.getenv("D3_WF_REPORT_DIR");
        if (dir == null || dir.isBlank()) {
            return;
        }
        try {
            Path target = Paths.get(dir);
            Files.createDirectories(target);
            Path file = target.resolve("D3-01-04-parity.json");
            Map<String, Object> body = new LinkedHashMap<>();
            Map<String, Map<String, Object>> merged = new LinkedHashMap<>();
            List<Object> preservedDeviations = new ArrayList<>();
            if (Files.exists(file)) {
                try {
                    Map<String, Object> existing = OM.readValue(Files.readString(file, StandardCharsets.UTF_8),
                            new TypeReference<Map<String, Object>>() {});
                    body.putAll(existing);
                    if (existing.get("actions") instanceof List<?> list) {
                        for (Object o : list) {
                            if (o instanceof Map<?, ?> m && m.get("action") != null) {
                                @SuppressWarnings("unchecked")
                                Map<String, Object> em = (Map<String, Object>) m;
                                merged.put(String.valueOf(m.get("action")), em);
                            }
                        }
                    }
                    if (existing.get("deviations") instanceof List<?> list) {
                        preservedDeviations.addAll(list);
                    }
                } catch (Exception ignored) {
                    // 既有报告不可读时直接以本次结果覆盖
                }
            }
            if (data.get("actions") instanceof List<?> list) {
                for (Object o : list) {
                    if (o instanceof Map<?, ?> m && m.get("action") != null) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> em = (Map<String, Object>) m;
                        merged.put(String.valueOf(m.get("action")), em);
                    }
                }
            }
            body.put("test", "D3WorkflowParityRealDbTest#d30101SaveAndD30102StartClassicVsGatewayParity");
            body.put("recordedAt", LocalDateTime.now().toString());
            body.put("tenant", TENANT);
            for (Map.Entry<String, Object> entry : data.entrySet()) {
                if (!"actions".equals(entry.getKey()) && !"allParity".equals(entry.getKey())) {
                    body.put(entry.getKey(), entry.getValue());
                }
            }
            if (!data.containsKey("deviations") && !preservedDeviations.isEmpty()) {
                body.put("deviations", preservedDeviations);
            }
            body.put("actions", new ArrayList<>(merged.values()));
            boolean allParity = !merged.isEmpty();
            for (Map<String, Object> entry : merged.values()) {
                if (!Boolean.TRUE.equals(entry.get("parity"))) {
                    allParity = false;
                }
            }
            body.put("allParity", allParity);
            Files.writeString(file, OM.writerWithDefaultPrettyPrinter().writeValueAsString(jsonSafeValue(body)),
                    StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException("write parity report failed: " + e.getMessage(), e);
        }
    }

private static final class ChannelRun {
        String channel;
        String requestKey;
        String logicalKey;
        Map<String, Object> response;
        Map<String, Object> gatewayOut;
        Map<String, Object> businessRow;
        List<Map<String, Object>> outbox;
        Map<String, Object> audit;
    }
}
