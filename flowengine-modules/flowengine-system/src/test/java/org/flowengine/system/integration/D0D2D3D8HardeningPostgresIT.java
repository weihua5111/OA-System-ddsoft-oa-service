package org.flowengine.system.integration;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.flowengine.system.domain.*;
import org.flowengine.system.mapper.*;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.apache.ibatis.exceptions.PersistenceException;
import java.sql.SQLException;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** D0/D2/D3/D8 生产级硬化：真实 PostgreSQL 全量迁移 + MyBatis Mapper 往返与唯一约束验证。 */
@Tag("it")
@Tag("postgres")
class D0D2D3D8HardeningPostgresIT {

    private static SqlSessionFactory factory;
    private static PGSimpleDataSource ds;

    @BeforeAll
    static void setUp() throws Exception {
        String url = System.getenv("HARDENING_IT_DB_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "HARDENING_IT_DB_URL 未设置，跳过 PostgreSQL 集成测试");
        ds = new PGSimpleDataSource();
        ds.setUrl(url);
        ds.setUser(System.getenv().getOrDefault("HARDENING_IT_DB_USER", "postgres"));
        ds.setPassword(System.getenv().getOrDefault("HARDENING_IT_DB_PASSWORD", "1258zaq"));
        List<Path> migrations;
        try (var stream = Files.list(Path.of("script/ddl/postgresql/migrations"))) {
            migrations = stream.filter(p -> {
                String n = p.getFileName().toString();
                return n.startsWith("V202701") && n.endsWith(".sql");
            }).sorted().toList();
        }
        assertFalse(migrations.isEmpty(), "migrations not found");
        try (Connection c = ds.getConnection(); Statement st = c.createStatement()) {
            for (Path m : migrations) {
                try {
                    st.execute(Files.readString(m));
                } catch (Exception e) {
                    throw new IllegalStateException("migration failed: " + m.getFileName() + " -> " + e.getMessage(), e);
                }
            }
        }
        MybatisConfiguration cfg = new MybatisConfiguration();
        cfg.setMapUnderscoreToCamelCase(true);
        cfg.setEnvironment(new Environment("hardening-it", new JdbcTransactionFactory(), ds));
        for (Class<?> mapper : List.of(SysConfigVersionMapper.class, SysNoticeEventMapper.class, SysFileRecycleMapper.class,
            SysOpsActionEventMapper.class, SysOpenApiKeyMapper.class, SysWebhookDeadLetterMapper.class,
            SysClientReleaseMapper.class, SysD2AiProjectionMapper.class, SysEventOutboxMapper.class,
            SysD3WorkflowModelMapper.class, SysD3WorkflowInstanceMapper.class, SysD3ConfirmationMapper.class,
            SysD8KnowledgeGovernanceMapper.class, SysD8ContentGovernanceMapper.class,
            SysD8CommunityGovernanceMapper.class, SysD8QaGovernanceMapper.class, SysD8ExamGovernanceMapper.class)) {
            cfg.addMapper(mapper);
        }
        factory = new MybatisSqlSessionFactoryBuilder().build(cfg);
    }

    @Test
    void d0GovernanceTablesShouldPersistTextPayloadsAndTenantScopedRelease() {
        try (SqlSession session = factory.openSession(true)) {
            SysConfigVersionMapper versions = session.getMapper(SysConfigVersionMapper.class);
            SysConfigVersion v = new SysConfigVersion();
            v.setTenantId("it-d0-a"); v.setConfigId(1L); v.setConfigKey("k1"); v.setConfigName("K1");
            v.setConfigValue("v1"); v.setConfigType("1"); v.setVersionNo(1); v.setChangeType("INSERT");
            v.setCreatedBy(1L); v.setCreatedAt(LocalDateTime.now());
            assertEquals(1, versions.insert(v));
            assertEquals("v1", versions.selectById(v.getVersionId()).getConfigValue());

            SysNoticeEventMapper events = session.getMapper(SysNoticeEventMapper.class);
            SysNoticeEvent ne = new SysNoticeEvent();
            ne.setTenantId("it-d0-a"); ne.setAggregateId(11L); ne.setEventType("NoticePublished");
            ne.setActorId(1L); ne.setPayload("{\"noticeId\":11,\"status\":\"0\"}"); ne.setOccurredAt(LocalDateTime.now());
            assertEquals(1, events.insert(ne));
            assertEquals("{\"noticeId\":11,\"status\":\"0\"}", events.selectById(ne.getEventId()).getPayload());

            SysFileRecycleMapper recycles = session.getMapper(SysFileRecycleMapper.class);
            SysFileRecycle rec = new SysFileRecycle();
            rec.setTenantId("it-d0-a"); rec.setOssId(22L); rec.setOriginalName("a.txt"); rec.setUrl("/a.txt");
            rec.setStatus("RECYCLED"); rec.setDeletedBy(1L); rec.setDeletedAt(LocalDateTime.now());
            assertEquals(1, recycles.insert(rec));
            assertEquals("RECYCLED", recycles.selectById(rec.getRecycleId()).getStatus());

            SysOpsActionEventMapper ops = session.getMapper(SysOpsActionEventMapper.class);
            SysOpsActionEvent oe = new SysOpsActionEvent();
            oe.setTenantId("it-d0-a"); oe.setAction("ops.diagnose"); oe.setTarget("runtime");
            oe.setActorId(1L); oe.setResult("SUCCESS"); oe.setDetail("{\"readOnly\":true}");
            oe.setOccurredAt(LocalDateTime.now());
            assertEquals(1, ops.insert(oe));
            assertEquals("{\"readOnly\":true}", ops.selectById(oe.getEventId()).getDetail());

            SysOpenApiKeyMapper keys = session.getMapper(SysOpenApiKeyMapper.class);
            SysOpenApiKey key = new SysOpenApiKey();
            key.setTenantId("it-d0-a"); key.setKeyPrefix("oa_12345678"); key.setKeyHash("hash-it-1");
            key.setName("it-key"); key.setStatus("ACTIVE"); key.setCreatedBy(1L);
            key.setCreatedAt(LocalDateTime.now()); key.setExpiresAt(LocalDateTime.now().plusDays(30));
            assertEquals(1, keys.insert(key));
            assertEquals("ACTIVE", keys.selectById(key.getKeyId()).getStatus());

            SysWebhookDeadLetterMapper dead = session.getMapper(SysWebhookDeadLetterMapper.class);
            SysWebhookDeadLetter dl = new SysWebhookDeadLetter();
            dl.setTenantId("it-d0-a"); dl.setWebhookId("wh-1"); dl.setEventType("evt");
            dl.setPayload("{\"retry\":true}"); dl.setSignature("sig"); dl.setRetryCount(0);
            dl.setLastError("timeout"); dl.setCreatedAt(LocalDateTime.now());
            assertEquals(1, dead.insert(dl));
            assertEquals("{\"retry\":true}", dead.selectById(dl.getDeadId()).getPayload());

            SysClientReleaseMapper releases = session.getMapper(SysClientReleaseMapper.class);
            SysClientRelease r1 = release("it-d0-a", "desktop", "1.0.0");
            assertEquals(1, releases.insert(r1));
            SysClientRelease sameTenantDuplicate = release("it-d0-a", "desktop", "1.0.0");
            assertUnique(() -> releases.insert(sameTenantDuplicate));
            SysClientRelease otherTenant = release("it-d0-b", "desktop", "1.0.0");
            assertEquals(1, releases.insert(otherTenant), "不同租户必须允许相同 clientId/version");
        }
    }

    @Test
    void d2AndD3TablesShouldEnforceIdempotencyAndOptimisticContracts() {
        try (SqlSession session = factory.openSession(true)) {
            SysD2AiProjectionMapper projections = session.getMapper(SysD2AiProjectionMapper.class);
            SysD2AiProjection p = new SysD2AiProjection();
            p.setTenantId("it-d2"); p.setActorId(1L); p.setAction("schedule.create");
            p.setBizRef("B-1"); p.setStatus("APPLIED"); p.setPayloadJson("{\"eventId\":\"B-1\"}");
            p.setRequestKey("req-d2-1"); p.setCreatedAt(LocalDateTime.now());
            assertEquals(1, projections.insert(p));
            assertEquals("{\"eventId\":\"B-1\"}", projections.selectById(p.getId()).getPayloadJson());
            SysD2AiProjection dup = new SysD2AiProjection();
            dup.setTenantId("it-d2"); dup.setActorId(1L); dup.setAction("schedule.create");
            dup.setStatus("APPLIED"); dup.setPayloadJson("{}"); dup.setRequestKey("req-d2-1");
            dup.setCreatedAt(LocalDateTime.now());
            assertUnique(() -> projections.insert(dup));

            SysEventOutboxMapper outbox = session.getMapper(SysEventOutboxMapper.class);
            SysEventOutbox e = new SysEventOutbox();
            e.setTenantId("it-d2"); e.setEventId("evt-it-1"); e.setEventType("D2ScheduleCreated");
            e.setEventVersion("1.0.0"); e.setAggregateType("D2Schedule"); e.setAggregateId("1");
            e.setPayload("{\"eventId\":\"evt-it-1\",\"correlationId\":\"corr-1\"}");
            e.setCorrelationId("corr-1"); e.setStatus("NEW"); e.setRetryCount(0);
            e.setCreatedAt(LocalDateTime.now());
            assertEquals(1, outbox.insert(e));
            assertEquals("evt-it-1", outbox.selectById(e.getOutboxId()).getEventId());
            SysEventOutbox d3box = new SysEventOutbox();
            d3box.setTenantId("it-d3"); d3box.setEventId("evt-it-d3-1"); d3box.setEventType("D3WorkflowSaved");
            d3box.setEventVersion("1.0.0"); d3box.setAggregateType("D3Workflow"); d3box.setAggregateId("1");
            d3box.setPayload("{\"eventId\":\"evt-it-d3-1\",\"correlationId\":\"corr-d3\"}");
            d3box.setCorrelationId("corr-d3"); d3box.setStatus("NEW"); d3box.setRetryCount(0);
            d3box.setCreatedAt(LocalDateTime.now());
            assertEquals(1, outbox.insertJsonb(d3box), "D3 insertJsonb 必须兼容 text payload 列");
            assertEquals("evt-it-d3-1", outbox.selectById(d3box.getOutboxId()).getEventId());

            SysD3WorkflowModelMapper models = session.getMapper(SysD3WorkflowModelMapper.class);
            SysD3WorkflowModel m = new SysD3WorkflowModel();
            m.setTenantId("it-d3"); m.setModelKey("leave"); m.setModelName("请假流程");
            m.setVersion(1); m.setStatus("ACTIVE"); m.setOrigin("HUMAN"); m.setFormKey("f1");
            m.setModelJson("{\"steps\":[]}"); m.setStepsJson("[]"); m.setVariablesJson("[]");
            m.setRequestKey("req-d3-model-1"); m.setCreatedBy(1L);
            m.setCreatedAt(LocalDateTime.now()); m.setUpdatedAt(LocalDateTime.now());
            assertEquals(1, models.insert(m));
            SysD3WorkflowModel activeDup = new SysD3WorkflowModel();
            activeDup.setTenantId("it-d3"); activeDup.setModelKey("leave"); activeDup.setModelName("重复");
            activeDup.setVersion(2); activeDup.setStatus("ACTIVE"); activeDup.setOrigin("HUMAN"); activeDup.setFormKey("f1");
            activeDup.setModelJson("{}"); activeDup.setStepsJson("[]"); activeDup.setVariablesJson("[]");
            activeDup.setRequestKey("req-d3-model-2"); activeDup.setCreatedBy(1L);
            activeDup.setCreatedAt(LocalDateTime.now()); activeDup.setUpdatedAt(LocalDateTime.now());
            assertUnique(() -> models.insert(activeDup));

            SysD3WorkflowInstanceMapper instances = session.getMapper(SysD3WorkflowInstanceMapper.class);
            SysD3WorkflowInstance inst = new SysD3WorkflowInstance();
            inst.setTenantId("it-d3"); inst.setInstanceKey("LEAVE-001"); inst.setModelKey("leave");
            inst.setTitle("年假"); inst.setStatus("RUNNING"); inst.setStarterId(1L); inst.setCurrentAssignee(2L);
            inst.setNodesJson("[]"); inst.setRequestKey("req-d3-inst-1");
            inst.setCreatedAt(LocalDateTime.now()); inst.setUpdatedAt(LocalDateTime.now());
            assertEquals(1, instances.insert(inst));
            inst.setStatus("APPROVED"); inst.setCurrentAssignee(null); inst.setUpdatedAt(LocalDateTime.now());
            assertEquals(1, instances.updateById(inst));
            assertEquals("APPROVED", instances.selectById(inst.getId()).getStatus());

            SysD3ConfirmationMapper confirmations = session.getMapper(SysD3ConfirmationMapper.class);
            SysD3Confirmation c = new SysD3Confirmation();
            c.setTenantId("it-d3"); c.setToken("tok-it-1"); c.setAction("delete");
            c.setAggregateType("D3OfficeDocument"); c.setAggregateId("9"); c.setPayloadDigest("digest");
            c.setIssuedBy(1L); c.setStatus("ISSUED"); c.setTtlSeconds(300);
            c.setExpiresAt(LocalDateTime.now().plusMinutes(5)); c.setCreatedAt(LocalDateTime.now());
            assertEquals(1, confirmations.insert(c));
            SysD3Confirmation cdup = new SysD3Confirmation();
            cdup.setTenantId("it-d3"); cdup.setToken("tok-it-1"); cdup.setAction("delete");
            cdup.setAggregateType("D3OfficeDocument"); cdup.setAggregateId("9"); cdup.setPayloadDigest("digest");
            cdup.setStatus("ISSUED"); cdup.setTtlSeconds(300); cdup.setExpiresAt(LocalDateTime.now().plusMinutes(5));
            cdup.setCreatedAt(LocalDateTime.now());
            assertUnique(() -> confirmations.insert(cdup));
        }
    }

    @Test
    void d8GovernanceTablesShouldPersistAndEnforceSingleSettlement() {
        try (SqlSession session = factory.openSession(true)) {
            SysD8KnowledgeGovernanceMapper knowledge = session.getMapper(SysD8KnowledgeGovernanceMapper.class);
            SysD8KnowledgeGovernance k = new SysD8KnowledgeGovernance();
            k.setTenantId("it-d8"); k.setKnowledgeType("NOTE"); k.setSourceId("N-1"); k.setSourceVersion("v1");
            k.setSourceTrace("source=N-1 version=v1"); k.setVisibility("PRIVATE"); k.setOwnerId(1L);
            k.setTitle("笔记"); k.setAiSummary("摘要"); k.setStatus("DRAFT"); k.setRequestKey("req-d8-k-1");
            k.setCreatedAt(LocalDateTime.now()); k.setUpdatedAt(LocalDateTime.now());
            assertEquals(1, knowledge.insert(k));
            assertEquals("DRAFT", knowledge.selectById(k.getId()).getStatus());

            SysD8ContentGovernanceMapper content = session.getMapper(SysD8ContentGovernanceMapper.class);
            SysD8ContentGovernance c = new SysD8ContentGovernance();
            c.setTenantId("it-d8"); c.setContentType("ARTICLE"); c.setTitle("标题"); c.setSummary("摘要");
            c.setTags("tag"); c.setColumnCode("COL"); c.setStatus("DRAFT"); c.setOrigin("AI_DRAFT");
            c.setRequestKey("req-d8-c-1"); c.setCreatedBy(1L);
            c.setCreatedAt(LocalDateTime.now()); c.setUpdatedAt(LocalDateTime.now());
            assertEquals(1, content.insert(c));
            c.setStatus("PUBLISHED"); c.setUpdatedAt(LocalDateTime.now());
            assertEquals(1, content.updateById(c));

            SysD8CommunityGovernanceMapper community = session.getMapper(SysD8CommunityGovernanceMapper.class);
            SysD8CommunityGovernance cm = new SysD8CommunityGovernance();
            cm.setTenantId("it-d8"); cm.setSubjectType("POST"); cm.setSubjectId(3L); cm.setActorId(1L);
            cm.setAction("MODERATE"); cm.setStatus("APPROVED"); cm.setRiskScore(0); cm.setReason("ok");
            cm.setPointsDelta(0); cm.setRequestKey("req-d8-cm-1");
            cm.setCreatedAt(LocalDateTime.now()); cm.setUpdatedAt(LocalDateTime.now());
            assertEquals(1, community.insert(cm));
            assertEquals("APPROVED", community.selectById(cm.getId()).getStatus());

            SysD8QaGovernanceMapper qa = session.getMapper(SysD8QaGovernanceMapper.class);
            SysD8QaGovernance q = new SysD8QaGovernance();
            q.setTenantId("it-d8"); q.setQuestionId(5L); q.setAnswerId(8L); q.setAction("ADOPT");
            q.setStatus("SETTLED"); q.setBountyPoints(10); q.setAiGenerated(false);
            q.setDuplicateScore(new BigDecimal("0.100")); q.setRequestKey("req-d8-q-1"); q.setCreatedBy(1L);
            q.setCreatedAt(LocalDateTime.now()); q.setUpdatedAt(LocalDateTime.now());
            assertEquals(1, qa.insert(q));
            SysD8QaGovernance qDup = new SysD8QaGovernance();
            qDup.setTenantId("it-d8"); qDup.setQuestionId(5L); qDup.setAnswerId(9L); qDup.setAction("ADOPT");
            qDup.setStatus("SETTLED"); qDup.setBountyPoints(5); qDup.setAiGenerated(false);
            qDup.setDuplicateScore(BigDecimal.ZERO); qDup.setRequestKey("req-d8-q-2"); qDup.setCreatedBy(1L);
            qDup.setCreatedAt(LocalDateTime.now()); qDup.setUpdatedAt(LocalDateTime.now());
            assertUnique(() -> qa.insert(qDup));

            SysD8ExamGovernanceMapper exam = session.getMapper(SysD8ExamGovernanceMapper.class);
            SysD8ExamGovernance ex = new SysD8ExamGovernance();
            ex.setTenantId("it-d8"); ex.setExamId(2L); ex.setAnswerSheetId(4L); ex.setAction("REVIEW");
            ex.setStatus("REVIEWED"); ex.setAiScore(new BigDecimal("80.00"));
            ex.setHumanScore(new BigDecimal("85.00")); ex.setScoreDelta(new BigDecimal("5.00"));
            ex.setAntiCheatFlag(false); ex.setRequestKey("req-d8-ex-1"); ex.setCreatedBy(1L);
            ex.setCreatedAt(LocalDateTime.now()); ex.setUpdatedAt(LocalDateTime.now());
            assertEquals(1, exam.insert(ex));
            assertEquals(new BigDecimal("85.00"), exam.selectById(ex.getId()).getHumanScore());
        }
    }


    private static void assertUnique(org.junit.jupiter.api.function.Executable executable) {
        PersistenceException ex = assertThrows(PersistenceException.class, executable);
        Throwable t = ex;
        while (t != null) {
            if (t instanceof SQLException se && "23505".equals(se.getSQLState())) {
                return;
            }
            t = t.getCause();
        }
        fail("expected PostgreSQL unique violation (23505), but was: " + ex);
    }
    private static SysClientRelease release(String tenantId, String clientId, String version) {
        SysClientRelease r = new SysClientRelease();
        r.setTenantId(tenantId);
        r.setClientId(clientId);
        r.setVersion(version);
        r.setDownloadUrl("https://example.com/app");
        r.setSha256("abc");
        r.setGrayPercent(100);
        r.setStatus("PUBLISHED");
        r.setCreatedBy(1L);
        r.setCreatedAt(LocalDateTime.now());
        r.setPublishedAt(LocalDateTime.now());
        return r;
    }
}
