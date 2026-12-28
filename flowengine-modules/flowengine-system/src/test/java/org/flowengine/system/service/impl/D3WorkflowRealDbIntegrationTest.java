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
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.D3WfAiOrchestration;
import org.flowengine.system.domain.SysD3Confirmation;
import org.flowengine.system.domain.SysD3WorkflowInstance;
import org.flowengine.system.domain.SysD3WorkflowModel;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.D3WfAiOrchestrationMapper;
import org.flowengine.system.mapper.SysD3ConfirmationMapper;
import org.flowengine.system.mapper.SysD3WorkflowInstanceMapper;
import org.flowengine.system.mapper.SysD3WorkflowModelMapper;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * D3 流程三切片（模型 D3-01-01 / 实例 D3-01-02 / AI 编排 D3-01-03）真实 PostgreSQL 集成验收。
 *
 * 全部写操作在单事务内执行并在结束时回滚，事务外由独立连接比对前后行数证明零污染；
 * 真实校验幂等、状态机、HITL 一次性确认令牌摘要绑定、权限 fail-closed、跨租户隔离与 Outbox Envelope。
 * SaToken/Tenant 身份通过 D3ActionSupport 的可注入身份源提供，不依赖静态上下文。
 * 密码与签名密钥只从环境变量/系统属性读取，缺失时整类跳过（不硬编码）。
 */
@Tag("integration")
@Tag("local")
class D3WorkflowRealDbIntegrationTest {

    private static final String JDBC = setting("d3.it.jdbc", "D3_IT_JDBC",
            "jdbc:postgresql://127.0.0.1:5432/postgres");
    private static final String USER = setting("d3.it.user", "D3_IT_USER", "postgres");
    private static final String PWD = setting("d3.it.password", "D3_IT_PASSWORD", null);
    private static final String SECRET = setting("d3.it.signingSecret", "D3_IT_SIGNING_SECRET", null);
    private static final String TENANT = "D3WFIT";
    private static final String OTHER_TENANT = "D3WFOX";

    private static final ObjectMapper OM = new ObjectMapper();
    private static SqlSessionFactory factory;
    private static PooledDataSource ds;
    private static D3SecuritySupport SEC;

    private static final Set<String> ALL_PERMS = new HashSet<>(List.of(
            "workflow:step:query", "workflow:step:edit",
            "workflow:task:query", "workflow:task:reject", "workflow:task:forward",
            "ai:workflow:list", "ai:workflow:add", "ai:workflow:publish"));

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

    /** 可变身份上下文：支持逐断言切换用户/租户/权限，验证 fail-closed 与跨租户隔离。 */
    private static final class Auth {
        Long userId = 101L;
        String tenant = TENANT;
        Set<String> perms = new HashSet<>(ALL_PERMS);
        boolean anonymous = false;

        void clearPerms() {
            perms = new HashSet<>();
        }
    }

    @BeforeAll
    static void initDb() {
        assumeTrue(PWD != null && SECRET != null,
                "D3 workflow real DB integration skipped: set D3_IT_PASSWORD / D3_IT_SIGNING_SECRET "
                        + "(or -Dd3.it.password / -Dd3.it.signingSecret); credentials are never hardcoded");
        SEC = new D3SecuritySupport(SECRET);
        ds = new PooledDataSource("org.postgresql.Driver", JDBC, USER, PWD);
        ds.setPoolMaximumActiveConnections(20);
        MybatisConfiguration cfg = new MybatisConfiguration();
        cfg.setEnvironment(new Environment("d3wfit", new JdbcTransactionFactory(), ds));
        GlobalConfig gc = new GlobalConfig();
        gc.setDbConfig(new GlobalConfig.DbConfig());
        GlobalConfigUtils.setGlobalConfig(cfg, gc);
        for (Class<?> mapper : List.of(SysD3WorkflowModelMapper.class, SysD3WorkflowInstanceMapper.class,
                D3WfAiOrchestrationMapper.class, SysD3ConfirmationMapper.class, SysEventOutboxMapper.class)) {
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
            for (String table : List.of("sys_d3_workflow_model", "sys_d3_workflow_instance",
                    "sys_d3_wf_ai_orch", "sys_d3_confirmation", "sys_event_outbox")) {
                conn.createStatement().execute("DELETE FROM " + table + " WHERE tenant_id IN ('"
                        + TENANT + "','" + OTHER_TENANT + "')");
            }
        } catch (Exception ignored) {
            // 清理失败不影响验收结论（测试内已回滚）
        } finally {
            if (ds != null) {
                ds.forceCloseAll();
            }
        }
    }

    private static D3ActionSupport support(SysEventOutboxMapper outbox, Auth auth) {
        return new D3ActionSupport(outbox, OM, () -> {
            if (auth.anonymous) {
                return null;
            }
            LoginUser u = new LoginUser();
            u.setUserId(auth.userId);
            u.setTenantId(auth.tenant);
            u.setMenuPermission(auth.perms);
            return u;
        }, () -> auth.tenant, id -> false);
    }

