package org.flowengine.database.service.impl;

import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import org.flowengine.database.config.DynamicDataSourceRegistry;
import org.flowengine.database.domain.entity.DatabaseConnection;
import org.flowengine.database.mapper.DatabaseConnMapper;
import org.flowengine.database.security.DatabasePasswordEncryptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;

/**
 * 20261015-chenweihua: FE5.4 验收 1/2/3 的运行态取证。
 *
 * <p><b>为什么需要这个测试</b>：验收第 3 条「删连接 → HikariCP 连接数归零」是<b>运行态观测</b>，
 * 编译过、单测过都证不了 —— 必须有一个<b>真实的 HikariCP 池</b>：先跑出连接，
 * 再观测 {@code removeDataSource} 之后连接真的归零。此前这条一直挂「需重启后端人工看」，
 * 于是成了没人复验的悬空项。</p>
 *
 * <p><b>怎么做到不需要外部数据库</b>：注册表自己造池（
 * {@link DynamicDataSourceRegistry#getOrCreateDataSource}），这里用 H2 内存库当目标库，
 * 池是标准 HikariDataSource，连接数走 {@link HikariPoolMXBean} 权威口径 ——
 * 与线上用 MySQL/PostgreSQL 时是同一条代码路径、同一个观测点，只是目标库换成内存库。</p>
 *
 * <p><b>为什么用 spy 桩掉 removeById / updateById / getConnectionById</b>：
 * 本测试要验证的是「删除/更新成功后<b>数据源何时被摘除</b>」这条时序，
 * 与 SQL 本身无关。桩掉持久化调用后，事务、afterCommit、removeDataSource、
 * hikariDs.close() 全是真实代码，覆盖的正是 FE5.4 出缺陷的那一段。</p>
 *
 * <p>标 {@code @Tag("dev")} + {@code @Tag("local")}：本测试不依赖任何外部数据库
 * （H2 内存库），因此也放进默认 gate（默认 profile 是 local），
 * 避免再出现「只有 -Pdev 才跑、日常构建看不见」的护栏。</p>
 */
@Tag("dev")
@Tag("local")
@DisplayName("FE5.4｜删除/更新连接后数据源的摘除时序")
class DatabaseConnEvictionTest {

    /** 用一个雪花量级的 ID，避免与 H2 自增列或其他用例撞 key */
    private static final long CONN_ID = 2109975688404418561L;

    private static final String H2_URL = "jdbc:h2:mem:fe54_eviction;DB_CLOSE_DELAY=-1";

