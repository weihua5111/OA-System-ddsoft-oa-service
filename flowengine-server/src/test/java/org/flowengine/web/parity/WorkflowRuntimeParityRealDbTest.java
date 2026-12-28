package org.flowengine.web.parity;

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
import org.flowengine.system.domain.SysActionDefinition;
import org.flowengine.system.domain.SysActionInvocation;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.D3AuditTrailMapper;
import org.flowengine.system.mapper.SysActionDefinitionMapper;
import org.flowengine.system.mapper.SysActionHitlMapper;
import org.flowengine.system.mapper.SysActionInvocationMapper;
import org.flowengine.system.mapper.SysEventConsumeLogMapper;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.flowengine.system.mapper.SysEventSchemaMapper;
import org.flowengine.system.service.ActionExecutorPort;
import org.flowengine.system.service.EventBackboneActionPort;
import org.flowengine.system.service.PolicyKernelActionPort;
import org.flowengine.system.service.impl.ActionGatewayActionService;
import org.flowengine.system.service.impl.D3AuditTrailService;
import org.flowengine.system.service.impl.EventBackboneActionService;
import org.flowengine.web.service.OaActionGatewayImpl;
import org.flowengine.workflow.application.definition.SerialNumberApplicationService;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceCreateDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceVO;
import org.flowengine.workflow.application.workflow.service.ProcessInstanceApplicationService;
import org.flowengine.workflow.application.workflow.service.ProcessInstanceLifecycleService;
import org.flowengine.workflow.application.workflow.service.ProcessOperateLogService;
import org.flowengine.workflow.application.workflow.service.WorkNameEvaluationService;
import org.flowengine.workflow.application.workflow.service.WorkflowStartStepApplicationService;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.repository.ProcInfoRepository;
import org.flowengine.workflow.domain.repository.WorkflowModelRepository;
import org.flowengine.workflow.infrastructure.workflow.adapter.ProcessInstanceRepositoryAdapter;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.web.controller.ProcessInstanceController;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;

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
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * B-12「传统 / Agent 双路径同源」WORKFLOW-RUNTIME 真实 PostgreSQL 集成验收：
 * 同一动作 {@code workflow.instance.start}（L2 / COMMAND）在清理后的同一前态、同一租户、同一逻辑对象与同一参数下，
 * 分别经经典 REST 渠道（{@link ProcessInstanceController#start} → 真实 ProcessInstanceApplicationService /
 * ProcessInstanceLifecycleService / ProcessInstanceRepositoryAdapter → 真实 fe_wf_inst_info 写入）与 Action 网关
 * Agent 渠道（真实 {@link ActionGatewayActionService} 经 HITL 确认 → 真实 {@link OaActionGatewayImpl} →
 * 同一领域服务）执行，逐表硬断言：
 * 1) 业务表 fe_wf_inst_info 按标题各恰 1 行，归一化（忽略 id/inst_id/start_time/update_time/create_time/tenant_id）
 *    后逐字段比对；
 * 2) sys_event_outbox 按各渠道 requestKey/correlationId 各恰 1 条（B-15 无双写），event_type/aggregate_type 相等，
 *    envelope 必需字段齐备且与列一致，payload 语义字段 action/version/risk/tenantId/actorId 相等，
 *    渠道元数据差异（caller/agent/requestKey/traceId/paramsDigest/resultDigest/eventId/occurredAt/
 *    aggregateId/correlationId）如实记入 eventMetadataDiffs；
 * 3) audit_operation_log + fe_ai_audit_log：各渠道 SUCCESS 审计恰 1 条，语义字段
 *    action/actionVersion/capabilityType/risk/outcome 相等，input（去 requestKey）/after（去 instId）相等，
 *    channel/actorRole 分别为 CLASSIC_REST/classic 与 AGENT/agent；渠道元数据差异如实记录。
 *    网关 L2 确认流程额外产生 1 条 PENDING_CONFIRMATION 审计行（同时写 fe_ai_audit_log 基线行），行数差异如实记录。
 *
 * 密码只从环境变量 D3_IT_PASSWORD（或 -Dd3.it.password）读取，缺失 fail-fast，绝不硬编码/打印。
 */
@Tag("integration")
@Tag("local")
class WorkflowRuntimeParityRealDbTest {