    private static String validModelJson(String modelKey) {
        return "{\"modelKey\":\"" + modelKey + "\",\"modelName\":\"请假审批流程\",\"formKey\":\"leaveForm\","
                + "\"steps\":[{\"key\":\"start\",\"type\":\"START\"},{\"key\":\"approve\",\"type\":\"APPROVAL\"},"
                + "{\"key\":\"end\",\"type\":\"END\"}],"
                + "\"variables\":[{\"key\":\"days\",\"type\":\"NUMBER\"}],"
                + "\"conditions\":[{\"stepKey\":\"approve\",\"variableKey\":\"days\"}],"
                + "\"modelEditorJson\":\"{\\\"legacy\\\":true}\",\"modelSvgXml\":\"<svg><g/></svg>\","
                + "\"formJson\":{\"fields\":[{\"name\":\"days\"}]}}";
    }

    private static long count(String table, String tenant) throws Exception {
        try (SqlSession s = factory.openSession(true)) {
            try (var ps = s.getConnection().prepareStatement("SELECT count(*) FROM " + table + " WHERE tenant_id = ?")) {
                ps.setString(1, tenant);
                try (var rs = ps.executeQuery()) {
                    rs.next();
                    return rs.getLong(1);
                }
            }
        }
    }

    private static Map<String, Object> counts() throws Exception {
        Map<String, Object> m = new LinkedHashMap<>();
        for (String table : List.of("sys_d3_workflow_model", "sys_d3_workflow_instance",
                "sys_d3_wf_ai_orch", "sys_d3_confirmation", "sys_event_outbox")) {
            m.put(table, count(table, TENANT));
        }
        return m;
    }

