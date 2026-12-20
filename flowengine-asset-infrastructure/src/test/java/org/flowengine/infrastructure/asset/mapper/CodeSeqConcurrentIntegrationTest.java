package org.flowengine.infrastructure.asset.mapper;

import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.flowengine.asset.domain.model.entity.CodeSeq;
import org.flowengine.asset.domain.repository.impl.CodeSeqRepositoryImpl;
import org.flowengine.asset.domain.service.CodeSeqPolicy;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.infrastructure.asset.persistence.CodeSeqPO;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 真实 PG 并发出号集成测试。20261219-chenweihua：旧的 AtomicLong 测试只验证纯渲染线程安全，
 * 这里装配生产 CodeSeqMapper 与仓储，走 UPDATE 冲突 → ON CONFLICT 补插 → 重试的真实路径，
 * 用来锁住此前 catch(DuplicateKeyException) 导致 PG 事务中止却未被发现的回归。
 */
@Tag("dev")
class CodeSeqConcurrentIntegrationTest {

    private static final int N = 32;
    private static final String TENANT = "it-tenant";
    private static PgTestSupport db;
    private static SqlSessionFactory factory;

    @BeforeAll
    static void start() throws Exception {
        db = PgTestSupport.start();
        factory = db.factory();
        System.out.println("[CodeSeqConcurrentIT] backend=" + db.mode());
    }

    @AfterAll
    static void stop() {
        if (db != null) {
            db.close();
        }
    }

    @Test
    void firstConcurrentCreationProducesNoDuplicateAndNoAbort() throws Exception {
        CodeSeq seed = seed("first-" + UUID.randomUUID(), 1_000_000L);
        List<Long> values = runConcurrent(seed, N);
        assertEquals(N, values.size(), "每个线程都应拿到号");
        assertEquals(N, new HashSet<>(values).size(), "首次并发建号段出现重号");
        List<Long> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        for (int i = 0; i < N; i++) {
            assertEquals(i + 1L, sorted.get(i), "号段应从 1 连续递增");
        }
        assertEquals(1, countRows(seed.getScopeKey()), "同一 scope 只能有一行号段");
    }

    @Test
    void existingSegmentConcurrentAdvanceIsContinuous() throws Exception {
        CodeSeq seed = seed("exist-" + UUID.randomUUID(), 1_000_000L);
        insertSeedRow(seed, 0L);
        List<Long> values = runConcurrent(seed, N);
        assertEquals(N, new HashSet<>(values).size(), "已有号段并发推进出现重号");
        List<Long> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        for (int i = 0; i < N; i++) {
            assertEquals(i + 1L, sorted.get(i), "已有号段应连续推进到 N");
        }
    }

    @Test
    void exhaustedSegmentStopsIssuingCodes() throws Exception {
        CodeSeq seed = seed("exhaust-" + UUID.randomUUID(), 5L);
        insertSeedRow(seed, 5L);
        // 20261219-chenweihua：上限已达时 UPDATE 条件 current < max 不成立，必须返回 0 行，
        // 否则就是"成功但悄悄截断"的沉默逻辑错误。
        try (SqlSession session = factory.openSession(false)) {
            CodeSeqMapper mapper = session.getMapper(CodeSeqMapper.class);
            assertEquals(0, mapper.nextCode(TENANT, seed.getScopeKey(), 5L), "耗尽后 UPDATE 不应影响任何行");
            session.rollback();
        }
        ServiceException ex = assertThrows(ServiceException.class, () -> runSingle(seed),
                "耗尽后仓储重试耗尽必须拒绝出号");
        assertTrue(ex.getMessage().contains("ASSET_008"), "耗尽错误码应为 ASSET_008");
        assertThrows(ServiceException.class, () -> CodeSeqPolicy.assertNotExhausted(6L, 5L),
                "领域策略应对越界值抛异常");
        assertEquals(5L, currentOf(seed.getScopeKey()), "耗尽后 current 不应被推进");
    }

    private static CodeSeq seed(String scope, long max) {
        CodeSeq c = new CodeSeq();
        c.setTenantId(TENANT);
        c.setScopeKey(scope);
        c.setRuleId(1L);
        c.setCurrent(0L);
        c.setMaxValue(max);
        return c;
    }

    private void insertSeedRow(CodeSeq seed, long current) {
        try (SqlSession session = factory.openSession(false)) {
            CodeSeqMapper mapper = session.getMapper(CodeSeqMapper.class);
            CodeSeqPO po = new CodeSeqPO();
            po.setId(SnowflakeIdUtils.nextId());
            po.setTenantId(TENANT);
            po.setScopeKey(seed.getScopeKey());
            po.setRuleId(seed.getRuleId());
            po.setCurrent(current);
            po.setMaxValue(seed.getMaxValue());
            po.setDelFlag("0");
            po.setRevision(0);
            po.setCreateTime(LocalDateTime.now());
            mapper.insertIfAbsent(po);
            session.commit();
        }
    }

    // 20261219-chenweihua：单次 nextValue 必须包在独立事务里（行锁保持到 commit 才有原子性），
    // 与生产 @Transactional 边界一致；autoCommit 会让 UPDATE 与 SELECT 分离导致假重号。
    private long runSingle(CodeSeq seed) {
        try (SqlSession session = factory.openSession(false)) {
            CodeSeqMapper mapper = session.getMapper(CodeSeqMapper.class);
            long v = new CodeSeqRepositoryImpl(mapper).nextValue(seed);
            session.commit();
            return v;
        }
    }

    private List<Long> runConcurrent(CodeSeq seed, int n) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(n);
        CountDownLatch ready = new CountDownLatch(n);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Long>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < n; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    return runSingle(seed);
                }));
            }
            assertTrue(ready.await(30, TimeUnit.SECONDS), "线程未在 30s 内就绪");
            start.countDown();
            List<Long> values = new ArrayList<>();
            for (Future<Long> f : futures) {
                try {
                    values.add(f.get(60, TimeUnit.SECONDS));
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause();
                    throw new AssertionError("并发出号线程异常（检查是否 current transaction is aborted）: "
                            + (cause == null ? e.getMessage() : cause.getMessage()), cause);
                }
            }
            return values;
        } finally {
            pool.shutdownNow();
        }
    }

    private int countRows(String scope) throws Exception {
        try (Connection c = DriverManager.getConnection(db.jdbcUrl(), db.username(), db.password());
             PreparedStatement ps = c.prepareStatement(
                     "SELECT count(*) FROM fe_asset_code_seq WHERE tenant_id=? AND scope_key=?")) {
            ps.setString(1, TENANT);
            ps.setString(2, scope);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private long currentOf(String scope) throws Exception {
        try (Connection c = DriverManager.getConnection(db.jdbcUrl(), db.username(), db.password());
             PreparedStatement ps = c.prepareStatement(
                     "SELECT current FROM fe_asset_code_seq WHERE tenant_id=? AND scope_key=?")) {
            ps.setString(1, TENANT);
            ps.setString(2, scope);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }
}
