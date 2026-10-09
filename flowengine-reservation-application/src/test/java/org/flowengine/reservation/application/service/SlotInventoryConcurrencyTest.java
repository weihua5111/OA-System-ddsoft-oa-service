package org.flowengine.reservation.application.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 时段库存并发压测：50 线程抢 10 个名额，断言恰好 10 个成功。
 * 20261007-chenweihua：防超卖唯一可信的验证方式。
 *
 * <p><b>为什么必须连真库跑</b>：防超卖是「数据库行锁 + 单条条件更新」的性质。
 * 用内存替身/mock 跑，测的是「我写的替身对不对」，与真实语义无关——
 * 替身天然没有行锁，测一百遍也不会超卖，反而给人虚假的安全感。
 * 必须让 50 个线程各自持有独立连接同时打同一条 UPDATE，才能验证加锁是否生效。
 *
 * <p><b>为什么用 CountDownLatch 而不是线程池默认调度</b>：
 * 线程池默认是「任务提交即执行」，50 个任务里前面的可能已经跑完，
 * 后面的才开始，根本没有重叠。startGate 让所有线程在同一时刻放行，
 * 争抢才真的发生在这个时刻。
 *
 * <p><b>踩过的两个坑，写在这里免得下次再踩</b>：
 * <ol>
 *   <li>先写过一版「起 50 个psql 进程各跑一条 UPDATE」的 shell 压测，
 *       结果条件更新与先查后写<b>都</b>恰好 10——因为拉起 50 个进程的开销有上百毫秒，
 *       请求实际是错开的。对照组没超卖才暴露了这一点。
 *       换成 JDBC + 线程池 + 独立连接后才测出真实的 11。</li>
 *   <li>把「子查询读余量」写进同一条 UPDATE 的 WHERE 里<b>也不会超卖</b>：
 *       PG 在 READ COMMITTED 下拿到行锁后会用最新行版本重估条件（EvalPlanQual），
 *       容量不足的行最终仍被过滤。要复现事故必须用两条独立语句，照业务代码的样子来。</li>
 * </ol>
 *
 * <p>标 {@code @Tag("local")}：需要真实PG 连接，
 * 跑法 {@code mvn -o -Plocal -pl <domain>,<infrastructure>,<application> test}。
 */
@Tag("local")
@DisplayName("时段库存并发防超卖压测")
class SlotInventoryConcurrencyTest {

    private static final String URL = System.getProperty("rsv.test.db.url",
            "jdbc:postgresql://localhost:5432/postgres");
    private static final String USER = System.getProperty("rsv.test.db.user", "postgres");
    private static final String PASSWORD = System.getProperty("rsv.test.db.password", "1258zaq");

    /** 用固定的高位ID，避免与真实数据冲突，且便于压测后清理 */
    private static final long SERVICE_ID = 900000000000000001L;
    private static final long SLOT_ID = 900000000000000101L;
    private static final int THREADS = 50;
    private static final int CAPACITY = 10;

    /**
     * 生产代码 FeRsvSlotMapper#reserve 用的那条 SQL，逐字一致。
     * 刻意不在此测试里调用 Mapper：走MyBatis 需要整个 Spring 上下文，
     * 而本测试要验证的是「这条 SQL 在并发下是否成立」，与框架无关。
     * 写成常量而非内联，是为了让改 SQL 时测试能立刻暴露差异。
     *
     * <p>20261009-audit：容量谓词由 {@code booked_count + 1 <= capacity}
     * 改为 {@code capacity - booked_count - locked_count >= 1}（与 reserveAll 同口径，
     * 占用不得吃掉锁定中的名额）。本常量随同步更新，否则本压测验的就不是线上那条语句了。
     */
    private static final String RESERVE_SQL =
            "UPDATE fe_rsv_slot SET booked_count = booked_count + 1, version = version + 1, "
                    + "update_time = NOW() WHERE id = ? AND del_flag = '0' AND status = 'open' "
                    + "AND capacity - booked_count - locked_count >= 1";

