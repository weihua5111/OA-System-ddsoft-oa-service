package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.datasource.pooled.PooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.D3QueryDefinition;
import org.flowengine.system.domain.D3StudioProject;
import org.flowengine.system.domain.SysD3Confirmation;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.D3QueryDefinitionMapper;
import org.flowengine.system.mapper.D3StudioProjectMapper;
import org.flowengine.system.mapper.SysD3ConfirmationMapper;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mockStatic;

/**
 * D3 真实 PostgreSQL 集成验收：真实 SQL 执行、乐观锁并发、HITL 确认令牌、
 * AST SQL 沙箱、HMAC 回调签名、XSS/凭据防护与 Outbox 投递。
 * 仅 SaToken/Tenant 静态上下文用 mockStatic 驱动，其余全部走真实数据库。
 */
@Tag("integration")
@Tag("local")
class D3RealDbIntegrationTest {

    private static final String JDBC = setting("d3.it.jdbc", "D3_IT_JDBC",
            "jdbc:postgresql://127.0.0.1:5432/postgres");
    private static final String USER = setting("d3.it.user", "D3_IT_USER", "postgres");
    // 密码与签名密钥不写死在代码里：只从系统属性或环境变量读取，缺省则整类跳过。
    private static final String PWD = setting("d3.it.password", "D3_IT_PASSWORD", null);
    private static final String SECRET = setting("d3.it.signingSecret", "D3_IT_SIGNING_SECRET", null);
    private static final String TENANT = "D3IT";

    private static SqlSessionFactory factory;
    private static PooledDataSource ds;
    private static final ObjectMapper OM = new ObjectMapper();
    private static D3SecuritySupport SEC;

    private static String setting(String property, String env, String fallback) {
        String value = System.getProperty(property);
        if (value == null || value.isBlank()) value = System.getenv(env);
        if (value == null || value.isBlank()) return fallback;
        return value;
    }

    private static final Set<String> PERMS = new HashSet<>(List.of(
            "dataquery:manage:list", "dataquery:manage:add", "database:sql:execute",
            "studio:template:list", "studio:template:save", "workbench:file:list",
            "workbench:file:save", "oa:formTemplate:publish", "teable:base:query",
            "teable:table:add", "teable:record:add"));

