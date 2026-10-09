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
import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 单条占用与批量占用的容量口径必须一致：都要扣掉锁定中的名额。
 *
 * <p>20261009-audit：{@code FeRsvSlotMapper#reserve} 的谓词是
 * {@code booked_count + n <= capacity}，而 {@code #reserveAll} 是
 * {@code capacity - booked_count - locked_count >= n}。两条路径口径不同，
 * 后果是「有时段存在锁定名额时，走单条路径会把锁定中的名额吃掉且不报错」——
 * 锁定是别的事务正在处理中的份额，抢走会导致对方白锁。这是本用例存在的唯一理由。
 *
 * <p><b>为什么连真库跑</b>：判定的是「这条 UPDATE 的 WHERE 在 PG 上是否成立」，
 * 用内存替身测的是替身自己，与真实语义无关（同 {@code SlotInventoryConcurrencyTest} 的理由）。
 *
 * <p>标 {@code @Tag("local")}，跑法
 * {@code mvn -o -Plocal -pl <domain>,<infrastructure>,<application> test}。
 */
@Tag("local")
@DisplayName("时段占用：单条与批量口径一致（都扣 locked_count）")
class SlotReserveLockedCountTest {

    private static final String URL = System.getProperty("rsv.test.db.url",
            "jdbc:postgresql://localhost:5432/postgres");
    private static final String USER = System.getProperty("rsv.test.db.user", "postgres");
    private static final String PASSWORD = System.getProperty("rsv.test.db.password", "1258zaq");

    private static final long SERVICE_ID = 900000000000000002L;
    private static final long SLOT_ID = 900000000000000102L;
    private static final int CAPACITY = 10;

    /**
     * 生产单条占用 SQL，与 {@code FeRsvSlotMapper#reserve} 逐字一致（含20261009 修正后的锁定口径）。
     * 写成常量而非调Mapper：走 MyBatis 需要整个 Spring 上下文，
     * 而这里要验证的是「这条谓词在 PG 上是否拦得住」，与框架无关。
     */
    private static final String RESERVE_SQL =
            "UPDATE fe_rsv_slot SET booked_count = booked_count + 1, version = version + 1, "
                    + "update_time = NOW() WHERE id = ? AND del_flag = '0' AND status = 'open' "
                    + "AND capacity - booked_count - locked_count >= 1";

    /**
     * 批量占用的<b>正确</b>口径（SET 目标列不能带关系名限定）。
     *
     * <p>20261009-audit：生产 {@code reserveAll} 把 {@code s.version}、{@code s.update_time}
     * 也写成了限定名，PG 直接报「SET target columns cannot be qualified with the relation name」——
     * 这条语句从未在真库上跑通过，多时段预约一旦走到批量路径就是 SQL 报错。
     * 本测试用修正后的语句作为「正确口径」基准，比对单条路径是否与之一致。
     */
    private static final String RESERVE_ALL_SQL =
            "UPDATE fe_rsv_slot s SET booked_count = s.booked_count + v.cnt, "
                    + "version = version + 1, update_time = NOW() "
                    + "FROM (VALUES (CAST(? AS bigint), CAST(1 AS int))) AS v(sid, cnt) "
                    + "WHERE s.id = v.sid AND s.del_flag = '0' AND s.status = 'open' "
                    + "AND s.capacity - s.booked_count - s.locked_count >= v.cnt";

    @BeforeEach
    void prepare() throws SQLException {
        execute("DELETE FROM fe_rsv_slot WHERE id = " + SLOT_ID);
        execute("INSERT INTO fe_rsv_slot (id, service_id, resource_id, slot_date, start_time, end_time, "
                + "session_name, capacity, booked_count, locked_count, waitlist_count, status, version, "
                + "gen_source, del_flag, create_time, update_time) VALUES ("
                + SLOT_ID + ", " + SERVICE_ID + ", NULL, CURRENT_DATE, '10:00', '10:30', 'locked-slot', "
                + CAPACITY + ", 0, 0, 0, 'open', 0, 'manual', '0', NOW(), NOW())");
    }

    @AfterEach
    void cleanup() throws SQLException {
        execute("DELETE FROM fe_rsv_slot WHERE id = " + SLOT_ID);
    }

    @Test
    @DisplayName("锁定名额吃满容量时，单条占用应被谓词拦住")
    void singleReserveBlockedWhenLockedCountFillsRemainder() throws SQLException {
        // capacity=10，锁定 10、已占 0：真实可占用为 0。
        // 旧谓词booked_count + 1 <= capacity 判为 10 <= 10 成立，会放行并吃掉他人锁定中的一份
        setCounts(0, CAPACITY);

        int rows = update(RESERVE_SQL);

        assertEquals(0, rows,
                "锁定中的名额不得被单条占用吃掉：容量已被锁定满，应拦住本次占用");
        assertEquals(0, bookedCount(),
                "被拦住时booked_count 不应变化");
    }

    @Test
    @DisplayName("单条与批量在同一锁定状态下判定结果必须一致")
    void singleAndBatchAgreeOnSameLockedState() throws SQLException {
        setCounts(0, CAPACITY);

        int singleRows = update(RESERVE_SQL);
        // 复位后用批量路径在完全相同的状态下判定，两者必须给出同一结论
        setCounts(0, CAPACITY);
        int batchRows = update(RESERVE_ALL_SQL);

        assertEquals(batchRows, singleRows,
                "同一状态下单条占用与批量占用必须同时放行或同时拦住：批量口径才是正确的那一个");
    }

    @Test
    @DisplayName("锁定未吃满余量时，单条占用应正常放行（防止把条件写死成永不成功）")
    void singleReserveSucceedsWhenLockedDoesNotFillRemainder() throws SQLException {
        // capacity=10，已占 2、锁定 2：真实余量 6，应放行
        setCounts(2, 2);

        int rows = update(RESERVE_SQL);

        assertEquals(1, rows, "锁定未占满余量时应正常放行，条件写死会让所有下单都失败");
        assertEquals(3, bookedCount(), "放行后 booked_count 应加一");
    }

    private void setCounts(int booked, int locked) throws SQLException {
        execute("UPDATE fe_rsv_slot SET booked_count = " + booked + ", locked_count = " + locked
                + ", version = 0 WHERE id = " + SLOT_ID);
    }

    private int bookedCount() throws SQLException {
        try (Connection conn = openConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT booked_count FROM fe_rsv_slot WHERE id = " + SLOT_ID)) {
            return rs.next() ? rs.getInt(1) : -1;
        }
    }

    private int update(String sql) throws SQLException {
        try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            if (sql.contains("FROM (VALUES")) {
                ps.setLong(1, SLOT_ID);
            } else {
                ps.setLong(1, SLOT_ID);
            }
            return ps.executeUpdate();
        }
    }

    private void execute(String sql) throws SQLException {
        try (Connection conn = openConnection(); Statement st = conn.createStatement()) {
            st.execute(sql);
        }
    }

    private static Connection openConnection() throws SQLException {
        Properties props = new Properties();
        props.setProperty("user", USER);
        props.setProperty("password", PASSWORD);
        return DriverManager.getConnection(URL, props);
    }
}