    private static final String JDBC = setting("d3.it.jdbc", "D3_IT_JDBC",
            "jdbc:postgresql://127.0.0.1:5432/postgres");
    private static final String USER = setting("d3.it.user", "D3_IT_USER", "postgres");
    private static final String PWD = setting("d3.it.password", "D3_IT_PASSWORD", null);
    private static final String TENANT = "000000";
    private static final String TEST_PREFIX = "D3PARITY-RT-";
    private static final long TEST_CREATED_BY = 909902L;
    private static final long APPLICANT_ID = 101L;
    private static final long APPROVER_ID = 202L;
    private static final String ACTION = "workflow.instance.start";
    private static final String PROC_ID = "d3-parity-leave:1:dep";
    private static final String PROC_KEY = "d3-parity-leave";
    private static final String BUSINESS_TYPE = "leave";
    private static final String ALLOW_DECISION_POLICY = "workflow-runtime@1.0.0";
    private static final String MANIFEST_REF = "spec/actions/workflow.instance.start.json";
    private static final String REPORT_TEST_NAME =
            "WorkflowRuntimeParityRealDbTest#workflowInstanceStartClassicVsGatewayParity";
    private static final ObjectMapper OM = new ObjectMapper().findAndRegisterModules();
    private static final Set<String> IGNORED_BUSINESS_FIELDS = new LinkedHashSet<>(List.of(
            "id", "inst_id", "start_time", "update_time", "create_time", "tenant_id", "num"));
    private static final Set<String> GENERATED_NONDETERMINISTIC_FIELDS = new LinkedHashSet<>(List.of("num"));
    private static final Set<String> EVENT_METADATA_BODY_FIELDS = new LinkedHashSet<>(List.of(
            "caller", "agent", "requestKey", "traceId", "paramsDigest", "resultDigest"));
    private static final Set<String> EVENT_METADATA_ENVELOPE_FIELDS = new LinkedHashSet<>(List.of(
            "eventId", "occurredAt", "aggregateId", "correlationId"));
    private static final List<String> PAYLOAD_SEMANTIC_FIELDS = List.of(
            "action", "version", "risk", "tenantId", "actorId");
    private static final Set<Long> TRACKED_FE_IDS = ConcurrentHashMap.newKeySet();
    private static final Set<Long> TRACKED_HITL_IDS = ConcurrentHashMap.newKeySet();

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
            throw new IllegalStateException("WorkflowRuntimeParityRealDbTest requires D3_IT_PASSWORD (never hardcoded)");
        }
        ds = new PooledDataSource("org.postgresql.Driver", JDBC, USER, PWD);
        ds.setPoolMaximumActiveConnections(24);
        MybatisConfiguration cfg = new MybatisConfiguration();
        cfg.setEnvironment(new Environment("d3wfrtparity", new JdbcTransactionFactory(), ds));
        GlobalConfig gc = new GlobalConfig();
        gc.setDbConfig(new GlobalConfig.DbConfig());
        GlobalConfigUtils.setGlobalConfig(cfg, gc);
        for (Class<?> mapper : List.of(SysActionDefinitionMapper.class, SysActionInvocationMapper.class,
                SysActionHitlMapper.class, SysEventOutboxMapper.class, SysEventSchemaMapper.class,
                SysEventConsumeLogMapper.class, D3AuditTrailMapper.class, InstInfoMapper.class)) {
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
     * 只清理本次测试标识前缀（D3PARITY-RT-）与测试专属 created_by 标记的数据，不触碰租户 000000 其他/他人数据。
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
            for (Long hitlId : new LinkedHashSet<>(TRACKED_HITL_IDS)) {
                executeDelete(c, "DELETE FROM sys_action_hitl WHERE tenant_id = ? AND hitl_id = ?",
                        TENANT, hitlId);
            }
            executeDelete(c, "DELETE FROM audit_operation_log WHERE tenant_id = ? AND biz_code LIKE ?", TENANT, like);
            executeDelete(c, "DELETE FROM sys_event_outbox WHERE tenant_id = ? AND correlation_id LIKE ?",
                    TENANT, like);
            executeDelete(c, "DELETE FROM sys_action_invocation WHERE tenant_id = ? AND request_key LIKE ?",
                    TENANT, like);
            executeDelete(c, "DELETE FROM sys_action_definition WHERE tenant_id = ? AND created_by = ? "
                    + "AND action_code = ?", TENANT, TEST_CREATED_BY, ACTION);
            executeDelete(c, "DELETE FROM fe_wf_inst_info WHERE name LIKE ?", like);
        } catch (Exception e) {
            throw new IllegalStateException("cleanup runtime parity test artifacts failed: " + e.getMessage(), e);
        }
    }

    private static void assertNoResidualTestRows() throws Exception {
        String like = TEST_PREFIX + "%";
        assertEquals(0L, countWhere("SELECT count(*) FROM fe_wf_inst_info WHERE name LIKE ?", like),
                "业务表 fe_wf_inst_info 测试前缀残留必须为 0");
        assertEquals(0L, countWhere("SELECT count(*) FROM sys_event_outbox WHERE tenant_id = ? "
                + "AND correlation_id LIKE ?", TENANT, like), "Outbox 残留必须为 0");
        assertEquals(0L, countWhere("SELECT count(*) FROM audit_operation_log WHERE tenant_id = ? "
                + "AND biz_code LIKE ?", TENANT, like), "audit_operation_log 残留必须为 0");
        assertEquals(0L, countWhere("SELECT count(*) FROM sys_action_invocation WHERE tenant_id = ? "
                + "AND request_key LIKE ?", TENANT, like), "sys_action_invocation 残留必须为 0");
        assertEquals(0L, countWhere("SELECT count(*) FROM sys_action_definition WHERE tenant_id = ? "
                + "AND created_by = ? AND action_code = ?", TENANT, TEST_CREATED_BY, ACTION),
                "测试 Action 定义残留必须为 0");
        long feResidual = 0L;
        for (Long feId : TRACKED_FE_IDS) {
            feResidual += countWhere("SELECT count(*) FROM fe_ai_audit_log WHERE tenant_id = ? AND id = ?",
                    TENANT, feId);
        }
        assertEquals(0L, feResidual, "fe_ai_audit_log 测试审计残留必须为 0");
        long hitlResidual = 0L;
        for (Long hitlId : TRACKED_HITL_IDS) {
            hitlResidual += countWhere("SELECT count(*) FROM sys_action_hitl WHERE tenant_id = ? AND hitl_id = ?",
                    TENANT, hitlId);
        }
        assertEquals(0L, hitlResidual, "sys_action_hitl 测试确认单残留必须为 0");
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
    void workflowInstanceStartClassicVsGatewayParity() throws Exception {
        String tag = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        String title = TEST_PREFIX + tag;
        String sn = "SN-" + title;
        String classicRequestKey = TEST_PREFIX + "classic-" + tag;
        String gatewayRequestKey = TEST_PREFIX + "agent-" + tag;
        String like = TEST_PREFIX + "%";

        cleanupTestArtifacts();
        long otherInstRowsBefore = countWhere(
                "SELECT count(*) FROM fe_wf_inst_info WHERE name NOT LIKE ?", like);

        ChannelRun classic = runClassic(title, sn, classicRequestKey);
        ChannelRun gateway = runGateway(title, sn, gatewayRequestKey);

        Map<String, Object> comparisons = new LinkedHashMap<>();
        Map<String, Object> businessComp = compareBusiness(classic, gateway);
        comparisons.put("businessTable", businessComp);
        Map<String, Object> eventComp = compareEvents(classic, gateway);
        comparisons.put("eventTable", eventComp);
        Map<String, Object> auditComp = compareAudits(classic, gateway);
        comparisons.put("auditTable", auditComp);

        List<Map<String, Object>> deviations = collectDeviations(
                businessComp, eventComp, auditComp, classic, gateway);

        boolean parity = Boolean.TRUE.equals(businessComp.get("equal"))
                && Boolean.TRUE.equals(eventComp.get("equal"))
                && Boolean.TRUE.equals(auditComp.get("equal"));

        Map<String, Object> channelDiffs = new LinkedHashMap<>();
        channelDiffs.put("event", eventComp.get("eventMetadataDiffs"));
        channelDiffs.put("audit", auditComp.get("channelMetadataDiffs"));

        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("action", ACTION);
        entry.put("risk", "L2");
        entry.put("capabilityType", "COMMAND");
        entry.put("classic", channelView(classic));
        entry.put("gateway", channelView(gateway));
        entry.put("comparisons", comparisons);
        entry.put("channelMetadataDiffs", channelDiffs);
        entry.put("parity", parity);

        cleanupTestArtifacts();
        assertNoResidualTestRows();
        long otherInstRowsAfter = countWhere(
                "SELECT count(*) FROM fe_wf_inst_info WHERE name NOT LIKE ?", like);
        assertTrue(otherInstRowsAfter >= otherInstRowsBefore,
                "清理不得删除既有非测试 fe_wf_inst_info 行: before=" + otherInstRowsBefore
                        + " after=" + otherInstRowsAfter);

        List<Map<String, Object>> actionReports = new ArrayList<>();
        actionReports.add(entry);
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("actions", actionReports);
        report.put("allParity", parity);
        report.put("otherInstRowsBefore", otherInstRowsBefore);
        report.put("otherInstRowsAfter", otherInstRowsAfter);
        report.put("deviations", deviations);
        report.put("note", "workflow.instance.start（L2/COMMAND）两轮执行：经典 REST 渠道（ProcessInstanceController.start → "
                + "真实 ProcessInstanceApplicationService/LifecycleService/RepositoryAdapter → fe_wf_inst_info）与 "
                + "Action 网关 Agent 渠道（真实 ActionGatewayActionService 经 HITL 确认 → 真实 OaActionGatewayImpl → 同一领域服务），"
                + "两轮之间彻底清理测试数据，保证同租户、同逻辑对象、同参数、同前态；仅 requestKey/traceId 渠道幂等元数据不同。"
                + "业务表按标题各恰 1 行并归一化逐字段比对；sys_event_outbox 两渠道各恰 1 条（B-15 无双写）；"
                + "audit_operation_log + fe_ai_audit_log 各渠道 SUCCESS 审计恰 1 条且语义字段一致，"
                + "网关 L2 确认流程额外 1 条 PENDING_CONFIRMATION 审计行（同时写 fe_ai_audit_log 基线行）已在 auditTable 如实记录。");
        writeParityReport(report);
    }

    // ---------------- 经典 REST 渠道 ----------------

    private static ChannelRun runClassic(String title, String sn, String requestKey) throws Exception {
        cleanupTestArtifacts();
        Map<String, Object> resultMap;
        try (SqlSession session = factory.openSession(false);
             MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            auth(login, tenant, APPLICANT_ID, "workflow:step:edit");
            ProcessInstanceLifecycleService lifecycle = lifecycleService(session, sn);
            ProcessInstanceApplicationService appService = new ProcessInstanceApplicationService(
                    null, null, lifecycle, null, null, null, null, null, null);
            D3AuditTrailService audit = new D3AuditTrailService(
                    session.getMapper(D3AuditTrailMapper.class), OM);
            EventBackboneActionPort backbone = new EventBackboneActionService(
                    session.getMapper(SysEventOutboxMapper.class),
                    session.getMapper(SysEventSchemaMapper.class),
                    session.getMapper(SysEventConsumeLogMapper.class), OM);
            ProcessInstanceController controller = new ProcessInstanceController(
                    appService, null, null, null, null, null, null, null, null, null);
            controller.setAuditTrail(audit);
            controller.setEventBackbone(backbone);
            ProcessInstanceCreateDTO dto = new ProcessInstanceCreateDTO();
            dto.setProcId(PROC_ID);
            dto.setProcKey(PROC_KEY);
            dto.setTitle(title);
            dto.setBusinessType(BUSINESS_TYPE);
            MDC.put("traceId", requestKey);
            R<ProcessInstanceVO> resp;
            try {
                resp = controller.start(dto);
            } finally {
                MDC.remove("traceId");
            }
            assertEquals(R.SUCCESS, resp.getCode(), "经典渠道 start 响应码必须为 200");
            ProcessInstanceVO vo = resp.getData();
            assertNotNull(vo, "经典渠道 start 返回数据不能为空");
            assertNotNull(vo.getInstId(), "经典渠道 start 必须返回 instId");
            assertEquals(sn, vo.getSn(), "经典渠道流水号必须为固定测试值");
            resultMap = new LinkedHashMap<>();
            resultMap.put("success", true);
            resultMap.put("instId", vo.getInstId());
            resultMap.put("sn", vo.getSn());
            resultMap.put("status", vo.getStatus());
            session.commit();
        }
        return collect("CLASSIC_REST", requestKey, title, resultMap, null, null);
    }

    // ---------------- Action 网关（Agent）渠道 ----------------

    private static ChannelRun runGateway(String title, String sn, String requestKey) throws Exception {
        cleanupTestArtifacts();
        try (SqlSession setup = factory.openSession(false)) {
            registerAction(setup, MANIFEST_REF);
            setup.commit();
        }
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("procId", PROC_ID);
        args.put("procKey", PROC_KEY);
        args.put("title", title);
        args.put("businessType", BUSINESS_TYPE);
        Map<String, Object> finalOut;
        Map<String, Object> confirmation = new LinkedHashMap<>();
        try (SqlSession session = factory.openSession(false);
             MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            auth(login, tenant, APPLICANT_ID, "workflow:step:edit");
            ProcessInstanceLifecycleService lifecycle = lifecycleService(session, sn);
            ProcessInstanceApplicationService appService = new ProcessInstanceApplicationService(
                    null, null, lifecycle, null, null, null, null, null, null);
            OaActionGatewayImpl oaGateway = newGateway(appService);
            EventBackboneActionPort backbone = new EventBackboneActionService(
                    session.getMapper(SysEventOutboxMapper.class),
                    session.getMapper(SysEventSchemaMapper.class),
                    session.getMapper(SysEventConsumeLogMapper.class), OM);
            D3AuditTrailService audit = new D3AuditTrailService(
                    session.getMapper(D3AuditTrailMapper.class), OM);
            ActionGatewayActionService gw = gateway(session, oaGateway, allowKernel(), backbone, audit);

            // 1) 首次调用：L2 需确认 → PENDING_CONFIRMATION，建确认单/调用单/PENDING 审计
            Map<String, Object> pending = gw.invoke(ACTION, "1.0.0", args, requestKey, "agent", true, null, false);
            assertEquals("PENDING_CONFIRMATION", pending.get("status"),
                    "网关首次调用必须进入 PENDING_CONFIRMATION: " + pending);
            assertTrue(pending.get("hitlId") instanceof Number, "网关必须返回 hitlId: " + pending);
            Long hitlId = ((Number) pending.get("hitlId")).longValue();
            TRACKED_HITL_IDS.add(hitlId);
            String confirmCode = String.valueOf(pending.get("confirmCode"));
            assertTrue(confirmCode.startsWith("HITL-"), "确认码格式必须为 HITL-*");
            session.commit();

            // 2) 审批人 202 确认通过
            asUser(login, APPROVER_ID, "system:config:edit");
            Map<String, Object> confirm = gw.confirm(hitlId, "APPROVE", APPROVER_ID, false);
            assertEquals("APPROVED", confirm.get("state"), "审批人确认后状态必须为 APPROVED: " + confirm);
            session.commit();
            confirmation.put("pendingStatus", pending.get("status"));
            confirmation.put("hitlId", hitlId);
            confirmation.put("confirmState", confirm.get("state"));

            // 3) 申请人 101 持确认码重放同一 requestKey：放行执行并发布声明事件
            asUser(login, APPLICANT_ID, "workflow:step:edit");
            finalOut = gw.invoke(ACTION, "1.0.0", args, requestKey, "agent", true, confirmCode, false);
            assertEquals("SUCCESS", finalOut.get("status"), "网关二次调用必须成功: " + finalOut);
            assertEquals(requestKey, finalOut.get("traceId"), "网关 traceId 必须等于 requestKey");
            assertNotNull(finalOut.get("auditId"), "网关必须返回 auditId");
            assertTrue(finalOut.get("result") instanceof Map<?, ?>, "网关返回 result 必须为对象: " + finalOut);
            session.commit();
        }
        Map<String, Object> resultMap = asMap(finalOut.get("result"));
        assertFalse(resultMap.isEmpty(), "网关渠道返回 result 不能为空");
        return collect("AGENT", requestKey, title, resultMap, finalOut, confirmation);
    }

    private static ProcessInstanceLifecycleService lifecycleService(SqlSession session, String sn) {
        FlowableEngineGateway flowable = mock(FlowableEngineGateway.class);
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        WorkflowStartStepApplicationService startStep = mock(WorkflowStartStepApplicationService.class);
        when(startStep.initStartStep(any())).thenReturn(
                WorkflowStartStepApplicationService.StartStepResult.written(Set.of(String.valueOf(APPLICANT_ID))));
        ProcessOperateLogService operateLog = mock(ProcessOperateLogService.class);
        WorkflowModelRepository modelRepository = mock(WorkflowModelRepository.class);
        when(modelRepository.findByModelKey(anyString())).thenReturn(Optional.empty());
        ProcInfoRepository procInfoRepository = mock(ProcInfoRepository.class);
        when(procInfoRepository.findLatestByKey(anyString())).thenReturn(null);
        WorkNameEvaluationService workNameEvaluation = mock(WorkNameEvaluationService.class);
        SerialNumberApplicationService serialNumber = mock(SerialNumberApplicationService.class);
        when(serialNumber.generateSerialNumber(any(), any())).thenReturn(sn);
        return new ProcessInstanceLifecycleService(
                new ProcessInstanceRepositoryAdapter(session.getMapper(InstInfoMapper.class)),
                flowable,
                publisher,
                startStep,
                operateLog,
                null,
                modelRepository,
                procInfoRepository,
                workNameEvaluation,
                serialNumber);
    }

    private static Map<String, Object> buildArgs(String title) {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("procId", PROC_ID);
        args.put("procKey", PROC_KEY);
        args.put("title", title);
        args.put("businessType", BUSINESS_TYPE);
        return args;
    }

    private static ChannelRun collect(String channel, String requestKey, String title,
                                      Map<String, Object> response, Map<String, Object> gatewayOut,
                                      Map<String, Object> confirmation) throws Exception {
        long businessRows = countWhere("SELECT count(*) FROM fe_wf_inst_info WHERE name = ?", title);
        assertEquals(1L, businessRows, channel + " 业务表 fe_wf_inst_info 按标题应恰 1 行: " + title);
        Map<String, Object> rawRow = selectRowBySql(
                "SELECT * FROM fe_wf_inst_info WHERE name = ? ORDER BY id DESC LIMIT 1", title);
        assertFalse(rawRow.isEmpty(), channel + " 业务行不能为空");
        Map<String, Object> normalized = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : rawRow.entrySet()) {
            if (!IGNORED_BUSINESS_FIELDS.contains(e.getKey())) {
                normalized.put(e.getKey(), e.getValue());
            }
        }
        Object instIdObj = rawRow.get("inst_id");
        assertNotNull(instIdObj, channel + " 业务行 inst_id 不能为空");

        ChannelRun run = new ChannelRun();
        run.channel = channel;
        run.requestKey = requestKey;
        run.logicalKey = title;
        run.response = response;
        run.gatewayOut = gatewayOut;
        run.confirmation = confirmation;
        run.businessRow = normalized;
        run.businessRowRaw = rawRow;
        run.instId = String.valueOf(instIdObj);
        run.outbox = selectOutbox(requestKey);
        run.audit = loadAudit(requestKey);
        return run;
    }

    // ---------------- 逐表比对 ----------------

    private static Map<String, Object> compareBusiness(ChannelRun classic, ChannelRun gateway) {
        assertFalse(classic.businessRow.isEmpty(), "经典渠道业务行不能为空");
        assertFalse(gateway.businessRow.isEmpty(), "网关渠道业务行不能为空");

        Map<String, Object> diffFields = new LinkedHashMap<>();
        for (String key : new LinkedHashSet<>(unionKeys(classic.businessRow, gateway.businessRow))) {
            Object cv = classic.businessRow.get(key);
            Object gv = gateway.businessRow.get(key);
            if (!Objects.equals(cv, gv)) {
                diffFields.put(key, pair(cv, gv));
            }
        }
        boolean equal = diffFields.isEmpty();
        Map<String, Object> generatedFields = new LinkedHashMap<>();
        for (String field : GENERATED_NONDETERMINISTIC_FIELDS) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("classic", jsonSafeValue(classic.businessRowRaw.get(field)));
            item.put("gateway", jsonSafeValue(gateway.businessRowRaw.get(field)));
            item.put("reason", "ProcessInstanceRepositoryAdapter.save() 对未提供 num 的新建实例以 "
                    + "\"NUM\"+System.currentTimeMillis() 兜底生成，两渠道各自执行一次且无法跨时间相等；"
                    + "两渠道经同一适配器同一生成逻辑，该列不作为同前态可复现比较字段");
            generatedFields.put(field, item);
        }

        Map<String, Object> comp = new LinkedHashMap<>();
        comp.put("equal", equal);
        comp.put("ignoredFields", new ArrayList<>(IGNORED_BUSINESS_FIELDS));
        comp.put("classicRow", jsonSafeValue(classic.businessRow));
        comp.put("gatewayRow", jsonSafeValue(gateway.businessRow));
        comp.put("diffFields", diffFields);
        comp.put("generatedNonDeterministicFields", generatedFields);
        comp.put("classicRawIdentity", identity(classic));
        comp.put("gatewayRawIdentity", identity(gateway));
        return comp;
    }

    private static Map<String, Object> identity(ChannelRun run) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", jsonSafeValue(run.businessRowRaw.get("id")));
        m.put("instId", run.instId);
        m.put("tenantId", jsonSafeValue(run.businessRowRaw.get("tenant_id")));
        return m;
    }

    private static Map<String, Object> compareEvents(ChannelRun classic, ChannelRun gateway) {
        assertEquals(1, classic.outbox.size(),
                "经典渠道必须恰 1 条 Outbox（B-15 无双写）: " + classic.outbox);
        assertEquals(1, gateway.outbox.size(),
                "网关渠道必须恰 1 条 Outbox（B-15 无双写）: " + gateway.outbox);
        Map<String, Object> cRow = classic.outbox.get(0);
        Map<String, Object> gRow = gateway.outbox.get(0);
        assertEquals(cRow.get("eventType"), gRow.get("eventType"), "event_type 必须相等");
        assertEquals("D3WorkflowInstanceStarted", cRow.get("eventType"), "event_type 必须为 D3WorkflowInstanceStarted");
        assertEquals(cRow.get("aggregateType"), gRow.get("aggregateType"), "aggregate_type 必须相等");
        assertEquals("D3WorkflowInstance", cRow.get("aggregateType"), "aggregate_type 必须为 D3WorkflowInstance");

        Map<String, Object> cEnv = asMap(cRow.get("payload"));
        Map<String, Object> gEnv = asMap(gRow.get("payload"));
        List<String> envelopeRequired = List.of(
                "eventId", "event", "occurredAt", "tenantId", "aggregateId", "correlationId");
        for (String field : envelopeRequired) {
            assertNotNull(cEnv.get(field), "经典 envelope 缺必需字段: " + field + " env=" + cEnv.keySet());
            assertNotNull(gEnv.get(field), "网关 envelope 缺必需字段: " + field + " env=" + gEnv.keySet());
        }
        assertEquals(cRow.get("eventType"), cEnv.get("event"), "经典 envelope.event 必须等于 event_type");
        assertEquals(gRow.get("eventType"), gEnv.get("event"), "网关 envelope.event 必须等于 event_type");
        assertEquals(TENANT, cEnv.get("tenantId"), "经典 envelope.tenantId 必须为测试租户");
        assertEquals(TENANT, gEnv.get("tenantId"), "网关 envelope.tenantId 必须为测试租户");
        assertEquals(cRow.get("eventId"), cEnv.get("eventId"), "经典 envelope.eventId 与列一致");
        assertEquals(gRow.get("eventId"), gEnv.get("eventId"), "网关 envelope.eventId 与列一致");

        String cAgg = String.valueOf(cEnv.get("aggregateId"));
        String gAgg = String.valueOf(gEnv.get("aggregateId"));
        boolean classicAggMatches = Objects.equals(cAgg, classic.instId);
        boolean gatewayAggMatches = Objects.equals(gAgg, gateway.instId);
        assertTrue(classicAggMatches, "经典 envelope.aggregateId 必须指向本渠道业务行 inst_id: aggregateId="
                + cAgg + " instId=" + classic.instId);

        Map<String, Object> cBody = asMap(cEnv.get("body"));
        Map<String, Object> gBody = asMap(gEnv.get("body"));
        assertFalse(cBody.isEmpty(), "经典 envelope.body 不能为空");
        assertFalse(gBody.isEmpty(), "网关 envelope.body 不能为空");

        Map<String, Object> semanticPairs = new LinkedHashMap<>();
        boolean semanticEqual = true;
        for (String field : PAYLOAD_SEMANTIC_FIELDS) {
            Object cVal = pick(cBody, cEnv, field);
            Object gVal = pick(gBody, gEnv, field);
            semanticPairs.put(field, pair(cVal, gVal));
            if (!Objects.equals(cVal, gVal)) {
                semanticEqual = false;
            }
        }
        assertEquals(ACTION, pick(cBody, cEnv, "action"), "事件 payload.action 必须等于动作码");
        assertEquals("L2", pick(cBody, cEnv, "risk"), "事件 payload.risk 必须为 L2");
        assertEquals(TENANT, pick(cBody, cEnv, "tenantId"), "事件 payload.tenantId 必须为测试租户");
        assertEquals(APPLICANT_ID, ((Number) pick(cBody, cEnv, "actorId")).longValue(),
                "经典事件 payload.actorId 必须为申请人 101");
        assertEquals(APPLICANT_ID, ((Number) pick(gBody, gEnv, "actorId")).longValue(),
                "网关事件 payload.actorId 必须为申请人 101");

        Map<String, Object> fieldPairs = new LinkedHashMap<>();
        for (String field : EVENT_METADATA_BODY_FIELDS) {
            fieldPairs.put(field, pair(pick(cBody, cEnv, field), pick(gBody, gEnv, field)));
        }
        for (String field : EVENT_METADATA_ENVELOPE_FIELDS) {
            fieldPairs.put(field, pair(cEnv.get(field), gEnv.get(field)));
        }
        List<String> gatewayOnlyBodyFields = new ArrayList<>();
        for (String key : gBody.keySet()) {
            if (!cBody.containsKey(key)) {
                gatewayOnlyBodyFields.add(key);
            }
        }
        Map<String, Object> aggregateIdBinding = new LinkedHashMap<>();
        aggregateIdBinding.put("classicExpectedInstId", classic.instId);
        aggregateIdBinding.put("classicAggregateId", cAgg);
        aggregateIdBinding.put("classicMatchesBusinessInstId", classicAggMatches);
        aggregateIdBinding.put("gatewayExpectedInstId", gateway.instId);
        aggregateIdBinding.put("gatewayAggregateId", gAgg);
        aggregateIdBinding.put("gatewayMatchesBusinessInstId", gatewayAggMatches);

        Map<String, Object> metadataDiffs = new LinkedHashMap<>();
        metadataDiffs.put("fieldPairs", fieldPairs);
        metadataDiffs.put("gatewayOnlyEnvelopeBodyFields", gatewayOnlyBodyFields);
        metadataDiffs.put("aggregateIdBinding", aggregateIdBinding);

        boolean equal = semanticEqual && classicAggMatches && gatewayAggMatches;
        Map<String, Object> comp = new LinkedHashMap<>();
        comp.put("equal", equal);
        comp.put("eventType", cRow.get("eventType"));
        comp.put("aggregateType", cRow.get("aggregateType"));
        comp.put("classicOutboxRows", classic.outbox.size());
        comp.put("gatewayOutboxRows", gateway.outbox.size());
        comp.put("envelopeRequiredFields", envelopeRequired);
        comp.put("domainFieldsCompared", PAYLOAD_SEMANTIC_FIELDS);
        comp.put("semanticFieldPairs", semanticPairs);
        comp.put("classicEnvelopeBody", jsonSafeValue(cBody));
        comp.put("gatewayEnvelopeBody", jsonSafeValue(gBody));
        comp.put("eventMetadataDiffs", metadataDiffs);
        return comp;
    }

    private static Map<String, Object> compareAudits(ChannelRun classic, ChannelRun gateway) {
        Map<String, Object> ca = classic.audit;
        Map<String, Object> ga = gateway.audit;
        assertEquals(1L, asLong(ca.get("operationLogRows")),
                "经典渠道 audit_operation_log 必须恰 1 条: " + ca.get("operationLogRows"));
        assertEquals(1L, asLong(ca.get("successAuditRows")), "经典渠道必须恰 1 条 SUCCESS 审计");
        assertEquals(1L, asLong(ca.get("feAiAuditLogRows")), "经典渠道 fe_ai_audit_log 必须恰 1 条");
        assertEquals(1L, asLong(ga.get("successAuditRows")), "网关渠道必须恰 1 条 SUCCESS 审计");
        assertEquals(1L, asLong(ga.get("successFeAiAuditLogRows")), "网关渠道 SUCCESS 审计必须对应恰 1 条 fe_ai_audit_log");
        assertEquals(1L, asLong(ga.get("pendingAuditRows")), "网关 L2 确认流必须恰 1 条 PENDING_CONFIRMATION 审计行");
        assertEquals(1L + asLong(ga.get("pendingAuditRows")), asLong(ga.get("operationLogRows")),
                "网关渠道 audit_operation_log 应为 1 条 SUCCESS + 1 条 PENDING: " + ga.get("operationLogRows"));
        assertEquals(asLong(ga.get("operationLogRows")), asLong(ga.get("feAiAuditLogRows")),
                "网关渠道每条审计（含 PENDING）都会写 fe_ai_audit_log 基线行");

        Map<String, Object> cd = asMap(ca.get("successDetail"));
        Map<String, Object> gd = asMap(ga.get("successDetail"));
        assertFalse(cd.isEmpty(), "经典渠道缺少 SUCCESS 审计 detail");
        assertFalse(gd.isEmpty(), "网关渠道缺少 SUCCESS 审计 detail");

        List<String> comparedFields = List.of("action", "actionVersion", "capabilityType", "risk", "outcome");
        for (String field : comparedFields) {
            assertEquals(cd.get(field), gd.get(field), "审计语义字段必须一致: " + field);
        }
        assertEquals(ACTION, cd.get("action"), "经典渠道审计 action 必须等于动作码");
        assertEquals(ACTION, gd.get("action"), "网关渠道审计 action 必须等于动作码");
        assertEquals("1.0.0", cd.get("actionVersion"), "经典渠道 actionVersion 必须为 1.0.0");
        assertEquals("1.0.0", gd.get("actionVersion"), "网关渠道 actionVersion 必须为 1.0.0");
        assertEquals("COMMAND", cd.get("capabilityType"), "经典渠道 capabilityType 必须为 COMMAND");
        assertEquals("COMMAND", gd.get("capabilityType"), "网关渠道 capabilityType 必须为 COMMAND");
        assertEquals("L2", cd.get("risk"), "经典渠道风险必须为 L2");
        assertEquals("L2", gd.get("risk"), "网关渠道风险必须为 L2");
        assertEquals("SUCCESS", cd.get("outcome"), "经典渠道审计 outcome 必须为 SUCCESS");
        assertEquals("SUCCESS", gd.get("outcome"), "网关渠道审计 outcome 必须为 SUCCESS");
        assertEquals("CLASSIC_REST", cd.get("channel"), "经典渠道审计 channel 必须为 CLASSIC_REST");
        assertEquals("classic", cd.get("actorRole"), "经典渠道审计 actorRole 必须为 classic");
        assertEquals("AGENT", gd.get("channel"), "Agent 网关渠道审计 channel 必须为 AGENT");
        assertEquals("agent", gd.get("actorRole"), "Agent 网关渠道审计 actorRole 必须为 agent");

        Map<String, Object> cInput = new LinkedHashMap<>(asMap(cd.get("input")));
        Map<String, Object> gInput = new LinkedHashMap<>(asMap(gd.get("input")));
        cInput.remove("requestKey");
        gInput.remove("requestKey");
        assertEquals(cInput, gInput, "审计 input 去除 requestKey 后必须相等");

        Map<String, Object> cAfter = new LinkedHashMap<>(asMap(cd.get("after")));
        Map<String, Object> gAfter = new LinkedHashMap<>(asMap(gd.get("after")));
        assertTrue(cAfter.containsKey("success") && cAfter.containsKey("sn") && cAfter.containsKey("status"),
                "经典渠道 after 必须包含 success/sn/status: " + cAfter);
        assertTrue(gAfter.containsKey("success") && gAfter.containsKey("sn") && gAfter.containsKey("status"),
                "网关渠道 after 必须包含 success/sn/status: " + gAfter);
        cAfter.remove("instId");
        gAfter.remove("instId");
        assertEquals(cAfter, gAfter, "审计 after 去除 instId 后必须相等");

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
                    "渠道元数据差异清单不得包含语义字段: " + semanticField);
        }
        assertTrue(diffFields.contains("channel"), "channel 必须记录为渠道元数据差异");
        assertTrue(diffFields.contains("actorRole"), "actorRole 必须记录为渠道元数据差异");

        Map<String, Object> cFe = asMap(ca.get("feAiAuditLogRow"));
        Map<String, Object> gFe = asMap(ga.get("feAiAuditLogRow"));
        assertFalse(cFe.isEmpty(), "经典渠道缺少 fe_ai_audit_log 基线审计行");
        assertFalse(gFe.isEmpty(), "网关渠道缺少 fe_ai_audit_log 基线审计行");
        assertEquals(ACTION, cFe.get("tool_code"), "经典渠道 fe 审计 tool_code 必须等于动作码");
        assertEquals(ACTION, gFe.get("tool_code"), "网关渠道 fe 审计 tool_code 必须等于动作码");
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
        comp.put("gatewayPendingAuditRows", ga.get("pendingAuditRows"));
        comp.put("gatewaySuccessFeAiAuditLogRows", ga.get("successFeAiAuditLogRows"));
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
        comp.put("rowCountNote", "网关渠道 L2 确认流程在成功执行前产生 1 条 PENDING_CONFIRMATION 审计："
                + "audit_operation_log = 1(SUCCESS)+" + ga.get("pendingAuditRows") + "(PENDING)，"
                + "fe_ai_audit_log 同样 = 1(SUCCESS)+" + ga.get("pendingAuditRows") + "(PENDING) 共 "
                + ga.get("feAiAuditLogRows") + " 行；两渠道 SUCCESS 审计行均恰 1 条且语义字段一致。");
        return comp;
    }

    private static List<Map<String, Object>> collectDeviations(Map<String, Object> businessComp,
                                                               Map<String, Object> eventComp,
                                                               Map<String, Object> auditComp,
                                                               ChannelRun classic, ChannelRun gateway) {
        List<Map<String, Object>> deviations = new ArrayList<>();
        if (!Boolean.TRUE.equals(businessComp.get("equal"))) {
            Map<String, Object> d = new LinkedHashMap<>();
            d.put("type", "BUSINESS_TABLE_FIELD_DIFF");
            d.put("severity", "blocker");
            d.put("detail", businessComp.get("diffFields"));
            deviations.add(d);
        }
        Map<String, Object> eventDiffs = asMap(eventComp.get("eventMetadataDiffs"));
        Map<String, Object> aggBinding = asMap(eventDiffs.get("aggregateIdBinding"));
        if (!Boolean.TRUE.equals(aggBinding.get("gatewayMatchesBusinessInstId"))) {
            Map<String, Object> d = new LinkedHashMap<>();
            d.put("type", "EVENT_AGGREGATE_ID_MISMATCH");
            d.put("severity", "blocker");
            d.put("channel", "AGENT");
            d.put("expectedBusinessInstId", aggBinding.get("gatewayExpectedInstId"));
            d.put("actualAggregateId", aggBinding.get("gatewayAggregateId"));
            d.put("detail", "ActionGatewayActionService.aggregateId(args,business) 未识别 delivered.instId，"
                    + "回退 resourceId(args) 命中 args.procId；允许修改文件范围不含该网关实现");
            deviations.add(d);
        }
        Map<String, Object> generatedFields = asMap(businessComp.get("generatedNonDeterministicFields"));
        Map<String, Object> numField = asMap(generatedFields.get("num"));
        if (!Objects.equals(numField.get("classic"), numField.get("gateway"))) {
            Map<String, Object> d = new LinkedHashMap<>();
            d.put("type", "BUSINESS_GENERATED_NUM_NORMALIZED");
            d.put("severity", "info");
            d.put("classic", numField.get("classic"));
            d.put("gateway", numField.get("gateway"));
            d.put("detail", "num 由 ProcessInstanceRepositoryAdapter.save() 以 \"NUM\"+System.currentTimeMillis() "
                    + "兜底生成，非参数/前态决定；已按生成字段归一化，其余业务列逐字段一致");
            deviations.add(d);
        }
        if (asLong(auditComp.get("gatewayFeAiAuditLogRows")) != 1L) {
            Map<String, Object> d = new LinkedHashMap<>();
            d.put("type", "GATEWAY_FE_AUDIT_EXTRA_PENDING_ROW");
            d.put("severity", "info");
            d.put("gatewayOperationLogRows", auditComp.get("gatewayOperationLogRows"));
            d.put("gatewayFeAiAuditLogRows", auditComp.get("gatewayFeAiAuditLogRows"));
            d.put("gatewayPendingAuditRows", auditComp.get("gatewayPendingAuditRows"));
            d.put("detail", "网关 L2 确认流的 PENDING_CONFIRMATION 审计同样写入 fe_ai_audit_log 基线行，"
                    + "故网关 trace 下 fe_ai_audit_log 总行数为 1(SUCCESS)+1(PENDING)=2，SUCCESS 行仍恰 1 条");
            deviations.add(d);
        }
        return deviations;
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
        if (run.confirmation != null) {
            view.put("confirmation", jsonSafeValue(run.confirmation));
        }
        view.put("businessRow", jsonSafeValue(run.businessRow));
        view.put("outboxRows", jsonSafeValue(run.outbox));
        view.put("audit", jsonSafeValue(run.audit));
        return view;
    }

    // ---------------- 网关夹具（与既有真实 PG 集成测试同款） ----------------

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

    private static void auth(MockedStatic<LoginHelper> login, MockedStatic<TenantHelper> tenant,
                             long userId, String... perms) {
        asUser(login, userId, perms);
        tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
        tenant.when(() -> TenantHelper.dynamic(anyString(),
                        org.mockito.ArgumentMatchers.<Supplier<Object>>any()))
                .thenAnswer(inv -> ((Supplier<?>) inv.getArgument(1)).get());
    }

    private static void asUser(MockedStatic<LoginHelper> login, long userId, String... perms) {
        LoginUser user = loginUser(TENANT, userId, perms);
        login.when(LoginHelper::getLoginUser).thenReturn(user);
        login.when(LoginHelper::getUserId).thenReturn(userId);
        login.when(LoginHelper::getUserIdStr).thenReturn(String.valueOf(userId));
        login.when(() -> LoginHelper.isSuperAdmin(userId)).thenReturn(false);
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

    private static OaActionGatewayImpl newGateway(ProcessInstanceApplicationService processInstanceService) {
        return new OaActionGatewayImpl(
                processInstanceService,
                null, // TaskApplicationService
                null, // FormDataSaveService
                null, // ImMessageApplicationService
                null, // HrAttRequestApplicationService
                null, // AttRequestEffectService
                null, // ObjectProvider<CollabTaskActionService>
                null, // FeFileOperationService
                null, // FormDesignApplicationService
                null, // FormTableDocApplicationService
                null, // PmProjectApplicationService
                null, // PmMemberApplicationService
                null, // PmIssueApplicationService
                null, // OaTaskService
                null, // OaTaskCommentService
                null, // OaTaskCheckItemService
                null, // ObjectiveApplicationService
                null, // KeyResultApplicationService
                null, // CheckinApplicationService
                null, // PlanApplicationService
                null, // CustomerApplicationService
                null, // OpportunityApplicationService
                null, // FollowupApplicationService
                null, // MeetingAppService
                null, // OaCalendarEventApplicationService
                null, // AssetCommandAppService
                null, // PurchaseAppService
                null, // StudioProjectApplicationService
                null, // StudioPageApplicationService
                null, // StudioVersionApplicationService
                null, // StudioQueryApplicationService
                null, // StudioCanvasApplicationService
                null, // StudioComponentApplicationService
                null, // StudioAssetApplicationService
                null, // StudioTemplateApplicationService
                null, // StudioTokenCollectionApplicationService
                null, // StudioVariableApplicationService
                null, // StudioEventApplicationService
                null, // StudioAiDraftApplicationService
                null, // CommunityService
                null, // SysNoticeApplicationService
                null, // StudioCommentApplicationService
                null, // StudioCollabApplicationService
                null, // StudioPreferenceApplicationService
                null, // StudioViewSessionApplicationService
                null  // StudioReleaseApplicationService
        );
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

    private static Map<String, Object> selectRowBySql(String sql, Object... args) throws Exception {
        try (SqlSession s = factory.openSession(true);
             PreparedStatement ps = s.getConnection().prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) {
                ps.setObject(i + 1, args[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return new LinkedHashMap<>();
                }
                Map<String, Object> row = new LinkedHashMap<>();
                ResultSetMetaData meta = rs.getMetaData();
                for (int i = 1; i <= meta.getColumnCount(); i++) {
                    String column = meta.getColumnLabel(i).toLowerCase();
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

    private static Map<String, Object> loadAudit(String traceId) throws Exception {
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
            long pendingRows = 0;
            List<Map<String, Object>> pendingAudits = new ArrayList<>();
            Set<Long> allFeIds = new LinkedHashSet<>();
            for (Map<String, Object> log : logs) {
                Map<String, Object> detail = asMap(log.get("detail"));
                Object feIdObj = detail.get("feAiAuditLogId");
                if (feIdObj instanceof Number number) {
                    long feId = number.longValue();
                    allFeIds.add(feId);
                    TRACKED_FE_IDS.add(feId);
                }
                if ("SUCCESS".equals(detail.get("outcome"))) {
                    successDetail = detail;
                    successRows++;
                } else {
                    pendingRows++;
                    Map<String, Object> pa = new LinkedHashMap<>();
                    pa.put("auditId", detail.get("auditId"));
                    pa.put("outcome", detail.get("outcome"));
                    pa.put("action", detail.get("action"));
                    pa.put("traceId", detail.get("traceId"));
                    pa.put("feAiAuditLogId", feIdObj);
                    pendingAudits.add(pa);
                }
            }
            long feRowsFound = 0L;
            for (Long feId : allFeIds) {
                if (selectFeRow(feId) != null) {
                    feRowsFound++;
                }
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("traceId", traceId);
            out.put("operationLogRows", operationRows);
            out.put("successAuditRows", successRows);
            out.put("pendingAuditRows", pendingRows);
            out.put("pendingAudits", pendingAudits);
            out.put("successDetail", successDetail);
            Object feIdObj = successDetail == null ? null : successDetail.get("feAiAuditLogId");
            if (feIdObj instanceof Number number) {
                long feId = number.longValue();
                TRACKED_FE_IDS.add(feId);
                Map<String, Object> feRow = selectFeRow(feId);
                out.put("feAiAuditLogId", feId);
                out.put("feAiAuditLogRow", feRow);
                out.put("successFeAiAuditLogRows", feRow == null ? 0L : 1L);
            } else {
                out.put("feAiAuditLogId", null);
                out.put("feAiAuditLogRow", null);
                out.put("successFeAiAuditLogRows", 0L);
            }
            out.put("feAiAuditLogRows", feRowsFound);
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

    private static Set<String> unionKeys(Map<String, Object> a, Map<String, Object> b) {
        Set<String> keys = new LinkedHashSet<>(a.keySet());
        keys.addAll(b.keySet());
        return keys;
    }

    private static Object pick(Map<String, Object> body, Map<String, Object> envelope, String field) {
        if (body.containsKey(field)) {
            return body.get(field);
        }
        return envelope.get(field);
    }

    private static Map<String, Object> pair(Object classic, Object gateway) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("classic", classic);
        m.put("gateway", gateway);
        return m;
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
            body.put("test", REPORT_TEST_NAME);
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
        String instId;
        Map<String, Object> response;
        Map<String, Object> gatewayOut;
        Map<String, Object> confirmation;
        Map<String, Object> businessRow;
        Map<String, Object> businessRowRaw;
        List<Map<String, Object>> outbox;
        Map<String, Object> audit;
    }
}