    private static List<Map<String, Object>> outboxEvents(SysEventOutboxMapper outbox, String aggregateType,
                                                          String aggregateId) {
        List<SysEventOutbox> rows = outbox.selectList(new QueryWrapper<SysEventOutbox>()
                .eq("tenant_id", TENANT)
                .eq("aggregate_type", aggregateType)
                .eq("aggregate_id", aggregateId)
                .orderByAsc("outbox_id"));
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysEventOutbox row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("outboxId", row.getOutboxId());
            item.put("eventId", row.getEventId());
            item.put("eventType", row.getEventType());
            item.put("aggregateType", row.getAggregateType());
            item.put("aggregateId", row.getAggregateId());
            item.put("correlationId", row.getCorrelationId());
            item.put("status", row.getStatus());
            try {
                var env = OM.readTree(row.getPayload());
                boolean complete = env.hasNonNull("eventId") && env.hasNonNull("event")
                        && env.hasNonNull("occurredAt") && env.hasNonNull("tenantId")
                        && env.hasNonNull("aggregateId") && env.hasNonNull("correlationId");
                item.put("envelopeComplete", complete);
                item.put("envelopeEvent", env.path("event").asText());
                item.put("envelopeTenantId", env.path("tenantId").asText());
            } catch (Exception e) {
                item.put("envelopeComplete", false);
            }
            out.add(item);
        }
        return out;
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
            body.put("method", "真实 PostgreSQL 事务内执行 + 回滚后独立连接核对零污染");
            body.putAll(data);
            Files.writeString(target.resolve(name + ".json"),
                    OM.writerWithDefaultPrettyPrinter().writeValueAsString(body), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException("write report failed: " + e.getMessage(), e);
        }
    }

    @Test
    void d30101SaveIdempotentAndOutboxEnvelope() throws Exception {
        Map<String, Object> before = counts();
        Map<String, Object> report = new LinkedHashMap<>();
        try (SqlSession s = factory.openSession(false)) {
            SysD3WorkflowModelMapper mapper = s.getMapper(SysD3WorkflowModelMapper.class);
            SysEventOutboxMapper outbox = s.getMapper(SysEventOutboxMapper.class);
            Auth auth = new Auth();
            D3WorkflowModelActionService svc = new D3WorkflowModelActionService(mapper, support(outbox, auth), OM);
            String req = "it-wf-model-" + UUID.randomUUID();
            String modelJson = validModelJson("it-leave-model");
            long t0 = System.nanoTime();
            Map<String, Object> first = svc.save(modelJson, req, false);
            double firstMs = (System.nanoTime() - t0) / 1_000_000.0;
            long t1 = System.nanoTime();
            Map<String, Object> second = svc.save(modelJson, req, false);
            double repeatMs = (System.nanoTime() - t1) / 1_000_000.0;
            assertEquals(false, first.get("idempotent"));
            assertEquals(true, second.get("idempotent"));
            assertEquals(first.get("id"), second.get("id"));
            assertEquals("DRAFT", first.get("status"));
            assertEquals("HUMAN", first.get("origin"));
            long rows = mapper.selectCount(new QueryWrapper<SysD3WorkflowModel>()
                    .eq("tenant_id", TENANT).eq("request_key", req));
            assertEquals(1L, rows, "真实数据库仅应落一条幂等记录");
            List<Map<String, Object>> events = outboxEvents(outbox, "D3WorkflowModel", String.valueOf(first.get("id")));
            assertEquals(1, events.size(), "仅首次保存写 Outbox");
            assertEquals("D3WorkflowModelSaved", events.get(0).get("eventType"));
            assertEquals(true, events.get(0).get("envelopeComplete"));
            report.put("id", first.get("id"));
            report.put("requestKey", req);
            report.put("rowsByRequestKey", rows);
            report.put("firstCallMs", Math.round(firstMs * 1000) / 1000.0);
            report.put("repeatCallMs", Math.round(repeatMs * 1000) / 1000.0);
            report.put("outbox", events);
            s.rollback();
        }
        report.put("countsBefore", before);
        report.put("countsAfterRollback", counts());
        report.put("transactionRolledBack", before.equals(counts()));
        writeReport("D3-01-01-save-idempotent-outbox", report);
    }

    @Test
    void d30101PublishDeprecatesPreviousRegistryAndLegacyRender() throws Exception {
        Map<String, Object> before = counts();
        Map<String, Object> report = new LinkedHashMap<>();
        try (SqlSession s = factory.openSession(false)) {
            SysD3WorkflowModelMapper mapper = s.getMapper(SysD3WorkflowModelMapper.class);
            SysEventOutboxMapper outbox = s.getMapper(SysEventOutboxMapper.class);
            Auth auth = new Auth();
            D3WorkflowModelActionService svc = new D3WorkflowModelActionService(mapper, support(outbox, auth), OM);
            String modelKey = "it-leave-publish";
            Map<String, Object> saved1 = svc.save(validModelJson(modelKey), "it-pub-1-" + UUID.randomUUID(), false);
            Long id1 = (Long) saved1.get("id");
            Map<String, Object> published1 = svc.publish(id1, false);
            assertEquals("ACTIVE", published1.get("status"));
            assertEquals(2, published1.get("version"), "发布时版本号按同 modelKey 最大版本 +1 计算");

            Map<String, Object> saved2 = svc.save(validModelJson(modelKey), "it-pub-2-" + UUID.randomUUID(), false);
            Long id2 = (Long) saved2.get("id");
            Map<String, Object> published2 = svc.publish(id2, false);
            assertEquals("ACTIVE", published2.get("status"));
            assertEquals(3, published2.get("version"));
            SysD3WorkflowModel old1 = mapper.selectById(id1);
            assertEquals("DEPRECATED", old1.getStatus(), "发布新版本应自动废弃旧 ACTIVE 版本");

            Map<String, Object> registry = svc.registry();
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> steps = (List<Map<String, Object>>) registry.get("steps");
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> variables = (List<Map<String, Object>>) registry.get("variables");
            assertTrue(steps.stream().anyMatch(x -> modelKey.equals(x.get("modelKey")) && "approve".equals(x.get("stepKey"))));
            assertTrue(variables.stream().anyMatch(x -> modelKey.equals(x.get("modelKey")) && "days".equals(x.get("variableKey"))));

            Map<String, Object> rendered = svc.render(id2);
            assertEquals("{\"legacy\":true}", rendered.get("modelEditorJson"));
            assertEquals("<svg><g/></svg>", rendered.get("modelSvgXml"));
            assertEquals("{\"fields\":[{\"name\":\"days\"}]}", rendered.get("formJson"));
            assertEquals(true, rendered.get("legacyParity"));

            List<Map<String, Object>> events = outboxEvents(outbox, "D3WorkflowModel", String.valueOf(id2));
            assertTrue(events.stream().anyMatch(e -> "D3WorkflowModelPublished".equals(e.get("eventType"))));
            report.put("modelKey", modelKey);
            report.put("deprecatedId", id1);
            report.put("activeId", id2);
            report.put("activeVersion", published2.get("version"));
            report.put("oldStatus", old1.getStatus());
            report.put("registryStepCount", steps.size());
            report.put("registryVariableCount", variables.size());
            report.put("renderLegacyParity", rendered.get("legacyParity"));
            report.put("outbox", events);
            s.rollback();
        }
        report.put("countsBefore", before);
        report.put("countsAfterRollback", counts());
        report.put("transactionRolledBack", before.equals(counts()));
        writeReport("D3-01-01-publish-deprecate-render", report);
    }

    @Test
    void d30101SecurityFailClosedAiDraftAndCrossTenant() throws Exception {
        Map<String, Object> before = counts();
        Map<String, Object> report = new LinkedHashMap<>();
        try (SqlSession s = factory.openSession(false)) {
            SysD3WorkflowModelMapper mapper = s.getMapper(SysD3WorkflowModelMapper.class);
            SysEventOutboxMapper outbox = s.getMapper(SysEventOutboxMapper.class);
            Auth auth = new Auth();
            D3WorkflowModelActionService svc = new D3WorkflowModelActionService(mapper, support(outbox, auth), OM);

            String invalid = "{\"modelKey\":\"it-bad\",\"modelName\":\"非法\",\"formKey\":\"f\","
                    + "\"steps\":[{\"key\":\"start\",\"type\":\"START\"}]}";
            ServiceException invalidEx = assertThrows(ServiceException.class,
                    () -> svc.save(invalid, "it-bad-" + UUID.randomUUID(), false));
            assertTrue(invalidEx.getMessage().contains("D3_WORKFLOW_MODEL_SCHEMA_INVALID"));
            assertEquals(0L, mapper.selectCount(new QueryWrapper<SysD3WorkflowModel>().eq("tenant_id", TENANT)));

            Map<String, Object> aiDraft = svc.save(validModelJson("it-ai-model"), "it-ai-" + UUID.randomUUID(), true);
            assertEquals("AI_DRAFT", aiDraft.get("origin"));
            Long aiId = (Long) aiDraft.get("id");
            ServiceException aiPub = assertThrows(ServiceException.class, () -> svc.publish(aiId, false));
            assertTrue(aiPub.getMessage().contains("D3_WORKFLOW_AI_PUBLISH_FORBIDDEN"));
            ServiceException aiFlag = assertThrows(ServiceException.class, () -> svc.publish(aiId, true));
            assertTrue(aiFlag.getMessage().contains("D3_WORKFLOW_AI_PUBLISH_FORBIDDEN"));

            auth.clearPerms();
            long rowsBeforeRejectedWrites = mapper.selectCount(
                    new QueryWrapper<SysD3WorkflowModel>().eq("tenant_id", TENANT));
            ServiceException forbidden = assertThrows(ServiceException.class,
                    () -> svc.save(validModelJson("it-no-perm"), "it-noperm-" + UUID.randomUUID(), false));
            assertTrue(forbidden.getMessage().contains("D3_FORBIDDEN"));
            assertEquals(1L, mapper.selectCount(new QueryWrapper<SysD3WorkflowModel>().eq("tenant_id", TENANT)),
                    "被拒绝的写入不得落库（仅存在 AI 草稿一条）");

            auth.anonymous = true;
            ServiceException unauth = assertThrows(ServiceException.class, () -> svc.query(null, null));
            assertTrue(unauth.getMessage().contains("D3_UNAUTHENTICATED"));

            auth.anonymous = false;
            auth.perms = new HashSet<>(ALL_PERMS);
            auth.tenant = OTHER_TENANT;
            auth.userId = 202L;
            ServiceException cross = assertThrows(ServiceException.class, () -> svc.publish(aiId, false));
            assertTrue(cross.getMessage().contains("D3_WORKFLOW_MODEL_NOT_FOUND"));
            long rowsAfterRejectedWrites = mapper.selectCount(
                    new QueryWrapper<SysD3WorkflowModel>().eq("tenant_id", TENANT));

            report.put("invalidSchemaRejected", invalidEx.getMessage());
            report.put("aiDraftPublishRejected", aiPub.getMessage());
            report.put("missingPermissionRejected", forbidden.getMessage());
            report.put("unauthenticatedRejected", unauth.getMessage());
            report.put("crossTenantRejected", cross.getMessage());
            report.put("rowsBeforeRejectedWrites", rowsBeforeRejectedWrites);
            report.put("rowsAfterRejectedWrites", rowsAfterRejectedWrites);
            report.put("unauthorizedRowsWritten", rowsAfterRejectedWrites - rowsBeforeRejectedWrites);
            s.rollback();
        }
        report.put("countsBefore", before);
        report.put("countsAfterRollback", counts());
        report.put("transactionRolledBack", before.equals(counts()));
        writeReport("D3-01-01-security-failclosed", report);
    }

    @Test
    void d30102StartDecideTransferWithdrawAndOutbox() throws Exception {
        Map<String, Object> before = counts();
        Map<String, Object> report = new LinkedHashMap<>();
        try (SqlSession s = factory.openSession(false)) {
            SysD3WorkflowInstanceMapper mapper = s.getMapper(SysD3WorkflowInstanceMapper.class);
            SysEventOutboxMapper outbox = s.getMapper(SysEventOutboxMapper.class);
            Auth auth = new Auth();
            auth.userId = 101L;
            D3WorkflowInstanceActionService svc = new D3WorkflowInstanceActionService(mapper, support(outbox, auth));

            Map<String, Object> spec = new LinkedHashMap<>();
            spec.put("instanceKey", "it-inst-leave-1");
            spec.put("modelKey", "it-leave-model");
            spec.put("title", "请假 3 天");
            spec.put("assignee", 202L);
            String req = "it-inst-" + UUID.randomUUID();
            Map<String, Object> started = svc.start(spec, req);
            Map<String, Object> replay = svc.start(spec, req);
            assertEquals(false, started.get("idempotent"));
            assertEquals(true, replay.get("idempotent"));
            assertEquals("RUNNING", started.get("status"));
            Long instId = (Long) started.get("id");

            // 非当前审批人不能审批（状态机/归属校验）
            auth.userId = 303L;
            ServiceException wrongActor = assertThrows(ServiceException.class, () -> svc.approve(instId, "越权"));
            assertTrue(wrongActor.getMessage().contains("D3_WORKFLOW_STATE_CONFLICT"));

            // 当前审批人审批通过
            auth.userId = 202L;
            Map<String, Object> approved = svc.approve(instId, "同意");
            assertEquals("APPROVED", approved.get("status"));

            // 再审批已终态实例被拒
            ServiceException afterFinal = assertThrows(ServiceException.class, () -> svc.approve(instId, "重复审批"));
            assertTrue(afterFinal.getMessage().contains("D3_WORKFLOW_STATE_CONFLICT"));

            // 驳回需要 workflow:task:reject 权限，缺权限 fail-closed
            Map<String, Object> inst2 = svc.start(new LinkedHashMap<>(Map.of(
                    "instanceKey", "it-inst-leave-2", "modelKey", "it-leave-model", "title", "请假 1 天",
                    "assignee", 202L)), "it-inst-2-" + UUID.randomUUID());
            Long id2 = (Long) inst2.get("id");
            auth.userId = 202L;
            auth.perms = new HashSet<>(List.of("workflow:step:query", "workflow:step:edit", "workflow:task:query"));
            ServiceException rejectForbidden = assertThrows(ServiceException.class, () -> svc.reject(id2, "缺权限"));
            assertTrue(rejectForbidden.getMessage().contains("D3_FORBIDDEN"));
            auth.perms = new HashSet<>(ALL_PERMS);
            Map<String, Object> rejected = svc.reject(id2, "资料不全");
            assertEquals("REJECTED", rejected.get("status"));

            // 转办：不能转给自己；成功后审批人变更
            Map<String, Object> inst3 = svc.start(new LinkedHashMap<>(Map.of(
                    "instanceKey", "it-inst-leave-3", "modelKey", "it-leave-model", "title", "请假 2 天",
                    "assignee", 202L)), "it-inst-3-" + UUID.randomUUID());
            Long id3 = (Long) inst3.get("id");
            auth.userId = 202L;
            ServiceException selfTransfer = assertThrows(ServiceException.class, () -> svc.transfer(id3, 202L));
            assertTrue(selfTransfer.getMessage().contains("D3_TRANSFER_SELF_FORBIDDEN"));
            Map<String, Object> transferred = svc.transfer(id3, 404L);
            assertEquals("RUNNING", transferred.get("status"));
            // 用 404 身份查询待办，应包含该实例
            auth.userId = 404L;
            List<SysD3WorkflowInstance> todo = svc.todo();
            assertTrue(todo.stream().anyMatch(x -> id3.equals(x.getId())));
            // 404 审批通过（转移后的审批人）
            Map<String, Object> approved3 = svc.approve(id3, "转办后同意");
            assertEquals("APPROVED", approved3.get("status"));

            // 撤回：仅发起人可撤回，且仅 RUNNING 状态
            auth.userId = 101L;
            Map<String, Object> inst4 = svc.start(new LinkedHashMap<>(Map.of(
                    "instanceKey", "it-inst-leave-4", "modelKey", "it-leave-model", "title", "请假 4 天",
                    "assignee", 202L)), "it-inst-4-" + UUID.randomUUID());
            Long id4 = (Long) inst4.get("id");
            // 真实触发催办与打印：均应为 RUNNING 实例写入对应 Outbox 声明事件
            Map<String, Object> urged = svc.urge(id4);
            assertEquals("RUNNING", urged.get("status"));
            Map<String, Object> printed = svc.print(id4);
            assertEquals(true, printed.get("success"));
            // 非发起人（当前审批人）不能撤回
            auth.userId = 202L;
            ServiceException notStarter = assertThrows(ServiceException.class, () -> svc.withdraw(id4));
            assertTrue(notStarter.getMessage().contains("D3_WORKFLOW_STATE_CONFLICT"));
            auth.userId = 101L;
            Map<String, Object> withdrawn = svc.withdraw(id4);
            assertEquals("WITHDRAWN", withdrawn.get("status"));

            List<Map<String, Object>> events1 = outboxEvents(outbox, "D3WorkflowInstance", String.valueOf(instId));
            List<Map<String, Object>> events2 = outboxEvents(outbox, "D3WorkflowInstance", String.valueOf(id2));
            List<Map<String, Object>> events3 = outboxEvents(outbox, "D3WorkflowInstance", String.valueOf(id3));
            List<Map<String, Object>> events4 = outboxEvents(outbox, "D3WorkflowInstance", String.valueOf(id4));
            assertTrue(events1.stream().anyMatch(e -> "D3WorkflowInstanceStarted".equals(e.get("eventType"))));
            assertTrue(events1.stream().anyMatch(e -> "D3WorkflowInstanceApproved".equals(e.get("eventType"))));
            assertTrue(events2.stream().anyMatch(e -> "D3WorkflowInstanceRejected".equals(e.get("eventType"))));
            assertTrue(events3.stream().anyMatch(e -> "D3WorkflowInstanceTransferred".equals(e.get("eventType"))));
            assertTrue(events4.stream().anyMatch(e -> "D3WorkflowInstanceUrged".equals(e.get("eventType"))));
            assertTrue(events4.stream().anyMatch(e -> "D3WorkflowInstancePrinted".equals(e.get("eventType"))));
            assertTrue(events4.stream().anyMatch(e -> "D3WorkflowInstanceWithdrawn".equals(e.get("eventType"))));

            report.put("instanceId", instId);
            report.put("startedStatus", started.get("status"));
            report.put("approvedStatus", approved.get("status"));
            report.put("rejectedStatus", rejected.get("status"));
            report.put("transferredAssignee", transferred.get("currentAssignee"));
            report.put("urgedStatus", urged.get("status"));
            report.put("printedSuccess", printed.get("success"));
            report.put("withdrawnStatus", withdrawn.get("status"));
            report.put("todoContainsTransferredInstance", todo.stream().anyMatch(x -> id3.equals(x.getId())));
            report.put("outboxStartedApproved", events1);
            report.put("outboxRejected", events2);
            report.put("outboxTransferred", events3);
            report.put("outboxUrgedPrintedWithdrawn", events4);
            s.rollback();
        }
        report.put("countsBefore", before);
        report.put("countsAfterRollback", counts());
        report.put("transactionRolledBack", before.equals(counts()));
        writeReport("D3-01-02-state-machine-outbox", report);
    }

    @Test
    void d30102SecurityCrossTenantAndUnauthenticated() throws Exception {
        Map<String, Object> before = counts();
        Map<String, Object> report = new LinkedHashMap<>();
        try (SqlSession s = factory.openSession(false)) {
            SysD3WorkflowInstanceMapper mapper = s.getMapper(SysD3WorkflowInstanceMapper.class);
            SysEventOutboxMapper outbox = s.getMapper(SysEventOutboxMapper.class);
            Auth auth = new Auth();
            auth.userId = 101L;
            D3WorkflowInstanceActionService svc = new D3WorkflowInstanceActionService(mapper, support(outbox, auth));
            Map<String, Object> inst = svc.start(new LinkedHashMap<>(Map.of(
                    "instanceKey", "it-inst-sec", "modelKey", "it-leave-model", "title", "安全用例",
                    "assignee", 202L)), "it-inst-sec-" + UUID.randomUUID());
            Long id = (Long) inst.get("id");
            SysD3WorkflowInstance beforeRow = mapper.selectById(id);

            auth.anonymous = true;
            ServiceException unauth = assertThrows(ServiceException.class, () -> svc.start(new LinkedHashMap<>(), "x"));
            assertTrue(unauth.getMessage().contains("D3_UNAUTHENTICATED"));

            auth.anonymous = false;
            auth.tenant = OTHER_TENANT;
            auth.userId = 202L;
            ServiceException cross = assertThrows(ServiceException.class, () -> svc.approve(id, "跨租户审批"));
            assertTrue(cross.getMessage().contains("D3_INSTANCE_NOT_FOUND"));

            auth.tenant = TENANT;
            auth.perms = new HashSet<>();
            ServiceException forbidden = assertThrows(ServiceException.class, () -> svc.withdraw(id));
            assertTrue(forbidden.getMessage().contains("D3_FORBIDDEN"));
            SysD3WorkflowInstance afterRow = mapper.selectById(id);
            boolean unchanged = Objects.equals(beforeRow.getStatus(), afterRow.getStatus())
                    && Objects.equals(beforeRow.getCurrentAssignee(), afterRow.getCurrentAssignee())
                    && Objects.equals(beforeRow.getLastComment(), afterRow.getLastComment());
            long unauthorizedUpdates = unchanged ? 0L : 1L;

            report.put("unauthenticatedRejected", unauth.getMessage());
            report.put("crossTenantRejected", cross.getMessage());
            report.put("missingPermissionRejected", forbidden.getMessage());
            report.put("instanceStatusBeforeDenials", beforeRow.getStatus());
            report.put("instanceStatusAfterDenials", afterRow.getStatus());
            report.put("unauthorizedUpdates", unauthorizedUpdates);
            s.rollback();
        }
        report.put("countsBefore", before);
        report.put("countsAfterRollback", counts());
        report.put("transactionRolledBack", before.equals(counts()));
        writeReport("D3-01-02-security-tenant", report);
    }

    @Test
    void d30103SaveSimulatePublishHitlAndAiBoundary() throws Exception {
        Map<String, Object> before = counts();
        Map<String, Object> report = new LinkedHashMap<>();
        try (SqlSession s = factory.openSession(false)) {
            D3WfAiOrchestrationMapper mapper = s.getMapper(D3WfAiOrchestrationMapper.class);
            SysD3ConfirmationMapper confirmMapper = s.getMapper(SysD3ConfirmationMapper.class);
            SysEventOutboxMapper outbox = s.getMapper(SysEventOutboxMapper.class);
            Auth auth = new Auth();
            auth.userId = 101L;
            D3ConfirmationStore store = new D3ConfirmationStore(confirmMapper, SEC);
            D3WfAiOrchestrationActionService svc = new D3WfAiOrchestrationActionService(
                    mapper, support(outbox, auth), SEC, store);

            String payload = "{\"nodes\":[\"start\",\"approve\",\"end\"]}";
            String req = "it-ai-orch-" + UUID.randomUUID();
            Map<String, Object> saved = svc.save("it-wf-ai-leave", payload, req, false);
            Map<String, Object> replay = svc.save("it-wf-ai-leave", payload, req, false);
            assertEquals(false, saved.get("idempotent"));
            assertEquals(true, replay.get("idempotent"));
            assertEquals("DRAFT", saved.get("status"));
            Long id = (Long) saved.get("id");

            // simulate 无需确认，DRAFT -> SIMULATED，写 D3WfAiSimulated 事件
            Map<String, Object> simulated = svc.act(id, "simulate", "{}");
            assertEquals("SIMULATED", simulated.get("status"));
            assertEquals(true, simulated.get("simulated"));

            // publish 需要一次性 HITL 确认令牌：签发摘要绑定 payload（不含 confirmToken）
            String confirmBase = "{\"reason\":\"approve\"}";
            String digest = SEC.confirmDigest("publish", "D3WfAiOrchestration", String.valueOf(id), confirmBase);
            SysD3Confirmation issued = store.issue(TENANT, "publish", "D3WfAiOrchestration", String.valueOf(id),
                    digest, 101L, 300);
            assertNotNull(issued.getToken());
            // 缺令牌 publish 必须被拒且不改状态
            ServiceException noToken = assertThrows(ServiceException.class, () -> svc.act(id, "publish", confirmBase));
            assertTrue(noToken.getMessage().contains("D3_CONFIRM_") || noToken.getMessage().contains("CONFIRM"),
                    "缺确认令牌应被拒绝: " + noToken.getMessage());
            // 带令牌（payload 含 confirmToken）→ 摘要规范化后与签发时一致 → 执行成功
            String actPayload = "{\"confirmToken\":\"" + issued.getToken() + "\",\"reason\":\"approve\"}";
            Map<String, Object> published = svc.act(id, "publish", actPayload);
            assertEquals("ACTIVE", published.get("status"));
            assertEquals(true, published.get("published"));
            // 同一令牌重放必须被拒绝（一次性）
            ServiceException replayToken = assertThrows(ServiceException.class,
                    () -> svc.act(id, "publish", actPayload));
            assertTrue(replayToken.getMessage().contains("D3_CONFIRM_") || replayToken.getMessage().contains("CONFIRM"),
                    "确认令牌一次性，重放应被拒绝: " + replayToken.getMessage());
            // 篡改 payload 的摘要不匹配必须被拒绝
            Map<String, Object> savedTamper = svc.save("it-wf-ai-leave-2", payload, "it-ai-2-" + UUID.randomUUID(), false);
            Long idTamper = (Long) savedTamper.get("id");
            svc.act(idTamper, "simulate", "{}");
            String digest2 = SEC.confirmDigest("publish", "D3WfAiOrchestration", String.valueOf(idTamper), confirmBase);
            SysD3Confirmation issued2 = store.issue(TENANT, "publish", "D3WfAiOrchestration", String.valueOf(idTamper),
                    digest2, 101L, 300);
            String tamperedPayload = "{\"confirmToken\":\"" + issued2.getToken() + "\",\"reason\":\"withdraw\"}";
            ServiceException tampered = assertThrows(ServiceException.class,
                    () -> svc.act(idTamper, "publish", tamperedPayload));
            assertTrue(tampered.getMessage().contains("D3_CONFIRM_") || tampered.getMessage().contains("CONFIRM"),
                    "篡改 payload 应摘要失败: " + tampered.getMessage());
            D3WfAiOrchestration afterTamper = mapper.selectById(idTamper);
            assertEquals("SIMULATED", afterTamper.getStatus(), "摘要失败的 publish 不得改变状态");

            // AI 草稿边界：AI 草稿即使有合法确认令牌也不能发布
            Map<String, Object> aiSaved = svc.save("it-wf-ai-ai", payload, "it-ai-ai-" + UUID.randomUUID(), true);
            assertEquals("AI_DRAFT", aiSaved.get("origin"));
            Long aiId = (Long) aiSaved.get("id");
            svc.act(aiId, "simulate", "{}");
            String digestAi = SEC.confirmDigest("publish", "D3WfAiOrchestration", String.valueOf(aiId), confirmBase);
            SysD3Confirmation issuedAi = store.issue(TENANT, "publish", "D3WfAiOrchestration", String.valueOf(aiId),
                    digestAi, 101L, 300);
            String aiActPayload = "{\"confirmToken\":\"" + issuedAi.getToken() + "\",\"reason\":\"approve\"}";
            ServiceException aiPublish = assertThrows(ServiceException.class, () -> svc.act(aiId, "publish", aiActPayload));
            assertTrue(aiPublish.getMessage().contains("D3_AI_PUBLISH_FORBIDDEN"));

            // 无权限 fail-closed
            auth.clearPerms();
            ServiceException forbidden = assertThrows(ServiceException.class,
                    () -> svc.save("it-wf-ai-noperm", payload, "it-ai-np-" + UUID.randomUUID(), false));
            assertTrue(forbidden.getMessage().contains("D3_FORBIDDEN"));

            List<Map<String, Object>> events = outboxEvents(outbox, "D3WfAiOrchestration", String.valueOf(id));
            assertTrue(events.stream().anyMatch(e -> "D3WfAiDrafted".equals(e.get("eventType"))));
            assertTrue(events.stream().anyMatch(e -> "D3WfAiSimulated".equals(e.get("eventType"))));
            assertTrue(events.stream().anyMatch(e -> "D3WfAiPublished".equals(e.get("eventType"))));

            report.put("id", id);
            report.put("savedStatus", saved.get("status"));
            report.put("simulatedStatus", simulated.get("status"));
            report.put("publishedStatus", published.get("status"));
            report.put("missingTokenRejected", noToken.getMessage());
            report.put("replayedTokenRejected", replayToken.getMessage());
            report.put("tamperedPayloadRejected", tampered.getMessage());
            report.put("aiDraftPublishRejected", aiPublish.getMessage());
            report.put("missingPermissionRejected", forbidden.getMessage());
            String recomputedDigest = SEC.confirmDigest("publish", "D3WfAiOrchestration", String.valueOf(id), confirmBase);
            String tamperedDigest = SEC.confirmDigest("publish", "D3WfAiOrchestration", String.valueOf(id),
                    "{\"reason\":\"tampered\"}");
            boolean digestBound = issued.getPayloadDigest() != null
                    && issued.getPayloadDigest().equals(recomputedDigest)
                    && !issued.getPayloadDigest().equals(tamperedDigest);
            report.put("issuedPayloadDigestMatchesRecomputed", issued.getPayloadDigest().equals(recomputedDigest));
            report.put("issuedPayloadDigestDiffersFromTampered", !issued.getPayloadDigest().equals(tamperedDigest));
            report.put("confirmTokenDigestBound", digestBound);
            report.put("outbox", events);
            s.rollback();
        }
        report.put("countsBefore", before);
        report.put("countsAfterRollback", counts());
        report.put("transactionRolledBack", before.equals(counts()));
        writeReport("D3-01-03-hitl-confirm-outbox", report);
    }

    @Test
    void d30103SecurityAnonymousCrossTenantAndForbidden() throws Exception {
        Map<String, Object> before = counts();
        Map<String, Object> report = new LinkedHashMap<>();
        try (SqlSession s = factory.openSession(false)) {
            D3WfAiOrchestrationMapper mapper = s.getMapper(D3WfAiOrchestrationMapper.class);
            SysD3ConfirmationMapper confirmMapper = s.getMapper(SysD3ConfirmationMapper.class);
            SysEventOutboxMapper outbox = s.getMapper(SysEventOutboxMapper.class);
            Auth auth = new Auth();
            auth.userId = 101L;
            D3ConfirmationStore store = new D3ConfirmationStore(confirmMapper, SEC);
            D3WfAiOrchestrationActionService svc = new D3WfAiOrchestrationActionService(
                    mapper, support(outbox, auth), SEC, store);
            String payload = "{\"nodes\":[\"start\",\"approve\",\"end\"]}";
            Map<String, Object> saved = svc.save("it-wf-ai-sec", payload, "it-ai-sec-" + UUID.randomUUID(), false);
            Long id = (Long) saved.get("id");
            long rowsBeforeRejected = mapper.selectCount(
                    new QueryWrapper<D3WfAiOrchestration>().eq("tenant_id", TENANT));

            auth.anonymous = true;
            ServiceException unauth = assertThrows(ServiceException.class,
                    () -> svc.save("it-wf-ai-anon", payload, "it-ai-anon-" + UUID.randomUUID(), false));
            assertTrue(unauth.getMessage().contains("D3_UNAUTHENTICATED"));

            auth.anonymous = false;
            auth.perms = new HashSet<>();
            ServiceException forbidden = assertThrows(ServiceException.class,
                    () -> svc.save("it-wf-ai-noperm", payload, "it-ai-np-" + UUID.randomUUID(), false));
            assertTrue(forbidden.getMessage().contains("D3_FORBIDDEN"));

            auth.perms = new HashSet<>(ALL_PERMS);
            auth.tenant = OTHER_TENANT;
            auth.userId = 202L;
            ServiceException cross = assertThrows(ServiceException.class,
                    () -> svc.act(id, "simulate", "{}"));
            assertTrue(cross.getMessage().contains("D3_NOT_FOUND"), cross.getMessage());
            long rowsAfterRejected = mapper.selectCount(
                    new QueryWrapper<D3WfAiOrchestration>().eq("tenant_id", TENANT));

            report.put("unauthenticatedRejected", unauth.getMessage());
            report.put("missingPermissionRejected", forbidden.getMessage());
            report.put("crossTenantRejected", cross.getMessage());
            report.put("rowsBeforeRejectedWrites", rowsBeforeRejected);
            report.put("rowsAfterRejectedWrites", rowsAfterRejected);
            report.put("unauthorizedRowsWritten", rowsAfterRejected - rowsBeforeRejected);
            s.rollback();
        }
        report.put("countsBefore", before);
        report.put("countsAfterRollback", counts());
        report.put("transactionRolledBack", before.equals(counts()));
        writeReport("D3-01-03-security-tenant", report);
    }
}
