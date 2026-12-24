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

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** D1 生产级硬化：真实 PostgreSQL DDL + MyBatis-Plus Mapper 集成测试。 */
@Tag("it")
@Tag("postgres")
class D1KernelPostgresIT {
    private static SqlSessionFactory factory;
    private static PGSimpleDataSource ds;

    @BeforeAll
    static void setUp() throws Exception {
        String url = System.getenv("D1_IT_DB_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(), "D1_IT_DB_URL 未设置，跳过 PostgreSQL 集成测试");
        ds = new PGSimpleDataSource();
        ds.setUrl(url);
        ds.setUser(System.getenv().getOrDefault("D1_IT_DB_USER", "postgres"));
        ds.setPassword(System.getenv().getOrDefault("D1_IT_DB_PASSWORD", "it"));
        List<Path> migrations;
        try (var stream = Files.list(Path.of("script/ddl/postgresql/migrations"))) {
            migrations = stream.filter(p -> {
                String n = p.getFileName().toString();
                return n.startsWith("V202701") && n.endsWith(".sql");
            }).sorted().toList();
        }
        assertFalse(migrations.isEmpty(), "D1 migrations not found");
        try (Connection c = ds.getConnection(); Statement st = c.createStatement()) {
            for (Path m : migrations) st.execute(Files.readString(m));
        }
        MybatisConfiguration cfg = new MybatisConfiguration();
        cfg.setMapUnderscoreToCamelCase(true);
        cfg.setEnvironment(new Environment("d1-it", new JdbcTransactionFactory(), ds));
        factory = new MybatisSqlSessionFactoryBuilder().build(cfg);
    }

    @Test
    void evalOpsTablesShouldEnforceUniqueCodeAndPersistJsonb() {
        try (SqlSession session = factory.openSession(true)) {
            SysEvalSuiteMapper suites = session.getMapper(SysEvalSuiteMapper.class);
            SysEvalSuite s = new SysEvalSuite();
            s.setTenantId("it-tenant"); s.setCode("suite-it-1"); s.setName("Golden");
            s.setTargetType("MODEL"); s.setTargetVersion("1.0.0");
            s.setCasesJson("[{\"id\":\"c1\",\"expected\":\"a\",\"actual\":\"a\"}]");
            s.setGateThreshold(new BigDecimal("0.9000")); s.setCreatedAt(LocalDateTime.now());
            assertEquals(1, suites.insert(s));
            assertNotNull(s.getSuiteId());
            SysEvalSuite dup = new SysEvalSuite();
            dup.setTenantId("it-tenant"); dup.setCode("suite-it-1"); dup.setTargetType("MODEL");
            dup.setCasesJson("[]"); dup.setGateThreshold(new BigDecimal("0.9"));
            assertThrows(RuntimeException.class, () -> suites.insert(dup));
            SysEvalRunMapper runs = session.getMapper(SysEvalRunMapper.class);
            SysEvalRun r = new SysEvalRun();
            r.setTenantId("it-tenant"); r.setSuiteCode("suite-it-1"); r.setTargetType("MODEL"); r.setTargetVersion("1.0.0");
            r.setStatus("PASSED"); r.setScore(new BigDecimal("1.0000")); r.setGatePassed(true);
            r.setReportJson("{\"total\":1}"); r.setFailuresJson("[]"); r.setCreatedAt(LocalDateTime.now());
            assertEquals(1, runs.insert(r));
            assertNotNull(r.getRunId());
            assertEquals("{\"total\":1}", runs.selectById(r.getRunId()).getReportJson());
        }
    }

    @Test
    void releaseAndEvolutionTablesShouldPersistState() {
        try (SqlSession session = factory.openSession(true)) {
            SysReleasePlanMapper plans = session.getMapper(SysReleasePlanMapper.class);
            SysReleasePlan p = new SysReleasePlan();
            p.setTenantId("it-tenant"); p.setTargetType("PROMPT"); p.setTargetCode("p1");
            p.setBaselineVersion("1.0.0"); p.setCandidateVersion("1.1.0"); p.setStatus("SHADOW");
            p.setShadowPercent(10); p.setGrayPercent(0); p.setBaselineMetrics("{\"errorRate\":0.01}");
            p.setCandidateMetrics("{\"errorRate\":0.01}"); p.setAutoRollbackThreshold(new BigDecimal("0.1"));
            p.setRollbackDueAt(LocalDateTime.now().plusMinutes(5)); p.setCreatedAt(LocalDateTime.now()); p.setUpdatedAt(LocalDateTime.now());
            assertEquals(1, plans.insert(p));
            assertNotNull(p.getPlanId());
            assertEquals("SHADOW", plans.selectById(p.getPlanId()).getStatus());
            SysEvolutionProposalMapper props = session.getMapper(SysEvolutionProposalMapper.class);
            SysEvolutionProposal e = new SysEvolutionProposal();
            e.setTenantId("it-tenant"); e.setTargetType("PROMPT"); e.setTargetCode("p1");
            e.setProposalJson("{\"change\":\"tune\"}"); e.setSecurityPolicyTouched(false); e.setStatus("PENDING");
            e.setCreatedAt(LocalDateTime.now()); e.setUpdatedAt(LocalDateTime.now());
            assertEquals(1, props.insert(e));
            assertNotNull(e.getProposalId());
        }
    }

    @Test
    void promptSkillAndUiSchemaShouldRoundTripRealColumns() {
        try (SqlSession session = factory.openSession(true)) {
            SysPromptSkillMapper prompts = session.getMapper(SysPromptSkillMapper.class);
            SysPromptSkill p = new SysPromptSkill();
            p.setTenantId("it-tenant"); p.setCode("p1"); p.setName("Prompt"); p.setKind("PROMPT");
            p.setVersion("1.0.0"); p.setContent("hello"); p.setEvalSuite("s1"); p.setEvalStatus("PENDING");
            p.setEvalScore(BigDecimal.ZERO); p.setTrafficPercent(0); p.setStatus("DRAFT"); p.setChecksum("abc");
            p.setCreatedBy(1L); p.setCreatedAt(LocalDateTime.now()); p.setUpdatedAt(LocalDateTime.now());
            assertEquals(1, prompts.insert(p));
            assertNotNull(p.getPsId());
            assertEquals("hello", prompts.selectById(p.getPsId()).getContent());

            SysUiSchemaViewMapper views = session.getMapper(SysUiSchemaViewMapper.class);
            SysUiSchemaView v = new SysUiSchemaView();
            v.setTenantId("it-tenant"); v.setName("view"); v.setSchemaJson("{\"component\":\"page\",\"children\":[]}");
            v.setVersion(1); v.setStatus("PUBLISHED"); v.setOwner(1L); v.setPinned(false);
            v.setShareAclJson("{\"public\":false}"); v.setInvalidated(false); v.setFallbackRoute("/workai/legacy");
            v.setCreatedAt(LocalDateTime.now()); v.setUpdatedAt(LocalDateTime.now());
            assertEquals(1, views.insert(v));
            assertNotNull(v.getViewId());
            assertEquals("PUBLISHED", views.selectById(v.getViewId()).getStatus());
        }
    }
}