    /**
     * 对照组：真正的「先查后写」错误写法——两条独立语句。
     * 20261007-chenweihua：这一段不是多余，是本测试的<b>有效性证明</b>——
     * 若连它都不超卖，说明 50 个线程根本没形成真实并发，
     * 那么「条件更新不超卖」的 PASS 结论就是假阳性，测试本身没有意义。
     *
     * <p><b>为什么必须是两条语句而不是一条带容量条件的 UPDATE</b>：
     * 实测把「子查询读余量」写进同一条 UPDATE 的 WHERE 里<b>不会超卖</b>——
     * PG 在 READ COMMITTED 下拿到行锁后会用最新行版本重估条件
     * （EvalPlanQual），容量不足的行最终仍被过滤掉。
     * 所以要复现真实事故，必须照业务代码的样子来：
     * 先一条无锁 SELECT 读余量，在 Java 里判断，再发一条<b>不带容量条件</b>的 UPDATE。
     */
    private static final String SELECT_REMAIN_SQL =
            "SELECT capacity - booked_count - locked_count FROM fe_rsv_slot WHERE id = ?";

    private static final String RESERVE_SQL_NO_GUARD =
            "UPDATE fe_rsv_slot SET booked_count = booked_count + 1, version = version + 1, "
                    + "update_time = NOW() WHERE id = ?";

    @BeforeEach
    void prepare() throws SQLException {
        execute("DELETE FROM fe_rsv_slot WHERE id = " + SLOT_ID);
        execute("INSERT INTO fe_rsv_slot (id, service_id, resource_id, slot_date, start_time, end_time, "
                + "session_name, capacity, booked_count, locked_count, waitlist_count, status, version, "
                + "gen_source, del_flag, create_time, update_time) VALUES ("
                + SLOT_ID + ", " + SERVICE_ID + ", NULL, CURRENT_DATE, '09:00', '09:30', 'race-slot', "
                + CAPACITY + ", 0, 0, 0, 'open', 0, 'manual', '0', NOW(), NOW())");
    }

    @AfterEach
    void cleanup() throws SQLException {
        execute("DELETE FROM fe_rsv_slot WHERE id = " + SLOT_ID);
    }

    @Test
    @DisplayName("50 并发抢 10 个名额，恰好 10 个成功且数据库不超卖")
    void fiftyThreadsRaceForTenSlots() throws Exception {
        RaceResult result = race(THREADS, RESERVE_SQL);

        assertEquals(CAPACITY, result.success(),
                "50 个并发请求中应恰好 10 个抢位成功，实际成功 " + result.success());
        assertEquals(CAPACITY, result.bookedCount(),
                "数据库中的 booked_count 应恰好等于容量 " + CAPACITY);
    }

    @Test
    @DisplayName("并发数小于名额数时全部成功——证明条件更新没有误伤正常请求")
    void fewerThreadsThanCapacityAllSucceed() throws Exception {
        // 只用 5 个线程抢 10 个名额：若谓词条件写错（如误加 del_flag 或容量边界写反），
        // 这里会出现「明明还有名额却抢不到」，而只看超卖用例是发现不了的
        int threads = 5;
        RaceResult result = race(threads, RESERVE_SQL);

        assertEquals(threads, result.success(),
                threads + " 个并发请求抢 " + CAPACITY + " 个名额应全部成功，误伤说明谓词条件写错了");
        assertEquals(threads, result.bookedCount(), "数据库中的 booked_count 应等于成功数");
    }