    @BeforeAll
    static void initDb() {
        assumeTrue(PWD != null && SECRET != null,
                "D3 real DB integration skipped: set -Dd3.it.password / -Dd3.it.signingSecret "
                        + "or env D3_IT_PASSWORD / D3_IT_SIGNING_SECRET (credentials are never hardcoded)");
        SEC = new D3SecuritySupport(SECRET);
        ds = new PooledDataSource("org.postgresql.Driver", JDBC, USER, PWD);
        ds.setPoolMaximumActiveConnections(40);
        MybatisConfiguration cfg = new MybatisConfiguration();
        cfg.setEnvironment(new Environment("d3it", new JdbcTransactionFactory(), ds));
        GlobalConfig gc = new GlobalConfig();
        gc.setDbConfig(new GlobalConfig.DbConfig());
        GlobalConfigUtils.setGlobalConfig(cfg, gc);
        for (Class<?> mapper : List.of(D3QueryDefinitionMapper.class, D3StudioProjectMapper.class,
                org.flowengine.system.mapper.D3TeableAppMapper.class,
                SysD3ConfirmationMapper.class, SysEventOutboxMapper.class)) {
            cfg.addMapper(mapper);
        }
        factory = new MybatisSqlSessionFactoryBuilder().build(cfg);
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new com.baomidou.mybatisplus.core.MybatisConfiguration(), ""),
                D3QueryDefinition.class);
    }

    @AfterAll
    static void closeDb() {
        if (factory == null) return;
        try (SqlSession s = factory.openSession(true)) {
            s.getConnection().createStatement().execute(
                    "DELETE FROM sys_d3_confirmation WHERE tenant_id = '" + TENANT + "'");
            s.getConnection().createStatement().execute(
                    "DELETE FROM sys_event_outbox WHERE tenant_id = '" + TENANT + "'");
            s.getConnection().createStatement().execute(
                    "DELETE FROM sys_d3_query_def WHERE tenant_id = '" + TENANT + "'");
            s.getConnection().createStatement().execute(
                    "DELETE FROM sys_d3_studio_project WHERE tenant_id = '" + TENANT + "'");
            s.getConnection().createStatement().execute(
                    "DELETE FROM sys_d3_teable_app WHERE tenant_id = '" + TENANT + "'");
        } catch (Exception ignored) {
            // 清理失败不影响验收结论
        } finally {
            if (ds != null) ds.forceCloseAll();
        }
    }

    private static LoginUser loginUser() {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId(TENANT);
        u.setMenuPermission(PERMS);
        return u;
    }

    private static <T> MockedStatic<LoginHelper> authLogin() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::getLoginUser).thenReturn(loginUser());
        login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
        login.when(LoginHelper::getUserId).thenReturn(1L);
        return login;
    }

    private static MockedStatic<TenantHelper> authTenant() {
        MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class);
        tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
        return tenant;
    }

    private static D3ActionSupport support(SysEventOutboxMapper outbox) {
        return new D3ActionSupport(outbox, OM);
    }

    private static D3ActionSupport injectedSupport(SysEventOutboxMapper outbox) {
        LoginUser u = loginUser();
        return new D3ActionSupport(outbox, OM, () -> u, () -> TENANT, id -> false);
    }

    @Test
    void realDbIdempotentSaveAndOutbox() {
        try (SqlSession s = factory.openSession(true);
             MockedStatic<LoginHelper> login = authLogin();
             MockedStatic<TenantHelper> tenant = authTenant()) {
            D3QueryDefinitionMapper mapper = s.getMapper(D3QueryDefinitionMapper.class);
            SysEventOutboxMapper outbox = s.getMapper(SysEventOutboxMapper.class);
            D3QueryDefinitionActionService svc = new D3QueryDefinitionActionService(
                    mapper, support(outbox), SEC, new D3ConfirmationStore(s.getMapper(SysD3ConfirmationMapper.class), SEC));
            String req = "it-req-" + UUID.randomUUID();
            String payload = "{\"sql\":\"SELECT id FROM sys_d3_query_def LIMIT 1\"}";
            var first = svc.save("q-daily", payload, req, false);
            var second = svc.save("q-daily", payload, req, false);
            assertEquals(false, first.get("idempotent"));
            assertEquals(true, second.get("idempotent"));
            assertEquals(first.get("id"), second.get("id"));
            long cnt = mapper.selectCount(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<D3QueryDefinition>()
                    .eq("tenant_id", TENANT).eq("request_key", req));
            assertEquals(1L, cnt, "真实数据库仅应落一条幂等记录");
            long events = outbox.selectCount(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<SysEventOutbox>()
                    .eq("tenant_id", TENANT).eq("aggregate_id", String.valueOf(first.get("id"))));
            assertEquals(1L, events, "仅首次保存写 Outbox");
        }
    }

    @Test
    void realDbOptimisticLockConcurrency() throws Exception {
        Long id;
        try (SqlSession s = factory.openSession(true);
             MockedStatic<LoginHelper> login = authLogin();
             MockedStatic<TenantHelper> tenant = authTenant()) {
            org.flowengine.system.mapper.D3TeableAppMapper mapper = s.getMapper(org.flowengine.system.mapper.D3TeableAppMapper.class);
            SysEventOutboxMapper outbox = s.getMapper(SysEventOutboxMapper.class);
            D3TeableAppActionService svc = new D3TeableAppActionService(
                    mapper, support(outbox), SEC,
                    new D3ConfirmationStore(s.getMapper(SysD3ConfirmationMapper.class), SEC));
            String req = "it-conc-" + UUID.randomUUID();
            svc.save("teable-conc", "{\"fields\":[]}", req, false);
            org.flowengine.system.domain.D3TeableApp row = mapper.selectOne(
                    new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<org.flowengine.system.domain.D3TeableApp>()
                            .eq("tenant_id", TENANT).eq("request_key", req));
            id = row.getId();
        }
        int threads = 12;
        int rounds = 2;
        AtomicInteger success = new AtomicInteger();
        AtomicInteger conflict = new AtomicInteger();
        for (int r = 0; r < rounds; r++) {
            java.util.concurrent.CyclicBarrier warm = new java.util.concurrent.CyclicBarrier(threads);
            java.util.concurrent.CyclicBarrier fire = new java.util.concurrent.CyclicBarrier(threads);
            CountDownLatch done = new CountDownLatch(threads);
            for (int i = 0; i < threads; i++) {
                new Thread(() -> {
                    try (SqlSession s = factory.openSession(true)) {
                        org.flowengine.system.mapper.D3TeableAppMapper mapper = s.getMapper(org.flowengine.system.mapper.D3TeableAppMapper.class);
                        SysEventOutboxMapper outbox = s.getMapper(SysEventOutboxMapper.class);
                        warm.await(60, TimeUnit.SECONDS);
                        mapper.selectById(id); // 预热连接与 TableInfo 缓存
                        D3TeableAppActionService svc = new D3TeableAppActionService(
                                mapper, injectedSupport(outbox), SEC,
                                new D3ConfirmationStore(s.getMapper(SysD3ConfirmationMapper.class), SEC));
                        fire.await(60, TimeUnit.SECONDS);
                        try {
                            svc.act(id, "addRecord", "{\"type\":\"NUMBER\",\"value\":42}");
                            success.incrementAndGet();
                        } catch (ServiceException e) {
                            if (e.getMessage().contains("D3_VERSION_CONFLICT")) conflict.incrementAndGet();
                        }
                    } catch (Exception ignored) {
                        // 非版本冲突异常不计入成功
                    } finally {
                        done.countDown();
                    }
                }).start();
            }
            // 屏障与计数均设上界：任一线程因连接池耗尽等环境原因未能到达屏障时，
            // 本用例必须以断言失败结束，而不是让整个 Maven 阶段永久挂起（共享环境下曾两次发生）。
            assertTrue(done.await(180, TimeUnit.SECONDS), "并发线程未在 180s 内全部结束（疑似连接池耗尽导致屏障断裂）");
        }
        assertTrue(conflict.get() >= 1, "高并发下乐观锁应检出至少一次版本冲突");
        assertTrue(success.get() >= 1, "至少应有一个请求成功推进版本");
        assertEquals(threads * rounds, success.get() + conflict.get(), "每个请求要么成功要么版本冲突");
        try (SqlSession s = factory.openSession(true)) {
            org.flowengine.system.domain.D3TeableApp finalRow = s.getMapper(org.flowengine.system.mapper.D3TeableAppMapper.class).selectById(id);
            assertEquals(1 + success.get(), finalRow.getVersion(),
                    "最终版本应等于初始版本加成功次数（无丢失更新）");
        }
    }

    @Test
    void realDbHitlConfirmTokenOnceAndBound() {
        try (SqlSession s = factory.openSession(true)) {
            SysD3ConfirmationMapper mapper = s.getMapper(SysD3ConfirmationMapper.class);
            D3ConfirmationStore store = new D3ConfirmationStore(mapper, SEC);
            String digest = SEC.confirmDigest("execute", "D3QueryDefinition", "42", "{\"sql\":\"SELECT 1\"}");
            SysD3Confirmation issued = store.issue(TENANT, "execute", "D3QueryDefinition", "42", digest, 1L, 300);
            assertNotNull(issued.getToken());
            store.consume(TENANT, issued.getToken(), "execute", "D3QueryDefinition", "42", digest, 1L);
            assertThrows(ServiceException.class, () ->
                    store.consume(TENANT, issued.getToken(), "execute", "D3QueryDefinition", "42", digest, 1L));
            SysD3Confirmation other = store.issue(TENANT, "execute", "D3QueryDefinition", "42", digest, 1L, 300);
            assertThrows(ServiceException.class, () ->
                    store.consume(TENANT, other.getToken(), "execute", "D3QueryDefinition", "42", "tampered-digest", 1L));
        }
    }

    @Test
    void astSqlSandboxBlocksBypasses() {
        assertDoesNotThrow(() -> SEC.assertReadOnlySelect("SELECT id FROM sys_d3_query_def WHERE tenant_id = 'x' LIMIT 10"));
        for (String bad : List.of(
                "DELETE FROM sys_d3_query_def",
                "SELECT 1; DROP TABLE t",
                "SELECT * INTO new_table FROM t",
                "WITH x AS (SELECT 1) SELECT * FROM x",
                "SELECT pg_sleep(10)",
                "SELECT 1 FOR UPDATE",
                "INSERT INTO t VALUES (1)")) {
            assertThrows(ServiceException.class, () -> SEC.assertReadOnlySelect(bad), "应拒绝: " + bad);
        }
    }

    @Test
    void hmacCallbackSignatureAndXssAndCredential() {
        long ts = System.currentTimeMillis() / 1000;
        String sign = SEC.sign(SEC.callbackCanonical(TENANT, "doc-1", "10", "1", ts, "nonce-1"));
        assertTrue(SEC.verifyCallback(TENANT, "doc-1", "10", "1", ts, "nonce-1", sign));
        assertFalse(SEC.verifyCallback(TENANT, "doc-1", "10", "1", ts, "nonce-1", "deadbeef"));
        assertFalse(SEC.verifyCallback(TENANT, "doc-1", "10", "1", ts - 9999, "nonce-1", sign));

        for (String xss : List.of(
                "{\"html\":\"<script>alert(1)</script>\"}",
                "{\"html\":\"<ScRiPt>alert(1)</ScRiPt>\"}",
                "{\"html\":\"&#x3c;script&#x3e;alert(1)\"}",
                "{\"html\":\"<img src=x onerror=alert(1)>\"}",
                "{\"html\":\"&#x6a;avascript:alert(1)\"}")) {
            try {
                com.fasterxml.jackson.databind.JsonNode node = OM.readTree(xss);
                assertThrows(ServiceException.class, () -> SEC.assertNoUnsafeHtml(node, "D3_XSS_BLOCKED"),
                        "应拦截 XSS: " + xss);
            } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
                fail(e);
            }
        }
        assertTrue(SEC.containsPlaintextCredential("{\"token\":\"abc\"}"));
        assertTrue(SEC.containsPlaintextCredential("{\"apiKey\":\"abc\"}"));
        assertFalse(SEC.containsPlaintextCredential("{\"title\":\"hello\"}"));
    }

    @Test
    void realDbOutboxDispatcherSkipLocked() throws Exception {
        try (SqlSession s = factory.openSession(true)) {
            SysEventOutboxMapper outbox = s.getMapper(SysEventOutboxMapper.class);
            s.getConnection().createStatement().execute(
                    "DELETE FROM sys_event_outbox WHERE tenant_id = '" + TENANT + "' AND status = 'NEW'");
            SysEventOutbox e = new SysEventOutbox();
            e.setTenantId(TENANT);
            e.setEventId(UUID.randomUUID().toString());
            e.setEventType("D3IntegrationTest");
            e.setEventVersion("1.0.0");
            e.setAggregateType("D3IntegrationTest");
            e.setAggregateId("1");
            e.setPayload("{}");
            e.setStatus("NEW");
            e.setRetryCount(0);
            // selectDueForDispatch 全局按 created_at 升序取前 N 条（不按租户过滤），库中可能存在其他租户的
            // 历史 NEW 事件；使用固定更早时间保证本用例事件必在批次内，断言只针对本用例自己插入的行。
            e.setCreatedAt(java.time.LocalDateTime.of(2000, 1, 1, 0, 0));
            outbox.insertJsonb(e);
            D3OutboxDispatcher dispatcher = new D3OutboxDispatcher(outbox, new D3OutboxDispatcher.NoopD3OutboxSink());
            int done = dispatcher.dispatchBatch(10);
            assertTrue(done >= 1, "Outbox 应至少投递一条待处理事件");
            SysEventOutbox after = outbox.selectById(e.getOutboxId());
            assertEquals("PUBLISHED", after.getStatus());
        }
    }
}