    private DynamicDataSourceRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new DynamicDataSourceRegistry();
    }

    // ==================== 工具 ====================

    /** 走注册表自己的创建路径造一个真实 HikariCP 池（目标库 = H2 内存库） */
    private DataSource createRealPool() {
        return registry.getOrCreateDataSource(
                DynamicDataSourceRegistry.keyOf(CONN_ID),
                H2_URL,
                "sa",
                "",
                "org.h2.Driver",
                5,
                30_000L,
                30_000L);
    }

    /** 主动取还一次连接，把池从「未启动」推到「已启动」——否则 getHikariPoolMXBean() 是 null */
    private void warmUp(DataSource ds) throws Exception {
        try (var ignored = ds.getConnection()) {
            // 只借还一次即可触发池按 minimumIdle 建连
        }
    }

    private int totalConnections(HikariDataSource ds) {
        HikariPoolMXBean bean = ds.getHikariPoolMXBean();
        return bean == null ? 0 : bean.getTotalConnections();
    }

    /**
     * 用 spy 桩掉持久化调用，保留 deleteConnection/updateConnection 的真实实现。
     *
     * @param updateMode true = 按「更新」场景准备（额外桩 getConnectionById），false = 删除场景
     */
    private DatabaseConnServiceImpl newService(boolean updateMode) {
        DatabasePasswordEncryptor encryptor = new DatabasePasswordEncryptor("fe54-test-key", false);
        DatabaseConnServiceImpl real = new DatabaseConnServiceImpl(encryptor, registry);
        // baseMapper 是 CrudRepository 的 protected 字段；桩掉 removeById/updateById 后它不会被用到，
        // 仍塞个 mock 兜底，避免将来有人取消桩时炸 NPE 而不是炸一个清晰的断言。
        ReflectionTestUtils.setField(real, "baseMapper", mock(DatabaseConnMapper.class));

        DatabaseConnServiceImpl service = spy(real);
        doReturn(true).when(service).removeById(CONN_ID);
        if (updateMode) {
            doReturn(existingConnection()).when(service).getConnectionById(CONN_ID);
            doReturn(true).when(service).updateById(any(DatabaseConnection.class));
        }
        return service;
    }

    /** 库里已存在的那一行：空密码（跳过加密分支）+ 已有 jdbcUrl（跳过 buildJdbcUrl） */
    private DatabaseConnection existingConnection() {
        DatabaseConnection existing = new DatabaseConnection();
        existing.setId(CONN_ID);
        existing.setPassword("");
        existing.setJdbcUrl(H2_URL);
        existing.setIsDefault(0);
        return existing;
    }

    /** 前端提交的变更：换了 jdbcUrl，模拟「改了连接地址」 */
    private DatabaseConnection changedConnection() {
        DatabaseConnection changed = new DatabaseConnection();
        changed.setId(CONN_ID);
        changed.setPassword("");
        changed.setJdbcUrl("jdbc:h2:mem:fe54_eviction_moved;DB_CLOSE_DELAY=-1");
        changed.setIsDefault(0);
        return changed;
    }

    /** 真实事务模板：让 TransactionSynchronizationManager.isSynchronizationActive() 为 true，afterCommit 才会触发 */
    private TransactionTemplate newTxTemplate() {
        DriverManagerDataSource txDs = new DriverManagerDataSource(H2_URL, "sa", "");
        return new TransactionTemplate(new DataSourceTransactionManager(txDs));
    }

    // ==================== 验收 1：建连接 ====================

    @Test
    @DisplayName("验收1｜建连接 → 真实 HikariCP 池建立并持有连接")
    void createConnectionBuildsRealPool() throws Exception {
        DataSource ds = createRealPool();
        warmUp(ds);

        Map<String, Object> metrics = registry.getPoolMetrics(DynamicDataSourceRegistry.keyOf(CONN_ID));
        assertEquals(Boolean.TRUE, metrics.get("available"), "注册表里必须能查到该数据源");
        assertEquals("HikariCP", metrics.get("driver"), "必须是 HikariCP 池，否则后面观测的口径不对");
        assertTrue((Integer) metrics.get("totalConnections") > 0,
                "池必须真的建出连接 —— 没有这个前置量，「归零」就没有对照");
        assertEquals((Integer) metrics.get("totalConnections"), (Integer) metrics.get("idleConnections"),
                "借还之后连接应回到 idle，说明连接是真的、可复用的");
    }

    // ==================== 验收 3：删连接 → 连接数归零 ====================

    @Test
    @DisplayName("验收3｜删连接 → HikariCP 连接数归零（afterCommit 后 close）")
    void deleteConnectionClosesPool() throws Exception {
        HikariDataSource hikari = (HikariDataSource) createRealPool();
        warmUp(hikari);
        int before = totalConnections(hikari);
        assertTrue(before > 0, "前置条件：删除前池里得有连接");

        DatabaseConnServiceImpl service = newService(false);
        String key = DynamicDataSourceRegistry.keyOf(CONN_ID);

        newTxTemplate().executeWithoutResult(status -> {
            assertTrue(service.deleteConnection(CONN_ID), "删除应成功");
            assertTrue(registry.hasDataSource(key),
                    "🔴 事务提交前池必须还在：close() 会真断 TCP 连接，属事务内禁止的阻塞 I/O（规范 §3.1）");
        });

        assertFalse(registry.hasDataSource(key), "提交后注册表必须摘除该数据源");
        assertTrue(hikari.isClosed(), "HikariDataSource 必须被 close，否则目标库的连接一直挂着（连接泄漏）");
        assertEquals(0, totalConnections(hikari), "删除后连接数必须归零，而不是等 idleTimeout 慢慢回收");
        assertEquals(0, registry.getDataSourceCount(), "注册表应为空");

        Map<String, Object> after = registry.getPoolMetrics(key);
        assertFalse(Boolean.TRUE.equals(after.get("available")), "删除后该 key 不应再有可用连接池");
    }

    @Test
    @DisplayName("反面对照｜事务回滚后池必须保留（不许出现「池已关、行还在」）")
    void rollbackKeepsPool() throws Exception {
        HikariDataSource hikari = (HikariDataSource) createRealPool();
        warmUp(hikari);

        DatabaseConnServiceImpl service = newService(false);
        String key = DynamicDataSourceRegistry.keyOf(CONN_ID);

        newTxTemplate().executeWithoutResult(status -> {
            assertTrue(service.deleteConnection(CONN_ID));
            status.setRollbackOnly();
        });

        assertTrue(registry.hasDataSource(key),
                "回滚后连接行还在，池必须一起留着 —— 提前关池就会出现「池已关、行还在」的错配窗口");
        assertFalse(hikari.isClosed(), "回滚不得触发热连接的关闭");
    }

    @Test
    @DisplayName("无事务时直接执行（补偿路径语义一致）")
    void withoutTransactionEvictsImmediately() throws Exception {
        DataSource ds = createRealPool();
        warmUp(ds);
        String key = DynamicDataSourceRegistry.keyOf(CONN_ID);

        DatabaseConnServiceImpl service = newService(false);
        // 不在 TransactionTemplate 里调：isSynchronizationActive() 为 false，应走同步分支
        assertTrue(service.deleteConnection(CONN_ID));

        assertFalse(registry.hasDataSource(key), "无活跃事务时必须立即摘除，不能静默跳过");
        assertTrue(((HikariDataSource) ds).isClosed());
    }

    // ==================== 验收 2：改连接信息 ====================

    @Test
    @DisplayName("验收2｜改连接信息 → 旧连接池作废（否则换了密码/地址仍走旧池）")
    void updateConnectionEvictsStalePool() throws Exception {
        HikariDataSource hikari = (HikariDataSource) createRealPool();
        warmUp(hikari);
        assertTrue(totalConnections(hikari) > 0, "前置条件：旧池已在跑");

        DatabaseConnServiceImpl service = newService(true);
        String key = DynamicDataSourceRegistry.keyOf(CONN_ID);

        newTxTemplate().executeWithoutResult(status ->
                assertTrue(service.updateConnection(changedConnection(), "fe54-tester"), "更新应成功"));

        assertFalse(registry.hasDataSource(key),
                "🔴 更新后旧池必须作废，否则下次查询仍用旧连接池 —— 「改了连接信息不生效」正是验收第 2 条要堵的");
        assertTrue(hikari.isClosed(), "旧池必须关闭");
        assertNotNull(registry.getPoolMetrics(key).get("error"),
                "旧 key 应被标记为不可用，前端才能把连接显示成需要重连");
    }

    @Test
    @DisplayName("验收2｜更新失败时不动连接池（没改成功就不许把别人的池关掉）")
    void failedUpdateKeepsPool() throws Exception {
        HikariDataSource hikari = (HikariDataSource) createRealPool();
        warmUp(hikari);

        DatabasePasswordEncryptor encryptor = new DatabasePasswordEncryptor("fe54-test-key", false);
        DatabaseConnServiceImpl real = new DatabaseConnServiceImpl(encryptor, registry);
        ReflectionTestUtils.setField(real, "baseMapper", mock(DatabaseConnMapper.class));
        DatabaseConnServiceImpl service = spy(real);
        doReturn(existingConnection()).when(service).getConnectionById(CONN_ID);
        doReturn(false).when(service).updateById(any(DatabaseConnection.class));

        String key = DynamicDataSourceRegistry.keyOf(CONN_ID);
        newTxTemplate().executeWithoutResult(status ->
                assertFalse(service.updateConnection(changedConnection(), "fe54-tester"), "更新应失败"));

        assertTrue(registry.hasDataSource(key), "updateById 返回 false 时不许摘池");
        assertFalse(hikari.isClosed());
    }
}