    @Test
    @DisplayName("对照组：先查后写写法在同样并发下会超卖，证明本压测能真实检出超卖")
    void readThenWriteOversellsProvingTheTestIsMeaningful() throws Exception {
        int readThenWriteThreads = 50;
        AtomicInteger success = new AtomicInteger();
        // readyGate 等的是「所有线程已建好连接、已抵达起跑线」，
        // 而不是「已提交任务」：PG 建连接要十几毫秒，若在门后建连接，
        // 后面的线程实际晚几十毫秒才开始，50个请求根本撞不到一起，
        // 对照组就不会超卖——那正是第一次跑出「假通过」的原因
        CountDownLatch readyGate = new CountDownLatch(readThenWriteThreads);
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(readThenWriteThreads);
        ExecutorService pool = Executors.newFixedThreadPool(readThenWriteThreads);
        try {
            for (int i = 0; i < readThenWriteThreads; i++) {
                pool.submit(() -> {
                    // try-with-resources 保证连接一定被关闭：
                    // 50 个连接各占一个 PG 后端进程，泄漏会在第二次运行时耗尽连接数
                    try (Connection conn = openConnection()) {
                        readyGate.countDown();
                        startGate.await();
                        // 第一步：无锁读余量。自动提交下这条 SELECT 不持锁，
                        // 50 个线程很可能同时读到「还有 1 个」
                        int remain;
                        try (PreparedStatement ps = conn.prepareStatement(SELECT_REMAIN_SQL)) {
                            ps.setLong(1, SLOT_ID);
                            try (ResultSet rs = ps.executeQuery()) {
                                remain = rs.next() ? rs.getInt(1) : 0;
                            }
                        }
                        if (remain < 1) {
                            return;
                        }
                        // 第二步：Java 判断通过后无条件扣减——超卖就发生在这里
                        try (PreparedStatement ps = conn.prepareStatement(RESERVE_SQL_NO_GUARD)) {
                            ps.setLong(1, SLOT_ID);
                            success.addAndGet(ps.executeUpdate());
                        }
                    } catch (Exception e) {
                        // 压测线程里吞掉异常：任何异常都说明这条写法有问题，
                        // 但不该让测试在拿到统计结果前就中断
                    } finally {
                        done.countDown();
                    }
                });
            }
            // 所有线程就位后才放行，确保 50 个请求在同一瞬间发出
            assertTrue(readyGate.await(60, TimeUnit.SECONDS), "对照组线程未全部就绪");
            startGate.countDown();
            assertTrue(done.await(60, TimeUnit.SECONDS), "对照组压测超时");
        } finally {
            pool.shutdownNow();
        }
        int finalCount = bookedCount();
        System.out.println("[对照组] 先查后写 50 并发：成功更新 " + success.get()
                + " 次，booked_count = " + finalCount + "（容量 " + CAPACITY + "）");
        assertTrue(finalCount > CAPACITY,
                "对照组应当超卖（booked_count > " + CAPACITY + "），实际 " + finalCount
                        + "。若未超卖，说明本压测未形成真实并发，测试结论不可信");
    }

    /**
     * 并发跑一条扣减 SQL，统计成功次数与数据库最终值。
     *
     * @param sql 扣减语句，参数化占位符填SLOT_ID
     */
    private RaceResult race(int threads, String sql) throws Exception {
        AtomicInteger success = new AtomicInteger();
        // 与对照组同一理由：连接必须在门后建好，否则请求实际是错开的
        CountDownLatch readyGate = new CountDownLatch(threads);
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            for (int i = 0; i < threads; i++) {
                pool.submit(() -> {
                    try (Connection conn = openConnection()) {
                        readyGate.countDown();
                        startGate.await();
                        try (PreparedStatement ps = conn.prepareStatement(sql)) {
                            ps.setLong(1, SLOT_ID);
                            success.addAndGet(ps.executeUpdate());
                        }
                    } catch (Exception e) {
                        // 同上：吞异常只计数，避免中断统计
                    } finally {
                        done.countDown();
                    }
                });
            }
            assertTrue(readyGate.await(60, TimeUnit.SECONDS), "并发压测线程未全部就绪");
            startGate.countDown();
            assertTrue(done.await(60, TimeUnit.SECONDS), "并发压测超时");
        } finally {
            pool.shutdownNow();
        }
        return new RaceResult(success.get(), bookedCount());
    }

    private int bookedCount() throws SQLException {
        try (Connection conn = openConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT booked_count FROM fe_rsv_slot WHERE id = " + SLOT_ID)) {
            return rs.next() ? rs.getInt(1) : -1;
        }
    }

    private void execute(String sql) throws SQLException {
        try (Connection conn = openConnection(); Statement st = conn.createStatement()) {
            st.execute(sql);
        }
    }

    /**
     * 每个线程必须持有<b>独立连接</b>。
     * 共用一个连接等于把 50 个请求串行化，锁根本没机会争，
     * 测试会「通过」但毫无意义——这正是最初用多进程脚本时踩到的假阳性。
     */
    private static Connection openConnection() throws SQLException {
        Properties props = new Properties();
        props.setProperty("user", USER);
        props.setProperty("password", PASSWORD);
        // 关闭自动提交：让条件更新的行锁在语句结束时立刻释放，
        // 与生产环境「扣减与订单落库在同一事务里」的用法一致
        Connection conn = DriverManager.getConnection(URL, props);
        conn.setAutoCommit(true);
        return conn;
    }

    /**
     * 一次压测的结果。
     *
     * @param success     返回影响行数为 1 的线程数
     * @param bookedCount 数据库中的最终已占用数
     */
    private record RaceResult(int success, int bookedCount) {
    }
}